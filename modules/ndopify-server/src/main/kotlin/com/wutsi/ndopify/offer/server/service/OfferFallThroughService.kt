package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.FallThroughOfferRequest
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import jakarta.persistence.EntityManager
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * The deal's fall-through: A declares that an offer the owner accepted ended *Sans suite*. Both mandates of the deal
 * return to `APPROVED` and the listing takes offers again; the offer keeps `OWNER_APPROVED` and records the end in its
 * [OfferEntity.closedAt], its [OfferCloseReason.FALL_THROUGH] reason, the declared reason and the optional
 * *Précisions*. It is A's declaration, not the buyer's or the owner's answer: no signature row is added, and no event
 * is published.
 */
@Service
class OfferFallThroughService(
    private val dao: OfferRepository,
    private val mandateService: MandateService,
    private val access: OfferAccessService,
    private val em: EntityManager,
    private val clock: Clock,
) {
    companion object {
        /** The *Précisions*' limit, the same the form enforces. */
        const val MAX_COMMENT = 1000
    }

    /**
     * A ends the accepted deal of the offer [id] as *Sans suite*.
     *
     * Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the search mandate's agent only: the listing's agent and an admin are
     * refused), 409 [ErrorCode.OFFER_NOT_OWNER_APPROVED] (not accepted by the owner, or already ended), 409
     * [ErrorCode.OFFER_VERSION_CONFLICT] (a stale `version`), 400 [ErrorCode.HTTP_INVALID_PARAMETER] on `reason`
     * ([OfferFallThroughReason.UNKNOWN]) and on `comment` (over [MAX_COMMENT]), then [MandateService.returnToApproved]'s
     * 404 [ErrorCode.MANDATE_NOT_FOUND] / 409 [ErrorCode.MANDATE_NOT_UNDER_OFFER].
     *
     * Locks the offer first, then both mandate ids in ascending order (the order an acceptance and the close take, so
     * the paths serialize instead of deadlocking), re-reading each mandate under its lock
     * ([EntityManager.refresh]: the offer's eager associations loaded them before the lock, and Hibernate does not
     * refresh an entity it already holds). One transaction: a mandate refusal writes neither the offer nor the other
     * mandate.
     */
    @Transactional
    fun fallThrough(id: Long, request: FallThroughOfferRequest): OfferEntity {
        val offer = dao.findByIdForUpdate(id)
            ?: throw NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))
        access.ensureIsSearchAgent(offer)
        if (offer.status != OfferStatus.OWNER_APPROVED || offer.closedAt != null) {
            throw ConflictException(Error(code = ErrorCode.OFFER_NOT_OWNER_APPROVED))
        }
        if (request.version != (offer.version ?: 0)) {
            throw ConflictException(Error(code = ErrorCode.OFFER_VERSION_CONFLICT))
        }
        if (request.reason == OfferFallThroughReason.UNKNOWN) {
            throw invalid("reason")
        }
        if ((request.comment?.length ?: 0) > MAX_COMMENT) {
            throw invalid("comment")
        }

        val searchMandateId = offer.mandate.id
            ?: throw NotFoundException(Error(code = ErrorCode.MANDATE_NOT_FOUND))
        val listingMandateId = offer.listing.mandate.id
            ?: throw NotFoundException(Error(code = ErrorCode.MANDATE_NOT_FOUND))
        val mandateIds = listOf(searchMandateId, listingMandateId).distinct().sorted()

        val now = Date(clock.millis())
        mandateIds.forEach { mandateId ->
            mandateService.findById(mandateId, forUpdate = true).also { mandate -> em.refresh(mandate) }
        }
        mandateIds.forEach { mandateId -> mandateService.returnToApproved(mandateId, now) }

        return dao.save(
            offer.copy(
                closedAt = now,
                closeReason = OfferCloseReason.FALL_THROUGH,
                fallThroughReason = request.reason,
                fallThroughComment = request.comment?.trim()?.ifEmpty { null },
                modifiedAt = now,
            )
        )
    }

    private fun invalid(name: String) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        ),
    )
}
