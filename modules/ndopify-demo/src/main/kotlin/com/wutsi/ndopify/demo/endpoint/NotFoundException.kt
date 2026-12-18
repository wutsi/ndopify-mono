package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorResponse
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * What the world doesn't hold, or holds for another persona: answered `404` with the server's not-found [code]
 * (an `ErrorCode` constant), as the server answers an id of another tenant or party.
 */
class NotFoundException(val code: String) : RuntimeException(code)

@RestControllerAdvice
class NotFoundAdvice {
    @ExceptionHandler(NotFoundException::class)
    fun notFound(ex: NotFoundException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse(Error(code = ex.code)))
}
