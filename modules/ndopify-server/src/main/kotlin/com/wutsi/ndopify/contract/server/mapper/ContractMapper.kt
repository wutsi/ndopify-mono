package com.wutsi.ndopify.contract.server.mapper

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractParty
import com.wutsi.ndopify.contract.dto.ContractRenewal
import com.wutsi.ndopify.contract.dto.ContractSignature
import com.wutsi.ndopify.contract.dto.ContractSummary
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.domain.ContractRenewalEntity
import com.wutsi.ndopify.contract.server.domain.LeaseAgreementEntity
import org.springframework.stereotype.Service

@Service
class ContractMapper {
    /**
     * The contract and its parties. With [redactEvidence] — an operator key session — the two document URLs and each
     * party's signing IP and user agent are null, while every other field (status, dates, numbers, names, roles) is
     * unchanged: the evidence is not part of what a read-only operator may see.
     */
    fun toContract(
        entity: ContractEntity,
        parties: List<ContractPartyEntity>,
        redactEvidence: Boolean = false,
        renewalHistory: List<ContractRenewalEntity> = emptyList(),
        renewalEnded: Boolean = false,
        leaseAgreement: LeaseAgreementEntity? = null,
    ): Contract {
        return Contract(
            id = entity.id,
            number = entity.number,
            type = entity.type,
            status = entity.status,
            contentUrl = entity.contentUrl.takeUnless { redactEvidence },
            signedContentUrl = entity.signedContentUrl.takeUnless { redactEvidence },
            parties = parties.map { party -> toContractParty(party, redactEvidence) },
            createdAt = entity.createdAt,
            durationMonths = entity.durationMonths,
            autoRenewal = entity.autoRenewal,
            renewalHistory = renewalHistory.map { renewal ->
                ContractRenewal(renewedAt = renewal.renewedAt, validUntil = renewal.validUntil)
            },
            renewalEnded = renewalEnded,
            commissionRate = entity.successCommissionRate?.toDouble(),
            signatureRequestedAt = entity.signatureRequestedAt,
            signatureDeadline = entity.signatureDeadline,
            validFrom = entity.validFrom,
            validUntil = entity.validUntil,
            signedAt = entity.signedAt,
            version = entity.version ?: 0,
            mandateId = leaseAgreement?.mandateId,
            offerId = leaseAgreement?.offerId,
            leaseAgreement = leaseAgreement?.let { lease -> toLeaseAgreement(lease) },
        )
    }

    fun toLeaseAgreement(entity: LeaseAgreementEntity): LeaseAgreement {
        return LeaseAgreement(
            leaseStartDate = entity.leaseStartDate,
            ownerIdType = entity.ownerIdType,
            ownerIdNumber = entity.ownerIdNumber,
            renterIdType = entity.renterIdType,
            renterIdNumber = entity.renterIdNumber,
            permittedUse = entity.permittedUse,
            restrictions = entity.restrictions,
            taxesBearer = entity.taxesBearer,
            upkeepBearer = entity.upkeepBearer,
            structureBearer = entity.structureBearer,
            alterationsBearer = entity.alterationsBearer,
            utilitiesBearer = entity.utilitiesBearer,
            specialConditions = entity.specialConditions,
        )
    }

    fun toContractSummary(entity: ContractEntity): ContractSummary {
        return ContractSummary(
            id = entity.id,
            number = entity.number,
            type = entity.type,
            status = entity.status,
            createdAt = entity.createdAt,
            durationMonths = entity.durationMonths,
            signatureRequestedAt = entity.signatureRequestedAt,
            signatureDeadline = entity.signatureDeadline,
            validFrom = entity.validFrom,
            validUntil = entity.validUntil,
            signedAt = entity.signedAt,
        )
    }

    fun toContractSignature(contract: ContractEntity, party: ContractPartyEntity): ContractSignature {
        return ContractSignature(
            contractId = contract.id,
            contractNumber = contract.number,
            legalName = party.legalName,
            signedAt = party.signedAt!!,
        )
    }

    fun toContractParty(entity: ContractPartyEntity, redactEvidence: Boolean = false): ContractParty {
        return ContractParty(
            id = entity.id,
            role = entity.role,
            partyId = entity.partyId,
            legalName = entity.legalName,
            legalEmail = entity.legalEmail,
            signatureRequired = entity.signatureRequired,
            signed = entity.signed,
            ipAddress = entity.ipAddress.takeUnless { redactEvidence },
            userAgent = entity.userAgent.takeUnless { redactEvidence },
            signedAt = entity.signedAt,
        )
    }
}
