package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.NotFoundException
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

    fun findByUserAndAuthTypeOrNullOrCreate(
        user: UserEntity,
        authType: AuthType,
        data: String,
        salt: String? = null,
        ttl: Int? = null,
    ): AuthFactorEntity {
        val authFactor = findByUserAndAuthTypeOrNull(user, authType)
        val now = Date(clock.millis())
        return if (authFactor == null) {
            dao.save(
                AuthFactorEntity(
                    user = user,
                    authType = authType,
                    data = data,
                    salt = salt,
                    createdAt = now,
                    modifiedAt = now,
                    expiresAt = ttl?.let { Date(now.time + it * 1000L) }
                )
            )
        } else {
            dao.save(
                authFactor.copy(
                    data = data,
                    salt = salt,
                    modifiedAt = now,
                    expiresAt = ttl?.let { Date(now.time + it * 1000L) }
                )
            )
        }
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
     * Counts one wrong code, locking the account once [maxAttempts] is reached. A lock that expired starts the count
     * over: the last failure before it is not carried into the new streak.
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
