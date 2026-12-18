package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/** The availability answers offered as buttons. [OTHER] asks the agent to type a date instead of resolving one. */
enum class AvailabilityChoice { NOW, ONE_MONTH, THREE_MONTHS, OTHER }

/** The outcome of reading a typed availability date: the resolved [value] or the French [message] to re-ask. */
sealed interface DateResult {
    data class Valid(val value: LocalDate) : DateResult
    data class Invalid(val message: String) : DateResult
}

/**
 * Availability resolution: today and relative choices in the tenant's time zone (month-end clamped by
 * [LocalDate.plusMonths]), and typed dates accepted as strict `dd/MM/uuuu` (or the tenant's numeric `dateFormat`)
 * within today and twelve months ahead.
 */
object OnboardingAvailability {
    private const val DEFAULT_PATTERN = "dd/MM/uuuu"
    private val NUMERIC_PATTERN = Regex("^[dMyu/.\\- ]+$")
    private val SPACES = Regex("\\s+")

    /** Today's calendar date in [tenant]'s time zone, as [clock] reads it. */
    fun today(tenant: TenantEntity, clock: Clock): LocalDate =
        LocalDate.now(clock.withZone(ZoneId.of(tenant.timeZone.ifBlank { "Africa/Douala" })))

    /** The date [kind] resolves to from [today]; null only for [AvailabilityChoice.OTHER], which asks a typed date. */
    fun choice(kind: AvailabilityChoice, today: LocalDate): LocalDate? = when (kind) {
        AvailabilityChoice.NOW -> today
        AvailabilityChoice.ONE_MONTH -> today.plusMonths(1)
        AvailabilityChoice.THREE_MONTHS -> today.plusMonths(3)
        AvailabilityChoice.OTHER -> null
    }

    /**
     * Parses a typed availability date strictly as `dd/MM/uuuu`, or as the tenant's numeric `dateFormat` when it
     * differs (ex: `dd.MM.yyyy`). A malformed or non-real date gets [OnboardingCopy.DATE_INVALID]; a real date outside
     * `today..today.plusMonths(12)` gets [OnboardingCopy.DATE_OUT_OF_RANGE]. [formatter] is accepted for the shared
     * signature; only the pattern is read from the tenant row.
     */
    fun parseDate(text: String, tenant: TenantEntity, today: LocalDate, formatter: TenantFormatter): DateResult {
        val input = text.trim().replace(SPACES, " ")
        if (input.isEmpty()) return DateResult.Invalid(OnboardingCopy.DATE_INVALID)
        val date = parse(input, DEFAULT_PATTERN)
            ?: tenantNumericPattern(tenant.dateFormat)?.let { parse(input, it) }
            ?: return DateResult.Invalid(OnboardingCopy.DATE_INVALID)
        val last = today.plusMonths(12)
        if (date.isBefore(today) || date.isAfter(last)) {
            return DateResult.Invalid(OnboardingCopy.DATE_OUT_OF_RANGE)
        }
        return DateResult.Valid(date)
    }

    private fun tenantNumericPattern(dateFormat: String): String? {
        val raw = dateFormat.trim()
        if (raw.isEmpty() || !NUMERIC_PATTERN.matches(raw)) return null
        if (!raw.contains('d') || !raw.contains('M') || !(raw.contains('y') || raw.contains('u'))) return null
        val strict = raw.replace('y', 'u')
        return strict.takeIf { it != DEFAULT_PATTERN }
    }

    private fun parse(input: String, pattern: String): LocalDate? = try {
        val formatter = DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)
        LocalDate.parse(input, formatter)
    } catch (_: DateTimeParseException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
