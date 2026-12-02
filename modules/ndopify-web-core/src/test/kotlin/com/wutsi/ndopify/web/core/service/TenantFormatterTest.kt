package com.wutsi.ndopify.web.core.service

import com.wutsi.ndopify.web.core.service.TenantFixtures.TENANT
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class TenantFormatterTest {
    // 23:30 UTC: already the next day in Douala (UTC+1)
    private val date = Date.from(Instant.parse("2026-10-16T23:30:00Z"))

    @Test
    fun `date in the tenant's format, locale and time zone`() {
        assertEquals("17 oct. 2026", TenantFormatter(TENANT).date(date))
        assertEquals("16 oct. 2026", TenantFormatter(TENANT.copy(timeZone = "America/Toronto")).date(date))
    }

    @Test
    fun `local date in the tenant's format and locale`() {
        assertEquals("03 nov. 2026", TenantFormatter(TENANT).date(LocalDate.of(2026, 11, 3)))
    }

    @Test
    fun `today in the tenant's time zone`() {
        val clock = Clock.fixed(Instant.parse("2026-10-21T23:30:00Z"), java.time.ZoneOffset.UTC)

        assertEquals(LocalDate.of(2026, 10, 22), TenantFormatter(TENANT).today(clock))
    }

    @Test
    fun `date in the tenant's first locale`() {
        assertEquals("17 Oct 2026", TenantFormatter(TENANT.copy(locales = listOf("en-CM"))).date(date))
    }

    @Test
    fun `date in French when the tenant has no locale`() {
        assertEquals("17 oct. 2026", TenantFormatter(TENANT.copy(locales = emptyList())).date(date))
        assertEquals("17 oct. 2026", TenantFormatter(TENANT.copy(locales = listOf(""))).date(date))
    }

    @Test
    fun `date without a format`() {
        assertEquals("17/10/2026", TenantFormatter(TENANT.copy(dateFormat = "")).date(date))
    }

    @Test
    fun `time in the tenant's format and time zone`() {
        assertEquals("00:30", TenantFormatter(TENANT).time(date))
        assertEquals("12:30 AM", TenantFormatter(TENANT.copy(timeFormat = "hh:mm a", locales = listOf("en"))).time(date))
    }

    @Test
    fun `time without a format`() {
        assertEquals("00:30", TenantFormatter(TENANT.copy(timeFormat = "")).time(date))
    }

    @Test
    fun `amount in short`() {
        val formatter = TenantFormatter(TENANT)
        assertEquals("0\u00a0FCFA", formatter.compactMoney(0))
        assertEquals("500\u00a0FCFA", formatter.compactMoney(500))
        assertEquals("999\u00a0FCFA", formatter.compactMoney(999))
        assertEquals("1K\u00a0FCFA", formatter.compactMoney(1_000))
        assertEquals("80K\u00a0FCFA", formatter.compactMoney(80_000))
        assertEquals("150K\u00a0FCFA", formatter.compactMoney(150_000))
        assertEquals("152,5K\u00a0FCFA", formatter.compactMoney(152_500))
        assertEquals("999,9K\u00a0FCFA", formatter.compactMoney(999_949))
        assertEquals("1M\u00a0FCFA", formatter.compactMoney(999_950))
        assertEquals("1,2M\u00a0FCFA", formatter.compactMoney(1_200_000))
        assertEquals("1,25M\u00a0FCFA", formatter.compactMoney(1_250_000))
        assertEquals("2M\u00a0FCFA", formatter.compactMoney(2_000_000))
        assertEquals("999,99M\u00a0FCFA", formatter.compactMoney(999_994_999))
        assertEquals("999,95M\u00a0FCFA", formatter.compactMoney(999_950_000))
        assertEquals("1G\u00a0FCFA", formatter.compactMoney(999_995_000))
        assertEquals("1,5G\u00a0FCFA", formatter.compactMoney(1_500_000_000))
        assertEquals("10G\u00a0FCFA", formatter.compactMoney(10_000_000_000))
        assertEquals("1.25M\u00a0EUR", TenantFormatter(TENANT.copy(locales = listOf("en"))).compactMoney(1_250_000, "EUR"))
        assertEquals("1.5G\u00a0EUR", TenantFormatter(TENANT.copy(locales = listOf("en"))).compactMoney(1_500_000_000, "EUR"))
    }

    @Test
    fun count() {
        assertEquals("1\u00a0200", TenantFormatter(TENANT).count(1200))
        assertEquals("85", TenantFormatter(TENANT).count(85))
        assertEquals("1,200", TenantFormatter(TENANT.copy(locales = listOf("en"))).count(1200))
        assertEquals("1\u00a0200", TenantFormatter(TENANT.copy(numberFormat = "")).count(1200))
    }

    @Test
    fun `money - prints the amount in full with the tenant's monetary format`() {
        assertEquals("150\u00a0000\u00a0FCFA", TenantFormatter(TENANT).money(150_000))
    }

    @Test
    fun `money - without a monetary format, the number format and the currency code`() {
        val tenant = TENANT.copy(monetaryFormat = "", numberFormat = "#,##0")

        assertEquals("150\u00a0000\u00a0XAF", TenantFormatter(tenant).money(150_000, "XAF"))
        assertEquals("150\u00a0000,00\u00a0XAF", TenantFormatter(TENANT.copy(monetaryFormat = "")).money(150_000))
    }

    @Test
    fun `money - another currency than the tenant's prints its code`() {
        val tenant = TENANT.copy(numberFormat = "")

        assertEquals("2\u00a0500\u00a0EUR", TenantFormatter(tenant).money(2_500, "EUR"))
    }

    @Test
    fun `money - never the short form`() {
        assertEquals("45\u00a0000\u00a0000\u00a0FCFA", TenantFormatter(TENANT).money(45_000_000))
    }

    @Test
    fun currency() {
        assertEquals("FCFA", TenantFormatter(TENANT).currency())
        assertEquals("XAF", TenantFormatter(TENANT.copy(currencySymbol = "")).currency())
    }

    @Test
    fun `decimal separator in the tenant's locale`() {
        assertEquals(",", TenantFormatter(TENANT).decimalSeparator())
        assertEquals(".", TenantFormatter(TENANT.copy(locales = listOf("en"))).decimalSeparator())
        assertEquals(",", TenantFormatter(TENANT.copy(locales = emptyList())).decimalSeparator())
    }

    @Test
    fun `local date with a pattern in the tenant's locale`() {
        assertEquals("sam.", TenantFormatter(TENANT).date(LocalDate.of(2026, 10, 31), "EEE"))
        assertEquals("oct.", TenantFormatter(TENANT).date(LocalDate.of(2026, 10, 31), "MMM"))
    }

    @Test
    fun `date in a custom pattern`() {
        // date = 2026-10-16T23:30Z; Africa/Douala is already 17 Oct
        assertEquals("octobre 2026", TenantFormatter(TENANT).date(date, "MMMM yyyy"))
        assertEquals("October 2026", TenantFormatter(TENANT.copy(locales = listOf("en-CM"))).date(date, "MMMM yyyy"))
    }
}
