package com.wutsi.ndopify.listing.server.service

import com.wutsi.ndopify.common.dto.PresignUploadResponse
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.SearchListingImageRequest
import com.wutsi.ndopify.listing.server.dao.ListingImageRepository
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.domain.ListingImageEntity
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.util.MimeUtils
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.multipart.MultipartFile
import java.time.Clock
import java.util.Date
import java.util.UUID

/**
 * The photos of a listing. Adding or removing one through the REST endpoints is checked by [ListingAccessService]:
 * an admin, or the agent; the system-facing [addDraftPhotoForAgent] (the agent's chat) checks ownership and DRAFT
 * itself instead.
 */
@Service
class ListingImageService(
    private val dao: ListingImageRepository,
    private val listingDao: ListingRepository,
    private val listingService: ListingService,
    private val accessService: ListingAccessService,
    private val storageProvider: StorageServiceProvider,
    private val directUpload: DirectUploadService,
    private val tx: TransactionTemplate,
    private val clock: Clock,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(ListingImageService::class.java)

        /**
         * The photo cap of one listing, matching Partner Central's `ListingRules.MAX_PHOTOS` (the server cannot
         * depend on the web app); the listing photo rules, the onboarding step and the chat photo upload share it.
         */
        const val MAX_PHOTOS = 20

        /** The folder of a listing's photos: the multipart upload and the direct upload share it. */
        fun prefix(listingId: Long) = "listings/$listingId/images"

        /** The folder of the listing images copied from an onboarding draft's temporary files. */
        const val ONBOARDED_PREFIX = "listings/onboarded"
    }

    /** One temporary onboarding photo to copy from the draft's non-public prefix. */
    data class StoredImage(val path: String, val mimeType: String)

    /** One copied listing image, ready to be recorded in the creation transaction. */
    data class PreparedImage(
        val sourcePath: String,
        val path: String,
        val url: String,
        val mimeType: String,
    )

    /**
     * Copies each temporary onboarding photo in [images], in order, from its draft prefix to a new public
     * `listings/onboarded/<uuid>.<ext>` path and returns the prepared images. No database write and no access check:
     * confirmation calls this outside the draft lock, then records the returned images in its transaction. On any
     * failure every object already copied (and the current one when its store had started) is deleted best-effort,
     * then the failure propagates.
     */
    fun prepareForOnboarded(images: List<StoredImage>): List<PreparedImage> {
        val storage = storageProvider.get()
        val prepared = mutableListOf<PreparedImage>()
        for (image in images) {
            val path = "${ONBOARDED_PREFIX}/${UUID.randomUUID()}.${MimeUtils.getExtensionFromMimeType(image.mimeType)}"
            var stored = false
            try {
                val bytes = storage.readPrefix(image.path, DirectUploadService.MAX_BYTES.toInt())
                storage.store(path, bytes.inputStream(), image.mimeType)
                stored = true
                val url = storage.publicUrl(path).toString()
                prepared += PreparedImage(image.path, path, url, image.mimeType)
            } catch (ex: Exception) {
                if (stored) bestEffortDelete(storage, path)
                prepared.forEach { bestEffortDelete(storage, it.path) }
                throw ex
            }
        }
        return prepared
    }

    /**
     * Records [images] as [ImageStatus.PENDING_VERIFICATION] rows of the listing in order, without any access check:
     * the confirmation transaction already owns the listing it just created.
     */
    @Transactional
    fun recordForOnboarded(listingId: Long, images: List<PreparedImage>): List<ListingImageEntity> {
        val now = Date(clock.millis())
        return images.map { image ->
            dao.save(
                ListingImageEntity(
                    listingId = listingId,
                    path = image.path,
                    url = image.url,
                    mimeType = image.mimeType,
                    status = ImageStatus.PENDING_VERIFICATION,
                    createdAt = now,
                    modifiedAt = now,
                ),
            )
        }
    }

    /** Deletes the copied files best-effort, logging only counts (never a path or URL). */
    fun discardPrepared(images: List<PreparedImage>) {
        if (images.isEmpty()) return
        val storage = try {
            storageProvider.get()
        } catch (_: Exception) {
            LOGGER.warn("Failed to discard {} prepared onboarding listing image(s)", images.size)
            return
        }
        var failed = 0
        images.forEach { image ->
            try {
                storage.delete(image.path)
            } catch (_: Exception) {
                failed++
            }
        }
        if (failed > 0) {
            LOGGER.warn("Failed to discard {} of {} prepared onboarding listing image(s)", failed, images.size)
        }
    }

    private fun bestEffortDelete(storage: StorageService, path: String) {
        try {
            storage.delete(path)
        } catch (_: Exception) {
            // The original failure is the one that must propagate; the orphan is only best-effort cleanup.
        }
    }

    /**
     * The listing's images, oldest first, in one of [SearchListingImageRequest.statuses] (any if empty). 404
     * LISTING_NOT_FOUND for an unknown listing.
     */
    fun search(listingId: Long, request: SearchListingImageRequest): List<ListingImageEntity> {
        listingService.findById(listingId)
        return if (request.statuses.isEmpty()) {
            dao.findByListingIdOrderById(listingId)
        } else {
            dao.findByListingIdAndStatusInOrderById(listingId, request.statuses)
        }
    }

    /**
     * The photo shown for the listing outside its page (ex: in an e-mail): its hero image while VERIFIED, else its
     * oldest VERIFIED photo; null without any.
     */
    fun cover(listing: ListingEntity): ListingImageEntity? {
        val id = listing.id ?: return null
        return listing.heroImageId
            ?.let { dao.findByIdAndListingId(it, id) }
            ?.takeIf { it.status == ImageStatus.VERIFIED }
            ?: dao.findByListingIdAndStatusInOrderById(id, listOf(ImageStatus.VERIFIED)).firstOrNull()
    }

    /** 404 LISTING_IMAGE_NOT_FOUND for an image that isn't the listing's. */
    fun findById(listingId: Long, id: Long): ListingImageEntity {
        return dao.findByIdAndListingId(id, listingId)
            ?: throw NotFoundException(error = Error(code = ErrorCode.LISTING_IMAGE_NOT_FOUND))
    }

    /**
     * Adds a photo (a JPEG, PNG or WEBP image) to the listing, PENDING_VERIFICATION. The type, the extension and the
     * row's `mimeType` come from the bytes, never the client's `Content-Type`. 404 LISTING_NOT_FOUND, 403
     * HTTP_ACCESS_DENIED but for an admin or its agent, then 400 HTTP_INVALID_PARAMETER (`file`: over 5 MB, bytes that
     * aren't JPEG/PNG/WEBP, over `ndopify.image.max-pixels`).
     */
    @Transactional
    fun upload(listingId: Long, file: MultipartFile): ListingImageEntity {
        val listing = listingService.findById(listingId)
        accessService.ensureCanUpdate(listing)
        val mimeType = directUpload.check(file)

        // A new path each time: the storage is public, an image is never overwritten
        val path = "${prefix(listing.id!!)}/${UUID.randomUUID()}.${MimeUtils.getExtensionFromMimeType(mimeType)}"
        val storage = storageProvider.get()
        storage.store(path, file.inputStream, mimeType)

        val now = Date(clock.millis())
        return dao.save(
            ListingImageEntity(
                listingId = listingId,
                path = path,
                url = storage.publicUrl(path).toString(),
                mimeType = mimeType,
                status = ImageStatus.PENDING_VERIFICATION,
                createdAt = now,
                modifiedAt = now,
            )
        )
    }

    /**
     * A short-lived URL to upload a photo straight to the storage, for the listing's own folder. 404
     * LISTING_NOT_FOUND, 403 HTTP_ACCESS_DENIED but for an admin or its agent, then 400 HTTP_INVALID_PARAMETER (by
     * [DirectUploadService.presign]) for a type that isn't JPEG, PNG or WEBP. No URL when the storage can't presign
     * (local): the caller falls back to [upload].
     */
    fun presign(listingId: Long, contentType: String?): PresignUploadResponse {
        val listing = listingService.findById(listingId)
        accessService.ensureCanUpdate(listing)
        return directUpload.presign(prefix(listing.id!!), contentType)
    }

    /**
     * Attaches a photo uploaded straight to the storage, PENDING_VERIFICATION, once [DirectUploadService.verify] has
     * checked it. 404 LISTING_NOT_FOUND, 403 HTTP_ACCESS_DENIED but for an admin or its agent, then the upload's 400s.
     * Idempotent on [path]: the listing's image already recorded for it is returned, not a second one. A path of
     * another listing is a 400, even when a row exists for it.
     */
    @Transactional
    fun attach(listingId: Long, path: String): ListingImageEntity {
        val listing = listingService.findById(listingId)
        accessService.ensureCanUpdate(listing)
        val prefix = prefix(listing.id!!)
        dao.findByPath(path)?.let { if (it.listingId == listingId) return it }

        val mimeType = directUpload.verify(path, prefix)
        val storage = storageProvider.get()
        val now = Date(clock.millis())
        return dao.save(
            ListingImageEntity(
                listingId = listingId,
                path = path,
                url = storage.publicUrl(path).toString(),
                mimeType = mimeType,
                status = ImageStatus.PENDING_VERIFICATION,
                createdAt = now,
                modifiedAt = now,
            )
        )
    }

    /** The listing's photo count: every image row of the listing whatever its status. */
    fun count(listingId: Long): Int = dao.countByListingId(listingId).toInt()

    /**
     * Adds a photo sent from an agent's chat to the agent's own DRAFT listing whose mandate has not ended,
     * PENDING_VERIFICATION, with the same path, row and public URL as a Partner Central upload — and no access
     * service call, event, notification, verification, publication or listing field change. Checks run in order on
     * the unlocked read: ownership, DRAFT and mandate not ended ([refusal]), then the [MAX_PHOTOS] cap (counting
     * every existing image row whatever its status), then the bytes ([DirectUploadService.check] and
     * [DirectUploadService.MAX_BYTES]); a refusal stores nothing.
     *
     * The object is stored outside any lock, then a transaction locks the listing row
     * ([ListingRepository.findByIdForUpdate]) and re-checks ownership, DRAFT, mandate not ended and the cap before
     * inserting the row, so two concurrent uploads leave at most [MAX_PHOTOS] photos. Any outcome other than
     * [DraftPhotoUpload.Added] and any exception deletes the stored object best-effort; an exception propagates for
     * the caller's save-failed path.
     */
    fun addDraftPhotoForAgent(
        listingId: Long,
        agentId: Long,
        bytes: ByteArray?,
        declaredSize: Long,
    ): DraftPhotoUpload {
        val listing = listingDao.findById(listingId).orElse(null)
        refusal(listing, agentId)?.let { return it }
        if (dao.countByListingId(listingId) >= MAX_PHOTOS) {
            return DraftPhotoUpload.Limit
        }
        if (bytes == null || declaredSize > DirectUploadService.MAX_BYTES || bytes.size > DirectUploadService.MAX_BYTES) {
            return DraftPhotoUpload.Invalid
        }
        val mimeType = try {
            directUpload.check(bytes, bytes.size.toLong())
        } catch (_: BadRequestException) {
            return DraftPhotoUpload.Invalid
        }
        val path = "${prefix(listingId)}/${UUID.randomUUID()}.${MimeUtils.getExtensionFromMimeType(mimeType)}"
        val storage = storageProvider.get()
        try {
            storage.store(path, bytes.inputStream(), mimeType)
            val outcome = tx.execute {
                val locked = listingDao.findByIdForUpdate(listingId)
                refusal(locked, agentId) ?: run {
                    val current = dao.countByListingId(listingId)
                    if (current >= MAX_PHOTOS) {
                        DraftPhotoUpload.Limit
                    } else {
                        val now = Date(clock.millis())
                        dao.save(
                            ListingImageEntity(
                                listingId = listingId,
                                path = path,
                                url = storage.publicUrl(path).toString(),
                                mimeType = mimeType,
                                status = ImageStatus.PENDING_VERIFICATION,
                                createdAt = now,
                                modifiedAt = now,
                            ),
                        )
                        DraftPhotoUpload.Added((current + 1).toInt())
                    }
                }
            } ?: DraftPhotoUpload.NotEligible
            if (outcome !is DraftPhotoUpload.Added) {
                bestEffortDelete(storage, path)
            }
            return outcome
        } catch (ex: Exception) {
            bestEffortDelete(storage, path)
            throw ex
        }
    }

    // Null when the agent may add a photo to the listing
    private fun refusal(listing: ListingEntity?, agentId: Long): DraftPhotoUpload? = when {
        listing == null || listing.agent.id != agentId || listing.status != ListingStatus.DRAFT ->
            DraftPhotoUpload.NotEligible
        listing.mandate.hasEnded() -> DraftPhotoUpload.MandateEnded
        else -> null
    }

    /**
     * Removes a photo of a DRAFT listing: 404 LISTING_IMAGE_NOT_FOUND for an unknown image, 403 HTTP_ACCESS_DENIED but
     * for an admin or its listing's agent, 409 LISTING_NOT_DRAFT once sent. The file stays in the storage: StorageService can't delete one.
     */
    @Transactional
    fun delete(id: Long) {
        val image = dao.findById(id).orElse(null)
            ?: throw NotFoundException(error = Error(code = ErrorCode.LISTING_IMAGE_NOT_FOUND))
        val listing = listingService.findById(image.listingId)
        accessService.ensureCanUpdate(listing)
        if (listing.status != ListingStatus.DRAFT) {
            throw ConflictException(Error(ErrorCode.LISTING_NOT_DRAFT))
        }
        dao.delete(image)
    }
}
