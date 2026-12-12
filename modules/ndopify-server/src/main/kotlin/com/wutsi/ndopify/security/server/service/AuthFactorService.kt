package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.error.server.exception.TooManyRequestsException
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.server.dao.AuthFactorRepository
import com.wutsi.ndopify.security.server.domain.AuthFactorEntity
import com.wutsi.ndopify.security.server.domain.UserEntity
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.Date

@Service
open class AuthFactorService(
    private val dao: AuthFactorRepository,
    private val clock: Clock,
) {
    companion object {
        private const val ONE_HOUR_MS = 3_600_000L
    }

    private fun refuse(retryAt: Long): Nothing = throw TooManyRequestsException(
        error = Error(
            code = ErrorCode.AUTH_RATE_LIMITED,
            data = mapOf("retryAt" to Date(retryAt).toInstant().toString()),
        )
    )

    fun findById(id: Long): AuthFactorEntity {
        return dao.findById(id).orElseThrow {
            NotFoundException(
                error = Error(
                    code = ErrorCode.AUTH_FACTOR_NOT_FOUND,
                )
            )
        }
    }

    fun findByIdOrNull(id: Long): AuthFactorEntity? {
        return dao.findById(id).orElse(null)
    }

    fun findByUserAndAuthTypeOrNull(user: UserEntity, authType: AuthType): AuthFactorEntity? {
        return dao.findByUserAndAuthType(user, authType).orElse(null)
    }

    /**
     * The user's factor, locked for the rest of the transaction. A wrong code counts on the row it returns: two codes
     * sent in parallel must not both read the same count, or the lock would take as many failures as there are round
     * trips instead of as many codes as were guessed. Loaded before any other read of that row in the transaction.
     */
    fun findByUserAndAuthTypeForUpdateOrNull(user: UserEntity, authType: AuthType): AuthFactorEntity? {
        return dao.findByUserAndAuthTypeForUpdate(user, authType).orElse(null)
    }

    /**
     * Stores a new one-time code, counts the send, and resets the wrong-code count and the lock because the count
     * belongs to the code it protects: a member who requests a code can always recover from a stranger's guesses.
     * It refuses a send the limit forbids (429 `AUTH_RATE_LIMITED`, `data.retryAt`): at most `maxPerHour` sends in the
     * window its first send opened, and one per `minInterval`. A refusal is a no-op, so the stored code, its expiry,
     * its count and the mail that carries it stay as they were. The caller reads the row `FOR UPDATE`, so two parallel
     * requests cannot both pass the limit.
     */
    fun saveOtp(
        user: UserEntity,
        authFactor: AuthFactorEntity?,
        data: String,
        expiresAt: Date,
        now: Date,
        rateLimit: OtpProperties.RateLimit,
    ): AuthFactorEntity {
        val windowStartedAt = authFactor?.sentWindowStartedAt
            ?.takeIf { now.time - it.time < ONE_HOUR_MS }
        val sentCount = if (windowStartedAt == null) 0 else authFactor?.sentCount ?: 0
        val windowStart = windowStartedAt ?: now

        authFactor?.lastSentAt?.let { lastSentAt ->
            val retryAt = lastSentAt.time + rateLimit.minInterval.toMillis()
            if (now.time < retryAt) {
                refuse(retryAt)
            }
        }
        if (sentCount >= rateLimit.maxPerHour) {
            refuse(windowStart.time + ONE_HOUR_MS)
        }

        val row = (authFactor ?: AuthFactorEntity(user = user, authType = AuthType.OTP, createdAt = now))
            .copy(
                data = data,
                salt = null,
                modifiedAt = now,
                expiresAt = expiresAt,
                failedAttempts = 0,
                lockedUntil = null,
                lastSentAt = now,
                sentCount = sentCount + 1,
                sentWindowStartedAt = windowStart,
            )
        return dao.save(row)
    }

    /**
     * Replaces a legacy hash with a new one, in the caller's transaction. BCrypt stores its own salt, so the column is
     * cleared. Returns the saved row: the caller passes it on, so that `saveLastLoggedIn` writes this hash, not the
     * one the row held before.
     */
    fun rehash(authFactor: AuthFactorEntity, data: String): AuthFactorEntity {
        return dao.save(
            authFactor.copy(
                data = data,
                salt = null,
                modifiedAt = Date(clock.millis()),
            )
        )
    }

    fun saveLastLoggedIn(authFactor: AuthFactorEntity): AuthFactorEntity {
        val millis = clock.millis()
        return dao.save(
            authFactor.copy(
                lastLoggedInAt = Date(millis)
            )
        )
    }

    /** One-time codes can only be used once: expires the code as it's used to log in. */
    fun consume(authFactor: AuthFactorEntity): AuthFactorEntity {
        val millis = clock.millis()
        return dao.save(
            authFactor.copy(
                lastLoggedInAt = Date(millis),
                // Start of the previous second: DATETIME has no fractional seconds and MySQL rounds them, so `now`
                // could be stored up to 0.5s in the future, leaving the code usable until then.
                expiresAt = Date((millis / 1000 - 1) * 1000),
                failedAttempts = 0,
                lockedUntil = null,
            )
        )
    }

    /**
     * Clears a wrong-password streak and an expired lock after a successful sign-in, so that the next failure starts
     * at one. Writes nothing when the row is already clean; returns the row either way, for `saveLastLoggedIn`.
     */
    fun resetFailedAttempts(authFactor: AuthFactorEntity): AuthFactorEntity {
        if (authFactor.failedAttempts == 0 && authFactor.lockedUntil == null) {
            return authFactor
        }
        return dao.save(
            authFactor.copy(
                failedAttempts = 0,
                lockedUntil = null,
                modifiedAt = Date(clock.millis()),
            )
        )
    }

    /**
     * Counts one wrong code on the current code, locking it once [maxAttempts] is reached. A lock that expired starts
     * the count over: the last failure before it is not carried into the new streak. A new code clears the count and
     * the lock (`saveOtp`), so a stranger's guesses do not survive a resend.
     */
    fun recordFailedAttempt(
        authFactor: AuthFactorEntity,
        maxAttempts: Int,
        lockDuration: Duration,
    ): AuthFactorEntity {
        val millis = clock.millis()
        val attempts = if (authFactor.lockedUntil != null) 1 else authFactor.failedAttempts + 1
        return dao.save(
            authFactor.copy(
                failedAttempts = attempts,
                lockedUntil = if (attempts >= maxAttempts) Date(millis + lockDuration.toMillis()) else null,
                modifiedAt = Date(millis),
            )
        )
    }
}
