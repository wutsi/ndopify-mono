package com.wutsi.ndopify.contract.server.job

import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.contract.server.service.SignedContractService
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContractJobsTest {
    private val service = mock<ContractService>()
    private val signedContractService = mock<SignedContractService>()
    private val tenantService = mock<TenantService>()
    private val jobs = ContractJobs(service, signedContractService, tenantService)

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
            3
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
    fun `generateSignedContent - each active tenant, with its tenant set`() {
        doAnswer {
            tenants.add(TenantContext.get())
            1
        }.whenever(signedContractService).generateMissing()

        jobs.generateSignedContent()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }

    @Test
    fun `generateSignedContent - a failing tenant doesn't stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(signedContractService).generateMissing()

        jobs.generateSignedContent()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }

    @Test
    fun `renew - each active tenant, with its tenant set`() {
        doAnswer {
            tenants.add(TenantContext.get())
            1
        }.whenever(service).renewDue()

        jobs.renew()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }

    @Test
    fun `renew - a failing tenant doesn't stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(service).renewDue()

        jobs.renew()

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
    fun `remind - each active tenant, with its tenant set`() {
        doAnswer {
            tenants.add(TenantContext.get())
            1
        }.whenever(service).remindDue()

        jobs.remind()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }

    @Test
    fun `remind - a failing tenant doesn't stop the others`() {
        doAnswer {
            tenants.add(TenantContext.get())
            if (TenantContext.get() == 1L) throw IllegalStateException("boom")
            0
        }.whenever(service).remindDue()

        jobs.remind()

        assertEquals(listOf<Long?>(1L, 2L), tenants)
        assertNull(TenantContext.get())
    }
}
