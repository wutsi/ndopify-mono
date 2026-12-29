package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.npc.client.ndopify.NdLeaseAgreementClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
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
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.mvc.support.RedirectAttributes

/**
 * The listing Agent's Lease agreement pages on a rental listing mandate Under offer: the create and edit form
 * (`GET /mandates/{id}/lease-agreement/new`, `GET .../{leaseId}/edit`, one of which posts to `POST
 * /mandates/{id}/lease-agreement` or `POST .../{leaseId}`), the agreement page (`GET .../{leaseId}`, whose `?cancel=1`
 * opens the cancellation confirmation while the agreement is cancellable), its send or resend (`POST
 * .../{leaseId}/send`) and its cancellation (`POST .../{leaseId}/cancel`).
 *
 * The form is prefilled from ndopify-server's source facts and the agreement's saved values; local answers are checked
 * by [LeaseAgreementRules] before any write, and the server re-checks them. Saving creates or updates the agreement
 * and redirects to its page with the `saved` or `updated` flash. Sending a complete draft (or resending an awaiting
 * agreement before the first signature) redirects with `sent` or `resent`; an incomplete agreement, or the server's
 * 400 naming a missing field, re-reads the mandate and the lease source and re-renders the edit form with each
 * missing field's error, never calling send twice; a locked agreement's edit form lands on its agreement page; a send
 * refused with 403/404/409 flashes the mandate page's *changed* warning; a 5xx or network failure redirects to the
 * agreement page with the failure flash. Cancelling an unsigned agreement redirects to its page with the `cancelled`
 * flash; an agreement that is no longer cancellable redirects there with `changed` and no call is made; a refusal
 * (403/404/409) flashes the mandate page's *changed* warning and a 5xx or network failure redirects to the agreement
 * page with the failure flash. A stale edit (`CONTRACT_VERSION_CONFLICT`) re-reads the agreement and re-renders the
 * Agent's answers with the warning and the newer version. Unreadable pages render the denied view (403/409/400), the
 * unknown view (404) or the unavailable view (5xx/network), never a blank page. Only the server's status and error
 * code are logged, never a value: proof of identity numbers and contact details are personal data.
 */
@Controller
@RequestMapping("/mandates/{id}/lease-agreement")
class LeaseAgreementController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val leaseClient: NdLeaseAgreementClient,
    locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(LeaseAgreementController::class.java)

        const val VIEW_FORM = "mandate/lease-agreement-form"
        const val VIEW_AGREEMENT = "mandate/lease-agreement"

        /** The agreement page's flashes: created, edited, sent, resent, cancelled, stale or failed. */
        const val SAVED = LeaseAgreementOutcomes.SAVED
        const val UPDATED = LeaseAgreementOutcomes.UPDATED
        const val SENT = LeaseAgreementOutcomes.SENT
        const val RESENT = LeaseAgreementOutcomes.RESENT
        const val CANCELLED = LeaseAgreementOutcomes.CANCELLED
        const val CHANGED = LeaseAgreementOutcomes.CHANGED
        const val ERROR = LeaseAgreementOutcomes.ERROR

        const val DENIED = "denied"
        const val UNKNOWN = "unknown"
        const val UNAVAILABLE = "unavailable"

        const val SAVE_FAILED = "Enregistrement impossible pour le moment. Réessayez dans quelques instants."
        const val VERSION_CONFLICT =
            "Ce contrat de bail a été modifié entre-temps. Vos réponses sont conservées : vérifiez-les, puis enregistrez à nouveau."

        private const val PAGE_TITLE = "Contrat de bail — Ndopify Partner Central"
        private val CHANGED_STATUSES = setOf(403, 404, 409)
    }

    private val sector = SectorValidator(locationClient, tenantContext)

    @GetMapping("/new")
    fun form(@PathVariable id: String, model: Model): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            val mandate = mandateClient.get(mandateId)
            val response = leaseClient.getForMandate(mandateId)
            val contract = response.contract
            if (contract != null) {
                "redirect:/mandates/$mandateId/lease-agreement/${contract.id}"
            } else {
                renderForm(
                    mandate,
                    response.source,
                    LeaseAgreementRules.form(null),
                    emptyMap(),
                    null,
                    "warning",
                    null,
                    model,
                )
            }
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Lease agreement form of mandate $mandateId not read: ${ex.statusCode} ${errorCode(ex)}")
            if (isDenied(ex)) error(model, VIEW_FORM, DENIED) else error(model, VIEW_FORM, UNAVAILABLE)
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement form of mandate $mandateId not read", ex)
            error(model, VIEW_FORM, UNAVAILABLE)
        }
    }

    @PostMapping
    fun create(
        @PathVariable id: String,
        @ModelAttribute form: LeaseAgreementForm,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        val mandateId = id.toLongOrNull() ?: return "redirect:/"

        val errors = LeaseAgreementRules.errors(form)
        if (errors.isNotEmpty()) {
            return formErrorRendering(mandateId, null, form, errors, null, "warning", model, redirect)
        }
        return try {
            val leaseId = leaseClient.create(mandateId, LeaseAgreementRules.createRequest(form))
            redirect.addFlashAttribute(SAVED, true)
            "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Lease agreement not created for mandate $mandateId: ${ex.statusCode} ${errorCode(ex)}")
            if (ex.statusCode.value() in CHANGED_STATUSES) {
                changed(mandateId, redirect)
            } else {
                formErrorRendering(mandateId, null, form, emptyMap(), SAVE_FAILED, "error", model, redirect)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement not created for mandate $mandateId", ex)
            formErrorRendering(mandateId, null, form, emptyMap(), SAVE_FAILED, "error", model, redirect)
        }
    }

    @GetMapping("/{leaseId}/edit")
    fun edit(@PathVariable id: String, @PathVariable leaseId: String, model: Model): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        if (id.toLongOrNull() == null || leaseId.isBlank()) return "redirect:/"
        return try {
            val response = leaseClient.get(leaseId)
            val contract = response.contract
            val mandateId = contract?.mandateId
            if (contract == null || mandateId == null) {
                error(model, VIEW_FORM, UNKNOWN)
            } else if (!LeaseAgreementRules.editable(contract)) {
                "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
            } else {
                val mandate = mandateClient.get(mandateId)
                renderForm(
                    mandate,
                    response.source,
                    LeaseAgreementRules.form(contract),
                    emptyMap(),
                    null,
                    "warning",
                    leaseId,
                    model,
                )
            }
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Lease agreement $leaseId not read: ${ex.statusCode} ${errorCode(ex)}")
            agreementOrFormError(ex, VIEW_FORM, model)
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement $leaseId not read", ex)
            error(model, VIEW_FORM, UNAVAILABLE)
        }
    }

    @PostMapping("/{leaseId}")
    fun update(
        @PathVariable id: String,
        @PathVariable leaseId: String,
        @ModelAttribute form: LeaseAgreementForm,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        if (leaseId.isBlank()) return "redirect:/"

        val errors = LeaseAgreementRules.errors(form)
        if (errors.isNotEmpty()) {
            return formErrorRendering(mandateId, leaseId, form, errors, null, "warning", model, redirect)
        }
        return try {
            leaseClient.update(leaseId, LeaseAgreementRules.updateRequest(form))
            redirect.addFlashAttribute(UPDATED, true)
            "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
        } catch (ex: HttpClientErrorException) {
            val code = errorCode(ex)
            LOGGER.warn("Lease agreement $leaseId not updated: ${ex.statusCode} $code")
            when {
                code == ErrorCode.CONTRACT_VERSION_CONFLICT ->
                    versionConflict(mandateId, leaseId, form, model, redirect)
                ex.statusCode.value() in CHANGED_STATUSES -> changed(mandateId, redirect)
                else -> formErrorRendering(
                    mandateId,
                    leaseId,
                    form,
                    emptyMap(),
                    SAVE_FAILED,
                    "error",
                    model,
                    redirect,
                )
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement $leaseId not updated", ex)
            formErrorRendering(mandateId, leaseId, form, emptyMap(), SAVE_FAILED, "error", model, redirect)
        }
    }

    @PostMapping("/{leaseId}/send")
    fun send(
        @PathVariable id: String,
        @PathVariable leaseId: String,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        if (leaseId.isBlank()) return "redirect:/"

        var contract: Contract? = null
        return try {
            val response = leaseClient.get(leaseId)
            contract = response.contract
            val current = contract
            if (current == null) {
                changed(mandateId, redirect)
            } else if (!LeaseAgreementRules.editable(current)) {
                redirect.addFlashAttribute(CHANGED, true)
                "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
            } else {
                val missing = LeaseAgreementRules.missing(current.leaseAgreement)
                if (missing.isNotEmpty()) {
                    formErrorRendering(
                        mandateId,
                        leaseId,
                        LeaseAgreementRules.form(current),
                        missing,
                        null,
                        "warning",
                        model,
                        redirect,
                    )
                } else {
                    leaseClient.send(leaseId)
                    val outcome = if (current.status == ContractStatus.DRAFT) SENT else RESENT
                    redirect.addFlashAttribute(outcome, true)
                    "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
                }
            }
        } catch (ex: HttpClientErrorException) {
            val code = errorCode(ex)
            LOGGER.warn("Lease agreement $leaseId not sent: ${ex.statusCode} $code")
            val field = if (code == ErrorCode.HTTP_INVALID_PARAMETER) errorParameter(ex) else null
            val message = LeaseAgreementRules.missingError(field)
            when {
                field != null && message != null && contract != null -> formErrorRendering(
                    mandateId,
                    leaseId,
                    LeaseAgreementRules.form(contract),
                    mapOf(field to message),
                    null,
                    "warning",
                    model,
                    redirect,
                )

                ex.statusCode.value() in CHANGED_STATUSES -> changed(mandateId, redirect)
                else -> {
                    redirect.addFlashAttribute(ERROR, true)
                    "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
                }
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement $leaseId not sent", ex)
            redirect.addFlashAttribute(ERROR, true)
            "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
        }
    }

    @PostMapping("/{leaseId}/cancel")
    fun cancel(
        @PathVariable id: String,
        @PathVariable leaseId: String,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        if (leaseId.isBlank()) return "redirect:/"

        return try {
            val response = leaseClient.get(leaseId)
            val contract = response.contract
            if (contract == null) {
                changed(mandateId, redirect)
            } else if (!LeaseAgreementRules.cancellable(contract)) {
                redirect.addFlashAttribute(CHANGED, true)
                "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
            } else {
                leaseClient.cancel(leaseId)
                redirect.addFlashAttribute(CANCELLED, true)
                "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
            }
        } catch (ex: HttpClientErrorException) {
            val code = errorCode(ex)
            LOGGER.warn("Lease agreement $leaseId not cancelled: ${ex.statusCode} $code")
            if (ex.statusCode.value() in CHANGED_STATUSES) {
                changed(mandateId, redirect)
            } else {
                redirect.addFlashAttribute(ERROR, true)
                "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement $leaseId not cancelled", ex)
            redirect.addFlashAttribute(ERROR, true)
            "redirect:/mandates/$mandateId/lease-agreement/$leaseId"
        }
    }

    @GetMapping("/{leaseId}")
    fun show(
        @PathVariable id: String,
        @PathVariable leaseId: String,
        @RequestParam(name = "cancel", required = false) cancel: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)
        if (id.toLongOrNull() == null || leaseId.isBlank()) return "redirect:/"
        return try {
            val response = leaseClient.get(leaseId)
            val contract = response.contract
            val mandateId = contract?.mandateId
            if (contract == null || mandateId == null) {
                error(model, VIEW_AGREEMENT, UNKNOWN)
            } else {
                val mandate = mandateClient.get(mandateId)
                val outcome = LeaseAgreementOutcomes.OUTCOMES.firstOrNull { key ->
                    model.containsAttribute(key) && model.getAttribute(key) == true
                }
                val view = LeaseAgreementViews.agreementView(
                    mandate,
                    contract,
                    response.source,
                    locations(mandate),
                    formatter(),
                    outcome,
                    cancel,
                )
                if (view.panel == LeaseAgreementViews.PANEL_UNAVAILABLE) {
                    error(model, VIEW_AGREEMENT, UNAVAILABLE)
                } else {
                    model.addAttribute("pageTitle", PAGE_TITLE)
                    model.addAttribute("view", view)
                    model.addAttribute("denied", false)
                    model.addAttribute("unknown", false)
                    model.addAttribute("unavailable", false)
                    VIEW_AGREEMENT
                }
            }
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Lease agreement $leaseId not read: ${ex.statusCode} ${errorCode(ex)}")
            agreementOrFormError(ex, VIEW_AGREEMENT, model)
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement $leaseId not read", ex)
            error(model, VIEW_AGREEMENT, UNAVAILABLE)
        }
    }

    private fun versionConflict(
        mandateId: Long,
        leaseId: String,
        form: LeaseAgreementForm,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val fresh = try {
            leaseClient.get(leaseId)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Lease agreement $leaseId not re-read: ${ex.statusCode} ${errorCode(ex)}")
            return if (ex.statusCode.value() in CHANGED_STATUSES) {
                changed(mandateId, redirect)
            } else {
                error(model, VIEW_FORM, UNAVAILABLE)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Lease agreement $leaseId not re-read", ex)
            return error(model, VIEW_FORM, UNAVAILABLE)
        }
        val contract = fresh.contract
        val freshMandateId = contract?.mandateId
        if (contract == null || freshMandateId == null) return changed(mandateId, redirect)
        return try {
            val mandate = mandateClient.get(freshMandateId)
            renderForm(
                mandate,
                fresh.source,
                form.copy(version = contract.version.toString()),
                emptyMap(),
                VERSION_CONFLICT,
                "warning",
                leaseId,
                model,
            )
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Mandate $freshMandateId not read: ${ex.statusCode} ${errorCode(ex)}")
            if (ex.statusCode.value() in CHANGED_STATUSES) {
                changed(mandateId, redirect)
            } else {
                error(model, VIEW_FORM, UNAVAILABLE)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Mandate $freshMandateId not read", ex)
            error(model, VIEW_FORM, UNAVAILABLE)
        }
    }

    private fun formErrorRendering(
        mandateId: Long,
        leaseId: String?,
        form: LeaseAgreementForm,
        errors: Map<String, String>,
        formError: String?,
        formErrorStyle: String,
        model: Model,
        redirect: RedirectAttributes,
    ): String = try {
        if (leaseId == null) {
            val mandate = mandateClient.get(mandateId)
            val response = leaseClient.getForMandate(mandateId)
            renderForm(mandate, response.source, form, errors, formError, formErrorStyle, null, model)
        } else {
            val response = leaseClient.get(leaseId)
            val contract = response.contract
            val contractMandateId = contract?.mandateId
            if (contract == null || contractMandateId == null) {
                changed(mandateId, redirect)
            } else {
                val mandate = mandateClient.get(contractMandateId)
                renderForm(mandate, response.source, form, errors, formError, formErrorStyle, leaseId, model)
            }
        }
    } catch (ex: HttpClientErrorException) {
        LOGGER.warn("Lease agreement form of mandate $mandateId not read: ${ex.statusCode} ${errorCode(ex)}")
        if (ex.statusCode.value() in CHANGED_STATUSES) {
            changed(mandateId, redirect)
        } else {
            error(model, VIEW_FORM, if (isDenied(ex)) DENIED else UNAVAILABLE)
        }
    } catch (ex: RestClientException) {
        LOGGER.error("Lease agreement form of mandate $mandateId not read", ex)
        error(model, VIEW_FORM, UNAVAILABLE)
    }

    private fun renderForm(
        mandate: Mandate,
        source: LeaseAgreementSource,
        form: LeaseAgreementForm,
        errors: Map<String, String>,
        formError: String?,
        formErrorStyle: String,
        leaseId: String?,
        model: Model,
    ): String {
        val view = LeaseAgreementViews.formView(
            mandate,
            source,
            form,
            errors,
            formError,
            formErrorStyle,
            leaseId,
            locations(mandate),
            formatter(),
        )
        model.addAttribute("pageTitle", "${view.title} — Ndopify Partner Central")
        model.addAttribute("view", view)
        model.addAttribute("denied", false)
        model.addAttribute("unknown", false)
        model.addAttribute("unavailable", false)
        return VIEW_FORM
    }

    private fun agreementOrFormError(ex: HttpClientErrorException, view: String, model: Model): String =
        when {
            ex.statusCode.value() == 404 -> error(model, view, UNKNOWN)
            isDenied(ex) -> error(model, view, DENIED)
            else -> error(model, view, UNAVAILABLE)
        }

    private fun isDenied(ex: HttpClientErrorException): Boolean =
        ex.statusCode.value() == 400 || ex.statusCode.value() in CHANGED_STATUSES

    private fun error(model: Model, view: String, state: String): String {
        model.addAttribute("pageTitle", PAGE_TITLE)
        model.addAttribute("denied", state == DENIED)
        model.addAttribute("unknown", state == UNKNOWN)
        model.addAttribute("unavailable", state == UNAVAILABLE)
        return view
    }

    private fun changed(mandateId: Long, redirect: RedirectAttributes): String {
        redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.CHANGED)
        return "redirect:/mandates/$mandateId"
    }

    private fun locations(mandate: Mandate): Map<Long, Location> =
        try {
            sector.locations(listOf(mandate.cityId) + mandate.neighborhoodIds)
        } catch (ex: RestClientException) {
            LOGGER.warn("No location names of mandate ${mandate.id}: ${ex.message}")
            emptyMap()
        }

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())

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
}
