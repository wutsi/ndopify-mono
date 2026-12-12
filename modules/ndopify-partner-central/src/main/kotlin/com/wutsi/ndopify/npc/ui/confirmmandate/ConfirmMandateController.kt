package com.wutsi.ndopify.npc.ui.confirmmandate

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.view.RedirectView

/**
 * The public page a mandate's confirmation e-mail opens. A user-initiated navigation of the link confirms the address
 * with no further click and redirects to the token-free `/confirm-mandate?done=1`; every other client (a prefetcher,
 * a HEAD, one without `Sec-Fetch-*` headers) gets the recap and a real form POST ([ConfirmMandateRules]). The six states
 * are the prototype's, and the page works without JavaScript; the redirect is 303 so a reload cannot replay the token.
 */
@Controller
@RequestMapping("/confirm-mandate")
class ConfirmMandateController(
    private val client: NdMandateClient,
    private val tenantContext: TenantContext,
) {
    companion object {
        const val VIEW = "confirm-mandate"

        const val STATE_READY = "ready"
        const val STATE_SUCCESS = "success"
        const val STATE_EXPIRED = "expired"
        const val STATE_ALREADY_CONFIRMED = "already-confirmed"
        const val STATE_INVALID = "invalid"
        const val STATE_UNAVAILABLE = "unavailable"

        private const val SUCCESS_URL = "/confirm-mandate?done=1"
        private const val REBOOK_SEARCH = "/find-property"
        private const val REBOOK_LISTING = "/offer-property"
    }

    /** The current tenant, for the page's header and its formatted recap. */
    @ModelAttribute("tenant")
    fun tenant(): Tenant = tenantContext.getTenant()

    /**
     * `done=1` renders the success state without any call. Otherwise the token names the link: a navigation consumes
     * it and redirects; a lookup renders the state it resolves to without consuming it.
     */
    @GetMapping
    fun show(
        @RequestParam(name = "token", required = false) token: String?,
        @RequestParam(name = "done", required = false) done: String?,
        request: HttpServletRequest,
        model: Model,
    ): Any {
        if (done != null) {
            return state(STATE_SUCCESS, model)
        }
        if (token.isNullOrBlank()) {
            return state(STATE_INVALID, model)
        }
        if (
            ConfirmMandateRules.isUserNavigation(
                method = request.method,
                purpose = request.getHeader("Purpose"),
                secPurpose = request.getHeader("Sec-Purpose"),
                secFetchMode = request.getHeader("Sec-Fetch-Mode"),
                secFetchUser = request.getHeader("Sec-Fetch-User"),
            )
        ) {
            return confirmLink(token, model)
        }
        return try {
            val confirmation = client.confirmation(token)
            state(stateOf(confirmation.state), model, confirmation, token)
        } catch (ex: RestClientException) {
            failure(ex, token, model)
        }
    }

    /** The ready fallback's real form: it consumes the token, then redirects exactly as a navigation does. */
    @PostMapping
    fun confirm(
        @RequestParam(name = "token", required = false) token: String?,
        model: Model,
    ): Any {
        if (token.isNullOrBlank()) {
            return state(STATE_INVALID, model)
        }
        return confirmLink(token, model)
    }

    private fun confirmLink(token: String, model: Model): Any = try {
        client.confirm(token)
        RedirectView(SUCCESS_URL).apply { setStatusCode(HttpStatus.SEE_OTHER) }
    } catch (ex: RestClientException) {
        failure(ex, token, model)
    }

    private fun failure(ex: RestClientException, token: String?, model: Model): String {
        val state = if (ex is HttpClientErrorException) {
            val code = errorCode(ex)
            when {
                code == ErrorCode.MANDATE_ALREADY_CONFIRMED -> STATE_ALREADY_CONFIRMED
                code == ErrorCode.MANDATE_CONFIRMATION_EXPIRED -> STATE_EXPIRED
                code == ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND -> STATE_INVALID
                ex.statusCode.value() == HttpStatus.NOT_FOUND.value() -> STATE_INVALID
                else -> STATE_UNAVAILABLE
            }
        } else {
            STATE_UNAVAILABLE
        }
        return state(state, model, token = token)
    }

    private fun state(
        state: String,
        model: Model,
        confirmation: MandateConfirmation? = null,
        token: String? = null,
    ): String {
        model.addAttribute("state", state)
        model.addAttribute("token", token)
        model.addAttribute("rebookUrl", rebookUrl(confirmation))
        if (confirmation != null) {
            model.addAttribute("confirmation", confirmation)
            model.addAttribute("requestLabel", requestLabel(confirmation))
            model.addAttribute("amountTerm", MandateLabels.amountTerm(
                owner = confirmation.mandateType == MandateType.LISTING,
                listingType = confirmation.listingType,
            ))
            model.addAttribute("amount", amount(confirmation))
        }
        return VIEW
    }

    private fun stateOf(state: MandateConfirmationState): String = when (state) {
        MandateConfirmationState.READY -> STATE_READY
        MandateConfirmationState.EXPIRED -> STATE_EXPIRED
        MandateConfirmationState.ALREADY_CONFIRMED -> STATE_ALREADY_CONFIRMED
        else -> STATE_INVALID
    }

    private fun requestLabel(confirmation: MandateConfirmation): String {
        val owner = confirmation.mandateType == MandateType.LISTING
        val sale = FindPropertyRules.isSale(confirmation.listingType)
        val kind = when {
            owner && sale -> "Bien à vendre"
            owner -> "Bien à louer"
            sale -> "Recherche d'un bien à acheter"
            else -> "Recherche d'un logement à louer"
        }
        val place = listOfNotNull(confirmation.neighborhoodName, confirmation.cityName)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        return if (place.isEmpty()) kind else "$kind · $place"
    }

    private fun amount(confirmation: MandateConfirmation): String {
        val price = MandateLabels.price(confirmation.price, TenantFormatter(tenantContext.getTenant()))
        return if (confirmation.mandateType == MandateType.LISTING) price else "Jusqu'à $price"
    }

    private fun rebookUrl(confirmation: MandateConfirmation?): String =
        if (confirmation?.mandateType == MandateType.LISTING) REBOOK_LISTING else REBOOK_SEARCH

    private fun errorCode(ex: HttpClientErrorException): String? = try {
        ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
    } catch (ignored: Exception) {
        null
    }
}
