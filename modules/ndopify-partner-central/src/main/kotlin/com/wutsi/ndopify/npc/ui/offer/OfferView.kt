package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/** A draft offer as its page shows it: its number, its type, the fixed property and its terms, already formatted. */
data class OfferView(
    val id: Long,
    val number: String,
    val tag: MandateRules.Tag,
    /** "Location" or "Vente". */
    val typeLabel: String,
    /** The property's label, or "Annonce n° {listingId}" when the listing can't be read. */
    val listingTitle: String,
    /** "Bonapriso, Douala"; null when the listing can't be read. */
    val place: String?,
    val listingUrl: String,
    /** The listing's id, for the reference "annonce n° …". */
    val listingId: Long,
    /** The offer's conditions, in the prototype's order; the comment is multiline. */
    val terms: List<ReviewRowView>,
    val documents: List<OfferDocumentView>,
    val createdAt: String,
    val customerName: String?,
    val editable: Boolean,
    val deletable: Boolean,
    val mandateId: Long,
)
