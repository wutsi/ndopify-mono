package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.mandate.dto.ConfirmMandateRequest
import com.wutsi.ndopify.mandate.dto.GetMandateConfirmationResponse
import com.wutsi.ndopify.mandate.server.service.MandateConfirmationService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * The public one-time confirmation link of a mandate created from a form: a read that resolves the link's state
 * without consuming it, and a write that confirms the address and dispatches the mandate. Both are public, so both are
 * enumerated in `PublicEndpoints.TENANT`. The errors and their order are [MandateConfirmationService]'s.
 */
@RestController
@RequestMapping("/v1/mandates")
class MandateConfirmationEndpoints(
    private val service: MandateConfirmationService,
) {
    @GetMapping("/confirmation")
    fun lookup(@RequestParam token: String): GetMandateConfirmationResponse =
        GetMandateConfirmationResponse(service.lookup(token))

    @PostMapping("/confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun confirm(@RequestBody @Valid request: ConfirmMandateRequest) {
        service.confirm(request.token)
    }
}
