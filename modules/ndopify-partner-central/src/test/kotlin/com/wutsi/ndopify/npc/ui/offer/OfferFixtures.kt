package com.wutsi.ndopify.npc.ui.offer

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.SearchLocationRequest
import com.wutsi.ndopify.refdata.dto.SearchLocationResponse
import com.wutsi.ndopify.web.core.service.TenantContext
import java.time.Instant
import java.util.Date

/** The working sample of PRD-001: search mandate 204, accepted match 9008, rental listing 3012. */
object OfferFixtures {
    val CREATED: Date = Date.from(Instant.parse("2026-12-09T09:00:00Z"))
    val SENT: Date = Date.from(Instant.parse("2026-12-09T13:32:00Z"))
    val DEADLINE: Date = Date.from(Instant.parse("2026-12-16T13:32:00Z"))
    val DECIDED: Date = Date.from(Instant.parse("2026-12-10T08:14:00Z"))
    val WITHDRAWN: Date = Date.from(Instant.parse("2026-12-11T07:40:00Z"))

    /** The deal's close, after both approvals: the offer stays accepted, [Offer.closedAt] carries the close. */
    val CLOSED: Date = Date.from(Instant.parse("2026-12-22T10:00:00Z"))

    /** Before the samples' deadline: an awaiting offer is still withdrawable. */
    val NOW: Date = Date.from(Instant.parse("2026-12-12T10:00:00Z"))

    const val HASH = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd"

    val LOCATIONS: Map<Long, Location> = listOf(
        Location(id = 100, name = "Douala"),
        Location(id = 1001, name = "Bonapriso"),
    ).associateBy { it.id }

    /** The tenant and the two location names of the offer's samples, for the controllers' sector lookup. */
    fun mockLocations(locationClient: NdLocationClient, tenantContext: TenantContext) {
        doReturn(TenantFixtures.TENANT).whenever(tenantContext).getTenant()
        whenever(locationClient.search(any())).thenAnswer { invocation ->
            val request = invocation.getArgument<SearchLocationRequest>(0)
            SearchLocationResponse(locations = LOCATIONS.values.filter { it.id in request.ids })
        }
    }

    val RENTAL = Listing(
        id = 3012,
        mandateId = 301,
        agentId = 20,
        status = ListingStatus.PUBLISHED,
        listingType = ListingType.RENTAL,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        cityId = 100,
        neighborhoodId = 1001,
        rooms = 2,
        price = 300_000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        advanceRent = 3,
        securityDeposit = 2,
        leaseTerm = 12,
    )

    val SALE = Listing(
        id = 601,
        mandateId = 302,
        agentId = 20,
        status = ListingStatus.PUBLISHED,
        listingType = ListingType.SALE,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = PropertyType.VILLA,
        cityId = 100,
        neighborhoodId = 1001,
        rooms = 4,
        price = 250_000_000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.NONE,
    )

    val RENTAL_LISTING_SUMMARY: ListingSummary = ListingSummary(
        id = RENTAL.id,
        mandateId = RENTAL.mandateId,
        agentId = RENTAL.agentId,
        status = RENTAL.status,
        listingType = RENTAL.listingType,
        propertyCategory = RENTAL.propertyCategory,
        propertyType = RENTAL.propertyType,
        furnitureType = RENTAL.furnitureType,
        cityId = RENTAL.cityId,
        neighborhoodId = RENTAL.neighborhoodId,
        rooms = RENTAL.rooms,
        price = RENTAL.price,
        currencyCode = RENTAL.currencyCode,
        pricePeriodicityType = RENTAL.pricePeriodicityType,
    )

    val SALE_LISTING_SUMMARY: ListingSummary = ListingSummary(
        id = SALE.id,
        mandateId = SALE.mandateId,
        agentId = SALE.agentId,
        status = SALE.status,
        listingType = SALE.listingType,
        propertyCategory = SALE.propertyCategory,
        propertyType = SALE.propertyType,
        cityId = SALE.cityId,
        neighborhoodId = SALE.neighborhoodId,
        rooms = SALE.rooms,
        price = SALE.price,
        currencyCode = SALE.currencyCode,
        pricePeriodicityType = SALE.pricePeriodicityType,
    )

    val DOCUMENT = OfferDocument(
        type = DocumentType.PAY_SLIP,
        title = "Bulletin de paie — octobre 2026",
        fields = listOf(
            DocumentField("payMonth", "2026-10"),
            DocumentField("netSalary", "450000"),
            DocumentField("currency", "XAF"),
        ),
    )

    val RENTAL_OFFER = Offer(
        id = 8002,
        number = "OFF-2026-000042",
        mandateId = 204,
        matchId = 9008,
        listingId = 3012,
        status = OfferStatus.DRAFT,
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        advanceRent = 3,
        securityDeposit = 2,
        leaseTerm = 12,
        comment = "Le client propose 235 000 FCFA par mois, avec 3 mois d'avance et 2 mois de caution, " +
            "pour un bail de 12 mois.",
        documentIds = listOf(1),
        documents = listOf(DOCUMENT),
        // #629: the parties ride on the agent-side read — seller Mme Ngo Bassong, her agent 30, the buyer's agent 20.
        sellerName = "Mme Ngo Bassong",
        sellerAgentId = 30,
        buyerAgentId = 20,
        createdAt = CREATED,
        modifiedAt = CREATED,
        version = 4,
    )

    val SALE_OFFER = Offer(
        id = 8001,
        number = "OFF-2026-000041",
        mandateId = 204,
        matchId = 9007,
        listingId = 601,
        status = OfferStatus.DRAFT,
        listingType = ListingType.SALE,
        price = Money(240_000_000, "XAF", PeriodicityType.NONE),
        earnestMoney = Money(5_000_000, "XAF", PeriodicityType.NONE),
        comment = "Offre au prix demandé, avec 5 000 000 FCFA d'arrhes à la signature du compromis.",
        sellerName = "Mme Ngo Bassong",
        sellerAgentId = 30,
        buyerAgentId = 20,
        createdAt = CREATED,
        modifiedAt = CREATED,
        version = 3,
    )

    val RENTAL_SUMMARY = OfferSummary(
        id = RENTAL_OFFER.id,
        number = RENTAL_OFFER.number,
        mandateId = RENTAL_OFFER.mandateId,
        matchId = RENTAL_OFFER.matchId,
        listingId = RENTAL_OFFER.listingId,
        status = RENTAL_OFFER.status,
        listingType = RENTAL_OFFER.listingType,
        price = RENTAL_OFFER.price,
        createdAt = RENTAL_OFFER.createdAt,
        modifiedAt = RENTAL_OFFER.modifiedAt,
    )

    val SALE_SUMMARY = OfferSummary(
        id = SALE_OFFER.id,
        number = SALE_OFFER.number,
        mandateId = SALE_OFFER.mandateId,
        matchId = SALE_OFFER.matchId,
        listingId = SALE_OFFER.listingId,
        status = SALE_OFFER.status,
        listingType = SALE_OFFER.listingType,
        price = SALE_OFFER.price,
        createdAt = Date(CREATED.time - 86_400_000),
        modifiedAt = Date(CREATED.time - 86_400_000),
    )

    /** The other agent of the parties samples (id 30): Marlyse Tchana, reached on her WhatsApp number. */
    val OTHER_AGENT: Agent = ProfileFixtures.AGENT.copy(
        id = 30,
        party = ProfileFixtures.AGENT.party.copy(firstName = "Marlyse", lastName = "Tchana"),
        whatsappNumber = "+237677123456",
    )

    /** The rental offer, sent to Sandrine Eboa: frozen, awaiting her answer until the deadline. */
    val AWAITING_OFFER: Offer = RENTAL_OFFER.copy(
        status = OfferStatus.AWAITING_BUYER,
        customerName = "Sandrine Eboa",
        sentAt = SENT,
        deadline = DEADLINE,
        modifiedAt = SENT,
    )

    val SIGNATURE = OfferSignature(
        role = OfferSignatureRole.BUYER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Sandrine Eboa",
        decidedAt = DECIDED,
        signatureHash = HASH,
        qrCodeUrl = "https://cdn.ndopify.com/offer/OFF-2026-000042-abc-signature-buyer.png",
        verifyUrl = "https://sign.ndopify.com/verify/offers/8002/$HASH",
    )

    val SIGNED_OFFER: Offer = AWAITING_OFFER.copy(
        status = OfferStatus.BUYER_SIGNED,
        signatures = listOf(SIGNATURE),
        modifiedAt = DECIDED,
    )

    /** The owner's approval on a handoff offer: the accepted state, both mandates then under offer. */
    val OWNER_SIGNATURE: OfferSignature = OfferSignature(
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Rodrigue Essomba",
        decidedAt = DECIDED,
        signatureHash = HASH,
    )

    val OWNER_APPROVED_OFFER: Offer = SIGNED_OFFER.copy(
        status = OfferStatus.OWNER_APPROVED,
        forwardedAt = DECIDED,
        transmittedAt = DECIDED,
        signatures = listOf(SIGNATURE, OWNER_SIGNATURE),
        modifiedAt = DECIDED,
    )

    /** The accepted offer closed at its price: still OWNER_APPROVED, with its close date. */
    val CLOSED_OFFER: Offer = OWNER_APPROVED_OFFER.copy(closedAt = CLOSED, modifiedAt = CLOSED)

    /** The accepted deal declared sans suite: still OWNER_APPROVED, ended by its close date and reason. */
    val FALLEN_THROUGH_OFFER: Offer = OWNER_APPROVED_OFFER.copy(
        closedAt = CLOSED,
        closeReason = OfferCloseReason.FALL_THROUGH,
        fallThroughReason = OfferFallThroughReason.PROPERTY_UNAVAILABLE,
        fallThroughComment = "Le bien a été vendu",
        modifiedAt = CLOSED,
    )

    val REFUSED_OFFER: Offer = AWAITING_OFFER.copy(
        status = OfferStatus.BUYER_REFUSED,
        signatures = listOf(
            OfferSignature(
                role = OfferSignatureRole.BUYER,
                decision = OfferSignatureDecision.REFUSED,
                legalName = "Sandrine Eboa",
                decidedAt = DECIDED,
                comment = "Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA.",
            ),
        ),
        modifiedAt = DECIDED,
    )

    val WITHDRAWN_OFFER: Offer = AWAITING_OFFER.copy(
        status = OfferStatus.WITHDRAWN,
        withdrawnAt = WITHDRAWN,
        modifiedAt = WITHDRAWN,
    )

    val EXPIRED_OFFER: Offer = AWAITING_OFFER.copy(
        status = OfferStatus.EXPIRED,
        expiredAt = DEADLINE,
        modifiedAt = DEADLINE,
    )
}
