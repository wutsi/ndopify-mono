package com.wutsi.ndopify.platform.image

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImagePixelLimitTest {
    private val limit = ImagePixelLimit(300_000)

    @Test
    fun `dimensions come from the header`() {
        assertEquals(Pair(640, 480), limit.dimensions(Images.png(640, 480)))
        assertEquals(Pair(320, 200), limit.dimensions(Images.jpeg(320, 200)))
    }

    @Test
    fun `the bytes need not carry the pixels`() {
        assertEquals(Pair(100_000, 100_000), limit.dimensions(Images.headerOnlyPng(100_000, 100_000)))
    }

    @Test
    fun `bytes that are not an image have no dimensions`() {
        assertNull(limit.dimensions("not an image".toByteArray()))
    }

    @Test
    fun `within the limit`() {
        assertTrue(limit.isWithinLimit(Images.png(320, 200))) // 64 000 px
    }

    @Test
    fun `over the limit`() {
        assertFalse(limit.isWithinLimit(Images.png(640, 480))) // 307 200 px
        assertFalse(limit.isWithinLimit(Images.headerOnlyPng(100_000, 100_000)))
    }

    @Test
    fun `bytes without a header are left to the type check`() {
        assertTrue(limit.isWithinLimit("not an image".toByteArray()))
    }
}
