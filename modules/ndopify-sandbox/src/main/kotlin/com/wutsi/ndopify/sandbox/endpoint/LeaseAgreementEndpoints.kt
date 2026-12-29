package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.sandbox.world.SandboxLeaseAgreements
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The Lease agreement routes of Partner Central's mandate page and Lease agreement pages (`NdLeaseAgreementClient`),
 * as the server's `LeaseAgreementService` checks and answers them ([MandateAccess], [SandboxLeaseAgreements]):
 * - only the listing Agent of a rental listing mandate Under offer, never another persona nor the Renter;
 * - the source facts and the draft Contract of the mandate's current accepted Offer, or none when it has no Lease
 *   agreement ([SandboxLeaseAgreements.LEASE_EMPTY_MANDATE]);
 * - creation answers the fixture draft and changes nothing; a second creation on an Offer that already has an active
 *   Lease agreement is `409 LEASE_AGREEMENT_ALREADY_EXISTS`;
 * - the send and resend (`POST /v1/lease-agreements/{id}/send`) answer the server's checks and change nothing: an
 *   unknown lease id is `404 LEASE_AGREEMENT_NOT_FOUND`, a closed agreement its `409 CONTRACT_CANCELLED` /
 *   `CONTRACT_EXPIRED` / `CONTRACT_ALREADY_SIGNED`, an awaiting one with a signature `409
 *   LEASE_AGREEMENT_NOT_EDITABLE`, an incomplete one `400 HTTP_INVALID_PARAMETER` naming its first missing required
 *   field in the send order;
 * - the update answers the server's checks and changes nothing: a draft or an awaiting agreement with no signature is
 *   editable, a closed one its contract code, an awaiting one with a signature `409 LEASE_AGREEMENT_NOT_EDITABLE`, a
 *   stale version `409 CONTRACT_VERSION_CONFLICT`;
 * - the cancellation (`POST /v1/lease-agreements/{id}/cancel`) answers the server's checks and changes nothing: 200
 *   for a draft or an awaiting agreement with none or one signature, `409 CONTRACT_ALREADY_SIGNED` /
 *   `CONTRACT_EXPIRED` / `CONTRACT_CANCELLED` for a signed, expired or cancelled one.
 * An anonymous call is `401 AUTH_UNAUTHORIZED` through [com.wutsi.ndopify.sandbox.security.SandboxAuthenticationFilter].
 */
@RestController
@RequestMapping("/v1")
class LeaseAgreementEndpoints(
    private val world: SandboxMandates,
    private val visitsAndOffers: SandboxVisitsAndOffers,
    private val leases: SandboxLeaseAgreements,
    private val access: MandateAccess,
) {
    @GetMapping("/mandates/{id}/lease-agreement")
    fun getForMandate(@PathVariable id: Long): GetLeaseAgreementResponse {
        val mandate = ownMandate(id)
        val offer = eligibleOffer(mandate)
        return GetLeaseAgreementResponse(
            contract = leases.contractForOffer(offer.id),
            source = leases.source(mandate, offer),
        )
    }

    @GetMapping("/lease-agreements/{id}")
    fun get(@PathVariable id: String): GetLeaseAgreementResponse {
        val contract = leases.contract(id) ?: throw NotFoundException(ErrorCode.LEASE_AGREEMENT_NOT_FOUND)
        val mandate = mandateOf(contract.mandateId)
        if (access.agentIdOrNull() != mandate.agentId) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
        val offer = eligibleOffer(mandate)
        if (offer.id != contract.offerId) throw ConflictException(ErrorCode.MANDATE_NOT_UNDER_OFFER)
        return GetLeaseAgreementResponse(contract = contract, source = leases.source(mandate, offer))
    }

    @PostMapping("/mandates/{id}/lease-agreement")
    fun create(
        @PathVariable id: Long,
        @RequestBody request: CreateLeaseAgreementRequest,
    ): CreateLeaseAgreementResponse {
        val mandate = ownMandate(id)
        val offer = eligibleOffer(mandate)
        if (leases.hasActiveLeaseAgreementForOffer(offer.id)) {
            throw ConflictException(ErrorCode.LEASE_AGREEMENT_ALREADY_EXISTS)
        }
        // The create demo lands on the fixture draft; nothing is written
        return CreateLeaseAgreementResponse(leaseAgreementId = SandboxLeaseAgreements.LEASE_CONTRACT)
    }

    @PostMapping("/lease-agreements/{id}/send")
    fun send(@PathVariable id: String) {
        val contract = leaseContractForAgent(id)
        ensureEditable(contract)
        ensureComplete(contract.leaseAgreement)
    }

    @PostMapping("/lease-agreements/{id}/cancel")
    fun cancel(@PathVariable id: String) {
        val contract = leaseContractForAgent(id)
        when (contract.status) {
            ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE -> {}
            ContractStatus.SIGNED -> throw ConflictException(ErrorCode.CONTRACT_ALREADY_SIGNED)
            ContractStatus.EXPIRED -> throw ConflictException(ErrorCode.CONTRACT_EXPIRED)
            ContractStatus.CANCELLED -> throw ConflictException(ErrorCode.CONTRACT_CANCELLED)
            else -> throw ConflictException(ErrorCode.CONTRACT_ALREADY_SIGNED)
        }
    }

    @PostMapping("/lease-agreements/{id}")
    fun update(
        @PathVariable id: String,
        @RequestBody request: UpdateLeaseAgreementRequest,
    ) {
        val contract = leaseContractForAgent(id)
        ensureEditable(contract)
        if (request.version != contract.version) throw ConflictException(ErrorCode.CONTRACT_VERSION_CONFLICT)
    }

    private fun leaseContractForAgent(id: String): Contract {
        val contract = leases.contract(id) ?: throw NotFoundException(ErrorCode.LEASE_AGREEMENT_NOT_FOUND)
        val mandate = mandateOf(contract.mandateId)
        if (access.agentIdOrNull() != mandate.agentId) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
        val offer = eligibleOffer(mandate)
        if (offer.id != contract.offerId) throw ConflictException(ErrorCode.MANDATE_NOT_UNDER_OFFER)
        return contract
    }

    private fun ensureEditable(contract: Contract) {
        when (contract.status) {
            ContractStatus.EXPIRED -> throw ConflictException(ErrorCode.CONTRACT_EXPIRED)
            ContractStatus.CANCELLED -> throw ConflictException(ErrorCode.CONTRACT_CANCELLED)
            ContractStatus.SIGNED -> throw ConflictException(ErrorCode.CONTRACT_ALREADY_SIGNED)
            ContractStatus.DRAFT -> {}
            ContractStatus.PENDING_SIGNATURE ->
                if (contract.parties.any { party -> party.signatureRequired && party.signed }) {
                    throw ConflictException(ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE)
                }

            else -> throw ConflictException(ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE)
        }
    }

    private fun ensureComplete(agreement: LeaseAgreement?) {
        val missing = when {
            agreement?.leaseStartDate == null -> "leaseStartDate"
            agreement.ownerIdType == null || agreement.ownerIdType == ProofOfIdentityType.UNKNOWN -> "ownerIdType"
            agreement.ownerIdNumber.isNullOrBlank() -> "ownerIdNumber"
            agreement.renterIdType == null || agreement.renterIdType == ProofOfIdentityType.UNKNOWN -> "renterIdType"
            agreement.renterIdNumber.isNullOrBlank() -> "renterIdNumber"
            else -> null
        }
        if (missing != null) throw BadRequestException(ErrorCode.HTTP_INVALID_PARAMETER, missing)
    }

    private fun ownMandate(id: Long): Mandate {
        val mandate = world.mandates.firstOrNull { it.id == id }
            ?: throw NotFoundException(ErrorCode.MANDATE_NOT_FOUND)
        if (access.agentIdOrNull() != mandate.agentId) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
        return mandate
    }

    private fun mandateOf(id: Long?): Mandate =
        world.mandates.firstOrNull { it.id == id } ?: throw NotFoundException(ErrorCode.LEASE_AGREEMENT_NOT_FOUND)

    private fun eligibleOffer(mandate: Mandate): Offer {
        if (mandate.mandateType != MandateType.LISTING) throw BadRequestException(ErrorCode.MANDATE_NOT_LISTING)
        if (mandate.listingType != ListingType.RENTAL) throw ConflictException(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED)
        if (mandate.status != MandateStatus.UNDER_OFFER) throw ConflictException(ErrorCode.MANDATE_NOT_UNDER_OFFER)
        val offer = visitsAndOffers.currentAcceptedOffer(mandate.id)
            ?: throw ConflictException(ErrorCode.MANDATE_NOT_UNDER_OFFER)
        val leaseTerm = offer.leaseTerm
        if (leaseTerm == null || leaseTerm < 1) throw ConflictException(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED)
        return offer
    }
}
