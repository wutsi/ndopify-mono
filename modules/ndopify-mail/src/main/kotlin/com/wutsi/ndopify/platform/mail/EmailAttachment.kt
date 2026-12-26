package com.wutsi.ndopify.platform.mail

/** An e-mail attachment held in memory: its file name, its bytes and their content type. */
data class EmailAttachment(
    val name: String,
    val content: ByteArray,
    val contentType: String = "application/octet-stream",
)
