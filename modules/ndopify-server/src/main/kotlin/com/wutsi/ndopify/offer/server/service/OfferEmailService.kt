package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import com.wutsi.ndopify.offer.server.domain.awaits
import com.wutsi.ndopify.offer.server.event.OfferEmailResentEvent
import com.wutsi.ndopify.offer.server.mail.OfferSentMailet
import com.wutsi.ndopify.offer.server.mail.OfferTransmittedMailet
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.util.Date

/**
 * The offer's two customer e-mails and how they leave (#920): the buyer's on send ([OfferSentMailet]) and the owner's
 * on transmission ([OfferTransmittedMailet]). [send] is the immediate attempt after the send or the transmission and
 * the retry job's attempt: it claims the side ([OfferEmailRecordService.claim]) before sending and records it once the
 * mail server accepts it, anchoring that customer's deadline. [deliver] is the send and record of an attempt already
 * claimed (the Agent's resend, [resendEmail]). A failure is logged with the offer's id, the side and the failure's class
 * only, and leaves the attempt recorded so the next retry waits its interval.
 */
@Service
class OfferEmailService(
    private val dao: OfferRepository,
    private val mandateService: MandateService,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val recordService: OfferEmailRecordService,
    private val access: OfferAccessService,
    private val sentMailet: OfferSentMailet,
    private val transmittedMailet: OfferTransmittedMailet,
    private val eventPublisher: ApplicationEventPublisher,
    private val clock: Clock,
    @param:Value("\${ndopify.offer.email-retry.min-interval}") private val retryMinInterval: Duration,
    @param:Value("\${ndopify.offer.resend.min-interval}") private val resendMinInterval: Duration,
    @param:Value("\${ndopify.offer.buyer.ttl-days}") private val buyerTtlDays: Long,
    @param:Value("\${ndopify.offer.owner.ttl-days}") private val ownerTtlDays: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferEmailService::class.java)

        /** How many offers one [retryFailed] run attempts per tenant and side. */
        const val BATCH_SIZE = 100
    }

    /**
     * Attempts [side]'s e-mail again when the offer still waits for that customer and no attempt was made inside
     * `ndopify.offer.email-retry.min-interval`: the immediate send after the send or the transmission, and the retry
     * job. Returns whether the e-mail left.
     */
    fun send(offerId: Long, side: OfferEmailSide): Boolean {
        if (!recordService.claim(offerId, side, retryMinInterval, now())) return false
        return deliver(offerId, side)
    }

    /**
     * Sends [side]'s e-mail of the offer that already claimed the attempt, and records it when the mail server accepts
     * it. Called with `TenantContext` set; returns whether the e-mail left. The buyer's first accepted e-mail shows
     * and records the anchored deadline (`at` plus `ndopify.offer.buyer.ttl-days`); a later resend keeps the stored
     * one.
     */
    fun deliver(offerId: Long, side: OfferEmailSide): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        val at = now()
        if (!offer.awaits(side, at)) return false
        val ttlDays = if (side == OfferEmailSide.BUYER) buyerTtlDays else ownerTtlDays
        val anchored = Date(at.time + Duration.ofDays(ttlDays).toMillis())
        val mailOffer = if (side == OfferEmailSide.BUYER && offer.buyerEmailSentAt == null) {
            offer.copy(deadline = anchored)
        } else {
            offer
        }
        val sent = try {
            sendMail(mailOffer, side)
        } catch (ex: Exception) {
            LOGGER.warn(
                "Offer#$offerId - Unable to e-mail the ${side.name.lowercase()} (#920): ${ex.javaClass.simpleName}",
            )
            false
        }
        if (sent) {
            recordService.recordSent(offerId, side, at, anchored)
        }
        return sent
    }

    /**
     * The Agent's *Renvoyer l'e-mail*: `AWAITING_BUYER` resends the buyer's e-mail (the search mandate's agent only),
     * `WITH_OWNER` the owner's (the listing mandate's agent only). Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND],
     * 403 [ErrorCode.MANDATE_ACCESS_DENIED], 409 [ErrorCode.OFFER_NOT_AWAITING_ANSWER], 409 [ErrorCode.OFFER_EXPIRED]
     * (past that customer's deadline, the expiry job not run yet), 409 [ErrorCode.OFFER_RATE_LIMITED] (the last
     * attempt to that customer younger than `ndopify.offer.resend.min-interval`). The attempt is claimed in this
     * transaction; [OfferEmailResentEvent] e-mails the customer once committed.
     */
    @Transactional
    fun resendEmail(id: Long) {
        val offer = dao.findByIdForUpdate(id) ?: throw notFound()
        val now = now()
        val side = when (offer.status) {
            OfferStatus.AWAITING_BUYER -> OfferEmailSide.BUYER
            OfferStatus.WITH_OWNER -> OfferEmailSide.OWNER
            else -> null
        }
        if (side == null) {
            access.ensureIsOfferAgent(offer)
            throw conflict(ErrorCode.OFFER_NOT_AWAITING_ANSWER)
        }
        if (side == OfferEmailSide.BUYER) {
            access.ensureIsSearchAgent(offer)
        } else {
            access.ensureIsListingAgent(offer)
        }
        if (OfferStatuses.isLate(offer, now)) {
            throw conflict(ErrorCode.OFFER_EXPIRED)
        }
        val last = if (side == OfferEmailSide.BUYER) offer.buyerEmailAttemptAt else offer.ownerEmailAttemptAt
        if (last?.after(Date(now.time - resendMinInterval.toMillis())) == true) {
            throw conflict(ErrorCode.OFFER_RATE_LIMITED)
        }
        val saved = dao.save(
            when (side) {
                OfferEmailSide.BUYER -> offer.copy(buyerEmailAttemptAt = now)
                OfferEmailSide.OWNER -> offer.copy(ownerEmailAttemptAt = now)
            }
        )
        eventPublisher.publishEvent(
            OfferEmailResentEvent(offerId = saved.id!!, tenantId = saved.tenantId!!, side = side)
        )
    }

    /**
     * The offers of this tenant the automatic retry sends again: each side's offers still waiting before their
     * deadline whose e-mail never left and whose last attempt is older than
     * `ndopify.offer.email-retry.min-interval`, in a bounded batch. Returns how many e-mails left.
     */
    fun retryFailed(): Int {
        val now = now()
        val before = Date(now.time - retryMinInterval.toMillis())
        val page = PageRequest.of(0, BATCH_SIZE)
        val offers = dao.findIdsAwaitingBuyerEmailRetry(OfferStatus.AWAITING_BUYER, now, before, page)
            .map { it to OfferEmailSide.BUYER } +
            dao.findIdsAwaitingOwnerEmailRetry(OfferStatus.WITH_OWNER, now, before, page)
                .map { it to OfferEmailSide.OWNER }
        return offers.count { (offerId, side) ->
            try {
                send(offerId, side)
            } catch (ex: Exception) {
                LOGGER.warn(
                    "Offer#$offerId - Unable to retry the ${side.name.lowercase()} e-mail (#920): " +
                        ex.javaClass.simpleName,
                )
                false
            }
        }
    }

    private fun sendMail(offer: OfferEntity, side: OfferEmailSide): Boolean = when (side) {
        OfferEmailSide.BUYER -> {
            val mandate = offer.mandate
            val agent = mandate.agentId?.let { agentId -> agentService.findByIdOrNull(agentId) } ?: return false
            val customer = customerService.findById(mandate.customerId)
            sentMailet.send(offer, customer, agent)
            true
        }
        OfferEmailSide.OWNER -> {
            val listingMandate = mandateService.findById(offer.listing.mandate.id ?: -1)
            val owner = customerService.findById(listingMandate.customerId)
            transmittedMailet.send(offer, listingMandate, owner, offer.listing.agent)
        }
    }

    private fun notFound() = NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))

    private fun conflict(code: String) = ConflictException(Error(code = code))

    // To the second, as stored (DATETIME), so the recorded time is the one read back
    private fun now(): Date = Date(clock.millis() / 1000 * 1000)
}
