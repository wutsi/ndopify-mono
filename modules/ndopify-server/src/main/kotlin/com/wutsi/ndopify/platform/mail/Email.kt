package com.wutsi.ndopify.platform.mail

data class Email(
    val sender: Receipient? = null,
    val recipient: Receipient = Receipient(),
    val subject: String = "",
    val body: String = "",
    val language: String? = null,
    val mimeType: String = "text/html",
    val attachments: List<EmailAttachment> = emptyList(),
    val calendar: EmailCalendar? = null,
)
