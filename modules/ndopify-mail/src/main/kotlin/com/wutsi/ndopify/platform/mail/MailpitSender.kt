package com.wutsi.ndopify.platform.mail

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.springframework.mail.MailSendException
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Base64

/**
 * Sends an [Email] addressed to the QA domain to Mailpit's HTTP send API (`POST /api/v1/send`) with basic
 * authentication, the TEST-only Mailpit path selected by `ndopify.mail.mailpit.enabled` in ndopify-server.
 *
 * [qaDomain] is the domain an address must have for [handles] to route it here (the address's domain part, trimmed and
 * compared case-insensitively); an address at any other domain never takes this path and stays on SMTP ([MailService]).
 * The message keeps its sender (address and display name; an empty address falls back to `from`), recipient, subject,
 * `Content-Language` header when set, HTML body and attachments (name, content type and bytes). Mailpit's HTTP send API
 * has no calendar field, so [Email.calendar] is not sent: a QA-domain visit e-mail arrives with its HTML body and
 * attachments but without its iCalendar part, while SMTP copies keep it (the accepted TEST-only limitation of PRD-011).
 *
 * One attempt, no retry and no SMTP fallback: a connection failure or a non-2xx answer throws [MailSendException], like
 * an SMTP failure, which the after-commit listeners log without failing the action. Neither the exception nor its
 * message carries the credentials.
 */
class MailpitSender(
    url: String,
    user: String,
    password: String,
    qaDomain: String,
    private val client: HttpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(),
) {
    companion object {
        private val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(10)
        private val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(10)

        const val SEND_PATH = "/api/v1/send"
    }

    /** The QA domain, trimmed, without a leading `@`, lowercased, matched against an address's domain part. */
    private val domain: String = qaDomain.trim().removePrefix("@").lowercase()
    private val endpoint: URI
    private val authorization: String
    private val mapper = jacksonObjectMapper().setSerializationInclusion(JsonInclude.Include.NON_NULL)

    init {
        require(domain.isNotBlank()) {
            "ndopify.mail.mailpit.qa-domain is required when ndopify.mail.mailpit.enabled is true"
        }
        require(url.isNotBlank()) {
            "ndopify.mail.mailpit.url is required when ndopify.mail.mailpit.enabled is true"
        }
        require(user.isNotBlank()) {
            "ndopify.mail.mailpit.user is required when ndopify.mail.mailpit.enabled is true"
        }
        require(password.isNotBlank()) {
            "ndopify.mail.mailpit.password is required when ndopify.mail.mailpit.enabled is true"
        }
        endpoint = URI.create(url.trimEnd('/') + SEND_PATH)
        authorization = "Basic " + Base64.getEncoder().encodeToString("$user:$password".toByteArray(Charsets.UTF_8))
    }

    /** True when [recipient]'s address is at the configured QA domain; the only condition for the Mailpit path. */
    fun handles(recipient: Receipient): Boolean =
        recipient.email.trim().substringAfterLast('@', "").equals(domain, ignoreCase = true)

    fun send(email: Email, from: String) {
        val request = HttpRequest.newBuilder(endpoint)
            .timeout(REQUEST_TIMEOUT)
            .header("Authorization", authorization)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload(email, from))))
            .build()
        val response = try {
            client.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            throw MailSendException("Mailpit request interrupted", ex)
        } catch (ex: IOException) {
            throw MailSendException("Mailpit request failed", ex)
        }
        if (response.statusCode() / 100 != 2) {
            throw MailSendException("Mailpit rejected the e-mail: HTTP ${response.statusCode()} ${response.body()}")
        }
    }

    private fun payload(email: Email, from: String): MailpitSendRequest {
        val sender = email.sender ?: Receipient()
        val fromAddress = Receipient(email = sender.email.ifBlank { from }, displayName = sender.displayName)
            .toInternetAddress()
        val toAddress = email.recipient.toInternetAddress()
        return MailpitSendRequest(
            from = MailpitAddress(fromAddress.address, fromAddress.personal?.takeIf { it.isNotBlank() }),
            to = listOf(MailpitAddress(toAddress.address, toAddress.personal?.takeIf { it.isNotBlank() })),
            subject = email.subject,
            html = email.body,
            headers = email.language?.let { mapOf("Content-Language" to it) },
            attachments = email.attachments.takeIf { it.isNotEmpty() }?.map {
                MailpitAttachment(
                    filename = it.name,
                    contentType = it.contentType,
                    content = Base64.getEncoder().encodeToString(it.content),
                )
            },
        )
    }

    private data class MailpitSendRequest(
        @get:JsonProperty("From") val from: MailpitAddress,
        @get:JsonProperty("To") val to: List<MailpitAddress>,
        @get:JsonProperty("Subject") val subject: String,
        @get:JsonProperty("HTML") val html: String,
        @get:JsonProperty("Headers") val headers: Map<String, String>?,
        @get:JsonProperty("Attachments") val attachments: List<MailpitAttachment>?,
    )

    private data class MailpitAddress(
        @get:JsonProperty("Email") val email: String,
        @get:JsonProperty("Name") val name: String?,
    )

    private data class MailpitAttachment(
        @get:JsonProperty("Filename") val filename: String,
        @get:JsonProperty("ContentType") val contentType: String,
        @get:JsonProperty("Content") val content: String,
    )
}
