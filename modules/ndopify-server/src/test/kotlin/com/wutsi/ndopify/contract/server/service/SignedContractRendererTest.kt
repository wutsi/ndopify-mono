package com.wutsi.ndopify.contract.server.service

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.sun.net.httpserver.HttpServer
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import com.wutsi.ndopify.platform.pdf.PdfRenderer
import dev.jcputney.mjml.MjmlRenderer
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SignedContractRendererTest {
    private val renderer = SignedContractRenderer(DefaultMustacheFactory(ClasspathResolver()), PdfRenderer())

    private val contractResolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    // The real mandate template with the mail pipeline's CSS inlined: the signed PDF's actual input
    private fun mandateContract(comments: String? = null): String =
        contractResolver.resolve(
            "/mandate/contract/search.mjml",
            mapOf(
                "contract_number" to "MNDT-2026-000001",
                "contract_date" to "17/10/2026",
                "duration_months" to "6",
                "client_name" to "Ray Sponsible",
                "tenant_name" to "Ndopify",
                "property_type" to "Appartement",
                "city" to "Yaoundé",
                "budget" to "150 000 XAF / mois",
                "has_contact" to (comments != null),
                "comments" to comments,
            ),
        )

    private val qrCode = renderer.qrCode("https://sign.ndopify.com/verify/c-1/" + "a".repeat(64))

    private fun block(legalName: String, hash: Char) = SignatureBlock(
        legalName = legalName,
        signedAt = "18 octobre 2026 à 14:32",
        signatureHash = hash.toString().repeat(64),
        qrCodePng = qrCode,
    )

    // On one line: a hash may be wrapped
    private fun text(pdf: ByteArray): String = Loader.loadPDF(pdf).use { doc -> PDFTextStripper().getText(doc) }
        .replace("\r", "")
        .replace("\n", "")

    @Test
    fun `render keeps the body and drops the head`() {
        val pdf = renderer.render(
            "<html><head><title>SECRET-TITLE</title></head><body><p>Article 1</p></body></html>",
            listOf(block("Ray Sponsible", 'a')),
        )

        assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))
        val text = text(pdf)
        assertTrue(text.contains("Article 1"))
        assertFalse(text.contains("SECRET-TITLE"))
    }

    @Test
    fun `render adds one block per signature`() {
        val text = text(
            renderer.render(
                "<html><body><p>Article 1</p></body></html>",
                listOf(block("Ray Sponsible", 'a'), block("John Smith", 'b')),
            )
        )

        assertTrue(text.contains("Signatures"))
        assertTrue(text.contains("Ray Sponsible"))
        assertTrue(text.contains("John Smith"))
        assertTrue(text.contains("18 octobre 2026 à 14:32"))
        assertTrue(text.contains("a".repeat(64)))
        assertTrue(text.contains("b".repeat(64)))
        assertTrue(text.contains("Scannez le QR code pour vérifier cette signature."))
    }

    @Test
    fun `render embeds the QR codes`() {
        val pdf = renderer.render(
            "<html><body><p>Article 1</p></body></html>",
            listOf(block("Ray Sponsible", 'a'), block("John Smith", 'b')),
        )

        val images = Loader.loadPDF(pdf).use { doc ->
            doc.pages.sumOf { page ->
                page.resources.xObjectNames.count { name -> page.resources.isImageXObject(name) }
            }
        }
        assertEquals(2, images)
    }

    @Test
    fun `render fetches nothing`() {
        // The content's images and stylesheets (ex: the tenant's logo) would be fetched without timeout, on the
        // executor of the e-mails: they're left out
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests.incrementAndGet()
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val pdf = renderer.render(
                """<html><body><link rel="stylesheet" href="$base/style.css"/>
                    <p style="background-image: url('$base/bg.png')">Article 1</p><img src="$base/logo.png"/></body></html>""",
                listOf(block("Ray Sponsible", 'a')),
            )

            assertTrue(text(pdf).contains("Article 1"))
            assertEquals(0, requests.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `render escapes the legal name`() {
        val text = text(renderer.render("<html><body></body></html>", listOf(block("<b>Ray</b> & Co", 'a'))))

        assertTrue(text.contains("<b>Ray</b> & Co"))
    }

    @Test
    fun `renders non-latin1 characters`() {
        val text = text(
            renderer.render(
                "<html><body><p>Fait à Yaoundé</p></body></html>",
                listOf(block("Ŋgo Ɛkwa", 'a').copy(signedAt = "18 octobre 2026 à 14 h 32")),
            )
        )

        assertTrue(text.contains("Ŋgo Ɛkwa"))
        assertTrue(text.contains("Fait à Yaoundé"))
        assertTrue(text.contains("14 h 32"))
    }

    @Test
    fun `render prints every contract page on a white page`() {
        // A long contact comment makes the contract span several pages
        val pdf = renderer.render(
            mandateContract("Le mandant souhaite un bien calme et lumineux. ".repeat(300)),
            listOf(block("Ray Sponsible", 'a')),
        )

        Loader.loadPDF(pdf).use { doc ->
            assertTrue(doc.numberOfPages > 1)
            val pdfRenderer = PDFRenderer(doc)
            (0 until doc.numberOfPages).forEach { page ->
                val image = pdfRenderer.renderImageWithDPI(page, 72f)
                val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
                assertEquals(
                    0,
                    pixels.count { rgb -> (rgb and 0xFFFFFF) == 0xDBEAFE },
                    "page ${page + 1} still carries the mail's blue background",
                )
            }
        }
    }

    @Test
    fun `renders the mandate contract template`() {
        val html = mandateContract()

        val pdf = renderer.render(html, listOf(block("Ray Sponsible", 'a')))
        val text = text(pdf)

        assertTrue(text.contains("MNDT-2026-000001"))
        // On the first page: MJML's inline-block column must not be pushed to the next page whole
        val firstPage = Loader.loadPDF(pdf).use { doc -> PDFTextStripper().apply { endPage = 1 }.getText(doc) }
        assertTrue(firstPage.contains("MNDT-2026-000001"))
        assertTrue(text.contains("a".repeat(64)))
    }

    @Test
    fun `qrCode is a PNG`() {
        assertContentEquals(
            byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            qrCode.copyOfRange(0, 8),
        )
    }
}
