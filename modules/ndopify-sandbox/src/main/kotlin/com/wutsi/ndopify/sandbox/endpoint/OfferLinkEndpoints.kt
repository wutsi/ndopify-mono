package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The buyer's side of an offer's e-signature link (`/v1/offers/links/{linkId}`), which the e-signature portal's offer
 * page reads and answers (`NdOfferClient`), as the server's `OfferEndpoints` and `OfferAnswerService` check it
 * ([VisitOfferAccess.readLink], [VisitOfferAccess.answerLink]). A signature or a refusal that passes every check
 * answers an empty `200` and changes nothing: the offer stays to answer. The owner's answers (`/approve`,
 * `/refuse-owner`) are not served: no owner is a persona.
 */
@RestController
@RequestMapping("/v1/offers/links/{linkId}")
class OfferLinkEndpoints(private val access: VisitOfferAccess) {
    companion object {
        // OfferAnswerService.MAX_COMMENT_LENGTH: the buyer's Précisions
        private const val MAX_COMMENT_LENGTH = 500
    }

    @GetMapping
    fun get(@PathVariable linkId: String): GetOfferResponse = GetOfferResponse(offer = access.readLink(linkId))

    @PostMapping("/sign")
    fun sign(@PathVariable linkId: String, @RequestBody request: SignOfferRequest) {
        access.answerLink(linkId, request.contentHash)
    }

    @PostMapping("/refuse")
    fun refuse(@PathVariable linkId: String, @RequestBody request: RefuseOfferRequest) {
        if ((request.comment?.trim()?.length ?: 0) > MAX_COMMENT_LENGTH) {
            throw BadRequestException(ErrorCode.HTTP_INVALID_PARAMETER)
        }
        access.answerLink(linkId, request.contentHash)
    }
}
