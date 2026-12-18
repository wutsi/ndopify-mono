package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TelegramButtonsTest {
    private val whatsapp = TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001")
    private val mandate = TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/1")
    private val offer = TelegramButton("Voir l'offre", url = "https://partner.ndopify.com/offers/5001")
    private val accept = TelegramButton("Accepter", callbackData = "accept:9")
    private val decline = TelegramButton("Refuser", callbackData = "decline:9")

    @Test
    fun `AC3 - the WhatsApp button is ordered last whatever its supplied position`() {
        assertEquals(listOf(mandate, offer, whatsapp), TelegramButtons.keyboard(listOf(whatsapp, mandate, offer)))
        assertEquals(listOf(mandate, offer, whatsapp), TelegramButtons.keyboard(listOf(mandate, whatsapp, offer)))
        assertEquals(listOf(mandate, offer), TelegramButtons.keyboard(listOf(mandate, offer)))
        assertEquals(listOf(mandate, offer), TelegramButtons.keyboard(listOf(mandate, null, offer)))
    }

    @Test
    fun `AC3 - a grouped keyboard moves the WhatsApp button to its own last row`() {
        assertEquals(
            listOf(listOf(accept, decline), listOf(offer), listOf(whatsapp)),
            TelegramButtons.rows(listOf(listOf(accept, decline), listOf(whatsapp, offer))),
        )
        assertEquals(
            listOf(listOf(accept, decline), listOf(offer)),
            TelegramButtons.rows(listOf(listOf(accept, decline), listOf(offer))),
        )
    }

    @Test
    fun `AC3 - the WhatsApp button is built from a number or omitted when blank`() {
        assertEquals(whatsapp, TelegramButtons.whatsapp("+237 6 00 00 00 01"))
        assertEquals(whatsapp, TelegramButtons.whatsapp("  +237 6 00 00 00 01  "))
        assertNull(TelegramButtons.whatsapp(null))
        assertNull(TelegramButtons.whatsapp(""))
        assertNull(TelegramButtons.whatsapp("   "))
    }
}
