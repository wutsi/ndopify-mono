package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.customer.dto.GetCustomerResponse
import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import kotlin.test.Test
import kotlin.test.assertEquals

class CustomerEndpointsTest : DemoTest() {
    @Test
    fun `AC6 - an approved mandate's customer`() {
        val token = signIn(Personas.BUSY_AGENT)

        val customer = get("/v1/customers/2002", token, GetCustomerResponse::class.java).body!!.customer
        assertEquals("Claire", customer.party.firstName)
        assertEquals("Propriétaire (démo)", customer.party.lastName)
        assertEquals("Marc", get("/v1/customers/2003", token, GetCustomerResponse::class.java).body!!.customer.party.firstName)
    }

    @Test
    fun `AC7 - the offered mandate's customer is not the busy agent's to read`() {
        val token = signIn(Personas.BUSY_AGENT)

        val response = get("/v1/customers/2001", token, ErrorResponse::class.java)
        assertEquals(403, response.statusCode.value())
        assertEquals(ErrorCode.HTTP_ACCESS_DENIED, response.body!!.error.code)
    }

    @Test
    fun `AC7 - another persona cannot read it`() {
        val token = signIn(Personas.NEW_AGENT)

        listOf(2001L, 2002L, 2003L).forEach { id ->
            val response = get("/v1/customers/$id", token, ErrorResponse::class.java)
            assertEquals(403, response.statusCode.value(), "$id")
            assertEquals(ErrorCode.HTTP_ACCESS_DENIED, response.body!!.error.code, "$id")
        }

        val unknown = get("/v1/customers/9", token, ErrorResponse::class.java)
        assertEquals(404, unknown.statusCode.value())
        assertEquals(ErrorCode.CUSTOMER_NOT_FOUND, unknown.body!!.error.code)
    }
}
