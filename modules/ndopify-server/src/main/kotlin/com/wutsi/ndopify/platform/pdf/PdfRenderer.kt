package com.wutsi.ndopify.platform.pdf

import org.jsoup.Jsoup
import org.jsoup.helper.W3CDom
import org.jsoup.nodes.Comment
import org.jsoup.nodes.Document
import org.jsoup.nodes.Node
import org.openpdf.text.pdf.BaseFont
import org.springframework.stereotype.Component
import org.xhtmlrenderer.pdf.ITextOutputDevice
import org.xhtmlrenderer.pdf.ITextRenderer
import org.xhtmlrenderer.pdf.ITextUserAgent
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Renders an HTML body as a PDF page: A4, 15 mm margins, the embedded DejaVu fonts, and nothing fetched
 * ([OfflineUserAgent]). Shared by the signed contract and the offer's final PDF, whose bodies are each rendered
 * against their own CSS.
 */
@Component
class PdfRenderer {
    companion object {
        // Flying Saucer's defaults
        private const val DOTS_PER_POINT = 20f * 4f / 3f
        private const val DOTS_PER_PIXEL = 20

        private val FONTS = listOf("DejaVuSans.ttf", "DejaVuSans-Bold.ttf", "DejaVuSansMono.ttf")
            .map { font -> "pdf/fonts/$font" }

        // !important: wins over the content's inline styles. Its fonts would be the built-in ones, and its MJML
        // columns (inline-block) can't be split across pages: a long one would start on the next page
        private const val PAGE_CSS = """
            @page { size: A4; margin: 15mm; }
            * { font-family: 'DejaVu Sans' !important; }
            .mj-outlook-group-fix { display: block !important; }
        """
    }

    /**
     * The `<body>` of [html], cleaned for print: its scripts and comments (ex: the MSO conditional comments of
     * the MJML output) removed, and the mail pipeline's page chrome (the blue `.body` page and the rounded white
     * `.main-content` card, inline `!important` styles a PDF rule cannot override) dropped, so the document
     * prints on the page's white.
     */
    fun body(html: String): String {
        val source = Jsoup.parse(html)
        source.select("script").remove()
        removeComments(source.body())
        source.select(".body, .main-content").forEach { element -> element.removeAttr("style") }
        source.outputSettings().syntax(Document.OutputSettings.Syntax.xml)
        return source.body().html()
    }

    /**
     * Returns the PDF's bytes: [bodyXhtml] (ex: [body]'s output, plus a caller's own blocks) on an A4 page whose
     * CSS is [PAGE_CSS] then [css].
     */
    fun render(bodyXhtml: String, css: String = ""): ByteArray {
        val doc = Jsoup.parse("<html><head><style>$PAGE_CSS\n$css</style></head><body></body></html>")
        doc.body().append(bodyXhtml)
        doc.outputSettings().syntax(Document.OutputSettings.Syntax.xml)

        val out = ByteArrayOutputStream()
        val device = ITextOutputDevice(DOTS_PER_POINT)
        val renderer = ITextRenderer(device, OfflineUserAgent(device))
        FONTS.forEach { font -> renderer.fontResolver.addFont(font, BaseFont.IDENTITY_H, BaseFont.EMBEDDED) }
        renderer.setDocument(W3CDom().fromJsoup(doc), "")
        renderer.layout()
        renderer.createPDF(out)
        return out.toByteArray()
    }

    private fun removeComments(node: Node) {
        node.childNodes().toList().forEach { child ->
            if (child is Comment) {
                child.remove()
            } else {
                removeComments(child)
            }
        }
    }

    /**
     * Never opens a URL: rendering runs on the executor of the e-mails, and a fetch has no timeout, so a slow host
     * would hold it. Data URIs (the QR codes) don't need any.
     */
    private class OfflineUserAgent(device: ITextOutputDevice) : ITextUserAgent(device, DOTS_PER_PIXEL) {
        // Data URIs, and Flying Saucer's own default stylesheet, read from its jar (jar:nested: in the Spring Boot
        // executable jar): never a remote URL, incl. jar:http
        override fun resolveAndOpenStream(uri: String?): InputStream? =
            if (uri != null && LOCAL.any { prefix -> uri.startsWith(prefix) }) super.resolveAndOpenStream(uri) else null

        companion object {
            private val LOCAL = listOf("data:", "jar:file:", "jar:nested:")
        }
    }
}
