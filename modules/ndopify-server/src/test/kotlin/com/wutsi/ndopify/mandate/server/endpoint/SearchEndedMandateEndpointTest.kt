package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/SearchEndedMandateEndpoint.sql"])
class SearchEndedMandateEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    companion object {
        private const val CUTOFF = "2026-12-10T00:00:00Z"
    }

    // User 11 is agent 20 (the caller), user 12 is agent 30, user 21 is tenant 2's agent 91
    override val roles: Array<String>
        get() = arrayOf("ROLE_USER")

    @Test
    fun `AC6 - closed-from keeps ended mandates closed at or after it`() {
        val mandates = search("agent-id=20&status=CLOSED&status=CANCELLED&closed-from=$CUTOFF")

        assertEquals(listOf(2L, 4L), mandates.map { it.id })
        assertEquals(Date.from(Instant.parse(CUTOFF)), mandates[0].closedAt)
        assertEquals(MandateStatus.CLOSED, mandates[0].status)
        assertEquals(Date.from(Instant.parse("2026-12-10T00:00:01Z")), mandates[1].closedAt)
        assertEquals(MandateStatus.CANCELLED, mandates[1].status)
    }

    @Test
    fun `AC6 - closed-from leaves other statuses unaffected`() {
        val mandates = search("agent-id=20&closed-from=$CUTOFF")

        assertEquals(listOf(1L, 2L, 4L), mandates.map { it.id })
        assertEquals(MandateStatus.APPROVED, mandates[0].status)
        assertNull(mandates[0].closedAt)
    }

    @Test
    fun `AC6 - without closed-from the search is unchanged`() {
        val mandates = search("agent-id=20")

        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), mandates.map { it.id })
        assertNull(mandates[0].closedAt)
        assertEquals(Date.from(Instant.parse(CUTOFF)), mandates[1].closedAt)
        assertNull(mandates[4].closedAt)
    }

    @Test
    fun `AC6 - agent and tenant restrictions still apply`() {
        // Agent 30's and tenant 2's recently ended mandates never appear in agent 20's search
        val own = search("agent-id=20&closed-from=$CUTOFF")
        assertEquals(listOf(1L, 2L, 4L), own.map { it.id })

        // A non-admin naming another agent is refused
        val refused = rest.getForEntity(
            "/v1/mandates?agent-id=30&closed-from=$CUTOFF",
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.FORBIDDEN, refused.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, refused.body?.error?.code)

        // Agent 30's own search is restricted to its mandates
        userId = 12L
        assertEquals(listOf(6L), search("closed-from=$CUTOFF").map { it.id })

        // Tenant 2 only sees its own recently ended mandate
        userId = 21L
        overrideTenantId = 2L
        assertEquals(listOf(7L), search("closed-from=$CUTOFF").map { it.id })
    }

    private fun search(query: String) =
        rest.getForEntity("/v1/mandates?$query", SearchMandateResponse::class.java).body!!.mandates
}
