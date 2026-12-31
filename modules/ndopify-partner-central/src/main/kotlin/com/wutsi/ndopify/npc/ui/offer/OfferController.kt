package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.agent.AgentCardViews
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.mandate.MandateController
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.time.Clock
import java.time.Duration
import java.util.Date

/**
 * The offer form (`offer/form.html`), the offer's page (`offer/show.html`), the draft's edit, deletion and send, the
 * withdrawal of a sent offer and the resending of the waiting customer's e-mail.
 *
 * An offer starts only from an accepted match of an approved search ([MatchRules.matched]): the match's card passes
 * `?match=`, the form shows that match's listing and derives every term from it. The property is fixed; changing it
 * means deleting the draft and offering on another accepted property. The four locked views say why nothing can be
 * created: the match isn't accepted, the mandate isn't an approved search, the listing left the market, or the
 * listing's mandate is under offer. The last one is checked on `GET`, on the `POST` pre-check and on the server's 409
 * (`LISTING_UNDER_OFFER`): a stale card never opens a doomed form.
 *
 * `GET /mandates/{id}/offers/new` renders the form pre-filled from the listing ([OfferRules.forListing]); `POST
 * /mandates/{id}/offers` validates it ([OfferRules.errors]), creates the draft through [NdOfferClient] and redirects to
 * `/offers/{offerId}?outcome=created`. A server 400 re-renders the form with the agent's answers and the field error
 * ([OfferRules.serverError]); a 409 `OFFER_ALREADY_EXISTS` opens the conflict view with the existing draft; the other
 * 409 codes and a 404 render their locked view.
 *
 * `GET /offers/{id}` is the Offer's page for the Buyer's Agent, the Listing's Agent, a same-Agent reader and an Admin
 * (#959): the reader's role comes from the search mandate's agent and the listing's agent, never the URL, and the
 * page's actions are that side's. The old received-Offer URL redirects here (`ReceivedOfferController`). With
 * `?delete=1` it opens the draft's deletion confirmation and `?withdraw=1` the withdrawal confirmation of an offer
 * awaiting the buyer, signed by him or forwarded; each is ignored when the offer can't take that action. `?send=1` is
 * ignored: #919 sends a sendable draft in one step from its yellow panel, a POST to `POST /offers/{id}/send` carrying
 * the version the page was read with. A 404 / 403 is the unknown / denied view. Only the mandate's agent gets an
 * action: an admin reads, never writes (AC-18).
 *
 * #516 / #552, as amended by #592: the buyer's signature transmits the offer to the owner; when a handoff check
 * failed the page names it and A hands the offer over (`GET /offers/{id}?forward=1` opens the confirmation, `POST
 * /offers/{id}/forward` comes back with `forwarded`). An own-inventory offer that is forwarded links the listing
 * mandate's received page, where A transmits it to the owner like any B. #629: the listing's agent no longer
 * relays the owner's refusal (`?relay=1` is ignored and the relay routes are gone) — the owner decides from his
 * e-mail; a refusal relayed before still reads as relayed. `OFFER_NOT_BUYER_SIGNED` maps to `already-sent`; the other 409s to `changed`; a 403 / 404
 * goes back to the page.
 *
 * `POST /offers/{id}/send` sends the draft at the version the page was read with and comes back with `sent`; its 409s
 * come back as `send-changed` (`OFFER_VERSION_CONFLICT`), `already-sent` (`OFFER_NOT_DRAFT`) or the draft's blocked
 * views `send-unpublished` / `send-match` / `send-mandate` (`LISTING_NOT_PUBLISHED`, `MATCH_NOT_ACCEPTED`,
 * `MANDATE_NOT_APPROVED`). `POST /offers/{id}/withdraw` comes back with `withdrawn`, or `changed` on a 409
 * (`OFFER_NOT_WITHDRAWABLE`). A 403 / 404 goes back to the page, which says it; anything else is `error`. `GET /mandates/{id}/offers/{offerId}/edit` pre-fills the form from the offer and keeps the
 * property read-only; `POST /mandates/{id}/offers/{offerId}` updates it, re-rendering the answers on a 409
 * `OFFER_VERSION_CONFLICT`, and going back to the mandate (`changed`) when the offer or its match moved on. `POST
 * /offers/{id}/delete` deletes it and returns to the mandate's *Suivi des correspondances* section with the `offerDeleted` flash.
 *
 * #520: an accepted offer whose search mandate is under offer offers the close (`GET /offers/{id}?close=1` opens the
 * server-rendered confirmation, never a JavaScript confirm()); `POST /offers/{id}/close` posts the version and comes
 * back with `closed`, or `close-changed` (`OFFER_VERSION_CONFLICT`, or any other 409), `close-not-accepted`
 * (`OFFER_NOT_OWNER_APPROVED`) or `close-not-under-offer` (`MANDATE_NOT_UNDER_OFFER`). A closed offer reads its
 * closed state with no action.
 *
 * #519: an accepted offer whose search mandate is under offer also offers the fall-through (`GET
 * /offers/{id}?fall-through=1` opens its server-rendered confirmation: four reasons, optional *Précisions*, the
 * version); `POST /offers/{id}/fall-through` comes back with `sans-suite`, or `changed` on any 409. The result reads
 * *Sans suite* with its declaration date, reason and précisions, both mandates active again.
 *
 * The page's top back link follows the validated `back` origin (the Espace agent home's Offres section or the offer's
 * mandate; anything else falls back to the mandate's match cards, `← Mandat`), and every action returning to the page
 * keeps that origin in its redirect. Unknown / denied views have no top back link, and deleting a draft returns to
 * the validated mandate origin (`/mandates/{mandateId}#matches-title` when the origin is absent, the home or foreign).
 *
 * #918: the offer form, its create, edit and update carry the same validated `back` origin, so the Listing Proposal
 * card that opened the flow gets the agent back (its `← Suivi des correspondances` label, the form's hidden `back`
 * field and every link); the edit form and the page's *Annuler* / *Modifier* / delete form / received-offer link keep
 * it too. The form's default origin stays the search mandate's match cards, `← Suivi des correspondances`.
 *
 * #920: `POST /offers/{id}/resend-email` sends the waiting buyer the offer's e-mail again: `resent` when it left,
 * `rate-limited` when an e-mail was just sent, `changed` when the offer moved on, and `error` on a failure; a 403 /
 * 404 goes back to the page.
 *
 * Every page works without JavaScript; the scripts only count the comment and prevent a double submit.
 */
@Controller
class OfferController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val matchClient: NdMatchClient,
    private val listingClient: NdListingClient,
    private val documentClient: NdMandateDocumentClient,
    private val customerClient: NdCustomerClient,
    private val agentClient: NdAgentClient,
    private val offerClient: NdOfferClient,
    locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
    private val clock: Clock,
    /** Mirrors ndopify-server's `ndopify.offer.buyer.ttl-days`, for the draft panel's signing deadline only. */
    @Value("\${ndopify.offer.buyer.ttl-days}") private val buyerTtlDays: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferController::class.java)

        const val VIEW_FORM = "offer/form"
        const val VIEW_SHOW = "offer/show"

        /** Where every way back lands: the mandate's accepted match cards. */
        const val BACK = "/mandates/%d#matches-title"

        const val BACK_LABEL = "← Suivi des correspondances"

        const val LOCKED_MATCH = "match"
        const val LOCKED_MANDATE = "mandate"
        const val LOCKED_LISTING = "listing"
        const val LOCKED_UNDER_OFFER = "under-offer"

        // The advance, deposit and lease-term options the approved form offers; a submitted value outside them is kept
        // so a refused save never loses the agent's answer.
        private val ADVANCE_MONTHS = listOf(0, 1, 2, 3, 4, 5, 6, 12, 24)
        private val DEPOSIT_MONTHS = listOf(0, 1, 2, 3, 6, 12)
        private val LEASE_MONTHS = listOf(1, 2, 3, 6, 9, 12)

        private val CHANGED_STATUSES = setOf(403, 404, 409)

        private val GENERIC_ERROR = OfferOutcomes.text(OfferOutcomes.ERROR).orEmpty()

        // A refused send's outcome, by ndopify-server's 409 code; any other refusal is the generic error.
        private val SEND_OUTCOMES = mapOf(
            ErrorCode.OFFER_VERSION_CONFLICT to OfferOutcomes.SEND_CHANGED,
            ErrorCode.OFFER_NOT_DRAFT to OfferOutcomes.ALREADY_SENT,
            ErrorCode.LISTING_NOT_PUBLISHED to OfferOutcomes.SEND_UNPUBLISHED,
            ErrorCode.MATCH_NOT_ACCEPTED to OfferOutcomes.SEND_MATCH,
            ErrorCode.MANDATE_NOT_APPROVED to OfferOutcomes.SEND_MANDATE,
        )

        // A refused handoff or transmission: the offer moved on, or no longer waits for this step.
        private val HANDOFF_OUTCOMES = mapOf(
            ErrorCode.OFFER_NOT_BUYER_SIGNED to OfferOutcomes.ALREADY_SENT,
            ErrorCode.OFFER_NOT_WITH_AGENT to OfferOutcomes.CHANGED,
            ErrorCode.OFFER_NOT_WITH_OWNER to OfferOutcomes.CHANGED,
            ErrorCode.OFFER_VERSION_CONFLICT to OfferOutcomes.CHANGED,
            ErrorCode.MANDATE_NOT_APPROVED to OfferOutcomes.CHANGED,
            ErrorCode.LISTING_NOT_PUBLISHED to OfferOutcomes.CHANGED,
        )

        // A refused close, by ndopify-server's 409 code; any other refusal is the offer moved on.
        private val CLOSE_OUTCOMES = mapOf(
            ErrorCode.OFFER_VERSION_CONFLICT to OfferOutcomes.CLOSE_CHANGED,
            ErrorCode.OFFER_NOT_OWNER_APPROVED to OfferOutcomes.CLOSE_NOT_ACCEPTED,
            ErrorCode.MANDATE_NOT_UNDER_OFFER to OfferOutcomes.CLOSE_NOT_UNDER_OFFER,
        )

        const val COMMENT_TOO_LONG = "Les précisions dépassent 1 000 caractères."
        const val FALL_THROUGH_REASON_REQUIRED = "Indiquez la raison de la fin de l'offre."

        private const val DENIED_OFFER = "Elle concerne le mandat d'un autre agent."
        private const val DENIED_RECEIVED =
            "Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise."
    }

    private val sector = SectorValidator(locationClient, tenantContext)

    @GetMapping("/mandates/{id}/offers/new")
    fun form(
        @PathVariable id: String,
        @RequestParam(name = "match", required = false) match: String?,
        @RequestParam(required = false) back: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val mandate = id.toLongOrNull()?.let { loadMandate(it) } ?: return "redirect:/"
        ProfileRules.header(agent, model)
        val origin = OriginRules.of(back)
        if (!MatchRules.matched(mandate)) {
            return renderLocked(mandate, null, LOCKED_MANDATE, null, model, origin)
        }
        val matchId = match?.trim()?.toLongOrNull() ?: return back(mandate.id)
        val accepted = loadMatch(matchId) ?: return back(mandate.id)
        if (accepted.mandateId != mandate.id) {
            return back(mandate.id)
        }
        if (accepted.status != MatchStatus.ACCEPTED) {
            return renderLocked(mandate, accepted, LOCKED_MATCH, null, model, origin)
        }
        val listing = loadListing(accepted.listingId)
        if (listing == null || listing.status != ListingStatus.PUBLISHED || listing.listingType != mandate.listingType) {
            return renderLocked(mandate, accepted, LOCKED_LISTING, accepted.listingId, model, origin)
        }
        if (listing.underOffer) {
            return renderLocked(mandate, accepted, LOCKED_UNDER_OFFER, accepted.listingId, model, origin)
        }
        return renderForm(
            agent,
            mandate,
            accepted,
            listing,
            form = OfferRules.forListing(listing),
            errors = emptyMap(),
            model = model,
            origin = origin,
        )
    }

    @PostMapping("/mandates/{id}/offers")
    fun create(
        @PathVariable id: String,
        @ModelAttribute form: OfferForm,
        @RequestParam(name = "match", required = false) match: String?,
        @RequestParam(required = false) back: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val mandate = id.toLongOrNull()?.let { loadMandate(it) } ?: return "redirect:/"
        ProfileRules.header(agent, model)
        val origin = OriginRules.of(back)
        if (!MatchRules.matched(mandate)) {
            return renderLocked(mandate, null, LOCKED_MANDATE, null, model, origin)
        }
        val accepted = match?.trim()?.toLongOrNull()?.let { loadMatch(it) }
            ?.takeIf { it.mandateId == mandate.id }
            ?: return back(mandate.id)
        if (accepted.status != MatchStatus.ACCEPTED) {
            return renderLocked(mandate, accepted, LOCKED_MATCH, null, model, origin)
        }
        val listing = loadListing(accepted.listingId)
        if (listing == null || listing.status != ListingStatus.PUBLISHED || listing.listingType != mandate.listingType) {
            return renderLocked(mandate, accepted, LOCKED_LISTING, accepted.listingId, model, origin)
        }
        if (listing.underOffer) {
            return renderLocked(mandate, accepted, LOCKED_UNDER_OFFER, accepted.listingId, model, origin)
        }

        val errors = OfferRules.errors(form, listing, eligibleIds(mandate))
        if (errors.isNotEmpty()) {
            return renderForm(agent, mandate, accepted, listing, form, errors, model, origin = origin)
        }

        return try {
            val offerId = offerClient.create(OfferRules.createRequest(mandate.id, accepted.id, form))
            offerUrl(offerId, OfferOutcomes.CREATED, origin?.url)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Draft of mandate ${mandate.id} for match ${accepted.id} not created: ${ex.statusCode}")
            createFailed(ex, agent, mandate, accepted, listing, form, model, origin)
        } catch (ex: RestClientException) {
            LOGGER.error("Draft of mandate ${mandate.id} for match ${accepted.id} not created", ex)
            renderForm(
                agent,
                mandate,
                accepted,
                listing,
                form,
                emptyMap(),
                model,
                origin = origin,
                error = OfferOutcomes.text(OfferOutcomes.ERROR),
            )
        }
    }

    @GetMapping("/offers/{id}")
    fun show(
        @PathVariable id: String,
        @RequestParam(required = false) delete: String?,
        @RequestParam(required = false) withdraw: String?,
        @RequestParam(required = false) forward: String?,
        @RequestParam(required = false) close: String?,
        @RequestParam(name = "fall-through", required = false) fallThrough: String?,
        @RequestParam(required = false) outcome: String?,
        @RequestParam(required = false) back: String?,
        model: Model,
    ): String = showPage(
        id, delete, withdraw, forward, outcome, model, close, fallThrough, back = back,
    )

    private fun showPage(
        id: String,
        delete: String?,
        withdraw: String?,
        forward: String?,
        outcome: String?,
        model: Model,
        close: String? = null,
        fallThrough: String? = null,
        fallThroughForm: FallThroughForm = FallThroughForm(),
        fallThroughErrors: Map<String, String> = emptyMap(),
        back: String? = null,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)

        val offer =
            try {
                offerClient.get(id.toLongOrNull() ?: -1)
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Offer $id not read: ${ex.statusCode}")
                return when (ex.statusCode.value()) {
                    403 -> denied(model)
                    404 -> unknown(model)
                    else -> unavailable(model)
                }
            } catch (ex: RestClientException) {
                LOGGER.warn("Offer $id not read: ${ex.message}")
                return unavailable(model)
            }

        val formatter = formatter()
        val mandate = loadMandate(offer.mandateId)
        val listing = loadListing(offer.listingId)
        // #959: the search mandate's agent acts as the Buyer's Agent, the listing's agent as the Listing's Agent;
        // an admin (or anyone else ndopify-server lets read) only reads. Both roles come from the server's data,
        // never from the URL.
        val buyerSide = mandate?.agentId != null && mandate.agentId == agent.id
        // When the listing cannot be read its agent is still on the Offer (the seller's agent, #629): the listing's
        // Agent keeps their read of the page, with L'annonce saying it is unavailable.
        val listingSide = if (listing != null) {
            listing.agentId == agent.id
        } else {
            offer.sellerAgentId > 0 && offer.sellerAgentId == agent.id
        }
        val listingMandate = listing?.mandateId?.takeIf { it > 0 }?.let { loadMandate(it) }
        if (listingSide && !buyerSide) {
            return showListingSide(agent, offer, listing, listingMandate, outcome, back, model)
        }

        val customerName = offer.customerName.trim().ifEmpty { null } ?: customerName(mandate)
        val now = Date.from(clock.instant())
        // The automatic hand-off to the owner failed: the page names the check the server refused, in the server's
        // order. Only the fallback's page reads the listing mandate.
        val forwardBlocked = if (offer.status == OfferStatus.BUYER_SIGNED && buyerSide) {
            OfferRules.forwardBlocked(mandate?.status, listingMandate?.status, listing?.status)
        } else {
            null
        }

        // #629: the parties' agents, read for the rows the signed-in agent doesn't take himself; a failed
        // secondary read leaves the row to read "un autre agent" and the page renders.
        fun agentView(id: Long) =
            if (id > 0 && id != agent.id) {
                lookup("agent $id") { agentClient.get(id) }?.let {
                    AgentCardViews.of(it, BACK.format(offer.mandateId))
                }
            } else {
                null
            }
        val listingSideActive = listingMandate != null &&
            MandateRules.receivedOffersShown(listingMandate) &&
            listingMandate.status !in MandateRules.ENDED
        val page = OfferViews.of(
            offer,
            listing,
            locations(listing),
            customerName,
            formatter,
            buyerSide,
            now,
            listingAgent = listingSide,
            searchActive = mandate?.status == MandateStatus.APPROVED,
            searchUnderOffer = mandate?.status == MandateStatus.UNDER_OFFER,
            forwardBlocked = forwardBlocked,
            sellerAgent = agentView(offer.sellerAgentId),
            buyerAgent = agentView(offer.buyerAgentId),
            agentId = agent.id,
            listingSideActive = listingSideActive,
        )
        val origin = OriginRules.of(back)
        val linked = page.copy(reofferUrl = page.reofferUrl?.let { OriginRules.withBack(it, origin?.url) })
        val closing = close == "1" && linked.closeable
        val declaring = (fallThrough == "1" || fallThroughErrors.isNotEmpty()) && linked.fallThroughable
        val view = when {
            closing -> linked.copy(closing = true)
            declaring -> linked.copy(declaring = true)
            else -> linked
        }
        val blocked = outcome?.let { OfferOutcomes.blocked(it) }?.takeIf { view.state == "draft" }
        val sendable = view.sendable && blocked == null
        val forwarding = forward == "1" && view.forwardable && blocked == null
        val backUrl = origin?.url ?: BACK.format(offer.mandateId)
        val backLabel = when {
            origin?.kind == OriginRules.Kind.HOME -> OriginRules.ACCUEIL
            origin == null && buyerSide && listingSide -> BACK_LABEL
            else -> OriginRules.MANDAT
        }
        model.addAttribute("pageTitle", "Offre n° ${offer.number} — Ndopify Partner Central")
        model.addAttribute("offer", view)
        model.addAttribute("origin", origin?.url)
        model.addAttribute("back", backUrl)
        model.addAttribute("backLabel", backLabel)
        model.addAttribute("pageQuery", OriginRules.suffix(origin?.url, '?'))
        model.addAttribute("backQuery", OriginRules.suffix(origin?.url, '&'))
        model.addAttribute("deleting", delete == "1" && view.deletable)
        model.addAttribute("withdrawing", withdraw == "1" && view.withdrawable)
        model.addAttribute("forwarding", forwarding)
        model.addAttribute("blocked", blocked)
        if (sendable || forwarding || closing || declaring || view.listingSide?.action == "transmit") {
            model.addAttribute("offerVersion", offer.version)
        }
        if (declaring) {
            model.addAttribute("fallThroughForm", fallThroughForm)
            model.addAttribute("fallThroughErrors", fallThroughErrors)
        }
        if (sendable) {
            model.addAttribute(
                "sendDeadline",
                formatter.date(Date.from(clock.instant().plus(Duration.ofDays(buyerTtlDays)))),
            )
        }
        outcome?.takeIf { blocked == null }?.let {
            model.addAttribute("outcome", it)
            model.addAttribute("outcomeTitle", OfferOutcomes.title(it))
            model.addAttribute(
                "outcomeText",
                OfferOutcomes.text(it, sale = offer.listingType == ListingType.SALE),
            )
            model.addAttribute("outcomeStyle", OfferOutcomes.style(it))
        }
        return VIEW_SHOW
    }

    /**
     * #959: the Listing's Agent's read of the Offer — the received-Offer page's wording and actions on
     * `/offers/{id}`, with the listing mandate's gates: an Offer whose listing mandate shows no received offers
     * ([MandateRules.receivedOffersShown]) is denied, an ended one (`CLOSED` or `CANCELLED`) is consult-only
     * (#779). When the listing cannot be read its mandate is unknown: the page renders as on an active mandate and
     * ndopify-server's own read gate still applies.
     */
    private fun showListingSide(
        agent: Agent,
        offer: Offer,
        listing: Listing?,
        listingMandate: Mandate?,
        outcome: String?,
        back: String?,
        model: Model,
    ): String {
        if (listingMandate != null && !MandateRules.receivedOffersShown(listingMandate)) {
            return denied(model, received = true)
        }
        val readOnly = listingMandate != null && listingMandate.status in MandateRules.ENDED
        val listingMandateId = listingMandate?.id
        val profileBack = listingMandateId?.let { OriginRules.mandate(it, "proposals-title") }
            ?: OriginRules.HOME_OFFERS

        // #629: the parties' agents, read for the rows the listing's agent doesn't take himself; a failed secondary
        // read leaves the row to read "un autre agent" and the page renders.
        fun agentView(id: Long) =
            if (id > 0 && id != agent.id) {
                lookup("agent $id") { agentClient.get(id) }?.let {
                    AgentCardViews.of(it, profileBack)
                }
            } else {
                null
            }
        val view = ReceivedOfferViews.of(
            offer,
            listing,
            locations(listing),
            formatter(),
            true,
            sellerAgent = agentView(offer.sellerAgentId),
            buyerAgent = agentView(offer.buyerAgentId),
            agentId = agent.id,
            readOnly = readOnly,
        )
        val origin = OriginRules.of(back)
        val backUrl = origin?.url
            ?: listingMandateId?.let { OriginRules.mandate(it, "proposals-title") }
            ?: OriginRules.HOME_OFFERS
        val backLabel = if (origin == null && listingMandateId == null || origin?.kind == OriginRules.Kind.HOME) {
            OriginRules.ACCUEIL
        } else {
            OriginRules.OFFRES_RECUES
        }
        model.addAttribute("pageTitle", "Offre n° ${offer.number} — Ndopify Partner Central")
        model.addAttribute("received", view)
        model.addAttribute("back", backUrl)
        model.addAttribute("backLabel", backLabel)
        model.addAttribute("pageQuery", OriginRules.suffix(origin?.url, '?'))
        model.addAttribute("backQuery", OriginRules.suffix(origin?.url, '&'))
        model.addAttribute("outcomeTitle", outcome?.let { OfferOutcomes.title(it) })
        model.addAttribute("outcomeText", outcome?.let { OfferOutcomes.text(it, sale = view.sale) })
        model.addAttribute("outcomeStyle", outcome?.let { OfferOutcomes.style(it) } ?: "success")
        model.addAttribute("offerVersion", offer.version)
        return VIEW_SHOW
    }

    /**
     * #959: the listing's Agent transmits the Offer to the Owner (moved from the received-Offer page): `transmitted`
     * on success, `transmit-changed` on a 409 (the Offer moved on or a mandate is not approved), `transmit-error` on
     * a failure; a 403 / 404 goes back to the page with no flash.
     */
    @PostMapping("/offers/{id}/transmit")
    fun transmit(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.transmit(offerId, version?.trim()?.toLongOrNull() ?: -1)
            offerUrl(offerId, OfferOutcomes.TRANSMITTED, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not transmitted: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> offerUrl(offerId, null, back)
                ex.statusCode.value() == 409 -> offerUrl(offerId, OfferOutcomes.TRANSMIT_CHANGED, back)
                else -> offerUrl(offerId, OfferOutcomes.TRANSMIT_ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not transmitted", ex)
            offerUrl(offerId, OfferOutcomes.TRANSMIT_ERROR, back)
        }
    }

    /** A hands the buyer-signed offer to the listing's agent, when the automatic hand-off to the owner failed. */
    @PostMapping("/offers/{id}/forward")
    fun forward(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return handoff(offerId, version, back, OfferOutcomes.FORWARDED) { offerClient.forward(offerId, it) }
    }

    private fun handoff(
        offerId: Long,
        version: String?,
        back: String?,
        success: String,
        call: (Long) -> Unit,
    ): String =
        try {
            call(version?.trim()?.toLongOrNull() ?: -1)
            offerUrl(offerId, success, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not handed off: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> offerUrl(offerId, null, back)
                ex.statusCode.value() == 409 ->
                    offerUrl(offerId, HANDOFF_OUTCOMES[errorCode(ex)] ?: OfferOutcomes.ERROR, back)
                else -> offerUrl(offerId, OfferOutcomes.ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not handed off", ex)
            offerUrl(offerId, OfferOutcomes.ERROR, back)
        }

    @PostMapping("/offers/{id}/send")
    fun send(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.send(offerId, version?.trim()?.toLongOrNull() ?: -1)
            offerUrl(offerId, OfferOutcomes.SENT, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not sent: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> offerUrl(offerId, null, back)
                else -> offerUrl(offerId, SEND_OUTCOMES[errorCode(ex)] ?: OfferOutcomes.ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not sent", ex)
            offerUrl(offerId, OfferOutcomes.ERROR, back)
        }
    }

    @PostMapping("/offers/{id}/withdraw")
    fun withdraw(
        @PathVariable id: String,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.withdraw(offerId)
            offerUrl(offerId, OfferOutcomes.WITHDRAWN, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not withdrawn: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                403, 404 -> offerUrl(offerId, null, back)
                409 -> offerUrl(offerId, OfferOutcomes.CHANGED, back)
                else -> offerUrl(offerId, OfferOutcomes.ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not withdrawn", ex)
            offerUrl(offerId, OfferOutcomes.ERROR, back)
        }
    }

    /**
     * Sends the buyer the offer's e-mail again while it awaits him (#920): the answer says it left (`resent`), or
     * that an e-mail was just sent (`rate-limited`); any other 409 is the offer moved on (`changed`). A 403 / 404
     * goes back to the page, anything else is `error`.
     */
    @PostMapping("/offers/{id}/resend-email")
    fun resendEmail(
        @PathVariable id: String,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.resendEmail(offerId)
            offerUrl(offerId, OfferOutcomes.RESENT, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId e-mail not resent: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> offerUrl(offerId, null, back)
                ex.statusCode.value() == 409 && errorCode(ex) == ErrorCode.OFFER_RATE_LIMITED ->
                    offerUrl(offerId, OfferOutcomes.RATE_LIMITED, back)
                ex.statusCode.value() == 409 -> offerUrl(offerId, OfferOutcomes.CHANGED, back)
                else -> offerUrl(offerId, OfferOutcomes.ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId e-mail not resent", ex)
            offerUrl(offerId, OfferOutcomes.ERROR, back)
        }
    }

    /**
     * #520: closes the accepted offer at its price, both mandates together. [version] is the one the confirmation was
     * rendered with; a 403 / 404 goes back to the page, a 409 names its reason, anything else is `error`.
     */
    @PostMapping("/offers/{id}/close")
    fun close(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.close(offerId, version?.trim()?.toLongOrNull() ?: -1)
            offerUrl(offerId, OfferOutcomes.CLOSED, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not closed: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                403, 404 -> offerUrl(offerId, null, back)
                409 -> offerUrl(offerId, CLOSE_OUTCOMES[errorCode(ex)] ?: OfferOutcomes.CLOSE_CHANGED, back)
                else -> offerUrl(offerId, OfferOutcomes.ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not closed", ex)
            offerUrl(offerId, OfferOutcomes.ERROR, back)
        }
    }

    /**
     * #519: declares the accepted deal *Sans suite*, both mandates returning to approved. [form]'s version is the one
     * the confirmation was rendered with. A missing reason or too long *Précisions* re-renders the confirmation with
     * the answers kept and the error next to its field; ndopify-server's own 400 is worded the same, any 409 is
     * `changed`, a 403 / 404 goes back to the page and anything else is `error`.
     */
    @PostMapping("/offers/{id}/fall-through")
    fun fallThrough(
        @PathVariable id: String,
        @ModelAttribute form: FallThroughForm,
        @RequestParam(required = false) back: String?,
        model: Model,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        val reason = OfferFallThroughReason.entries.firstOrNull {
            it != OfferFallThroughReason.UNKNOWN && it.name == form.reason.trim()
        }
        val errors = linkedMapOf<String, String>()
        if (reason == null) errors["reason"] = FALL_THROUGH_REASON_REQUIRED
        if (form.comment.length > OfferRules.MAX_COMMENT) errors["comment"] = COMMENT_TOO_LONG
        if (errors.isNotEmpty()) {
            return showPage(
                id, null, null, null, null, model,
                fallThrough = "1", fallThroughForm = form, fallThroughErrors = errors, back = back,
            )
        }
        return try {
            offerClient.fallThrough(offerId, form.version, reason!!, form.comment.trim().ifEmpty { null })
            offerUrl(offerId, OfferOutcomes.FALLEN_THROUGH, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not declared sans suite: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                400 -> {
                    val fieldErrors = when (errorParameter(ex)) {
                        "reason" -> mapOf("reason" to FALL_THROUGH_REASON_REQUIRED)
                        "comment" -> mapOf("comment" to COMMENT_TOO_LONG)
                        else -> emptyMap()
                    }
                    showPage(
                        id, null, null, null, null, model,
                        fallThrough = "1", fallThroughForm = form, fallThroughErrors = fieldErrors, back = back,
                    )
                }
                403, 404 -> offerUrl(offerId, null, back)
                409 -> offerUrl(offerId, OfferOutcomes.CHANGED, back)
                else -> offerUrl(offerId, OfferOutcomes.ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not declared sans suite", ex)
            offerUrl(offerId, OfferOutcomes.ERROR, back)
        }
    }

    @GetMapping("/mandates/{id}/offers/{offerId}/edit")
    fun edit(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) back: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val origin = OriginRules.of(back)
        val offer = offerId.toLongOrNull()?.let { loadOffer(it) }
            ?: return "redirect:" + OriginRules.withBack("/offers/$offerId", origin?.url)
        val mandate = id.toLongOrNull()?.let { loadMandate(it) }
            ?: return "redirect:" + OriginRules.withBack("/offers/${offer.id}", origin?.url)
        if (offer.mandateId != mandate.id || !MatchRules.matched(mandate)) {
            return "redirect:" + OriginRules.withBack("/offers/${offer.id}", origin?.url)
        }
        return renderForm(
            agent,
            mandate,
            match = null,
            listing = loadListing(offer.listingId),
            sale = offer.listingType == ListingType.SALE,
            form = OfferRules.forOffer(offer),
            errors = emptyMap(),
            model = model,
            offer = offer,
            origin = origin,
        )
    }

    @PostMapping("/mandates/{id}/offers/{offerId}")
    fun update(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @ModelAttribute form: OfferForm,
        @RequestParam(required = false) back: String?,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val origin = OriginRules.of(back)
        val offer = offerId.toLongOrNull()?.let { loadOffer(it) }
            ?: return changed(id.toLongOrNull() ?: -1, redirect, origin)
        val mandate = id.toLongOrNull()?.let { loadMandate(it) }
            ?: return changed(offer.mandateId, redirect, origin)
        if (offer.mandateId != mandate.id || !MatchRules.matched(mandate)) {
            return changed(mandate.id, redirect, origin)
        }

        val listing = loadListing(offer.listingId)
        val sale = offer.listingType == ListingType.SALE
        val errors = OfferRules.errors(form, listing ?: Listing(listingType = offer.listingType), eligibleIds(mandate))
        if (errors.isNotEmpty()) {
            return renderForm(
                agent,
                mandate,
                null,
                listing,
                form,
                errors,
                model,
                sale = sale,
                offer = offer,
                origin = origin,
            )
        }

        return try {
            offerClient.update(offer.id, OfferRules.updateRequest(form))
            offerUrl(offer.id, OfferOutcomes.UPDATED, origin?.url)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer ${offer.id} not updated: ${ex.statusCode}")
            updateFailed(ex, agent, mandate, listing, sale, form, model, redirect, offer, origin)
        } catch (ex: RestClientException) {
            LOGGER.error("Offer ${offer.id} not updated", ex)
            renderForm(
                agent,
                mandate,
                null,
                listing,
                form,
                emptyMap(),
                model,
                sale = sale,
                offer = offer,
                origin = origin,
                error = OfferOutcomes.text(OfferOutcomes.ERROR),
            )
        }
    }

    @PostMapping("/offers/{id}/delete")
    fun delete(
        @PathVariable id: String,
        @RequestParam(required = false) back: String?,
        redirect: RedirectAttributes,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offer = id.toLongOrNull()?.let { loadOffer(it) } ?: return "redirect:/"
        val origin = OriginRules.of(back)?.takeIf { it.kind == OriginRules.Kind.MANDATE }
        val destination = origin?.url ?: BACK.format(offer.mandateId)
        return try {
            offerClient.delete(offer.id)
            redirect.addFlashAttribute(MandateController.OFFER_DELETED, offer.id)
            "redirect:$destination"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer ${offer.id} not deleted: ${ex.statusCode}")
            if (ex.statusCode.value() in setOf(403, 404)) {
                "redirect:/"
            } else {
                redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.FAILED)
                "redirect:$destination"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer ${offer.id} not deleted", ex)
            redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.FAILED)
            "redirect:$destination"
        }
    }

    private fun createFailed(
        ex: HttpClientErrorException,
        agent: Agent,
        mandate: Mandate,
        match: Match,
        listing: Listing,
        form: OfferForm,
        model: Model,
        origin: OriginRules.Origin? = null,
    ): String {
        val sale = listing.listingType == ListingType.SALE
        val code = errorCode(ex)
        return when {
            ex.statusCode.value() == 400 -> {
                val errors = OfferRules.serverError(errorParameter(ex)).toMutableMap()
                // The server names the DTO's field, "price", for a rental's rent as for a sale's price.
                if (!sale && errors.remove("price") != null) {
                    errors["rent"] = OfferRules.RENT_REQUIRED
                }
                if (errors.isEmpty()) {
                    renderForm(agent, mandate, match, listing, form, emptyMap(), model, origin = origin, error = GENERIC_ERROR)
                } else {
                    renderForm(agent, mandate, match, listing, form, errors, model, origin = origin)
                }
            }
            code == ErrorCode.OFFER_ALREADY_EXISTS -> {
                val existingId = offerId(ex)
                val existing = existingId?.let { lookup("offer $it") { offerClient.get(it) } }
                renderForm(
                    agent,
                    mandate,
                    match,
                    listing,
                    form,
                    emptyMap(),
                    model,
                    origin = origin,
                    conflictOfferId = existingId,
                    conflictNumber = existing?.number,
                )
            }
            code == ErrorCode.MATCH_NOT_ACCEPTED -> renderLocked(mandate, match, LOCKED_MATCH, null, model, origin)
            code == ErrorCode.LISTING_NOT_PUBLISHED ->
                renderLocked(mandate, match, LOCKED_LISTING, match.listingId, model, origin)
            code == ErrorCode.MANDATE_NOT_APPROVED || code == ErrorCode.MANDATE_NOT_SEARCH ->
                renderLocked(mandate, match, LOCKED_MANDATE, null, model, origin)
            code == ErrorCode.LISTING_UNDER_OFFER ->
                renderLocked(mandate, match, LOCKED_UNDER_OFFER, match.listingId, model, origin)
            ex.statusCode.value() == 403 || ex.statusCode.value() == 404 ->
                renderLocked(mandate, match, LOCKED_MANDATE, null, model, origin)
            else -> renderForm(agent, mandate, match, listing, form, emptyMap(), model, origin = origin, error = GENERIC_ERROR)
        }
    }

    private fun updateFailed(
        ex: HttpClientErrorException,
        agent: Agent,
        mandate: Mandate,
        listing: Listing?,
        sale: Boolean,
        form: OfferForm,
        model: Model,
        redirect: RedirectAttributes,
        offer: Offer,
        origin: OriginRules.Origin? = null,
    ): String {
        val code = errorCode(ex)
        return when {
            code == ErrorCode.OFFER_VERSION_CONFLICT -> {
                val fresh = lookup("offer ${offer.id}") { offerClient.get(offer.id) }
                if (fresh == null) {
                    changed(mandate.id, redirect, origin)
                } else {
                    renderForm(
                        agent,
                        mandate,
                        null,
                        listing,
                        form.copy(version = fresh.version),
                        emptyMap(),
                        model,
                        sale = sale,
                        offer = fresh,
                        changed = true,
                        origin = origin,
                    )
                }
            }
            code == ErrorCode.MANDATE_NOT_APPROVED ||
                code == ErrorCode.MATCH_NOT_ACCEPTED ||
                ex.statusCode.value() in CHANGED_STATUSES -> changed(mandate.id, redirect, origin)
            else -> renderForm(
                agent,
                mandate,
                null,
                listing,
                form,
                emptyMap(),
                model,
                sale = sale,
                offer = offer,
                origin = origin,
                error = GENERIC_ERROR,
            )
        }
    }

    private fun renderForm(
        agent: Agent,
        mandate: Mandate,
        match: Match?,
        listing: Listing?,
        form: OfferForm,
        errors: Map<String, String>,
        model: Model,
        sale: Boolean = listing?.listingType == ListingType.SALE,
        offer: Offer? = null,
        changed: Boolean = false,
        error: String? = null,
        conflictOfferId: Long? = null,
        conflictNumber: String? = null,
        origin: OriginRules.Origin? = null,
    ): String {
        ProfileRules.header(agent, model)
        val formatter = formatter()
        // #591: the static signed delta and the tenant's decimal separator (the script restates the delta with it).
        model.addAttribute("priceDelta", OfferViews.priceDelta(form, listing, formatter))
        model.addAttribute("decimalSeparator", formatter.decimalSeparator())
        val locations = locations(listing)
        model.addAttribute("mandate", mandate)
        model.addAttribute("match", match)
        model.addAttribute("listing", listing)
        model.addAttribute(
            "property",
            OfferViews.property(listing, listing?.id ?: offer?.listingId ?: -1, locations, formatter),
        )
        model.addAttribute("pageTitle", offer?.let { "Modifier l'offre n° ${it.number} — Ndopify Partner Central" }
            ?: "Faire une offre — Ndopify Partner Central")
        model.addAttribute("sale", sale)
        model.addAttribute("currency", formatter.currency())
        model.addAttribute("documents", eligibleDocuments(mandate, formatter))
        model.addAttribute("selectedIds", form.documentIds)
        model.addAttribute("form", form)
        model.addAttribute("errors", errors)
        model.addAttribute("error", error)
        model.addAttribute("back", origin?.url ?: BACK.format(mandate.id))
        model.addAttribute("backLabel", if (origin?.kind == OriginRules.Kind.HOME) OriginRules.ACCUEIL else BACK_LABEL)
        model.addAttribute("backOrigin", origin?.url)
        model.addAttribute("backQuery", OriginRules.suffix(origin?.url, '?'))
        model.addAttribute("editing", offer != null)
        model.addAttribute("offerId", offer?.id)
        model.addAttribute("offerNumber", offer?.number)
        model.addAttribute("changed", changed)
        model.addAttribute("conflictOfferId", conflictOfferId)
        model.addAttribute("conflictNumber", conflictNumber)
        model.addAttribute("advanceOptions", options(ADVANCE_MONTHS, form.advanceRent))
        model.addAttribute("depositOptions", options(DEPOSIT_MONTHS, form.securityDeposit))
        model.addAttribute("leaseTerms", options(LEASE_MONTHS, form.leaseTerm))
        return VIEW_FORM
    }

    private fun renderLocked(
        mandate: Mandate,
        match: Match?,
        locked: String,
        listingId: Long?,
        model: Model,
        origin: OriginRules.Origin? = null,
    ): String {
        model.addAttribute("mandate", mandate)
        model.addAttribute("match", match)
        model.addAttribute("locked", locked)
        model.addAttribute("listingId", listingId ?: match?.listingId)
        model.addAttribute("back", origin?.url ?: BACK.format(mandate.id))
        model.addAttribute("backLabel", if (origin?.kind == OriginRules.Kind.HOME) OriginRules.ACCUEIL else BACK_LABEL)
        model.addAttribute("pageTitle", "Faire une offre — Ndopify Partner Central")
        return VIEW_FORM
    }

    private fun unknown(model: Model): String {
        model.addAttribute("pageTitle", "Offre inconnue — Ndopify Partner Central")
        model.addAttribute("unknown", true)
        return VIEW_SHOW
    }

    private fun denied(model: Model, received: Boolean = false): String {
        model.addAttribute("pageTitle", "Offre non disponible — Ndopify Partner Central")
        model.addAttribute("denied", true)
        model.addAttribute("deniedText", if (received) DENIED_RECEIVED else DENIED_OFFER)
        return VIEW_SHOW
    }

    private fun unavailable(model: Model): String {
        model.addAttribute("pageTitle", "Offre indisponible — Ndopify Partner Central")
        model.addAttribute("unavailable", true)
        return VIEW_SHOW
    }

    private fun changed(id: Long, redirect: RedirectAttributes, origin: OriginRules.Origin? = null): String {
        if (origin != null) {
            redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.CHANGED)
            return "redirect:" + origin.url
        }
        if (id > 0) {
            redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.CHANGED)
            return "redirect:/mandates/$id"
        }
        return "redirect:/"
    }

    private fun eligibleIds(mandate: Mandate): List<Long> =
        (lookup("documents of mandate ${mandate.id}") { documentClient.search(mandate.id) } ?: emptyList())
            .let { OfferRules.eligible(it) }
            .map { it.id }

    private fun eligibleDocuments(mandate: Mandate, formatter: TenantFormatter): List<OfferDocumentChoiceView> =
        (lookup("documents of mandate ${mandate.id}") { documentClient.search(mandate.id) } ?: emptyList())
            .let { OfferRules.eligible(it) }
            .map { OfferDocumentViews.choice(it, formatter) }

    private fun locations(listing: Listing?): Map<Long, Location> {
        if (listing == null) {
            return emptyMap()
        }
        return lookup("location names of listing ${listing.id}") {
            sector.locations(listOf(listing.cityId) + listOfNotNull(listing.neighborhoodId))
        } ?: emptyMap()
    }

    /** The customer's full name for the draft's sheet; null when it can't be read. */
    private fun customerName(mandate: Mandate?): String? {
        val party = mandate?.let { lookup("customer ${it.customerId} of mandate ${it.id}") { customerClient.get(it.customerId) } }?.party
            ?: return null
        return listOf(party.firstName, party.lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
    }

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())

    private fun loadMandate(id: Long): Mandate? = lookup("mandate $id") { mandateClient.get(id) }

    private fun loadMatch(id: Long): Match? = lookup("match $id") { matchClient.get(id) }

    private fun loadListing(id: Long): Listing? = lookup("listing $id") { listingClient.get(id) }

    private fun loadOffer(id: Long): Offer? = lookup("offer $id") { offerClient.get(id) }

    private fun back(id: Long): String = "redirect:" + BACK.format(id)

    /** The offer page after an action, keeping the validated [back] origin in its query string. */
    private fun offerUrl(offerId: Long, outcome: String?, back: String?): String {
        val url = if (outcome == null) "/offers/$offerId" else "/offers/$offerId?outcome=$outcome"
        return "redirect:" + OriginRules.withBack(url, OriginRules.of(back)?.url)
    }

    private fun options(base: List<Int>, value: String): List<Int> {
        val typed = value.trim().toIntOrNull() ?: return base
        return if (typed >= 0 && typed !in base) base + typed else base
    }

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }

    private fun errorParameter(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.parameter?.name
        } catch (ignored: Exception) {
            null
        }

    private fun offerId(ex: HttpClientErrorException): Long? =
        try {
            when (val value = ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.data?.get("offerId")) {
                is Number -> value.toLong()
                is String -> value.toLongOrNull()
                else -> null
            }
        } catch (ignored: Exception) {
            null
        }

    private fun <T> lookup(what: String, call: () -> T?): T? =
        try {
            call()
        } catch (ex: RestClientException) {
            LOGGER.warn("No $what: ${ex.message}")
            null
        }
}
