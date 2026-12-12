package com.wutsi.ndopify.npc.ui.common

/**
 * The hidden anti-bot fields of a wizard's final review form. A person never sees them: [website] is a link-like
 * honeypot a bot fills, and the review refuses a submission whose answer isn't blank. Nothing here is stored in the
 * session or sent to ndopify-server.
 */
data class FormGuardForm(val website: String? = null)
