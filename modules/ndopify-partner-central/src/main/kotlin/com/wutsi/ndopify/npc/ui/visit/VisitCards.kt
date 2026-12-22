package com.wutsi.ndopify.npc.ui.visit

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.agent.AgentCardViews
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.visit.dto.Visit
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.time.Instant
import java.time.LocalDate
import java.util.Date

/**
 * Builds the visits' cards after the prototype's `renderVisits` and `fillVisit`: the Espace agent's *Visites* section,
 * and, on a mandate page, the visits attached to the cards of a signed search or of a landlord's published listing.
 * The requests still open (48 h floor and requested slot), soonest expiry first, and the visits to come. The ended
 * visits at or after [endedFrom] form two more groups, newest ended first: the expired requests, labelled with their
 * requested slot, and the completed visits, labelled with their scheduled slot; a null [endedFrom] builds no grace
 * group (the mandate and listing pages). A requested visit past its expiry and a confirmed one past its `+ 4 h`
 * window are dropped even when ndopify-server's job hasn't moved them yet. Each card's page link carries [back] as
 * its encoded origin (`?back=...`), and its agent's profile link returns there too.
 * [listings] and [customers] are secondary: null or a missing entry only leaves that line out.
 */
object VisitCards {
    private const val URGENT = 12 * 3_600_000L
    private const val PREVIEW = 4

    fun of(
        visits: List<VisitSummary>?,
        listings: Map<Long, ListingSummary>?,
        customers: Map<Long, CustomerSummary>,
        locations: Map<Long, Location>,
        now: Long,
        tenant: Tenant,
        formatter: TenantFormatter,
        agents: Map<Long, Agent> = emptyMap(),
        back: String? = null,
        endedFrom: Instant? = null,
    ): VisitCardsView {
        if (visits == null) {
            return VisitCardsView(emptyList(), emptyList(), unavailable = true)
        }

        val today = VisitSlots.localDate(Date(now), tenant)
        val days = VisitSlots.days(today, formatter)
        val times = VisitSlots.times()
        val requested = visits
            .map { VisitRules.asVisit(it) }
            .filter { it.status == VisitStatus.REQUESTED && VisitRules.isOpen(it, now) }
            .sortedBy { VisitRules.expiresAt(it) }
            .map { visit ->
                val expiresAt = VisitRules.expiresAt(visit)
                val left = expiresAt - now
                val label = VisitSlots.dateTimeLabel(visit.requestedAt, tenant, formatter)
                val requestedDay = VisitSlots.localDate(visit.requestedAt, tenant).toString()
                val requestedTime = VisitSlots.localTime(visit.requestedAt, tenant).toString()
                val dayValid = days.any { it.value == requestedDay }
                val timeValid = times.any { it.first == requestedTime }
                val listingAgent = coBrokerage(visit, listings)
                val visitUrl = OriginRules.withBack("/visits/${visit.id}", back)
                VisitCardView(
                    id = visit.id,
                    visitUrl = visitUrl,
                    scheduleUrl = back?.let { OriginRules.withBack("/visits/${visit.id}/schedule", it) },
                    matchId = visit.matchId,
                    customerName = name(customers[visit.customerId]),
                    coBrokerage = listingAgent,
                    agent = if (listingAgent) agent(visit, listings, agents, back) else null,
                    type = VisitRules.typeLabel(visit.type),
                    video = visit.type == VisitType.VIDEO,
                    status = visit.status,
                    kindLabel = visitKind(visit.status, visit.type == VisitType.VIDEO),
                    whenText = whenText(visit, label, formatter),
                    tag = null,
                    stateTag = VisitRules.tag(VisitRules.Panel.REQUESTED),
                    whenLabel = label,
                    at = VisitRules.timeOf(visit),
                    listing = listing(visit, listings, locations),
                    expiresAt = expiresAt,
                    expiresIn = VisitRules.expiresIn(left),
                    urgent = left < URGENT,
                    days = days,
                    times = times,
                    selectedDay = if (dayValid) requestedDay else days.first().value,
                    selectedTime = if (timeValid) requestedTime else times.first().first,
                    requestedSlotValid = dayValid && timeValid,
                )
            }

        val upcoming = visits
            .map { VisitRules.asVisit(it) }
            .filter { it.status != VisitStatus.REQUESTED && VisitRules.isOpen(it, now) }
            .sortedWith(compareBy(nullsLast()) { it.scheduledAt?.time })
            .map { visit ->
                val label = whenLabel(visit, today, tenant, formatter)
                val listingAgent = coBrokerage(visit, listings)
                val visitUrl = OriginRules.withBack("/visits/${visit.id}", back)
                VisitCardView(
                    id = visit.id,
                    visitUrl = visitUrl,
                    matchId = visit.matchId,
                    customerName = name(customers[visit.customerId]),
                    coBrokerage = listingAgent,
                    agent = if (listingAgent) agent(visit, listings, agents, back) else null,
                    type = VisitRules.typeLabel(visit.type),
                    video = visit.type == VisitType.VIDEO,
                    status = visit.status,
                    kindLabel = visitKind(visit.status, visit.type == VisitType.VIDEO),
                    whenText = whenText(visit, label, formatter),
                    tag = VisitRules.tag(VisitRules.panel(visit, now)),
                    stateTag = VisitRules.tag(VisitRules.panel(visit, now)),
                    whenLabel = label,
                    at = VisitRules.timeOf(visit),
                    listing = listing(visit, listings, locations),
                    expiresAt = null,
                    expiresIn = null,
                    urgent = false,
                )
            }

        val expired = if (endedFrom == null) {
            emptyList()
        } else {
            visits
                .map { VisitRules.asVisit(it) }
                .filter { it.status == VisitStatus.EXPIRED && VisitRules.inGrace(it, endedFrom) }
                .sortedByDescending { VisitRules.endedAt(it) ?: Long.MIN_VALUE }
                .map { visit ->
                    endedCard(
                        visit = visit,
                        label = VisitSlots.dateTimeLabel(visit.requestedAt, tenant, formatter),
                        panel = VisitRules.Panel.EXPIRED,
                        listings = listings,
                        customers = customers,
                        locations = locations,
                        agents = agents,
                        back = back,
                        formatter = formatter,
                    )
                }
        }

        val completed = if (endedFrom == null) {
            emptyList()
        } else {
            visits
                .map { VisitRules.asVisit(it) }
                .filter { it.status == VisitStatus.COMPLETED && VisitRules.inGrace(it, endedFrom) }
                .sortedByDescending { VisitRules.endedAt(it) ?: Long.MIN_VALUE }
                .map { visit ->
                    endedCard(
                        visit = visit,
                        label = VisitRules.whenLabel(
                            visit.scheduledAt ?: visit.checkedOutAt ?: visit.requestedAt,
                            today,
                            tenant,
                            formatter,
                        ),
                        panel = VisitRules.Panel.COMPLETED,
                        listings = listings,
                        customers = customers,
                        locations = locations,
                        agents = agents,
                        back = back,
                        formatter = formatter,
                    )
                }
        }

        val ongoing = upcoming.filter { it.status == VisitStatus.CHECKED_IN }
        val groups = group(upcoming.filter { it.status != VisitStatus.CHECKED_IN }, today, tenant, formatter)
        val (preview, more) = split(groups, PREVIEW)

        return VisitCardsView(
            requested = requested,
            upcoming = upcoming,
            ongoing = ongoing,
            upcomingGroups = groups,
            upcomingPreviewGroups = preview,
            upcomingMoreGroups = more,
            upcomingMoreCount = more.sumOf { it.visits.size },
            expired = expired,
            completed = completed,
        )
    }

    /** A card of an ended visit in the grace window: its state tag in both tag slots, with no deadline left. */
    private fun endedCard(
        visit: Visit,
        label: String,
        panel: VisitRules.Panel,
        listings: Map<Long, ListingSummary>?,
        customers: Map<Long, CustomerSummary>,
        locations: Map<Long, Location>,
        agents: Map<Long, Agent>,
        back: String?,
        formatter: TenantFormatter,
    ): VisitCardView {
        val tag = VisitRules.tag(panel)
        val listingAgent = coBrokerage(visit, listings)
        val visitUrl = OriginRules.withBack("/visits/${visit.id}", back)
        return VisitCardView(
            id = visit.id,
            visitUrl = visitUrl,
            matchId = visit.matchId,
            customerName = name(customers[visit.customerId]),
            coBrokerage = listingAgent,
            agent = if (listingAgent) agent(visit, listings, agents, back) else null,
            type = VisitRules.typeLabel(visit.type),
            video = visit.type == VisitType.VIDEO,
            status = visit.status,
            kindLabel = visitKind(visit.status, visit.type == VisitType.VIDEO),
            whenText = whenText(visit, label, formatter),
            tag = tag,
            stateTag = tag,
            whenLabel = label,
            at = VisitRules.timeOf(visit),
            listing = listing(visit, listings, locations),
            expiresAt = null,
            expiresIn = null,
            urgent = false,
        )
    }

    /** Groups consecutive upcoming visits by day, in the order they were sorted. */
    private fun group(
        cards: List<VisitCardView>,
        today: LocalDate,
        tenant: Tenant,
        formatter: TenantFormatter,
    ): List<VisitGroupView> =
        cards.groupBy { dayLabel(it, today, tenant, formatter) }
            .map { (label, visits) -> VisitGroupView(label, visits) }

    private fun dayLabel(card: VisitCardView, today: LocalDate, tenant: Tenant, formatter: TenantFormatter): String {
        val at = card.at ?: return "Plus tard"
        val date = VisitSlots.localDate(Date(at), tenant)
        return when (date) {
            today -> "Aujourd'hui"
            today.plusDays(1) -> "Demain"
            else -> formatter.date(date, "EEE d MMMM")
        }
    }

    /** The first [limit] cards, and the rest, without splitting a group when it fits. */
    private fun split(
        groups: List<VisitGroupView>,
        limit: Int,
    ): Pair<List<VisitGroupView>, List<VisitGroupView>> {
        val preview = mutableListOf<VisitGroupView>()
        val more = mutableListOf<VisitGroupView>()
        var shown = 0
        groups.forEach { group ->
            when {
                shown >= limit -> more += group
                shown + group.visits.size <= limit -> {
                    preview += group
                    shown += group.visits.size
                }

                else -> {
                    val take = limit - shown
                    preview += group.copy(visits = group.visits.take(take))
                    more += group.copy(visits = group.visits.drop(take))
                    shown = limit
                }
            }
        }
        return preview to more
    }

    /**
     * The state itself, since a card with a visit hides its header tag (the prototype's `visitKind`). A COMPLETED
     * visit reaches these cards through the ended grace group, where its *Visité* wording applies.
     */
    private fun visitKind(status: VisitStatus, video: Boolean): String =
        when (status) {
            VisitStatus.REQUESTED -> if (video) "Visite vidéo demandée" else "Visite demandée"
            VisitStatus.CONFIRMED -> if (video) "Visite vidéo confirmée" else "Visite confirmée"
            VisitStatus.CHECKED_IN -> if (video) "Visite vidéo en cours" else "Visite en cours"
            VisitStatus.COMPLETED -> if (video) "Visité en vidéo" else "Visité"
            else -> if (video) "Visite vidéo" else "Visite"
        }

    private fun whenText(visit: Visit, whenLabel: String, formatter: TenantFormatter): String =
        when (visit.status) {
            VisitStatus.REQUESTED -> "pour le $whenLabel"
            VisitStatus.CHECKED_IN -> visit.checkedInAt?.let { "depuis ${formatter.time(it)}" } ?: "en cours"
            else -> "le $whenLabel"
        }

    private fun whenLabel(visit: Visit, today: LocalDate, tenant: Tenant, formatter: TenantFormatter): String {
        if (visit.status == VisitStatus.CHECKED_IN) {
            val at = visit.checkedInAt
            if (at != null) return "En cours depuis ${formatter.time(at)}"
        }
        return VisitRules.whenLabel(visit.scheduledAt ?: visit.requestedAt, today, tenant, formatter)
    }

    /**
     * True when the visit is on another agent's listing: the card ends with the standard agent footer. False for an
     * own-inventory visit or when the listings couldn't be read.
     */
    private fun coBrokerage(visit: Visit, listings: Map<Long, ListingSummary>?): Boolean {
        val listing = listings?.get(visit.listingId) ?: return false
        return listing.agentId != visit.agentId
    }

    /**
     * The standard card of the other agent the visit is with, its profile link back to [back]; null when it can't be
     * read or has no name (the footer then says "un autre agent"). Also null when [back] is null: a page that doesn't
     * show the footer doesn't read the agent.
     */
    private fun agent(
        visit: Visit,
        listings: Map<Long, ListingSummary>?,
        agents: Map<Long, Agent>,
        back: String?,
    ): AgentCardView? {
        if (back == null) return null
        val listing = listings?.get(visit.listingId) ?: return null
        val agent = agents[listing.agentId] ?: return null
        return AgentCardViews.of(agent, back).takeIf { it.name.isNotBlank() }
    }

    private fun name(customer: CustomerSummary?): String =
        listOf(
            customer?.party?.firstName?.trim().orEmpty(),
            customer?.party?.lastName?.trim().orEmpty(),
        )
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifEmpty { "Client" }

    private fun listing(
        visit: Visit,
        listings: Map<Long, ListingSummary>?,
        locations: Map<Long, Location>,
    ): String {
        val listing = listings?.get(visit.listingId)
        val title = listing?.let { line(it, locations) } ?: "Annonce n° ${visit.listingId}"
        return "${VisitRules.typeLabel(visit.type)} · $title"
    }

    private fun line(listing: ListingSummary, locations: Map<Long, Location>): String {
        val type = MandateLabels.shortPropertyType(listing.propertyType) ?: "Bien"
        val rooms = listing.rooms?.let { MatchRules.rooms(it) }
        val place = listOfNotNull(listing.neighborhoodId, listing.cityId)
            .firstNotNullOfOrNull { locations[it]?.name }
        return listOfNotNull(type, rooms, place?.let { "· $it" }).joinToString(" ")
    }
}
