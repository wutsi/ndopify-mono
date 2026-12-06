package com.wutsi.ndopify.offer.server.service

import com.github.mustachejava.MustacheFactory
import com.wutsi.ndopify.platform.pdf.PdfRenderer
import org.springframework.stereotype.Component
import java.io.InputStreamReader
import java.io.StringWriter

/**
 * Renders an offer's final PDF from its [OfferFinalPdfView]: `/offer/final.html` (a body-only fragment) with
 * `/offer/final.css`, on [PdfRenderer]'s page (A4, embedded DejaVu fonts, nothing fetched — the tenant's name
 * prints instead of its logo). Mustache escapes every interpolated value.
 */
@Component
class OfferFinalPdfRenderer(
    private val mustache: MustacheFactory,
    private val pdf: PdfRenderer,
) {
    /** Returns the PDF's bytes. */
    fun render(view: OfferFinalPdfView): ByteArray {
        val template = javaClass.getResourceAsStream("/offer/final.html")!!
        val writer = StringWriter()
        InputStreamReader(template, Charsets.UTF_8).use { reader ->
            mustache.compile(reader, "final").execute(writer, view)
        }
        val css = javaClass.getResourceAsStream("/offer/final.css")!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return pdf.render(pdf.body(writer.toString()), css)
    }
}
