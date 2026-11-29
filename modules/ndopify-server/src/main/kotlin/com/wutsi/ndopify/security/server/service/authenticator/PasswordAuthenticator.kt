package com.wutsi.ndopify.security.server.service.authenticator

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.refdata.server.service.ApplicationService
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.server.domain.AuthFactorEntity
import com.wutsi.ndopify.security.server.domain.UserEntity
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.AuthFactorService
import com.wutsi.ndopify.security.server.service.MembershipService
import com.wutsi.ndopify.security.server.service.PasswordEncryptor
import com.wutsi.ndopify.security.server.service.PasswordProperties
import com.wutsi.ndopify.security.server.service.UserApplicationService
import com.wutsi.ndopify.security.server.service.UserService
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Service
import java.time.Clock

@Service
@EnableConfigurationProperties(PasswordProperties::class)
class PasswordAuthenticator(
    userApplicationService: UserApplicationService,
    applicationService: ApplicationService,
    tokenService: AccessTokenService,
    authFactorService: AuthFactorService,
    membershipService: MembershipService,
    clock: Clock,
    userService: UserService,
    passwordEncryptor: PasswordEncryptor,
    private val properties: PasswordProperties,
) : AbstractPasswordAuthenticator(
    userApplicationService,
    applicationService,
    tokenService,
    authFactorService,
    membershipService,
    clock,
    userService,
    passwordEncryptor
) {
    override fun getAuthType(): AuthType {
        return AuthType.PASSWORD
    }

    /**
     * Rejects every password while the account is locked (a right one included), and counts a wrong one: the last one
     * allowed locks the account, and a lock that expired restarts the count. A successful sign-in clears the count and
     * any expired lock. A password written before #359 (salted MD5) still verifies once, and is re-hashed to BCrypt
     * here: the returned row carries the new hash and the cleared count, so that `AbstractAuthenticator.onAuthenticated`'s
     * `saveLastLoggedIn` writes them with the login time instead of restoring the old ones. The row is read under a
     * write lock, as the OTP one.
     */
    override fun checkCredentials(request: AuthenticateRequest, user: UserEntity): AuthFactorEntity {
        val authFactor = authFactorService.findByUserAndAuthTypeForUpdateOrNull(user, AuthType.PASSWORD)
            ?: invalidCredentials(null)
        if (authFactor.isLocked(clock)) {
            throw ConflictException(error = lockedError(authFactor))
        }

        if (!passwordEncryptor.matches(request.secret!!, authFactor.data, authFactor.salt)) {
            invalidCredentials(authFactor)
        }

        val credential = if (passwordEncryptor.isLegacy(authFactor.data)) {
            authFactorService.rehash(authFactor, passwordEncryptor.encrypt(request.secret!!, null))
        } else {
            authFactor
        }
        return authFactorService.resetFailedAttempts(credential)
    }

    /**
     * A wrong password is counted even though the call fails: the last one allowed locks the account, and a lock that
     * expired restarts the count. The count is written in the caller's transaction, which must not roll it back with
     * the 409 (`AuthenticationService.authenticate`).
     */
    override fun invalidCredentials(authFactor: AuthFactorEntity?): Nothing {
        if (authFactor == null || authFactor.authType != AuthType.PASSWORD) {
            super.invalidCredentials(authFactor)
        }

        val saved = authFactorService.recordFailedAttempt(
            authFactor,
            properties.maxFailedAttempts,
            properties.lockDuration,
        )
        if (saved.isLocked(clock)) {
            throw ConflictException(error = lockedError(saved))
        }
        throw ConflictException(
            error = Error(
                code = ErrorCode.AUTH_INVALID_CREDENTIALS,
                data = mapOf("remainingAttempts" to properties.maxFailedAttempts - saved.failedAttempts),
            )
        )
    }

    private fun lockedError(authFactor: AuthFactorEntity) = Error(
        code = ErrorCode.AUTH_ACCOUNT_LOCKED,
        data = mapOf("lockedUntil" to authFactor.lockedUntil!!.toInstant().toString()),
    )
}
