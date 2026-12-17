package com.wutsi.ndopify.npc.ui.match

import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageCallout
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.visit.VisitCardView
import com.wutsi.ndopify.visit.dto.VisitStatus

/** One line of "Pourquoi ce bien ?": a partial score in words, [full] when the listing fully meets that criterion. */
data class FitLine(val full: Boolean, val text: String)

/** A listing matched to the mandate, as a card of *Suivi des correspondances*. */
data class MatchView(
    val id: Long,
    val listingId: Long,
    /** Another agent's listing: its card footer names that agent, "un autre agent" when it can't be read. */
    val coBrokerageMatch: Boolean = false,
    /** A co-brokerage match's figures, in the card's own highlighted block; null on an own-inventory match. */
    val coBrokerage: CoBrokerageCallout? = null,
    /** The listing agent's standard card at the bottom of a co-brokerage card; null when it can't be read. */
    val agent: AgentCardView? = null,
    val title: String,
    val tag: MandateRules.Tag,
    /** The listing page; null when the listing can't be read (another agent's cancelled listing, #731). */
    val listingUrl: String?,
    /**
     * The card's facts, label to value: score, neighbourhood, rent ("245K FCFA / mois") and availability; the terms
     * are for screen readers. A stayed card (#731) omits availability, and an unreadable listing has none at all.
     */
    val facts: List<Pair<String, String>>,
    val answer: String?,
    val fit: List<FitLine>,
    val actionable: Boolean, // ACTIVE or EXPIRED: can be sent to the client or set aside

    /** PROPOSED or ACCEPTED without an open visit: the client's link can be e-mailed again. */
    val resendable: Boolean = false,

    /**
     * ACCEPTED with no asked visit on an APPROVED mandate (never under offer): the match card books it
     * (*Planifier une visite*, with the property preselected).
     */
    val schedulable: Boolean = false,

    /** ACCEPTED: the client accepted the property, so it is the only entry point of an offer. */
    val accepted: Boolean = false,

    /** The visit the client asked for, inside the card that led to it; null without one. */
    val visit: VisitCardView? = null,
    /** "Envoyé le 28 oct. 2026"; the only meta line a visit card shows. */
    val sent: String? = null,
    val group: MatchGroup,

    /** A read-only stayed card: an ACCEPTED match whose listing left the market, within the grace window (#731). */
    val stayed: Boolean = false,

    /** The stayed card's listing couldn't be read: the plain *Annonce n° &lt;id&gt;* fallback, no facts nor fit. */
    val listingUnreadable: Boolean = false,
)

/**
 * The *Suivi des correspondances* section: the cards grouped by whose turn it is ([groups]), the refused and unanswered ones
 * only counted ([outcomes]), how many were set aside, and [unavailable] when the matches or their listings couldn't
 * be read. [visitsUnavailable] leaves every card without its visit block; [offersUnavailable] leaves them without
 * their offer lines.
 */
data class MatchSectionView(
    val matches: List<MatchView> = emptyList(),
    val dismissed: Int = 0,
    val unavailable: Boolean = false,
    val visitsUnavailable: Boolean = false,
    val offersUnavailable: Boolean = false,
    val outcomes: String? = null,
) {
    val groups: List<MatchGroupView>
        get() = matches.groupBy { it.group }.map { MatchGroupView(it.key.label, it.value) }

    /** Envoyer is primary only while no visit waits for an answer. */
    val hasPendingVisit: Boolean
        get() = matches.any { it.visit?.status == VisitStatus.REQUESTED }
}
