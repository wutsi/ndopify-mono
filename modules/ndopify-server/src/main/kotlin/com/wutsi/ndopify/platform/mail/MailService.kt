package com.wutsi.ndopify.platform.mail

import jakarta.activation.DataHandler
import jakarta.mail.Message
import jakarta.mail.MessagingException
import jakarta.mail.Part
import jakarta.mail.internet.MimeBodyPart
import jakarta.mail.internet.MimeMessage
import jakarta.mail.internet.MimeMultipart
import jakarta.mail.util.ByteArrayDataSource
import org.springframework.mail.MailSendException
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.JavaMailSenderImpl
import java.util.Date

class MailService(
    private val mail: JavaMailSender,
    private val from: String = "no-reply@wutsi.com",
) {
    /**
     * Sends the message through the configured transport. Each send takes its own transport; JavaMail generates the
     * `Message-ID` in `saveChanges()`.
     */
    fun send(email: Email) {
        val sender = mail as JavaMailSenderImpl
        try {
            val msg = createMessage(email)
            val transport = sender.session.getTransport(protocol(sender))
            try {
                transport.connect(
                    sender.host,
                    sender.port,
                    sender.username?.ifEmpty { null },
                    sender.password?.ifEmpty { null },
                )
                prepare(msg)
                transport.sendMessage(msg, msg.allRecipients)
            } finally {
                runCatching { transport.close() }
            }
        } catch (ex: MessagingException) {
            throw MailSendException("Mail server connection failed", ex)
        }
    }

    private fun protocol(sender: JavaMailSenderImpl): String =
        sender.protocol ?: sender.session.getProperty("mail.transport.protocol") ?: "smtp"

    // What JavaMailSenderImpl does before handing the message to the transport: a sent date and saveChanges() (Spring's
    // doSend(), which we bypass to keep its transport).
    private fun prepare(msg: MimeMessage) {
        if (msg.sentDate == null) {
            msg.sentDate = Date()
        }
        msg.saveChanges()
    }

    private fun createMessage(message: Email): MimeMessage {
        val msg = mail.createMimeMessage()

        // Headers
        message.sender?.let { sender ->
            // An agent's name in the display name, on the platform's authenticated address: a foreign address in
            // From would break SPF / DKIM / DMARC and be read as spoofing. No Reply-To on purpose: replies go nowhere.
            val address = sender.email.ifBlank { from }
            msg.setFrom(Receipient(email = address, displayName = sender.displayName).toInternetAddress())
        }
        msg.addRecipients(
            Message.RecipientType.TO,
            arrayOf(message.recipient.toInternetAddress())
        )

        if (message.language != null) {
            msg.contentLanguage = arrayOf(message.language)
        }

        // Subject
        msg.subject = message.subject

        // Body
        if (message.attachments.isEmpty()) {
            msg.setContent(message.body, message.mimeType)
        } else {
            val parts = MimeMultipart()
            val body = MimeBodyPart()
            body.setContent(message.body, message.mimeType)
            body.setDisposition(Part.INLINE)
            parts.addBodyPart(body)

            // Attachment
            message.attachments.forEach { attachment ->
                val part = MimeBodyPart()
                part.dataHandler = DataHandler(ByteArrayDataSource(attachment.content, attachment.contentType))
                part.fileName = attachment.name
                part.disposition = Part.ATTACHMENT
                parts.addBodyPart(part)
            }
            msg.setContent(parts)
        }
        return msg
    }
}
