package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.security.DemoAuthenticationFilter
import com.wutsi.ndopify.demo.security.DemoTokenService
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController

/**
 * `POST /v1/auth/refresh`, which Partner Central calls to renew its cookie: a new demo token for the bearer's persona,
 * or `401` when this run did not sign the bearer. Public in [DemoAuthenticationFilter], since it checks its own bearer.
 */
@RestController
class AuthEndpoints(
    private val personas: Personas,
    private val tokens: DemoTokenService,
) {
    @PostMapping("/v1/auth/refresh")
    fun refresh(request: HttpServletRequest): ResponseEntity<Any> {
        val persona = DemoAuthenticationFilter.bearer(request)
            ?.let { tokens.verify(it) }
            ?.let { personas.byUserId(it.userId) }
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse(Error(code = ErrorCode.AUTH_UNAUTHORIZED)))
        return ResponseEntity.ok(AuthenticateResponse(accessToken = tokens.issue(persona)))
    }
}
