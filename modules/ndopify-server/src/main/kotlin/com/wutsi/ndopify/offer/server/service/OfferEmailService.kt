package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.awaits
import com.wutsi.ndopify.offer.server.mail.OfferSentMailet
import com.wutsi.ndopify.offer.server.mail.OfferTransmittedMailet
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.Date

/**
 * The offer's two customer e-mails and how they leave (#920): the buyer's on send ([OfferSentMailet]) and the owner's
 * on transmission ([OfferTransmittedMailet]). [send] is the immediate attempt after the send or the transmission and
 * the retry job's attempt: it claims the side ([OfferEmailRecordService.claim]) before sending and records it once the
 * mail server accepts it, anchoring that customer's deadline. [deliver] is the send and record of an attempt already
 * claimed (the Agent's resend, Task 2). A failure is logged with the offer's id and the side only, and leaves the
 * attempt recorded so the next retry waits its interval.
 */
@Service
class OfferEmailService(
    private val dao: OfferRepository,
    private val mandateService: MandateService,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val recordService: OfferEmailRecordService,
    private val sentMailet: OfferSentMailet,
    private val transmittedMailet: OfferTransmittedMailet,
    private val clock: Clock,
    @param:Value("\${ndopify.offer.email-retry.min-interval}") private val retryMinInterval: Duration,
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
     * it. Called with `TenantContext` set; returns whether the e-mail left.
     */
    fun deliver(offerId: Long, side: OfferEmailSide): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        val at = now()
        if (!offer.awaits(side, at)) return false
        val sent = try {
            sendMail(offer, side)
        } catch (ex: Exception) {
            LOGGER.warn("Offer#$offerId - Unable to e-mail the ${side.name.lowercase()} (#920)", ex)
            false
        }
        if (sent) {
            val ttlDays = if (side == OfferEmailSide.BUYER) buyerTtlDays else ownerTtlDays
            recordService.recordSent(offerId, side, at, Date(at.time + Duration.ofDays(ttlDays).toMillis()))
        }
        return sent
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
                LOGGER.warn("Offer#$offerId - Unable to retry the ${side.name.lowercase()} e-mail (#920)", ex)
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

    // To the second, as stored (DATETIME), so the recorded time is the one read back
    private fun now(): Date = Date(clock.millis() / 1000 * 1000)
}
