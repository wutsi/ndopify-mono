package com.wutsi.ndopify.sandbox.world

import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class SandboxWorldTest {
    @Test
    fun `daysFromNowAt sets the tenant's local time, days after the start`() {
        val world = SandboxWorld(Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC))

        val slot = world.daysFromNowAt(2, LocalTime.of(10, 0), ZoneId.of("Africa/Douala"))

        assertEquals(Instant.parse("2026-12-20T09:00:00Z"), slot.toInstant())
    }
}
