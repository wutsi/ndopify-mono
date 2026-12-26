package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.security.dto.GetUserResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController

/** `GET /v1/users/{id}`: the signed-in persona's user; any other id is a `404`. */
@RestController
class UserEndpoints(private val current: CurrentPersona) {
    @GetMapping("/v1/users/{id}")
    fun get(@PathVariable id: Long): GetUserResponse =
        GetUserResponse(
            user = current.get().user.takeIf { it.id == id } ?: throw NotFoundException(ErrorCode.USER_NOT_FOUND),
        )
}
