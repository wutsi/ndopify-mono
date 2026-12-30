package com.wutsi.ndopify.security.server.endpoint

import com.auth0.jwt.JWT
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.dto.SearchContractResponse
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.QaSignInRequest
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.QaSignInLog
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaContractPartyEndpoint.sql"])
class QaContractPartyEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    companion object {
        private const val QA_SECRET = "qa-sign-in-secret-not-for-prod"
        private const val CONTENT_HASH = "1111111111111111111111111111111111111111111111111111111111111111"
        private const val WRONG_CONTENT_HASH = "2222222222222222222222222222222222222222222222222222222222222222"
        private const val PARTY_ID = 141L
        private const val USER_ID = 41L
    }

    @Autowired private lateinit var tokenService: AccessTokenService

    @Autowired private lateinit var jdbc: JdbcTemplate

    @Autowired private lateinit var contractDao: ContractRepository

    @Autowired private lateinit var contractPartyDao: ContractPartyRepository

    @Autowired private lateinit var mandateDao: MandateRepository

    @MockitoBean private lateinit var log: QaSignInLog

    @Test
    fun `AC2 - contract-party signs in as an e-signature token for its own party in the tenant`() {
        val response = signIn("contract-party")

        assertEquals(HttpStatus.OK, response.statusCode)
        val token = response.body!!.accessToken
        assertFalse(token.contains(QA_SECRET))
        val principal = tokenService.decode(token)
        assertEquals(ApplicationCode.E_SIGNATURE, principal.getApplication())
        assertEquals(PARTY_ID, principal.getPartyId())
        assertEquals(USER_ID, principal.getUserId())
        assertEquals(TENANT_ID, principal.getTenantId())
        assertTrue(principal.getRoles().isEmpty())
    }

    @Test
    fun `AC2 - a missing or wrong secret is refused with 401 AUTH_UNAUTHORIZED and no token`() {
        listOf(null, "wrong").forEach { secret ->
            val response = refusal("contract-party", secret)

            assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
            assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
            assertFalse(response.body.toString().contains("accessToken"))
        }
    }

    @Test
    fun `AC2 - an e-mail address or unknown persona is refused with 400 and never echoed`() {
        listOf("contract-party@qa.invalid", "guest", "").forEach { persona ->
            val response = refusal(persona)

            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
            val text = response.body.toString()
            assertFalse(text.contains("accessToken"))
            assertFalse(text.contains("contract-party@"))
        }
    }

    @Test
    fun `AC2 - a persona without e-signature access or of another tenant is refused with 409`() {
        overrideTenantId = 2
        val otherTenant = refusal("contract-party")
        assertEquals(HttpStatus.CONFLICT, otherTenant.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, otherTenant.body?.error?.code)
        assertFalse(otherTenant.body.toString().contains("accessToken"))

        overrideTenantId = null
        jdbc.update("DELETE FROM T_USER_APPLICATION WHERE membership_id = ?", 41L)

        val noAccess = refusal("contract-party")
        assertEquals(HttpStatus.CONFLICT, noAccess.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, noAccess.body?.error?.code)
        assertFalse(noAccess.body.toString().contains("accessToken"))
    }

    @Test
    fun `AC3 - the contract-party token is E-signature only, lives 3600 seconds and cannot be renewed`() {
        val token = qaToken()

        val principal = tokenService.decode(token)
        assertEquals(ApplicationCode.E_SIGNATURE, principal.getApplication())
        assertEquals(PARTY_ID, principal.getPartyId())
        assertEquals(TENANT_ID, principal.getTenantId())
        assertTrue(principal.getRoles().isEmpty())

        val jwt = JWT.decode(token)
        assertEquals(3600L, Duration.between(jwt.issuedAtAsInstant, jwt.expiresAtAsInstant).seconds)
        assertTrue(jwt.getClaim(AccessTokenService.CLAIM_NON_RENEWABLE).asBoolean())

        val refresh = `as`(token) {
            rest.exchange(
                "/v1/auth/refresh",
                HttpMethod.POST,
                HttpEntity<Void>(null, HttpHeaders()),
                ErrorResponse::class.java,
            )
        }
        assertEquals(HttpStatus.CONFLICT, refresh.statusCode)
        assertEquals(ErrorCode.AUTH_CREDENTIALS_EXPIRED, refresh.body?.error?.code)

        val apiKey = `as`(token) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "x", scope = ApiKeyScope.READ_ONLY),
                ErrorResponse::class.java,
            )
        }
        assertEquals(HttpStatus.FORBIDDEN, apiKey.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, apiKey.body?.error?.code)
    }

    @Test
    fun `AC4 - the contract-party token reads only its own contracts`() {
        val token = qaToken()

        `as`(token) {
            val search = rest.getForEntity(
                "/v1/contracts?contract-party-id=cp-41",
                SearchContractResponse::class.java,
            )
            assertEquals(HttpStatus.OK, search.statusCode)
            assertEquals(listOf("c-1"), search.body!!.contracts.map { it.id })

            val own = rest.getForEntity("/v1/contracts/c-1", GetContractResponse::class.java)
            assertEquals(HttpStatus.OK, own.statusCode)

            val otherContract = rest.getForEntity("/v1/contracts/c-2", ErrorResponse::class.java)
            assertEquals(HttpStatus.FORBIDDEN, otherContract.statusCode)
            assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, otherContract.body?.error?.code)

            val otherContractParty = rest.getForEntity(
                "/v1/contracts?contract-party-id=cp-21",
                SearchContractResponse::class.java,
            )
            assertEquals(HttpStatus.OK, otherContractParty.statusCode)
            assertTrue(otherContractParty.body!!.contracts.isEmpty())

            val otherParty = rest.getForEntity("/v1/contracts?party-id=100", ErrorResponse::class.java)
            assertEquals(HttpStatus.FORBIDDEN, otherParty.statusCode)
            assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, otherParty.body?.error?.code)
        }
    }

    @Test
    fun `AC4 - the contract-party token signs only its own contract, with the content-hash check`() {
        val token = qaToken()

        `as`(token) {
            val forbidden = rest.postForEntity(
                "/v1/contracts/c-2/sign",
                SignContractRequest(partyId = "cp-21", contentHash = CONTENT_HASH),
                ErrorResponse::class.java,
            )
            assertEquals(HttpStatus.FORBIDDEN, forbidden.statusCode)
            assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, forbidden.body?.error?.code)

            val mismatch = rest.postForEntity(
                "/v1/contracts/c-1/sign",
                SignContractRequest(partyId = "cp-41", contentHash = WRONG_CONTENT_HASH),
                ErrorResponse::class.java,
            )
            assertEquals(HttpStatus.CONFLICT, mismatch.statusCode)
            assertEquals(ErrorCode.CONTRACT_CONTENT_MISMATCH, mismatch.body?.error?.code)
            assertFalse(contractPartyDao.findById("cp-41").get().signed)

            val signed = rest.postForEntity(
                "/v1/contracts/c-1/sign",
                SignContractRequest(partyId = "cp-41", contentHash = CONTENT_HASH),
                String::class.java,
            )
            assertEquals(HttpStatus.OK, signed.statusCode)
            assertTrue(signed.body.isNullOrBlank(), signed.body)
        }

        val contract = contractDao.findById("c-1").get()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertNull(contract.signedAt)
        val party = contractPartyDao.findById("cp-41").get()
        assertTrue(party.signed)
        assertEquals(ContractHasher.signatureHash(contract, party), party.signatureHash)
        assertFalse(contractPartyDao.findById("cp-11").get().signed)
        assertFalse(contractPartyDao.findById("cp-21").get().signed)
    }

    @Test
    fun `AC6 - a mandate submitted with the contract-party address is dispatched without a confirmation e-mail`() {
        anonymousUser = true
        val response = try {
            rest.postForEntity(
                "/v1/mandates",
                CreateMandateRequest(
                    propertyCategory = PropertyCategory.RESIDENTIAL,
                    mandateType = MandateType.SEARCH,
                    listingType = ListingType.RENTAL,
                    cityId = 2370201L,
                    propertyType = PropertyType.APARTMENT,
                    price = Money(amount = 150000, "XAF", PeriodicityType.MONTHLY),
                    firstName = "Marc",
                    lastName = "Locataire (fictif)",
                    email = "contract-party@qa.invalid",
                    whatsappNumber = "+237699000004",
                ),
                CreateMandateResponse::class.java,
            )
        } finally {
            anonymousUser = false
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        val mandate = mandateDao.findById(response.body!!.mandateId).get()
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        assertNull(mandate.confirmationTokenHash)
        assertFalse(smtp.waitForIncomingEmail(1000, 1))
        assertTrue(smtp.receivedMessages.isEmpty())
    }

    @Test
    fun `AC7 - a sign-in and a refusal both log through QaSignInLog`() {
        assertEquals(HttpStatus.OK, signIn("contract-party").statusCode)
        verify(log).success("contract-party", USER_ID)

        assertEquals(HttpStatus.BAD_REQUEST, refusal("contract-party@qa.invalid").statusCode)
        verify(log).denied(QaSignInLog.REASON_UNKNOWN_PERSONA)

        jdbc.update("DELETE FROM T_USER_APPLICATION WHERE membership_id = ?", 41L)
        assertEquals(HttpStatus.CONFLICT, refusal("contract-party").statusCode)
        verify(log).denied(QaSignInLog.REASON_ACCESS_DENIED, "contract-party", USER_ID)
    }

    private fun signIn(persona: String, secret: String? = QA_SECRET): ResponseEntity<AuthenticateResponse> {
        anonymousUser = true
        return try {
            rest.postForEntity(
                "/v1/qa/sign-in",
                HttpEntity(QaSignInRequest(persona = persona), headers(secret)),
                AuthenticateResponse::class.java,
            )
        } finally {
            anonymousUser = false
        }
    }

    private fun refusal(persona: String, secret: String? = QA_SECRET): ResponseEntity<ErrorResponse> {
        anonymousUser = true
        return try {
            rest.postForEntity(
                "/v1/qa/sign-in",
                HttpEntity(QaSignInRequest(persona = persona), headers(secret)),
                ErrorResponse::class.java,
            )
        } finally {
            anonymousUser = false
        }
    }

    private fun headers(secret: String?): HttpHeaders =
        HttpHeaders().apply { if (secret != null) set(HttpHeader.QA_SECRET, secret) }

    private fun qaToken(persona: String = "contract-party"): String =
        signIn(persona).body!!.accessToken
}
