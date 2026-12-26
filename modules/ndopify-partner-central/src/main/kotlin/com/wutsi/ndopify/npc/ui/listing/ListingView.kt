package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageCallout
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.visit.VisitCardView
import com.wutsi.ndopify.npc.ui.visit.VisitStats
import com.wutsi.ndopify.offer.dto.OfferStatus

/**
 * A listing as its checklist page shows it (`templates/listing.html`): dates already worded in the tenant's time
 * zone, null when the status has none.
 */
data class ListingView(
    val id: Long,
    val mandateId: Long,
    /** "Annonce · Appartement, Bonapriso". */
    val title: String,
    /** A SALE listing: its checklist's terms are *Prix et conditions*, and its published sheet too. */
    val sale: Boolean,
    val tag: ListingRules.Tag,
    val status: ListingStatus,
    /**
     * A PUBLISHED listing whose mandate is under offer: the tag reads Sous offre, and the read-only lens adds one
     * sentence; the owner's does not.
     */
    val underOffer: Boolean = false,
    val createdAt: String,
    /** The panel above the checklist: [PANEL_DRAFT], [PANEL_TO_FIX], [PANEL_SENT], or none (PUBLISHED: its date is in the tag). */
    val panel: String?,
    val sentAt: String?,
    /** Why the verification sent the DRAFT back (ListingRules.rejections), empty otherwise. */
    val rejections: List<String>,
    val publishedAt: String?,
    /** The published or closed listing's page on the public portal; null without its `url` or the tenant's portal. */
    val publicUrl: String?,
    /** Published only: "2 intéressés · 3 visites"; null else, or when its stats can't be had. */
    val stats: String? = null,
    val rows: List<ChecklistRow>,
    /** "4 sections sur 6 vérifiées". */
    val progress: String,
    /** "Encore à faire : Position GPS, 2 photos.", or that everything is checked. */
    val missing: String,
    val editable: Boolean,
    /** Every required section done: "Envoyer pour vérification" is active. */
    val sendable: Boolean,
    /**
     * A VERIFIED listing of its own agent, read before ndopify-server publishes it: the page reads the hold tag and
     * the one neutral *Publication en cours* block instead of the *En vérification* panel. No ownership is read.
     */
    val publicationHold: Boolean = false,
    /** Another agent's read-only lens: the published sheet without the owner's blocks nor the checklist. */
    val readOnly: Boolean = false,
    /** The published sheet; null until PUBLISHED, RENTED or SOLD. */
    val published: PublishedListingView? = null,
    /** The listing agent's standard card, read-only lens only; null when it can't be read. */
    val agent: AgentCardView? = null,
    /** Another agent's read-only sheet: that agent's co-brokerage share and estimate, a quiet note; null otherwise. */
    val coBrokerage: CoBrokerageCallout? = null,
    /**
     * The return link: the mandate for its agent; for another agent, the search's *Suivi des correspondances* when a visible
     * match was given, else a same-origin `?back=`, else `/` (the Espace agent).
     */
    val backUrl: String = "/mandates/$mandateId",
    val backLabel: String = "← Mandat",
) {
    companion object {
        const val PANEL_DRAFT = "DRAFT"
        const val PANEL_SENT = "SENT"
        const val PANEL_TO_FIX = "TO_FIX"
    }
}

/**
 * A listing's clients (`ListingViews.clients`), on its mandate's page: its *Suivi des correspondances*.
 */
data class ListingClientsView(
    /** The listing's clients, the visits to confirm first; [ProposalsView.visitsUnavailable] when they can't be read. */
    val proposals: ProposalsView,
    /** The listing's total visits (open and completed), null when they can't be read. */
    val stats: VisitStats?,
    /** The clients who accepted it (its ACCEPTED matches), including another agent's. */
    val interested: Int,
)

/** A listing's *Suivi des correspondances* (`ListingViews.clients`), on its mandate's page. */
data class ProposalsView(
    /** One card per sent proposal given, grouped by what the agent does next (refused and expired in *Terminés*). */
    val rows: List<ProposalRow>,
    /**
     * The mandate ended (`CLOSED` / `CANCELLED`): read-only history — no confirm-visit, transmit-offer or scheduling
     * CTA is rendered, while the visit, offer and search-mandate links remain (#738).
     */
    val readOnly: Boolean = false,
    /** The visits couldn't be read: every card stays, without its visit block. */
    val visitsUnavailable: Boolean = false,
    /** The received offers couldn't be read: every card stays, without its offer line. */
    val offersUnavailable: Boolean = false,
) {
    val groups: List<ProposalGroupView>
        get() = rows.groupBy { it.group }.map { ProposalGroupView(it.key.label, it.value) }
}

/**
 * A client the listing was sent to. Another agent's client is named only by the buyer of the received offer the
 * listing carries, "Client d'un autre agent" without one, with no [url]: that agent's mandate is protected, neither
 * its customer nor its mandate is on the page; only that agent is, in the standard card at the bottom of the row
 * ([agent]). A visit the client asked for sits in the card as [visit]; the visit another agent organizes for its own
 * client sits there as [hostedVisit]. The Offer line sits there as [offer]: an own Buyer's newest Offer from their
 * Search mandate thread, whose state decides [group] even when ended, or another agent's client's received offer on
 * the listing.
 */
data class ProposalRow(
    val matchId: Long,
    val client: String,
    /** The search's *Suivi des correspondances*, where the match is handled; null for another agent's. */
    val url: String?,
    /** Another agent's client only: true even when the agent can't be read (the footer says "un autre agent"). */
    val otherAgent: Boolean = false,
    /** That agent's standard card; null when it can't be read. */
    val agent: AgentCardView? = null,
    /** Another agent's client only: the listing agent's own share and what it would pay. */
    val coBrokerage: CoBrokerageCallout? = null,
    /** "Intéressé", "En attente". */
    val tag: MandateRules.Tag,
    /** The other party accepted the listing; only then do the visit and offer fragments render. */
    val interested: Boolean = false,
    /** "Envoyé le 28 oct. 2026" / "Intéressé le 29 oct. 2026"; for a visit card, the sent date only. */
    val sent: String,
    /** The visit the client asked for, inside the card that led to it; null without one. */
    val visit: VisitCardView? = null,
    /**
     * The schedule page of the Buyer's Search mandate, with the Property preselected and this Proposal card as the
     * origin; null when the card offers no scheduling state (#862).
     */
    val scheduleUrl: String? = null,
    /** The visit another agent hosts on this listing for that client; null without one. Read-only: no action, no link. */
    val hostedVisit: ListingVisitView? = null,
    /**
     * The offer line in the card: an own Buyer's newest Offer from their Search mandate thread, or another agent's
     * client's received offer; null without one, or when the offers couldn't be read. Its status is the group's input;
     * an ended one keeps its badge and no action.
     */
    val offer: ProposalOfferLineView? = null,
    /** The Offer box's one action (#918): *Faire une offre* or *Ouvrir et transmettre*; null when none can be taken. */
    val offerAction: ProposalOfferActionView? = null,
    val group: ProposalGroup = ProposalGroup.WAITING,
)

/**
 * One Offer line of a listing's Proposal card, as the shared `fragments/match-offer-line` renders it: an own Buyer's
 * newest Offer ([ListingViews.clients]) or another agent's client's received offer.
 */
data class ProposalOfferLineView(
    val offerId: Long,
    val number: String,
    val href: String,
    val tag: MandateRules.Tag,
    val price: String,
    val date: String,
    val status: OfferStatus,
    val ended: Boolean = false,
    val reofferable: Boolean = false,
)

/** The Offer box's one action on a listing Proposal card (#918): its URL, its label and its `data-*` hook. */
data class ProposalOfferActionView(
    val url: String,
    val label: String,
    val hook: String,
)

/** A row of the checklist: it opens its section, to edit it while a draft, to view it once sent. */
data class ChecklistRow(
    val section: ListingSection,
    val label: String,
    /** The section page. */
    val url: String,
    /** The section's main values, on one line. */
    val summary: String,
    val state: ListingRules.Tag,
)

/**
 * A signed LISTING mandate's *L'annonce* section (#632, #721): the creation control ([createUrl], a form posting to
 * it) and one empty sentence until a listing exists ([card] null), then its shared Listing card ([card], or
 * [ListingCards.unavailable] when it couldn't be read). [editUrl] is the *Modifier l'annonce* action in the section
 * head, only on a draft ([ListingRules.editable]); null on any other status.
 */
data class MandateListingView(
    val createUrl: String,
    val card: ListingCardView? = null,
    val editUrl: String? = null,
)

/**
 * The listing of a landlord's signed mandate, as one line on the Espace agent's card: "Annonce" (without its number,
 * to fit one line on a phone) and its status, "Annonce" "À créer" before it's created.
 */
data class ListingLineView(
    val label: String,
    /** The listing, or the mandate (where it's created) before it exists: the card's link. */
    val url: String,
    /** Null when the listing couldn't be loaded: only its number is shown. */
    val tag: ListingRules.Tag?,
)

/** A section's page (`templates/listing/section.html`, `listing/photos.html`): what's around its form. */
data class SectionView(
    val listingId: Long,
    val mandateId: Long,
    val slug: String,
    /** "Le bien": the page's h1. */
    val heading: String,
    /** "Annonce · Appartement, Bonapriso · mandat n° 203". */
    val meta: String,
    val pageTitle: String,
    /** A DRAFT: the form saves. Otherwise the answers are only shown, with [readonlyText]. */
    val editable: Boolean,
    val readonlyText: String?,
)

/** A property type of *Le bien*'s choices: its categories (`data-categories`, space-separated, for listing.js) and label. */
data class TypeChoice(
    val value: String,
    val categories: String,
    val label: String,
)

/** The photos page's list (`listing/photos.html`): the photos, oldest first, and where they stand. */
data class PhotosView(
    val photos: List<PhotoView>,
    /** "3 photos · encore 2 au moins". */
    val count: String,
    /** [ListingRules.MAX_PHOTOS] photos: nothing more can be added. */
    val full: Boolean,
)

data class PhotoView(
    val id: Long,
    val url: String,
    /** "Photo 2". */
    val alt: String,
    /** "Envoyée", "Vérifiée", or why it was refused. */
    val note: String,
    val rejected: Boolean,
    val deleteLabel: String,
    /** The 2048 rendition the link opens; [url] otherwise. */
    val fullUrl: String = "",
)

/**
 * A visit another agent organizes on the owner's listing. Never the customer, the note, the code or the report.
 * It is the home block's card and, agent- and listing-less, the block inside a proposal card.
 */
data class ListingVisitView(
    /**
     * The visit's id: the card's `co-visit-{id}` anchor, which the co-brokerage Telegram message and e-mail open.
     */
    val id: Long = -1,
    /** "dimanche 22 novembre 2026 à 10:30", in the tenant's time zone. */
    val at: String,
    /** "Sur place" / "Visite vidéo". */
    val typeLabel: String,
    /** CHECKED_IN: the "En cours" tag. */
    val inProgress: Boolean,
    /** The organizer's standard card; null when the agent can't be read ("un autre agent"). */
    val agent: AgentCardView? = null,
    /** The listing's "type rooms · place", on the home and mandate blocks. */
    val listingTitle: String? = null,
    /** The listing's page, when [listingTitle] is shown. */
    val listingUrl: String? = null,
    /** A video visit: the card shows the video icon instead of the house. */
    val video: Boolean = false,
)
