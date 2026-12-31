package com.wutsi.ndopify.stats.server.service

import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.AgentStatsAssignmentCount
import com.wutsi.ndopify.mandate.server.dao.AgentStatsCommissionTotal
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.server.dao.AgentStatsVisitCount
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class AgentStatsServiceTest {
    private val assignmentDao = mock<AssignmentRepository>()
    private val visitDao = mock<VisitRepository>()
    private val earnedCommissionDao = mock<EarnedCommissionRepository>()
    private val clock = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC)
    private val service = AgentStatsService(assignmentDao, visitDao, earnedCommissionDao, clock)

    private data class AssignmentCount(
        override val listingType: ListingType,
        override val assignmentStatus: AssignmentStatus,
        override val mandateStatus: MandateStatus,
        override val total: Long,
        override val closedDealsValue: Long = 0,
    ) : AgentStatsAssignmentCount

    private data class VisitCount(
        override val listingType: ListingType,
        override val status: VisitStatus,
        override val total: Long,
    ) : AgentStatsVisitCount

    private data class CommissionTotal(
        override val listingType: ListingType,
        override val total: Long,
    ) : AgentStatsCommissionTotal

    private fun emptyAllTime() {
        whenever(
            assignmentDao.countByAgentIdAndStatusInSince(
                20L,
                listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED),
                null,
            ),
        ).thenReturn(emptyList())
        whenever(visitDao.countByAgentIdSince(20L, null)).thenReturn(emptyList())
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, null)).thenReturn(emptyList())
    }

    @Test
    fun `AC3 - the 12-month cutoff is 12 calendar months before the clock and all time passes no cutoff`() {
        val cutoff = Date.from(Instant.parse("2025-12-14T10:00:00Z"))
        val statuses = listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED)
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, cutoff)).thenReturn(emptyList())
        whenever(visitDao.countByAgentIdSince(20L, cutoff)).thenReturn(emptyList())
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, cutoff)).thenReturn(emptyList())
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, null)).thenReturn(emptyList())
        whenever(visitDao.countByAgentIdSince(20L, null)).thenReturn(emptyList())
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, null)).thenReturn(emptyList())

        service.get(20L, AgentStatsPeriod.LAST_12_MONTHS)
        service.get(20L, AgentStatsPeriod.ALL_TIME)

        verify(assignmentDao).countByAgentIdAndStatusInSince(20L, statuses, cutoff)
        verify(visitDao).countByAgentIdSince(20L, cutoff)
        verify(earnedCommissionDao).sumEarnedAmountByAgentIdSince(20L, cutoff)
        verify(assignmentDao).countByAgentIdAndStatusInSince(20L, statuses, null)
        verify(visitDao).countByAgentIdSince(20L, null)
        verify(earnedCommissionDao).sumEarnedAmountByAgentIdSince(20L, null)
    }

    @Test
    fun `AC2 - earned commissions sum per listing type by closing date`() {
        val cutoff = Date.from(Instant.parse("2025-12-14T10:00:00Z"))
        val statuses = listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED)
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, cutoff)).thenReturn(emptyList())
        whenever(visitDao.countByAgentIdSince(20L, cutoff)).thenReturn(emptyList())
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, cutoff)).thenReturn(
            listOf(
                CommissionTotal(ListingType.RENTAL, 245_000L),
                CommissionTotal(ListingType.SALE, 12_000_000L),
            ),
        )
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, null)).thenReturn(emptyList())
        whenever(visitDao.countByAgentIdSince(20L, null)).thenReturn(emptyList())
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, null)).thenReturn(
            listOf(
                CommissionTotal(ListingType.RENTAL, 425_000L),
                CommissionTotal(ListingType.SALE, 23_500_000L),
            ),
        )

        val recent = service.get(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val all = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(245_000L, recent.first().earnedCommissions)
        assertEquals(12_000_000L, recent.last().earnedCommissions)
        assertEquals(425_000L, all.first().earnedCommissions)
        assertEquals(23_500_000L, all.last().earnedCommissions)
        verify(earnedCommissionDao).sumEarnedAmountByAgentIdSince(20L, cutoff)
        verify(earnedCommissionDao).sumEarnedAmountByAgentIdSince(20L, null)
    }

    @Test
    fun `AC3 - a type with no recorded commission returns 0 and an unknown type is ignored`() {
        emptyAllTime()
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, null)).thenReturn(
            listOf(
                CommissionTotal(ListingType.SALE, 12_000_000L),
                CommissionTotal(ListingType.UNKNOWN, 9_000L),
            ),
        )

        val stats = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(0L, stats.first().earnedCommissions)
        assertEquals(12_000_000L, stats.last().earnedCommissions)
    }

    @Test
    fun `AC3 - assignment and mandate rows map to accepted and answered counts and exclusive buckets`() {
        emptyAllTime()
        whenever(
            assignmentDao.countByAgentIdAndStatusInSince(
                20L,
                listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED),
                null,
            ),
        ).thenReturn(
            listOf(
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 4),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.ASSIGNED, 2),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CANCELLED, 1),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.UNDER_OFFER, 1),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.DECLINED, MandateStatus.APPROVED, 1),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.EXPIRED, MandateStatus.ASSIGNED, 1),
                AssignmentCount(ListingType.UNKNOWN, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 5),
                AssignmentCount(ListingType.SALE, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 2),
                AssignmentCount(ListingType.SALE, AssignmentStatus.DECLINED, MandateStatus.APPROVED, 1),
            ),
        )

        val stats = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), stats.map { it.listingType })
        val rental = stats.first()
        assertEquals(10, rental.answeredAssignments)
        assertEquals(8, rental.acceptedAssignments)
        assertEquals(8, rental.mandatesTakenOn)
        assertEquals(3, rental.inProgressMandates)
        assertEquals(1, rental.cancelledMandates)
        assertEquals(4, rental.closedMandates)
        assertEquals(
            rental.mandatesTakenOn,
            rental.inProgressMandates + rental.cancelledMandates + rental.closedMandates,
        )
        val sale = stats.last()
        assertEquals(3, sale.answeredAssignments)
        assertEquals(2, sale.acceptedAssignments)
        assertEquals(2, sale.mandatesTakenOn)
        assertEquals(0, sale.inProgressMandates)
        assertEquals(0, sale.cancelledMandates)
        assertEquals(2, sale.closedMandates)
    }

    @Test
    fun `AC3 - every visit status counts in assigned visits and only COMPLETED in completed visits`() {
        emptyAllTime()
        whenever(visitDao.countByAgentIdSince(20L, null)).thenReturn(
            listOf(
                VisitCount(ListingType.RENTAL, VisitStatus.COMPLETED, 11),
                VisitCount(ListingType.RENTAL, VisitStatus.REQUESTED, 1),
                VisitCount(ListingType.RENTAL, VisitStatus.CONFIRMED, 1),
                VisitCount(ListingType.RENTAL, VisitStatus.CHECKED_IN, 1),
                VisitCount(ListingType.RENTAL, VisitStatus.CANCELLED, 1),
                VisitCount(ListingType.RENTAL, VisitStatus.EXPIRED, 1),
                VisitCount(ListingType.RENTAL, VisitStatus.NO_SHOW, 1),
                VisitCount(ListingType.UNKNOWN, VisitStatus.COMPLETED, 9),
                VisitCount(ListingType.SALE, VisitStatus.COMPLETED, 4),
                VisitCount(ListingType.SALE, VisitStatus.CONFIRMED, 2),
            ),
        )

        val stats = service.get(20L, AgentStatsPeriod.ALL_TIME)

        val rental = stats.first()
        assertEquals(17, rental.assignedVisits)
        assertEquals(11, rental.completedVisits)
        val sale = stats.last()
        assertEquals(6, sale.assignedVisits)
        assertEquals(4, sale.completedVisits)
    }

    @Test
    fun `AC1 - closedDealsValue sums finalPrice of closed accepted mandates per type`() {
        emptyAllTime()
        whenever(
            assignmentDao.countByAgentIdAndStatusInSince(
                20L,
                listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED),
                null,
            ),
        ).thenReturn(
            listOf(
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 1, 1_200_000L),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 1, 0L),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CANCELLED, 1, 9_000_000L),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.ASSIGNED, 1, 8_000_000L),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.DECLINED, MandateStatus.CLOSED, 1, 7_000_000L),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.EXPIRED, MandateStatus.CLOSED, 1, 6_000_000L),
                AssignmentCount(ListingType.UNKNOWN, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 1, 5_000_000L),
                AssignmentCount(ListingType.SALE, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 2, 55_000_000L),
                AssignmentCount(ListingType.SALE, AssignmentStatus.DECLINED, MandateStatus.CLOSED, 1, 4_000_000L),
            ),
        )

        val stats = service.get(20L, AgentStatsPeriod.ALL_TIME)

        val rental = stats.first()
        assertEquals(2, rental.closedMandates)
        assertEquals(1_200_000L, rental.closedDealsValue)
        val sale = stats.last()
        assertEquals(2, sale.closedMandates)
        assertEquals(55_000_000L, sale.closedDealsValue)
    }

    @Test
    fun `AC2 - the 12-month view sums only within the cutoff while all time sums every closed mandate`() {
        val cutoff = Date.from(Instant.parse("2025-12-14T10:00:00Z"))
        val statuses = listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED)
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, cutoff)).thenReturn(
            listOf(
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 4, 18_000_000L),
                AssignmentCount(ListingType.SALE, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 2, 125_000_000L),
            ),
        )
        whenever(visitDao.countByAgentIdSince(20L, cutoff)).thenReturn(emptyList())
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, null)).thenReturn(
            listOf(
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 6, 27_000_000L),
                AssignmentCount(ListingType.SALE, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 2, 125_000_000L),
            ),
        )
        whenever(visitDao.countByAgentIdSince(20L, null)).thenReturn(emptyList())

        val recent = service.get(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val all = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(4, recent.first().closedMandates)
        assertEquals(18_000_000L, recent.first().closedDealsValue)
        assertEquals(125_000_000L, recent.last().closedDealsValue)
        assertEquals(6, all.first().closedMandates)
        assertEquals(27_000_000L, all.first().closedDealsValue)
        assertEquals(125_000_000L, all.last().closedDealsValue)
        verify(assignmentDao).countByAgentIdAndStatusInSince(20L, statuses, cutoff)
        verify(assignmentDao).countByAgentIdAndStatusInSince(20L, statuses, null)
    }

    @Test
    fun `AC3 - an active type with zero closed mandates returns 0 and a legacy null price contributes 0`() {
        emptyAllTime()
        whenever(visitDao.countByAgentIdSince(20L, null))
            .thenReturn(listOf(VisitCount(ListingType.RENTAL, VisitStatus.COMPLETED, 2)))

        val visitsOnly = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(2, visitsOnly.first().assignedVisits)
        assertEquals(0, visitsOnly.first().closedMandates)
        assertEquals(0L, visitsOnly.first().closedDealsValue)
        assertEquals(0L, visitsOnly.last().closedDealsValue)

        whenever(
            assignmentDao.countByAgentIdAndStatusInSince(
                20L,
                listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED),
                null,
            ),
        ).thenReturn(listOf(AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 1, 0L)))

        val legacyNull = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(1, legacyNull.first().closedMandates)
        assertEquals(0L, legacyNull.first().closedDealsValue)
        assertEquals(0L, legacyNull.last().closedDealsValue)
    }

    @Test
    fun `unknown listing types are ignored and both types are returned in RENTAL then SALE order with zeros`() {
        emptyAllTime()
        whenever(
            assignmentDao.countByAgentIdAndStatusInSince(
                20L,
                listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED),
                null,
            ),
        ).thenReturn(listOf(AssignmentCount(ListingType.UNKNOWN, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 3)))
        whenever(visitDao.countByAgentIdSince(20L, null))
            .thenReturn(listOf(VisitCount(ListingType.UNKNOWN, VisitStatus.COMPLETED, 4)))

        val stats = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), stats.map { it.listingType })
        assertEquals(listOf(0), stats.map { it.answeredAssignments }.distinct())
        assertEquals(listOf(0), stats.map { it.acceptedAssignments }.distinct())
        assertEquals(listOf(0), stats.map { it.mandatesTakenOn }.distinct())
        assertEquals(listOf(0), stats.map { it.inProgressMandates }.distinct())
        assertEquals(listOf(0), stats.map { it.cancelledMandates }.distinct())
        assertEquals(listOf(0), stats.map { it.closedMandates }.distinct())
        assertEquals(listOf(0), stats.map { it.assignedVisits }.distinct())
        assertEquals(listOf(0), stats.map { it.completedVisits }.distinct())
    }

    @Test
    fun `AC4 - the assignment count projection maps answered and accepted counts`() {
        emptyAllTime()
        whenever(
            assignmentDao.countByAgentIdAndStatusInSince(
                20L,
                listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED),
                null,
            ),
        ).thenReturn(
            listOf(
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 2),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.DECLINED, MandateStatus.APPROVED, 1),
            ),
        )

        val rental = service.get(20L, AgentStatsPeriod.ALL_TIME).first()

        assertEquals(3, rental.answeredAssignments)
        assertEquals(2, rental.acceptedAssignments)
    }
}
