package com.wutsi.ndopify.npc.ui.common

import org.springframework.web.util.UriComponentsBuilder

/**
 * The origin of a visit, offer or received-offer page (#765): the Espace agent home or a mandate page, carried as
 * the same-origin `back` path of the `listing.html` / `agent.html` convention. Only those two shapes are accepted;
 * anything else is dropped so a hand-edited value can never become an open redirect, a script link or a link to an
 * unrelated page. [withBack] and [suffix] encode the origin the same way [ListingRules.url] encodes a listing's back.
 */
object OriginRules {
    enum class Kind { HOME, MANDATE }
    data class Origin(val kind: Kind, val url: String)

    const val HOME_VISITS = "/#visits-title"
    const val HOME_OFFERS = "/#home-offers-title"
    const val ACCUEIL = "← Accueil"
    const val MANDAT = "← Mandat"
    const val OFFRES_RECUES = "← Offres reçues"

    private val MANDATE_PATH = Regex("^/mandates/\\d+$")
    private val FRAGMENT = Regex("^[A-Za-z0-9_-]+$")
    private val QUERY = Regex("^[A-Za-z0-9._~!$&'()*+,;=@/?%-]*$")

    fun of(value: String?): Origin? {
        val raw = value?.takeIf { it.isNotBlank() } ?: return null
        if (raw.any { it.code < 0x20 || it.code == 0x7F }) return null
        if (!raw.startsWith("/") || raw.startsWith("//") || ':' in raw || '\\' in raw) return null
        val hash = raw.indexOf('#')
        val beforeHash = if (hash >= 0) raw.substring(0, hash) else raw
        val fragment = if (hash >= 0) raw.substring(hash + 1) else null
        if (fragment != null && !FRAGMENT.matches(fragment)) return null
        val mark = beforeHash.indexOf('?')
        val path = if (mark >= 0) beforeHash.substring(0, mark) else beforeHash
        val query = if (mark >= 0) beforeHash.substring(mark + 1) else null
        if (query != null && !QUERY.matches(query)) return null
        return when {
            path == "/" -> if (query == null) Origin(Kind.HOME, raw) else null
            MANDATE_PATH.matches(path) -> Origin(Kind.MANDATE, raw)
            else -> null
        }
    }

    fun mandate(id: Long, anchor: String? = null): String =
        "/mandates/$id" + (anchor?.let { "#$it" } ?: "")

    fun withBack(url: String, back: String?): String {
        if (back == null) return url
        val hash = url.indexOf('#')
        val base = if (hash >= 0) url.substring(0, hash) else url
        val fragment = if (hash >= 0) url.substring(hash) else ""
        val separator = if (base.contains('?')) '&' else '?'
        return base + suffix(back, separator) + fragment
    }

    fun suffix(back: String?, separator: Char): String =
        back?.let {
            val pair = UriComponentsBuilder.fromPath("/")
                .queryParam("back", it)
                .build()
                .encode()
                .toUriString()
                .substringAfter("?")
            "$separator$pair"
        }.orEmpty()
}
