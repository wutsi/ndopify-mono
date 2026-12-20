package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import java.time.Duration
import java.util.Date

/**
 * The life of a mandate as the agent sees it, worded as the prototype's `partner-central.js` (`STATUS_TAGS`,
 * `partyWords`, `CANCELLATION_LABELS`): shared by the Espace agent's *Mes mandats* and the mandate pages.
 */
object MandateRules {
    /** Listed in *Mes mandats*. A mandate parked under offer stays there until the deal closes. */
    val ACTIVE: Set<MandateStatus> = setOf(
        MandateStatus.ASSIGNED,
        MandateStatus.PENDING_APPROVAL,
        MandateStatus.APPROVED,
        MandateStatus.UNDER_OFFER,
    )

    /** The criteria can still change: the customer hasn't signed. */
    val EDITABLE: Set<MandateStatus> = setOf(MandateStatus.ASSIGNED, MandateStatus.PENDING_APPROVAL)

    /** Ended, shown read-only in *Terminés* while in the home's grace window. */
    val ENDED: Set<MandateStatus> = setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)

    /** The statuses of a listing mandate whose listing may show received offers (#516, #738). */
    val RECEIVED_SHOWN: Set<MandateStatus> = setOf(
        MandateStatus.APPROVED,
        MandateStatus.UNDER_OFFER,
        MandateStatus.CLOSED,
    )

    /**
     * A listing mandate's received offers are shown — the mandate page's proposal-history offer boxes and the
     * received-offer page (#516): an APPROVED, UNDER_OFFER or CLOSED one, or a CANCELLED one whose customer signed
     * before cancellation (#738, #779). A mandate cancelled before approval, or a search mandate, reads none.
     */
    fun receivedOffersShown(mandate: Mandate): Boolean =
        mandate.mandateType == MandateType.LISTING &&
            (mandate.status in RECEIVED_SHOWN ||
                (mandate.status == MandateStatus.CANCELLED && mandate.approvedAt != null))

    /**
     * A landlord's signed mandate: the only one with a listing. It keeps it under offer: the listing stays published
     * and visitable, without accepting other offers.
     */
    fun listed(mandate: Mandate): Boolean =
        mandate.mandateType == MandateType.LISTING && mandate.status in setOf(
            MandateStatus.APPROVED,
            MandateStatus.UNDER_OFFER,
        )

    /** The mandate page shows these; any other status is the locked view. */
    val SHOWN: Set<MandateStatus> = ACTIVE + MandateStatus.CLOSED + MandateStatus.CANCELLED

    data class Tag(val label: String, val style: String)

    private val TAGS = mapOf(
        MandateStatus.ASSIGNED to Tag("Assigné", "info"),
        MandateStatus.PENDING_APPROVAL to Tag("En approbation", "warning"),
        MandateStatus.APPROVED to Tag("Actif", "success"),
        MandateStatus.UNDER_OFFER to Tag("Sous offre", "success"),
        MandateStatus.CLOSED to Tag("Clôturé", "neutral"),
        MandateStatus.CANCELLED to Tag("Annulé", "neutral"),
    )

    // MandateCancellationCode, as the cancel form words them.
    val CANCELLATION_LABELS: Map<MandateCancellationCode, String> = linkedMapOf(
        MandateCancellationCode.FOUND_INDEPENDENTLY to "trouvé sans votre aide",
        MandateCancellationCode.FOUND_VIA_OTHER_AGENT to "trouvé par un autre agent",
        MandateCancellationCode.CHANGE_OF_PLANS to "changement de projet",
        MandateCancellationCode.UNREALISTIC_CRITERIA to "critères irréalistes",
        MandateCancellationCode.UNSATISFACTORY_SERVICE to "insatisfait du service",
        MandateCancellationCode.OTHER to "autre raison",
    )

    /** How the pages name the agent's customer: the owner for a listing, the renter or buyer for a search. */
    data class PartyWords(
        val the: String,
        val theUpper: String,
        val of: String,
        val search: String,
        val searchUpper: String,
        /** "envoyé au propriétaire". */
        val to: String,
        /** "Propriétaire": the label before the customer's name on the contact card. */
        val role: String,
    )

    // The owner's words, for a rental listing and a sale alike: GLOSSARY.md's *Propriétaire*.
    private val OWNER =
        PartyWords("le propriétaire", "Le propriétaire", "du propriétaire", "son bien", "Son bien", "au propriétaire", "Propriétaire")

    // The renter's words for a rental search: GLOSSARY.md's *Locataire*.
    private val CLIENT =
        PartyWords("le locataire", "Le locataire", "du locataire", "sa recherche", "Sa recherche", "au locataire", "Locataire")

    // A sale's listing mandate names the owner too; its buyer elides "l'acheteur". The search words stay neutral:
    // the owner has a bien, the buyer a recherche.
    private val SELLER = OWNER
    private val BUYER = PartyWords("l'acheteur", "L'acheteur", "de l'acheteur", "sa recherche", "Sa recherche", "à l'acheteur", "Acheteur")

    /** An unknown status reads as the neutral "Fermé" tag: the page never shows one anyway (see [SHOWN]). */
    fun tag(status: MandateStatus): Tag = TAGS[status] ?: TAGS.getValue(MandateStatus.CLOSED)

    private val CLOSED_WORDS = mapOf(
        MandateStatus.CLOSED to "Clôturé le",
        MandateStatus.CANCELLED to "Annulé le",
    )

    /** The ended card's date words: "Clôturé le" for a closed mandate, "Annulé le" for a cancelled one. */
    fun closedWord(status: MandateStatus): String = CLOSED_WORDS[status] ?: CLOSED_WORDS.getValue(MandateStatus.CLOSED)

    /** Who the customer is in words: the owner for a listing (rental or sale), the renter or buyer for a search. */
    fun words(type: MandateType, listingType: ListingType? = null): PartyWords = when {
        type == MandateType.LISTING -> if (FindPropertyRules.isSale(listingType)) SELLER else OWNER
        FindPropertyRules.isSale(listingType) -> BUYER
        else -> CLIENT
    }

    fun cancellation(code: MandateCancellationCode?): String =
        CANCELLATION_LABELS[code] ?: CANCELLATION_LABELS.getValue(MandateCancellationCode.OTHER)

    /** When the mandate was last sent to the customer: the contract's last request for signature. */
    fun requestedAt(contract: Contract?): Date? = contract?.signatureRequestedAt

    /** How many days the customer was given to sign: from the contract's last request to its deadline. */
    fun signatureTtlDays(contract: Contract?): Int? {
        val requestedAt = contract?.signatureRequestedAt ?: return null
        val deadline = contract.signatureDeadline ?: return null
        return Duration.ofMillis(deadline.time - requestedAt.time).plusHours(12).toDays().toInt() // Rounded
    }
}
