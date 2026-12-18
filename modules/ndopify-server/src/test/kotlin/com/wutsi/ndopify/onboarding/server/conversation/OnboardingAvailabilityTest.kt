package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import org.junit.jupiter.api.DisplayName
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingAvailabilityTest {
    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
    )
    private val formatter = TenantFormatter(tenant)
    private val clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 18)

    @Test
    fun `AC4 - relative choices resolve in the tenant time zone`() {
        assertEquals(today, OnboardingAvailability.today(tenant, clock))
        assertEquals(today, OnboardingAvailability.choice(AvailabilityChoice.NOW, today))
        assertEquals(LocalDate.of(2027, 1, 18), OnboardingAvailability.choice(AvailabilityChoice.ONE_MONTH, today))
        assertEquals(LocalDate.of(2027, 3, 18), OnboardingAvailability.choice(AvailabilityChoice.THREE_MONTHS, today))
        assertNull(OnboardingAvailability.choice(AvailabilityChoice.OTHER, today))

        // 23:30 UTC is already the next day in Douala (UTC+1)
        val late = Clock.fixed(Instant.parse("2026-12-18T23:30:00Z"), ZoneOffset.UTC)
        assertEquals(LocalDate.of(2026, 12, 19), OnboardingAvailability.today(tenant, late))
        assertEquals(
            LocalDate.of(2026, 12, 19),
            OnboardingAvailability.choice(AvailabilityChoice.NOW, OnboardingAvailability.today(tenant, late)),
        )
    }

    @Test
    fun `AC4 - month-end clamps to the month's last day`() {
        val january31 = LocalDate.of(2026, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 28), OnboardingAvailability.choice(AvailabilityChoice.ONE_MONTH, january31))
        assertEquals(LocalDate.of(2026, 4, 30), OnboardingAvailability.choice(AvailabilityChoice.THREE_MONTHS, january31))

        // 23:30 UTC on 31 January is already 1 February in Douala
        val late = Clock.fixed(Instant.parse("2026-01-31T23:30:00Z"), ZoneOffset.UTC)
        assertEquals(LocalDate.of(2026, 2, 1), OnboardingAvailability.today(tenant, late))
        assertEquals(
            LocalDate.of(2026, 1, 31),
            OnboardingAvailability.today(tenant.copy(timeZone = "UTC"), late),
        )
    }

    @Test
    @DisplayName("AC4 - typed dates accept JJ/MM/AAAA within today and 12 months")
    fun `AC4 - typed dates accept JJ MM AAAA within today and 12 months`() {
        val parsed = OnboardingAvailability.parseDate("15/01/2027", tenant, today, formatter)
        assertEquals(DateResult.Valid(LocalDate.of(2027, 1, 15)), parsed)
        assertTrue(parsed is DateResult.Valid)
        assertEquals("15 janv. 2027", formatter.date(parsed.value))
        assertEquals(
            "Disponible à partir du 15 janv. 2027.",
            OnboardingCopy.availabilityConfirmation(parsed.value, formatter),
        )

        assertEquals(
            DateResult.Valid(today),
            OnboardingAvailability.parseDate("18/12/2026", tenant, today, formatter),
        )
        assertEquals(
            DateResult.Valid(LocalDate.of(2027, 12, 18)),
            OnboardingAvailability.parseDate("18/12/2027", tenant, today, formatter),
        )
        assertEquals(
            DateResult.Valid(LocalDate.of(2027, 1, 15)),
            OnboardingAvailability.parseDate(" 15/01/2027 ", tenant, today, formatter),
        )

        val dotted = tenant.copy(dateFormat = "dd.MM.yyyy")
        assertEquals(
            DateResult.Valid(LocalDate.of(2027, 1, 15)),
            OnboardingAvailability.parseDate("15.01.2027", dotted, today, TenantFormatter(dotted)),
        )
        assertEquals(
            DateResult.Valid(LocalDate.of(2027, 1, 15)),
            OnboardingAvailability.parseDate("15/01/2027", dotted, today, TenantFormatter(dotted)),
        )
    }

    @Test
    fun `AC4 - typed dates reject bad formats and out-of-range dates`() {
        val badFormat = DateResult.Invalid("Indiquez une date au format JJ/MM/AAAA, par exemple 15/01/2027.")
        assertEquals(badFormat, OnboardingAvailability.parseDate("15 janvier", tenant, today, formatter))
        assertEquals(badFormat, OnboardingAvailability.parseDate("31/02/2027", tenant, today, formatter))
        assertEquals(badFormat, OnboardingAvailability.parseDate("2027-01-15", tenant, today, formatter))
        assertEquals(badFormat, OnboardingAvailability.parseDate("15/1/2027", tenant, today, formatter))
        assertEquals(badFormat, OnboardingAvailability.parseDate("", tenant, today, formatter))

        val outOfRange = DateResult.Invalid("Choisissez une date entre aujourd'hui et dans 12 mois.")
        assertEquals(outOfRange, OnboardingAvailability.parseDate("17/12/2026", tenant, today, formatter))
        assertEquals(outOfRange, OnboardingAvailability.parseDate("19/12/2027", tenant, today, formatter))
        assertEquals(outOfRange, OnboardingAvailability.parseDate("15/01/2028", tenant, today, formatter))
    }
}
