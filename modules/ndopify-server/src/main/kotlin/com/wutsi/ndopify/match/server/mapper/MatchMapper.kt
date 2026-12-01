package com.wutsi.ndopify.match.server.mapper

import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.server.domain.MatchEntity
import org.springframework.stereotype.Service

@Service
class MatchMapper {
    fun toMatch(entity: MatchEntity): Match {
        return Match(
            id = entity.id ?: -1,
            mandateId = entity.mandate.id ?: -1,
            listingId = entity.listing.id ?: -1,
            agentId = entity.agentId,
            coBrokerage = entity.coBrokerage,
            status = entity.status,
            score = entity.score,
            typeScore = entity.typeScore,
            neighborhoodScore = entity.neighborhoodScore,
            priceScore = entity.priceScore,
            roomsScore = entity.roomsScore,
            unitsScore = entity.unitsScore,
            levelsScore = entity.levelsScore,
            leaseTermScore = entity.leaseTermScore,
            amenitiesScore = entity.amenitiesScore,
            availabilityScore = entity.availabilityScore,
            furnitureScore = entity.furnitureScore,
            distanceKm = entity.distanceKm,
            missingAmenities = entity.missingAmenities,
            listingPrice = entity.listingPrice,
            rejectionReasonCode = entity.rejectionReasonCode,
            rejectionReason = entity.rejectionReason,
            proposedAt = entity.proposedAt,
            answeredAt = entity.answeredAt,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
        )
    }
}
