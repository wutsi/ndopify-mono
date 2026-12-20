package com.wutsi.ndopify.onboarding.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import org.mockito.Mockito.inOrder
import org.slf4j.LoggerFactory
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OnboardingDraftDiscardServiceTest {
    private val draftDao = mock<OnboardingDraftRepository>()
    private val photoService = mock<OnboardingPhotoService>()
    private val service = OnboardingDraftDiscardService(draftDao, photoService)

    private fun photo(path: String) = OnboardingDraftPhotoEntity(
        id = 1L,
        draftId = 10L,
        path = path,
        mimeType = "image/jpeg",
        sizeBytes = 42L,
    )

    @Test
    fun `AC6 - discard deletes the draft then its stored photo files without logging paths`() {
        val first = "onboarding/drafts/10/secret-first.jpg"
        val second = "onboarding/drafts/10/secret-second.png"
        doReturn(listOf(photo(first), photo(second))).whenever(photoService).list(10L)
        val logger = LoggerFactory.getLogger(OnboardingDraftDiscardService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            service.discard(10L)
        } finally {
            logger.detachAppender(appender)
        }

        val order = inOrder(photoService, draftDao)
        order.verify(photoService).list(10L)
        order.verify(draftDao).deleteById(10L)
        order.verify(photoService).deleteStored(listOf(first, second))
        assertTrue(appender.list.isEmpty())
    }

    @Test
    fun `AC6 - a draft delete failure propagates and never touches the stored files`() {
        doReturn(listOf(photo("onboarding/drafts/10/secret.jpg"))).whenever(photoService).list(10L)
        doThrow(RuntimeException("db down")).whenever(draftDao).deleteById(10L)

        assertFailsWith<RuntimeException> { service.discard(10L) }

        verify(photoService).list(10L)
        verify(photoService, never()).deleteStored(any<List<String>>())
    }

    @Test
    fun `AC6 - discard with no photo still deletes the draft and clears no file`() {
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(photoService).list(10L)

        service.discard(10L)

        verify(draftDao).deleteById(10L)
        verify(photoService).deleteStored(emptyList())
    }
}
