package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.sandbox.security.SandboxAuthenticationFilter
import com.wutsi.ndopify.sandbox.security.SandboxTokenService
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateOtpRequest
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

/**
 * The sandbox's authentication routes, public in [SandboxAuthenticationFilter] as on the server:
 * - `POST /v1/auth/refresh`, which Partner Central calls to renew its cookie: a new sandbox token for the bearer's persona,
 *   or `401` when this run did not sign the bearer, since it checks its own bearer.
 * - `POST /v1/otp` and `POST /v1/auth`, the e-signature portal's e-mail code sign-in, with the fixed [SIGN_IN_CODE] for
 *   one persona ([Personas.CONTRACT_PARTY]) on that portal only: an exception to PRD-005 (§5, §9 #10) approved in #911.
 *   No e-mail is sent and nothing is kept, so the code works without being asked for, never expires and never locks.
 *   Neither the request nor the token is logged.
 */
@RestController
class AuthEndpoints(
    private val personas: Personas,
    private val tokens: SandboxTokenService,
) {
    companion object {
        /** A documented sandbox value, not a secret: it opens only this loopback mock. */
        const val SIGN_IN_CODE = "123456"
    }

    /** `404 USER_NOT_FOUND` for any address but the contract party's. */
    @PostMapping("/v1/otp")
    fun createOtp(@RequestBody request: CreateOtpRequest) {
        if (!isContractParty(request.email)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
    }

    /**
     * The server's refusals, in its order: `400 AUTH_TYPE_NOT_SUPPORTED`, `400 AUTH_MISSING_SECRET`, `409
     * AUTH_INVALID_CREDENTIALS` (the same for an unknown address and a wrong code), then `409 AUTH_ACCESS_DENIED` for
     * another application.
     */
    @PostMapping("/v1/auth")
    fun authenticate(@RequestBody request: AuthenticateRequest): AuthenticateResponse {
        if (request.authType != AuthType.OTP) throw BadRequestException(ErrorCode.AUTH_TYPE_NOT_SUPPORTED)
        if (request.secret == null) throw BadRequestException(ErrorCode.AUTH_MISSING_SECRET)
        if (!isContractParty(request.email) || request.secret != SIGN_IN_CODE) {
            throw ConflictException(ErrorCode.AUTH_INVALID_CREDENTIALS)
        }
        val persona = personas.byKey(Personas.CONTRACT_PARTY)!!
        if (request.applicationCode != persona.application) throw ConflictException(ErrorCode.AUTH_ACCESS_DENIED)
        return AuthenticateResponse(accessToken = tokens.issue(persona))
    }

    @PostMapping("/v1/auth/refresh")
    fun refresh(request: HttpServletRequest): ResponseEntity<Any> {
        val persona = SandboxAuthenticationFilter.bearer(request)
            ?.let { tokens.verify(it) }
            ?.let { personas.byUserId(it.userId) }
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse(Error(code = ErrorCode.AUTH_UNAUTHORIZED)))
        return ResponseEntity.ok(AuthenticateResponse(accessToken = tokens.issue(persona)))
    }

    private fun isContractParty(email: String): Boolean =
        email.trim().equals(personas.contractParty.email, ignoreCase = true)
}
