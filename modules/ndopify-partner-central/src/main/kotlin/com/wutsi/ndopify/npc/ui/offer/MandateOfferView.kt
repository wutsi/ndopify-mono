package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * One row of the mandate page's *Offres* thread: the offer's number and its short price (the row's link), its badge,
 * the date line and the property it was made on. [title] and [place] are null when the listing can't be read; the row
 * keeps [listingId] so the page can still name it.
 */
data class MandateOfferRowView(
    val id: Long,
    val number: String,
    val price: String,
    val tag: MandateRules.Tag,
    val dateLine: String,
    val title: String?,
    val place: String?,
    val listingId: Long,
)

/** The mandate page's *Offres* thread; [unavailable] when the offers can't be read, never an empty thread. */
data class MandateOfferSectionView(
    val rows: List<MandateOfferRowView>,
    val unavailable: Boolean,
)
