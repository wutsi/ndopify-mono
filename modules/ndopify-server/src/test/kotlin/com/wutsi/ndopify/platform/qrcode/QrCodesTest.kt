package com.wutsi.ndopify.platform.qrcode

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class QrCodesTest {
    private val url = "https://sign.ndopify.com/verify/offers/5001/" + "a".repeat(64)

    @Test
    fun `renders a square PNG`() {
        val png = QrCodes.png(url)

        // The PNG signature, then an image that decodes
        assertContentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47), png.copyOfRange(0, 4))
        val image = assertNotNull(ImageIO.read(ByteArrayInputStream(png)))
        assertEquals(image.width, image.height)
        assertEquals(0, image.width % 8) // 8 px per square, no spacing
    }

    @Test
    fun `the same URL renders the same code`() {
        assertContentEquals(QrCodes.png(url), QrCodes.png(url))
    }

    @Test
    fun `a longer URL needs more squares`() {
        val short = ImageIO.read(ByteArrayInputStream(QrCodes.png("https://a.b/c")))
        val long = ImageIO.read(ByteArrayInputStream(QrCodes.png(url + "?" + "x".repeat(200))))

        assertTrue(long.width > short.width)
    }
}
