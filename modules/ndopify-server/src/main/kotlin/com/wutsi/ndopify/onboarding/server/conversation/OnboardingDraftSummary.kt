package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep

/**
 * The short description of an onboarding draft shown in the draft-exists, resumed and cancelled replies: the
 * transaction (omitted for a fresh draft still at the transaction step), the property type and the city and
 * neighbourhood names, joined by ` · ` and ` — `. Missing answers are omitted and a draft with none describes as an
 * empty string. Progress is counted on the approved eight-step scale, with the recap and edit picker both at step 8.
 */
object OnboardingDraftSummary {
    /** The one-based progress step shown as `(étape N sur 8)`. */
    fun stepNumber(step: OnboardingStep): Int = when (step) {
        OnboardingStep.TRANSACTION -> 1
        OnboardingStep.PROPERTY_CATEGORY, OnboardingStep.PROPERTY_TYPE -> 2
        OnboardingStep.CITY, OnboardingStep.CITY_LIST,
        OnboardingStep.NEIGHBOURHOOD_SECTOR, OnboardingStep.NEIGHBOURHOOD_LIST,
        -> 3
        OnboardingStep.FACTS, OnboardingStep.FACTS_BATHROOMS, OnboardingStep.FACTS_AREA,
        OnboardingStep.FURNITURE, OnboardingStep.AMENITIES_WATER,
        OnboardingStep.AMENITIES_ELECTRICITY, OnboardingStep.AMENITIES_ACCESS,
        -> 4
        OnboardingStep.RENT, OnboardingStep.DEPOSIT, OnboardingStep.ADVANCE,
        OnboardingStep.LEASE_TERM, OnboardingStep.AVAILABILITY, OnboardingStep.AVAILABILITY_DATE,
        OnboardingStep.SALE_PRICE,
        -> 5
        OnboardingStep.OWNER_FIRST_NAME, OnboardingStep.OWNER_LAST_NAME,
        OnboardingStep.OWNER_EMAIL, OnboardingStep.OWNER_WHATSAPP,
        -> 6
        OnboardingStep.PHOTOS -> 7
        OnboardingStep.RECAP, OnboardingStep.EDIT_PICKER -> 8
        OnboardingStep.UNKNOWN -> 1
    }

    /**
     * Describes [draft] with the already-resolved [cityName] and [neighbourhoodName] (a missing reference row passes
     * null and its fragment is omitted, never an id).
     */
    fun describe(
        draft: OnboardingDraftEntity,
        cityName: String?,
        neighbourhoodName: String?,
    ): String {
        val place = listOfNotNull(
            cityName?.takeIf { it.isNotBlank() },
            neighbourhoodName?.takeIf { it.isNotBlank() },
        )
        val hasAnswers = draft.propertyType != null || draft.cityId != null || draft.neighborhoodId != null
        val parts = buildList {
            if (draft.step != OnboardingStep.TRANSACTION || hasAnswers) {
                add(OnboardingCopy.transactionLabel(draft.listingType))
            }
            draft.propertyType?.let { add(OnboardingRules.typeLabel(it)) }
            if (place.isNotEmpty()) add(place.joinToString(" — "))
        }
        return parts.joinToString(" · ")
    }
}
