package com.wutsi.ndopify.npc.ui.confirmmandate

/**
 * Whether a request is a user-initiated navigation of the confirmation link — the only case that consumes its token.
 * A prefetcher, a security scanner's HEAD, or a client that sends no `Sec-Fetch-*` navigation headers gets the recap
 * and the button instead.
 *
 * `Purpose` / `Sec-Purpose` and `Sec-Fetch-*` are client-controlled and best-effort, never an authorization: the link
 * itself is the credential, and the accepted risk (a gateway that mimics a navigation consumes it) is documented in the
 * story and the plan.
 */
object ConfirmMandateRules {
    private val NON_NAVIGATION_PURPOSES = setOf("prefetch", "prerender")

    fun isUserNavigation(
        method: String,
        purpose: String?,
        secPurpose: String?,
        secFetchMode: String?,
        secFetchUser: String?,
    ): Boolean {
        if (!method.equals("GET", ignoreCase = true)) return false
        if (hasNonNavigationPurpose(purpose) || hasNonNavigationPurpose(secPurpose)) return false
        // An absent Sec-Fetch-Mode is not a navigation: a headerless client (curl, a scanner) gets the fallback
        if (!secFetchMode.equals("navigate", ignoreCase = true)) return false
        return secFetchUser?.trim() == "?1"
    }

    // Tokens are comma/;-separated; a prefetch or prerender hint anywhere wins
    private fun hasNonNavigationPurpose(value: String?): Boolean =
        value?.split(';', ',')
            ?.map { it.trim().lowercase() }
            ?.any { it in NON_NAVIGATION_PURPOSES }
            ?: false
}
