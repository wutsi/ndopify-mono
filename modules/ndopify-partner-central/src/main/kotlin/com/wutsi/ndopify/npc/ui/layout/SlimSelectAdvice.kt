package com.wutsi.ndopify.npc.ui.layout

import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ModelAttribute

/**
 * The deployment's operations lever for slim-select (#406), not a tenant nor a user preference: with
 * `ndopify.partner-central.slim-select.enabled` off, no page loads the library and the city and neighbourhood fields
 * stay native selects. Feeds the `slim-select` meta of `fragments/head.html`; a page rendered without this advice
 * (every page test) has no meta, which the page scripts read as *on*.
 */
@ControllerAdvice
class SlimSelectAdvice(
    @Value("\${ndopify.partner-central.slim-select.enabled:true}") private val enabled: Boolean,
) {
    @ModelAttribute("slimSelect")
    fun slimSelect(): Boolean = enabled
}
