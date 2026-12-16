package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingSectionStatus
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.dto.UpdateListingRequest
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.springframework.web.util.UriComponentsBuilder
import java.time.LocalDate

/**
 * The rules of a listing's pages (the prototype's `LISTING_SECTIONS`, `LISTING_TAGS`, `LISTING_APPLIES` and
 * `LISTING_RULES` in partner-central.js): its checklist, in order, how its status reads, and the validation of each
 * section's form. The checklist's state (each section VERIFIED or not) is ndopify-server's: `Listing.sections`.
 * ndopify-server checks the required fields again, and the caution/advance range, not the lengths and the other
 * choices checked here.
 */
object ListingRules {
    /** Same as ndopify-server's `ListingSectionService.MIN_PHOTOS`. */
    const val MIN_PHOTOS = 5
    const val MAX_PHOTOS = 20
    const val MAX_PHOTO_BYTES = 5L * 1024 * 1024
    val PHOTO_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")

    const val MAX_LANDMARK = 100
    const val MAX_ACCESS_DIRECTIONS = 500
    const val MAX_REMARKS = 1000
    const val MAX_AVAILABILITY_DAYS = 365L

    // The road access: one answer, of the amenities' names
    const val ROAD_PAVED = "roadPaved"
    const val TRACK_ACCESSIBLE_BY_CAR = "trackAccessibleByCar"
    const val TRACK_INACCESSIBLE_BY_CAR = "trackInaccessibleByCar"
    val ROAD_ACCESS = listOf(ROAD_PAVED, TRACK_ACCESSIBLE_BY_CAR, TRACK_INACCESSIBLE_BY_CAR)

    // The terms' choices, in months; "none" is null
    val SECURITY_DEPOSITS = RentalTerms.MONTHS
    val ADVANCE_RENTS = RentalTerms.MONTHS

    // 1 to 12 months (a mandate's lease term, which the listing inherits: #445), 24 and 36
    val LEASE_TERMS = RentalTerms.LISTING_LEASE_TERMS
    val NOTICE_PERIODS = 1..3

    /**
     * The types of each category (the prototype's `data-categories`: LAND and BUILDING are residential); a sale
     * building and a sale plot of land are also commercial, see [typeCategories].
     */
    val TYPES: Map<PropertyCategory, List<PropertyType>> = linkedMapOf(
        PropertyCategory.RESIDENTIAL to listOf(
            PropertyType.APARTMENT,
            PropertyType.HOUSE,
            PropertyType.VILLA,
            PropertyType.DUPLEX,
            PropertyType.STUDIO,
            PropertyType.ROOM,
            PropertyType.BUILDING,
            PropertyType.LAND,
        ),
        PropertyCategory.COMMERCIAL to listOf(
            PropertyType.OFFICE,
            PropertyType.RETAIL,
            PropertyType.INDUSTRIAL,
        ),
    )

    /** The question each count field of *Le bien* belongs to (see [applies]); the area is always asked. */
    val COUNT_QUESTIONS: Map<String, String> = linkedMapOf(
        "rooms" to "rooms",
        "livingRooms" to "rooms",
        "bathrooms" to "bathrooms",
        "kitchens" to "kitchens",
        "parkings" to "parkings",
        "levels" to "levels",
        "units" to "units",
        "floorLevel" to "floorLevel",
    )

    // Counted on site: needed when asked; a building sale's two counts too
    private val REQUIRED_COUNTS = setOf("rooms", "bathrooms", "area")
    private val BUILDING_COUNTS = setOf("levels", "units")

    private const val COUNT_REQUIRED = "Indiquez ce nombre, compté sur place."
    private const val COUNT_INVALID = "Indiquez un nombre entier."
    private const val CHOICE_INVALID = "Choisissez une valeur de la liste."
    private const val MAX_COUNT_DIGITS = 6
    private const val MAX_AMOUNT_DIGITS = 12

    /** The checklist, in order. */
    val SECTIONS: List<ListingSection> = listOf(
        ListingSection.LOCATION,
        ListingSection.GPS,
        ListingSection.PROPERTY,
        ListingSection.AMENITIES,
        ListingSection.TERMS,
        ListingSection.PHOTOS,
        ListingSection.REMARKS,
    )

    /** The sections saved with a form: the photos are uploaded instead. */
    val FORM_SECTIONS: List<ListingSection> = SECTIONS - ListingSection.PHOTOS

    val LABELS: Map<ListingSection, String> = linkedMapOf(
        ListingSection.LOCATION to "Emplacement",
        ListingSection.GPS to "Position GPS",
        ListingSection.PROPERTY to "Le bien",
        ListingSection.AMENITIES to "Eau, électricité, accès",
        ListingSection.TERMS to "Loyer et conditions",
        ListingSection.PHOTOS to "Photos",
        ListingSection.REMARKS to "Vos remarques",
    )

    /** The checklist page's message once a section is saved (the prototype's `SECTION_SAVED`). */
    val SAVED: Map<ListingSection, String> = linkedMapOf(
        ListingSection.LOCATION to "Emplacement enregistré.",
        ListingSection.GPS to "Position GPS enregistrée.",
        ListingSection.PROPERTY to "Caractéristiques du bien enregistrées.",
        ListingSection.AMENITIES to "Équipements enregistrés.",
        ListingSection.TERMS to "Loyer et conditions enregistrés.",
        ListingSection.REMARKS to "Remarques enregistrées.",
    )

    // A sale's terms are its price and the conditions of the sale: no rent, deposit, advance, lease term or notice.
    private const val SALE_TERMS = "Prix et conditions"
    private const val SALE_TERMS_SAVED = "Prix et conditions enregistrés."

    /** A seller's property. */
    private fun sale(listing: Listing): Boolean = listing.listingType == ListingType.SALE

    /** A building sold as a whole: captured by its étages and its unités, with no amenities section. */
    fun soldBuilding(listing: Listing): Boolean =
        sale(listing) && listing.propertyType == PropertyType.BUILDING

    /** The checklist's sections: a sold building has no *Eau, électricité, accès* one. */
    fun sections(listing: Listing): List<ListingSection> =
        if (soldBuilding(listing)) SECTIONS - ListingSection.AMENITIES else SECTIONS

    /** A section's label, as its checklist row and its page's title read it: a sale's TERMS are its price. */
    fun label(listing: Listing, section: ListingSection): String =
        if (section == ListingSection.TERMS && sale(listing)) SALE_TERMS else LABELS.getValue(section)

    /**
     * The checklist's message once a section is saved. A null [listing] (it couldn't be loaded, its page is locked
     * anyway) keeps the rental label.
     */
    fun saved(listing: Listing?, section: ListingSection): String =
        if (section == ListingSection.TERMS && listing != null && sale(listing)) SALE_TERMS_SAVED else SAVED.getValue(section)

    // Sent, and not published yet: the prototype's single "PENDING" step. VERIFIED too: ndopify-server publishes it.
    private val SENT = setOf(
        ListingStatus.PENDING_VERIFICATION,
        ListingStatus.UNDER_VERIFICATION,
        ListingStatus.VERIFIED,
        ListingStatus.PUBLISHING,
    )

    data class Tag(val label: String, val style: String)

    private val DRAFT_TAG = Tag("Brouillon", "info")
    private val SENT_TAG = Tag("En vérification", "warning")
    private val VERIFIED_TAG = Tag("Vérifiée", "success")
    private val HOLD_TAG = Tag("Vérifiée — publication en cours", "warning")
    private val PUBLISHED_TAG = Tag("Publiée", "success")
    private val UNDER_OFFER_TAG = Tag("Sous offre", "success")
    private val TO_FIX_TAG = Tag("À corriger", "warning")

    // Rented, sold, expired, cancelled: no wording in the prototype, which stops at the publication.
    private val CLOSED = setOf(ListingStatus.RENTED, ListingStatus.SOLD, ListingStatus.EXPIRED, ListingStatus.CANCELLED)
    private val CLOSED_TAG = Tag("Fermée", "neutral")

    /** The statuses a listing keeps its public page in: ndopify-server reads them publicly, so any agent may see them. */
    val PUBLIC_STATUSES: Set<ListingStatus> = setOf(ListingStatus.PUBLISHED, ListingStatus.RENTED, ListingStatus.SOLD)

    // PENDING (and UNKNOWN, never shown: the page is then locked): no code sets it yet, neither closed nor sent.
    private val PENDING_TAG = Tag("En attente", "warning")

    /** `/listings/{id}`, with `?back=` when [back] is given (encoded so its own query and fragment survive). */
    fun url(id: Long, back: String? = null): String =
        UriComponentsBuilder.fromPath("/listings/$id")
            .apply { back?.let { queryParam("back", it) } }
            .build()
            .encode()
            .toUriString()

    /** The URL's name of a section: `/listings/{id}/location`. */
    fun slug(section: ListingSection): String = section.name.lowercase()

    /** The form section of a URL's name; null for the photos (their own page) or anything else. */
    fun section(slug: String): ListingSection? = FORM_SECTIONS.firstOrNull { slug(it) == slug }

    fun tag(status: ListingStatus): Tag = when {
        status == ListingStatus.DRAFT -> DRAFT_TAG
        status == ListingStatus.VERIFIED -> VERIFIED_TAG
        sent(status) -> SENT_TAG
        status == ListingStatus.PUBLISHED -> PUBLISHED_TAG
        status in CLOSED -> CLOSED_TAG
        else -> PENDING_TAG
    }

    /**
     * A DRAFT sent back by the verification ([rejections]) is "À corriger", else as its status says. [publicationHold]
     * is the listing page's own variant for a VERIFIED listing that isn't published yet; every other caller keeps the
     * plain *Vérifiée* (the mandate line and the Espace agent's cards). [underOffer] is for a PUBLISHED listing whose
     * mandate is under offer: the listing page and [cardTag] (the Listing card on the mandate, agent profile and visit
     * pages) pass it and read *Sous offre*, while every other caller keeps the status's wording (the mandate line,
     * *Mes mandats*, *Suivi des correspondances*).
     */
    fun tag(listing: Listing, publicationHold: Boolean = false, underOffer: Boolean = false): Tag = when {
        underOffer && listing.status == ListingStatus.PUBLISHED -> UNDER_OFFER_TAG
        publicationHold && listing.status == ListingStatus.VERIFIED -> HOLD_TAG
        rejections(listing).isNotEmpty() -> TO_FIX_TAG
        else -> tag(listing.status)
    }

    /**
     * The Listing card's status badge (#721): every status except *Publiée*, *Sous offre* for a published listing whose
     * mandate is under offer, and *À corriger* for a DRAFT the verification sent back.
     */
    fun cardTag(listing: Listing): Tag? = tag(listing, underOffer = listing.underOffer).takeUnless { it == PUBLISHED_TAG }

    /**
     * The Listing card's status badge for a [ListingSummary]: *Sous offre* when a PUBLISHED one's mandate is under
     * offer, its status's badge otherwise, and none when it is *Publiée*.
     */
    fun cardTag(summary: ListingSummary): Tag? {
        if (summary.status == ListingStatus.PUBLISHED) return if (summary.underOffer) UNDER_OFFER_TAG else null
        return tag(summary.status).takeUnless { it == PUBLISHED_TAG }
    }

    /** Being checked by Ndopify: sent, not published yet. */
    fun sent(status: ListingStatus): Boolean = status in SENT

    /** Why the verification sent a listing back (one of `Listing.errorCodes`), and the section it's about, if any. */
    data class Rejection(val reason: String, val section: ListingSection?)

    // ndopify-server's verifiers' codes (ListingVerifierImage, ListingVerifierGeoLocalization)
    private val REJECTIONS = mapOf(
        ErrorCode.LISTING_NOT_ENOUGH_IMAGES to
            Rejection("Pas assez de photos acceptées : il en faut $MIN_PHOTOS au moins.", ListingSection.PHOTOS),
        ErrorCode.LISTING_MISSING_PHOTO to
            Rejection("Il faut au moins une photo du bien : un plan ou une carte ne suffisent pas.", ListingSection.PHOTOS),
        ErrorCode.LISTING_MISSING_LAT_LONG to Rejection("La position GPS du bien n'a pas été relevée.", ListingSection.GPS),
        ErrorCode.LISTING_MISSING_NEIGHBORHOOD to Rejection("Le quartier du bien n'est pas indiqué.", ListingSection.LOCATION),
        ErrorCode.LISTING_INVALID_NEIGHBORHOOD to
            Rejection("Le quartier indiqué n'est pas un quartier de la ville du bien.", ListingSection.LOCATION),
        ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD to
            Rejection("La position GPS relevée n'est pas dans le quartier indiqué.", ListingSection.GPS),
    )

    // INTERNAL_ERROR (the verification failed too many times) or a code this page doesn't know yet
    private val UNKNOWN_REJECTION = Rejection("La vérification de l'annonce n'a pas abouti.", null)

    /**
     * Why the verification sent a DRAFT back (ndopify-server has no rejected status: a DRAFT with `errorCodes` is one
     * sent back), in ndopify-server's order, each reason once; none for a DRAFT without code, nor another status.
     */
    fun rejections(listing: Listing): List<Rejection> {
        if (listing.status != ListingStatus.DRAFT) return emptyList()
        return listing.errorCodes.map { REJECTIONS[it] ?: UNKNOWN_REJECTION }.distinct()
    }

    /**
     * Saved by the agent on site (PHOTOS: enough images, none refused, one of them a photo of the property), as
     * ndopify-server's checklist says.
     */
    fun done(listing: Listing, section: ListingSection): Boolean =
        listing.sections.any { it.section == section && it.status == ListingSectionStatus.VERIFIED }

    /**
     * Needed to send the listing, as ndopify-server's checklist says (`ListingSectionSummary.required`: only REMARKS
     * isn't, today); a section it doesn't list is.
     */
    fun required(listing: Listing, section: ListingSection): Boolean =
        listing.sections.firstOrNull { it.section == section }?.required ?: true

    /** Every required section done: the listing can be sent. Without its checklist, it can't be told: no. */
    fun complete(listing: Listing): Boolean =
        listing.sections.isNotEmpty() && sections(listing).filter { required(listing, it) }.all { done(listing, it) }

    /** Only a DRAFT changes (one sent back by the verification too): nothing does while it's checked, nor once published. */
    fun editable(listing: Listing): Boolean = listing.status == ListingStatus.DRAFT

    /**
     * Whether a question of *Le bien* (`furniture`, `rooms`, `bathrooms`, `kitchens`, `parkings`, `levels`, `units`,
     * `floorLevel`) is asked for a type: the prototype's `LISTING_APPLIES`. None is, before a type is chosen. A
     * building sold as a whole is asked its levels and units, and neither bathroom nor parking.
     */
    fun applies(
        question: String,
        category: PropertyCategory?,
        type: PropertyType?,
        listingType: ListingType? = null,
    ): Boolean {
        if (type == null) return false
        val residential = category == PropertyCategory.RESIDENTIAL
        val building = sale(listingType) && type == PropertyType.BUILDING
        return when (question) {
            "furniture" -> residential && type !in setOf(PropertyType.BUILDING, PropertyType.LAND)
            "rooms" -> residential &&
                type !in setOf(PropertyType.ROOM, PropertyType.STUDIO, PropertyType.BUILDING, PropertyType.LAND)
            "bathrooms" -> type != PropertyType.LAND && !building
            "kitchens" -> residential && type !in setOf(PropertyType.ROOM, PropertyType.BUILDING, PropertyType.LAND)
            "parkings" -> type !in setOf(PropertyType.ROOM, PropertyType.LAND) && !building
            "levels" -> type in setOf(PropertyType.HOUSE, PropertyType.DUPLEX, PropertyType.BUILDING)
            "units" -> building
            "floorLevel" -> type in setOf(
                PropertyType.ROOM,
                PropertyType.STUDIO,
                PropertyType.APARTMENT,
                PropertyType.OFFICE,
                PropertyType.RETAIL,
            )
            else -> false
        }
    }

    /** The types a sale offers under COMMERCIAL without listing them there in [TYPES]: a whole building, a plot of land. */
    private val SALE_COMMERCIAL_TYPES = setOf(PropertyType.BUILDING, PropertyType.LAND)

    /**
     * The categories a type is offered under: its [TYPES] entries, plus COMMERCIAL for a sale [SALE_COMMERCIAL_TYPES]
     * type — a sale building and a sale plot of land are offered under both (a rental plot of land under none, see
     * [types]).
     */
    fun typeCategories(type: PropertyType, sale: Boolean): List<PropertyCategory> {
        val categories = TYPES.filterValues { type in it }.keys.toMutableList()
        if (sale && type in SALE_COMMERCIAL_TYPES && PropertyCategory.COMMERCIAL !in categories) {
            categories += PropertyCategory.COMMERCIAL
        }
        return categories
    }

    /**
     * Every type once, in *Le bien*'s order (the prototype's `listing/bien.html`): a sale adds its conditional types
     * where [TYPES] already puts them (a building before the offices) and lists a plot of land last; a rental lists no
     * plot of land.
     */
    fun allTypes(sale: Boolean): List<PropertyType> =
        TYPES.values.flatten().let { if (sale) it - PropertyType.LAND + PropertyType.LAND else it - PropertyType.LAND }

    /** The types of [category] a project may choose, in [allTypes]' order: a plot of land is sold, never let (#275). */
    fun types(category: PropertyCategory?, sale: Boolean): List<PropertyType> =
        if (category == null) emptyList() else allTypes(sale).filter { category in typeCategories(it, sale) }

    private fun sale(listingType: ListingType?): Boolean = listingType == ListingType.SALE

    fun typeFits(category: PropertyCategory?, type: PropertyType?, sale: Boolean): Boolean =
        category != null && type != null && type in types(category, sale)

    /**
     * The errors of a section's answers, by field: messages of the prototype's `LISTING_RULES`. The questions of
     * *Le bien* that don't apply to the type are ignored (without JS, the page shows them all), and a sale asks for its
     * price only: no rent, deposit, advance, lease term, notice nor furniture. [today] is in the tenant's time zone.
     */
    fun errors(
        section: ListingSection,
        form: ListingSectionForm,
        listing: Listing,
        today: LocalDate,
        formatter: TenantFormatter,
    ): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        val sale = sale(listing)
        when (section) {
            ListingSection.LOCATION -> {
                if (form.neighborhoodId?.trim()?.toLongOrNull() == null) {
                    errors["neighborhoodId"] = "Choisissez le quartier du bien."
                }
                val landmark = text(form.landmark)
                if (landmark == null) {
                    errors["landmark"] = "Indiquez un point de repère connu : école, carrefour, commerce…"
                } else if (landmark.length > MAX_LANDMARK) {
                    errors["landmark"] = "Le point de repère ne doit pas dépasser $MAX_LANDMARK caractères."
                }
                if ((text(form.accessDirections)?.length ?: 0) > MAX_ACCESS_DIRECTIONS) {
                    errors["accessDirections"] = "Ces indications ne doivent pas dépasser $MAX_ACCESS_DIRECTIONS caractères."
                }
            }

            ListingSection.GPS ->
                if (coordinate(form.latitude, 90.0) == null || coordinate(form.longitude, 180.0) == null) {
                    errors["latitude"] = "Relevez la position GPS depuis le bien."
                }

            ListingSection.PROPERTY -> {
                val category = category(form.propertyCategory)
                val type = type(form.propertyType)
                if (category == null) errors["propertyCategory"] = "Choisissez l'usage du bien."
                if (type == null || (category != null && !typeFits(category, type, sale))) {
                    errors["propertyType"] = "Choisissez le type de bien."
                }
                if (type != null) {
                    val building = soldBuilding(listing)
                    if (!sale && applies("furniture", category, type, listing.listingType) && furniture(form.furnitureType) == null) {
                        errors["furnitureType"] = "Indiquez si le bien est meublé."
                    }
                    counts(form).forEach { (field, value) ->
                        val asked = field == "area" || applies(COUNT_QUESTIONS.getValue(field), category, type, listing.listingType)
                        countError(field, value, asked, building)?.let { errors[field] = it }
                    }
                } else {
                    countError("area", form.area, true, false)?.let { errors["area"] = it }
                }
            }

            ListingSection.AMENITIES ->
                if (form.roadAccess !in ROAD_ACCESS) errors["roadAccess"] = "Indiquez l'accès routier au bien."

            ListingSection.TERMS -> {
                val price = text(form.price)
                val amount = price?.let { amount(it) }
                if (sale) {
                    // The prototype's wording (listing/conditions.html, LISTING_RULES): a sale has a sale price.
                    when {
                        price == null || amount?.let { it <= 0 } == true -> errors["price"] = "Indiquez le prix de vente."
                        amount == null -> errors["price"] = "Indiquez le prix de vente en chiffres, en ${formatter.currency()}."
                    }
                } else if (price == null) {
                    errors["price"] = "Indiquez le loyer mensuel."
                } else if (amount == null) {
                    errors["price"] = "Indiquez le loyer en chiffres, en ${formatter.currency()} par mois."
                } else if (amount <= 0) {
                    errors["price"] = "Indiquez le loyer mensuel."
                }
                if (!sale) {
                    optionalChoiceError(form.securityDeposit, SECURITY_DEPOSITS.toList())?.let { errors["securityDeposit"] = it }
                    optionalChoiceError(form.advanceRent, ADVANCE_RENTS.toList())?.let { errors["advanceRent"] = it }
                    optionalChoiceError(form.leaseTerm, LEASE_TERMS)?.let { errors["leaseTerm"] = it }
                    optionalChoiceError(form.noticePeriod, NOTICE_PERIODS.toList())?.let { errors["noticePeriod"] = it }
                }
                val date = date(form.availableFrom)
                if (date == null) {
                    errors["availableFrom"] = "Indiquez la date à laquelle le bien est libre."
                } else if (date.isAfter(today.plusDays(MAX_AVAILABILITY_DAYS))) {
                    errors["availableFrom"] = "Choisissez une date dans les 12 prochains mois."
                }
            }

            ListingSection.REMARKS ->
                if ((text(form.agentRemarks)?.length ?: 0) > MAX_REMARKS) {
                    errors["agentRemarks"] = "Vos remarques ne doivent pas dépasser $MAX_REMARKS caractères."
                }

            ListingSection.PHOTOS, ListingSection.UNKNOWN -> {}
        }
        return errors
    }

    /**
     * The request saving [section] from valid answers ([errors] is empty): only the section's fields, a question that
     * doesn't apply to the type sent as null, the road access as one of its three booleans. A sale's request never
     * carries furniture nor a rental term: a stale answer saved before is cleared.
     */
    fun request(section: ListingSection, form: ListingSectionForm, listing: Listing): UpdateListingRequest {
        val sale = sale(listing)
        val request = UpdateListingRequest(version = form.version, section = section)
        return when (section) {
            ListingSection.LOCATION -> request.copy(
                neighborhoodId = form.neighborhoodId?.trim()?.toLongOrNull(),
                landmark = text(form.landmark),
                accessDirections = text(form.accessDirections),
            )

            ListingSection.GPS -> request.copy(
                latitude = coordinate(form.latitude, 90.0),
                longitude = coordinate(form.longitude, 180.0),
            )

            ListingSection.PROPERTY -> {
                val category = category(form.propertyCategory)
                val type = type(form.propertyType)
                fun count(field: String, value: String?): Int? =
                    if (applies(COUNT_QUESTIONS.getValue(field), category, type, listing.listingType)) count(value) else null
                request.copy(
                    propertyCategory = category,
                    propertyType = type,
                    furnitureType = if (!sale && applies("furniture", category, type, listing.listingType)) {
                        furniture(form.furnitureType)
                    } else {
                        null
                    },
                    rooms = count("rooms", form.rooms),
                    livingRooms = count("livingRooms", form.livingRooms),
                    bathrooms = count("bathrooms", form.bathrooms),
                    kitchens = count("kitchens", form.kitchens),
                    parkings = count("parkings", form.parkings),
                    levels = count("levels", form.levels),
                    units = count("units", form.units),
                    floorLevel = count("floorLevel", form.floorLevel),
                    area = count(form.area),
                )
            }

            ListingSection.AMENITIES -> request.copy(
                waterMeter = form.waterMeter,
                dedicatedWaterMeter = form.dedicatedWaterMeter,
                waterTank = form.waterTank,
                waterWell = form.waterWell,
                electricityMeter = form.electricityMeter,
                dedicatedElectricityMeter = form.dedicatedElectricityMeter,
                generatorSet = form.generatorSet,
                solarPanel = form.solarPanel,
                roadPaved = form.roadAccess == ROAD_PAVED,
                trackAccessibleByCar = form.roadAccess == TRACK_ACCESSIBLE_BY_CAR,
                trackInaccessibleByCar = form.roadAccess == TRACK_INACCESSIBLE_BY_CAR,
                securedFenced = form.securedFenced,
                securityGuard = form.securityGuard,
                videoSurveillance = form.videoSurveillance,
            )

            ListingSection.TERMS -> request.copy(
                price = text(form.price)?.let { amount(it) },
                securityDeposit = if (sale) null else choice(form.securityDeposit, SECURITY_DEPOSITS.toList()),
                advanceRent = if (sale) null else choice(form.advanceRent, ADVANCE_RENTS.toList()),
                leaseTerm = if (sale) null else choice(form.leaseTerm, LEASE_TERMS),
                noticePeriod = if (sale) null else choice(form.noticePeriod, NOTICE_PERIODS.toList()),
                availableFrom = date(form.availableFrom),
            )

            ListingSection.REMARKS -> request.copy(agentRemarks = text(form.agentRemarks))

            ListingSection.PHOTOS, ListingSection.UNKNOWN -> request
        }
    }

    private fun counts(form: ListingSectionForm): List<Pair<String, String?>> = listOf(
        "rooms" to form.rooms,
        "livingRooms" to form.livingRooms,
        "bathrooms" to form.bathrooms,
        "kitchens" to form.kitchens,
        "parkings" to form.parkings,
        "levels" to form.levels,
        "units" to form.units,
        "floorLevel" to form.floorLevel,
        "area" to form.area,
    )

    // Only for a question asked: required (rooms, bathrooms, area; a building sale's levels and units) or not, a
    // whole number, the area more than 0, the building's counts within their bounds
    private fun countError(field: String, value: String?, asked: Boolean, building: Boolean = false): String? {
        if (!asked) return null
        val required = field in REQUIRED_COUNTS || (building && field in BUILDING_COUNTS)
        val text = text(value) ?: return if (required) COUNT_REQUIRED else null
        val count = count(text) ?: return COUNT_INVALID
        return when {
            building && field == "levels" && count !in 1..30 -> "Indiquez un nombre d'étages, de 1 à 30."
            building && field == "units" && count !in 1..500 -> "Indiquez un nombre d'unités, de 1 à 500."
            field == "area" && count <= 0 -> "Indiquez la surface en m²."
            else -> null
        }
    }

    private fun optionalChoiceError(value: String?, choices: List<Int>): String? =
        if (text(value) != null && choice(value, choices) == null) CHOICE_INVALID else null

    private fun text(value: String?): String? = value?.trim()?.ifEmpty { null }

    /** "3", never "-1", "1.5" or "1e3". */
    fun count(value: String?): Int? =
        text(value)?.takeIf { it.length <= MAX_COUNT_DIGITS && it.all { c -> c.isDigit() } }?.toInt()

    private fun choice(value: String?, choices: List<Int>): Int? = count(value)?.takeIf { it in choices }

    /** "150 000" or "150.000" → 150000; anything but digits and separators ("150k") → null, unlike a typo read as another amount. */
    fun amount(value: String): Long? =
        value.filterNot { it.isWhitespace() || it == '.' || it == '\u00a0' || it == '\u202f' }
            .takeIf { it.isNotEmpty() && it.length <= MAX_AMOUNT_DIGITS && it.all { c -> c.isDigit() } }
            ?.toLong()

    // "4.0335" or "4,0335", within ±[max]
    private fun coordinate(value: String?, max: Double): Double? =
        text(value)?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it in -max..max }

    private fun date(value: String?): LocalDate? =
        text(value)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun category(value: String?): PropertyCategory? =
        PropertyCategory.entries.firstOrNull { it.name == value && it != PropertyCategory.UNKNOWN }

    private fun type(value: String?): PropertyType? =
        PropertyType.entries.firstOrNull { it.name == value && it != PropertyType.UNKNOWN }

    private fun furniture(value: String?): FurnitureType? =
        FurnitureType.entries.firstOrNull { it.name == value && it != FurnitureType.UNKNOWN }
}
