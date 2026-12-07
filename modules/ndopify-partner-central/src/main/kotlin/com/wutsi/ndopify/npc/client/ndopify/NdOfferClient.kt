package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.offer.dto.CloseOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.dto.FallThroughOfferRequest
import com.wutsi.ndopify.offer.dto.ForwardOfferRequest
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.RelayOfferRefusalRequest
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.offer.dto.SendOfferRequest
import com.wutsi.ndopify.offer.dto.TransmitOfferRequest
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server offer endpoints (`/v1/offers`). Offers are tenant-scoped (`X-Tenant-ID`, see
 * `RestConfiguration`); ndopify-server lets the search mandate's agent create, update, delete, send, forward and
 * withdraw an offer, the listing's agent transmit it to the owner and relay the owner's refusal, and its agents or an
 * admin read it. [search] reads a search mandate's thread, [searchByListingMandate] the offers a listing received,
 * and [home] the signed-in agent's own triage read (not a mandate thread).
 */
@Service
class NdOfferClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /** Creates the draft from the accepted match's listing; returns the new offer's id. */
    fun create(request: CreateOfferRequest): Long =
        rest.post()
            .uri("/v1/offers")
            .body(request)
            .retrieve()
            .body<CreateOfferResponse>()
            ?.offerId
            ?: -1

    fun get(id: Long): Offer =
        rest.get()
            .uri("/v1/offers/{id}", id)
            .retrieve()
            .body<GetOfferResponse>()
            ?.offer
            ?: Offer()

    /** The mandate's offers, newest first; never their terms nor their documents. */
    fun search(mandateId: Long): List<OfferSummary> =
        rest.get()
            .uri { uri ->
                uri.path("/v1/offers")
                    .queryParam("mandate-id", mandateId)
                    .queryParam("limit", 100)
                    .build()
            }
            .retrieve()
            .body<SearchOfferResponse>()
            ?.offers
            ?: emptyList()

    /**
     * The offers a listing mandate received, newest first: from the buyer's signature on, never a draft nor his
     * refusal. The listing mandate's agent or an admin reads it; a missing or SEARCH mandate is refused by the server.
     */
    fun searchByListingMandate(mandateId: Long): List<OfferSummary> =
        rest.get()
            .uri { uri ->
                uri.path("/v1/offers")
                    .queryParam("listing-mandate-id", mandateId)
                    .queryParam("limit", 100)
                    .build()
            }
            .retrieve()
            .body<SearchOfferResponse>()
            ?.offers
            ?: emptyList()

    /** The signed-in agent's live offers, received and sent, each newest first; 403 for another agent's id. */
    fun home(agentId: Long): SearchAgentOffersResponse =
        rest.get()
            .uri { uri -> uri.path("/v1/offers/home").queryParam("agent-id", agentId).build() }
            .retrieve()
            .body<SearchAgentOffersResponse>()
            ?: SearchAgentOffersResponse()

    /** Updates the draft in place; [UpdateOfferRequest.version] is the one the agent read. */
    fun update(id: Long, request: UpdateOfferRequest) {
        rest.post()
            .uri("/v1/offers/{id}", id)
            .body(request)
            .retrieve()
            .toBodilessEntity()
    }

    /** Deletes the draft and its document references; the property may then receive a new offer. */
    fun delete(id: Long) {
        rest.delete()
            .uri("/v1/offers/{id}", id)
            .retrieve()
            .toBodilessEntity()
    }

    /**
     * Sends the draft to the buyer at the [version] the agent read, freezing its terms. ndopify-server answers 409
     * `OFFER_NOT_DRAFT`, `OFFER_VERSION_CONFLICT`, `MANDATE_NOT_APPROVED`, `MATCH_NOT_ACCEPTED` or
     * `LISTING_NOT_PUBLISHED` when it can't, and sends nothing.
     */
    fun send(id: Long, version: Long) {
        rest.post()
            .uri("/v1/offers/{id}/send", id)
            .body(SendOfferRequest(version = version))
            .retrieve()
            .toBodilessEntity()
    }

    /** Withdraws an offer awaiting the buyer or signed by him; 409 `OFFER_NOT_WITHDRAWABLE` otherwise. */
    fun withdraw(id: Long) {
        rest.post()
            .uri("/v1/offers/{id}/withdraw", id)
            .retrieve()
            .toBodilessEntity()
    }

    /**
     * Closes the accepted offer at its frozen price: both mandates of the deal close together and the listing leaves
     * the market. [version] is the one the confirmation was rendered with; ndopify-server answers 409
     * `OFFER_NOT_OWNER_APPROVED`, `OFFER_VERSION_CONFLICT` or `MANDATE_NOT_UNDER_OFFER` when it can't.
     */
    fun close(id: Long, version: Long) {
        rest.post()
            .uri("/v1/offers/{id}/close", id)
            .body(CloseOfferRequest(version = version))
            .retrieve()
            .toBodilessEntity()
    }

    /**
     * A declares the accepted deal *Sans suite*: both mandates return to approved and the listing takes offers again.
     * [version] is the one the confirmation was rendered with; ndopify-server answers 409
     * `OFFER_NOT_OWNER_APPROVED`, `OFFER_VERSION_CONFLICT` or `MANDATE_NOT_UNDER_OFFER`, and 400 on the reason or the
     * comment, when it can't.
     */
    fun fallThrough(id: Long, version: Long, reason: OfferFallThroughReason, comment: String?) {
        rest.post()
            .uri("/v1/offers/{id}/fall-through", id)
            .body(FallThroughOfferRequest(version = version, reason = reason, comment = comment))
            .retrieve()
            .toBodilessEntity()
    }

    /**
     * A hands the buyer-signed offer to the listing's agent, or straight to the owner when A is that agent too.
     * ndopify-server answers 409 `OFFER_NOT_BUYER_SIGNED`, `OFFER_VERSION_CONFLICT`, `MANDATE_NOT_APPROVED` or
     * `LISTING_NOT_PUBLISHED` when it can't.
     */
    fun forward(id: Long, version: Long) {
        rest.post()
            .uri("/v1/offers/{id}/forward", id)
            .body(ForwardOfferRequest(version = version))
            .retrieve()
            .toBodilessEntity()
    }

    /** The listing's agent transmits the offer to the owner; 409 `OFFER_NOT_WITH_AGENT` or a version conflict. */
    fun transmit(id: Long, version: Long) {
        rest.post()
            .uri("/v1/offers/{id}/transmit", id)
            .body(TransmitOfferRequest(version = version))
            .retrieve()
            .toBodilessEntity()
    }

    /** The listing's agent relays the owner's refusal; 409 `OFFER_NOT_RELAYABLE`, 400 on the reason or the comment. */
    fun relayRefusal(id: Long, version: Long, reason: OfferRefusalReason, comment: String?) {
        rest.post()
            .uri("/v1/offers/{id}/relay-refusal", id)
            .body(RelayOfferRefusalRequest(version = version, reason = reason, comment = comment))
            .retrieve()
            .toBodilessEntity()
    }
}
