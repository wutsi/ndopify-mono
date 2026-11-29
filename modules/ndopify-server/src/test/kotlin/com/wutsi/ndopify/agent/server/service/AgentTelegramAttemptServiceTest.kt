package com.wutsi.ndopify.agent.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argThat
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.dao.AgentTelegramAttemptRepository
import com.wutsi.ndopify.agent.server.domain.AgentTelegramAttemptEntity
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AgentTelegramAttemptServiceTest {
    private val dao = mock<AgentTelegramAttemptRepository>()
    private val now = Instant.parse("2026-11-15T10:00:00Z")
    private val service = AgentTelegramAttemptService(
        dao = dao,
        clock = Clock.fixed(now, ZoneOffset.UTC),
        properties = AgentTelegramProperties(
            tokenTtlMinutes = 15,
            maxFailedAttempts = 5,
            lockDuration = Duration.ofHours(1),
            globalMaxFailedAttempts = 50,
            globalLockDuration = Duration.ofMinutes(15),
        ),
    )

    init {
        whenever(dao.save(any())).thenAnswer { it.arguments[0] as AgentTelegramAttemptEntity }
        doReturn(global()).whenever(dao).findByChatIdForUpdate(AgentTelegramAttemptService.GLOBAL_CHAT_ID)
    }

    @Test
    fun `the first failure counts on the chat and the global rows`() {
        doReturn(null).whenever(dao).findByChatIdForUpdate(777L)

        val state = service.lock(777L)
        assertNull(state.retryAt)

        service.recordFailure(state)

        val saved = argumentCaptor<AgentTelegramAttemptEntity>()
        verify(dao, times(2)).save(saved.capture())
        val chat = saved.allValues.first { it.chatId == 777L }
        val global = saved.allValues.first { it.chatId == AgentTelegramAttemptService.GLOBAL_CHAT_ID }
        assertEquals(1, chat.failedAttempts)
        assertNull(chat.lockedUntil)
        assertEquals(1, global.failedAttempts)
    }

    @Test
    fun `the fifth failure locks the chat for an hour`() {
        doReturn(chat(failedAttempts = 4)).whenever(dao).findByChatIdForUpdate(777L)

        service.recordFailure(service.lock(777L))

        val saved = argumentCaptor<AgentTelegramAttemptEntity>()
        verify(dao, times(2)).save(saved.capture())
        val chat = saved.allValues.first { it.chatId == 777L }
        assertEquals(5, chat.failedAttempts)
        assertEquals(Date(now.toEpochMilli() + 3_600_000), chat.lockedUntil)
    }

    @Test
    fun `a locked chat is refused with its retry time`() {
        val until = Date(now.toEpochMilli() + 600_000)
        doReturn(chat(lockedUntil = until)).whenever(dao).findByChatIdForUpdate(777L)

        assertEquals(until, service.lock(777L).retryAt)
    }

    @Test
    fun `the global lock refuses a chat`() {
        val until = Date(now.toEpochMilli() + 300_000)
        doReturn(global(lockedUntil = until))
            .whenever(dao).findByChatIdForUpdate(AgentTelegramAttemptService.GLOBAL_CHAT_ID)
        doReturn(null).whenever(dao).findByChatIdForUpdate(777L)

        assertEquals(until, service.lock(777L).retryAt)
    }

    @Test
    fun `the fiftieth failure locks globally for fifteen minutes`() {
        doReturn(global(failedAttempts = 49))
            .whenever(dao).findByChatIdForUpdate(AgentTelegramAttemptService.GLOBAL_CHAT_ID)
        doReturn(null).whenever(dao).findByChatIdForUpdate(777L)

        service.recordFailure(service.lock(777L))

        val saved = argumentCaptor<AgentTelegramAttemptEntity>()
        verify(dao, times(2)).save(saved.capture())
        val global = saved.allValues.first { it.chatId == AgentTelegramAttemptService.GLOBAL_CHAT_ID }
        assertEquals(50, global.failedAttempts)
        assertEquals(Date(now.toEpochMilli() + 900_000), global.lockedUntil)
        assertEquals(1, saved.allValues.first { it.chatId == 777L }.failedAttempts)
    }

    @Test
    fun `an expired chat lock starts the streak over`() {
        doReturn(chat(failedAttempts = 5, lockedUntil = Date(now.toEpochMilli() - 1)))
            .whenever(dao).findByChatIdForUpdate(777L)

        val state = service.lock(777L)
        assertNull(state.retryAt)

        service.recordFailure(state)

        val saved = argumentCaptor<AgentTelegramAttemptEntity>()
        verify(dao, times(2)).save(saved.capture())
        val chat = saved.allValues.first { it.chatId == 777L }
        assertEquals(1, chat.failedAttempts)
        assertNull(chat.lockedUntil)
    }

    @Test
    fun `a reset clears the chat only`() {
        doReturn(chat(failedAttempts = 3, lockedUntil = Date(now.toEpochMilli() + 60_000)))
            .whenever(dao).findByChatIdForUpdate(777L)

        service.reset(service.lock(777L))

        val saved = argumentCaptor<AgentTelegramAttemptEntity>()
        verify(dao).save(saved.capture())
        assertEquals(777L, saved.firstValue.chatId)
        assertEquals(0, saved.firstValue.failedAttempts)
        assertNull(saved.firstValue.lockedUntil)
        verify(dao, never()).save(argThat<AgentTelegramAttemptEntity> { chatId == AgentTelegramAttemptService.GLOBAL_CHAT_ID })
    }

    @Test
    fun `a chat without a row is allowed`() {
        doReturn(null).whenever(dao).findByChatIdForUpdate(777L)

        val state = service.lock(777L)

        assertNull(state.chat)
        assertNull(state.retryAt)
    }

    @Test
    fun `a missing global row is created`() {
        doReturn(null).whenever(dao).findByChatIdForUpdate(AgentTelegramAttemptService.GLOBAL_CHAT_ID)
        doReturn(null).whenever(dao).findByChatIdForUpdate(777L)

        val state = service.lock(777L)

        assertEquals(AgentTelegramAttemptService.GLOBAL_CHAT_ID, state.global.chatId)
        assertEquals(0, state.global.failedAttempts)
        assertNull(state.retryAt)
    }

    private fun global(failedAttempts: Int = 0, lockedUntil: Date? = null) =
        AgentTelegramAttemptEntity(
            id = 1L,
            chatId = AgentTelegramAttemptService.GLOBAL_CHAT_ID,
            failedAttempts = failedAttempts,
            lockedUntil = lockedUntil,
        )

    private fun chat(failedAttempts: Int = 0, lockedUntil: Date? = null) =
        AgentTelegramAttemptEntity(
            id = 2L,
            chatId = 777L,
            failedAttempts = failedAttempts,
            lockedUntil = lockedUntil,
        )
}
