package com.wutsi.ndopify.esignature.ui.contract

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.esignature.client.ndopify.NdContractClient
import com.wutsi.ndopify.esignature.ui.signin.OtpForm
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignInSteps
import com.wutsi.ndopify.esignature.ui.signin.VerifyForm
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpSession
import org.slf4j.LoggerFactory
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes

/**
 * The signed contract page, `/contracts/{contractPartyId}`, the *Gérer mon contrat* link of the renewal e-mail — the
 * same contract party link as the sign page, on one page (`contract.html`):
 * 1. Intro, signed out: the party types the e-mail its link was sent to; `POST /otp` sends a code and records a
 *    [PendingSignIn] for this link (`contract:{contractPartyId}`), shared with the sign page through [SignInSteps].
 * 2. Code: `GET ?step=code`, only while that pending sign-in is in the session; `POST /verify` exchanges the code for
 *    an `e-signature` access token, kept in the cookie.
 * 3. Signed in: the contract and its renewal state, end date and history ([ContractViews]); never another party's
 *    contract and nothing of it before sign-in.
 */
@Controller
@RequestMapping("/contracts/{contractPartyId}")
class ContractController(
    private val signIn: SignInSteps,
    private val contractClient: NdContractClient,
    private val views: ContractViews,
) {
    companion object {
        const val VIEW = "contract"
        const val STEP_CODE = ContractView.STEP_CODE

        const val EMAIL_UNKNOWN =
            "Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien."

        private val LOGGER = LoggerFactory.getLogger(ContractController::class.java)
    }

    @GetMapping
    fun show(
        @PathVariable contractPartyId: String,
        @RequestParam(name = "step", required = false) step: String?,
        @RequestParam(name = "stop", required = false) stop: String?,
        session: HttpSession,
        model: Model,
    ): String {
        if (!signIn.signedIn()) {
            val pending = signIn.pending(session, linkKey(contractPartyId))
            return if (step == STEP_CODE && pending != null) {
                codeStep(contractPartyId, pending, model)
            } else {
                introStep(contractPartyId, null, model)
            }
        }
        val stopState = when (stop) {
            "1", ContractView.STOP_CONFIRM -> ContractView.STOP_CONFIRM
            ContractView.STOP_DONE -> ContractView.STOP_DONE
            ContractView.STOP_FAILED -> ContractView.STOP_FAILED
            else -> null
        }
        return render(contractPartyId, views.build(findContract(contractPartyId), stopState), model)
    }

    /** Stops the next renewal of the signed-in party's contract; a refusal re-renders the page with the failure copy. */
    @PostMapping("/stop-renewal")
    fun stopRenewal(@PathVariable contractPartyId: String, model: Model): String {
        if (!signIn.signedIn()) {
            return "redirect:/contracts/$contractPartyId"
        }
        val contract = findContract(contractPartyId)
        if (contract == null || contract.signedAt == null) {
            return render(contractPartyId, views.build(contract, null), model)
        }
        return try {
            contractClient.stopRenewal(contract.id)
            "redirect:/contracts/$contractPartyId?stop=${ContractView.STOP_DONE}"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Contract $contractPartyId not stopped: ${ex.statusCode}")
            render(contractPartyId, views.build(contract, ContractView.STOP_FAILED), model)
        } catch (ex: RestClientException) {
            LOGGER.error("Contract $contractPartyId not stopped", ex)
            render(contractPartyId, views.build(contract, ContractView.STOP_FAILED), model)
        }
    }

    @PostMapping("/otp")
    fun otp(
        @PathVariable contractPartyId: String,
        @ModelAttribute form: OtpForm,
        session: HttpSession,
        model: Model,
        redirect: RedirectAttributes,
    ): String =
        when (val result = signIn.requestCode(session, linkKey(contractPartyId), form, EMAIL_UNKNOWN)) {
            is SignInSteps.CodeRequest.Sent -> {
                redirect.addFlashAttribute("resent", result.resent)
                "redirect:/contracts/$contractPartyId?step=$STEP_CODE"
            }
            is SignInSteps.CodeRequest.Refused -> {
                model.addAttribute("error", result.error)
                introStep(contractPartyId, result.email, model)
            }
            SignInSteps.CodeRequest.NoPending -> "redirect:/contracts/$contractPartyId"
        }

    @PostMapping("/verify")
    fun verify(
        @PathVariable contractPartyId: String,
        @ModelAttribute form: VerifyForm,
        request: HttpServletRequest,
        session: HttpSession,
        model: Model,
    ): String =
        when (val result = signIn.verify(request, session, linkKey(contractPartyId), form, EMAIL_UNKNOWN)) {
            SignInSteps.Verification.SignedIn -> "redirect:/contracts/$contractPartyId"
            is SignInSteps.Verification.Refused -> {
                model.addAttribute("error", result.error)
                model.addAttribute("code", result.code)
                codeStep(contractPartyId, result.pending, model)
            }
            SignInSteps.Verification.NoPending -> "redirect:/contracts/$contractPartyId"
        }

    // Restricted by ndopify-server to the caller's party: another party's contract party finds nothing
    private fun findContract(contractPartyId: String): Contract? =
        contractClient.search(SearchContractRequest(contractPartyIds = listOf(contractPartyId), limit = 1))
            .firstOrNull()
            ?.let { summary -> contractClient.get(summary.id) }

    private fun linkKey(contractPartyId: String): String = "contract:$contractPartyId"

    private fun introStep(contractPartyId: String, email: String?, model: Model): String {
        model.addAttribute("email", email)
        return render(contractPartyId, views.intro(), model)
    }

    private fun codeStep(contractPartyId: String, pending: PendingSignIn, model: Model): String =
        render(contractPartyId, views.code(pending), model)

    private fun render(contractPartyId: String, view: ContractView, model: Model): String {
        model.addAttribute("contractPartyId", contractPartyId)
        model.addAttribute("view", view)
        return VIEW
    }
}
