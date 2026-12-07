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
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.mandate.MandateController
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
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
 * The offer form (`offer/form.html`), the offer's page (`offer/show.html`), the draft's edit, deletion and send, and the
 * withdrawal of a sent offer.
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
 * `GET /offers/{id}` is the offer's page, with `?delete=1` opening the draft's deletion confirmation, `?send=1` its send
 * confirmation (in the panel, naming the buyer and the deadline) and `?withdraw=1` the withdrawal confirmation of an
 * offer awaiting the buyer or signed by him; each is ignored when the offer can't take that action. A 404 / 403 is the
 * unknown / denied view. Only the mandate's agent gets an action: an admin reads, never writes (AC-18).
 *
 * #516: a buyer-signed offer goes to the listing's agent (`GET /offers/{id}?forward=1` opens the confirmation,
 * `POST /offers/{id}/forward` comes back with `forwarded`), or straight to the owner when the search's agent is the
 * listing's agent too (`?transmit=1` / `POST /offers/{id}/transmit`, `transmitted`: ndopify-server collapses that
 * forward, so the controller forwards a buyer-signed own-inventory offer and transmits any other). The listing's agent
 * relays the owner's refusal (`?relay=1` / `POST /offers/{id}/relay-refusal`, `relayed`): a missing reason or over
 * 1 000 characters re-renders the form with its field error. `OFFER_NOT_BUYER_SIGNED` maps to `already-sent`; the
 * other 409s to `changed`; a 403 / 404 goes back to the page.
 *
 * `POST /offers/{id}/send` sends the draft at the version the page was read with and comes back with `sent`; its 409s
 * come back as `send-changed` (`OFFER_VERSION_CONFLICT`), `already-sent` (`OFFER_NOT_DRAFT`) or the draft's blocked
 * views `send-unpublished` / `send-match` / `send-mandate` (`LISTING_NOT_PUBLISHED`, `MATCH_NOT_ACCEPTED`,
 * `MANDATE_NOT_APPROVED`). `POST /offers/{id}/withdraw` comes back with `withdrawn`, or `changed` on a 409
 * (`OFFER_NOT_WITHDRAWABLE`). A 403 / 404 goes back to the page, which says it; anything else is `error`. `GET /mandates/{id}/offers/{offerId}/edit` pre-fills the form from the offer and keeps the
 * property read-only; `POST /mandates/{id}/offers/{offerId}` updates it, re-rendering the answers on a 409
 * `OFFER_VERSION_CONFLICT`, and going back to the mandate (`changed`) when the offer or its match moved on. `POST
 * /offers/{id}/delete` deletes it and returns to the mandate's *Suivi des biens* section with the `offerDeleted` flash.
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
    private val offerClient: NdOfferClient,
    locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
    private val clock: Clock,
    /** Mirrors ndopify-server's `ndopify.offer.buyer.ttl-days`, for the send confirmation's deadline only. */
    @Value("\${ndopify.offer.buyer.ttl-days}") private val buyerTtlDays: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferController::class.java)

        const val VIEW_FORM = "offer/form"
        const val VIEW_SHOW = "offer/show"

        /** Where every way back lands: the mandate's accepted match cards. */
        const val BACK = "/mandates/%d#matches-title"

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

        // A refused handoff, transmission or relayed refusal: the offer moved on, or no longer waits for this step.
        private val HANDOFF_OUTCOMES = mapOf(
            ErrorCode.OFFER_NOT_BUYER_SIGNED to OfferOutcomes.ALREADY_SENT,
            ErrorCode.OFFER_NOT_WITH_AGENT to OfferOutcomes.CHANGED,
            ErrorCode.OFFER_NOT_WITH_OWNER to OfferOutcomes.CHANGED,
            ErrorCode.OFFER_NOT_RELAYABLE to OfferOutcomes.CHANGED,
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

        const val REASON_REQUIRED = "Choisissez la raison du refus."
        const val COMMENT_TOO_LONG = "Les précisions dépassent 1 000 caractères."
        const val FALL_THROUGH_REASON_REQUIRED = "Indiquez la raison de la fin de l'offre."
    }

    private val sector = SectorValidator(locationClient, tenantContext)

    @GetMapping("/mandates/{id}/offers/new")
    fun form(
        @PathVariable id: String,
        @RequestParam(name = "match", required = false) match: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val mandate = id.toLongOrNull()?.let { loadMandate(it) } ?: return "redirect:/"
        ProfileRules.header(agent, model)
        if (!MatchRules.matched(mandate)) {
            return renderLocked(mandate, null, LOCKED_MANDATE, null, model)
        }
        val matchId = match?.trim()?.toLongOrNull() ?: return back(mandate.id)
        val accepted = loadMatch(matchId) ?: return back(mandate.id)
        if (accepted.mandateId != mandate.id) {
            return back(mandate.id)
        }
        if (accepted.status != MatchStatus.ACCEPTED) {
            return renderLocked(mandate, accepted, LOCKED_MATCH, null, model)
        }
        val listing = loadListing(accepted.listingId)
        if (listing == null || listing.status != ListingStatus.PUBLISHED || listing.listingType != mandate.listingType) {
            return renderLocked(mandate, accepted, LOCKED_LISTING, accepted.listingId, model)
        }
        if (listing.underOffer) return renderLocked(mandate, accepted, LOCKED_UNDER_OFFER, accepted.listingId, model)
        return renderForm(
            agent,
            mandate,
            accepted,
            listing,
            form = OfferRules.forListing(listing),
            errors = emptyMap(),
            model = model,
        )
    }

    @PostMapping("/mandates/{id}/offers")
    fun create(
        @PathVariable id: String,
        @ModelAttribute form: OfferForm,
        @RequestParam(name = "match", required = false) match: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val mandate = id.toLongOrNull()?.let { loadMandate(it) } ?: return "redirect:/"
        ProfileRules.header(agent, model)
        if (!MatchRules.matched(mandate)) {
            return renderLocked(mandate, null, LOCKED_MANDATE, null, model)
        }
        val accepted = match?.trim()?.toLongOrNull()?.let { loadMatch(it) }
            ?.takeIf { it.mandateId == mandate.id }
            ?: return back(mandate.id)
        if (accepted.status != MatchStatus.ACCEPTED) {
            return renderLocked(mandate, accepted, LOCKED_MATCH, null, model)
        }
        val listing = loadListing(accepted.listingId)
        if (listing == null || listing.status != ListingStatus.PUBLISHED || listing.listingType != mandate.listingType) {
            return renderLocked(mandate, accepted, LOCKED_LISTING, accepted.listingId, model)
        }
        if (listing.underOffer) return renderLocked(mandate, accepted, LOCKED_UNDER_OFFER, accepted.listingId, model)

        val errors = OfferRules.errors(form, listing, eligibleIds(mandate))
        if (errors.isNotEmpty()) {
            return renderForm(agent, mandate, accepted, listing, form, errors, model)
        }

        return try {
            val offerId = offerClient.create(OfferRules.createRequest(mandate.id, accepted.id, form))
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.CREATED}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Draft of mandate ${mandate.id} for match ${accepted.id} not created: ${ex.statusCode}")
            createFailed(ex, agent, mandate, accepted, listing, form, model)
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
                error = OfferOutcomes.text(OfferOutcomes.ERROR),
            )
        }
    }

    @GetMapping("/offers/{id}")
    fun show(
        @PathVariable id: String,
        @RequestParam(required = false) delete: String?,
        @RequestParam(required = false) send: String?,
        @RequestParam(required = false) withdraw: String?,
        @RequestParam(required = false) forward: String?,
        @RequestParam(required = false) transmit: String?,
        @RequestParam(required = false) relay: String?,
        @RequestParam(required = false) close: String?,
        @RequestParam(name = "fall-through", required = false) fallThrough: String?,
        @RequestParam(required = false) outcome: String?,
        model: Model,
    ): String = showPage(
        id, delete, send, withdraw, forward, transmit, relay, outcome, model,
        OfferRelayForm(), emptyMap(), null, close, fallThrough,
    )

    private fun showPage(
        id: String,
        delete: String?,
        send: String?,
        withdraw: String?,
        forward: String?,
        transmit: String?,
        relay: String?,
        outcome: String?,
        model: Model,
        relayForm: OfferRelayForm,
        relayErrors: Map<String, String>,
        relayError: String?,
        close: String? = null,
        fallThrough: String? = null,
        fallThroughForm: FallThroughForm = FallThroughForm(),
        fallThroughErrors: Map<String, String> = emptyMap(),
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)

        val offer =
            try {
                offerClient.get(id.toLongOrNull() ?: -1)
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Offer $id not read: ${ex.statusCode}")
                return if (ex.statusCode.value() == 403) denied(model) else unknown(model)
            } catch (ex: RestClientException) {
                LOGGER.warn("Offer $id not read: ${ex.message}")
                return unknown(model)
            }

        val formatter = formatter()
        val mandate = loadMandate(offer.mandateId)
        val listing = loadListing(offer.listingId)
        // The search mandate's agent acts as A; the listing's agent as B. Anyone else ndopify-server lets read the
        // offer (an admin) only reads. Both roles come from the server's data, never from the URL.
        val actor = mandate?.agentId != null && mandate.agentId == agent.id
        val listingAgent = listing != null && listing.agentId == agent.id
        val customerName = offer.customerName.trim().ifEmpty { null } ?: customerName(mandate)
        val now = Date.from(clock.instant())
        val page = OfferViews.of(
            offer,
            listing,
            locations(listing),
            customerName,
            formatter,
            actor,
            now,
            listingAgent = listingAgent,
            searchActive = mandate?.status == MandateStatus.APPROVED,
            searchUnderOffer = mandate?.status == MandateStatus.UNDER_OFFER,
        )
        val closing = close == "1" && page.closeable
        val declaring = (fallThrough == "1" || fallThroughErrors.isNotEmpty()) && page.fallThroughable
        val view = when {
            closing -> page.copy(closing = true)
            declaring -> page.copy(declaring = true)
            else -> page
        }
        val blocked = outcome?.let { OfferOutcomes.blocked(it) }?.takeIf { view.state == "draft" }
        val sending = send == "1" && view.sendable && blocked == null
        val forwarding = forward == "1" && view.forwardable && blocked == null
        val transmitting = transmit == "1" && view.transmittable && blocked == null
        val relaying = (relay == "1" || relayErrors.isNotEmpty() || relayError != null) && view.relayable
        model.addAttribute("pageTitle", "Offre n° ${offer.number} — Ndopify Partner Central")
        model.addAttribute("offer", view)
        model.addAttribute("back", BACK.format(offer.mandateId))
        model.addAttribute("deleting", delete == "1" && view.deletable)
        model.addAttribute("sending", sending)
        model.addAttribute("withdrawing", withdraw == "1" && view.withdrawable)
        model.addAttribute("forwarding", forwarding)
        model.addAttribute("transmitting", transmitting)
        model.addAttribute("relaying", relaying)
        model.addAttribute("blocked", blocked)
        if (sending || forwarding || transmitting || relaying || closing || declaring) {
            model.addAttribute("offerVersion", offer.version)
        }
        if (declaring) {
            model.addAttribute("fallThroughForm", fallThroughForm)
            model.addAttribute("fallThroughErrors", fallThroughErrors)
        }
        if (sending) {
            model.addAttribute(
                "sendDeadline",
                formatter.date(Date.from(clock.instant().plus(Duration.ofDays(buyerTtlDays)))),
            )
        }
        if (relaying) {
            model.addAttribute("relayForm", relayForm)
            model.addAttribute("relayErrors", relayErrors)
            model.addAttribute("relayError", relayError)
        }
        outcome?.takeIf { blocked == null }?.let {
            model.addAttribute("outcome", it)
            model.addAttribute("outcomeTitle", OfferOutcomes.title(it))
            model.addAttribute(
                "outcomeText",
                OfferOutcomes.text(it, view.selfListing, sale = offer.listingType == ListingType.SALE),
            )
            model.addAttribute("outcomeStyle", OfferOutcomes.style(it))
        }
        return VIEW_SHOW
    }

    /** A hands the buyer-signed offer to the listing's agent, or to the owner when A is also the listing's agent. */
    @PostMapping("/offers/{id}/forward")
    fun forward(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return handoff(offerId, version, { offerClient.forward(offerId, it) }, OfferOutcomes.FORWARDED)
    }

    /**
     * The own-inventory *Transmettre au propriétaire*: ndopify-server collapses A's forward straight to the owner when
     * A is the listing's agent, so a buyer-signed own-inventory offer is forwarded; any other read is transmitted.
     */
    @PostMapping("/offers/{id}/transmit")
    fun transmit(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        val offer = lookup("offer $offerId") { offerClient.get(offerId) }
        val forward = offer != null &&
            offer.status == OfferStatus.BUYER_SIGNED &&
            loadListing(offer.listingId)?.agentId == agent.id
        return handoff(
            offerId,
            version,
            { if (forward) offerClient.forward(offerId, it) else offerClient.transmit(offerId, it) },
            OfferOutcomes.TRANSMITTED,
        )
    }

    private fun handoff(offerId: Long, version: String?, call: (Long) -> Unit, success: String): String =
        try {
            call(version?.trim()?.toLongOrNull() ?: -1)
            "redirect:/offers/$offerId?outcome=$success"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not handed off: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> "redirect:/offers/$offerId"
                ex.statusCode.value() == 409 ->
                    "redirect:/offers/$offerId?outcome=" + (HANDOFF_OUTCOMES[errorCode(ex)] ?: OfferOutcomes.ERROR)
                else -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not handed off", ex)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
        }

    /**
     * The listing's agent relays the owner's refusal heard on the phone. A missing reason or too long *Précisions*
     * re-renders the form with its field error; ndopify-server's own 400 is worded the same, its 409 as `changed`.
     */
    @PostMapping("/offers/{id}/relay-refusal")
    fun relayRefusal(
        @PathVariable id: String,
        @ModelAttribute form: OfferRelayForm,
        model: Model,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        val reason = OfferRefusalReason.entries.firstOrNull {
            it != OfferRefusalReason.UNKNOWN && it.name == form.reason.trim()
        }
        val errors = linkedMapOf<String, String>()
        if (reason == null) errors["reason"] = REASON_REQUIRED
        if (form.comment.length > OfferRules.MAX_COMMENT) errors["comment"] = COMMENT_TOO_LONG
        if (errors.isNotEmpty()) {
            return showPage(
                id, null, null, null, null, null, "1", null, model,
                form, errors, null,
            )
        }
        return try {
            offerClient.relayRefusal(
                offerId,
                form.version,
                reason!!,
                form.comment.trim().ifEmpty { null },
            )
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.RELAYED}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not relayed: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                400 -> {
                    val field = errorParameter(ex)
                    val fieldErrors = when (field) {
                        "reason" -> mapOf("reason" to REASON_REQUIRED)
                        "comment" -> mapOf("comment" to COMMENT_TOO_LONG)
                        else -> emptyMap()
                    }
                    showPage(
                        id, null, null, null, null, null, "1", null, model,
                        form, fieldErrors, if (fieldErrors.isEmpty()) GENERIC_ERROR else null,
                    )
                }
                403, 404 -> "redirect:/offers/$offerId"
                409 -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.CHANGED}"
                else -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not relayed", ex)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
        }
    }

    @PostMapping("/offers/{id}/send")
    fun send(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.send(offerId, version?.trim()?.toLongOrNull() ?: -1)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.SENT}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not sent: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> "redirect:/offers/$offerId"
                else -> "redirect:/offers/$offerId?outcome=" + (SEND_OUTCOMES[errorCode(ex)] ?: OfferOutcomes.ERROR)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not sent", ex)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
        }
    }

    @PostMapping("/offers/{id}/withdraw")
    fun withdraw(@PathVariable id: String): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.withdraw(offerId)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.WITHDRAWN}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not withdrawn: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                403, 404 -> "redirect:/offers/$offerId"
                409 -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.CHANGED}"
                else -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not withdrawn", ex)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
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
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.close(offerId, version?.trim()?.toLongOrNull() ?: -1)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.CLOSED}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not closed: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                403, 404 -> "redirect:/offers/$offerId"
                409 -> "redirect:/offers/$offerId?outcome=" +
                    (CLOSE_OUTCOMES[errorCode(ex)] ?: OfferOutcomes.CLOSE_CHANGED)
                else -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not closed", ex)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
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
                id, null, null, null, null, null, null, null, model,
                OfferRelayForm(), emptyMap(), null, fallThrough = "1", fallThroughForm = form,
                fallThroughErrors = errors,
            )
        }
        return try {
            offerClient.fallThrough(offerId, form.version, reason!!, form.comment.trim().ifEmpty { null })
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.FALLEN_THROUGH}"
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
                        id, null, null, null, null, null, null, null, model,
                        OfferRelayForm(), emptyMap(), null, fallThrough = "1", fallThroughForm = form,
                        fallThroughErrors = fieldErrors,
                    )
                }
                403, 404 -> "redirect:/offers/$offerId"
                409 -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.CHANGED}"
                else -> "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not declared sans suite", ex)
            "redirect:/offers/$offerId?outcome=${OfferOutcomes.ERROR}"
        }
    }

    @GetMapping("/mandates/{id}/offers/{offerId}/edit")
    fun edit(
        @PathVariable id: String,
        @PathVariable offerId: String,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val offer = offerId.toLongOrNull()?.let { loadOffer(it) } ?: return "redirect:/offers/$offerId"
        val mandate = id.toLongOrNull()?.let { loadMandate(it) } ?: return "redirect:/offers/${offer.id}"
        if (offer.mandateId != mandate.id || !MatchRules.matched(mandate)) {
            return "redirect:/offers/${offer.id}"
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
        )
    }

    @PostMapping("/mandates/{id}/offers/{offerId}")
    fun update(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @ModelAttribute form: OfferForm,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val offer = offerId.toLongOrNull()?.let { loadOffer(it) } ?: return changed(id.toLongOrNull() ?: -1, redirect)
        val mandate = id.toLongOrNull()?.let { loadMandate(it) } ?: return changed(offer.mandateId, redirect)
        if (offer.mandateId != mandate.id || !MatchRules.matched(mandate)) {
            return changed(mandate.id, redirect)
        }

        val listing = loadListing(offer.listingId)
        val sale = offer.listingType == ListingType.SALE
        val errors = OfferRules.errors(form, listing ?: Listing(listingType = offer.listingType), eligibleIds(mandate))
        if (errors.isNotEmpty()) {
            return renderForm(agent, mandate, null, listing, form, errors, model, sale = sale, offer = offer)
        }

        return try {
            offerClient.update(offer.id, OfferRules.updateRequest(form))
            "redirect:/offers/${offer.id}?outcome=${OfferOutcomes.UPDATED}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer ${offer.id} not updated: ${ex.statusCode}")
            updateFailed(ex, agent, mandate, listing, sale, form, model, redirect, offer)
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
                error = OfferOutcomes.text(OfferOutcomes.ERROR),
            )
        }
    }

    @PostMapping("/offers/{id}/delete")
    fun delete(@PathVariable id: String, redirect: RedirectAttributes): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offer = id.toLongOrNull()?.let { loadOffer(it) } ?: return "redirect:/"
        return try {
            offerClient.delete(offer.id)
            redirect.addFlashAttribute(MandateController.OFFER_DELETED, offer.id)
            "redirect:/mandates/${offer.mandateId}#offers-title"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer ${offer.id} not deleted: ${ex.statusCode}")
            if (ex.statusCode.value() in setOf(403, 404)) {
                "redirect:/"
            } else {
                redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.FAILED)
                "redirect:/mandates/${offer.mandateId}#offers-title"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer ${offer.id} not deleted", ex)
            redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.FAILED)
            "redirect:/mandates/${offer.mandateId}#offers-title"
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
                    renderForm(agent, mandate, match, listing, form, emptyMap(), model, error = GENERIC_ERROR)
                } else {
                    renderForm(agent, mandate, match, listing, form, errors, model)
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
                    conflictOfferId = existingId,
                    conflictNumber = existing?.number,
                )
            }
            code == ErrorCode.MATCH_NOT_ACCEPTED -> renderLocked(mandate, match, LOCKED_MATCH, null, model)
            code == ErrorCode.LISTING_NOT_PUBLISHED ->
                renderLocked(mandate, match, LOCKED_LISTING, match.listingId, model)
            code == ErrorCode.MANDATE_NOT_APPROVED || code == ErrorCode.MANDATE_NOT_SEARCH ->
                renderLocked(mandate, match, LOCKED_MANDATE, null, model)
            code == ErrorCode.LISTING_UNDER_OFFER ->
                renderLocked(mandate, match, LOCKED_UNDER_OFFER, match.listingId, model)
            ex.statusCode.value() == 403 || ex.statusCode.value() == 404 ->
                renderLocked(mandate, match, LOCKED_MANDATE, null, model)
            else -> renderForm(agent, mandate, match, listing, form, emptyMap(), model, error = GENERIC_ERROR)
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
    ): String {
        val code = errorCode(ex)
        return when {
            code == ErrorCode.OFFER_VERSION_CONFLICT -> {
                val fresh = lookup("offer ${offer.id}") { offerClient.get(offer.id) }
                if (fresh == null) {
                    changed(mandate.id, redirect)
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
                    )
                }
            }
            code == ErrorCode.MANDATE_NOT_APPROVED ||
                code == ErrorCode.MATCH_NOT_ACCEPTED ||
                ex.statusCode.value() in CHANGED_STATUSES -> changed(mandate.id, redirect)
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
    ): String {
        ProfileRules.header(agent, model)
        val formatter = formatter()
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
        model.addAttribute("back", BACK.format(mandate.id))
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
    ): String {
        model.addAttribute("mandate", mandate)
        model.addAttribute("match", match)
        model.addAttribute("locked", locked)
        model.addAttribute("listingId", listingId ?: match?.listingId)
        model.addAttribute("back", BACK.format(mandate.id))
        model.addAttribute("pageTitle", "Faire une offre — Ndopify Partner Central")
        return VIEW_FORM
    }

    private fun unknown(model: Model): String {
        model.addAttribute("pageTitle", "Offre inconnue — Ndopify Partner Central")
        model.addAttribute("unknown", true)
        return VIEW_SHOW
    }

    private fun denied(model: Model): String {
        model.addAttribute("pageTitle", "Offre non disponible — Ndopify Partner Central")
        model.addAttribute("denied", true)
        return VIEW_SHOW
    }

    private fun changed(id: Long, redirect: RedirectAttributes): String {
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
