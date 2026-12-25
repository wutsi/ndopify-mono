package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateContractParty
import com.wutsi.ndopify.contract.dto.CreateContractRequest
import com.wutsi.ndopify.contract.dto.SetContractRequest
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.CommissionRates
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.Clock
import java.util.Date
import java.util.UUID

/**
 * A mandate's contract, from creation to signature request: creates it (or reuses the one it may still sign), sets its
 * terms and content, sends it to the customer for signature and cancels it. Asking for the signature is also what moves
 * the mandate to PENDING_APPROVAL, in the same transaction, so the contract the customer can sign and that status never
 * disagree (SOC-1). Must run with `TenantContext` set.
 */
@Service
class MandateContractService(
    private val dao: MandateRepository,
    private val contractService: ContractService,
    private val contractGenerator: MandateContractGenerator,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val storageProvider: StorageServiceProvider,
    private val access: MandateAccessService,
    private val tx: TransactionTemplate,
    private val clock: Clock,
    private val tenantService: TenantService,

    @param:Value("\${ndopify.mandate.contract.duration-months}") private val contractDurationMonths: Int,

    // The rate a contract gets when the request omits it, like the duration's default
    @param:Value("\${ndopify.mandate.contract.sale-commission-rate}") private val saleCommissionRate: Double,
    @param:Value("\${ndopify.mandate.contract.rental-commission-rate}") private val rentalCommissionRate: Double,
) {
    /**
     * Sends an ASSIGNED mandate (or a PENDING_APPROVAL one, again) to its customer for approval: it becomes
     * PENDING_APPROVAL, with a contract to sign. [request] confirms the contract's terms (duration 1..36, its
     * commission in % of the base the mandate states, 1..20 with two decimals at most — anything else is 400
     * `HTTP_INVALID_PARAMETER`, and its auto-renewal option), and the mandate's per-visit fee when it carries one
     * (validated by [VisitFees], the same 400); null keeps the contract's current ones, or the tenant default for a
     * new one (auto-renewal off for a new contract; the commission's from
     * `ndopify.mandate.contract.sale-commission-rate` for a sale and
     * `ndopify.mandate.contract.rental-commission-rate` for a rental), and leaves the mandate's fee as it is. In 3
     * transactions, so that no lock is held while the contract's content is uploaded (creating a contract locks the
     * tenant's contract sequence until commit):
     * 1. Under the contract's lock, then the mandate's (the order of a signature, so that they can't deadlock): its
     *    contract, or a new one (none yet, or expired), with the requested terms, linked to the mandate right away. A
     *    concurrent request waits for the lock, then reuses it: never 2 contracts for a mandate.
     * 2. Its content, generated from the mandate and an in-memory copy of the contract with the requested terms
     *    (read-only), then uploaded outside any transaction.
     * 3. Under the contract's lock, then the mandate's again: the terms are applied, the content is set, the mandate is
     *    PENDING_APPROVAL and the signature is requested — one transaction, so that a contract the customer can still
     *    sign never has terms that differ from its content. 409 MANDATE_VERSION_CONFLICT if the mandate changed since
     *    2: the content would be stale.
     * A failure after 1 leaves the mandate and its DRAFT contract as they were, which the next request reuses.
     * Not @Transactional: each step is its own transaction.
     */
    fun requestApproval(id: Long, request: RequestMandateApprovalRequest? = null): MandateEntity {
        CommissionRates.of(request?.commissionRate) // 400 HTTP_INVALID_PARAMETER on `commissionRate`, nothing written
        request?.durationMonths?.let { durationMonths ->
            if (durationMonths !in 1..36) throw invalid("durationMonths")
        }
        val visitFee = request?.visitFee?.let {
            VisitFees.normalize(it, tenantService.findById(TenantContext.get()!!).currencyCode)
        }
        val contractId = tx.execute { prepareApproval(id, request) }
        val (version, html) = tx.execute {
            val mandate = findById(id)
            mandate.version to contractGenerator.generate(
                mandate,
                contractService.findById(contractId).withTerms(mandate, request),
            )
        }
        val content = html.toByteArray(Charsets.UTF_8)
        val url = storeContent(id, contractId, content)
        val contentHash = ContractHasher.contentHash(content)
        return tx.execute { completeApproval(id, contractId, request, visitFee, version, url, contentHash) }
    }

    /**
     * Locks a mandate's contract before the mandate is locked — the order of a signature, so that a contract write and a
     * mandate write can't deadlock. Called by the mandate writes that may cancel it.
     */
    fun lock(contractId: String) {
        contractService.findByIdForUpdate(contractId)
    }

    /** Cancels a mandate's contract so its customer can no longer sign it: a closed contract is returned unchanged. */
    fun cancel(contractId: String): ContractEntity = contractService.cancel(contractId)

    // Signed by the customer only: the agent is a party, so that it can read the contract, but doesn't sign it
    private fun createContract(mandate: MandateEntity, request: RequestMandateApprovalRequest?): ContractEntity {
        val customer = customerService.findById(mandate.customerId)
        val agent = agentService.findById(mandate.agentId!!) // An ASSIGNED / PENDING_APPROVAL mandate has an agent
        val sale = mandate.listingType == ListingType.SALE // A sale has its own contract and states its commission
        return contractService.create(
            CreateContractRequest(
                type = when (mandate.mandateType) {
                    MandateType.SEARCH -> if (sale) ContractType.SALE_SEARCH else ContractType.SEARCH
                    MandateType.LISTING -> if (sale) ContractType.SALE_LISTING else ContractType.LISTING
                    else -> throw IllegalArgumentException("Unsupported mandate type: ${mandate.mandateType}")
                },
                durationMonths = request?.durationMonths ?: contractDurationMonths,
                autoRenewal = request?.autoRenewal ?: false,
                commissionRate = request?.commissionRate ?: defaultCommission(mandate),
                parties = listOf(
                    CreateContractParty(
                        partyId = customer.party.id ?: -1,
                        legalName = customer.party.fullName(),
                        legalEmail = customer.party.email,
                        role = ContractPartyRole.MANDATOR,
                        signatureRequired = true,
                    ),
                    CreateContractParty(
                        partyId = agent.party.id ?: -1,
                        legalName = agent.party.fullName(),
                        legalEmail = agent.party.email,
                        role = ContractPartyRole.AGENT,
                        signatureRequired = false,
                    ),
                )
            )
        )
    }

    /** Returns the id of the mandate's contract to sign, created if it has none, or it expired or was cancelled. */
    private fun prepareApproval(id: Long, request: RequestMandateApprovalRequest?): String {
        // The contract before the mandate, the order of a signature: a concurrent request waits for the lock
        val contractId = dao.findContractIdById(id)
        contractId?.let { contractService.findByIdForUpdate(it) }

        val mandate = findByIdForUpdate(id)
        access.ensureCanUpdate(mandate)
        ensureCanBeApproved(mandate)
        if (mandate.contractId != contractId) {
            // Replaced meanwhile by another request: not the contract locked above
            throw ConflictException(Error(ErrorCode.MANDATE_VERSION_CONFLICT))
        }

        val current = contractId?.let { contractService.findById(it) }
        // A contract cancelled by an update can't be signed any more, like an expired one: a new one replaces it
        if (current != null && current.status != ContractStatus.EXPIRED && current.status != ContractStatus.CANCELLED) {
            return current.id // Its terms are applied in step 3, with the content they are stated in
        }
        val contract = createContract(mandate, request)
        dao.save(mandate.copy(contractId = contract.id, modifiedAt = Date(clock.millis())))
        return contract.id
    }

    /** The one rate this send states: the request's, else the contract's own, else the type's default. */
    private fun commissionRate(
        mandate: MandateEntity,
        contract: ContractEntity,
        request: RequestMandateApprovalRequest?,
    ): BigDecimal =
        CommissionRates.of(request?.commissionRate)
            ?: contract.successCommissionRate
            ?: CommissionRates.of(defaultCommission(mandate))!!

    /** A sale mandate's contract is a percentage of the final sale price; a rental's, of the signed lease's total rent. */
    private fun defaultCommission(mandate: MandateEntity): Double =
        if (mandate.listingType == ListingType.SALE) saleCommissionRate else rentalCommissionRate

    /** The contract with the terms being sent, without persisting them: step 2 generates their content, step 3 saves. */
    private fun ContractEntity.withTerms(mandate: MandateEntity, request: RequestMandateApprovalRequest?): ContractEntity =
        copy(
            durationMonths = request?.durationMonths ?: durationMonths,
            autoRenewal = request?.autoRenewal ?: autoRenewal,
            commissionRatePercent = commissionRate(mandate, this, request),
        )

    /** Returns the content's URL. A new path each time: a content being signed is never overwritten. */
    private fun storeContent(id: Long, contractId: String, content: ByteArray): String {
        val path = "mandates/$id/contracts/$contractId/${UUID.randomUUID()}.html"
        val storage = storageProvider.get()
        storage.store(path, ByteArrayInputStream(content), "text/html")
        return storage.publicUrl(path).toString()
    }

    /** [version] is the mandate's the content was generated from, [contentHash] the hash of the stored content. */
    private fun completeApproval(
        id: Long,
        contractId: String,
        request: RequestMandateApprovalRequest?,
        visitFee: Money?,
        version: Long?,
        url: String,
        contentHash: String,
    ): MandateEntity {
        val contract = contractService.findByIdForUpdate(contractId) // Before the mandate, like a signature
        val mandate = findByIdForUpdate(id)
        ensureCanBeApproved(mandate)
        if (mandate.version != version) {
            // Updated meanwhile (or its contract replaced by a concurrent request): the content isn't the mandate's
            throw ConflictException(Error(ErrorCode.MANDATE_VERSION_CONFLICT))
        }

        // With the content, so that a contract still signable never states terms other than these (a signature since
        // step 1 wins: setTerms then answers 409 and nothing here is saved). The same effective rate the content was
        // generated from is persisted.
        contractService.setTerms(
            contractId,
            request?.durationMonths,
            commissionRate(mandate, contract, request).toDouble(),
            request?.autoRenewal,
        )
        contractService.setContent(contractId, SetContractRequest(url = url), contentHash)
        val updated = dao.save(
            mandate.copy(
                status = MandateStatus.PENDING_APPROVAL,
                visitFeeAmount = visitFee?.amount ?: mandate.visitFeeAmount,
                visitFeeCurrency = visitFee?.currency ?: mandate.visitFeeCurrency,
                modifiedAt = Date(clock.millis()),
            )
        )
        contractService.requestSignature(contractId)
        return updated
    }

    private fun ensureCanBeApproved(mandate: MandateEntity) {
        if (mandate.status != MandateStatus.ASSIGNED && mandate.status != MandateStatus.PENDING_APPROVAL) {
            throw ConflictException(Error(ErrorCode.MANDATE_CANNOT_BE_APPROVED))
        }
    }

    private fun findById(id: Long): MandateEntity {
        return dao.findById(id).orElse(null)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
    }

    private fun findByIdForUpdate(id: Long): MandateEntity {
        return dao.findByIdForUpdate(id)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
    }

    // The module's per-service 400 helper (OfferService, ListingService, MandateDocumentService have their own)
    private fun invalid(name: String) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        ),
    )
}
