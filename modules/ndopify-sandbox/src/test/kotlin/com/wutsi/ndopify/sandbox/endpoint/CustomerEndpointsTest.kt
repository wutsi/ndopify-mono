package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.customer.dto.GetCustomerResponse
import com.wutsi.ndopify.customer.dto.SearchCustomerResponse
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import kotlin.test.Test
import kotlin.test.assertEquals

class CustomerEndpointsTest : SandboxTest() {
    @Test
    fun `AC6 - an approved mandate's customer`() {
        val token = signIn(Personas.BUSY_AGENT)

        val customer = get("/v1/customers/2002", token, GetCustomerResponse::class.java).body!!.customer
        assertEquals("Claire", customer.party.firstName)
        assertEquals("Propriétaire (démo)", customer.party.lastName)
        assertEquals("Marc", get("/v1/customers/2003", token, GetCustomerResponse::class.java).body!!.customer.party.firstName)
    }

    @Test
    fun `AC7 - the customer of a mandate with a pending assignment is not the busy agent's to read`() {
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

    @Test
    fun `AC5 - Mes mandats titles its cards with their customers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // HomeController.loadMandateCustomers, through NdCustomerClient.search, for the two approved mandates
        val response = get("/v1/customers?id=2002&id=2003&limit=2", token, SearchCustomerResponse::class.java)
        assertEquals(200, response.statusCode.value())
        val customers = response.body!!.customers
        assertEquals(listOf(2002L, 2003L), customers.map { it.id })
        assertEquals("Claire", customers[0].party.firstName)
        assertEquals("Marc", customers[1].party.firstName)
    }

    @Test
    fun `AC1 - Mes mandats titles the new rental's card`() {
        val token = signIn(Personas.BUSY_AGENT)

        // HomeController.loadMandateCustomers, through NdCustomerClient.search, for the three approved mandates
        val response = get("/v1/customers?id=2002&id=2003&id=2004&limit=3", token, SearchCustomerResponse::class.java)
        assertEquals(listOf(2002L, 2003L, 2004L), response.body!!.customers.map { it.id })
        assertEquals("Bailleur (démo)", response.body!!.customers.last().party.lastName)
        assertEquals("Nadine", get("/v1/customers/2004", token, GetCustomerResponse::class.java).body!!.customer.party.firstName)
    }

    @Test
    fun `AC7 - the other agent's mandates have no readable customer`() {
        val token = signIn(Personas.BUSY_AGENT)

        val customers = get("/v1/customers?limit=100", token, SearchCustomerResponse::class.java).body!!.customers
        assertEquals((2002L..2006L).toList(), customers.map { it.id })
        val response = get("/v1/customers/-1", token, ErrorResponse::class.java)
        assertEquals(404, response.statusCode.value())
    }

    @Test
    fun `AC7 - a customer search answers only the persona's customers`() {
        val busy = signIn(Personas.BUSY_AGENT)
        assertEquals(
            listOf(2002L),
            get("/v1/customers?id=2001&id=2002", busy, SearchCustomerResponse::class.java).body!!.customers.map { it.id },
        )
        assertEquals(
            SearchCustomerResponse(),
            get("/v1/customers?id=2001", busy, SearchCustomerResponse::class.java).body,
        )

        listOf(Personas.NEW_AGENT, Personas.REJECTED_AGENT).forEach { persona ->
            val response = get("/v1/customers?id=2002&id=2003&limit=2", signIn(persona), SearchCustomerResponse::class.java)
            assertEquals(200, response.statusCode.value(), persona)
            assertEquals(SearchCustomerResponse(), response.body, persona)
        }
    }
}
