package com.wutsi.ndopify.web.client.ndopify

import com.wutsi.ndopify.mandate.dto.ConfirmMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.GetMandateConfirmationResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server mandate endpoints (`/v1/mandates`). The customer's `public-portal` token reads its own
 * mandate only: any other is a 403. The confirmation endpoints (lookup and confirm) are public, with no token: the
 * link's token is the credential, and the tenant comes from `X-Tenant-ID` as for every tenant-scoped call.
 */
@Service
class NdMandateClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    fun get(id: Long): Mandate =
        rest.get()
            .uri("/v1/mandates/{id}", id)
            .retrieve()
            .body<GetMandateResponse>()
            ?.mandate
            ?: Mandate()

    /**
     * Creates a mandate (the SEARCH one of a visitor of a listing's page) and returns the server's response: its id,
     * whether the customer must confirm the submitted address, and the masked address. Without a token: the endpoint is
     * public, and the server takes the search's criteria from the origin listing, never from the request. A 400 / 404 /
     * 409 is the caller's to handle. An older server's body omits the confirmation fields (API-3).
     */
    fun create(request: CreateMandateRequest): CreateMandateResponse =
        rest.post()
            .uri("/v1/mandates")
            .contentType(MediaType.APPLICATION_JSON)
            .body(request)
            .retrieve()
            .body<CreateMandateResponse>()
            ?: CreateMandateResponse()

    /**
     * What a confirmation link resolves to, without consuming it; the DTO's default (`UNKNOWN`) when the body is
     * missing.
     */
    fun confirmation(token: String): MandateConfirmation =
        rest.get()
            .uri { uri -> uri.path("/v1/mandates/confirmation").queryParam("token", token).build() }
            .retrieve()
            .body<GetMandateConfirmationResponse>()
            ?.confirmation
            ?: MandateConfirmation()

    /** Consumes the confirmation link: confirms the address and dispatches the mandate; a 404 or 409 is the caller's. */
    fun confirm(token: String) {
        rest.post()
            .uri("/v1/mandates/confirmation")
            .contentType(MediaType.APPLICATION_JSON)
            .body(ConfirmMandateRequest(token))
            .retrieve()
            .toBodilessEntity()
    }
}
