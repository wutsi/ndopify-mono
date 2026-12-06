package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException

/**
 * Agent B's page of an offer received on a listing's mandate (`offer/received.html`), reached from the mandate's
 * *Offres reçues* thread and from the handoff notification.
 *
 * `GET /mandates/{id}/offers-received/{offerId}` reads the LISTING mandate, the offer and its listing: another
 * mandate's or listing's offer is the denied view, an unknown one its own, an unreadable one *unavailable*. B
 * transmits the offer to the owner (`POST .../transmit`, the version it was read at) and relays the owner's refusal
 * (`POST .../relay-refusal`, its reason and optional *Précisions*: a missing reason or over 1 000 characters
 * re-renders the form with its field error; ndopify-server's own 400 is worded the same). A 409 is `changed`, a
 * 403 / 404 goes back to the page. B never accepts for the owner and never edits the terms; an admin reads, and the
 * page offers him no action.
 */
@Controller
class ReceivedOfferController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val listingClient: NdListingClient,
    private val offerClient: NdOfferClient,
    locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(ReceivedOfferController::class.java)

        const val VIEW = "offer/received"
        const val BACK = "/mandates/%d#offers-title"

        private const val TRANSMITTED = "transmitted"
        private const val RELAYED = "relayed"
        private const val CHANGED = "changed"
        private const val ERROR = "error"

        private const val TRANSMITTED_TEXT = "Offre transmise à votre propriétaire."
        private const val RELAYED_TEXT = "Refus transmis à l'agent de l'acheteur."
        private const val CHANGED_TEXT = "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."
        private const val ERROR_TEXT = "Action impossible pour le moment. Réessayez dans quelques instants."
        private const val GENERIC_ERROR = ERROR_TEXT

        /** The statuses B may read: from the buyer's signature on, as ndopify-server's received thread. */
        private val RECEIVED = setOf(
            OfferStatus.BUYER_SIGNED,
            OfferStatus.WITH_AGENT,
            OfferStatus.WITH_OWNER,
            OfferStatus.OWNER_APPROVED,
            OfferStatus.OWNER_REFUSED,
            OfferStatus.CLOSED_BY_ACCEPTANCE,
        )

        /** A listing mandate whose listing exists and may have received offers. */
        private val LISTING = setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER, MandateStatus.CLOSED)
    }

    private val sector = SectorValidator(locationClient, tenantContext)

    @GetMapping("/mandates/{id}/offers-received/{offerId}")
    fun show(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) relay: String?,
        @RequestParam(required = false) outcome: String?,
        model: Model,
    ): String = showPage(id, offerId, relay, outcome, model, OfferRelayForm(), emptyMap(), null)

    private fun showPage(
        id: String,
        offerId: String,
        relay: String?,
        outcome: String?,
        model: Model,
        relayForm: OfferRelayForm,
        relayErrors: Map<String, String>,
        relayError: String?,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        val mandate = loadMandate(mandateId) ?: return denied(model)
        if (mandate.mandateType != MandateType.LISTING || mandate.status !in LISTING) return denied(model)
        val offer = when (val read = readOffer(offerId.toLongOrNull() ?: -1)) {
            is OfferRead.Found -> read.offer
            OfferRead.Denied -> return denied(model)
            OfferRead.Unknown -> return unknown(model)
            OfferRead.Unavailable -> return unavailable(model)
        }
        val listing = loadListing(offer.listingId) ?: return denied(model)
        if (listing.mandateId != mandate.id || !received(offer)) {
            return denied(model)
        }

        val formatter = formatter()
        val actor = mandate.agentId != null && mandate.agentId == agent.id && listing.agentId == agent.id
        val view = ReceivedOfferViews.of(offer, mandate.id, listing, locations(listing), formatter, actor)
        val relaying = (relay == "1" || relayErrors.isNotEmpty() || relayError != null) && view.relayable
        model.addAttribute("pageTitle", "Offre n° ${offer.number} — Ndopify Partner Central")
        model.addAttribute("received", view)
        model.addAttribute("back", BACK.format(mandate.id))
        model.addAttribute("outcomeTitle", outcomeTitle(outcome))
        model.addAttribute("outcomeText", outcomeText(outcome))
        model.addAttribute("outcomeStyle", outcomeStyle(outcome))
        model.addAttribute("offerVersion", offer.version)
        model.addAttribute("relaying", relaying)
        if (relaying) {
            model.addAttribute("relayForm", relayForm)
            model.addAttribute("relayErrors", relayErrors)
            model.addAttribute("relayError", relayError)
        }
        return VIEW
    }

    @PostMapping("/mandates/{id}/offers-received/{offerId}/transmit")
    fun transmit(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) version: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        val offer = offerId.toLongOrNull() ?: return "redirect:/mandates/$mandateId"
        return try {
            offerClient.transmit(offer, version?.trim()?.toLongOrNull() ?: -1)
            "redirect:/mandates/$mandateId/offers-received/$offer?outcome=$TRANSMITTED"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offer not transmitted: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                403, 404 -> back(mandateId, offer)
                409 -> back(mandateId, offer, CHANGED)
                else -> back(mandateId, offer, ERROR)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offer not transmitted", ex)
            back(mandateId, offer, ERROR)
        }
    }

    /** B relays the owner's refusal: the same local checks as the offer page's, the server staying authoritative. */
    @PostMapping("/mandates/{id}/offers-received/{offerId}/relay-refusal")
    fun relayRefusal(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @ModelAttribute form: OfferRelayForm,
        model: Model,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        val offer = offerId.toLongOrNull() ?: return "redirect:/mandates/$mandateId"
        val reason = OfferRefusalReason.entries.firstOrNull {
            it != OfferRefusalReason.UNKNOWN && it.name == form.reason.trim()
        }
        val errors = linkedMapOf<String, String>()
        if (reason == null) errors["reason"] = OfferController.REASON_REQUIRED
        if (form.comment.length > OfferRules.MAX_COMMENT) errors["comment"] = OfferController.COMMENT_TOO_LONG
        if (errors.isNotEmpty()) {
            return showPage(id, offerId, "1", null, model, form, errors, null)
        }
        return try {
            offerClient.relayRefusal(offer, form.version, reason!!, form.comment.trim().ifEmpty { null })
            back(mandateId, offer, RELAYED)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offer not relayed: ${ex.statusCode} ${errorCode(ex)}")
            when (ex.statusCode.value()) {
                400 -> {
                    val field = errorField(ex)
                    val fieldErrors = when (field) {
                        "reason" -> mapOf("reason" to OfferController.REASON_REQUIRED)
                        "comment" -> mapOf("comment" to OfferController.COMMENT_TOO_LONG)
                        else -> emptyMap()
                    }
                    showPage(
                        id, offerId, "1", null, model, form, fieldErrors,
                        if (fieldErrors.isEmpty()) GENERIC_ERROR else null,
                    )
                }
                403, 404 -> back(mandateId, offer)
                409 -> back(mandateId, offer, CHANGED)
                else -> back(mandateId, offer, ERROR)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offer not relayed", ex)
            back(mandateId, offer, ERROR)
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

    /** As ndopify-server's received thread: [RECEIVED], or an expiry that reached the owner (never a buyer's). */
    private fun received(offer: Offer): Boolean =
        offer.status in RECEIVED || (offer.status == OfferStatus.EXPIRED && offer.transmittedAt != null)

    private fun back(mandateId: Long, offerId: Long, outcome: String? = null): String =
        "redirect:/mandates/$mandateId/offers-received/$offerId" + (outcome?.let { "?outcome=$it" } ?: "")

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
        RELAYED -> RELAYED_TEXT
        CHANGED -> CHANGED_TEXT
        ERROR -> ERROR_TEXT
        else -> null
    }

    private fun outcomeTitle(outcome: String?): String? = when (outcome) {
        CHANGED -> "Offre non transmise"
        ERROR -> "Transmission impossible"
        else -> null
    }

    private fun outcomeStyle(outcome: String?): String = when (outcome) {
        CHANGED -> "warning"
        ERROR -> "error"
        else -> "success"
    }

    private fun locations(listing: Listing): Map<Long, Location> =
        lookup("location names of listing ${listing.id}") {
            sector.locations(listOf(listing.cityId) + listOfNotNull(listing.neighborhoodId))
        } ?: emptyMap()

    private fun loadMandate(id: Long): Mandate? = lookup("mandate $id") { mandateClient.get(id) }

    private fun loadListing(id: Long): Listing? = lookup("listing $id") { listingClient.get(id) }

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }

    private fun errorField(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.parameter?.name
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
