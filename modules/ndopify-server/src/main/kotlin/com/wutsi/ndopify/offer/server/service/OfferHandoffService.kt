package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.contract.server.service.ContractSignerService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.ForwardOfferRequest
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.RelayOfferRefusalRequest
import com.wutsi.ndopify.offer.dto.TransmitOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.event.OfferAnsweredEvent
import com.wutsi.ndopify.offer.server.event.OfferHandedOffEvent
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.offer.server.event.OfferTransmittedEvent
import com.wutsi.ndopify.offer.server.mail.OfferTransmittedMailet
import jakarta.transaction.Transactional
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.Date

/**
 * The offer's handoff: the buyer's signature transmits the offer to the owner ([autoTransmit]), and the listing's
 * agent (B) follows the answer; B's manual transmit ([transmit]) remains the fallback when a handoff check prevented
 * the automatic one, after A forwards the offer to him ([forward]). B may also relay the refusal the owner gave on
 * the phone ([relayRefusal]). Own inventory is not a special case: the signature transmits the offer to the owner
 * like any other, and A may relay a refusal but never approve for the owner.
 *
 * Nothing is written on a refusal. Every transition locks the offer first ([OfferRepository.findByIdForUpdate]), so
 * two handoffs of one offer run one after the other and the second sees the first. The listing mandate is loaded after
 * that lock, the #515 `OfferSendService` pattern: the offer's own row is the one that must not be read stale.
 */
@Service
class OfferHandoffService(
    private val dao: OfferRepository,
    private val signatureDao: OfferSignatureRepository,
    private val mandateService: MandateService,
    private val access: OfferAccessService,
    private val customerService: CustomerService,
    private val signerService: ContractSignerService,
    private val notifier: OfferHandoffNotifier,
    private val mailet: OfferTransmittedMailet,
    private val eventPublisher: ApplicationEventPublisher,
    private val clock: Clock,
    @param:Value("\${ndopify.offer.owner.ttl-days}") private val ownerTtlDays: Long,
) {
    companion object {
        const val MAX_COMMENT_LENGTH = 1000

        /** The offer is over once the owner answered (or closed another way): B can no longer relay a refusal. */
        private val RELAYABLE = setOf(OfferStatus.WITH_AGENT, OfferStatus.WITH_OWNER)
    }

    /**
     * The buyer's signature transmits the offer to the owner, in the signature's transaction: it becomes `WITH_OWNER`
     * with its `transmittedAt` and the owner's deadline, the owner's `e-signature` access is granted, and
     * [OfferTransmittedEvent] (the owner's e-mail) plus [OfferHandedOffEvent] (`toOwner = true`, B's follow-up
     * notification) are published when it commits. Own inventory included: A, the listing's agent too, follows the
     * owner's answer and never approves for him. Returns false and writes nothing when a handoff check fails
     * ([handoffError]): the signature is recorded and the offer stays `BUYER_SIGNED`, A forwarding it by hand
     * ([forward]) to B, who transmits it ([transmit]).
     */
    @Transactional
    fun autoTransmit(offer: OfferEntity, now: Date): Boolean {
        if (handoffError(offer) != null) {
            return false
        }
        val listingMandate = mandateService.findById(offer.listing.mandate.id ?: -1)
        val saved = transmitToOwner(offer, listingMandate, now)
        eventPublisher.publishEvent(
            OfferHandedOffEvent(offerId = saved.id!!, tenantId = saved.tenantId!!, toOwner = true)
        )
        return true
    }

    /**
     * A forwards the buyer-signed offer to B, the fallback when the signature's automatic forward failed: `WITH_AGENT`
     * with its `forwardedAt` and [OfferHandedOffEvent]. Own inventory included, with no collapse to the owner. Errors,
     * in order: 404 [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the search agent only, never an admin), 409
     * [ErrorCode.OFFER_NOT_BUYER_SIGNED], 409 [ErrorCode.OFFER_VERSION_CONFLICT] (a stale `version`), 409
     * [ErrorCode.MANDATE_NOT_APPROVED] (the search or the listing mandate), 409 [ErrorCode.LISTING_NOT_PUBLISHED].
     */
    @Transactional
    fun forward(id: Long, request: ForwardOfferRequest) {
        val offer = lock(id)
        access.ensureIsSearchAgent(offer)
        if (offer.status != OfferStatus.BUYER_SIGNED) {
            throw conflict(ErrorCode.OFFER_NOT_BUYER_SIGNED)
        }
        checkVersion(offer, request.version)
        handoffError(offer)?.let { throw conflict(it) }

        val now = Date(clock.millis())
        val saved = dao.save(offer.copy(status = OfferStatus.WITH_AGENT, forwardedAt = now, modifiedAt = now))
        eventPublisher.publishEvent(
            OfferHandedOffEvent(offerId = saved.id!!, tenantId = saved.tenantId!!, toOwner = false)
        )
    }

    /**
     * B transmits the offer he received to the owner: [WITH_OWNER], `transmittedAt`, his deadline
     * (`ndopify.offer.owner.ttl-days`), the owner's `e-signature` access and his e-mail once committed
     * ([OfferTransmittedEvent]). Errors, in order: 404
     * [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the listing's
     * agent only, never an admin), 409 [ErrorCode.OFFER_NOT_WITH_AGENT], 409 [ErrorCode.OFFER_VERSION_CONFLICT], 409
     * [ErrorCode.MANDATE_NOT_APPROVED] (the listing mandate), 409 [ErrorCode.LISTING_NOT_PUBLISHED].
     */
    @Transactional
    fun transmit(id: Long, request: TransmitOfferRequest) {
        val offer = lock(id)
        val listingMandate = mandateService.findById(offer.listing.mandate.id ?: -1)
        access.ensureIsListingAgent(offer)
        if (offer.status != OfferStatus.WITH_AGENT) {
            throw conflict(ErrorCode.OFFER_NOT_WITH_AGENT)
        }
        checkVersion(offer, request.version)
        if (listingMandate.status != MandateStatus.APPROVED) {
            throw conflict(ErrorCode.MANDATE_NOT_APPROVED)
        }
        if (offer.listing.status != ListingStatus.PUBLISHED) {
            throw conflict(ErrorCode.LISTING_NOT_PUBLISHED)
        }

        transmitToOwner(offer, listingMandate, Date(clock.millis()))
    }

    /**
     * The first handoff check the offer fails, in order: the search mandate and the listing mandate must be
     * `APPROVED`, then the listing `PUBLISHED`. `null` when all pass.
     */
    private fun handoffError(offer: OfferEntity): String? {
        if (mandateService.findById(offer.mandate.id ?: -1).status != MandateStatus.APPROVED) {
            return ErrorCode.MANDATE_NOT_APPROVED
        }
        if (mandateService.findById(offer.listing.mandate.id ?: -1).status != MandateStatus.APPROVED) {
            return ErrorCode.MANDATE_NOT_APPROVED
        }
        if (offer.listing.status != ListingStatus.PUBLISHED) {
            return ErrorCode.LISTING_NOT_PUBLISHED
        }
        return null
    }

    /** The owner's answer deadline: [ownerTtlDays] after the transmission. */
    private fun ownerDeadline(now: Date): Date = Date(now.time + Duration.ofDays(ownerTtlDays).toMillis())

    /**
     * The one owner transmission both the signature's automatic hand-off ([autoTransmit]) and B's manual transmit
     * ([transmit]) perform: `WITH_OWNER` with `transmittedAt` and the owner's deadline, the owner's `e-signature`
     * access, and [OfferTransmittedEvent] (his e-mail once committed). Each caller keeps its own guards and any extra
     * event.
     */
    private fun transmitToOwner(offer: OfferEntity, listingMandate: MandateEntity, now: Date): OfferEntity {
        val owner = customerService.findById(listingMandate.customerId)
        signerService.grantAccess(owner.party.id ?: -1, owner.party.email)
        val saved = dao.save(
            offer.copy(
                status = OfferStatus.WITH_OWNER,
                transmittedAt = now,
                ownerDeadline = ownerDeadline(now),
                modifiedAt = now,
            )
        )
        eventPublisher.publishEvent(OfferTransmittedEvent(offerId = saved.id!!, tenantId = saved.tenantId!!))
        return saved
    }

    /**
     * B relays the refusal the owner gave on the phone: one [OfferSignatureEntity] as the owner's refusal, marked
     * [OfferSignatureEntity.relayed] with B's id and name (no hash, salt, QR code, IP nor user agent), the offer
     * [OWNER_REFUSED] with `closedAt`, and [OfferAnsweredEvent] ([OfferOwnerOutcome.OWNER_REFUSED]). Errors, in order:
     * 404 [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the
     * listing's agent only, never an admin), 409 [ErrorCode.OFFER_NOT_RELAYABLE] unless the offer is `WITH_AGENT`,
     * `WITH_OWNER`, or `EXPIRED` after reaching the owner, 409 [ErrorCode.OFFER_VERSION_CONFLICT], then 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `reason`
     * ([OfferRefusalReason.UNKNOWN]) and on `comment` (over 1 000 characters). Nothing is written on a refusal.
     */
    @Transactional
    fun relayRefusal(id: Long, request: RelayOfferRefusalRequest) {
        val offer = lock(id)
        access.ensureIsListingAgent(offer)
        // An owner-stage expiry is still relayable: B may have heard the refusal before the deadline passed
        if (offer.status !in RELAYABLE && !(offer.status == OfferStatus.EXPIRED && offer.transmittedAt != null)) {
            throw conflict(ErrorCode.OFFER_NOT_RELAYABLE)
        }
        checkVersion(offer, request.version)
        if (request.reason == OfferRefusalReason.UNKNOWN) {
            throw invalid("reason")
        }
        val comment = request.comment?.trim()?.ifEmpty { null }
        if ((comment?.length ?: 0) > MAX_COMMENT_LENGTH) {
            throw invalid("comment")
        }

        val listingMandate = mandateService.findById(offer.listing.mandate.id ?: -1)
        val owner = customerService.findById(listingMandate.customerId)
        val agent = offer.listing.agent
        val now = Date(clock.millis())
        signatureDao.save(
            OfferSignatureEntity(
                offerId = offer.id!!,
                role = OfferSignatureRole.OWNER,
                decision = OfferSignatureDecision.REFUSED,
                partyId = owner.party.id ?: -1,
                legalName = owner.party.fullName(),
                legalEmail = owner.party.email,
                decidedAt = now,
                reason = request.reason,
                comment = comment,
                relayed = true,
                relayedByAgentId = agent.id,
                relayedByName = agent.party.fullName(),
            )
        )
        val closed = dao.save(offer.copy(status = OfferStatus.OWNER_REFUSED, closedAt = now, modifiedAt = now))
        eventPublisher.publishEvent(
            OfferAnsweredEvent(
                offerId = closed.id!!,
                tenantId = closed.tenantId!!,
                outcome = OfferOwnerOutcome.OWNER_REFUSED,
                relayed = true,
            )
        )
    }

    /**
     * Tells B where the buyer-signed offer was handed, once the handoff is committed ([OfferHandoffNotifier]).
     * [toOwner] selects the gate: `WITH_OWNER` when the signature transmitted it, `WITH_AGENT` when A forwarded it.
     * Returns whether he was told: nothing for an unknown offer nor one no longer in that state. Called with
     * `TenantContext` set.
     */
    @Transactional
    fun notifyHandedOff(offerId: Long, toOwner: Boolean): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        val expected = if (toOwner) OfferStatus.WITH_OWNER else OfferStatus.WITH_AGENT
        if (offer.status != expected) {
            return false
        }
        return notifier.handedOff(offer, toOwner)
    }

    /**
     * Tells B that the buyer's agent withdrew a forwarded offer, once the withdrawal is committed
     * ([OfferHandoffNotifier]). Returns whether he was told: nothing for an unknown offer, one that never left A
     * (`forwardedAt` null) or one no longer `WITHDRAWN`. Called with `TenantContext` set.
     */
    @Transactional
    fun notifyWithdrawn(offerId: Long): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        if (offer.status != OfferStatus.WITHDRAWN || offer.forwardedAt == null) {
            return false
        }
        return notifier.withdrawn(offer)
    }

    /**
     * E-mails the owner his offer's link, once the handoff is committed ([OfferTransmittedMailet]). Returns whether
     * it was sent: nothing for an unknown offer nor one no longer `WITH_OWNER`. Called with `TenantContext` set.
     */
    @Transactional
    fun notifyTransmitted(offerId: Long): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        if (offer.status != OfferStatus.WITH_OWNER) {
            return false
        }
        val listingMandate = mandateService.findById(offer.listing.mandate.id ?: -1)
        val owner = customerService.findById(listingMandate.customerId)
        return mailet.send(offer, listingMandate, owner, offer.listing.agent)
    }

    private fun lock(id: Long): OfferEntity =
        dao.findByIdForUpdate(id) ?: throw NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))

    private fun checkVersion(offer: OfferEntity, version: Long) {
        if (version != (offer.version ?: 0)) {
            throw conflict(ErrorCode.OFFER_VERSION_CONFLICT)
        }
    }

    private fun conflict(code: String): ConflictException = ConflictException(Error(code = code))

    // The parameter's name only, never its value: a refusal reason or a comment
    private fun invalid(name: String): BadRequestException = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        )
    )
}
