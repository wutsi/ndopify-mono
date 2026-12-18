package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.util.PhoneNumberUtils

/**
 * The one place Telegram keyboards are assembled: it owns the contact button's label, builds it, and orders every
 * keyboard so `Contacter sur WhatsApp` is always the last button (#744).
 */
object TelegramButtons {
    const val WHATSAPP = "Contacter sur WhatsApp"

    /** The WhatsApp contact button for [number], or null when the number is null or blank. */
    fun whatsapp(number: String?): TelegramButton? =
        number?.trim()?.ifBlank { null }?.let { TelegramButton(WHATSAPP, url = PhoneNumberUtils.toWhatsappUrl(it)) }

    /**
     * Drops nulls, keeps every other button in its supplied order, and moves each `Contacter sur WhatsApp` button to
     * the end.
     */
    fun keyboard(buttons: List<TelegramButton?>): List<TelegramButton> {
        val present = buttons.filterNotNull()
        val (whatsapp, others) = present.partition { it.text == WHATSAPP }
        return others + whatsapp
    }

    /**
     * Orders grouped rows for `sendMessageRows`: drops empty rows, keeps the other buttons in their rows and order,
     * and puts each `Contacter sur WhatsApp` button in its own final row.
     */
    fun rows(rows: List<List<TelegramButton>>): List<List<TelegramButton>> {
        val present = rows.filter { it.isNotEmpty() }
        val whatsapp = present.flatten().filter { it.text == WHATSAPP }
        if (whatsapp.isEmpty()) {
            return present
        }
        val others = present.map { row -> row.filterNot { it.text == WHATSAPP } }.filter { it.isNotEmpty() }
        return others + whatsapp.map { listOf(it) }
    }
}
