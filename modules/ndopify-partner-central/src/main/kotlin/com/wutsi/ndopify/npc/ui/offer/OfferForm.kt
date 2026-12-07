package com.wutsi.ndopify.npc.ui.offer

/**
 * The offer form's answers, as the agent typed them; every value stays a String so a hand-edited post is a field
 * error, never a binding failure. A rental fills [rent], [advanceRent], [securityDeposit] and [leaseTerm]; a sale
 * [price] and [earnestMoney]. [version] is the offer's version on an edit, 0 on a create.
 */
data class OfferForm(
    val rent: String = "",
    val price: String = "",
    val advanceRent: String = "",
    val securityDeposit: String = "",
    val leaseTerm: String = "",
    val earnestMoney: String = "",
    val comment: String = "",
    val documentIds: List<Long> = emptyList(),
    val version: Long = 0,
)

/**
 * The *Sans suite* declaration's answers, as A submitted them: [version] the offer's version the confirmation was
 * rendered with, [reason] the chosen [com.wutsi.ndopify.offer.dto.OfferFallThroughReason]'s name (empty when none was
 * chosen) and [comment] the optional *Précisions*. Every value stays a String so a hand-edited post is a field error,
 * never a binding failure.
 */
data class FallThroughForm(
    val version: Long = 0,
    val reason: String = "",
    val comment: String = "",
)
