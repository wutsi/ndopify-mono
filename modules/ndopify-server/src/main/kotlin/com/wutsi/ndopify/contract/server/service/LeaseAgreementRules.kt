package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import org.springframework.stereotype.Service

/**
 * The lease fields' rules, applied once for create and update: values are trimmed, a blank becomes null, an omitted
 * bearer takes its approved default (taxes, upkeep, alterations and utilities to the Renter, structural repairs to the
 * Owner), a non-blank proof of identity number is letters, digits and hyphens only (100 characters at most), each
 * free-text field is 2 000 characters at most, and an [ProofOfIdentityType.UNKNOWN] or [LeaseChargeBearer.UNKNOWN]
 * value is refused. Every refusal is 400 [ErrorCode.HTTP_INVALID_PARAMETER] naming its field, never echoing a proof
 * number. Saving never requires the start date or the proofs of identity.
 */
@Service
class LeaseAgreementRules {
    companion object {
        const val MAX_PROOF_NUMBER_LENGTH = 100
        const val MAX_TEXT_LENGTH = 2000
        val PROOF_NUMBER_PATTERN = Regex("^[A-Za-z0-9-]+$")
    }

    /**
     * The first required field missing from [agreement], in the fixed send order: `leaseStartDate`, `ownerIdType`,
     * `ownerIdNumber`, `renterIdType`, `renterIdNumber`; null when all are present. A blank proof number counts as
     * missing; never returns a value.
     */
    fun firstMissing(agreement: LeaseAgreement): String? {
        if (agreement.leaseStartDate == null) return "leaseStartDate"
        if (agreement.ownerIdType == null || agreement.ownerIdType == ProofOfIdentityType.UNKNOWN) return "ownerIdType"
        if (agreement.ownerIdNumber.isNullOrBlank()) return "ownerIdNumber"
        if (agreement.renterIdType == null || agreement.renterIdType == ProofOfIdentityType.UNKNOWN) return "renterIdType"
        if (agreement.renterIdNumber.isNullOrBlank()) return "renterIdNumber"
        return null
    }

    fun normalize(agreement: LeaseAgreement): LeaseAgreement {
        val normalized = agreement.copy(
            ownerIdNumber = normalizeText(agreement.ownerIdNumber),
            renterIdNumber = normalizeText(agreement.renterIdNumber),
            permittedUse = normalizeText(agreement.permittedUse),
            restrictions = normalizeText(agreement.restrictions),
            specialConditions = normalizeText(agreement.specialConditions),
            taxesBearer = agreement.taxesBearer ?: LeaseChargeBearer.RENTER,
            upkeepBearer = agreement.upkeepBearer ?: LeaseChargeBearer.RENTER,
            structureBearer = agreement.structureBearer ?: LeaseChargeBearer.OWNER,
            alterationsBearer = agreement.alterationsBearer ?: LeaseChargeBearer.RENTER,
            utilitiesBearer = agreement.utilitiesBearer ?: LeaseChargeBearer.RENTER,
        )

        validateProofOfIdentity(normalized.ownerIdType, normalized.ownerIdNumber, "ownerIdType", "ownerIdNumber")
        validateProofOfIdentity(normalized.renterIdType, normalized.renterIdNumber, "renterIdType", "renterIdNumber")
        validateText(normalized.permittedUse, "permittedUse")
        validateText(normalized.restrictions, "restrictions")
        validateText(normalized.specialConditions, "specialConditions")
        validateBearer(normalized.taxesBearer, "taxesBearer")
        validateBearer(normalized.upkeepBearer, "upkeepBearer")
        validateBearer(normalized.structureBearer, "structureBearer")
        validateBearer(normalized.alterationsBearer, "alterationsBearer")
        validateBearer(normalized.utilitiesBearer, "utilitiesBearer")
        return normalized
    }

    private fun normalizeText(value: String?): String? = value?.trim()?.takeIf { it.isNotBlank() }

    private fun validateProofOfIdentity(type: ProofOfIdentityType?, number: String?, typeField: String, numberField: String) {
        if (type == ProofOfIdentityType.UNKNOWN) {
            throw invalid(typeField, type.name)
        }
        if (number != null && (number.length > MAX_PROOF_NUMBER_LENGTH || !PROOF_NUMBER_PATTERN.matches(number))) {
            throw invalid(numberField)
        }
    }

    private fun validateText(value: String?, field: String) {
        if (value != null && value.length > MAX_TEXT_LENGTH) {
            throw invalid(field)
        }
    }

    private fun validateBearer(bearer: LeaseChargeBearer?, field: String) {
        if (bearer == LeaseChargeBearer.UNKNOWN) {
            throw invalid(field, bearer.name)
        }
    }

    // A proof number or free text is never echoed in the error: it is personal data
    private fun invalid(name: String, value: String? = null): BadRequestException =
        BadRequestException(
            error = Error(
                code = ErrorCode.HTTP_INVALID_PARAMETER,
                parameter = Parameter(
                    name = name,
                    type = ParameterType.PARAMETER_TYPE_PAYLOAD,
                    value = value,
                ),
            )
        )
}
