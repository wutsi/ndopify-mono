package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.awaits
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.util.Date

/**
 * The offer's per-customer e-mail delivery record on `T_OFFER` (#920): every attempt claims its side under the offer
 * lock ([OfferRepository.findByIdForUpdate]) before sending, so the immediate send, the retry job and the Agent's
 * resend never send the same customer's e-mail twice; the first one the mail server accepts is recorded with its
 * anchored deadline. A claim stays in place when the process stops mid-send, so the next retry waits its interval and
 * sends again (at-least-once); the recorded sent time is never overwritten.
 */
@Service
class OfferEmailRecordService(private val offerDao: OfferRepository) {
    /**
     * Claims an automatic attempt to [side]'s e-mail at [at], unless the offer is unknown, no longer waits for that
     * side ([awaits]) before [at], its e-mail already left, or a claim is younger than [interval].
     */
    @Transactional
    fun claim(offerId: Long, side: OfferEmailSide, interval: Duration, at: Date): Boolean {
        val offer = offerDao.findByIdForUpdate(offerId) ?: return false
        if (!offer.awaits(side, at)) return false
        if (sent(offer, side) != null) return false
        val last = attempt(offer, side)
        if (last != null && last.after(Date(at.time - interval.toMillis()))) return false
        offerDao.save(
            when (side) {
                OfferEmailSide.BUYER -> offer.copy(buyerEmailAttemptAt = at)
                OfferEmailSide.OWNER -> offer.copy(ownerEmailAttemptAt = at)
            }
        )
        return true
    }

    /**
     * Records that [side]'s e-mail left at [at], unless the offer is unknown or already recorded one. The first
     * recorded send anchors that customer's deadline to [deadline] while the offer still waits for that side; a later
     * send never moves it.
     */
    @Transactional
    fun recordSent(offerId: Long, side: OfferEmailSide, at: Date, deadline: Date): Boolean {
        val offer = offerDao.findByIdForUpdate(offerId) ?: return false
        if (sent(offer, side) != null) return false
        offerDao.save(
            when (side) {
                OfferEmailSide.BUYER -> offer.copy(
                    buyerEmailSentAt = at,
                    deadline = if (offer.awaits(side, at)) deadline else offer.deadline,
                )
                OfferEmailSide.OWNER -> offer.copy(
                    ownerEmailSentAt = at,
                    ownerDeadline = if (offer.awaits(side, at)) deadline else offer.ownerDeadline,
                )
            }
        )
        return true
    }

    private fun sent(offer: OfferEntity, side: OfferEmailSide): Date? = when (side) {
        OfferEmailSide.BUYER -> offer.buyerEmailSentAt
        OfferEmailSide.OWNER -> offer.ownerEmailSentAt
    }

    private fun attempt(offer: OfferEntity, side: OfferEmailSide): Date? = when (side) {
        OfferEmailSide.BUYER -> offer.buyerEmailAttemptAt
        OfferEmailSide.OWNER -> offer.ownerEmailAttemptAt
    }
}
