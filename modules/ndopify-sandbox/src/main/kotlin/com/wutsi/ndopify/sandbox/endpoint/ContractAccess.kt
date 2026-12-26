package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import org.springframework.stereotype.Component
import java.time.Clock

/**
 * Who may read, search, sign and stop renewing the world's contracts: the server's `ContractAccessService`,
 * `ContractService.sign` and `ContractService.stopRenewal`, copied, for the signed-in persona. No persona is an admin,
 * so the server's admin bypass is not copied.
 * - a read: one of its parties only, `404 CONTRACT_NOT_FOUND` then `403 CONTRACT_ACCESS_DENIED` — so the busy agent
 *   through its `AGENT` party, and the contract party through its `MANDATOR` one;
 * - a search: restricted to the contracts the persona's party is a party of (`403 CONTRACT_ACCESS_DENIED` for a
 *   `party-id` of another party), and a `contract-party-id` counts only on a row of the persona's party, so that a
 *   contract party id that is not the persona's finds nothing, whoever else is a party of its contract;
 * - a signature: from an `e-signature` token whose party is the contract party's (`403 CONTRACT_ACCESS_DENIED`; a
 *   contract party the contract doesn't have is left to the next checks), then the server's refusals in its order, on
 *   the world's fixed states. The agent party of a mandate's contract need not sign: the agent agreed by accepting the
 *   assignment (`MandateContractService`), so its signature is `409 CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED`;
 * - a renewal stop: the mandate's agent from Partner Central, or a signing party from the e-signature portal
 *   (`403 CONTRACT_ACCESS_DENIED`), before the contract's state is checked.
 */
@Component
class ContractAccess(
    private val current: CurrentPersona,
    private val world: SandboxMandates,
    private val clock: Clock,
) {
    /** The contract [id] as one of its parties reads it: `404 CONTRACT_NOT_FOUND`, then `403 CONTRACT_ACCESS_DENIED`. */
    fun read(id: String): Contract {
        val contract = find(id)
        val partyId = current.get().party.id
        if (contract.parties.none { it.partyId == partyId }) throw accessDenied()
        return contract
    }

    /** [request] restricted to the persona's party: `403 CONTRACT_ACCESS_DENIED` if it asks for another party's. */
    fun restrict(request: SearchContractRequest): SearchContractRequest {
        val partyId = current.get().party.id
        if (request.partyIds.any { it != partyId }) throw accessDenied()
        return request.copy(partyIds = listOf(partyId))
    }

    /** The contracts of a [restrict]ed request, as the server's `ContractService.search` filters and sorts them. */
    fun search(request: SearchContractRequest): List<Contract> =
        world.contracts
            .filter { request.ids.isEmpty() || it.id in request.ids }
            .filter { request.statuses.isEmpty() || it.status in request.statuses }
            .filter { contract -> request.partyIds.isEmpty() || contract.parties.any { it.partyId in request.partyIds } }
            .filter { contract ->
                request.contractPartyIds.isEmpty() ||
                    contract.parties.any { party ->
                        party.id in request.contractPartyIds &&
                            (request.partyIds.isEmpty() || party.partyId in request.partyIds)
                    }
            }
            .sortedWith(compareByDescending<Contract> { it.createdAt }.thenByDescending { it.id })
            .drop(request.offset)
            .take(request.limit)

    /**
     * The contract [id] its party [request] may sign, every check passed, in the server's order: `400
     * HTTP_INVALID_PARAMETER` (an empty hash), `404 CONTRACT_NOT_FOUND`, [ensureCanSign], then [checkSignature].
     */
    fun sign(id: String, request: SignContractRequest): Contract {
        if (request.contentHash.isBlank()) throw BadRequestException(ErrorCode.HTTP_INVALID_PARAMETER)
        val contract = find(id)
        ensureCanSign(contract, request.partyId)
        checkSignature(contract, request)
        return contract
    }

    /** An `e-signature` token whose party is [contractPartyId]'s, when the contract has it: `403 CONTRACT_ACCESS_DENIED`. */
    fun ensureCanSign(contract: Contract, contractPartyId: String) {
        val principal = current.principal()
        if (principal.application != ApplicationCode.E_SIGNATURE) throw accessDenied()

        val party = contract.parties.find { it.id == contractPartyId }
        if (party != null && party.partyId != principal.partyId) throw accessDenied()
    }

    /**
     * `ContractService.sign`'s refusals: `409 CONTRACT_NOT_PENDING`, `409 CONTRACT_EXPIRED`, `404
     * CONTRACT_PARTY_NOT_FOUND`, `409 CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED`, `409 CONTRACT_PARTY_ALREADY_SIGNED`, then
     * `409 CONTRACT_CONTENT_MISMATCH` when the hash (trimmed, case-insensitive) is not the content's.
     */
    fun checkSignature(contract: Contract, request: SignContractRequest) {
        if (contract.status != ContractStatus.PENDING_SIGNATURE) throw ConflictException(ErrorCode.CONTRACT_NOT_PENDING)
        if (contract.signatureDeadline?.toInstant()?.isBefore(clock.instant()) == true) {
            throw ConflictException(ErrorCode.CONTRACT_EXPIRED)
        }

        val party = contract.parties.find { it.id == request.partyId }
            ?: throw NotFoundException(ErrorCode.CONTRACT_PARTY_NOT_FOUND)
        if (!party.signatureRequired) throw ConflictException(ErrorCode.CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED)
        if (party.signed) throw ConflictException(ErrorCode.CONTRACT_PARTY_ALREADY_SIGNED)

        val contentHash = world.contentHash(contract)
        if (contentHash == null || !contentHash.equals(request.contentHash.trim(), ignoreCase = true)) {
            throw ConflictException(ErrorCode.CONTRACT_CONTENT_MISMATCH)
        }
    }

    /**
     * The contract [id] whose next renewal the persona may stop, every check passed, in the server's order: `404
     * CONTRACT_NOT_FOUND`, `403 CONTRACT_ACCESS_DENIED`, then `409 CONTRACT_NOT_RENEWABLE` unless it is signed, with
     * auto-renewal on, of a mandate that has not ended, and before its end date.
     */
    fun stopRenewal(id: String): Contract {
        val contract = find(id)
        if (!canStopRenewal(contract)) throw accessDenied()
        if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal || contract.renewalEnded ||
            contract.validUntil?.toInstant()?.isAfter(clock.instant()) != true
        ) {
            throw ConflictException(ErrorCode.CONTRACT_NOT_RENEWABLE)
        }
        return contract
    }

    // Partner Central checks the mandate's agent, not the contract's AGENT party, as the server does
    private fun canStopRenewal(contract: Contract): Boolean {
        val principal = current.principal()
        return when (principal.application) {
            ApplicationCode.E_SIGNATURE ->
                contract.parties.any { it.partyId == principal.partyId && it.signatureRequired }
            ApplicationCode.PARTNER_CENTRAL -> {
                val agentId = current.agent().id
                world.mandates.any { it.contractId == contract.id && it.agentId == agentId }
            }
            else -> false
        }
    }

    private fun find(id: String): Contract =
        world.contracts.firstOrNull { it.id == id } ?: throw NotFoundException(ErrorCode.CONTRACT_NOT_FOUND)

    private fun accessDenied() = AccessDeniedException(ErrorCode.CONTRACT_ACCESS_DENIED)
}
