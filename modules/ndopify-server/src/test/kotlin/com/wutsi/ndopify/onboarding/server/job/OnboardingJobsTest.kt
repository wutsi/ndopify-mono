package com.wutsi.ndopify.onboarding.server.job

import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.onboarding.server.service.OnboardingDraftCleanupService
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingJobsTest {
    private val cleanupService = mock<OnboardingDraftCleanupService>()
    private val tenantService = mock<TenantService>()
    private val jobs = OnboardingJobs(cleanupService, tenantService)

    // The tenant set in TenantContext on each call
    private val tenants = mutableListOf<Long?>()

    // Whether a KVLogger was installed on the scheduler thread during each call
    private val loggers = mutableListOf<Boolean>()

    private val tenant1 = TenantEntity(id = 1L)
    private val tenant2 = TenantEntity(id = 2L)

    @BeforeTest
    fun setUp() {
        doReturn(listOf(tenant1, tenant2)).whenever(tenantService).search(true)
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
        KVLoggerThreadLocal.remove()
    }

    @Test
    fun `expireDrafts - each active tenant, with its tenant set`() {
        doAnswer {
            tenants.add(TenantContext.get())
            loggers.add(KVLoggerThreadLocal.get() != null)
            2
        }.whenever(cleanupService).expire()

        jobs.expireDrafts()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        verify(cleanupService, times(2)).expire()
        assertTrue(loggers.all { it }) // A KVLogger was installed on the scheduler thread
        assertNull(TenantContext.get()) // Removed: the scheduler threads are reused
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `AC5 - the expiry job runs the cleanup once per active tenant in its tenant context and clears tenant context on failure`() {
        doAnswer {
            tenants.add(TenantContext.get())
            loggers.add(KVLoggerThreadLocal.get() != null)
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(cleanupService).expire()

        jobs.expireDrafts()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        verify(cleanupService, times(2)).expire()
        assertTrue(loggers.all { it })
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `expireDrafts - a failing tenant doesn't stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            loggers.add(KVLoggerThreadLocal.get() != null)
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(cleanupService).expire()

        jobs.expireDrafts()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        verify(cleanupService, times(2)).expire()
        assertTrue(loggers.all { it })
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `expireDrafts - no active tenant, nothing to do`() {
        doReturn(emptyList<TenantEntity>()).whenever(tenantService).search(true)

        jobs.expireDrafts()

        assertEquals(emptyList<Long?>(), tenants)
        verify(cleanupService, never()).expire()
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }
}
