package com.wutsi.ndopify.esignature.ui.sign

import com.auth0.jwt.interfaces.DecodedJWT
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractSummary
import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.esignature.client.ContractContent
import com.wutsi.ndopify.esignature.client.ContractContentClient
import com.wutsi.ndopify.esignature.client.ndopify.NdAuthClient
import com.wutsi.ndopify.esignature.client.ndopify.NdContractClient
import com.wutsi.ndopify.esignature.client.ndopify.NdOtpClient
import com.wutsi.ndopify.esignature.config.NoStoreFilter
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTENT
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTENT_HASH
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTENT_HTML
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTENT_URL
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTRACT
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.CONTRACT_PARTY_ID
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.NOW
import com.wutsi.ndopify.esignature.ui.sign.SignFixtures.signed
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignInSteps
import com.wutsi.ndopify.esignature.ui.signin.SignedOutNotice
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
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignControllerTest {
    private val otpClient = mock<NdOtpClient>()
    private val authClient = mock<NdAuthClient>()
    private val contractClient = mock<NdContractClient>()
    private val contentClient = mock<ContractContentClient>()
    private val accessTokenService = mock<AccessTokenService>()
    private val tenantContext = mock<TenantContext> {
        on { getTenant() } doReturn TENANT
    }
    private val clock = Clock.fixed(NOW, ZoneOffset.UTC)
    private val pending = PendingSignIn(
        linkKey = CONTRACT_PARTY_ID,
        email = "ray.sponsible@gmail.com",
        expiresAt = NOW.toEpochMilli() + 300_000,
    )
    private val path = "/sign/$CONTRACT_PARTY_ID"
    private lateinit var session: MockHttpSession
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        val controller = SignController(
            SignInSteps(otpClient, authClient, accessTokenService, clock),
            contractClient,
            contentClient,
            SignViews(clock, tenantContext),
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .addFilters<StandaloneMockMvcBuilder>(NoStoreFilter())
            .build()
        session = MockHttpSession()
        doReturn(CONTENT).whenever(contentClient).fetch(CONTENT_URL)
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `intro without token`() {
        val result = mvc.perform(get(path).session(session)).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(CONTRACT_PARTY_ID, model(result)["contractPartyId"])
        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertNull(model(result)["email"])
        verify(contractClient, never()).search(any())
    }

    @Test
    fun `code step needs pending`() {
        val result = mvc.perform(get(path).param("step", "code").session(session)).andReturn()

        assertEquals(SignView.STEP_INTRO, view(result).step)
    }

    @Test
    fun `code step`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)

        val result = mvc.perform(get(path).param("step", "code").session(session)).andReturn()

        assertEquals(SignView.STEP_CODE, view(result).step)
        assertEquals("ra•••@gmail.com", view(result).maskedEmail)
        assertEquals("14:37", view(result).codeExpiresAt)
    }

    @Test
    fun `pending of another link shows intro`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(linkKey = "cp-other"))

        val result = mvc.perform(get(path).param("step", "code").session(session)).andReturn()

        assertEquals(SignView.STEP_INTRO, view(result).step)
    }

    @Test
    fun `email is normalized`() {
        val result = mvc.perform(post("$path/otp").param("email", " Ray.Sponsible@Gmail.com ").session(session))
            .andReturn()

        val request = argumentCaptor<CreateOtpRequest>()
        verify(otpClient).create(request.capture())
        assertEquals("ray.sponsible@gmail.com", request.firstValue.email)
        assertEquals(300, request.firstValue.ttl)

        assertEquals("redirect:$path?step=code", result.modelAndView?.viewName)
        val stored = session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE) as PendingSignIn
        assertEquals(CONTRACT_PARTY_ID, stored.linkKey)
        assertEquals("ray.sponsible@gmail.com", stored.email)
        assertEquals(NOW.toEpochMilli() + 300_000, stored.expiresAt)
        assertEquals(false, result.flashMap["resent"])
    }

    @Test
    fun `unknown email keeps it in the field`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.NOT_FOUND, ErrorCode.USER_NOT_FOUND)).whenever(otpClient).create(any())

        val result = mvc.perform(post("$path/otp").param("email", "other@gmail.com").session(session)).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertEquals("other@gmail.com", model(result)["email"])
        assertEquals("Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien.", model(result)["error"])
        assertEquals(CONTRACT_PARTY_ID, model(result)["contractPartyId"])
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    @Test
    fun `code that can't be sent`() {
        doThrow(HttpClientErrorException(HttpStatus.BAD_REQUEST)).whenever(otpClient).create(any())

        val result = mvc.perform(post("$path/otp").param("email", "ray").session(session)).andReturn()

        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertEquals("ray", model(result)["email"])
        assertEquals(
            "Le code n'a pas pu être envoyé. Vérifiez votre connexion, puis réessayez.",
            model(result)["error"],
        )
    }

    @Test
    fun `locked account gets no code`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.AUTH_ACCOUNT_LOCKED, mapOf("lockedUntil" to lockedUntil())))
            .whenever(otpClient).create(any())

        val result = mvc.perform(post("$path/otp").param("resend", "true").session(session)).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertEquals("Trop de tentatives. Réessayez dans 42 minutes.", model(result)["error"])
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    @Test
    fun `a refused code request says when to retry`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.AUTH_RATE_LIMITED, mapOf("retryAt" to retryAt())))
            .whenever(otpClient).create(any())

        val result = mvc.perform(post("$path/otp").param("resend", "true").session(session)).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertEquals("Trop de demandes de code. Réessayez dans 42 minutes.", model(result)["error"])
        assertEquals(pending.email, model(result)["email"])
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    @Test
    fun `a refused request without retryAt uses the fallback`() {
        doThrow(error(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.AUTH_RATE_LIMITED)).whenever(otpClient).create(any())

        val result = mvc.perform(post("$path/otp").param("email", "ray@gmail.com").session(session)).andReturn()

        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertEquals("Trop de demandes de code. Réessayez plus tard.", model(result)["error"])
        assertEquals("ray@gmail.com", model(result)["email"])
    }

    @Test
    fun `resend reuses pending email`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(expiresAt = 0))

        val result = mvc.perform(
            post("$path/otp").param("resend", "true").param("email", "other@gmail.com").session(session),
        ).andReturn()

        val request = argumentCaptor<CreateOtpRequest>()
        verify(otpClient).create(request.capture())
        assertEquals("ray.sponsible@gmail.com", request.firstValue.email)
        assertEquals("redirect:$path?step=code", result.modelAndView?.viewName)
        assertEquals(true, result.flashMap["resent"])
        assertEquals(pending, session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    @Test
    fun `resend without pending`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(linkKey = "cp-other"))

        val result = mvc.perform(post("$path/otp").param("resend", "true").session(session)).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(otpClient, never()).create(any())
    }

    @Test
    fun `verify sets cookie and opens sign`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doReturn(AuthenticateResponse("token-123")).whenever(authClient).authenticate(any())
        val sessionId = session.id

        val result = mvc.perform(
            post("$path/verify").param("code", "123 456").param("email", "other@gmail.com").session(session),
        ).andReturn()

        val request = argumentCaptor<AuthenticateRequest>()
        verify(authClient).authenticate(request.capture())
        assertEquals("ray.sponsible@gmail.com", request.firstValue.email)
        assertEquals("e-signature", request.firstValue.applicationCode)
        assertEquals(AuthType.OTP, request.firstValue.authType)
        assertEquals("123456", request.firstValue.secret)

        assertEquals("redirect:$path?step=sign", result.modelAndView?.viewName)
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
        assertNotEquals(sessionId, session.id)
        verify(accessTokenService).set("token-123")
    }

    @Test
    fun `verify without pending`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(linkKey = "cp-other"))

        val result = mvc.perform(post("$path/verify").param("code", "123456").session(session)).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(authClient, never()).authenticate(any())
    }

    @Test
    fun `wrong code keeps code`() {
        assertVerifyError(ErrorCode.AUTH_INVALID_CREDENTIALS, "Code incorrect. Vérifiez les 6 chiffres reçus par e-mail.")
    }

    @Test
    fun `expired code`() {
        assertVerifyError(ErrorCode.AUTH_CREDENTIALS_EXPIRED, "Ce code a expiré. Demandez-en un nouveau ci-dessous.")
    }

    @Test
    fun `code already used`() {
        assertVerifyError(
            ErrorCode.AUTH_CREDENTIALS_ALREADY_USED,
            "Ce code a déjà été utilisé. Demandez-en un nouveau ci-dessous.",
        )
    }

    @Test
    fun `no e-signature access`() {
        assertVerifyError(
            ErrorCode.AUTH_ACCESS_DENIED,
            "Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien.",
        )
    }

    @Test
    fun `verify locked`() {
        assertVerifyError(
            ErrorCode.AUTH_ACCOUNT_LOCKED,
            "Trop de tentatives. Réessayez dans 42 minutes.",
            mapOf("lockedUntil" to lockedUntil()),
        )
    }

    @Test
    fun `verify wrong code shows the attempts left`() {
        assertVerifyError(
            ErrorCode.AUTH_INVALID_CREDENTIALS,
            "Code incorrect. Encore 1 tentative avant le blocage de votre compte.",
            mapOf("remainingAttempts" to 1),
        )
    }

    @Test
    fun `verify unexpected error`() {
        assertVerifyError(null, "Connexion impossible pour le moment. Réessayez dans quelques instants.")
    }

    @Test
    fun `sign step shows content`() {
        signIn()
        givenContract(CONTRACT)

        val result = mvc.perform(get(path).param("step", "sign")).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(CONTRACT_PARTY_ID, model(result)["contractPartyId"])
        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertEquals(CONTENT_HTML, view(result).contentHtml)
        assertEquals(CONTENT_URL, view(result).contentUrl)
        assertEquals("MNDT-2026-000042", view(result).contractNumber)
        assertTrue(view(result).canSign)

        val search = argumentCaptor<SearchContractRequest>()
        verify(contractClient).search(search.capture())
        assertEquals(listOf(CONTRACT_PARTY_ID), search.firstValue.contractPartyIds)
    }

    @Test
    fun `no sign button without content`() {
        signIn()
        givenContract(CONTRACT)
        doReturn(null).whenever(contentClient).fetch(CONTENT_URL)

        val result = mvc.perform(get(path).param("step", "sign")).andReturn()

        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertNull(view(result).contentHtml)
        assertEquals(false, view(result).canSign)
    }

    @Test
    fun `other account sees not yours`() {
        signIn()
        doReturn(emptyList<ContractSummary>()).whenever(contractClient).search(any())

        val result = mvc.perform(get(path).param("step", "sign")).andReturn()

        assertEquals(SignView(step = SignView.STEP_BLOCKED, blocked = SignView.BLOCKED_NOT_YOURS), view(result))
        verify(contractClient, never()).get(any())
        verify(contentClient, never()).fetch(any())
    }

    @Test
    fun `blocked states never show contract content`() {
        signIn()
        listOf(
            CONTRACT.copy(status = ContractStatus.CANCELLED) to SignView.BLOCKED_CANCELLED,
            CONTRACT.copy(status = ContractStatus.EXPIRED) to SignView.BLOCKED_EXPIRED,
            CONTRACT.copy(status = ContractStatus.DRAFT) to SignView.BLOCKED_UNAVAILABLE,
            signed() to SignView.BLOCKED_SIGNED,
            CONTRACT.copy(parties = CONTRACT.parties.map { it.copy(signatureRequired = false) }) to
                SignView.BLOCKED_NOT_REQUIRED,
        ).forEach { (contract, reason) ->
            givenContract(contract)

            val result = mvc.perform(get(path).param("step", "sign")).andReturn()

            assertEquals(SignView.STEP_BLOCKED, view(result).step)
            assertEquals(reason, view(result).blocked)
            assertNull(view(result).contentHtml)
        }
        verify(contentClient, never()).fetch(any())
    }

    @Test
    fun `done after signing`() {
        signIn()
        givenContract(signed())

        val result = mvc.perform(get(path).param("step", "done")).andReturn()

        assertEquals(SignView.STEP_DONE, view(result).step)
        assertEquals("18 oct. 2026 à 14:32", view(result).signedAt)
        verify(contentClient, never()).fetch(any())
    }

    @Test
    fun `signed out done shows the terminal confirmation`() {
        val fresh = MockHttpSession()
        fresh.setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice(CONTRACT_PARTY_ID, SignedOutNotice.SIGNED, false, NOW.toEpochMilli() + 300_000),
        )

        val result = mvc.perform(get(path).param("step", "done").session(fresh)).andReturn()

        assertEquals("no-store", result.response.getHeader("Cache-Control"))
        assertEquals(SignView.STEP_SIGNED_OUT, view(result).step)
        assertNull(fresh.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
        verify(contractClient, never()).search(any())
        verify(contentClient, never()).fetch(any())
    }

    @Test
    fun `another link's terminal notice shows the intro`() {
        session.setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice("cp-other", SignedOutNotice.SIGNED, false, NOW.toEpochMilli() + 300_000),
        )

        val result = mvc.perform(get(path).param("step", "done").session(session)).andReturn()

        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertNotNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    }

    @Test
    fun `an expired terminal notice shows the intro`() {
        session.setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice(CONTRACT_PARTY_ID, SignedOutNotice.SIGNED, false, NOW.toEpochMilli() - 1),
        )

        val result = mvc.perform(get(path).param("step", "done").session(session)).andReturn()

        assertEquals(SignView.STEP_INTRO, view(result).step)
        assertNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    }

    @Test
    fun `consent required`() {
        signIn()
        givenContract(CONTRACT)

        val result = mvc.perform(post(path).param("partyId", "cp-other").param("contentUrl", CONTENT_URL)).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertEquals(CONTENT_HTML, view(result).contentHtml)
        assertEquals("Cochez la case pour signer le contrat.", model(result)["error"])
        verify(contractClient, never()).sign(any(), any())
    }

    @Test
    fun `signs with ip and user agent`() {
        signIn()
        givenContract(CONTRACT)

        val result = mvc.perform(
            post(path)
                .param("consent", "yes")
                .param("contentUrl", CONTENT_URL)
                .param("partyId", "cp-other")
                .header(HttpHeaders.USER_AGENT, "Mozilla/5.0")
                .session(session)
                .with { it.apply { remoteAddr = "41.202.1.2" } },
        ).andReturn()

        val request = argumentCaptor<SignContractRequest>()
        verify(contractClient).sign(eq(CONTRACT.id), request.capture())
        assertEquals(SignContractRequest(CONTRACT_PARTY_ID, "41.202.1.2", "Mozilla/5.0", CONTENT_HASH), request.firstValue)
        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
        val notice = result.request.getSession(false)!!
            .getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as SignedOutNotice
        assertEquals(
            SignedOutNotice(CONTRACT_PARTY_ID, SignedOutNotice.SIGNED, false, NOW.toEpochMilli() + 300_000),
            notice,
        )
    }

    @Test
    fun `ignores a client-supplied X-Forwarded-For`() {
        signIn()
        givenContract(CONTRACT)

        mvc.perform(
            signPost()
                .header("X-Forwarded-For", "1.2.3.4")
                .with { it.apply { remoteAddr = "41.202.1.3" } },
        ).andReturn()

        val request = argumentCaptor<SignContractRequest>()
        verify(contractClient).sign(eq(CONTRACT.id), request.capture())
        assertEquals("41.202.1.3", request.firstValue.ipAddress)
    }

    @Test
    fun `changed content is shown again without signing`() {
        signIn()
        val newUrl = "https://storage.ndopify.cm/contracts/MNDT-2026-000042-v2.html"
        givenContract(CONTRACT.copy(contentUrl = newUrl))
        doReturn(ContractContent("<p>Nouvelle version</p>", "2".repeat(64))).whenever(contentClient).fetch(newUrl)

        val result = mvc.perform(signPost()).andReturn() // Posts the URL of the version shown before

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertEquals("<p>Nouvelle version</p>", view(result).contentHtml)
        assertEquals(newUrl, view(result).contentUrl)
        assertEquals(
            "Le contrat a été modifié depuis son affichage : relisez-le avant de signer.",
            model(result)["error"],
        )
        verify(contractClient, never()).sign(any(), any())
    }

    @Test
    fun `no content url posted does not sign`() {
        signIn()
        givenContract(CONTRACT)

        val result = mvc.perform(post(path).param("consent", "yes")).andReturn()

        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertEquals(SignController.CONTENT_CHANGED, model(result)["error"])
        verify(contractClient, never()).sign(any(), any())
    }

    @Test
    fun `content unavailable does not sign`() {
        signIn()
        givenContract(CONTRACT)
        doReturn(null).whenever(contentClient).fetch(CONTENT_URL)

        val result = mvc.perform(signPost()).andReturn()

        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertEquals(false, view(result).canSign)
        verify(contractClient, never()).sign(any(), any())
    }

    @Test
    fun `contract no longer signable goes to done without signing`() {
        signIn()
        givenContract(CONTRACT.copy(status = ContractStatus.CANCELLED))

        val result = mvc.perform(signPost().session(session)).andReturn()

        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(contractClient, never()).sign(any(), any())
        verify(accessTokenService, never()).remove()
        assertFalse(session.isInvalid)
    }

    @Test
    fun `second sign shows done`() {
        signIn()
        givenContract(CONTRACT)
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.CONTRACT_PARTY_ALREADY_SIGNED))
            .whenever(contractClient).sign(any(), any())

        val result = mvc.perform(signPost().session(session)).andReturn()

        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(accessTokenService, never()).remove()
        assertFalse(session.isInvalid)

        givenContract(signed())
        val done = mvc.perform(get(path).param("step", "done")).andReturn()
        assertEquals(SignView.STEP_DONE, view(done).step)
    }

    @Test
    fun `content not the contract's is shown again`() {
        signIn()
        givenContract(CONTRACT)
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.CONTRACT_CONTENT_MISMATCH))
            .whenever(contractClient).sign(any(), any())

        val result = mvc.perform(signPost()).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertEquals(SignController.CONTENT_CHANGED, model(result)["error"])
    }

    @Test
    fun `version conflict is shown again, to retry`() {
        listOf(ErrorCode.MANDATE_VERSION_CONFLICT, ErrorCode.CONTRACT_VERSION_CONFLICT, ErrorCode.HTTP_VERSION_CONFLICT)
            .forEach { code ->
                signIn()
                givenContract(CONTRACT)
                doThrow(error(HttpStatus.CONFLICT, code)).whenever(contractClient).sign(any(), any())

                val result = mvc.perform(signPost()).andReturn()

                assertEquals("sign", result.modelAndView?.viewName, code)
                assertEquals(SignView.STEP_SIGN, view(result).step, code)
                assertEquals(
                    "Signature non enregistrée. Réessayez dans quelques instants.",
                    model(result)["error"],
                    code,
                )
            }
    }

    @Test
    fun `sign failure`() {
        signIn()
        givenContract(CONTRACT)
        doThrow(HttpClientErrorException(HttpStatus.BAD_REQUEST)).whenever(contractClient).sign(any(), any())

        val result = mvc.perform(signPost()).andReturn()

        assertEquals(SignView.STEP_SIGN, view(result).step)
        assertEquals(
            "Votre signature n'a pas pu être enregistrée. Vérifiez votre connexion, puis réessayez.",
            model(result)["error"],
        )
    }

    @Test
    fun `sign without token`() {
        val result = mvc.perform(signPost()).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(contractClient, never()).sign(any(), any())
    }

    @Test
    fun `sign another's contract party`() {
        signIn()
        doReturn(emptyList<ContractSummary>()).whenever(contractClient).search(any())

        val result = mvc.perform(signPost()).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(contractClient, never()).sign(any(), any())
    }

    @Test
    fun `logout clears cookie`() {
        signIn()
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)

        val result = mvc.perform(post("$path/logout").session(session)).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
    }

    private fun assertVerifyError(code: String?, message: String, data: Map<String, Any>? = null) {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.CONFLICT, code, data)).whenever(authClient).authenticate(any())

        val result = mvc.perform(post("$path/verify").param("code", "123 45").session(session)).andReturn()

        assertEquals("sign", result.modelAndView?.viewName)
        assertEquals(SignView.STEP_CODE, view(result).step)
        assertEquals("ra•••@gmail.com", view(result).maskedEmail)
        assertEquals(message, model(result)["error"])
        assertEquals("12345", model(result)["code"])
        assertEquals(CONTRACT_PARTY_ID, model(result)["contractPartyId"])
        verify(accessTokenService, never()).set(any())
        // A wrong code keeps the sign-in pending, so the signer can try again or resend
        assertEquals(pending, session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    private fun retryAt(): String = NOW.plus(42, ChronoUnit.MINUTES).toString()

    private fun lockedUntil(): String = NOW.plus(42, ChronoUnit.MINUTES).toString()

    private fun signPost() = post(path).param("consent", "yes").param("contentUrl", CONTENT_URL)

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

    private fun view(result: MvcResult): SignView = model(result)["view"] as SignView

    private fun model(result: MvcResult): Map<String, Any?> = result.modelAndView?.model ?: emptyMap()
}
