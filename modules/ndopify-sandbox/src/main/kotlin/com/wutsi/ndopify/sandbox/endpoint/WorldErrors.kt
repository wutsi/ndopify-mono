package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.error.dto.Parameter
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * What the world doesn't hold, or holds for another persona where the server hides it: answered `404` with the
 * server's not-found [code] (an `ErrorCode` constant), as the server answers an id of another tenant or party.
 */
class NotFoundException(val code: String) : RuntimeException(code)

/**
 * What the world holds for another persona where the server says so: answered `403` with the server's access-denied
 * [code], as the server answers a mandate, an assignment, a contract or a customer the caller may not read.
 */
class AccessDeniedException(val code: String) : RuntimeException(code)

/**
 * A request the server refuses for the entity's state or type (ex: the owner check of a SEARCH mandate): `400`.
 * [parameter] names the refused field when the server does.
 */
class BadRequestException(val code: String, val parameter: String? = null) : RuntimeException(code)

/** A request the server refuses for the entity's current state (ex: a contract no longer pending signature): `409`. */
class ConflictException(val code: String) : RuntimeException(code)

/** Answers the world's errors in the server's shape: an [ErrorResponse] with the server's code. */
@RestControllerAdvice
class WorldErrorAdvice {
    @ExceptionHandler(NotFoundException::class)
    fun notFound(ex: NotFoundException): ResponseEntity<ErrorResponse> = answer(HttpStatus.NOT_FOUND, ex.code)

    @ExceptionHandler(AccessDeniedException::class)
    fun accessDenied(ex: AccessDeniedException): ResponseEntity<ErrorResponse> = answer(HttpStatus.FORBIDDEN, ex.code)

    @ExceptionHandler(BadRequestException::class)
    fun badRequest(ex: BadRequestException): ResponseEntity<ErrorResponse> = ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(ErrorResponse(Error(code = ex.code, parameter = ex.parameter?.let { name -> Parameter(name = name) })))

    @ExceptionHandler(ConflictException::class)
    fun conflict(ex: ConflictException): ResponseEntity<ErrorResponse> = answer(HttpStatus.CONFLICT, ex.code)

    private fun answer(status: HttpStatus, code: String): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(status).body(ErrorResponse(Error(code = code)))
}
