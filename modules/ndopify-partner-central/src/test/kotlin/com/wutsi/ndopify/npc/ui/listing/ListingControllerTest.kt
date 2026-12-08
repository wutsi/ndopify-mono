package com.wutsi.ndopify.npc.ui.listing

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.COMPLETE
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.IMAGES
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.LISTING
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.SENT
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageCallout
import com.wutsi.ndopify.npc.ui.mandate.MandateController
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyLong
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import org.springframework.web.util.UriComponentsBuilder
import org.springframework.web.util.UriUtils
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val listingClient = mock<NdListingClient>()
    private val mandateClient = mock<NdMandateClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val matchClient = mock<NdMatchClient>()
    private val agentClient = mock<NdAgentClient>()
    private lateinit var mvc: MockMvc

    private val mandate = Mandate(
        id = 203,
        agentId = AGENT.id,
        status = MandateStatus.APPROVED,
        mandateType = MandateType.LISTING,
    )

    @BeforeEach
    fun setUp() {
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        // A Long? method of a mock answers 0, not null: no listing unless a test says so
        doReturn(null).whenever(listingClient).findIdByMandate(any(), any())
        doReturn(LISTING).whenever(listingClient).get(501)
        doReturn(IMAGES).whenever(listingClient).images(501)
        doReturn(mandate).whenever(mandateClient).get(203)

        val controller = ListingController(
            currentAgent,
            listingClient,
            mandateClient,
            locationClient,
            tenantContext,
            matchClient,
            agentClient,
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun flash(result: MvcResult) = result.flashMap[ListingController.OUTCOME]

    private fun queryParam(url: String, name: String): String? =
        UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst(name)

    private fun conflict(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    @Test
    fun show() {
        val result = mvc.perform(get("/listings/501")).andReturn()

        assertEquals("listing", result.modelAndView?.viewName)
        val view = model(result)["listing"] as ListingView
        assertEquals(501L, view.id)
        assertEquals("Annonce · Appartement, Bonapriso", view.title)
        assertEquals("2 photos · 5 au moins", view.rows.first { it.url.endsWith("/photos") }.summary)
        assertEquals("SN", model(result)["initials"])
        assertNull(model(result)["locked"])
    }

    @Test
    fun `a verified listing reads the neutral publication hold, no ownership read`() {
        doReturn(COMPLETE.copy(status = ListingStatus.VERIFIED, modifiedAt = SENT)).whenever(listingClient).get(501)

        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertEquals(ListingRules.Tag("Vérifiée — publication en cours", "warning"), view.tag)
        assertTrue(view.publicationHold)
        assertNull(view.panel)
        verify(mandateClient, never()).ownership(anyLong())
    }

    @Test
    fun `no listing page reads the ownership verdict`() {
        listOf(
            ListingStatus.DRAFT,
            ListingStatus.PENDING_VERIFICATION,
            ListingStatus.UNDER_VERIFICATION,
            ListingStatus.PUBLISHING,
            ListingStatus.PUBLISHED,
            ListingStatus.RENTED,
            ListingStatus.SOLD,
            ListingStatus.EXPIRED,
            ListingStatus.CANCELLED,
        ).forEach { status ->
            doReturn(COMPLETE.copy(status = status, publishedAt = SENT)).whenever(listingClient).get(501)

            val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

            assertFalse(view.publicationHold)
            verify(mandateClient, never()).ownership(anyLong())
        }
    }

    @Test
    fun `an under-offer listing reaches the page`() {
        doReturn(LISTING.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT, underOffer = true))
            .whenever(listingClient).get(501)

        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertTrue(view.underOffer)
        assertEquals(ListingRules.Tag("Sous offre", "success"), view.tag)
    }

    @Test
    fun `another agent's listing page reads no ownership verdict`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT))
            .whenever(listingClient).get(501)

        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertTrue(view.readOnly)
        assertFalse(view.publicationHold)
        verify(mandateClient, never()).ownership(anyLong())
    }

    @Test
    fun `published listing - activity line`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, 2, 1, 2, 3))).whenever(listingClient).stats(listOf(501L))

        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertEquals("2\u00A0personnes intéressées · 3\u00A0visites · 3\u00A0offres", view.stats)
    }

    @Test
    fun `draft listing - no activity line`() {
        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertNull(view.stats)
        verify(listingClient, never()).stats(any())
    }

    @Test
    fun `show - published, no proposals (they are on the mandate page)`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)).whenever(listingClient).get(501)

        mvc.perform(get("/listings/501")).andReturn()

        verify(mandateClient, never()).searchByIds(any(), any())
    }

    @Test
    fun `show - images unavailable`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).images(501)

        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertEquals("", view.rows.first { it.url.endsWith("/photos") }.summary)
    }

    @Test
    fun `show - another agent's draft is locked`() {
        doReturn(LISTING.copy(agentId = 999)).whenever(listingClient).get(501)

        val result = mvc.perform(get("/listings/501")).andReturn()

        assertEquals("listing", result.modelAndView?.viewName)
        assertEquals(true, model(result)["locked"])
        assertNull(model(result)["listing"])
    }

    @Test
    fun `show - not found is locked`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(listingClient).get(501)

        assertEquals(true, model(mvc.perform(get("/listings/501")).andReturn())["locked"])
    }

    @Test
    fun `show - server error is unavailable, not locked`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(listingClient).get(501)

        val result = mvc.perform(get("/listings/501")).andReturn()

        assertEquals("listing", result.modelAndView?.viewName)
        assertEquals(true, model(result)["unavailable"])
        assertNull(model(result)["locked"])
    }

    @Test
    fun `show - network error is unavailable`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).get(501)

        assertEquals(true, model(mvc.perform(get("/listings/501")).andReturn())["unavailable"])
    }

    @Test
    fun `show - unknown status is locked`() {
        doReturn(LISTING.copy(status = ListingStatus.UNKNOWN)).whenever(listingClient).get(501)

        assertEquals(true, model(mvc.perform(get("/listings/501")).andReturn())["locked"])
    }

    @Test
    fun `show - co-brokerage listing`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT, description = "Public"))
            .whenever(listingClient).get(501)
        doReturn(Match(id = 9009, mandateId = 204, listingId = 501, coBrokerage = true, status = MatchStatus.ACTIVE))
            .whenever(matchClient).get(9009)
        doReturn(Mandate(id = 204, agentId = AGENT.id, mandateType = MandateType.SEARCH, status = MandateStatus.APPROVED))
            .whenever(mandateClient).get(204)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val view = model(mvc.perform(get("/listings/501?match=9009")).andReturn())["listing"] as ListingView

        assertTrue(view.readOnly)
        val agent = view.agent!!
        assertEquals("Serge Ngono", agent.name)
        assertEquals("/agent?id=999&back=/listings/501?match%3D9009", agent.profileUrl)
        assertEquals("https://wa.me/237670000001", agent.whatsappUrl)
        assertNull(view.publicUrl)
        assertNull(view.stats)
        assertEquals("/mandates/204#matches-title", view.backUrl)
        verify(listingClient, never()).stats(any())
    }

    @Test
    fun `show - co-brokerage listing whose agent has no name has no card`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT, description = "Public"))
            .whenever(listingClient).get(501)
        doReturn(Match(id = 9009, mandateId = 204, listingId = 501, coBrokerage = true, status = MatchStatus.ACTIVE))
            .whenever(matchClient).get(9009)
        doReturn(Mandate(id = 204, agentId = AGENT.id, mandateType = MandateType.SEARCH, status = MandateStatus.APPROVED))
            .whenever(mandateClient).get(204)
        doReturn(
            ProfileFixtures.AGENT.copy(
                id = 999,
                party = ProfileFixtures.AGENT.party.copy(firstName = "", lastName = ""),
            ),
        ).whenever(agentClient).get(999)

        val view = model(mvc.perform(get("/listings/501?match=9009")).andReturn())["listing"] as ListingView

        assertTrue(view.readOnly)
        assertNull(view.agent)
    }

    @Test
    fun `show - another agent's published listing is read-only without a match`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT)).whenever(listingClient).get(501)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val result = mvc.perform(get("/listings/501")).andReturn()

        assertNull(model(result)["locked"])
        val view = model(result)["listing"] as ListingView
        assertTrue(view.readOnly)
        assertNotNull(view.agent)
        assertNull(view.publicUrl)
        assertNull(view.stats)
        assertTrue(view.rows.isEmpty())
        assertEquals("/", view.backUrl)
        assertEquals("← Retour à l'espace agent", view.backLabel)
        verify(listingClient, never()).stats(any())
        verify(mandateClient, never()).get(any())
    }

    @Test
    fun `show - another agent's rented and sold listings are read-only`() {
        for (status in listOf(ListingStatus.RENTED, ListingStatus.SOLD)) {
            doReturn(COMPLETE.copy(status = status, agentId = 999)).whenever(listingClient).get(501)
            doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

            val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

            assertTrue(view.readOnly)
            assertNotNull(view.published)
            assertNull(view.published?.privateLocation)
            assertNotNull(view.agent)
        }
    }

    @Test
    fun `show - a valid back returns there with a generic label`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999)).whenever(listingClient).get(501)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val view = model(
            mvc.perform(get("/listings/501").param("back", "/agent?id=30&page=1")).andReturn(),
        )["listing"] as ListingView

        assertEquals("/agent?id=30&page=1", view.backUrl)
        assertEquals("← Retour", view.backLabel)
    }

    @Test
    fun `show - an own listing keeps its mandate whatever the hints`() {
        val view = model(
            mvc.perform(get("/listings/501").param("back", "/agent?id=30").param("match", "9009")).andReturn(),
        )["listing"] as ListingView

        assertEquals("/mandates/203", view.backUrl)
        assertEquals("← Retour au mandat", view.backLabel)
        verify(matchClient, never()).get(any())
    }

    @Test
    fun `show - an off-origin back is ignored`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999)).whenever(listingClient).get(501)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        for (back in listOf("//evil.com", "https://evil.com", "\\evil", "")) {
            val view = model(mvc.perform(get("/listings/501").param("back", back)).andReturn())["listing"] as ListingView

            assertEquals("/", view.backUrl)
            assertEquals("← Retour à l'espace agent", view.backLabel)
        }
    }

    @Test
    fun `show - a stale match falls back to the read-only lens`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999)).whenever(listingClient).get(501)
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(matchClient).get(9009)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val view = model(
            mvc.perform(get("/listings/501").param("match", "9009").param("back", "/agent?id=30")).andReturn(),
        )["listing"] as ListingView

        assertTrue(view.readOnly)
        assertEquals("/agent?id=30", view.backUrl)
        verify(mandateClient, never()).get(any())
    }

    @Test
    fun `show - a valid match wins over back`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999)).whenever(listingClient).get(501)
        doReturn(Match(id = 9009, mandateId = 204, listingId = 501, coBrokerage = true, status = MatchStatus.ACTIVE))
            .whenever(matchClient).get(9009)
        doReturn(Mandate(id = 204, agentId = AGENT.id, mandateType = MandateType.SEARCH, status = MandateStatus.APPROVED))
            .whenever(mandateClient).get(204)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val view = model(
            mvc.perform(get("/listings/501").param("match", "9009").param("back", "/agent?id=30")).andReturn(),
        )["listing"] as ListingView

        assertEquals("/mandates/204#matches-title", view.backUrl)
        assertEquals("← Retour au suivi des correspondances", view.backLabel)
    }

    @Test
    fun `show - the agent card returns to the listing page`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999)).whenever(listingClient).get(501)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val view = model(
            mvc.perform(get("/listings/501").param("back", "/agent?id=30")).andReturn(),
        )["listing"] as ListingView

        // The card's profile link returns to this listing, whose own ?back= is encoded in it: the chain reads back
        // to the agent profile the listing was opened from.
        val profileBack = queryParam(view.agent!!.profileUrl, "back")!!
        val listingUrl = UriUtils.decode(profileBack, "UTF-8")
        assertEquals("/agent?id=30", UriUtils.decode(queryParam(listingUrl, "back")!!, "UTF-8"))
    }

    @Test
    fun `show - an unreadable agent leaves the card out`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999)).whenever(listingClient).get(501)
        doThrow(ResourceAccessException("down")).whenever(agentClient).get(999)

        val result = mvc.perform(get("/listings/501")).andReturn()

        val view = model(result)["listing"] as ListingView
        assertTrue(view.readOnly)
        assertNull(view.agent)
        assertNull(model(result)["locked"])
    }

    @Test
    fun `a published owner listing no longer reads nor shows the hosted visits`() {
        val published = LISTING.copy(status = ListingStatus.PUBLISHED)
        doReturn(published).whenever(listingClient).get(501)

        val result = mvc.perform(get("/listings/501")).andReturn()

        val view = model(result)["listing"] as ListingView
        assertEquals("listing", result.modelAndView?.viewName)
        assertNotNull(view.published)
        verify(agentClient, never()).get(any())
    }

    @Test
    fun `show - outcome on the locked view`() {
        doReturn(LISTING.copy(agentId = 999)).whenever(listingClient).get(501)

        val result = mvc.perform(get("/listings/501").flashAttr(ListingController.OUTCOME, ListingController.CHANGED))
            .andReturn()

        assertEquals(true, model(result)["locked"])
        assertEquals("warning", model(result)["outcomeStyle"])
    }

    @Test
    fun `show - malformed id is locked`() {
        val result = mvc.perform(get("/listings/abc")).andReturn()

        assertEquals(true, model(result)["locked"])
        verify(listingClient, never()).get(any())
    }

    @Test
    fun `show - signed out`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals("redirect:/login", mvc.perform(get("/listings/501")).andReturn().modelAndView?.viewName)
    }

    @Test
    fun `show - outcome`() {
        val result = mvc.perform(get("/listings/501").flashAttr(ListingController.OUTCOME, ListingController.SENT))
            .andReturn()

        assertEquals("Annonce envoyée. Nous vous préviendrons dès sa publication.", model(result)["outcomeText"])
        assertEquals("success", model(result)["outcomeStyle"])
    }

    @Test
    fun `show - section saved`() {
        val result = mvc.perform(get("/listings/501").flashAttr(ListingController.OUTCOME, "saved-amenities")).andReturn()

        assertEquals("Équipements enregistrés.", model(result)["outcomeText"])
        assertEquals("success", model(result)["outcomeStyle"])
    }

    @Test
    fun `show - unknown outcome`() {
        val result = mvc.perform(get("/listings/501").flashAttr(ListingController.OUTCOME, "saved-garden")).andReturn()

        assertNull(model(result)["outcomeText"])
    }

    @Test
    fun send() {
        doReturn(COMPLETE).whenever(listingClient).get(501)

        val result = mvc.perform(post("/listings/501/verify")).andReturn()

        verify(listingClient).verify(501)
        assertEquals("redirect:/listings/501", result.modelAndView?.viewName)
        assertEquals(ListingController.SENT, flash(result))
    }

    @Test
    fun `send - incomplete`() {
        val result = mvc.perform(post("/listings/501/verify")).andReturn()

        verify(listingClient, never()).verify(any())
        assertEquals("redirect:/listings/501", result.modelAndView?.viewName)
        assertEquals(ListingController.INCOMPLETE, flash(result))
    }

    @Test
    fun `send - already sent`() {
        doReturn(COMPLETE.copy(status = ListingStatus.UNDER_VERIFICATION)).whenever(listingClient).get(501)

        val result = mvc.perform(post("/listings/501/verify")).andReturn()

        verify(listingClient, never()).verify(any())
        assertEquals(ListingController.CHANGED, flash(result))
    }

    @Test
    fun `send - another agent's listing`() {
        doReturn(COMPLETE.copy(agentId = 999)).whenever(listingClient).get(501)

        val result = mvc.perform(post("/listings/501/verify")).andReturn()

        verify(listingClient, never()).verify(any())
        assertEquals(ListingController.CHANGED, flash(result))
    }

    @Test
    fun `send - conflict`() {
        doReturn(COMPLETE).whenever(listingClient).get(501)
        doThrow(conflict(ErrorCode.LISTING_NOT_DRAFT)).whenever(listingClient).verify(501)

        assertEquals(ListingController.CHANGED, flash(mvc.perform(post("/listings/501/verify")).andReturn()))
    }

    @Test
    fun `send - incomplete for the server`() {
        doReturn(COMPLETE).whenever(listingClient).get(501)
        doThrow(conflict(ErrorCode.LISTING_INCOMPLETE)).whenever(listingClient).verify(501)

        assertEquals(ListingController.INCOMPLETE, flash(mvc.perform(post("/listings/501/verify")).andReturn()))
    }

    @Test
    fun `send - malformed id`() {
        val result = mvc.perform(post("/listings/abc/verify")).andReturn()

        verify(listingClient, never()).get(any())
        assertEquals("redirect:/", result.modelAndView?.viewName)
    }

    @Test
    fun `send - failure`() {
        doReturn(COMPLETE).whenever(listingClient).get(501)
        doThrow(ResourceAccessException("down")).whenever(listingClient).verify(501)

        assertEquals(ListingController.FAILED, flash(mvc.perform(post("/listings/501/verify")).andReturn()))
    }

    @Test
    fun create() {
        doReturn(501L).whenever(listingClient).create(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        verify(listingClient).create(203)
        assertEquals("redirect:/listings/501", result.modelAndView?.viewName)
    }

    @Test
    fun `create - already created`() {
        doThrow(conflict(ErrorCode.LISTING_ALREADY_EXISTS)).whenever(listingClient).create(203)
        doReturn(501L).whenever(listingClient).findIdByMandate(203, AGENT.id)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        assertEquals("redirect:/listings/501", result.modelAndView?.viewName)
    }

    @Test
    fun `create - already created, not found`() {
        doThrow(conflict(ErrorCode.LISTING_ALREADY_EXISTS)).whenever(listingClient).create(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        assertEquals("redirect:/mandates/203", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `create - not approved`() {
        doReturn(mandate.copy(status = MandateStatus.PENDING_APPROVAL)).whenever(mandateClient).get(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        verify(listingClient, never()).create(any())
        assertEquals("redirect:/mandates/203", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `create - a search mandate`() {
        doReturn(mandate.copy(mandateType = MandateType.SEARCH)).whenever(mandateClient).get(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        verify(listingClient, never()).create(any())
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `create - another agent's mandate`() {
        doReturn(mandate.copy(agentId = 999)).whenever(mandateClient).get(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        verify(listingClient, never()).create(any())
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `create - mandate not the agent's for the server`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(mandateClient).get(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        verify(listingClient, never()).create(any())
        assertEquals("redirect:/mandates/203", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `create - no listing id returned`() {
        doReturn(-1L).whenever(listingClient).create(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        assertEquals("redirect:/mandates/203", result.modelAndView?.viewName)
        assertEquals(MandateController.FAILED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `create - malformed id`() {
        val result = mvc.perform(post("/mandates/abc/listing")).andReturn()

        verify(mandateClient, never()).get(any())
        assertEquals("redirect:/", result.modelAndView?.viewName)
    }

    @Test
    fun `create - failure`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).create(203)

        val result = mvc.perform(post("/mandates/203/listing")).andReturn()

        assertEquals("redirect:/mandates/203", result.modelAndView?.viewName)
        assertEquals(MandateController.FAILED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `another agent's listing reads the co-brokerage offer`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT))
            .whenever(listingClient).get(501)
        doReturn(mapOf(501L to CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))))
            .whenever(listingClient).coBrokerage(listOf(501L))

        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertEquals(
            CoBrokerageCallout("Co-courtage :", "50 % - 150K\u00A0FCFA"),
            view.coBrokerage,
        )
    }

    @Test
    fun `the owner's listing makes no co-brokerage read`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)).whenever(listingClient).get(501)

        val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

        assertNull(view.coBrokerage)
        verify(listingClient, never()).coBrokerage(any())
    }

    @Test
    fun `a failed co-brokerage read leaves the line out`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT))
            .whenever(listingClient).get(501)
        doThrow(ResourceAccessException("down")).whenever(listingClient).coBrokerage(listOf(501L))

        val result = mvc.perform(get("/listings/501")).andReturn()

        assertNull(model(result)["locked"])
        assertNull((model(result)["listing"] as ListingView).coBrokerage)
    }
}
