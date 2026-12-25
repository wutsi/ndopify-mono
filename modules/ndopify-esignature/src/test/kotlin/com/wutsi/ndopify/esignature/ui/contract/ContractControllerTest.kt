package com.wutsi.ndopify.esignature.ui.contract

import com.auth0.jwt.interfaces.DecodedJWT
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractSummary
import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.esignature.client.ndopify.NdAuthClient
import com.wutsi.ndopify.esignature.client.ndopify.NdContractClient
import com.wutsi.ndopify.esignature.client.ndopify.NdOtpClient
import com.wutsi.ndopify.esignature.config.NoStoreFilter
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTRACT
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTRACT_PARTY_ID
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.NOW
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignInSteps
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateOtpRequest
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.security.AccessTokenService
import com.wutsi.ndopify.web.core.service.security.JwtAuthentication
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.context.SecurityContextImpl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class ContractControllerTest {
    private val otpClient = mock<NdOtpClient>()
    private val authClient = mock<NdAuthClient>()
    private val contractClient = mock<NdContractClient>()
    private val accessTokenService = mock<AccessTokenService>()
    private val tenantContext = mock<TenantContext> {
        on { getTenant() } doReturn TENANT
    }
    private val clock = Clock.fixed(NOW, ZoneOffset.UTC)
    private val linkKey = "contract:$CONTRACT_PARTY_ID"
    private val pending = PendingSignIn(
        linkKey = linkKey,
        email = "ray.sponsible@gmail.com",
        expiresAt = NOW.toEpochMilli() + 300_000,
    )
    private val path = "/contracts/$CONTRACT_PARTY_ID"
    private lateinit var session: MockHttpSession
    private lateinit var mvc: MockMvc

    private val signed = CONTRACT.copy(
        status = ContractStatus.SIGNED,
        signedAt = Date.from(NOW),
        validUntil = Date.from(Instant.parse("2027-03-24T13:32:00Z")),
        autoRenewal = true,
    )

    @BeforeEach
    fun setUp() {
        val controller = ContractController(
            SignInSteps(otpClient, authClient, accessTokenService, clock),
            contractClient,
            ContractViews(tenantContext, clock),
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .setControllerAdvice(HttpClientErrorHandler(accessTokenService))
            .addFilters<StandaloneMockMvcBuilder>(NoStoreFilter())
            .build()
        session = MockHttpSession()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `intro without token calls no contract client`() {
        val result = mvc.perform(get(path).session(session)).andReturn()

        assertEquals("contract", result.modelAndView?.viewName)
        assertEquals(CONTRACT_PARTY_ID, model(result)["contractPartyId"])
        assertEquals(ContractView.STEP_INTRO, view(result).step)
        assertNull(model(result)["email"])
        verify(contractClient, never()).search(any())
    }

    @Test
    fun `code step needs a pending of this contract link`() {
        assertEquals(
            ContractView.STEP_INTRO,
            view(mvc.perform(get(path).param("step", "code").session(session)).andReturn()).step,
        )

        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(linkKey = CONTRACT_PARTY_ID))
        assertEquals(
            ContractView.STEP_INTRO,
            view(mvc.perform(get(path).param("step", "code").session(session)).andReturn()).step,
        )

        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        val result = mvc.perform(get(path).param("step", "code").session(session)).andReturn()
        assertEquals(ContractView.STEP_CODE, view(result).step)
        assertEquals("ra•••@gmail.com", view(result).maskedEmail)
        assertEquals("14:37", view(result).codeExpiresAt)
    }

    @Test
    fun `otp stores the pending under the contract link key`() {
        val result = mvc.perform(
            post("$path/otp").param("email", " Ray.Sponsible@Gmail.com ").session(session),
        ).andReturn()

        val request = argumentCaptor<CreateOtpRequest>()
        verify(otpClient).create(request.capture())
        assertEquals("ray.sponsible@gmail.com", request.firstValue.email)

        assertEquals("redirect:$path?step=code", result.modelAndView?.viewName)
        val stored = session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE) as PendingSignIn
        assertEquals(linkKey, stored.linkKey)
        assertEquals("ray.sponsible@gmail.com", stored.email)
    }

    @Test
    fun `unknown email keeps it in the field with an error`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.NOT_FOUND, ErrorCode.USER_NOT_FOUND)).whenever(otpClient).create(any())

        val result = mvc.perform(post("$path/otp").param("email", "other@gmail.com").session(session)).andReturn()

        assertEquals("contract", result.modelAndView?.viewName)
        assertEquals(ContractView.STEP_INTRO, view(result).step)
        assertEquals("other@gmail.com", model(result)["email"])
        assertEquals("Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien.", model(result)["error"])
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    @Test
    fun `verify sets the token and redirects to the contract page`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doReturn(AuthenticateResponse("token-123")).whenever(authClient).authenticate(any())
        val sessionId = session.id

        val result = mvc.perform(post("$path/verify").param("code", "123 456").session(session)).andReturn()

        val request = argumentCaptor<AuthenticateRequest>()
        verify(authClient).authenticate(request.capture())
        assertEquals("ray.sponsible@gmail.com", request.firstValue.email)
        assertEquals("e-signature", request.firstValue.applicationCode)
        assertEquals(AuthType.OTP, request.firstValue.authType)
        assertEquals("123456", request.firstValue.secret)

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
        assertNotEquals(sessionId, session.id)
        verify(accessTokenService).set("token-123")
    }

    @Test
    fun `AC6 - a signed-in party sees their signed contract`() {
        signIn()
        givenContract(signed)

        val result = mvc.perform(get(path)).andReturn()

        assertEquals("contract", result.modelAndView?.viewName)
        assertEquals(ContractView.STEP_CONTRACT, view(result).step)
        assertEquals("MNDT-2026-000042", view(result).contractNumber)
        assertEquals("Mandat de recherche", view(result).contractType)
        val search = argumentCaptor<SearchContractRequest>()
        verify(contractClient).search(search.capture())
        assertEquals(listOf(CONTRACT_PARTY_ID), search.firstValue.contractPartyIds)
        verify(contractClient).get(CONTRACT.id)
    }

    @Test
    fun `AC6 - another party's link is unavailable`() {
        signIn()
        doReturn(emptyList<ContractSummary>()).whenever(contractClient).search(any())

        val result = mvc.perform(get(path)).andReturn()

        assertEquals(ContractView.STEP_UNAVAILABLE, view(result).step)
        assertNull(view(result).contractNumber)
        verify(contractClient, never()).get(any())
    }

    @Test
    fun `AC6 - an unsigned contract is unavailable`() {
        signIn()
        givenContract(CONTRACT)

        val result = mvc.perform(get(path)).andReturn()

        assertEquals(ContractView.STEP_UNAVAILABLE, view(result).step)
        assertNull(view(result).contractNumber)
    }

    @Test
    fun `AC6 - a 401 from the server signs out and returns to the contract page`() {
        signIn()
        doThrow(
            HttpClientErrorException.create(
                HttpStatus.UNAUTHORIZED,
                "",
                HttpHeaders.EMPTY,
                ByteArray(0),
                null,
            ),
        ).whenever(contractClient).search(any())

        val result = mvc.perform(get(path)).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
    }

    private fun signIn() {
        val principal = JwtPrincipal(mock<DecodedJWT>())
        SecurityContextHolder.setContext(SecurityContextImpl(JwtAuthentication(principal)))
    }

    private fun givenContract(contract: Contract) {
        doReturn(listOf(ContractSummary(id = contract.id))).whenever(contractClient).search(any())
        doReturn(contract).whenever(contractClient).get(contract.id)
    }

    private fun error(status: HttpStatus, code: String?, data: Map<String, Any>? = null): HttpClientErrorException {
        val ex = HttpClientErrorException(status)
        if (code != null) {
            ex.setBodyConvertFunction { ErrorResponse(Error(code = code, data = data)) }
        }
        return ex
    }

    private fun view(result: MvcResult): ContractView = model(result)["view"] as ContractView

    private fun model(result: MvcResult): Map<String, Any?> = result.modelAndView?.model ?: emptyMap()

    @Test
    fun `AC2 - stop=1 opens the confirmation on the signed contract`() {
        signIn()
        givenContract(signed)

        val result = mvc.perform(get(path).param("stop", "1")).andReturn()

        assertEquals("contract", result.modelAndView?.viewName)
        assertEquals(ContractView.STOP_CONFIRM, view(result).stop)
    }

    @Test
    fun `AC2 - the customer's stop posts the contract and redirects with the result`() {
        signIn()
        givenContract(signed)

        val result = mvc.perform(post("$path/stop-renewal")).andReturn()

        assertEquals("redirect:$path?stop=done", result.modelAndView?.viewName)
        verify(contractClient).stopRenewal("contract-1")
    }

    @Test
    fun `AC3 - a refused stop renders the failure copy over the page`() {
        signIn()
        givenContract(signed)
        doThrow(HttpClientErrorException(HttpStatus.CONFLICT)).whenever(contractClient).stopRenewal("contract-1")

        val result = mvc.perform(post("$path/stop-renewal")).andReturn()

        assertEquals("contract", result.modelAndView?.viewName)
        assertEquals(ContractView.STOP_FAILED, view(result).stop)
    }

    @Test
    fun `AC3 - a signed-out stop redirects to the intro and an unavailable contract calls nothing`() {
        val refused = mvc.perform(post("$path/stop-renewal")).andReturn()
        assertEquals("redirect:$path", refused.modelAndView?.viewName)

        signIn()
        doReturn(emptyList<ContractSummary>()).whenever(contractClient).search(any())
        val unavailable = mvc.perform(post("$path/stop-renewal")).andReturn()
        assertEquals("contract", unavailable.modelAndView?.viewName)
        assertEquals(ContractView.STEP_UNAVAILABLE, view(unavailable).step)
        verify(contractClient, never()).stopRenewal(any())
    }

    @Test
    fun `stop=done and stop=failed keep their state on the page`() {
        signIn()
        givenContract(signed)

        assertEquals(
            ContractView.STOP_DONE,
            view(mvc.perform(get(path).param("stop", "done")).andReturn()).stop,
        )
        assertEquals(
            ContractView.STOP_FAILED,
            view(mvc.perform(get(path).param("stop", "failed")).andReturn()).stop,
        )
    }

    @Test
    fun `AC3 - an unreachable server renders the failure copy`() {
        signIn()
        givenContract(signed)
        doThrow(ResourceAccessException("down")).whenever(contractClient).stopRenewal("contract-1")

        val result = mvc.perform(post("$path/stop-renewal")).andReturn()

        assertEquals("contract", result.modelAndView?.viewName)
        assertEquals(ContractView.STOP_FAILED, view(result).stop)
    }
}
