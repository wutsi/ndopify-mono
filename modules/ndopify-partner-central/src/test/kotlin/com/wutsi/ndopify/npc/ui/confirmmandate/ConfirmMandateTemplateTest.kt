package com.wutsi.ndopify.npc.ui.confirmmandate

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures.TENANT
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpServerErrorException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfirmMandateTemplateTest {
    private val client = mock<NdMandateClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc
    private lateinit var session: MockHttpSession

    @BeforeEach
    fun setUp() {
        doReturn(TENANT).whenever(tenantContext).getTenant()
        val engine = SpringTemplateEngine().apply {
            setTemplateResolver(
                ClassLoaderTemplateResolver().apply {
                    prefix = "templates/"
                    suffix = ".html"
                    characterEncoding = "UTF-8"
                },
            )
        }
        mvc = MockMvcBuilders.standaloneSetup(ConfirmMandateController(client, tenantContext))
            .setViewResolvers(
                ThymeleafViewResolver().apply {
                    templateEngine = engine
                    characterEncoding = "UTF-8"
                },
            )
            .build()
        session = MockHttpSession()
    }

    private fun ready() = MandateConfirmation(
        mandateId = 42,
        state = MandateConfirmationState.READY,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        cityName = "Douala",
        neighborhoodName = "Bonapriso",
        price = Money(250_000, "XAF", PeriodicityType.MONTHLY),
        maskedEmail = "ra•••@gmail.com",
        ttlHours = 72,
    )

    @Test
    fun `the ready state recaps the request and offers a real form`() {
        doReturn(ready()).whenever(client).confirmation("t")

        val page = render(get("/confirm-mandate?token=t"))

        assertEquals("Votre demande est enregistrée", page.selectFirst("#ready-title")?.text())
        assertTrue(page.text().contains("Recherche d'un logement à louer · Bonapriso, Douala"))
        assertTrue(page.text().contains("Budget"))
        assertTrue(page.text().contains("Jusqu'à"))
        assertTrue(page.text().contains("250K"))
        assertEquals("ra•••@gmail.com", page.select(".review__value")[2].text())
        val form = assertNotNull(page.selectFirst("form"))
        assertEquals("post", form.attr("method"))
        assertEquals("/confirm-mandate", form.attr("action"))
        assertEquals("t", form.selectFirst("input[name=token]")?.attr("value"))
        assertTrue(page.text().contains("72"))
    }

    @Test
    fun `the page carries a no-referrer policy for its token-bearing URL`() {
        doReturn(ready()).whenever(client).confirmation("t")

        val page = render(get("/confirm-mandate?token=t"))

        assertEquals("no-referrer", page.selectFirst("meta[name=referrer]")?.attr("content"))
    }

    @Test
    fun `the success state confirms the request and has no form`() {
        val page = render(get("/confirm-mandate?done=1"))

        assertEquals("Adresse e-mail confirmée", page.selectFirst("#success-title")?.text())
        assertTrue(page.text().contains("Votre demande a été envoyée aux agents de votre secteur"))
        assertNull(page.selectFirst("form"))
    }

    @Test
    fun `the expired state says the link expired`() {
        doReturn(ready().copy(state = MandateConfirmationState.EXPIRED)).whenever(client).confirmation("t")

        val page = render(get("/confirm-mandate?token=t"))

        assertEquals("Ce lien a expiré", page.selectFirst("#expired-title")?.text())
        assertTrue(page.text().contains("Votre demande n'a pas été envoyée aux agents"))
        assertNotNull(page.selectFirst("a[href='/find-property']"))
    }

    @Test
    fun `the already-confirmed state uses the success layout`() {
        doReturn(ready().copy(state = MandateConfirmationState.ALREADY_CONFIRMED)).whenever(client).confirmation("t")

        val page = render(get("/confirm-mandate?token=t"))

        assertEquals("Adresse e-mail déjà confirmée", page.selectFirst("#already-confirmed-title")?.text())
        assertNotNull(page.selectFirst(".confirmation"))
        assertNotNull(page.selectFirst(".confirmation__mark"))
        assertTrue(page.text().contains("Votre demande a bien été transmise aux agents de votre secteur."))
        assertTrue(page.text().contains("Retour à l'accueil"))
    }

    @Test
    fun `an invalid link says it is not valid`() {
        val page = render(get("/confirm-mandate"))

        assertEquals("Ce lien n'est pas valide", page.selectFirst("#invalid-title")?.text())
        assertTrue(page.text().contains("Votre demande n'a pas été envoyée aux agents"))
        assertNotNull(page.selectFirst("a[href='/find-property']"))
    }

    @Test
    fun `an unavailable confirmation offers a retry`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).confirmation("t")

        val page = render(get("/confirm-mandate?token=t"))

        assertEquals("Confirmation indisponible", page.selectFirst("#unavailable-title")?.text())
        assertNotNull(page.selectFirst("a[href*='confirm-mandate']"))
    }

    @Test
    fun `AC3 - the confirmation page exposes the heading hooks for the page-scoped treatment`() {
        doReturn(ready()).whenever(client).confirmation("t")
        doReturn(ready().copy(state = MandateConfirmationState.ALREADY_CONFIRMED)).whenever(client).confirmation("used")
        doReturn(ready().copy(state = MandateConfirmationState.EXPIRED)).whenever(client).confirmation("expired")
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).confirmation("down")

        val readyPage = render(get("/confirm-mandate?token=t"))
        assertEquals("confirm-mandate", readyPage.body().attr("data-page"))
        assertEquals("Confirmation de votre demande", readyPage.selectFirst(".column .page-intro > h1")?.text())
        assertEquals(listOf("ready-title"), readyPage.select("[data-confirm-state] > h2").map { it.id() })

        val successPage = render(get("/confirm-mandate?done=1"))
        assertEquals(listOf("success-title"), successPage.select("[data-confirm-state] > h2").map { it.id() })

        val usedPage = render(get("/confirm-mandate?token=used"))
        assertEquals(listOf("already-confirmed-title"), usedPage.select("[data-confirm-state] > h2").map { it.id() })

        val expiredPage = render(get("/confirm-mandate?token=expired"))
        assertEquals(0, expiredPage.select("[data-confirm-state] > h2").size)
        assertNotNull(expiredPage.selectFirst("h2.alert__title#expired-title"))

        val invalidPage = render(get("/confirm-mandate"))
        assertEquals(0, invalidPage.select("[data-confirm-state] > h2").size)
        assertNotNull(invalidPage.selectFirst("h2.alert__title#invalid-title"))

        val unavailablePage = render(get("/confirm-mandate?token=down"))
        assertEquals(0, unavailablePage.select("[data-confirm-state] > h2").size)
        assertNotNull(unavailablePage.selectFirst("h2.alert__title#unavailable-title"))
    }

    private fun render(request: MockHttpServletRequestBuilder): Document {
        val response = mvc.perform(request.session(session)).andReturn().response
        assertEquals(200, response.status)
        return Jsoup.parse(response.getContentAsString(Charsets.UTF_8))
    }
}
