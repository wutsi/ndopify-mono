package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.dto.SearchContractResponse
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import org.springframework.http.ResponseEntity
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ContractEndpointsTest : SandboxTest() {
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

    // NdContractClient.search, as SignController.findContract sends it
    private fun search(contractPartyId: String) = "/v1/contracts?contract-party-id=$contractPartyId&limit=1&offset=0"

    // ContractContentClient.fetch: the SHA-256 of the downloaded bytes
    private fun contentHash(): String {
        val bytes = rest.getForEntity("/sandbox/contracts/ctr-3005.html", ByteArray::class.java).body!!
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
    }

    private fun sign(id: String, token: String?, partyId: String, hash: String): ResponseEntity<String> =
        post("/v1/contracts/$id/sign", token, SignContractRequest(partyId, "127.0.0.1", "test", hash), String::class.java)

    private fun assertError(response: ResponseEntity<String>, status: Int, code: String) {
        assertEquals(status, response.statusCode.value(), response.body)
        assertTrue(response.body!!.contains(code), response.body)
    }

    @Test
    fun `AC2 - the contract party finds and reads the contract to sign`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val found = get(search("ctr-3005-mandator"), token, SearchContractResponse::class.java).body!!.contracts
        assertEquals(listOf("ctr-3005"), found.map { it.id })
        assertEquals(ContractStatus.PENDING_SIGNATURE, found.single().status)

        val contract = get("/v1/contracts/ctr-3005", token, GetContractResponse::class.java).body!!.contract
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertEquals(listOf("ctr-3005-mandator", "ctr-3005-agent"), contract.parties.map { it.id })

        val content = rest.getForEntity("/sandbox/contracts/ctr-3005.html", String::class.java)
        assertEquals(200, content.statusCode.value())
        assertTrue(content.headers.contentType!!.toString().startsWith("text/html"))
        assertTrue(content.body!!.contains("Mandat de recherche (achat)"))
        // Only the committed file is public
        assertEquals(401, rest.getForEntity("/sandbox/contracts/ctr-3003.html", String::class.java).statusCode.value())
    }

    @Test
    fun `AC3 - signing answers success and changes nothing`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val response = sign("ctr-3005", token, "ctr-3005-mandator", contentHash().uppercase())

        assertEquals(200, response.statusCode.value())
        val contract = get("/v1/contracts/ctr-3005", token, GetContractResponse::class.java).body!!.contract
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertTrue(contract.parties.none { it.signed })
    }

    @Test
    fun `AC4 - the signed contract is found`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val found = get(search("ctr-3003-mandator"), token, SearchContractResponse::class.java).body!!.contracts
        assertEquals(listOf("ctr-3003"), found.map { it.id })
        assertEquals(ContractStatus.SIGNED, found.single().status)
    }

    @Test
    fun `AC8 - the search is the caller's party's`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        assertError(get("/v1/contracts?party-id=1003", token, String::class.java), 403, ErrorCode.CONTRACT_ACCESS_DENIED)
        assertEquals(
            listOf(
                "ctr-lease-3025",
                "ctr-lease-3018",
                "ctr-lease-3017",
                "ctr-lease-3014",
                "ctr-3005",
                "ctr-lease-3019",
                "ctr-lease-3020",
                "ctr-3011",
                "ctr-3010",
                "ctr-3003",
            ),
            get("/v1/contracts?party-id=2003", token, SearchContractResponse::class.java).body!!.contracts.map { it.id },
        )
        assertEquals(
            SearchContractResponse(),
            get(search("ctr-3004-mandator"), token, SearchContractResponse::class.java).body,
        )
        // The busy agent is a party of ctr-3005, but not on the mandator's row: the server finds nothing either
        assertEquals(
            SearchContractResponse(),
            get(search("ctr-3005-mandator"), signIn(Personas.BUSY_AGENT), SearchContractResponse::class.java).body,
        )
        assertError(get("/v1/contracts/ctr-3004", token, String::class.java), 403, ErrorCode.CONTRACT_ACCESS_DENIED)
        assertError(get("/v1/contracts/ctr-9", token, String::class.java), 404, ErrorCode.CONTRACT_NOT_FOUND)
        assertEquals(
            SearchContractResponse(),
            get("/v1/contracts", signIn(Personas.NEW_AGENT), SearchContractResponse::class.java).body,
        )
        assertEquals(401, get("/v1/contracts", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC8 - only the contract party signs, from the e-signature portal`() {
        val hash = contentHash()
        val agent = signIn(Personas.BUSY_AGENT)
        listOf("ctr-3005-mandator", "ctr-3005-agent").forEach { partyId ->
            assertError(sign("ctr-3005", agent, partyId, hash), 403, ErrorCode.CONTRACT_ACCESS_DENIED)
        }

        val token = signIn(Personas.CONTRACT_PARTY)
        assertError(sign("ctr-3005", token, "ctr-3005-agent", hash), 403, ErrorCode.CONTRACT_ACCESS_DENIED)
        assertError(sign("ctr-3005", token, "ctr-9", hash), 404, ErrorCode.CONTRACT_PARTY_NOT_FOUND)
        assertError(sign("ctr-3003", token, "ctr-3003-mandator", hash), 409, ErrorCode.CONTRACT_NOT_PENDING)
        assertError(sign("ctr-3005", token, "ctr-3005-mandator", "0".repeat(64)), 409, ErrorCode.CONTRACT_CONTENT_MISMATCH)
        assertError(sign("ctr-3005", token, "ctr-3005-mandator", ""), 400, ErrorCode.HTTP_INVALID_PARAMETER)
        assertError(sign("ctr-9", token, "ctr-9-mandator", hash), 404, ErrorCode.CONTRACT_NOT_FOUND)
        assertEquals(401, sign("ctr-3005", null, "ctr-3005-mandator", hash).statusCode.value())
        assertEquals(401, get("/v1/contracts/ctr-3005/signatures/abc", null, String::class.java).statusCode.value())
        assertEquals(501, get("/v1/contracts/ctr-3005/signatures/abc", token, String::class.java).statusCode.value())
    }

    @Test
    fun `AC8 - the agent's contract reads are unchanged`() {
        val token = signIn(Personas.BUSY_AGENT)

        assertEquals(200, get("/v1/contracts/ctr-3003", token, GetContractResponse::class.java).statusCode.value())
        assertEquals(200, get("/v1/contracts/ctr-3005", token, GetContractResponse::class.java).statusCode.value())
    }

    @Test
    fun `AC3 - the contract party reads each renewal state, and no other party's contract`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        mapOf(
            "ctr-3010" to Triple(ContractStatus.SIGNED, true, false),
            "ctr-3003" to Triple(ContractStatus.SIGNED, false, false),
            "ctr-3011" to Triple(ContractStatus.CANCELLED, true, true),
        ).forEach { (id, state) ->
            val found = get(search("$id-mandator"), token, SearchContractResponse::class.java).body!!.contracts
            assertEquals(listOf(id), found.map { it.id })
            val contract = get("/v1/contracts/$id", token, GetContractResponse::class.java).body!!.contract
            assertEquals(state, Triple(contract.status, contract.autoRenewal, contract.renewalEnded), id)
            assertNotNull(contract.signedAt, id)
            assertNotNull(contract.validUntil, id)
        }

        assertEquals(
            SearchContractResponse(),
            get(search("ctr-3002-mandator"), token, SearchContractResponse::class.java).body,
        )
    }

    private fun stopRenewal(id: String, token: String?): ResponseEntity<String> =
        post("/v1/contracts/$id/stop-renewal", token, null, String::class.java)

    @Test
    fun `AC5 - the agent and the customer stop a renewal and nothing changes`() {
        listOf(Personas.BUSY_AGENT, Personas.CONTRACT_PARTY).forEach { persona ->
            val token = signIn(persona)

            assertEquals(200, stopRenewal("ctr-3010", token).statusCode.value(), persona)

            val contract = get("/v1/contracts/ctr-3010", token, GetContractResponse::class.java).body!!.contract
            assertTrue(contract.autoRenewal, persona)
        }
    }

    @Test
    fun `AC6 - a stop the server refuses is refused`() {
        val agent = signIn(Personas.BUSY_AGENT)
        val customer = signIn(Personas.CONTRACT_PARTY)

        assertError(stopRenewal("ctr-3010", null), 401, ErrorCode.AUTH_UNAUTHORIZED)
        assertError(stopRenewal("ctr-9", agent), 404, ErrorCode.CONTRACT_NOT_FOUND)
        assertError(stopRenewal("ctr-3010", signIn(Personas.NEW_AGENT)), 403, ErrorCode.CONTRACT_ACCESS_DENIED)
        assertError(stopRenewal("ctr-3012", customer), 403, ErrorCode.CONTRACT_ACCESS_DENIED)

        // Off, not signed, then cancelled with its mandate
        listOf("ctr-3003", "ctr-3005", "ctr-3011").forEach { id ->
            listOf(agent, customer).forEach { token ->
                assertError(stopRenewal(id, token), 409, ErrorCode.CONTRACT_NOT_RENEWABLE)
            }
        }
        assertError(stopRenewal("ctr-3009", agent), 409, ErrorCode.CONTRACT_NOT_RENEWABLE)
    }

    @Test
    fun `AC6 - the contract party reads the cancelled lease contract`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val found = get(search("ctr-lease-3025-renter"), token, SearchContractResponse::class.java).body!!.contracts
        assertEquals(listOf("ctr-lease-3025"), found.map { it.id })
        val contract = get("/v1/contracts/ctr-lease-3025", token, GetContractResponse::class.java).body!!.contract
        assertEquals(ContractStatus.CANCELLED, contract.status)
        assertEquals("BAIL-", contract.number.take(5))
        assertEquals(
            setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT),
            contract.parties.map { it.role }.toSet(),
        )
        assertEquals("ctr-lease-3025-renter", contract.parties.single { it.role == ContractPartyRole.RENTER }.id)
    }

    @Test
    fun `AC9 - the contract party reads the awaiting and signed lease contracts and signs the awaiting one`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val found = get(search("ctr-lease-3017-renter"), token, SearchContractResponse::class.java).body!!.contracts
        assertEquals(listOf("ctr-lease-3017"), found.map { it.id })
        val awaiting = get("/v1/contracts/ctr-lease-3017", token, GetContractResponse::class.java).body!!.contract
        assertEquals(ContractStatus.PENDING_SIGNATURE, awaiting.status)
        assertEquals("BAIL-", awaiting.number.take(5))
        assertEquals(
            setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT),
            awaiting.parties.map { it.role }.toSet(),
        )
        assertEquals("ctr-lease-3017-renter", awaiting.parties.single { it.role == ContractPartyRole.RENTER }.id)

        val signed = get("/v1/contracts/ctr-lease-3019", token, GetContractResponse::class.java).body!!.contract
        assertEquals(ContractStatus.SIGNED, signed.status)
        assertEquals("ctr-lease-3019-signed.pdf", signed.signedContentUrl!!.substringAfterLast('/'))

        val pdf = rest.getForEntity("/sandbox/contracts/ctr-lease-3019-signed.pdf", ByteArray::class.java)
        assertEquals(200, pdf.statusCode.value())
        assertTrue(pdf.headers.contentType!!.toString().startsWith("application/pdf"))
        assertEquals("%PDF", String(pdf.body!!.copyOfRange(0, 4), Charsets.US_ASCII))

        val bytes = rest.getForEntity("/sandbox/contracts/ctr-lease-3017.html", ByteArray::class.java).body!!
        val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
        val response = sign("ctr-lease-3017", token, "ctr-lease-3017-renter", hash)
        assertEquals(200, response.statusCode.value())
        val after = get("/v1/contracts/ctr-lease-3017", token, GetContractResponse::class.java).body!!.contract
        assertEquals(ContractStatus.PENDING_SIGNATURE, after.status)
        assertTrue(after.parties.none { it.signed })
    }
}
