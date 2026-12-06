package com.wutsi.ndopify.offer.server.service

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.sun.net.httpserver.HttpServer
import com.wutsi.ndopify.platform.pdf.PdfRenderer
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfferFinalPdfRendererTest {
    private val renderer = OfferFinalPdfRenderer(DefaultMustacheFactory(ClasspathResolver()), PdfRenderer())

    private val buyerHash = "b".repeat(64)
    private val ownerHash = "a".repeat(64)

    private fun buyerSignature(hash: String? = buyerHash) = OfferFinalPdfSignature(
        label = "Accord de l'acheteur",
        legalName = "Sandrine Eboa",
        decision = null,
        reason = null,
        comment = null,
        decidedAt = "10/12/2026 à 14:32",
        method = "Signé électroniquement depuis le lien reçu par e-mail, après vérification par code.",
        hash = hash,
        relayed = false,
        qrCodeDataUri = null,
    )

    private fun ownerSignature(
        decision: String? = "Approuvée",
        reason: String? = null,
        comment: String? = null,
        method: String = "Signée électroniquement depuis le lien reçu par e-mail, après vérification par code.",
        hash: String? = ownerHash,
        relayed: Boolean = false,
    ) = OfferFinalPdfSignature(
        label = "Décision du propriétaire",
        legalName = null,
        decision = decision,
        reason = reason,
        comment = comment,
        decidedAt = "13/12/2026 à 09:18",
        method = method,
        hash = hash,
        relayed = relayed,
        qrCodeDataUri = null,
    )

    private fun view(
        title: String = "Offre de location — décision du propriétaire",
        listingType: String = "Location",
        property: List<OfferFinalPdfRow> = listOf(
            OfferFinalPdfRow("Annonce", "n° 101"),
            OfferFinalPdfRow("Titre", "Appartement meublé"),
        ),
        terms: List<OfferFinalPdfRow> = listOf(
            OfferFinalPdfRow("Loyer mensuel", "235 000 FCFA / mois"),
            OfferFinalPdfRow("Avance", "3 mois"),
        ),
        documents: List<OfferFinalPdfDocument> = listOf(
            OfferFinalPdfDocument(
                type = "Bulletin de paie",
                title = null,
                figures = listOf("Salaire net : 450 000 FCFA"),
            ),
        ),
        hasDocuments: Boolean = true,
        owner: OfferFinalPdfSignature = ownerSignature(),
        disclaimer: String = "Document généré par Ndopify. Une copie est envoyée à chaque client. " +
            "Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location " +
            "ni un contrat de vente.",
    ) = OfferFinalPdfView(
        tenantName = "Ndopify",
        title = title,
        documentDate = "13/12/2026",
        offerNumber = "OFF-2026-000042",
        listingType = listingType,
        parties = listOf(
            OfferFinalPdfParty("Acheteur", "Sandrine Eboa", "buyer@example.com"),
            OfferFinalPdfParty("Propriétaire", "Proprietaire Secret", "owner@example.com"),
        ),
        property = property,
        terms = terms,
        documents = documents,
        hasDocuments = hasDocuments,
        buyerSignature = buyerSignature(),
        ownerSignature = owner,
        disclaimer = disclaimer,
        documentsNote = "Données extraites des documents du mandat. L'original a été présenté en main propre ; " +
            "aucune pièce d'identité n'est incluse.",
    )

    // On one line: a hash may be wrapped
    private fun text(pdf: ByteArray): String = Loader.loadPDF(pdf).use { doc -> PDFTextStripper().getText(doc) }
        .replace("\r", "")
        .replace("\n", "")

    private fun rendered(view: OfferFinalPdfView): String = text(renderer.render(view))

    @Test
    fun `the approved copy prints the property, terms, documents and both signatures`() {
        val text = rendered(view())

        assertTrue(text.contains("Ndopify"))
        assertTrue(text.contains("Offre n° OFF-2026-000042"))
        assertTrue(text.contains("Location"))
        assertTrue(text.contains("Appartement meublé"))
        assertTrue(text.contains("Loyer mensuel"))
        assertTrue(text.contains("235 000 FCFA / mois"))
        assertTrue(text.contains("Bulletin de paie"))
        assertTrue(text.contains("Salaire net : 450 000 FCFA"))
        assertTrue(text.contains("Accord de l'acheteur"))
        assertTrue(text.contains("Sandrine Eboa"))
        assertTrue(text.contains("Décision du propriétaire"))
        assertTrue(text.contains("Approuvée"))
        assertTrue(text.contains(buyerHash))
        assertTrue(text.contains(ownerHash))
        assertTrue(text.contains("ni un contrat de vente"))
    }

    @Test
    fun `the refused copy prints the reason and the comment`() {
        val text = rendered(
            view(
                title = "Offre de location — refus du propriétaire",
                owner = ownerSignature(
                    decision = "Refusée",
                    reason = "Conditions",
                    comment = "Je veux un bail de 2 ans minimum.",
                    method = "Réponse donnée depuis le lien reçu par e-mail, après vérification par code.",
                    hash = null,
                ),
                disclaimer = "Le refus met fin à cette offre ; l'agent de l'acheteur peut en proposer une nouvelle.",
            ),
        )

        assertTrue(text.contains("Refusée"))
        assertTrue(text.contains("Conditions"))
        assertTrue(text.contains("Je veux un bail de 2 ans minimum."))
        assertFalse(text.contains("Approuvée"))
    }

    @Test
    fun `a relayed refusal prints no owner signature nor hash and names no agent`() {
        val text = rendered(
            view(
                owner = ownerSignature(
                    decision = "Refusée",
                    reason = "Prix",
                    method = "Refus déclaré par l'agent du bien, pour le compte du propriétaire.",
                    hash = null,
                    relayed = true,
                ),
            ),
        )

        assertTrue(text.contains("Refus déclaré par l'agent du bien, pour le compte du propriétaire."))
        assertTrue(text.contains(buyerHash))
        assertFalse(text.contains(ownerHash))
        assertFalse(text.contains("Kim Possible"))
    }

    @Test
    fun `a sale's copy prints the price and the arrhes`() {
        val text = rendered(
            view(
                title = "Offre de vente — décision du propriétaire",
                listingType = "Vente",
                terms = listOf(
                    OfferFinalPdfRow("Prix", "235 000 FCFA"),
                    OfferFinalPdfRow("Arrhes", "5 000 000 FCFA"),
                ),
            ),
        )

        assertTrue(text.contains("Offre de vente"))
        assertTrue(text.contains("Prix"))
        assertTrue(text.contains("Arrhes"))
        assertFalse(text.contains("Loyer mensuel"))
    }

    @Test
    fun `no owner identity`() {
        val text = rendered(view())

        assertTrue(text.contains("Sandrine Eboa"))
        assertTrue(text.contains("Le propriétaire du bien (identité non reproduite)"))
        assertFalse(text.contains("Proprietaire Secret"))
    }

    @Test
    fun `no contact, IP, UA or salt`() {
        val text = rendered(view())

        assertFalse(text.contains("owner@example.com"))
        assertFalse(text.contains("buyer@example.com"))
        assertFalse(text.contains("192.168.1.10"))
        assertFalse(text.contains("Mozilla"))
        assertFalse(text.contains("0123456789abcdef"))
    }

    @Test
    fun `no logo and no images`() {
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests.incrementAndGet()
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }
        server.start()
        try {
            val pdf = renderer.render(view())

            val images = Loader.loadPDF(pdf).use { doc ->
                doc.pages.sumOf { page ->
                    page.resources.xObjectNames.count { name -> page.resources.isImageXObject(name) }
                }
            }
            assertEquals(0, images)
            assertEquals(0, requests.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `the full fingerprint prints and wraps`() {
        val text = rendered(view(owner = ownerSignature(hash = "a".repeat(64))))

        assertTrue(text.contains("a".repeat(64)))
    }

    @Test
    fun `a long comment still renders`() {
        val comment = "Je veux un bail de 2 ans minimum. ".repeat(30) // 1 000 characters
        val pdf = renderer.render(
            view(
                owner = ownerSignature(
                    decision = "Refusée",
                    reason = "Conditions",
                    comment = comment,
                    hash = null,
                ),
            ),
        )

        val text = text(pdf)
        assertTrue(text.contains(comment.take(40)))
    }

    @Test
    fun `no documents prints the empty note`() {
        val text = rendered(view(documents = emptyList(), hasDocuments = false))

        assertTrue(text.contains("Aucun document annoncé."))
        assertTrue(text.contains("Données extraites des documents du mandat."))
    }
}
