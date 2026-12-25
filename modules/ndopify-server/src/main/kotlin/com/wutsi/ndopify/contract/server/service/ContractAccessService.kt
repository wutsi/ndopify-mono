package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.server.service.CallerService
import org.springframework.stereotype.Service

/**
 * Who may see or change a contract, which holds its parties' legal data: an admin (see [CallerService.isAdmin]) or
 * one of its parties may see it, an admin changes it, only the mandate's agent (Partner Central) or a signing party
 * (e-signature) may stop its next renewal ([ensureCanStopRenewal]), and only the party itself may sign, from the
 * e-signature portal, never an admin on its behalf. 401 without a token, 403 CONTRACT_ACCESS_DENIED otherwise. Only
 * for the API's callers: the server's own calls (MandateService, jobs) aren't checked. Checked by the endpoints,
 * without the contract's lock: its parties never change.
 */
@Service
class ContractAccessService(
    private val callerService: CallerService,
    private val contractService: ContractService,
    private val mandateStatus: MandateStatusProvider,
) {
    fun ensureCanRead(contract: ContractEntity) {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            return
        }

        val partyId = callerService.findPartyIdOrNull(principal)
        if (partyId == null || contractService.findParties(contract).none { party -> party.partyId == partyId }) {
            throw accessDenied()
        }
    }

    fun ensureCanUpdate() {
        if (!callerService.isAdmin(callerService.getPrincipal())) {
            throw accessDenied()
        }
    }

    /**
     * The caller must be signed in to the e-signature portal, the only application that shows the contract and the
     * signer's consent, and its party must be the contract party's (`contractPartyId`): no admin bypass, a signature is
     * personal. A contract party the contract doesn't have is left to [ContractService.sign] (404
     * CONTRACT_PARTY_NOT_FOUND).
     */
    fun ensureCanSign(contract: ContractEntity, contractPartyId: String) {
        val principal = callerService.getPrincipal()
        if (principal.getApplication() != ApplicationCode.E_SIGNATURE) {
            throw accessDenied()
        }

        val partyId = callerService.findPartyIdOrNull(principal)
        val party = contractService.findParties(contract).find { party -> party.id == contractPartyId }
        if (party != null && (partyId == null || party.partyId != partyId)) {
            throw accessDenied()
        }
    }

    /**
     * Who may stop a contract's next renewal, whatever the admin role: the mandate's agent from Partner Central, or a
     * signing party of the contract from the e-signature portal. Returns the contract party id that stopped it, or
     * null for the mandate's agent. 403 CONTRACT_ACCESS_DENIED for anyone else.
     */
    fun ensureCanStopRenewal(contract: ContractEntity): String? {
        val principal = callerService.getPrincipal()
        val partyId = callerService.findPartyIdOrNull(principal) ?: throw accessDenied()
        return when (principal.getApplication()) {
            ApplicationCode.E_SIGNATURE -> contractService.findParties(contract)
                .find { party -> party.partyId == partyId && party.signatureRequired }
                ?.id
                ?: throw accessDenied()

            ApplicationCode.PARTNER_CENTRAL ->
                if (mandateStatus.isAgent(contract.id, partyId)) null else throw accessDenied()

            else -> throw accessDenied()
        }
    }

    /**
     * The search the caller may run: an admin's as is, anyone else's restricted to the contracts its party is one of
     * the parties of (403 if it asks for another party's).
     */
    fun restrict(request: SearchContractRequest): SearchContractRequest {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            return request
        }

        val partyId = callerService.findPartyIdOrNull(principal) ?: throw accessDenied()
        if (request.partyIds.any { id -> id != partyId }) {
            throw accessDenied()
        }
        return request.copy(partyIds = listOf(partyId))
    }

    private fun accessDenied() = ForbiddenException(error = Error(code = ErrorCode.CONTRACT_ACCESS_DENIED))
}
