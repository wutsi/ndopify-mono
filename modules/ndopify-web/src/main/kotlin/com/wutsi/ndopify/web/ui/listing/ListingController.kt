package com.wutsi.ndopify.web.ui.listing

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.web.client.ndopify.NdListingClient
import com.wutsi.ndopify.web.client.ndopify.NdLocationClient
import com.wutsi.ndopify.web.client.ndopify.NdMandateClient
import com.wutsi.ndopify.web.core.client.Parallel
import com.wutsi.ndopify.web.core.service.FormGuard
import com.wutsi.ndopify.web.core.service.TenantFormatter
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import org.springframework.web.servlet.view.RedirectView
import java.time.Clock
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException

/**
 * A listing's public page, at its `url` (`/<city>/<neighborhood>/listing/<id>/<slug>`, see ndopify-server's
 * `ListingPublisherService`). Any other path to the same id (an old slug, a hand-typed link) is redirected there for
 * good (301), so the page has one address. ndopify-server returns a PUBLISHED, SOLD or RENTED listing without a token:
 * any other is a 404 ([com.wutsi.ndopify.web.ui.layout.HttpClientErrorHandler]). A page view reads the listing once
 * and fetches its images alongside that read, then the location names.
 *
 * Its "Contacter l'agent" form posts the visitor's contact and moving period to [interest], which creates a
 * SEARCH mandate seeded from the listing (`NdMandateClient.create`, `originListingId`) — or, when the visitor's e-mail
 * already has a search of that city and type, lets ndopify-server record the interest as an accepted match — and answers
 * on the page itself: `?interest=done#visit` when the address must first be confirmed (the flash carries the masked
 * address and the server's confirmation window), `?interest=sent#visit` when the mandate was sent directly. The
 * hidden checks (a honeypot, and a minimum fill time measured from the page's render time), the form's validation and
 * the rate cap are the server's business too: a filled honeypot, a submission under [FormGuard.MIN_FILL_MILLIS] or a
 * 409 `MANDATE_RATE_LIMITED` shows the waiting confirmation, nothing created. The "Poser une question" drawer is still
 * the prototype's: nothing handles it.
 *
 * The tenant is the one [com.wutsi.ndopify.web.ui.layout.TenantAdvice] put in the model, read from there rather than
 * taken as a `@ModelAttribute` parameter, which request parameters could bind.
 */
@Controller
class ListingController(
    private val listingClient: NdListingClient,
    private val locationClient: NdLocationClient,
    private val mandateClient: NdMandateClient,
    private val clock: Clock,
    private val parallel: Parallel,
) {
    companion object {
        const val VIEW = "listing"

        private const val INVALID_EMAIL = "Cette adresse email n'est pas valide."
    }

    @GetMapping(
        "/{city}/listing/{id}",
        "/{city}/listing/{id}/{slug}",
        "/{city}/{neighborhood}/listing/{id}",
        "/{city}/{neighborhood}/listing/{id}/{slug}",
    )
    fun index(@PathVariable id: Long, request: HttpServletRequest, model: Model): Any {
        val images = parallel.async { listingClient.images(id) }
        val listing = listingClient.get(id)
        val url = listing.url
        if (url != null && url != request.requestURI) {
            return RedirectView(url).apply {
                setStatusCode(HttpStatus.MOVED_PERMANENTLY)
                setExposeModelAttributes(false)
            }
        }

        return page(
            id = id,
            listing = listing,
            images = images,
            model = model,
            form = ListingInterestForm(),
            errors = emptyMap(),
            done = request.getParameter("interest") == "done",
            sent = request.getParameter("interest") == "sent",
        )
    }

    /**
     * The "Contacter l'agent" form: reads the listing once, then creates the visitor's SEARCH mandate seeded from it,
     * or attaches the interest to the search it already has (ndopify-server then records an accepted match), and shows
     * the confirmation. A mandate waiting for the visitor's e-mail confirmation redirects to the waiting state
     * (`?interest=done#visit`, whose flash carries the masked address and the server's confirmation window); one sent
     * directly redirects to the sent state (`?interest=sent#visit`) with the same masked address. A filled honeypot, a
     * missing or too-recent start, or a rate-limited request (409 `MANDATE_RATE_LIMITED`) shows the waiting state too,
     * without anything created: the page never says which case it was. An invalid form or a 400 shows the page again,
     * its popup open, with the French messages and the typed values. A refused e-mail (400 `EMAIL_ADDRESS_INVALID`)
     * reopens the popup on its e-mail field; any other 400 keeps the global message. A missing moving period is worded
     * as a purchase horizon on a sale listing. Reading the listing before `create` means an unpublished listing is a
     * 404, with no mandate created.
     */
    @PostMapping("/listings/{id}/interest")
    fun interest(
        @PathVariable id: Long,
        @ModelAttribute form: ListingInterestForm,
        model: Model,
        redirect: RedirectAttributes,
    ): Any {
        val listing = listingClient.get(id)
        val startedAt = form.startedAt?.toLongOrNull()
        if (startedAt == null ||
            FormGuard.isHoneypotFilled(form.website) ||
            FormGuard.isTooFast(startedAt, clock.millis())
        ) {
            return confirmation(listing, sent = false, maskedEmail = null, ttlHours = null, redirect = redirect)
        }
        val errors = ListingInterestRules.validate(form).toMutableMap()
        if (errors["movingPeriod"] != null && listing.listingType == ListingType.SALE) {
            errors["movingPeriod"] = ListingInterestRules.movingPeriodError(sale = true)
        }
        if (errors.isNotEmpty()) {
            return page(
                id = id,
                listing = listing,
                images = null,
                model = model,
                form = form,
                errors = errors,
                done = false,
                sent = false,
            )
        }

        return try {
            val response = mandateClient.create(form.toRequest(id))
            confirmation(
                listing,
                sent = response.confirmationRequired != true,
                maskedEmail = response.maskedEmail,
                ttlHours = response.confirmationTtlHours,
                redirect = redirect,
            )
        } catch (ex: HttpClientErrorException.Conflict) {
            // Rate limited: same screen, nothing created
            confirmation(listing, sent = false, maskedEmail = null, ttlHours = null, redirect = redirect)
        } catch (ex: HttpClientErrorException.BadRequest) {
            val errors = if (errorCode(ex) == ErrorCode.EMAIL_ADDRESS_INVALID) {
                mapOf("email" to INVALID_EMAIL)
            } else {
                mapOf("global" to "Votre demande n'a pas pu être envoyée. Vérifiez vos informations.")
            }
            page(
                id = id,
                listing = listing,
                images = null,
                model = model,
                form = form,
                errors = errors,
                done = false,
                sent = false,
            )
        }
    }

    private fun page(
        id: Long,
        listing: Listing,
        images: CompletableFuture<List<ListingImage>>?,
        model: Model,
        form: ListingInterestForm,
        errors: Map<String, String>,
        done: Boolean,
        sent: Boolean,
    ): String {
        val imagesCall = images ?: parallel.async { listingClient.images(id) }
        val locationsCall = parallel.async {
            locationClient.search(listOfNotNull(listing.cityId, listing.neighborhoodId))
        }
        val tenant = model.getAttribute("tenant") as Tenant
        val formatter = TenantFormatter(tenant)
        model.addAttribute(
            "page",
            ListingPages.of(listing, imagesCall.await(), locationsCall.await(), tenant, formatter, formatter.today(clock)),
        )
        model.addAttribute("interestForm", form)
        model.addAttribute("errors", errors)
        model.addAttribute("done", done)
        model.addAttribute("sent", sent)
        // The page's render time: the form posts it back, and the controller measures the minimum fill time from it.
        model.addAttribute("startedAt", clock.millis().toString())
        // The flash the confirmation redirect set; null on a page rendered directly, so the template omits the deadline.
        model.addAttribute("confirmationTtlHours", model.getAttribute("interestConfirmationTtlHours"))
        return VIEW
    }

    /** A concurrent read's failure is surfaced as its cause, so `HttpClientErrorHandler` still maps the 404/401. */
    private fun <T> CompletableFuture<T>.await(): T =
        try {
            join()
        } catch (ex: CompletionException) {
            throw ex.cause ?: ex
        }

    private fun confirmation(
        listing: Listing,
        sent: Boolean,
        maskedEmail: String?,
        ttlHours: Int?,
        redirect: RedirectAttributes,
    ): RedirectView {
        if (!maskedEmail.isNullOrBlank()) {
            redirect.addFlashAttribute("interestMaskedEmail", maskedEmail)
        }
        if (ttlHours != null && ttlHours > 0) {
            redirect.addFlashAttribute("interestConfirmationTtlHours", ttlHours)
        }
        val outcome = if (sent) "sent" else "done"
        return RedirectView("${listing.url ?: "/"}?interest=$outcome#visit").apply {
            setStatusCode(HttpStatus.FOUND)
            setExposeModelAttributes(false)
        }
    }

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }
}
