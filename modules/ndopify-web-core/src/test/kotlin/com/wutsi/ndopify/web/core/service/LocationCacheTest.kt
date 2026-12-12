package com.wutsi.ndopify.web.core.service

import com.wutsi.ndopify.refdata.dto.Location
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class LocationCacheTest {
    private val clock = MutableClock()
    private val cache = LocationCache(clock)
    private val requested = mutableListOf<List<Long>>()

    private fun load(ids: List<Long>): List<Location> {
        requested.add(ids)
        return ids.map { Location(id = it, name = "L$it") }
    }

    @Test
    fun `a second lookup of the same ids does not fetch`() {
        cache.lookup(listOf(1, 2), ::load)
        val result = cache.lookup(listOf(1, 2), ::load)

        assertEquals(listOf(listOf(1L, 2L)), requested)
        assertEquals(setOf(1L, 2L), result.keys)
    }

    @Test
    fun `only the ids it has never seen are fetched`() {
        cache.lookup(listOf(1, 2), ::load)
        val result = cache.lookup(listOf(2, 3), ::load)

        assertEquals(listOf(listOf(1L, 2L), listOf(3L)), requested)
        assertEquals(mapOf(2L to "L2", 3L to "L3"), result.mapValues { it.value.name })
    }

    @Test
    fun `an expired entry is fetched again`() {
        cache.lookup(listOf(1), ::load)
        clock.now = clock.now.plus(LocationCache.TTL).plusSeconds(1)
        cache.lookup(listOf(1), ::load)

        assertEquals(listOf(listOf(1L), listOf(1L)), requested)
    }

    @Test
    fun `an id the loader does not return is not cached`() {
        val calls = mutableListOf<List<Long>>()
        cache.lookup(listOf(1, 99)) { ids ->
            calls.add(ids)
            listOf(Location(id = 1, name = "L1"))
        }
        cache.lookup(listOf(1, 99)) { ids ->
            calls.add(ids)
            listOf(Location(id = 99, name = "L99"))
        }

        assertEquals(listOf(listOf(1L, 99L), listOf(99L)), calls)
    }

    private class MutableClock(var now: Instant = Instant.parse("2026-01-01T00:00:00Z")) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = now
    }
}
