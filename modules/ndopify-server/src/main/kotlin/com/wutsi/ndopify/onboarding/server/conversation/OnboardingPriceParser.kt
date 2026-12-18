package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import java.math.BigDecimal

/**
 * Parses the monthly rent typed by the agent into a whole amount in the tenant's currency. Accepts plain or grouped
 * digits (`150 000`, `150.000`, `150'000`), compact K/M/G with comma or dot decimals (`152,5K`), an optional trailing
 * tenant symbol or ISO code (case-insensitive) and an optional trailing `/ mois` or `par mois`. Refuses a foreign
 * currency, unreadable or negative input, and amounts below [OnboardingRules.MIN_MONTHLY_RENT] with the copy built by
 * [OnboardingCopy] through [TenantFormatter.compactMoney].
 */
object OnboardingPriceParser {
    private val SPACES = Regex("[\\s\\u00A0\\u202F]+")
    private val MONTH_SUFFIX = Regex("(?i)\\s*(?:/\\s*mois|par\\s+mois)\\s*$")
    private val PLAIN_SINGLE = Regex("^\\d+$")
    private val PLAIN_GROUPED = Regex("^\\d{1,3}(?:[ .,'][0-9]{3})+$")
    private val COMPACT = Regex("^([0-9]+(?:[.,][0-9]+)?)\\s*([kmg])$", RegexOption.IGNORE_CASE)
    private val FOREIGN_SYMBOLS = "€$£¥₹₦₵₽₩₪₫฿¢".toSet()
    private val CURRENCY_CODES = setOf(
        "AED", "AFN", "ALL", "AMD", "ANG", "AOA", "ARS", "AUD", "AWG", "AZN", "BAM", "BBD", "BDT", "BGN", "BHD",
        "BIF", "BMD", "BND", "BOB", "BRL", "BSD", "BTN", "BWP", "BYN", "BZD", "CAD", "CDF", "CHF", "CLP", "CNY",
        "COP", "CRC", "CUP", "CVE", "CZK", "DJF", "DKK", "DOP", "DZD", "EGP", "ERN", "ETB", "EUR", "FJD", "FKP",
        "GBP", "GEL", "GHS", "GIP", "GMD", "GNF", "GTQ", "GYD", "HKD", "HNL", "HTG", "HUF", "IDR", "ILS", "INR",
        "IQD", "IRR", "ISK", "JMD", "JOD", "JPY", "KES", "KGS", "KHR", "KMF", "KPW", "KRW", "KWD", "KYD", "KZT",
        "LAK", "LBP", "LKR", "LRD", "LSL", "LYD", "MAD", "MDL", "MGA", "MKD", "MMK", "MNT", "MOP", "MRU", "MUR",
        "MVR", "MWK", "MXN", "MYR", "MZN", "NAD", "NGN", "NIO", "NOK", "NPR", "NZD", "OMR", "PAB", "PEN", "PGK",
        "PHP", "PKR", "PLN", "PYG", "QAR", "RON", "RSD", "RUB", "RWF", "SAR", "SBD", "SCR", "SDG", "SEK", "SGD",
        "SHP", "SLE", "SOS", "SRD", "SSP", "STN", "SYP", "SZL", "THB", "TJS", "TMT", "TND", "TOP", "TRY", "TTD",
        "TWD", "TZS", "UAH", "UGX", "USD", "UYU", "UZS", "VES", "VND", "VUV", "WST", "XAF", "XCD", "XOF", "XPF",
        "YER", "ZAR", "ZMW", "ZWL",
    )
    private val CURRENCY_SYMBOLS = setOf("FCFA", "CFA")

    fun parseRent(text: String, tenant: TenantEntity, formatter: TenantFormatter): AnswerResult<Long> {
        val collapsed = text.replace(SPACES, " ").trim()
        var value = collapsed.replace(MONTH_SUFFIX, "").trim()
        if (value.isEmpty()) return unreadable(formatter)

        val accepted = listOf(tenant.currencyCode, tenant.currencySymbol)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()

        val tokens = value.split(" ")
        val foreignCode = tokens.any { token ->
            token.length == 3 && token.all { it.isLetter() } && token.uppercase() in CURRENCY_CODES &&
                token.lowercase() !in accepted
        }
        val foreignSymbol = value.any { it in FOREIGN_SYMBOLS && it !in tenant.currencySymbol }
        val foreignNamed = tokens.any { token ->
            token.uppercase() in CURRENCY_SYMBOLS && token.lowercase() !in accepted
        }
        if (foreignCode || foreignSymbol || foreignNamed) {
            return AnswerResult.Invalid(OnboardingCopy.rentForeignCurrencyMessage(formatter))
        }

        value = stripAcceptedCurrency(value, accepted)
        if (value.isEmpty()) return unreadable(formatter)
        val amount = parseAmount(value) ?: return unreadable(formatter)
        if (amount < OnboardingRules.MIN_MONTHLY_RENT) {
            return AnswerResult.Invalid(OnboardingCopy.rentBelowMinimumMessage(formatter))
        }
        return AnswerResult.Valid(amount)
    }

    private fun unreadable(formatter: TenantFormatter) =
        AnswerResult.Invalid(OnboardingCopy.rentInvalidMessage(formatter))

    private fun stripAcceptedCurrency(value: String, accepted: List<String>): String {
        val lower = value.lowercase()
        for (label in accepted.sortedByDescending { it.length }) {
            if (!lower.endsWith(label)) continue
            val before = value.substring(0, value.length - label.length)
            val boundary = before.isEmpty() || !label.last().isLetter() || !before.last().isLetter()
            if (boundary) return before.trim()
        }
        return value
    }

    private fun parseAmount(value: String): Long? {
        COMPACT.matchEntire(value)?.let { match ->
            val number = BigDecimal(match.groupValues[1].replace(',', '.'))
            val shift = when (match.groupValues[2].lowercase()) {
                "k" -> 3
                "m" -> 6
                else -> 9
            }
            return try {
                number.multiply(BigDecimal.TEN.pow(shift)).longValueExact()
            } catch (_: ArithmeticException) {
                null
            }
        }
        if (!PLAIN_SINGLE.matches(value) && !PLAIN_GROUPED.matches(value)) return null
        val digits = value.filter { it.isDigit() }
        return digits.toLongOrNull()
    }
}
