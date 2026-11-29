package com.wutsi.ndopify.platform.image

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import javax.imageio.stream.ImageInputStream

/**
 * The pixel budget of an image, read from its header: a few KB declaring 100 000 x 100 000 px is refused before any
 * of its pixels is decoded, so an upload can't turn into hundreds of MB of heap. The cap is
 * `ndopify.image.max-pixels`, the same budget `ImagePreviewService` and `ImageResizer` already enforce.
 */
@Component
class ImagePixelLimit(
    @param:Value("\${ndopify.image.max-pixels}") val maxPixels: Long,
) {
    companion object {
        /** The dimensions live in the header: the bytes are never fully decoded here. */
        private fun dimensions(stream: ImageInputStream?): Pair<Int, Int>? {
            if (stream == null) {
                return null
            }
            try {
                val readers = ImageIO.getImageReaders(stream)
                if (!readers.hasNext()) {
                    return null
                }
                val reader = readers.next()
                try {
                    reader.input = stream
                    return Pair(reader.getWidth(0), reader.getHeight(0))
                } catch (ex: Exception) {
                    return null
                } finally {
                    reader.dispose()
                }
            } finally {
                stream.close()
            }
        }
    }

    /** The image's dimensions, or null when no reader recognizes it or its header can't be read. */
    fun dimensions(bytes: ByteArray): Pair<Int, Int>? =
        ImageIO.createImageInputStream(ByteArrayInputStream(bytes))?.let { dimensions(it) }

    /** The image file's dimensions, or null when no reader recognizes it or its header can't be read. */
    fun dimensions(file: File): Pair<Int, Int>? =
        ImageIO.createImageInputStream(file)?.let { dimensions(it) }

    /** True when the header can't be read: the type check owns those bytes. */
    fun isWithinLimit(bytes: ByteArray): Boolean {
        val dimension = dimensions(bytes) ?: return true
        return dimension.first.toLong() * dimension.second <= maxPixels
    }
}
