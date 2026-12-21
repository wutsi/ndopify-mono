package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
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
 * The visit-fee page of one of the agent's mandates (`mandate/visit-fee.html`), reached from the mandate page's
 * *Frais de visite* "Modifier" link. The agent sets the per-visit fee paid to it at each visit (a whole amount >= 0, 0
 * = none, in the tenant's currency): a mandate condition, not a contract term, so the page never shows nor changes the
 * contract.
 *
 * `GET /mandates/{id}/visit-fee` pre-fills the form from the mandate's fee; a mandate that isn't ACTIVE redirects to
 * its page, and so does a LISTING mandate whose listing is published (the server would answer 409
 * `MANDATE_VISIT_FEE_LOCKED`), a failed listing read going back with [MandateController.CHANGED]. A SEARCH mandate
 * never locks. `POST` re-checks the status and the publication, validates the answer ([MandateVisitFeeRules]), posts
 * the fee to ndopify-server's own visit-fee action with the version the form carried (a stale page answers 409), and
 * comes back to the mandate page with [MandateController.VISIT_FEE_SAVED]. A mandate that is not ACTIVE, a published
 * listing, a failed listing read or a 403 / 404 / 409 (the mandate moved on) is [MandateController.CHANGED] — no write
 * is made when the page is already stale — anything else [MandateController.FAILED]. The form posts without any
 * script: the rules mirror ndopify-server's.
 */
@Controller
@RequestMapping("/mandates/{id}/visit-fee")
class MandateVisitFeeController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val listingPublication: ListingPublicationLookup,
    private val tenantContext: TenantContext,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MandateVisitFeeController::class.java)

        const val VIEW = "mandate/visit-fee"

        private val CHANGED_STATUSES = setOf(403, 404, 409)
    }

    @GetMapping
    fun show(@PathVariable id: String, model: Model, redirect: RedirectAttributes): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()

        val mandate = id.toLongOrNull()?.let { load(it) } ?: return "redirect:/"
        if (mandate.status !in MandateRules.ACTIVE) return back(mandate.id)
        when (listingPublication.published(mandate, agent.id)) {
            null -> {
                redirect.addFlashAttribute(MandateController.VISIT_FEE_OUTCOME, MandateController.CHANGED)
                return back(mandate.id)
            }
            true -> return back(mandate.id)
            false -> {}
        }
        val formatter = TenantFormatter(tenantContext.getTenant())
        return render(agent, mandate, MandateVisitFeeRules.prefill(mandate, formatter), emptyMap(), model)
    }

    @PostMapping
    fun save(
        @PathVariable id: Long,
        @ModelAttribute form: MandateVisitFeeForm,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()

        val mandate = load(id) ?: return "redirect:/"
        if (mandate.status !in MandateRules.ACTIVE) {
            redirect.addFlashAttribute(MandateController.VISIT_FEE_OUTCOME, MandateController.CHANGED)
            return back(id)
        }
        when (listingPublication.published(mandate, agent.id)) {
            null -> {
                redirect.addFlashAttribute(MandateController.VISIT_FEE_OUTCOME, MandateController.CHANGED)
                return back(id)
            }
            true -> {
                redirect.addFlashAttribute(MandateController.VISIT_FEE_OUTCOME, MandateController.CHANGED)
                return back(id)
            }
            false -> {}
        }
        val errors = MandateVisitFeeRules.errors(form)
        if (errors.isNotEmpty()) {
            return render(agent, mandate, form, errors, model)
        }
        return act(id, redirect) {
            mandateClient.updateVisitFee(
                id,
                MandateVisitFeeRules.request(form, tenantContext.getTenant().currencyCode),
            )
        }
    }

    private fun render(
        agent: Agent,
        mandate: Mandate,
        form: MandateVisitFeeForm,
        errors: Map<String, String>,
        model: Model,
    ): String {
        val formatter = TenantFormatter(tenantContext.getTenant())
        ProfileRules.header(agent, model)
        model.addAttribute("mandate", mandate)
        model.addAttribute("form", form)
        model.addAttribute("errors", errors)
        model.addAttribute("currency", formatter.currency())
        return VIEW
    }

    private fun act(id: Long, redirect: RedirectAttributes, call: () -> Unit): String {
        val outcome =
            try {
                call()
                MandateController.VISIT_FEE_SAVED
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Visit fee of mandate $id not saved: ${ex.statusCode}")
                if (ex.statusCode.value() in CHANGED_STATUSES) MandateController.CHANGED else MandateController.FAILED
            } catch (ex: RestClientException) {
                LOGGER.error("Visit fee of mandate $id not saved", ex)
                MandateController.FAILED
            }
        redirect.addFlashAttribute(MandateController.VISIT_FEE_OUTCOME, outcome)
        return back(id)
    }

    /** The mandate, null when it can't be had. */
    private fun load(id: Long): Mandate? =
        try {
            mandateClient.get(id)
        } catch (ex: RestClientException) {
            LOGGER.warn("No mandate $id: ${ex.message}")
            null
        }

    private fun back(id: Long): String = "redirect:/mandates/$id"
}
