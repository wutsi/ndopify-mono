package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import com.wutsi.ndopify.visit.server.service.VisitPolicyProperties
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

@Service
class MandateStatsService(
    private val matchDao: MatchRepository,
    private val visitDao: VisitRepository,
    private val offerDao: OfferRepository,
    private val policy: VisitPolicyProperties,
    private val clock: Clock,
) {
    /**
     * One row per distinct id, in request order, zeros when the mandate has no match, visit nor offer. The offers are
     * every offer of the mandate, whatever their state.
     */
    fun search(mandateIds: List<Long>): List<MandateStats> {
        val ids = mandateIds.distinct()
        val pool = matchDao.countByMandateIdsAndStatusIn(ids, MATCHED_STATUSES)
            .associate { it.mandateId to it.total }
        val interested = matchDao.countByMandateIdsAndStatusIn(ids, listOf(MatchStatus.ACCEPTED))
            .associate { it.mandateId to it.total }

        val now = clock.millis()
        val upcoming = visitDao.countUpcomingByMandateIds(
            ids,
            VisitStatus.REQUESTED,
            VisitStatus.CONFIRMED,
            VisitStatus.CHECKED_IN,
            Date(now - policy.expireAfter.toMillis()),
            Date(now - policy.checkInAfter.toMillis()),
            Date(now),
        ).associate { it.mandateId to it.total }
        val completed = visitDao.countByMandateIdsAndStatus(ids, VisitStatus.COMPLETED)
            .associate { it.mandateId to it.total }
        val offers = offerDao.countByMandateIds(ids).associate { it.mandateId to it.total }

        return ids.map { id ->
            MandateStats(
                mandateId = id,
                properties = pool[id]?.toInt() ?: 0,
                interested = interested[id]?.toInt() ?: 0,
                upcomingVisits = upcoming[id]?.toInt() ?: 0,
                completedVisits = completed[id]?.toInt() ?: 0,
                offers = offers[id]?.toInt() ?: 0,
            )
        }
    }

    private companion object {
        val MATCHED_STATUSES =
            listOf(MatchStatus.ACTIVE, MatchStatus.PROPOSED, MatchStatus.ACCEPTED, MatchStatus.EXPIRED)
    }
}
