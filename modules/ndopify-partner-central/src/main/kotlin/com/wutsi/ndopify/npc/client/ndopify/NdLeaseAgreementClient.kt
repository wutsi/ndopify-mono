package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server Lease agreement endpoints (`/v1/mandates/{id}/lease-agreement` and
 * `/v1/lease-agreements/{id}`): the listing mandate's Lease agreement read and its source facts, one Lease
 * agreement's read, its creation and the update of its draft. Lease agreements are tenant-scoped (`X-Tenant-ID`, see
 * `RestConfiguration`); only the listing mandate's Agent is allowed by ndopify-server, never an admin.
 */
@Service
class NdLeaseAgreementClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /** The listing mandate's Lease agreement read, with its source facts; [GetLeaseAgreementResponse.contract] is null before creation. */
    fun getForMandate(mandateId: Long): GetLeaseAgreementResponse =
        rest.get()
            .uri("/v1/mandates/{id}/lease-agreement", mandateId)
            .retrieve()
            .body<GetLeaseAgreementResponse>()
            ?: GetLeaseAgreementResponse()

    /** One Lease agreement's read, with its source facts. */
    fun get(leaseId: String): GetLeaseAgreementResponse =
        rest.get()
            .uri("/v1/lease-agreements/{id}", leaseId)
            .retrieve()
            .body<GetLeaseAgreementResponse>()
            ?: GetLeaseAgreementResponse()

    /** Creates the draft on the mandate's current accepted Offer; returns the new Lease agreement's Contract id. */
    fun create(mandateId: Long, request: CreateLeaseAgreementRequest): String =
        rest.post()
            .uri("/v1/mandates/{id}/lease-agreement", mandateId)
            .body(request)
            .retrieve()
            .body<CreateLeaseAgreementResponse>()
            ?.leaseAgreementId
            ?: ""

    /** Replaces the draft's editable fields; [UpdateLeaseAgreementRequest.version] is the one the agent read. */
    fun update(leaseId: String, request: UpdateLeaseAgreementRequest) {
        rest.post()
            .uri("/v1/lease-agreements/{id}", leaseId)
            .body(request)
            .retrieve()
            .toBodilessEntity()
    }
}
