package com.wutsi.ndopify.listing.server.service

/**
 * The outcome of [ListingImageService.addDraftPhotoForAgent] for one photo sent from an agent's chat to a DRAFT
 * listing.
 */
sealed interface DraftPhotoUpload {
    /** The photo was stored as a pending-verification image; [count] is the listing's photo count after the insert. */
    data class Added(val count: Int) : DraftPhotoUpload

    /** The listing already has [ListingImageService.MAX_PHOTOS] photos; nothing was stored. */
    data object Limit : DraftPhotoUpload

    /** The file is absent, over 5 MB, not JPEG/PNG/WEBP or over the pixel limit; nothing was stored. */
    data object Invalid : DraftPhotoUpload

    /** The listing is missing, another agent's, or not DRAFT; nothing was stored. */
    data object NotEligible : DraftPhotoUpload

    /** The listing's mandate has ended (CLOSED or CANCELLED); nothing was stored. */
    data object MandateEnded : DraftPhotoUpload
}
