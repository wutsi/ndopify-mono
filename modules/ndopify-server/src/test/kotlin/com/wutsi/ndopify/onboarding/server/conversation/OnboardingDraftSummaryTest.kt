package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import kotlin.test.Test
import kotlin.test.assertEquals

class OnboardingDraftSummaryTest {
    private fun draft(
        listingType: ListingType = ListingType.RENTAL,
        propertyType: PropertyType? = PropertyType.APARTMENT,
        cityId: Long? = 10L,
        neighborhoodId: Long? = 100L,
        step: OnboardingStep = OnboardingStep.FACTS,
    ) = OnboardingDraftEntity(
        id = 1L,
        agentId = 20L,
        step = step,
        listingType = listingType,
        propertyType = propertyType,
        cityId = cityId,
        neighborhoodId = neighborhoodId,
    )

    @Test
    fun `AC2 - a draft summary shows transaction, type, city and neighbourhood like the prototype`() {
        assertEquals(
            "Location · Appartement · Yaoundé — Bastos",
            OnboardingDraftSummary.describe(draft(), "Yaoundé", "Bastos"),
        )
        assertEquals(
            "Vente · Villa, maison · Douala — Bonapriso",
            OnboardingDraftSummary.describe(
                draft(
                    listingType = ListingType.SALE,
                    propertyType = PropertyType.HOUSE,
                    cityId = 11L,
                    neighborhoodId = 200L,
                ),
                "Douala",
                "Bonapriso",
            ),
        )
    }

    @Test
    fun `AC2 - partial and empty drafts omit unanswered parts`() {
        assertEquals(
            "Location · Appartement · Yaoundé",
            OnboardingDraftSummary.describe(draft(neighborhoodId = null), "Yaoundé", null),
        )
        assertEquals(
            "Location · Appartement",
            OnboardingDraftSummary.describe(draft(cityId = null, neighborhoodId = null), null, null),
        )
        assertEquals(
            "Vente · Villa, maison",
            OnboardingDraftSummary.describe(
                draft(listingType = ListingType.SALE, propertyType = PropertyType.HOUSE, cityId = null, neighborhoodId = null),
                null,
                null,
            ),
        )
        assertEquals(
            "Location · Appartement · Yaoundé — Bastos",
            OnboardingDraftSummary.describe(draft(), "Yaoundé", "Bastos"),
        )
        assertEquals(
            "Location · Appartement",
            OnboardingDraftSummary.describe(draft(), null, null),
        )
        assertEquals(
            "Location",
            OnboardingDraftSummary.describe(draft(propertyType = null, cityId = null, neighborhoodId = null), null, null),
        )
        assertEquals(
            "",
            OnboardingDraftSummary.describe(
                draft(
                    propertyType = null,
                    cityId = null,
                    neighborhoodId = null,
                    step = OnboardingStep.TRANSACTION,
                ),
                null,
                null,
            ),
        )
        assertEquals(
            "",
            OnboardingDraftSummary.describe(
                OnboardingDraftEntity(id = 1L, agentId = 20L, step = OnboardingStep.TRANSACTION),
                null,
                null,
            ),
        )
        assertEquals(
            "Location",
            OnboardingDraftSummary.describe(OnboardingDraftEntity(id = 1L, agentId = 20L), null, null),
        )
        assertEquals(
            "Location · Appartement · Yaoundé — Bastos",
            OnboardingDraftSummary.describe(
                draft(step = OnboardingStep.TRANSACTION),
                "Yaoundé",
                "Bastos",
            ),
        )
    }

    @Test
    fun `AC3 - the cancelled summary drops the step suffix and all steps map to the eight-step numbers`() {
        val summary = OnboardingDraftSummary.describe(draft(), "Yaoundé", "Bastos")
        assertEquals("Location · Appartement · Yaoundé — Bastos", summary)
        assertEquals(
            "Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /ajouter ou Ajouter un bien pour recommencer.",
            OnboardingCopy.cancelled(summary),
        )

        val expected = mapOf(
            OnboardingStep.UNKNOWN to 1,
            OnboardingStep.TRANSACTION to 1,
            OnboardingStep.PROPERTY_CATEGORY to 2,
            OnboardingStep.PROPERTY_TYPE to 2,
            OnboardingStep.CITY to 3,
            OnboardingStep.CITY_LIST to 3,
            OnboardingStep.NEIGHBOURHOOD_SECTOR to 3,
            OnboardingStep.NEIGHBOURHOOD_LIST to 3,
            OnboardingStep.FACTS to 4,
            OnboardingStep.FACTS_BATHROOMS to 4,
            OnboardingStep.FACTS_AREA to 4,
            OnboardingStep.FURNITURE to 4,
            OnboardingStep.AMENITIES_WATER to 4,
            OnboardingStep.AMENITIES_ELECTRICITY to 4,
            OnboardingStep.AMENITIES_ACCESS to 4,
            OnboardingStep.RENT to 5,
            OnboardingStep.DEPOSIT to 5,
            OnboardingStep.ADVANCE to 5,
            OnboardingStep.LEASE_TERM to 5,
            OnboardingStep.AVAILABILITY to 5,
            OnboardingStep.AVAILABILITY_DATE to 5,
            OnboardingStep.SALE_PRICE to 5,
            OnboardingStep.OWNER_FIRST_NAME to 6,
            OnboardingStep.OWNER_LAST_NAME to 6,
            OnboardingStep.OWNER_EMAIL to 6,
            OnboardingStep.OWNER_WHATSAPP to 6,
            OnboardingStep.PHOTOS to 7,
            OnboardingStep.RECAP to 8,
            OnboardingStep.EDIT_PICKER to 8,
        )
        assertEquals(OnboardingStep.entries.toSet(), expected.keys)
        expected.forEach { (step, number) ->
            assertEquals(number, OnboardingDraftSummary.stepNumber(step), "step $step")
        }
    }
}
