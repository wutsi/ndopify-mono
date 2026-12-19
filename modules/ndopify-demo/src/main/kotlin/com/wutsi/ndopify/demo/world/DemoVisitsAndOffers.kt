package com.wutsi.ndopify.demo.world

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.visit.dto.Visit
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * The busy agent's visit and offer, both on the one interested match of its rental search
 * ([DemoListings.ACCEPTED_MATCH], on the other agent's listing), in states the server produces today:
 * - [UPCOMING_VISIT]: a CONFIRMED, ON_SITE visit asked for three days before the start and set two days after it at
 *   [VISIT_TIME] in the tenant's time zone, so that Partner Central never offers its check-in during a demo (the
 *   window opens an hour before the slot). Its fee is the search's contract visit fee. It holds no visit code and no
 *   address: the server gives them to the visit's customer only, and no persona is a customer.
 * - [DRAFT_OFFER]: a DRAFT rental offer at the listing's rent, created the day before the start, with terms inside the
 *   server's bounds (`OfferService.validateTerms`) and no announced document. Its seller's name is held on the offer
 *   only ([SELLER_NAME]): the other agent's mandates have no customer in the world, so that no persona may read one.
 *
 * No request changes them: a cancel, a save, a send or a delete answers success and leaves them as they are.
 */
@Component
class DemoVisitsAndOffers(
    private val world: DemoWorld,
    mandates: DemoMandates,
    listings: DemoListings,
) {
    companion object {
        const val UPCOMING_VISIT = 8001L
        const val DRAFT_OFFER = 9001L

        /** The visit's slot, in the tenant's time zone, [VISIT_IN_DAYS] days after the start's date. */
        val VISIT_TIME: LocalTime = LocalTime.of(10, 0)
        const val VISIT_IN_DAYS = 2L

        /** The owner of the other agent's listing, named on the offer only: never a customer of the world. */
        const val SELLER_NAME = "Rose Bailleur (démo)"

        private const val LEASE_TERM = 12
        private const val ADVANCE_RENT = 3
        private const val SECURITY_DEPOSIT = 2

        // VisitPolicyProperties.checkInAfter and expireAfter, the server's defaults
        private val CHECK_IN_AFTER: Duration = Duration.ofHours(4)
        private val EXPIRE_AFTER: Duration = Duration.ofHours(48)

        // OfferService's number: OFF-<year>-<6 digits>
        private const val NUMBER_FORMAT = "OFF-%d-%06d"
        private const val OFFER_SEQUENCE = 1
    }

    private val zone: ZoneId = ZoneId.of(DemoTenant.tenant().timeZone)
    private val search = mandates.mandates.single { it.id == DemoMandates.APPROVED_RENTAL }
    private val match = listings.match(DemoListings.ACCEPTED_MATCH)!!
    private val listing = listings.listing(match.listingId)!!
    private val customer = mandates.customers.single { it.id == search.customerId }.party

    val visits: List<Visit> = listOf(upcomingVisit())

    val offers: List<Offer> = listOf(draftOffer())

    fun visit(id: Long): Visit? = visits.firstOrNull { it.id == id }

    fun offer(id: Long): Offer? = offers.firstOrNull { it.id == id }

    /**
     * Whether [visit] counts as upcoming at [now], as the server's `VisitRepository.countUpcomingByMandateIds` counts it
     * for a mandate's activity: a REQUESTED one not yet expired, a CONFIRMED one not past its check-in window, and a
     * CHECKED_IN one.
     */
    fun isUpcoming(visit: Visit, now: Instant): Boolean =
        when (visit.status) {
            VisitStatus.REQUESTED ->
                visit.createdAt.toInstant().isAfter(now.minus(EXPIRE_AFTER)) || visit.requestedAt.toInstant().isAfter(now)
            VisitStatus.CONFIRMED -> visit.scheduledAt?.toInstant()?.let { !it.isBefore(now.minus(CHECK_IN_AFTER)) } == true
            VisitStatus.CHECKED_IN -> true
            else -> false
        }

    fun summary(visit: Visit): VisitSummary = VisitSummary(
        id = visit.id,
        matchId = visit.matchId,
        mandateId = visit.mandateId,
        listingId = visit.listingId,
        agentId = visit.agentId,
        customerId = visit.customerId,
        status = visit.status,
        type = visit.type,
        requestedAt = visit.requestedAt,
        note = visit.note,
        scheduledAt = visit.scheduledAt,
        checkedInAt = visit.checkedInAt,
        checkInDistanceMeters = visit.checkInDistanceMeters,
        checkInFlagged = visit.checkInFlagged,
        checkedOutAt = visit.checkedOutAt,
        noShowParty = visit.noShowParty,
        noShowReason = visit.noShowReason,
        cancelledBy = visit.cancelledBy,
        cancellationReason = visit.cancellationReason,
        cancelledAt = visit.cancelledAt,
        createdAt = visit.createdAt,
        version = visit.version,
    )

    fun summary(offer: Offer): OfferSummary = OfferSummary(
        id = offer.id,
        number = offer.number,
        mandateId = offer.mandateId,
        matchId = offer.matchId,
        listingId = offer.listingId,
        status = offer.status,
        listingType = offer.listingType,
        price = offer.price,
        deadline = offer.deadline,
        ownerDeadline = offer.ownerDeadline,
        createdAt = offer.createdAt,
        modifiedAt = offer.modifiedAt,
        customerName = offer.customerName,
        closedAt = offer.closedAt,
        closeReason = offer.closeReason,
        fallThroughReason = offer.fallThroughReason,
    )

    private fun upcomingVisit(): Visit {
        val slot = world.daysFromNowAt(VISIT_IN_DAYS, VISIT_TIME, zone)
        return Visit(
            id = UPCOMING_VISIT,
            matchId = match.id,
            mandateId = search.id,
            listingId = listing.id,
            agentId = search.agentId!!,
            customerId = search.customerId,
            status = VisitStatus.CONFIRMED,
            type = VisitType.ON_SITE,
            visitFee = search.visitFee,
            requestedAt = slot,
            note = "Je suis disponible en matinée, de préférence avant midi.",
            scheduledAt = slot,
            createdAt = world.daysAgo(3),
            version = 1,
        )
    }

    private fun draftOffer(): Offer {
        val year = world.startedAt.atZone(zone).year
        return Offer(
            id = DRAFT_OFFER,
            number = NUMBER_FORMAT.format(year, OFFER_SEQUENCE),
            mandateId = search.id,
            matchId = match.id,
            listingId = listing.id,
            status = OfferStatus.DRAFT,
            listingType = ListingType.RENTAL,
            price = Money(listing.price, listing.currencyCode, listing.pricePeriodicityType),
            advanceRent = ADVANCE_RENT,
            securityDeposit = SECURITY_DEPOSIT,
            leaseTerm = LEASE_TERM,
            comment = "Le client souhaite emménager dès le début du mois prochain.",
            customerName = "${customer.firstName} ${customer.lastName}",
            sellerName = SELLER_NAME,
            sellerAgentId = listing.agentId,
            buyerAgentId = search.agentId!!,
            createdAt = world.daysAgo(1),
            modifiedAt = world.hoursAgo(3),
            version = 1,
        )
    }
}
