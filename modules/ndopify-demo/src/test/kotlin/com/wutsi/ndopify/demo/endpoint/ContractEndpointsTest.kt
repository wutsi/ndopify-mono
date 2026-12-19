package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ContractEndpointsTest : DemoTest() {
    @Test
    fun `AC6 - the approved mandates' signed contracts`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf("ctr-3002", "ctr-3003").forEach { id ->
            val contract = get("/v1/contracts/$id", token, GetContractResponse::class.java).body!!.contract
            assertEquals(ContractStatus.SIGNED, contract.status, id)
            assertEquals(6, contract.durationMonths, id)
            assertNotNull(contract.commissionRate, id)
            assertNotNull(contract.signedAt, id)
            assertEquals(2, contract.parties.size, id)
            assertTrue(contract.parties.all { it.signed }, id)
        }
    }

    @Test
    fun `AC3 - the new rental's signed contract`() {
        val token = signIn(Personas.BUSY_AGENT)

        val contract = get("/v1/contracts/ctr-3004", token, GetContractResponse::class.java).body!!.contract
        assertEquals(ContractStatus.SIGNED, contract.status)
        assertEquals(6, contract.durationMonths)
        assertEquals(10.0, contract.commissionRate)

        val other = get("/v1/contracts/ctr-3004", signIn(Personas.NEW_AGENT), ErrorResponse::class.java)
        assertEquals(403, other.statusCode.value())
    }

    @Test
    fun `AC7 - another persona cannot read them`() {
        val token = signIn(Personas.NEW_AGENT)

        listOf("ctr-3002", "ctr-3003").forEach { id ->
            val response = get("/v1/contracts/$id", token, ErrorResponse::class.java)
            assertEquals(403, response.statusCode.value(), id)
            assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, response.body!!.error.code, id)
        }

        val unknown = get("/v1/contracts/ctr-9", token, ErrorResponse::class.java)
        assertEquals(404, unknown.statusCode.value())
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, unknown.body!!.error.code)
        assertEquals(401, get("/v1/contracts/ctr-3002", null, String::class.java).statusCode.value())
    }
}
