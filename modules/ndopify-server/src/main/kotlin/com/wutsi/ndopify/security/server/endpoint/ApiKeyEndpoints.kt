package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import com.wutsi.ndopify.security.server.service.ApiKeyService
import com.wutsi.ndopify.security.server.service.CallerService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** An admin's own read-only keys: mint, list and revoke. Only the mint returns a key's plaintext, once. */
@RestController
@RequestMapping("/v1/api-keys")
class ApiKeyEndpoints(
    private val service: ApiKeyService,
    private val callerService: CallerService,
) {
    @PostMapping
    fun create(@Valid @RequestBody request: CreateApiKeyRequest): CreateApiKeyResponse =
        service.mint(callerService.getPrincipal(), request)

    @GetMapping
    fun list(): SearchApiKeyResponse = service.list(callerService.getPrincipal())

    @PostMapping("/{id}/revoke")
    fun revoke(@PathVariable id: Long): ApiKey = service.revoke(callerService.getPrincipal(), id)
}
