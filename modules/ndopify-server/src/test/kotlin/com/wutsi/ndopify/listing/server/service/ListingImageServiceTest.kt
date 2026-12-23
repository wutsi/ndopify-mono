package com.wutsi.ndopify.listing.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.clearInvocations
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.common.dto.PresignUploadResponse
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.dao.ListingImageRepository
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ImageKind
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.domain.ListingImageEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.TransactionTemplate
import java.io.InputStream
import java.net.URL
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import java.util.Optional
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingImageServiceTest {
    private val dao = mock<ListingImageRepository>()
    private val listingDao = mock<ListingRepository>()
    private val listingService = mock<ListingService>()
    private val accessService = mock<ListingAccessService>()
    private val storageProvider = mock<StorageServiceProvider>()
    private val storage = mock<StorageService>()
    private val directUpload = mock<DirectUploadService>()
    private val tx = TransactionTemplate(
        mock<PlatformTransactionManager> {
            on { getTransaction(any()) } doReturn mock<TransactionStatus>()
        },
    )
    private val service = ListingImageService(
        dao,
        listingDao,
        listingService,
        accessService,
        storageProvider,
        directUpload,
        tx,
        CLOCK,
    )

    private val hero = ListingImageEntity(id = 7L, listingId = 101L, status = ImageStatus.VERIFIED)
    private val oldest = ListingImageEntity(id = 3L, listingId = 101L, status = ImageStatus.VERIFIED)
    private val listing = ListingEntity(id = 101L, heroImageId = 7L)

    companion object {
        private const val PREFIX = "listings/101/images"
        private val CLOCK: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
        private val NOW: Date = Date(CLOCK.millis())
    }

    @BeforeTest
    fun setUp() {
        doReturn(hero).whenever(dao).findByIdAndListingId(7L, 101L)
        doReturn(listOf(oldest, hero)).whenever(dao)
            .findByListingIdAndStatusInOrderById(101L, listOf(ImageStatus.VERIFIED))
        doReturn(listing).whenever(listingService).findById(101L)
        doReturn(null).whenever(dao).findByPath(any())
        doReturn(storage).whenever(storageProvider).get()
    }

    @Test
    fun `cover - the hero image`() {
        assertEquals(hero, service.cover(listing))
    }

    @Test
    fun `cover - no hero, the oldest verified photo`() {
        assertEquals(oldest, service.cover(listing.copy(heroImageId = null)))
    }

    @Test
    fun `cover - hero not verified, the oldest verified photo`() {
        doReturn(hero.copy(status = ImageStatus.REJECTED)).whenever(dao).findByIdAndListingId(7L, 101L)

        assertEquals(oldest, service.cover(listing))
    }

    @Test
    fun `cover - no verified photo`() {
        doReturn(emptyList<ListingImageEntity>()).whenever(dao)
            .findByListingIdAndStatusInOrderById(101L, listOf(ImageStatus.VERIFIED))

        assertNull(service.cover(listing.copy(heroImageId = null)))
    }

    @Test
    fun `presign - under the listing's prefix`() {
        val expected = PresignUploadResponse("https://s3.example.com/put", "listings/101/images/x.jpg")
        doReturn(expected).whenever(directUpload).presign(PREFIX, "image/jpeg")

        assertEquals(expected, service.presign(101L, "image/jpeg"))
        verify(accessService).ensureCanUpdate(listing)
    }

    @Test
    fun `presign - access denied`() {
        doThrow(ForbiddenException(Error(ErrorCode.HTTP_ACCESS_DENIED))).whenever(accessService).ensureCanUpdate(listing)

        assertFailsWith<ForbiddenException> { service.presign(101L, "image/jpeg") }
        verify(directUpload, never()).presign(any(), any())
    }

    @Test
    fun `attach - records a pending image`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn("image/png").whenever(directUpload).verify(path, PREFIX)
        doReturn(URL("https://cdn.example.com/$path")).whenever(storage).publicUrl(path)
        doAnswer { it.arguments[0] }.whenever(dao).save(any())

        val image = service.attach(101L, path)

        assertEquals(path, image.path)
        assertEquals("image/png", image.mimeType)
        assertEquals(101L, image.listingId)
        assertEquals(ImageStatus.PENDING_VERIFICATION, image.status)
        assertEquals("https://cdn.example.com/$path", image.url)
        verify(accessService).ensureCanUpdate(listing)
    }

    @Test
    fun `attach - idempotent`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        val existing = ListingImageEntity(id = 9L, listingId = 101L, path = path)
        doReturn(existing).whenever(dao).findByPath(path)

        assertEquals(existing, service.attach(101L, path))
        verify(directUpload, never()).verify(any(), any())
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC5 - prepareForOnboarded copies each temporary photo to the listing image public path in order`() {
        val source1 = "onboarding/drafts/10/source-1.png"
        val source2 = "onboarding/drafts/10/source-2.jpg"
        val bytes1 = byteArrayOf(1, 2, 3)
        val bytes2 = byteArrayOf(4, 5)
        doReturn(bytes1).whenever(storage).readPrefix(source1, DirectUploadService.MAX_BYTES.toInt())
        doReturn(bytes2).whenever(storage).readPrefix(source2, DirectUploadService.MAX_BYTES.toInt())
        doAnswer { URL("https://cdn.example.com/${it.arguments[0]}") }.whenever(storage).publicUrl(any())

        val prepared = service.prepareForOnboarded(
            listOf(
                ListingImageService.StoredImage(source1, "image/png"),
                ListingImageService.StoredImage(source2, "image/jpeg"),
            ),
        )

        assertEquals(2, prepared.size)
        assertEquals(listOf(source1, source2), prepared.map { it.sourcePath })
        assertEquals(listOf("image/png", "image/jpeg"), prepared.map { it.mimeType })
        assertTrue(prepared[0].path.matches(Regex("listings/onboarded/[0-9a-f-]{36}\\.png")), prepared[0].path)
        assertTrue(prepared[1].path.matches(Regex("listings/onboarded/[0-9a-f-]{36}\\.jpg")), prepared[1].path)
        assertEquals("https://cdn.example.com/${prepared[0].path}", prepared[0].url)
        assertEquals("https://cdn.example.com/${prepared[1].path}", prepared[1].url)
        val pathCaptor = argumentCaptor<String>()
        val streamCaptor = argumentCaptor<InputStream>()
        val mimeCaptor = argumentCaptor<String>()
        verify(storage, org.mockito.Mockito.times(2)).store(pathCaptor.capture(), streamCaptor.capture(), mimeCaptor.capture())
        assertEquals(listOf(prepared[0].path, prepared[1].path), pathCaptor.allValues)
        assertEquals(listOf("image/png", "image/jpeg"), mimeCaptor.allValues)
        assertTrue(streamCaptor.allValues[0].readBytes().contentEquals(bytes1))
        assertTrue(streamCaptor.allValues[1].readBytes().contentEquals(bytes2))
        verify(dao, never()).save(any())
        verify(accessService, never()).ensureCanUpdate(any())
    }

    @Test
    fun `AC5 - prepareForOnboarded deletes already-copied objects when a later copy fails`() {
        val source1 = "onboarding/drafts/10/source-1.png"
        val source2 = "onboarding/drafts/10/source-2.jpg"
        doReturn(byteArrayOf(1, 2, 3)).whenever(storage).readPrefix(source1, DirectUploadService.MAX_BYTES.toInt())
        doThrow(RuntimeException("storage down"))
            .whenever(storage).readPrefix(source2, DirectUploadService.MAX_BYTES.toInt())
        doAnswer { URL("https://cdn.example.com/${it.arguments[0]}") }.whenever(storage).publicUrl(any())

        val exception = assertFailsWith<RuntimeException> {
            service.prepareForOnboarded(
                listOf(
                    ListingImageService.StoredImage(source1, "image/png"),
                    ListingImageService.StoredImage(source2, "image/jpeg"),
                ),
            )
        }

        assertEquals("storage down", exception.message)
        val pathCaptor = argumentCaptor<String>()
        verify(storage).store(pathCaptor.capture(), any<InputStream>(), eq("image/png"))
        verify(storage).delete(pathCaptor.firstValue)
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC5 - recordForOnboarded saves ordered PENDING_VERIFICATION rows without access checks`() {
        val prepared = listOf(
            ListingImageService.PreparedImage(
                "onboarding/drafts/1/a.png",
                "listings/onboarded/a.png",
                "https://cdn.example.com/listings/onboarded/a.png",
                "image/png",
            ),
            ListingImageService.PreparedImage(
                "onboarding/drafts/1/b.jpg",
                "listings/onboarded/b.jpg",
                "https://cdn.example.com/listings/onboarded/b.jpg",
                "image/jpeg",
            ),
        )
        doAnswer { it.arguments[0] }.whenever(dao).save(any())

        val rows = service.recordForOnboarded(101L, prepared)

        assertEquals(2, rows.size)
        assertEquals(listOf("listings/onboarded/a.png", "listings/onboarded/b.jpg"), rows.map { it.path })
        assertEquals(listOf("image/png", "image/jpeg"), rows.map { it.mimeType })
        assertEquals(
            listOf("https://cdn.example.com/listings/onboarded/a.png", "https://cdn.example.com/listings/onboarded/b.jpg"),
            rows.map { it.url },
        )
        rows.forEach { row ->
            assertEquals(101L, row.listingId)
            assertEquals(ImageStatus.PENDING_VERIFICATION, row.status)
            assertEquals(NOW, row.createdAt)
            assertEquals(NOW, row.modifiedAt)
        }
        val saved = argumentCaptor<ListingImageEntity>()
        verify(dao, org.mockito.Mockito.times(2)).save(saved.capture())
        assertEquals(
            listOf("listings/onboarded/a.png", "listings/onboarded/b.jpg"),
            saved.allValues.map { it.path },
        )
        verify(accessService, never()).ensureCanUpdate(any())
        verify(listingService, never()).findById(any())
        verify(directUpload, never()).check(any<org.springframework.web.multipart.MultipartFile>())
    }

    @Test
    fun `AC5 - discardPrepared deletes copied files best-effort and never throws`() {
        val first = ListingImageService.PreparedImage(
            "onboarding/drafts/1/a.png",
            "listings/onboarded/a.png",
            "https://cdn.example.com/listings/onboarded/a.png",
            "image/png",
        )
        val second = ListingImageService.PreparedImage(
            "onboarding/drafts/1/b.jpg",
            "listings/onboarded/b.jpg",
            "https://cdn.example.com/listings/onboarded/b.jpg",
            "image/jpeg",
        )
        doThrow(RuntimeException("storage down")).whenever(storage).delete(first.path)

        service.discardPrepared(listOf(first, second))

        verify(storage).delete(first.path)
        verify(storage).delete(second.path)
        verify(dao, never()).save(any())
    }

    @Test
    fun `attach - rejected upload`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doThrow(BadRequestException(Error(ErrorCode.HTTP_INVALID_PARAMETER)))
            .whenever(directUpload).verify(path, PREFIX)

        assertFailsWith<BadRequestException> { service.attach(101L, path) }
        verify(dao, never()).save(any())
    }

    private val draftListing = ListingEntity(
        id = 101L,
        agent = AgentEntity(id = 20L),
        status = ListingStatus.DRAFT,
    )

    private fun stubDraftUpload(listing: ListingEntity = draftListing, count: Long = 2L) {
        doReturn(Optional.of(listing)).whenever(listingDao).findById(101L)
        doReturn(listing).whenever(listingDao).findByIdForUpdate(101L)
        doReturn(count).whenever(dao).countByListingId(101L)
        doAnswer { it.arguments[0] }.whenever(dao).save(any())
        doAnswer { URL("https://cdn.example.com/${it.arguments[0]}") }.whenever(storage).publicUrl(any())
    }

    @Test
    fun `AC5 - addDraftPhotoForAgent stores a pending-verification photo under the listing folder for the agent's DRAFT listing`() {
        val bytes = byteArrayOf(1, 2, 3)
        stubDraftUpload()
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())

        val outcome = service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong())

        assertEquals(DraftPhotoUpload.Added(3), outcome)
        val pathCaptor = argumentCaptor<String>()
        val streamCaptor = argumentCaptor<InputStream>()
        val mimeCaptor = argumentCaptor<String>()
        verify(storage).store(pathCaptor.capture(), streamCaptor.capture(), mimeCaptor.capture())
        val path = pathCaptor.firstValue
        assertTrue(path.matches(Regex("listings/101/images/[0-9a-f-]{36}\\.png")), path)
        assertEquals("image/png", mimeCaptor.firstValue)
        assertTrue(streamCaptor.firstValue.readBytes().contentEquals(bytes))
        val savedCaptor = argumentCaptor<ListingImageEntity>()
        verify(dao).save(savedCaptor.capture())
        val saved = savedCaptor.firstValue
        assertEquals(101L, saved.listingId)
        assertEquals(path, saved.path)
        assertEquals("https://cdn.example.com/$path", saved.url)
        assertEquals("image/png", saved.mimeType)
        assertEquals(ImageStatus.PENDING_VERIFICATION, saved.status)
        assertEquals(ImageKind.PHOTO, saved.kind)
        assertEquals(NOW, saved.createdAt)
        assertEquals(NOW, saved.modifiedAt)
        verify(listingDao).findByIdForUpdate(101L)
        verify(storage, never()).delete(any())
        verify(listingService, never()).findById(any())
        verify(accessService, never()).ensureCanUpdate(any())
    }

    @Test
    fun `AC5 - addDraftPhotoForAgent counts existing photos whatever their status and returns Limit at 20 without storing`() {
        val bytes = byteArrayOf(1, 2, 3)
        stubDraftUpload(count = 20L)

        val outcome = service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong())

        assertEquals(DraftPhotoUpload.Limit, outcome)
        verify(storage, never()).store(any(), any(), any())
        verify(storage, never()).delete(any())
        verify(dao, never()).save(any())
        verify(directUpload, never()).check(any<ByteArray>(), any())
    }

    @Test
    fun `AC6 - addDraftPhotoForAgent refuses a non-image an oversize or an unreadable file as Invalid without storing`() {
        val bytes = byteArrayOf(1, 2, 3)
        stubDraftUpload()
        doThrow(BadRequestException(Error(ErrorCode.HTTP_INVALID_PARAMETER)))
            .whenever(directUpload).check(bytes, bytes.size.toLong())

        assertEquals(
            DraftPhotoUpload.Invalid,
            service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong()),
        )
        assertEquals(DraftPhotoUpload.Invalid, service.addDraftPhotoForAgent(101L, 20L, null, 100L))
        assertEquals(
            DraftPhotoUpload.Invalid,
            service.addDraftPhotoForAgent(101L, 20L, bytes, DirectUploadService.MAX_BYTES + 1),
        )
        val oversize = ByteArray((DirectUploadService.MAX_BYTES + 1).toInt())
        assertEquals(
            DraftPhotoUpload.Invalid,
            service.addDraftPhotoForAgent(101L, 20L, oversize, oversize.size.toLong()),
        )
        verify(storage, never()).store(any(), any(), any())
        verify(storage, never()).delete(any())
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC8 - addDraftPhotoForAgent refuses a missing another agent's or non-draft listing as NotEligible without storing`() {
        val bytes = byteArrayOf(1, 2, 3)
        stubDraftUpload()
        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(101L)
        assertEquals(
            DraftPhotoUpload.NotEligible,
            service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong()),
        )

        stubDraftUpload()
        assertEquals(
            DraftPhotoUpload.NotEligible,
            service.addDraftPhotoForAgent(101L, 30L, bytes, bytes.size.toLong()),
        )

        stubDraftUpload(listing = draftListing.copy(status = ListingStatus.PUBLISHED))
        assertEquals(
            DraftPhotoUpload.NotEligible,
            service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong()),
        )
        verify(storage, never()).store(any(), any(), any())
        verify(storage, never()).delete(any())
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC4 - addDraftPhotoForAgent refuses a draft on a CLOSED then a CANCELLED mandate without storing`() {
        val bytes = byteArrayOf(1, 2, 3)
        for (status in listOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)) {
            clearInvocations(storage, dao, listingDao)
            stubDraftUpload(listing = draftListing.copy(mandate = MandateEntity(status = status)))
            doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())

            val outcome = service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong())

            assertEquals(DraftPhotoUpload.MandateEnded, outcome, status.name)
            verify(storage, never()).store(any(), any(), any())
            verify(storage, never()).delete(any())
            verify(dao, never()).save(any())
        }
    }

    @Test
    fun `AC4 - addDraftPhotoForAgent deletes the stored file when the locked re-check sees an ended mandate`() {
        val bytes = byteArrayOf(1, 2, 3)
        stubDraftUpload()
        doReturn(draftListing.copy(mandate = MandateEntity(status = MandateStatus.CANCELLED)))
            .whenever(listingDao).findByIdForUpdate(101L)
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())

        val outcome = service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong())

        assertEquals(DraftPhotoUpload.MandateEnded, outcome)
        val pathCaptor = argumentCaptor<String>()
        verify(storage).store(pathCaptor.capture(), any<InputStream>(), eq("image/png"))
        verify(storage).delete(pathCaptor.firstValue)
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC5 - addDraftPhotoForAgent deletes the stored file when the locked re-check finds the cap or a non-draft listing`() {
        val bytes = byteArrayOf(1, 2, 3)
        stubDraftUpload(count = 19L)
        doReturn(19L, 20L).whenever(dao).countByListingId(101L)
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())

        assertEquals(
            DraftPhotoUpload.Limit,
            service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong()),
        )
        val firstPath = argumentCaptor<String>()
        verify(storage).store(firstPath.capture(), any<InputStream>(), eq("image/png"))
        verify(storage).delete(firstPath.firstValue)
        verify(dao, never()).save(any())

        clearInvocations(storage, dao, listingDao)
        stubDraftUpload(count = 19L)
        doReturn(draftListing.copy(status = ListingStatus.PUBLISHED)).whenever(listingDao).findByIdForUpdate(101L)
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())

        assertEquals(
            DraftPhotoUpload.NotEligible,
            service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong()),
        )
        val secondPath = argumentCaptor<String>()
        verify(storage).store(secondPath.capture(), any<InputStream>(), eq("image/png"))
        verify(storage).delete(secondPath.firstValue)
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC7 - addDraftPhotoForAgent deletes the stored file and propagates when saving the row fails`() {
        val bytes = byteArrayOf(1, 2, 3)
        stubDraftUpload()
        doReturn("image/png").whenever(directUpload).check(bytes, bytes.size.toLong())
        doThrow(RuntimeException("db down")).whenever(dao).save(any())

        val exception = assertFailsWith<RuntimeException> {
            service.addDraftPhotoForAgent(101L, 20L, bytes, bytes.size.toLong())
        }

        assertEquals("db down", exception.message)
        val pathCaptor = argumentCaptor<String>()
        verify(storage).store(pathCaptor.capture(), any<InputStream>(), eq("image/png"))
        verify(storage).delete(pathCaptor.firstValue)
    }
}
