package com.wutsi.ndopify.listing.server.event

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.listing.server.service.publisher.ListingPublisherService
import com.wutsi.ndopify.listing.server.service.verifier.ListingVerifierService
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListingEventListenerTest {
    private val service = mock<ListingService>()
    private val verifierService = mock<ListingVerifierService>()
    private val publisherService = mock<ListingPublisherService>()
    private val listener = ListingEventListener(service, verifierService, publisherService)

    @Test
    fun `published - the agent is notified, in its tenant`() {
        var tenantId: Long? = null
        doAnswer {
            tenantId = TenantContext.get()
            true
        }.whenever(service).sendPublishedNotification(10L)

        listener.onListingPublished(ListingPublishedEvent(listingId = 10L, tenantId = 7L))

        verify(service).sendPublishedNotification(10L)
        assertEquals(7L, tenantId)
        assertNull(TenantContext.get()) // Removed: the executor threads are reused
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `published - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendPublishedNotification(10L)

        listener.onListingPublished(ListingPublishedEvent(listingId = 10L, tenantId = 7L))

        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `sent back - the agent is notified, in its tenant`() {
        var tenantId: Long? = null
        doAnswer {
            tenantId = TenantContext.get()
            true
        }.whenever(service).sendSentBackNotification(10L)

        listener.onListingSentBack(ListingSentBackEvent(listingId = 10L, tenantId = 7L))

        verify(service).sendSentBackNotification(10L)
        assertEquals(7L, tenantId)
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `sent back - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendSentBackNotification(10L)

        listener.onListingSentBack(ListingSentBackEvent(listingId = 10L, tenantId = 7L))

        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `verification requested - the listing is verified in its tenant`() {
        doReturn(ListingEntity(id = 10L, tenantId = 1L, status = ListingStatus.UNDER_VERIFICATION))
            .whenever(service).findById(10L)
        var tenantId: Long? = null
        doAnswer {
            tenantId = TenantContext.get()
        }.whenever(verifierService).verify(any())

        listener.onListingVerificationRequested(ListingVerificationRequestedEvent(listingId = 10L, tenantId = 7L))

        verify(verifierService).verify(any())
        assertEquals(7L, tenantId)
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `verification requested - a listing that moved on is not verified`() {
        doReturn(ListingEntity(id = 10L, tenantId = 1L, status = ListingStatus.VERIFIED))
            .whenever(service).findById(10L)

        listener.onListingVerificationRequested(ListingVerificationRequestedEvent(listingId = 10L, tenantId = 7L))

        verify(verifierService, never()).verify(any())
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `verification requested - a failure is only logged`() {
        doReturn(ListingEntity(id = 10L, tenantId = 1L, status = ListingStatus.UNDER_VERIFICATION))
            .whenever(service).findById(10L)
        doThrow(IllegalStateException("boom")).whenever(verifierService).verify(any())

        listener.onListingVerificationRequested(ListingVerificationRequestedEvent(listingId = 10L, tenantId = 7L))

        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `publication requested - the listing is published in its tenant`() {
        val listing = ListingEntity(id = 10L, tenantId = 1L, status = ListingStatus.PUBLISHING)
        doReturn(listing).whenever(service).findById(10L)
        var tenantId: Long? = null
        doAnswer {
            tenantId = TenantContext.get()
            listing
        }.whenever(publisherService).publish(any())

        listener.onListingPublicationRequested(ListingPublicationRequestedEvent(listingId = 10L, tenantId = 7L))

        verify(publisherService).publish(any())
        assertEquals(7L, tenantId)
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `publication requested - a listing that moved on is not published`() {
        doReturn(ListingEntity(id = 10L, tenantId = 1L, status = ListingStatus.PUBLISHED))
            .whenever(service).findById(10L)

        listener.onListingPublicationRequested(ListingPublicationRequestedEvent(listingId = 10L, tenantId = 7L))

        verify(publisherService, never()).publish(any())
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `publication requested - a failure is only logged`() {
        doReturn(ListingEntity(id = 10L, tenantId = 1L, status = ListingStatus.PUBLISHING))
            .whenever(service).findById(10L)
        doThrow(IllegalStateException("boom")).whenever(publisherService).publish(any())

        listener.onListingPublicationRequested(ListingPublicationRequestedEvent(listingId = 10L, tenantId = 7L))

        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }
}
