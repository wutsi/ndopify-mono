package com.wutsi.ndopify.match.server.event

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.listing.server.event.ListingPublishedEvent
import com.wutsi.ndopify.mandate.server.event.MandateApprovedEvent
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.job.MatchJobs
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/match/AutoProposeOnMatchEvent.sql"])
class AutoProposeOnMatchEventTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var listener: MatchEventListener

    @Autowired
    private lateinit var jobs: MatchJobs

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `approval proposes the own matches at once`() {
        listener.onMandateApproved(MandateApprovedEvent(mandateId = 1L, tenantId = 1L))
        awaitAsyncTasks()

        assertEquals(
            mapOf(101L to MatchStatus.PROPOSED, 102L to MatchStatus.PROPOSED, 103L to MatchStatus.PROPOSED),
            statusesByListing(mandateId = 1L),
        )
        assertEquals(MatchStatus.ACTIVE, status(matchId = 50L)) // another mandate: left to the job
        assertTrue(smtp.waitForIncomingEmail(5000, 2), "proposal and notification e-mails not received")
        assertEquals(
            setOf(
                "Je vous propose 3 biens à Bastos (Yaounde), dont « A » · mandat 1",
                "Ndopify: 3 de vos biens ont été proposés à Ray Sponsible, dont « A » · mandat 1",
            ),
            smtp.receivedMessages.map { it.subject }.toSet(),
        )
    }

    @Test
    fun `publication proposes the listing's own matches at once`() {
        listener.onListingPublished(ListingPublishedEvent(listingId = 101L, tenantId = 1L))
        awaitAsyncTasks()

        assertEquals(MatchStatus.PROPOSED, statusesByListing(mandateId = 1L)[101L])
        assertEquals(MatchStatus.ACTIVE, status(matchId = 50L)) // the scope holds: not this listing
        assertTrue(smtp.waitForIncomingEmail(5000, 2))
        assertEquals(2, smtp.receivedMessages.size)
    }

    @Test
    fun `co-brokerage is never proposed`() {
        listener.onMandateApproved(MandateApprovedEvent(mandateId = 2L, tenantId = 1L))
        awaitAsyncTasks()

        val statuses = statusesByListing(mandateId = 2L)
        assertTrue(statuses.isNotEmpty()) // the fallback matched other agents' listings
        assertTrue(statuses.values.all { it == MatchStatus.ACTIVE })
        assertFalse(smtp.waitForIncomingEmail(500, 1), "a co-brokerage match was proposed")
    }

    @Test
    fun `the next job run proposes nothing again`() {
        listener.onMandateApproved(MandateApprovedEvent(mandateId = 1L, tenantId = 1L))
        awaitAsyncTasks()
        val proposedAt = proposedAt(mandateId = 1L)

        jobs.autoPropose()
        awaitAsyncTasks()

        assertEquals(proposedAt, proposedAt(mandateId = 1L))
        // 2 for mandate 1, then the job's 2 for mandate 3's match 50 (customer + agent 30), and no more
        assertTrue(smtp.waitForIncomingEmail(5000, 4))
        assertFalse(smtp.waitForIncomingEmail(500, 5), "mandate 1 was proposed or notified again")
    }

    // Read with SQL rather than the repository, whose queries are filtered by the tenant
    private fun statusesByListing(mandateId: Long): Map<Long, MatchStatus> =
        jdbc.queryForList("SELECT listing_id, status FROM T_MATCH WHERE mandate_id = ?", mandateId).associate { row ->
            (row["listing_id"] as Number).toLong() to MatchStatus.valueOf(row["status"] as String)
        }

    private fun status(matchId: Long): MatchStatus =
        MatchStatus.valueOf(
            jdbc.queryForList("SELECT status FROM T_MATCH WHERE id = ?", matchId).single()["status"] as String,
        )

    private fun proposedAt(mandateId: Long): Map<Long, Any?> =
        jdbc.queryForList("SELECT id, proposed_at FROM T_MATCH WHERE mandate_id = ?", mandateId).associate { row ->
            (row["id"] as Number).toLong() to row["proposed_at"]
        }
}
