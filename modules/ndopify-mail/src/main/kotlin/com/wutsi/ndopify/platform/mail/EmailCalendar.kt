package com.wutsi.ndopify.platform.mail

/**
 * An e-mail's iTIP calendar part: `METHOD:REQUEST` beside the HTML body on an invitation, `METHOD:CANCEL` on its
 * cancellation. [MailService] writes it as a `text/calendar` alternative to the HTML body, never as an attachment, so
 * the recipient's mail client shows its native calendar card.
 */
data class EmailCalendar(
    val content: ByteArray,
    val method: String,
) {
    /** The content type with the method and UTF-8 charset the calendar body is written in. */
    val contentType: String get() = "text/calendar; charset=UTF-8; method=$method"
}
