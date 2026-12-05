package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignatureCheck
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferAnsweredEvent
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
 * The buyer's side of an offer sent to him, behind its random link: he reads it, then signs or refuses it, once. Each
 * answer is one [OfferSignatureEntity] with its evidence (when, from which IP address and browser, as which party,
 * legal name and e-mail); a signature also gets a random salt, its [OfferHasher.signatureHash] and the QR code of its
 * public check page, stored as `offer/{number}-{random token}-signature-buyer.png` (the storage is public: the name
 * is never guessable from the number alone). Only the buyer answers ([OfferAccessService.ensureIsBuyer]): no admin
 * bypass, nobody answers on another's behalf.
 *
 * Sign and refuse lock the offer by its link ([OfferRepository.findByLinkIdForUpdate]) before reading it, and re-check
 * its status and deadline under that lock, so a double tap, another tab, a withdrawal or the expiry job racing them
 * end in exactly one outcome. The expiry ([expire]) closes, under the same lock, the offers the buyer let lapse; every
 * closing publishes [OfferAnsweredEvent], whose listener has [notifyAnswered] tell the agent once. The evidence is never logged and never leaves the server: errors name a parameter, never
 * its value.
 */
@Service
class OfferAnswerService(
    private val dao: OfferRepository,
    private val signatureDao: OfferSignatureRepository,
    private val offerService: OfferService,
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
    }

    /**
     * The offer behind the buyer's link, as frozen when it was sent: its terms, the snapshot of its documents (never
     * their ids), the buyer's name, its [Offer.contentHash] — which his sign or refuse sends back — and his answers. An
     * offer still awaiting him past its deadline reads `EXPIRED`, before the expiry job runs. Errors, in order: 404
     * [ErrorCode.OFFER_NOT_FOUND] (an unknown link, a DRAFT, another tenant's), 401 without a token, 403
     * [ErrorCode.OFFER_ACCESS_DENIED] (anyone but the buyer from the e-signature portal).
     */
    @Transactional
    fun findByLink(linkId: String): Offer {
        val offer = dao.findByLinkId(linkId)?.takeIf { it.status != OfferStatus.DRAFT } ?: throw notFound()
        val customer = access.ensureIsBuyer(offer)
        val status = if (isLate(offer, now())) OfferStatus.EXPIRED else offer.status
        return mapper.toOffer(
            entity = offer,
            documents = offerService.documents(offer, offer.mandate),
            withDocumentIds = false,
            customerName = customer.party.fullName(),
            signatures = offerService.signatures(offer),
            contentHash = offer.contentHash,
        ).copy(status = status)
    }

    /**
     * The buyer signs: the offer becomes `BUYER_SIGNED` and [OfferAnsweredEvent] ([OfferAnswerOutcome.SIGNED]) is
     * published. Errors, in order: 400 [ErrorCode.HTTP_INVALID_PARAMETER] on `ipAddress` (not an IPv4 / IPv6 address,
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
        signatureDao.save(evidence.copy(signatureHash = hash, qrCodeUrl = storeQrCode(offer, hash)))
        close(offer, OfferStatus.BUYER_SIGNED, OfferAnswerOutcome.SIGNED, now)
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
     * The expiry job's run for the current tenant: every `AWAITING_BUYER` offer past its deadline, oldest first,
     * [BATCH_SIZE] per run, each [expire]d in its own transaction — one failing is logged (its id only) and the others
     * go on. Returns how many expired.
     */
    fun expireDue(): Int {
        val ids = dao.findIdsByStatusAndDeadlineBefore(
            status = OfferStatus.AWAITING_BUYER,
            now = now(),
            page = PageRequest.of(0, BATCH_SIZE),
        )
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
     * refused or withdrawn since the job read it is left alone. An `AWAITING_BUYER` offer past its deadline becomes
     * `EXPIRED` with its `expiredAt`, and [OfferAnsweredEvent] ([OfferAnswerOutcome.EXPIRED]) is published; returns
     * false for anything else (unknown, another status, before its deadline). The buyer is not e-mailed.
     */
    @Transactional
    fun expire(id: Long): Boolean {
        val offer = dao.findByIdForUpdate(id) ?: return false
        val now = now()
        if (!isLate(offer, now)) {
            return false
        }
        close(offer, OfferStatus.EXPIRED, OfferAnswerOutcome.EXPIRED, Date(now.time / 1000 * 1000))
        return true
    }

    /**
     * Tells the offer's agent how its buyer answered, once the closing is committed ([OfferAnsweredNotifier]). Returns
     * whether someone was told: nothing for an unknown offer nor a mandate without agent. Called with `TenantContext`
     * set.
     */
    @Transactional
    fun notifyAnswered(offerId: Long, outcome: OfferAnswerOutcome): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        return notifier.send(offer, outcome)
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
        if (isLate(offer, now)) {
            throw conflict(ErrorCode.OFFER_EXPIRED)
        }
        val frozen = offer.contentHash
        if (frozen == null || !frozen.equals(contentHash.trim(), ignoreCase = true)) {
            throw conflict(ErrorCode.OFFER_CONTENT_MISMATCH)
        }
        // To the second, as stored (DATETIME): the signature's hash must be recomputable from the stored row
        return Answerable(offer, customer, Date(now.time / 1000 * 1000))
    }

    private fun close(offer: OfferEntity, status: OfferStatus, outcome: OfferAnswerOutcome, now: Date) {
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
    }

    // The QR code of the public check page; none without a portal to check on
    private fun storeQrCode(offer: OfferEntity, hash: String): String? {
        val portalUrl = tenantService.findById(offer.tenantId ?: -1).eSignaturePortalUrl
        val verifyUrl = mapper.verifyUrl(portalUrl, offer.id ?: -1, hash) ?: return null
        val storage = storageProvider.get()
        val token = UUID.randomUUID().toString().replace("-", "")
        val path = "offer/${offer.number}-$token-signature-buyer.png"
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

    private fun isLate(offer: OfferEntity, now: Date): Boolean =
        offer.status == OfferStatus.AWAITING_BUYER && offer.deadline?.before(now) == true

    private fun now(): Date = Date(clock.millis())

    private fun notFound(): NotFoundException = NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))

    private fun conflict(code: String): ConflictException = ConflictException(Error(code = code))

    // The parameter's name only, never its value: an IP address, a browser string or a comment
    private fun invalid(name: String): BadRequestException = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        )
    )
}
