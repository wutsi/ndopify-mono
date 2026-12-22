package com.wutsi.ndopify.match.server.job

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.match.dto.MatchStatus
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/match/AutoProposeMatchesJob.sql"])
class AutoProposeMatchesJobTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var jobs: MatchJobs

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun autoPropose() {
        jobs.autoPropose()
        awaitAsyncTasks()

        assertEquals(
            mapOf(
                1L to MatchStatus.PROPOSED,
                2L to MatchStatus.PROPOSED,
                3L to MatchStatus.PROPOSED, // 23h old: no delay for own inventory
                4L to MatchStatus.SHORTLISTED,
                5L to MatchStatus.DISMISSED,
                6L to MatchStatus.PROPOSED, // already proposed
                7L to MatchStatus.EXPIRED,
                8L to MatchStatus.ACTIVE, // listing rented
                9L to MatchStatus.ACTIVE, // search closed
                10L to MatchStatus.PROPOSED,
                20L to MatchStatus.ACTIVE, // co-brokerage: the agent's call
                31L to MatchStatus.ACTIVE, // inactive tenant
            ),
            statuses(),
        )

        assertTrue(smtp.waitForIncomingEmail(5000, 4), "proposal and notification e-mails not received")
        assertEquals(4, smtp.receivedMessages.size)
        val subjects = smtp.receivedMessages.map { it.subject }
        assertTrue(subjects.any { it == "Je vous propose 3 biens à Yaounde, dont « Apartment A » · mandat 1" })
        assertTrue(subjects.any { it == "Je vous propose le bien « Apartment D » à Yaounde · mandat 2" })
        assertTrue(
            subjects.any {
                it == "Ndopify: 3 de vos biens ont été proposés à Ray Sponsible, dont « Apartment A » · mandat 1"
            },
        )
        assertTrue(subjects.any { it == "Ndopify: Votre bien « Apartment D » a été proposé à Ray Sponsible · mandat 2" })

        val notifications = smtp.receivedMessages.filter { it.subject.startsWith("Ndopify: ") }
        assertEquals(2, notifications.size)
        assertTrue(notifications.all { message -> message.allRecipients.any { it.toString().contains("kim.possible@gmail.com") } })
        val mandateOne = notifications.first { it.subject.endsWith("· mandat 1") }
        assertTrue(mandateOne.content.toString().contains("Apartment A"))
        assertTrue(mandateOne.content.toString().contains("Apartment C")) // 23h old, proposed too
        assertFalse(mandateOne.content.toString().contains("Co-brokerage apartment"))

        val body = smtp.receivedMessages
            .first { it.subject == "Je vous propose 3 biens à Yaounde, dont « Apartment A » · mandat 1" }
            .content.toString()
        assertTrue(body.contains("https://www.ndopify.com/match/1?"))
        assertTrue(body.contains("https://www.ndopify.com/match/2?"))
        assertTrue(body.contains("https://www.ndopify.com/match/3"))
        assertFalse(body.contains("https://www.ndopify.com/match/20")) // co-brokerage is not proposed
        assertFalse(body.contains("Co-brokerage apartment"))
        assertTrue(body.contains("Kim Possible"))
        assertFalse(body.contains("John Doe")) // anti-sautage: never the counterpart agent
    }

    @Test
    fun `nothing left on the next run`() {
        jobs.autoPropose()
        awaitAsyncTasks()
        val proposedAt = proposedAt()

        jobs.autoPropose()
        awaitAsyncTasks()

        assertEquals(proposedAt, proposedAt())
        assertFalse(smtp.waitForIncomingEmail(500, 5), "a second run notified again") // 4 already received
    }

    // Read with SQL rather than the repository, whose queries are filtered by the tenant
    private fun statuses(): Map<Long, MatchStatus> =
        jdbc.queryForList("SELECT id, status FROM T_MATCH").associate { row ->
            (row["id"] as Number).toLong() to MatchStatus.valueOf(row["status"] as String)
        }

    private fun proposedAt(): Map<Long, Any?> =
        jdbc.queryForList("SELECT id, proposed_at FROM T_MATCH WHERE status = 'PROPOSED'").associate { row ->
            (row["id"] as Number).toLong() to row["proposed_at"]
        }
}
