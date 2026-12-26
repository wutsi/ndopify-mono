package com.wutsi.ndopify.offer.server.job

import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.offer.server.service.OfferAnswerService
import com.wutsi.ndopify.offer.server.service.OfferEmailService
import com.wutsi.ndopify.offer.server.service.OfferFinalPdfService
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OfferJobsTest {
    private val service = mock<OfferAnswerService>()
    private val finalPdfService = mock<OfferFinalPdfService>()
    private val emailService = mock<OfferEmailService>()
    private val tenantService = mock<TenantService>()
    private val jobs = OfferJobs(service, finalPdfService, emailService, tenantService)

    // The tenant set in TenantContext on each call
    private val tenants = mutableListOf<Long?>()

    @BeforeTest
    fun setUp() {
        doReturn(listOf(TenantEntity(id = 1L), TenantEntity(id = 2L))).whenever(tenantService).search(true)
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `expire - each active tenant, with its tenant set`() {
        doAnswer {
            tenants.add(TenantContext.get())
            2
        }.whenever(service).expireDue()

        jobs.expire()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get()) // Removed: the scheduler threads are reused
    }

    @Test
    fun `expire - a failing tenant doesn't stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(service).expireDue()

        jobs.expire()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }

    @Test
    fun `no active tenant - nothing to do`() {
        doReturn(emptyList<TenantEntity>()).whenever(tenantService).search(true)

        jobs.expire()

        assertEquals(emptyList<Long?>(), tenants)
    }

    @Test
    fun `finalPdf - each active tenant, with its tenant set`() {
        doAnswer {
            tenants.add(TenantContext.get())
            2
        }.whenever(finalPdfService).generateMissing()

        jobs.finalPdf()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get()) // Removed: the scheduler threads are reused
    }

    @Test
    fun `finalPdf - a failing tenant doesn't stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(finalPdfService).generateMissing()

        jobs.finalPdf()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }

    @Test
    fun `emailRetry - each active tenant, with its tenant set`() {
        doAnswer {
            tenants.add(TenantContext.get())
            2
        }.whenever(emailService).retryFailed()

        jobs.emailRetry()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get()) // Removed: the scheduler threads are reused
    }

    @Test
    fun `emailRetry - a failing tenant doesn't stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(emailService).retryFailed()

        jobs.emailRetry()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }
}
