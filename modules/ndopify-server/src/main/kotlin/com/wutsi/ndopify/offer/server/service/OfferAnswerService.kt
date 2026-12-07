package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureCheck
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferAnsweredEvent
import com.wutsi.ndopify.offer.server.event.OfferAnsweredOutcome
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.offer.server.mapper.OfferMapper
import com.wutsi.ndopify.platform.qrcode.QrCodes
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.refdata.server.service.TenantService
import jakarta.transaction.Transactional
import org.apache.commons.validator.routines.InetAddressValidator
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.io.ByteArrayInputStream
import java.time.Clock
import java.util.Date
import java.util.UUID

/**
 * The two customers' side of an offer, behind its random link, each answering once. The buyer reads it from the send
 * on, then signs or refuses it; the owner reads it once it was transmitted to him (`transmittedAt`), or when a relayed
 * refusal closed it, then approves or refuses it. Every answer is one [OfferSignatureEntity] with its evidence (when,
 * from which IP address and browser, as which party, legal name and e-mail); a signature also gets a random salt, its
 * [OfferHasher.signatureHash] and the QR code of its public check page, stored as
 * `offer/{number}-{random token}-signature-buyer.png` or `...-signature-owner.png` (the storage is public: the name is
 * never guessable from the number alone). Only the buyer ([OfferAccessService.ensureIsBuyer]) or the owner
 * ([OfferAccessService.ensureIsOwner]) answers: no admin bypass, nobody answers on another's behalf.
 *
 * Sign, refuse and refuse-by-owner lock the offer by its link ([OfferRepository.findByLinkIdForUpdate]) before reading
 * it, and re-check its status and content hash under that lock (the buyer's answer also re-checks its deadline), so a
 * double tap, another tab, a withdrawal, a relay or the expiry job racing them end in exactly one outcome. The owner's
 * approval reads the offer unlocked first (for the 404 / 403 / 409 order), then hands the acceptance to
 * [OfferAcceptanceService] in the same transaction: that service locks the two mandates by ascending id, then the offer,
 * and re-checks the status under the offer lock; the content hash needs no second check because it is frozen at sending
 * and never changes after, so the pre-lock comparison is the value the signature is built on. Both mandates go under
 * offer, or nothing does. Every closing publishes [OfferAnsweredEvent], whose listener has [notifyAnswered] tell the
 * agent(s) once. The evidence is never logged and never leaves the server: errors name a parameter, never its value.
 */
@Service
class OfferAnswerService(
    private val dao: OfferRepository,
    private val signatureDao: OfferSignatureRepository,
    private val offerService: OfferService,
    private val acceptance: OfferAcceptanceService,
    private val handoff: OfferHandoffService,
    private val access: OfferAccessService,
    private val mapper: OfferMapper,
    private val tenantService: TenantService,
    private val storageProvider: StorageServiceProvider,
    private val eventPublisher: ApplicationEventPublisher,
    private val notifier: OfferAnsweredNotifier,
    private val tx: TransactionTemplate,
    private val clock: Clock,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferAnswerService::class.java)
        const val BATCH_SIZE = 100
        const val MAX_IP_ADDRESS_LENGTH = 45
        const val MAX_USER_AGENT_LENGTH = 1024
        const val MAX_COMMENT_LENGTH = 500
        const val MAX_OWNER_COMMENT_LENGTH = 1000
    }

    /**
     * The offer behind the link, as frozen when it was sent: its terms, the snapshot of its documents (never their ids),
     * the buyer's name, its [Offer.contentHash] — which the answer sends back — and the caller's own answers.
     * [Offer.callerRole] is the caller's side, from its e-signature party ([OfferAccessService.ensureIsParty]): the
     * buyer reads from the send on and sees only his own (buyer) answers; the owner reads it once it was transmitted to
     * him (`transmittedAt`) or when a relayed refusal closed it (`OWNER_REFUSED`), and sees both sides'. A never-transmitted
     * offer closed by an acceptance stays hidden from its owner. A late offer ([OfferStatuses.isLate]) reads `EXPIRED`
     * for the buyer, and for the owner past his deadline, before the expiry job runs. Errors, in order: 404
     * [ErrorCode.OFFER_NOT_FOUND] (an unknown link, a
     * DRAFT, another tenant's), 401 without a token, 403 [ErrorCode.OFFER_ACCESS_DENIED] (anyone but the buyer or the
     * owner from the e-signature portal, or the owner before the offer reached him).
     */
    @Transactional
    fun findByLink(linkId: String): Offer {
        val offer = dao.findByLinkId(linkId)?.takeIf { it.status != OfferStatus.DRAFT } ?: throw notFound()
        val party = access.ensureIsParty(offer)
        if (party.role == OfferSignatureRole.OWNER && !ownerMayRead(offer)) {
            throw accessDenied()
        }
        // The buyer never sees the owner's identity nor his answer's words: only the owner's read carries both sides
        val signatures = offerService.signatures(offer).filter { signature ->
            party.role == OfferSignatureRole.OWNER || signature.role == OfferSignatureRole.BUYER
        }
        return mapper.toOffer(
            entity = offer,
            documents = offerService.documents(offer, offer.mandate),
            withDocumentIds = false,
            customerName = offerService.customerName(offer.mandate),
            signatures = signatures,
            contentHash = offer.contentHash,
            callerRole = party.role,
        )
    }

    /**
     * The buyer signs: the offer becomes `BUYER_SIGNED`, [OfferAnsweredEvent] ([OfferAnswerOutcome.SIGNED]) is
     * published, and the signature forwards it to the listing's agent ([OfferHandoffService.autoForward]) when the
     * handoff checks pass. A failed check leaves the signature and the `BUYER_SIGNED` state, so the buyer is never
     * refused because of the agents' side; A forwards it by hand. Errors, in order: 400 [ErrorCode.HTTP_INVALID_PARAMETER] on `ipAddress` (not an IPv4 / IPv6 address,
     * or over 45 characters), `userAgent` (over 1 024) and `contentHash` (empty); 404 [ErrorCode.OFFER_NOT_FOUND]
     * (unknown link, DRAFT, another tenant's); 401 without a token; 403 [ErrorCode.OFFER_ACCESS_DENIED] (anyone but the
     * buyer from the e-signature portal); then under the lock 409 [ErrorCode.OFFER_NOT_AWAITING_BUYER] (already
     * answered, withdrawn or expired), 409 [ErrorCode.OFFER_EXPIRED] (past its deadline, the job not run yet), 409
     * [ErrorCode.OFFER_CONTENT_MISMATCH] (`contentHash`, case-insensitive, isn't the offer's: not what he was shown).
     * Nothing is written nor published on a refusal.
     */
    @Transactional
    fun sign(linkId: String, request: SignOfferRequest) {
        validate(request.ipAddress, request.userAgent, request.contentHash)
        val (offer, customer, now) = lockAnswerable(linkId, request.contentHash)

        val party = customer.party
        val evidence = OfferSignatureEntity(
            offerId = offer.id!!,
            role = OfferSignatureRole.BUYER,
            decision = OfferSignatureDecision.SIGNED,
            partyId = party.id ?: -1,
            legalName = party.fullName(),
            legalEmail = party.email,
            decidedAt = now,
            ipAddress = request.ipAddress,
            userAgent = request.userAgent,
            signatureSalt = ContractHasher.newSalt(),
        )
        val hash = OfferHasher.signatureHash(evidence, offer)
        signatureDao.save(evidence.copy(signatureHash = hash, qrCodeUrl = storeQrCode(offer, hash, "buyer")))
        val signed = close(offer, OfferStatus.BUYER_SIGNED, OfferAnswerOutcome.SIGNED, now)
        handoff.autoForward(signed, now)
    }

    /**
     * The buyer refuses, with his optional *Précisions* (trimmed, blank = none): the offer becomes `BUYER_REFUSED`,
     * closed for good, and [OfferAnsweredEvent] ([OfferAnswerOutcome.REFUSED]) is published. A refusal has no hash nor
     * QR code. Errors: as [sign], with a 400 [ErrorCode.HTTP_INVALID_PARAMETER] on `comment` (over 500 characters)
     * after the `contentHash` one.
     */
    @Transactional
    fun refuse(linkId: String, request: RefuseOfferRequest) {
        validate(request.ipAddress, request.userAgent, request.contentHash)
        val comment = request.comment?.trim()?.ifEmpty { null }
        if ((comment?.length ?: 0) > MAX_COMMENT_LENGTH) {
            throw invalid("comment")
        }
        val (offer, customer, now) = lockAnswerable(linkId, request.contentHash)

        val party = customer.party
        signatureDao.save(
            OfferSignatureEntity(
                offerId = offer.id!!,
                role = OfferSignatureRole.BUYER,
                decision = OfferSignatureDecision.REFUSED,
                partyId = party.id ?: -1,
                legalName = party.fullName(),
                legalEmail = party.email,
                decidedAt = now,
                ipAddress = request.ipAddress,
                userAgent = request.userAgent,
                comment = comment,
            )
        )
        close(offer, OfferStatus.BUYER_REFUSED, OfferAnswerOutcome.REFUSED, now)
    }

    /**
     * The owner approves the offer transmitted to him: his own `SIGNED` row with the portal's evidence, a salt, its
     * [OfferHasher.signatureHash] over the frozen content and the QR code of its public check page
     * (`offer/{number}-{token}-signature-owner.png`), then [OfferAcceptanceService.accept] — the offer `OWNER_APPROVED`
     * (no `closedAt`), both mandates `UNDER_OFFER`, the competing offers closed — and [OfferAnsweredEvent]
     * ([OfferOwnerOutcome.OWNER_APPROVED]). Errors, in order: 400 [ErrorCode.HTTP_INVALID_PARAMETER] on `ipAddress`,
     * `userAgent` and `contentHash` (as [sign]); 404 [ErrorCode.OFFER_NOT_FOUND]; 401 without a token; 403
     * [ErrorCode.OFFER_ACCESS_DENIED] (anyone but the listing mandate's customer from the e-signature portal); 409
     * [ErrorCode.OFFER_NOT_WITH_OWNER] (not transmitted, already answered, or relayed meanwhile); 409
     * [ErrorCode.OFFER_CONTENT_MISMATCH]; under the locks 409 [ErrorCode.MANDATE_NOT_APPROVED] (either mandate left
     * `APPROVED`: nothing is written then, the signature row included) and 409 [ErrorCode.OFFER_EXPIRED] (past his
     * deadline: nothing is written). A second approve is a 409.
     */
    @Transactional
    fun approve(linkId: String, request: SignOfferRequest) {
        validate(request.ipAddress, request.userAgent, request.contentHash)
        val offer = dao.findByLinkId(linkId)?.takeIf { it.status != OfferStatus.DRAFT } ?: throw notFound()
        val owner = access.ensureIsOwner(offer)
        if (offer.status != OfferStatus.WITH_OWNER) {
            throw conflict(ErrorCode.OFFER_NOT_WITH_OWNER)
        }
        checkContent(offer, request.contentHash)
        val now = toSeconds(clock.millis())

        // Locking the mandates first, then the offer, is what makes two racing approvals serialize (see the service)
        val accepted = acceptance.accept(offer, now)

        val party = owner.party
        val evidence = OfferSignatureEntity(
            offerId = accepted.id!!,
            role = OfferSignatureRole.OWNER,
            decision = OfferSignatureDecision.SIGNED,
            partyId = party.id ?: -1,
            legalName = party.fullName(),
            legalEmail = party.email,
            decidedAt = now,
            ipAddress = request.ipAddress,
            userAgent = request.userAgent,
            signatureSalt = ContractHasher.newSalt(),
        )
        val hash = OfferHasher.signatureHash(evidence, accepted)
        signatureDao.save(evidence.copy(signatureHash = hash, qrCodeUrl = storeQrCode(accepted, hash, "owner")))
        eventPublisher.publishEvent(
            OfferAnsweredEvent(
                offerId = accepted.id!!,
                tenantId = accepted.tenantId!!,
                outcome = OfferOwnerOutcome.OWNER_APPROVED,
            )
        )
    }

    /**
     * The owner refuses the offer transmitted to him, with his reason and optional *Précisions* (trimmed, blank = none):
     * his own `REFUSED` row (reason and comment, no hash, salt nor QR code), the offer `OWNER_REFUSED` with `closedAt`,
     * and [OfferAnsweredEvent] ([OfferOwnerOutcome.OWNER_REFUSED]). The mandates are untouched. Errors, in order: 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `ipAddress`, `userAgent`, `contentHash`, `reason`
     * ([OfferRefusalReason.UNKNOWN]) and `comment` (over 1 000); 404 [ErrorCode.OFFER_NOT_FOUND]; 401; 403
     * [ErrorCode.OFFER_ACCESS_DENIED] (anyone but the listing mandate's customer from the e-signature portal); under the
     * lock 409 [ErrorCode.OFFER_NOT_WITH_OWNER], 409 [ErrorCode.OFFER_EXPIRED] (past his deadline) and 409
     * [ErrorCode.OFFER_CONTENT_MISMATCH]. A second refusal is a 409.
     */
    @Transactional
    fun refuseByOwner(linkId: String, request: OwnerRefuseOfferRequest) {
        validate(request.ipAddress, request.userAgent, request.contentHash)
        if (request.reason == OfferRefusalReason.UNKNOWN) {
            throw invalid("reason")
        }
        val comment = request.comment?.trim()?.ifEmpty { null }
        if ((comment?.length ?: 0) > MAX_OWNER_COMMENT_LENGTH) {
            throw invalid("comment")
        }

        val offer = dao.findByLinkIdForUpdate(linkId)?.takeIf { it.status != OfferStatus.DRAFT } ?: throw notFound()
        val owner = access.ensureIsOwner(offer)
        if (offer.status != OfferStatus.WITH_OWNER) {
            throw conflict(ErrorCode.OFFER_NOT_WITH_OWNER)
        }
        if (OfferStatuses.isLate(offer, Date(clock.millis()))) {
            throw conflict(ErrorCode.OFFER_EXPIRED)
        }
        checkContent(offer, request.contentHash)
        val now = toSeconds(clock.millis())

        val party = owner.party
        signatureDao.save(
            OfferSignatureEntity(
                offerId = offer.id!!,
                role = OfferSignatureRole.OWNER,
                decision = OfferSignatureDecision.REFUSED,
                partyId = party.id ?: -1,
                legalName = party.fullName(),
                legalEmail = party.email,
                decidedAt = now,
                ipAddress = request.ipAddress,
                userAgent = request.userAgent,
                reason = request.reason,
                comment = comment,
            )
        )
        val closed = dao.save(
            offer.copy(
                status = OfferStatus.OWNER_REFUSED,
                closedAt = now,
                modifiedAt = now,
            )
        )
        eventPublisher.publishEvent(
            OfferAnsweredEvent(
                offerId = closed.id!!,
                tenantId = closed.tenantId!!,
                outcome = OfferOwnerOutcome.OWNER_REFUSED,
            )
        )
    }

    /**
     * The public check of a signature its QR code opens, without a token: the offer's number, the signer and when.
     * 404 [ErrorCode.OFFER_SIGNATURE_NOT_FOUND] for an unknown offer or hash, another tenant's, or a refusal.
     */
    @Transactional
    fun findSignature(offerId: Long, hash: String): OfferSignatureCheck {
        val offer = dao.findById(offerId).orElse(null)
        val signature = offer?.let { signatureDao.findByOfferIdAndSignatureHash(offerId, hash.trim().lowercase()) }
        if (offer == null || signature == null || signature.decision != OfferSignatureDecision.SIGNED) {
            throw NotFoundException(Error(code = ErrorCode.OFFER_SIGNATURE_NOT_FOUND))
        }
        return mapper.toSignatureCheck(offer, signature)
    }

    /**
     * The expiry job's run for the current tenant: every `AWAITING_BUYER` offer past its deadline and every
     * `WITH_OWNER` one past the owner's, oldest first, [BATCH_SIZE] per stage per run, each [expire]d in its own
     * transaction — one failing is logged (its id only) and the others go on. Returns how many expired.
     */
    fun expireDue(): Int {
        val now = now()
        val page = PageRequest.of(0, BATCH_SIZE)
        val ids = dao.findIdsByStatusAndDeadlineBefore(OfferStatus.AWAITING_BUYER, now, page) +
            dao.findIdsByStatusAndOwnerDeadlineBefore(OfferStatus.WITH_OWNER, now, page)
        return ids.count { id ->
            try {
                tx.execute { expire(id) } == true
            } catch (ex: Exception) {
                LOGGER.warn("Offer#$id - Unable to expire", ex)
                false
            }
        }
    }

    /**
     * Expires one offer: locked first ([OfferRepository.findByIdForUpdate]), then re-checked, so that an offer signed,
     * refused, relayed or withdrawn since the job read it is left alone. A late `AWAITING_BUYER` offer becomes
     * `EXPIRED` with its `expiredAt` and publishes [OfferAnswerOutcome.EXPIRED]; a late `WITH_OWNER` one becomes
     * `EXPIRED` and publishes [OfferOwnerOutcome.OWNER_EXPIRED]. Returns false for anything else (unknown, another
     * status, before the side's deadline). The customers are not e-mailed; the agents are told by the notifier.
     */
    @Transactional
    fun expire(id: Long): Boolean {
        val offer = dao.findByIdForUpdate(id) ?: return false
        val now = now()
        if (!OfferStatuses.isLate(offer, now)) {
            return false
        }
        val outcome = if (offer.status == OfferStatus.WITH_OWNER) {
            OfferOwnerOutcome.OWNER_EXPIRED
        } else {
            OfferAnswerOutcome.EXPIRED
        }
        close(offer, OfferStatus.EXPIRED, outcome, toSeconds(now.time))
        return true
    }

    /**
     * Tells the agent(s) how the offer was answered, once the closing is committed ([OfferAnsweredNotifier]): the
     * buyer's outcome to A, the owner's to A and B (once when they are the same agent), a relayed refusal to A only.
     * Returns whether someone was told: nothing for an unknown offer nor a buyer outcome on a mandate without agent.
     * Called with `TenantContext` set.
     */
    @Transactional
    fun notifyAnswered(offerId: Long, outcome: OfferAnsweredOutcome, relayed: Boolean = false): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        return notifier.send(offer, outcome, relayed)
    }

    private data class Answerable(val offer: OfferEntity, val customer: CustomerEntity, val now: Date)

    // Locked before it is read in this transaction, then re-checked under the lock
    private fun lockAnswerable(linkId: String, contentHash: String): Answerable {
        val offer = dao.findByLinkIdForUpdate(linkId)?.takeIf { it.status != OfferStatus.DRAFT } ?: throw notFound()
        val customer = access.ensureIsBuyer(offer)
        if (offer.status != OfferStatus.AWAITING_BUYER) {
            throw conflict(ErrorCode.OFFER_NOT_AWAITING_BUYER)
        }
        val now = now()
        if (OfferStatuses.isLate(offer, now)) {
            throw conflict(ErrorCode.OFFER_EXPIRED)
        }
        checkContent(offer, contentHash)
        // To the second, as stored (DATETIME): the signature's hash must be recomputable from the stored row
        return Answerable(offer, customer, toSeconds(now.time))
    }

    private fun checkContent(offer: OfferEntity, contentHash: String) {
        val frozen = offer.contentHash
        if (frozen == null || !frozen.equals(contentHash.trim(), ignoreCase = true)) {
            throw conflict(ErrorCode.OFFER_CONTENT_MISMATCH)
        }
    }

    // The owner reads an offer once it reached him: transmitted, or a refusal relayed on his behalf. A never-transmitted
    // offer that another acceptance closed is not his to see.
    private fun ownerMayRead(offer: OfferEntity): Boolean =
        offer.transmittedAt != null || offer.status == OfferStatus.OWNER_REFUSED

    private fun close(offer: OfferEntity, status: OfferStatus, outcome: OfferAnsweredOutcome, now: Date): OfferEntity {
        val closed = dao.save(
            offer.copy(
                status = status,
                expiredAt = if (status == OfferStatus.EXPIRED) now else offer.expiredAt,
                modifiedAt = now,
            )
        )
        eventPublisher.publishEvent(
            OfferAnsweredEvent(offerId = closed.id!!, tenantId = closed.tenantId!!, outcome = outcome)
        )
        return closed
    }

    // The QR code of the public check page; none without a portal to check on
    private fun storeQrCode(offer: OfferEntity, hash: String, role: String): String? {
        val portalUrl = tenantService.findById(offer.tenantId ?: -1).eSignaturePortalUrl
        val verifyUrl = mapper.verifyUrl(portalUrl, offer.id ?: -1, hash) ?: return null
        val storage = storageProvider.get()
        val token = UUID.randomUUID().toString().replace("-", "")
        val path = "offer/${offer.number}-$token-signature-$role.png"
        storage.store(path, ByteArrayInputStream(QrCodes.png(verifyUrl)), "image/png")
        return storage.publicUrl(path).toString()
    }

    private fun validate(ipAddress: String, userAgent: String?, contentHash: String) {
        if (ipAddress.length > MAX_IP_ADDRESS_LENGTH || !InetAddressValidator.getInstance().isValid(ipAddress)) {
            throw invalid("ipAddress")
        }
        if ((userAgent?.length ?: 0) > MAX_USER_AGENT_LENGTH) {
            throw invalid("userAgent")
        }
        if (contentHash.isBlank()) {
            throw invalid("contentHash")
        }
    }

    private fun now(): Date = Date(clock.millis())

    // To the second, as stored (DATETIME): a signature's hash must be recomputable from the stored row
    private fun toSeconds(millis: Long): Date = Date(millis / 1000 * 1000)

    private fun notFound(): NotFoundException = NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))

    private fun conflict(code: String): ConflictException = ConflictException(Error(code = code))

    private fun accessDenied(): ForbiddenException = ForbiddenException(Error(code = ErrorCode.OFFER_ACCESS_DENIED))

    // The parameter's name only, never its value: an IP address, a browser string or a comment
    private fun invalid(name: String): BadRequestException = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        )
    )
}
