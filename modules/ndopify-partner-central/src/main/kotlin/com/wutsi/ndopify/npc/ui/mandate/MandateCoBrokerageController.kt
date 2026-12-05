package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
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
 * The co-brokerage page of one of the agent's LISTING mandates (`mandate/co-brokerage.html`), reached from the
 * mandate page's *Modifier*. The agent sets the share of its own commission a co-broking agent earns (a whole number 0..50, 50 by
 * default): a mandate condition, not a contract term, so the page never shows nor changes the contract.
 *
 * `GET /mandates/{id}/co-brokerage` pre-fills the form from the mandate's offer and repeats that offer above the field
 * (#440); a mandate that isn't ACTIVE redirects to its page, and so does a LISTING mandate whose listing is published
 * (the server would answer 409 `MANDATE_CO_BROKERAGE_LOCKED`), a failed listing read going back with
 * [MandateController.CHANGED]. `POST` validates the answer ([MandateCoBrokerageRules]), then posts the share to
 * ndopify-server's own co-brokerage action — never the mandate's update, which would cancel a contract out for
 * signature — and comes back to the mandate page with [MandateController.CO_BROKERAGE_SAVED]; a 403 / 404 / 409 (the
 * mandate moved on) is [MandateController.CHANGED], anything else [MandateController.FAILED].
 *
 * Only a LISTING mandate has a share to set: a SEARCH mandate's share is never consumed (#525), so its direct `GET` and
 * `POST` go back to its mandate page first, with no flash, no read of the offer and no write (the server would answer
 * 400 `MANDATE_NOT_LISTING`).
 *
 * The form posts without any script: the rules mirror ndopify-server's.
 */
@Controller
@RequestMapping("/mandates/{id}/co-brokerage")
class MandateCoBrokerageController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val listingClient: NdListingClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MandateCoBrokerageController::class.java)

        const val VIEW = "mandate/co-brokerage"

        private val CHANGED_STATUSES = setOf(403, 404, 409)
    }

    @GetMapping
    fun show(@PathVariable id: String, model: Model, redirect: RedirectAttributes): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()

        val mandate = id.toLongOrNull()?.let { load(it) } ?: return "redirect:/"
        if (mandate.mandateType != MandateType.LISTING) return back(mandate.id)
        if (mandate.status !in MandateRules.ACTIVE) {
            return "redirect:/mandates/${mandate.id}"
        }
        when (published(mandate, agent)) {
            null -> {
                redirect.addFlashAttribute(MandateController.CO_BROKERAGE_OUTCOME, MandateController.CHANGED)
                return back(mandate.id)
            }
            true -> return back(mandate.id)
            false -> {}
        }
        val offer = lookup("co-brokerage of mandate ${mandate.id}") { mandateClient.coBrokerage(mandate.id) }
        if (offer == null) {
            LOGGER.warn("Co-brokerage of mandate ${mandate.id} not readable")
            redirect.addFlashAttribute(MandateController.CO_BROKERAGE_OUTCOME, MandateController.FAILED)
            return back(mandate.id)
        }
        return render(agent, mandate, MandateCoBrokerageRules.prefill(offer), emptyMap(), offer, model)
    }

    @PostMapping
    fun save(
        @PathVariable id: Long,
        @ModelAttribute form: MandateCoBrokerageForm,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()

        val mandate = load(id) ?: return "redirect:/"
        if (mandate.mandateType != MandateType.LISTING) return back(id)
        val errors = MandateCoBrokerageRules.errors(form)
        if (errors.isNotEmpty()) {
            if (mandate.status !in MandateRules.ACTIVE) {
                redirect.addFlashAttribute(MandateController.CO_BROKERAGE_OUTCOME, MandateController.CHANGED)
                return back(id)
            }
            // Secondary: a failed read only leaves the current-offer panel out of the re-rendered form.
            val offer = lookup("co-brokerage of mandate $id") { mandateClient.coBrokerage(id) }
            return render(agent, mandate, form, errors, offer, model)
        }
        if (mandate.status !in MandateRules.ACTIVE) {
            redirect.addFlashAttribute(MandateController.CO_BROKERAGE_OUTCOME, MandateController.CHANGED)
            return back(id)
        }
        return act(id, redirect) {
            mandateClient.updateCoBrokerage(id, MandateCoBrokerageRules.request(form, mandate.version))
        }
    }

    private fun render(
        agent: Agent,
        mandate: Mandate,
        form: MandateCoBrokerageForm,
        errors: Map<String, String>,
        offer: CoBrokerage?,
        model: Model,
    ): String {
        val formatter = TenantFormatter(tenantContext.getTenant())
        ProfileRules.header(agent, model)
        model.addAttribute("mandate", mandate)
        model.addAttribute("form", form)
        model.addAttribute("errors", errors)
        model.addAttribute("sale", mandate.listingType == ListingType.SALE)
        model.addAttribute("offer", offer)
        model.addAttribute("parts", offer?.let { CoBrokerageLabels.parts(it, formatter) })
        model.addAttribute("currency", formatter.currency())
        model.addAttribute("decimalSeparator", formatter.decimalSeparator())
        return VIEW
    }

    private fun act(id: Long, redirect: RedirectAttributes, call: () -> Unit): String {
        val outcome =
            try {
                call()
                MandateController.CO_BROKERAGE_SAVED
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Co-brokerage of mandate $id not saved: ${ex.statusCode}")
                if (ex.statusCode.value() in CHANGED_STATUSES) MandateController.CHANGED else MandateController.FAILED
            } catch (ex: RestClientException) {
                LOGGER.error("Co-brokerage of mandate $id not saved", ex)
                MandateController.FAILED
            }
        redirect.addFlashAttribute(MandateController.CO_BROKERAGE_OUTCOME, outcome)
        return back(id)
    }

    /** The mandate, null when it can't be had. */
    private fun load(id: Long): Mandate? =
        lookup("mandate $id") { mandateClient.get(id) }

    /**
     * Whether the mandate's listing is published: false without a listing (a SEARCH mandate, defensively: it never gets
     * here), null when the read failed — the server would then refuse the write, so the page goes back instead of rendering a form.
     */
    private fun published(mandate: Mandate, agent: Agent): Boolean? {
        if (mandate.mandateType != MandateType.LISTING) return false
        val id = try {
            listingClient.findIdByMandate(mandate.id, agent.id)
        } catch (ex: RestClientException) {
            LOGGER.warn("No listing of mandate ${mandate.id}: ${ex.message}")
            return null
        } ?: return false
        val listing = try {
            listingClient.get(id)
        } catch (ex: RestClientException) {
            LOGGER.warn("No listing $id of mandate ${mandate.id}: ${ex.message}")
            return null
        }
        return listing.publishedAt != null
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
