package com.wutsi.ndopify.mandate.server.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateNationalityTest {
    @Test
    fun `normalize trims and upper-cases a known code`() {
        assertEquals("FR", MandateNationality.normalize(" fr"))
        assertEquals("CM", MandateNationality.normalize("CM"))
    }

    @Test
    fun `normalize gives none for a blank or missing value`() {
        assertNull(MandateNationality.normalize(""))
        assertNull(MandateNationality.normalize("  "))
        assertNull(MandateNationality.normalize(null))
    }

    @Test
    fun `normalize rejects an unknown code`() {
        assertFailsWith<IllegalArgumentException> { MandateNationality.normalize("XX") }
        assertFailsWith<IllegalArgumentException> { MandateNationality.normalize("FRA") }
    }

    @Test
    fun `isExpat when the nationality isn't the tenant's country`() {
        assertTrue(MandateNationality.isExpat("FR", "CM"))
    }

    @Test
    fun `isExpat ignores the case`() {
        assertFalse(MandateNationality.isExpat("CM", "cm"))
    }

    @Test
    fun `isExpat is false when either is unknown`() {
        assertFalse(MandateNationality.isExpat(null, "CM"))
        assertFalse(MandateNationality.isExpat("FR", ""))
        assertFalse(MandateNationality.isExpat("FR", null))
        assertFalse(MandateNationality.isExpat("XX", "CM"))
    }
}
