package com.wutsi.ndopify.esignature.ui.sign

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.esignature.client.ContractContentClient
import com.wutsi.ndopify.esignature.client.ndopify.NdContractClient
import com.wutsi.ndopify.esignature.ui.layout.ServerErrors
import com.wutsi.ndopify.esignature.ui.sign.SignView.Companion.STEP_CODE
import com.wutsi.ndopify.esignature.ui.sign.SignView.Companion.STEP_DONE
import com.wutsi.ndopify.esignature.ui.sign.SignView.Companion.STEP_SIGN
import com.wutsi.ndopify.esignature.ui.signin.OtpForm
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignInSteps
import com.wutsi.ndopify.esignature.ui.signin.SignedOutNotice
import com.wutsi.ndopify.esignature.ui.signin.VerifyForm
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpSession
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.servlet.mvc.support.RedirectAttributes

/**
 * The link of the "contrat à signer" e-mail, `/sign/{contractPartyId}`, on a single page (`sign.html`):
 * 1. Intro, signed out: the signer types the e-mail the link was sent to; `POST /otp` has ndopify-server e-mail a code
 *    and records a [PendingSignIn] for this link in the HTTP session (`resend=true` sends a new one to the pending
 *    address). The e-mail → code steps are [SignInSteps], shared with the offer page; this link's key is its
 *    `contractPartyId`.
 * 2. Code: `GET ?step=code`, only while a [PendingSignIn] of this link is in the session; `POST /verify` exchanges
 *    the code for an `e-signature` access token, kept in the cookie.
 * 3. Signed in: the contract (or why it can't be signed, see [SignViews]); `POST /` signs it, then `?step=done`, but
 *    only the version the page showed: the form posts back the shown `contentUrl`, compared to the contract's, and the
 *    signature carries the hash of the content shown, which ndopify-server checks against the contract's.
 *
 * Nothing about the contract is shown before sign-in. The contract party is the URL's, the contract the one ndopify-server
 * finds for it among the signer's own: never a form field.
 */
@Controller
@RequestMapping("/sign/{contractPartyId}")
class SignController(
    private val signIn: SignInSteps,
    private val contractClient: NdContractClient,
    private val contentClient: ContractContentClient,
    private val views: SignViews,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(SignController::class.java)

        const val VIEW = "sign"

        const val EMAIL_UNKNOWN =
            "Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien."
        const val CONSENT_REQUIRED = "Cochez la case pour signer le contrat."
        const val SIGN_FAILED = "Votre signature n'a pas pu être enregistrée. Vérifiez votre connexion, puis réessayez."
        const val CONTENT_CHANGED = "Le contrat a été modifié depuis son affichage : relisez-le avant de signer."
        const val SIGN_BUSY =
            "Signature non enregistrée. Réessayez dans quelques instants."

        // The contract can no longer be signed by this party, or already is: the done step says which
        private val SIGN_SETTLED = setOf(403, 404, 409)

        // A 409 that settles nothing: written meanwhile (ex: the mandate), or a lock not acquired. Nothing was signed
        private const val VERSION_CONFLICT_SUFFIX = ":version-conflict"
    }

    @GetMapping
    fun show(
        @PathVariable contractPartyId: String,
        @RequestParam(name = "step", required = false) step: String?,
        session: HttpSession,
        model: Model,
    ): String {
        if (!signIn.signedIn()) {
            if (step == STEP_DONE && signIn.notice(session, contractPartyId) != null) {
                return render(contractPartyId, views.signedOut(), model)
            }
            val pending = signIn.pending(session, contractPartyId)
            return if (step == STEP_CODE && pending != null) {
                codeStep(contractPartyId, pending, model)
            } else {
                introStep(contractPartyId, null, model)
            }
        }

        val view = views.build(findContract(contractPartyId), contractPartyId, step, contentClient::fetch)
        return render(contractPartyId, view, model)
    }

    @PostMapping("/otp")
    fun otp(
        @PathVariable contractPartyId: String,
        @ModelAttribute form: OtpForm,
        session: HttpSession,
        model: Model,
        redirect: RedirectAttributes,
    ): String =
        when (val result = signIn.requestCode(session, contractPartyId, form, EMAIL_UNKNOWN)) {
            is SignInSteps.CodeRequest.Sent -> {
                redirect.addFlashAttribute("resent", result.resent)
                "redirect:/sign/$contractPartyId?step=$STEP_CODE"
            }
            is SignInSteps.CodeRequest.Refused -> {
                model.addAttribute("error", result.error)
                introStep(contractPartyId, result.email, model)
            }
            SignInSteps.CodeRequest.NoPending -> "redirect:/sign/$contractPartyId"
        }

    @PostMapping("/verify")
    fun verify(
        @PathVariable contractPartyId: String,
        @ModelAttribute form: VerifyForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String =
        when (val result = signIn.verify(request, session, contractPartyId, form, EMAIL_UNKNOWN)) {
            SignInSteps.Verification.SignedIn -> "redirect:/sign/$contractPartyId?step=$STEP_SIGN"
            is SignInSteps.Verification.Refused -> {
                model.addAttribute("error", result.error)
                model.addAttribute("code", result.code)
                codeStep(contractPartyId, result.pending, model)
            }
            SignInSteps.Verification.NoPending -> "redirect:/sign/$contractPartyId"
        }

    @PostMapping
    fun sign(
        @PathVariable contractPartyId: String,
        @ModelAttribute form: SignForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String {
        if (!signIn.signedIn()) return "redirect:/sign/$contractPartyId"
        val contract = findContract(contractPartyId) ?: return "redirect:/sign/$contractPartyId"

        // Freshly built: signs only what the signer can be shown now, and shows the new version if it changed
        val view = views.build(contract, contractPartyId, STEP_SIGN, contentClient::fetch)
        if (view.step != STEP_SIGN) {
            return "redirect:/sign/$contractPartyId?step=$STEP_DONE" // No longer signable: the page says why
        }
        // Only compared, never used to find anything: the contract is the one ndopify-server found for the link
        if (!view.canSign || form.contentUrl == null || form.contentUrl != contract.contentUrl) {
            model.addAttribute("error", CONTENT_CHANGED)
            return render(contractPartyId, view, model)
        }
        if (form.consent != "yes") {
            model.addAttribute("error", CONSENT_REQUIRED)
            return render(contractPartyId, view, model)
        }

        try {
            contractClient.sign(
                contract.id,
                SignContractRequest(
                    partyId = contractPartyId,
                    ipAddress = request.remoteAddr, // The client's, behind a proxy: server.forward-headers-strategy
                    userAgent = request.getHeader(HttpHeaders.USER_AGENT),
                    contentHash = view.contentHash!!, // Set since canSign
                ),
            )
        } catch (ex: HttpClientErrorException) {
            ServerErrors.warn(LOGGER, ex)
            // Not the content ndopify-server has for the contract: the signer must read the new one
            if (ServerErrors.of(ex)?.code == ErrorCode.CONTRACT_CONTENT_MISMATCH) {
                model.addAttribute("error", CONTENT_CHANGED)
                return render(contractPartyId, view, model)
            }
            if (ServerErrors.of(ex)?.code?.endsWith(VERSION_CONFLICT_SUFFIX) == true) {
                model.addAttribute("error", SIGN_BUSY)
                return render(contractPartyId, view, model)
            }
            if (ex.statusCode.value() !in SIGN_SETTLED) {
                model.addAttribute("error", SIGN_FAILED)
                return render(contractPartyId, view, model)
            }
            // Signed already (a double tap), or no longer signable: the page says which
            return "redirect:/sign/$contractPartyId?step=$STEP_DONE"
        }
        signIn.complete(request, session, contractPartyId, SignedOutNotice.SIGNED)
        return "redirect:/sign/$contractPartyId?step=$STEP_DONE"
    }

    /** "Utiliser une autre adresse": signs out, back to the intro of the same link. */
    @PostMapping("/logout")
    fun logout(@PathVariable contractPartyId: String, session: HttpSession): String {
        signIn.logout(session)
        return "redirect:/sign/$contractPartyId"
    }

    // Restricted by ndopify-server to the caller's party: another party's contract party finds nothing
    private fun findContract(contractPartyId: String): Contract? =
        contractClient.search(SearchContractRequest(contractPartyIds = listOf(contractPartyId), limit = 1))
            .firstOrNull()
            ?.let { summary -> contractClient.get(summary.id) }

    private fun introStep(contractPartyId: String, email: String?, model: Model): String {
        model.addAttribute("email", email)
        return render(contractPartyId, views.intro(), model)
    }

    private fun codeStep(contractPartyId: String, pending: PendingSignIn, model: Model): String =
        render(contractPartyId, views.code(pending), model)

    private fun render(contractPartyId: String, view: SignView, model: Model): String {
        model.addAttribute("contractPartyId", contractPartyId)
        model.addAttribute("view", view)
        return VIEW
    }
}
