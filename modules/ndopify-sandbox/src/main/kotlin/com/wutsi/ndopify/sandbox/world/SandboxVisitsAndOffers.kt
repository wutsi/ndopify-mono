package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.Visit
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.HexFormat

/**
 * The busy agent's visits and offers, on the interested matches of its rental searches, in states the server produces today:
 * - [UPCOMING_VISIT]: a CONFIRMED, ON_SITE visit asked for three days before the start and set two days after it at
 *   [VISIT_TIME] in the tenant's time zone, so that Partner Central never offers its check-in during a demo (the
 *   window opens an hour before the slot). Its fee is the search mandate's visit fee (kept on the visit at creation).
 *   It holds no visit code and no address: the server gives them to the visit's customer only, and no persona is a
 *   customer.
 * - [REQUESTED_VISIT]: a REQUESTED, ON_SITE visit whose slot can be booked: [REQUESTED_IN_DAYS] days after the start at
 *   [REQUESTED_TIME], inside the server's bookable days (`VisitSlots`: the 7 days from tomorrow) even once a running
 *   demo crosses midnight.
 * - [UNBOOKABLE_VISIT]: a REQUESTED, ON_SITE visit whose slot no longer can: the start's date at [UNBOOKABLE_TIME],
 *   while the bookable days start tomorrow. It was asked for exactly a day before the start, the eve of its slot
 *   whatever the start's hour, so the slot was valid then. It expires 24 hours after the start ([EXPIRE_AFTER]).
 * - [OWN_VISIT] and [OWN_REQUESTED_VISIT]: two ON_SITE visits of the busy agent's own listing by its own customers, so that
 *   their cards name no other agent. Each is on its own customer's search and accepted match, since a match has at most
 *   one open visit. The first is CONFIRMED, [OWN_VISIT_IN_DAYS] days after the start at [OWN_VISIT_TIME]; the second is
 *   REQUESTED, [OWN_REQUESTED_IN_DAYS] days after it at [OWN_REQUESTED_TIME], a slot that can still be booked.
 * - [DRAFT_OFFER]: a DRAFT rental offer at the listing's rent, created the day before the start, with terms inside the
 *   server's bounds (`OfferService.validateTerms`) and no announced document. Its seller's name is held on the offer
 *   only ([SELLER_NAME]): the other agent's mandates have no customer in the world, so that no persona may read one.
 * - [SENT_OFFER]: a rental offer on [SandboxListings.SENT_OFFER_MATCH], sent to Marc the day before the start and
 *   `AWAITING_BUYER` until its [deadline][Offer.deadline], the send + [BUYER_TTL_DAYS]. Marc ([Personas.CONTRACT_PARTY])
 *   answers it in the e-signature portal through its random link [SENT_OFFER_LINK]; its [contentHash] is the hash of
 *   its frozen terms, computed at start. Its seller is named on the offer only ([SENT_OFFER_SELLER_NAME]).
 *
 * No request changes them: a confirmation, a cancel, a save, a send or a delete answers success and leaves them as they
 * are.
 */
@Component
class SandboxVisitsAndOffers(
    private val world: SandboxWorld,
    private val mandates: SandboxMandates,
    private val listings: SandboxListings,
) {
    companion object {
        const val UPCOMING_VISIT = 8001L
        const val REQUESTED_VISIT = 8002L
        const val UNBOOKABLE_VISIT = 8003L
        const val OWN_VISIT = 8004L
        const val OWN_REQUESTED_VISIT = 8005L
        const val DRAFT_OFFER = 9001L
        const val SENT_OFFER = 9002L

        /** The accepted rental Offers of the two lease mandates: 3013's and 3014's. */
        const val LEASE_EMPTY_OFFER = 9003L
        const val LEASE_DRAFT_OFFER = 9004L

        /** The accepted rental Offers of the four lease states' mandates: 3017's to 3020's. */
        const val LEASE_AWAITING_OFFER = 9005L
        const val LEASE_ONE_SIGNED_OFFER = 9006L
        const val LEASE_SIGNED_OFFER = 9007L
        const val LEASE_EXPIRED_OFFER = 9008L

        /** The accepted rental Offer of the cancelled Lease agreement's mandate (3025). */
        const val LEASE_CANCELLED_OFFER = 9009L

        /** The four closed accepted Offers of the busy agent's closed Deals (#942). */
        const val CLOSED_SALE_OFFER = 9010L
        const val CLOSED_CO_BROKERED_OFFER = 9011L
        const val CLOSED_NO_RATE_OFFER = 9012L
        const val CLOSED_RENTAL_OFFER = 9013L

        /** The sent offer's e-signature link id: UUID-shaped, as the server makes one at sending. */
        const val SENT_OFFER_LINK = "00000000-0000-4000-8000-000000009002"

        /** The owner of the sent offer's listing, named on the offer only: never a customer of the world. */
        const val SENT_OFFER_SELLER_NAME = "Henri Bailleur (démo)"

        /** The server's `ndopify.offer.buyer.ttl-days`: the buyer answers within it of the send. */
        const val BUYER_TTL_DAYS = 7L

        /** The upcoming visit's slot, in the tenant's time zone, [VISIT_IN_DAYS] days after the start's date. */
        val VISIT_TIME: LocalTime = LocalTime.of(10, 0)
        const val VISIT_IN_DAYS = 2L

        /** The bookable request's slot, in the tenant's time zone, [REQUESTED_IN_DAYS] days after the start's date. */
        val REQUESTED_TIME: LocalTime = LocalTime.of(10, 30)
        const val REQUESTED_IN_DAYS = 3L

        /** The unbookable request's slot, in the tenant's time zone, on the start's date. */
        val UNBOOKABLE_TIME: LocalTime = LocalTime.of(14, 30)

        /** The own listing's confirmed slot, in the tenant's time zone, [OWN_VISIT_IN_DAYS] days after the start's date. */
        val OWN_VISIT_TIME: LocalTime = LocalTime.of(15, 0)
        const val OWN_VISIT_IN_DAYS = 3L

        /** The own listing's request's slot, in the tenant's time zone, [OWN_REQUESTED_IN_DAYS] days after the start's date. */
        val OWN_REQUESTED_TIME: LocalTime = LocalTime.of(11, 0)
        const val OWN_REQUESTED_IN_DAYS = 4L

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
        private const val SENT_OFFER_SEQUENCE = 2
        private const val LEASE_EMPTY_OFFER_SEQUENCE = 3
        private const val LEASE_DRAFT_OFFER_SEQUENCE = 4
        private const val LEASE_AWAITING_OFFER_SEQUENCE = 5
        private const val LEASE_ONE_SIGNED_OFFER_SEQUENCE = 6
        private const val LEASE_SIGNED_OFFER_SEQUENCE = 7
        private const val LEASE_EXPIRED_OFFER_SEQUENCE = 8
        private const val LEASE_CANCELLED_OFFER_SEQUENCE = 9
        private const val CLOSED_SALE_OFFER_SEQUENCE = 10
        private const val CLOSED_CO_BROKERED_OFFER_SEQUENCE = 11
        private const val CLOSED_NO_RATE_OFFER_SEQUENCE = 12
        private const val CLOSED_RENTAL_OFFER_SEQUENCE = 13

        /** The offers a listing's agent received (OfferStatuses.RECEIVED on the server). */
        private val RECEIVED = setOf(
            OfferStatus.WITH_AGENT,
            OfferStatus.WITH_OWNER,
            OfferStatus.OWNER_APPROVED,
            OfferStatus.OWNER_REFUSED,
            OfferStatus.CLOSED_BY_ACCEPTANCE,
        )
    }

    private val zone: ZoneId = ZoneId.of(SandboxTenant.tenant().timeZone)
    private val mandatesById = mandates.mandates.associateBy { it.id }
    private val search = mandatesById.getValue(SandboxMandates.APPROVED_RENTAL)
    private val match = listings.match(SandboxListings.ACCEPTED_MATCH)!!
    private val listing = listings.listing(match.listingId)!!
    private val customer = mandates.customers.single { it.id == search.customerId }.party

    val visits: List<Visit> = listOf(
        confirmedVisit(
            id = UPCOMING_VISIT,
            match = match,
            slot = world.daysFromNowAt(VISIT_IN_DAYS, VISIT_TIME, zone),
            note = "Je suis disponible en matinée, de préférence avant midi.",
            createdAt = world.daysAgo(3),
        ),
        requestedVisit(
            id = REQUESTED_VISIT,
            match = listings.match(SandboxListings.REQUESTED_VISIT_MATCH)!!,
            slot = world.daysFromNowAt(REQUESTED_IN_DAYS, REQUESTED_TIME, zone),
            note = "Je viendrai avec ma compagne.",
            createdAt = world.hoursAgo(5),
        ),
        requestedVisit(
            id = UNBOOKABLE_VISIT,
            match = listings.match(SandboxListings.UNBOOKABLE_VISIT_MATCH)!!,
            slot = world.daysFromNowAt(0, UNBOOKABLE_TIME, zone),
            note = "Je suis libre en début d'après-midi.",
            createdAt = world.daysAgo(1),
        ),
        confirmedVisit(
            id = OWN_VISIT,
            match = listings.match(SandboxListings.OWN_VISIT_MATCH)!!,
            slot = world.daysFromNowAt(OWN_VISIT_IN_DAYS, OWN_VISIT_TIME, zone),
            note = "Je préfère l'après-midi, après 14 heures.",
            createdAt = world.daysAgo(2),
        ),
        requestedVisit(
            id = OWN_REQUESTED_VISIT,
            match = listings.match(SandboxListings.OWN_REQUESTED_VISIT_MATCH)!!,
            slot = world.daysFromNowAt(OWN_REQUESTED_IN_DAYS, OWN_REQUESTED_TIME, zone),
            note = "J'aimerais aussi voir le parking.",
            createdAt = world.hoursAgo(3),
        ),
    )

    val offers: List<Offer> = listOf(
        draftOffer(),
        sentOffer(listings),
        acceptedLeaseOffer(
            id = LEASE_EMPTY_OFFER,
            sequence = LEASE_EMPTY_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.LEASE_EMPTY_SEARCH,
            listingId = SandboxListings.LEASE_EMPTY_LISTING,
            createdDaysAgo = 3,
            acceptedDaysAgo = 2,
        ),
        acceptedLeaseOffer(
            id = LEASE_DRAFT_OFFER,
            sequence = LEASE_DRAFT_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.LEASE_DRAFT_SEARCH,
            listingId = SandboxListings.LEASE_DRAFT_LISTING,
            createdDaysAgo = 2,
            acceptedDaysAgo = 1,
        ),
        acceptedLeaseOffer(
            id = LEASE_AWAITING_OFFER,
            sequence = LEASE_AWAITING_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.LEASE_AWAITING_SEARCH,
            listingId = SandboxListings.LEASE_AWAITING_LISTING,
            createdDaysAgo = 4,
            acceptedDaysAgo = 2,
        ),
        acceptedLeaseOffer(
            id = LEASE_ONE_SIGNED_OFFER,
            sequence = LEASE_ONE_SIGNED_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.LEASE_ONE_SIGNED_SEARCH,
            listingId = SandboxListings.LEASE_ONE_SIGNED_LISTING,
            createdDaysAgo = 3,
            acceptedDaysAgo = 2,
        ),
        acceptedLeaseOffer(
            id = LEASE_SIGNED_OFFER,
            sequence = LEASE_SIGNED_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.LEASE_SIGNED_SEARCH,
            listingId = SandboxListings.LEASE_SIGNED_LISTING,
            createdDaysAgo = 3,
            acceptedDaysAgo = 1,
        ),
        acceptedLeaseOffer(
            id = LEASE_EXPIRED_OFFER,
            sequence = LEASE_EXPIRED_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.LEASE_EXPIRED_SEARCH,
            listingId = SandboxListings.LEASE_EXPIRED_LISTING,
            createdDaysAgo = 5,
            acceptedDaysAgo = 3,
        ),
        acceptedLeaseOffer(
            id = LEASE_CANCELLED_OFFER,
            sequence = LEASE_CANCELLED_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.LEASE_CANCELLED_SEARCH,
            listingId = SandboxListings.LEASE_CANCELLED_LISTING,
            createdDaysAgo = 3,
            acceptedDaysAgo = 1,
        ),
        closedOffer(
            id = CLOSED_SALE_OFFER,
            sequence = CLOSED_SALE_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.CLOSED_SALE,
            listingId = SandboxListings.CLOSED_SALE_LISTING,
            matchId = SandboxListings.CLOSED_SALE_MATCH,
            price = Money(240_000_000L, "XAF", PeriodicityType.NONE),
            closedDaysAgo = 2,
        ),
        closedOffer(
            id = CLOSED_CO_BROKERED_OFFER,
            sequence = CLOSED_CO_BROKERED_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.CLOSED_CO_BROKERED_SEARCH,
            listingId = SandboxListings.CLOSED_CO_BROKERED_LISTING,
            matchId = SandboxListings.CLOSED_CO_BROKERED_MATCH,
            price = Money(300_000L, "XAF", PeriodicityType.MONTHLY),
            closedDaysAgo = 3,
            advanceRent = 2,
            securityDeposit = 2,
            leaseTerm = LEASE_TERM,
        ),
        closedOffer(
            id = CLOSED_NO_RATE_OFFER,
            sequence = CLOSED_NO_RATE_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.CLOSED_NO_RATE_SEARCH,
            listingId = SandboxListings.CLOSED_NO_RATE_LISTING,
            matchId = SandboxListings.CLOSED_NO_RATE_MATCH,
            price = Money(180_000L, "XAF", PeriodicityType.MONTHLY),
            closedDaysAgo = 4,
            advanceRent = 2,
            securityDeposit = 2,
            leaseTerm = LEASE_TERM,
        ),
        closedOffer(
            id = CLOSED_RENTAL_OFFER,
            sequence = CLOSED_RENTAL_OFFER_SEQUENCE,
            searchMandateId = SandboxMandates.CLOSED_RENTAL,
            listingId = SandboxListings.CLOSED_RENTAL_LISTING,
            matchId = SandboxListings.CLOSED_RENTAL_MATCH,
            price = Money(245_000L, "XAF", PeriodicityType.MONTHLY),
            closedDaysAgo = 5,
            advanceRent = 2,
            securityDeposit = 2,
            leaseTerm = LEASE_TERM,
        ),
    )

    /**
     * The offers a listing mandate received, newest first: the offers of its listing in [RECEIVED]. The two lease
     * mandates get their accepted Offer; any other listing mandate has none.
     */
    fun searchByListingMandate(listingMandateId: Long): List<Offer> {
        val listingIds = listings.listings.filter { it.mandateId == listingMandateId }.map { it.id }.toSet()
        return offers.filter { it.listingId in listingIds && it.status in RECEIVED }.sortedByDescending { it.id }
    }

    /** The current accepted Offer of a listing mandate: the owner-approved one with no `closedAt`. */
    fun currentAcceptedOffer(listingMandateId: Long): Offer? =
        searchByListingMandate(listingMandateId)
            .filter { it.status == OfferStatus.OWNER_APPROVED && it.closedAt == null }
            .maxByOrNull { it.id }

    /** The e-signature link of each sent offer; a draft has none. */
    private val links: Map<String, Long> = mapOf(SENT_OFFER_LINK to SENT_OFFER)

    private val contentHashes: Map<Long, String> = offers.associate { it.id to hash(terms(it)) }

    fun visit(id: Long): Visit? = visits.firstOrNull { it.id == id }

    fun offer(id: Long): Offer? = offers.firstOrNull { it.id == id }

    /** The offer behind the e-signature link [linkId], or null for an unknown link. */
    fun byLink(linkId: String): Offer? = links[linkId]?.let { offer(it) }

    /** The SHA-256 (lowercase hex) of [offer]'s frozen terms, as the link read carries it and an answer sends it back. */
    fun contentHash(offer: Offer): String = contentHashes.getValue(offer.id)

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

    private fun confirmedVisit(id: Long, match: Match, slot: Date, note: String, createdAt: Date): Visit =
        requestedVisit(id, match, slot, note, createdAt).copy(
            status = VisitStatus.CONFIRMED,
            scheduledAt = slot,
            version = 1,
        )

    /** A visit asked for on [match]: its fee, its agent and its customer are those of the match's search. */
    private fun requestedVisit(id: Long, match: Match, slot: Date, note: String, createdAt: Date): Visit {
        val search = mandatesById.getValue(match.mandateId)
        return Visit(
            id = id,
            matchId = match.id,
            mandateId = search.id,
            listingId = match.listingId,
            agentId = search.agentId!!,
            customerId = search.customerId,
            status = VisitStatus.REQUESTED,
            type = VisitType.ON_SITE,
            visitFee = search.visitFee,
            requestedAt = slot,
            note = note,
            createdAt = createdAt,
            version = 0,
        )
    }

    /** A rental offer at its listing's rent, sent the day before the start: the buyer's to sign or refuse. */
    private fun sentOffer(listings: SandboxListings): Offer {
        val match = listings.match(SandboxListings.SENT_OFFER_MATCH)!!
        val listing = listings.listing(match.listingId)!!
        val sentAt = world.daysAgo(1)
        val year = world.startedAt.atZone(zone).year
        return Offer(
            id = SENT_OFFER,
            number = NUMBER_FORMAT.format(year, SENT_OFFER_SEQUENCE),
            mandateId = search.id,
            matchId = match.id,
            listingId = listing.id,
            status = OfferStatus.AWAITING_BUYER,
            listingType = ListingType.RENTAL,
            price = Money(listing.price, listing.currencyCode, listing.pricePeriodicityType),
            advanceRent = ADVANCE_RENT,
            securityDeposit = SECURITY_DEPOSIT,
            leaseTerm = LEASE_TERM,
            comment = "Le client est prêt à signer le bail dès l'acceptation du propriétaire.",
            customerName = "${customer.firstName} ${customer.lastName}",
            sellerName = SENT_OFFER_SELLER_NAME,
            sellerAgentId = listing.agentId,
            buyerAgentId = search.agentId!!,
            sentAt = sentAt,
            deadline = Date.from(sentAt.toInstant().plus(Duration.ofDays(BUYER_TTL_DAYS))),
            createdAt = world.daysAgo(2),
            modifiedAt = sentAt,
            version = 2,
        )
    }

    // The frozen terms the buyer is shown, in a fixed order: what the content hash is of
    private fun terms(offer: Offer): String = listOf(
        offer.number,
        offer.listingType,
        offer.listingId,
        "${offer.price.amount} ${offer.price.currency} ${offer.price.periodicity}",
        offer.leaseTerm,
        offer.advanceRent,
        offer.securityDeposit,
        offer.earnestMoney?.amount,
        offer.comment,
        offer.customerName,
    ).joinToString("|")

    private fun hash(text: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)))

    /** An accepted rental Offer of a listing of the busy agent, received from [SandboxListings.OTHER_AGENT_ID]'s buyer. */
    private fun acceptedLeaseOffer(
        id: Long,
        sequence: Int,
        searchMandateId: Long,
        listingId: Long,
        createdDaysAgo: Long,
        acceptedDaysAgo: Long,
    ): Offer {
        val search = mandatesById.getValue(searchMandateId)
        val listing = listings.listing(listingId)!!
        val customer = mandates.customers.single { it.id == search.customerId }.party
        val owner = mandates.customers.single { it.id == SandboxMandates.LANDLORD_CUSTOMER }.party
        val year = world.startedAt.atZone(zone).year
        val acceptedAt = world.daysAgo(acceptedDaysAgo)
        return Offer(
            id = id,
            number = NUMBER_FORMAT.format(year, sequence),
            mandateId = searchMandateId,
            listingId = listingId,
            status = OfferStatus.OWNER_APPROVED,
            listingType = ListingType.RENTAL,
            price = Money(listing.price, listing.currencyCode, listing.pricePeriodicityType),
            advanceRent = 2,
            securityDeposit = 3,
            leaseTerm = LEASE_TERM,
            comment = "Offre acceptée par le propriétaire (démo).",
            customerName = "${customer.firstName} ${customer.lastName}",
            sellerName = "${owner.firstName} ${owner.lastName}",
            sellerAgentId = listing.agentId,
            buyerAgentId = search.agentId!!,
            sentAt = world.daysAgo(createdDaysAgo + 1),
            forwardedAt = world.daysAgo(createdDaysAgo),
            transmittedAt = world.daysAgo(createdDaysAgo),
            createdAt = world.daysAgo(createdDaysAgo),
            modifiedAt = acceptedAt,
            version = 3,
        )
    }

    /**
     * A closed accepted Offer of a closed Deal (#942): its search and listing mandates, its listing, its accepted match,
     * closed at [closedDaysAgo] with [OfferCloseReason.DEAL_CLOSED].
     */
    private fun closedOffer(
        id: Long,
        sequence: Int,
        searchMandateId: Long,
        listingId: Long,
        matchId: Long,
        price: Money,
        closedDaysAgo: Long,
        advanceRent: Int? = null,
        securityDeposit: Int? = null,
        leaseTerm: Int? = null,
    ): Offer {
        val search = mandatesById.getValue(searchMandateId)
        val listing = listings.listing(listingId)!!
        val listingMandate = mandatesById.getValue(listing.mandateId)
        val searchCustomer = mandates.customers.single { it.id == search.customerId }.party
        val listingCustomer = mandates.customers.single { it.id == listingMandate.customerId }.party
        val year = world.startedAt.atZone(zone).year
        val closedAt = world.daysAgo(closedDaysAgo)
        return Offer(
            id = id,
            number = NUMBER_FORMAT.format(year, sequence),
            mandateId = searchMandateId,
            matchId = matchId,
            listingId = listingId,
            status = OfferStatus.OWNER_APPROVED,
            listingType = listing.listingType,
            price = price,
            advanceRent = advanceRent,
            securityDeposit = securityDeposit,
            leaseTerm = leaseTerm,
            comment = "Offre acceptée par le propriétaire (démo).",
            customerName = "${searchCustomer.firstName} ${searchCustomer.lastName}",
            sellerName = "${listingCustomer.firstName} ${listingCustomer.lastName}",
            sellerAgentId = listing.agentId,
            buyerAgentId = search.agentId!!,
            sentAt = world.daysAgo(closedDaysAgo + 3),
            forwardedAt = world.daysAgo(closedDaysAgo + 3),
            transmittedAt = world.daysAgo(closedDaysAgo + 3),
            createdAt = world.daysAgo(closedDaysAgo + 4),
            closedAt = closedAt,
            closeReason = OfferCloseReason.DEAL_CLOSED,
            modifiedAt = closedAt,
            version = 3,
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
