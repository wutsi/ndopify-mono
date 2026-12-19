package com.wutsi.ndopify.match.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.platform.telegram.TelegramButtons
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Nudges an agent over Telegram that its customer liked listings on their public pages that still have no visit: the
 * mirror of `MatchInterestMailet`'s event line, sent as plain text through [TelegramClient] — one `👀` line naming the
 * customer and how many listings (`une annonce` for one, `{n} annonces` for several), then each listing's property line
 * (`{title} - {price}`, no type word, no `Prix :`) — with a `Voir le mandat` button to the search's page on Partner
 * Central, where it organises the visit, and, last, a `Contacter sur WhatsApp` button when the customer has a number.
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
    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity, chatId: Long) {
        val mandate = matches.first().mandate
        val tenant = tenantService.findById(matches.first().tenantId!!)
        val whatsapp = TelegramButtons.whatsapp(customer.whatsappNumber)
        val mandateButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir le mandat", url = "$url/mandates/${mandate.id}")
        }
        client.sendMessage(
            chatId,
            text(matches, customer, TenantFormatter(tenant)),
            TelegramButtons.keyboard(listOf(mandateButton, whatsapp)),
        )
    }

    private fun text(matches: List<MatchEntity>, customer: CustomerEntity, formatter: TenantFormatter): String {
        val count = if (matches.size == 1) "une annonce" else "${matches.size} annonces"
        return (listOf("👀 ${customer.party.fullName()} s'intéresse à $count") +
            matches.map { labels.titleAndPrice(it.listing, formatter) }).joinToString("\n")
    }
}
