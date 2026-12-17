package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.match.server.service.ClosedListingOfferGrace
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.Date

/**
 * The closed-listing grace (#731): an ACCEPTED match stays on its search mandate's *Suivi des correspondances* for
 * the configured days after its newest offer ended, using #724's ending-date rules ([OfferStatuses.endedAt]). The
 * boundary is inclusive (`endingDate >= now - days`); the match's newest offer is the one created last, then the
 * highest id, as the match card displays it.
 */
@Service
class ClosedListingOfferGraceService(
    private val dao: OfferRepository,
    @param:Value("\${ndopify.match.closed-listing.days}") private val days: Long,
) : ClosedListingOfferGrace {
    override fun keptMatchIds(matchIds: Collection<Long>, now: Date): Set<Long> {
        if (matchIds.isEmpty()) return emptySet()
        val since = Date(now.time - Duration.ofDays(days).toMillis())
        return dao.findByMatchIdIn(matchIds)
            .groupBy { offer -> offer.match.id ?: -1L }
            .mapValues { (_, offers) ->
                offers.maxWith(compareBy<OfferEntity> { offer -> offer.createdAt.time }.thenBy { offer -> offer.id ?: -1L })
            }
            .filterValues { offer ->
                val ending = OfferStatuses.endedAt(offer, now)
                ending != null && !ending.before(since)
            }
            .keys
    }
}
