package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.party.dto.CreateKycCaseRequest
import com.wutsi.ndopify.party.dto.CreateKycCaseResponse
import com.wutsi.ndopify.party.dto.GetKycCaseResponse
import com.wutsi.ndopify.party.dto.IdentificationType
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.SearchKycCaseResponse
import com.wutsi.ndopify.refdata.dto.KycErrorCode
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KycEndpointsTest : SandboxTest() {
    @Test
    fun `AC3 - the rejected agent's current case is rejected with its reason`() {
        val token = signIn(Personas.REJECTED_AGENT)

        val cases = get("/v1/kyc/cases?partyId=1002&limit=1", token, SearchKycCaseResponse::class.java).body!!.cases
        assertEquals(listOf("kyc-1002"), cases.map { it.id })
        assertEquals(KycStatus.REJECTED, cases.single().status)

        val case = get("/v1/kyc/cases/kyc-1002", token, GetKycCaseResponse::class.java).body!!.case
        assertEquals(KycStatus.REJECTED, case.status)
        assertEquals(KycErrorCode.IDENTIFICATION_REJECTED, case.errorCode)
    }

    @Test
    fun `AC3 - the new agent's case is verified, and another party has no case`() {
        val token = signIn(Personas.NEW_AGENT)

        val cases = get("/v1/kyc/cases?partyId=1001&limit=1", token, SearchKycCaseResponse::class.java).body!!.cases
        assertEquals(KycStatus.VERIFIED, cases.single().status)
        assertEquals(
            emptyList(),
            get("/v1/kyc/cases?partyId=1002", token, SearchKycCaseResponse::class.java).body!!.cases,
        )

        val other = get("/v1/kyc/cases/kyc-1002", token, ErrorResponse::class.java)
        assertEquals(404, other.statusCode.value())
        assertEquals(ErrorCode.KYC_CASE_NOT_FOUND, other.body!!.error.code)
    }

    @Test
    fun `AC4 - restarting a rejected case answers a new id and the current case stays rejected`() {
        val token = signIn(Personas.REJECTED_AGENT)

        val created = post(
            "/v1/kyc/cases",
            token,
            CreateKycCaseRequest(partyId = 1002, identificationType = IdentificationType.NATIONAL_ID),
            CreateKycCaseResponse::class.java,
        ).body!!.caseId
        assertEquals("kyc-1002-new", created)

        val fresh = get("/v1/kyc/cases/$created", token, GetKycCaseResponse::class.java).body!!.case
        assertEquals(KycStatus.PENDING_VERIFICATION, fresh.status)
        assertTrue(post("/v1/kyc/cases/$created/images/upload", token, null, String::class.java).statusCode.is2xxSuccessful)
        assertTrue(post("/v1/kyc/cases/$created/submit", token, null, String::class.java).statusCode.is2xxSuccessful)

        val cases = get("/v1/kyc/cases?partyId=1002&limit=1", token, SearchKycCaseResponse::class.java).body!!.cases
        assertEquals(listOf("kyc-1002"), cases.map { it.id })
        assertEquals(KycStatus.REJECTED, cases.single().status)

        val foreign = post("/v1/kyc/cases", token, CreateKycCaseRequest(partyId = 1001), ErrorResponse::class.java)
        assertEquals(ErrorCode.PARTY_NOT_FOUND, foreign.body!!.error.code)
    }
}
