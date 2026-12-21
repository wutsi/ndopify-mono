package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Rules of *Ma performance*: the `?period=` translation, the period URLs, percentage rounding, activity and the
 * closed-deals total.
 *
 * `?period=all` selects all time; `12m`, absent or any unknown value selects the trailing 12 months (the default).
 * A rate is a whole percentage rounded half-up, formatted through the tenant formatter plus a no-break space and `%`;
 * a zero denominator reads a dash (`—`). A type is active only when it has answered assignments, mandates taken on
 * or assigned visits.
 */
object PerformanceRules {
    private const val ALL_TIME_VALUE = "all"
    private val TYPES = listOf(ListingType.RENTAL, ListingType.SALE)

    /**
     * The performance rows of Location (`RENTAL`) then Vente (`SALE`), in that order: a missing type is zero-filled
     * and any other listing type is ignored.
     */
    fun byType(performances: List<AgentStats>?): List<AgentStats> =
        TYPES.map { type ->
            performances?.firstOrNull { it.listingType == type } ?: AgentStats(listingType = type)
        }

    fun period(value: String?): AgentStatsPeriod =
        if (value == ALL_TIME_VALUE) AgentStatsPeriod.ALL_TIME else AgentStatsPeriod.LAST_12_MONTHS

    /** The page URL of [period]: `/performance` for the default 12 months, `/performance?period=all` for all time. */
    fun url(period: AgentStatsPeriod): String =
        if (period == AgentStatsPeriod.ALL_TIME) "/performance?period=all" else "/performance"

    /** The whole percentage of [numerator] over [denominator], rounded half-up; null at a zero denominator. */
    fun percent(numerator: Int, denominator: Int): Int? {
        if (denominator == 0) return null
        return BigDecimal.valueOf(numerator.toLong())
            .multiply(BigDecimal(100))
            .divide(BigDecimal.valueOf(denominator.toLong()), 0, RoundingMode.HALF_UP)
            .toInt()
    }

    /** The formatted percentage (`78\u00A0%`), or `—` at a zero denominator. */
    fun rate(numerator: Int, denominator: Int, formatter: TenantFormatter): String {
        val value = percent(numerator, denominator) ?: return "—"
        return formatter.count(value.toLong()) + "\u00A0%"
    }

    /** The formatted `numerator sur denominator` count, both sides through the tenant formatter. */
    fun fraction(numerator: Int, denominator: Int, formatter: TenantFormatter): String =
        "${formatter.count(numerator.toLong())} sur ${formatter.count(denominator.toLong())}"

    /**
     * The assignments answered count: the current assignment field, falling back to the deprecated legacy field
     * when an older server omits it.
     */
    fun answered(performance: AgentStats): Int = performance.answeredAssignments ?: performance.answeredOffers

    /**
     * The accepted assignments count: the current assignment field, falling back to the deprecated legacy field
     * when an older server omits it.
     */
    fun accepted(performance: AgentStats): Int = performance.acceptedAssignments ?: performance.acceptedOffers

    /** True when the type has answered assignments, mandates taken on or assigned visits. */
    fun active(performance: AgentStats): Boolean =
        answered(performance) > 0 || performance.mandatesTakenOn > 0 || performance.assignedVisits > 0

    /**
     * The tenant-formatted short money of a closed-deals total: `null` when the server omitted the field (an older
     * server), so the view omits the total row instead of showing a false zero; `0` formats as the tenant's zero.
     */
    fun total(value: Long?, formatter: TenantFormatter): String? =
        value?.let { formatter.compactMoney(it) }
}
