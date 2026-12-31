package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.agent.dto.AgentType
import com.wutsi.ndopify.agent.dto.ExperienceLevel
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingSectionStatus
import com.wutsi.ndopify.listing.dto.ListingSectionSummary
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchRejectionReason
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.stereotype.Component
import java.text.Normalizer
import java.util.Date

/**
 * The listings of the world, their photos, and the matches of the busy agent's rental searches
 * ([SandboxMandates.APPROVED_RENTAL], [SandboxMandates.OWN_LISTING_SEARCHES]), all in states the server produces today:
 * - [SALE_LISTING]: the sale's listing ([SandboxMandates.APPROVED_SALE]), sent back by the verification as a `DRAFT` with
 *   its two codes: too few accepted photos (2, one refused) and a GPS reading outside Akwa. Its sections are the
 *   server's: every one the agent saved is `VERIFIED` (the server never resets one on a send-back), and PHOTOS is
 *   `TO_VERIFY` while a photo is refused.
 * - [LETTING_LISTING]: the busy agent's published rental ([SandboxMandates.APPROVED_LETTING]), five verified photos.
 *   Two of its own customers visit it, through [OWN_VISIT_MATCH] and [OWN_REQUESTED_VISIT_MATCH]: each has a search and an
 *   accepted match of its own, since a match has at most one open visit and [PROPOSED_MATCH] stays proposed.
 * - [OTHER_LISTINGS]: eight published rentals of [otherAgent], on his mandates [SandboxMandates.OTHER_MANDATES].
 *   [SENT_OFFER_LISTING] is the one of the offer sent to Marc ([SandboxVisitsAndOffers.SENT_OFFER]), through the accepted
 *   match [SENT_OFFER_MATCH]. [REQUESTED_VISIT_LISTING] and [UNBOOKABLE_VISIT_LISTING] are those of the visits to
 *   confirm ([SandboxVisitsAndOffers.REQUESTED_VISIT], [SandboxVisitsAndOffers.UNBOOKABLE_VISIT]), each through an accepted
 *   match of its own, since a match has at most one open visit.
 * - [PUBLIC_SITE_LISTINGS]: four listings of [otherAgent] for the public site's states, on his mandates
 *   [SandboxMandates.PUBLIC_SITE_MANDATES]: [PUBLISHED_SALE_LISTING], [UNDER_OFFER_LISTING] (PUBLISHED, `underOffer` from
 *   its `UNDER_OFFER` mandate, as the server's `ListingMapper` sets it), [SOLD_LISTING] and [RENTED_LISTING] (SOLD and
 *   RENTED, `closedAt` when their mandate closed). None is matched, so no Partner Central page of the busy agent reads
 *   them; a visitor reads them without a token.
 *
 * [otherAgent] ("Jean Collègue (démo)") is **data, never a sign-in persona**, as the customers are: the busy agent
 * reads his public profile and his listings through their co-brokerage matches. His mandates have no customer and no
 * contract in the world, since no persona may read them; his contracts' commission is held as a figure
 * ([OTHER_COMMISSION_RATE]) for the co-brokerage estimates.
 *
 * Every matched listing is PUBLISHED, as the matcher only matches those. The matches have one per stage Partner
 * Central shows or counts (no DISMISSED one, which no page shows). Their scores are values the server's `Matcher`
 * could produce for the search's criteria, not its formula. No request changes this world.
 */
@Component
class SandboxListings(private val world: SandboxWorld, private val mandates: SandboxMandates) {
    companion object {
        const val OTHER_AGENT_ID = 1004L

        const val SALE_LISTING = 5002L
        const val LETTING_LISTING = 5004L
        const val SENT_OFFER_LISTING = 5106L
        const val REQUESTED_VISIT_LISTING = 5111L
        const val UNBOOKABLE_VISIT_LISTING = 5112L
        val OTHER_LISTINGS = listOf(
            5101L,
            5102L,
            5103L,
            5104L,
            5105L,
            SENT_OFFER_LISTING,
            REQUESTED_VISIT_LISTING,
            UNBOOKABLE_VISIT_LISTING,
        )

        /** The two published rental listings of [SandboxMandates.LEASE_EMPTY_MANDATE] and [SandboxMandates.LEASE_DRAFT_MANDATE]. */
        const val LEASE_EMPTY_LISTING = 5113L
        const val LEASE_DRAFT_LISTING = 5114L

        /** The published rental listings of [SandboxMandates.LEASE_SIGNING_MANDATES]. */
        const val LEASE_AWAITING_LISTING = 5117L
        const val LEASE_ONE_SIGNED_LISTING = 5118L
        const val LEASE_SIGNED_LISTING = 5119L
        const val LEASE_EXPIRED_LISTING = 5120L

        /** The published rental listing of the cancelled Lease agreement's mandate. */
        const val LEASE_CANCELLED_LISTING = 5121L

        /** The four CLOSED listings of the busy agent's closed Deals (#942) and the other agent's closed rental. */
        const val CLOSED_SALE_LISTING = 5122L
        const val CLOSED_CO_BROKERED_LISTING = 5123L
        const val CLOSED_NO_RATE_LISTING = 5124L
        const val CLOSED_RENTAL_LISTING = 5125L

        const val PUBLISHED_SALE_LISTING = 5107L
        const val UNDER_OFFER_LISTING = 5108L
        const val SOLD_LISTING = 5109L
        const val RENTED_LISTING = 5110L
        val PUBLIC_SITE_LISTINGS = listOf(PUBLISHED_SALE_LISTING, UNDER_OFFER_LISTING, SOLD_LISTING, RENTED_LISTING)

        const val ACCEPTED_MATCH = 6001L
        const val ACTIVE_MATCH = 6002L
        const val SHORTLISTED_MATCH = 6003L
        const val PROPOSED_MATCH = 6004L
        const val EXPIRED_MATCH = 6005L
        const val REJECTED_MATCH = 6006L
        const val SENT_OFFER_MATCH = 6007L
        const val REQUESTED_VISIT_MATCH = 6008L
        const val UNBOOKABLE_VISIT_MATCH = 6009L
        const val OWN_VISIT_MATCH = 6010L
        const val OWN_REQUESTED_VISIT_MATCH = 6011L

        /** The four accepted matches of the busy agent's closed Deals (#942). */
        const val CLOSED_SALE_MATCH = 6027L
        const val CLOSED_CO_BROKERED_MATCH = 6028L
        const val CLOSED_NO_RATE_MATCH = 6029L
        const val CLOSED_RENTAL_MATCH = 6030L

        /**
         * When [LETTING_LISTING] was published, in days before the start, and matched with the two older
         * [SandboxMandates.OWN_LISTING_SEARCHES]: a match is never older than its listing.
         */
        const val LETTING_PUBLISHED_DAYS_AGO = 20L

        /** The sent offer's listing's monthly rent, in [CURRENCY]. */
        const val SENT_OFFER_RENT = 230_000L

        /** The mock's own port (`server.port` in `application.yml`): the photo URLs never come from a request header. */
        const val PORT = 8090

        /**
         * The photos' base URL, loaded by the browser: `localhost`, the host of the sign-in links and of the bir
         * presenter's `environment.sandbox.origins`, whose allowlist tells `127.0.0.1` apart from `localhost` and blocks it.
         */
        const val IMAGE_BASE_URL = "http://localhost:$PORT/sandbox/images/"

        /** The committed pictures under `static/sandbox/images/`: generated illustrations, no real property or person. */
        val IMAGE_FILES = (1..6).map { "logement-$it.jpg" }

        /** The co-brokerage share of every listing mandate of the world, as the server's default. */
        const val CO_BROKERAGE_RATE = 50

        /** The other agent's contracts' success commission, in percent (as the busy agent's rental contracts). */
        const val OTHER_COMMISSION_RATE = 10.0

        /** The server's `ndopify.listing.min-images`: a published listing has at least these VERIFIED photos. */
        const val MIN_IMAGES = 5

        /** The server's `ndopify.match.expire.days`: a proposal not answered within it expires. */
        const val PROPOSAL_EXPIRE_DAYS = 7L

        private const val CURRENCY = "XAF"
        private const val LEASE_TERM = 12
        private const val IMAGE_WIDTH = 960
        private const val IMAGE_HEIGHT = 640

        // ListingImages.WIDTHS that the 960 px pictures fill: the server never upscales
        private val VARIANT_WIDTHS = listOf(240, 480, 960)
    }

    private val search = mandates.mandates.single { it.id == SandboxMandates.APPROVED_RENTAL }

    val otherAgent: Agent = otherAgent()

    val listings: List<Listing> = listOf(
        saleListing(),
        published(
            id = LETTING_LISTING,
            mandateId = SandboxMandates.APPROVED_LETTING,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 2,
            price = SandboxMandates.LETTING_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres à louer à Bonanjo",
            description = "Appartement meublé au 2e étage d'un immeuble calme, à deux pas du quartier des affaires. " +
                "Salon lumineux, cuisine équipée, groupe électrogène et gardiennage.",
            publishedDaysAgo = LETTING_PUBLISHED_DAYS_AGO,
        ),
        published(
            id = 5101L,
            mandateId = 3101L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 2,
            price = 240_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres près du Palais à Bonanjo",
            description = "Appartement meublé et climatisé, compteurs individuels, groupe électrogène, parking sécurisé.",
            publishedDaysAgo = 40,
        ),
        published(
            id = 5102L,
            mandateId = 3102L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = 280_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Grand appartement meublé de 3 chambres à Bonanjo",
            description = "Trois chambres dont une suite, grand séjour, balcon sur rue, groupe électrogène.",
            publishedDaysAgo = 35,
        ),
        published(
            id = 5103L,
            mandateId = 3103L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.AKWA,
            quartier = "akwa",
            rooms = 2,
            price = 230_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres à Akwa",
            description = "Appartement meublé proche des commerces, eau et électricité individuelles, gardien de jour.",
            publishedDaysAgo = 45,
            generatorSet = false,
        ),
        published(
            id = 5104L,
            mandateId = 3104L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONAPRISO,
            quartier = "bonapriso",
            rooms = 1,
            price = 200_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Studio meublé d'une chambre à Bonapriso",
            description = "Chambre, séjour et kitchenette, meublé, dans une résidence avec piscine et gardiennage.",
            publishedDaysAgo = 50,
        ),
        published(
            id = 5105L,
            mandateId = 3105L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.AKWA,
            quartier = "akwa",
            rooms = 2,
            price = 320_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement haut standing de 2 chambres à Akwa",
            description = "Appartement neuf haut standing, meublé, ascenseur, groupe électrogène et parking.",
            publishedDaysAgo = 30,
        ),
        published(
            id = SENT_OFFER_LISTING,
            mandateId = 3106L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 2,
            price = SENT_OFFER_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres avec balcon à Bonanjo",
            description = "Appartement meublé et lumineux, balcon, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 7,
        ),
        published(
            id = PUBLISHED_SALE_LISTING,
            mandateId = SandboxMandates.PUBLISHED_SALE_MANDATE,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONAPRISO,
            quartier = "bonapriso",
            rooms = 4,
            price = 150_000_000L,
            furnitureType = FurnitureType.UNFURNISHED,
            title = "Maison de 4 chambres à vendre à Bonapriso",
            description = "Maison familiale avec jardin et garage, titre foncier, quartier résidentiel calme et sécurisé.",
            publishedDaysAgo = 15,
            listingType = ListingType.SALE,
            propertyType = PropertyType.HOUSE,
        ),
        published(
            id = UNDER_OFFER_LISTING,
            mandateId = SandboxMandates.UNDER_OFFER_MANDATE,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.AKWA,
            quartier = "akwa",
            rooms = 3,
            price = 95_000_000L,
            furnitureType = FurnitureType.UNFURNISHED,
            title = "Appartement de 3 chambres à vendre à Akwa",
            description = "Appartement au 4e étage avec ascenseur, deux salles d'eau, parking, proche des commerces.",
            publishedDaysAgo = 30,
            listingType = ListingType.SALE,
        ),
        published(
            id = SOLD_LISTING,
            mandateId = SandboxMandates.SOLD_MANDATE,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONAPRISO,
            quartier = "bonapriso",
            rooms = 5,
            price = 180_000_000L,
            furnitureType = FurnitureType.UNFURNISHED,
            title = "Villa de 5 chambres à vendre à Bonapriso",
            description = "Villa sur deux niveaux, jardin arboré, groupe électrogène, gardiennage et forage.",
            publishedDaysAgo = 70,
            listingType = ListingType.SALE,
            propertyType = PropertyType.HOUSE,
            closedDaysAgo = SandboxMandates.SOLD_DAYS_AGO,
        ),
        published(
            id = RENTED_LISTING,
            mandateId = SandboxMandates.RENTED_MANDATE,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 2,
            price = 260_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres avec terrasse à Bonanjo",
            description = "Appartement meublé avec terrasse, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 40,
            closedDaysAgo = SandboxMandates.RENTED_DAYS_AGO,
        ),
        // #934: the two lease mandates' published rentals, before the visit listings that must stay last
        published(
            id = LEASE_EMPTY_LISTING,
            mandateId = SandboxMandates.LEASE_EMPTY_MANDATE,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = SandboxMandates.LEASE_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres à Bonanjo",
            description = "Appartement meublé de trois chambres avec séjour, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 7,
        ),
        published(
            id = LEASE_DRAFT_LISTING,
            mandateId = SandboxMandates.LEASE_DRAFT_MANDATE,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = SandboxMandates.LEASE_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec balcon à Bonanjo",
            description = "Appartement meublé de trois chambres avec balcon, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 6,
        ),
        // #935: the four lease states' published rentals, before the visit listings that must stay last
        published(
            id = LEASE_AWAITING_LISTING,
            mandateId = SandboxMandates.LEASE_AWAITING_MANDATE,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = SandboxMandates.LEASE_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec séjour à Bonanjo",
            description = "Appartement meublé de trois chambres avec séjour, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 9,
        ),
        published(
            id = LEASE_ONE_SIGNED_LISTING,
            mandateId = SandboxMandates.LEASE_ONE_SIGNED_MANDATE,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = SandboxMandates.LEASE_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec cuisine équipée à Bonanjo",
            description = "Appartement meublé de trois chambres avec cuisine équipée, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 8,
        ),
        published(
            id = LEASE_SIGNED_LISTING,
            mandateId = SandboxMandates.LEASE_SIGNED_MANDATE,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = SandboxMandates.LEASE_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec vue sur le port à Bonanjo",
            description = "Appartement meublé de trois chambres avec vue sur le port, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 7,
        ),
        published(
            id = LEASE_EXPIRED_LISTING,
            mandateId = SandboxMandates.LEASE_EXPIRED_MANDATE,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = SandboxMandates.LEASE_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec terrasse à Bonanjo",
            description = "Appartement meublé de trois chambres avec terrasse, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 10,
        ),
        // #936: the cancelled Lease agreement's rental, before the visit listings that must stay last
        published(
            id = LEASE_CANCELLED_LISTING,
            mandateId = SandboxMandates.LEASE_CANCELLED_MANDATE,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = SandboxMandates.LEASE_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec balcon et parking à Bonanjo",
            description = "Appartement meublé de trois chambres avec balcon et parking, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 9,
        ),
        // Last: the photos rotate by position in this list, so an entry added earlier would change the others' photos.
        published(
            id = REQUESTED_VISIT_LISTING,
            mandateId = 3111L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONAPRISO,
            quartier = "bonapriso",
            rooms = 2,
            price = 245_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres avec jardin à Bonapriso",
            description = "Appartement meublé en rez-de-jardin, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 25,
        ),
        published(
            id = UNBOOKABLE_VISIT_LISTING,
            mandateId = 3112L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.AKWA,
            quartier = "akwa",
            rooms = 2,
            price = 235_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres avec terrasse à Akwa",
            description = "Appartement meublé avec terrasse, compteurs individuels, groupe électrogène et parking.",
            publishedDaysAgo = 28,
        ),
        // #942: the four closed listings of the busy agent's closed deals, after the visit listings (photos rotate by position)
        published(
            id = CLOSED_SALE_LISTING,
            mandateId = SandboxMandates.CLOSED_SAME_AGENT_LISTING,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONAPRISO,
            quartier = "bonapriso",
            rooms = 5,
            price = 250_000_000L,
            furnitureType = FurnitureType.UNFURNISHED,
            title = "Villa de 5 chambres à vendre à Bonapriso",
            description = "Villa avec jardin et garage, titre foncier, quartier résidentiel calme et sécurisé.",
            publishedDaysAgo = 15,
            listingType = ListingType.SALE,
            propertyType = PropertyType.HOUSE,
            closedDaysAgo = 2,
        ),
        published(
            id = CLOSED_CO_BROKERED_LISTING,
            mandateId = SandboxMandates.CLOSED_CO_BROKERED_LISTING,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = 300_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec balcon à Bonanjo",
            description = "Appartement meublé de trois chambres avec balcon, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 20,
            closedDaysAgo = 3,
        ),
        published(
            id = CLOSED_NO_RATE_LISTING,
            mandateId = SandboxMandates.CLOSED_NO_RATE_LISTING,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = SandboxLocations.AKWA,
            quartier = "akwa",
            rooms = 1,
            price = 180_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Studio meublé d'une chambre à Akwa",
            description = "Studio meublé proche des commerces, eau et électricité individuelles, gardien de jour.",
            publishedDaysAgo = 30,
            closedDaysAgo = 4,
        ),
        published(
            id = CLOSED_RENTAL_LISTING,
            mandateId = SandboxMandates.CLOSED_RENTAL_LISTING,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = SandboxLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            price = 245_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 3 chambres avec terrasse à Bonanjo",
            description = "Appartement meublé avec terrasse, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 35,
            closedDaysAgo = 5,
        ),
    )

    private val images: Map<Long, List<ListingImage>> = listings.associate { listing ->
        listing.id to if (listing.id == SALE_LISTING) saleImages() else publishedImages(listing)
    }

    val matches: List<Match> = listOf(
        match(
            id = ACCEPTED_MATCH,
            listingId = 5101L,
            status = MatchStatus.ACCEPTED,
            score = 0.94,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(7),
            answeredAt = world.daysAgo(6),
        ),
        match(
            id = ACTIVE_MATCH,
            listingId = 5102L,
            status = MatchStatus.ACTIVE,
            score = 0.82,
            priceScore = 0.76,
            roomsScore = 0.5,
            amenitiesScore = 1.0,
        ),
        match(
            id = SHORTLISTED_MATCH,
            listingId = 5103L,
            status = MatchStatus.SHORTLISTED,
            score = 0.85,
            neighborhoodScore = 0.6,
            distanceKm = 1.4,
            amenitiesScore = 2.0 / 3,
            missingAmenities = listOf("generatorSet"),
            modifiedAt = world.daysAgo(5),
        ),
        match(
            id = PROPOSED_MATCH,
            listingId = LETTING_LISTING,
            status = MatchStatus.PROPOSED,
            score = 0.96,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(2),
        ),
        // Proposed on the search's first day and not answered within the server's window: expired since a day.
        match(
            id = EXPIRED_MATCH,
            listingId = 5104L,
            status = MatchStatus.EXPIRED,
            score = 0.71,
            neighborhoodScore = 0.5,
            distanceKm = 2.1,
            roomsScore = 0.0,
            amenitiesScore = 1.0,
            proposedAt = world.hoursAgo(190),
            modifiedAt = world.hoursAgo(190 - PROPOSAL_EXPIRE_DAYS * 24),
        ),
        match(
            id = REJECTED_MATCH,
            listingId = 5105L,
            status = MatchStatus.REJECTED,
            score = 0.68,
            neighborhoodScore = 0.6,
            distanceKm = 1.4,
            priceScore = 0.56,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(7),
            answeredAt = world.daysAgo(5),
            rejectionReasonCode = MatchRejectionReason.PRICE,
        ),
        // Matched the day after its listing was published, accepted two days later: the sent offer's match.
        match(
            id = SENT_OFFER_MATCH,
            listingId = SENT_OFFER_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.9,
            neighborhoodScore = 1.0,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(6),
            answeredAt = world.daysAgo(4),
            createdAt = world.daysAgo(6),
        ),
        match(
            id = REQUESTED_VISIT_MATCH,
            listingId = REQUESTED_VISIT_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.86,
            neighborhoodScore = 0.5,
            distanceKm = 2.1,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(3),
            answeredAt = world.daysAgo(1),
        ),
        match(
            id = UNBOOKABLE_VISIT_MATCH,
            listingId = UNBOOKABLE_VISIT_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.88,
            neighborhoodScore = 0.6,
            distanceKm = 1.4,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(4),
            answeredAt = world.daysAgo(2),
        ),
        match(
            id = OWN_VISIT_MATCH,
            listingId = LETTING_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.96,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(5),
            answeredAt = world.daysAgo(4),
            createdAt = world.daysAgo(LETTING_PUBLISHED_DAYS_AGO),
            search = mandates.mandates.single { it.id == SandboxMandates.VISITING_SEARCH },
        ),
        match(
            id = OWN_REQUESTED_VISIT_MATCH,
            listingId = LETTING_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.96,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(3),
            answeredAt = world.daysAgo(2),
            createdAt = world.daysAgo(LETTING_PUBLISHED_DAYS_AGO),
            search = mandates.mandates.single { it.id == SandboxMandates.REQUESTING_SEARCH },
        ),
        // #942: the accepted matches of the busy agent's closed Deals
        match(
            id = CLOSED_SALE_MATCH,
            listingId = CLOSED_SALE_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.93,
            neighborhoodScore = 1.0,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(5),
            answeredAt = world.daysAgo(4),
            createdAt = world.daysAgo(6),
            search = mandates.mandates.single { it.id == SandboxMandates.CLOSED_SALE },
        ),
        match(
            id = CLOSED_CO_BROKERED_MATCH,
            listingId = CLOSED_CO_BROKERED_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.9,
            neighborhoodScore = 1.0,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(6),
            answeredAt = world.daysAgo(5),
            createdAt = world.daysAgo(8),
            search = mandates.mandates.single { it.id == SandboxMandates.CLOSED_CO_BROKERED_SEARCH },
        ),
        match(
            id = CLOSED_NO_RATE_MATCH,
            listingId = CLOSED_NO_RATE_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.88,
            neighborhoodScore = 1.0,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(6),
            answeredAt = world.daysAgo(5),
            createdAt = world.daysAgo(7),
            search = mandates.mandates.single { it.id == SandboxMandates.CLOSED_NO_RATE_SEARCH },
        ),
        match(
            id = CLOSED_RENTAL_MATCH,
            listingId = CLOSED_RENTAL_LISTING,
            status = MatchStatus.ACCEPTED,
            score = 0.91,
            neighborhoodScore = 1.0,
            amenitiesScore = 1.0,
            proposedAt = world.daysAgo(8),
            answeredAt = world.daysAgo(7),
            createdAt = world.daysAgo(9),
            search = mandates.mandates.single { it.id == SandboxMandates.CLOSED_RENTAL },
        ),
    )

    private val coBrokerages: Map<Long, CoBrokerage> = listings.associate { listing ->
        listing.id to coBrokerage(listing, mandates)
    }

    fun listing(id: Long): Listing? = listings.firstOrNull { it.id == id }

    /** The listing's photos, oldest first (by id), every status. */
    fun images(listingId: Long): List<ListingImage> = images[listingId].orEmpty()

    /**
     * The listing's interested customers only, as the server's `ListingStatsService` counts them: the ACCEPTED matches.
     * `ListingEndpoints` adds the visits.
     */
    fun stats(listingId: Long): ListingStats = ListingStats(
        listingId = listingId,
        interested = matches.count { it.listingId == listingId && it.status == MatchStatus.ACCEPTED },
    )

    /** The listing's mandate share and its estimate, as the server's `ListingCoBrokerageService` gives it. */
    fun coBrokerage(listingId: Long): CoBrokerage = coBrokerages[listingId] ?: CoBrokerage()

    fun match(id: Long): Match? = matches.firstOrNull { it.id == id }

    fun summary(listing: Listing): ListingSummary = ListingSummary(
        id = listing.id,
        mandateId = listing.mandateId,
        agentId = listing.agentId,
        heroImageId = listing.heroImageId,
        propertyCategory = listing.propertyCategory,
        listingType = listing.listingType,
        status = listing.status,
        underOffer = listing.underOffer,
        cityId = listing.cityId,
        neighborhoodId = listing.neighborhoodId,
        propertyType = listing.propertyType,
        furnitureType = listing.furnitureType,
        rooms = listing.rooms,
        bathrooms = listing.bathrooms,
        area = listing.area,
        levels = listing.levels,
        units = listing.units,
        price = listing.price,
        currencyCode = listing.currencyCode,
        pricePeriodicityType = listing.pricePeriodicityType,
        availableFrom = listing.availableFrom,
        leaseTerm = listing.leaseTerm,
        title = listing.title,
        summary = listing.summary,
        url = listing.url,
        createdAt = listing.createdAt,
        modifiedAt = listing.modifiedAt,
        publishedAt = listing.publishedAt,
        closedAt = listing.closedAt,
    )

    private fun otherAgent(): Agent {
        val joined = world.daysAgo(400)
        val party = Party(
            id = OTHER_AGENT_ID,
            firstName = "Jean",
            lastName = "Collègue (démo)",
            email = "jean.collegue@demo.invalid",
            kycStatus = KycStatus.VERIFIED,
            createdAt = joined,
            modifiedAt = joined,
        )
        return Agent(
            id = OTHER_AGENT_ID,
            party = party,
            agentType = AgentType.INDEPENDANT,
            cityId = SandboxLocations.DOUALA,
            neighborhoodIds = listOf(SandboxLocations.AKWA, SandboxLocations.BONAPRISO, SandboxLocations.BONANJO),
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            whatsappNumber = "+237699000008",
            telegramConnected = false,
            createdAt = joined,
            modifiedAt = joined,
            joinedAt = joined,
        )
    }

    /** The sale's listing, sent back by the verification two days ago, its GPS reading taken in Bonapriso. */
    private fun saleListing(): Listing {
        val saved = world.daysAgo(3)
        return Listing(
            id = SALE_LISTING,
            version = 6,
            mandateId = SandboxMandates.APPROVED_SALE,
            agentId = Personas.BUSY_AGENT_ID,
            heroImageId = 7021L,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            listingType = ListingType.SALE,
            status = ListingStatus.DRAFT,
            cityId = SandboxLocations.DOUALA,
            neighborhoodId = SandboxLocations.AKWA,
            landmark = "Derrière la pharmacie du Centre",
            accessDirections = "Immeuble à la façade beige, 3e étage, porte de gauche.",
            latitude = 4.0302,
            longitude = 9.6951,
            propertyType = PropertyType.APARTMENT,
            furnitureType = FurnitureType.UNFURNISHED,
            rooms = 3,
            bathrooms = 2,
            livingRooms = 1,
            kitchens = 1,
            parkings = 1,
            area = 110,
            floorLevel = 3,
            waterMeter = true,
            dedicatedWaterMeter = true,
            electricityMeter = true,
            dedicatedElectricityMeter = true,
            securityGuard = true,
            price = SandboxMandates.SALE_PRICE,
            currencyCode = CURRENCY,
            pricePeriodicityType = PeriodicityType.NONE,
            agentRemarks = "Ascenseur en service, syndic joignable en semaine.",
            sections = ListingSection.entries.filter { it != ListingSection.UNKNOWN }.map { section ->
                ListingSectionSummary(
                    section = section,
                    status = if (section == ListingSection.PHOTOS) ListingSectionStatus.TO_VERIFY else ListingSectionStatus.VERIFIED,
                    required = section != ListingSection.REMARKS,
                    verifiedAt = saved.takeIf { section != ListingSection.PHOTOS },
                )
            },
            errorCodes = listOf(ErrorCode.LISTING_NOT_ENOUGH_IMAGES, ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD),
            retries = 0,
            createdAt = world.daysAgo(11),
            modifiedAt = world.daysAgo(2),
            verifiedAt = world.daysAgo(2),
        )
    }

    private fun saleImages(): List<ListingImage> = listOf(
        image(7021L, SALE_LISTING, IMAGE_FILES[1], ImageStatus.VERIFIED, "Séjour", "Séjour lumineux avec canapé"),
        image(7022L, SALE_LISTING, IMAGE_FILES[3], ImageStatus.REJECTED, null, null)
            .copy(errorMessage = "Photo trop sombre : la pièce n'est pas reconnaissable."),
    )

    /**
     * Five VERIFIED photos, ids following the listing's ([publishedImageIds]): a façade first (the hero), then four
     * rooms, the pictures rotated from one listing to the next so that the cards differ.
     */
    private fun publishedImages(listing: Listing): List<ListingImage> {
        val captions = listOf(
            "Façade" to "Façade de l'immeuble",
            "Séjour" to "Séjour meublé",
            "Chambre" to "Chambre principale",
            "Salon" to "Coin salon",
            "Chambre" to "Deuxième chambre",
        )
        val facades = listOf(IMAGE_FILES[0], IMAGE_FILES[4])
        val rooms = listOf(IMAGE_FILES[1], IMAGE_FILES[2], IMAGE_FILES[3], IMAGE_FILES[5])
        val offset = listings.indexOf(listing)
        return publishedImageIds(listing.id).mapIndexed { index, id ->
            val (title, description) = captions[index]
            val file = if (index == 0) facades[offset % facades.size] else rooms[(index - 1 + offset) % rooms.size]
            image(id, listing.id, file, ImageStatus.VERIFIED, title, description)
        }
    }

    // 5004 -> 7041..7045, 5101 -> 7111..7115
    private fun publishedImageIds(listingId: Long): List<Long> {
        val base = 7000L + (listingId % 1000) * 10
        return (1..MIN_IMAGES).map { base + it }
    }

    private fun image(
        id: Long,
        listingId: Long,
        file: String,
        status: ImageStatus,
        title: String?,
        description: String?,
    ): ListingImage {
        val url = IMAGE_BASE_URL + file
        return ListingImage(
            id = id,
            listingId = listingId,
            url = url,
            mimeType = "image/jpeg",
            status = status,
            title = title,
            description = description,
            width = if (status == ImageStatus.VERIFIED) IMAGE_WIDTH else null,
            height = if (status == ImageStatus.VERIFIED) IMAGE_HEIGHT else null,
            quality = if (status == ImageStatus.VERIFIED) 80 else null,
            variants = VARIANT_WIDTHS.map { ImageVariant(width = it, height = it * 2 / 3, url = url) },
            socialUrl = url,
        )
    }

    /**
     * A listing published [publishedDaysAgo], an apartment to rent unless given. A sale has no monthly period and no
     * lease; a listing [closedDaysAgo] is SOLD (a sale) or RENTED (a rental) since then, as its mandate closed. Its
     * `underOffer` is its mandate's `UNDER_OFFER` status, as the server's `ListingMapper` sets it.
     */
    private fun published(
        id: Long,
        mandateId: Long,
        agentId: Long,
        neighborhoodId: Long,
        quartier: String,
        rooms: Int,
        price: Long,
        furnitureType: FurnitureType,
        title: String,
        description: String,
        publishedDaysAgo: Long,
        generatorSet: Boolean = true,
        listingType: ListingType = ListingType.RENTAL,
        propertyType: PropertyType = PropertyType.APARTMENT,
        closedDaysAgo: Long? = null,
    ): Listing {
        val published = world.daysAgo(publishedDaysAgo)
        val closed = closedDaysAgo?.let { world.daysAgo(it) }
        val rental = listingType == ListingType.RENTAL
        val status = when {
            closed == null -> ListingStatus.PUBLISHED
            rental -> ListingStatus.RENTED
            else -> ListingStatus.SOLD
        }
        val mandate = mandates.mandates.single { it.id == mandateId }
        val location = SandboxLocations.all.single { it.id == neighborhoodId }
        return Listing(
            id = id,
            version = 8,
            mandateId = mandateId,
            agentId = agentId,
            heroImageId = publishedImageIds(id).first(),
            propertyCategory = PropertyCategory.RESIDENTIAL,
            listingType = listingType,
            status = status,
            underOffer = mandate.status == MandateStatus.UNDER_OFFER,
            cityId = SandboxLocations.DOUALA,
            neighborhoodId = neighborhoodId,
            landmark = "Près du carrefour principal de ${location.name}",
            accessDirections = "Deuxième immeuble à droite après le carrefour, 2e étage.",
            latitude = 4.0450,
            longitude = 9.6950,
            propertyType = propertyType,
            furnitureType = furnitureType,
            rooms = rooms,
            bathrooms = rooms.coerceAtMost(2),
            livingRooms = 1,
            kitchens = 1,
            parkings = 1,
            area = 45 + rooms * 25,
            floorLevel = 2.takeIf { propertyType == PropertyType.APARTMENT },
            waterMeter = true,
            dedicatedWaterMeter = true,
            electricityMeter = true,
            dedicatedElectricityMeter = true,
            generatorSet = generatorSet,
            securityGuard = true,
            price = price,
            currencyCode = CURRENCY,
            pricePeriodicityType = if (rental) PeriodicityType.MONTHLY else PeriodicityType.NONE,
            securityDeposit = 2.takeIf { rental },
            advanceRent = 3.takeIf { rental },
            leaseTerm = LEASE_TERM.takeIf { rental },
            noticePeriod = 1.takeIf { rental },
            sections = ListingSection.entries.filter { it != ListingSection.UNKNOWN }.map { section ->
                ListingSectionSummary(
                    section = section,
                    status = ListingSectionStatus.VERIFIED,
                    required = section != ListingSection.REMARKS,
                    verifiedAt = world.daysAgo(publishedDaysAgo + 2).takeIf { section != ListingSection.PHOTOS },
                )
            },
            title = title,
            summary = description.substringBefore(", "),
            description = description,
            url = "/douala/$quartier/listing/$id/${slug(title)}",
            retries = 0,
            createdAt = world.daysAgo(publishedDaysAgo + 4),
            modifiedAt = closed ?: published,
            publishedAt = published,
            closedAt = closed,
            verifiedAt = world.daysAgo(publishedDaysAgo + 1),
        )
    }

    /** A match of [search], Marc's rental search unless given: its agent is the search's, a full partial score unless given. */
    private fun match(
        id: Long,
        listingId: Long,
        status: MatchStatus,
        score: Double,
        neighborhoodScore: Double = 1.0,
        priceScore: Double = 1.0,
        roomsScore: Double = 1.0,
        amenitiesScore: Double,
        distanceKm: Double? = 0.0.takeIf { neighborhoodScore >= 1.0 },
        missingAmenities: List<String> = emptyList(),
        proposedAt: Date? = null,
        answeredAt: Date? = null,
        rejectionReasonCode: MatchRejectionReason? = null,
        modifiedAt: Date? = null,
        createdAt: Date? = null,
        search: Mandate = this.search,
    ): Match {
        val listing = listings.single { it.id == listingId }
        val created = createdAt ?: search.approvedAt!!
        return Match(
            id = id,
            mandateId = search.id,
            listingId = listingId,
            agentId = search.agentId!!,
            coBrokerage = listing.agentId != search.agentId,
            status = status,
            score = score,
            neighborhoodScore = neighborhoodScore,
            priceScore = priceScore,
            roomsScore = roomsScore,
            amenitiesScore = amenitiesScore,
            availabilityScore = 1.0,
            furnitureScore = 1.0,
            distanceKm = distanceKm,
            missingAmenities = missingAmenities,
            listingPrice = listing.price,
            rejectionReasonCode = rejectionReasonCode,
            proposedAt = proposedAt,
            answeredAt = answeredAt,
            createdAt = created,
            modifiedAt = modifiedAt ?: answeredAt ?: proposedAt ?: created,
        )
    }

    /**
     * The server's `CoBrokerageEstimates`: the share of the listing's mandate, and the estimate on a rental's rent ×
     * its lease term at its contract's commission, rounded by [SandboxCommissions] (the rounded commission times the
     * share, rounded). The busy agent's commission is its contract's; the other agent's is [OTHER_COMMISSION_RATE].
     */
    private fun coBrokerage(listing: Listing, mandates: SandboxMandates): CoBrokerage {
        val commissionRate = mandates.mandates.single { it.id == listing.mandateId }.contractId
            ?.let { contractId -> mandates.contracts.single { it.id == contractId }.commissionRate }
            ?: OTHER_COMMISSION_RATE
        val base = if (listing.listingType == ListingType.SALE) listing.price else listing.price * (listing.leaseTerm ?: 0)
        val amount = SandboxCommissions.coBrokerage(commissionRate, base, CO_BROKERAGE_RATE)
        return CoBrokerage(CO_BROKERAGE_RATE, Money(amount, CURRENCY), Money(base, CURRENCY))
    }

    // "Appartement meublé à Bonanjo" -> "appartement-meuble-a-bonanjo"
    private fun slug(title: String): String =
        Normalizer.normalize(title.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
}
