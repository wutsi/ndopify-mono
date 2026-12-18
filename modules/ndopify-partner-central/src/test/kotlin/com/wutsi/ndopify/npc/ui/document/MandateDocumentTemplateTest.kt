package com.wutsi.ndopify.npc.ui.document

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentSource
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.mandate.dto.MandateDocumentPage
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.context.support.ResourceBundleMessageSource
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockMultipartFile
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/mandate/document-new.html` and `templates/mandate/document.html` with a real Thymeleaf engine. */
class MandateDocumentTemplateTest {
    companion object {
        const val MANDATE_ID = 301L
        const val DOCUMENT_ID = 3103L
    }

    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val documentClient = mock<NdMandateDocumentClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = mock<Clock>()
    private val labels = DocumentFieldLabels(
        ResourceBundleMessageSource().apply {
            setBasename("messages")
            setDefaultEncoding("UTF-8")
        },
    )
    private lateinit var mvc: MockMvc

    private val mandate = Mandate(
        id = MANDATE_ID,
        status = MandateStatus.APPROVED,
        mandateType = MandateType.LISTING,
        listingType = ListingType.SALE,
    )
    private val document = MandateDocument(
        id = DOCUMENT_ID,
        mandateId = MANDATE_ID,
        type = DocumentType.LAND_TITLE,
        title = "Titre foncier n° 4521",
        status = DocumentStatus.EXTRACTED,
        pages = listOf(
            MandateDocumentPage(id = 2001, index = 0),
            MandateDocumentPage(id = 2002, index = 1),
        ),
        version = 3,
        createdAt = Date.from(Instant.parse("2026-11-25T10:00:00Z")),
        modifiedAt = Date.from(Instant.parse("2026-11-25T10:00:00Z")),
    )

    private fun documents(count: Int): List<MandateDocument> =
        List(count) { index -> document.copy(id = 4000L + index, title = "Document ${index + 1}") }

    private val landTitleFields = listOf(
        DocumentField("titleNumber", "4521", 0.97),
        DocumentField("owners", "Rodrigue Essomba, Carine Mbarga", 0.93),
        DocumentField("department", "Wouri", 0.95),
        DocumentField("arrondissement", "Douala 5e", 0.91),
        DocumentField("locality", "Bonapriso", 0.94),
        DocumentField("surface", "500", 0.88),
        DocumentField("issueDate", "2019-06-14", 0.96),
    )

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(TenantFixtures.TENANT).whenever(tenantContext).getTenant()
        doReturn(Date.from(Instant.parse("2026-11-26T10:00:00Z")).time).whenever(clock).millis()
        doReturn(mandate).whenever(mandateClient).get(MANDATE_ID)
        doReturn(document).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)
        doReturn(emptyList<MandateDocument>()).whenever(documentClient).search(MANDATE_ID)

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
                MandateDocumentController(currentAgent, mandateClient, documentClient, labels, tenantContext, clock),
            )
            .setControllerAdvice(SignedInAdvice(), HttpClientErrorHandler(mock()))
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun render(request: org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    private fun serverError(status: HttpStatus, code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(status)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    @Test
    fun `AC5 - the document pages' top back link reads Mandat`() {
        val detail = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
        assertEquals("/mandates/301#documents-title", detail.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Mandat", detail.selectFirst(".back-link a")?.text())

        val add = render(get("/mandates/$MANDATE_ID/documents/new"))
        assertEquals("/mandates/301#documents-title", add.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Mandat", add.selectFirst(".back-link a")?.text())
    }

    @Test
    fun `add form`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/new"))
        ScriptFixtures.write("mandate-document-new", page)

        assertEquals("Ajouter un document au mandat 301 — Ndopify Partner Central", page.title())
        assertEquals("Ajouter un document", page.selectFirst("h1")?.text())
        assertTrue(page.text().contains("Mandat n° 301"))

        // The suggested types first, then every other type
        val groups = page.select("select[name=type] optgroup")
        assertEquals(listOf("Conseillés pour ce mandat", "Autres types"), groups.map { it.attr("label") })
        assertEquals(
            listOf("NATIONAL_ID", "PASSPORT", "LAND_TITLE", "CERTIFICATE_OF_OWNERSHIP", "SURVEY_PLAN", "POWER_OF_ATTORNEY"),
            groups[0].select("option").map { it.attr("value") },
        )
        assertEquals("OTHER", groups[1].select("option").last()?.attr("value"))
        assertEquals("Titre foncier", groups[0].select("option[value=LAND_TITLE]").text())

        val files = page.selectFirst("input[name=files]")!!
        assertTrue(files.hasAttr("multiple"))
        assertEquals("image/jpeg,image/png,image/webp,application/pdf", files.attr("accept"))
        val hint = page.selectFirst("#pages-hint")!!.text()
        assertTrue(hint.contains("JPEG, PNG, WEBP ou PDF"), hint)
        assertTrue(hint.contains("5 Mo par fichier"), hint)
        assertTrue(hint.contains("Les pages d'un PDF"), hint)
        assertEquals("0 / 100", page.selectFirst("[data-title-counter]")?.text())
        assertEquals("/mandates/301/documents", page.selectFirst("form[data-new-form]")?.attr("action"))

        // With JS: "Prendre une photo" stays images-only, "Choisir des fichiers" takes the PDFs too
        val pickers = page.select("[data-page-input]")
        assertEquals(2, pickers.size)
        assertEquals(
            "image/jpeg,image/png,image/webp",
            page.selectFirst("label:contains(Prendre une photo) input")?.attr("accept"),
        )
        assertEquals(
            "image/jpeg,image/png,image/webp,application/pdf",
            page.selectFirst("label:contains(Choisir des fichiers) input")?.attr("accept"),
        )
        assertEquals("Aucun fichier choisi.", page.selectFirst("[data-pages-count]")?.text())
    }

    @Test
    fun `add form - at the cap shows the notice instead of the form`() {
        doReturn(documents(5)).whenever(documentClient).search(MANDATE_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/new"))

        val notice = page.selectFirst("[data-new-limit]")!!
        assertEquals("5 documents au plus", notice.selectFirst(".alert__title")?.text())
        assertEquals(
            "Supprimez-en un pour en ajouter un autre.",
            notice.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
        val link = notice.selectFirst("a")!!
        assertEquals("Supprimez-en un", link.text())
        assertEquals("/mandates/301#documents-title", link.attr("href"))
        assertNotNull(link.attr("data-back-link"))
        assertFalse(notice.text().contains("Voir les documents du mandat"), notice.text())
        assertNull(page.selectFirst("form[data-new-form]"))
    }

    @Test
    fun `add form - the hint names the caps`() {
        val hint = render(get("/mandates/$MANDATE_ID/documents/new")).selectFirst("#pages-hint")!!.text()

        assertTrue(hint.contains("5 documents par mandat"), hint)
        assertTrue(hint.contains("10 pages au plus"), hint)
        assertTrue(hint.contains("soit des photos soit un PDF"), hint)
    }

    @Test
    fun `add form - the server refused the 6th document - the form again with the cap error`() {
        doReturn(documents(4)).whenever(documentClient).search(MANDATE_ID)
        doThrow(serverError(HttpStatus.BAD_REQUEST, ErrorCode.MANDATE_DOCUMENT_LIMIT_REACHED))
            .whenever(documentClient).upload(any(), any(), anyOrNull(), any())

        val page = Jsoup.parse(
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .multipart("/mandates/$MANDATE_ID/documents")
                    .file(
                        MockMultipartFile(
                            "files",
                            "page.jpg",
                            "image/jpeg",
                            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(64),
                        ),
                    )
                    .param("type", DocumentType.PASSPORT.name)
                    .param("title", "Mon passeport"),
            ).andReturn().response.contentAsString,
        )

        val alert = page.selectFirst("[data-new-limit-error]")!!
        assertEquals("Document non ajouté", alert.selectFirst(".alert__title")?.text())
        assertEquals(
            "Le mandat a déjà 5 documents. Supprimez-en un, puis réessayez.",
            alert.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
        assertEquals("Supprimez-en un", alert.selectFirst("a")?.text())
        assertFalse(alert.text().contains("Voir les documents du mandat"), alert.text())
        assertNotNull(page.selectFirst("form[data-new-form]"))
        assertEquals("selected", page.selectFirst("option[value=PASSPORT]")?.attr("selected"))
        assertEquals("Mon passeport", page.selectFirst("input[name=title]")?.attr("value"))
    }

    @Test
    fun `add form - over the multipart limit`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/new").param("error", "too-large"))

        val error = page.selectFirst("#pages-error")!!
        assertFalse(error.hasAttr("hidden"))
        assertEquals(
            "Ce fichier dépasse 5 Mo : choisissez un fichier plus léger. Choisissez de nouveau les pages.",
            error.selectFirst("[data-error-text]")?.text(),
        )
    }

    @Test
    fun `add form - the type and the title kept, the error on its field`() {
        val page = Jsoup.parse(
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .multipart("/mandates/$MANDATE_ID/documents")
                    .param("type", DocumentType.PASSPORT.name)
                    .param("title", "Mon passeport"),
            ).andReturn().response.contentAsString,
        )

        assertEquals("selected", page.selectFirst("option[value=PASSPORT]")?.attr("selected"), page.outerHtml())
        assertEquals("Mon passeport", page.selectFirst("input[name=title]")?.attr("value"))
        assertEquals("Ajoutez au moins une page.", page.selectFirst("#pages-error [data-error-text]")?.text())
    }

    @Test
    fun `add form - no meta to keep on a fresh page`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/new"))

        assertNull(page.selectFirst("option[selected]"))
        assertTrue(page.selectFirst("input[name=title]")?.attr("value").isNullOrEmpty())
        assertTrue(page.selectFirst("#pages-error")!!.hasAttr("hidden"))
    }

    @Test
    fun document() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
        ScriptFixtures.write("mandate-document", page)

        // No image, no storage URL and no page path: only the Partner Central preview route of the Voir links
        assertTrue(page.select("[data-document] img").isEmpty())
        assertFalse(page.html().contains("mandate/301/documents/"))
        assertFalse(page.html().contains("https://s3"))
        assertFalse(page.html().contains("signature"))
        assertFalse(page.html().contains("presigned"))
        assertEquals("Titre foncier n° 4521 — Ndopify Partner Central", page.title())
        assertEquals("Titre foncier n° 4521", page.selectFirst("h1")?.text())
        assertEquals("Analysé", page.selectFirst("[data-document-status]")?.text()?.replace("Statut : ", ""))
        assertEquals("Titre foncier", page.selectFirst("[data-document-type]")?.text())
        assertTrue(page.selectFirst("[data-document-meta]")!!.text().contains("Ajouté le 25 nov. 2026"))
        assertTrue(page.selectFirst("[data-document-meta]")!!.text().startsWith("Titre foncier · "))

        val rows = page.select(".doc-page")
        assertEquals(listOf("Page 1", "Page 2"), rows.map { it.selectFirst("[data-page-caption]")?.text() })
        val links = rows.map { it.selectFirst("a.doc-page__view") }
        assertEquals(
            listOf(
                "/mandates/301/documents/3103/pages/2001",
                "/mandates/301/documents/3103/pages/2002",
            ),
            links.map { it?.attr("href") },
        )
        assertFalse(links[0]!!.hasAttr("target"))
        assertFalse(links[0]!!.hasAttr("rel"))
        assertEquals(listOf("la page 1", "la page 2"), links.map { it?.selectFirst(".visually-hidden")?.text() })
        assertEquals(listOf("Voir la page 1", "Voir la page 2"), links.map { it?.text() })
        assertFalse(page.html().contains("nouvel onglet"))

        val forms = page.select(".doc-page form")
        assertEquals(2, forms.size)
        assertEquals(
            "/mandates/301/documents/3103/pages/2001",
            forms[0].attr("action"),
        )
        assertEquals(
            "Photo JPEG, PNG ou WEBP, ou PDF d'une page, 5 Mo au plus. Le fichier prend la place de cette page.",
            forms[0].selectFirst(".field__hint")?.text(),
        )
        assertEquals(
            "Nouveau fichier de la page 1",
            forms[0].selectFirst("label.field__label")?.text(),
        )
        assertEquals("image/jpeg,image/png,image/webp,application/pdf", forms[0].selectFirst("input[type=file]")?.attr("accept"))
        assertEquals("file", forms[0].selectFirst("input[type=file]")?.attr("name"))

        assertEquals("3", page.selectFirst("form[data-rename-form] input[name=version]")?.attr("value"))
        assertEquals("Titre foncier n° 4521", page.selectFirst("#documentTitle")?.attr("value"))
        assertEquals("/mandates/301/documents/3103?delete=1#delete-title", page.selectFirst("[data-delete-open]")?.attr("href"))
        assertTrue(page.selectFirst("[data-delete-confirm]")!!.hasAttr("hidden"))
        assertNull(page.selectFirst("[data-rename-conflict]"))
    }

    @Test
    fun `preview page`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID/pages/2002"))

        assertEquals("Page 2 — Titre foncier n° 4521 — Ndopify Partner Central", page.title())
        assertEquals("mandate-document-preview", page.body().attr("data-page"))
        assertNull(page.selectFirst("header.site-header"))
        assertNull(page.selectFirst("nav.user-menu"))

        val bar = page.selectFirst("header.doc-preview__bar")!!
        val back = bar.selectFirst("a.doc-preview__back")!!
        assertEquals("/mandates/301/documents/3103#pages-title", back.attr("href"))
        assertEquals("Titre foncier n° 4521", back.selectFirst("[data-preview-title]")?.text())
        assertTrue(back.text().endsWith("— retour au document"), back.text())
        assertEquals("Page 2 sur 2", bar.selectFirst("[data-preview-count]")?.text())

        val image = page.selectFirst("img.doc-preview__image")!!
        assertEquals("/mandates/301/documents/3103/pages/2002/preview", image.attr("src"))
        assertEquals("Page 2 du document « Titre foncier n° 4521 »", image.attr("alt"))
        assertEquals("width=device-width, initial-scale=1", page.selectFirst("meta[name=viewport]")?.attr("content"))
        assertFalse(page.html().contains("https://s3"))
        assertFalse(page.html().contains("signature"))
        assertFalse(page.html().contains("presigned"))
    }

    @Test
    fun `preview page - a blank title reads as the type's name`() {
        doReturn(document.copy(title = " ")).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID/pages/2001"))

        assertEquals("Page 1 — Titre foncier — Ndopify Partner Central", page.title())
        assertEquals("Titre foncier", page.selectFirst("[data-preview-title]")?.text())
        assertEquals("Page 1 du document « Titre foncier »", page.selectFirst("img.doc-preview__image")?.attr("alt"))
    }

    @Test
    fun `document - nothing names the AI`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        assertEquals(
            "Un document d'un mandat : ce qui en a été lu, ses problèmes, ses pages.",
            page.selectFirst("meta[name=description]")?.attr("content"),
        )
        val html = page.html()
        assertFalse(Regex("""\bIA\b""").containsMatchIn(html), "the page names the AI")
        assertFalse(Regex("""\bAI\b""").containsMatchIn(html), "the page names the AI")
        assertFalse(html.contains("intelligence artificielle", ignoreCase = true), "the page names the AI")
    }

    @Test
    fun `document - a PDF document shows the PDF pill and takes a PDF`() {
        doReturn(document.copy(source = DocumentSource.PDF)).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
        ScriptFixtures.write("mandate-document-pdf", page)

        val pill = page.selectFirst("[data-document-source]")!!
        assertEquals("PDF", pill.text().replace("Créé à partir de : ", ""))
        assertEquals("PDF", pill.attr("data-source"))
        assertEquals("application/pdf", page.selectFirst(".doc-page input[type=file]")?.attr("accept"))
        assertEquals("PDF d'une page, 5 Mo au plus.", page.selectFirst(".doc-page .field__hint")!!.text())
    }

    @Test
    fun `document - an image document shows the Photos pill and takes a photo`() {
        doReturn(document.copy(source = DocumentSource.IMAGE)).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
        ScriptFixtures.write("mandate-document-image", page)

        val pill = page.selectFirst("[data-document-source]")!!
        assertEquals("Photos", pill.text().replace("Créé à partir de : ", ""))
        assertEquals("image/jpeg,image/png,image/webp", page.selectFirst(".doc-page input[type=file]")?.attr("accept"))
        assertEquals(
            "Photo JPEG, PNG ou WEBP, 5 Mo au plus.",
            page.selectFirst(".doc-page .field__hint")!!.text(),
        )
    }

    @Test
    fun `document - a grandfathered document accepts either kind`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        val pill = page.selectFirst("[data-document-source]")!!
        assertEquals("Photos ou PDF", pill.text().replace("Créé à partir de : ", ""))
        assertEquals("UNKNOWN", pill.attr("data-source"))
        assertEquals(
            "image/jpeg,image/png,image/webp,application/pdf",
            page.selectFirst(".doc-page input[type=file]")?.attr("accept"),
        )
    }

    @Test
    fun `document - no image, one upload date, no size`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        assertEquals(1, Regex("Ajouté le").findAll(page.text()).count())
        assertEquals(2, page.select("[data-page-caption]").size)
    }

    @Test
    fun `document - the delete confirmation open without JS`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID").param("delete", "1"))

        val zone = page.selectFirst("section[data-document-delete-section]")!!
        assertEquals("delete-title", zone.attr("aria-labelledby"))
        assertEquals("Supprimer le document", zone.selectFirst("h2#delete-title")?.text())
        assertNull(zone.nextElementSibling())
        val form = zone.selectFirst("form[data-delete-confirm]")!!
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("delete-title", form.attr("aria-labelledby"))
        assertEquals("/mandates/301/documents/3103/delete", form.attr("action"))
        assertNull(zone.selectFirst("a[data-delete-open]")) // step 2 replaces the step-1 link
    }

    @Test
    fun `document - the delete danger zone is the last section`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        val zone = page.selectFirst("section[data-document-delete-section]")!!
        assertNull(zone.nextElementSibling())
        assertEquals("Supprimer le document", zone.selectFirst("h2#delete-title")?.text())
        assertTrue(zone.selectFirst("form[data-delete-confirm]")!!.hasAttr("hidden"))
        val link = zone.selectFirst("a[data-delete-open]")!!
        assertEquals(
            "/mandates/301/documents/3103?delete=1#delete-title",
            link.attr("href"),
        )
        assertEquals("btn btn--danger", link.className())
    }

    @Test
    fun `document - the delete confirmation of a one-page piece`() {
        doReturn(document.copy(pages = document.pages.take(1))).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID").param("delete", "1"))

        assertEquals(
            "Sa page sera supprimée définitivement.",
            page.selectFirst("section[data-document-delete-section]")?.selectFirst("form[data-delete-confirm] p")?.text(),
        )
    }

    @Test
    fun `document - renamed`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID").flashAttr("outcome", "renamed"))

        assertEquals("Titre du document enregistré.", page.selectFirst("[data-document-flash]")?.text())
        assertEquals("alert alert--success", page.selectFirst("[data-document-flash]")?.className())
    }

    @Test
    fun `document - an action that couldn't run`() {
        val page = render(
            get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID").flashAttr("outcome", "error")
                .flashAttr("outcomeMessage", "Le titre n'a pas pu être enregistré. Réessayez dans quelques instants."),
        )

        assertEquals("alert alert--error", page.selectFirst("[data-document-flash]")?.className())
        assertEquals(
            "Le titre n'a pas pu être enregistré. Réessayez dans quelques instants.",
            page.selectFirst("[data-document-flash]")?.text(),
        )
    }

    @Test
    fun `document - a page replaced`() {
        val page = render(
            get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")
                .flashAttr("outcome", "replaced")
                .flashAttr("page", 2),
        )

        assertEquals("Page 2 remplacée.", page.selectFirst("[data-document-flash]")?.text())
    }

    @Test
    fun `document - the conflict shows the current title`() {
        doThrow(conflict()).whenever(documentClient).rename(any(), any(), any())

        val page = Jsoup.parse(
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .post("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID/rename")
                    .param("title", "Mon titre")
                    .param("version", "2"),
            ).andReturn().response.contentAsString,
        )

        val conflict = page.selectFirst("[data-rename-conflict]")!!
        assertEquals("Document modifié entre-temps", conflict.selectFirst(".alert__title")?.text())
        assertEquals(
            "Voici son titre actuel : vérifiez-le, puis enregistrez.",
            conflict.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
        assertEquals("Titre foncier n° 4521", page.selectFirst("#documentTitle")?.attr("value"))
        assertEquals("3", page.selectFirst("form[data-rename-form] input[name=version]")?.attr("value"))
    }

    @Test
    fun `document - a replacement error on its page`() {
        val page = Jsoup.parse(
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .multipart("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID/pages/2002"),
            ).andReturn().response.contentAsString,
        )

        val row = page.select(".doc-page")[1]
        assertEquals("open", row.selectFirst("details")?.attr("open"))
        assertEquals("Choisissez la nouvelle page : une photo ou un PDF.", row.selectFirst("[data-error-text]")?.text())
        assertFalse(page.select(".doc-page")[0].selectFirst("details")!!.hasAttr("open"))
    }

    @Test
    fun `document - the fields the AI read`() {
        doReturn(document.copy(fields = landTitleFields)).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
        val reading = page.selectFirst("[data-document-reading]")!!

        assertEquals("Données lues", reading.selectFirst("h2")?.text())
        assertTrue(reading.select(".alert--warning").isEmpty())
        assertTrue(reading.select(".hint").isEmpty())
        assertEquals(
            listOf(
                "Numéro du titre",
                "Propriétaires",
                "Département",
                "Arrondissement",
                "Localité",
                "Surface",
                "Date de délivrance",
            ),
            reading.select(".doc-data .review__term").map { it.text() },
        )
        assertEquals(
            listOf("4521", "Rodrigue Essomba, Carine Mbarga", "Wouri", "Douala 5e", "Bonapriso", "500 m²", "14 juin 2019"),
            reading.select(".doc-data .review__value").map { it.text().replace('\u00A0', ' ').replace('\u202F', ' ') },
        )
        assertTrue(
            reading.selectFirst(".doc-reading__intro")!!.text().replace('\u00A0', ' ')
                .startsWith("Lues automatiquement sur la pièce : vérifiez-les sur l'original."),
        )
        // No confidence, no raw JSON
        assertFalse(reading.text().contains("0.9"))
        assertFalse(page.html().contains("\"confidence\""))
    }

    @Test
    fun `document - an identity number is shown masked and never in full`() {
        doReturn(
            document.copy(
                type = DocumentType.NATIONAL_ID,
                title = "Carte nationale d'identité",
                fields = listOf(
                    DocumentField("number", "•••• 6789", 0.96),
                    DocumentField("firstName", "Synthetic", 0.95),
                    DocumentField("lastName", "Person", 0.95),
                ),
            ),
        ).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val reading = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-document-reading]")!!
        assertEquals(listOf("Numéro", "Prénom(s)", "Nom"), reading.select(".doc-data .review__term").map { it.text() })
        assertEquals(listOf("•••• 6789", "Synthetic", "Person"), reading.select(".doc-data .review__value").map { it.text() })
        assertFalse(reading.html().contains("1038472659"))
    }

    @Test
    fun `document - an unknown key and the amounts' currency`() {
        doReturn(
            document.copy(
                fields = listOf(
                    DocumentField("currency", "XAF"),
                    DocumentField("amount", "12500000"),
                    DocumentField("position", "Chargée de clientèle"),
                ),
            ),
        ).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val reading = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-document-reading]")!!

        assertEquals(listOf("Montant", "Autre donnée"), reading.select(".doc-data .review__term").map { it.text() })
        assertEquals(
            listOf("12,5M FCFA", "Chargée de clientèle"),
            reading.select(".doc-data .review__value").map { it.text().replace('\u00A0', ' ') },
        )
    }

    @Test
    fun `document - waiting for the reading`() {
        for ((status, text) in listOf(
            DocumentStatus.UPLOADED to
                "Document reçu. Sa lecture démarre d'elle-même ; ses données s'afficheront ici.",
            DocumentStatus.EXTRACTING to "Lecture en cours : ses données s'afficheront ici.",
        )) {
            doReturn(document.copy(status = status, fields = emptyList())).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

            val reading = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-document-reading]")!!

            assertEquals(text, reading.selectFirst("[data-reading-waiting]")?.text())
            assertNull(reading.selectFirst(".doc-data"))
            assertNull(reading.selectFirst(".doc-problems"))
        }
    }

    @Test
    fun `document - an extracted document without a field says no data was read`() {
        doReturn(document.copy(fields = emptyList())).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
        val reading = page.selectFirst("[data-document-reading]")!!

        assertEquals(
            "Aucune donnée lue : vérifiez la pièce, qui reste consultable.",
            reading.selectFirst("[data-reading-empty]")!!.text().replace('\u00A0', ' '),
        )
        assertNull(reading.selectFirst(".doc-data"))
        assertEquals("Analysé", page.selectFirst("[data-document-status]")?.text()?.replace("Statut : ", ""))
    }

    @Test
    fun `document - a failed reading shows one instruction per code`() {
        doReturn(
            document.copy(
                status = DocumentStatus.FAILED,
                fields = emptyList(),
                problemCodes = listOf("DOCUMENT_INVALID"),
            ),
        ).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val reading = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-document-reading]")!!

        assertEquals("Ce document n'a pas pu être vérifié", reading.selectFirst(".alert__title")?.text())
        assertEquals(
            listOf(
                "Le document n'a pas pu être vérifié. Vérifiez qu'il s'agit bien d'une pièce authentique, lisible et " +
                    "complète : remplacez ses pages par des photos plus nettes, droites et sans reflet, ou supprimez-le et " +
                    "ajoutez-le de nouveau.",
            ),
            reading.select(".doc-problems li").map { it.text() },
        )
        assertNull(reading.selectFirst(".doc-data"))
    }

    @Test
    fun `document - an unreadable document keeps its reading instruction under the same heading`() {
        doReturn(
            document.copy(
                status = DocumentStatus.FAILED,
                fields = emptyList(),
                problemCodes = listOf("DOCUMENT_UNREADABLE"),
            ),
        ).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val reading = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-document-reading]")!!

        assertEquals("Ce document n'a pas pu être vérifié", reading.selectFirst(".alert__title")?.text())
        assertEquals(
            listOf(
                "Le document n'a pas pu être lu. Remplacez ses pages par des photos plus nettes, droites et sans " +
                    "reflet, ou supprimez-le et ajoutez-le de nouveau.",
            ),
            reading.select(".doc-problems li").map { it.text() },
        )
    }

    @Test
    fun `document - DOCUMENT_EXPIRED is the notice, never an instruction`() {
        doReturn(
            document.copy(
                problemCodes = listOf("DOCUMENT_EXPIRED"),
                expiresAt = LocalDate.of(2025, 1, 12),
            ),
        ).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val reading = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-document-reading]")!!

        assertNull(reading.selectFirst(".doc-problems"))
        assertNotNull(reading.selectFirst("[data-reading-expired]"))
    }

    @Test
    fun `document - an expired piece shows the notice and its way out`() {
        doReturn(document.copy(problemCodes = listOf("DOCUMENT_EXPIRED"), expiresAt = LocalDate.of(2025, 1, 12)))
            .whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
        val notice = page.selectFirst("[data-reading-expired]")!!

        assertEquals("Pièce expirée le 12 janv. 2025", notice.selectFirst("[data-expired-title]")?.text())
        assertEquals(
            "Remplacez ses pages par celles d'une pièce valide, ou supprimez-la.",
            notice.selectFirst("[data-expired-action]")?.text(),
        )
        assertNull(notice.selectFirst("[data-expired-when]"))
        // The status pill stays Analysé: an expiry is not a status
        assertEquals("Analysé", page.selectFirst("[data-document-status]")?.text()?.replace("Statut : ", ""))
    }

    @Test
    fun `document - an expired piece reads the same whether it was already expired or not`() {
        doReturn(document.copy(expiresAt = LocalDate.of(2025, 1, 12))).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val notice = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-reading-expired]")!!

        assertEquals(
            "Remplacez ses pages par celles d'une pièce valide, ou supprimez-la.",
            notice.selectFirst("[data-expired-action]")?.text(),
        )
        assertNull(notice.selectFirst("[data-expired-when]"))
    }

    @Test
    fun `document - no notice when the piece is valid or has no expiry`() {
        for (expiresAt in listOf(LocalDate.of(2026, 11, 26), LocalDate.of(2026, 12, 1), null)) {
            doReturn(document.copy(expiresAt = expiresAt)).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

            val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

            assertNull(page.selectFirst("[data-reading-expired]"), "$expiresAt")
        }
    }

    @Test
    fun `document - a cancelled mandate keeps the notice readable, without a way out`() {
        doReturn(mandate.copy(status = MandateStatus.CANCELLED)).whenever(mandateClient).get(MANDATE_ID)
        doReturn(document.copy(fields = landTitleFields, expiresAt = LocalDate.of(2025, 1, 12)))
            .whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        assertEquals(
            "Mandat annulé : cette pièce reste consultable telle quelle.",
            page.selectFirst("[data-expired-action]")?.text(),
        )
        assertEquals(7, page.select(".doc-data .review__item").size)
        assertTrue(page.select(".doc-page details").isEmpty())
        assertNull(page.selectFirst("[data-document-manage]"))
    }

    @Test
    fun `AC2 - the document sections are section blocks in section lists`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        val reading = page.selectFirst("[data-document-reading]")!!
        val pages = page.selectFirst(".doc-pages-section")!!
        assertTrue(reading.hasClass("section"))
        assertTrue(pages.hasClass("section"))
        assertEquals(reading.parent(), pages.parent())
        assertTrue(reading.parent()!!.hasClass("section-list"))
        val delete = page.selectFirst("[data-document-delete-section]")!!
        assertTrue(delete.hasClass("section"))
        assertEquals("section-list", delete.parent()?.className())
        assertTrue(page.select(".home-section").isEmpty())
    }

    private fun conflict(): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction {
            com.wutsi.ndopify.error.dto.ErrorResponse(
                com.wutsi.ndopify.error.dto.Error(code = com.wutsi.ndopify.error.dto.ErrorCode.MANDATE_DOCUMENT_VERSION_CONFLICT),
            )
        }
        return ex
    }

    @Test
    fun `document - read-only on a closed mandate`() {
        doReturn(mandate.copy(status = MandateStatus.CANCELLED)).whenever(mandateClient).get(MANDATE_ID)

        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        assertNotNull(page.selectFirst("[data-document-readonly]"))
        assertEquals(2, page.select("a.doc-page__view").size)
        assertTrue(page.select(".doc-page details").isEmpty())
        assertNull(page.selectFirst("[data-document-manage]"))
        assertNull(page.selectFirst("section[data-document-delete-section]"))
        assertTrue(page.select("[data-document] form").isEmpty())
    }
}
