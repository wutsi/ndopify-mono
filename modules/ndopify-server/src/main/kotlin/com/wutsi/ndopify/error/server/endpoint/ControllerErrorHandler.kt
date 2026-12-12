package com.wutsi.ndopify.error.endpoint

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType.PARAMETER_TYPE_HEADER
import com.wutsi.ndopify.error.dto.ParameterType.PARAMETER_TYPE_PATH
import com.wutsi.ndopify.error.dto.ParameterType.PARAMETER_TYPE_PAYLOAD
import com.wutsi.ndopify.error.dto.ParameterType.PARAMETER_TYPE_QUERY
import com.wutsi.ndopify.error.server.exception.WutsiException
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.party.server.domain.KycCaseEntity
import com.wutsi.ndopify.platform.logger.KVLogger
import jakarta.servlet.http.HttpServletRequest
import org.springframework.dao.PessimisticLockingFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.http.HttpStatus.CONFLICT
import org.springframework.http.HttpStatus.FORBIDDEN
import org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR
import org.springframework.http.HttpStatus.UNAUTHORIZED
import org.springframework.http.ResponseEntity
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingPathVariableException
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.support.MissingServletRequestPartException
import org.springframework.web.servlet.resource.NoResourceFoundException

/**
 * Turns the server's errors into [ErrorResponse]s. A `WutsiException`'s designed `Error` and the framework 4xx
 * messages are echoed; an unexpected exception or a lock failure answers its code and trace id only, and its text
 * stays in the log (SEC-5).
 */
@RestControllerAdvice
class ControllerErrorHandler(private val logger: KVLogger) {
    @ExceptionHandler(Throwable::class)
    fun onException(request: HttpServletRequest, e: Throwable): ResponseEntity<ErrorResponse> {
        val error = if (e is WutsiException) e.error else null
        return handleException(
            request,
            code = error?.code ?: ErrorCode.HTTP_INTERNAL,
            status = status(e),
            e = e,
            parameter = error?.parameter,
            // Only a WutsiException's designed Error is echoed; an unexpected exception's text stays in the log (SEC-5)
            message = error?.message,
            data = error?.data,
            downstreamCode = error?.downstreamCode,
        )
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun onAccessDeniedException(request: HttpServletRequest, e: AccessDeniedException): ResponseEntity<ErrorResponse> =
        handleException(
            request,
            code = ErrorCode.HTTP_ACCESS_DENIED,
            status = FORBIDDEN,
            e = e,
            message = e.message,
        )

    // A @Version-ed entity changed between the read and the write of a transaction (concurrent requests). An offer is
    // then no longer the PENDING one the caller read
    @ExceptionHandler(ObjectOptimisticLockingFailureException::class)
    fun onObjectOptimisticLockingFailureException(
        request: HttpServletRequest,
        e: ObjectOptimisticLockingFailureException,
    ): ResponseEntity<ErrorResponse> =
        handleException(
            request,
            code = when (e.persistentClassName) {
                AssignmentEntity::class.java.name -> ErrorCode.ASSIGNMENT_NOT_PENDING
                MandateEntity::class.java.name -> ErrorCode.MANDATE_VERSION_CONFLICT
                MandateDocumentEntity::class.java.name -> ErrorCode.MANDATE_DOCUMENT_VERSION_CONFLICT
                ListingEntity::class.java.name -> ErrorCode.LISTING_VERSION_CONFLICT
                MatchEntity::class.java.name -> ErrorCode.MATCH_NOT_ACTIVE
                AgentEntity::class.java.name -> ErrorCode.AGENT_VERSION_CONFLICT
                ContractEntity::class.java.name -> ErrorCode.CONTRACT_VERSION_CONFLICT
                KycCaseEntity::class.java.name -> ErrorCode.KYC_CASE_VERSION_CONFLICT
                OfferEntity::class.java.name -> ErrorCode.OFFER_VERSION_CONFLICT
                else -> ErrorCode.HTTP_VERSION_CONFLICT
            },
            status = CONFLICT,
            e = e,
        )

    // A row lock not acquired (a deadlock, or a lock wait timeout) by concurrent requests: the caller's transaction is
    // rolled back, and can be retried once the data it read has been reloaded
    @ExceptionHandler(PessimisticLockingFailureException::class)
    fun onPessimisticLockingFailureException(
        request: HttpServletRequest,
        e: PessimisticLockingFailureException,
    ): ResponseEntity<ErrorResponse> =
        handleException(
            request,
            code = ErrorCode.HTTP_VERSION_CONFLICT,
            status = CONFLICT,
            e = e,
        )

    @ExceptionHandler(AuthenticationException::class)
    fun onAuthenticationException(
        request: HttpServletRequest,
        e: AuthenticationException,
    ): ResponseEntity<ErrorResponse> =
        handleException(
            request,
            code = ErrorCode.HTTP_AUTHENTICATION_FAILED,
            status = UNAUTHORIZED,
            e = e,
            message = e.message,
        )

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun onHttpRequestMethodNotSupportedException(
        request: HttpServletRequest,
        e: HttpRequestMethodNotSupportedException,
    ): ResponseEntity<ErrorResponse> =
        handleException(
            request,
            code = ErrorCode.HTTP_METHOD_NOT_SUPPORTED,
            status = HttpStatus.NOT_FOUND,
            e = e,
            message = e.message,
        )

    // No endpoint at this path (ex: an @OpsEndpoint, when they're disabled): 404, not an unexpected error
    @ExceptionHandler(NoResourceFoundException::class)
    fun onNoResourceFoundException(
        request: HttpServletRequest,
        e: NoResourceFoundException,
    ): ResponseEntity<ErrorResponse> =
        handleException(
            request,
            code = ErrorCode.HTTP_NOT_FOUND,
            status = HttpStatus.NOT_FOUND,
            e = e,
            message = e.message,
        )

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun onMissingServletRequestParameterException(
        request: HttpServletRequest,
        e: MissingServletRequestParameterException,
    ): ResponseEntity<ErrorResponse> =
        handleBadRequest(
            request,
            code = ErrorCode.HTTP_MISSING_PARAMETER,
            e = e,
            parameter = Parameter(
                name = e.parameterName,
                type = PARAMETER_TYPE_QUERY,
            ),
        )

    @ExceptionHandler(MissingServletRequestPartException::class)
    fun onMissingServletRequestPartException(
        request: HttpServletRequest,
        e: MissingServletRequestPartException,
    ): ResponseEntity<ErrorResponse> =
        handleBadRequest(
            request,
            code = ErrorCode.HTTP_MISSING_PARAMETER,
            e = e,
            parameter = Parameter(
                name = e.requestPartName,
                type = PARAMETER_TYPE_PAYLOAD,
            ),
        )

    @ExceptionHandler(MissingPathVariableException::class)
    fun onMissingPathVariableException(
        request: HttpServletRequest,
        e: MissingPathVariableException,
    ): ResponseEntity<ErrorResponse> =
        handleBadRequest(
            request,
            ErrorCode.HTTP_MISSING_PARAMETER,
            e,
            Parameter(
                name = e.variableName,
                type = PARAMETER_TYPE_PATH,
            ),
        )

    @ExceptionHandler(MissingRequestHeaderException::class)
    fun onMissingRequestHeaderException(
        request: HttpServletRequest,
        e: MissingRequestHeaderException,
    ): ResponseEntity<ErrorResponse> =
        handleBadRequest(
            request,
            ErrorCode.HTTP_MISSING_PARAMETER,
            e,
            Parameter(
                name = e.headerName,
                type = PARAMETER_TYPE_HEADER,
            ),
        )

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun onMethodArgumentNotValidException(
        request: HttpServletRequest,
        e: MethodArgumentNotValidException,
    ): ResponseEntity<ErrorResponse> =
        handleBadRequest(
            request,
            ErrorCode.HTTP_INVALID_PARAMETER,
            e,
            Parameter(
                name = e.parameter.parameterName ?: "",
            ),
        )

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun onMethodArgumentTypeMismatchException(
        request: HttpServletRequest,
        e: MethodArgumentTypeMismatchException,
    ): ResponseEntity<ErrorResponse> =
        handleBadRequest(
            request,
            ErrorCode.HTTP_INVALID_PARAMETER,
            e,
            Parameter(
                name = e.parameter.parameterName ?: "",
                value = e.value,
            ),
        )

    private fun handleBadRequest(
        request: HttpServletRequest,
        code: String,
        e: Throwable,
        parameter: Parameter? = null,
    ): ResponseEntity<ErrorResponse> =
        handleException(
            request,
            code,
            BAD_REQUEST,
            e,
            parameter,
            e.message,
        )

    private fun handleException(
        request: HttpServletRequest,
        code: String,
        status: HttpStatus,
        e: Throwable,
        parameter: Parameter? = null,
        message: String? = null,
        data: Map<String, Any>? = null,
        downstreamCode: String? = null,
    ): ResponseEntity<ErrorResponse> {
        val response = ErrorResponse(
            error = Error(
                code = code,
                traceId = request.getHeader(HttpHeader.TRACE_ID),
                parameter = parameter,
                message = message,
                data = data,
                downstreamCode = downstreamCode,
            ),
        )

        log(response.error, e)
        return ResponseEntity
            .status(status)
            .body(response)
    }

    private fun log(error: Error, e: Throwable) {
        logger.add("error_code", error.code)
        logger.add("error_message", error.message)
        logger.add("error_downstream_code", error.downstreamCode)
        logger.add("error_downstream_message", error.downstreamMessage)
        logger.add("error_parameter_name", error.parameter?.name)
        logger.add("error_parameter_value", error.parameter?.value)
        logger.add("error_parameter_type", error.parameter?.type)
        error.data?.forEach {
            logger.add("error_data_${it.key}", it.value)
        }

        logger.setException(e)
    }

    private fun status(e: Throwable): HttpStatus {
        val status = e::class.annotations.find { it is ResponseStatus } as ResponseStatus?
        return status?.value ?: INTERNAL_SERVER_ERROR
    }
}
