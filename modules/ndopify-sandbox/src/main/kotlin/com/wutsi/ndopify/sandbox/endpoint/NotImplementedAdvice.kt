package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.NoHandlerFoundException
import org.springframework.web.servlet.resource.NoResourceFoundException

/**
 * A route or a method the mock does not serve: `501` [CODE], so that a page shows its normal error state instead of
 * data the world doesn't have. It logs one line with the method and the path only, never the query string or the
 * body, which may hold personal data.
 */
@RestControllerAdvice
class NotImplementedAdvice {
    companion object {
        const val CODE = "SANDBOX_NOT_IMPLEMENTED"
        private val LOGGER = LoggerFactory.getLogger(NotImplementedAdvice::class.java)
    }

    @ExceptionHandler(
        NoHandlerFoundException::class,
        NoResourceFoundException::class,
        HttpRequestMethodNotSupportedException::class,
    )
    fun notImplemented(request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        LOGGER.warn("not-implemented method={} path={}", request.method, request.requestURI)
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(ErrorResponse(Error(code = CODE)))
    }
}
