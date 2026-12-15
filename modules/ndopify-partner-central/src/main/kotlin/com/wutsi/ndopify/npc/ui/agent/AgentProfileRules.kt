package com.wutsi.ndopify.npc.ui.agent

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import org.springframework.web.util.UriComponentsBuilder

/** Rules of the agent profile page (`agent.html`): its pager and back link. */
object AgentProfileRules {
    const val PAGE_SIZE = 3

    /** The whole pages of [total], at least one (the pager is hidden then). */
    fun pages(total: Long): Int = ((total + PAGE_SIZE - 1) / PAGE_SIZE).toInt().coerceAtLeast(1)

    /** [requested] clamped to the first .. [pages] page. */
    fun page(total: Long, requested: Int): Int = requested.coerceIn(1, pages(total))

    /**
     * [value] when it's a same-origin path: a `/`-rooted path that isn't protocol-relative (`//host`) and holds no
     * scheme (`:`) or backslash. Anything else is dropped, and the page falls back to the Espace agent.
     */
    fun back(value: String?): String? =
        value?.takeIf { it.startsWith("/") && !it.startsWith("//") && ':' !in it && '\\' !in it && it.isNotBlank() }

    /** Another agent's profile, opened from [back]: its back link returns there. */
    fun profileUrl(id: Long, back: String): String =
        UriComponentsBuilder.fromPath("/agent")
            .queryParam("id", id)
            .queryParam("back", back)
            .build()
            .encode()
            .toUriString()

    /** The page URL, with [id], [page] and a valid [back]. */
    fun pageUrl(id: Long, page: Int, back: String?): String {
        val builder = UriComponentsBuilder.fromPath("/agent")
            .queryParam("id", id)
            .queryParam("page", page)
        back(back)?.let { builder.queryParam("back", it) }
        return builder.build().toUriString()
    }

    /**
     * The profile URL of [period]: `/agent?id=<id>`, keeping [page] only above 1 and a valid [back], and adding
     * `period=all` only for [AgentStatsPeriod.ALL_TIME] (the default trailing 12 months omits the parameter).
     */
    fun periodUrl(id: Long, period: AgentStatsPeriod, page: Int, back: String?): String {
        val builder = UriComponentsBuilder.fromPath("/agent").queryParam("id", id)
        if (page > 1) builder.queryParam("page", page)
        back(back)?.let { builder.queryParam("back", it) }
        if (period == AgentStatsPeriod.ALL_TIME) builder.queryParam("period", "all")
        return builder.build().encode().toUriString()
    }

    /** The wa.me link of [number]'s digits; null without a number. */
    fun whatsappUrl(number: String?): String? =
        number?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() }?.let { "https://wa.me/$it" }
}
