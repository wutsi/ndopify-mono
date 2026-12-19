package com.wutsi.ndopify.onboarding.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import org.mockito.Mockito.clearInvocations
import org.slf4j.LoggerFactory
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.io.InputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingPhotoServiceTest {
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val draftPhotoDao = mock<OnboardingDraftPhotoRepository>()
    private val directUpload = mock<DirectUploadService>()
    private val storageProvider = mock<StorageServiceProvider>()
    private val storage = mock<StorageService>()
    private val service = OnboardingPhotoService(draftPhotoDao, directUpload, storageProvider, clock)
    private val draft = OnboardingDraftEntity(id = DRAFT_ID, agentId = 20L, step = OnboardingStep.PHOTOS)

    @Test
    fun `AC2 - accept stores a valid image under the draft prefix and saves its ordered row`() {
        val bytes = Images.png(1, 1)
        doReturn(0L).whenever(draftPhotoDao).countByDraftId(DRAFT_ID)
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())
        doReturn(storage).whenever(storageProvider).get()
        doAnswer { it.arguments[0] }.whenever(draftPhotoDao).save(any())

        val outcome = service.accept(
            draft,
            IncomingPhoto(bytes = bytes, declaredSize = bytes.size.toLong(), fileName = "living-room.png"),
        )

        assertEquals(PhotoOutcome.Accepted(1), outcome)
        val pathCaptor = argumentCaptor<String>()
        val streamCaptor = argumentCaptor<InputStream>()
        verify(storage).store(pathCaptor.capture(), streamCaptor.capture(), eq("image/png"))
        val path = pathCaptor.firstValue
        assertTrue(path.matches(Regex("onboarding/drafts/$DRAFT_ID/[0-9a-f-]{36}\\.png")), path)
        assertTrue(streamCaptor.firstValue.readBytes().contentEquals(bytes))
        verify(storage, never()).publicUrl(any())

        val rowCaptor = argumentCaptor<OnboardingDraftPhotoEntity>()
        verify(draftPhotoDao).save(rowCaptor.capture())
        val row = rowCaptor.firstValue
        assertEquals(DRAFT_ID, row.draftId)
        assertEquals(path, row.path)
        assertEquals("image/png", row.mimeType)
        assertEquals(bytes.size.toLong(), row.sizeBytes)
        assertEquals(Date(clock.millis()), row.createdAt)
    }

    @Test
    fun `AC2 - accept handles JPEG, PNG and WEBP and reports the new count`() {
        val webp = javaClass.getResourceAsStream("/files/identity/cm/passport.webp")!!.readBytes()
        val cases = listOf(
            Triple(Images.png(1, 1), "image/png", "png"),
            Triple(Images.jpeg(1, 1), "image/jpeg", "jpg"),
            Triple(webp, "image/webp", "webp"),
        )
        doReturn(4L).whenever(draftPhotoDao).countByDraftId(DRAFT_ID)
        doReturn(storage).whenever(storageProvider).get()
        doAnswer { it.arguments[0] }.whenever(draftPhotoDao).save(any())

        for ((bytes, mimeType, extension) in cases) {
            doReturn(mimeType).whenever(directUpload).check(bytes, bytes.size.toLong())
            clearInvocations(storage, draftPhotoDao)

            val outcome = service.accept(draft, IncomingPhoto(bytes = bytes, declaredSize = bytes.size.toLong()))

            assertEquals(PhotoOutcome.Accepted(5), outcome)
            val pathCaptor = argumentCaptor<String>()
            verify(storage).store(pathCaptor.capture(), any<InputStream>(), eq(mimeType))
            assertTrue(
                pathCaptor.firstValue.matches(Regex("onboarding/drafts/$DRAFT_ID/[0-9a-f-]{36}\\.$extension")),
                pathCaptor.firstValue,
            )
            val rowCaptor = argumentCaptor<OnboardingDraftPhotoEntity>()
            verify(draftPhotoDao).save(rowCaptor.capture())
            assertEquals(mimeType, rowCaptor.firstValue.mimeType)
            assertEquals(pathCaptor.firstValue, rowCaptor.firstValue.path)
        }
    }

    @Test
    fun `AC3 - accept refuses an unreadable, oversize or declared-oversize file without storing`() {
        doReturn(0L).whenever(draftPhotoDao).countByDraftId(DRAFT_ID)
        val pdf = "%PDF-1.7 not an image".toByteArray()
        doThrow(BadRequestException(Error(ErrorCode.HTTP_INVALID_PARAMETER)))
            .whenever(directUpload).check(pdf, pdf.size.toLong())
        val pixelBomb = Images.headerOnlyPng(100_000, 100_000)
        doThrow(BadRequestException(Error(ErrorCode.HTTP_INVALID_PARAMETER)))
            .whenever(directUpload).check(pixelBomb, pixelBomb.size.toLong())

        assertEquals(PhotoOutcome.Invalid, service.accept(draft, IncomingPhoto(bytes = null, declaredSize = 120L)))
        assertEquals(
            PhotoOutcome.Invalid,
            service.accept(draft, IncomingPhoto(bytes = pdf, declaredSize = pdf.size.toLong(), fileName = "dossier.pdf")),
        )
        assertEquals(
            PhotoOutcome.Invalid,
            service.accept(
                draft,
                IncomingPhoto(bytes = Images.png(1, 1), declaredSize = DirectUploadService.MAX_BYTES + 1),
            ),
        )
        assertEquals(
            PhotoOutcome.Invalid,
            service.accept(
                draft,
                IncomingPhoto(
                    bytes = ByteArray((DirectUploadService.MAX_BYTES + 1).toInt()),
                    declaredSize = 1L,
                ),
            ),
        )
        assertEquals(
            PhotoOutcome.Invalid,
            service.accept(draft, IncomingPhoto(bytes = pixelBomb, declaredSize = pixelBomb.size.toLong())),
        )
        assertEquals(PhotoOutcome.Invalid, service.accept(draft, IncomingPhoto(bytes = null)))

        verify(directUpload).check(pdf, pdf.size.toLong())
        verify(directUpload).check(pixelBomb, pixelBomb.size.toLong())
        verify(directUpload, times(2)).check(any<ByteArray>(), any())
        verify(storageProvider, never()).get()
        verify(draftPhotoDao, never()).save(any())
    }

    @Test
    fun `AC3 - accept refuses a 21st photo as Limit`() {
        doReturn(20L).whenever(draftPhotoDao).countByDraftId(DRAFT_ID)

        val outcome = service.accept(draft, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10L))

        assertEquals(PhotoOutcome.Limit, outcome)
        verify(draftPhotoDao, never()).save(any())
        verify(storageProvider, never()).get()
        verify(draftPhotoDao).countByDraftId(DRAFT_ID)
    }

    @Test
    fun `AC2 - a storage failure deletes the partial object and propagates`() {
        val bytes = Images.png(1, 1)
        doReturn(0L).whenever(draftPhotoDao).countByDraftId(DRAFT_ID)
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())
        doReturn(storage).whenever(storageProvider).get()
        doThrow(RuntimeException("disk full")).whenever(storage).store(any(), any(), any())

        val exception = assertFailsWith<RuntimeException> {
            service.accept(draft, IncomingPhoto(bytes = bytes, declaredSize = bytes.size.toLong()))
        }

        assertEquals("disk full", exception.message)
        val pathCaptor = argumentCaptor<String>()
        verify(storage).store(pathCaptor.capture(), any<InputStream>(), eq("image/png"))
        verify(storage).delete(pathCaptor.firstValue)
        verify(draftPhotoDao, never()).save(any())
    }

    @Test
    fun `AC2 - a save failure deletes the stored object and propagates`() {
        val bytes = Images.png(1, 1)
        doReturn(0L).whenever(draftPhotoDao).countByDraftId(DRAFT_ID)
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())
        doReturn(storage).whenever(storageProvider).get()
        doThrow(RuntimeException("db down")).whenever(draftPhotoDao).save(any())

        val exception = assertFailsWith<RuntimeException> {
            service.accept(draft, IncomingPhoto(bytes = bytes, declaredSize = bytes.size.toLong()))
        }

        assertEquals("db down", exception.message)
        val pathCaptor = argumentCaptor<String>()
        verify(storage).store(pathCaptor.capture(), any<InputStream>(), eq("image/png"))
        verify(storage).delete(pathCaptor.firstValue)
    }

    @Test
    fun `AC6 - clear deletes stored files and rows and logs no path or file name`() {
        val rows = listOf(
            OnboardingDraftPhotoEntity(
                id = 1L,
                draftId = DRAFT_ID,
                path = "onboarding/drafts/$DRAFT_ID/secret-first.png",
                mimeType = "image/png",
                sizeBytes = 3,
            ),
            OnboardingDraftPhotoEntity(
                id = 2L,
                draftId = DRAFT_ID,
                path = "onboarding/drafts/$DRAFT_ID/secret-second.jpg",
                mimeType = "image/jpeg",
                sizeBytes = 4,
            ),
        )
        doReturn(rows).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(storage).whenever(storageProvider).get()
        doThrow(RuntimeException("storage down")).whenever(storage).delete(rows[1].path)
        val logger = LoggerFactory.getLogger(OnboardingPhotoService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            service.clear(DRAFT_ID)
        } finally {
            logger.detachAppender(appender)
        }

        verify(draftPhotoDao).deleteByDraftId(DRAFT_ID)
        verify(storage).delete(rows[0].path)
        verify(storage).delete(rows[1].path)
        assertTrue(appender.list.isNotEmpty())
        assertTrue(appender.list.any { it.formattedMessage.contains("Failed to delete 1 of 2") })
        appender.list.forEach { event ->
            for (secret in listOf("secret-first", "secret-second", "onboarding/drafts", ".png", ".jpg")) {
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `F1 - clear deletes stored files only after commit and keeps them on rollback`() {
        val committed = OnboardingDraftPhotoEntity(
            id = 1L,
            draftId = DRAFT_ID,
            path = "onboarding/drafts/$DRAFT_ID/committed.png",
            mimeType = "image/png",
            sizeBytes = 3,
        )
        val rolledBack = OnboardingDraftPhotoEntity(
            id = 2L,
            draftId = DRAFT_ID,
            path = "onboarding/drafts/$DRAFT_ID/rolled-back.png",
            mimeType = "image/png",
            sizeBytes = 4,
        )
        doReturn(storage).whenever(storageProvider).get()

        doReturn(listOf(committed)).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        TransactionSynchronizationManager.initSynchronization()
        try {
            service.clear(DRAFT_ID)

            verify(draftPhotoDao).deleteByDraftId(DRAFT_ID)
            verify(storage, never()).delete(committed.path)
            TransactionSynchronizationManager.getSynchronizations().forEach { it.afterCommit() }
            verify(storage).delete(committed.path)
        } finally {
            TransactionSynchronizationManager.clearSynchronization()
        }

        clearInvocations(storage, draftPhotoDao)
        doReturn(listOf(rolledBack)).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        TransactionSynchronizationManager.initSynchronization()
        try {
            service.clear(DRAFT_ID)

            verify(draftPhotoDao).deleteByDraftId(DRAFT_ID)
            TransactionSynchronizationManager.getSynchronizations().forEach {
                it.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK)
            }
            verify(storage, never()).delete(rolledBack.path)
        } finally {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    companion object {
        private const val DRAFT_ID = 10L
    }
}
