package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.npc.ui.common.ReviewRowView

/**
 * A mandate as its page shows it (`templates/mandate.html`): dates already worded in the tenant's time zone, null
 * when unknown (ex: the contract couldn't be loaded), so the page leaves the line out.
 */
data class MandateView(
    val id: Long,
    val status: MandateStatus,
    val title: String,
    val tag: MandateRules.Tag,
    val words: MandateRules.PartyWords,
    /** A landlord's listing, not a search. */
    val owner: Boolean,
    /** A sale mandate (a listing's sale, or a buyer's search): its closing screens say price, never rent. */
    val sale: Boolean,
    val acceptedAt: String?,
    /** Assigné > En approbation > Actif > Fermé (or Annulé). */
    val steps: List<StepView>,
    val currentStep: Int,
    /** "Étape 2 sur 4 · En approbation, le 15 octobre 2026": the phones' line under the steps. */
    val stepSummary: String,
    val requestedAt: String?,
    val signatureDeadline: String?,
    val deadlinePassed: Boolean,
    val approvedAt: String?,
    val validUntil: String?,
    val closedAt: String?,
    val cancellation: String?,
    val cancellationReason: String?,
    /** A closed mandate whose deal offer couldn't be read: the offer section says it is unavailable, never a dead link. */
    val dealOfferUnavailable: Boolean,
    /** Null when the customer can't be loaded. */
    val contact: ContactView?,
    /** The nationality given with this mandate, a line of the contact card (hidden with it). */
    val nationality: NationalityView = NationalityView(null, false),
    /**
     * Sector, amount, moving date, type (with its rooms), comments, and a purchase's required documents (shown with the
     * documents note): always visible.
     */
    val keyCriteria: List<ReviewRowView>,
    /** Under "Voir tous les critères". */
    val moreCriteria: List<ReviewRowView>,
    /** A purchase requiring at least one title document, whatever its type: the page shows the documents-filter note. */
    val titleDocumentsRequired: Boolean,
    val editable: Boolean,
    val cancellable: Boolean,
    val signatureTtlDays: Int?, // Null without a request for signature
    val hasContract: Boolean,

    /** The mandate points at a contract (it was sent at least once), readable or not. */
    val contractExpected: Boolean,

    /** An editable mandate that never had a contract: the terms shown are the send page's defaults. */
    val termsPreview: Boolean,

    val contractDuration: String?, // "6 mois"; null without a contract nor a preview

    /** The contract's auto-renewal is on and can still renew: on the contract and its mandate not ended (PRD-007). */
    val renewalActive: Boolean,

    /** A closed or cancelled mandate whose contract was signed: its contract will not renew (PRD-007). */
    val renewalEnded: Boolean,

    /** The renewal history lines ("Renouvelé le 1 mai 2026 jusqu'au 1 novembre 2026"), oldest first; null when none. */
    val renewalHistory: String?,

    /** The contract's auto-renewal can still be stopped now: active and its end date is in the future (PRD-007). */
    val renewalStoppable: Boolean,

    /**
     * The contract's commission: on a CLOSED mandate, the recorded Earned commission's rate then its Commission,
     * "8,33 % — 245K FCFA" (a legacy close: the rate and what it applies to, no amount); otherwise the rate then its
     * rounded estimate on the mandate's base, "7 % — 17,5M FCFA", or the rate and what it applies to without a base.
     * Null without a contract or a preview, or without a rate.
     */
    val commission: String?,

    /** The commission's note: the recorded base on a CLOSED mandate, what the estimate is computed on otherwise; null without an amount. */
    val commissionHint: String? = null,

    /** The mandate's co-brokerage share and estimate; null when the read failed (no section then). */
    val coBrokerage: CoBrokerageView? = null,

    /** The mandate's main Offer (#924): its accepted Offer under offer, or the Offer a closed deal closed on. */
    val mainOffer: MainOfferView? = null,
)

/**
 * The mandate's main Offer (#924), shown above the contact card as the shared offer line: its number, the page that
 * follows it with this mandate as origin, its badge, compact price and date.
 */
data class MainOfferView(
    val number: String,
    val href: String,
    val tag: MandateRules.Tag,
    val price: String,
    val date: String,
)

/** The *Co-courtage* section: the row's parts, and whether the agent may still change it. */
data class CoBrokerageView(
    /** The share, the estimate and the base it was computed on, each emphasised as the prototype does. */
    val parts: CoBrokerageParts,
    /** The *Modifier* link shows while the mandate is ACTIVE. */
    val editable: Boolean,
)

/**
 * The mandate's nationality (#448): its French name, null when not given ("Non renseignée"), and ndopify-server's
 * [expat] flag (`Mandate.expat`), never recomputed here: the *Expat* badge beside the line.
 */
data class NationalityView(
    val name: String?,
    val expat: Boolean,
)

data class StepView(
    val status: String,
    val label: String,
    val date: String?,
    val done: Boolean,
    /** A step the mandate never went through (ex: a Chat-onboarded mandate's steps before Actif): *Sans objet*, no date. */
    val skipped: Boolean = false,
    /** The last step of a cancelled mandate ("Annulé"): its mark is red, not green. */
    val cancelled: Boolean = false,
)

data class ContactView(
    val name: String,
    val email: String,
    /** The stored number ("+237699123456"), for the `tel:` link. */
    val whatsapp: String?,
    /** "+237 6 99 12 34 56". */
    val whatsappDisplay: String?,
    /** "237699123456", for `https://wa.me/`. */
    val whatsappDigits: String?,
    /** "le matin": when the customer wants to be called. */
    val period: String?,
)
