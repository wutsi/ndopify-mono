package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.util.jpa.JsonHelper

/**
 * What an offer froze of its announced documents when it was sent: each one's type, title, extracted fields and dates
 * ([OfferDocument]), in the mandate's order — never an id, a page, a path, a storage URL nor the raw data. A sent offer
 * shows these, so a document re-read, replaced or deleted afterwards no longer changes it. The terms need no copy: a
 * sent offer is never edited. Kept as JSON in `T_OFFER.snapshot`.
 */
data class OfferSnapshot(
    val documents: List<OfferDocument> = emptyList(),
) {
    companion object {
        /** The snapshot of [json], or null for an offer without one (a DRAFT). */
        fun read(json: String?, helper: JsonHelper): OfferSnapshot? = helper.read(json, OfferSnapshot::class.java)
    }

    fun write(helper: JsonHelper): String = helper.write(this)!!
}
