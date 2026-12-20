package com.wutsi.ndopify.web.ui.confirmmandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.client.ndopify.NdMandateClient
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.service.TenantFixtures.TENANT
import com.wutsi.ndopify.web.ui.layout.TenantAdvice
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.BeforeEach
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpServerErrorException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Renders `templates/confirm-mandate.html` with a real Thymeleaf engine through the real controller. */
class ConfirmMandateTemplateTest {
    private val client = mock<NdMandateClient>()
    private val tenantContext = mock<TenantContext>()

    private val tenant = TENANT.copy(
        name = "Ndopify Cameroun",
        logoUrl = "https://cdn.ndopify.cm/logo.png",
        iconUrl = "https://cdn.ndopify.cm/icon.png",
        partnerCentralUrl = "https://partner.ndopify.cm",
        publicPortalUrl = "https://www.ndopify.cm",
    )

    private val mvc: MockMvc = MockMvcBuilders
        .standaloneSetup(ConfirmMandateController(client))
        .setControllerAdvice(TenantAdvice(tenantContext))
        .setViewResolvers(
            ThymeleafViewResolver().apply {
                templateEngine = SpringTemplateEngine().apply {
                    setTemplateResolver(
                        ClassLoaderTemplateResolver().apply {
                            prefix = "templates/"
                            suffix = ".html"
                            characterEncoding = "UTF-8"
                        },
                    )
                }
                characterEncoding = "UTF-8"
            },
        )
        .build()

    @BeforeEach
    fun setUp() {
        doReturn(tenant).whenever(tenantContext).getTenant()
    }

    @Test
    fun `AC2 - the ready state recaps the request and offers a real form`() {
        val doc = readyDoc()

        assertEquals("Votre demande est enregistrée", doc.selectFirst("#ready-title")?.text())
        val text = doc.text()
        assertTrue(text.contains("Recherche d'un logement à louer · Bonapriso, Douala"))
        assertTrue(text.contains("Budget"))
        assertTrue(text.contains("Jusqu'à"))
        assertTrue(text.contains("250K"))
        assertTrue(text.contains("ra•••@gmail.com"))
        assertTrue(text.contains("72"))
        val form = assertNotNull(doc.selectFirst("form[method=post][action=/confirm-mandate]"))
        assertEquals("t", form.selectFirst("input[name=token][value=t]")?.attr("value"))
        assertNotNull(doc.selectFirst("section[data-confirm-state=ready].confirm-panel"))
        assertNotNull(doc.selectFirst(".review.review--reference"))
        assertNotNull(doc.selectFirst(".notice.notice--info"))
        assertNotNull(doc.selectFirst(".notice use[href='#i-clock']"))
    }

    @Test
    fun `AC2 - the page carries no-referrer and noindex metadata`() {
        val doc = readyDoc()

        assertEquals("no-referrer", doc.selectFirst("meta[name=referrer]")?.attr("content"))
        assertEquals("noindex, nofollow", doc.selectFirst("meta[name=robots]")?.attr("content"))
        assertEquals("Confirmation de votre demande — Ndopify", doc.title())
        assertEquals(
            "Votre adresse e-mail est confirmée : votre demande part aux agents Ndopify.",
            doc.selectFirst("meta[name=description]")?.attr("content"),
        )
    }

    @Test
    fun `AC3 - the success state has no form and links home`() {
        val doc = successDoc()

        assertEquals("Adresse e-mail confirmée", doc.selectFirst("#success-title")?.text())
        assertNotNull(doc.selectFirst(".confirmation"))
        assertNotNull(doc.selectFirst(".confirmation__mark"))
        assertTrue(
            doc.text().contains(
                "Votre demande a été envoyée aux agents de votre secteur. Un agent vous contacte sous 24 heures sur WhatsApp, au numéro indiqué.",
            ),
        )
        assertEquals("Retour à l'accueil", doc.selectFirst("main .cta-row a[href='/']")?.text())
        assertTrue(doc.select("form").isEmpty())
    }

    @Test
    fun `AC4 - the expired state says the link expired`() {
        val doc = lookupDoc(ready(MandateConfirmationState.EXPIRED))

        assertEquals("Ce lien a expiré", doc.selectFirst("#expired-title")?.text())
        val text = doc.text()
        assertTrue(text.contains("Votre demande n'a pas été envoyée aux agents."))
        assertTrue(text.contains("Refaites votre demande pour recevoir un nouveau lien."))
        assertNotNull(doc.selectFirst(".alert.alert--warning"))
        assertEquals("Retour à l'accueil", doc.selectFirst("main a[href='/']")?.text())
        val redo = doc.selectFirst("main a[href='https://partner.ndopify.cm/find-property']")
        assertEquals("Refaire ma demande", redo?.text())
    }

    @Test
    fun `AC4 - the already-confirmed state uses the success layout`() {
        val doc = lookupDoc(ready(MandateConfirmationState.ALREADY_CONFIRMED))

        assertEquals("Adresse e-mail déjà confirmée", doc.selectFirst("#already-confirmed-title")?.text())
        assertTrue(doc.text().contains("Votre demande a bien été transmise aux agents de votre secteur."))
        assertNotNull(doc.selectFirst(".confirmation"))
        assertNotNull(doc.selectFirst(".confirmation__mark"))
        assertEquals("Retour à l'accueil", doc.selectFirst("main .cta-row a[href='/']")?.text())
    }

    @Test
    fun `AC4 - an invalid link says it is not valid`() {
        val doc = invalidDoc()

        assertEquals("Ce lien n'est pas valide", doc.selectFirst("#invalid-title")?.text())
        assertTrue(doc.text().contains("Votre demande n'a pas été envoyée aux agents."))
        assertNotNull(doc.selectFirst(".alert.alert--warning"))
        assertNotNull(doc.selectFirst("main a[href='https://partner.ndopify.cm/find-property']"))
        verify(client, never()).confirmation(any())
        verify(client, never()).confirm(any())
    }

    @Test
    fun `AC4 - an unavailable confirmation offers a retry with the token`() {
        val doc = unavailableDoc()

        assertEquals("Confirmation indisponible", doc.selectFirst("#unavailable-title")?.text())
        assertTrue(doc.text().contains("La confirmation n'a pas abouti. Réessayez dans quelques minutes."))
        assertNotNull(doc.selectFirst(".alert.alert--error[role=alert]"))
        val retry = doc.selectFirst("main a[href='/confirm-mandate?token=t']")
        assertEquals("Réessayer", retry?.text())
    }

    @Test
    fun `AC5 - a listing expired state links offer-property`() {
        val doc = lookupDoc(ready(MandateConfirmationState.EXPIRED).copy(mandateType = MandateType.LISTING))

        val redo = doc.selectFirst("main a[href='https://partner.ndopify.cm/offer-property']")
        assertEquals("Refaire ma demande", redo?.text())
    }

    @Test
    fun `AC5 - a tenant without partnerCentralUrl omits the redo action`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantContext).getTenant()
        val doc = invalidDoc()

        assertFalse(doc.text().contains("Refaire ma demande"))
        assertTrue(doc.select("a[href*='find-property'], a[href*='offer-property']").isEmpty())
        assertEquals("Retour à l'accueil", doc.selectFirst("main a[href='/']")?.text())
    }

    @Test
    fun `AC6 - the page carries the approved prototype hooks and no site nav`() {
        val docs = allStates()
        val titles = mapOf(
            "ready" to "ready-title",
            "success" to "success-title",
            "expired" to "expired-title",
            "already-confirmed" to "already-confirmed-title",
            "invalid" to "invalid-title",
            "unavailable" to "unavailable-title",
        )

        docs.forEach { (state, doc) ->
            assertEquals("confirm-mandate", doc.selectFirst("body")?.attr("data-page"), state)
            assertEquals("Confirmation de votre demande", doc.selectFirst(".confirm h1")?.text(), state)
            val sections = doc.select("section.confirm-state[data-confirm-state]")
            assertEquals(1, sections.size, state)
            assertEquals(state, sections.first()!!.attr("data-confirm-state"), state)
            assertNotNull(doc.selectFirst("#${titles.getValue(state)}"), state)
            assertNotNull(doc.selectFirst(".site-header__logo[href='/']"), state)
            assertTrue(doc.select(".site-nav").isEmpty(), state)
            assertTrue(doc.select("footer").isEmpty(), state)
            assertTrue(doc.select("script:not([src])").isEmpty(), state)
        }

        assertNotNull(docs.getValue("ready").selectFirst(".confirm-panel"))
        assertNotNull(docs.getValue("ready").selectFirst(".review.review--reference"))
        listOf("success", "already-confirmed").forEach { state ->
            assertNotNull(docs.getValue(state).selectFirst(".confirmation__mark"), state)
        }
        listOf("expired", "invalid", "unavailable").forEach { state ->
            val actions = docs.getValue(state).select(".confirm-actions a")
            assertEquals(listOf("btn btn-outline", "btn btn-primary"), actions.map { it.attr("class") }, state)
            val forward = if (state == "unavailable") "Réessayer" else "Refaire ma demande"
            assertEquals(listOf("Retour à l'accueil", forward), actions.map { it.text() }, state)
        }
        val readyAction = docs.getValue("ready").selectFirst(".confirm-actions button")
        assertEquals("Confirmer mon adresse e-mail", readyAction?.text())
        assertEquals("btn btn-primary", readyAction?.attr("class"))
    }

    private fun ready(state: MandateConfirmationState = MandateConfirmationState.READY) = MandateConfirmation(
        mandateId = 42,
        state = state,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        cityName = "Douala",
        neighborhoodName = "Bonapriso",
        price = Money(250_000, "XAF", PeriodicityType.MONTHLY),
        maskedEmail = "ra•••@gmail.com",
        ttlHours = 72,
    )

    private fun render(request: MockHttpServletRequestBuilder): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    private fun readyDoc(): Document {
        doReturn(ready()).whenever(client).confirmation("t")
        return render(get("/confirm-mandate?token=t"))
    }

    private fun lookupDoc(confirmation: MandateConfirmation): Document {
        doReturn(confirmation).whenever(client).confirmation("t")
        return render(get("/confirm-mandate?token=t"))
    }

    private fun successDoc(): Document = render(get("/confirm-mandate?done=1"))

    private fun invalidDoc(): Document = render(get("/confirm-mandate"))

    private fun unavailableDoc(): Document {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).confirmation("t")
        return render(get("/confirm-mandate?token=t"))
    }

    private fun allStates(): Map<String, Document> = mapOf(
        "ready" to readyDoc(),
        "success" to successDoc(),
        "already-confirmed" to lookupDoc(ready(MandateConfirmationState.ALREADY_CONFIRMED)),
        "expired" to lookupDoc(ready(MandateConfirmationState.EXPIRED)),
        "invalid" to invalidDoc(),
        "unavailable" to unavailableDoc(),
    )
}
