package com.wutsi.ndopify.match.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.util.PhoneNumberUtils
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the agent over Telegram that its customer asked for a listing on its public page: the mirror of
 * `MatchInterestMailet`'s event line, sent as plain text through [TelegramClient] — the event line naming the
 * customer, then the listing's one property line (`{title} - {price}`, no type word, no `Prix :`) — with a
 * `Contacter sur WhatsApp` button (when the customer has a number) and a `Voir le mandat` one to the search's page on
 * Partner Central, where it organises the visit.
 *
 * [send]'s recipient is the agent's chat, from #135's link (`AgentTelegramService.chatId`), never the agent's e-mail.
 * Telegram refusing the message throws ([com.wutsi.ndopify.platform.telegram.TelegramException]): the notifier then
 * falls back to the e-mail.
 */
@Service
class MatchInterestBotlet(
    private val tenantService: TenantService,
    private val labels: ListingTelegramLabels,
    private val client: TelegramClient,
) {
    fun send(agent: AgentEntity, customer: CustomerEntity, mandate: MandateEntity, listing: ListingEntity, chatId: Long) {
        val tenant = tenantService.findById(mandate.tenantId!!)
        val whatsapp = customer.whatsappNumber?.trim()?.ifBlank { null }?.let { number ->
            TelegramButton("Contacter sur WhatsApp", url = PhoneNumberUtils.toWhatsappUrl(number))
        }
        val mandateButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir le mandat", url = "$url/mandates/${mandate.id}")
        }
        client.sendMessage(
            chatId,
            text(customer, listing, TenantFormatter(tenant)),
            listOfNotNull(whatsapp, mandateButton),
        )
    }

    private fun text(customer: CustomerEntity, listing: ListingEntity, formatter: TenantFormatter): String =
        listOf(
            "👀 ${customer.party.fullName()} s'intéresse à une annonce",
            labels.titleAndPrice(listing, formatter),
        ).joinToString("\n")
}
