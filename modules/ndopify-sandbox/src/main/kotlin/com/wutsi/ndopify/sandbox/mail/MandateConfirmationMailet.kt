package com.wutsi.ndopify.sandbox.mail

import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.sandbox.endpoint.MandateEndpoints
import com.wutsi.ndopify.sandbox.world.SandboxTenant
import org.slf4j.LoggerFactory
import org.springframework.mail.MailException
import org.springframework.stereotype.Service

/**
 * The server's mandate confirmation e-mail: its template, with the subject and the values the server's own mailet of the
 * same name gives. Change both together.
 */
@Service
class MandateConfirmationMailet(
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MandateConfirmationMailet::class.java)
        private const val TEMPLATE = "/mail/mandate/confirmation.mjml"
    }

    /**
     * Sends the e-mail whose link carries [token]. A mail failure never fails the form, as on the server: it is one log
     * line, without the address nor the link.
     */
    fun send(request: CreateMandateRequest, token: String) {
        val tenant = SandboxTenant.tenant()
        val fullName = "${request.firstName} ${request.lastName}".trim()
        val email = Email(
            recipient = Receipient(email = request.email, displayName = fullName),
            subject = "Confirmez votre adresse e-mail — ${tenant.name} · mandat ${MandateEndpoints.CREATED_MANDATE_ID}",
            language = "fr",
            body = mailBodyResolver.resolve(
                path = TEMPLATE,
                context = mapOf(
                    "tenant_logo_url" to tenant.logoUrl,
                    "tenant_name" to tenant.name,
                    "recipient_name" to fullName,
                    "confirm_url" to "${SandboxTenant.PUBLIC_PORTAL_URL}/confirm-mandate?token=$token",
                    "ttl_hours" to MandateEndpoints.CONFIRMATION_TTL_HOURS,
                ),
            ),
        )
        try {
            mailService.send(email)
        } catch (ex: MailException) {
            // The class name only: a mail error's message can quote the address
            LOGGER.warn(
                "mail-not-sent template={} cause={}: is the sandbox's inbox running?",
                TEMPLATE,
                (ex.cause ?: ex).javaClass.simpleName,
            )
        }
    }
}
