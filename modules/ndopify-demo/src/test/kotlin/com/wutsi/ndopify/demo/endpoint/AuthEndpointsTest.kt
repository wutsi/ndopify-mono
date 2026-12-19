package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.security.DemoTokenService
import com.wutsi.ndopify.demo.world.DemoWorld
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import org.springframework.beans.factory.annotation.Autowired
import java.time.Clock
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthEndpointsTest : DemoTest() {
    @Autowired
    private lateinit var tokens: DemoTokenService

    @Autowired
    private lateinit var clock: Clock

    @Test
    fun `AC7 - refresh returns a new token for the same persona`() {
        val token = signIn(Personas.REJECTED_AGENT)

        val response = post("/v1/auth/refresh", token, null, AuthenticateResponse::class.java)

        assertEquals(200, response.statusCode.value())
        assertEquals(Personas.REJECTED_AGENT_ID, tokens.verify(response.body!!.accessToken)?.userId)
    }

    @Test
    fun `AC7 - refresh refuses a token this run did not sign`() {
        val foreign = DemoTokenService(clock).issue(Personas(DemoWorld(clock)).byKey(Personas.NEW_AGENT)!!)

        listOf(foreign, null).forEach { token ->
            val response = post("/v1/auth/refresh", token, null, ErrorResponse::class.java)

            assertEquals(401, response.statusCode.value())
            assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body!!.error.code)
        }
    }

    @Test
    fun `the refresh keeps the persona's application`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val response = post("/v1/auth/refresh", token, null, AuthenticateResponse::class.java)

        assertEquals(200, response.statusCode.value())
        val principal = tokens.verify(response.body!!.accessToken)!!
        assertEquals(Personas.CONTRACT_PARTY_ID, principal.userId)
        assertEquals(ApplicationCode.E_SIGNATURE, principal.application)
    }
}
