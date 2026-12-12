package com.wutsi.ndopify.security.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.TooManyRequestsException
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.server.dao.AuthFactorRepository
import com.wutsi.ndopify.security.server.domain.AuthFactorEntity
import com.wutsi.ndopify.security.server.domain.UserEntity
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthFactorServiceTest {
    private val dao = mock<AuthFactorRepository>()
    private val user = UserEntity(id = 10, email = "ray@gmail.com")
    private val now = Instant.parse("2026-11-15T10:00:00Z")
    private val service = AuthFactorService(dao, Clock.fixed(now, ZoneOffset.UTC))

    private val factor = AuthFactorEntity(id = 1, authType = AuthType.OTP, data = "hash", salt = "salt")

    private val nowDate = Date(now.toEpochMilli())
    private val rateLimit = OtpProperties.RateLimit(minInterval = Duration.ofMinutes(1), maxPerHour = 5)

    @BeforeTest
    fun setUp() {
        whenever(dao.save(any())).thenAnswer { it.arguments[0] as AuthFactorEntity }
    }

    @Test
    fun `first failure counts one`() {
        val saved = service.recordFailedAttempt(factor, 5, Duration.ofHours(1))

        assertEquals(1, saved.failedAttempts)
        assertNull(saved.lockedUntil)
    }

    @Test
    fun `fifth failure locks for the duration`() {
        val saved = service.recordFailedAttempt(factor.copy(failedAttempts = 4), 5, Duration.ofHours(1))

        assertEquals(5, saved.failedAttempts)
        assertEquals(now.toEpochMilli(), saved.lockedUntil!!.time - 3_600_000)
        assertTrue(saved.isLocked(Clock.fixed(now, ZoneOffset.UTC)))
    }

    @Test
    fun `an expired lock starts the count over`() {
        val expired = factor.copy(failedAttempts = 5, lockedUntil = Date(now.toEpochMilli() - 1000))

        val saved = service.recordFailedAttempt(expired, 5, Duration.ofHours(1))

        assertEquals(1, saved.failedAttempts)
        assertNull(saved.lockedUntil)
    }

    @Test
    fun `the first send opens the window`() {
        val saved = service.saveOtp(user, null, "hash", Date(now.toEpochMilli() + 300_000), nowDate, rateLimit)

        assertEquals(1, saved.sentCount)
        assertEquals(nowDate, saved.sentWindowStartedAt)
        assertEquals(nowDate, saved.lastSentAt)
    }

    @Test
    fun `a send before the minimum interval is refused`() {
        val lastSentAt = Date(now.toEpochMilli() - 30_000)
        val sent = factor.copy(lastSentAt = lastSentAt, sentCount = 1, sentWindowStartedAt = lastSentAt)

        val ex = assertFailsWith<TooManyRequestsException> {
            service.saveOtp(user, sent, "hash", Date(now.toEpochMilli() + 300_000), nowDate, rateLimit)
        }

        assertEquals(ErrorCode.AUTH_RATE_LIMITED, ex.error.code)
        assertEquals(Date(lastSentAt.time + 60_000).toInstant().toString(), ex.error.data?.get("retryAt"))
    }

    @Test
    fun `max sends in the window are refused`() {
        val windowStartedAt = Date(now.toEpochMilli() - 30 * 60_000)
        val sent = factor.copy(
            lastSentAt = windowStartedAt,
            sentCount = 5,
            sentWindowStartedAt = windowStartedAt,
        )

        val ex = assertFailsWith<TooManyRequestsException> {
            service.saveOtp(user, sent, "hash", Date(now.toEpochMilli() + 300_000), nowDate, rateLimit)
        }

        assertEquals(Date(windowStartedAt.time + 3_600_000).toInstant().toString(), ex.error.data?.get("retryAt"))
    }

    @Test
    fun `a window that expired restarts the count`() {
        val windowStartedAt = Date(now.toEpochMilli() - 61 * 60_000)
        val sent = factor.copy(
            lastSentAt = windowStartedAt,
            sentCount = 5,
            sentWindowStartedAt = windowStartedAt,
        )

        val saved = service.saveOtp(user, sent, "hash", Date(now.toEpochMilli() + 300_000), nowDate, rateLimit)

        assertEquals(1, saved.sentCount)
        assertEquals(nowDate, saved.sentWindowStartedAt)
    }

    @Test
    fun `a send resets the wrong-code count and the lock`() {
        val sent = factor.copy(
            failedAttempts = 3,
            lockedUntil = Date(now.toEpochMilli() + 60_000),
            lastSentAt = Date(now.toEpochMilli() - 120_000),
            sentCount = 2,
            sentWindowStartedAt = Date(now.toEpochMilli() - 120_000),
        )

        val saved = service.saveOtp(user, sent, "new-hash", Date(now.toEpochMilli() + 300_000), nowDate, rateLimit)

        assertEquals(0, saved.failedAttempts)
        assertNull(saved.lockedUntil)
        assertEquals("new-hash", saved.data)
        assertEquals(3, saved.sentCount)
        assertEquals(nowDate, saved.lastSentAt)
        assertEquals(sent.sentWindowStartedAt, saved.sentWindowStartedAt)
    }

    @Test
    fun `a refusal writes nothing`() {
        val windowStartedAt = Date(now.toEpochMilli() - 30 * 60_000)
        val sent = factor.copy(lastSentAt = windowStartedAt, sentCount = 5, sentWindowStartedAt = windowStartedAt)

        assertFailsWith<TooManyRequestsException> {
            service.saveOtp(user, sent, "hash", Date(now.toEpochMilli() + 300_000), nowDate, rateLimit)
        }

        verify(dao, never()).save(any())
    }

    @Test
    fun `reset clears the count and the lock`() {
        val saved = service.resetFailedAttempts(
            factor.copy(failedAttempts = 3, lockedUntil = Date(now.toEpochMilli() + 60_000)),
        )

        assertEquals(0, saved.failedAttempts)
        assertNull(saved.lockedUntil)
    }

    @Test
    fun `reset skips an untouched row`() {
        val saved = service.resetFailedAttempts(factor)

        assertEquals(factor, saved)
        verify(dao, never()).save(any())
    }

    @Test
    fun `reset keeps the hash and the last login`() {
        val loggedIn = factor.copy(failedAttempts = 2, lastLoggedInAt = Date(now.toEpochMilli() - 1000))

        val saved = service.resetFailedAttempts(loggedIn)

        assertEquals(loggedIn.data, saved.data)
        assertEquals(loggedIn.salt, saved.salt)
        assertEquals(loggedIn.lastLoggedInAt, saved.lastLoggedInAt)
    }

    @Test
    fun `consume clears the count and the lock`() {
        val saved = service.consume(
            factor.copy(failedAttempts = 3, lockedUntil = Date(now.toEpochMilli() + 60_000)),
        )

        assertEquals(0, saved.failedAttempts)
        assertNull(saved.lockedUntil)
    }
}
