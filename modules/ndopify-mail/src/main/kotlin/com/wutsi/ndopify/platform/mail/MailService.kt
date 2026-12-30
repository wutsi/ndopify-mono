package com.wutsi.ndopify.platform.mail

import jakarta.activation.DataHandler
import jakarta.mail.Message
import jakarta.mail.MessagingException
import jakarta.mail.Multipart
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
    val from: String = "no-reply@wutsi.com",
    private val mailpit: MailpitSender? = null,
) {
    /**
     * Sends the message through the configured transport: an address at the [MailpitSender]'s QA domain takes
     * Mailpit's HTTP send API when one is configured (TEST only), every other address SMTP — no recipient ever takes
     * the other path. Each SMTP send takes its own transport; JavaMail generates the `Message-ID` in `saveChanges()`.
     */
    fun send(email: Email) {
        if (mailpit != null && mailpit.handles(email.recipient)) {
            mailpit.send(email, from)
            return
        }
        sendSmtp(email)
    }

    private fun sendSmtp(email: Email) {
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
        if (message.calendar == null && message.attachments.isEmpty()) {
            msg.setContent(message.body, message.mimeType)
        } else {
            msg.setContent(createContent(message))
        }
        return msg
    }

    /**
     * The message body: the HTML body alone, a `multipart/alternative` of the HTML body and the iTIP calendar part
     * when there is one (beside the HTML, never an attachment), and any attachments in a `multipart/mixed` around it.
     */
    private fun createContent(message: Email): Multipart {
        val body = MimeBodyPart()
        body.setContent(message.body, message.mimeType)
        body.setDisposition(Part.INLINE)

        val calendar = message.calendar
        val bodyPart = if (calendar != null) {
            val alternative = MimeMultipart("alternative")
            alternative.addBodyPart(body)
            alternative.addBodyPart(calendarPart(calendar))
            if (message.attachments.isEmpty()) {
                return alternative
            }
            MimeBodyPart().apply { setContent(alternative) }
        } else {
            body
        }

        val mixed = MimeMultipart()
        mixed.addBodyPart(bodyPart)
        message.attachments.forEach { mixed.addBodyPart(attachmentPart(it)) }
        return mixed
    }

    private fun calendarPart(calendar: EmailCalendar): MimeBodyPart =
        MimeBodyPart().apply {
            dataHandler = DataHandler(ByteArrayDataSource(calendar.content, calendar.contentType))
            disposition = Part.INLINE
        }

    private fun attachmentPart(attachment: EmailAttachment): MimeBodyPart =
        MimeBodyPart().apply {
            dataHandler = DataHandler(ByteArrayDataSource(attachment.content, attachment.contentType))
            fileName = attachment.name
            disposition = Part.ATTACHMENT
        }
}
