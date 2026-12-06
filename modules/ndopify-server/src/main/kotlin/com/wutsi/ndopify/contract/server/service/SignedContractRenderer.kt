package com.wutsi.ndopify.contract.server.service

import com.github.mustachejava.MustacheFactory
import com.wutsi.ndopify.platform.pdf.PdfRenderer
import com.wutsi.ndopify.platform.qrcode.QrCodes
import org.springframework.stereotype.Component
import java.io.InputStreamReader
import java.io.StringWriter
import java.util.Base64

/** A signature, as printed in the signed contract. */
data class SignatureBlock(
    val legalName: String,
    val signedAt: String, // Already formatted by TenantFormatter
    val signatureHash: String,
    val qrCodePng: ByteArray,
)

/**
 * Renders the signed PDF of a contract: the `<body>` of its HTML content (its `<head>` is dropped), followed by a
 * *Signatures* section, one block per signature (`/contract/signatures.html`). The page itself (A4, embedded
 * DejaVu fonts, nothing fetched) is [PdfRenderer]'s; this renderer only adds the signatures and their CSS.
 */
@Component
class SignedContractRenderer(
    private val mustache: MustacheFactory,
    private val pdf: PdfRenderer,
) {
    companion object {
        private const val CSS = """
            .signatures { margin-top: 24px; }
            .signature { width: 100%; page-break-inside: avoid; border-top: 1px solid #cccccc; padding: 8px 0; }
            .signature__qr { width: 110px; vertical-align: top; }
            .signature__hash { font-family: 'DejaVu Sans Mono' !important; font-size: 8pt; word-wrap: break-word; }
            .signature__hint { font-size: 8pt; color: #555555; }
        """
    }

    fun qrCode(url: String): ByteArray = QrCodes.png(url)

    /** Returns the PDF's bytes. */
    fun render(contentHtml: String, signatures: List<SignatureBlock>): ByteArray =
        pdf.render(pdf.body(contentHtml) + signaturesHtml(signatures), CSS)

    private fun signaturesHtml(signatures: List<SignatureBlock>): String {
        val context = mapOf(
            "signatures" to signatures.map { signature ->
                mapOf(
                    "legalName" to signature.legalName,
                    "signedAt" to signature.signedAt,
                    "signatureHash" to signature.signatureHash,
                    "qrCodeDataUri" to "data:image/png;base64," +
                        Base64.getEncoder().encodeToString(signature.qrCodePng),
                )
            },
        )
        val template = javaClass.getResourceAsStream("/contract/signatures.html")!!
        val writer = StringWriter()
        InputStreamReader(template, Charsets.UTF_8).use { reader ->
            mustache.compile(reader, "signatures").execute(writer, context)
        }
        return writer.toString()
    }
}
