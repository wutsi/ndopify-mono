package com.wutsi.ndopify.match.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.util.PhoneNumberUtils
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the agent over Telegram that its own inventory was proposed to its customer without it acting: the customer's
 * name and how many properties, then each property's one line (`{title} - {price}`, no type word, no `Prix :`).
 *
 * The buttons contact the customer on WhatsApp when it has a number, then open the mandate on Partner Central.
 *
 * The message is text-only, with no listing photo: a batch has several properties, and `ListingTelegramSender` carries
 * one. This is a deliberate departure from `ListingInterestBotlet`.
 *
 * [send]'s recipient is the agent's chat, from #135's link (`AgentTelegramService.chatId`), never the agent's e-mail.
 * Telegram refusing the message throws ([com.wutsi.ndopify.platform.telegram.TelegramException]): the notifier then
 * falls back to the e-mail.
 */
@Service
class MatchAutoProposedBotlet(
    private val tenantService: TenantService,
    private val labels: ListingTelegramLabels,
    private val client: TelegramClient,
) {
    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity, chatId: Long) {
        val tenant = tenantService.findById(matches.first().tenantId!!)
        val whatsapp = customer.whatsappNumber?.trim()?.ifBlank { null }?.let { number ->
            TelegramButton("Contacter sur WhatsApp", url = PhoneNumberUtils.toWhatsappUrl(number))
        }
        val mandateButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir le mandat", url = "$url/mandates/${matches.first().mandate.id}")
        }
        client.sendMessage(
            chatId,
            text(matches, customer, TenantFormatter(tenant)),
            listOfNotNull(whatsapp, mandateButton),
        )
    }

    private fun text(matches: List<MatchEntity>, customer: CustomerEntity, formatter: TenantFormatter): String =
        listOf(
            if (matches.size == 1) {
                "📨 1 bien de votre portefeuille a été proposé à ${customer.party.fullName()} :"
            } else {
                "📨 ${matches.size} biens de votre portefeuille ont été proposés à ${customer.party.fullName()} :"
            },
        ).plus(matches.map { labels.titleAndPrice(it.listing, formatter) }).joinToString("\n")
}
