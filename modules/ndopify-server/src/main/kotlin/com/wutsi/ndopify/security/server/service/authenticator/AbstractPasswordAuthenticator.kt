package com.wutsi.ndopify.security.server.service.authenticator

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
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
import java.time.Clock

abstract class AbstractPasswordAuthenticator(
    userApplicationService: UserApplicationService,
    applicationService: ApplicationService,
    tokenService: AccessTokenService,
    authFactorService: AuthFactorService,
    membershipService: MembershipService,
    clock: Clock,

    private val userService: UserService,
    protected val passwordEncryptor: PasswordEncryptor,
) : AbstractAuthenticator(
    userApplicationService,
    applicationService,
    tokenService,
    authFactorService,
    membershipService,
    clock
) {
    override fun validateRequest(request: AuthenticateRequest) {
        if (request.secret == null) {
            throw BadRequestException(
                error = Error(
                    code = ErrorCode.AUTH_MISSING_SECRET
                )
            )
        }
    }

    override fun findUser(email: String): UserEntity {
        return userService.findByEmailOrNull(email)
            ?: throw ConflictException(
                error = Error(
                    code = ErrorCode.AUTH_INVALID_CREDENTIALS
                )
            )
    }

    override fun checkCredentials(request: AuthenticateRequest, user: UserEntity): AuthFactorEntity {
        val authFactor = authFactorService.findByUserAndAuthTypeOrNull(user, request.authType)
            ?: invalidCredentials(null)

        if (!passwordEncryptor.matches(request.secret!!, authFactor.data, authFactor.salt)) {
            invalidCredentials(authFactor)
        }

        return authFactor
    }

    /** What a wrong code answers: counts it in a subclass, e.g. to lock the account after too many. */
    protected open fun invalidCredentials(authFactor: AuthFactorEntity?): Nothing =
        throw ConflictException(
            error = Error(
                code = ErrorCode.AUTH_INVALID_CREDENTIALS
            )
        )
}
