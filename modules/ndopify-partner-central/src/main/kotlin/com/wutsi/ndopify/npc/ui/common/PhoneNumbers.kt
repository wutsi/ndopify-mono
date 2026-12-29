package com.wutsi.ndopify.npc.ui.common

/**
 * The platform's WhatsApp numbers, displayed as their users read them: a Cameroon number (`+237 6 77 00 11 22`) is
 * grouped in the local format, any other number stays as stored.
 */
internal object PhoneNumbers {
    private val CAMEROON = Regex("""^\+237(\d)(\d{2})(\d{2})(\d{2})(\d{2})$""")

    fun display(e164: String): String =
        CAMEROON.matchEntire(e164)?.groupValues?.drop(1)?.joinToString(" ", prefix = "+237 ") ?: e164
}
