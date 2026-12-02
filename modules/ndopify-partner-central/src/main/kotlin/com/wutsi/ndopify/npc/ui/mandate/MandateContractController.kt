package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.npc.client.ndopify.NdContractClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.mvc.support.RedirectAttributes

/**
 * Sending a mandate's contract to the customer (`mandate/contract.html`), on its own page rather than a form inline
 * on the mandate page: the agent confirms the terms the customer accepts by signing, the mandate's duration, its
 * commission in % of the base the mandate names (the sale price, or the signed lease's total rent), and the visit fee
 * the visitors pay the agent for each visit (offline, Ndopify collecting nothing). Reached from the mandate page's
 * *Envoyer au client* (ASSIGNED) or *Renvoyer* (PENDING_APPROVAL).
 *
 * `GET /mandates/{id}/contract` pre-fills the form from the mandate's current contract (a cancelled one included),
 * else 6 months, no fee and the default commission; a mandate that isn't ASSIGNED / PENDING_APPROVAL redirects to its
 * page. `POST` validates the answers ([MandateContractRules]), then sends them with the approval request. Its outcome
 * ([MandateController.OUTCOME], worded by [MandateOutcomes] as on the mandate page) lands back on this page for `sent` /
 * `resent`, `email-conflict` (the customer's address is another account's) and `error` (a 5xx or no answer), and on
 * the mandate page for `changed` (a 403 / 404 / 409, or a form posted on a mandate that is gone or no longer sendable).
 * An outcome reaching this page once the mandate can't be sent any more (signed in between) is passed on to the
 * mandate page, never dropped.
 *
 * Above the form, *Ce que le client signera* ([MandateContractPreviews], the model's `preview`): the mandate's terms as
 * the contract templates print them, with a *Modifier le mandat* link to the edit page. It reads the customer (its
 * name, and the e-mail hint's fallback) and the city and neighbourhoods; either failing only leaves its part out of the
 * identity line.
 *
 * Under the commission, the estimate in money ([MandateContractRules.base] / [MandateContractRules.estimate], compact
 * amounts): rendered with the form's rate, left out without a base, hidden for an invalid rate. `mandate.js` updates it
 * as the rate is typed (display only); the visit fee is formatted as typed. The form posts without any script, and the
 * rules mirror ndopify-server's.
 */
@Controller
@RequestMapping("/mandates/{id}/contract")
class MandateContractController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val contractClient: NdContractClient,
    private val customerClient: NdCustomerClient,
    locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MandateContractController::class.java)

        const val VIEW = "mandate/contract"

        // The statuses whose mandate can be sent (again)
        private val SENDABLE = setOf(MandateStatus.ASSIGNED, MandateStatus.PENDING_APPROVAL)

        private val CHANGED_STATUSES = setOf(403, 404, 409)
    }

    private val sector = SectorValidator(locationClient, tenantContext)

    @GetMapping
    fun show(@PathVariable id: String, model: Model, redirect: RedirectAttributes): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()

        val mandate = id.toLongOrNull()?.let { load(it) } ?: return "redirect:/"
        // Spring consumed the flash on this GET: every redirect below hands it on, or the mandate page never shows it
        val outcome = model.getAttribute(MandateController.OUTCOME) as? String
        if (mandate.status !in SENDABLE) {
            outcome?.let { redirect.addFlashAttribute(MandateController.OUTCOME, it) }
            return back(mandate.id)
        }
        val contract = contract(mandate)
        if (contract == null && mandate.contractId != null) {
            // Never send the default terms for a contract whose own couldn't be read: that would reset them. An
            // outcome that arrived (a send that succeeded) wins over FAILED, which is only for a direct open.
            LOGGER.warn("Contract ${mandate.contractId} of mandate ${mandate.id} not readable")
            redirect.addFlashAttribute(MandateController.OUTCOME, outcome ?: MandateController.FAILED)
            return back(mandate.id)
        }
        val formatter = TenantFormatter(tenantContext.getTenant())
        val sale = mandate.listingType == ListingType.SALE
        return render(
            agent,
            mandate,
            contract,
            MandateContractRules.prefill(contract, formatter.decimalSeparator(), sale),
            emptyMap(),
            model,
        )
    }

    @PostMapping
    fun send(
        @PathVariable id: Long,
        @ModelAttribute form: MandateContractForm,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()

        val mandate = load(id)
        val sale = mandate?.listingType == ListingType.SALE
        // A contract set through the API may be outside the UI's range: keeping it is valid, choosing another isn't
        val currentDuration = form.durationMonths.trim().toIntOrNull()
            ?.takeIf { it !in MandateContractRules.MIN_MONTHS..MandateContractRules.MAX_MONTHS }
            ?.let { mandate?.let { contract(it)?.durationMonths } }
        val errors = MandateContractRules.errors(form, currentDuration, sale)
        if (errors.isNotEmpty()) {
            if (mandate == null || mandate.status !in SENDABLE) {
                redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.CHANGED)
                return back(id)
            }
            return render(agent, mandate, contract(mandate), form, errors, model)
        }

        val again = mandate?.status == MandateStatus.PENDING_APPROVAL
        val currency = tenantContext.getTenant().currencyCode
        return act(id, if (again) MandateController.RESENT else MandateController.SENT, redirect) {
            mandateClient.requestApproval(id, MandateContractRules.request(form, currency, sale))
        }
    }

    private fun render(
        agent: Agent,
        mandate: Mandate,
        contract: Contract?,
        form: MandateContractForm,
        errors: Map<String, String>,
        model: Model,
    ): String {
        ProfileRules.header(agent, model)
        model.addAttribute("mandate", mandate)
        model.addAttribute("form", form)
        model.addAttribute("errors", errors)
        model.addAttribute("resend", mandate.status == MandateStatus.PENDING_APPROVAL)
        val sale = mandate.listingType == ListingType.SALE
        model.addAttribute("sale", sale)
        val customer = customer(mandate)
        val email = email(contract, customer)
        model.addAttribute("email", email)
        (model.getAttribute(MandateController.OUTCOME) as? String)?.let { outcome ->
            val words = MandateRules.words(mandate.mandateType, mandate.listingType)
            MandateOutcomes.text(outcome, words, email?.let { "à $it" } ?: words.to, sale)?.let { text ->
                model.addAttribute("outcomeText", text)
                model.addAttribute("outcomeStyle", MandateOutcomes.style(outcome))
            }
        }
        model.addAttribute("signatureTtlDays", MandateRules.signatureTtlDays(contract))
        model.addAttribute("months", MandateContractRules.months(contract))
        val formatter = TenantFormatter(tenantContext.getTenant())
        val locations = lookup("location names of mandate ${mandate.id}") {
            sector.locations(listOf(mandate.cityId) + mandate.neighborhoodIds)
        } ?: emptyMap()
        model.addAttribute("preview", MandateContractPreviews.of(mandate, name(customer), locations, formatter))
        model.addAttribute("currency", formatter.currency())
        model.addAttribute("decimalSeparator", formatter.decimalSeparator())
        val base = MandateContractRules.base(mandate)
        model.addAttribute("commissionBase", base)
        model.addAttribute("commissionBaseLabel", base?.let { formatter.compactMoney(it) })
        model.addAttribute(
            "commissionEstimate",
            MandateContractRules.estimate(form.commissionRate, base)?.let { formatter.compactMoney(it) },
        )
        return VIEW
    }

    /** The customer's address for the hint: the contract's mandator, else the customer's; null when unknown. */
    private fun email(contract: Contract?, customer: Customer?): String? =
        contract?.parties
            ?.firstOrNull { party -> party.role == ContractPartyRole.MANDATOR }
            ?.legalEmail
            ?.takeIf { it.isNotBlank() }
            ?: customer?.party?.email?.takeIf { it.isNotBlank() }

    private fun customer(mandate: Mandate): Customer? =
        lookup("customer ${mandate.customerId} of mandate ${mandate.id}") { customerClient.get(mandate.customerId) }

    /** The customer's full name, as the mandate page names it; null when unknown or blank. */
    private fun name(customer: Customer?): String? =
        customer
            ?.let { listOf(it.party.firstName, it.party.lastName).filter { name -> name.isNotBlank() }.joinToString(" ") }
            ?.ifBlank { null }

    private fun contract(mandate: Mandate): Contract? {
        val id = mandate.contractId ?: return null
        return lookup("contract $id of mandate ${mandate.id}") { contractClient.get(id) }
    }

    /** The mandate, null when it can't be had. */
    private fun load(id: Long): Mandate? =
        lookup("mandate $id") { mandateClient.get(id) }

    private fun act(id: Long, outcome: String, redirect: RedirectAttributes, call: () -> Unit): String {
        val result =
            try {
                call()
                outcome
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Mandate $id not $outcome: ${ex.statusCode}")
                when {
                    errorCode(ex) == ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT -> MandateController.EMAIL_CONFLICT
                    ex.statusCode.value() in CHANGED_STATUSES -> MandateController.CHANGED
                    else -> MandateController.FAILED
                }
            } catch (ex: RestClientException) {
                LOGGER.error("Mandate $id not $outcome", ex)
                MandateController.FAILED
            }
        redirect.addFlashAttribute(MandateController.OUTCOME, result)
        // The mandate moved on: its own page says where it stands. Anything else is shown where the agent sent from.
        return if (result == MandateController.CHANGED) back(id) else "redirect:/mandates/$id/contract"
    }

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }

    private fun back(id: Long): String = "redirect:/mandates/$id"

    private fun <T> lookup(what: String, call: () -> T?): T? =
        try {
            call()
        } catch (ex: RestClientException) {
            LOGGER.warn("No $what: ${ex.message}")
            null
        }
}
