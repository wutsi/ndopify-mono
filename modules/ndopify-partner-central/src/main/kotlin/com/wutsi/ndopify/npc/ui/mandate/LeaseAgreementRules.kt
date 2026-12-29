package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import java.time.LocalDate

/**
 * The Lease agreement form's rules, mirrored from ndopify-server's `LeaseAgreementRules`: a draft may stay incomplete
 * (blank date, proofs and optional texts are valid), a non-blank proof of identity number is letters, digits and
 * hyphens only (100 characters at most), each free-text field is 2 000 characters at most, enums only take their
 * offered values, and an omitted bearer takes its approved default (taxes, upkeep, alterations and utilities to the
 * Renter, structural repairs to the Owner). Blank values become null in the requests; the server re-checks every rule.
 */
object LeaseAgreementRules {
    const val MAX_PROOF_NUMBER_LENGTH = 100
    const val MAX_TEXT_LENGTH = 2000

    const val DATE_ERROR = "Indiquez une date valide."
    const val PROOF_NUMBER_ERROR = "Saisissez un numéro valide (lettres, chiffres et tirets)."
    const val OPTION_ERROR = "Choisissez une option valide."
    const val TEXT_TOO_LONG = "Le texte dépasse 2 000 caractères."

    const val MISSING_START_DATE = "Indiquez la date de début du bail."
    const val MISSING_PROOF_TYPE = "Choisissez le type de justificatif d'identité."
    const val MISSING_PROOF_NUMBER = "Saisissez le numéro du justificatif."

    private val PROOF_NUMBER_PATTERN = Regex("^[A-Za-z0-9-]+$")
    private val ISO_DATE_PATTERN = Regex("""\d{4}-\d{2}-\d{2}""")

    private val PROOF_TYPES = setOf(ProofOfIdentityType.NATIONAL_ID, ProofOfIdentityType.PASSPORT)
    private val BEARERS = setOf(LeaseChargeBearer.OWNER, LeaseChargeBearer.RENTER)

    private val DEFAULT_BEARERS: Map<String, LeaseChargeBearer> = mapOf(
        "taxesBearer" to LeaseChargeBearer.RENTER,
        "upkeepBearer" to LeaseChargeBearer.RENTER,
        "structureBearer" to LeaseChargeBearer.OWNER,
        "alterationsBearer" to LeaseChargeBearer.RENTER,
        "utilitiesBearer" to LeaseChargeBearer.RENTER,
    )

    /**
     * The field errors of an incomplete Lease agreement, in the send's fixed order: the start date, the Owner's
     * proof type and number, the Renter's proof type and number. Empty when every required field is present.
     */
    fun missing(lease: LeaseAgreement?): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        if (lease?.leaseStartDate == null) errors["leaseStartDate"] = MISSING_START_DATE
        if (lease?.ownerIdType == null || lease.ownerIdType == ProofOfIdentityType.UNKNOWN) {
            errors["ownerIdType"] = MISSING_PROOF_TYPE
        }
        if (lease?.ownerIdNumber.isNullOrBlank()) errors["ownerIdNumber"] = MISSING_PROOF_NUMBER
        if (lease?.renterIdType == null || lease.renterIdType == ProofOfIdentityType.UNKNOWN) {
            errors["renterIdType"] = MISSING_PROOF_TYPE
        }
        if (lease?.renterIdNumber.isNullOrBlank()) errors["renterIdNumber"] = MISSING_PROOF_NUMBER
        return errors
    }

    /** The missing-field copy of a server parameter, or null when the parameter is not a required lease field. */
    fun missingError(field: String?): String? = when (field) {
        "leaseStartDate" -> MISSING_START_DATE
        "ownerIdType", "renterIdType" -> MISSING_PROOF_TYPE
        "ownerIdNumber", "renterIdNumber" -> MISSING_PROOF_NUMBER
        else -> null
    }

    /**
     * True while the Agreement can still be edited or sent: a draft, or an awaiting agreement with no signing party
     * signed yet. False for a signed, expired or cancelled agreement, and for an awaiting one with a signature.
     */
    fun editable(contract: Contract?): Boolean = when (contract?.status) {
        ContractStatus.DRAFT -> true
        ContractStatus.PENDING_SIGNATURE ->
            contract.parties.none { party -> party.signatureRequired && party.signed }

        else -> false
    }

    /**
     * True while the Agreement is unsigned, so the danger zone is offered: a draft, or an awaiting one with none or
     * one party signed. Unlike [editable], a signature on an awaiting agreement does not lock the cancellation: the
     * parties stop being able to sign it. False for a signed, expired or cancelled agreement, an unknown status or a
     * missing Contract.
     */
    fun cancellable(contract: Contract?): Boolean = when (contract?.status) {
        ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE -> true
        else -> false
    }

    /** The approved allocation of [field] when the Agent leaves its select blank. */
    fun defaultBearer(field: String): LeaseChargeBearer = DEFAULT_BEARERS.getValue(field)

    /** [value] when it is an offered bearer, else the approved default of [field]. */
    fun bearer(field: String, value: LeaseChargeBearer?): LeaseChargeBearer =
        value?.takeIf { it in BEARERS } ?: defaultBearer(field)

    /** The form's answers from a saved draft [contract], or the create defaults (the approved bearer allocations) when null. */
    fun form(contract: Contract?): LeaseAgreementForm {
        val agreement = contract?.leaseAgreement
        return LeaseAgreementForm(
            leaseStartDate = agreement?.leaseStartDate?.toString().orEmpty(),
            ownerIdType = agreement?.ownerIdType?.takeIf { it in PROOF_TYPES }?.name.orEmpty(),
            ownerIdNumber = agreement?.ownerIdNumber.orEmpty(),
            renterIdType = agreement?.renterIdType?.takeIf { it in PROOF_TYPES }?.name.orEmpty(),
            renterIdNumber = agreement?.renterIdNumber.orEmpty(),
            permittedUse = agreement?.permittedUse.orEmpty(),
            restrictions = agreement?.restrictions.orEmpty(),
            taxesBearer = bearer("taxesBearer", agreement?.taxesBearer).name,
            upkeepBearer = bearer("upkeepBearer", agreement?.upkeepBearer).name,
            structureBearer = bearer("structureBearer", agreement?.structureBearer).name,
            alterationsBearer = bearer("alterationsBearer", agreement?.alterationsBearer).name,
            utilitiesBearer = bearer("utilitiesBearer", agreement?.utilitiesBearer).name,
            specialConditions = agreement?.specialConditions.orEmpty(),
            autoRenewal = contract?.autoRenewal ?: false,
            version = contract?.version?.toString().orEmpty(),
        )
    }

    /** The field errors by form field name; an empty map when the answers can be saved. */
    fun errors(form: LeaseAgreementForm): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        val date = form.leaseStartDate.trim()
        if (date.isNotEmpty() && parseDate(date) == null) errors["leaseStartDate"] = DATE_ERROR
        validateProofType(form.ownerIdType, "ownerIdType", errors)
        validateProofNumber(form.ownerIdNumber, "ownerIdNumber", errors)
        validateProofType(form.renterIdType, "renterIdType", errors)
        validateProofNumber(form.renterIdNumber, "renterIdNumber", errors)
        validateText(form.permittedUse, "permittedUse", errors)
        validateText(form.restrictions, "restrictions", errors)
        validateBearer(form.taxesBearer, "taxesBearer", errors)
        validateBearer(form.upkeepBearer, "upkeepBearer", errors)
        validateBearer(form.structureBearer, "structureBearer", errors)
        validateBearer(form.alterationsBearer, "alterationsBearer", errors)
        validateBearer(form.utilitiesBearer, "utilitiesBearer", errors)
        validateText(form.specialConditions, "specialConditions", errors)
        return errors
    }

    /** The create request from valid answers: trimmed, blank become null, omitted bearers take their defaults. */
    fun createRequest(form: LeaseAgreementForm): CreateLeaseAgreementRequest = CreateLeaseAgreementRequest(
        leaseStartDate = parseDate(form.leaseStartDate),
        ownerIdType = parseProofType(form.ownerIdType),
        ownerIdNumber = text(form.ownerIdNumber),
        renterIdType = parseProofType(form.renterIdType),
        renterIdNumber = text(form.renterIdNumber),
        permittedUse = text(form.permittedUse),
        restrictions = text(form.restrictions),
        taxesBearer = bearer("taxesBearer", parseBearer(form.taxesBearer)),
        upkeepBearer = bearer("upkeepBearer", parseBearer(form.upkeepBearer)),
        structureBearer = bearer("structureBearer", parseBearer(form.structureBearer)),
        alterationsBearer = bearer("alterationsBearer", parseBearer(form.alterationsBearer)),
        utilitiesBearer = bearer("utilitiesBearer", parseBearer(form.utilitiesBearer)),
        specialConditions = text(form.specialConditions),
        autoRenewal = form.autoRenewal,
    )

    /** The update request from valid answers, carrying the draft version the form was rendered with. */
    fun updateRequest(form: LeaseAgreementForm): UpdateLeaseAgreementRequest = UpdateLeaseAgreementRequest(
        leaseStartDate = parseDate(form.leaseStartDate),
        ownerIdType = parseProofType(form.ownerIdType),
        ownerIdNumber = text(form.ownerIdNumber),
        renterIdType = parseProofType(form.renterIdType),
        renterIdNumber = text(form.renterIdNumber),
        permittedUse = text(form.permittedUse),
        restrictions = text(form.restrictions),
        taxesBearer = bearer("taxesBearer", parseBearer(form.taxesBearer)),
        upkeepBearer = bearer("upkeepBearer", parseBearer(form.upkeepBearer)),
        structureBearer = bearer("structureBearer", parseBearer(form.structureBearer)),
        alterationsBearer = bearer("alterationsBearer", parseBearer(form.alterationsBearer)),
        utilitiesBearer = bearer("utilitiesBearer", parseBearer(form.utilitiesBearer)),
        specialConditions = text(form.specialConditions),
        autoRenewal = form.autoRenewal,
        version = form.version.trim().toLongOrNull() ?: 0,
    )

    private fun validateProofType(value: String, field: String, errors: MutableMap<String, String>) {
        val text = value.trim()
        if (text.isNotEmpty() && parseProofType(text) == null) errors[field] = OPTION_ERROR
    }

    private fun validateProofNumber(value: String, field: String, errors: MutableMap<String, String>) {
        val text = value.trim()
        if (text.isNotEmpty() && (text.length > MAX_PROOF_NUMBER_LENGTH || !PROOF_NUMBER_PATTERN.matches(text))) {
            errors[field] = PROOF_NUMBER_ERROR
        }
    }

    private fun validateText(value: String, field: String, errors: MutableMap<String, String>) {
        if (value.trim().length > MAX_TEXT_LENGTH) errors[field] = TEXT_TOO_LONG
    }

    private fun validateBearer(value: String, field: String, errors: MutableMap<String, String>) {
        val text = value.trim()
        if (text.isNotEmpty() && parseBearer(text) == null) errors[field] = OPTION_ERROR
    }

    private fun parseDate(value: String): LocalDate? {
        val text = value.trim()
        if (!ISO_DATE_PATTERN.matches(text)) return null
        return runCatching { LocalDate.parse(text) }.getOrNull()
    }

    private fun parseProofType(value: String): ProofOfIdentityType? {
        val text = value.trim()
        return PROOF_TYPES.firstOrNull { it.name == text }
    }

    private fun parseBearer(value: String): LeaseChargeBearer? {
        val text = value.trim()
        return BEARERS.firstOrNull { it.name == text }
    }

    private fun text(value: String): String? = value.trim().takeIf { it.isNotEmpty() }
}
