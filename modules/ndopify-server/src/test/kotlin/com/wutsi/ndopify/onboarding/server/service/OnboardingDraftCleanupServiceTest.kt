package com.wutsi.ndopify.onboarding.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.slf4j.LoggerFactory
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingDraftCleanupServiceTest {
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val cutoff = Date(clock.millis() - 48L * 3_600_000)
    private val draftDao = mock<OnboardingDraftRepository>()
    private val draftPhotoDao = mock<OnboardingDraftPhotoRepository>()
    private val photoService = mock<OnboardingPhotoService>()
    private val service = OnboardingDraftCleanupService(draftDao, draftPhotoDao, photoService, clock, 48)

    private val stale = OnboardingDraftEntity(
        id = 10L,
        agentId = 20L,
        modifiedAt = Date(cutoff.time - 1),
        ownerFirstName = "Marie",
        ownerLastName = "Ngo",
        ownerEmail = "marie.ngo@example.test",
        ownerWhatsapp = "+237670000123",
    )
    private val fresh = OnboardingDraftEntity(
        id = 11L,
        agentId = 30L,
        modifiedAt = Date(cutoff.time + 1),
        ownerFirstName = "Paul",
        ownerLastName = "Mbarga",
        ownerEmail = "paul.mbarga@example.test",
        ownerWhatsapp = "+237670000456",
    )

    @BeforeTest
    fun setUp() {
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(any())
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
        KVLoggerThreadLocal.remove()
    }

    @Test
    fun `AC6 - tenant scoping and modifiedAt cutoff still hold`() {
        TenantContext.set(1L)
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)

        val count = service.expire()

        assertEquals(1, count)
        verify(draftDao).findByModifiedAtBefore(cutoff)
        val deleted = argumentCaptor<List<OnboardingDraftEntity>>()
        verify(draftDao).deleteAll(deleted.capture())
        assertEquals(listOf(stale), deleted.firstValue)
        verify(draftDao, never()).deleteAll(listOf(fresh))
        verify(draftPhotoDao, never()).findByDraftIdOrderById(fresh.id!!)
        verify(draftPhotoDao, never()).deleteByDraftId(fresh.id!!)
        assertEquals(1L, TenantContext.get()) // The tenant context is the caller's and stays untouched
    }

    @Test
    fun `expire deletes nothing when no draft is past the TTL`() {
        doReturn(emptyList<OnboardingDraftEntity>()).whenever(draftDao).findByModifiedAtBefore(cutoff)

        val count = service.expire()

        assertEquals(0, count)
        verify(draftDao).findByModifiedAtBefore(cutoff)
        verify(draftDao).deleteAll(emptyList<OnboardingDraftEntity>())
        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(photoService).deleteStored(emptyList())
    }

    @Test
    fun `AC6 - purge deletes the stored files of expired draft photos and keeps fresh drafts and files`() {
        TenantContext.set(1L)
        val first = photo(1L, "onboarding/drafts/10/first.png")
        val second = photo(2L, "onboarding/drafts/10/second.jpg")
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        doReturn(listOf(first, second)).whenever(draftPhotoDao).findByDraftIdOrderById(10L)

        val count = service.expire()

        assertEquals(1, count)
        verify(draftPhotoDao).findByDraftIdOrderById(10L)
        verify(draftPhotoDao).deleteByDraftId(10L)
        verify(photoService).deleteStored(listOf(first.path, second.path))
        val deleted = argumentCaptor<List<OnboardingDraftEntity>>()
        verify(draftDao).deleteAll(deleted.capture())
        assertEquals(listOf(stale), deleted.firstValue)
        verify(draftPhotoDao, never()).findByDraftIdOrderById(fresh.id!!)
        verify(draftPhotoDao, never()).deleteByDraftId(fresh.id!!)
        verify(photoService, never()).deleteStored(listOf("onboarding/drafts/11/fresh.png"))
    }

    @Test
    fun `AC6 - a storage delete failure does not fail the purge and logs no path`() {
        val storage = mock<StorageService>()
        val storageProvider = mock<StorageServiceProvider>()
        doReturn(storage).whenever(storageProvider).get()
        val realPhotoService = OnboardingPhotoService(
            draftPhotoDao,
            mock<DirectUploadService>(),
            storageProvider,
            clock,
        )
        val cleanup = OnboardingDraftCleanupService(draftDao, draftPhotoDao, realPhotoService, clock, 48)
        val path = "onboarding/drafts/10/secret-photo.jpg"
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        doReturn(listOf(photo(1L, path))).whenever(draftPhotoDao).findByDraftIdOrderById(10L)
        doThrow(RuntimeException("storage down")).whenever(storage).delete(path)
        val logger = LoggerFactory.getLogger(OnboardingPhotoService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            val count = cleanup.expire()
            assertEquals(1, count)
        } finally {
            logger.detachAppender(appender)
        }

        verify(draftPhotoDao).deleteByDraftId(10L)
        verify(draftDao).deleteAll(listOf(stale))
        verify(storage).delete(path)
        assertTrue(appender.list.any { it.formattedMessage.contains("Failed to delete 1 of 1") })
        appender.list.forEach { event ->
            for (secret in listOf("secret-photo", "onboarding/drafts/10")) {
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC6 - purge deletes stored files only after the transaction commits`() {
        val first = photo(1L, "onboarding/drafts/10/first.png")
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        doReturn(listOf(first)).whenever(draftPhotoDao).findByDraftIdOrderById(10L)
        TransactionSynchronizationManager.initSynchronization()
        try {
            service.expire()

            verify(photoService, never()).deleteStored(any<List<String>>())
            TransactionSynchronizationManager.getSynchronizations().forEach { it.afterCommit() }
            verify(photoService).deleteStored(listOf(first.path))
        } finally {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    @Test
    fun `expire logs only the count, never the drafts' personal data`() {
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        val logger = LoggerFactory.getLogger(OnboardingDraftCleanupService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            service.expire()
        } finally {
            logger.detachAppender(appender)
        }

        assertEquals(1, appender.list.size)
        assertEquals("Expired 1 onboarding draft(s)", appender.list.single().formattedMessage)
        assertTrue(
            appender.list.none { event ->
                listOf("Marie", "Ngo", "marie.ngo@example.test", "+237670000123")
                    .any { personal -> event.formattedMessage.contains(personal) }
            },
        )
    }

    private fun photo(id: Long, path: String) = OnboardingDraftPhotoEntity(
        id = id,
        draftId = 10L,
        path = path,
        mimeType = "image/jpeg",
        sizeBytes = 42,
    )
}
