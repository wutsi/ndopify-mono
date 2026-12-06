package com.wutsi.ndopify.esignature.client.ndopify

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.GetOfferSignatureResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignatureCheck
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server offer endpoints the buyer's page and the public check use: the offer behind a buyer's
 * link (`/v1/offers/links/{linkId}`), its signature or refusal, and the check of a signature. ndopify-server decides who
 * may read, sign or refuse (an `e-signature` token whose party is the search mandate customer's): this client only
 * forwards the signer's token, and the tenant (`X-Tenant-ID`, see `RestConfiguration`).
 */
@Service
class NdOfferClient(
    @param:Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /**
     * The frozen offer behind [linkId], with its content hash; null on a 404 (an unknown link, a draft, another
     * tenant's). A 403 `OFFER_ACCESS_DENIED` (the link is someone else's) is thrown.
     */
    fun getByLink(linkId: String): Offer? =
        try {
            rest.get()
                .uri("/v1/offers/links/{linkId}", linkId)
                .retrieve()
                .body<GetOfferResponse>()
                ?.offer
        } catch (ex: HttpClientErrorException.NotFound) {
            null
        }

    fun sign(linkId: String, request: SignOfferRequest) {
        rest.post()
            .uri("/v1/offers/links/{linkId}/sign", linkId)
            .body(request)
            .retrieve()
            .toBodilessEntity()
    }

    fun refuse(linkId: String, request: RefuseOfferRequest) {
        rest.post()
            .uri("/v1/offers/links/{linkId}/refuse", linkId)
            .body(request)
            .retrieve()
            .toBodilessEntity()
    }

    /**
     * Null when ndopify-server answers 404 `OFFER_SIGNATURE_NOT_FOUND` for [hash]; any other error, incl. another 404,
     * is thrown: an unknown route, a proxy's 404 or one without a readable body must never read as an invalid signature.
     */
    fun getSignature(offerId: Long, hash: String): OfferSignatureCheck? =
        try {
            rest.get()
                .uri("/v1/offers/{id}/signatures/{hash}", offerId, hash)
                .retrieve()
                .body<GetOfferSignatureResponse>()
                ?.signature
        } catch (ex: HttpClientErrorException.NotFound) {
            if (errorCode(ex) == ErrorCode.OFFER_SIGNATURE_NOT_FOUND) null else throw ex
        }

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }
}
