package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController

/**
 * `POST /v1/parties/{id}/photo` (multipart): accepted and dropped. Its presign and attach are deliberately not served:
 * their `501` makes Partner Central fall back to this multipart post.
 */
@RestController
class PartyEndpoints(private val current: CurrentPersona) {
    @PostMapping("/v1/parties/{id}/photo")
    fun uploadPhoto(@PathVariable id: Long) {
        current.get().takeIf { it.agent.party.id == id } ?: throw NotFoundException(ErrorCode.PARTY_NOT_FOUND)
    }
}
