package com.wutsi.ndopify.error.endpoint

import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.KycCaseEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.logger.KVLogger
import org.springframework.dao.CannotAcquireLockException
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.web.bind.MissingServletRequestParameterException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ControllerErrorHandlerTest {
    private val logger = mock<KVLogger>()
    private val handler = ControllerErrorHandler(logger)

    private fun request(traceId: String = "trace-666") =
        MockHttpServletRequest().apply { addHeader(HttpHeader.TRACE_ID, traceId) }

    @Test
    fun `unexpected exception - 500 with the code and trace id only`() {
        val response = handler.onException(
            request(),
            IllegalStateException("Table T_MANDATE is locked by transaction 42"),
        )

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
        assertEquals(ErrorCode.HTTP_INTERNAL, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertEquals("trace-666", response.body?.error?.traceId)
    }

    @Test
    fun `optimistic locking failure - 409 with the code and trace id only`() {
        val response = handler.onObjectOptimisticLockingFailureException(
            request(),
            ObjectOptimisticLockingFailureException(MandateEntity::class.java, 1L),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_VERSION_CONFLICT, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertEquals("trace-666", response.body?.error?.traceId)
    }

    @Test
    fun `lock not acquired - 409 with the code and trace id only`() {
        val response = handler.onPessimisticLockingFailureException(
            request(),
            CannotAcquireLockException("Deadlock found when trying to get lock; try restarting transaction"),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.HTTP_VERSION_CONFLICT, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertEquals("trace-666", response.body?.error?.traceId)
    }

    @Test
    fun `optimistic locking failure - 409 with the code of the entity`() {
        mapOf(
            AssignmentEntity::class.java to ErrorCode.ASSIGNMENT_NOT_PENDING,
            MandateEntity::class.java to ErrorCode.MANDATE_VERSION_CONFLICT,
            AgentEntity::class.java to ErrorCode.AGENT_VERSION_CONFLICT,
            ContractEntity::class.java to ErrorCode.CONTRACT_VERSION_CONFLICT,
            KycCaseEntity::class.java to ErrorCode.KYC_CASE_VERSION_CONFLICT,
            PartyEntity::class.java to ErrorCode.HTTP_VERSION_CONFLICT, // Not @Version-ed: the generic code
        ).forEach { (type, code) ->
            val response = handler.onObjectOptimisticLockingFailureException(
                MockHttpServletRequest(),
                ObjectOptimisticLockingFailureException(type, 1L),
            )

            assertEquals(HttpStatus.CONFLICT, response.statusCode, type.simpleName)
            assertEquals(code, response.body?.error?.code, type.simpleName)
        }
    }

    @Test
    fun `lock not acquired - 409`() {
        val response = handler.onPessimisticLockingFailureException(
            MockHttpServletRequest(),
            CannotAcquireLockException("Deadlock found when trying to get lock"),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.HTTP_VERSION_CONFLICT, response.body?.error?.code)
    }

    @Test
    fun `a WutsiException keeps its designed message`() {
        val error = Error(code = ErrorCode.HTTP_INVALID_PARAMETER, message = "The title is too long")
        val response = handler.onException(request(), BadRequestException(error))

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("The title is too long", response.body?.error?.message)
    }

    @Test
    fun `a framework 4xx keeps its message`() {
        val response = handler.onMissingServletRequestParameterException(
            request(),
            MissingServletRequestParameterException("limit", "int"),
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, response.body?.error?.code)
        assertNotNull(response.body?.error?.message)
    }

    @Test
    fun `the exception still reaches the logger`() {
        val ex = IllegalStateException("boom")
        handler.onException(request(), ex)

        verify(logger).setException(ex)
    }
}
