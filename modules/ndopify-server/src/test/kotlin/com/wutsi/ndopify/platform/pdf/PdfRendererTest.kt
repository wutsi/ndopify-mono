package com.wutsi.ndopify.platform.pdf

import com.sun.net.httpserver.HttpServer
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfRendererTest {
    private val renderer = PdfRenderer()

    // On one line: a hash may be wrapped
    private fun text(pdf: ByteArray): String = Loader.loadPDF(pdf).use { doc -> PDFTextStripper().getText(doc) }
        .replace("\r", "")
        .replace("\n", "")

    @Test
    fun `render prints the body`() {
        val pdf = renderer.render("<p>Article 1</p>")

        assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))
        assertTrue(text(pdf).contains("Article 1"))
    }

    @Test
    fun `render prints an A4 page`() {
        val (width, height) = Loader.loadPDF(renderer.render("<p>Article 1</p>")).use { doc ->
            val box = doc.getPage(0).mediaBox
            box.width.toDouble() to box.height.toDouble()
        }

        // A4 in points: 210 x 297 mm
        assertEquals(595.28, width, 0.5)
        assertEquals(841.89, height, 0.5)
    }

    @Test
    fun `body drops scripts, comments and the mail chrome`() {
        val body = renderer.body(
            """<html><body><div class="body" style="background-color: #dbeafe">
                <div class="main-content" style="background-image: url(bg.png)">
                <script>alert(1)</script><!--[if mso]>cond<![endif]--><p>Article 1</p>
                </div></div></body></html>""",
        )

        assertTrue(body.contains("Article 1"))
        assertFalse(body.contains("<script"), "no script")
        assertFalse(body.contains("<!--"), "no comment")
        assertFalse(body.contains("background"), "no mail chrome style")
    }

    @Test
    fun `render embeds the DejaVu fonts`() {
        val text = text(renderer.render("<p>Ŋgɛssi</p><p>1 000 FCFA</p>"))

        assertTrue(text.contains("Ŋgɛssi"))
        assertTrue(text.contains("000 FCFA"))
    }

    @Test
    fun `render fetches nothing`() {
        // A fetch has no timeout and rendering runs on the e-mails' executor: remote images and stylesheets are
        // left out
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
                """<link rel="stylesheet" href="$base/style.css"/>
                    <p style="background-image: url('$base/bg.png')">Article 1</p><img src="$base/logo.png"/>""",
            )

            assertTrue(text(pdf).contains("Article 1"))
            assertEquals(0, requests.get())
        } finally {
            server.stop(0)
        }
    }
}
