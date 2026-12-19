package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OnboardingPriceParserTest {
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

    @Test
    fun `AC3 - accepts plain, spaced, compact and tenant-currency rents`() {
        val accepted = mapOf(
            "150 000" to 150_000L,
            "150000" to 150_000L,
            "150K" to 150_000L,
            "150 000 FCFA" to 150_000L,
            "150K FCFA" to 150_000L,
            "150 000 XAF" to 150_000L,
            "150 000 / mois" to 150_000L,
            "150K par mois" to 150_000L,
            "152,5K" to 152_500L,
            "150 000 FCFA / mois" to 150_000L,
            "150k fcfa" to 150_000L,
            "150\u00A0000\u00A0FCFA" to 150_000L,
            "150'000" to 150_000L,
            "150.000" to 150_000L,
            "150 000 Xaf" to 150_000L,
        )
        for ((input, expected) in accepted) {
            assertEquals(
                AnswerResult.Valid(expected),
                OnboardingPriceParser.parseRent(input, tenant, formatter),
                "rent $input",
            )
        }
    }

    @Test
    fun `AC3 - refuses a foreign currency, unreadable rent and rent below 5K`() {
        assertEquals(
            AnswerResult.Invalid("Indiquez le montant en FCFA, ou sans devise."),
            OnboardingPriceParser.parseRent("150 000 EUR", tenant, formatter),
        )
        assertEquals(
            AnswerResult.Invalid("Indiquez le montant en FCFA, ou sans devise."),
            OnboardingPriceParser.parseRent("150 000 $", tenant, formatter),
        )
        assertEquals(
            AnswerResult.Invalid("Indiquez le montant en FCFA, ou sans devise."),
            OnboardingPriceParser.parseRent("150K USD / mois", tenant, formatter),
        )

        val unreadable = AnswerResult.Invalid("Indiquez un loyer en chiffres, par exemple 150K FCFA.")
        assertEquals(unreadable, OnboardingPriceParser.parseRent("150 mille", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseRent("-5", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseRent("", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseRent("   ", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseRent("FCFA", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseRent("150,5", tenant, formatter))

        val belowMinimum = AnswerResult.Invalid("Indiquez un loyer d'au moins 5K FCFA par mois.")
        assertEquals(belowMinimum, OnboardingPriceParser.parseRent("4 999", tenant, formatter))
        assertEquals(belowMinimum, OnboardingPriceParser.parseRent("4K", tenant, formatter))
        assertEquals(belowMinimum, OnboardingPriceParser.parseRent("0", tenant, formatter))
        assertEquals(AnswerResult.Valid(5_000L), OnboardingPriceParser.parseRent("5K", tenant, formatter))
    }

    @Test
    fun `AC3 - compact display uses the tenant formatter`() {
        assertEquals("150K FCFA / mois", OnboardingCopy.compactRent(150_000L, formatter))
        assertEquals("152,5K FCFA", formatter.compactMoney(152_500L))
        assertEquals(
            "Étape 5 sur 7 · Loyer\nQuel est le loyer mensuel ? Ex. : 150K FCFA",
            OnboardingCopy.rentPrompt(formatter).messages.single().text,
        )
        val parsed = OnboardingPriceParser.parseRent("152,5K FCFA", tenant, formatter)
        assertTrue(parsed is AnswerResult.Valid)
        assertEquals("152,5K FCFA / mois", OnboardingCopy.compactRent(parsed.value, formatter))
    }

    @Test
    fun `AC3 - sale price accepts plain, spaced, compact and tenant-currency amounts`() {
        val accepted = mapOf(
            "45 000 000" to 45_000_000L,
            "45000000" to 45_000_000L,
            "45M" to 45_000_000L,
            "45 000 000 FCFA" to 45_000_000L,
            "45M FCFA" to 45_000_000L,
            "45 000 000 XAF" to 45_000_000L,
            "1,5M" to 1_500_000L,
            "1M" to 1_000_000L,
            "45m fcfa" to 45_000_000L,
            "45.000.000" to 45_000_000L,
            "45,000,000" to 45_000_000L,
            "45'000'000" to 45_000_000L,
            "45\u00A0000\u00A0000\u00A0FCFA" to 45_000_000L,
        )
        for ((input, expected) in accepted) {
            assertEquals(
                AnswerResult.Valid(expected),
                OnboardingPriceParser.parseSalePrice(input, tenant, formatter),
                "sale price $input",
            )
        }
    }

    @Test
    fun `AC3 - sale price refuses foreign currency, unreadable amounts and amounts below 1M FCFA`() {
        assertEquals(
            AnswerResult.Invalid("Indiquez le montant en FCFA, ou sans devise."),
            OnboardingPriceParser.parseSalePrice("45 000 000 EUR", tenant, formatter),
        )
        assertEquals(
            AnswerResult.Invalid("Indiquez le montant en FCFA, ou sans devise."),
            OnboardingPriceParser.parseSalePrice("45M USD", tenant, formatter),
        )
        assertEquals(
            AnswerResult.Invalid("Indiquez le montant en FCFA, ou sans devise."),
            OnboardingPriceParser.parseSalePrice("45 000 000 $", tenant, formatter),
        )

        val unreadable = AnswerResult.Invalid("Indiquez un prix de vente en chiffres, par exemple 45M FCFA.")
        assertEquals(unreadable, OnboardingPriceParser.parseSalePrice("45 millions", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseSalePrice("45 000 000 / mois", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseSalePrice("45 000 000 par mois", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseSalePrice("0", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseSalePrice("-1", tenant, formatter))
        assertEquals(unreadable, OnboardingPriceParser.parseSalePrice("", tenant, formatter))

        val belowMinimum = AnswerResult.Invalid("Indiquez un prix d'au moins 1M FCFA.")
        assertEquals(belowMinimum, OnboardingPriceParser.parseSalePrice("999 999", tenant, formatter))
        assertEquals(belowMinimum, OnboardingPriceParser.parseSalePrice("500K", tenant, formatter))
        assertEquals(AnswerResult.Valid(1_000_000L), OnboardingPriceParser.parseSalePrice("1 000 000", tenant, formatter))
    }

    @Test
    fun `AC3 - sale price compact display uses the tenant formatter`() {
        assertEquals("45M FCFA", formatter.compactMoney(45_000_000L))
        assertEquals(
            "Étape 5 sur 7 · Prix de vente\nQuel est le prix de vente ? Ex. : 45M FCFA",
            OnboardingCopy.salePricePrompt(formatter).messages.single().text,
        )
        assertEquals(
            "Étape 5 sur 7 · Prix de vente\nNouveau prix de vente ? Actuel : 50M FCFA",
            OnboardingCopy.salePricePrompt(formatter, 50_000_000L).messages.single().text,
        )
    }

    @Test
    fun `AC3 - a tenant with another currency accepts its own symbol and ISO code only`() {
        val other = tenant.copy(
            currencyCode = "EUR",
            currencySymbol = "€",
            monetaryFormat = "#,##0 €",
        )
        val otherFormatter = TenantFormatter(other)
        assertEquals(AnswerResult.Valid(150_000L), OnboardingPriceParser.parseRent("150K €", other, otherFormatter))
        assertEquals(AnswerResult.Valid(150_000L), OnboardingPriceParser.parseRent("150K€", other, otherFormatter))
        assertEquals(AnswerResult.Valid(150_000L), OnboardingPriceParser.parseRent("150 000 EUR", other, otherFormatter))
        assertEquals(
            AnswerResult.Invalid("Indiquez le montant en €, ou sans devise."),
            OnboardingPriceParser.parseRent("150 000 FCFA", other, otherFormatter),
        )
    }
}
