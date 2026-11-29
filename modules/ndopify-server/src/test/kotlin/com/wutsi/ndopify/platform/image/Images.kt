package com.wutsi.ndopify.platform.image

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Real image bytes for the upload tests: a tiny image whose *data* is small but whose header says what the test needs. */
object Images {
    fun png(width: Int, height: Int): ByteArray = encode("png", width, height)

    fun jpeg(width: Int, height: Int): ByteArray = encode("jpeg", width, height)

    /**
     * A 1x1 PNG whose IHDR declares [width] x [height]: a few bytes on the wire, an image the pixel cap must refuse
     * without allocating [width] x [height] pixels. Tika still types it `image/png` (magic bytes) and ImageIO still
     * reads its dimensions from the header.
     */
    fun headerOnlyPng(width: Int, height: Int): ByteArray {
        val bytes = png(1, 1)
        fun put(offset: Int, value: Int) {
            bytes[offset] = (value ushr 24).toByte()
            bytes[offset + 1] = (value ushr 16).toByte()
            bytes[offset + 2] = (value ushr 8).toByte()
            bytes[offset + 3] = value.toByte()
        }
        put(16, width) // IHDR width: 8 magic bytes, 4 chunk length, 4 chunk type
        put(20, height)
        return bytes
    }

    private fun encode(format: String, width: Int, height: Int): ByteArray {
        val out = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out)
        return out.toByteArray()
    }
}
