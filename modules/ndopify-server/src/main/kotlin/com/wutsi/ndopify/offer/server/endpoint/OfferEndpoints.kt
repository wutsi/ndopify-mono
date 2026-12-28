package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.offer.dto.CloseOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.dto.FallThroughOfferRequest
import com.wutsi.ndopify.offer.dto.ForwardOfferRequest
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.GetOfferSignatureResponse
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.RelayOfferRefusalRequest
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferRequest
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.offer.dto.SendOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.offer.dto.TransmitOfferRequest
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.offer.server.service.OfferAnswerService
import com.wutsi.ndopify.offer.server.service.OfferCloseService
import com.wutsi.ndopify.offer.server.service.OfferEmailService
import com.wutsi.ndopify.offer.server.service.OfferFallThroughService
import com.wutsi.ndopify.offer.server.service.OfferHandoffService
import com.wutsi.ndopify.offer.server.service.OfferSendService
import com.wutsi.ndopify.offer.server.service.OfferService
import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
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
 * An agent drafts an offer from an ACCEPTED match of its APPROVED SEARCH mandate: its agent alone may create it, its
 * agent or an admin may read it. [OfferService] owns the rules and the access checks, since it resolves them from the
 * offer's mandate. The buyer reads, signs or refuses it through its random link (`/links/{linkId}`,
 * [OfferAnswerService], his e-signature token only), and so does the owner once the offer was transmitted to him
 * (`/approve`, `/refuse-owner`); anyone may check a signature from its QR code.
 */
@RestController
@RequestMapping("/v1/offers")
class OfferEndpoints(
    private val service: OfferService,
    private val sendService: OfferSendService,
    private val answerService: OfferAnswerService,
    private val handoffService: OfferHandoffService,
    private val closeService: OfferCloseService,
    private val fallThroughService: OfferFallThroughService,
    private val emailService: OfferEmailService,
) {
    /**
     * Creates the DRAFT offer. Errors, in order: 404 [ErrorCode.MANDATE_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED], 409 [ErrorCode.MANDATE_NOT_APPROVED], 409 [ErrorCode.MANDATE_NOT_SEARCH], 404
     * [ErrorCode.MATCH_NOT_FOUND] (unknown or of another mandate), 409 [ErrorCode.MATCH_NOT_ACCEPTED], 404
     * [ErrorCode.LISTING_NOT_FOUND], 409 [ErrorCode.LISTING_NOT_PUBLISHED], 409 [ErrorCode.LISTING_UNDER_OFFER], 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `matchId` (another listing type), 409 [ErrorCode.OFFER_ALREADY_EXISTS]
     * (with `data["offerId"]`), then the terms' and the documents' 400s. Nothing is written on a refusal.
     */
    @PostMapping
    fun create(@RequestBody request: CreateOfferRequest): CreateOfferResponse {
        val offer = service.create(request)
        return CreateOfferResponse(offerId = offer.id ?: -1)
    }

    /**
     * A mandate's offers thread, newest first. With `mandate-id` the search mandate's thread (its agent or an admin);
     * with `listing-mandate-id` the offers the listing received (the listing mandate's agent or an admin). Exactly one is
     * required: neither is 400 [ErrorCode.HTTP_MISSING_PARAMETER] on `mandate-id`, both on `listing-mandate-id`.
     */
    @GetMapping
    fun search(@ModelAttribute request: SearchOfferRequest): SearchOfferResponse {
        val mandateId = request.mandateId
        val listingMandateId = request.listingMandateId
        if (mandateId != null && listingMandateId != null) {
            throw missing("listing-mandate-id")
        }
        val limit = OffsetLimitPageRequest.limit(request.limit)
        return if (listingMandateId != null) {
            SearchOfferResponse(
                offers = service.searchByListingMandate(listingMandateId, limit, request.offset),
                total = service.countByListingMandate(listingMandateId),
            )
        } else {
            val searchMandateId = mandateId ?: throw missing("mandate-id")
            SearchOfferResponse(
                offers = service.search(searchMandateId, limit, request.offset),
                total = service.count(searchMandateId),
            )
        }
    }

    /**
     * The signed-in agent's offers, received and sent: live offers plus every ended offer within the configured
     * grace window (default 7 days), the offers another agent's buyer made on its listings
     * ([SearchAgentOffersResponse.received]) and its own ([SearchAgentOffersResponse.sent]), each newest first. 400
     * [ErrorCode.HTTP_MISSING_PARAMETER] on `agent-id`; 401 [ErrorCode.AUTH_UNAUTHORIZED]; 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] for another agent's id. An admin reads any; the read carries no terms,
     * documents, paths or contact details.
     */
    @GetMapping("/home")
    fun home(
        @RequestParam(name = "agent-id", required = false) agentId: Long?,
    ): SearchAgentOffersResponse = service.home(agentId ?: throw missing("agent-id"))

    /** The offer's page: 404 [ErrorCode.OFFER_NOT_FOUND], then 403 [ErrorCode.MANDATE_ACCESS_DENIED]. */
    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetOfferResponse {
        return GetOfferResponse(offer = service.find(id))
    }

    /**
     * Updates the DRAFT offer in place; answers 200 with no body. Errors, in order: 404
     * [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's
     * agent only, never an admin), 409 [ErrorCode.OFFER_NOT_DRAFT], 409 [ErrorCode.MANDATE_NOT_APPROVED], 409
     * [ErrorCode.MATCH_NOT_ACCEPTED], 409 [ErrorCode.OFFER_VERSION_CONFLICT] (a stale `version`), then the terms' and
     * the documents' 400s. Nothing is written on a refusal.
     */
    @PostMapping("/{id}")
    fun update(@PathVariable id: Long, @RequestBody request: UpdateOfferRequest) {
        service.update(id, request)
    }

    /**
     * Deletes the DRAFT offer and its document references; answers 204 with no body. Errors, in order: 404
     * [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), then 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the
     * mandate's agent only, never an admin), 409 [ErrorCode.OFFER_NOT_DRAFT] (a sent offer is withdrawn, never
     * deleted).
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long) {
        service.delete(id)
    }

    /**
     * Sends the DRAFT offer to the buyer, frozen with a deadline; answers 200 with no body. Errors, in order: 404
     * [ErrorCode.OFFER_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an admin),
     * 409 [ErrorCode.OFFER_NOT_DRAFT], 409 [ErrorCode.OFFER_VERSION_CONFLICT], 409 [ErrorCode.MANDATE_NOT_APPROVED],
     * 409 [ErrorCode.MATCH_NOT_ACCEPTED], 409 [ErrorCode.LISTING_NOT_PUBLISHED], then the terms' and the documents'
     * 400s (see [OfferSendService.send]). Nothing is written nor sent on a refusal.
     */
    @PostMapping("/{id}/send")
    fun send(@PathVariable id: Long, @RequestBody request: SendOfferRequest) {
        sendService.send(id, request)
    }

    /**
     * A withdraws the offer he sent; answers 200 with no body. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an admin), then 409
     * [ErrorCode.OFFER_NOT_WITHDRAWABLE] unless it awaits the buyer before its deadline, the buyer signed it or it was
     * forwarded to the listing's agent before its transmission to the owner (see [OfferSendService.withdraw]). The
     * listing's agent is notified when it already had the offer; no e-mail to the buyer.
     */
    @PostMapping("/{id}/withdraw")
    fun withdraw(@PathVariable id: Long) {
        sendService.withdraw(id)
    }

    /**
     * Sends the waiting customer the offer's e-mail again (#920): `AWAITING_BUYER` resends the buyer's e-mail (the
     * search mandate's agent only), `WITH_OWNER` the owner's (the listing mandate's agent only); answers 200 with no
     * body. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 409
     * [ErrorCode.OFFER_NOT_AWAITING_ANSWER], 409 [ErrorCode.OFFER_EXPIRED] (past that customer's deadline, the expiry
     * job not run yet), 409 [ErrorCode.OFFER_RATE_LIMITED] (see [OfferEmailService.resendEmail]).
     */
    @PostMapping("/{id}/resend-email")
    fun resendEmail(@PathVariable id: Long) {
        emailService.resendEmail(id)
    }

    /**
     * A hands the buyer-signed offer to the listing's agent, or straight to the owner when he is that agent too;
     * answers 200 with no body. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the search agent only, never an admin), 409
     * [ErrorCode.OFFER_NOT_BUYER_SIGNED], 409 [ErrorCode.OFFER_VERSION_CONFLICT], 409
     * [ErrorCode.MANDATE_NOT_APPROVED] (search or listing mandate), 409 [ErrorCode.LISTING_NOT_PUBLISHED] (see
     * [OfferHandoffService.forward]). Nothing is written nor sent on a refusal.
     */
    @PostMapping("/{id}/forward")
    fun forward(@PathVariable id: Long, @RequestBody request: ForwardOfferRequest) {
        handoffService.forward(id, request)
    }

    /**
     * The listing's agent transmits the offer received from A to the owner; answers 200 with no body. Errors, in order:
     * 404 [ErrorCode.OFFER_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the listing's agent only, never an
     * admin), 409 [ErrorCode.OFFER_NOT_WITH_AGENT], 409 [ErrorCode.OFFER_VERSION_CONFLICT], 409
     * [ErrorCode.MANDATE_NOT_APPROVED], 409 [ErrorCode.LISTING_NOT_PUBLISHED] (see [OfferHandoffService.transmit]).
     * Nothing is written nor sent on a refusal.
     */
    @PostMapping("/{id}/transmit")
    fun transmit(@PathVariable id: Long, @RequestBody request: TransmitOfferRequest) {
        handoffService.transmit(id, request)
    }

    /**
     * The listing's agent relays the refusal the owner gave on the phone; answers 200 with no body. Errors, in order:
     * 404 [ErrorCode.OFFER_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the listing's agent only, never an
     * admin), 409 [ErrorCode.OFFER_NOT_RELAYABLE] unless `WITH_AGENT`, `WITH_OWNER`, or `EXPIRED` after
     * reaching the owner, 409
     * [ErrorCode.OFFER_VERSION_CONFLICT], 400 [ErrorCode.HTTP_INVALID_PARAMETER] on `reason` and on `comment` (see
     * [OfferHandoffService.relayRefusal]). Nothing is written on a refusal.
     */
    @PostMapping("/{id}/relay-refusal")
    fun relayRefusal(@PathVariable id: Long, @RequestBody request: RelayOfferRefusalRequest) {
        handoffService.relayRefusal(id, request)
    }

    /**
     * A closes the accepted offer at its frozen price: both mandates close, the listing leaves the market and its open
     * visits are cancelled; answers 200 with no body. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the search mandate's agent only, never an admin), 409
     * [ErrorCode.OFFER_NOT_OWNER_APPROVED], 409 [ErrorCode.OFFER_VERSION_CONFLICT], 404 [ErrorCode.LISTING_NOT_FOUND],
     * then 404 [ErrorCode.MANDATE_NOT_FOUND] / 409 [ErrorCode.MANDATE_NOT_UNDER_OFFER] (see [OfferCloseService.close]).
     * Nothing is written on a refusal.
     */
    @PostMapping("/{id}/close")
    fun close(@PathVariable id: Long, @RequestBody request: CloseOfferRequest) {
        closeService.close(id, request)
    }

    /**
     * A declares the accepted offer's deal *Sans suite*: both mandates return to approved and the listing takes offers
     * again; answers 200 with no body. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the search mandate's agent only, never an admin), 409
     * [ErrorCode.OFFER_NOT_OWNER_APPROVED], 409 [ErrorCode.OFFER_VERSION_CONFLICT], 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `reason` and `comment`, then 404 [ErrorCode.MANDATE_NOT_FOUND] / 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER] (see [OfferFallThroughService.fallThrough]). Nothing is written on a refusal.
     */
    @PostMapping("/{id}/fall-through")
    fun fallThrough(@PathVariable id: Long, @RequestBody request: FallThroughOfferRequest) {
        fallThroughService.fallThrough(id, request)
    }

    /**
     * The offer behind the link, for its buyer from the send on and for its owner once it was transmitted to him or when
     * a relayed refusal closed it; 404 [ErrorCode.OFFER_NOT_FOUND] (unknown link, a DRAFT, another tenant's), 401
     * [ErrorCode.AUTH_UNAUTHORIZED], 403 [ErrorCode.OFFER_ACCESS_DENIED] (anyone but the buyer or the owner, from the
     * e-signature portal; the owner before the offer reached him too). The `callerRole` says which side the caller is;
     * the status reads `EXPIRED` past its deadline.
     */
    @GetMapping("/links/{linkId}")
    fun getByLink(@PathVariable linkId: String): GetOfferResponse {
        return GetOfferResponse(offer = answerService.findByLink(linkId))
    }

    /**
     * The buyer signs the offer; answers 200 with no body. Errors, in order: 400 [ErrorCode.HTTP_INVALID_PARAMETER] on
     * `ipAddress`, `userAgent`, `contentHash`; 404 [ErrorCode.OFFER_NOT_FOUND]; 401; 403 [ErrorCode.OFFER_ACCESS_DENIED];
     * 409 [ErrorCode.OFFER_NOT_AWAITING_BUYER], 409 [ErrorCode.OFFER_EXPIRED], 409 [ErrorCode.OFFER_CONTENT_MISMATCH]
     * (see [OfferAnswerService.sign]). Nothing is written on a refusal.
     */
    @PostMapping("/links/{linkId}/sign")
    fun sign(@PathVariable linkId: String, @RequestBody request: SignOfferRequest) {
        answerService.sign(linkId, request)
    }

    /**
     * The buyer refuses the offer, which closes it; answers 200 with no body. Errors: as [sign], with a 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `comment` (over 500) after `contentHash` (see [OfferAnswerService.refuse]).
     */
    @PostMapping("/links/{linkId}/refuse")
    fun refuse(@PathVariable linkId: String, @RequestBody request: RefuseOfferRequest) {
        answerService.refuse(linkId, request)
    }

    /**
     * The owner approves the offer transmitted to him, accepting it and putting both mandates under offer; answers 200
     * with no body. Errors, in order: 400 [ErrorCode.HTTP_INVALID_PARAMETER] on `ipAddress`, `userAgent`, `contentHash`;
     * 404 [ErrorCode.OFFER_NOT_FOUND]; 401; 403 [ErrorCode.OFFER_ACCESS_DENIED] (the listing mandate's customer from the
     * e-signature portal only, no admin bypass); 409 [ErrorCode.OFFER_NOT_WITH_OWNER], 409
     * [ErrorCode.OFFER_CONTENT_MISMATCH], under the locks 409 [ErrorCode.MANDATE_NOT_APPROVED] and 409
     * [ErrorCode.OFFER_EXPIRED] (past the owner's deadline; see [OfferAnswerService.approve]).
     * Nothing is written on a refusal.
     */
    @PostMapping("/links/{linkId}/approve")
    fun approve(@PathVariable linkId: String, @RequestBody request: SignOfferRequest) {
        answerService.approve(linkId, request)
    }

    /**
     * The owner refuses the offer transmitted to him, which closes it; answers 200 with no body. The path is not
     * `/refuse` (the buyer's own): the two answers carry different bodies. Errors, in order: 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `ipAddress`, `userAgent`, `contentHash`, `reason` and `comment` (over 1 000);
     * 404 [ErrorCode.OFFER_NOT_FOUND]; 401; 403 [ErrorCode.OFFER_ACCESS_DENIED] (the listing mandate's customer from the
     * e-signature portal only); 409 [ErrorCode.OFFER_NOT_WITH_OWNER], 409 [ErrorCode.OFFER_EXPIRED] (past the
     * owner's deadline), 409 [ErrorCode.OFFER_CONTENT_MISMATCH] (see [OfferAnswerService.refuseByOwner]).
     */
    @PostMapping("/links/{linkId}/refuse-owner")
    fun refuseByOwner(@PathVariable linkId: String, @RequestBody request: OwnerRefuseOfferRequest) {
        answerService.refuseByOwner(linkId, request)
    }

    /**
     * Public, without a token (the tenant from `X-Tenant-ID`): the check of a buyer's signature its QR code opens — the
     * offer's number, the signer and when, never the terms. 404 [ErrorCode.OFFER_SIGNATURE_NOT_FOUND] otherwise.
     */
    @GetMapping("/{id}/signatures/{hash}")
    fun getSignature(@PathVariable id: Long, @PathVariable hash: String): GetOfferSignatureResponse {
        return GetOfferSignatureResponse(signature = answerService.findSignature(id, hash))
    }

    private fun missing(name: String) = BadRequestException(
        error = Error(
            code = ErrorCode.HTTP_MISSING_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_QUERY),
        )
    )
}
