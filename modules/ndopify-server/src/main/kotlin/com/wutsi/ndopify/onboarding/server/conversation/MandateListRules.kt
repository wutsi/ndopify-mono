package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.mandate.dto.MandateStatus

/**
 * Pure rules of the open-mandates list: the four mandate statuses Partner Central shows as in progress
 * (`MandateRules.ACTIVE` in ndopify-partner-central), the five-mandate page size, and the 1-based page clamp.
 */
object MandateListRules {
    val ACTIVE: Set<MandateStatus> = setOf(
        MandateStatus.ASSIGNED,
        MandateStatus.PENDING_APPROVAL,
        MandateStatus.APPROVED,
        MandateStatus.UNDER_OFFER,
    )

    const val PAGE_SIZE = 5

    fun pageCount(total: Int): Int = if (total <= 0) 0 else (total + PAGE_SIZE - 1) / PAGE_SIZE

    fun clampPage(requested: Int, total: Int): Int {
        val pages = pageCount(total)
        return if (pages <= 0) 1 else requested.coerceIn(1, pages)
    }
}
