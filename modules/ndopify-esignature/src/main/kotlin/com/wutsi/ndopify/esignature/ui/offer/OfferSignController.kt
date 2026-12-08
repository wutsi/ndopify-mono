package com.wutsi.ndopify.esignature.ui.offer

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.esignature.client.ndopify.NdListingClient
import com.wutsi.ndopify.esignature.client.ndopify.NdLocationClient
import com.wutsi.ndopify.esignature.client.ndopify.NdOfferClient
import com.wutsi.ndopify.esignature.ui.layout.ServerErrors
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_CODE
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_DONE
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_APPROVE_CONFIRM
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_REFUSE_FORM
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_OWNER_REVIEW
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_REFUSE
import com.wutsi.ndopify.esignature.ui.offer.OfferSignView.Companion.STEP_SIGN
import com.wutsi.ndopify.esignature.ui.signin.OtpForm
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignInSteps
import com.wutsi.ndopify.esignature.ui.signin.SignedOutNotice
import com.wutsi.ndopify.esignature.ui.signin.VerifyForm
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.refdata.dto.Location
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpSession
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.mvc.support.RedirectAttributes

/**
 * The link of the "offre à signer" e-mail, `/offers/{linkId}`, on a single page (`offer.html`):
 * 1. Signed out, nothing of the offer: the contract page's e-mail → code steps ([SignInSteps], this link's key
 *    `offer:{linkId}`), `POST /otp` then `?step=code` and `POST /verify`.
 * 2. Signed in: ndopify-server's offer behind the link, which it gives the buyer from the send on and the owner once
 *    the offer was transmitted to him (or after the relayed refusal that closed it). Its 403 is the `not-yours` view,
 *    with no offer data (another party, the owner before the transmit); its 404 the 404 page. [OfferSignViews] picks the
 *    step from the offer's status and [Offer.callerRole].
 * 3. The buyer posts `POST /` with `action=sign|refuse`; the owner posts it with `action=approve|refuse`. Without
 *    `consent=yes` the side's answer step shows again with the box's error (`consentError`), nothing sent. The buyer's
 *    `sign` signs with the `remoteAddr` (the client's behind a proxy: `server.forward-headers-strategy`, never the raw
 *    `X-Forwarded-For`), the `User-Agent` and the form's hidden `contentHash`, then `?step=done`; his `refuse` renders
 *    the refusal's confirmation, no server call. The owner's `approve` renders the approval's confirmation, no server
 *    call either, whose `POST /approve` (consent, hash) approves with the same evidence, then `?step=done`; his
 *    `refuse` renders the refusal form, whose `POST /refuse` (consent, hash, reason, *Précisions* ≤ 1 000) refuses,
 *    then `?step=done`. The buyer's `POST /refuse` (consent, hash, *Précisions* ≤ 500) refuses his.
 *
 * An answer's 409 `OFFER_CONTENT_MISMATCH` shows the answer step again with « Offre mise à jour », nothing recorded;
 * any other 403 / 404 / 409 (a double tap, a withdrawal, an expiry or another acceptance meanwhile) goes to
 * `?step=done`, which shows the offer's actual state. `?step=done` itself is no state: the page always shows the offer
 * as ndopify-server has it. Warn logs carry ndopify-server's status and error code only.
 */
@Controller
@RequestMapping("/offers/{linkId}")
class OfferSignController(
    private val signIn: SignInSteps,
    private val offerClient: NdOfferClient,
    private val listingClient: NdListingClient,
    private val locationClient: NdLocationClient,
    private val views: OfferSignViews,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferSignController::class.java)

        const val VIEW = "offer"

        const val EMAIL_UNKNOWN = "Aucune offre pour cette adresse. Utilisez celle qui a reçu ce lien."
        const val ANSWER_FAILED =
            "Votre réponse n'a pas pu être enregistrée. Vérifiez votre connexion, puis réessayez."
        const val COMMENT_TOO_LONG = "Les précisions ne peuvent pas dépasser 500 caractères."
        const val OWNER_COMMENT_TOO_LONG = "Les précisions ne peuvent pas dépasser 1000 caractères."
        const val REASON_REQUIRED = "Choisissez une raison de refus."

        const val ACTION_SIGN = "sign"
        const val ACTION_APPROVE = "approve"
        const val ACTION_REFUSE = "refuse"

        const val MAX_COMMENT = 500
        const val MAX_OWNER_COMMENT = 1000

        // The offer can no longer be answered by this caller, or already is: the done step says which
        private val SETTLED = setOf(403, 404, 409)
    }

    @GetMapping
    fun show(
        @PathVariable linkId: String,
        @RequestParam(name = "step", required = false) step: String?,
        session: HttpSession,
        model: Model,
    ): String {
        if (!signIn.signedIn()) {
            if (step == STEP_DONE) {
                signIn.notice(session, linkKey(linkId))?.let { notice ->
                    return render(linkId, views.signedOut(notice.outcome, notice.owner), model)
                }
            }
            val pending = signIn.pending(session, linkKey(linkId))
            return if (step == STEP_CODE && pending != null) {
                render(linkId, views.code(pending), model)
            } else {
                introStep(linkId, null, model)
            }
        }

        val offer = find(linkId) ?: return render(linkId, views.notYours(), model)
        return render(linkId, build(offer, null), model)
    }

    @PostMapping("/otp")
    fun otp(
        @PathVariable linkId: String,
        @ModelAttribute form: OtpForm,
        session: HttpSession,
        model: Model,
        redirect: RedirectAttributes,
    ): String =
        when (val result = signIn.requestCode(session, linkKey(linkId), form, EMAIL_UNKNOWN)) {
            is SignInSteps.CodeRequest.Sent -> {
                redirect.addFlashAttribute("resent", result.resent)
                "redirect:/offers/$linkId?step=$STEP_CODE"
            }
            is SignInSteps.CodeRequest.Refused -> {
                model.addAttribute("error", result.error)
                introStep(linkId, result.email, model)
            }
            SignInSteps.CodeRequest.NoPending -> "redirect:/offers/$linkId"
        }

    @PostMapping("/verify")
    fun verify(
        @PathVariable linkId: String,
        @ModelAttribute form: VerifyForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String =
        when (val result = signIn.verify(request, session, linkKey(linkId), form, EMAIL_UNKNOWN)) {
            SignInSteps.Verification.SignedIn -> "redirect:/offers/$linkId"
            is SignInSteps.Verification.Refused -> {
                model.addAttribute("error", result.error)
                model.addAttribute("code", result.code)
                codeStep(linkId, result.pending, model)
            }
            SignInSteps.Verification.NoPending -> "redirect:/offers/$linkId"
        }

    /**
     * The answer step's submits: the buyer's *Signer l'offre* / *Refuser l'offre* (`action=sign|refuse`) and the
     * owner's *Approuver l'offre* / *Refuser l'offre* (`action=approve|refuse`, on `owner-review`).
     */
    @PostMapping
    fun answer(
        @PathVariable linkId: String,
        @ModelAttribute form: OfferSignForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String {
        if (!signIn.signedIn()) return "redirect:/offers/$linkId"
        val offer = find(linkId) ?: return render(linkId, views.notYours(), model)

        // Freshly built: answers only an offer that can still be answered, else the page says why
        val view = build(offer, null)
        if (view.owner) return ownerAnswer(linkId, offer, view, form, model)
        if (view.step != STEP_SIGN) return done(linkId)

        val refusing = form.action == ACTION_REFUSE
        if (form.consent != "yes") {
            model.addAttribute("consentError", if (refusing) ACTION_REFUSE else ACTION_SIGN)
            return render(linkId, view, model)
        }
        if (refusing) {
            return render(linkId, build(offer, STEP_REFUSE), model)
        }

        val hash = form.contentHash?.trim()
        if (hash.isNullOrEmpty()) return contentChanged(linkId, view, model)
        return try {
            offerClient.sign(
                linkId,
                SignOfferRequest(
                    contentHash = hash,
                    ipAddress = request.remoteAddr, // The client's, behind a proxy: server.forward-headers-strategy
                    userAgent = request.getHeader(HttpHeaders.USER_AGENT),
                ),
            )
            signIn.complete(request, session, linkKey(linkId), SignedOutNotice.SIGNED)
            done(linkId)
        } catch (ex: HttpClientErrorException) {
            failed(ex, linkId, view, view, model)
        }
    }

    /**
     * The owner's two answers of `owner-review`, both server-rendered confirmations: approve opens
     * `owner-approve-confirm`, refuse opens `owner-refuse-form`; neither calls ndopify-server yet.
     */
    private fun ownerAnswer(
        linkId: String,
        offer: Offer,
        view: OfferSignView,
        form: OfferSignForm,
        model: Model,
    ): String {
        if (view.step != STEP_OWNER_REVIEW) return done(linkId)

        val refusing = form.action == ACTION_REFUSE
        val approving = form.action == ACTION_APPROVE
        if (!refusing && !approving) return done(linkId)
        if (form.consent != "yes") {
            model.addAttribute("consentError", if (refusing) ACTION_REFUSE else ACTION_APPROVE)
            return render(linkId, view, model)
        }
        return if (refusing) {
            render(linkId, build(offer, STEP_OWNER_REFUSE_FORM), model)
        } else {
            render(linkId, build(offer, STEP_OWNER_APPROVE_CONFIRM), model)
        }
    }

    /**
     * The owner's approval, confirmed on `owner-approve-confirm`: the review already gated the consent box, but this
     * submit must still carry it. It answers only from `owner-review` (a fresh build: a double tap, a relay or another
     * acceptance meanwhile goes to `?step=done`), sends the posted hash with the evidence, and treats no/mismatched hash
     * and a 409 `OFFER_CONTENT_MISMATCH` as the changed offer, like the buyer's refusal.
     */
    @PostMapping("/approve")
    fun approve(
        @PathVariable linkId: String,
        @ModelAttribute form: OfferSignForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String {
        if (!signIn.signedIn()) return "redirect:/offers/$linkId"
        val offer = find(linkId) ?: return render(linkId, views.notYours(), model)

        val view = build(offer, null)
        if (!view.owner || view.step != STEP_OWNER_REVIEW) return done(linkId)
        if (form.consent != "yes") {
            model.addAttribute("consentError", ACTION_APPROVE)
            return render(linkId, view, model)
        }

        val hash = form.contentHash?.trim()
        if (hash.isNullOrEmpty() || !hash.equals(view.contentHash, ignoreCase = true)) {
            return contentChanged(linkId, view, model)
        }
        return try {
            offerClient.approve(
                linkId,
                SignOfferRequest(
                    contentHash = hash,
                    ipAddress = request.remoteAddr,
                    userAgent = request.getHeader(HttpHeaders.USER_AGENT),
                ),
            )
            signIn.complete(request, session, linkKey(linkId), SignedOutNotice.APPROVED, owner = true)
            done(linkId)
        } catch (ex: HttpClientErrorException) {
            failed(ex, linkId, view, view, model)
        }
    }

    /**
     * The refusal's confirmation: the buyer's optional *Précisions* (≤ 500), or the owner's reason and optional
     * *Précisions* (≤ 1 000).
     */
    @PostMapping("/refuse")
    fun refuse(
        @PathVariable linkId: String,
        @ModelAttribute form: OfferRefuseForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String {
        if (!signIn.signedIn()) return "redirect:/offers/$linkId"
        val offer = find(linkId) ?: return render(linkId, views.notYours(), model)

        val view = build(offer, null)
        if (view.owner) return ownerRefuse(linkId, offer, view, form, request, session, model)
        if (view.step != STEP_SIGN) return done(linkId)
        if (form.consent != "yes") {
            model.addAttribute("consentError", ACTION_REFUSE)
            return render(linkId, view, model)
        }

        val refusal = build(offer, STEP_REFUSE)
        val comment = form.comment?.trim()?.ifEmpty { null }
        model.addAttribute("comment", comment)
        if ((comment?.length ?: 0) > MAX_COMMENT) {
            model.addAttribute("commentError", COMMENT_TOO_LONG)
            return render(linkId, refusal, model)
        }
        val hash = form.contentHash?.trim()
        if (hash.isNullOrEmpty()) return contentChanged(linkId, view, model)
        return try {
            offerClient.refuse(
                linkId,
                RefuseOfferRequest(
                    contentHash = hash,
                    ipAddress = request.remoteAddr,
                    userAgent = request.getHeader(HttpHeaders.USER_AGENT),
                    comment = comment,
                ),
            )
            signIn.complete(request, session, linkKey(linkId), SignedOutNotice.REFUSED)
            done(linkId)
        } catch (ex: HttpClientErrorException) {
            failed(ex, linkId, view, refusal, model)
        }
    }

    /** The owner's refusal: a reason and optional *Précisions* (≤ 1 000), both sent to `refuse-owner`. */
    private fun ownerRefuse(
        linkId: String,
        offer: Offer,
        view: OfferSignView,
        form: OfferRefuseForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String {
        if (view.step != STEP_OWNER_REVIEW) return done(linkId)
        if (form.consent != "yes") {
            model.addAttribute("consentError", ACTION_REFUSE)
            return render(linkId, view, model)
        }

        val refusal = build(offer, STEP_OWNER_REFUSE_FORM)
        val reasonValue = form.reason?.trim()?.ifEmpty { null }
        model.addAttribute("reason", reasonValue)
        val reason = reasonValue?.let { value ->
            OfferRefusalReason.entries.firstOrNull { it.name == value }
        } ?: OfferRefusalReason.UNKNOWN
        val comment = form.comment?.trim()?.ifEmpty { null }
        model.addAttribute("comment", comment)
        if (reason == OfferRefusalReason.UNKNOWN) {
            model.addAttribute("reasonError", REASON_REQUIRED)
            return render(linkId, refusal, model)
        }
        if ((comment?.length ?: 0) > MAX_OWNER_COMMENT) {
            model.addAttribute("commentError", OWNER_COMMENT_TOO_LONG)
            return render(linkId, refusal, model)
        }
        val hash = form.contentHash?.trim()
        if (hash.isNullOrEmpty()) return contentChanged(linkId, view, model)
        return try {
            offerClient.refuseByOwner(
                linkId,
                OwnerRefuseOfferRequest(
                    contentHash = hash,
                    ipAddress = request.remoteAddr,
                    userAgent = request.getHeader(HttpHeaders.USER_AGENT),
                    reason = reason,
                    comment = comment,
                ),
            )
            signIn.complete(request, session, linkKey(linkId), SignedOutNotice.REFUSED, owner = true)
            done(linkId)
        } catch (ex: HttpClientErrorException) {
            failed(ex, linkId, view, refusal, model)
        }
    }

    /** *Se déconnecter*: signs out, back to the intro of the same link. */
    @PostMapping("/logout")
    fun logout(@PathVariable linkId: String, session: HttpSession): String {
        signIn.logout(session)
        return "redirect:/offers/$linkId"
    }

    // A changed offer is shown again to read (the answer step); a settled one goes to done; anything else, to retry
    private fun failed(
        ex: HttpClientErrorException,
        linkId: String,
        signView: OfferSignView,
        retryView: OfferSignView,
        model: Model,
    ): String {
        ServerErrors.warn(LOGGER, ex)
        if (ServerErrors.of(ex)?.code == ErrorCode.OFFER_CONTENT_MISMATCH) {
            return contentChanged(linkId, signView, model)
        }
        if (ex.statusCode.value() in SETTLED) return done(linkId)

        model.addAttribute("error", ANSWER_FAILED)
        return render(linkId, retryView, model)
    }

    private fun contentChanged(linkId: String, view: OfferSignView, model: Model): String {
        model.addAttribute("contentChanged", true)
        return render(linkId, view, model)
    }

    private fun done(linkId: String): String = "redirect:/offers/$linkId?step=$STEP_DONE"

    /** The offer behind the link; null when it is someone else's (403). A 404 is the 404 page. */
    private fun find(linkId: String): Offer? =
        try {
            offerClient.getByLink(linkId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        } catch (ex: HttpClientErrorException.Forbidden) {
            ServerErrors.warn(LOGGER, ex)
            null
        }

    private fun build(offer: Offer, step: String?): OfferSignView {
        val listing = listing(offer.listingId)
        return views.build(offer, listing, locations(listing), step)
    }

    // The property line only: the page still shows the offer when the listing or its place can't be read
    private fun listing(id: Long): Listing? =
        try {
            listingClient.get(id).takeIf { it.id == id }
        } catch (ex: RestClientException) {
            LOGGER.warn("Listing of the offer not readable: ${ex.javaClass.simpleName}")
            null
        }

    private fun locations(listing: Listing?): Map<Long, Location> {
        val ids = listOfNotNull(listing?.neighborhoodId, listing?.cityId?.takeIf { it > 0 })
        if (ids.isEmpty()) return emptyMap()
        return try {
            locationClient.search(ids).associateBy { it.id }
        } catch (ex: RestClientException) {
            LOGGER.warn("Locations of the offer not readable: ${ex.javaClass.simpleName}")
            emptyMap()
        }
    }

    private fun linkKey(linkId: String): String = "offer:$linkId"

    private fun introStep(linkId: String, email: String?, model: Model): String {
        model.addAttribute("email", email)
        return render(linkId, views.intro(), model)
    }

    private fun codeStep(linkId: String, pending: PendingSignIn, model: Model): String =
        render(linkId, views.code(pending), model)

    private fun render(linkId: String, view: OfferSignView, model: Model): String {
        model.addAttribute("linkId", linkId)
        model.addAttribute("view", view)
        return VIEW
    }
}
