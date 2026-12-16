package com.wutsi.ndopify.visit.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/visit/VisitFixtures.sql", "/db/test/visit/SearchRecentVisitEndpoint.sql"])
class SearchRecentVisitEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Test
    fun `AC6 - ended-from keeps recent expired and completed visits`() {
        val visits = search("/v1/visits?status=EXPIRED&status=COMPLETED&ended-from=${at("2026-11-03", 12, 0)}")
        assertEquals(listOf(21L, 22L), visits.map { it.id }) // 20, 23, 26 old/null; 30 and 90 out of scope
    }

    @Test
    fun `AC6 - the ended-from boundary is inclusive`() {
        assertEquals(
            listOf(20L, 21L),
            search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-03", 0, 0)}").map { it.id },
        )
        assertEquals(
            listOf(21L),
            search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-03", 0, 1)}").map { it.id },
        )
        assertEquals(
            listOf(22L),
            search("/v1/visits?status=COMPLETED&ended-from=${at("2026-11-04", 12, 0)}").map { it.id },
        )
    }

    @Test
    fun `AC6 - expired expiry uses the later of the 48 h floor and the requested slot`() {
        assertEquals(
            listOf(21L),
            search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-05", 9, 0)}").map { it.id },
        )
        assertTrue(search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-05", 11, 0)}").isEmpty())
    }

    @Test
    fun `AC6 - other statuses are unaffected by ended-from`() {
        assertEquals(
            listOf(21L, 25L),
            search("/v1/visits?status=CONFIRMED&status=EXPIRED&ended-from=${at("2026-11-05", 0, 0)}").map { it.id },
        )
        assertEquals(
            listOf(24L),
            search("/v1/visits?status=CANCELLED&ended-from=${at("2026-11-05", 0, 0)}").map { it.id },
        )
        assertEquals(
            listOf(28L),
            search("/v1/visits?status=NO_SHOW&ended-from=${at("2026-11-05", 0, 0)}").map { it.id },
        )
    }

    @Test
    fun `AC6 - a status-less visit is unaffected by ended-from`() {
        assertEquals(
            listOf(21L, 27L, 28L, 22L, 25L, 24L),
            search("/v1/visits?ended-from=${at("2026-11-03", 12, 0)}").map { it.id },
        )
    }

    @Test
    fun `AC6 - without ended-from the search is unchanged`() {
        val visits = search("/v1/visits?status=EXPIRED&status=COMPLETED")
        assertEquals(setOf(20L, 21L, 22L, 23L, 26L), visits.map { it.id }.toSet())
    }

    @Test
    fun `AC6 - another agent is refused and another tenant stays hidden`() {
        val response = rest.getForEntity(
            "/v1/visits?agent-id=30&ended-from=${at("2026-11-03", 0, 0)}",
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.VISIT_ACCESS_DENIED, response.body?.error?.code)
        assertEquals(
            listOf(20L, 21L),
            search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-03", 0, 0)}").map { it.id },
        )
    }

    private fun search(url: String) =
        rest.getForEntity(url, SearchVisitResponse::class.java).body!!.visits

    // The fixture's wall-clock timestamps are read as UTC (the datasource's serverTimezone).
    private fun at(date: String, hour: Int, minute: Int): Instant =
        LocalDate.parse(date).atTime(LocalTime.of(hour, minute)).atZone(ZoneOffset.UTC).toInstant()
}
