package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.agent.AgentCardViews
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.mandate.Amenity
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageCallout
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.offer.MatchOfferViews
import com.wutsi.ndopify.npc.ui.offer.OfferLabels
import com.wutsi.ndopify.npc.ui.offer.OfferRules
import com.wutsi.ndopify.npc.ui.offer.ReceivedOfferCardView
import com.wutsi.ndopify.npc.ui.visit.VisitCardView
import com.wutsi.ndopify.npc.ui.visit.VisitCards
import com.wutsi.ndopify.npc.ui.visit.VisitRules
import com.wutsi.ndopify.npc.ui.visit.VisitSlots
import com.wutsi.ndopify.npc.ui.visit.VisitStats
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.visit.dto.CoBrokerageVisitSummary
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.util.Date
import java.util.Locale

/**
 * Builds the checklist page's [ListingView] (the prototype's `sectionSummary`, `sectionState` and `missingSections`).
 * Whether a section is done is ndopify-server's checklist ([ListingRules.done]); the photos only add the counts.
 */
object ListingViews {
    private val ROAD_ACCESS = ListingRules.ROAD_ACCESS

    private val VERIFIED = ListingRules.Tag("Vérifié", "success")
    private val TO_VERIFY = ListingRules.Tag("À vérifier", "warning")
    private val TO_COMPLETE = ListingRules.Tag("À compléter", "warning")
    private val REMARKS_ADDED = ListingRules.Tag("Ajoutées", "success")
    private val OPTIONAL = ListingRules.Tag("Facultatif", "neutral")
    private val TO_FIX = ListingRules.Tag("À corriger", "warning")
    private val TO_CREATE = ListingRules.Tag("À créer", "neutral")

    private const val OTHER_AGENT = "Client d'un autre agent"
    private const val NEW_OFFER = "Faire une offre"
    private const val OPEN_RECEIVED = "Ouvrir et transmettre"

    /** Every sent match has a card in a listing's *Suivi des correspondances* (#738). */
    val PROPOSAL_ROWS: Set<MatchStatus> = MatchRules.SENT.toSet()

    private const val TITLE_PREFIX = "Annonce · "

    /**
     * [images] is null when they couldn't be loaded: the photos' row and the hero image then have no URL.
     * [publicPortalUrl] is the tenant's, the host of a published or closed listing's `url`. [stats] is a published
     * listing's activity, null when it can't be had: no line then. [readOnly] is another agent's lens: the same
     * published sheet, without the public link, the stats, the checklist or the private location. [agent], [backUrl]
     * and [backLabel] place the card and the return link of that lens.
     */
    fun of(
        listing: Listing,
        images: List<ListingImage>?,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
        publicPortalUrl: String? = null,
        stats: ListingStats? = null,
        readOnly: Boolean = false,
        agent: AgentCardView? = null,
        coBrokerage: CoBrokerageCallout? = null,
        backUrl: String = "/mandates/${listing.mandateId}",
        backLabel: String = "← Mandat",
    ): ListingView {
        val editable = ListingRules.editable(listing) && !readOnly
        val sections = ListingRules.sections(listing)
        val required = sections.filter { ListingRules.required(listing, it) }
        val done = required.count { ListingRules.done(listing, it) }
        val left = required.filter { !ListingRules.done(listing, it) }.map { missing(listing, it, images) }
        val published = listing.status == ListingStatus.PUBLISHED
        // #556: the tag and the read-only lens's sentence are the listing page's own; a closed listing never reads it.
        val underOffer = listing.underOffer && published
        // #375: the agent's own VERIFIED listing isn't published yet. The page says so neutrally, without reading
        // whether the publication gate is on or off: another status is before or past that point.
        val publicationHold = !readOnly && listing.status == ListingStatus.VERIFIED
        val rejections = ListingRules.rejections(listing)
        val toFix = rejections.mapNotNull { it.section }.toSet()
        val neighborhood = listing.neighborhoodId?.let { locations[it]?.name }
        val title = title(listing, place(listing, locations))

        return ListingView(
            id = listing.id,
            mandateId = listing.mandateId,
            title = if (readOnly) title.removePrefix(TITLE_PREFIX) else title,
            sale = listing.listingType == ListingType.SALE,
            tag = ListingRules.tag(listing, publicationHold, underOffer),
            status = listing.status,
            underOffer = underOffer,
            createdAt = formatter.date(listing.createdAt),
            panel = when {
                readOnly -> null
                publicationHold -> null
                editable && rejections.isNotEmpty() -> ListingView.PANEL_TO_FIX
                editable -> ListingView.PANEL_DRAFT
                ListingRules.sent(listing.status) -> ListingView.PANEL_SENT
                else -> null
            },
            // No "sent at" on the server: nothing changes a listing while it's checked, so its last change is it
            sentAt = if (ListingRules.sent(listing.status)) formatter.date(listing.modifiedAt) else null,
            rejections = rejections.map { it.reason },
            publishedAt = listing.publishedAt?.let { formatter.date(it) },
            publicUrl = if (!readOnly && listing.status in ListingRules.PUBLIC_STATUSES) publicUrl(listing, publicPortalUrl) else null,
            stats = if (!readOnly && published) ListingStatsView.of(stats)?.label else null,
            rows = if (readOnly) {
                emptyList()
            } else {
                sections.map { section ->
                    ChecklistRow(
                        section = section,
                        label = ListingRules.label(listing, section),
                        url = "/listings/${listing.id}/${ListingRules.slug(section)}",
                        summary = summary(listing, section, neighborhood, images, formatter),
                        state = if (section in toFix) TO_FIX else state(listing, section),
                    )
                }
            },
            progress = if (readOnly) "" else "$done sections sur ${required.size} vérifiées",
            missing = when {
                readOnly -> ""
                left.isEmpty() -> "Tout est vérifié : vous pouvez envoyer l'annonce."
                else -> "Encore à faire : ${left.joinToString(", ")}."
            },
            editable = editable,
            sendable = editable && left.isEmpty(),
            publicationHold = publicationHold,
            readOnly = readOnly,
            published = if (listing.status in ListingRules.PUBLIC_STATUSES) {
                PublishedListingViews.of(listing, images, locations, formatter, owner = !readOnly)
            } else {
                null
            },
            agent = agent,
            coBrokerage = coBrokerage,
            backUrl = backUrl,
            backLabel = backLabel,
        )
    }

    /**
     * The owner's hosted-visit block: soonest first, each with the organizer's standard card (null when it can't be
     * read, so the card says "un autre agent"). Never a customer field. [back] is where the agent's profile link
     * returns; [listingLabels] names the listing on the home and mandate blocks.
     */
    fun visits(
        visits: List<CoBrokerageVisitSummary>,
        agents: Map<Long, Agent>,
        tenant: Tenant,
        formatter: TenantFormatter,
        back: String,
        listingLabels: Map<Long, String> = emptyMap(),
    ): List<ListingVisitView> =
        visits
            .sortedWith(compareBy<CoBrokerageVisitSummary> { it.scheduledAt?.time }.thenBy { it.id })
            .map { summary ->
                val agent = agents[summary.agentId]?.let { AgentCardViews.of(it, back) }?.takeIf { it.name.isNotBlank() }
                val title = listingLabels[summary.listingId]
                visit(summary, agent, title, tenant, formatter)
            }

    /** One hosted visit as a card; [agent] and [listingTitle] null for a proposal card (no agent, no listing line). */
    private fun visit(
        visit: CoBrokerageVisitSummary,
        agent: AgentCardView?,
        listingTitle: String?,
        tenant: Tenant,
        formatter: TenantFormatter,
    ): ListingVisitView =
        ListingVisitView(
            id = visit.id,
            at = visit.scheduledAt?.let { VisitSlots.dateTimeLabel(it, tenant, formatter) }.orEmpty(),
            typeLabel = VisitRules.typeLabel(visit.type),
            inProgress = visit.status == VisitStatus.CHECKED_IN,
            agent = agent,
            listingTitle = listingTitle,
            listingUrl = listingTitle?.let { "/listings/${visit.listingId}" },
            video = visit.type == VisitType.VIDEO,
        )

    /** "Appartement 2 chambres · Bonapriso": the listing's line on the co-brokerage blocks. */
    fun listingLabel(summary: ListingSummary, locations: Map<Long, Location>): String =
        label(
            summary.propertyType,
            summary.rooms,
            summary.units,
            summary.levels,
            summary.listingType,
            summary.neighborhoodId,
            summary.cityId,
            locations,
        )

    fun listingLabel(listing: Listing, locations: Map<Long, Location>): String =
        label(
            listing.propertyType,
            listing.rooms,
            listing.units,
            listing.levels,
            listing.listingType,
            listing.neighborhoodId,
            listing.cityId,
            locations,
        )

    /**
     * "Appartement · 3 chambres"; a building sold as a whole reads "Immeuble · 12 unités · 3 étages" instead, and a
     * count it states none of says so rather than showing nothing. A rented building keeps its rooms.
     */
    fun label(type: PropertyType?, rooms: Int?, units: Int?, levels: Int?, listingType: ListingType?): String {
        val typeLabel = MandateLabels.shortPropertyType(type) ?: "Bien"
        if (type == PropertyType.BUILDING && listingType == ListingType.SALE) {
            return listOf(
                typeLabel,
                units?.let { MatchRules.units(it) } ?: "Nombre d'unités non précisé",
                levels?.let { MatchRules.levels(it) } ?: "Nombre d'étages non précisé",
            ).joinToString(" · ")
        }
        return listOfNotNull(typeLabel, rooms?.let { MatchRules.rooms(it) }).joinToString(" · ")
    }

    private fun label(
        type: PropertyType?,
        rooms: Int?,
        units: Int?,
        levels: Int?,
        listingType: ListingType?,
        neighborhoodId: Long?,
        cityId: Long?,
        locations: Map<Long, Location>,
    ): String {
        val typeLabel = MandateLabels.shortPropertyType(type) ?: "Bien"
        val place = listOfNotNull(neighborhoodId, cityId).firstNotNullOfOrNull { locations[it]?.name }
        if (type == PropertyType.BUILDING && listingType == ListingType.SALE) {
            return listOf(
                typeLabel,
                units?.let { MatchRules.units(it) } ?: "Nombre d'unités non précisé",
                levels?.let { MatchRules.levels(it) } ?: "Nombre d'étages non précisé",
                place,
            ).filterNotNull().joinToString(" · ")
        }
        val roomsLabel = rooms?.let { MatchRules.rooms(it) }
        return listOfNotNull(typeLabel, roomsLabel, place?.let { "· $it" }).joinToString(" ")
    }

    // The prototype's labels of *Le bien*'s types (listing/bien.html), not the mandates'
    private val TYPE_LABELS: Map<PropertyType, String> =
        MandateLabels.PROPERTY_TYPE_LABELS + (PropertyType.BUILDING to "Immeuble entier")

    /** The checkboxes' labels of *Eau, électricité, accès* (listing/equipements.html, not the mandates' wording). */
    val AMENITY_LABELS: Map<String, String> =
        MandateLabels.AMENITY_LABELS - ROAD_ACCESS.toSet() + (Amenity.WATER_TANK.key to "Château d'eau, citerne")

    /**
     * *Le bien*'s types, in the prototype's order, each once: its categories (`data-categories`, space-separated)
     * follow [ListingRules.typeCategories]; a rental is offered no plot of land.
     */
    fun types(sale: Boolean): List<TypeChoice> =
        ListingRules.allTypes(sale).map { type ->
            TypeChoice(
                value = type.name,
                categories = ListingRules.typeCategories(type, sale).joinToString(" "),
                label = TYPE_LABELS.getValue(type),
            )
        }

    /**
     * The photos page's list (the prototype's `initListingPhotos`): what's left to do only while it's a draft. With
     * enough accepted images and none refused, a PHOTOS section still to verify ([photosVerified] false) is missing
     * the photo of the property: the checklist counts plans and maps toward the five, and only a photo makes the
     * section VERIFIED, so no image kind has to be exposed here.
     */
    fun photos(images: List<ListingImage>, editable: Boolean, photosVerified: Boolean): PhotosView {
        val good = good(images)
        val refused = images.size - good
        val left = when {
            !editable -> ""
            refused > 0 -> " · supprimez ${if (refused > 1) "les photos refusées" else "la photo refusée"} et reprenez-la"
            good < ListingRules.MIN_PHOTOS -> " · encore ${ListingRules.MIN_PHOTOS - good} au moins"
            !photosVerified -> " · une photo du bien est encore nécessaire"
            else -> " · c'est suffisant, ajoutez-en si utile"
        }
        return PhotosView(
            photos = images.mapIndexed { i, image ->
                val rejected = image.status == ImageStatus.REJECTED
                val base = image.variants.find { it.width == 480 } ?: image.variants.maxByOrNull { it.width }
                val full = image.variants.maxByOrNull { it.width }
                PhotoView(
                    id = image.id,
                    url = base?.url ?: image.url,
                    alt = "Photo ${i + 1}",
                    note = when {
                        rejected -> image.errorMessage?.ifBlank { null } ?: "Refusée"
                        image.status == ImageStatus.VERIFIED -> "Vérifiée"
                        else -> "Envoyée"
                    },
                    rejected = rejected,
                    deleteLabel = "Supprimer la photo ${i + 1}",
                    fullUrl = full?.url ?: image.url,
                )
            },
            count = plural(good, "photo", "photos") + left,
            full = images.size >= ListingRules.MAX_PHOTOS,
        )
    }

    /** A section's page: its title, the listing it's of, and, once sent, why it's read-only. */
    fun section(
        listing: Listing,
        section: ListingSection,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): SectionView {
        val title =
            title(listing, listing.neighborhoodId?.let { locations[it]?.name } ?: locations[listing.cityId]?.name)
        val heading = ListingRules.label(listing, section)
        val editable = ListingRules.editable(listing)
        val since = when {
            editable -> null
            listing.status == ListingStatus.PUBLISHED ->
                "Annonce publiée" + (listing.publishedAt?.let { " le ${formatter.date(it)}" } ?: "")

            ListingRules.sent(listing.status) -> "Annonce en vérification depuis le ${formatter.date(listing.modifiedAt)}"
            else -> "Annonce fermée"
        }
        return SectionView(
            listingId = listing.id,
            mandateId = listing.mandateId,
            slug = ListingRules.slug(section),
            heading = heading,
            meta = "$title · mandat n° ${listing.mandateId}",
            pageTitle = "$heading · $title — Ndopify Partner Central",
            editable = editable,
            readonlyText = since?.let { "$it : voici ce que vous avez relevé, il ne peut plus être modifié." },
        )
    }

    /**
     * "Indiqué par le propriétaire : …" under each field whose answer isn't the landlord's (the prototype's
     * `syncOwnerHints`), by field ("amenities" for the amenities together); none for what the landlord didn't answer,
     * nor without [mandate].
     */
    fun ownerHints(
        form: ListingSectionForm,
        mandate: Mandate?,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): Map<String, String> {
        mandate ?: return emptyMap()
        val owner = linkedMapOf<String, String?>()

        mandate.neighborhoodIds.firstOrNull()?.let { id ->
            if (form.neighborhoodId?.trim()?.toLongOrNull() != id) owner["neighborhoodId"] = locations[id]?.name
        }
        mandate.propertyCategory.takeIf { it != PropertyCategory.UNKNOWN }?.let { category ->
            if (form.propertyCategory != category.name) owner["propertyCategory"] = MandateLabels.category(category)
        }
        mandate.propertyType?.let { type ->
            if (form.propertyType != type.name) owner["propertyType"] = MandateLabels.PROPERTY_TYPE_LABELS[type]
        }
        mandate.furnitureType?.takeIf { it != FurnitureType.UNKNOWN }?.let { furniture ->
            if (form.furnitureType != furniture.name) owner["furnitureType"] = MandateLabels.FURNITURE_TYPE_LABELS[furniture]
        }
        // "2", or "3+" for 3 or more: shown as the landlord answered it
        mapOf("rooms" to (mandate.rooms to form.rooms), "parkings" to (mandate.parkings to form.parkings))
            .forEach { (field, values) ->
                val (answer, value) = values
                val count = answer?.trim()?.removeSuffix("+")?.toIntOrNull() ?: return@forEach
                if (ListingRules.count(value) != count) owner[field] = answer.trim()
            }
        // A building sale's counts: the same rule as rooms, worded as the landlord answered them.
        mapOf("levels" to (mandate.levels to form.levels), "units" to (mandate.units to form.units))
            .forEach { (field, values) ->
                val (answer, value) = values
                if (answer != null && ListingRules.count(value) != answer) owner[field] = answer.toString()
            }
        mandate.area?.let { area ->
            if (ListingRules.count(form.area) != area) owner["area"] = "${formatter.count(area.toLong())} m²"
        }
        val amenities = Amenity.of(mandate)
        if (amenities.map { it.key }.toSet() != form.amenities()) {
            owner["amenities"] = amenities.joinToString(", ") { it.label }
                .ifEmpty { "aucun équipement" }
        }
        mandate.price.amount.takeIf { it > 0 }?.let { amount ->
            if (form.price?.let { ListingRules.amount(it) } != amount) {
                owner["price"] =
                MandateLabels.price(mandate.price, formatter)
            }
        }
        mapOf(
            "securityDeposit" to (mandate.securityDeposit to form.securityDeposit),
            "advanceRent" to (mandate.advanceRent to form.advanceRent),
        ).forEach { (field, values) ->
            val (months, value) = values
            if (months != null && (ListingRules.count(value) ?: 0) != months) {
                owner[field] = if (months > 0) "$months mois" else "Aucune"
            }
        }
        mandate.availableFrom?.let { date ->
            if (form.availableFrom?.trim() != date.toString()) owner["availableFrom"] = formatter.date(date)
        }

        return owner.mapNotNull { (field, text) -> text?.let { field to "Indiqué par le propriétaire : $it" } }.toMap()
    }

    /**
     * A listing's clients: its *Suivi des correspondances*, one card per sent match given, the visit they asked for
     * inside that card, grouped by what the agent does next — refused and expired cards last in *Terminés* (#738).
     * [matches] are its sent matches, [mandates] the agent's own among the matches' (`NdMandateClient.searchByIds`),
     * and [customers] theirs: a match of any other mandate is another agent's, whose client is never linked and is
     * named only by its received offer's buyer, *Client d'un autre agent* without one. A client whose name can't be
     * had is its mandate's number.
     *
     * A stale visit isn't shown, and a visit of another agent's mandate is ignored. [visits] null is the visits'
     * "unavailable": every proposal still shows, without its visit block, and [ListingClientsView.stats] is null.
     *
     * [hostedVisits] are visits another agent organizes on this listing for its own clients: each sits in its match's
     * card as [ProposalRow.hostedVisit], read-only, and puts the row under *Visites à venir*; joined by match id only,
     * a match id ≤ 0 and a hosted visit without a matching proposal are ignored.
     *
     * [coBrokerage] is the listing's own mandate offer: another agent's client card shows the agent's share and what it
     * would pay ([ProposalRow.coBrokerage]); an own-client card never does.
     *
     * [offers] are the received offers another agent's clients made on the listing, by match id
     * (`ReceivedOfferViews.byMatch`): each sits in its match's card as [ProposalRow.offer] and puts the card in the
     * group whose turn it is. [ownOffers] are the signed-in agent's own Buyers' offers, read from their Search
     * mandates' threads: each own Buyer's Proposal card shows the newest one from its match
     * ([MatchOfferViews.newest]) as [ProposalRow.offer] and groups on that offer's state — a requested Visit still
     * leads. The own Buyer's one action ([ProposalRow.offerAction]) is *Faire une offre* when the Search mandate is
     * `APPROVED` and the Match `ACCEPTED`, the Listing mandate is [listingMandateApproved], the Listing
     * [listingPublished] and not [listingUnderOffer], [mayAct] and not [readOnly], and the Buyer has no offer or only
     * a re-offerable ended one; an offer waiting with the Listing's agent keeps the listing side's link, badge and
     * *Ouvrir et transmettre*. [offers] or [ownOffers] null is the offers' "unavailable": every card stays, without
     * its offer line, and [ProposalsView.offersUnavailable] says so.
     *
     * [readOnly] is a `CLOSED` / `CANCELLED` mandate's consult-only history: carried on [ProposalsView.readOnly] for
     * the template to omit the confirm-visit, transmit-offer and scheduling CTAs, while the data and links stay.
     *
     * A Listing mandate's active published page passes [listingPublished] and its [listingMandateId]: only its own
     * Buyer's accepted Match with no open Visit or hosted Visit, on an approved Search mandate, gets a
     * [ProposalRow.scheduleUrl], never another agent's Buyer, an ended mandate or a failed visits read.
     */
    fun clients(
        matches: List<Match>,
        mandates: Collection<MandateSummary>,
        customers: Collection<CustomerSummary>,
        visits: List<VisitSummary>?,
        agentId: Long,
        tenant: Tenant,
        now: Long,
        formatter: TenantFormatter,
        agents: Map<Long, Agent> = emptyMap(),
        back: String? = null,
        hostedVisits: List<CoBrokerageVisitSummary> = emptyList(),
        coBrokerage: CoBrokerage? = null,
        offers: Map<Long, ReceivedOfferCardView>? = emptyMap(),
        readOnly: Boolean = false,
        listingPublished: Boolean = false,
        listingMandateId: Long? = null,
        ownOffers: List<OfferSummary>? = emptyList(),
        listingMandateApproved: Boolean = false,
        listingUnderOffer: Boolean = false,
        mayAct: Boolean = true,
    ): ListingClientsView {
        val hosted = hostedVisits.filter { it.matchId > 0 }.associateBy { it.matchId }
        val own = mandates.filter { it.agentId == agentId }.associateBy { it.id }
        val names = customers.mapNotNull { customer ->
            val name = listOf(customer.party.firstName, customer.party.lastName).filter { it.isNotBlank() }.joinToString(" ")
            customer.id?.let { id -> name.ifBlank { null }?.let { id to it } }
        }.toMap()
        val owned = visits?.filter { own[it.mandateId] != null }
        val cards = VisitCards.of(
            owned,
            null,
            customers.mapNotNull { customer -> customer.id?.let { it to customer } }.toMap(),
            emptyMap(),
            now,
            tenant,
            formatter,
            back = back,
        )
        val scheduleListing = listingMandateId?.takeIf { !readOnly && listingPublished && !cards.unavailable }
        val byMatch = (cards.requested + cards.upcoming)
            .mapNotNull { visit -> visit.matchId?.let { it to visit } }
            .toMap()
        val visible = matches.filter { it.status in PROPOSAL_ROWS }
        val interested = matches.count { it.status == MatchStatus.ACCEPTED }
        val offersUnavailable = offers == null || ownOffers == null
        val canOffer = mayAct && !readOnly && listingMandateApproved && listingPublished && !listingUnderOffer
        val boxes = visible.associate { match ->
            match.id to offerBox(
                match,
                own[match.mandateId],
                offers?.get(match.id),
                ownOffers,
                offersUnavailable,
                canOffer,
                listingMandateId,
                formatter,
                readOnly,
                mayAct,
            )
        }
        val rows = visible
            .sortedWith(
                compareBy<Match> {
                    group(it, byMatch[it.id], hosted[it.id] != null, own[it.mandateId] != null, boxes[it.id]?.first).ordinal
                }
                    .thenComparator { a, b -> compare(a, b, byMatch, hosted, own, boxes) },
            )
            .map { match ->
                val mandate = own[match.mandateId]
                val visit = byMatch[match.id]
                val received = offers?.get(match.id)
                val box = boxes[match.id]
                // The visit another agent organizes for its own client on this match: read-only, no own visit block.
                val hostedVisit = hosted[match.id]?.let { this.visit(it, null, null, tenant, formatter) }
                val scheduleUrl = if (
                    scheduleListing != null && mandate != null && mandate.status == MandateStatus.APPROVED &&
                    match.status == MatchStatus.ACCEPTED && visit == null && hostedVisit == null
                ) {
                    OriginRules.withBack(
                        "/mandates/${mandate.id}/visits?match=${match.id}",
                        OriginRules.mandate(scheduleListing, "proposal-${match.id}-title"),
                    )
                } else {
                    null
                }
                // Another agent's client: only that agent may be named and linked, and the client only by its
                // received offer's buyer (#596); never its mandate.
                ProposalRow(
                    matchId = match.id,
                    client = when {
                        mandate != null -> names[mandate.customerId] ?: "Mandat n° ${mandate.id}"
                        else -> received?.buyerName ?: OTHER_AGENT
                    },
                    url = mandate?.let { "/mandates/${it.id}#matches-title" },
                    otherAgent = mandate == null,
                    agent = if (mandate == null && back != null) {
                        agents[match.agentId]
                            ?.let { AgentCardViews.of(it, back) }
                            ?.takeIf { it.name.isNotBlank() }
                    } else {
                        null
                    },
                    tag = MatchRules.tag(match),
                    interested = match.status == MatchStatus.ACCEPTED,
                    sent = if (visit != null || hostedVisit != null) {
                        match.proposedAt?.let { "Envoyé le ${formatter.date(it)}" }.orEmpty()
                    } else {
                        MatchRules.answer(match, formatter).orEmpty()
                    },
                    coBrokerage = if (mandate == null) {
                        coBrokerage?.let { CoBrokerageLabels.own(it, formatter) }
                    } else {
                        null
                    },
                    visit = visit,
                    scheduleUrl = scheduleUrl,
                    hostedVisit = hostedVisit,
                    offer = box?.first,
                    offerAction = box?.second,
                    group = group(match, visit, hostedVisit != null, mandate != null, box?.first),
                )
            }
        return ListingClientsView(
            proposals = ProposalsView(
                rows = rows,
                readOnly = readOnly,
                visitsUnavailable = cards.unavailable,
                offersUnavailable = offersUnavailable,
            ),
            stats = VisitStats.of(visits, now),
            interested = interested,
        )
    }

    private fun offerBox(
        match: Match,
        mandate: MandateSummary?,
        received: ReceivedOfferCardView?,
        ownOffers: List<OfferSummary>?,
        offersUnavailable: Boolean,
        canOffer: Boolean,
        listingMandateId: Long?,
        formatter: TenantFormatter,
        readOnly: Boolean,
        mayAct: Boolean,
    ): Pair<ProposalOfferLineView?, ProposalOfferActionView?> {
        if (offersUnavailable) return null to null
        val origin = listingMandateId?.let { OriginRules.mandate(it, "proposal-${match.id}-title") }
        if (mandate == null) {
            val line = received?.let {
                ProposalOfferLineView(it.offerId, it.number, it.href, it.tag, it.price, it.date, it.status, it.ended)
            }
            val action = received?.takeIf { it.transmittable && !readOnly }?.let {
                ProposalOfferActionView(it.href, OPEN_RECEIVED, "offer-send")
            }
            return line to action
        }
        val newest = MatchOfferViews.newest(ownOffers.orEmpty().filter { it.matchId == match.id })
        val fellThrough = newest != null && OfferRules.fellThrough(newest.status, newest.closedAt, newest.closeReason)
        val reofferable = newest != null && (newest.status in OfferLabels.REOPENING || fellThrough)
        val listingSide = newest?.status == OfferStatus.WITH_AGENT
        val line = newest?.let {
            val closed = OfferRules.ended(it.status, it.closedAt) && !fellThrough
            ProposalOfferLineView(
                offerId = it.id,
                number = it.number,
                href = if (listingSide) {
                    OriginRules.withBack("/mandates/$listingMandateId/offers-received/${it.id}", origin)
                } else {
                    OriginRules.withBack("/offers/${it.id}", origin)
                },
                tag = if (listingSide) {
                    OfferRules.receivedTag(it.status)
                } else {
                    OfferRules.tag(it.status, closed = closed, fallThrough = fellThrough)
                },
                price = OfferLabels.price(it, formatter),
                date = OfferLabels.date(it, formatter),
                status = it.status,
                ended = OfferRules.ended(it.status, it.closedAt),
                reofferable = reofferable,
            )
        }
        val canMakeOffer = canOffer && mandate.status == MandateStatus.APPROVED && match.status == MatchStatus.ACCEPTED &&
            (newest == null || reofferable)
        val action = when {
            listingSide -> line?.takeIf { mayAct && !readOnly }?.let {
                ProposalOfferActionView(it.href, OPEN_RECEIVED, "offer-send")
            }
            canMakeOffer -> ProposalOfferActionView(
                OriginRules.withBack("/mandates/${mandate.id}/offers/new?match=${match.id}", origin),
                NEW_OFFER,
                "offer-new",
            )
            else -> null
        }
        return line to action
    }

    private fun group(
        match: Match,
        visit: VisitCardView?,
        hosted: Boolean,
        ownBuyer: Boolean,
        offer: ProposalOfferLineView?,
    ): ProposalGroup =
        when {
            match.status == MatchStatus.REJECTED || match.status == MatchStatus.EXPIRED -> ProposalGroup.ENDED
            visit?.status == VisitStatus.REQUESTED -> ProposalGroup.REQUESTED
            ownBuyer && offer != null -> ownGroup(offer) ?: listingGroup(match, visit, hosted, offer)
            else -> listingGroup(match, visit, hosted, offer)
        }

    private fun ownGroup(offer: ProposalOfferLineView): ProposalGroup? = when (offer.status) {
        OfferStatus.DRAFT, OfferStatus.BUYER_SIGNED, OfferStatus.BUYER_REFUSED, OfferStatus.OWNER_REFUSED,
        OfferStatus.EXPIRED, OfferStatus.WITHDRAWN -> ProposalGroup.TO_DO

        OfferStatus.OWNER_APPROVED -> when {
            offer.ended && offer.reofferable -> ProposalGroup.TO_DO
            !offer.ended -> ProposalGroup.UNDER_OFFER
            else -> null
        }

        OfferStatus.AWAITING_BUYER, OfferStatus.WITH_AGENT, OfferStatus.WITH_OWNER,
        OfferStatus.CLOSED_BY_ACCEPTANCE -> ProposalGroup.WAITING

        else -> null
    }

    private fun listingGroup(
        match: Match,
        visit: VisitCardView?,
        hosted: Boolean,
        offer: ProposalOfferLineView?,
    ): ProposalGroup =
        when {
            offer?.status == OfferStatus.WITH_AGENT -> ProposalGroup.TO_DO
            offer?.status == OfferStatus.AWAITING_BUYER || offer?.status == OfferStatus.WITH_OWNER -> ProposalGroup.WAITING
            offer?.status == OfferStatus.OWNER_APPROVED && !offer.ended -> ProposalGroup.UNDER_OFFER
            visit != null && visit.status in setOf(VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN) -> ProposalGroup.UPCOMING
            hosted -> ProposalGroup.UPCOMING
            match.status == MatchStatus.ACCEPTED -> ProposalGroup.INTERESTED
            else -> ProposalGroup.WAITING
        }

    /**
     * Requested visits soonest expiry first, upcoming visits soonest first, the rest latest answer first. The offer
     * picks a row's branch exactly as [group] does, so the ordering inside a group follows that group.
     */
    private fun compare(
        a: Match,
        b: Match,
        visits: Map<Long, VisitCardView>,
        hosted: Map<Long, CoBrokerageVisitSummary>,
        own: Map<Long, MandateSummary>,
        boxes: Map<Long, Pair<ProposalOfferLineView?, ProposalOfferActionView?>?>,
    ): Int =
        when (group(a, visits[a.id], hosted[a.id] != null, own[a.mandateId] != null, boxes[a.id]?.first)) {
            ProposalGroup.REQUESTED -> compareNullable(visits[a.id]?.expiresAt, visits[b.id]?.expiresAt)
            ProposalGroup.UPCOMING -> compareNullable(upcomingAt(a.id, visits, hosted), upcomingAt(b.id, visits, hosted))
            else -> compareDescending(a.answeredAt?.time ?: a.proposedAt?.time, b.answeredAt?.time ?: b.proposedAt?.time)
        }

    /** A UPCOMING row's own visit's `at`, or else its hosted visit's `scheduledAt` (epoch ms). */
    private fun upcomingAt(id: Long, visits: Map<Long, VisitCardView>, hosted: Map<Long, CoBrokerageVisitSummary>): Long? =
        visits[id]?.at ?: hosted[id]?.scheduledAt?.time

    /** Nulls last. */
    private fun compareNullable(a: Long?, b: Long?): Int =
        when {
            a == null && b == null -> 0
            a == null -> 1
            b == null -> -1
            else -> a.compareTo(b)
        }

    /** Latest first, nulls last. */
    private fun compareDescending(a: Long?, b: Long?): Int =
        when {
            a == null && b == null -> 0
            a == null -> 1
            b == null -> -1
            else -> b.compareTo(a)
        }

    /** The listing's place name for its title: its neighbourhood's, else its city's (known or not). */
    private fun place(listing: Listing, locations: Map<Long, Location>): String? =
        listing.neighborhoodId?.let { locations[it]?.name } ?: locations[listing.cityId]?.name

    /**
     * The *L'annonce* section of [mandate] (#632, #721); null for a mandate that has none to have: a search, or a
     * landlord's not signed yet. [listingId] is null before it's created, and the section then holds only the
     * creation control. [listing] is also null when it can't be loaded: the shared Listing card then renders
     * [ListingCards.unavailable] (*Photo indisponible* and the fallback title). [images] is null when they couldn't be
     * loaded: the card says *Photo indisponible*, never a broken image. [editUrl] is the section head's
     * *Modifier l'annonce* link, only on a draft ([ListingRules.editable]).
     */
    fun forMandate(
        mandate: Mandate,
        listingId: Long?,
        listing: Listing?,
        locations: Map<Long, Location>,
        images: List<ListingImage>?,
        formatter: TenantFormatter,
    ): MandateListingView? {
        if (!MandateRules.listed(mandate)) return null

        val createUrl = "/mandates/${mandate.id}/listing"
        if (listingId == null) return MandateListingView(createUrl)

        val url = "/listings/$listingId"
        val card = if (listing != null) {
            ListingCards.of(listing, url, place(listing, locations), images, formatter)
        } else {
            ListingCards.unavailable(listingId, url)
        }
        val editUrl = if (listing != null && ListingRules.editable(listing)) url else null
        return MandateListingView(createUrl, card, editUrl)
    }

    /**
     * The card's line of [mandate] in the Espace agent (the prototype's `fillListingLine`); null for a mandate that
     * has no listing to have. [listing] is null before it's created. A summary has no `errorCodes`: a listing sent
     * back to fix is "Brouillon" here, "À corriger" once opened. "Annonce", without its number, to fit one line on a
     * phone with its tag.
     */
    fun line(mandate: Mandate, listing: ListingSummary?, formatter: TenantFormatter): ListingLineView? =
        if (MandateRules.listed(mandate)) {
            line(mandate.id, listing?.id, listing?.let { ListingRules.tag(it.status) }, listing?.publishedAt, formatter)
        } else {
            null
        }

    // A published listing's tag has its date, as on the listing page: "Publiée le …"
    private fun line(
        mandateId: Long,
        listingId: Long?,
        tag: ListingRules.Tag?,
        publishedAt: Date?,
        formatter: TenantFormatter,
    ): ListingLineView {
        if (listingId == null) return ListingLineView("Annonce", "/mandates/$mandateId", TO_CREATE)

        val dated = if (tag != null && tag == ListingRules.tag(ListingStatus.PUBLISHED) && publishedAt != null) {
            tag.copy(label = "${tag.label} le ${formatter.date(publishedAt)}")
        } else {
            tag
        }
        // "Annonce", without its number, to fit one line on a phone with its tag (the card's line).
        return ListingLineView("Annonce", "/listings/$listingId", dated)
    }

    // "https://ndopify.com" + "/douala/bonapriso/listing/123/maison-a-louer"
    private fun publicUrl(listing: Listing, publicPortalUrl: String?): String? {
        val path = listing.url?.trim()?.ifEmpty { null } ?: return null
        val host = publicPortalUrl?.trim()?.trimEnd('/')?.ifEmpty { null } ?: return null
        return host + (if (path.startsWith("/")) path else "/$path")
    }

    private fun title(listing: Listing, place: String?): String =
        TITLE_PREFIX + ListingCards.title(listing.propertyType, place)

    // "Emplacement", or what the photos lack: "la photo refusée, 3 photos"
    private fun missing(listing: Listing, section: ListingSection, images: List<ListingImage>?): String {
        val label = ListingRules.label(listing, section)
        if (section != ListingSection.PHOTOS || images == null) return label

        val good = good(images)
        val refused = images.size - good
        val short = ListingRules.MIN_PHOTOS - good
        return listOfNotNull(
            when {
                refused > 1 -> "les photos refusées"
                refused == 1 -> "la photo refusée"
                else -> null
            },
            if (short > 0) plural(short, "photo", "photos") else null,
        ).joinToString(", ").ifEmpty { label }
    }

    private fun summary(
        listing: Listing,
        section: ListingSection,
        neighborhood: String?,
        images: List<ListingImage>?,
        formatter: TenantFormatter,
    ): String = when (section) {
        ListingSection.LOCATION ->
            listOfNotNull(neighborhood, listing.landmark ?: "Point de repère à noter").joinToString(" · ")

        ListingSection.GPS ->
            if (listing.latitude != null && listing.longitude != null) {
                String.format(Locale.US, "%.5f, %.5f", listing.latitude, listing.longitude)
            } else {
                "À relever devant l'entrée du bien"
            }

        ListingSection.PROPERTY -> if (ListingRules.soldBuilding(listing)) {
            listOfNotNull(
                listing.propertyType?.let { MandateLabels.PROPERTY_TYPE_LABELS[it] },
                listing.levels?.let { MatchRules.levels(it) },
                listing.units?.let { MatchRules.units(it) },
                listing.area?.let { "${formatter.count(it.toLong())} m²" },
            ).joinToString(" · ")
        } else {
            listOfNotNull(
                listing.propertyType?.let { MandateLabels.PROPERTY_TYPE_LABELS[it] },
                listing.rooms?.let { plural(it, "chambre", "chambres") },
                listing.area?.let { "${formatter.count(it.toLong())} m²" },
            ).joinToString(" · ")
        }

        ListingSection.AMENITIES -> {
            val checked = Amenity.of(listing).map { it.key }
            val road = checked.firstOrNull { it in ROAD_ACCESS }
            val others = checked.count { it !in ROAD_ACCESS }
            listOf(
                road?.let { MandateLabels.AMENITY_LABELS[it] } ?: "Accès à préciser",
                if (others > 0) plural(others, "équipement", "équipements") else "aucun équipement",
            ).joinToString(" · ")
        }

        ListingSection.TERMS -> {
            if (listing.listingType == ListingType.SALE) {
                // A seller's asking price only: no rent, no deposit (rental terms saved before are never shown)
                MandateLabels.price(
                    Money(listing.price, listing.currencyCode, listing.pricePeriodicityType),
                    formatter,
                )
            } else {
                val rent = MandateLabels.price(
                    Money(listing.price, listing.currencyCode, PeriodicityType.MONTHLY),
                    formatter,
                )
                rent + (listing.securityDeposit?.let { if (it > 0) " · caution $it mois" else " · sans caution" } ?: "")
            }
        }

        ListingSection.PHOTOS -> images?.let {
            val good = good(it)
            (if (good > 0) plural(good, "photo", "photos") else "Aucune photo") +
                (if (good < ListingRules.MIN_PHOTOS) " · ${ListingRules.MIN_PHOTOS} au moins" else "")
        } ?: ""

        else -> listing.agentRemarks ?: "Aucune remarque"
    }

    private fun state(listing: Listing, section: ListingSection): ListingRules.Tag = when {
        section == ListingSection.REMARKS && !ListingRules.required(listing, section) ->
            if (listing.agentRemarks != null) REMARKS_ADDED else OPTIONAL

        ListingRules.done(listing, section) -> VERIFIED
        section == ListingSection.PHOTOS -> TO_COMPLETE
        else -> TO_VERIFY
    }

    // A photo refused by the check is deleted (or replaced) before sending again
    private fun good(images: List<ListingImage>): Int = images.count { it.status != ImageStatus.REJECTED }

    private fun plural(n: Int, one: String, many: String): String = "$n ${if (n > 1) many else one}"
}
