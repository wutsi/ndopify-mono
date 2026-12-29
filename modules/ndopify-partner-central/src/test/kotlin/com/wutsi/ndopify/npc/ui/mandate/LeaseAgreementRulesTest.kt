package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractParty
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LeaseAgreementRulesTest {
    private val defaults = LeaseAgreementForm(
        leaseStartDate = "",
        ownerIdType = "",
        ownerIdNumber = "",
        renterIdType = "",
        renterIdNumber = "",
        permittedUse = "",
        restrictions = "",
        taxesBearer = LeaseChargeBearer.RENTER.name,
        upkeepBearer = LeaseChargeBearer.RENTER.name,
        structureBearer = LeaseChargeBearer.OWNER.name,
        alterationsBearer = LeaseChargeBearer.RENTER.name,
        utilitiesBearer = LeaseChargeBearer.RENTER.name,
        specialConditions = "",
        autoRenewal = false,
        version = "",
    )

    @Test
    fun `AC5 - a bad date is a field error`() {
        for (value in listOf("2027-02-30", "2027-13-01", "2027-1-1", "99999-01-01", "demain")) {
            val errors = LeaseAgreementRules.errors(defaults.copy(leaseStartDate = value))
            assertEquals(mapOf("leaseStartDate" to "Indiquez une date valide."), errors, value)
        }
    }

    @Test
    fun `a valid date passes`() {
        assertEquals(emptyMap(), LeaseAgreementRules.errors(defaults.copy(leaseStartDate = "2027-01-01")))
    }

    @Test
    fun `AC5 - a blank date, blank proofs and blank optional texts are valid`() {
        assertEquals(
            emptyMap(),
            LeaseAgreementRules.errors(
                defaults.copy(
                    leaseStartDate = " ",
                    ownerIdType = "",
                    ownerIdNumber = " ",
                    renterIdType = "",
                    renterIdNumber = "",
                    permittedUse = "",
                    restrictions = " ",
                    specialConditions = "",
                ),
            ),
        )
    }

    @Test
    fun `AC5 - a forged or unknown proof type is a field error`() {
        for (value in listOf("national_id", "UNKNOWN", "ID_CARD")) {
            assertEquals(
                mapOf("ownerIdType" to "Choisissez une option valide."),
                LeaseAgreementRules.errors(defaults.copy(ownerIdType = value)),
                value,
            )
            assertEquals(
                mapOf("renterIdType" to "Choisissez une option valide."),
                LeaseAgreementRules.errors(defaults.copy(renterIdType = value)),
                value,
            )
        }
    }

    @Test
    fun `both proof types are accepted`() {
        assertEquals(
            emptyMap(),
            LeaseAgreementRules.errors(
                defaults.copy(ownerIdType = "NATIONAL_ID", renterIdType = "PASSPORT"),
            ),
        )
    }

    @Test
    fun `AC5 - a forged or unknown bearer is a field error`() {
        val fields = listOf(
            "taxesBearer",
            "upkeepBearer",
            "structureBearer",
            "alterationsBearer",
            "utilitiesBearer",
        )
        for (field in fields) {
            for (value in listOf("LANDLORD", "UNKNOWN")) {
                val form = when (field) {
                    "taxesBearer" -> defaults.copy(taxesBearer = value)
                    "upkeepBearer" -> defaults.copy(upkeepBearer = value)
                    "structureBearer" -> defaults.copy(structureBearer = value)
                    "alterationsBearer" -> defaults.copy(alterationsBearer = value)
                    else -> defaults.copy(utilitiesBearer = value)
                }
                assertEquals(
                    mapOf(field to "Choisissez une option valide."),
                    LeaseAgreementRules.errors(form),
                    "$field=$value",
                )
            }
        }
    }

    @Test
    fun `a blank bearer is valid and takes its default in the request`() {
        val form = defaults.copy(
            taxesBearer = "",
            upkeepBearer = "",
            structureBearer = "",
            alterationsBearer = "",
            utilitiesBearer = "",
        )
        assertEquals(emptyMap(), LeaseAgreementRules.errors(form))

        val request = LeaseAgreementRules.createRequest(form)

        assertEquals(LeaseChargeBearer.RENTER, request.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.utilitiesBearer)
    }

    @Test
    fun `an explicit bearer is kept in the request`() {
        val form = defaults.copy(
            taxesBearer = "OWNER",
            upkeepBearer = "OWNER",
            structureBearer = "RENTER",
            alterationsBearer = "OWNER",
            utilitiesBearer = "OWNER",
        )

        val request = LeaseAgreementRules.createRequest(form)

        assertEquals(LeaseChargeBearer.OWNER, request.taxesBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.upkeepBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.structureBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.alterationsBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.utilitiesBearer)
    }

    @Test
    fun `AC5 - an invalid proof number is a field error`() {
        for (value in listOf("AB 123", "P.99", "A/B", "AB_123")) {
            assertEquals(
                mapOf("ownerIdNumber" to "Saisissez un numéro valide (lettres, chiffres et tirets)."),
                LeaseAgreementRules.errors(defaults.copy(ownerIdNumber = value)),
                value,
            )
            assertEquals(
                mapOf("renterIdNumber" to "Saisissez un numéro valide (lettres, chiffres et tirets)."),
                LeaseAgreementRules.errors(defaults.copy(renterIdNumber = value)),
                value,
            )
        }
    }

    @Test
    fun `AC5 - a proof number of 100 characters passes and 101 characters fails`() {
        assertEquals(emptyMap(), LeaseAgreementRules.errors(defaults.copy(ownerIdNumber = "A".repeat(100))))
        assertEquals(
            mapOf("ownerIdNumber" to "Saisissez un numéro valide (lettres, chiffres et tirets)."),
            LeaseAgreementRules.errors(defaults.copy(ownerIdNumber = "A".repeat(101))),
        )
    }

    @Test
    fun `letters, digits and hyphens pass for both proof numbers`() {
        assertEquals(
            emptyMap(),
            LeaseAgreementRules.errors(
                defaults.copy(
                    ownerIdType = "NATIONAL_ID",
                    ownerIdNumber = "AB-1234",
                    renterIdType = "PASSPORT",
                    renterIdNumber = "P-99-abc",
                ),
            ),
        )
    }

    @Test
    fun `AC5 - a free text over 2000 characters is a field error`() {
        val fields = listOf("permittedUse", "restrictions", "specialConditions")
        for (field in fields) {
            val form = when (field) {
                "permittedUse" -> defaults.copy(permittedUse = "a".repeat(2001))
                "restrictions" -> defaults.copy(restrictions = "a".repeat(2001))
                else -> defaults.copy(specialConditions = "a".repeat(2001))
            }
            assertEquals(
                mapOf(field to "Le texte dépasse 2 000 caractères."),
                LeaseAgreementRules.errors(form),
                field,
            )
        }
    }

    @Test
    fun `a free text of exactly 2000 characters passes`() {
        assertEquals(
            emptyMap(),
            LeaseAgreementRules.errors(
                defaults.copy(
                    permittedUse = "a".repeat(2000),
                    restrictions = "a".repeat(2000),
                    specialConditions = "a".repeat(2000),
                ),
            ),
        )
    }

    @Test
    fun `the form pre-fills the create defaults`() {
        val form = LeaseAgreementRules.form(null)

        assertEquals("", form.leaseStartDate)
        assertEquals("", form.ownerIdType)
        assertEquals("", form.ownerIdNumber)
        assertEquals("", form.renterIdType)
        assertEquals("", form.renterIdNumber)
        assertEquals("", form.permittedUse)
        assertEquals("", form.restrictions)
        assertEquals("RENTER", form.taxesBearer)
        assertEquals("RENTER", form.upkeepBearer)
        assertEquals("OWNER", form.structureBearer)
        assertEquals("RENTER", form.alterationsBearer)
        assertEquals("RENTER", form.utilitiesBearer)
        assertEquals("", form.specialConditions)
        assertEquals(false, form.autoRenewal)
        assertEquals("", form.version)
    }

    @Test
    fun `the form pre-fills from a draft Contract`() {
        val contract = Contract(
            id = "ctr-lease-3014",
            autoRenewal = true,
            version = 4,
            leaseAgreement = LeaseAgreement(
                leaseStartDate = LocalDate.of(2027, 1, 1),
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = "FICTIF-000001",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "FICTIF-000002",
                permittedUse = "Habitation principale",
                restrictions = "Aucun commerce.",
                taxesBearer = LeaseChargeBearer.OWNER,
                upkeepBearer = LeaseChargeBearer.RENTER,
                structureBearer = LeaseChargeBearer.OWNER,
                alterationsBearer = LeaseChargeBearer.OWNER,
                utilitiesBearer = LeaseChargeBearer.RENTER,
                specialConditions = "Climatiseur.",
            ),
        )

        val form = LeaseAgreementRules.form(contract)

        assertEquals("2027-01-01", form.leaseStartDate)
        assertEquals("NATIONAL_ID", form.ownerIdType)
        assertEquals("FICTIF-000001", form.ownerIdNumber)
        assertEquals("PASSPORT", form.renterIdType)
        assertEquals("FICTIF-000002", form.renterIdNumber)
        assertEquals("Habitation principale", form.permittedUse)
        assertEquals("Aucun commerce.", form.restrictions)
        assertEquals("OWNER", form.taxesBearer)
        assertEquals("RENTER", form.upkeepBearer)
        assertEquals("OWNER", form.structureBearer)
        assertEquals("OWNER", form.alterationsBearer)
        assertEquals("RENTER", form.utilitiesBearer)
        assertEquals("Climatiseur.", form.specialConditions)
        assertEquals(true, form.autoRenewal)
        assertEquals("4", form.version)
    }

    @Test
    fun `the form defaults a missing bearer from a Contract`() {
        val form = LeaseAgreementRules.form(
            Contract(id = "ctr-lease-3014", leaseAgreement = LeaseAgreement(ownerIdType = ProofOfIdentityType.UNKNOWN)),
        )

        assertEquals("RENTER", form.taxesBearer)
        assertEquals("OWNER", form.structureBearer)
        assertEquals("", form.ownerIdType)
    }

    @Test
    fun `the create request trims, clears blanks and parses the enums`() {
        val form = defaults.copy(
            leaseStartDate = " 2027-01-01 ",
            ownerIdType = "NATIONAL_ID",
            ownerIdNumber = "  AB-123  ",
            renterIdType = "PASSPORT",
            renterIdNumber = " ",
            permittedUse = "  Habitation principale ",
            restrictions = "",
            specialConditions = "   ",
            taxesBearer = "OWNER",
            upkeepBearer = "",
            structureBearer = "RENTER",
            alterationsBearer = "",
            utilitiesBearer = "OWNER",
            autoRenewal = true,
        )

        val request = LeaseAgreementRules.createRequest(form)

        assertEquals(LocalDate.of(2027, 1, 1), request.leaseStartDate)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, request.ownerIdType)
        assertEquals("AB-123", request.ownerIdNumber)
        assertEquals(ProofOfIdentityType.PASSPORT, request.renterIdType)
        assertNull(request.renterIdNumber)
        assertEquals("Habitation principale", request.permittedUse)
        assertNull(request.restrictions)
        assertNull(request.specialConditions)
        assertEquals(LeaseChargeBearer.OWNER, request.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.upkeepBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, request.alterationsBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.utilitiesBearer)
        assertEquals(true, request.autoRenewal)
    }

    @Test
    fun `the update request carries the version and the auto-renewal option`() {
        val form = defaults.copy(
            ownerIdType = "NATIONAL_ID",
            ownerIdNumber = "FICTIF-000001",
            autoRenewal = true,
            version = " 7 ",
        )

        val request = LeaseAgreementRules.updateRequest(form)

        assertEquals(7L, request.version)
        assertEquals(true, request.autoRenewal)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, request.ownerIdType)
        assertEquals(LeaseChargeBearer.RENTER, request.taxesBearer)
        assertEquals(LeaseChargeBearer.OWNER, request.structureBearer)
        assertNull(request.renterIdType)
        assertNull(request.renterIdNumber)
        assertNull(request.permittedUse)
    }

    @Test
    fun `AC1 - missing returns every blank required field with its copy in the send order`() {
        assertEquals(
            linkedMapOf(
                "leaseStartDate" to "Indiquez la date de début du bail.",
                "ownerIdType" to "Choisissez le type de justificatif d'identité.",
                "ownerIdNumber" to "Saisissez le numéro du justificatif.",
                "renterIdType" to "Choisissez le type de justificatif d'identité.",
                "renterIdNumber" to "Saisissez le numéro du justificatif.",
            ),
            LeaseAgreementRules.missing(LeaseAgreement()),
        )
        assertEquals(LeaseAgreementRules.missing(null), LeaseAgreementRules.missing(LeaseAgreement()))
        assertEquals(
            linkedMapOf(
                "ownerIdType" to "Choisissez le type de justificatif d'identité.",
                "ownerIdNumber" to "Saisissez le numéro du justificatif.",
                "renterIdType" to "Choisissez le type de justificatif d'identité.",
                "renterIdNumber" to "Saisissez le numéro du justificatif.",
            ),
            LeaseAgreementRules.missing(LeaseAgreement(leaseStartDate = LocalDate.of(2027, 1, 1))),
        )
        assertEquals(
            emptyMap(),
            LeaseAgreementRules.missing(
                LeaseAgreement(
                    leaseStartDate = LocalDate.of(2027, 1, 1),
                    ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                    ownerIdNumber = "FICTIF-000001",
                    renterIdType = ProofOfIdentityType.PASSPORT,
                    renterIdNumber = "FICTIF-000002",
                ),
            ),
        )
    }

    @Test
    fun `AC1 - missing maps a server parameter to its copy`() {
        assertEquals("Indiquez la date de début du bail.", LeaseAgreementRules.missingError("leaseStartDate"))
        assertEquals("Choisissez le type de justificatif d'identité.", LeaseAgreementRules.missingError("ownerIdType"))
        assertEquals("Saisissez le numéro du justificatif.", LeaseAgreementRules.missingError("renterIdNumber"))
        assertNull(LeaseAgreementRules.missingError("otherField"))
        assertNull(LeaseAgreementRules.missingError(null))
    }

    private fun contract(status: ContractStatus, signed: Boolean = false) = Contract(
        id = "ctr-lease-3014",
        status = status,
        parties = listOf(
            ContractParty(
                id = "cp-owner",
                role = ContractPartyRole.OWNER,
                signatureRequired = true,
                signed = signed,
            ),
            ContractParty(
                id = "cp-renter",
                role = ContractPartyRole.RENTER,
                signatureRequired = true,
                signed = false,
            ),
            ContractParty(
                id = "cp-agent",
                role = ContractPartyRole.AGENT,
                signatureRequired = false,
                signed = true,
            ),
        ),
    )

    @Test
    fun `AC4 AC6 - editable is true for a draft or an awaiting agreement with no signature`() {
        assertTrue(LeaseAgreementRules.editable(contract(ContractStatus.DRAFT)))
        assertTrue(LeaseAgreementRules.editable(contract(ContractStatus.PENDING_SIGNATURE)))
    }

    @Test
    fun `AC4 - editable is false once a signing party signed or the agreement closed`() {
        assertFalse(LeaseAgreementRules.editable(contract(ContractStatus.PENDING_SIGNATURE, signed = true)))
        assertFalse(LeaseAgreementRules.editable(contract(ContractStatus.SIGNED)))
        assertFalse(LeaseAgreementRules.editable(contract(ContractStatus.EXPIRED)))
        assertFalse(LeaseAgreementRules.editable(contract(ContractStatus.CANCELLED)))
        assertFalse(LeaseAgreementRules.editable(contract(ContractStatus.UNKNOWN)))
        assertFalse(LeaseAgreementRules.editable(null))
    }

    @Test
    fun `AC2 - cancellable is true for a draft or an awaiting agreement with none or one signature`() {
        assertTrue(LeaseAgreementRules.cancellable(contract(ContractStatus.DRAFT)))
        assertTrue(LeaseAgreementRules.cancellable(contract(ContractStatus.PENDING_SIGNATURE)))
        assertTrue(LeaseAgreementRules.cancellable(contract(ContractStatus.PENDING_SIGNATURE, signed = true)))
    }

    @Test
    fun `AC2 - cancellable is false for a signed, expired or cancelled agreement and a missing one`() {
        assertFalse(LeaseAgreementRules.cancellable(contract(ContractStatus.SIGNED)))
        assertFalse(LeaseAgreementRules.cancellable(contract(ContractStatus.EXPIRED)))
        assertFalse(LeaseAgreementRules.cancellable(contract(ContractStatus.CANCELLED)))
        assertFalse(LeaseAgreementRules.cancellable(contract(ContractStatus.UNKNOWN)))
        assertFalse(LeaseAgreementRules.cancellable(null))
    }
}
