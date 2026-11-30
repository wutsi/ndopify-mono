package com.wutsi.ndopify.npc.ui.mandate

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * The commission rate's text form on the contract page: a percentage of the base the mandate states, 1..20 with two
 * decimals at most, typed with a comma or a dot. Mirrors ndopify-server's `CommissionRates` (its bounds included) and
 * the server re-checks every value.
 */
object MandateRates {
    const val MIN = 1.0
    const val MAX = 20.0
    private const val MAX_SCALE = 2

    /** The rate as typed, or null for anything that isn't 1..20 with two decimals at most. */
    fun parse(value: String): Double? =
        value.trim().replace(" ", "").replace("\u00A0", "").replace("\u202F", "")
            .replace(',', '.')
            .toBigDecimalOrNull()
            ?.takeIf { it.scale() <= MAX_SCALE && it >= BigDecimal.valueOf(MIN) && it <= BigDecimal.valueOf(MAX) }
            ?.toDouble()

    /** "8,33" / "5": the tenant's decimal separator, two decimals at most, trailing zeros dropped. */
    fun format(rate: Double, separator: String): String =
        DecimalFormat("0.##", DecimalFormatSymbols(Locale.ROOT).apply { decimalSeparator = separator[0] })
            .format(BigDecimal.valueOf(rate).setScale(MAX_SCALE, RoundingMode.HALF_UP))
}
