package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** The lease fields' single normalization and validation: defaults, blank values, limits and refused enums. */
class LeaseAgreementRulesTest {
    private val rules = LeaseAgreementRules()

    @Test
    fun `blank strings normalize to null`() {
        val normalized = rules.normalize(
            LeaseAgreement(
                ownerIdNumber = "  ",
                renterIdNumber = "",
                permittedUse = "  ",
                restrictions = "   ",
                specialConditions = "",
            )
        )

        assertNull(normalized.ownerIdNumber)
        assertNull(normalized.renterIdNumber)
        assertNull(normalized.permittedUse)
        assertNull(normalized.restrictions)
        assertNull(normalized.specialConditions)
    }

    @Test
    fun `trimmed values are kept`() {
        val normalized = rules.normalize(
            LeaseAgreement(
                ownerIdNumber = " AB-123 ",
                permittedUse = "  Habitation principale ",
            )
        )

        assertEquals("AB-123", normalized.ownerIdNumber)
        assertEquals("Habitation principale", normalized.permittedUse)
    }

    @Test
    fun `omitted bearers take the approved defaults`() {
        val normalized = rules.normalize(LeaseAgreement())

        assertEquals(LeaseChargeBearer.RENTER, normalized.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, normalized.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, normalized.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, normalized.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, normalized.utilitiesBearer)
    }

    @Test
    fun `an explicit bearer is kept`() {
        val normalized = rules.normalize(
            LeaseAgreement(
                taxesBearer = LeaseChargeBearer.OWNER,
                upkeepBearer = LeaseChargeBearer.OWNER,
                structureBearer = LeaseChargeBearer.RENTER,
                alterationsBearer = LeaseChargeBearer.OWNER,
                utilitiesBearer = LeaseChargeBearer.OWNER,
            )
        )

        assertEquals(LeaseChargeBearer.OWNER, normalized.taxesBearer)
        assertEquals(LeaseChargeBearer.OWNER, normalized.upkeepBearer)
        assertEquals(LeaseChargeBearer.RENTER, normalized.structureBearer)
        assertEquals(LeaseChargeBearer.OWNER, normalized.alterationsBearer)
        assertEquals(LeaseChargeBearer.OWNER, normalized.utilitiesBearer)
    }

    @Test
    fun `a missing start date, proof and text is valid`() {
        val normalized = rules.normalize(LeaseAgreement())

        assertNull(normalized.leaseStartDate)
        assertNull(normalized.ownerIdType)
        assertNull(normalized.ownerIdNumber)
        assertNull(normalized.renterIdType)
        assertNull(normalized.renterIdNumber)
    }

    @Test
    fun `proof numbers with letters, digits and hyphens pass for both parties`() {
        val normalized = rules.normalize(
            LeaseAgreement(
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = "AB-1234",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "P-99-abc",
            )
        )

        assertEquals("AB-1234", normalized.ownerIdNumber)
        assertEquals("P-99-abc", normalized.renterIdNumber)
    }

    @Test
    fun `an invalid proof number answers 400 naming its field`() {
        val owner = assertFailsWith<BadRequestException> {
            rules.normalize(LeaseAgreement(ownerIdNumber = "AB 1234"))
        }
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, owner.error.code)
        assertEquals("ownerIdNumber", owner.error.parameter?.name)

        val renter = assertFailsWith<BadRequestException> {
            rules.normalize(LeaseAgreement(renterIdNumber = "P.99"))
        }
        assertEquals("renterIdNumber", renter.error.parameter?.name)
    }

    @Test
    fun `a proof number over 100 characters answers 400 naming its field`() {
        val ex = assertFailsWith<BadRequestException> {
            rules.normalize(LeaseAgreement(ownerIdNumber = "A".repeat(101)))
        }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, ex.error.code)
        assertEquals("ownerIdNumber", ex.error.parameter?.name)
    }

    @Test
    fun `a proof number of exactly 100 characters passes`() {
        val normalized = rules.normalize(LeaseAgreement(ownerIdNumber = "A".repeat(100)))

        assertEquals(100, normalized.ownerIdNumber?.length)
    }

    @Test
    fun `an UNKNOWN proof type answers 400 naming its field`() {
        val owner = assertFailsWith<BadRequestException> {
            rules.normalize(LeaseAgreement(ownerIdType = ProofOfIdentityType.UNKNOWN))
        }
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, owner.error.code)
        assertEquals("ownerIdType", owner.error.parameter?.name)

        val renter = assertFailsWith<BadRequestException> {
            rules.normalize(LeaseAgreement(renterIdType = ProofOfIdentityType.UNKNOWN))
        }
        assertEquals("renterIdType", renter.error.parameter?.name)
    }

    @Test
    fun `an UNKNOWN bearer answers 400 naming its field`() {
        val fields = listOf(
            "taxesBearer" to LeaseAgreement(taxesBearer = LeaseChargeBearer.UNKNOWN),
            "upkeepBearer" to LeaseAgreement(upkeepBearer = LeaseChargeBearer.UNKNOWN),
            "structureBearer" to LeaseAgreement(structureBearer = LeaseChargeBearer.UNKNOWN),
            "alterationsBearer" to LeaseAgreement(alterationsBearer = LeaseChargeBearer.UNKNOWN),
            "utilitiesBearer" to LeaseAgreement(utilitiesBearer = LeaseChargeBearer.UNKNOWN),
        )

        fields.forEach { (name, agreement) ->
            val ex = assertFailsWith<BadRequestException> { rules.normalize(agreement) }
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, ex.error.code)
            assertEquals(name, ex.error.parameter?.name)
        }
    }

    @Test
    fun `free text over 2000 characters answers 400 naming its field`() {
        val fields = listOf(
            "permittedUse" to LeaseAgreement(permittedUse = "a".repeat(2001)),
            "restrictions" to LeaseAgreement(restrictions = "a".repeat(2001)),
            "specialConditions" to LeaseAgreement(specialConditions = "a".repeat(2001)),
        )

        fields.forEach { (name, agreement) ->
            val ex = assertFailsWith<BadRequestException> { rules.normalize(agreement) }
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, ex.error.code)
            assertEquals(name, ex.error.parameter?.name)
        }
    }

    @Test
    fun `free text of exactly 2000 characters passes`() {
        val normalized = rules.normalize(LeaseAgreement(specialConditions = "a".repeat(2000)))

        assertEquals(2000, normalized.specialConditions?.length)
    }

    @Test
    fun `the start date and the proofs of identity are kept`() {
        val normalized = rules.normalize(
            LeaseAgreement(
                leaseStartDate = LocalDate.of(2026, 2, 1),
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = "FICTIF-000001",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "FICTIF-000002",
            )
        )

        assertEquals(LocalDate.of(2026, 2, 1), normalized.leaseStartDate)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, normalized.ownerIdType)
        assertEquals(ProofOfIdentityType.PASSPORT, normalized.renterIdType)
    }

    @Test
    fun `firstMissing names the required fields in the send order`() {
        assertEquals("leaseStartDate", rules.firstMissing(LeaseAgreement()))
        assertEquals(
            "ownerIdType",
            rules.firstMissing(
                LeaseAgreement(
                    leaseStartDate = LocalDate.of(2026, 2, 1),
                )
            )
        )
        assertEquals(
            "ownerIdNumber",
            rules.firstMissing(
                LeaseAgreement(
                    leaseStartDate = LocalDate.of(2026, 2, 1),
                    ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                )
            )
        )
        assertEquals(
            "renterIdType",
            rules.firstMissing(
                LeaseAgreement(
                    leaseStartDate = LocalDate.of(2026, 2, 1),
                    ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                    ownerIdNumber = "FICTIF-000001",
                )
            )
        )
        assertEquals(
            "renterIdNumber",
            rules.firstMissing(
                LeaseAgreement(
                    leaseStartDate = LocalDate.of(2026, 2, 1),
                    ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                    ownerIdNumber = "FICTIF-000001",
                    renterIdType = ProofOfIdentityType.PASSPORT,
                )
            )
        )
        assertNull(
            rules.firstMissing(
                LeaseAgreement(
                    leaseStartDate = LocalDate.of(2026, 2, 1),
                    ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                    ownerIdNumber = "FICTIF-000001",
                    renterIdType = ProofOfIdentityType.PASSPORT,
                    renterIdNumber = "FICTIF-000002",
                )
            )
        )
    }

    @Test
    fun `firstMissing counts a blank proof number as missing`() {
        assertEquals(
            "ownerIdNumber",
            rules.firstMissing(
                LeaseAgreement(
                    leaseStartDate = LocalDate.of(2026, 2, 1),
                    ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                    ownerIdNumber = "   ",
                    renterIdType = ProofOfIdentityType.PASSPORT,
                    renterIdNumber = "FICTIF-000002",
                )
            )
        )
    }
}
