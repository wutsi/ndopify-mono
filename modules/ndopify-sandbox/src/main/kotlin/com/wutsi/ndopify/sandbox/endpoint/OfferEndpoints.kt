package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferRequest
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.offer.dto.SendOfferRequest
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * The offers of Partner Central's Espace agent, mandate page and offer pages (`NdOfferClient`), as the server's
 * `OfferEndpoints` and `OfferService` check them ([VisitOfferAccess], [MandateAccess]).
 * - a thread needs exactly one of `mandate-id` and `listing-mandate-id`: neither is `400 HTTP_MISSING_PARAMETER` (on
 *   `mandate-id`), both too (on `listing-mandate-id`). A search mandate's thread is its offers newest first, for whoever
 *   may read the mandate ([MandateAccess.readMandate]). A listing mandate's is the offers it received (the closed Offers
 *   9011 and 9012 on its closed listings included), after the same read check and the server's `400 MANDATE_NOT_LISTING`
 *   for a SEARCH mandate;
 * - the home is the persona's own (`400 HTTP_MISSING_PARAMETER` without `agent-id`): `sent` its offers in the server's
 *   `OfferStatuses.HOME_SENT`, `received` none: the world's closed received Offers 9011 and 9012 on its listings stay off
 *   the home (#942, out of scope).
 *
 * The draft's actions Partner Central offers (save, send, delete) answer what the server answers on success (an empty
 * `200`, a `204` for the delete) and change nothing: the server's `409`s are not copied, since the world never moves.
 * The creation and every later step (withdraw, forward, transmit, close, fall-through, the e-signature links) answer
 * `501`.
 */
@RestController
@RequestMapping("/v1/offers")
class OfferEndpoints(
    private val access: VisitOfferAccess,
    private val mandates: MandateAccess,
    private val world: SandboxVisitsAndOffers,
) {
    companion object {
        // OfferStatuses.HOME_SENT
        private val HOME_SENT = setOf(
            OfferStatus.DRAFT,
            OfferStatus.AWAITING_BUYER,
            OfferStatus.BUYER_SIGNED,
            OfferStatus.WITH_AGENT,
            OfferStatus.WITH_OWNER,
            OfferStatus.OWNER_APPROVED,
            OfferStatus.BUYER_REFUSED,
            OfferStatus.WITHDRAWN,
            OfferStatus.EXPIRED,
            OfferStatus.OWNER_REFUSED,
            OfferStatus.CLOSED_BY_ACCEPTANCE,
        )
        private val NEWEST_FIRST = compareByDescending<Offer> { it.id }
    }

    @GetMapping
    fun search(@ModelAttribute request: SearchOfferRequest): SearchOfferResponse {
        val mandateId = request.mandateId
        val listingMandateId = request.listingMandateId
        if (mandateId != null && listingMandateId != null) throw BadRequestException(ErrorCode.HTTP_MISSING_PARAMETER)
        if (listingMandateId != null) {
            val mandate = mandates.readMandate(listingMandateId)
            if (mandate.mandateType != MandateType.LISTING) throw BadRequestException(ErrorCode.MANDATE_NOT_LISTING)
            val offers = world.searchByListingMandate(listingMandateId)
            return SearchOfferResponse(
                offers = offers.drop(request.offset).take(request.limit).map { world.summary(it) },
                total = offers.size.toLong(),
            )
        }
        if (mandateId == null) throw BadRequestException(ErrorCode.HTTP_MISSING_PARAMETER)

        mandates.readMandate(mandateId)
        val offers = world.offers.filter { it.mandateId == mandateId }.sortedWith(NEWEST_FIRST)
        return SearchOfferResponse(
            offers = offers.drop(request.offset).take(request.limit).map { world.summary(it) },
            total = offers.size.toLong(),
        )
    }

    @GetMapping("/home")
    fun home(@RequestParam(name = "agent-id", required = false) agentId: Long?): SearchAgentOffersResponse {
        access.ownHome(agentId ?: throw BadRequestException(ErrorCode.HTTP_MISSING_PARAMETER))
        val sent = world.offers
            .filter { it.buyerAgentId == agentId && it.status in HOME_SENT }
            .sortedWith(NEWEST_FIRST)
        return SearchAgentOffersResponse(sent = sent.map { world.summary(it) })
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetOfferResponse = GetOfferResponse(offer = access.readOffer(id))

    @PostMapping("/{id}")
    fun update(@PathVariable id: Long, @RequestBody request: UpdateOfferRequest) {
        access.ownOffer(id)
    }

    @PostMapping("/{id}/send")
    fun send(@PathVariable id: Long, @RequestBody request: SendOfferRequest) {
        access.ownOffer(id)
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long) {
        access.ownOffer(id)
    }
}
