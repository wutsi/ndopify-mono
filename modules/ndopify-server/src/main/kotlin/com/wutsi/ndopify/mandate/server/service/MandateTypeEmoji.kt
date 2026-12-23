package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.mandate.dto.MandateType

/**
 * The emoji that tells a mandate's kind apart in the Telegram messages (`/mandates`, `/photos` and `/position`
 * choices, the new-mandate notification): `🔑` for a Listing mandate, `🔍` for a Search mandate. UNKNOWN keeps the
 * neutral `📋` so that a mandate is never shown as the wrong kind.
 */
object MandateTypeEmoji {
    fun of(type: MandateType): String = when (type) {
        MandateType.UNKNOWN -> "📋"
        MandateType.SEARCH -> "🔍"
        MandateType.LISTING -> "🔑"
    }
}
