package com.wutsi.ndopify.match.server.job

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The 24-hour interest nudge, end to end: one grouped message per search, once, and the 48-hour job ignores likes. */
@Sql(value = ["/db/test/clean.sql", "/db/test/match/InterestNudgeJob.sql"])
class InterestNudgeJobTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var jobs: MatchJobs

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Value("\${ndopify.match.interest-nudge.delay-hours}")
    private var delayHours: Long = 0

    @Value("\${ndopify.match.interest-nudge.batch-size}")
    private var batchSize: Int = 0

    @Value("\${ndopify.match.interest-nudge.cron}")
    private lateinit var cron: String

    @Test
    fun `AC2 - one grouped e-mail per search with every unbooked liked listing`() {
        jobs.nudgeInterestsWithoutVisit()

        assertTrue(smtp.waitForIncomingEmail(5000, 3), "one e-mail per due search")
        assertFalse(smtp.waitForIncomingEmail(1000, 4), "no e-mail for the other searches")
        assertEquals(3, smtp.receivedMessages.size)

        val first = message("kim.possible@gmail.com")
        assertEquals(
            "Ndopify: Ray Sponsible s'intéresse à plusieurs biens : « Liked apartment » · mandat 1",
            first.subject,
        )
        val body = first.content.toString()
        assertTrue(body.contains("Ray Sponsible"))
        assertTrue(body.contains("Liked apartment"))
        assertTrue(body.contains("240 000 FCFA"))
        assertTrue(body.contains("Liked studio"))
        assertTrue(body.contains("150 000 FCFA"))
        assertTrue(body.contains("https://partner.ndopify.com/mandates/1"))
        assertTrue(body.contains("https://wa.me/237600000001"))
        listOf(
            "Visit requested",
            "Visit confirmed",
            "Visit checked in",
            "Visit completed",
            "Visit expired",
            "Visit cancelled",
            "Already nudged",
            "Rented listing",
            "Closed search listing",
            "Non-like listing",
            "Other search like",
        ).forEach { assertFalse(body.contains(it), "$it must be left out of the nudge") }

        val second = message("other.agent@gmail.com")
        assertEquals(
            "Other: Other Customer s'intéresse à un bien : « Other tenant listing » · mandat 4",
            second.subject,
        )
        val otherBody = second.content.toString()
        assertTrue(otherBody.contains("Other Customer"))
        assertTrue(otherBody.contains("Other tenant listing"))
        assertTrue(otherBody.contains("https://other.ndopify.com/mandates/4"))
        assertFalse(otherBody.contains("Liked apartment"))
        assertFalse(otherBody.contains("Ray Sponsible"))

        assertNotNull(agentVisitNudgedAt(1L))
        assertNotNull(agentVisitNudgedAt(2L))
        assertNotNull(agentVisitNudgedAt(41L))
        assertNotNull(agentVisitNudgedAt(21L))
    }

    @Test
    fun `AC3 - a visit or an ineligible listing suppresses the nudge`() {
        jobs.nudgeInterestsWithoutVisit()

        assertTrue(smtp.waitForIncomingEmail(5000, 3))
        assertFalse(smtp.waitForIncomingEmail(1000, 4))

        listOf(3L, 4L, 5L, 6L, 7L, 8L, 13L).forEach { assertNull(agentVisitNudgedAt(it), "visited match $it") }
        assertNull(agentVisitNudgedAt(10L)) // Listing rented
        assertNull(agentVisitNudgedAt(12L)) // Mandate closed
        assertNull(agentVisitNudgedAt(11L)) // Non-like: not a 24-hour nudge
        assertFalse(smtp.receivedMessages.any { it.allRecipients.single().toString().contains("lea.autre") })
    }

    @Test
    fun `AC4 - nudged once without new likes`() {
        jobs.nudgeInterestsWithoutVisit()
        assertTrue(smtp.waitForIncomingEmail(5000, 3))
        val marked1 = agentVisitNudgedAt(1L)
        val marked2 = agentVisitNudgedAt(2L)

        jobs.nudgeInterestsWithoutVisit()

        assertFalse(smtp.waitForIncomingEmail(1000, 4), "no second nudge")
        assertEquals(3, smtp.receivedMessages.size)
        assertEquals(marked1, agentVisitNudgedAt(1L))
        assertEquals(marked2, agentVisitNudgedAt(2L))
    }

    @Test
    fun `AC4 - due searches are nudged oldest first`() {
        jobs.nudgeInterestsWithoutVisit()

        assertTrue(smtp.waitForIncomingEmail(5000, 3), "one e-mail per due search")
        val recipients = smtp.receivedMessages.map { it.allRecipients.single().toString() }
        assertEquals(3, recipients.size)
        assertTrue(recipients[0].contains("older.agent@gmail.com"), "oldest due search first: $recipients")
        assertTrue(recipients[1].contains("kim.possible@gmail.com"), "then the next of the same tenant: $recipients")
        assertTrue(recipients[2].contains("other.agent@gmail.com"), "then the next tenant: $recipients")
    }

    @Test
    fun `AC5 - the 48-hour nudge still skips likes and nudges non-like accepted matches`() {
        jobs.nudgeInterestsWithoutVisit()
        assertTrue(smtp.waitForIncomingEmail(5000, 3))

        jobs.nudgeAcceptedWithoutVisitAgent()

        assertTrue(smtp.waitForIncomingEmail(5000, 4), "only the non-like accepted match is nudged at 48 h")
        assertFalse(smtp.waitForIncomingEmail(1000, 5))
        val mail = message("lea.autre@gmail.com")
        assertEquals(
            "Ndopify: Ray Sponsible attend une visite pour « Non-like listing » · mandat 2",
            mail.subject,
        )
        assertTrue(mail.content.toString().contains("Non-like listing"))
        assertNotNull(agentVisitNudgedAt(11L)) // Non-like nudged by the 48-hour job
        assertNull(agentVisitNudgedAt(7L)) // Expired-visit like: excluded from the 48-hour job too
        assertNull(agentVisitNudgedAt(8L)) // Cancelled-visit like: same
    }

    @Test
    fun `AC8 - configured defaults and inactive tenant isolation`() {
        assertEquals(24L, delayHours)
        assertEquals(100, batchSize)
        assertEquals("-", cron)

        jobs.nudgeInterestsWithoutVisit()

        assertTrue(smtp.waitForIncomingEmail(5000, 3))
        assertNull(agentVisitNudgedAt(31L))
        assertFalse(smtp.receivedMessages.any { it.allRecipients.single().toString().contains("inactive.agent") })
    }

    private fun message(recipient: String) =
        smtp.receivedMessages.first { it.allRecipients.single().toString().contains(recipient) }

    private fun agentVisitNudgedAt(id: Long): Any? =
        jdbc.queryForList("SELECT agent_visit_nudged_at FROM T_MATCH WHERE id = ?", id).single()["agent_visit_nudged_at"]
}
