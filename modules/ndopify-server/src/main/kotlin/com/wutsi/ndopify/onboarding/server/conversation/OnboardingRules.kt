package com.wutsi.ndopify.onboarding.server.conversation

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.server.service.RentalTerms
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import java.util.Locale

/** The outcome of validating one typed onboarding answer: its normalised [value] or the French [message] to re-ask. */
sealed interface AnswerResult<out T> {
    data class Valid<T>(val value: T) : AnswerResult<T>
    data class Invalid(val message: String) : AnswerResult<Nothing>
}

/**
 * The fixed rules of the rental and sale onboarding conversation: the approved property type lists and categories,
 * the monthly/lease-term bounds, the owner-field validators and the photo limits (matching Partner Central's listing
 * photo rules). Rent parsing lives in [OnboardingPriceParser], the area answer in [OnboardingAreaParser] and
 * availability dates in [OnboardingAvailability].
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
     * The photo cap of one listing, matching Partner Central's `ListingRules.MAX_PHOTOS` (the server cannot depend
     * on the web app); validation and the photo copy share this value.
     */
    const val MAX_PHOTOS = 20

    /** The per-photo size cap in MiB, derived from [DirectUploadService.MAX_BYTES] so the copy follows the upload. */
    val MAX_PHOTO_MB: Int = (DirectUploadService.MAX_BYTES / (1024 * 1024)).toInt()

    /**
     * The room choices of the key-facts question, matching Partner Central's `OfferPropertyRules.ROOMS` (`1`, `2`,
     * `3`, `4`, `5+`) because the server cannot depend on the web app; `5+` is stored as-is and shown as `5 et +`.
     */
    val ROOM_CHOICES = listOf("1", "2", "3", "4", "5+")

    /** The bathroom choices of the key-facts question; bathrooms are stored as integers, so there is no `5 et +`. */
    val BATHROOM_CHOICES = listOf(1, 2, 3, 4)

    val MAIN_TYPES = listOf(
        PropertyType.APARTMENT,
        PropertyType.HOUSE,
        PropertyType.VILLA,
        PropertyType.STUDIO,
        PropertyType.LAND,
    )

    val MORE_TYPES = listOf(
        PropertyType.ROOM,
        PropertyType.DUPLEX,
        PropertyType.BUILDING,
        PropertyType.RETAIL,
        PropertyType.OFFICE,
        PropertyType.INDUSTRIAL,
    )

    private val LABELS = mapOf(
        PropertyType.APARTMENT to "Appartement",
        PropertyType.HOUSE to "Maison",
        PropertyType.VILLA to "Villa",
        PropertyType.STUDIO to "Studio",
        PropertyType.LAND to "Terrain",
        PropertyType.ROOM to "Chambre",
        PropertyType.DUPLEX to "Duplex",
        PropertyType.BUILDING to "Immeuble",
        PropertyType.RETAIL to "Local commercial",
        PropertyType.OFFICE to "Bureau",
        PropertyType.INDUSTRIAL to "Entrepôt",
    )

    private val NAME = Regex("^\\p{L}+(?:[ \\-'’]+\\p{L}+)*$")
    private val EMAIL = Regex("^[a-z0-9._%+\\-]+@[a-z0-9\\-]+(?:\\.[a-z0-9\\-]+)+$")
    private val MONTHS = Regex("^(\\d+)(?: mois)?$", RegexOption.IGNORE_CASE)

    /** The French label of [type] shown on the type buttons and the recap; an unknown type falls back to its name. */
    fun typeLabel(type: PropertyType): String = LABELS[type] ?: type.name

    /** The label of a stored room count on the rooms buttons and the recap: `5 et +` for `5+`, the value otherwise. */
    fun roomsLabel(rooms: String): String = if (rooms == "5+") "5 et +" else rooms

    /**
     * The category derived from [type]: commercial for retail, office and industrial; residential for every other
     * approved type (apartments, houses, villas, studios, land, rooms, duplexes and buildings); unknown otherwise.
     */
    fun category(type: PropertyType): PropertyCategory = when (type) {
        PropertyType.RETAIL, PropertyType.OFFICE, PropertyType.INDUSTRIAL -> PropertyCategory.COMMERCIAL
        PropertyType.APARTMENT, PropertyType.HOUSE, PropertyType.VILLA, PropertyType.STUDIO, PropertyType.LAND,
        PropertyType.ROOM, PropertyType.DUPLEX, PropertyType.BUILDING -> PropertyCategory.RESIDENTIAL
        PropertyType.UNKNOWN -> PropertyCategory.UNKNOWN
    }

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
     * Parses the owner's WhatsApp number with libphonenumber, reading a number without country code as
     * [tenant]'s `countryCode`, and keeps mobile numbers only as E.164 (ex: `+237690000042`).
     */
    fun cleanWhatsapp(value: String?, tenant: TenantEntity): AnswerResult<String> {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return AnswerResult.Invalid(OnboardingCopy.WHATSAPP_REQUIRED)
        }
        val util = PhoneNumberUtil.getInstance()
        val region = tenant.countryCode.trim().ifEmpty { null }
        val number: PhoneNumber = try {
            util.parse(trimmed, region)
        } catch (_: NumberParseException) {
            return AnswerResult.Invalid(OnboardingCopy.WHATSAPP_INVALID)
        }
        val type = util.getNumberType(number)
        val mobile = type == PhoneNumberUtil.PhoneNumberType.MOBILE ||
            type == PhoneNumberUtil.PhoneNumberType.FIXED_LINE_OR_MOBILE
        if (!mobile || !util.isValidNumber(number)) {
            return AnswerResult.Invalid(OnboardingCopy.WHATSAPP_INVALID)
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
