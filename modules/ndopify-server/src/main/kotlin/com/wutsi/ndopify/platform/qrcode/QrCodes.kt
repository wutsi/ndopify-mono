package com.wutsi.ndopify.platform.qrcode

import qrcode.QRCode

/**
 * The QR codes the server prints or stores: a signed contract's signature blocks and an offer's buyer signature, each
 * opening its public check page on the e-signature portal.
 */
object QrCodes {
    /** The PNG of [url]: solid squares of 8 px, without spacing between them, easier to scan. */
    fun png(url: String): ByteArray = QRCode.ofSquares().withSize(8).withInnerSpacing(0).build(url).renderToBytes()
}
