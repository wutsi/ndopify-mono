package com.wutsi.ndopify.demo.world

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
 * The listings of the world, their photos, and the matches of the busy agent's rental search
 * ([DemoMandates.APPROVED_RENTAL]), all in states the server produces today:
 * - [SALE_LISTING]: the sale's listing ([DemoMandates.APPROVED_SALE]), sent back by the verification as a `DRAFT` with
 *   its two codes: too few accepted photos (2, one refused) and a GPS reading outside Akwa. Its sections are the
 *   server's: every one the agent saved is `VERIFIED` (the server never resets one on a send-back), and PHOTOS is
 *   `TO_VERIFY` while a photo is refused.
 * - [LETTING_LISTING]: the busy agent's published rental ([DemoMandates.APPROVED_LETTING]), five verified photos.
 * - [OTHER_LISTINGS]: six published rentals of [otherAgent], on his mandates [DemoMandates.OTHER_MANDATES]; the last,
 *   [SENT_OFFER_LISTING], is the one of the offer sent to Marc ([DemoVisitsAndOffers.SENT_OFFER]), through the
 *   accepted match [SENT_OFFER_MATCH].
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
class DemoListings(private val world: DemoWorld, mandates: DemoMandates) {
    companion object {
        const val OTHER_AGENT_ID = 1004L

        const val SALE_LISTING = 5002L
        const val LETTING_LISTING = 5004L
        const val SENT_OFFER_LISTING = 5106L
        val OTHER_LISTINGS = listOf(5101L, 5102L, 5103L, 5104L, 5105L, SENT_OFFER_LISTING)

        const val ACCEPTED_MATCH = 6001L
        const val ACTIVE_MATCH = 6002L
        const val SHORTLISTED_MATCH = 6003L
        const val PROPOSED_MATCH = 6004L
        const val EXPIRED_MATCH = 6005L
        const val REJECTED_MATCH = 6006L
        const val SENT_OFFER_MATCH = 6007L

        /** The sent offer's listing's monthly rent, in [CURRENCY]. */
        const val SENT_OFFER_RENT = 230_000L

        /** The mock's own port (`server.port` in `application.yml`): the photo URLs never come from a request header. */
        const val PORT = 8090
        const val IMAGE_BASE_URL = "http://127.0.0.1:$PORT/demo/images/"

        /** The committed pictures under `static/demo/images/`: generated illustrations, no real property or person. */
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

    private val search = mandates.mandates.single { it.id == DemoMandates.APPROVED_RENTAL }

    val otherAgent: Agent = otherAgent()

    val listings: List<Listing> = listOf(
        saleListing(),
        published(
            id = LETTING_LISTING,
            mandateId = DemoMandates.APPROVED_LETTING,
            agentId = Personas.BUSY_AGENT_ID,
            neighborhoodId = DemoLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 2,
            rent = DemoMandates.LETTING_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres à louer à Bonanjo",
            description = "Appartement meublé au 2e étage d'un immeuble calme, à deux pas du quartier des affaires. " +
                "Salon lumineux, cuisine équipée, groupe électrogène et gardiennage.",
            publishedDaysAgo = 20,
        ),
        published(
            id = 5101L,
            mandateId = 3101L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = DemoLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 2,
            rent = 240_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres près du Palais à Bonanjo",
            description = "Appartement meublé et climatisé, compteurs individuels, groupe électrogène, parking sécurisé.",
            publishedDaysAgo = 40,
        ),
        published(
            id = 5102L,
            mandateId = 3102L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = DemoLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 3,
            rent = 280_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Grand appartement meublé de 3 chambres à Bonanjo",
            description = "Trois chambres dont une suite, grand séjour, balcon sur rue, groupe électrogène.",
            publishedDaysAgo = 35,
        ),
        published(
            id = 5103L,
            mandateId = 3103L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = DemoLocations.AKWA,
            quartier = "akwa",
            rooms = 2,
            rent = 230_000L,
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
            neighborhoodId = DemoLocations.BONAPRISO,
            quartier = "bonapriso",
            rooms = 1,
            rent = 200_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Studio meublé d'une chambre à Bonapriso",
            description = "Chambre, séjour et kitchenette, meublé, dans une résidence avec piscine et gardiennage.",
            publishedDaysAgo = 50,
        ),
        published(
            id = 5105L,
            mandateId = 3105L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = DemoLocations.AKWA,
            quartier = "akwa",
            rooms = 2,
            rent = 320_000L,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement haut standing de 2 chambres à Akwa",
            description = "Appartement neuf haut standing, meublé, ascenseur, groupe électrogène et parking.",
            publishedDaysAgo = 30,
        ),
        published(
            id = SENT_OFFER_LISTING,
            mandateId = 3106L,
            agentId = OTHER_AGENT_ID,
            neighborhoodId = DemoLocations.BONANJO,
            quartier = "bonanjo",
            rooms = 2,
            rent = SENT_OFFER_RENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            title = "Appartement meublé de 2 chambres avec balcon à Bonanjo",
            description = "Appartement meublé et lumineux, balcon, compteurs individuels, groupe électrogène et gardiennage.",
            publishedDaysAgo = 7,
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
    )

    private val coBrokerages: Map<Long, CoBrokerage> = listings.associate { listing ->
        listing.id to coBrokerage(listing, mandates)
    }

    fun listing(id: Long): Listing? = listings.firstOrNull { it.id == id }

    /** The listing's photos, oldest first (by id), every status. */
    fun images(listingId: Long): List<ListingImage> = images[listingId].orEmpty()

    /** The listing's activity, as the server's `ListingStatsService` counts it: the ACCEPTED matches are interested. */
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
            cityId = DemoLocations.DOUALA,
            neighborhoodIds = listOf(DemoLocations.AKWA, DemoLocations.BONAPRISO, DemoLocations.BONANJO),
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
            mandateId = DemoMandates.APPROVED_SALE,
            agentId = Personas.BUSY_AGENT_ID,
            heroImageId = 7021L,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            listingType = ListingType.SALE,
            status = ListingStatus.DRAFT,
            cityId = DemoLocations.DOUALA,
            neighborhoodId = DemoLocations.AKWA,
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
            price = DemoMandates.SALE_PRICE,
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

    private fun published(
        id: Long,
        mandateId: Long,
        agentId: Long,
        neighborhoodId: Long,
        quartier: String,
        rooms: Int,
        rent: Long,
        furnitureType: FurnitureType,
        title: String,
        description: String,
        publishedDaysAgo: Long,
        generatorSet: Boolean = true,
    ): Listing {
        val published = world.daysAgo(publishedDaysAgo)
        val location = DemoLocations.all.single { it.id == neighborhoodId }
        return Listing(
            id = id,
            version = 8,
            mandateId = mandateId,
            agentId = agentId,
            heroImageId = publishedImageIds(id).first(),
            propertyCategory = PropertyCategory.RESIDENTIAL,
            listingType = ListingType.RENTAL,
            status = ListingStatus.PUBLISHED,
            cityId = DemoLocations.DOUALA,
            neighborhoodId = neighborhoodId,
            landmark = "Près du carrefour principal de ${location.name}",
            accessDirections = "Deuxième immeuble à droite après le carrefour, 2e étage.",
            latitude = 4.0450,
            longitude = 9.6950,
            propertyType = PropertyType.APARTMENT,
            furnitureType = furnitureType,
            rooms = rooms,
            bathrooms = rooms.coerceAtMost(2),
            livingRooms = 1,
            kitchens = 1,
            parkings = 1,
            area = 45 + rooms * 25,
            floorLevel = 2,
            waterMeter = true,
            dedicatedWaterMeter = true,
            electricityMeter = true,
            dedicatedElectricityMeter = true,
            generatorSet = generatorSet,
            securityGuard = true,
            price = rent,
            currencyCode = CURRENCY,
            pricePeriodicityType = PeriodicityType.MONTHLY,
            securityDeposit = 2,
            advanceRent = 3,
            leaseTerm = LEASE_TERM,
            noticePeriod = 1,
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
            modifiedAt = published,
            publishedAt = published,
            verifiedAt = world.daysAgo(publishedDaysAgo + 1),
        )
    }

    /** A match of the rental search: its agent is the search's, a full partial score unless given. */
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
     * its lease term at its contract's commission. The busy agent's commission is its contract's; the other agent's is
     * [OTHER_COMMISSION_RATE].
     */
    private fun coBrokerage(listing: Listing, mandates: DemoMandates): CoBrokerage {
        val commissionRate = mandates.mandates.single { it.id == listing.mandateId }.contractId
            ?.let { contractId -> mandates.contracts.single { it.id == contractId }.commissionRate }
            ?: OTHER_COMMISSION_RATE
        val base = if (listing.listingType == ListingType.SALE) listing.price else listing.price * (listing.leaseTerm ?: 0)
        val amount = Math.round(commissionRate * CO_BROKERAGE_RATE * base / 10_000)
        return CoBrokerage(CO_BROKERAGE_RATE, Money(amount, CURRENCY), Money(base, CURRENCY))
    }

    // "Appartement meublé à Bonanjo" -> "appartement-meuble-a-bonanjo"
    private fun slug(title: String): String =
        Normalizer.normalize(title.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
}
