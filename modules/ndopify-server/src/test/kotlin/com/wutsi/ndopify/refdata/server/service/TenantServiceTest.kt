package com.wutsi.ndopify.refdata.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.refdata.server.dao.TenantRepository
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.junit.jupiter.api.BeforeEach
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * The tenant cache: a row read once is served from memory until its TTL expires; a missing id is never cached.
 */
class TenantServiceTest {
    private val dao = mock<TenantRepository>()
    private val clock = mock<Clock>()
    private val tenant = TenantEntity(id = 1L, name = "Wutsi", active = true)

    private var now = Instant.parse("2026-12-12T09:00:00Z")

    @BeforeEach
    fun setUp() {
        doReturn(now).whenever(clock).instant()
    }

    private fun service(ttl: Duration = ONE_DAY) = TenantService(dao, clock, TenantCacheProperties(ttl))

    private fun advance(duration: Duration) {
        now = now.plus(duration)
        doReturn(now).whenever(clock).instant()
    }

    @Test
    fun `findByIdOrNull - a second read within the ttl serves the row from memory`() {
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        val service = service()

        assertEquals(tenant, service.findByIdOrNull(1L))
        assertEquals(tenant, service.findByIdOrNull(1L))

        verify(dao, times(1)).findById(1L)
    }

    @Test
    fun `findByIdOrNull - a read at the ttl reads the row again`() {
        val updated = TenantEntity(id = 1L, name = "Wutsi SA", active = true)
        doReturn(Optional.of(tenant)).doReturn(Optional.of(updated)).whenever(dao).findById(1L)
        val service = service()

        assertEquals(tenant, service.findByIdOrNull(1L))
        advance(ONE_DAY)

        assertEquals(updated, service.findByIdOrNull(1L))
        verify(dao, times(2)).findById(1L)
    }

    @Test
    fun `findByIdOrNull - a miss is not cached`() {
        doReturn(Optional.empty<TenantEntity>()).whenever(dao).findById(999L)
        val service = service()

        assertNull(service.findByIdOrNull(999L))
        assertNull(service.findByIdOrNull(999L))

        verify(dao, times(2)).findById(999L)
    }

    @Test
    fun `findByIdOrNull - each id keeps its own row`() {
        val other = TenantEntity(id = 2L, name = "Other", active = true)
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        doReturn(Optional.of(other)).whenever(dao).findById(2L)
        val service = service()

        assertEquals(tenant, service.findByIdOrNull(1L))
        assertEquals(other, service.findByIdOrNull(2L))
        assertEquals(tenant, service.findByIdOrNull(1L))
        assertEquals(other, service.findByIdOrNull(2L))

        verify(dao, times(1)).findById(1L)
        verify(dao, times(1)).findById(2L)
    }

    @Test
    fun `findById - answers from the row findByIdOrNull cached`() {
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        val service = service()

        service.findByIdOrNull(1L)

        assertEquals(tenant, service.findById(1L))
        verify(dao, times(1)).findById(1L)
    }

    @Test
    fun `findById - throws TENANT_NOT_FOUND when the row disappeared after the ttl`() {
        doReturn(Optional.of(tenant)).doReturn(Optional.empty<TenantEntity>()).whenever(dao).findById(1L)
        val service = service()
        service.findByIdOrNull(1L)
        advance(ONE_DAY)

        val ex = assertFailsWith<NotFoundException> { service.findById(1L) }

        assertEquals(ErrorCode.TENANT_NOT_FOUND, ex.error.code)
        verify(dao, times(2)).findById(1L)
    }

    @Test
    fun `findByIdOrNull - a ttl of zero reads the row on every call`() {
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        val service = service(Duration.ZERO)

        service.findByIdOrNull(1L)
        service.findByIdOrNull(1L)

        verify(dao, times(2)).findById(1L)
    }

    @Test
    fun `findByIdOrNull - a ttl of zero never consults the clock`() {
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        val service = service(Duration.ZERO)

        service.findByIdOrNull(1L)

        verify(clock, never()).instant()
    }

    private companion object {
        val ONE_DAY: Duration = Duration.ofDays(1)
    }
}
