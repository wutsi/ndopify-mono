package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateContractParty
import com.wutsi.ndopify.contract.dto.CreateContractRequest
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.contract.dto.SetContractRequest
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRenewalRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.dao.LeaseAgreementRepository
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.domain.ContractRenewalEntity
import com.wutsi.ndopify.contract.server.domain.LeaseAgreementEntity
import com.wutsi.ndopify.contract.server.event.ContractExpiredEvent
import com.wutsi.ndopify.contract.server.event.ContractRenewalReminderEvent
import com.wutsi.ndopify.contract.server.event.ContractRenewalStoppedEvent
import com.wutsi.ndopify.contract.server.event.ContractRenewedEvent
import com.wutsi.ndopify.contract.server.event.ContractSignatureRequestedEvent
import com.wutsi.ndopify.contract.server.event.ContractSignedEvent
import com.wutsi.ndopify.contract.server.mail.ContractReminderMailet
import com.wutsi.ndopify.contract.server.mail.ContractRenewalMailet
import com.wutsi.ndopify.contract.server.mail.ContractSignatureMailet
import com.wutsi.ndopify.contract.server.mail.ContractSignedMailet
import com.wutsi.ndopify.contract.server.mail.ContractStopMailet
import com.wutsi.ndopify.contract.server.mapper.ContractMapper
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.party.server.service.PartyService
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import jakarta.persistence.criteria.Predicate
import jakarta.transaction.Transactional
import org.apache.commons.validator.routines.InetAddressValidator
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.util.Date

/** The stored Lease agreement contract text's URL and the SHA-256 of its bytes ([ContractHasher.contentHash]). */
data class LeaseAgreementContent(
    val url: String,
    val hash: String,
)

@Service
class ContractService(
    private val dao: ContractRepository,
    private val partyDao: ContractPartyRepository,
    private val partyService: PartyService,
    private val signerService: ContractSignerService,
    private val tenantService: TenantService,
    private val numberGenerator: ContractNumberGenerator,
    private val signatureMailet: ContractSignatureMailet,
    private val signedMailet: ContractSignedMailet,
    private val renewalDao: ContractRenewalRepository,
    private val leaseDao: LeaseAgreementRepository,
    private val leaseRules: LeaseAgreementRules,
    private val mapper: ContractMapper,
    private val em: EntityManager,
    private val mandateStatus: MandateStatusProvider,
    private val renewalMailet: ContractRenewalMailet,
    private val stopMailet: ContractStopMailet,
    private val reminderMailet: ContractReminderMailet,
    private val eventPublisher: ApplicationEventPublisher,
    private val clock: Clock,
    private val tx: TransactionTemplate,
    @param:Value("\${ndopify.contract.signature.ttl-days}") private val signatureTtlDays: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(ContractService::class.java)
        const val BATCH_SIZE = 100
        const val REMINDER_DAYS = 30L
        private const val REMINDER_HORIZON_MILLIS = 31L * 24 * 60 * 60 * 1000

        // A mandate contract (a rental or a sale, search or listing): it states a commission; a LEASE_AGREEMENT has none
        private val MANDATE_TYPES = setOf(
            ContractType.SEARCH,
            ContractType.LISTING,
            ContractType.SALE_SEARCH,
            ContractType.SALE_LISTING,
        )
    }

    // Newest first. By party: the contracts the party is one of the parties of
    fun search(request: SearchContractRequest): List<ContractEntity> {
        val spec = Specification<ContractEntity> { root, query, cb ->
            val predicates = mutableListOf<Predicate>()

            if (request.ids.isNotEmpty()) {
                predicates.add(root.get<String>("id").`in`(request.ids))
            }
            if (request.statuses.isNotEmpty()) {
                predicates.add(root.get<Any>("status").`in`(request.statuses))
            }
            if (request.partyIds.isNotEmpty()) {
                // A subquery rather than a join: a party appearing twice in a contract mustn't return it twice
                val sub = query.subquery(String::class.java)
                val party = sub.from(ContractPartyEntity::class.java)
                sub.select(party.get<ContractEntity>("contract").get("id"))
                    .where(party.get<Long>("partyId").`in`(request.partyIds))
                predicates.add(root.get<String>("id").`in`(sub))
            }
            if (request.contractPartyIds.isNotEmpty()) {
                val sub = query.subquery(String::class.java)
                val party = sub.from(ContractPartyEntity::class.java)
                // With parties too (always for a non-admin, forced to its own party), on the same row: the
                // contract party must be one of those parties', not just any party of the same contract
                val conditions = mutableListOf(party.get<String>("id").`in`(request.contractPartyIds))
                if (request.partyIds.isNotEmpty()) {
                    conditions.add(party.get<Long>("partyId").`in`(request.partyIds))
                }
                sub.select(party.get<ContractEntity>("contract").get("id"))
                    .where(*conditions.toTypedArray())
                predicates.add(root.get<String>("id").`in`(sub))
            }

            cb.and(*predicates.toTypedArray())
        }

        val sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        return dao.findAll(spec, OffsetLimitPageRequest(request.offset, request.limit, sort)).content
    }

    fun findByIdOrNull(id: String): ContractEntity? {
        return dao.findById(id).orElse(null)
    }

    fun findById(id: String): ContractEntity {
        return findByIdOrNull(id)
            ?: throw NotFoundException(error = Error(code = ErrorCode.CONTRACT_NOT_FOUND))
    }

    // One read for several contracts, for a page that shows their rates: never one query per row
    fun findAllByIds(ids: Collection<String>): List<ContractEntity> = dao.findAllById(ids).toList()

    // Read from the table rather than ContractEntity.contractParties, which may be stale right after a signature
    fun findParties(contract: ContractEntity): List<ContractPartyEntity> {
        return partyDao.findByContract(contract)
    }

    // The contract's past renewals, oldest first
    fun findRenewals(contract: ContractEntity): List<ContractRenewalEntity> =
        renewalDao.findByContractIdOrderByRenewedAtAsc(contract.id)

    // A cancelled contract, or one whose mandate is closed or cancelled, never renews (PRD-007)
    fun isRenewalEnded(contract: ContractEntity): Boolean =
        contract.status == ContractStatus.CANCELLED || mandateStatus.isEnded(contract.id)

    // The signed party of a contract with that hash: an unknown contract, hash or unsigned party are all the same 404
    fun findSignature(id: String, hash: String): Pair<ContractEntity, ContractPartyEntity> {
        val contract = findByIdOrNull(id)
        val party = contract?.let { partyDao.findByContractAndSignatureHash(it, hash) }
        if (contract == null || party == null || !party.signed || party.signedAt == null) {
            throw NotFoundException(error = Error(code = ErrorCode.CONTRACT_SIGNATURE_NOT_FOUND))
        }
        return Pair(contract, party)
    }

    @Transactional
    fun create(request: CreateContractRequest): ContractEntity {
        if (request.type == ContractType.UNKNOWN) {
            throw invalidParameter("type", request.type.name)
        }
        if (request.durationMonths < 1) {
            throw invalidParameter("durationMonths", request.durationMonths.toString())
        }
        request.parties.forEach { party ->
            if (party.role == ContractPartyRole.UNKNOWN) {
                throw invalidParameter("parties.role", party.role.name)
            }
            partyService.findById(party.partyId) // 404 PARTY_NOT_FOUND, also for a party of another tenant
        }
        val commissionRate = normalizeCommission(request.type, request.commissionRate)
        if (request.parties.none { party -> party.signatureRequired }) {
            throw invalidParameter("parties.signatureRequired", "false") // Nobody could make it SIGNED
        }

        // Last, once the request is valid: the sequence stays locked until the commit
        val tenantId = TenantContext.get()!!
        val tenant = tenantService.findById(tenantId)
        val now = Date(clock.millis())
        val number = numberGenerator.generate(
            tenantId = tenantId,
            type = request.type,
            now = now.toInstant(),
            timeZone = ZoneId.of(tenant.timeZone),
        )

        val contract = dao.save(
            ContractEntity(
                number = number,
                type = request.type,
                status = ContractStatus.DRAFT,
                durationMonths = request.durationMonths,
                autoRenewal = request.autoRenewal,
                commissionRatePercent = commissionRate,
                createdAt = now,
            )
        )
        request.parties.forEach { party ->
            partyDao.save(
                ContractPartyEntity(
                    contract = contract,
                    role = party.role,
                    partyId = party.partyId,
                    legalName = party.legalName,
                    legalEmail = party.legalEmail.lowercase(),
                    signatureRequired = party.signatureRequired,
                )
            )
        }
        return contract
    }

    /**
     * Creates a draft Lease agreement on the listing mandate [mandateId]'s accepted Offer [offerId]: a `LEASE_AGREEMENT`
     * Contract (no commission rate, the accepted Offer's [durationMonths], the chosen [autoRenewal], the given
     * [parties]) and its lease row with the normalized [agreement] in the same transaction. Returns the Contract.
     */
    @Transactional
    fun createLeaseAgreement(
        mandateId: Long,
        offerId: Long,
        durationMonths: Int,
        autoRenewal: Boolean,
        parties: List<CreateContractParty>,
        agreement: LeaseAgreement,
    ): ContractEntity {
        val normalized = leaseRules.normalize(agreement)
        val contract = create(
            CreateContractRequest(
                type = ContractType.LEASE_AGREEMENT,
                parties = parties,
                durationMonths = durationMonths,
                autoRenewal = autoRenewal,
            )
        )
        leaseDao.save(
            LeaseAgreementEntity(
                contractId = contract.id,
                mandateId = mandateId,
                offerId = offerId,
                leaseStartDate = normalized.leaseStartDate,
                ownerIdType = normalized.ownerIdType,
                ownerIdNumber = normalized.ownerIdNumber,
                renterIdType = normalized.renterIdType,
                renterIdNumber = normalized.renterIdNumber,
                permittedUse = normalized.permittedUse,
                restrictions = normalized.restrictions,
                taxesBearer = normalized.taxesBearer,
                upkeepBearer = normalized.upkeepBearer,
                structureBearer = normalized.structureBearer,
                alterationsBearer = normalized.alterationsBearer,
                utilitiesBearer = normalized.utilitiesBearer,
                specialConditions = normalized.specialConditions,
            )
        )
        return contract
    }

    /**
     * Replaces the editable fields of a Lease agreement under its Contract lock: a draft, or an agreement awaiting
     * signature with no party signed yet. [content], when given, replaces the stored contract text in the same
     * transaction; the status, number and dates stay unchanged.
     *
     * Errors, in order: 404 [ErrorCode.LEASE_AGREEMENT_NOT_FOUND] (unknown, or not a Lease agreement), closed
     * [ErrorCode.CONTRACT_CANCELLED] / [ErrorCode.CONTRACT_EXPIRED] / [ErrorCode.CONTRACT_ALREADY_SIGNED], 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE] (awaiting signature with a signing party signed), 409
     * [ErrorCode.CONTRACT_VERSION_CONFLICT] (a stale [version]), 400 [ErrorCode.HTTP_INVALID_PARAMETER] on each
     * invalid field. Nothing is written on a refusal.
     */
    @Transactional
    fun updateLeaseAgreement(
        contractId: String,
        version: Long,
        agreement: LeaseAgreement,
        autoRenewal: Boolean,
        content: LeaseAgreementContent? = null,
    ): ContractEntity {
        val contract = dao.findByIdForUpdate(contractId) ?: throw leaseNotFound()
        if (contract.type != ContractType.LEASE_AGREEMENT) {
            throw leaseNotFound()
        }
        ensureLeaseEditable(contract)
        if (version != (contract.version ?: 0)) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_VERSION_CONFLICT))
        }
        val lease = leaseDao.findById(contractId).orElse(null) ?: throw leaseNotFound()
        val normalized = leaseRules.normalize(agreement)
        leaseDao.save(
            lease.copy(
                leaseStartDate = normalized.leaseStartDate,
                ownerIdType = normalized.ownerIdType,
                ownerIdNumber = normalized.ownerIdNumber,
                renterIdType = normalized.renterIdType,
                renterIdNumber = normalized.renterIdNumber,
                permittedUse = normalized.permittedUse,
                restrictions = normalized.restrictions,
                taxesBearer = normalized.taxesBearer,
                upkeepBearer = normalized.upkeepBearer,
                structureBearer = normalized.structureBearer,
                alterationsBearer = normalized.alterationsBearer,
                utilitiesBearer = normalized.utilitiesBearer,
                specialConditions = normalized.specialConditions,
            )
        )
        val contentChanged = content != null &&
            (content.url != contract.contentUrl || content.hash != contract.contentHash)
        val renewalChanged = contract.autoRenewal != autoRenewal
        // Any write bumps the version, even when only the lease row changed: a stale edit is refused, never overwrites
        if (!contentChanged && !renewalChanged) {
            em.lock(contract, LockModeType.PESSIMISTIC_FORCE_INCREMENT)
            return contract
        }
        return dao.save(
            contract.copy(
                autoRenewal = autoRenewal,
                contentUrl = content?.url ?: contract.contentUrl,
                contentHash = content?.hash ?: contract.contentHash,
            )
        )
    }

    /**
     * Refuses a Lease agreement that can no longer be edited or sent: a closed one with its contract code
     * ([ErrorCode.CONTRACT_CANCELLED], [ErrorCode.CONTRACT_EXPIRED], [ErrorCode.CONTRACT_ALREADY_SIGNED]), and an
     * awaiting one with any signing party signed with [ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE]. A draft or an
     * awaiting agreement with no signature yet is editable.
     */
    fun ensureLeaseEditable(contract: ContractEntity) {
        ensureNotClosed(contract)
        if (contract.status == ContractStatus.PENDING_SIGNATURE &&
            partyDao.findByContract(contract).any { party -> party.signatureRequired && party.signed }
        ) {
            throw ConflictException(error = Error(code = ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE))
        }
    }

    fun findLeaseAgreement(contractId: String): LeaseAgreementEntity? = leaseDao.findByContractId(contractId)

    /** The ids of an accepted Offer's unsigned Lease agreements: its `DRAFT` and `PENDING_SIGNATURE` ones. */
    fun findUnsignedLeaseAgreementIdsForOffer(offerId: Long): List<String> =
        leaseDao.findContractIdsByOfferIdAndStatusIn(
            offerId,
            listOf(ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE),
        )

    /**
     * Cancels an unsigned Lease agreement under its Contract lock: a `DRAFT` or `PENDING_SIGNATURE` one, with none or
     * one party signed, becomes `CANCELLED` and no other field changes. A `SIGNED`, `EXPIRED` or `CANCELLED` one is
     * refused with its contract code and nothing is written; no e-mail or event is sent.
     *
     * Errors, in order: 404 [ErrorCode.LEASE_AGREEMENT_NOT_FOUND] (unknown, not a Lease agreement, or its lease row is
     * missing), 409 [ErrorCode.CONTRACT_EXPIRED] / [ErrorCode.CONTRACT_CANCELLED] /
     * [ErrorCode.CONTRACT_ALREADY_SIGNED]. Not the mandate cancellation [cancel], which also cancels a `SIGNED`
     * contract.
     */
    @Transactional
    fun cancelLeaseAgreement(contractId: String): ContractEntity {
        val contract = dao.findByIdForUpdate(contractId) ?: throw leaseNotFound()
        if (contract.type != ContractType.LEASE_AGREEMENT) {
            throw leaseNotFound()
        }
        leaseDao.findById(contractId).orElse(null) ?: throw leaseNotFound()
        ensureNotClosed(contract)
        return dao.save(contract.copy(status = ContractStatus.CANCELLED))
    }

    /** The newest Lease agreement Contract of an accepted Offer, or null when the Offer has none. */
    fun leaseAgreementForOffer(offerId: Long): ContractEntity? {
        val lease = leaseDao.findByOfferIdNewestFirst(offerId).firstOrNull() ?: return null
        return dao.findById(lease.contractId).orElse(null)
    }

    /** True when an accepted Offer has an active Lease agreement: a draft, awaiting signature or signed one. */
    fun hasActiveLeaseAgreementForOffer(offerId: Long): Boolean =
        leaseDao.findContractIdsByOfferIdAndStatusIn(
            offerId,
            listOf(ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE, ContractStatus.SIGNED),
        ).isNotEmpty()

    /** The Contract read, with its parties, renewals and lease row when it is a Lease agreement. */
    fun toContract(contract: ContractEntity, redactEvidence: Boolean = false): Contract {
        return mapper.toContract(
            contract,
            findParties(contract),
            redactEvidence = redactEvidence,
            renewalHistory = findRenewals(contract),
            renewalEnded = isRenewalEnded(contract),
            leaseAgreement = contract.takeIf { entity -> entity.type == ContractType.LEASE_AGREEMENT }
                ?.let { entity -> findLeaseAgreement(entity.id) },
        )
    }

    private fun leaseNotFound() = NotFoundException(error = Error(code = ErrorCode.LEASE_AGREEMENT_NOT_FOUND))

    /**
     * Sets the URL of the contract's document, while it can still be signed: DRAFT or PENDING_SIGNATURE. Locked like a
     * signature, so that the last party can't sign it while its document changes. [contentHash] is the caller's, of
     * the bytes it stored (ContractHasher.contentHash): null when unknown (ex: POST /v1/contracts/{id}/content), which
     * clears the previous content's.
     */
    @Transactional
    fun setContent(id: String, request: SetContractRequest, contentHash: String? = null): ContractEntity {
        val contract = findByIdForUpdate(id)
        ensureNotClosed(contract)
        return dao.save(contract.copy(contentUrl = request.url.trim(), contentHash = contentHash))
    }

    /**
     * Sets the terms of a contract that can still be signed (DRAFT, PENDING_SIGNATURE): its duration, its commission
     * and its auto-renewal option, which may be turned on or off until it is signed. A null value keeps the current
     * one. The duration is 1..36 months; every mandate contract's commission is 1..20 % of its base, two decimals at
     * most; a lease agreement has none. Locked like every contract write, so a signature can't interleave.
     */
    @Transactional
    fun setTerms(
        id: String,
        durationMonths: Int? = null,
        commissionRate: Double? = null,
        autoRenewal: Boolean? = null,
    ): ContractEntity {
        val contract = findByIdForUpdate(id)
        ensureNotClosed(contract)

        var updated = contract
        if (durationMonths != null) {
            if (durationMonths !in 1..36) throw invalidParameter("durationMonths", durationMonths.toString())
            updated = updated.copy(durationMonths = durationMonths)
        }
        if (commissionRate != null) {
            // A rate sent with a LEASE_AGREEMENT is validated, then dropped; nothing is stored for it
            val rate = CommissionRates.of(commissionRate)
            updated = if (contract.type in MANDATE_TYPES) updated.copy(commissionRatePercent = rate) else updated
        }
        if (autoRenewal != null) {
            updated = updated.copy(autoRenewal = autoRenewal)
        }
        return if (updated === contract) contract else dao.save(updated)
    }

    /**
     * Sends a DRAFT or PENDING_SIGNATURE contract to its parties for signature: it becomes PENDING_SIGNATURE, its
     * parties have `ttl-days` from now to sign it (each request resets the deadline), and are e-mailed after commit, by
     * a listener of [ContractSignatureRequestedEvent]. Locked like a signature, so that it can't expire while its
     * deadline is reset.
     */
    @Transactional
    fun requestSignature(id: String): ContractEntity {
        val contract = findByIdForUpdate(id)

        ensureNotClosed(contract)
        signerService.grantAccess(partyDao.findByContract(contract)) // Before the save: a 409 leaves the contract as it was
        val now = Date(clock.millis()) // Read here, after the caller's own changes (ex: the mandate's modifiedAt)
        val pending = dao.save(
            contract.copy(
                status = ContractStatus.PENDING_SIGNATURE,
                signatureRequestedAt = now,
                signatureDeadline = Date(now.time + Duration.ofDays(signatureTtlDays).toMillis()),
            )
        )
        eventPublisher.publishEvent(
            ContractSignatureRequestedEvent(
                contractId = pending.id,
                tenantId = TenantContext.get()!!
            )
        )
        return pending
    }

    /**
     * E-mails each party that must sign the contract and hasn't yet. Returns how many e-mails were sent. One party's
     * failure is logged, and doesn't stop the e-mails of the others. Called by `ContractEventListener` with
     * `TenantContext` set: the transaction gives the mailet a session to load the parties.
     */
    @Transactional
    fun sendSignatureRequestEmails(id: String): Int {
        val contract = findById(id)
        if (contract.status != ContractStatus.PENDING_SIGNATURE) {
            return 0 // Signed or cancelled in the meantime: nothing to sign anymore
        }

        return partyDao.findByContract(contract)
            .filter { party -> party.signatureRequired && !party.signed }
            .count { party ->
                try {
                    signatureMailet.send(contract, party)
                    true
                } catch (ex: Exception) {
                    LOGGER.warn("Contract#$id - Unable to send the signature request to party#${party.id}", ex)
                    false
                }
            }
    }

    /**
     * E-mails the signed PDF of a SIGNED contract to each distinct party address that has one: the run that stored the
     * PDF calls it, so a contract is never sent twice. Returns how many e-mails were sent. One party's failure is
     * logged and doesn't stop the others. Called with `TenantContext` set.
     */
    @Transactional
    fun sendSignedContentEmails(id: String, pdf: ByteArray): Int {
        val contract = findById(id)
        if (contract.status != ContractStatus.SIGNED || contract.signedContentUrl == null) {
            return 0
        }
        val attachment = EmailAttachment(
            name = "contrat-${contract.number}.pdf",
            content = pdf,
            contentType = "application/pdf",
        )
        return partyDao.findByContract(contract)
            .filter { party -> party.legalEmail.isNotBlank() }
            .distinctBy { party -> party.legalEmail.lowercase() }
            .count { party ->
                try {
                    signedMailet.send(contract = contract, contractParty = party, attachment = attachment)
                    true
                } catch (ex: Exception) {
                    LOGGER.warn("Contract#$id - Unable to send the signed PDF to party#${party.id}", ex)
                    false
                }
            }
    }

    /**
     * Records the signature of one of the contract's parties ([SignContractRequest.partyId] is a contract party id).
     * Only a party whose signature is required can sign, and only the contract's content: [SignContractRequest.contentHash]
     * must be its `contentHash`, so a contract without one can't be signed. The contract is SIGNED once all those parties have signed, and publishes a [ContractSignedEvent]: it's valid from
     * this last signature, for its `durationMonths` (added in the tenant's time zone, so a month ends on the same day).
     */
    @Transactional
    fun sign(id: String, request: SignContractRequest): ContractEntity {
        validate(request)
        val contract = findByIdForUpdate(id)
        if (contract.status == ContractStatus.EXPIRED) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_EXPIRED))
        }
        if (contract.status != ContractStatus.PENDING_SIGNATURE) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_NOT_PENDING))
        }

        val now = Date(clock.millis())
        if (isSignatureLate(contract, now)) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_EXPIRED))
        }

        val parties = partyDao.findByContract(contract)
        val party = parties.find { party -> party.id == request.partyId }
            ?: throw NotFoundException(error = Error(code = ErrorCode.CONTRACT_PARTY_NOT_FOUND))
        if (!party.signatureRequired) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED))
        }
        if (party.signed) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_PARTY_ALREADY_SIGNED))
        }
        // Only the content the signer was shown, and only a content whose hash is known: it's in the signature's hash
        val contentHash = contract.contentHash
        if (contentHash == null || !contentHash.equals(request.contentHash.trim(), ignoreCase = true)) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_CONTENT_MISMATCH))
        }

        val signed = party.copy(
            signed = true,
            signatureSalt = ContractHasher.newSalt(),
            ipAddress = request.ipAddress,
            userAgent = request.userAgent,
            // To the second, as stored (DATETIME): the signature's hash must be recomputable from the stored row
            signedAt = Date(now.time / 1000 * 1000),
        )
        partyDao.save(signed.copy(signatureHash = ContractHasher.signatureHash(contract, signed)))

        val allSigned = parties
            .filter { other -> other.signatureRequired }
            .all { other -> other.id == party.id || other.signed }
        return if (allSigned) {
            val zone = ZoneId.of(tenantService.findById(TenantContext.get()!!).timeZone)
            val validUntil = now.toInstant().atZone(zone).plusMonths(contract.durationMonths.toLong()).toInstant()
            val signed = dao.save(
                contract.copy(
                    status = ContractStatus.SIGNED,
                    signedAt = now,
                    validFrom = now,
                    validUntil = Date.from(validUntil),
                )
            )
            eventPublisher.publishEvent(ContractSignedEvent(contractId = signed.id, tenantId = TenantContext.get()!!))
            signed
        } else {
            contract
        }
    }

    /**
     * Sets the signed PDF of a SIGNED contract: its [url] and [hash] (SHA-256 of its bytes). Locked like a signature.
     * The first one wins: a contract that already has one, or is no longer SIGNED, is returned unchanged.
     */
    @Transactional
    fun setSignedContent(id: String, url: String, hash: String): ContractEntity {
        val contract = findByIdForUpdate(id)
        if (contract.status != ContractStatus.SIGNED || contract.signedContentUrl != null) {
            return contract
        }
        return dao.save(contract.copy(signedContentUrl = url, signedContentHash = hash))
    }

    /**
     * Cancels a contract that is still in force or can still be signed (DRAFT, PENDING_SIGNATURE, SIGNED): it can no
     * longer be signed, nor expired by `ContractJobs`. An EXPIRED or CANCELLED one is returned unchanged. Locked like a
     * signature, so that its last party can't sign it meanwhile. Called by `MandateService.cancel`, under the mandate's
     * lock.
     */
    @Transactional
    fun cancel(id: String): ContractEntity {
        val contract = findByIdForUpdate(id)
        return when (contract.status) {
            ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE, ContractStatus.SIGNED ->
                dao.save(contract.copy(status = ContractStatus.CANCELLED))

            else -> contract
        }
    }

    /**
     * Renews the signed contracts with auto-renewal on whose end date is past: each elapsed term is anchored on the
     * previous end date and recorded once, under the contract lock, publishing a [ContractRenewedEvent] per renewal.
     * A contract whose mandate is closed or cancelled is skipped: the expiry job expires it at its end date. Each
     * contract in its own transaction, so one failing contract doesn't roll back the others. Returns how many
     * contracts renewed.
     */
    fun renewDue(): Int {
        val ids = dao.findIdsToRenew(
            signed = ContractStatus.SIGNED,
            now = Date(clock.millis()),
            page = PageRequest.of(0, BATCH_SIZE),
        )
        return ids.count { id ->
            try {
                tx.execute { renew(id) } == true
            } catch (ex: Exception) {
                LOGGER.warn("Contract#$id - Unable to renew", ex)
                false
            }
        }
    }

    /**
     * Renews one SIGNED contract with auto-renewal on, locked like a signature so that a renewal, an expiry and a
     * cancellation never interleave. Each elapsed term is anchored on the previous end date (in the tenant's time
     * zone, like a signature), recorded once in the history and published as a [ContractRenewedEvent]. False when
     * nothing was renewed: not signed, auto-renewal off, not due, a non-positive duration, or a mandate that ended.
     */
    private fun renew(id: String): Boolean {
        val contract = dao.findByIdForUpdate(id) ?: return false
        val now = Date(clock.millis())
        if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal || contract.durationMonths < 1) {
            return false
        }
        if (contract.validUntil?.before(now) != true) {
            return false
        }
        if (mandateStatus.isEnded(id)) {
            return false // Ended mandate: never renews, the expiry job expires it at its end date
        }

        val zone = ZoneId.of(tenantService.findById(TenantContext.get()!!).timeZone)
        var current = contract
        var renewed = 0
        while (current.validUntil?.before(now) == true) {
            val previous = current.validUntil!!
            val next = Date.from(previous.toInstant().atZone(zone).plusMonths(current.durationMonths.toLong()).toInstant())
            renewalDao.save(ContractRenewalEntity(contractId = current.id, renewedAt = previous, validUntil = next))
            current = dao.save(current.copy(validUntil = next))
            eventPublisher.publishEvent(
                ContractRenewedEvent(
                    contractId = current.id,
                    tenantId = TenantContext.get()!!,
                    renewedAt = previous,
                    validUntil = next,
                )
            )
            renewed++
        }
        return renewed > 0
    }

    // A signed contract with auto-renewal on, a positive duration and a mandate not ended: the renewal job renews it,
    // expiry leaves it to that job
    private fun renews(contract: ContractEntity): Boolean =
        contract.autoRenewal && contract.durationMonths >= 1 && !mandateStatus.isEnded(contract.id)

    /**
     * E-mails the customer and the agent the renewal that just committed: one copy per distinct signing-party address,
     * and one to the contract's non-signing Agent party when the contract has a mandate and an agent party. Returns
     * how many e-mails were sent. One party's failure is logged and doesn't stop the others. Called by
     * `ContractEventListener` with `TenantContext` set.
     */
    @Transactional
    fun sendRenewalEmails(contractId: String, renewedAt: Date, validUntil: Date): Int {
        val contract = findById(contractId)
        if (contract.status != ContractStatus.SIGNED) {
            return 0 // Cancelled or expired since the renewal committed
        }
        val parties = partyDao.findByContract(contract)
        val mandateId = mandateStatus.mandateId(contractId)
        val customerParty = parties.find { party -> party.signatureRequired && party.signed }
        var sent = 0
        parties.filter { party -> party.signatureRequired && party.signed }
            .distinctBy { party -> party.legalEmail.lowercase() }
            .forEach { party ->
                try {
                    renewalMailet.sendToCustomer(contract, party, renewedAt, validUntil)
                    sent++
                } catch (ex: Exception) {
                    LOGGER.warn("Contract#$contractId - Unable to send the renewal e-mail to party#${party.id}", ex)
                }
            }
        val agentParty = parties.find { party -> party.role == ContractPartyRole.AGENT && !party.signatureRequired }
        if (agentParty != null && mandateId != null) {
            try {
                renewalMailet.sendToAgent(contract, agentParty, customerParty, renewedAt, validUntil, mandateId)
                sent++
            } catch (ex: Exception) {
                LOGGER.warn("Contract#$contractId - Unable to send the renewal e-mail to party#${agentParty.id}", ex)
            }
        }
        return sent
    }

    /**
     * Stops the next renewal of a SIGNED contract with auto-renewal on, at any time before its end date: auto-renewal
     * is turned off; the current term, its end date and the signed document stay unchanged. Refuses a contract that
     * cannot stop renewing — not signed, auto-renewal off or already stopped, cancelled, mandate ended, end date reached
     * — with 409 CONTRACT_NOT_RENEWABLE, changing nothing. Locked like a signature and publishes a
     * [ContractRenewalStoppedEvent] so the other side is e-mailed after commit. [stoppedByContractPartyId] is the
     * signing contract party that stopped it; null when the mandate's agent did.
     */
    @Transactional
    fun stopRenewal(id: String, stoppedByContractPartyId: String? = null): ContractEntity {
        val contract = findByIdForUpdate(id)
        val now = Date(clock.millis())
        if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal ||
            contract.validUntil?.after(now) != true || isRenewalEnded(contract)
        ) {
            throw ConflictException(error = Error(code = ErrorCode.CONTRACT_NOT_RENEWABLE))
        }

        val stopped = dao.save(contract.copy(autoRenewal = false))
        eventPublisher.publishEvent(
            ContractRenewalStoppedEvent(
                contractId = stopped.id,
                tenantId = TenantContext.get()!!,
                stoppedByContractPartyId = stoppedByContractPartyId,
            )
        )
        return stopped
    }

    /**
     * E-mails the other side the stop that just committed: the customer (one copy per distinct signing-party address)
     * when the mandate's agent stopped it, or the contract's non-signing Agent party when a signing party did and the
     * contract has a mandate (`mandateId != null`; a lease agreement has no agent to tell). Returns how many e-mails
     * were sent; one party's failure is logged and doesn't stop the others. Called by `ContractEventListener` with
     * `TenantContext` set.
     */
    @Transactional
    fun sendRenewalStoppedEmails(contractId: String, stoppedByContractPartyId: String?): Int {
        val contract = findById(contractId)
        val parties = partyDao.findByContract(contract)
        if (stoppedByContractPartyId == null) {
            var sent = 0
            parties.filter { party -> party.signatureRequired && party.signed }
                .distinctBy { party -> party.legalEmail.lowercase() }
                .forEach { party ->
                    try {
                        stopMailet.sendToCustomer(contract, party)
                        sent++
                    } catch (ex: Exception) {
                        LOGGER.warn("Contract#$contractId - Unable to send the stop e-mail to party#${party.id}", ex)
                    }
                }
            return sent
        }

        val stoppingParty = parties.find { party -> party.id == stoppedByContractPartyId } ?: return 0
        val mandateId = mandateStatus.mandateId(contractId)
        // A lease agreement has no mandate Agent to tell: its signing parties are confirmed instead (PRD-008 §5.6)
        if (mandateId == null) {
            var sent = 0
            parties.filter { party -> party.signatureRequired && party.signed }
                .distinctBy { party -> party.legalEmail.lowercase() }
                .forEach { party ->
                    try {
                        stopMailet.sendToCustomer(contract, party)
                        sent++
                    } catch (ex: Exception) {
                        LOGGER.warn("Contract#$contractId - Unable to send the stop e-mail to party#${party.id}", ex)
                    }
                }
            return sent
        }
        val agentParty = parties.find { party -> party.role == ContractPartyRole.AGENT && !party.signatureRequired }
            ?: return 0
        return try {
            stopMailet.sendToAgent(contract, agentParty, stoppingParty, mandateId)
            1
        } catch (ex: Exception) {
            LOGGER.warn("Contract#$contractId - Unable to send the stop e-mail to party#${agentParty.id}", ex)
            0
        }
    }

    /**
     * Reminds the customer and the agent of the contracts with auto-renewal on whose next end date has a reminder due
     * — [REMINDER_DAYS] before the end date, or at the term's start when the term is shorter — and none was sent for
     * that end date yet. Each contract in its own transaction under the lock, publishing a
     * [ContractRenewalReminderEvent] once the end date is marked reminded. Returns how many contracts were reminded.
     */
    fun remindDue(): Int {
        val now = Date(clock.millis())
        val ids = dao.findIdsToRemind(
            signed = ContractStatus.SIGNED,
            now = now,
            horizon = Date(now.time + REMINDER_HORIZON_MILLIS),
            page = PageRequest.of(0, BATCH_SIZE),
        )
        return ids.count { id ->
            try {
                tx.execute { remind(id) } == true
            } catch (ex: Exception) {
                LOGGER.warn("Contract#$id - Unable to remind", ex)
                false
            }
        }
    }

    /**
     * Reminds one contract's customer and agent for its current end date, locked like a signature. False when nothing
     * was sent: not signed, auto-renewal off, no end date or past it, mandate ended, already reminded for that end
     * date, or not due yet. Marks the end date reminded before publishing the event.
     */
    private fun remind(id: String): Boolean {
        val contract = dao.findByIdForUpdate(id) ?: return false
        val now = Date(clock.millis())
        if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal) {
            return false
        }
        val end = contract.validUntil ?: return false
        if (!end.after(now) || contract.renewalReminderFor == end || mandateStatus.isEnded(id)) {
            return false
        }

        val zone = ZoneId.of(tenantService.findById(TenantContext.get()!!).timeZone)
        val termStart = findRenewals(contract).lastOrNull()?.renewedAt ?: contract.validFrom ?: end
        val thirtyBefore = Date.from(end.toInstant().atZone(zone).minusDays(REMINDER_DAYS).toInstant())
        val due = if (termStart.after(thirtyBefore)) termStart else thirtyBefore
        if (now.before(due)) {
            return false
        }

        dao.save(contract.copy(renewalReminderFor = end))
        eventPublisher.publishEvent(
            ContractRenewalReminderEvent(
                contractId = id,
                tenantId = TenantContext.get()!!,
                validUntil = end,
            )
        )
        return true
    }

    /**
     * E-mails the customer and the agent the reminder due for [validUntil]: one copy per distinct signing-party
     * address and one to the contract's non-signing Agent party when the contract has a mandate. Returns 0 without
     * sending when the contract stopped, was cancelled or renewed since the reminder committed. One party's failure
     * is logged and doesn't stop the others. Called by `ContractEventListener` with `TenantContext` set.
     */
    @Transactional
    fun sendRenewalReminderEmails(contractId: String, validUntil: Date): Int {
        val contract = findById(contractId)
        if (contract.status != ContractStatus.SIGNED || !contract.autoRenewal || contract.validUntil != validUntil) {
            return 0 // Stopped, cancelled or renewed since the reminder committed
        }
        val parties = partyDao.findByContract(contract)
        val mandateId = mandateStatus.mandateId(contractId)
        val customerParty = parties.find { party -> party.signatureRequired && party.signed }
        var sent = 0
        parties.filter { party -> party.signatureRequired && party.signed }
            .distinctBy { party -> party.legalEmail.lowercase() }
            .forEach { party ->
                try {
                    reminderMailet.sendToCustomer(contract, party)
                    sent++
                } catch (ex: Exception) {
                    LOGGER.warn("Contract#$contractId - Unable to send the reminder e-mail to party#${party.id}", ex)
                }
            }
        val agentParty = parties.find { party -> party.role == ContractPartyRole.AGENT && !party.signatureRequired }
        if (agentParty != null && mandateId != null) {
            try {
                reminderMailet.sendToAgent(contract, agentParty, customerParty, mandateId)
                sent++
            } catch (ex: Exception) {
                LOGGER.warn("Contract#$contractId - Unable to send the reminder e-mail to party#${agentParty.id}", ex)
            }
        }
        return sent
    }

    /**
     * Expires the contracts not signed by all their parties before their deadline, and the signed ones past their end
     * date. Each one in its own transaction, so one failing contract doesn't roll back the others. Returns how many
     * expired.
     */
    fun expireDue(): Int {
        val ids = dao.findIdsToExpire(
            pending = ContractStatus.PENDING_SIGNATURE,
            signed = ContractStatus.SIGNED,
            now = Date(clock.millis()),
            page = PageRequest.of(0, BATCH_SIZE),
        )
        return ids.count { id ->
            try {
                tx.execute { expire(id) } == true
            } catch (ex: Exception) {
                LOGGER.warn("Contract#$id - Unable to expire", ex)
                false
            }
        }
    }

    /** The SIGNED contracts without signed PDF, signed between [from] (included) and [to], oldest signature first. */
    fun findIdsWithoutSignedContent(from: Date, to: Date): List<String> =
        dao.findIdsWithoutSignedContent(
            signed = ContractStatus.SIGNED,
            from = from,
            to = to,
            page = PageRequest.of(0, BATCH_SIZE),
        )

    /**
     * Expires a contract, locked like a signature so that it can't expire while its last party signs it. Checked
     * again once locked: false if it was signed (or its signature requested again) in the meantime. Publishes a
     * [ContractExpiredEvent].
     */
    private fun expire(id: String): Boolean {
        val contract = dao.findByIdForUpdate(id) ?: return false
        val now = Date(clock.millis())
        val due = isSignatureLate(contract, now) ||
            (contract.status == ContractStatus.SIGNED && contract.validUntil?.before(now) == true && !renews(contract))
        if (!due) {
            return false
        }

        dao.save(contract.copy(status = ContractStatus.EXPIRED))
        eventPublisher.publishEvent(ContractExpiredEvent(contractId = id, tenantId = TenantContext.get()!!))
        return true
    }

    /**
     * Every write of a contract locks it first (content, request for signature, signature, expiry, cancellation), so that they're
     * serialized: each one checks the status the previous one left, rather than failing on its version. Public for
     * the mandate's writes that also change its contract: they lock the contract before the mandate, in the order of
     * a signature (`sign`, then `MandateService.onContractSigned`), so that they can't deadlock with it.
     */
    fun findByIdForUpdate(id: String): ContractEntity {
        return dao.findByIdForUpdate(id)
            ?: throw NotFoundException(error = Error(code = ErrorCode.CONTRACT_NOT_FOUND))
    }

    // Only a DRAFT or PENDING_SIGNATURE contract can still change
    private fun ensureNotClosed(contract: ContractEntity) {
        when (contract.status) {
            ContractStatus.EXPIRED -> throw ConflictException(Error(code = ErrorCode.CONTRACT_EXPIRED))
            ContractStatus.CANCELLED -> throw ConflictException(Error(code = ErrorCode.CONTRACT_CANCELLED))
            ContractStatus.SIGNED -> throw ConflictException(Error(code = ErrorCode.CONTRACT_ALREADY_SIGNED))
            ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE -> {}
            else -> throw ConflictException(Error(code = ErrorCode.CONTRACT_NOT_PENDING))
        }
    }

    // The signature's evidence: a real address (no DNS lookup). Its length is checked by SignContractRequest's @Size
    private fun validate(request: SignContractRequest) {
        val ipAddress = request.ipAddress
        if (ipAddress != null && !InetAddressValidator.getInstance().isValid(ipAddress)) {
            throw invalidParameter("ipAddress", ipAddress)
        }
    }

    private fun isSignatureLate(contract: ContractEntity, now: Date): Boolean =
        contract.status == ContractStatus.PENDING_SIGNATURE && contract.signatureDeadline?.before(now) == true

    // A mandate contract states its rate; a lease agreement has none (a rate sent with it is validated, then dropped)
    private fun normalizeCommission(type: ContractType, commissionRate: Double?): BigDecimal? {
        val rate = CommissionRates.of(commissionRate)
        return if (type in MANDATE_TYPES) rate ?: throw invalidParameter("commissionRate", "null") else null
    }

    private fun invalidParameter(name: String, value: String): BadRequestException {
        return BadRequestException(
            error = Error(
                code = ErrorCode.HTTP_INVALID_PARAMETER,
                parameter = Parameter(
                    name = name,
                    type = ParameterType.PARAMETER_TYPE_PAYLOAD,
                    value = value,
                ),
            )
        )
    }
}
