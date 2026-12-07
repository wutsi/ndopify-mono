package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.offer.dto.OfferSignatureRole

/** One side's ending of an offer: the buyer's signature, refusal or expiry, or the owner's answer. */
sealed interface OfferAnsweredOutcome {
    /** Which side of the handoff answered; the owner only answers from `WITH_OWNER` on. */
    val role: OfferSignatureRole
}

/** How an offer sent to its buyer ended: he signed it, refused it, or let its deadline pass. */
enum class OfferAnswerOutcome : OfferAnsweredOutcome {
    SIGNED,
    REFUSED,
    EXPIRED,
    ;

    override val role: OfferSignatureRole
        get() = OfferSignatureRole.BUYER
}

/**
 * How the owner's side of the offer transmitted to him ended: he accepted it, refused it (himself or through his
 * agent), or let his deadline pass.
 */
enum class OfferOwnerOutcome : OfferAnsweredOutcome {
    OWNER_APPROVED,
    OWNER_REFUSED,
    OWNER_EXPIRED,
    ;

    override val role: OfferSignatureRole
        get() = OfferSignatureRole.OWNER
}

/**
 * Published inside the transaction that closes one side of an offer: the buyer's signature, refusal or expiry
 * (`OfferAnswerService`), the owner's approval (`OfferAnswerService`), or a refusal the listing's agent relayed
 * (`OfferHandoffService`). Carries ids rather than the entity, so a listener reloads what it needs; [tenantId] is the
 * offer's, since an after-commit listener runs on a thread that has none. [relayed] marks a refusal B declared on the
 * owner's behalf — the listing's agent already knows it, only the search agent hears it. Never a customer's comment nor
 * any signature evidence.
 */
data class OfferAnsweredEvent(
    val offerId: Long,
    val tenantId: Long,
    val outcome: OfferAnsweredOutcome,
    val relayed: Boolean = false,
)
