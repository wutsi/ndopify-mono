package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.agent.AgentCardViews
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException

/**
 * Agent B's page of an offer received on a listing's mandate (`offer/received.html`), reached from the listing
 * mandate's *Suivi des correspondances* cards and from the handoff notification.
 *
 * `GET /mandates/{id}/offers-received/{offerId}` reads the LISTING mandate and the offer: another mandate's offer
 * is the denied view, an unknown one its own, an unreadable one *unavailable*. A listing mandate's received offers
 * are read under [MandateRules.receivedOffersShown] — the same rule as the mandate page's proposal history (#779):
 * an APPROVED, UNDER_OFFER or CLOSED one, or a CANCELLED one approved before cancellation; a mandate cancelled
 * before approval or a search mandate stays denied before the offer read. The offer read is the only received gate —
 * ndopify-server answers 403 until the signature transmitted it to the owner, or until A forwarded it after a failed
 * automatic hand-off. The listing is a secondary read (#629): when it can't be read the page
 * still renders, its *L'annonce* section saying it is unavailable, while a listing of another mandate is denied.
 * B follows the owner's answer and transmits a fallback offer to the owner (`POST .../transmit`, the version it was
 * read at; a 409 is `changed`, a 403 / 404 goes back to the page). #629: B no longer relays the owner's refusal
 * (`?relay=1` is ignored, the relay route is gone) — the owner decides from his e-mail; a refusal relayed before
 * still reads as relayed. B never accepts for the owner and never edits the terms; an admin reads, and the page
 * offers him no action. An ended listing mandate (`CLOSED` or `CANCELLED`) reads the page consult-only (#779): no
 * *Transmettre au propriétaire*, the past/neutral ended wording; a hand-crafted `POST .../transmit` still lets
 * ndopify-server refuse an ended mandate (`MANDATE_NOT_APPROVED` → `changed`).
 *
 * #920: `POST .../resend-email` sends the owner the awaiting offer's e-mail again: `resent` when it left,
 * `rate-limited` when an e-mail was just sent, `resend-changed` when the offer moved on and `resend-error` on a
 * failure — none with a flash title; a 403 / 404 goes back to the page.
 *
 * The page's top back link follows the validated `back` origin (the Espace agent home's Offres section or the listing
 * mandate's *Suivi des correspondances*; anything else falls back to `/mandates/{id}#proposals-title`,
 * `← Offres reçues`), and the transmit and resend actions keep that origin in their redirect. Unknown / denied /
 * unavailable views have no top back link.
 */
@Controller
class ReceivedOfferController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val listingClient: NdListingClient,
    private val agentClient: NdAgentClient,
    private val offerClient: NdOfferClient,
    locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(ReceivedOfferController::class.java)

        const val VIEW = "offer/received"
        const val BACK = "/mandates/%d#proposals-title"

        private const val TRANSMITTED = "transmitted"
        private const val CHANGED = "changed"
        private const val ERROR = "error"
        private const val RESENT = "resent"
        private const val RATE_LIMITED = "rate-limited"
        private const val RESEND_CHANGED = "resend-changed"
        private const val RESEND_ERROR = "resend-error"

        private const val TRANSMITTED_TEXT = "Offre transmise à votre propriétaire."
        private const val CHANGED_TEXT = "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."
        private const val ERROR_TEXT = "Action impossible pour le moment. Réessayez dans quelques instants."
        private const val RESENT_TEXT = "Un e-mail a été renvoyé au client."
        private const val RATE_LIMITED_TEXT = "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."
    }

    private val sector = SectorValidator(locationClient, tenantContext)

    @GetMapping("/mandates/{id}/offers-received/{offerId}")
    fun show(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) outcome: String?,
        @RequestParam(required = false) back: String?,
        model: Model,
    ): String = showPage(id, offerId, outcome, model, back)

    private fun showPage(
        id: String,
        offerId: String,
        outcome: String?,
        model: Model,
        back: String? = null,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        val mandate = loadMandate(mandateId) ?: return denied(model)
        if (!MandateRules.receivedOffersShown(mandate)) return denied(model)
        val offer = when (val read = readOffer(offerId.toLongOrNull() ?: -1)) {
            is OfferRead.Found -> read.offer
            OfferRead.Denied -> return denied(model)
            OfferRead.Unknown -> return unknown(model)
            OfferRead.Unavailable -> return unavailable(model)
        }
        // #629: the listing is secondary — a failed read renders the page with *L'annonce* unavailable; a read
        // listing of another mandate is denied. ndopify-server's 403 stays the only received gate.
        val listing = loadListing(offer.listingId)
        if (listing != null && listing.mandateId != mandate.id) {
            return denied(model)
        }

        val formatter = formatter()
        val actor = mandate.agentId != null && mandate.agentId == agent.id && listing?.agentId == agent.id
        val readOnly = mandate.status in MandateRules.ENDED

        // #629: the parties' agents, read for the rows B doesn't take himself; a failed secondary read leaves
        // the row to read "un autre agent" and the page renders.
        fun agentView(id: Long) =
            if (id > 0 && id != agent.id) {
                lookup("agent $id") { agentClient.get(id) }?.let {
                    AgentCardViews.of(it, BACK.format(mandate.id))
                }
            } else {
                null
            }
        val view = ReceivedOfferViews.of(
            offer,
            listing,
            locations(listing),
            formatter,
            actor,
            sellerAgent = agentView(offer.sellerAgentId),
            buyerAgent = agentView(offer.buyerAgentId),
            agentId = agent.id,
            readOnly = readOnly,
        )
        val origin = OriginRules.of(back)
        val backUrl = origin?.url ?: BACK.format(mandate.id)
        val backLabel = if (origin?.kind == OriginRules.Kind.HOME) OriginRules.ACCUEIL else OriginRules.OFFRES_RECUES
        model.addAttribute("listingMandateId", mandate.id)
        model.addAttribute("pageTitle", "Offre n° ${offer.number} — Ndopify Partner Central")
        model.addAttribute("received", view)
        model.addAttribute("back", backUrl)
        model.addAttribute("backLabel", backLabel)
        model.addAttribute("pageQuery", OriginRules.suffix(origin?.url, '?'))
        model.addAttribute("backQuery", OriginRules.suffix(origin?.url, '&'))
        model.addAttribute("outcomeTitle", outcomeTitle(outcome))
        model.addAttribute("outcomeText", outcomeText(outcome))
        model.addAttribute("outcomeStyle", outcomeStyle(outcome))
        model.addAttribute("offerVersion", offer.version)
        return VIEW
    }

    @PostMapping("/mandates/{id}/offers-received/{offerId}/transmit")
    fun transmit(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) version: String?,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        val offer = offerId.toLongOrNull() ?: return "redirect:/mandates/$mandateId"
        val origin = OriginRules.of(back)?.url
        return try {
            offerClient.transmit(offer, version?.trim()?.toLongOrNull() ?: -1)
            back(mandateId, offer, TRANSMITTED, origin)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offer not transmitted: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                403, 404 -> back(mandateId, offer, originUrl = origin)
                409 -> back(mandateId, offer, CHANGED, origin)
                else -> back(mandateId, offer, ERROR, origin)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offer not transmitted", ex)
            back(mandateId, offer, ERROR, origin)
        }
    }

    /**
     * Sends the owner the offer's e-mail again while it awaits him (#920): `resent` when it left, `rate-limited`
     * when a send was just made (`OFFER_RATE_LIMITED`), `resend-changed` when the offer moved on, `resend-error` on
     * a failure — none with a flash title, as the approved prototype words them. A 403 / 404 goes back to the page.
     */
    @PostMapping("/mandates/{id}/offers-received/{offerId}/resend-email")
    fun resendEmail(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        val offer = offerId.toLongOrNull() ?: return "redirect:/mandates/$mandateId"
        val origin = OriginRules.of(back)?.url
        return try {
            offerClient.resendEmail(offer)
            back(mandateId, offer, RESENT, origin)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offer e-mail not resent: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> back(mandateId, offer, originUrl = origin)
                ex.statusCode.value() == 409 && errorCode(ex) == ErrorCode.OFFER_RATE_LIMITED ->
                    back(mandateId, offer, RATE_LIMITED, origin)
                ex.statusCode.value() == 409 -> back(mandateId, offer, RESEND_CHANGED, origin)
                else -> back(mandateId, offer, RESEND_ERROR, origin)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offer e-mail not resent", ex)
            back(mandateId, offer, RESEND_ERROR, origin)
        }
    }

    /** The offer read's outcome: a 403 is the denied view, a 404 the unknown one, a 5xx / network unavailable. */
    private sealed interface OfferRead {
        data class Found(val offer: Offer) : OfferRead
        data object Denied : OfferRead
        data object Unknown : OfferRead
        data object Unavailable : OfferRead
    }

    private fun readOffer(offerId: Long): OfferRead =
        try {
            OfferRead.Found(offerClient.get(offerId))
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not read: ${ex.statusCode}")
            when (ex.statusCode.value()) {
                403 -> OfferRead.Denied
                404 -> OfferRead.Unknown
                else -> OfferRead.Unavailable
            }
        } catch (ex: RestClientException) {
            LOGGER.warn("Offer $offerId not read: ${ex.message}")
            OfferRead.Unavailable
        }

    /** The received-offer page after an action, keeping the validated [originUrl] in its query string. */
    private fun back(mandateId: Long, offerId: Long, outcome: String? = null, originUrl: String? = null): String =
        "redirect:" + OriginRules.withBack(
            "/mandates/$mandateId/offers-received/$offerId" + (outcome?.let { "?outcome=$it" } ?: ""),
            originUrl,
        )

    private fun denied(model: Model): String {
        model.addAttribute("pageTitle", "Offre non disponible — Ndopify Partner Central")
        model.addAttribute("denied", true)
        return VIEW
    }

    private fun unknown(model: Model): String {
        model.addAttribute("pageTitle", "Offre inconnue — Ndopify Partner Central")
        model.addAttribute("unknown", true)
        return VIEW
    }

    private fun unavailable(model: Model): String {
        model.addAttribute("pageTitle", "Offre indisponible — Ndopify Partner Central")
        model.addAttribute("unavailable", true)
        return VIEW
    }

    private fun outcomeText(outcome: String?): String? = when (outcome) {
        TRANSMITTED -> TRANSMITTED_TEXT
        CHANGED -> CHANGED_TEXT
        ERROR -> ERROR_TEXT
        RESENT -> RESENT_TEXT
        RATE_LIMITED -> RATE_LIMITED_TEXT
        RESEND_CHANGED -> CHANGED_TEXT
        RESEND_ERROR -> ERROR_TEXT
        else -> null
    }

    private fun outcomeTitle(outcome: String?): String? = when (outcome) {
        CHANGED -> "Offre non transmise"
        ERROR -> "Transmission impossible"
        else -> null
    }

    private fun outcomeStyle(outcome: String?): String = when (outcome) {
        CHANGED, RATE_LIMITED, RESEND_CHANGED -> "warning"
        ERROR, RESEND_ERROR -> "error"
        else -> "success"
    }

    private fun locations(listing: Listing?): Map<Long, Location> {
        if (listing == null) return emptyMap()
        return lookup("location names of listing ${listing.id}") {
            sector.locations(listOf(listing.cityId) + listOfNotNull(listing.neighborhoodId))
        } ?: emptyMap()
    }

    private fun loadMandate(id: Long): Mandate? = lookup("mandate $id") { mandateClient.get(id) }

    private fun loadListing(id: Long): Listing? = lookup("listing $id") { listingClient.get(id) }

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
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
