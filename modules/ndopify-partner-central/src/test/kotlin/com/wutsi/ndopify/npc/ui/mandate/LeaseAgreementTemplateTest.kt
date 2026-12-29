package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractParty
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseParty
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.npc.client.ndopify.NdLeaseAgreementClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.CONTRACT
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.DRAFT
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.EMPTY
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.LeaseAgreementViewsTest.Companion.SOURCE
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/mandate/lease-agreement-form.html` and `lease-agreement.html` through their controller. */
class LeaseAgreementTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val leaseClient = mock<NdLeaseAgreementClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(MANDATE).whenever(mandateClient).get(3014)
        doReturn(DRAFT).whenever(leaseClient).get("ctr-lease-3014")

        val engine = SpringTemplateEngine().apply {
            setTemplateResolver(
                ClassLoaderTemplateResolver().apply {
                    prefix = "templates/"
                    suffix = ".html"
                    characterEncoding = "UTF-8"
                },
            )
        }
        val viewResolver = ThymeleafViewResolver().apply {
            templateEngine = engine
            characterEncoding = "UTF-8"
        }
        mvc = MockMvcBuilders
            .standaloneSetup(
                LeaseAgreementController(
                    currentAgent,
                    mandateClient,
                    leaseClient,
                    locationClient,
                    tenantContext,
                ),
            )
            .setControllerAdvice(SignedInAdvice())
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun render(request: AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    private fun text(element: Element?): String? = element?.text()?.replace('\u00a0', ' ')?.replace('\u202f', ' ')

    private val checkIcon = "m6.5 10.5 2.5 2.5 4.5-5"
    private val warningIcon = "M10 2.5 18.5 17h-17z"
    private val errorIcon = "m7 7 6 6M13 7l-6 6"

    private fun assertAlertIcon(alert: Element, expectedPath: String) {
        val icons = alert.select("svg")
        assertEquals(1, icons.size, alert.outerHtml())
        assertTrue(icons.single().select("path").any { it.attr("d") == expectedPath }, alert.outerHtml())
    }

    private fun createForm(vararg extra: Pair<String, String>) =
        post("/mandates/3014/lease-agreement").apply {
            mapOf(
                "leaseStartDate" to "2027-01-01",
                "ownerIdType" to "NATIONAL_ID",
                "ownerIdNumber" to "FICTIF-000001",
                "renterIdType" to "PASSPORT",
                "renterIdNumber" to "FICTIF-000002",
                "permittedUse" to "Habitation principale",
                "restrictions" to "Aucun commerce.",
                "taxesBearer" to "OWNER",
                "upkeepBearer" to "RENTER",
                "structureBearer" to "OWNER",
                "alterationsBearer" to "RENTER",
                "utilitiesBearer" to "RENTER",
                "specialConditions" to "Climatiseur.",
                "autoRenewal" to "true",
            ).plus(extra.toList()).forEach { (name, value) -> param(name, value) }
        }

    private fun editForm(vararg extra: Pair<String, String>) =
        post("/mandates/3014/lease-agreement/ctr-lease-3014").apply {
            mapOf(
                "leaseStartDate" to "2027-01-01",
                "ownerIdType" to "NATIONAL_ID",
                "ownerIdNumber" to "FICTIF-000001",
                "renterIdType" to "PASSPORT",
                "renterIdNumber" to "FICTIF-000002",
                "taxesBearer" to "OWNER",
                "version" to "2",
            ).plus(extra.toList()).forEach { (name, value) -> param(name, value) }
        }

    // Form page

    @Test
    fun `AC2 - the create form carries its title, back link, facts and offer terms`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)

        val page = render(get("/mandates/3014/lease-agreement/new"))

        assertEquals("Créer le contrat de bail — Ndopify Partner Central", page.title())
        assertEquals("lease-agreement-form", page.body().attr("data-page"))
        assertNotNull(page.selectFirst("script[src=/assets/dist/app.min.js]"))
        assertEquals("Créer le contrat de bail", page.selectFirst("h1")?.text())
        val back = page.selectFirst(".back-link a")!!
        assertEquals("← Mandat", back.text())
        assertEquals("/mandates/3014", back.attr("href"))

        val facts = page.selectFirst("section[aria-labelledby=lease-facts-title]")!!
        assertEquals("Le bien et les parties", facts.selectFirst("h2")?.text())
        assertEquals(
            listOf("Bien", "Localisation", "Équipements", "Propriétaire", "Locataire", "Agent"),
            facts.select(".review__term").map { it.text() },
        )
        val values = facts.select(".review__value").map { text(it) }
        assertEquals("Appartement · 3 chambres · 120 m² · Non meublé", values[0])
        assertEquals("Bonapriso, Akwa, Douala", values[1])
        assertTrue(values[2]!!.startsWith("Compteur d'eau, Compteur d'eau individuel, Forage"), values[2])
        assertEquals("Emmanuel Tchoua", values[3])
        assertEquals("Ariane Tchouta", values[4])
        assertTrue(values[5]!!.contains("Serge Ngono"), values[5])
        assertTrue(values[5]!!.contains("Tél : +237 6 99 88 77 66"), values[5])
        assertTrue(values[5]!!.contains("E-mail : serge@demo.invalid"), values[5])

        val offer = page.selectFirst("section[aria-labelledby=offer-terms-title]")!!
        assertEquals("Conditions de l'offre acceptée", offer.selectFirst("h2")?.text())
        assertEquals(
            listOf("Loyer mensuel", "Avance sur loyer", "Caution", "Durée du bail", "Offre acceptée"),
            offer.select(".review__term").map { it.text() },
        )
        assertEquals(
            listOf(
                FORMATTER.money(295_000, "XAF").replace('\u00a0', ' ') + " / mois",
                "2 mois",
                "3 mois",
                "12 mois",
                "Offre n° OFF-2026-008010",
            ),
            offer.select(".review__value").map { text(it) },
        )
    }

    @Test
    fun `AC2 - the create form carries every field, option, default and only Annuler and Enregistrer`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)

        val page = render(get("/mandates/3014/lease-agreement/new"))
        val form = page.selectFirst("form[data-lease-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/mandates/3014/lease-agreement", form.attr("action"))
        assertTrue(form.hasAttr("novalidate"))
        assertNull(form.selectFirst("input[name=version]"))
        assertNull(page.selectFirst("[data-contract-preview]"))
        assertFalse(page.text().contains("Ce que le client signera"))

        assertEquals("Date de début du bail", page.selectFirst("label[for=leaseStartDate]")?.text())
        assertEquals("", page.selectFirst("input#leaseStartDate")?.attr("value"))
        assertEquals(
            listOf("Propriétaire", "Locataire", "Entretien et modifications"),
            form.select("fieldset.lease-fieldset legend").map { it.text() },
        )
        for (selectName in listOf("ownerIdType", "renterIdType")) {
            assertEquals("Justificatif d'identité", page.selectFirst("label[for=$selectName]")?.text())
            val select = page.selectFirst("select#$selectName")!!
            assertEquals(listOf("", "NATIONAL_ID", "PASSPORT"), select.select("option").map { it.attr("value") })
            assertEquals(
                listOf("Choisissez…", "Carte nationale d'identité", "Passeport"),
                select.select("option").map { it.text() },
            )
            assertNull(select.selectFirst("option[selected]"), selectName)
        }
        for (inputName in listOf("ownerIdNumber", "renterIdNumber")) {
            assertEquals("Numéro du justificatif", page.selectFirst("label[for=$inputName]")?.text())
            assertEquals("", page.selectFirst("input#$inputName")?.attr("value"))
        }
        assertEquals("Usage autorisé (facultatif)", page.selectFirst("label[for=permittedUse]")?.text())
        assertEquals("", page.selectFirst("textarea#permittedUse")?.text())
        assertEquals("Restrictions (facultatif)", page.selectFirst("label[for=restrictions]")?.text())
        assertEquals("", page.selectFirst("textarea#restrictions")?.text())

        val bearerDefaults = linkedMapOf(
            "taxesBearer" to listOf("RENTER", "Locataire", "Taxes et droits d'enregistrement"),
            "upkeepBearer" to listOf("RENTER", "Locataire", "Entretien courant et petites réparations"),
            "structureBearer" to listOf("OWNER", "Propriétaire", "Gros travaux de structure"),
            "alterationsBearer" to listOf("RENTER", "Locataire", "Transformations"),
            "utilitiesBearer" to listOf("RENTER", "Locataire", "Énergies et charges"),
        )
        for ((name, expected) in bearerDefaults) {
            assertEquals(expected[2], page.selectFirst("label[for=$name]")?.text(), name)
            val select = page.selectFirst("select#$name")!!
            assertEquals(listOf("RENTER", "OWNER"), select.select("option").map { it.attr("value") }, name)
            assertEquals(listOf("Locataire", "Propriétaire"), select.select("option").map { it.text() }, name)
            val selected = select.selectFirst("option[selected]")!!
            assertEquals(expected[0], selected.attr("value"), name)
            assertEquals(expected[1], selected.text(), name)
        }

        assertEquals("Conditions particulières (facultatif)", page.selectFirst("label[for=specialConditions]")?.text())
        assertEquals("", page.selectFirst("textarea#specialConditions")?.text())
        val autoRenewal = page.selectFirst("input#autoRenewal")!!
        assertEquals("checkbox", autoRenewal.attr("type"))
        assertEquals("true", autoRenewal.attr("value"))
        assertFalse(autoRenewal.hasAttr("checked"))
        assertEquals("Renouvellement automatique", form.selectFirst("label.choice")?.text())
        assertEquals(
            "Renouvelé pour la même durée à chaque échéance, arrêtable avant l'échéance par vous ou les parties.",
            text(page.selectFirst("#autoRenewal-hint")),
        )

        val actions = page.selectFirst(".lease-actions")!!
        assertEquals(listOf("Annuler", "Enregistrer"), actions.children().map { it.text() })
        assertEquals("/mandates/3014", actions.selectFirst("a")?.attr("href"))
        assertEquals("button", actions.selectFirst("button")?.tagName())
        assertEquals("submit", actions.selectFirst("button")?.attr("type"))
        assertEquals(1, form.select("button").size)
        assertEquals(listOf("/mandates/3014"), form.select("a").map { it.attr("href") })

        assertFalse(page.text().contains("CNI"))
        assertFalse(page.text().contains("Contrat de bail n°"))
        ScriptFixtures.write("lease-agreement-form-create", page)
    }

    @Test
    fun `AC4 - the edit form is prefilled, posts the hidden version and keeps its back link to the agreement`() {
        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit"))

        assertEquals("Modifier le contrat de bail — Ndopify Partner Central", page.title())
        assertEquals("Modifier le contrat de bail", page.selectFirst("h1")?.text())
        val back = page.selectFirst(".back-link a")!!
        assertEquals("← Contrat de bail", back.text())
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", back.attr("href"))
        val form = page.selectFirst("form[data-lease-form]")!!
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", form.attr("action"))
        assertEquals("2", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", form.selectFirst("[data-lease-form-cancel]")?.attr("href"))
        assertEquals("2027-01-01", form.selectFirst("input#leaseStartDate")?.attr("value"))
        assertEquals("NATIONAL_ID", form.selectFirst("select#ownerIdType option[selected]")?.attr("value"))
        assertEquals("FICTIF-000001", form.selectFirst("input#ownerIdNumber")?.attr("value"))
        assertEquals("PASSPORT", form.selectFirst("select#renterIdType option[selected]")?.attr("value"))
        assertEquals("FICTIF-000002", form.selectFirst("input#renterIdNumber")?.attr("value"))
        assertEquals("Habitation principale", form.selectFirst("textarea#permittedUse")?.text())
        assertEquals("Aucun commerce ni activité professionnelle dans le bien.", form.selectFirst("textarea#restrictions")?.text())
        assertEquals("RENTER", form.selectFirst("select#taxesBearer option[selected]")?.attr("value"))
        assertEquals("RENTER", form.selectFirst("select#upkeepBearer option[selected]")?.attr("value"))
        assertEquals("OWNER", form.selectFirst("select#structureBearer option[selected]")?.attr("value"))
        assertEquals("RENTER", form.selectFirst("select#alterationsBearer option[selected]")?.attr("value"))
        assertEquals("RENTER", form.selectFirst("select#utilitiesBearer option[selected]")?.attr("value"))
        assertEquals(
            "Le locataire pourra installer un climatiseur dans le séjour.",
            form.selectFirst("textarea#specialConditions")?.text(),
        )
        assertFalse(form.selectFirst("input#autoRenewal")!!.hasAttr("checked"))

        ScriptFixtures.write("lease-agreement-form-edit", page)
    }

    @Test
    fun `AC5 - a field error keeps the answers under the field with aria-invalid`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)

        val page = render(
            createForm(
                "leaseStartDate" to "2027-02-30",
                "ownerIdNumber" to "FICTIF 000001 !",
                "permittedUse" to "a".repeat(2001),
            ),
        )
        val form = page.selectFirst("form[data-lease-form]")!!
        assertEquals("2027-02-30", form.selectFirst("input#leaseStartDate")?.attr("value"))
        assertEquals("true", form.selectFirst("input#leaseStartDate")?.attr("aria-invalid"))
        val dateError = form.selectFirst("#leaseStartDate-error")!!
        assertFalse(dateError.hasAttr("hidden"))
        assertEquals("Indiquez une date valide.", dateError.text())

        assertEquals("FICTIF 000001 !", form.selectFirst("input#ownerIdNumber")?.attr("value"))
        assertEquals("true", form.selectFirst("input#ownerIdNumber")?.attr("aria-invalid"))
        val numberError = form.selectFirst("#ownerIdNumber-error")!!
        assertFalse(numberError.hasAttr("hidden"))
        assertEquals("Saisissez un numéro valide (lettres, chiffres et tirets).", numberError.text())

        assertEquals("a".repeat(2001), form.selectFirst("textarea#permittedUse")?.text())
        assertEquals("true", form.selectFirst("textarea#permittedUse")?.attr("aria-invalid"))
        assertEquals("Le texte dépasse 2 000 caractères.", form.selectFirst("#permittedUse-error")?.text())
        assertNull(page.selectFirst("[data-lease-form-error]"))

        ScriptFixtures.write("lease-agreement-form-error", page)
    }

    @Test
    fun `AC5 - a stale edit shows the warning and posts the newer version`() {
        doThrow(
            HttpClientErrorException(HttpStatus.CONFLICT).apply {
                setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.CONTRACT_VERSION_CONFLICT)) }
            },
        ).whenever(leaseClient).update(any(), any())
        doReturn(DRAFT.copy(contract = CONTRACT.copy(version = 5))).whenever(leaseClient).get("ctr-lease-3014")

        val page = render(editForm())

        val warning = page.selectFirst("[data-lease-form-error]")!!
        assertTrue(warning.hasClass("alert--warning"))
        assertEquals("status", warning.attr("role"))
        assertEquals(LeaseAgreementController.VERSION_CONFLICT, warning.selectFirst("p")?.text())
        assertEquals("5", page.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals("FICTIF-000001", page.selectFirst("input#ownerIdNumber")?.attr("value"))
    }

    @Test
    fun `AC6 - the denied and unavailable states keep the back link and show no form`() {
        doThrow(
            HttpClientErrorException(HttpStatus.FORBIDDEN).apply {
                setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.MANDATE_ACCESS_DENIED)) }
            },
        ).whenever(leaseClient).getForMandate(3014)

        val denied = render(get("/mandates/3014/lease-agreement/new"))
        assertEquals("Contrat de bail", denied.selectFirst("h1")?.text())
        val back = denied.selectFirst(".back-link a")!!
        assertEquals("← Accueil", back.text())
        assertEquals("/#mandates-title", back.attr("href"))
        val alert = denied.selectFirst("[data-lease-denied]")!!
        assertEquals("Contrat de bail indisponible", alert.selectFirst(".alert__title")?.text())
        assertEquals(
            "Le contrat de bail se crée depuis un mandat de mise en location sous offre, par son agent.",
            text(alert.select("p").last()),
        )
        assertNull(denied.selectFirst("main form"))

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))
            .whenever(leaseClient).getForMandate(3014)
        val unavailable = render(get("/mandates/3014/lease-agreement/new"))
        val warning = unavailable.selectFirst("[data-lease-unavailable]")!!
        assertEquals("Contrat de bail indisponible", warning.selectFirst(".alert__title")?.text())
        assertTrue(text(warning)!!.contains("Réessayez dans quelques instants."))
        assertEquals("← Accueil", unavailable.selectFirst(".back-link a")?.text())
        assertNull(unavailable.selectFirst("main form"))
    }

    @Test
    fun `AC6 - the agreement page's error states show their alert and no agreement`() {
        doThrow(
            HttpClientErrorException(HttpStatus.NOT_FOUND).apply {
                setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.LEASE_AGREEMENT_NOT_FOUND)) }
            },
        ).whenever(leaseClient).get("ctr-lease-3014")

        val missing = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))
        assertEquals("Contrat de bail", missing.selectFirst("h1")?.text())
        assertEquals("← Accueil", missing.selectFirst(".back-link a")?.text())
        assertEquals("Contrat de bail introuvable", missing.selectFirst("[data-lease-unknown] .alert__title")?.text())
        assertNull(missing.selectFirst(".section-list"))

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).get("ctr-lease-3014")
        val down = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))
        assertNotNull(down.selectFirst("[data-lease-unavailable]"))
        assertNull(down.selectFirst(".section-list"))
    }

    // Agreement page

    @Test
    fun `AC3 AC4 - the draft agreement page renders its number, parties and terms`() {
        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        assertEquals("Contrat de bail — Ndopify Partner Central", page.title())
        assertEquals("lease-agreement", page.body().attr("data-page"))
        assertNotNull(page.selectFirst("script[src=/assets/dist/app.min.js]"))
        assertFalse(page.text().contains("Contrat de bail n°"))
        assertFalse(page.text().contains("CNI"))
        assertNull(page.selectFirst("[data-contract-preview]"))

        val toolbar = page.selectFirst(".page-toolbar")!!
        assertEquals("← Mandat", toolbar.selectFirst(".back-link a")?.text())
        assertEquals("/mandates/3014", toolbar.selectFirst(".back-link a")?.attr("href"))
        val edit = toolbar.selectFirst("[data-lease-edit]")!!
        assertEquals("Modifier", edit.text())
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/edit", edit.attr("href"))

        assertEquals("Contrat de bail", page.selectFirst("h1")?.text())
        val tag = page.selectFirst("[data-lease-tag]")!!
        assertEquals("Brouillon", tag.text())
        assertTrue(tag.hasClass("status-tag--info"))
        assertEquals(
            "BAIL-2026-000001 · Offre n° OFF-2026-008010",
            text(page.selectFirst(".mandate__meta")),
        )

        assertEquals(
            listOf(
                "Envoyer le contrat de bail aux parties",
                "Les parties",
                "Conditions du bail",
                "Annuler le contrat de bail",
            ),
            page.select("main h2").map { it.text() },
        )

        val parties = page.selectFirst("section[aria-labelledby=parties-title]")!!
        assertEquals(
            listOf("Propriétaire", "Locataire", "Agent"),
            parties.select(".review__term").map { it.text() },
        )
        val partyRows = parties.select(".review__item")
        val owner = partyRows[0]
        assertEquals("Non envoyé", owner.selectFirst(".status-tag")?.text())
        assertTrue(text(owner.selectFirst(".review__value"))!!.contains("Emmanuel Tchoua"))
        val ownerPhone = owner.selectFirst("a[href=tel:+237677001122]")!!
        assertEquals("+237 6 77 00 11 22", text(ownerPhone))
        assertTrue(text(owner)!!.contains("Carte nationale d'identité — FICTIF-000001"), text(owner))
        val renter = partyRows[1]
        assertEquals("Non envoyé", renter.selectFirst(".status-tag")?.text())
        assertTrue(text(renter)!!.contains("Ariane Tchouta"))
        assertEquals("+237 6 55 00 22 33", text(renter.selectFirst("a[href=tel:+237655002233]")))
        assertTrue(text(renter)!!.contains("Passeport — FICTIF-000002"), text(renter))
        val agent = partyRows[2]
        assertTrue(text(agent)!!.contains("Serge Ngono"), text(agent))
        assertTrue(text(agent)!!.contains("(ne signe pas)"), text(agent))
        assertEquals("+237 6 99 88 77 66", text(agent.selectFirst("a[href=tel:+237699887766]")))
        assertTrue(text(agent)!!.contains("E-mail : serge@demo.invalid"), text(agent))
        assertNull(agent.selectFirst(".status-tag"))

        val terms = page.selectFirst("section[aria-labelledby=lease-terms-title]")!!
        assertEquals(
            listOf(
                "Bien",
                "Localisation",
                "Équipements",
                "Loyer mensuel",
                "Avance sur loyer",
                "Caution",
                "Durée du bail",
                "Date de début du bail",
                "Usage autorisé",
                "Restrictions",
                "Taxes et droits d'enregistrement",
                "Entretien courant et petites réparations",
                "Gros travaux de structure",
                "Transformations",
                "Énergies et charges",
                "Conditions particulières",
                "Renouvellement automatique",
            ),
            terms.select(".review__term").map { it.text() },
        )
        val values = terms.select(".review__value").map { text(it) }
        assertEquals("Appartement · 3 chambres · 120 m² · Non meublé", values[0])
        assertEquals("Bonapriso, Akwa, Douala", values[1])
        assertTrue(values[2]!!.startsWith("Compteur d'eau"), values[2])
        assertEquals(FORMATTER.money(295_000, "XAF").replace('\u00a0', ' ') + " / mois", values[3])
        assertEquals("2 mois", values[4])
        assertEquals("3 mois", values[5])
        assertEquals("12 mois", values[6])
        assertEquals(FORMATTER.date(LocalDate.of(2027, 1, 1)), values[7])
        assertEquals("Habitation principale", values[8])
        assertEquals("Aucun commerce ni activité professionnelle dans le bien.", values[9])
        assertEquals("Locataire", values[10])
        assertEquals("Locataire", values[11])
        assertEquals("Propriétaire", values[12])
        assertEquals("Locataire", values[13])
        assertEquals("Locataire", values[14])
        assertEquals("Le locataire pourra installer un climatiseur dans le séjour.", values[15])
        assertTrue(terms.select(".review__value")[15].hasClass("review__multiline"))
        val renewal = terms.selectFirst("[data-lease-renewal]")!!
        assertEquals("Désactivé", renewal.text())
        assertFalse(renewal.hasClass("status-tag--success"))

        // The draft's panel offers Modifier and the plain POST form sending to the parties; the danger zone at the
        // bottom offers the cancellation (#936).
        val panel = page.selectFirst("[data-agreement-panel=draft]")!!
        assertEquals("Envoyer le contrat de bail aux parties", panel.selectFirst("h2")?.text())
        assertEquals(
            listOf("Modifier", "Envoyer aux parties"),
            panel.select(".form__actions a, .form__actions button").map { it.text() },
        )
        val editLink = panel.selectFirst(".form__actions a")!!
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/edit", editLink.attr("href"))
        val send = panel.selectFirst("form[data-lease-send]")!!
        assertEquals("post", send.attr("method"))
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/send", send.attr("action"))
        assertEquals("Envoyer aux parties", send.selectFirst("button")?.text())
        assertNull(page.selectFirst("[data-agreement-panel=awaiting]"))
        assertNull(page.selectFirst("[data-agreement-panel=awaiting-one]"))
        assertNull(page.selectFirst("[data-agreement-panel=expired]"))
        assertNull(page.selectFirst("[data-agreement-panel=cancelled]"))
        assertNull(page.selectFirst("[data-lease-signed]"))
        assertFalse(page.text().contains("Renvoyer aux parties"))

        val danger = page.selectFirst("[data-lease-cancel]")!!
        assertEquals("Annuler le contrat de bail", danger.selectFirst("#cancel-title")?.text())
        assertEquals("-1", danger.selectFirst("#cancel-title")?.attr("tabindex"))
        assertEquals(
            "Les parties ne pourront plus signer le contrat de bail. Cette action est définitive.",
            text(danger.selectFirst("p")),
        )
        val cancelLink = danger.selectFirst("a[data-lease-cancel-link]")!!
        assertEquals("Annuler le contrat de bail", cancelLink.text())
        assertTrue(cancelLink.hasClass("btn--danger"))
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014?cancel=1#cancel-title", cancelLink.attr("href"))
        assertNull(danger.selectFirst("form[data-lease-cancel-form]"))

        ScriptFixtures.write("lease-agreement", page)
    }

    @Test
    fun `the saved and updated flashes are rendered alone`() {
        val saved = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr("saved", true))
        assertEquals("Brouillon enregistré.", saved.selectFirst("[data-lease-flash=saved] p")?.text())
        assertNull(saved.selectFirst("[data-lease-flash=updated]"))

        val updated = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr("updated", true))
        assertEquals("Modifications enregistrées.", updated.selectFirst("[data-lease-flash=updated] p")?.text())
        assertNull(updated.selectFirst("[data-lease-flash=saved]"))

        val plain = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))
        assertNull(plain.selectFirst("[data-lease-flash]"))
    }

    @Test
    fun `AC4 - blank optional terms, proofs and phones leave their rows or text out`() {
        doReturn(
            GetLeaseAgreementResponse(
                contract = CONTRACT.copy(
                    leaseAgreement = LeaseAgreement(),
                    autoRenewal = false,
                ),
                source = SOURCE.copy(
                    offerNumber = "",
                    owner = LeaseParty("Emmanuel Tchoua"),
                    renter = LeaseParty("Ariane Tchouta"),
                    agent = LeaseParty("Serge Ngono"),
                ),
            ),
        ).whenever(leaseClient).get("ctr-lease-3014")

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        assertNull(page.selectFirst(".mandate__meta span:nth-of-type(2)"))
        assertFalse(text(page.selectFirst(".mandate__meta"))!!.contains("Offre n°"))
        val terms = page.selectFirst("section[aria-labelledby=lease-terms-title]")!!
        val labels = terms.select(".review__term").map { it.text() }
        for (omitted in listOf(
            "Date de début du bail",
            "Usage autorisé",
            "Restrictions",
            "Conditions particulières",
        )) {
            assertFalse(labels.contains(omitted), omitted)
        }
        assertEquals(
            listOf(
                "Bien",
                "Localisation",
                "Équipements",
                "Loyer mensuel",
                "Avance sur loyer",
                "Caution",
                "Durée du bail",
                "Taxes et droits d'enregistrement",
                "Entretien courant et petites réparations",
                "Gros travaux de structure",
                "Transformations",
                "Énergies et charges",
                "Renouvellement automatique",
            ),
            labels,
        )
        val parties = page.selectFirst("section[aria-labelledby=parties-title]")!!
        assertNull(parties.selectFirst("a[href^=tel]"))
        assertFalse(parties.text().contains("Tél"))
        assertFalse(parties.text().contains("Carte nationale d'identité"))
        assertFalse(parties.text().contains("Passeport"))
        assertFalse(parties.text().contains("FICTIF"))
        assertFalse(parties.text().contains("E-mail"))
    }

    @Test
    fun `AC4 - auto-renewal on reads Active with its success tone`() {
        doReturn(DRAFT.copy(contract = CONTRACT.copy(autoRenewal = true)))
            .whenever(leaseClient).get("ctr-lease-3014")

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        val renewal = page.selectFirst("[data-lease-renewal]")!!
        assertEquals("Activé", renewal.text())
        assertTrue(renewal.hasClass("status-tag--success"))
    }

    @Test
    fun `the agreement back link follows the Contract's mandate`() {
        val page = render(get("/mandates/999/lease-agreement/ctr-lease-3014"))

        assertEquals("/mandates/3014", page.selectFirst(".page-toolbar .back-link a")?.attr("href"))
    }

    @Test
    fun `the template comments are not rendered`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)
        val form = mvc.perform(get("/mandates/3014/lease-agreement/new")).andReturn().response.contentAsString
        val agreement = mvc.perform(get("/mandates/3014/lease-agreement/ctr-lease-3014")).andReturn().response.contentAsString

        assertFalse(form.contains("*/-->"))
        assertFalse(agreement.contains("*/-->"))
    }

    @Test
    fun `no page shows a visit fee`() {
        doReturn(EMPTY).whenever(leaseClient).getForMandate(3014)

        val form = render(get("/mandates/3014/lease-agreement/new"))
        val agreement = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        assertFalse(form.text().lowercase().contains("frais de visite"))
        assertFalse(agreement.text().lowercase().contains("frais de visite"))
    }

    // #935: the awaiting, signed, expired states and the send flows

    private fun contractOf(
        status: ContractStatus,
        ownerSigned: Boolean = false,
        renterSigned: Boolean = false,
        signedAt: String? = null,
        validUntil: String? = null,
        signedContentUrl: String? = null,
        deadline: String? = null,
        leaseAgreement: LeaseAgreement? = CONTRACT.leaseAgreement,
    ): Contract = CONTRACT.copy(
        status = status,
        leaseAgreement = leaseAgreement,
        signatureDeadline = deadline?.let { Date.from(Instant.parse(it)) },
        signedAt = signedAt?.let { Date.from(Instant.parse(it)) },
        validUntil = validUntil?.let { Date.from(Instant.parse(it)) },
        signedContentUrl = signedContentUrl,
        parties = listOf(
            ContractParty(
                id = "cp-owner",
                role = ContractPartyRole.OWNER,
                legalName = "Emmanuel Tchoua",
                legalEmail = "emmanuel@demo.invalid",
                signatureRequired = true,
                signed = ownerSigned,
                signedAt = if (ownerSigned) Date.from(Instant.parse("2026-12-20T10:00:00Z")) else null,
            ),
            ContractParty(
                id = "cp-renter",
                role = ContractPartyRole.RENTER,
                legalName = "Ariane Tchouta",
                legalEmail = "ariane@demo.invalid",
                signatureRequired = true,
                signed = renterSigned,
                signedAt = if (renterSigned) Date.from(Instant.parse("2026-12-22T10:00:00Z")) else null,
            ),
            ContractParty(
                id = "cp-agent",
                role = ContractPartyRole.AGENT,
                legalName = "Serge Ngono",
                legalEmail = "serge@demo.invalid",
                signatureRequired = false,
                signed = false,
            ),
        ),
    )

    private fun stubContract(contract: Contract) {
        doReturn(DRAFT.copy(contract = contract)).whenever(leaseClient).get("ctr-lease-3014")
    }

    @Test
    fun `AC2 - the awaiting page shows the deadline, Modifier and the Renvoyer form`() {
        stubContract(
            contractOf(
                ContractStatus.PENDING_SIGNATURE,
                deadline = "2027-01-03T00:00:00Z",
            ),
        )

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        val tag = page.selectFirst("[data-lease-tag]")!!
        assertEquals("En attente de signature", tag.text())
        assertTrue(tag.hasClass("status-tag--info"))
        val panel = page.selectFirst("[data-agreement-panel=awaiting]")!!
        assertEquals("En attente de signature", panel.selectFirst("h2")?.text())
        val deadline = FORMATTER.date(Date.from(Instant.parse("2027-01-03T00:00:00Z")))
        assertEquals(
            "Le propriétaire et le locataire ont chacun reçu un lien de signature par e-mail, valable jusqu'au $deadline.",
            text(panel.selectFirst("p")),
        )
        val edit = panel.selectFirst("a[data-lease-edit]")!!
        assertEquals("Modifier", edit.text())
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/edit", edit.attr("href"))
        val resend = panel.selectFirst("form[data-lease-send]")!!
        assertEquals("post", resend.attr("method"))
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/send", resend.attr("action"))
        assertEquals("Renvoyer aux parties", resend.selectFirst("button")?.text())
        assertNull(page.selectFirst("[data-agreement-panel=draft]"))
        assertNull(page.selectFirst("[data-contract-preview]"))
        assertFalse(page.text().contains("Envoyer le contrat de bail"))
        for (item in page.selectFirst("section[aria-labelledby=parties-title]")!!.select(".status-tag")) {
            assertEquals("En attente de signature", item.text())
            assertTrue(item.hasClass("status-tag--info"))
        }
        ScriptFixtures.write("lease-agreement-awaiting", page)
    }

    @Test
    fun `AC4 - the one-signed page names the remaining party and offers no action`() {
        stubContract(contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true))

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        assertEquals("En attente de signature", page.selectFirst("[data-lease-tag]")?.text())
        val parties = page.selectFirst("section[aria-labelledby=parties-title]")!!
        val ranks = parties.select(".review__item")
        assertEquals("Signé le ${FORMATTER.date(Date.from(Instant.parse("2026-12-20T10:00:00Z")))}", ranks[0].selectFirst(".status-tag")?.text())
        assertTrue(ranks[0].selectFirst(".status-tag")!!.hasClass("status-tag--success"))
        assertEquals("En attente de signature", ranks[1].selectFirst(".status-tag")?.text())
        assertTrue(ranks[1].selectFirst(".status-tag")!!.hasClass("status-tag--info"))

        val panel = page.selectFirst("[data-agreement-panel=awaiting-one]")!!
        assertEquals("En attente de signature", panel.selectFirst("h2")?.text())
        assertEquals(
            "Le locataire doit encore signer. Le contrat de bail ne peut plus être modifié.",
            text(panel.selectFirst("p")),
        )
        assertNull(page.selectFirst("[data-lease-edit]"))
        assertNull(page.selectFirst("main form"))
        assertNull(page.selectFirst("[data-lease-signed]"))
        assertNull(page.selectFirst("[data-agreement-panel=awaiting]"))
        ScriptFixtures.write("lease-agreement-awaiting-one", page)
    }

    @Test
    fun `AC4 - the one-signed page names the Owner when only the Renter signed`() {
        stubContract(contractOf(ContractStatus.PENDING_SIGNATURE, renterSigned = true))

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        assertEquals(
            "Le propriétaire doit encore signer. Le contrat de bail ne peut plus être modifié.",
            text(page.selectFirst("[data-agreement-panel=awaiting-one] p")),
        )
    }

    @Test
    fun `AC5 - the signed page shows the signed section and its copy only when it exists`() {
        stubContract(
            contractOf(
                ContractStatus.SIGNED,
                ownerSigned = true,
                renterSigned = true,
                signedAt = "2026-12-22T10:00:00Z",
                validUntil = "2027-12-22T10:00:00Z",
                signedContentUrl = "https://sign.example/contracts/signed.pdf",
            ),
        )

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        val tag = page.selectFirst("[data-lease-tag]")!!
        assertEquals("Signé", tag.text())
        assertTrue(tag.hasClass("status-tag--success"))
        val ranks = page.selectFirst("section[aria-labelledby=parties-title]")!!.select(".review__item")
        assertTrue(ranks.take(2).all { it.selectFirst(".status-tag")!!.hasClass("status-tag--success") })
        val section = page.selectFirst("[data-lease-signed]")!!
        assertEquals("Contrat signé", section.selectFirst("h2")?.text())
        assertEquals(
            listOf("Signé le", "Valable jusqu'au"),
            section.select(".review__term").map { it.text() },
        )
        assertEquals(
            listOf(
                FORMATTER.date(Date.from(Instant.parse("2026-12-22T10:00:00Z"))),
                FORMATTER.date(Date.from(Instant.parse("2027-12-22T10:00:00Z"))),
            ),
            section.select(".review__value").map { text(it) },
        )
        val link = section.selectFirst("a[data-lease-signed-copy]")!!
        assertEquals("Télécharger le contrat signé", link.text())
        assertEquals("https://sign.example/contracts/signed.pdf", link.attr("href"))
        assertNull(page.selectFirst("[data-agreement-panel]"))
        assertNull(page.selectFirst("[data-lease-edit]"))
        assertNull(page.selectFirst("main form"))
        ScriptFixtures.write("lease-agreement-signed", page)

        stubContract(
            contractOf(
                ContractStatus.SIGNED,
                ownerSigned = true,
                renterSigned = true,
                signedAt = "2026-12-22T10:00:00Z",
                validUntil = "2027-12-22T10:00:00Z",
            ),
        )
        val without = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))
        assertNotNull(without.selectFirst("[data-lease-signed]"))
        assertNull(without.selectFirst("[data-lease-signed-copy]"))
    }

    @Test
    fun `AC6 - the edit-awaiting form keeps its title, back link, hidden version and two actions`() {
        val awaiting = contractOf(ContractStatus.PENDING_SIGNATURE, deadline = "2027-01-03T00:00:00Z")
        doReturn(DRAFT.copy(contract = awaiting)).whenever(leaseClient).get("ctr-lease-3014")

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014/edit"))

        assertEquals("Modifier le contrat de bail — Ndopify Partner Central", page.title())
        assertEquals("Modifier le contrat de bail", page.selectFirst("h1")?.text())
        val back = page.selectFirst(".back-link a")!!
        assertEquals("← Contrat de bail", back.text())
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", back.attr("href"))
        val form = page.selectFirst("form[data-lease-form]")!!
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", form.attr("action"))
        assertEquals("2", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        val actions = page.selectFirst(".lease-actions")!!
        assertEquals(listOf("Annuler", "Enregistrer"), actions.children().map { it.text() })
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", actions.selectFirst("a")?.attr("href"))
        assertEquals(1, form.select("button").size)
        assertEquals(listOf("/mandates/3014/lease-agreement/ctr-lease-3014"), form.select("a").map { it.attr("href") })
        ScriptFixtures.write("lease-agreement-form-edit-awaiting", page)
    }

    @Test
    fun `AC1 - an incomplete send re-renders the edit form with every missing field error`() {
        doReturn(DRAFT.copy(contract = contractOf(ContractStatus.DRAFT, leaseAgreement = LeaseAgreement())))
            .whenever(leaseClient).get("ctr-lease-3014")

        val page = render(post("/mandates/3014/lease-agreement/ctr-lease-3014/send"))

        assertEquals("Modifier le contrat de bail", page.selectFirst("h1")?.text())
        for ((field, message) in listOf(
            "leaseStartDate" to "Indiquez la date de début du bail.",
            "ownerIdType" to "Choisissez le type de justificatif d'identité.",
            "ownerIdNumber" to "Saisissez le numéro du justificatif.",
            "renterIdType" to "Choisissez le type de justificatif d'identité.",
            "renterIdNumber" to "Saisissez le numéro du justificatif.",
        )) {
            assertEquals("true", page.selectFirst("#$field")?.attr("aria-invalid"), field)
            val error = page.selectFirst("#$field-error")!!
            assertFalse(error.hasAttr("hidden"), field)
            assertEquals(message, error.text(), field)
        }
        ScriptFixtures.write("lease-agreement-form-send-errors", page)
    }

    @Test
    fun `AC7 - the expired page shows its panel and no action and the section shows Expiré and both actions`() {
        stubContract(contractOf(ContractStatus.EXPIRED, deadline = "2020-06-01T00:00:00Z"))

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))

        val tag = page.selectFirst("[data-lease-tag]")!!
        assertEquals("Expiré", tag.text())
        assertTrue(tag.hasClass("status-tag--neutral"))
        val panel = page.selectFirst("[data-agreement-panel=expired]")!!
        assertEquals("Délai de signature dépassé", panel.selectFirst("h2")?.text())
        assertEquals(
            "Le contrat de bail a expiré : les parties ne peuvent plus le signer.",
            text(panel.selectFirst("p")),
        )
        assertNull(page.selectFirst("[data-lease-edit]"))
        assertNull(page.selectFirst("main form"))
        assertNull(page.selectFirst("[data-lease-signed]"))
        val rankTags = page.selectFirst("section[aria-labelledby=parties-title]")!!.select(".status-tag")
        assertTrue(rankTags.take(2).all { it.text() == "Non signé" })
        ScriptFixtures.write("lease-agreement-expired", page)
    }

    @Test
    fun `AC2 AC8 - the danger zone renders on every unsigned state and the confirmation posts without JavaScript`() {
        for (contract in listOf(
            contractOf(ContractStatus.DRAFT),
            contractOf(ContractStatus.PENDING_SIGNATURE, deadline = "2027-01-03T00:00:00Z"),
            contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true),
        )) {
            stubContract(contract)
            val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014"))
            assertEquals("lease-agreement", page.body().attr("data-page"))
            val danger = page.selectFirst("[data-lease-cancel]")!!
            assertEquals("Annuler le contrat de bail", danger.selectFirst("#cancel-title")?.text())
            assertEquals(
                "Les parties ne pourront plus signer le contrat de bail. Cette action est définitive.",
                text(danger.selectFirst("p")),
            )
            val link = danger.selectFirst("a[data-lease-cancel-link]")!!
            assertEquals("Annuler le contrat de bail", link.text())
            assertTrue(link.hasClass("btn--danger"))
            assertEquals(
                "/mandates/3014/lease-agreement/ctr-lease-3014?cancel=1#cancel-title",
                link.attr("href"),
            )
            assertNull(page.selectFirst("form[data-lease-cancel-form]"))

            val confirming = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").param("cancel", "1"))
            assertNull(confirming.selectFirst("a[data-lease-cancel-link]"))
            val form = confirming.selectFirst("form[data-lease-cancel-form]")!!
            assertTrue(form.hasClass("alert--warning"))
            assertEquals("post", form.attr("method"))
            assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/cancel", form.attr("action"))
            assertEquals(
                "Le contrat de bail sera annulé et les parties ne pourront plus le signer.",
                text(form.selectFirst("p")),
            )
            val actions = form.select(".form__actions a, .form__actions button")
            assertEquals(listOf("Retour", "Confirmer l'annulation"), actions.map { it.text() })
            assertTrue(actions[0].hasClass("btn--outline"))
            assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", actions[0].attr("href"))
            assertTrue(actions[1].hasClass("btn--danger"))
            assertEquals("submit", actions[1].attr("type"))
        }
    }

    @Test
    fun `AC2 - a signed, expired or cancelled agreement shows no danger zone and ignores cancel=1`() {
        for (contract in listOf(
            contractOf(
                ContractStatus.SIGNED,
                ownerSigned = true,
                renterSigned = true,
                signedAt = "2026-12-22T10:00:00Z",
                validUntil = "2027-12-22T10:00:00Z",
            ),
            contractOf(ContractStatus.EXPIRED, deadline = "2020-06-01T00:00:00Z"),
            contractOf(ContractStatus.CANCELLED),
        )) {
            stubContract(contract)
            assertNull(
                render(get("/mandates/3014/lease-agreement/ctr-lease-3014")).selectFirst("[data-lease-cancel]"),
                contract.status.name,
            )
            val withCancel = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").param("cancel", "1"))
            assertNull(withCancel.selectFirst("[data-lease-cancel]"), contract.status.name)
            assertNull(withCancel.selectFirst("form[data-lease-cancel-form]"), contract.status.name)
        }
    }

    @Test
    fun `AC3 - the cancelled page shows Annulé, the cancelled panel and no action`() {
        stubContract(contractOf(ContractStatus.CANCELLED))

        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr("cancelled", true))

        assertEquals("lease-agreement", page.body().attr("data-page"))
        val tag = page.selectFirst("[data-lease-tag]")!!
        assertEquals("Annulé", tag.text())
        assertTrue(tag.hasClass("status-tag--neutral"))
        val panel = page.selectFirst("[data-agreement-panel=cancelled]")!!
        assertEquals("Contrat de bail annulé", panel.selectFirst("h2")?.text())
        assertEquals("Les parties ne peuvent plus le signer.", text(panel.selectFirst("p")))
        val rankTags = page.selectFirst("section[aria-labelledby=parties-title]")!!.select(".status-tag")
        assertTrue(rankTags.take(2).all { it.text() == "Non signé" && it.hasClass("status-tag--neutral") })
        val flash = page.selectFirst("[data-lease-flash=cancelled]")!!
        assertEquals("Contrat de bail annulé.", flash.selectFirst("p")?.text())
        assertTrue(flash.hasClass("alert--success"))
        assertNull(page.selectFirst("[data-lease-edit]"))
        assertNull(page.selectFirst("[data-lease-send]"))
        assertNull(page.selectFirst("[data-lease-signed]"))
        assertNull(page.selectFirst("[data-lease-signed-copy]"))
        assertNull(page.selectFirst("[data-lease-cancel]"))
        assertNull(page.selectFirst(".btn--danger"))
        assertNull(page.selectFirst("main form"))
        assertNull(page.selectFirst("[data-agreement-panel=expired]"))
        ScriptFixtures.write("lease-agreement-cancelled", page)
    }

    @Test
    fun `AC9 - each outcome flash renders with its text and tone`() {
        for ((key, text) in listOf(
            LeaseAgreementOutcomes.SENT to LeaseAgreementOutcomes.SENT_TEXT,
            LeaseAgreementOutcomes.RESENT to LeaseAgreementOutcomes.RESENT_TEXT,
            LeaseAgreementOutcomes.CANCELLED to LeaseAgreementOutcomes.CANCELLED_TEXT,
            LeaseAgreementOutcomes.UPDATED to LeaseAgreementOutcomes.UPDATED_TEXT,
            LeaseAgreementOutcomes.CHANGED to LeaseAgreementOutcomes.CHANGED_TEXT,
            LeaseAgreementOutcomes.ERROR to LeaseAgreementOutcomes.ERROR_TEXT,
        )) {
            val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr(key, true))
            val flash = page.selectFirst("[data-lease-flash]")!!
            assertEquals(key, flash.attr("data-lease-flash"))
            assertEquals(text, flash.selectFirst("p")?.text())
            assertTrue(flash.hasClass("alert--${LeaseAgreementOutcomes.style(key)}"), key)
            assertEquals(1, page.select("[data-lease-flash]").size)
        }
    }

    @Test
    fun `AC1 - the sent success alert shows only the check icon`() {
        val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr(LeaseAgreementOutcomes.SENT, true))

        val flash = page.selectFirst("[data-lease-flash=sent]")!!

        assertAlertIcon(flash, checkIcon)
    }

    @Test
    fun `AC2 - every outcome flash on the agreement page shows only its own tone icon`() {
        for ((key, path) in listOf(
            LeaseAgreementOutcomes.SAVED to checkIcon,
            LeaseAgreementOutcomes.UPDATED to checkIcon,
            LeaseAgreementOutcomes.SENT to checkIcon,
            LeaseAgreementOutcomes.RESENT to checkIcon,
            LeaseAgreementOutcomes.CANCELLED to checkIcon,
            LeaseAgreementOutcomes.CHANGED to warningIcon,
            LeaseAgreementOutcomes.ERROR to errorIcon,
        )) {
            val page = render(get("/mandates/3014/lease-agreement/ctr-lease-3014").flashAttr(key, true))

            assertAlertIcon(page.selectFirst("[data-lease-flash]")!!, path)
        }
    }

    @Test
    fun `AC3 - the form error alert shows only its own tone icon`() {
        doThrow(
            HttpClientErrorException(HttpStatus.CONFLICT).apply {
                setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.CONTRACT_VERSION_CONFLICT)) }
            },
        ).whenever(leaseClient).update(any(), any())
        doReturn(DRAFT.copy(contract = CONTRACT.copy(version = 5))).whenever(leaseClient).get("ctr-lease-3014")

        val warning = render(editForm()).selectFirst("[data-lease-form-error]")!!

        assertTrue(warning.hasClass("alert--warning"))
        assertAlertIcon(warning, warningIcon)

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(leaseClient).update(any(), any())
        doReturn(DRAFT).whenever(leaseClient).get("ctr-lease-3014")

        val error = render(editForm()).selectFirst("[data-lease-form-error]")!!

        assertTrue(error.hasClass("alert--error"))
        assertAlertIcon(error, errorIcon)
    }
}
