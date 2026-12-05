package com.wutsi.ndopify.offer.dto

import java.util.Date

/**
 * One customer's answer and its public proof; the evidence behind it never leaves the server. [signatureHash],
 * [qrCodeUrl] and [verifyUrl] are set for a [OfferSignatureDecision.SIGNED] answer only, [comment] for a
 * [OfferSignatureDecision.REFUSED] one only. Never the IP address, the browser nor the salt.
 */
data class OfferSignature(
    val role: OfferSignatureRole = OfferSignatureRole.UNKNOWN,
    val decision: OfferSignatureDecision = OfferSignatureDecision.UNKNOWN,
    val legalName: String = "",
    val decidedAt: Date = Date(),
    val signatureHash: String? = null,
    val qrCodeUrl: String? = null,
    val verifyUrl: String? = null,
    val comment: String? = null,
)
