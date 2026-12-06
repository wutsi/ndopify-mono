package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import jakarta.persistence.EntityManager
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.util.Date

/**
 * The acceptance of an offer by the owner: the offer becomes `OWNER_APPROVED` (leaving `closedAt` null), both mandates
 * go `UNDER_OFFER`, and every competing offer closes in the same transaction — the other open offers of the listing as
 * `OTHER_OFFER_ACCEPTED`, the buyer's other open offers as `BUYER_ACCEPTED_OTHER_OFFER` (an offer in both sets keeps the
 * listing's reason). The accepted one stays open; no competitor is notified.
 *
 * Lock order, so that two racing approvals run one after the other and neither waits on the other's offer: the two
 * mandate rows are locked by id in ascending order **first**, then re-read (`EntityManager.refresh`) because the offer's
 * eager associations loaded them before the lock, and only then is the offer itself locked and refreshed. A second
 * approval therefore waits on the listing mandate, re-reads it `UNDER_OFFER` and answers 409
 * [ErrorCode.MANDATE_NOT_APPROVED] without ever touching the winner's offer. Nothing is written before that check, so a
 * caller's signature row is rolled back with the whole transaction (409 [ErrorCode.MANDATE_NOT_APPROVED] if either
 * mandate left `APPROVED`, 409 [ErrorCode.OFFER_NOT_WITH_OWNER] if the offer left `WITH_OWNER`, 409
 * [ErrorCode.OFFER_EXPIRED] if the owner's deadline passed meanwhile, 404 [ErrorCode.OFFER_NOT_FOUND] for an unknown
 * one).
 *
 * A competing offer that changes between the read and the closing makes its own row's `@Version` stale, so the
 * whole acceptance rolls back (409 `OFFER_VERSION_CONFLICT`): the owner retries rather than accepting twice.
 */
@Service
class OfferAcceptanceService(
    private val dao: OfferRepository,
    private val mandateService: MandateService,
    private val em: EntityManager,
) {
    @Transactional
    fun accept(offer: OfferEntity, now: Date): OfferEntity {
        val offerId = offer.id ?: throw notFound()
        val searchMandateId = offer.mandate.id
            ?: throw IllegalStateException("Offer#$offerId has no search mandate")
        val listingMandateId = offer.listing.mandate.id
            ?: throw IllegalStateException("Offer#$offerId has no listing mandate")

        // Locked by id in a fixed order, then re-read: the offer loaded these rows before the lock, and Hibernate
        // doesn't refresh an entity it already holds when findByIdForUpdate locks it.
        val mandates = listOf(searchMandateId, listingMandateId).distinct().sorted().map { id ->
            mandateService.findById(id, forUpdate = true).also { mandate -> em.refresh(mandate) }
        }
        if (mandates.any { mandate -> mandate.status != MandateStatus.APPROVED }) {
            throw conflict(ErrorCode.MANDATE_NOT_APPROVED)
        }

        // The offer last: the mandates serialize the racing approvals, so this lock never waits on another approval
        val locked = dao.findByIdForUpdate(offerId) ?: throw notFound()
        em.refresh(locked)
        if (locked.status != OfferStatus.WITH_OWNER) {
            throw conflict(ErrorCode.OFFER_NOT_WITH_OWNER)
        }
        // Re-checked under the lock: a late owner answer loses to the expiry job, whichever ran first
        if (OfferStatuses.isLate(locked, now)) {
            throw conflict(ErrorCode.OFFER_EXPIRED)
        }

        val accepted = dao.save(locked.copy(status = OfferStatus.OWNER_APPROVED, modifiedAt = now))
        mandates.forEach { mandate -> mandateService.markUnderOffer(mandate.id!!) }
        closeCompetitors(accepted, now)
        return accepted
    }

    private fun closeCompetitors(accepted: OfferEntity, now: Date) {
        val closing = LinkedHashMap<Long, OfferEntity>()
        val reasons = LinkedHashMap<Long, OfferCloseReason>()

        dao.findByListingIdAndStatusIn(accepted.listing.id ?: -1, OfferStatuses.OPEN)
            .filter { offer -> isCompetitor(offer, accepted) }
            .forEach { offer ->
                closing[offer.id!!] = offer
                reasons[offer.id!!] = OfferCloseReason.OTHER_OFFER_ACCEPTED
            }
        dao.findByMandateIdAndStatusIn(accepted.mandate.id ?: -1, OfferStatuses.OPEN)
            .filter { offer -> isCompetitor(offer, accepted) }
            .forEach { offer ->
                // An offer on the accepted listing keeps the listing's reason, not the buyer's
                closing.putIfAbsent(offer.id!!, offer)
                reasons.putIfAbsent(offer.id!!, OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER)
            }

        closing.forEach { (id, offer) ->
            dao.save(
                offer.copy(
                    status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                    closedAt = now,
                    closeReason = reasons.getValue(id),
                    modifiedAt = now,
                )
            )
        }
    }

    // Every offer still in [OfferStatuses.OPEN], a late one included: its closing is the acceptance's, not the job's
    private fun isCompetitor(offer: OfferEntity, accepted: OfferEntity): Boolean =
        offer.id != accepted.id

    private fun conflict(code: String): ConflictException = ConflictException(Error(code = code))

    private fun notFound(): NotFoundException = NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))
}
