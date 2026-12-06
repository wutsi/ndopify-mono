package com.wutsi.ndopify.esignature.ui.verify

import com.wutsi.ndopify.esignature.client.ndopify.NdOfferClient
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable

/**
 * The page the QR code beside a buyer's offer signature opens, `/verify/offers/{offerId}/{signatureHash}`. Public: no
 * session, no cookie, no script, and nothing but the offer's number, the signer's name, the date and time of the
 * signature and its hash: never the terms, the documents, nor a link to the offer.
 *
 * Valid when ndopify-server finds a signed answer with that hash (it decides); a hash that isn't 64 hex characters, or
 * an offer id that isn't a number, is invalid without calling it. Only its 404 `OFFER_SIGNATURE_NOT_FOUND` is invalid:
 * any other error (5xx, another 404, I/O) is thrown, so that it shows as an error page, never as an invalid signature.
 * Both states are an HTTP 200.
 */
@Controller
class VerifyOfferController(
    private val offerClient: NdOfferClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        const val VIEW = "verify-offer"

        private val SHA256 = Regex("^[0-9a-f]{64}$")
    }

    @GetMapping("/verify/offers/{offerId}/{signatureHash}")
    fun verify(
        @PathVariable offerId: String,
        @PathVariable signatureHash: String,
        model: Model,
    ): String {
        model.addAttribute("view", view(offerId.trim().toLongOrNull(), signatureHash.trim().lowercase()))
        return VIEW
    }

    private fun view(offerId: Long?, hash: String): VerifyOfferView {
        if (offerId == null || !SHA256.matches(hash)) return VerifyOfferView(valid = false)

        val signature = offerClient.getSignature(offerId, hash) ?: return VerifyOfferView(valid = false)
        val formatter = TenantFormatter(tenantContext.getTenant())
        return VerifyOfferView(
            valid = true,
            offerNumber = signature.offerNumber,
            signerName = signature.legalName,
            signedAt = "${formatter.date(signature.signedAt)} à ${formatter.time(signature.signedAt)}",
            signatureHash = hash,
        )
    }
}
