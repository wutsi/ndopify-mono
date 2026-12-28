package com.wutsi.ndopify.mandate.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.mandate.server.service.MandateTypeEmoji
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Offers a mandate to an agent over Telegram: the event line `🔑 Nouveau mandat` for a Listing mandate or
 * `🔍 Nouveau mandat` for a Search mandate, the mandate line (criteria, neighbourhoods, compact price), the buyer's
 * purchase details line when present (financing and documents), then the
 * assignment's expiry. The assignment stays short on purpose — the agent decides from the buttons.
 *
 * The message is plain text with the two callback rows `Accepter` / `Refuser`, which answer the assignment, then a
 * `Voir détails` button to the assignment's card on Partner Central's home page when the tenant has a `partnerCentralUrl`.
 * It stays text-only so its callback can edit `message.text`. [send]'s recipient is the agent's chat, from #135's link
 * (`AgentTelegramService.chatId`), never the agent's e-mail. Telegram refusing the message throws
 * ([com.wutsi.ndopify.platform.telegram.TelegramException]): the notifier then falls back to the e-mail.
 */
@Service
class AssignmentBotlet(
    private val tenantService: TenantService,
    private val labels: MandateTelegramLabels,
    private val client: TelegramClient,
) {
    fun send(assignment: AssignmentEntity, agent: AgentEntity, chatId: Long) {
        val mandate = assignment.mandate
        val tenant = tenantService.findById(mandate.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val details = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            listOf(TelegramButton("Voir détails", url = "$url/#assignment-${assignment.id}"))
        }
        val rows = listOfNotNull(
            listOf(
                TelegramButton(
                    "Accepter",
                    TelegramAssignmentCallback.data(TelegramAssignmentCallback.Action.ACCEPT, assignment.id!!),
                ),
                TelegramButton(
                    "Refuser",
                    TelegramAssignmentCallback.data(TelegramAssignmentCallback.Action.DECLINE, assignment.id!!),
                ),
            ),
            details,
        )
        val expiresAt = assignment.expiresAt
        val lines = listOf("${MandateTypeEmoji.of(mandate.mandateType)} Nouveau mandat", labels.line(mandate, formatter)) +
            listOfNotNull(purchaseLine(mandate)) +
            "Expire le ${formatter.date(expiresAt)} à ${formatter.time(expiresAt)}."
        client.sendMessageRows(chatId, lines.joinToString("\n"), rows)
    }

    // The purchase answers on its own line: financing first, then the documents the buyer requires.
    private fun purchaseLine(mandate: MandateEntity): String? =
        listOfNotNull(
            MandateMailLabels.financingType(mandate)?.let { "Financement : $it" },
            MandateMailLabels.titleDocuments(mandate)?.let { "Documents : $it" },
        ).joinToString(" · ").ifBlank { null }
}
