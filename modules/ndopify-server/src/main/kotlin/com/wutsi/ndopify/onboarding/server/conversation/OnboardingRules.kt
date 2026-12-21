package com.wutsi.ndopify.onboarding.server.conversation

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.service.RentalTerms
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import java.util.Locale

/** The outcome of validating one typed onboarding answer: its normalised [value] or the French [message] to re-ask. */
sealed interface AnswerResult<out T> {
    data class Valid<T>(val value: T) : AnswerResult<T>
    data class Invalid(val message: String) : AnswerResult<Nothing>
}

/**
 * The fixed rules of the rental and sale onboarding conversation: the property category and type maps and labels of
 * *Proposer un bien* (rental and sale, matching Partner Central's `OfferPropertyRules`), the monthly/lease-term
 * bounds, the owner-field validators and the photo limits (matching Partner Central's listing photo rules). Rent
 * parsing lives in [OnboardingPriceParser], the area answer in [OnboardingAreaParser] and availability dates in
 * [OnboardingAvailability].
 */
object OnboardingRules {
    const val MIN_MONTHLY_RENT = 5_000L

    /**
     * The sale price floor of Partner Central's sale form (`OfferPropertyRules.MIN_SALE_PRICE` on the web app), kept
     * in sync here because the server cannot depend on the web app.
     */
    const val MIN_SALE_PRICE = 1_000_000L

    /** The mandate domain's deposit/advance bound, shared so onboarding accepts exactly what confirmation stores. */
    const val MAX_MONTHS = RentalTerms.MAX_MONTHS
    const val MIN_LEASE_MONTHS = 1
    const val MAX_LEASE_MONTHS = 12
    const val LIST_LIMIT = 10

    /**
     * The photo cap of one listing: delegates to [ListingImageService.MAX_PHOTOS], the single authoritative cap
     * shared by the listing photo rules, the onboarding step and the chat photo upload.
     */
    const val MAX_PHOTOS = ListingImageService.MAX_PHOTOS

    /** The per-photo size cap in MiB, derived from [DirectUploadService.MAX_BYTES] so the copy follows the upload. */
    val MAX_PHOTO_MB: Int = (DirectUploadService.MAX_BYTES / (1024 * 1024)).toInt()

    /**
     * The room choices of the key-facts question, matching Partner Central's `OfferPropertyRules.ROOMS` (`1`, `2`,
     * `3`, `4`, `5+`) because the server cannot depend on the web app; `5+` is stored as-is and shown as `5 et +`.
     */
    val ROOM_CHOICES = listOf("1", "2", "3", "4", "5+")

    /** The bathroom choices of the key-facts question; bathrooms are stored as integers, so there is no `5 et +`. */
    val BATHROOM_CHOICES = listOf(1, 2, 3, 4)

    /**
     * The furnishing choices in button order, *Meublé* then *Non meublé*, matching Partner Central's
     * `MandateLabels.FURNITURE_TYPE_LABELS` (the server cannot depend on the web app).
     */
    val FURNITURE_CHOICES = listOf(FurnitureType.FULLY_FURNISHED, FurnitureType.UNFURNISHED)

    private val FURNITURE_LABELS = mapOf(
        FurnitureType.FULLY_FURNISHED to "Meublé",
        FurnitureType.UNFURNISHED to "Non meublé",
    )

    /**
     * The category each property type belongs to for a rental, in *Proposer un bien* form order (matching
     * `OfferPropertyRules.CATEGORIES_BY_TYPE` on the web app, kept in sync here because the server cannot depend on
     * the web app). A rental offers neither land nor a building.
     */
    val CATEGORIES_BY_TYPE: Map<PropertyType, PropertyCategory> = linkedMapOf(
        PropertyType.APARTMENT to PropertyCategory.RESIDENTIAL,
        PropertyType.HOUSE to PropertyCategory.RESIDENTIAL,
        PropertyType.ROOM to PropertyCategory.RESIDENTIAL,
        PropertyType.STUDIO to PropertyCategory.RESIDENTIAL,
        PropertyType.DUPLEX to PropertyCategory.RESIDENTIAL,
        PropertyType.OFFICE to PropertyCategory.COMMERCIAL,
        PropertyType.RETAIL to PropertyCategory.COMMERCIAL,
        PropertyType.INDUSTRIAL to PropertyCategory.COMMERCIAL,
    )

    // A sale drops the room type, offers land under both usages (residential and commercial) and sells a building
    // under commercial only (matching OfferPropertyRules.SALE_CATEGORIES_BY_TYPE on the web app).
    private val SALE_CATEGORIES_BY_TYPE: Map<PropertyType, Set<PropertyCategory>> =
        (CATEGORIES_BY_TYPE - PropertyType.ROOM)
            .mapValues { (_, category) -> setOf(category) } +
            (PropertyType.LAND to setOf(PropertyCategory.RESIDENTIAL, PropertyCategory.COMMERCIAL)) +
            (PropertyType.BUILDING to setOf(PropertyCategory.COMMERCIAL))

    private val LABELS = mapOf(
        PropertyType.APARTMENT to "Appartement",
        PropertyType.HOUSE to "Villa, maison",
        PropertyType.ROOM to "Chambre",
        PropertyType.STUDIO to "Studio",
        PropertyType.DUPLEX to "Duplex",
        PropertyType.OFFICE to "Bureau",
        PropertyType.RETAIL to "Boutique, local commercial",
        PropertyType.INDUSTRIAL to "Entrepôt, local industriel",
        PropertyType.LAND to "Terrain",
        PropertyType.BUILDING to "Immeuble entier",
    )

    private val CATEGORY_LABELS = mapOf(
        PropertyCategory.RESIDENTIAL to "Résidentiel",
        PropertyCategory.COMMERCIAL to "Commercial",
    )

    private val NAME = Regex("^\\p{L}+(?:[ \\-'’]+\\p{L}+)*$")
    private val EMAIL = Regex("^[a-z0-9._%+\\-]+@[a-z0-9\\-]+(?:\\.[a-z0-9\\-]+)+$")
    private val MONTHS = Regex("^(\\d+)(?: mois)?$", RegexOption.IGNORE_CASE)
    private val PHONE_SEPARATORS = Regex("[\\s\\u00A0\\u2007\\u2009\\u202F\\u200B\\u2060\\uFEFF]+")

    private fun categoriesByType(listingType: ListingType): Map<PropertyType, Set<PropertyCategory>> =
        if (listingType == ListingType.SALE) {
            SALE_CATEGORIES_BY_TYPE
        } else {
            CATEGORIES_BY_TYPE.mapValues { setOf(it.value) }
        }

    /**
     * The property types offered for [category] and [listingType], in *Proposer un bien* order, mirroring
     * `OfferPropertyRules.propertyTypes` for both transactions.
     */
    fun propertyTypes(category: PropertyCategory, listingType: ListingType): List<PropertyType> =
        categoriesByType(listingType).filterValues { category in it }.keys.toList()

    /**
     * Whether [type] is offered for [category] and [listingType]; a null or unknown category, a null or legacy type
     * (`VILLA`, `UNKNOWN`) and any type not offered for the transaction never fit.
     */
    fun typeFits(category: PropertyCategory?, type: PropertyType?, listingType: ListingType): Boolean {
        if (category == null || type == null) return false
        return categoriesByType(listingType)[type]?.contains(category) == true
    }

    /** The French label of [type] shown on the type buttons, the recap, the handoff and position capture. */
    fun typeLabel(type: PropertyType): String = LABELS[type] ?: type.name

    /**
     * Whether the *Meublé ?* question applies to [category] and [type], mirroring Partner Central's
     * `OfferPropertyRules.needsFurniture` (the server cannot depend on the web app): residential types other than
     * land and a whole building, sale and rental alike.
     */
    fun asksFurniture(category: PropertyCategory?, type: PropertyType?): Boolean =
        category == PropertyCategory.RESIDENTIAL && type != null && type != PropertyType.BUILDING && type != PropertyType.LAND

    /**
     * Whether the amenity questions apply to [listingType] and [type], mirroring Partner Central's
     * `OfferPropertyRules.needsAmenities` (the server cannot depend on the web app): every type but a sale of a whole
     * building, a residential land sale included.
     */
    fun asksAmenities(listingType: ListingType?, type: PropertyType?): Boolean =
        !(listingType == ListingType.SALE && type == PropertyType.BUILDING)

    /**
     * The French label of a furnishing [type] on the buttons and the recap ("Meublé" / "Non meublé"), matching
     * Partner Central's `MandateLabels.FURNITURE_TYPE_LABELS`; an unknown value falls back to its name.
     */
    fun furnitureLabel(type: FurnitureType): String = FURNITURE_LABELS[type] ?: type.name

    /** The French label of [category] on the category buttons; an unknown category falls back to its name. */
    fun categoryLabel(category: PropertyCategory): String = CATEGORY_LABELS[category] ?: category.name

    /** The label of a stored room count on the rooms buttons and the recap: `5 et +` for `5+`, the value otherwise. */
    fun roomsLabel(rooms: String): String = if (rooms == "5+") "5 et +" else rooms

    /**
     * Trims an owner name and keeps it only when it is non-blank and made of Unicode letters, spaces, hyphens or
     * apostrophes. [fieldLabel] is the field's French name ("prénom", "nom") used in the required-field message.
     */
    fun cleanName(value: String?, fieldLabel: String): AnswerResult<String> {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return AnswerResult.Invalid(OnboardingCopy.requiredField(fieldLabel))
        }
        if (!NAME.matches(trimmed)) {
            return AnswerResult.Invalid(OnboardingCopy.NAME_INVALID)
        }
        return AnswerResult.Valid(trimmed)
    }

    /** Trims, lower-cases and checks the owner e-mail's simple syntax (synthetic `.test` domains are valid). */
    fun cleanEmail(value: String?): AnswerResult<String> {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return AnswerResult.Invalid(OnboardingCopy.EMAIL_REQUIRED)
        }
        val normalized = trimmed.lowercase(Locale.ROOT)
        if (!EMAIL.matches(normalized)) {
            return AnswerResult.Invalid(OnboardingCopy.EMAIL_INVALID)
        }
        return AnswerResult.Valid(normalized)
    }

    /**
     * Parses the owner's WhatsApp number with libphonenumber, reading a number without `+` in [tenant]'s
     * `countryCode` (its calling code is prefixed) and a `+`-prefixed number as given; Unicode whitespace/format
     * separators are normalised to a plain space first. Keeps mobile numbers only as E.164 (ex: `+237690000042`);
     * the refusal names the tenant country's national example (or omits it when none exists).
     */
    fun cleanWhatsapp(value: String?, tenant: TenantEntity): AnswerResult<String> {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return AnswerResult.Invalid(OnboardingCopy.WHATSAPP_REQUIRED)
        }
        val normalized = trimmed.replace(PHONE_SEPARATORS, " ")
        val util = PhoneNumberUtil.getInstance()
        val region = tenant.countryCode.trim().ifEmpty { null }
        val number: PhoneNumber = try {
            util.parse(normalized, region)
        } catch (_: NumberParseException) {
            return AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)))
        }
        val type = util.getNumberType(number)
        val mobile = type == PhoneNumberUtil.PhoneNumberType.MOBILE ||
            type == PhoneNumberUtil.PhoneNumberType.FIXED_LINE_OR_MOBILE
        if (!mobile || !util.isValidNumber(number)) {
            return AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)))
        }
        return AnswerResult.Valid(util.format(number, PhoneNumberFormat.E164))
    }

    /**
     * A whole non-negative count of months, optionally followed by `mois` (`2`, `2 mois`), or null for anything else
     * (fractions, negatives, letters, blank). Range checks depend on the field: 0..[MAX_MONTHS] for deposit and
     * advance, [MIN_LEASE_MONTHS]..[MAX_LEASE_MONTHS] for the lease term.
     */
    fun parseMonths(value: String?): Int? {
        val normalized = value
            ?.replace(Regex("[\\s\\u00A0\\u202F]+"), " ")
            ?.trim()
            .orEmpty()
        if (normalized.isEmpty()) return null
        val match = MONTHS.matchEntire(normalized) ?: return null
        return match.groupValues[1].toIntOrNull()
    }
}
