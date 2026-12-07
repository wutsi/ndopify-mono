package com.wutsi.ndopify.offer.server.service

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.sun.net.httpserver.HttpServer
import com.wutsi.ndopify.platform.pdf.PdfRenderer
import com.wutsi.ndopify.platform.qrcode.QrCodes
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.apache.pdfbox.text.PDFTextStripper
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfferFinalPdfRendererTest {
    private val renderer = OfferFinalPdfRenderer(DefaultMustacheFactory(ClasspathResolver()), PdfRenderer())

    private val buyerHash = "b".repeat(64)
    private val ownerHash = "a".repeat(64)
    private val qrDataUri = "data:image/png;base64," +
        Base64.getEncoder().encodeToString(QrCodes.png("https://esign.test/verify/offers/12/" + ownerHash))

    private fun buyerSignature(hash: String? = buyerHash, qrCodeDataUri: String? = qrDataUri) = OfferFinalPdfSignature(
        label = "Accord de l'acheteur",
        legalName = "Sandrine Eboa",
        decision = null,
        reason = null,
        comment = null,
        decidedAt = "10/12/2026 à 14:32",
        method = "Signé électroniquement depuis le lien reçu par e-mail, après vérification par code.",
        hash = hash,
        relayed = false,
        qrCodeDataUri = qrCodeDataUri,
    )

    private fun ownerSignature(
        decision: String? = "Approuvée",
        reason: String? = null,
        comment: String? = null,
        method: String = "Signée électroniquement depuis le lien reçu par e-mail, après vérification par code.",
        hash: String? = ownerHash,
        relayed: Boolean = false,
        qrCodeDataUri: String? = qrDataUri,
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
        qrCodeDataUri = qrCodeDataUri,
    )

    private fun view(
        title: String = "Offre de location — décision du propriétaire",
        listingType: String = "Location",
        parties: List<OfferFinalPdfParty> = listOf(
            OfferFinalPdfParty("Acheteur", "Sandrine Eboa", "buyer@example.com"),
            OfferFinalPdfParty("Propriétaire", "Proprietaire Secret", "owner@example.com"),
        ),
        property: List<OfferFinalPdfRow> = listOf(
            OfferFinalPdfRow("Annonce", "n° 101"),
            OfferFinalPdfRow("Titre", "Appartement meublé"),
            OfferFinalPdfRow("Adresse", "Bonapriso, Douala — près de Derrière la pharmacie"),
            OfferFinalPdfRow("Loyer demandé", "250 000 FCFA / mois"),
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
        parties = parties,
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

    private fun images(pdf: ByteArray): Int = Loader.loadPDF(pdf).use { doc ->
        doc.pages.sumOf { page ->
            page.resources.xObjectNames.count { name ->
                val xobject = page.resources.getXObject(name)
                xobject is PDImageXObject && xobject.softMask == null
            }
        }
    }

    @Test
    fun `the approved copy prints the parties, property, terms and both QR codes`() {
        val pdf = renderer.render(view())
        val text = text(pdf)

        assertTrue(text.contains("Parties"))
        assertTrue(text.contains("Acheteur"))
        assertTrue(text.contains("Sandrine Eboa"))
        assertTrue(text.contains("buyer@example.com"))
        assertTrue(text.contains("Propriétaire"))
        assertTrue(text.contains("Proprietaire Secret"))
        assertTrue(text.contains("owner@example.com"))
        assertTrue(text.contains("Propriété"))
        assertTrue(text.contains("Annonce"))
        assertTrue(text.contains("n° 101"))
        assertTrue(text.contains("Titre"))
        assertTrue(text.contains("Adresse"))
        assertTrue(text.contains("Bonapriso, Douala — près de Derrière la pharmacie"))
        assertTrue(text.contains("Loyer demandé"))
        assertTrue(text.contains("250 000 FCFA / mois"))
        assertTrue(text.contains("Loyer mensuel"))
        assertTrue(text.contains("235 000 FCFA / mois"))
        assertTrue(text.contains("Signatures"))
        assertFalse(text.contains("Signatures et preuves"))
        assertTrue(text.contains("Ndopify"))
        assertTrue(text.contains("Offre n° OFF-2026-000042"))
        assertTrue(text.contains("Location"))
        assertTrue(text.contains("Bulletin de paie"))
        assertTrue(text.contains("Salaire net : 450 000 FCFA"))
        assertTrue(text.contains(buyerHash))
        assertTrue(text.contains(ownerHash))
        assertTrue(text.contains("ni un contrat de vente"))
        assertEquals(2, images(pdf))
    }

    @Test
    fun `the refused copy prints the reason and only the buyer's QR`() {
        val pdf = renderer.render(
            view(
                owner = ownerSignature(
                    decision = "Refusée",
                    reason = "Conditions",
                    comment = "Je veux un bail de 2 ans minimum.",
                    qrCodeDataUri = null,
                    hash = null,
                ),
            ),
        )
        val text = text(pdf)

        assertTrue(text.contains("Refusée"))
        assertTrue(text.contains("Conditions"))
        assertTrue(text.contains("Je veux un bail de 2 ans minimum."))
        assertEquals(1, images(pdf))
    }

    @Test
    fun `a relayed refusal names the owner and prints no owner QR nor agent name`() {
        val pdf = renderer.render(
            view(
                owner = ownerSignature(
                    decision = "Refusée",
                    reason = "Prix",
                    method = "Refus déclaré par l'agent du bien, pour le compte du propriétaire.",
                    qrCodeDataUri = null,
                    hash = null,
                    relayed = true,
                ),
            ),
        )
        val text = text(pdf)

        assertTrue(text.contains("Proprietaire Secret"))
        assertTrue(text.contains("owner@example.com"))
        assertTrue(text.contains("Refus déclaré par l'agent du bien, pour le compte du propriétaire."))
        assertFalse(text.contains("Kim Possible"))
        assertEquals(1, images(pdf))
    }

    @Test
    fun `a sale's copy prints the asking price and the offer's price`() {
        val text = text(
            renderer.render(
                view(
                    title = "Offre de vente — décision du propriétaire",
                    listingType = "Vente",
                    property = listOf(OfferFinalPdfRow("Prix demandé", "250 000 FCFA")),
                    terms = listOf(OfferFinalPdfRow("Prix", "235 000 FCFA")),
                ),
            ),
        )

        assertTrue(text.contains("Prix demandé"))
        assertTrue(text.contains("250 000 FCFA"))
        assertTrue(text.contains("Prix"))
        assertTrue(text.contains("235 000 FCFA"))
        assertFalse(text.contains("Loyer mensuel"))
    }

    @Test
    fun `the parties' e-mails print and no other contact or evidence does`() {
        val text = text(renderer.render(view()))

        assertTrue(text.contains("buyer@example.com"))
        assertTrue(text.contains("owner@example.com"))
        assertFalse(text.contains("192.168.1.10"))
        assertFalse(text.contains("Mozilla"))
        assertFalse(text.contains("0123456789abcdef"))
        assertFalse(text.contains("+237"))
        assertFalse(text.contains("BP 123"))
    }

    @Test
    fun `the QR codes are embedded and nothing is fetched`() {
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
            assertEquals(2, images(pdf))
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

    private fun rendered(view: OfferFinalPdfView): String = text(renderer.render(view))
}
