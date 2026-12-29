package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.CancelMandateRequest
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdAssignmentClient
import com.wutsi.ndopify.npc.client.ndopify.NdContractClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdLeaseAgreementClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.client.ndopify.NdVisitClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.document.MandateDocumentController
import com.wutsi.ndopify.npc.ui.document.MandateDocumentViews
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingClientsView
import com.wutsi.ndopify.npc.ui.listing.ListingStatsView
import com.wutsi.ndopify.npc.ui.listing.ListingSummaries
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.listing.RentalTerms
import com.wutsi.ndopify.npc.ui.location.SectorValidator
import com.wutsi.ndopify.npc.ui.match.MatchController
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.match.MatchSectionView
import com.wutsi.ndopify.npc.ui.match.MatchViews
import com.wutsi.ndopify.npc.ui.offer.MatchOfferViews
import com.wutsi.ndopify.npc.ui.offer.ReceivedOfferCardView
import com.wutsi.ndopify.npc.ui.offer.ReceivedOfferViews
import com.wutsi.ndopify.npc.ui.profile.ProfileRules
import com.wutsi.ndopify.npc.ui.visit.VisitAgents
import com.wutsi.ndopify.npc.ui.visit.VisitCards
import com.wutsi.ndopify.npc.ui.visit.VisitController
import com.wutsi.ndopify.npc.ui.visit.VisitRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.web.core.client.Parallel
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.validation.BindingResult
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.mvc.support.RedirectAttributes
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The page of one of the agent's mandates (`mandate.html`), opened from *Mes mandats*: its status as steps, the
 * customer's contact details, its criteria, and the actions of its status. Any status but the five of
 * [MandateRules.SHOWN], or a mandate that can't be loaded, is the locked view.
 *
 * The actions (cancel) are post-redirect-get, back to the page with their outcome (flash attribute [OUTCOME]). Sending
 * the contract has its own page (`MandateContractController`), reached from the *Envoyer au client* / *Renvoyer* link: the
 * agent confirms the duration and the commission there. The visit fee is hidden until the payment module (#886).
 * A mandate that changed since the page was loaded (approved,
 * closed or cancelled meanwhile: ndopify-server's 409, gone: 404, or no longer the agent's: 403) is [CHANGED], not an
 * error: the page it was on was just stale. The cancel form opens without JS through `GET /mandates/{id}?end=cancel`,
 * and comes back with its errors.
 *
 * The edit page (`mandate/edit.html`) is only for a mandate the customer hasn't signed ([MandateRules.EDITABLE]),
 * checked again when it's saved. ndopify-server refuses it too once signed or closed (409, shown as [CHANGED]), and
 * cancels the contract of one out for signature: the customer can't sign the old version, the agent sends it again.
 *
 * A rental listing mandate Under offer also shows its *Contrat de bail* section (#934,
 * [LeaseAgreementViews.section]), after the progress steps and before *Suivi des correspondances*: a secondary read
 * of [NdLeaseAgreementClient.getForMandate], started with the page's other reads; failing, or on any other type,
 * listing type or status, the section is left out and the rest of the page is unchanged.
 *
 * A landlord's signed mandate also shows its listing ([ListingViews.forMandate]): its *L'annonce* section under the
 * terms — "Créer l'annonce", posted to `ListingController`, until one exists, then the shared Listing card (#721,
 * its hero from a secondary images read, failing to *Photo indisponible*), with *Modifier l'annonce* in the section
 * head on a draft only. The listing's activity line ([ListingStatsView]) comes from the listing stats read model,
 * like the home card and the listing page: it sits under the steps for a published listing of a signed mandate and for
 * any listing of a CLOSED / CANCELLED listing mandate, whatever the listing's status; a failed stats read or all-zero
 * counts leave it out.
 *
 * A landlord's LISTING mandate approved at least once (approvedAt set, `CANCELLED` included) shows its *Suivi des
 * correspondances* (#738) whenever it has a listing, whatever its listing's status: one card per sent proposal given,
 * grouped by what the agent does next, the visit they asked for inside that card and the client's newest offer there
 * too — an own Buyer's from their Search mandate thread, with *Faire une offre* or *Ouvrir et transmettre* when
 * eligible (#918), another agent's client's from the listing's received offers (#596). An active mandate (APPROVED,
 * UNDER_OFFER) requests every sent status and shows
 * refused and expired cards in *Terminés*; an ended one (CLOSED, CANCELLED) requests only ACCEPTED and REJECTED and
 * renders read-only history — no confirm-visit, transmit-offer or scheduling CTA, while the visit, offer and own
 * search-mandate links remain. A mandate with no listing yet or cancelled before approval shows no section. Another
 * agent's client is named only by the buyer of the offer it made, *Client d'un autre agent* without one, and is
 * never linked.
 *
 * A signed search ([MatchRules.tracked]) shows the listings matched to it, *Suivi des correspondances* ([MatchViews]): its
 * matches and their listings in one lookup — own and published ones in a search each, a stayed ACCEPTED match's
 * missing closed listing then read by id, that read's failure leaving only its card to the plain fallback (#731) —
 * both secondary (a search failure is the section's "unavailable"), and its activity line ([SearchStatsView], approved
 * only) under the steps, read from the mandate stats read model like the home card: its pool, the client's interest,
 * its visits and its offers, a stayed match and its ended offer included; a failed stats read or all-zero counts
 * leave the line out. Their actions are `MatchController`'s; the dismiss confirmation opens without JS through
 * `GET /mandates/{id}?dismiss=`.
 * Each match's client may have asked for a visit: it sits in that match's card, orders the groups, and its linked
 * date opens the visit page where it is confirmed. The visits are another secondary read: failing, they leave the
 * section's "visits unavailable" and hide no match. Past visits aren't shown.
 *
 * Each accepted match's card carries its newest offer ([MatchOfferViews]); there is no separate offers thread for a
 * search. The offers are one secondary read: failing, the cards render without their offer lines and the section
 * says the offers are unavailable ([MatchSectionView.offersUnavailable]), never "Aucune offre". A card with no offer
 * renders the offer fragment only when a new offer can be made — an approved search's accepted match or an eligible
 * own Buyer's listing Proposal card (#918), with the empty box and the new-offer link; another agent's listing
 * proposal card, an under-offer search and a stayed card with no offer render none (#741). A LISTING mandate's
 * received offers sit on its clients' cards instead ([ReceivedOfferViews.byMatch], #596) — a failed read leaves every
 * card without its offer line and the section says so — and only a CLOSED one keeps the slim *Offres reçues* list
 * ([ReceivedOfferViews.section], #516). An UNDER_OFFER mandate, and a CLOSED one closed on an Offer, show that Offer's
 * shared offer line above the contact card ([MandateViews.of]'s main Offer, #924); a search parked under offer keeps
 * its *Suivi des correspondances* — its accepted offer's card under *Sous offre* — but offers no new offer anywhere.
 *
 * Out of scope for now (and not checked by ndopify-server either): that the mandate is the signed-in agent's.
 */
@Controller
@RequestMapping("/mandates")
class MandateController(
    private val currentAgent: CurrentAgent,
    private val mandateClient: NdMandateClient,
    private val contractClient: NdContractClient,
    private val customerClient: NdCustomerClient,
    private val assignmentClient: NdAssignmentClient,
    private val listingClient: NdListingClient,
    private val agentClient: NdAgentClient,
    private val matchClient: NdMatchClient,
    private val visitClient: NdVisitClient,
    private val documentClient: NdMandateDocumentClient,
    private val offerClient: NdOfferClient,
    private val leaseClient: NdLeaseAgreementClient,
    locationClient: NdLocationClient,
    private val tenantContext: TenantContext,
    private val clock: Clock,
    private val dealCandidates: MandateDealCandidates,
    private val parallel: Parallel,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MandateController::class.java)

        const val VIEW = "mandate"
        const val VIEW_EDIT = "mandate/edit"

        // GET /mandates/{id}?end=cancel: the cancel form, open without JS.
        const val END_CANCEL = "cancel"

        const val OUTCOME = "outcome"
        const val SENT = "sent"
        const val RESENT = "resent"

        // The offer just accepted on the Espace agent: AssignmentController redirects here with it
        const val ACCEPTED = "accepted"
        const val CLOSED = "closed"
        const val CANCELLED = "cancelled"
        const val SAVED = "saved"

        // Saved while out for signature: ndopify-server cancelled its contract, the mandate is ASSIGNED again
        const val SAVED_UNSENT = "saved-unsent"

        // A visit's outcome on the mandate page: booking one for an accepted match (MandateVisitController) or
        // confirming a requested one from the visit page (VisitController) only
        const val VISIT_OUTCOME = "visitOutcome"
        const val VISIT_SCHEDULED = "scheduled"

        // Confirming a requested visit from the visit page (VisitController)
        const val VISIT_CONFIRMED = "confirmed"
        const val VISIT_INVALID_SLOT = "invalid-slot"
        const val VISIT_WHATSAPP_MISSING = "whatsapp-missing"

        const val CHANGED = "changed"
        const val FAILED = "error"

        // The co-brokerage page's outcome (MandateCoBrokerageController): its share was saved, or the page was stale
        const val CO_BROKERAGE_OUTCOME = "coBrokerage"
        const val CO_BROKERAGE_SAVED = "co-brokerage-saved"

        // OfferController redirects to the mandate with this flash after a draft is deleted
        const val OFFER_DELETED = "offerDeleted"

        // The contract's next renewal was stopped (#891), or a stop that couldn't apply was refused.
        const val RENEWAL_STOPPED = "renewal-stopped"
        const val RENEWAL_STOP_FAILED = "renewal-stop-failed"

        private const val OFFER_DELETED_TEXT =
            "Brouillon supprimé. Le bien peut de nouveau recevoir une offre."

        // Request-approval: the customer's e-mail is another member's (ndopify-server's
        // CONTRACT_PARTY_MEMBERSHIP_CONFLICT), it couldn't sign. Not a stale page: the agent must correct it.
        const val EMAIL_CONFLICT = "email-conflict"

        // 403: no longer the agent's (ndopify-server's MANDATE_ACCESS_DENIED), retrying won't help
        private val CHANGED_STATUSES = setOf(403, 404, 409)

        // The edit page's locked view: not found (or a status the pages don't show), or signed by the customer.
        const val LOCKED_UNAVAILABLE = "unavailable"
        const val LOCKED_APPROVED = "approved"

        private const val SAVE_FAILED = "Enregistrement impossible pour le moment. Réessayez dans quelques instants."
        private const val SAVE_CONFLICT =
            "Ce mandat a été modifié entre-temps. Vos réponses sont conservées : vérifiez-les, puis enregistrez à nouveau."

        // Not a reason the agent can choose: UNKNOWN is no answer, EXPIRED is the server's own.
        private val CANCELLATION_CODES = MandateRules.CANCELLATION_LABELS.keys
    }

    private val sector = SectorValidator(locationClient, tenantContext)

    /**
     * [end] and [dismiss] (the id of an ACTIVE match shown on the page, whose confirmation is open) are Strings so
     * that a hand-edited value is ignored instead of failing the page; same for [id].
     */
    @GetMapping("/{id}")
    fun show(
        @PathVariable id: String,
        @RequestParam(required = false) end: String?,
        @RequestParam(required = false) dismiss: String?,
        @RequestParam(required = false) stop: String?,
        model: Model,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)

        val mandate = id.toLongOrNull()?.let { load(it) } ?: return locked(model)
        return render(
            agent,
            mandate,
            end,
            MandateEndForm(),
            emptyMap(),
            model,
            dismiss,
            stop = stop,
        )
    }

    /** Stops the mandate's contract's next renewal; a refusal lands back on the page with the failure copy. */
    @PostMapping("/{id}/stop-renewal")
    fun stopRenewal(@PathVariable id: Long, redirect: RedirectAttributes): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val mandate = current(id, redirect) { it.status in MandateRules.ACTIVE } ?: return back(id)
        val contractId = mandate.contractId
        val result = if (contractId == null) {
            RENEWAL_STOP_FAILED
        } else {
            try {
                contractClient.stopRenewal(contractId)
                RENEWAL_STOPPED
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Renewal of mandate $id not stopped: ${ex.statusCode}")
                RENEWAL_STOP_FAILED
            } catch (ex: RestClientException) {
                LOGGER.error("Renewal of mandate $id not stopped", ex)
                RENEWAL_STOP_FAILED
            }
        }
        redirect.addFlashAttribute(OUTCOME, result)
        return back(id)
    }

    /** An unknown code (hand-edited form) fails the binding: it reads as no code, [binding] keeps it from a 400. */
    @PostMapping("/{id}/cancel")
    fun cancel(
        @PathVariable id: Long,
        @ModelAttribute form: MandateEndForm,
        binding: BindingResult,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        val mandate = current(id, redirect) { it.status in MandateRules.ACTIVE } ?: return back(id)

        val code =
            form.cancellationCode?.takeIf { it in CANCELLATION_CODES && !binding.hasFieldErrors("cancellationCode") }
        val reason = form.cancellationReason?.trim()?.ifEmpty { null }
        val errors = listOfNotNull(
            if (code == null) "cancellationCode" to "Choisissez la raison de l'annulation." else null,
            FindPropertyRules.comments(reason)?.let { "cancellationReason" to it },
        ).toMap()
        if (errors.isNotEmpty()) {
            ProfileRules.header(agent, model)
            return render(agent, mandate, END_CANCEL, form.copy(cancellationCode = code), errors, model)
        }
        return act(id, CANCELLED, redirect) { mandateClient.cancel(id, CancelMandateRequest(code, reason)) }
    }

    @GetMapping("/{id}/edit")
    fun edit(@PathVariable id: String, model: Model): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        ProfileRules.header(agent, model)

        val mandate = id.toLongOrNull()?.let { load(it) }
        return when {
            mandate == null -> lockedEdit(id, LOCKED_UNAVAILABLE, model)
            mandate.status !in MandateRules.EDITABLE -> lockedEdit(id, LOCKED_APPROVED, model)
            else -> edit(mandate, MandateEditForm.of(mandate), emptyMap(), null, model)
        }
    }

    /** Unknown enum values (hand-edited form) fail the binding: they read as no answer, [binding] keeps it from a 400. */
    @PostMapping("/{id}/edit")
    fun save(
        @PathVariable id: Long,
        @ModelAttribute form: MandateEditForm,
        binding: BindingResult,
        model: Model,
        redirect: RedirectAttributes,
    ): String {
        val agent = currentAgent.get() ?: throw SignInRequiredException()
        // Signed since the form was shown (ex: in another tab): ndopify-server would update it all the same.
        val mandate = current(id, redirect) { it.status in MandateRules.EDITABLE } ?: return back(id)

        val answers = form.copy(neighborhoodIds = form.neighborhoodIds.distinct())
        ProfileRules.header(agent, model)
        try {
            val errors = MandateEditRules.errors(answers, mandate, formatter()).ifEmpty { neighborhoodErrors(mandate, answers) }
            if (errors.isNotEmpty()) return edit(mandate, answers, errors, null, model)

            mandateClient.update(id, MandateEditRules.request(answers, mandate))
        } catch (ex: HttpClientErrorException) {
            if (errorCode(ex) in setOf(ErrorCode.MANDATE_ALREADY_APPROVED, ErrorCode.MANDATE_ALREADY_CLOSED)) {
                LOGGER.warn("Mandate $id not saved: ${ex.statusCode}")
                redirect.addFlashAttribute(OUTCOME, CHANGED)
                return back(id)
            }
            if (errorCode(ex) != ErrorCode.MANDATE_VERSION_CONFLICT) {
                LOGGER.error("Mandate $id not saved: ${ex.message}", ex)
                return edit(mandate, answers, emptyMap(), SAVE_FAILED, model)
            }
            // Changed since the form was shown: saving again, now based on the version just loaded, is the agent's call
            LOGGER.warn("Mandate $id not saved: changed since version ${answers.version}")
            return edit(mandate, answers.copy(version = mandate.version), emptyMap(), SAVE_CONFLICT, model)
        } catch (ex: RestClientException) {
            LOGGER.error("Mandate $id not saved: ${ex.message}", ex)
            return edit(mandate, answers, emptyMap(), SAVE_FAILED, model)
        }
        redirect.addFlashAttribute(OUTCOME, if (mandate.status == MandateStatus.PENDING_APPROVAL) SAVED_UNSENT else SAVED)
        return back(id)
    }

    /** The city isn't editable: only the neighbourhoods are checked against it. */
    private fun neighborhoodErrors(mandate: Mandate, form: MandateEditForm): Map<String, String> =
        sector.errors(mandate.cityId, form.neighborhoodIds).filterKeys { it == "neighborhoodIds" }

    private fun lockedEdit(id: String, reason: String, model: Model): String {
        model.addAttribute("mandateId", id)
        model.addAttribute("locked", reason)
        return VIEW_EDIT
    }

    private fun edit(
        mandate: Mandate,
        answers: MandateEditForm,
        errors: Map<String, String>,
        error: String?,
        model: Model,
    ): String {
        val type = FindPropertyRules.parsePropertyType(answers.propertyType)
        // Names of the city and the chosen neighbourhoods (the select's initial options). Capped: a form shown again
        // with its errors may carry whatever ids were posted.
        val neighborhoodIds = answers.neighborhoodIds.take(FindPropertyRules.MAX_NEIGHBORHOODS)
        val names = lookup("location names of mandate ${mandate.id}") {
            sector.locations(listOf(mandate.cityId) + neighborhoodIds)
        } ?: emptyMap()
        val neighborhoods = neighborhoodIds.mapNotNull { names[it] }

        // The title, number and wording only: no need for the contract, customer and offer.
        model.addAttribute(
            "mandate",
            MandateViews.of(
                mandate,
                null,
                null,
                null,
                names,
                clock.millis(),
                formatter(),
            ),
        )
        model.addAttribute("owner", mandate.mandateType == MandateType.LISTING)
        model.addAttribute("sale", mandate.listingType == ListingType.SALE)
        model.addAttribute("building", FindPropertyRules.buildingSale(mandate.listingType, type))
        // The questions this type asks (#304): the template renders each group and hides the ones it doesn't.
        model.addAttribute("roomsShown", MandateEditRules.showsRooms(answers, mandate))
        model.addAttribute("furnitureShown", MandateEditRules.showsFurniture(answers, mandate))
        model.addAttribute("parkingsShown", MandateEditRules.showsParkings(answers, mandate))
        model.addAttribute("areaShown", MandateEditRules.showsArea(answers, mandate))
        model.addAttribute("mandateId", mandate.id.toString())
        model.addAttribute("city", names[mandate.cityId])
        model.addAttribute("cityId", mandate.cityId)
        model.addAttribute("neighborhoods", neighborhoods)
        model.addAttribute("answers", answers)
        model.addAttribute("errors", errors)
        model.addAttribute("error", error)
        model.addAttribute("currency", formatter().currency())
        model.addAttribute("decimalSeparator", formatter().decimalSeparator())
        model.addAttribute("documentLabels", MandateLabels.byName(MandateLabels.TITLE_DOCUMENT_LABELS))
        model.addAttribute("documentNames", answers.documents)
        model.addAttribute("rate", MandateEditRules.rate(answers, mandate, formatter()))
        model.addAttribute("categoryLabels", MandateLabels.byName(MandateLabels.CATEGORY_LABELS))
        model.addAttribute("propertyTypeLabels", MandateLabels.byName(MandateLabels.PROPERTY_TYPE_LABELS))
        model.addAttribute("furnitureLabels", MandateLabels.byName(MandateLabels.FURNITURE_TYPE_LABELS))
        model.addAttribute("amenityLabels", MandateLabels.AMENITY_LABELS)
        model.addAttribute("movingPeriodLabels", MandateLabels.byName(MandateLabels.MOVE_IN_LABELS))
        model.addAttribute("movingLegend", MandateEditRules.movingLegend(mandate))
        model.addAttribute("leaseTermShown", MandateEditRules.showsLeaseTerm(mandate))
        model.addAttribute("leaseMonths", RentalTerms.LEASE_MONTHS)
        // #448: the wizards' list; "Non renseignée" only while the mandate has none (a nationality is corrected, never
        // cleared).
        model.addAttribute("nationalities", Nationalities.options(tenantContext.getTenant().countryCode))
        model.addAttribute("nationalityUnset", Nationalities.name(mandate.nationality) == null)
        model.addAttribute("summaries", MandateEditRules.summaries(answers, mandate, neighborhoods.map { it.name }, formatter()))
        model.addAttribute(
            "openGroups",
            MandateEditRules.GROUPS.filterValues { fields -> fields.any { it in errors } }.keys,
        )
        return VIEW_EDIT
    }

    private fun render(
        agent: Agent,
        mandate: Mandate,
        end: String?,
        form: MandateEndForm,
        errors: Map<String, String>,
        model: Model,
        dismiss: String? = null,
        stop: String? = null,
    ): String {
        val now = clock.millis()
        // The documents of the mandate start here, with the page's other reads, and are joined at the end: failing,
        // only their section says so.
        val documents = parallel.async {
            lookup("documents of mandate ${mandate.id}") { documentClient.search(mandate.id) }
        }
        // The owner verification (#298) starts with the page's other reads and is joined at the end: only a LISTING
        // mandate in flight asks for it (a SEARCH mandate has no verdict, and the server would answer 400); failing,
        // only its section says so. The verdict is never cached: every page load re-reads it.
        val ownership = if (mandate.mandateType == MandateType.LISTING && mandate.status in MandateRules.ACTIVE) {
            parallel.async {
                lookup("ownership verdict of mandate ${mandate.id}") { mandateClient.ownership(mandate.id) }
            }
        } else {
            null
        }
        // #934: the Lease agreement section exists only on a rental listing mandate Under offer; the read is
        // secondary, failing leaves the section out and the rest of the page unchanged.
        val leaseRead = if (
            mandate.mandateType == MandateType.LISTING &&
            mandate.listingType == ListingType.RENTAL &&
            mandate.status == MandateStatus.UNDER_OFFER
        ) {
            parallel.async {
                lookup("lease agreement of mandate ${mandate.id}") { leaseClient.getForMandate(mandate.id) }
            }
        } else {
            null
        }
        // The page follows a signed search while active or under offer (#557); [matched] stays for the activity line
        // and, in the offer flow, for creating an offer.
        val matched = MatchRules.matched(mandate)
        val tracked = MatchRules.tracked(mandate)
        val matches = if (tracked) matches(mandate) else null
        val visits = if (tracked) mandateVisits(agent, mandate) else null
        val visitListings = visits
            ?.filter { VisitRules.isOpen(VisitRules.asVisit(it), now) }
            ?.let { loadVisitListings(mandate, it) }
        val visitAgents = VisitAgents.ofVisits(agentClient, parallel, agent, visits, visitListings)
        // The search's activity line comes from the mandate stats read model, like the home card; a failed read or
        // all-zero counts leave it out.
        val searchStats = if (matched) {
            lookup("stats of mandate ${mandate.id}") { mandateClient.stats(listOf(mandate.id))[mandate.id] }
                ?.let { SearchStatsView.of(mandate, it) }
                ?.takeIf { it.shown }
        } else {
            null
        }
        val listings = matches?.let { listings(agent, mandate, it) }
        // The search's offers, in one secondary read: each accepted match's card carries its newest. Failing, the
        // cards render without their offer lines and the section says the offers are unavailable: an error is not
        // "Aucune offre". A listing mandate reads the offers it received instead.
        val searchThread = mandate.mandateType == MandateType.SEARCH &&
            mandate.status in setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER)
        val offers = if (searchThread) {
            lookup("offers of mandate ${mandate.id}") { offerClient.search(mandate.id) }
        } else {
            null
        }
        // #738: a CANCELLED mandate approved at least once reads its received offers too, so its history cards keep
        // their offer box; a mandate cancelled before approval has no section and reads none.
        val received = if (MandateRules.receivedOffersShown(mandate)) {
            lookup("offers received by mandate ${mandate.id}") { offerClient.searchByListingMandate(mandate.id) }
        } else {
            null
        }
        // #738: an ended listing mandate's proposal history is consult-only: no transmit-offer action.
        val listingReadOnly = mandate.status in MandateRules.ENDED
        val listingMayAct = !listingReadOnly && mandate.agentId != null && mandate.agentId == agent.id
        // #596: the received offers by match id, each on its client's card; null on a failed read, so that the section
        // flags them unavailable instead of showing an empty list.
        val listingOffers = received?.let {
            ReceivedOfferViews.byMatch(it, mandate.id, formatter(), mayAct = listingMayAct)
        }
        val acceptedOffer = (offers ?: received)?.firstOrNull { it.status == OfferStatus.OWNER_APPROVED }
        // The co-brokerage matches' offers, in one read: what each listing of another agent is worth. Secondary: a
        // failed read leaves the cards without their block.
        val coBrokerageOffers = if (matches != null && listings != null) {
            matches
                .filter { it.coBrokerage && it.status in MatchRules.ORDER && listings.containsKey(it.listingId) }
                .map { it.listingId }
                .distinct()
                .takeIf { it.isNotEmpty() }
                ?.let { ids -> lookup("co-brokerage of listings ${ids.size}") { listingClient.coBrokerage(ids) } }
                .orEmpty()
        } else {
            emptyMap()
        }
        val matchAgents = if (matches != null && listings != null) {
            listingAgents(agent, matches, listings, visitAgents)
        } else {
            emptyMap()
        }
        val listingId = listingId(mandate)
        val listing = listingId?.let { listing(mandate, it) }
        // #632: the listing card's hero, one secondary read: failing, only its placeholder says so. Never for a
        // search or before signature ([MandateRules.listed]): no listing exists there to have photos.
        val listingImages = if (listing != null && MandateRules.listed(mandate)) {
            lookup("images of listing ${listing.id}") { listingClient.images(listing.id) }
        } else {
            null
        }
        // A LISTING mandate's co-brokerage share and its estimate: an arrangement between agents, read with the page's
        // other secondary reads. Failing, the section is left out. A SEARCH mandate's share is never consumed (#525),
        // so its page never asks and renders no section.
        val coBrokerage = if (mandate.mandateType == MandateType.LISTING) {
            lookup("co-brokerage of mandate ${mandate.id}") { mandateClient.coBrokerage(mandate.id) }
        } else {
            null
        }
        // One lookup for the whole page, the listing's place included.
        val locations = locations(
            mandate,
            listing,
            listings?.values.orEmpty() + visitListings?.values.orEmpty(),
        )
        val view = view(mandate, locations, coBrokerage, listing?.publishedAt != null, acceptedOffer)
        model.addAttribute("mandate", view)
        model.addAttribute("stopOpen", stop == "1" && view.renewalStoppable)
        model.addAttribute(
            "receivedOfferSection",
            if (mandate.mandateType == MandateType.LISTING && mandate.status == MandateStatus.CLOSED) {
                ReceivedOfferViews.section(
                    received,
                    mandate,
                    formatter(),
                )
            } else {
                null
            },
        )
        // Built once: the match cards' offer lines, and (through [MatchViews.section]) whose turn each card is.
        val matchOffers = MatchOfferViews.byMatch(
            offers.orEmpty(),
            formatter(),
            reoffer = mandate.status == MandateStatus.APPROVED,
            back = OriginRules.mandate(mandate.id, "matches-title"),
        )
        model.addAttribute("matchOffers", matchOffers)
        if (tracked) {
            val formatter = formatter()
            val cards = VisitCards.of(
                visits,
                visitListings,
                emptyMap(),
                locations,
                now,
                tenantContext.getTenant(),
                formatter,
                agents = visitAgents,
                back = "/mandates/${mandate.id}#matches-title",
            )
            val byMatch = (cards.requested + cards.upcoming)
                .mapNotNull { visit -> visit.matchId?.let { it to visit } }
                .toMap()
            val section = MatchViews.section(
                mandate,
                matches,
                listings,
                byMatch,
                locations,
                today(),
                formatter,
                matchAgents,
                coBrokerageOffers,
                offers = matchOffers,
            ).copy(visitsUnavailable = cards.unavailable, offersUnavailable = offers == null)
            model.addAttribute("matchSection", section)
            model.addAttribute("dismissing", dismissing(section, dismiss))
        }
        model.addAttribute("searchStats", searchStats)
        model.addAttribute("end", end?.takeIf { it == END_CANCEL && view.cancellable })
        model.addAttribute("form", form)
        model.addAttribute("errors", errors)
        model.addAttribute("currency", formatter().currency())
        // #738: active mandates show every sent proposal; ended ones only their answered history. The section is for
        // a LISTING mandate approved at least once that has a listing, whatever the mandate's later status.
        val clients = if (mandate.mandateType == MandateType.LISTING && mandate.approvedAt != null) {
            listing?.let {
                listingClients(
                    agent,
                    mandate,
                    it,
                    listingOffers,
                    coBrokerage,
                    if (listingReadOnly) listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED) else MatchRules.SENT,
                    listingReadOnly,
                    listingMayAct,
                )
            }
        } else {
            null
        }
        val statsListingId = listingId?.takeIf {
            (MandateRules.listed(mandate) && listing?.status == ListingStatus.PUBLISHED) ||
                mandate.status in MandateRules.ENDED
        }
        val listingStats = statsListingId?.let { id ->
            lookup("stats of listing $id") { listingClient.stats(listOf(id))[id] }
                ?.let { ListingStatsView.of(it) }
                ?.takeIf { it.label != null }
        }
        model.addAttribute(
            "mandateListing",
            ListingViews.forMandate(mandate, listingId, listing, locations, listingImages, formatter()),
        )
        model.addAttribute("listingStats", listingStats)
        model.addAttribute("listingProposals", clients?.proposals)
        model.addAttribute(
            "documentSection",
            MandateDocumentViews.section(
                mandate,
                try {
                    documents.join()
                } catch (ex: Exception) {
                    null
                },
                formatter(),
                today(),
            ),
        )
        // Null unless the mandate qualifies: the template then renders no section at all (no empty block).
        model.addAttribute(
            "ownershipSection",
            ownership?.let {
                MandateOwnershipViews.section(
                    mandate,
                    try {
                        it.join()
                    } catch (ex: Exception) {
                        null
                    },
                    listingId,
                )
            },
        )
        model.addAttribute(
            "leaseSection",
            leaseRead?.let {
                LeaseAgreementViews.section(
                    mandate,
                    try {
                        it.join()
                    } catch (ex: Exception) {
                        null
                    },
                    formatter(),
                )
            },
        )
        (model.getAttribute(MandateDocumentController.OUTCOME) as? String)?.let { outcome ->
            documentOutcome(outcome, model.getAttribute(MandateDocumentController.TITLE) as? String, model)
        }
        (model.getAttribute(CO_BROKERAGE_OUTCOME) as? String)?.let { outcome -> coBrokerageOutcome(outcome, model) }
        (model.getAttribute(OUTCOME) as? String)?.let { outcome -> outcome(outcome, view, model) }
        (model.getAttribute(VISIT_OUTCOME) as? String)?.let { outcome -> visitOutcome(outcome, model) }
        (model.getAttribute(MatchController.OUTCOME) as? String)?.let { outcome ->
            matchOutcome(outcome, model.getAttribute(MatchController.LISTING) as? Long, view, model)
        }
        if (model.containsAttribute(OFFER_DELETED)) {
            model.addAttribute("offerOutcomeText", OFFER_DELETED_TEXT)
            model.addAttribute("offerOutcomeStyle", "success")
        }
        return VIEW
    }

    /** The match whose dismiss confirmation is open: only an ACTIVE one shown on the page. */
    private fun dismissing(section: MatchSectionView, dismiss: String?): Long? {
        val id = dismiss?.toLongOrNull() ?: return null
        return id.takeIf { section.matches.any { it.id == id && it.actionable } }
    }

    /** The flash outcome of `MatchController`'s last action. */
    private fun matchOutcome(outcome: String, listingId: Long?, view: MandateView, model: Model) {
        val listing = listingId?.let { "Annonce n° $it" } ?: "Annonce"
        val text = when (outcome) {
            MatchController.PROPOSED -> "$listing envoyée ${view.contact?.let { "à ${it.email}" } ?: view.words.to}."
            MatchController.RESENT -> "$listing renvoyée ${view.contact?.let { "à ${it.email}" } ?: view.words.to}."
            MatchController.DISMISSED -> "$listing rejetée : elle ne vous sera plus proposée pour ce mandat."
            MatchController.RATE_LIMITED -> "Un lien vient d'être envoyé au client. Réessayez dans quelques minutes."
            MatchController.CHANGED -> "Ce bien a changé entre-temps : vérifiez son état avant de recommencer."
            MatchController.FAILED -> "Action impossible pour le moment. Réessayez dans quelques instants."
            else -> return
        }
        model.addAttribute("matchOutcomeText", text)
        model.addAttribute(
            "matchOutcomeStyle",
            when (outcome) {
                MatchController.RATE_LIMITED, MatchController.CHANGED -> "warning"
                MatchController.FAILED -> "error"
                else -> "success"
            },
        )
    }

    /** The signed search's matches, DISMISSED ones included (to count them); null when they can't be searched. */
    private fun matches(mandate: Mandate): List<Match>? =
        lookup("matches of mandate ${mandate.id}") { matchClient.search(listOf(mandate.id), MatchRules.SEARCHED) }

    /**
     * The listings of the matches shown, by id; null when they can't be searched. The own listings and the published
     * ones are read in one lookup (a failure leaves the section unavailable); a stayed accepted match's listing that
     * neither returned (a closed listing the agent may still read) is then read by id, one by one: an unreadable one
     * (another agent's cancelled listing) is left out, and its card renders the plain fallback (#731).
     */
    private fun listings(agent: Agent, mandate: Mandate, matches: List<Match>): Map<Long, ListingSummary>? {
        val ids = matches.filter { it.status in MatchRules.ORDER }.map { it.listingId }.distinct()
        val found = lookup("listings of the matches of mandate ${mandate.id}") {
            (listingClient.searchOwnByIds(ids, agent.id) + listingClient.searchByIds(ids)).associateBy { it.id }
        } ?: return null
        val prefix = "listing %d of a stayed match of mandate ${mandate.id}"
        val closed = matches
            .filter { it.status == MatchStatus.ACCEPTED && !found.containsKey(it.listingId) }
            .map { it.listingId }
            .distinct()
            .mapNotNull { id ->
                lookup(prefix.format(id)) { listingClient.get(id) }
                    ?.let { listing -> listing.id to ListingSummaries.of(listing) }
            }
            .toMap()
        return found + closed
    }

    /**
     * The co-brokerage matches' listing agents, by id: another agent's identity is allowed, its customer never is.
     * Secondary: a failed or missing agent leaves the card its generic "un autre agent" footer.
     */
    private fun listingAgents(
        agent: Agent,
        matches: List<Match>,
        listings: Map<Long, ListingSummary>,
        known: Map<Long, Agent>,
    ): Map<Long, Agent> =
        otherAgents(
            agent,
            matches
                .filter { it.coBrokerage && it.status in MatchRules.ORDER }
                .mapNotNull { listings[it.listingId]?.agentId },
            known,
        )

    /**
     * Other agents, by id, read in parallel; the signed-in agent and unknown ids are skipped, and [known] ones aren't
     * read again. Secondary: an agent that can't be read is left out, and its card renders as "un autre agent".
     */
    private fun otherAgents(
        agent: Agent,
        agentIds: Collection<Long>,
        known: Map<Long, Agent> = emptyMap(),
    ): Map<Long, Agent> {
        val ids = agentIds.filter { it > 0 && it != agent.id }.distinct()
        val cached = ids.mapNotNull { id -> known[id]?.let { id to it } }.toMap()
        val calls = ids.filter { it !in known }.associateWith { id ->
            parallel.async {
                lookup("agent $id") { agentClient.get(id) }
            }
        }
        return cached + calls.mapNotNull { (id, call) ->
            val owner = try {
                call.join()
            } catch (ex: Exception) {
                null
            }
            owner?.let { id to it }
        }.toMap()
    }

    /**
     * The signed search's visits the page counts: open and completed, null when they can't be read. The client may
     * have one open visit per match at most.
     */
    private fun mandateVisits(agent: Agent, mandate: Mandate): List<VisitSummary>? =
        lookup("visits of mandate ${mandate.id}") {
            visitClient.search(agent.id, VisitRules.COUNTED, mandateId = mandate.id)
        }

    /** The visits' listings by id, in one search; null when they can't be read (the cards keep their number only). */
    private fun loadVisitListings(mandate: Mandate, visits: List<VisitSummary>): Map<Long, ListingSummary>? =
        if (visits.isEmpty()) {
            emptyMap()
        } else {
            lookup("listings of the visits of mandate ${mandate.id}") {
                listingClient.searchByIds(visits.map { it.listingId }.distinct()).associateBy { it.id }
            }
        }

    /**
     * The flash outcome of the visit actions on the mandate page, shown at the top of the page: planning a visit for
     * an accepted match ([MandateVisitController]) or confirming a requested one from the visit page
     * ([VisitController]) — the booking, the confirmation, a slot the server refused, the customer's missing
     * WhatsApp for a video visit, or a stale page.
     */
    private fun visitOutcome(outcome: String, model: Model) {
        val text = when (outcome) {
            VISIT_SCHEDULED -> "Visite planifiée : le client a reçu par e-mail la date, l'adresse et son code."
            VISIT_CONFIRMED -> "Visite confirmée : le client a reçu date, adresse et code par e-mail."
            VISIT_INVALID_SLOT -> "Ce créneau n'est plus disponible. Choisissez-en un autre."
            VISIT_WHATSAPP_MISSING -> "Le client n'a pas de numéro WhatsApp : choisissez une visite sur place."
            CHANGED -> "Ce mandat ou ce bien a changé entre-temps : vérifiez son état avant de recommencer."
            FAILED -> "Action impossible pour le moment. Réessayez dans quelques instants."
            else -> return
        }
        model.addAttribute("outcomeText", text)
        model.addAttribute(
            "outcomeStyle",
            when (outcome) {
                VISIT_SCHEDULED, VISIT_CONFIRMED -> "success"
                FAILED -> "error"
                else -> "warning"
            },
        )
    }

    /** The flash outcome of a document's add or delete ([MandateDocumentController]), shown in its section. */
    private fun documentOutcome(outcome: String, title: String?, model: Model) {
        val text = when (outcome) {
            MandateDocumentController.ADDED -> if (title != null) "Document « $title » ajouté." else "Document ajouté."
            MandateDocumentController.DELETED -> "Document supprimé."
            MandateDocumentController.CHANGED -> "Ce document a changé ou n'existe plus."
            MandateDocumentController.FAILED -> "Action impossible pour le moment. Réessayez dans quelques instants."
            else -> return
        }
        model.addAttribute("documentOutcomeText", text)
        model.addAttribute(
            "documentOutcomeStyle",
            when (outcome) {
                MandateDocumentController.CHANGED -> "warning"
                MandateDocumentController.FAILED -> "error"
                else -> "success"
            },
        )
    }

    /** The flash outcome of the last action, worded after the mandate as it is now. */
    private fun outcome(outcome: String, view: MandateView, model: Model) {
        val to = view.contact?.let { "à ${it.email}" } ?: view.words.to
        val text = MandateOutcomes.text(outcome, view.words, to, view.sale) ?: return
        model.addAttribute("outcomeText", text)
        model.addAttribute("outcomeStyle", MandateOutcomes.style(outcome))
    }

    /** The flash outcome of the co-brokerage page ([MandateCoBrokerageController]). */
    private fun coBrokerageOutcome(outcome: String, model: Model) {
        val text = when (outcome) {
            CO_BROKERAGE_SAVED -> "Co-courtage enregistré."
            CHANGED -> "Ce mandat a changé entre-temps : vérifiez son état avant de recommencer."
            FAILED -> "Le co-courtage n'a pas pu être modifié."
            else -> return
        }
        model.addAttribute("outcomeText", text)
        model.addAttribute(
            "outcomeStyle",
            when (outcome) {
                CO_BROKERAGE_SAVED -> "success"
                FAILED -> "error"
                else -> "warning"
            },
        )
    }

    /**
     * The mandate, if the action still applies to it; else null, with the outcome to show: [CHANGED] when it moved
     * on or is gone, [FAILED] when it can't be loaded.
     */
    private fun current(id: Long, redirect: RedirectAttributes, applies: (Mandate) -> Boolean): Mandate? {
        val outcome =
            try {
                val mandate = mandateClient.get(id)
                if (applies(mandate)) return mandate
                CHANGED
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("No mandate $id: ${ex.statusCode}")
                if (ex.statusCode.value() in CHANGED_STATUSES) CHANGED else FAILED
            } catch (ex: RestClientException) {
                LOGGER.error("No mandate $id", ex)
                FAILED
            }
        redirect.addFlashAttribute(OUTCOME, outcome)
        return null
    }

    private fun act(id: Long, outcome: String, redirect: RedirectAttributes, call: () -> Unit): String {
        val result =
            try {
                call()
                outcome
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Mandate $id not $outcome: ${ex.statusCode}")
                when {
                    errorCode(ex) == ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT -> EMAIL_CONFLICT
                    ex.statusCode.value() in CHANGED_STATUSES -> CHANGED
                    else -> FAILED
                }
            } catch (ex: RestClientException) {
                LOGGER.error("Mandate $id not $outcome", ex)
                FAILED
            }
        redirect.addFlashAttribute(OUTCOME, result)
        return back(id)
    }

    private fun back(id: Long): String = "redirect:/mandates/$id"

    private fun errorCode(ex: HttpClientErrorException): String? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code
        } catch (ignored: Exception) {
            null
        }

    private fun locked(model: Model): String {
        model.addAttribute("locked", true)
        return VIEW
    }

    /** The mandate, null when it can't be had or the page doesn't show its status. */
    private fun load(id: Long): Mandate? =
        try {
            mandateClient.get(id).takeIf { it.status in MandateRules.SHOWN }
        } catch (ex: RestClientException) {
            LOGGER.warn("No mandate $id: ${ex.message}")
            null
        }

    /** Each secondary lookup that fails leaves its lines out: only the mandate itself is required. */
    private fun view(
        mandate: Mandate,
        locations: Map<Long, Location>,
        coBrokerage: CoBrokerage?,
        listingPublished: Boolean,
        acceptedOffer: OfferSummary? = null,
    ): MandateView {
        val dealOffer = dealOffer(mandate)
        return MandateViews.of(
            mandate,
            contract(mandate),
            customer(mandate),
            accepted(mandate),
            locations,
            clock.millis(),
            formatter(),
            dealOffer = dealOffer,
            dealOfferUnavailable = mandate.dealOfferId != null && dealOffer == null,
            coBrokerage = coBrokerage,
            listingPublished = listingPublished,
            acceptedOffer = acceptedOffer,
        )
    }

    private fun formatter(): TenantFormatter = TenantFormatter(tenantContext.getTenant())

    /** Today in the tenant's time zone. Like the rest of this controller, only reads `clock.millis()`. */
    private fun today(): LocalDate = formatter().today(Clock.fixed(Instant.ofEpochMilli(clock.millis()), ZoneOffset.UTC))

    private fun contract(mandate: Mandate): Contract? {
        val id = mandate.contractId ?: return null
        return lookup("contract $id of mandate ${mandate.id}") { contractClient.get(id) }
    }

    /**
     * A landlord's mandate: the id of its listing, whatever the listing's status, for a signed mandate
     * ([MandateRules.listed]) or an ended one ([MandateRules.ENDED]) — a closed or cancelled mandate's listing still
     * carries its hosted visits and activity line, and an approved mandate's its *Suivi des correspondances* (#738);
     * null before the listing is created, when the search fails, or for another status or type. *L'annonce* itself
     * ([ListingViews.forMandate]) stays for the signed mandate only.
     */
    private fun listingId(mandate: Mandate): Long? {
        if (mandate.mandateType != MandateType.LISTING) return null
        if (!MandateRules.listed(mandate) && mandate.status !in MandateRules.ENDED) return null
        // A mandate cancelled before approval never had a listing to have (#738)
        if (mandate.status in MandateRules.ENDED && mandate.approvedAt == null) return null
        val agentId = mandate.agentId ?: return null
        return lookup("listing of mandate ${mandate.id}") { listingClient.findIdByMandate(mandate.id, agentId) }
    }

    /**
     * A landlord's listing clients: its *Suivi des correspondances*, whatever the listing's status (#738). Its sent
     * matches in [statuses], the agent's own mandates among theirs, and those mandates' customers, in one read
     * ([MandateDealCandidates.clients]). Null when the matches or mandates can't be had: no section, rather than
     * another agent's client shown as the agent's or the other way round. Customers failing only leave the names out.
     *
     * The visits are read by listing id (agent-scoped) and are secondary: failing, every proposal row still shows,
     * without its visit block, and the section says the visits are unavailable. A stale visit is ignored by
     * [ListingViews.clients]. The hosted visits (`GET /v1/visits/co-brokerage?listing-id=`) are attached to their
     * proposal rows by match id, so the page reads them here, once (only when there are proposals to attach them to),
     * and never renders the removed block.
     *
     * [offers] are another agent's clients' received offers by match id ([ReceivedOfferViews.byMatch], #596): each sits
     * on its client's card and decides the group whose turn it is. The own Buyers' offers are read from their Search
     * mandates' threads, one parallel secondary read each ([ownOffers]): failing any one, every card stays without its
     * offer line and the section says the offers are unavailable, never "Aucune offre". [readOnly] marks an ended
     * mandate's consult-only history; [mayAct] (the signed-in agent holds this mandate and it is active) lets its own
     * Buyers' cards offer *Faire une offre* or *Ouvrir et transmettre* (#918). [mandate] carries the Listing mandate's
     * approval for that eligibility.
     */
    private fun listingClients(
        agent: Agent,
        mandate: Mandate,
        listing: Listing,
        offers: Map<Long, ReceivedOfferCardView>?,
        coBrokerage: CoBrokerage?,
        statuses: List<MatchStatus>,
        readOnly: Boolean,
        mayAct: Boolean,
    ): ListingClientsView? {
        val agentId = agent.id
        val candidates = lookup("proposals of listing ${listing.id}") {
            dealCandidates.clients(listing.id, statuses, agentId)
        } ?: return null
        // Secondary: without them, every proposal row still shows.
        val visits = if (candidates.isEmpty()) {
            emptyList()
        } else {
            lookup("visits of the proposals of listing ${listing.id}") {
                visitClient.searchByListings(agentId, VisitRules.COUNTED, listOf(listing.id), limit = 100)
            }
        }
        // Secondary: failing, every proposal still shows, without its hosted block and without a warning of its own.
        val hosted = if (candidates.isEmpty()) {
            emptyList()
        } else {
            lookup("hosted visits of listing ${listing.id}") {
                visitClient.coBrokerageOnListing(listing.id)
            } ?: emptyList()
        }
        // Secondary: the agents of the other agents' searches, named on their clients' cards.
        val own = candidates.mapNotNull { it.mandate }.filter { it.agentId == agentId }.map { it.id }.toSet()
        // #918: the own Buyers' Offers, read from their Search mandate threads, one parallel read each.
        val ownOffers = if (own.isEmpty()) emptyList() else ownOffers(own.toList())
        val agents = otherAgents(
            agent,
            candidates.map { it.match }
                .filter { it.mandateId !in own && it.status in ListingViews.PROPOSAL_ROWS }
                .map { it.agentId },
        )
        val tenant = tenantContext.getTenant()
        return ListingViews.clients(
            candidates.map { it.match },
            candidates.mapNotNull { it.mandate },
            candidates.mapNotNull { it.customer },
            visits,
            agentId,
            tenant,
            clock.millis(),
            TenantFormatter(tenant),
            agents,
            "/mandates/${listing.mandateId}#proposals-title",
            hostedVisits = hosted,
            coBrokerage = coBrokerage,
            offers = offers,
            readOnly = readOnly,
            listingPublished = listing.status == ListingStatus.PUBLISHED,
            listingMandateId = listing.mandateId,
            ownOffers = ownOffers,
            listingMandateApproved = mandate.status == MandateStatus.APPROVED,
            listingUnderOffer = listing.underOffer,
            mayAct = mayAct,
        )
    }

    private fun ownOffers(ids: List<Long>): List<OfferSummary>? {
        val reads = ids.map { id -> parallel.async { lookup("offers of search mandate $id") { offerClient.search(id) } } }
        val lists = reads.map { it.join() }
        return if (lists.any { it == null }) null else lists.filterNotNull().flatten()
    }

    /** Null when it can't be loaded. */
    private fun listing(mandate: Mandate, id: Long): Listing? =
        lookup("listing $id of mandate ${mandate.id}") { listingClient.get(id) }

    private fun customer(mandate: Mandate): Customer? =
        lookup("customer ${mandate.customerId} of mandate ${mandate.id}") { customerClient.get(mandate.customerId) }

    private fun accepted(mandate: Mandate): AssignmentSummary? =
        lookup("accepted offer of mandate ${mandate.id}") { assignmentClient.accepted(mandate.id) }

    /**
     * The offer a CLOSED mandate closed on (#520), read from `dealOfferId`: a secondary read, failing only shows the
     * page's *Offre indisponible* warning and leaves its main Offer line out. Null for a legacy close (no offer) and
     * for an open mandate.
     */
    private fun dealOffer(mandate: Mandate): Offer? =
        mandate.dealOfferId?.let { lookup("offer $it of mandate ${mandate.id}") { offerClient.get(it) } }

    /**
     * The names of the mandate's city and neighbourhoods, of its matched [listings]' and of its [listing]'s, in one
     * lookup.
     */
    private fun locations(
        mandate: Mandate,
        listing: Listing?,
        listings: Collection<ListingSummary>,
    ): Map<Long, Location> =
        lookup("location names of mandate ${mandate.id}") {
            sector.locations(
                listOf(mandate.cityId) + mandate.neighborhoodIds +
                    listings.flatMap { listOfNotNull(it.cityId, it.neighborhoodId) } +
                    listOfNotNull(listing?.cityId, listing?.neighborhoodId),
            )
        } ?: emptyMap()

    private fun <T> lookup(what: String, call: () -> T?): T? =
        try {
            call()
        } catch (ex: RestClientException) {
            LOGGER.warn("No $what: ${ex.message}")
            null
        }
}
