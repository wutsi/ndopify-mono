package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.mandate.dto.ConfirmMandateRequest
import com.wutsi.ndopify.mandate.dto.GetMandateConfirmationResponse
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.sandbox.mail.ConfirmationToken
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * The confirmation link of the e-mail [MandateEndpoints.create] sends, public as on the server. The answer comes from
 * the token itself ([ConfirmationToken]) and the confirmation keeps nothing, so every click finds the request still to
 * confirm: no link is ever expired or already used. A token the sandbox did not issue is a
 * `404 MANDATE_CONFIRMATION_NOT_FOUND`.
 */
@RestController
@RequestMapping("/v1/mandates/confirmation")
class MandateConfirmationEndpoints {
    @GetMapping
    fun lookup(@RequestParam token: String): GetMandateConfirmationResponse = GetMandateConfirmationResponse(read(token))

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun confirm(@RequestBody request: ConfirmMandateRequest) {
        read(request.token)
    }

    private fun read(token: String): MandateConfirmation =
        ConfirmationToken.read(token) ?: throw NotFoundException(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND)
}
