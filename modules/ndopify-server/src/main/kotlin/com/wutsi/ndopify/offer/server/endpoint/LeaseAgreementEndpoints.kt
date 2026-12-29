package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.offer.server.service.LeaseAgreementService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The listing Agent's Lease agreement on a rental listing mandate that is Under offer: the read of its mandate's
 * current accepted Offer (whether it has a draft Lease agreement and the source facts), the read of one Lease
 * agreement, its creation and the update of its draft. Only the listing mandate's Agent, never an admin;
 * [LeaseAgreementService] owns the access, the eligibility and the locking.
 */
@RestController
@RequestMapping("/v1")
class LeaseAgreementEndpoints(
    private val service: LeaseAgreementService,
) {
    /**
     * The listing mandate's Lease agreement read. Errors, in order: 401 [ErrorCode.AUTH_UNAUTHORIZED], 404
     * [ErrorCode.MANDATE_NOT_FOUND] (unknown or of another tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (another
     * Agent, an admin, the Customer), 400 [ErrorCode.MANDATE_NOT_LISTING], 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409 [ErrorCode.MANDATE_NOT_UNDER_OFFER] (not
     * Under offer, or no accepted Offer), 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (no lease term on the Offer).
     */
    @GetMapping("/mandates/{id}/lease-agreement")
    fun getForMandate(@PathVariable id: Long): GetLeaseAgreementResponse = service.getForMandate(id)

    /**
     * A Lease agreement's read with its source facts. Errors, in order: 401 [ErrorCode.AUTH_UNAUTHORIZED], 404
     * [ErrorCode.LEASE_AGREEMENT_NOT_FOUND] (unknown, another tenant, a non-lease Contract), 403
     * [ErrorCode.MANDATE_ACCESS_DENIED], 400 [ErrorCode.MANDATE_NOT_LISTING], 409
     * [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409 [ErrorCode.MANDATE_NOT_UNDER_OFFER] (the
     * mandate left Under offer, or its Offer is closed or no longer its current accepted one).
     */
    @GetMapping("/lease-agreements/{id}")
    fun get(@PathVariable id: String): GetLeaseAgreementResponse = service.get(id)

    /**
     * Creates a draft Lease agreement on the listing mandate's current accepted Offer. Errors, in order: 401
     * [ErrorCode.AUTH_UNAUTHORIZED], 404 [ErrorCode.MANDATE_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 400
     * [ErrorCode.MANDATE_NOT_LISTING], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (a sale listing mandate), 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER], 409 [ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED] (no lease term), 409
     * [ErrorCode.LEASE_AGREEMENT_ALREADY_EXISTS], 400 [ErrorCode.HTTP_INVALID_PARAMETER] on each invalid lease field.
     */
    @PostMapping("/mandates/{id}/lease-agreement")
    fun create(
        @PathVariable id: Long,
        @RequestBody request: CreateLeaseAgreementRequest,
    ): CreateLeaseAgreementResponse = service.create(id, request)

    /**
     * Replaces the editable fields of a draft Lease agreement. Errors, in order: 401 [ErrorCode.AUTH_UNAUTHORIZED],
     * 404 [ErrorCode.LEASE_AGREEMENT_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER], 409 [ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE], 409
     * [ErrorCode.CONTRACT_VERSION_CONFLICT], 400 [ErrorCode.HTTP_INVALID_PARAMETER] on each invalid lease field.
     */
    @PostMapping("/lease-agreements/{id}")
    fun update(
        @PathVariable id: String,
        @RequestBody request: UpdateLeaseAgreementRequest,
    ) {
        service.update(id, request)
    }
}
