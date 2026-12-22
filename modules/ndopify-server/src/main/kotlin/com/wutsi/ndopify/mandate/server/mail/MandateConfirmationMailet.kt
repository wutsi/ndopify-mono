package com.wutsi.ndopify.mandate.server.mail

import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.service.MandateConfirmationService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * The French e-mail that asks a public form's customer to confirm the submitted address: one link to the public
 * portal confirmation page, built from the tenant's `publicPortalUrl`. A tenant without that URL cannot build a link,
 * so nothing is sent and a warning names the tenant and mandate (never the token nor the address) instead of hanging.
 */
@Service
class MandateConfirmationMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val mandateService: MandateService,
    private val customerService: CustomerService,
    private val confirmationService: MandateConfirmationService,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MandateConfirmationMailet::class.java)
        const val TEMPLATE = "/mail/mandate/confirmation.mjml"
        const val SUBJECT = "Confirmez votre adresse e-mail — {{tenant_name}}"
    }

    fun send(mandateId: Long, token: String) {
        val mandate = mandateService.findById(mandateId)
        val tenant = tenantService.findById(mandate.tenantId!!)
        val baseUrl = tenant.publicPortalUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        if (baseUrl == null) {
            LOGGER.warn(
                "Mandate confirmation e-mail not sent: tenant_id={} mandate_id={} has no publicPortalUrl",
                tenant.id,
                mandateId,
            )
            return
        }

        val customer = customerService.findById(mandate.customerId)
        val party = customer.party
        val fullName = party.fullName()
        mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = MandateMailLabels.mandateSubject(SUBJECT.replace("{{tenant_name}}", tenant.name), mandateId),
                language = "fr",
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "confirm_url" to "$baseUrl/confirm-mandate?token=$token",
                        "ttl_hours" to confirmationService.ttlHours,
                    ),
                ),
            )
        )
    }
}
