package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.agent.dto.CreateAgentRequest
import com.wutsi.ndopify.agent.dto.CreateAgentResponse
import com.wutsi.ndopify.agent.dto.GetAgentResponse
import com.wutsi.ndopify.agent.dto.GetAgentStatsResponse
import com.wutsi.ndopify.agent.dto.UpdateAgentRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.security.dto.GetUserResponse
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.util.LinkedMultiValueMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentEndpointsTest : SandboxTest() {
    @Test
    fun `AC2 - the new agent is verified and owns nothing`() {
        val token = signIn(Personas.NEW_AGENT)

        val agent = get("/v1/agents/me", token, GetAgentResponse::class.java).body!!.agent
        assertEquals(1001L, agent.id)
        assertEquals(KycStatus.VERIFIED, agent.party.kycStatus)
        assertEquals("Nadine", agent.party.firstName)
        assertTrue(agent.party.email.endsWith("@demo.invalid"))
        assertEquals(agent, get("/v1/agents/1001", token, GetAgentResponse::class.java).body!!.agent)

        val stats = get("/v1/agents/1001/stats?period=LAST_12_MONTHS", token, GetAgentStatsResponse::class.java)
        assertEquals(200, stats.statusCode.value())
        assertEquals(
            listOf(ListingType.RENTAL, ListingType.SALE),
            stats.body!!.performances.map { it.listingType },
        )
        stats.body!!.performances.forEach { row ->
            assertEquals(0, row.answeredAssignments)
            assertEquals(0L, row.earnedCommissions)
        }

        val user = get("/v1/users/1001", token, GetUserResponse::class.java).body!!.user
        assertEquals(agent.party.id, user.party?.id)
    }

    @Test
    fun `AC4 - a profile save answers success and the next read is unchanged`() {
        val token = signIn(Personas.NEW_AGENT)

        val save = post("/v1/agents/1001", token, UpdateAgentRequest(biography = "Essai démo"), String::class.java)

        assertTrue(save.statusCode.is2xxSuccessful)
        assertNull(get("/v1/agents/me", token, GetAgentResponse::class.java).body!!.agent.biography)
    }

    @Test
    fun `AC4 - the Telegram link, its removal and a photo upload answer success`() {
        val token = signIn(Personas.NEW_AGENT)

        assertTrue(post("/v1/agents/me/telegram/link", token, null, String::class.java).statusCode.is2xxSuccessful)
        val delete = rest.exchange("/v1/agents/me/telegram", HttpMethod.DELETE, bearer(token), String::class.java)
        assertTrue(delete.statusCode.is2xxSuccessful)

        val headers = HttpHeaders().apply {
            setBearerAuth(token)
            contentType = MediaType.MULTIPART_FORM_DATA
        }
        val file = object : ByteArrayResource(byteArrayOf(1, 2, 3)) {
            override fun getFilename() = "photo"
        }
        val body = LinkedMultiValueMap<String, Any>().apply { add("multipartFile", file) }
        val upload = rest.exchange("/v1/parties/1001/photo", HttpMethod.POST, HttpEntity(body, headers), String::class.java)
        assertTrue(upload.statusCode.is2xxSuccessful)
        val other = rest.exchange("/v1/parties/1002/photo", HttpMethod.POST, HttpEntity(body, headers), ErrorResponse::class.java)
        assertEquals(ErrorCode.PARTY_NOT_FOUND, other.body!!.error.code)
    }

    @Test
    fun `AC7 - the busy agent reads its commissions total per type on both periods`() {
        val token = signIn(Personas.BUSY_AGENT)

        for (period in listOf("LAST_12_MONTHS", "ALL_TIME")) {
            val stats = get("/v1/agents/1003/stats?period=$period", token, GetAgentStatsResponse::class.java)

            assertEquals(200, stats.statusCode.value())
            assertEquals(
                listOf(ListingType.RENTAL, ListingType.SALE),
                stats.body!!.performances.map { it.listingType },
            )
            assertEquals(542_000L, stats.body!!.performances[0].earnedCommissions, period)
            assertEquals(24_000_000L, stats.body!!.performances[1].earnedCommissions, period)
        }
    }

    @Test
    fun `AC7 - another persona's agent is not found`() {
        val token = signIn(Personas.NEW_AGENT)

        listOf("/v1/agents/1002", "/v1/agents/1002/stats").forEach { path ->
            val response = get(path, token, ErrorResponse::class.java)
            assertEquals(404, response.statusCode.value())
            assertEquals(ErrorCode.AGENT_NOT_FOUND, response.body!!.error.code)
        }
        assertEquals(404, post("/v1/agents/1002", token, UpdateAgentRequest(), String::class.java).statusCode.value())

        val user = get("/v1/users/1002", token, ErrorResponse::class.java)
        assertEquals(404, user.statusCode.value())
        assertEquals(ErrorCode.USER_NOT_FOUND, user.body!!.error.code)
    }

    @Test
    fun `AC6 - the agent held as data is readable by any persona, and only his profile`() {
        val token = signIn(Personas.NEW_AGENT)

        val agent = get("/v1/agents/1004", token, GetAgentResponse::class.java).body!!.agent
        assertEquals(1004L, agent.id)
        assertEquals("Collègue (démo)", agent.party.lastName)
        assertEquals(404, get("/v1/agents/1004/stats", token, String::class.java).statusCode.value())
        assertEquals(401, get("/v1/agents/1004", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC8 - the contract party reads no agent route`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        listOf("/v1/agents/me", "/v1/agents/2003", "/v1/agents/2003/stats", "/v1/kyc/cases?partyId=2003").forEach { path ->
            val response = get(path, token, ErrorResponse::class.java)
            assertEquals(403, response.statusCode.value(), path)
            assertEquals(ErrorCode.HTTP_ACCESS_DENIED, response.body!!.error.code, path)
        }
        listOf("/v1/agents/me/telegram/link", "/v1/agents/2003").forEach { path ->
            assertEquals(403, post(path, token, UpdateAgentRequest(), ErrorResponse::class.java).statusCode.value(), path)
        }
        listOf("/v1/mandates", "/v1/offers/home?agent-id=1003", "/v1/offers/9002").forEach { path ->
            assertEquals(403, get(path, token, ErrorResponse::class.java).statusCode.value(), path)
        }
    }

    @Test
    fun `AC8 - the join wizard's agent is answered`() {
        val request = CreateAgentRequest(
            firstName = "Nouvel",
            lastName = "Agent (démo)",
            email = "nouvel.agent@demo.invalid",
            whatsappNumber = "+237699000009",
            mobileMoneyNumber = "+237699000009",
        )

        val response = post("/v1/agents", null, request, CreateAgentResponse::class.java)

        assertEquals(200, response.statusCode.value())
        assertEquals(CreateAgentResponse(agentId = AgentEndpoints.CREATED_AGENT_ID), response.body)

        // Nothing is kept: the answer's id is no persona's agent
        val token = signIn(Personas.BUSY_AGENT)
        val created = get("/v1/agents/${AgentEndpoints.CREATED_AGENT_ID}", token, ErrorResponse::class.java)
        assertEquals(404, created.statusCode.value())
        assertEquals(ErrorCode.AGENT_NOT_FOUND, created.body!!.error.code)
    }
}
