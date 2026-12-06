package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfferFinalPdfRecordServiceTest {
    private val offerDao = mock<OfferRepository>()
    private val service = OfferFinalPdfRecordService(offerDao)

    private val at = Date()
    private val path = "offer/12/OFF-2026-000042-0123456789abcdef0123456789abcdef.pdf"
    private val hash = "a".repeat(64)

    @Test
    fun `record stores the first copy`() {
        val offer = OfferEntity(id = 12L, number = "OFF-2026-000042")
        doReturn(offer).whenever(offerDao).findByIdForUpdate(12L)

        assertTrue(service.record(12L, path, hash, at))

        val saved = argumentCaptor<OfferEntity>()
        verify(offerDao).save(saved.capture())
        assertEquals(path, saved.firstValue.finalPdfPath)
        assertEquals(hash, saved.firstValue.finalPdfHash)
        assertEquals(at, saved.firstValue.finalPdfAt)
    }

    @Test
    fun `record keeps the first copy`() {
        val offer = OfferEntity(id = 12L, finalPdfPath = "offer/12/first.pdf")
        doReturn(offer).whenever(offerDao).findByIdForUpdate(12L)

        assertFalse(service.record(12L, path, hash, at))
        verify(offerDao, never()).save(any())
    }

    @Test
    fun `record an unknown offer`() {
        doReturn(null).whenever(offerDao).findByIdForUpdate(99L)

        assertFalse(service.record(99L, path, hash, at))
        verify(offerDao, never()).save(any())
    }

    @Test
    fun `record ignores the offer's status`() {
        // By the time the async generation runs, the offer may already be closed or fallen through: the
        // owner's signature row is the answer, not the offer's current status
        val offer = OfferEntity(id = 12L, status = OfferStatus.CLOSED_BY_ACCEPTANCE)
        doReturn(offer).whenever(offerDao).findByIdForUpdate(12L)

        assertTrue(service.record(12L, path, hash, at))
    }
}
