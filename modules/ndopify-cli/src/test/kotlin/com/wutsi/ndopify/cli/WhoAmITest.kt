package com.wutsi.ndopify.cli

import com.wutsi.ndopify.security.dto.WhoAmIResponse
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class WhoAmITest {
    private val response = WhoAmIResponse(
        userId = 11,
        email = "admin@example.com",
        tenantId = 1,
        tenantName = "Ndopify",
        scope = "read-only",
        expiresAt = Date.from(Instant.parse("2027-03-06T10:00:00Z")),
    )

    @Test
    fun `json - the contract keys in order`() {
        assertEquals(
            """{"userId":11,"email":"admin@example.com","tenantId":1,"tenantName":"Ndopify","scope":"read-only","expiresAt":${response.expiresAt.time}}""",
            WhoAmI.json(response),
        )
    }

    @Test
    fun `pretty - one line per fact, no colour`() {
        assertEquals(
            "user: admin@example.com (11)\ntenant: Ndopify (1)\nscope: read-only\nkey expires: 2027-03-06T10:00:00Z",
            WhoAmI.pretty(response),
        )
    }
}
