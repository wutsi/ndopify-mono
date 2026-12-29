package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateContractParty
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.contract.dto.LeaseParty
import com.wutsi.ndopify.contract.dto.SetContractRequest
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.LeaseAgreementEntity
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.contract.server.service.LeaseAgreementContent
import com.wutsi.ndopify.contract.server.service.LeaseAgreementRules
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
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
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateAccessService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.refdata.dto.Money
import jakarta.persistence.EntityManager
import jakarta.transaction.Transactional
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.io.ByteArrayInputStream
import java.util.UUID

/**
 * The Lease agreement a listing Agent creates on a rental listing mandate that is Under offer, from its current
 * accepted Offer: the read-only source facts, the access and eligibility checks, the one-active-agreement rule, the
 * create orchestration, the send and resend to the parties and the edit until the first signature. Only that
 * mandate's Agent, never an admin, and only while the mandate is `UNDER_OFFER` with a rental accepted Offer that
 * carries a lease term.
 *
 * The accepted Offer is always derived by the server: the `OWNER_APPROVED` Offer with no `closedAt` on a listing of
 * that mandate, newest first; the client never names it. Every refusal writes nothing. Sending and editing render and
 * upload the contract text outside the lock, then lock the Contract before the listing mandate and commit under a
 * version re-check.
 */
@Service
class LeaseAgreementService(
    private val offerDao: OfferRepository,
    private val mandateService: MandateService,
    private val mandateAccess: MandateAccessService,
    private val contractService: ContractService,
    private val leaseRules: LeaseAgreementRules,
    private val generator: LeaseAgreementContractGenerator,
    private val storageProvider: StorageServiceProvider,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val em: EntityManager,
    private val tx: TransactionTemplate,
) {
    private data class EligibleLease(
        val contract: ContractEntity,
        val lease: LeaseAgreementEntity,
        val mandate: MandateEntity,
        val offer: OfferEntity,
    )

    private data class LockTarget(
        val contractId: String,
        val mandateId: Long,
        val offerId: Long,
        val contractVersion: Long,
    )

    private data class Preparation(val target: LockTarget, val text: ByteArray?)

    /**
     * The Lease agreement read of the listing mandate [mandateId]: its draft Contract when the accepted Offer has one
     * and the source facts.
     *
     * Errors, in order: 404 [ErrorCode.MANDATE_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 400
     * [ErrorCode.MANDATE_NOT_LISTING], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER] (not Under offer, or no accepted Offer), 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (the accepted Offer has no lease term).
     */
    fun getForMandate(mandateId: Long): GetLeaseAgreementResponse {
        val mandate = mandateService.findById(mandateId)
        mandateAccess.ensureIsAgent(mandate)
        ensureListingRental(mandate)
        ensureUnderOffer(mandate)
        val offer = currentAcceptedOffer(mandateId) ?: throw notUnderOffer()
        ensureLeaseTerm(offer)

        val contract = contractService.leaseAgreementForOffer(offer.id ?: -1)
        return GetLeaseAgreementResponse(
            contract = contract?.let { entity -> contractService.toContract(entity) },
            source = source(mandate, offer),
        )
    }

    /**
     * The Lease agreement read of [leaseId]: its Contract and the source facts of its mandate's current accepted
     * Offer.
     *
     * Errors, in order: 404 [ErrorCode.LEASE_AGREEMENT_NOT_FOUND] (unknown, of another tenant, a non-lease Contract,
     * or a lease row missing), 403 [ErrorCode.MANDATE_ACCESS_DENIED], 400 [ErrorCode.MANDATE_NOT_LISTING], 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409 [ErrorCode.MANDATE_NOT_UNDER_OFFER] (the
     * mandate left Under offer, or its Offer is closed or no longer its current accepted one), 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (no lease term).
     */
    fun get(leaseId: String): GetLeaseAgreementResponse {
        val ctx = loadEligible(leaseId)
        return GetLeaseAgreementResponse(
            contract = contractService.toContract(ctx.contract),
            source = source(ctx.mandate, ctx.offer),
        )
    }

    /**
     * Creates a draft Lease agreement on the listing mandate [mandateId]'s current accepted Offer.
     *
     * Errors, in order: 404 [ErrorCode.MANDATE_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 400
     * [ErrorCode.MANDATE_NOT_LISTING], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (no lease term), 409
     * [ErrorCode.LEASE_AGREEMENT_ALREADY_EXISTS] (an active Lease agreement for the accepted Offer), 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on each invalid lease field. Locks the Offer, then the listing mandate; a
     * concurrent create leaves exactly one active agreement.
     */
    @Transactional
    fun create(mandateId: Long, request: CreateLeaseAgreementRequest): CreateLeaseAgreementResponse {
        val mandateRead = mandateService.findById(mandateId)
        mandateAccess.ensureIsAgent(mandateRead)
        ensureListingRental(mandateRead)
        ensureUnderOffer(mandateRead)
        val offerRead = currentAcceptedOffer(mandateId) ?: throw notUnderOffer()

        // Lock order: the Offer, then the listing mandate (OfferAcceptanceService's order)
        val offer = offerDao.findByIdForUpdate(offerRead.id ?: -1) ?: throw notUnderOffer()
        em.refresh(offer)
        if (offer.status != OfferStatus.OWNER_APPROVED || offer.closedAt != null) {
            throw notUnderOffer()
        }
        val mandate = mandateService.findById(mandateId, forUpdate = true).also { entity -> em.refresh(entity) }
        mandateAccess.ensureIsAgent(mandate)
        ensureListingRental(mandate)
        ensureUnderOffer(mandate)
        ensureLeaseTerm(offer)
        if (offer.id != currentAcceptedOffer(mandateId)?.id) {
            throw notUnderOffer()
        }
        if (contractService.hasActiveLeaseAgreementForOffer(offer.id!!)) {
            throw ConflictException(error = Error(code = ErrorCode.LEASE_AGREEMENT_ALREADY_EXISTS))
        }

        val owner = customerService.findById(mandate.customerId)
        val renter = customerService.findById(offer.mandate.customerId)
        val agent = agentService.findById(mandate.agentId ?: -1)
        val parties = listOf(
            party(owner, ContractPartyRole.OWNER, signatureRequired = true),
            party(renter, ContractPartyRole.RENTER, signatureRequired = true),
            CreateContractParty(
                partyId = agent.party.id ?: -1,
                legalName = agent.party.fullName(),
                legalEmail = agent.party.email,
                role = ContractPartyRole.AGENT,
                signatureRequired = false,
            ),
        )
        val contract = contractService.createLeaseAgreement(
            mandateId = mandateId,
            offerId = offer.id!!,
            durationMonths = offer.leaseTerm!!,
            autoRenewal = request.autoRenewal,
            parties = parties,
            agreement = agreementOf(request),
        )
        return CreateLeaseAgreementResponse(leaseAgreementId = contract.id)
    }

    /**
     * Sends a draft Lease agreement to its parties for signature, or resends an awaiting agreement before the first
     * signature. Sending freezes the *Contrat de bail* text the parties read and moves the agreement to
     * `PENDING_SIGNATURE`; resending resets the signature deadline and re-emails the parties who have not signed,
     * keeping the stored text. A draft is generated and uploaded before the Contract lock; each refusal writes
     * nothing.
     *
     * Errors, in order: 404 [ErrorCode.LEASE_AGREEMENT_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 400
     * [ErrorCode.MANDATE_NOT_LISTING], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (no lease term), closed
     * [ErrorCode.CONTRACT_CANCELLED] / [ErrorCode.CONTRACT_EXPIRED] / [ErrorCode.CONTRACT_ALREADY_SIGNED], 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE] (a signing party already signed), 409
     * [ErrorCode.CONTRACT_VERSION_CONFLICT] (changed concurrently), 400 [ErrorCode.HTTP_INVALID_PARAMETER] naming the
     * first missing required lease field.
     */
    fun send(leaseId: String) {
        val prepared = tx.execute {
            val ctx = loadEligible(leaseId)
            contractService.ensureLeaseEditable(ctx.contract)
            val agreement = leaseRules.normalize(agreementOf(ctx.lease))
            ensureComplete(agreement)
            val text = if (ctx.contract.status == ContractStatus.DRAFT) {
                generator.generate(
                    ctx.mandate,
                    ctx.contract,
                    agreement,
                    source(ctx.mandate, ctx.offer),
                ).toByteArray(Charsets.UTF_8)
            } else {
                null
            }
            Preparation(targetOf(ctx), text)
        }!!
        val content = prepared.text?.let { storeContent(prepared.target.contractId, it) }
        tx.executeWithoutResult {
            val locked = lockLease(prepared.target)
            contractService.ensureLeaseEditable(locked)
            if ((locked.version ?: 0) != prepared.target.contractVersion) {
                throw versionConflict()
            }
            if (content != null) {
                if (locked.status != ContractStatus.DRAFT) throw versionConflict()
                contractService.setContent(leaseId, SetContractRequest(url = content.url), content.hash)
            } else if (locked.status != ContractStatus.PENDING_SIGNATURE) {
                throw versionConflict()
            }
            contractService.requestSignature(leaseId)
        }
    }

    /**
     * Replaces the editable fields of the Lease agreement [leaseId]: a draft, or an awaiting agreement before the first
     * signature. Editing an awaiting agreement regenerates and stores its contract text at a new URL, keeping its
     * status, number and signature deadline, and sends no e-mail.
     *
     * Errors, in order: 404 [ErrorCode.LEASE_AGREEMENT_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER] (the mandate left Under offer, or its Offer is closed or no longer its current
     * accepted one), 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (no lease term), closed
     * [ErrorCode.CONTRACT_CANCELLED] / [ErrorCode.CONTRACT_EXPIRED] / [ErrorCode.CONTRACT_ALREADY_SIGNED], 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE] (awaiting signature with a signing party signed), 409
     * [ErrorCode.CONTRACT_VERSION_CONFLICT] (a stale version), 400 [ErrorCode.HTTP_INVALID_PARAMETER] on each invalid
     * lease field. Locks the Contract, then the listing mandate; nothing is written on a refusal.
     */
    fun update(leaseId: String, request: UpdateLeaseAgreementRequest) {
        val prepared = tx.execute {
            val ctx = loadEligible(leaseId)
            contractService.ensureLeaseEditable(ctx.contract)
            if (request.version != (ctx.contract.version ?: 0)) {
                throw versionConflict()
            }
            val text = if (ctx.contract.status == ContractStatus.PENDING_SIGNATURE) {
                val agreement = leaseRules.normalize(agreementOf(request))
                generator.generate(
                    ctx.mandate,
                    ctx.contract.copy(autoRenewal = request.autoRenewal),
                    agreement,
                    source(ctx.mandate, ctx.offer),
                ).toByteArray(Charsets.UTF_8)
            } else {
                null
            }
            Preparation(targetOf(ctx), text)
        }!!
        val content = prepared.text?.let { storeContent(prepared.target.contractId, it) }
        tx.executeWithoutResult {
            val locked = lockLease(prepared.target)
            contractService.ensureLeaseEditable(locked)
            if ((locked.version ?: 0) != prepared.target.contractVersion) {
                throw versionConflict()
            }
            contractService.updateLeaseAgreement(
                contractId = leaseId,
                version = request.version,
                agreement = agreementOf(request),
                autoRenewal = request.autoRenewal,
                content = content,
            )
        }
    }

    /**
     * Cancels an unsigned Lease agreement [leaseId]: a `DRAFT` or `PENDING_SIGNATURE` one, with none or one party
     * signed, becomes `CANCELLED`; a `SIGNED`, `EXPIRED` or `CANCELLED` one is refused and nothing is written. Unlike
     * `send` and `update`, it never calls [ContractService.ensureLeaseEditable]: an awaiting agreement with one party
     * signed is still cancellable.
     *
     * Errors, in order: 404 [ErrorCode.LEASE_AGREEMENT_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 400
     * [ErrorCode.MANDATE_NOT_LISTING], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (no lease term), closed
     * [ErrorCode.CONTRACT_CANCELLED] / [ErrorCode.CONTRACT_EXPIRED] / [ErrorCode.CONTRACT_ALREADY_SIGNED]. Locks the
     * Contract, then the listing mandate; nothing is written on a refusal.
     */
    @Transactional
    fun cancel(leaseId: String): ContractEntity {
        val ctx = loadEligible(leaseId)
        lockLease(targetOf(ctx))
        return contractService.cancelLeaseAgreement(leaseId)
    }

    // The listing Agent's Lease agreement on a listing mandate Under offer with a rental accepted Offer carrying a term
    private fun loadEligible(leaseId: String): EligibleLease {
        val (contract, lease) = findLease(leaseId)
        val mandate = mandateService.findById(lease.mandateId)
        mandateAccess.ensureIsAgent(mandate)
        ensureListingRental(mandate)
        ensureUnderOffer(mandate)
        val offer = currentAcceptedOffer(lease.mandateId) ?: throw notUnderOffer()
        if (offer.id != lease.offerId) {
            throw notUnderOffer()
        }
        ensureLeaseTerm(offer)
        return EligibleLease(contract, lease, mandate, offer)
    }

    private fun targetOf(ctx: EligibleLease) = LockTarget(
        contractId = ctx.contract.id,
        mandateId = ctx.lease.mandateId,
        offerId = ctx.lease.offerId,
        contractVersion = ctx.contract.version ?: 0,
    )

    // Locks the Contract, then the listing mandate (the server's lock order), and re-checks the eligibility under them
    private fun lockLease(target: LockTarget): ContractEntity {
        val contract = contractService.findByIdForUpdate(target.contractId)
        em.refresh(contract)
        val mandate = mandateService.findById(target.mandateId, forUpdate = true).also { entity -> em.refresh(entity) }
        mandateAccess.ensureIsAgent(mandate)
        ensureListingRental(mandate)
        ensureUnderOffer(mandate)
        val offer = currentAcceptedOffer(target.mandateId) ?: throw notUnderOffer()
        if (offer.id != target.offerId) {
            throw notUnderOffer()
        }
        ensureLeaseTerm(offer)
        return contract
    }

    private fun findLease(leaseId: String): Pair<ContractEntity, LeaseAgreementEntity> {
        val contract = contractService.findByIdOrNull(leaseId)
        if (contract == null || contract.type != ContractType.LEASE_AGREEMENT) {
            throw leaseNotFound()
        }
        val lease = contractService.findLeaseAgreement(leaseId) ?: throw leaseNotFound()
        return Pair(contract, lease)
    }

    // The listing mandate's current accepted Offer: OWNER_APPROVED, with no closedAt, on one of its listings
    private fun currentAcceptedOffer(mandateId: Long): OfferEntity? =
        offerDao.findAcceptedByListingMandateId(mandateId, OfferStatus.OWNER_APPROVED, PageRequest.of(0, 1))
            .firstOrNull()

    private fun ensureListingRental(mandate: MandateEntity) {
        if (mandate.mandateType != MandateType.LISTING) {
            throw BadRequestException(
                error = Error(code = ErrorCode.MANDATE_NOT_LISTING)
            )
        }
        if (mandate.listingType != ListingType.RENTAL) {
            throw ConflictException(error = Error(code = ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED))
        }
    }

    private fun ensureUnderOffer(mandate: MandateEntity) {
        if (mandate.status != MandateStatus.UNDER_OFFER) {
            throw notUnderOffer()
        }
    }

    private fun ensureLeaseTerm(offer: OfferEntity) {
        val term = offer.leaseTerm
        if (term == null || term < 1) {
            throw ConflictException(error = Error(code = ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED))
        }
    }

    private fun ensureComplete(agreement: LeaseAgreement) {
        val missing = leaseRules.firstMissing(agreement) ?: return
        throw BadRequestException(
            error = Error(
                code = ErrorCode.HTTP_INVALID_PARAMETER,
                parameter = Parameter(
                    name = missing,
                    type = ParameterType.PARAMETER_TYPE_PAYLOAD,
                ),
            )
        )
    }

    private fun storeContent(contractId: String, bytes: ByteArray): LeaseAgreementContent {
        val storage = storageProvider.get()
        val path = "lease-agreements/$contractId/${UUID.randomUUID()}.html"
        storage.store(path, ByteArrayInputStream(bytes), "text/html")
        return LeaseAgreementContent(
            url = storage.publicUrl(path).toString(),
            hash = ContractHasher.contentHash(bytes),
        )
    }

    private fun source(mandate: MandateEntity, offer: OfferEntity): LeaseAgreementSource {
        val owner = customerService.findById(mandate.customerId)
        val renter = customerService.findById(offer.mandate.customerId)
        val agent = mandate.agentId?.let { id -> agentService.findByIdOrNull(id) }
        return LeaseAgreementSource(
            mandateId = mandate.id ?: -1,
            offerId = offer.id ?: -1,
            offerNumber = offer.number,
            owner = leaseParty(owner),
            renter = leaseParty(renter),
            agent = LeaseParty(
                name = agent?.party?.fullName() ?: "",
                email = agent?.party?.email ?: "",
                phoneNumber = agent?.whatsappNumber,
            ),
            rent = Money(
                amount = offer.price,
                currency = offer.currencyCode,
                periodicity = offer.pricePeriodicityType,
            ),
            advanceRent = offer.advanceRent,
            securityDeposit = offer.securityDeposit,
            leaseTerm = offer.leaseTerm,
        )
    }

    private fun leaseParty(customer: CustomerEntity) = LeaseParty(
        name = customer.party.fullName(),
        email = customer.party.email,
        phoneNumber = customer.whatsappNumber,
    )

    private fun party(
        customer: CustomerEntity,
        role: ContractPartyRole,
        signatureRequired: Boolean,
    ) = CreateContractParty(
        partyId = customer.party.id ?: -1,
        legalName = customer.party.fullName(),
        legalEmail = customer.party.email,
        role = role,
        signatureRequired = signatureRequired,
    )

    private fun agreementOf(request: CreateLeaseAgreementRequest) = LeaseAgreement(
        leaseStartDate = request.leaseStartDate,
        ownerIdType = request.ownerIdType,
        ownerIdNumber = request.ownerIdNumber,
        renterIdType = request.renterIdType,
        renterIdNumber = request.renterIdNumber,
        permittedUse = request.permittedUse,
        restrictions = request.restrictions,
        taxesBearer = request.taxesBearer,
        upkeepBearer = request.upkeepBearer,
        structureBearer = request.structureBearer,
        alterationsBearer = request.alterationsBearer,
        utilitiesBearer = request.utilitiesBearer,
        specialConditions = request.specialConditions,
    )

    private fun agreementOf(request: UpdateLeaseAgreementRequest) = LeaseAgreement(
        leaseStartDate = request.leaseStartDate,
        ownerIdType = request.ownerIdType,
        ownerIdNumber = request.ownerIdNumber,
        renterIdType = request.renterIdType,
        renterIdNumber = request.renterIdNumber,
        permittedUse = request.permittedUse,
        restrictions = request.restrictions,
        taxesBearer = request.taxesBearer,
        upkeepBearer = request.upkeepBearer,
        structureBearer = request.structureBearer,
        alterationsBearer = request.alterationsBearer,
        utilitiesBearer = request.utilitiesBearer,
        specialConditions = request.specialConditions,
    )

    private fun agreementOf(lease: LeaseAgreementEntity) = LeaseAgreement(
        leaseStartDate = lease.leaseStartDate,
        ownerIdType = lease.ownerIdType,
        ownerIdNumber = lease.ownerIdNumber,
        renterIdType = lease.renterIdType,
        renterIdNumber = lease.renterIdNumber,
        permittedUse = lease.permittedUse,
        restrictions = lease.restrictions,
        taxesBearer = lease.taxesBearer,
        upkeepBearer = lease.upkeepBearer,
        structureBearer = lease.structureBearer,
        alterationsBearer = lease.alterationsBearer,
        utilitiesBearer = lease.utilitiesBearer,
        specialConditions = lease.specialConditions,
    )

    private fun leaseNotFound(): NotFoundException =
        NotFoundException(error = Error(code = ErrorCode.LEASE_AGREEMENT_NOT_FOUND))

    private fun notUnderOffer(): ConflictException =
        ConflictException(error = Error(code = ErrorCode.MANDATE_NOT_UNDER_OFFER))

    private fun versionConflict(): ConflictException =
        ConflictException(error = Error(code = ErrorCode.CONTRACT_VERSION_CONFLICT))
}
