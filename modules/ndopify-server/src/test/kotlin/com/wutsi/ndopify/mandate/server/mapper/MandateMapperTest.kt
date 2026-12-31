package com.wutsi.ndopify.mandate.server.mapper

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.refdata.dto.Money
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateMapperTest {
    private val mapper = MandateMapper()

    @Test
    fun `origin listing is returned`() {
        val mandate = mapper.toMandate(MandateEntity(id = 1, customerId = 2, cityId = 3, originListingId = 9))

        assertEquals(9, mandate.originListingId)
    }

    @Test
    fun `no origin listing`() {
        assertNull(mapper.toMandate(MandateEntity(id = 1, customerId = 2, cityId = 3)).originListingId)
    }

    @Test
    fun `maps the purchase answers`() {
        val entity = MandateEntity(
            id = 1L,
            listingType = ListingType.SALE,
            financingType = FinancingType.BANK_LOAN,
            titleDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val mandate = mapper.toMandate(entity)

        assertEquals(FinancingType.BANK_LOAN, mandate.financingType)
        assertEquals(listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN), mandate.titleDocuments)
    }

    @Test
    fun `maps a rental with no purchase answers`() {
        val mandate = mapper.toMandate(MandateEntity(id = 1L, listingType = ListingType.RENTAL))

        assertNull(mandate.financingType)
        assertEquals(emptyList(), mandate.titleDocuments)
    }

    @Test
    fun `maps the ownership documents`() {
        val entity = MandateEntity(
            id = 1L,
            listingType = ListingType.SALE,
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val mandate = mapper.toMandate(entity)

        assertEquals(listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN), mandate.ownershipDocuments)
    }

    @Test
    fun `maps a rental with no ownership document`() {
        val mandate = mapper.toMandate(MandateEntity(id = 1L, listingType = ListingType.RENTAL))

        assertEquals(emptyList(), mandate.ownershipDocuments)
    }

    @Test
    fun `toMandate maps the building counts`() {
        val mandate = mapper.toMandate(MandateEntity(levels = 3, units = 12))

        assertEquals(3, mandate.levels)
        assertEquals(12, mandate.units)
    }

    @Test
    fun `toMandate maps the deal the mandate was closed on`() {
        val entity = MandateEntity(
            id = 1L,
            customerId = 10L,
            contractId = "MNDT-2026-000001",
            status = MandateStatus.CLOSED,
            mandateType = MandateType.SEARCH,
            finalPrice = 140000L,
            dealMatchId = 42L,
            dealOutside = true,
            version = 3L,
        )

        val mandate = mapper.toMandate(entity)

        assertEquals(1L, mandate.id)
        assertEquals(10L, mandate.customerId)
        assertEquals("MNDT-2026-000001", mandate.contractId)
        assertEquals(MandateStatus.CLOSED, mandate.status)
        assertEquals(MandateType.SEARCH, mandate.mandateType)
        assertEquals(140000L, mandate.finalPrice)
        assertEquals(42L, mandate.dealMatchId)
        assertTrue(mandate.dealOutside)
        assertEquals(3L, mandate.version)
    }

    @Test
    fun `maps the deal offer id`() {
        val mandate = mapper.toMandate(
            MandateEntity(id = 1L, status = MandateStatus.CLOSED, finalPrice = 245000L, dealOfferId = 8007L)
        )

        assertEquals(8007L, mandate.dealOfferId)
    }

    @Test
    fun `no deal offer on an open or legacy close`() {
        assertNull(mapper.toMandate(MandateEntity(id = 1L, status = MandateStatus.APPROVED)).dealOfferId)
        assertNull(mapper.toMandate(MandateEntity(id = 1L, status = MandateStatus.CLOSED, dealMatchId = 42L)).dealOfferId)
    }

    @Test
    fun `nationality only when the caller may see it`() {
        val entity = MandateEntity(id = 1L, nationality = "FR")

        assertEquals("FR", mapper.toMandate(entity, tenantCountry = "CM", withNationality = true).nationality)
        assertNull(mapper.toMandate(entity, tenantCountry = "CM", withNationality = false).nationality)
        assertTrue(mapper.toMandate(entity, tenantCountry = "CM", withNationality = false).expat)
    }

    @Test
    fun `maps the recorded Earned commission`() {
        val record = EarnedCommissionEntity(
            mandateId = 1L,
            agentId = 20L,
            listingType = ListingType.RENTAL,
            commissionRate = BigDecimal("8.33"),
            base = 2_940_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            commissionAmount = 245_000,
            coBrokerageRate = 50,
            coBrokerageShare = 123_000,
            earnedAmount = 368_000,
        )

        val commission = mapper.toMandate(MandateEntity(id = 1L, status = MandateStatus.CLOSED), earnedCommission = record)
            .earnedCommission!!

        assertEquals(8.33, commission.rate)
        assertEquals(Money(245_000, "XAF"), commission.commission)
        assertEquals(Money(2_940_000, "XAF"), commission.base)
        assertEquals(12, commission.leaseTerm)
        assertEquals(50, commission.coBrokerageRate)
        assertEquals(Money(123_000, "XAF"), commission.coBrokerageShare)
        assertEquals(Money(368_000, "XAF"), commission.earned)
    }

    @Test
    fun `no recorded Earned commission when none is given`() {
        assertNull(mapper.toMandate(MandateEntity(id = 1L, status = MandateStatus.CLOSED)).earnedCommission)
    }

    @Test
    fun `summary carries expat`() {
        assertTrue(mapper.toMandateSummary(MandateEntity(id = 1L, nationality = "FR"), "CM").expat)
        assertFalse(mapper.toMandateSummary(MandateEntity(id = 1L, nationality = "CM"), "CM").expat)
        assertFalse(mapper.toMandateSummary(MandateEntity(id = 1L), "CM").expat)
    }
}
