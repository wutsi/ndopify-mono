package com.wutsi.ndopify.web.ui.confirmmandate

/**
 * Whether a request is a user-initiated navigation of the confirmation link — the only case that consumes its token.
 * A GET navigates when `Sec-Fetch-Mode` is `navigate` (case-insensitive) and neither `Purpose` nor `Sec-Purpose` asks
 * for a prefetch or prerender; `Sec-Fetch-User` is deliberately not required, since Safari/WebKit never sends it. A
 * prefetcher, a security scanner's HEAD, or a client that sends no `Sec-Fetch-Mode` gets the recap and the button
 * instead.
 *
 * `Purpose` / `Sec-Purpose` and `Sec-Fetch-Mode` are client-controlled and best-effort, never an authorization: the
 * link itself is the credential, and the accepted risk (a gateway that mimics a navigation consumes it) is documented
 * in the story and the plan.
 */
object ConfirmMandateRules {
    private val NON_NAVIGATION_PURPOSES = setOf("prefetch", "prerender")

    fun isUserNavigation(
        method: String,
        purpose: String?,
        secPurpose: String?,
        secFetchMode: String?,
    ): Boolean {
        if (!method.equals("GET", ignoreCase = true)) return false
        if (hasNonNavigationPurpose(purpose) || hasNonNavigationPurpose(secPurpose)) return false
        // An absent or non-navigate Sec-Fetch-Mode is not a navigation: a headerless client (curl, a scanner) gets the fallback
        return secFetchMode.equals("navigate", ignoreCase = true)
    }

    // Tokens are comma/;-separated; a prefetch or prerender hint anywhere wins
    private fun hasNonNavigationPurpose(value: String?): Boolean =
        value?.split(';', ',')
            ?.map { it.trim().lowercase() }
            ?.any { it in NON_NAVIGATION_PURPOSES }
            ?: false
}
