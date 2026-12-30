package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.QaSignInRequest
import com.wutsi.ndopify.security.server.service.QaSignInService
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** The TEST-only QA persona sign-in; absent unless `ndopify.qa.sign-in.enabled=true`. */
@RestController
@RequestMapping("/v1/qa")
@ConditionalOnProperty(name = ["ndopify.qa.sign-in.enabled"], havingValue = "true")
class QaSignInEndpoints(private val service: QaSignInService) {
    /**
     * Signs in as one of the fixed QA personas (`busy-agent`, `new-agent`, `rejected-agent`, `contract-party`) without
     * an e-mailed code, public by its own `X-QA-Secret` header and the `X-Tenant-ID` header, answering an access token
     * for the persona's application (Partner Central for the Agents, E-signature for `contract-party`). Errors, in
     * order: 401 [ErrorCode.AUTH_UNAUTHORIZED] when the secret is missing or wrong, 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] when `persona` is not a fixed key (the value is never echoed), 409
     * [ErrorCode.AUTH_ACCESS_DENIED] when the persona's account, tenant membership or access to its application is
     * absent.
     */
    @PostMapping("/sign-in")
    fun signIn(
        @RequestHeader(value = HttpHeader.QA_SECRET, required = false) secret: String?,
        @RequestBody request: QaSignInRequest,
    ): AuthenticateResponse = AuthenticateResponse(service.signIn(secret, request.persona))
}
