package com.wutsi.ndopify.npc.ui.offerproperty

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.ui.common.FormGuardForm
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.findproperty.SubmittedMandate
import com.wutsi.ndopify.npc.ui.join.JoinRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.listing.RentalTerms
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.login.LoginController
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.Nationalities
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.web.core.service.FormGuard
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import jakarta.servlet.http.HttpSession
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import java.time.Clock
import java.time.LocalDate

/**
 * The public "Proposer un bien" wizard, on a single page (`offer-property.html`), built like `/find-property`: seven
 * steps — [STEPS]: property → address → terms → features → amenities → contact → review — then the confirmation. A
 * building sold as a whole keeps six of them ([steps]): its features step asks its étages and its unités instead of a
 * room and a parking, and the amenities step leaves.
 * - `GET /offer-property?step=…` shows a step; `POST /offer-property/{step}` validates it ([OfferPropertyRules]),
 *   stores its answers in the session's [PendingListing] and redirects to the next step (or back to the review when
 *   `returnTo=review`).
 * - `POST /offer-property/review` creates a LISTING mandate (`POST /v1/mandates`) from the session's answers, then
 *   shows the confirmation (`?step=confirmation`) while a [SubmittedMandate] is under [SUBMITTED_ATTRIBUTE].
 *
 * The URL is never trusted: a step is only shown once every step before it is complete, otherwise the first
 * incomplete one is. Completeness depends on the day (the availability date), hence the [Clock].
 *
 * No `step` is the entry point ([show]), and always starts a new run: the answers of a previous one (abandoned, or
 * already submitted) are dropped, never shown. Every in-run URL carries its step.
 */
@Controller
@RequestMapping("/offer-property")
class OfferPropertyController(
    private val mandateClient: NdMandateClient,
    private val locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
    private val clock: Clock,
) {
    private val sector = SectorValidator(locationClient, tenantContext)

    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferPropertyController::class.java)

        const val VIEW = "offer-property"
        const val STEP_PROPERTY = OfferPropertyRules.STEP_PROPERTY
        const val STEP_ADDRESS = OfferPropertyRules.STEP_ADDRESS
        const val STEP_TERMS = OfferPropertyRules.STEP_TERMS
        const val STEP_FEATURES = OfferPropertyRules.STEP_FEATURES
        const val STEP_AMENITIES = OfferPropertyRules.STEP_AMENITIES
        const val STEP_CONTACT = OfferPropertyRules.STEP_CONTACT
        const val STEP_REVIEW = OfferPropertyRules.STEP_REVIEW
        const val STEP_CONFIRMATION = "confirmation"
        const val RETURN_TO_REVIEW = "review"
        const val SUBMITTED_ATTRIBUTE = "npc.submitted-listing"

        /** The session key of the run's first render time, the minimum fill time's start. */
        const val START_ATTRIBUTE = "npc.offer-property.started"

        private const val INVALID_EMAIL = "Cette adresse email n'est pas valide."

        val STEPS = OfferPropertyRules.STEPS

        private const val HAS_PARKING = "YES"
        private const val HAS_NO_PARKING = "NO"

        /**
         * The steps of the answers' branch: a building sale skips the amenities step (six steps), every other branch
         * keeps the seven. A step of the seven that isn't in them is never shown.
         */
        fun steps(answers: PendingListing): List<String> =
            if (OfferPropertyRules.buildingSale(
                    answers.listingType,
                    FindPropertyRules.parsePropertyType(answers.propertyType),
                )
            ) {
                STEPS - STEP_AMENITIES
            } else {
                STEPS
            }
    }

    /** The current tenant, for the header on every step: its logo. */
    @ModelAttribute("tenant")
    fun tenant(): Tenant = tenantContext.getTenant()

    @GetMapping
    fun show(
        @RequestParam(name = "step", required = false) requestedStep: String?,
        @RequestParam(name = "type", required = false) type: String?,
        @RequestParam(required = false) returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        val submitted = session.getAttribute(SUBMITTED_ATTRIBUTE) as SubmittedMandate?
        if (requestedStep == STEP_CONFIRMATION && submitted != null) {
            model.addAttribute("step", STEP_CONFIRMATION)
            model.addAttribute(
                "maskedEmail",
                submitted.maskedEmail.ifBlank { LoginController.maskEmail(submitted.email) },
            )
            model.addAttribute("confirmationRequired", submitted.confirmationRequired)
            model.addAttribute("confirmationTtlHours", submitted.confirmationTtlHours)
            model.addAttribute("whatsappNumber", submitted.whatsappNumber)
            model.addAttribute("contactPeriodLabel", MandateLabels.CONTACT_PERIOD_LABELS[submitted.preferredContactPeriod])
            model.addAttribute("listingType", submitted.listingType)
            model.addAttribute("projectLabel", OfferPropertyRules.projectLabel(submitted.listingType))
            model.addAttribute("exitUrl", exitUrl(submitted.listingType))
            return VIEW
        }

        // The public site's links preselect the project (?type=SALE|RENTAL), for display only: the session keeps
        // what the visitor posts.
        val pending = if (requestedStep == null) {
            // The entry point: a new run, never the answers of a previous one (an abandoned run, or a submitted
            // listing whose confirmation is still in the session).
            session.removeAttribute(PendingListing.SESSION_ATTRIBUTE)
            session.removeAttribute(SUBMITTED_ATTRIBUTE)
            // The run's first render time: the minimum fill time is measured from it (a later step keeps it).
            session.setAttribute(START_ATTRIBUTE, clock.millis())
            PendingListing(listingType = FindPropertyRules.parseListingType(type))
        } else {
            // A step opened without the entry point still gets a start, so a person can't be refused for arriving late.
            FormGuard.markStart(session, START_ATTRIBUTE, clock.millis())
            pending(session)
        }
        val keys = steps(pending)
        // A step of another branch (a building sale's amenities) isn't shown: the wizard moves on to the branch's step.
        if (requestedStep in STEPS && requestedStep !in keys) return redirect(firstIncomplete(pending))

        val requested = keys.indexOf(requestedStep).coerceAtLeast(0)
        val allowed = keys.indexOf(firstIncomplete(pending))
        return step(keys[minOf(requested, allowed)], pending, returnTo, emptyMap(), model)
    }

    @PostMapping("/$STEP_PROPERTY")
    fun property(
        @ModelAttribute form: PropertyForm,
        @RequestParam(required = false) returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        val answers = pending(session).copy(
            listingType = form.listingType,
            propertyCategory = form.propertyCategory,
        )
        val errors = errors(
            "listingType" to OfferPropertyRules.listingType(answers.listingType),
            "propertyCategory" to OfferPropertyRules.propertyCategory(answers.propertyCategory),
        )
        return save(STEP_PROPERTY, answers, errors, returnTo, session, model)
    }

    @PostMapping("/$STEP_ADDRESS")
    fun address(
        @ModelAttribute form: AddressForm,
        @RequestParam(required = false) returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        val pending = pending(session)
        if (!isAllowed(STEP_ADDRESS, pending)) return redirect(firstIncomplete(pending))

        val answers = pending.copy(cityId = form.cityId, neighborhoodId = form.neighborhoodId)
        val errors = errors(
            "cityId" to OfferPropertyRules.cityId(answers.cityId),
            "neighborhoodId" to OfferPropertyRules.neighborhoodId(answers.neighborhoodId),
        ).ifEmpty { addressErrors(answers.cityId!!, answers.neighborhoodId!!) }
        return save(STEP_ADDRESS, answers, errors, returnTo, session, model)
    }

    @PostMapping("/$STEP_TERMS")
    fun terms(
        @ModelAttribute form: TermsForm,
        @RequestParam(required = false) returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        val pending = pending(session)
        if (!isAllowed(STEP_TERMS, pending)) return redirect(firstIncomplete(pending))

        val today = today()
        val dateText = form.availableFrom?.trim().orEmpty()
        val date = OfferPropertyRules.parseDate(dateText)
        // Something typed that isn't a date is out of the allowed range, not a silent "no date".
        val dateError = if (dateText.isNotEmpty() && date == null) {
            OfferPropertyRules.availableFrom(today.minusDays(1), today)
        } else {
            OfferPropertyRules.availableFrom(date, today)
        }
        val answers = pending.copy(
            priceAmount = FindPropertyRules.parseAmount(form.priceAmount),
            // A sale has no advance nor deposit: they are not asked, and any posted value is dropped.
            advanceRent = months(form.advanceRent, blank = null).takeIf { !pending.isSale() },
            securityDeposit = months(form.securityDeposit, blank = null).takeIf { !pending.isSale() },
            leaseTerm = months(form.leaseTerm, blank = null).takeIf { !pending.isSale() },
            availableFrom = date,
        )
        val errors = errors(
            "priceAmount" to OfferPropertyRules.priceAmount(answers.priceAmount, formatter(), answers.listingType),
            "advanceRent" to OfferPropertyRules.advanceRent(answers.advanceRent).takeIf { !answers.isSale() },
            "securityDeposit" to OfferPropertyRules.securityDeposit(answers.securityDeposit)
                .takeIf { !answers.isSale() },
            "leaseTerm" to RentalTerms.leaseTerm(answers.leaseTerm).takeIf { !answers.isSale() },
            "availableFrom" to dateError,
        )
        return save(STEP_TERMS, answers, errors, returnTo, session, model)
    }

    @PostMapping("/$STEP_FEATURES")
    fun features(
        @ModelAttribute form: FeaturesForm,
        @RequestParam(required = false) returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        val pending = pending(session)
        if (!isAllowed(STEP_FEATURES, pending)) return redirect(firstIncomplete(pending))

        // Questions that don't apply to the posted type are dropped: without JS the page shows those of the saved type.
        val category = pending.propertyCategory
        val listingType = pending.listingType
        val typeAnswer = form.propertyType?.takeIf { it.isNotEmpty() }
        val type = FindPropertyRules.parsePropertyType(typeAnswer)
        val buildingSale = OfferPropertyRules.buildingSale(listingType, type)
        val needsParking = OfferPropertyRules.needsParking(category, type, listingType)
        val hasParking = form.hasParking
        val places = form.parkings?.takeIf { it.isNotEmpty() }
        val areaText = form.area?.trim().orEmpty()
        val area = FindPropertyRules.parseAmount(areaText)?.takeIf { it <= Int.MAX_VALUE }?.toInt()
        val needsArea = OfferPropertyRules.needsArea(category, type, listingType)
        // Only a plot of land sold names its surface: a commercial premises keeps the optional wording.
        val areaRequired = pending.isSale() && type == PropertyType.LAND
        val documents = form.ownershipDocuments
            .filter { it in OfferPropertyRules.ownershipDocumentTypes(listingType, type) }
            .distinct()
        val answers = pending.copy(
            propertyType = typeAnswer,
            furnitureType = form.furnitureType?.takeIf {
                OfferPropertyRules.needsFurniture(category, type, listingType)
            },
            rooms = form.rooms?.takeIf { OfferPropertyRules.needsRooms(category, type, listingType) },
            parkings = when {
                !needsParking -> null
                hasParking == HAS_NO_PARKING -> OfferPropertyRules.NO_PARKING
                hasParking == HAS_PARKING -> places
                else -> null
            },
            area = area.takeIf { needsArea },
            // A building sale's counts: kept as typed (the page shows them again on error), dropped for any other type.
            levels = form.levels?.trim()?.toIntOrNull().takeIf { buildingSale },
            units = form.units?.trim()?.toIntOrNull().takeIf { buildingSale },
            ownershipDocuments = documents,
        )
        val errors = errors(
            "propertyType" to OfferPropertyRules.propertyType(category, typeAnswer, listingType),
            "furnitureType" to OfferPropertyRules.furnitureType(answers.furnitureType)
                .takeIf { OfferPropertyRules.needsFurniture(category, type, listingType) },
            "rooms" to OfferPropertyRules.rooms(answers.rooms)
                .takeIf { OfferPropertyRules.needsRooms(category, type, listingType) },
            // No answer is the "Parking ou garage" question's error; the places' own is under "Combien de places ?".
            "hasParking" to OfferPropertyRules.PARKING_ANSWER_REQUIRED
                .takeIf { needsParking && hasParking != HAS_PARKING && hasParking != HAS_NO_PARKING },
            "parkings" to when {
                !needsParking || (hasParking != HAS_PARKING && hasParking != HAS_NO_PARKING) -> null
                hasParking == HAS_PARKING && places == null -> OfferPropertyRules.PARKING_PLACES_REQUIRED
                else -> OfferPropertyRules.parkings(answers.parkings)
            },
            "levels" to if (buildingSale) OfferPropertyRules.levels(form.levels) else null,
            "units" to if (buildingSale) OfferPropertyRules.units(form.units) else null,
            // Something typed that isn't a usable number is an error too, not a silent "no area".
            "area" to when {
                !needsArea -> null
                area == null && areaText.isEmpty() -> OfferPropertyRules.area(null, required = areaRequired)
                else -> OfferPropertyRules.area(area ?: 0, required = areaRequired)
            },
        )
        // The posted choice, so that "Oui" stays checked when only its places are missing (never on a redirect).
        if (errors.isNotEmpty()) model.addAttribute("hasParking", hasParking)
        return save(STEP_FEATURES, answers, errors, returnTo, session, model)
    }

    @PostMapping("/$STEP_AMENITIES")
    fun amenities(
        @ModelAttribute form: AmenitiesForm,
        @RequestParam(required = false) returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        val pending = pending(session)
        if (!isAllowed(STEP_AMENITIES, pending)) return redirect(firstIncomplete(pending))

        // A building sale has no amenities step: a hand-typed one drops the answers, as every skip does.
        if (pending.buildingSale()) {
            session.setAttribute(
                PendingListing.SESSION_ATTRIBUTE,
                pending.copy(roadAccess = null, amenities = emptySet()),
            )
            session.removeAttribute(SUBMITTED_ATTRIBUTE)
            val next = if (returnTo == RETURN_TO_REVIEW) STEP_REVIEW else firstIncomplete(pending)
            return redirect(next)
        }

        // Unknown names are dropped, not errors: there's nothing the visitor could fix.
        val answers = pending.copy(
            roadAccess = form.roadAccess?.takeIf { it.isNotEmpty() },
            amenities = form.amenities.filter { it in OfferPropertyRules.AMENITIES }.toSet(),
        )
        val errors = errors("roadAccess" to OfferPropertyRules.roadAccess(answers.roadAccess))
        return save(STEP_AMENITIES, answers, errors, returnTo, session, model)
    }

    @PostMapping("/$STEP_CONTACT")
    fun contact(
        @ModelAttribute form: ContactForm,
        @RequestParam(required = false) returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        val pending = pending(session)
        if (!isAllowed(STEP_CONTACT, pending)) return redirect(firstIncomplete(pending))

        val answers = pending.copy(
            firstName = form.firstName.trim(),
            lastName = form.lastName.trim(),
            nationality = Nationalities.normalize(form.nationality),
            email = form.email.trim().lowercase(),
            whatsappNumber = JoinRules.normalizePhone(form.whatsappNumber),
            preferredContactPeriod = form.preferredContactPeriod,
        )
        // In the step's order: the template's error summary lists them so.
        val errors = errors(
            "firstName" to JoinRules.firstName(answers.firstName),
            "lastName" to JoinRules.lastName(answers.lastName),
            "nationality" to Nationalities.error(answers.nationality),
            "email" to JoinRules.email(answers.email),
            "whatsappNumber" to JoinRules.whatsappNumber(answers.whatsappNumber),
            "preferredContactPeriod" to OfferPropertyRules.preferredContactPeriod(answers.preferredContactPeriod),
        )
        return save(STEP_CONTACT, answers, errors, returnTo, session, model)
    }

    /**
     * Submits the session to ndopify-server. A filled honeypot or a submission before [FormGuard.MIN_FILL_MILLIS] (a
     * suspected bot) lands on the form's usual confirmation with nothing created, and never says which check stopped
     * it. A refused contact e-mail comes back to the contact step, the review would show a dead end; any other refusal
     * keeps the review error. This wizard creates a LISTING, which the server's daily cap never counts.
     */
    @PostMapping("/$STEP_REVIEW")
    fun submit(@ModelAttribute guard: FormGuardForm, session: HttpSession, model: Model): String {
        val pending = pending(session)
        // toCreateMandateRequest fills placeholders for what's missing: only call it on a complete session.
        if (firstIncomplete(pending) != STEP_REVIEW) return redirect(firstIncomplete(pending))
        if (FormGuard.isHoneypotFilled(guard.website) ||
            FormGuard.isTooFast(FormGuard.startOf(session, START_ATTRIBUTE), clock.millis())
        ) {
            return confirmation(pending, session)
        }

        try {
            val response = mandateClient.create(pending.toCreateMandateRequest(tenantContext.getTenant().currencyCode))
            session.removeAttribute(PendingListing.SESSION_ATTRIBUTE)
            session.removeAttribute(START_ATTRIBUTE)
            session.setAttribute(
                SUBMITTED_ATTRIBUTE,
                SubmittedMandate(
                    email = pending.email.orEmpty(),
                    whatsappNumber = pending.whatsappNumber.orEmpty(),
                    preferredContactPeriod = pending.preferredContactPeriod,
                    listingType = pending.listingType ?: ListingType.RENTAL,
                    confirmationRequired = response.confirmationRequired == true,
                    confirmationTtlHours = response.confirmationTtlHours ?: 0,
                    maskedEmail = response.maskedEmail.orEmpty(),
                ),
            )
            return redirect(STEP_CONFIRMATION)
        } catch (ex: RestClientException) {
            // A refused address is the visitor's to fix: back to the contact step, with the answers kept
            if (ex is HttpClientErrorException && errorCode(ex) == ErrorCode.EMAIL_ADDRESS_INVALID) {
                return step(STEP_CONTACT, pending, RETURN_TO_REVIEW, mapOf("email" to INVALID_EMAIL), model)
            }
            // 4xx, 5xx or unreachable: nothing the visitor can fix, except trying again.
            LOGGER.error("Unable to create the listing", ex)
            model.addAttribute("error", "Envoi impossible pour le moment. Réessayez dans quelques instants.")
            return step(STEP_REVIEW, pending, null, emptyMap(), model)
        }
    }

    /**
     * The form's usual confirmation for a suspected bot: nothing was created, and no server response carries a
     * confirmation window or a masked address, so the page omits the window line. The pending answers and the run's
     * start are dropped; the [SubmittedMandate] lets the confirmation survive a reload.
     */
    private fun confirmation(pending: PendingListing, session: HttpSession): String {
        session.removeAttribute(PendingListing.SESSION_ATTRIBUTE)
        session.removeAttribute(START_ATTRIBUTE)
        session.setAttribute(
            SUBMITTED_ATTRIBUTE,
            SubmittedMandate(
                email = pending.email.orEmpty(),
                whatsappNumber = pending.whatsappNumber.orEmpty(),
                preferredContactPeriod = pending.preferredContactPeriod,
                listingType = pending.listingType ?: ListingType.RENTAL,
                confirmationRequired = true,
                confirmationTtlHours = 0,
                maskedEmail = "",
            ),
        )
        return redirect(STEP_CONFIRMATION)
    }

    /** Stores valid answers and moves on, or shows the step again with its errors (the session is left untouched). */
    private fun save(
        step: String,
        answers: PendingListing,
        errors: Map<String, String>,
        returnTo: String?,
        session: HttpSession,
        model: Model,
    ): String {
        if (errors.isNotEmpty()) {
            return step(step, answers, returnTo, errors, model)
        }

        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, answers)
        session.removeAttribute(SUBMITTED_ATTRIBUTE)
        val keys = steps(answers)
        val next = if (returnTo == RETURN_TO_REVIEW) {
            STEP_REVIEW
        } else {
            keys.getOrNull(keys.indexOf(step) + 1) ?: firstIncomplete(answers)
        }
        return redirect(minOf(next, firstIncomplete(answers), compareBy { keys.indexOf(it) }))
    }

    private fun step(
        step: String,
        answers: PendingListing,
        returnTo: String?,
        errors: Map<String, String>,
        model: Model,
    ): String {
        val keys = steps(answers)
        model.addAttribute("step", step)
        model.addAttribute("stepNumber", keys.indexOf(step) + 1)
        model.addAttribute("stepCount", keys.size)
        model.addAttribute("projectLabel", OfferPropertyRules.projectLabel(answers.listingType))
        model.addAttribute("answers", answers)
        model.addAttribute("errors", errors)
        model.addAttribute("buildingSale", answers.buildingSale())
        model.addAttribute("exitUrl", exitUrl(answers))
        // "Revenir à la revue" instead of "Suivant": only once every answer is in.
        val returning = returnTo == RETURN_TO_REVIEW && step != STEP_REVIEW && firstIncomplete(answers) == STEP_REVIEW
        model.addAttribute("returning", returning)
        // The step before this one in *this* branch: a building sale's contact goes back to features, not to the
        // amenities step it never had. From the review, "Précédent" always goes back to the review.
        model.addAttribute(
            "previous",
            if (returning) STEP_REVIEW else keys.getOrNull(keys.indexOf(step) - 1) ?: keys.first(),
        )

        if (step == STEP_PROPERTY) {
            model.addAttribute("sale", answers.isSale())
            model.addAttribute("listingTypeLabels", MandateLabels.byName(MandateLabels.OWNER_LISTING_TYPE_LABELS))
            model.addAttribute("categoryLabels", MandateLabels.byName(MandateLabels.CATEGORY_LABELS))
            model.addAttribute("categoryDetailLabels", CATEGORY_DETAIL_LABELS)
        }
        if (step == STEP_ADDRESS || step == STEP_REVIEW) {
            // Names of the chosen city and neighbourhood: the selects' initial options, and the review.
            val locations = namesOrEmpty(listOfNotNull(answers.cityId, answers.neighborhoodId))
            model.addAttribute("city", answers.cityId?.let { locations[it] })
            model.addAttribute("neighborhood", answers.neighborhoodId?.let { locations[it] })
        }
        if (step == STEP_TERMS) {
            val today = today()
            model.addAttribute("sale", answers.isSale())
            model.addAttribute("currency", formatter().currency())
            model.addAttribute("availableMin", today.toString())
            model.addAttribute("availableMax", today.plusDays(OfferPropertyRules.MAX_AVAILABILITY_DAYS).toString())
            model.addAttribute("rentalMonths", RentalTerms.MONTHS)
            model.addAttribute("leaseMonths", RentalTerms.LEASE_MONTHS)
        }
        if (step == STEP_FEATURES) {
            val type = FindPropertyRules.parsePropertyType(answers.propertyType)
            val sale = answers.isSale()
            val category = answers.propertyCategory
            val residential = category == PropertyCategory.RESIDENTIAL
            model.addAttribute("sale", sale)
            model.addAttribute(
                "propertyTypes",
                OfferPropertyRules.propertyTypes(answers.propertyCategory!!, answers.listingType),
            )
            model.addAttribute("propertyTypeLabels", PROPERTY_TYPE_LABELS)
            model.addAttribute("furnitureLabels", MandateLabels.byName(MandateLabels.FURNITURE_TYPE_LABELS))
            model.addAttribute("currency", formatter().currency())
            model.addAttribute("decimalSeparator", formatter().decimalSeparator())
            model.addAttribute("ownershipDocumentLabels", MandateLabels.byName(MandateLabels.TITLE_DOCUMENT_LABELS))
            model.addAttribute("ownershipDocumentNames", HashSet(answers.ownershipDocuments.map { it.name }))
            // #304: no follow-up question before a type is chosen; then only the ones its type needs, the furniture
            // included (sale and rental alike). A question is hidden, not removed, so a post without JS still carries
            // its answer and the server drops the ones that don't apply.
            model.addAttribute(
                "needsFurniture",
                type != null && OfferPropertyRules.needsFurniture(category, type, answers.listingType),
            )
            model.addAttribute(
                "requiresRooms",
                residential && type != null && OfferPropertyRules.needsRooms(category, type, answers.listingType),
            )
            model.addAttribute(
                "requiresParking",
                residential && type != null && OfferPropertyRules.needsParking(category, type, answers.listingType),
            )
            // Every sale asks its documents whatever its type (#304), from the step's first render; a rental never does.
            model.addAttribute("asksOwnershipDocuments", sale)
            model.addAttribute(
                "asksArea",
                type != null && OfferPropertyRules.needsArea(category, type, answers.listingType),
            )
            model.addAttribute("landSale", sale && type == PropertyType.LAND)
            model.addAttribute("pricePerUnitLabel", pricePerUnitLabel(answers))
            /*
             * Which questions the page renders visible (#304 AC 2). Once a type is saved, those it asks. Before, every
             * question one of the category's types may ask, none required: without JS the visitor sees what the type
             * they pick will need, and the server checks the answers once the type is posted. offer-property.js hides
             * them all until a type is chosen, the sale's documents excepted.
             */
            val types = OfferPropertyRules.propertyTypes(category, answers.listingType)
            fun shows(asks: (PropertyType) -> Boolean): Boolean = if (type == null) types.any(asks) else asks(type)
            model.addAttribute(
                "showsFurniture",
                shows { OfferPropertyRules.needsFurniture(category, it, answers.listingType) },
            )
            model.addAttribute("showsRooms", shows { OfferPropertyRules.needsRooms(category, it, answers.listingType) })
            model.addAttribute(
                "showsParking",
                shows { OfferPropertyRules.needsParking(category, it, answers.listingType) },
            )
            model.addAttribute("showsArea", shows { OfferPropertyRules.needsArea(category, it, answers.listingType) })
            model.addAttribute("showsCounts", shows { OfferPropertyRules.buildingSale(answers.listingType, it) })
        }
        if (step == STEP_CONTACT) {
            model.addAttribute("nationalities", Nationalities.options(tenantContext.getTenant().countryCode))
        }
        if (step == STEP_AMENITIES) {
            // The owner's wording, as the listing's (road access: one radio, in the mandates' wording)
            model.addAttribute("amenityLabels", MandateLabels.AMENITY_LABELS + ListingViews.AMENITY_LABELS)
        }
        if (step == STEP_REVIEW) {
            model.addAttribute("categoryLabel", MandateLabels.ownerProject(answers.propertyCategory, answers.listingType))
            model.addAttribute("locationLabel", locationLabel(model))
            model.addAttribute("termsLines", termsLines(answers))
            model.addAttribute("propertyLabel", propertyLabel(answers))
            model.addAttribute("amenitiesLabel", amenitiesLabel(answers))
            model.addAttribute("contactLines", contactLines(answers))
            model.addAttribute("pricePerUnitLabel", pricePerUnitLabel(answers))
            // Every sale lists its documents, "Aucun document déclaré" for none (#304); a rental has no row.
            model.addAttribute(
                "ownershipDocumentsLabel",
                answers.takeIf { it.isSale() }?.let { MandateLabels.ownershipDocuments(it.ownershipDocuments) },
            )
        }
        return VIEW
    }

    /** "Bastos, Yaoundé", from the names [step] has just put in the model. */
    private fun locationLabel(model: Model): String? {
        val city = model.getAttribute("city") as Location?
        val neighborhood = model.getAttribute("neighborhood") as Location?
        return if (city == null || neighborhood == null) null else "${neighborhood.name}, ${city.name}"
    }

    /**
     * "150K FCFA par mois", "Avance de 3 mois", "Caution de 2 mois", "Bail de 12 mois", "Disponible dès maintenant"; a sale's price
     * has no "/ mois" and no advance nor deposit line, and adds its implied rate right after it: per m² for a sold
     * plot, per unit for a sold building (#304).
     */
    private fun termsLines(answers: PendingListing): List<String> {
        val formatter = formatter()
        val availability = answers.availableFrom?.let {
            if (it == formatter.today(clock)) "Disponible dès maintenant" else "Disponible dès le " + formatter.date(it)
        }
        if (answers.isSale()) {
            val type = FindPropertyRules.parsePropertyType(answers.propertyType)
            val rate = OfferPropertyRules.pricePerSqm(answers.listingType, type, answers.priceAmount, answers.area)
            return listOfNotNull(
                answers.priceAmount?.let { formatter.compactMoney(it) },
                rate?.let {
                    "≈ " + formatter.compactMoney(it) + "/m² pour " + MandateLabels.formatNumber(answers.area!!) + " m²"
                },
                pricePerUnitLabel(answers),
                availability,
            )
        }
        return listOfNotNull(
            answers.priceAmount?.let { formatter.compactMoney(it) + " par mois" },
            answers.advanceRent?.let { "Avance de $it mois" } ?: "Sans avance de loyer",
            answers.securityDeposit?.let { "Caution de $it mois" } ?: "Sans caution",
            answers.leaseTerm?.let(RentalTerms::leaseTermLabel),
            availability,
        )
    }

    /**
     * "≈ 20,83M FCFA/unité pour 12 unités", the implied price of a sold building's unit, or null for any other type
     * and without a usable price and unit count. Display only: it is never sent.
     */
    private fun pricePerUnitLabel(answers: PendingListing): String? {
        val units = answers.units ?: return null
        val rate = OfferPropertyRules.pricePerUnit(
            answers.listingType,
            FindPropertyRules.parsePropertyType(answers.propertyType),
            answers.priceAmount,
            units,
        ) ?: return null
        return "≈ " + formatter().compactMoney(rate) + "/unité pour " + units + (if (units > 1) " unités" else " unité")
    }

    /**
     * "Appartement · Non meublé · 3 chambres · Sans parking", as the prototype's describeProperty; a sold building
     * folds its two counts in once, between the parking and the area ("Immeuble entier · 3 étages · 12 unités · 850 m²").
     */
    private fun propertyLabel(answers: PendingListing): String {
        val category = answers.propertyCategory
        val type = FindPropertyRules.parsePropertyType(answers.propertyType)
        val buildingSale = answers.buildingSale()
        val parts = listOfNotNull(
            PROPERTY_TYPE_LABELS[type],
            MandateLabels.FURNITURE_LABELS[answers.furnitureType]
                ?.takeIf { OfferPropertyRules.needsFurniture(category, type, answers.listingType) },
            MandateLabels.ROOM_LABELS[answers.rooms]
                ?.takeIf { OfferPropertyRules.needsRooms(category, type, answers.listingType) },
            MandateLabels.PARKING_LABELS[answers.parkings]
                ?.takeIf { OfferPropertyRules.needsParking(category, type, answers.listingType) },
            answers.levels?.takeIf { buildingSale }?.let { if (it > 1) "$it étages" else "$it étage" },
            answers.units?.takeIf { buildingSale }?.let { if (it > 1) "$it unités" else "$it unité" },
            answers.area?.takeIf { OfferPropertyRules.needsArea(category, type, answers.listingType) }
                ?.let { MandateLabels.formatNumber(it) + " m²" },
        )
        return parts.joinToString(" · ")
    }

    /** The road access first, then the checked amenities, in form order. */
    private fun amenitiesLabel(answers: PendingListing): String =
        (
            listOfNotNull(answers.roadAccess) +
                OfferPropertyRules.AMENITIES.filter { it in answers.amenities }
            )
            .mapNotNull { MandateLabels.AMENITY_LABELS[it] }
            .joinToString(", ")

    private fun contactLines(answers: PendingListing): List<String> =
        listOfNotNull(
            "${answers.firstName.orEmpty()} ${answers.lastName.orEmpty()}".trim().ifEmpty { null },
            Nationalities.name(answers.nationality)?.let { "Nationalité\u00a0: $it" },
            answers.email,
            answers.whatsappNumber,
            MandateLabels.CONTACT_PERIOD_LABELS[answers.preferredContactPeriod]?.let { "Contact $it" },
        )

    /** The city must be one of the tenant's cities, and the neighbourhood one of that city's. */
    private fun addressErrors(cityId: Long, neighborhoodId: Long): Map<String, String> =
        sector.errors(cityId, listOf(neighborhoodId)).mapKeys { (key, _) ->
            if (key == "neighborhoodIds") "neighborhoodId" else key
        }.mapValues { (key, message) ->
            if (key == "neighborhoodId") "Choisissez un quartier de la ville sélectionnée." else message
        }

    /**
     * The names to show, best effort: when ndopify-server is down, the page (and the review's "Envoi impossible")
     * still renders, without them. Validation never uses this: it calls [locations] and fails if it fails.
     */
    private fun namesOrEmpty(ids: List<Long>): Map<Long, Location> =
        try {
            sector.locations(ids)
        } catch (ex: RestClientException) {
            LOGGER.warn("Unable to load the locations $ids", ex)
            emptyMap()
        }

    /** A number of months: [blank] when nothing was posted, 0 (invalid) for something that isn't a number. */
    private fun months(value: String?, blank: Int?): Int? {
        val text = value?.trim().orEmpty()
        return if (text.isEmpty()) blank else text.toIntOrNull() ?: 0
    }

    /** "Quitter" and the confirmation: the owners' page of the project on the tenant's public portal. */
    private fun exitUrl(answers: PendingListing): String? = exitUrl(answers.listingType)

    private fun exitUrl(listingType: ListingType?): String? =
        tenantContext.getTenant().publicPortalUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            ?.let { if (FindPropertyRules.isSale(listingType)) "$it/owner/sell" else "$it/owner" }

    private fun residential(category: PropertyCategory?) = category == PropertyCategory.RESIDENTIAL

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())

    private fun today(): LocalDate = formatter().today(clock)

    private fun firstIncomplete(pending: PendingListing): String = pending.firstIncompleteStep(today())

    private fun isAllowed(step: String, pending: PendingListing): Boolean {
        val keys = steps(pending)
        return keys.indexOf(step) <= keys.indexOf(firstIncomplete(pending))
    }

    /** Every step has its own URL: the bare `/offer-property` is the entry point, which starts a new run. */
    private fun redirect(step: String): String = "redirect:/offer-property?step=$step"

    private fun errors(vararg errors: Pair<String, String?>): Map<String, String> =
        errors.mapNotNull { (field, message) -> message?.let { field to it } }.toMap()

    private fun pending(session: HttpSession): PendingListing =
        session.getAttribute(PendingListing.SESSION_ATTRIBUTE) as PendingListing? ?: PendingListing()

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }
}

// The category's detail text at step 1: a sale offers a plot to build on (prototype's choice__detail).
private val CATEGORY_DETAIL_LABELS: Map<String, String> = mapOf(
    "RENTAL_RESIDENTIAL" to "Pour y habiter\u00a0: chambre, studio, appartement, villa, immeuble…",
    "SALE_RESIDENTIAL" to "Pour y habiter\u00a0: appartement, villa, immeuble, terrain à bâtir…",
    "RENTAL_COMMERCIAL" to "Pour une activité\u00a0: bureau, boutique, entrepôt…",
    "SALE_COMMERCIAL" to "Pour une activité\u00a0: bureau, boutique, entrepôt…",
)

// "Villa, maison" is one answer, as in the prototype: it is sent as HOUSE. Land is only a sale's: it keeps its label
// even though the rental map no longer lists it. A building sold as a whole reads "Immeuble entier" (#274): #304 took
// it out of CATEGORIES_BY_TYPE, so it is appended here explicitly.
private val PROPERTY_TYPE_LABELS: Map<PropertyType, String> =
    (OfferPropertyRules.CATEGORIES_BY_TYPE.keys + PropertyType.LAND + PropertyType.BUILDING).associateWith { type ->
        when (type) {
            PropertyType.HOUSE -> "Villa, maison"
            PropertyType.BUILDING -> "Immeuble entier"
            else -> MandateLabels.propertyType(type)
        }
    }
