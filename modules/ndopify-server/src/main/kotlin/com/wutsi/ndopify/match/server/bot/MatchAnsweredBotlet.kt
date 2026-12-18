package com.wutsi.ndopify.match.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.mail.MatchAnsweredLabels
import com.wutsi.ndopify.platform.telegram.TelegramButtons
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service
import java.util.Locale

/**
 * Tells the search agent over Telegram that its customer answered a proposed match: the mirror of
 * `MatchAnsweredMailet`'s answer, sent as plain text through [TelegramClient]. The message is an event line
 * (`✅` / `❌` naming the customer and the answer), then the listing's one property line (without a type word nor a
 * `Prix :` label), then a rejection's reason and comment when present.
 *
 * The buttons open the mandate on Partner Central, then contact the customer on WhatsApp when it has a number. The
 * reason is capitalised here, for Telegram only: the shared [MatchAnsweredLabels] keep their lowercase wording for the
 * e-mail.
 *
 * [send]'s recipient is the agent's chat, from #135's link (`AgentTelegramService.chatId`), never the agent's e-mail.
 * Telegram refusing the message throws ([com.wutsi.ndopify.platform.telegram.TelegramException]): the notifier then
 * falls back to the e-mail.
 */
@Service
class MatchAnsweredBotlet(
    private val tenantService: TenantService,
    private val labels: ListingTelegramLabels,
    private val client: TelegramClient,
) {
    fun send(match: MatchEntity, customer: CustomerEntity, agent: AgentEntity, chatId: Long) {
        val tenant = tenantService.findById(match.tenantId!!)
        val whatsapp = TelegramButtons.whatsapp(customer.whatsappNumber)
        val mandateButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir le mandat", url = "$url/mandates/${match.mandate.id}")
        }
        client.sendMessage(
            chatId,
            text(match, customer, TenantFormatter(tenant)),
            TelegramButtons.keyboard(listOf(mandateButton, whatsapp)),
        )
    }

    private fun text(match: MatchEntity, customer: CustomerEntity, formatter: TenantFormatter): String {
        val accepted = match.status == MatchStatus.ACCEPTED
        val lines = mutableListOf(
            "${if (accepted) "✅" else "❌"} ${customer.party.fullName()} a " +
                "${if (accepted) "accepté" else "refusé"} la proposition",
            labels.titleAndPrice(match.listing, formatter),
        )
        val reason = MatchAnsweredLabels.rejectionReason(match.rejectionReasonCode)?.capitalise()
        val comment = match.rejectionReason?.ifBlank { null }
        when {
            reason != null && comment != null -> lines.add("Motif : $reason · « $comment »")
            reason != null -> lines.add("Motif : $reason")
            comment != null -> lines.add("Commentaire : « $comment »")
        }
        return lines.joinToString("\n")
    }

    // "Trop cher": French capitalisation of the shared labels' lowercase reason, Telegram only
    private fun String.capitalise(): String =
        replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRENCH) else it.toString() }
}
