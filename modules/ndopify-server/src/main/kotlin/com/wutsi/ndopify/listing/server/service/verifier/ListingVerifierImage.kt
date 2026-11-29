package com.wutsi.ndopify.listing.server.service.verifier

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.server.dao.ListingImageRepository
import com.wutsi.ndopify.listing.server.domain.ImageKind
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.domain.ListingImageEntity
import com.wutsi.ndopify.platform.image.Crop
import com.wutsi.ndopify.platform.image.Format
import com.wutsi.ndopify.platform.image.ImagePixelLimit
import com.wutsi.ndopify.platform.image.ImageService
import com.wutsi.ndopify.platform.image.Transformation
import com.wutsi.ndopify.platform.util.UrlUtils
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.awt.Dimension
import java.io.File
import java.io.IOException
import java.net.URL
import java.time.Clock
import java.util.Date

/**
 * Verifies a listing's PENDING_VERIFICATION images through the vision extractor, then the listing itself: below
 * `ndopify.listing.min-images` VERIFIED images it answers LISTING_NOT_ENOUGH_IMAGES, else without a VERIFIED image of
 * kind PHOTO it answers LISTING_MISSING_PHOTO (a floor plan or a map doesn't replace a photo), else it passes.
 *
 * The vision model reads an [ImageService] rendition of each image ([VISION_TRANSFORMATION]) to keep the request
 * small; the stored `width`/`height` stay the original upload's. The rendition falls back to the original when the
 * image service leaves the URL unchanged (local) or the download fails, and every temp file is deleted.
 *
 * The original's width and height come from its header, never a full decode: an image over
 * `ndopify.image.max-pixels` is saved REJECTED before the model reads it (no `errorMessage`, so the photos page keeps
 * its existing *Refusée*), and that verdict never throws, so the run carries on with the listing's other images.
 */
@Service
class ListingVerifierImage(
    private val extractor: ListingImageInfoExtractor,
    private val dao: ListingImageRepository,
    private val tx: TransactionTemplate,
    private val clock: Clock,
    private val imageService: ImageService,
    private val pixelLimit: ImagePixelLimit,

    @param:Value("\${ndopify.listing.min-images}") private val minImages: Int,
) : ListingVerifier {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(ListingVerifierImage::class.java)

        /** The vision model's input: at most 1600×1600, never upscaled, JPEG at a quality invisible on a photo and readable on a plan. */
        val VISION_TRANSFORMATION = Transformation(
            dimension = Dimension(1600, 1600),
            format = Format.JPG,
            crop = Crop.AT_MAX,
            quality = 85,
        )
    }

    override fun verify(listing: ListingEntity): ListingVerification {
        listing.id ?: throw IllegalStateException("Listing id is required")

        return verifyImages(listing)
    }

    private fun verifyImages(listing: ListingEntity): ListingVerification {
        val images = dao.findByListingIdAndStatus(listing.id!!, ImageStatus.PENDING_VERIFICATION)
        images.forEach { image -> verify(listing, image) }

        val verified = dao.findByListingIdAndStatus(listing.id, ImageStatus.VERIFIED)
        return when {
            verified.size < minImages ->
                ListingVerification(success = false, errorCode = ErrorCode.LISTING_NOT_ENOUGH_IMAGES)
            verified.none { image -> image.kind == ImageKind.PHOTO } ->
                ListingVerification(success = false, errorCode = ErrorCode.LISTING_MISSING_PHOTO)
            else -> ListingVerification(success = true)
        }
    }

    private fun verify(listing: ListingEntity, image: ListingImageEntity) {
        LOGGER.info(">>> Listing#${image.listingId} - Verifying image ${image.url}")

        val original = UrlUtils.download(URL(image.url))
        var rendition: File? = null
        try {
            val dimension = pixelLimit.dimensions(original)
            if (dimension != null && dimension.first.toLong() * dimension.second > pixelLimit.maxPixels) {
                LOGGER.warn(
                    ">>> Listing#${image.listingId} - Image ${image.id}: ${dimension.first}x${dimension.second} " +
                        "is over the ${pixelLimit.maxPixels} pixel cap, rejected",
                )
                tx.execute {
                    dao.save(image.copy(status = ImageStatus.REJECTED, modifiedAt = Date(clock.millis())))
                }
                return
            }
            val file = extractFile(original, image).also { if (it !== original) rendition = it }
            val info = extractor.extract(file, listing)
            val kind = ImageKind.parse(info?.kind)
            val verified = if (info?.valid == true) {
                image.copy(
                    status = ImageStatus.VERIFIED,
                    kind = kind,
                    title = info.title,
                    description = info.description,
                    quality = info.quality,
                    width = dimension?.first,
                    height = dimension?.second,
                    modifiedAt = Date(clock.millis()),
                )
            } else {
                image.copy(
                    status = ImageStatus.REJECTED,
                    kind = kind,
                    errorMessage = info?.reason ?: "Unable to extract image info",
                    modifiedAt = Date(clock.millis()),
                )
            }
            tx.execute { dao.save(verified) }
        } finally {
            original.delete()
            rendition?.delete()
        }
    }

    /**
     * The file handed to the extractor: the rendition when the image service rewrites the URL, the original when it
     * leaves it unchanged (local) or the rendition download fails.
     */
    private fun extractFile(original: File, image: ListingImageEntity): File {
        val url = imageService.transform(image.url, VISION_TRANSFORMATION)
        if (url == image.url) {
            return original
        }
        return try {
            UrlUtils.download(URL(url))
        } catch (ex: IOException) {
            LOGGER.warn(">>> Listing#${image.listingId} - Image ${image.id}: rendition download failed, using the original", ex)
            original
        }
    }
}
