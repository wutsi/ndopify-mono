package com.wutsi.ndopify.npc.ui.listing

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RentalTermsTest {
    @Test
    fun `leaseTerm accepts 1 to 12`() {
        assertNull(RentalTerms.leaseTerm(1))
        assertNull(RentalTerms.leaseTerm(12))
    }

    @Test
    fun `leaseTerm requires a value within 1 to 12`() {
        listOf(null, 0, 13, 24).forEach {
            assertEquals("Indiquez la durée du bail.", RentalTerms.leaseTerm(it), "leaseTerm=$it")
        }
    }

    @Test
    fun `parseMonths reads a trimmed whole number`() {
        assertEquals(2, RentalTerms.parseMonths(" 2 "))
        assertNull(RentalTerms.parseMonths(""))
        assertNull(RentalTerms.parseMonths(null))
        assertNull(RentalTerms.parseMonths("abc"))
    }

    @Test
    fun `a mandate offers 1 to 12 months`() {
        assertEquals(1..12, RentalTerms.LEASE_MONTHS)
    }

    @Test
    fun `a listing offers 1 to 12, 24 and 36 months`() {
        assertEquals((1..12).toList() + listOf(24, 36), RentalTerms.LISTING_LEASE_TERMS)
    }

    @Test
    fun `leaseTermLabel names the lease`() {
        assertEquals("Bail de 2 mois", RentalTerms.leaseTermLabel(2))
    }
}
