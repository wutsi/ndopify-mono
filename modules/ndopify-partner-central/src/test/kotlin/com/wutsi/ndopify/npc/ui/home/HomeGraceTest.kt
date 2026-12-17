package com.wutsi.ndopify.npc.ui.home

import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeGraceTest {
    private val now = Instant.parse("2026-12-15T10:00:00Z").toEpochMilli()

    @Test
    fun `AC3 - inclusive cutoff`() {
        val from = HomeGrace.from(now, 7)

        assertEquals(Instant.ofEpochMilli(now).minus(Duration.ofDays(7)), from)
        assertTrue(HomeGrace.within(from.toEpochMilli(), from))
        assertFalse(HomeGrace.within(from.toEpochMilli() - 1, from))
        assertFalse(HomeGrace.within(null, from))
    }
}
