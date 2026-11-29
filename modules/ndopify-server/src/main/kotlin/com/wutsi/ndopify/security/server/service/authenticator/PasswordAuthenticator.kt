package com.wutsi.ndopify.security.server.service.authenticator

import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.refdata.server.service.ApplicationService
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.server.domain.AuthFactorEntity
import com.wutsi.ndopify.security.server.domain.UserEntity
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.AuthFactorService
import com.wutsi.ndopify.security.server.service.MembershipService
import com.wutsi.ndopify.security.server.service.PasswordEncryptor
import com.wutsi.ndopify.security.server.service.UserApplicationService
import com.wutsi.ndopify.security.server.service.UserService
import org.springframework.stereotype.Service
import java.time.Clock

@Service
class PasswordAuthenticator(
    userApplicationService: UserApplicationService,
    applicationService: ApplicationService,
    tokenService: AccessTokenService,
    authFactorService: AuthFactorService,
    membershipService: MembershipService,
    clock: Clock,
    userService: UserService,
    passwordEncryptor: PasswordEncryptor,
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
     * A password written before #359 (salted MD5) still verifies once, and is re-hashed to BCrypt here: the returned
     * row carries the new hash, so that `AbstractAuthenticator.onAuthenticated`'s `saveLastLoggedIn` writes it with
     * the login time instead of restoring the old one. The row is read under a write lock, as the OTP one.
     */
    override fun checkCredentials(request: AuthenticateRequest, user: UserEntity): AuthFactorEntity {
        val authFactor = authFactorService.findByUserAndAuthTypeForUpdateOrNull(user, AuthType.PASSWORD)
            ?: invalidCredentials(null)

        if (!passwordEncryptor.matches(request.secret!!, authFactor.data, authFactor.salt)) {
            invalidCredentials(authFactor)
        }

        return if (passwordEncryptor.isLegacy(authFactor.data)) {
            authFactorService.rehash(authFactor, passwordEncryptor.encrypt(request.secret!!, null))
        } else {
            authFactor
        }
    }
}
