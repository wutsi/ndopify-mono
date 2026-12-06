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

    /** Why a refusal, if the customer said. */
    val reason: OfferRefusalReason = OfferRefusalReason.UNKNOWN,

    /** True when the listing's agent declared the owner's refusal on his behalf; there is no owner signature then. */
    val relayed: Boolean = false,

    /** The relaying agent's name for a relayed refusal. */
    val relayedBy: String? = null,
)
