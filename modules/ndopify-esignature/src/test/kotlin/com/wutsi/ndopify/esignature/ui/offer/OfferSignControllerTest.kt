package com.wutsi.ndopify.esignature.ui.offer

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
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.esignature.client.ndopify.NdAuthClient
import com.wutsi.ndopify.esignature.client.ndopify.NdListingClient
import com.wutsi.ndopify.esignature.client.ndopify.NdLocationClient
import com.wutsi.ndopify.esignature.client.ndopify.NdOfferClient
import com.wutsi.ndopify.esignature.client.ndopify.NdOtpClient
import com.wutsi.ndopify.esignature.config.NoStoreFilter
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_CLOSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_REFUSED_OWNER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.CONTENT_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LINK_ID
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LISTING
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.NOW
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OFFER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.RELAYED_OWNER_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.WITH_OWNER
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignInSteps
import com.wutsi.ndopify.esignature.ui.signin.SignedOutNotice
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferSignControllerTest {
    private val otpClient = mock<NdOtpClient>()
    private val authClient = mock<NdAuthClient>()
    private val offerClient = mock<NdOfferClient>()
    private val listingClient = mock<NdListingClient>()
    private val locationClient = mock<NdLocationClient>()
    private val accessTokenService = mock<AccessTokenService>()
    private val tenantContext = mock<TenantContext> {
        on { getTenant() } doReturn TENANT
    }
    private val clock = Clock.fixed(NOW, ZoneOffset.UTC)
    private val path = "/offers/$LINK_ID"
    private val pending = PendingSignIn("offer:$LINK_ID", "sandrine@exemple.com", NOW.toEpochMilli() + 300_000)
    private lateinit var session: MockHttpSession
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        val controller = OfferSignController(
            SignInSteps(otpClient, authClient, accessTokenService, clock),
            offerClient,
            listingClient,
            locationClient,
            OfferSignViews(clock, tenantContext),
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .addFilters<StandaloneMockMvcBuilder>(NoStoreFilter())
            .build()
        session = MockHttpSession()
        doReturn(LISTING).whenever(listingClient).get(LISTING.id)
        doReturn(LOCATIONS.values.toList()).whenever(locationClient).search(any())
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `signed out shows nothing of the offer`() {
        val result = mvc.perform(get(path).session(session)).andReturn()

        assertEquals("offer", result.modelAndView?.viewName)
        assertEquals(LINK_ID, model(result)["linkId"])
        assertEquals(OfferSignView(step = OfferSignView.STEP_INTRO), view(result))
        verify(offerClient, never()).getByLink(any())
        verify(listingClient, never()).get(any())
    }

    @Test
    fun `code step with this link's pending only`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        assertEquals(OfferSignView.STEP_CODE, view(mvc.perform(get(path).param("step", "code").session(session)).andReturn()).step)

        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(linkKey = "cp-customer"))
        assertEquals(OfferSignView.STEP_INTRO, view(mvc.perform(get(path).param("step", "code").session(session)).andReturn()).step)
    }

    @Test
    fun `requests a code for this link`() {
        val result = mvc.perform(post("$path/otp").param("email", "Sandrine@Exemple.com").session(session)).andReturn()

        val request = argumentCaptor<CreateOtpRequest>()
        verify(otpClient).create(request.capture())
        assertEquals("sandrine@exemple.com", request.firstValue.email)
        assertEquals("redirect:$path?step=code", result.modelAndView?.viewName)
        assertEquals("offer:$LINK_ID", (session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE) as PendingSignIn).linkKey)
    }

    @Test
    fun `an unknown e-mail names the offer`() {
        doThrow(error(HttpStatus.NOT_FOUND, ErrorCode.USER_NOT_FOUND)).whenever(otpClient).create(any())

        val result = mvc.perform(post("$path/otp").param("email", "other@exemple.com").session(session)).andReturn()

        assertEquals(OfferSignView.STEP_INTRO, view(result).step)
        assertEquals("other@exemple.com", model(result)["email"])
        assertEquals("Aucune offre pour cette adresse. Utilisez celle qui a reçu ce lien.", model(result)["error"])
    }

    @Test
    fun `verify opens the offer`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doReturn(AuthenticateResponse("token-1")).whenever(authClient).authenticate(any())

        val result = mvc.perform(post("$path/verify").param("code", "123456").session(session)).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(accessTokenService).set("token-1")
    }

    @Test
    fun `a wrong code keeps the code step`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.AUTH_INVALID_CREDENTIALS)).whenever(authClient).authenticate(any())

        val result = mvc.perform(post("$path/verify").param("code", "12345").session(session)).andReturn()

        assertEquals(OfferSignView.STEP_CODE, view(result).step)
        assertEquals("12345", model(result)["code"])
        assertEquals(SignInSteps.CODE_WRONG, model(result)["error"])
    }

    @Test
    fun `verify without pending`() {
        val result = mvc.perform(post("$path/verify").param("code", "123456").session(session)).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(authClient, never()).authenticate(any())
    }

    @Test
    fun `the buyer reads the offer to sign`() {
        signIn()
        givenOffer(OFFER)

        val result = mvc.perform(get(path)).andReturn()

        val view = view(result)
        assertEquals(OfferSignView.STEP_SIGN, view.step)
        assertEquals("OFF-2026-000042", view.number)
        assertEquals("Appartement · 2 chambres · Bonapriso, Douala", view.propertyLabel)
        assertEquals(CONTENT_HASH, view.contentHash)
    }

    @Test
    fun `the offer still shows when the listing can't be read`() {
        signIn()
        givenOffer(OFFER)
        doThrow(ResourceAccessException("down")).whenever(listingClient).get(any())

        val view = view(mvc.perform(get(path)).andReturn())

        assertEquals(OfferSignView.STEP_SIGN, view.step)
        assertEquals("Annonce n° 9008", view.propertyLabel)
    }

    @Test
    fun `another party sees not-yours`() {
        signIn()
        doThrow(error(HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)).whenever(offerClient).getByLink(LINK_ID)

        val result = mvc.perform(get(path)).andReturn()

        assertEquals(OfferSignView(step = OfferSignView.STEP_NOT_YOURS), view(result))
        verify(listingClient, never()).get(any())
    }

    @Test
    fun `an unknown link is not found`() {
        signIn()
        doReturn(null).whenever(offerClient).getByLink(LINK_ID)

        assertEquals(404, mvc.perform(get(path)).andReturn().response.status)
    }

    @Test
    fun `signs with the evidence`() {
        signIn()
        givenOffer(OFFER)

        val result = mvc.perform(
            answer("sign")
                .header(HttpHeaders.USER_AGENT, "Mozilla/5.0")
                .header("X-Forwarded-For", "1.2.3.4")
                .session(session)
                .with { it.apply { remoteAddr = "41.202.1.2" } },
        ).andReturn()

        val request = argumentCaptor<SignOfferRequest>()
        verify(offerClient).sign(eq(LINK_ID), request.capture())
        assertEquals(SignOfferRequest(CONTENT_HASH, "41.202.1.2", "Mozilla/5.0"), request.firstValue)
        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
        val notice = result.request.getSession(false)!!
            .getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as SignedOutNotice
        assertEquals("offer:$LINK_ID", notice.linkKey)
        assertEquals(SignedOutNotice.SIGNED, notice.outcome)
        assertEquals(false, notice.owner)
    }

    @Test
    fun `signed shows the proof`() {
        signIn()
        givenOffer(SIGNED)

        val view = view(mvc.perform(get(path).param("step", "done")).andReturn())

        assertEquals(OfferSignView.STEP_SIGNED, view.step)
        assertEquals(SIGNED.signatures[0].signatureHash, view.signature?.hash)
    }

    @Test
    fun `a signed-out done renders the approved answer, not the offer`() {
        val fresh = MockHttpSession()
        fresh.setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice("offer:$LINK_ID", SignedOutNotice.APPROVED, owner = true, NOW.toEpochMilli() + 300_000),
        )

        val result = mvc.perform(get(path).param("step", "done").session(fresh)).andReturn()

        assertEquals("no-store", result.response.getHeader("Cache-Control"))
        val view = view(result)
        assertEquals(OfferSignView.STEP_SIGNED_OUT, view.step)
        assertEquals(SignedOutNotice.APPROVED, view.outcome)
        assertTrue(view.owner)
        assertNull(fresh.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
        verify(offerClient, never()).getByLink(any())
        verify(listingClient, never()).get(any())
    }

    @Test
    fun `another link's signed-out notice shows the intro`() {
        session.setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice("offer:other", SignedOutNotice.APPROVED, owner = true, NOW.toEpochMilli() + 300_000),
        )

        val result = mvc.perform(get(path).param("step", "done").session(session)).andReturn()

        assertEquals(OfferSignView.STEP_INTRO, view(result).step)
        assertNotNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    }

    @Test
    fun `an expired signed-out notice shows the intro`() {
        session.setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice("offer:$LINK_ID", SignedOutNotice.APPROVED, owner = true, NOW.toEpochMilli() - 1),
        )

        val result = mvc.perform(get(path).param("step", "done").session(session)).andReturn()

        assertEquals(OfferSignView.STEP_INTRO, view(result).step)
        assertNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    }

    @Test
    fun `refuse opens the form`() {
        signIn()
        givenOffer(OFFER)

        val result = mvc.perform(answer("refuse")).andReturn()

        assertEquals(OfferSignView.STEP_REFUSE, view(result).step)
        assertEquals(CONTENT_HASH, view(result).contentHash)
        verify(offerClient, never()).refuse(any(), any())
        verify(offerClient, never()).sign(any(), any())
    }

    @Test
    fun `refuses with the comment`() {
        signIn()
        givenOffer(OFFER)

        val result = mvc.perform(
            refusal()
                .param("comment", "  Trop cher  ")
                .header(HttpHeaders.USER_AGENT, "Mozilla/5.0")
                .session(session)
                .with { it.apply { remoteAddr = "41.202.1.2" } },
        ).andReturn()

        val request = argumentCaptor<RefuseOfferRequest>()
        verify(offerClient).refuse(eq(LINK_ID), request.capture())
        assertEquals(RefuseOfferRequest(CONTENT_HASH, "41.202.1.2", "Mozilla/5.0", "Trop cher"), request.firstValue)
        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
        val notice = result.request.getSession(false)!!
            .getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as SignedOutNotice
        assertEquals("offer:$LINK_ID", notice.linkKey)
        assertEquals(SignedOutNotice.REFUSED, notice.outcome)
        assertEquals(false, notice.owner)
    }

    @Test
    fun `an empty comment is none`() {
        signIn()
        givenOffer(OFFER)

        mvc.perform(refusal().param("comment", "  ")).andReturn()

        val request = argumentCaptor<RefuseOfferRequest>()
        verify(offerClient).refuse(eq(LINK_ID), request.capture())
        assertNull(request.firstValue.comment)
    }

    @Test
    fun `a too long comment is refused here`() {
        signIn()
        givenOffer(OFFER)

        val result = mvc.perform(refusal().param("comment", "a".repeat(501))).andReturn()

        assertEquals(OfferSignView.STEP_REFUSE, view(result).step)
        assertEquals(OfferSignController.COMMENT_TOO_LONG, model(result)["commentError"])
        verify(offerClient, never()).refuse(any(), any())
    }

    @Test
    fun `no consent shows the error and sends nothing`() {
        signIn()
        givenOffer(OFFER)

        listOf("sign" to "sign", "refuse" to "refuse").forEach { (action, error) ->
            val result = mvc.perform(post(path).param("action", action).param("contentHash", CONTENT_HASH)).andReturn()

            assertEquals(OfferSignView.STEP_SIGN, view(result).step, action)
            assertEquals(error, model(result)["consentError"], action)
        }

        val result = mvc.perform(post("$path/refuse").param("contentHash", CONTENT_HASH)).andReturn()
        assertEquals(OfferSignView.STEP_SIGN, view(result).step)
        assertEquals("refuse", model(result)["consentError"])

        verify(offerClient, never()).sign(any(), any())
        verify(offerClient, never()).refuse(any(), any())
    }

    @Test
    fun `content mismatch shows the offer again`() {
        signIn()
        givenOffer(OFFER)
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.OFFER_CONTENT_MISMATCH)).whenever(offerClient).sign(any(), any())
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.OFFER_CONTENT_MISMATCH)).whenever(offerClient).refuse(any(), any())

        listOf(answer("sign"), refusal()).forEach { request ->
            val result = mvc.perform(request).andReturn()

            assertEquals("offer", result.modelAndView?.viewName)
            assertEquals(OfferSignView.STEP_SIGN, view(result).step)
            assertEquals(CONTENT_HASH, view(result).contentHash)
            assertEquals(true, model(result)["contentChanged"])
        }
    }

    @Test
    fun `no content hash posted signs nothing`() {
        signIn()
        givenOffer(OFFER)

        val result = mvc.perform(post(path).param("action", "sign").param("consent", "yes")).andReturn()

        assertEquals(true, model(result)["contentChanged"])
        verify(offerClient, never()).sign(any(), any())
    }

    @Test
    fun `a 409 shows the outcome`() {
        signIn()
        givenOffer(OFFER)
        listOf(ErrorCode.OFFER_NOT_AWAITING_BUYER, ErrorCode.OFFER_EXPIRED).forEach { code ->
            doThrow(error(HttpStatus.CONFLICT, code)).whenever(offerClient).sign(any(), any())

            val result = mvc.perform(answer("sign").session(session)).andReturn()

            assertEquals("redirect:$path?step=done", result.modelAndView?.viewName, code)
            assertNull(result.flashMap["outcome"], code)
            verify(accessTokenService, never()).remove()
            assertFalse(session.isInvalid)
        }

        givenOffer(SIGNED)
        assertEquals(OfferSignView.STEP_SIGNED, view(mvc.perform(get(path).param("step", "done")).andReturn()).step)
    }

    @Test
    fun `any other failure is shown, to retry`() {
        signIn()
        givenOffer(OFFER)
        doThrow(HttpClientErrorException(HttpStatus.BAD_REQUEST)).whenever(offerClient).sign(any(), any())
        doThrow(HttpClientErrorException(HttpStatus.BAD_REQUEST)).whenever(offerClient).refuse(any(), any())

        val sign = mvc.perform(answer("sign")).andReturn()
        assertEquals(OfferSignView.STEP_SIGN, view(sign).step)
        assertEquals(OfferSignController.ANSWER_FAILED, model(sign)["error"])

        val refuse = mvc.perform(refusal().param("comment", "Trop cher")).andReturn()
        assertEquals(OfferSignView.STEP_REFUSE, view(refuse).step)
        assertEquals(OfferSignController.ANSWER_FAILED, model(refuse)["error"])
        assertEquals("Trop cher", model(refuse)["comment"])
    }

    @Test
    fun expired() {
        signIn()
        givenOffer(OFFER.copy(status = OfferStatus.EXPIRED))

        assertEquals(OfferSignView(step = OfferSignView.STEP_EXPIRED), view(mvc.perform(get(path)).andReturn()))

        val result = mvc.perform(answer("sign")).andReturn()
        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(offerClient, never()).sign(any(), any())
    }

    @Test
    fun withdrawn() {
        signIn()
        givenOffer(OFFER.copy(status = OfferStatus.WITHDRAWN))

        assertEquals(OfferSignView(step = OfferSignView.STEP_WITHDRAWN), view(mvc.perform(get(path)).andReturn()))

        val result = mvc.perform(refusal()).andReturn()
        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(offerClient, never()).refuse(any(), any())
    }

    @Test
    fun refused() {
        signIn()
        givenOffer(REFUSED)

        assertEquals(OfferSignView(step = OfferSignView.STEP_REFUSED), view(mvc.perform(get(path)).andReturn()))
    }

    @Test
    fun `answers need a token`() {
        assertEquals("redirect:$path", mvc.perform(answer("sign").session(session)).andReturn().modelAndView?.viewName)
        assertEquals("redirect:$path", mvc.perform(refusal().session(session)).andReturn().modelAndView?.viewName)
        verify(offerClient, never()).getByLink(any())
        verify(accessTokenService, never()).remove()
        assertFalse(session.isInvalid)
    }

    @Test
    fun `answering another party's offer sends nothing`() {
        signIn()
        doThrow(error(HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)).whenever(offerClient).getByLink(LINK_ID)

        assertEquals(OfferSignView.STEP_NOT_YOURS, view(mvc.perform(answer("sign").session(session)).andReturn()).step)
        assertEquals(OfferSignView.STEP_NOT_YOURS, view(mvc.perform(refusal().session(session)).andReturn()).step)
        verify(offerClient, never()).sign(any(), any())
        verify(offerClient, never()).refuse(any(), any())
        verify(accessTokenService, never()).remove()
        assertFalse(session.isInvalid)
    }

    @Test
    fun logout() {
        signIn()

        val result = mvc.perform(post("$path/logout").session(session)).andReturn()

        assertEquals("redirect:$path", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
    }

    @Test
    fun `the owner reads from the owner link`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(get(path)).andReturn()

        val view = view(result)
        assertEquals(OfferSignView.STEP_OWNER_REVIEW, view.step)
        assertEquals("OFF-2026-000042", view.number)
        assertEquals("Appartement · 2 chambres · Bonapriso, Douala", view.propertyLabel)
        assertEquals("Sandrine Eboa", view.customerName)
        assertEquals(CONTENT_HASH, view.contentHash)
        assertEquals("10 déc. 2026", view.buyerDecidedDate)
        assertNull(view.deadline)
        assertTrue(view.owner)
    }

    @Test
    fun `the owner's approve shows the confirmation and sends nothing`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(ownerAnswer("approve")).andReturn()

        val view = view(result)
        assertEquals(OfferSignView.STEP_OWNER_APPROVE_CONFIRM, view.step)
        assertEquals(CONTENT_HASH, view.contentHash)
        verify(offerClient, never()).approve(any(), any())
    }

    @Test
    fun `the owner approves from the confirmation`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(
            approve()
                .header(HttpHeaders.USER_AGENT, "Mozilla/5.0")
                .session(session)
                .with { it.apply { remoteAddr = "41.202.1.2" } },
        ).andReturn()

        val request = argumentCaptor<SignOfferRequest>()
        verify(offerClient).approve(eq(LINK_ID), request.capture())
        assertEquals(SignOfferRequest(CONTENT_HASH, "41.202.1.2", "Mozilla/5.0"), request.firstValue)
        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
        val notice = result.request.getSession(false)!!
            .getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as SignedOutNotice
        assertEquals("offer:$LINK_ID", notice.linkKey)
        assertEquals(SignedOutNotice.APPROVED, notice.outcome)
        assertEquals(true, notice.owner)

        givenOffer(OWNER_APPROVED)
        val page = mvc.perform(get(path).param("step", "done")).andReturn()
        assertEquals(OfferSignView.STEP_OWNER_APPROVED, view(page).step)
        assertEquals(OfferFixtures.OWNER_SIGNATURE_HASH, view(page).signature?.hash)
    }

    @Test
    fun `the approval confirmation without consent sends nothing`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(post("$path/approve").param("contentHash", CONTENT_HASH)).andReturn()

        assertEquals(OfferSignView.STEP_OWNER_REVIEW, view(result).step)
        assertEquals("approve", model(result)["consentError"])
        verify(offerClient, never()).approve(any(), any())
    }

    @Test
    fun `the owner refuses with the reason and comment`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(
            ownerRefusal()
                .param("reason", "PRICE")
                .param("comment", "  Prix trop bas  ")
                .header(HttpHeaders.USER_AGENT, "Mozilla/5.0")
                .session(session)
                .with { it.apply { remoteAddr = "41.202.1.2" } },
        ).andReturn()

        val request = argumentCaptor<OwnerRefuseOfferRequest>()
        verify(offerClient).refuseByOwner(eq(LINK_ID), request.capture())
        assertEquals(
            OwnerRefuseOfferRequest(CONTENT_HASH, "41.202.1.2", "Mozilla/5.0", OfferRefusalReason.PRICE, "Prix trop bas"),
            request.firstValue,
        )
        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
        val notice = result.request.getSession(false)!!
            .getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as SignedOutNotice
        assertEquals("offer:$LINK_ID", notice.linkKey)
        assertEquals(SignedOutNotice.REFUSED, notice.outcome)
        assertEquals(true, notice.owner)

        givenOffer(OWNER_REFUSED)
        assertEquals(OfferSignView.STEP_OWNER_REFUSED, view(mvc.perform(get(path)).andReturn()).step)
    }

    @Test
    fun `a relayed refusal reads as refused for the owner`() {
        signIn()
        givenOffer(RELAYED_OWNER_REFUSED)

        val view = view(mvc.perform(get(path)).andReturn())

        assertEquals(OfferSignView.STEP_OWNER_REFUSED, view.step)
        assertTrue(view.relayed)
        assertEquals("Brigitte Fotso", view.relayedBy)
    }

    @Test
    fun `an owner closed by another acceptance reads as closed`() {
        signIn()
        givenOffer(OfferFixtures.OWNER_CLOSED)

        assertEquals(OfferSignView.STEP_OWNER_CLOSED, view(mvc.perform(get(path)).andReturn()).step)
    }

    @Test
    fun `the owner before transmit is refused`() {
        signIn()
        doThrow(error(HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)).whenever(offerClient).getByLink(LINK_ID)

        val result = mvc.perform(get(path).session(session)).andReturn()

        assertEquals(OfferSignView(step = OfferSignView.STEP_NOT_YOURS), view(result))
        verify(listingClient, never()).get(any())
        verify(accessTokenService, never()).remove()
        assertFalse(session.isInvalid)
    }

    @Test
    fun `the owner without consent is answered on the review, nothing sent`() {
        signIn()
        givenOffer(WITH_OWNER)

        listOf("approve" to "approve", "refuse" to "refuse").forEach { (action, error) ->
            val result = mvc.perform(post(path).param("action", action).param("contentHash", CONTENT_HASH)).andReturn()

            assertEquals(OfferSignView.STEP_OWNER_REVIEW, view(result).step, action)
            assertEquals(error, model(result)["consentError"], action)
        }

        val result = mvc.perform(post("$path/refuse").param("contentHash", CONTENT_HASH).param("reason", "PRICE")).andReturn()
        assertEquals(OfferSignView.STEP_OWNER_REVIEW, view(result).step)
        assertEquals("refuse", model(result)["consentError"])

        verify(offerClient, never()).approve(any(), any())
        verify(offerClient, never()).refuseByOwner(any(), any())
    }

    @Test
    fun `the owner's refuse opens the form`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(ownerAnswer("refuse")).andReturn()

        val view = view(result)
        assertEquals(OfferSignView.STEP_OWNER_REFUSE_FORM, view.step)
        assertEquals(CONTENT_HASH, view.contentHash)
        assertEquals(4, view.reasons.size)
        verify(offerClient, never()).approve(any(), any())
        verify(offerClient, never()).refuseByOwner(any(), any())
    }

    @Test
    fun `the owner refusal needs a reason`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(ownerRefusal().param("comment", "Trop cher")).andReturn()

        assertEquals(OfferSignView.STEP_OWNER_REFUSE_FORM, view(result).step)
        assertEquals(OfferSignController.REASON_REQUIRED, model(result)["reasonError"])
        assertEquals("Trop cher", model(result)["comment"])
        verify(offerClient, never()).refuseByOwner(any(), any())
    }

    @Test
    fun `the owner refusal comment is at most 1000 characters`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(ownerRefusal().param("reason", "OTHER").param("comment", "a".repeat(1001))).andReturn()

        assertEquals(OfferSignView.STEP_OWNER_REFUSE_FORM, view(result).step)
        assertEquals(OfferSignController.OWNER_COMMENT_TOO_LONG, model(result)["commentError"])
        verify(offerClient, never()).refuseByOwner(any(), any())
    }

    @Test
    fun `an owner refusal without comment sends none`() {
        signIn()
        givenOffer(WITH_OWNER)

        mvc.perform(ownerRefusal().param("reason", "PROPERTY_UNAVAILABLE").param("comment", "  ")).andReturn()

        val request = argumentCaptor<OwnerRefuseOfferRequest>()
        verify(offerClient).refuseByOwner(eq(LINK_ID), request.capture())
        assertNull(request.firstValue.comment)
    }

    @Test
    fun `the owner approve's changed hash shows the review again`() {
        signIn()
        givenOffer(WITH_OWNER)

        val result = mvc.perform(approve().param("contentHash", "stale")).andReturn()

        assertEquals(OfferSignView.STEP_OWNER_REVIEW, view(result).step)
        assertEquals(CONTENT_HASH, view(result).contentHash)
        assertEquals(true, model(result)["contentChanged"])
        verify(offerClient, never()).approve(any(), any())
    }

    @Test
    fun `the owner approve's content mismatch shows the review again`() {
        signIn()
        givenOffer(WITH_OWNER)
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.OFFER_CONTENT_MISMATCH)).whenever(offerClient).approve(any(), any())
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.OFFER_CONTENT_MISMATCH)).whenever(offerClient).refuseByOwner(any(), any())

        listOf(approve(), ownerRefusal().param("reason", "PRICE")).forEach { request ->
            val result = mvc.perform(request).andReturn()

            assertEquals(OfferSignView.STEP_OWNER_REVIEW, view(result).step)
            assertEquals(CONTENT_HASH, view(result).contentHash)
            assertEquals(true, model(result)["contentChanged"])
        }
    }

    @Test
    fun `a late owner answer goes to the expired step`() {
        signIn()
        givenOffer(WITH_OWNER.copy(ownerDeadline = java.util.Date.from(java.time.Instant.parse("2026-12-10T08:13:00Z"))))

        val approveResult = mvc.perform(approve().session(session)).andReturn()
        assertEquals("redirect:$path?step=done", approveResult.modelAndView?.viewName)
        verify(offerClient, never()).approve(any(), any())

        val refuseResult = mvc.perform(ownerRefusal().param("reason", "PRICE").session(session)).andReturn()
        assertEquals("redirect:$path?step=done", refuseResult.modelAndView?.viewName)
        verify(offerClient, never()).refuseByOwner(any(), any())
        verify(accessTokenService, never()).remove()
        assertFalse(session.isInvalid)
    }

    @Test
    fun `an owner 409 shows the outcome`() {
        signIn()
        givenOffer(WITH_OWNER)
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITH_OWNER)).whenever(offerClient).approve(any(), any())

        val result = mvc.perform(approve().session(session)).andReturn()

        assertEquals("redirect:$path?step=done", result.modelAndView?.viewName)
        assertNull(result.flashMap["outcome"])
        verify(accessTokenService, never()).remove()
        assertFalse(session.isInvalid)

        givenOffer(OWNER_APPROVED)
        assertEquals(OfferSignView.STEP_OWNER_APPROVED, view(mvc.perform(get(path).param("step", "done")).andReturn()).step)
    }

    @Test
    fun `the buyer reads the answer`() {
        signIn()

        listOf(
            BUYER_APPROVED to OfferSignView.STEP_BUYER_APPROVED,
            BUYER_REFUSED_OWNER to OfferSignView.STEP_BUYER_REFUSED_OWNER,
            BUYER_CLOSED to OfferSignView.STEP_BUYER_CLOSED,
        ).forEach { (offer, step) ->
            givenOffer(offer)

            val view = view(mvc.perform(get(path)).andReturn())

            assertEquals(step, view.step)
            assertNull(view.signature)
            assertNull(view.contentHash)
        }
    }

    private fun ownerAnswer(action: String): MockHttpServletRequestBuilder =
        post(path).param("action", action).param("consent", "yes").param("contentHash", CONTENT_HASH)

    private fun approve(): MockHttpServletRequestBuilder =
        post("$path/approve").param("consent", "yes").param("contentHash", CONTENT_HASH)

    private fun ownerRefusal(): MockHttpServletRequestBuilder =
        post("$path/refuse").param("consent", "yes").param("contentHash", CONTENT_HASH)

    private fun answer(action: String): MockHttpServletRequestBuilder =
        post(path).param("action", action).param("consent", "yes").param("contentHash", CONTENT_HASH)

    private fun refusal(): MockHttpServletRequestBuilder =
        post("$path/refuse").param("consent", "yes").param("contentHash", CONTENT_HASH)

    private fun signIn() {
        SecurityContextHolder.setContext(SecurityContextImpl(JwtAuthentication(JwtPrincipal(mock<DecodedJWT>()))))
    }

    private fun givenOffer(offer: Offer) {
        doReturn(offer).whenever(offerClient).getByLink(LINK_ID)
    }

    private fun error(status: HttpStatus, code: String?): HttpClientErrorException {
        val ex = HttpClientErrorException.create(status, "", HttpHeaders.EMPTY, ByteArray(0), null)
        if (code != null) {
            ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        }
        return ex
    }

    private fun view(result: MvcResult): OfferSignView = model(result)["view"] as OfferSignView

    private fun model(result: MvcResult): Map<String, Any?> = result.modelAndView?.model ?: emptyMap()
}
