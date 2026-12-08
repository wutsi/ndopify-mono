package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.ExchangeApiKeyRequest
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import com.wutsi.ndopify.security.dto.WhoAmIResponse
import com.wutsi.ndopify.security.server.service.ApiKeyExchangeService
import com.wutsi.ndopify.security.server.service.ApiKeyService
import com.wutsi.ndopify.security.server.service.CallerService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** An admin's own read-only keys (mint, list, revoke), the key exchange, and `whoami`. */
@RestController
@RequestMapping("/v1/api-keys")
class ApiKeyEndpoints(
    private val service: ApiKeyService,
    private val exchangeService: ApiKeyExchangeService,
    private val callerService: CallerService,
) {
    @PostMapping
    fun create(@Valid @RequestBody request: CreateApiKeyRequest): CreateApiKeyResponse =
        service.mint(callerService.getPrincipal(), request)

    @GetMapping
    fun list(): SearchApiKeyResponse = service.list(callerService.getPrincipal())

    @PostMapping("/{id}/revoke")
    fun revoke(@PathVariable id: Long): ApiKey = service.revoke(callerService.getPrincipal(), id)

    /** Called before the caller has a token: the tenant comes from the credential's `X-Tenant-ID` header. */
    @PostMapping("/exchange")
    fun exchange(@Valid @RequestBody request: ExchangeApiKeyRequest): AuthenticateResponse =
        exchangeService.exchange(request)

    /** The key's identity, from a token the exchange issued; never the key. */
    @GetMapping("/me")
    fun me(): WhoAmIResponse = exchangeService.me(callerService.getPrincipal())
}
