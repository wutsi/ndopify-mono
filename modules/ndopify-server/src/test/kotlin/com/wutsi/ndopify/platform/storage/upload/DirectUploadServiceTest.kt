package com.wutsi.ndopify.platform.storage.upload

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.platform.image.ImagePixelLimit
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.StoredObject
import com.wutsi.ndopify.refdata.dto.StorageType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockMultipartFile
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DirectUploadServiceTest {
    private val storage = mock<StorageService>()
    private val service = DirectUploadService(
        StorageServiceProvider(StorageType.S3, storage, storage),
        ImagePixelLimit(300_000),
        600,
    )

    private fun image(format: String): ByteArray {
        val out = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), format, out)
        return out.toByteArray()
    }

    private fun png() = image("png")

    private fun jpeg() = image("jpeg")

    @BeforeEach
    fun setUp() {
        doReturn(null).whenever(storage).presignedUploadUrl(any(), any(), any())
    }

    @Test
    fun `presign - s3`() {
        doReturn(URL("https://s3.example.com/put")).whenever(storage)
            .presignedUploadUrl(any(), eq("image/jpeg"), eq(600))

        val response = service.presign("listings/101/images", "image/jpeg")

        assertEquals("https://s3.example.com/put", response.url)
        assertTrue(response.path!!.matches(Regex("listings/101/images/[0-9a-f-]{36}\\.jpg")), response.path)
    }

    @Test
    fun `presign - local storage returns no url`() {
        val response = service.presign("listings/101/images", "image/png")

        assertNull(response.url)
        assertNull(response.path)
    }

    @Test
    fun `presign - content type with parameters`() {
        service.presign("listings/101/images", "IMAGE/PNG; charset=x")

        verify(storage).presignedUploadUrl(any(), eq("image/png"), eq(600))
    }

    @Test
    fun `presign - not an image`() {
        assertFailsWith<BadRequestException> { service.presign("listings/101/images", "application/pdf") }
        verify(storage, never()).presignedUploadUrl(any(), any(), any())
    }

    @Test
    fun `verify - returns the detected type`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn(StoredObject("image/png", 3)).whenever(storage).metadata(path)
        doReturn(png()).whenever(storage).readPrefix(path, DirectUploadService.MAX_BYTES.toInt())

        assertEquals("image/png", service.verify(path, "listings/101/images"))
    }

    @Test
    fun `verify - path outside the prefix`() {
        val path = "listings/102/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"

        assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }
        verify(storage, never()).metadata(any())
        verify(storage, never()).delete(any())
    }

    @Test
    fun `verify - traversal`() {
        val path = "listings/101/images/../../kyc/1/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"

        assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }
        verify(storage, never()).metadata(any())
        verify(storage, never()).delete(any())
    }

    @Test
    fun `verify - object missing`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn(null).whenever(storage).metadata(path)

        assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }
        verify(storage, never()).delete(any())
    }

    @Test
    fun `verify - too large`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn(StoredObject("image/png", DirectUploadService.MAX_BYTES + 1)).whenever(storage).metadata(path)

        assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }
        verify(storage).delete(path)
    }

    @Test
    fun `verify - bytes are not an image`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn(StoredObject("text/plain", 13)).whenever(storage).metadata(path)
        doReturn("not an image".toByteArray()).whenever(storage).readPrefix(path, DirectUploadService.MAX_BYTES.toInt())

        assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }
        verify(storage).delete(path)
    }

    @Test
    fun `verify - extension does not match the bytes`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn(StoredObject("image/jpeg", 3)).whenever(storage).metadata(path)
        doReturn(jpeg()).whenever(storage).readPrefix(path, DirectUploadService.MAX_BYTES.toInt())

        assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }
        verify(storage).delete(path)
    }

    @Test
    fun `check - returns the detected type`() {
        assertEquals("image/png", service.check(MockMultipartFile("page.png", "page.png", "image/png", png())))
    }

    @Test
    fun `check - too large`() {
        val file = MockMultipartFile(
            "page.png",
            "page.png",
            "image/png",
            ByteArray((DirectUploadService.MAX_BYTES + 1).toInt()),
        )

        val exception = assertFailsWith<BadRequestException> { service.check(file) }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
        assertEquals("file", exception.error.parameter?.name)
    }

    @Test
    fun `check - not an image`() {
        val file = MockMultipartFile("note.txt", "note.txt", "text/plain", "not an image".toByteArray())

        val exception = assertFailsWith<BadRequestException> { service.check(file) }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
        assertEquals("file", exception.error.parameter?.name)
    }

    @Test
    fun `check - over the pixel cap`() {
        val file = MockMultipartFile("page.png", "page.png", "image/png", Images.headerOnlyPng(100_000, 100_000))

        val exception = assertFailsWith<BadRequestException> { service.check(file) }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
        assertEquals("file", exception.error.parameter?.name)
        assertTrue(exception.error.message!!.contains("300000"), exception.error.message)
    }

    @Test
    fun `AC2 - check accepts valid JPEG, PNG and WEBP bytes within the size and pixel limits`() {
        val png = png()
        val jpeg = jpeg()
        val webp = javaClass.getResourceAsStream("/files/identity/cm/passport.webp")!!.readBytes()

        assertEquals("image/png", service.check(png))
        assertEquals("image/jpeg", service.check(jpeg))
        assertEquals("image/webp", service.check(webp))
        assertEquals("image/png", service.check(png, png.size.toLong()))
        assertEquals("image/jpeg", service.check(jpeg, DirectUploadService.MAX_BYTES))
    }

    @Test
    fun `AC3 - check refuses bytes over 5 MB, non-images and over-limit pixels without trusting a declared type`() {
        val declaredOversize = assertFailsWith<BadRequestException> {
            service.check(png(), DirectUploadService.MAX_BYTES + 1)
        }
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, declaredOversize.error.code)
        assertEquals("file", declaredOversize.error.parameter?.name)
        assertTrue(declaredOversize.error.message!!.contains("larger than 5 MB"), declaredOversize.error.message)

        val bytesOversize = assertFailsWith<BadRequestException> {
            service.check(ByteArray((DirectUploadService.MAX_BYTES + 1).toInt()))
        }
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, bytesOversize.error.code)
        assertEquals("file", bytesOversize.error.parameter?.name)
        assertTrue(bytesOversize.error.message!!.contains("larger than 5 MB"), bytesOversize.error.message)

        val notImage = assertFailsWith<BadRequestException> { service.check("%PDF-1.7 not an image".toByteArray()) }
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, notImage.error.code)
        assertEquals("file", notImage.error.parameter?.name)
        assertTrue(notImage.error.message!!.contains("not a JPEG, PNG or WEBP"), notImage.error.message)

        val pixels = assertFailsWith<BadRequestException> {
            service.check(Images.headerOnlyPng(100_000, 100_000))
        }
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, pixels.error.code)
        assertEquals("file", pixels.error.parameter?.name)
        assertTrue(pixels.error.message!!.contains("300000"), pixels.error.message)
    }

    @Test
    fun `verify - over the pixel cap`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn(StoredObject("image/png", 71)).whenever(storage).metadata(path)
        doReturn(Images.headerOnlyPng(100_000, 100_000))
            .whenever(storage).readPrefix(path, DirectUploadService.MAX_BYTES.toInt())

        val exception = assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
        assertEquals("path", exception.error.parameter?.name)
        verify(storage).delete(path)
    }
}
