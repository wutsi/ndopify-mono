package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.mandate.server.service.EarnedCommissionRecorder
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.CloseOfferRequest
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * The deal's close: the accepted offer ends at its frozen price, and both mandates of the deal close together on it.
 * It is the only close path of a mandate (#520): no direct close, no match close.
 *
 * The mandate rows' transitions are [MandateService.closeOnOffer]'s, the listing's and the visits' are the existing
 * `MandateClosedEvent` listeners'. The offer keeps `OWNER_APPROVED`: its [OfferEntity.closedAt] and its
 * [OfferCloseReason.DEAL_CLOSED] reason are the closed state's record, so no status and no e-signature mapping change.
 * In the same transaction, each closed mandate records its agent's Earned commission from the Offer's facts
 * ([EarnedCommissionRecorder]), so a refusal records nothing.
 */
@Service
class OfferCloseService(
    private val dao: OfferRepository,
    private val listingDao: ListingRepository,
    private val mandateService: MandateService,
    private val earnedCommissionRecorder: EarnedCommissionRecorder,
    private val access: OfferAccessService,
    private val clock: Clock,
) {
    /**
     * A closes the offer the owner accepted, at the offer's frozen price: both mandates become CLOSED with it as their
     * deal, the listing leaves the market and the open visits are cancelled (the event listeners).
     *
     * Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the search mandate's agent only: the listing's agent and an admin are
     * refused), 409 [ErrorCode.OFFER_NOT_OWNER_APPROVED] (not accepted by the owner, or already closed), 409
     * [ErrorCode.OFFER_VERSION_CONFLICT] (a stale `version`), 404 [ErrorCode.LISTING_NOT_FOUND] (the offer's listing is
     * gone), then [MandateService.closeOnOffer]'s 404 [ErrorCode.MANDATE_NOT_FOUND] / 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER]. Nothing is written on a refusal: the mandates and the offer are one
     * transaction.
     */
    @Transactional
    fun close(id: Long, request: CloseOfferRequest): OfferEntity {
        val offer = dao.findByIdForUpdate(id)
            ?: throw NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))
        access.ensureIsSearchAgent(offer)
        if (offer.status != OfferStatus.OWNER_APPROVED || offer.closedAt != null) {
            throw ConflictException(Error(code = ErrorCode.OFFER_NOT_OWNER_APPROVED))
        }
        if (request.version != (offer.version ?: 0)) {
            throw ConflictException(Error(code = ErrorCode.OFFER_VERSION_CONFLICT))
        }
        val listing = listingDao.findById(offer.listing.id ?: -1).orElse(null)
            ?: throw NotFoundException(Error(code = ErrorCode.LISTING_NOT_FOUND))
        val searchMandateId = offer.mandate.id
            ?: throw NotFoundException(Error(code = ErrorCode.MANDATE_NOT_FOUND))
        val listingMandateId = listing.mandate.id
            ?: throw NotFoundException(Error(code = ErrorCode.MANDATE_NOT_FOUND))

        val now = Date(clock.millis())
        val closed = mandateService.closeOnOffer(
            searchMandateId = searchMandateId,
            listingMandateId = listingMandateId,
            offerId = id,
            finalPrice = offer.price,
            now = now,
        )
        val closedById = closed.associateBy { it.id }
        earnedCommissionRecorder.record(
            searchMandate = closedById.getValue(searchMandateId),
            listingMandate = closedById.getValue(listingMandateId),
            price = offer.price,
            leaseTerm = offer.leaseTerm,
            currencyCode = offer.currencyCode,
            closedAt = now,
        )
        return dao.save(
            offer.copy(
                closedAt = now,
                closeReason = OfferCloseReason.DEAL_CLOSED,
                modifiedAt = now,
            )
        )
    }
}
