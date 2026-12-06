package com.wutsi.ndopify.offer.server.event

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.offer.server.service.OfferFinalPdfService
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OfferFinalPdfEventListenerTest {
    private val service = mock<OfferFinalPdfService>()
    private val listener = OfferFinalPdfEventListener(service)

    // The tenant set in TenantContext on the call
    private var tenantId: Long? = null

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
        KVLoggerThreadLocal.remove()
    }

    private fun assertThreadCleaned() {
        assertNull(TenantContext.get()) // Removed: the executor threads are reused
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `an owner approval generates`() {
        doAnswer {
            tenantId = TenantContext.get()
            "offer/12/x.pdf"
        }.whenever(service).generate(12L)

        listener.onAnswered(
            OfferAnsweredEvent(offerId = 12L, tenantId = 1L, outcome = OfferOwnerOutcome.OWNER_APPROVED),
        )

        verify(service).generate(12L)
        assertEquals(1L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `an owner refusal generates`() {
        doReturn("offer/12/x.pdf").whenever(service).generate(12L)

        listener.onAnswered(
            OfferAnsweredEvent(offerId = 12L, tenantId = 1L, outcome = OfferOwnerOutcome.OWNER_REFUSED),
        )

        verify(service).generate(12L)
        assertThreadCleaned()
    }

    @Test
    fun `a buyer signature, a buyer refusal and an expiry do nothing`() {
        OfferAnswerOutcome.entries.forEach { outcome ->
            listener.onAnswered(OfferAnsweredEvent(offerId = 12L, tenantId = 1L, outcome = outcome))
        }

        verify(service, never()).generate(any<Long>())
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `a failing generation is logged, not thrown`() {
        doThrow(IllegalStateException("boom")).whenever(service).generate(12L)

        listener.onAnswered(
            OfferAnsweredEvent(offerId = 12L, tenantId = 1L, outcome = OfferOwnerOutcome.OWNER_APPROVED),
        )

        assertThreadCleaned()
    }
}
