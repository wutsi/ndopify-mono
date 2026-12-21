package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingAmenityTest {
    private val draft = OnboardingDraftEntity(
        id = 1L,
        step = OnboardingStep.RECAP,
        propertyType = PropertyType.APARTMENT,
        cityId = 10L,
        rooms = "3",
        furnitureType = FurnitureType.FULLY_FURNISHED,
        ownerFirstName = "Étienne",
    )

    private val catalogue = linkedMapOf(
        OnboardingAmenity.Group.WATER to listOf(
            "waterMeter" to "Compteur d'eau",
            "dedicatedWaterMeter" to "Compteur d'eau individuel",
            "waterTank" to "Citerne",
            "waterWell" to "Forage",
        ),
        OnboardingAmenity.Group.ELECTRICITY to listOf(
            "electricityMeter" to "Compteur électrique",
            "dedicatedElectricityMeter" to "Compteur électrique individuel",
            "generatorSet" to "Groupe électrogène",
            "solarPanel" to "Panneaux solaires",
        ),
        OnboardingAmenity.Group.ACCESS to listOf(
            "roadPaved" to "Route bitumée",
            "trackAccessibleByCar" to "Piste accessible en voiture",
            "trackInaccessibleByCar" to "Piste accessible à pied seulement",
        ),
    )

    @Test
    fun `AC2 - the catalogue groups water, electricity and access in button order`() {
        assertEquals(
            listOf(
                OnboardingAmenity.Group.WATER,
                OnboardingAmenity.Group.ELECTRICITY,
                OnboardingAmenity.Group.ACCESS,
            ),
            OnboardingAmenity.Group.entries.toList(),
        )
        assertEquals(
            listOf(
                OnboardingAmenity.Group.WATER,
                OnboardingAmenity.Group.ELECTRICITY,
                OnboardingAmenity.Group.ACCESS,
            ),
            OnboardingAmenity.entries.map { it.group }.distinct(),
        )
        assertEquals(
            catalogue.values.flatten(),
            OnboardingAmenity.entries.map { it.key to it.label },
        )
        catalogue.forEach { (group, expected) ->
            assertEquals(expected, OnboardingAmenity.of(group).map { it.key to it.label }, "group $group")
        }
    }

    @Test
    fun `AC2 - byKey finds every entry and refuses an unknown key`() {
        OnboardingAmenity.entries.forEach { amenity ->
            assertEquals(amenity, OnboardingAmenity.byKey(amenity.key), amenity.name)
        }
        assertNull(OnboardingAmenity.byKey("securedFenced"))
        assertNull(OnboardingAmenity.byKey("unknown"))
        assertNull(OnboardingAmenity.byKey(""))
    }

    @Test
    fun `AC2 - set and isSet round-trip each amenity without touching another field`() {
        OnboardingAmenity.entries.forEach { amenity ->
            assertFalse(amenity.isSet(draft), amenity.name)
            assertEquals(draft, amenity.set(draft, false), amenity.name)
        }

        val allSet = OnboardingAmenity.entries.fold(draft) { current, amenity -> amenity.set(current, true) }
        OnboardingAmenity.entries.forEach { assertTrue(it.isSet(allSet), it.name) }
        OnboardingAmenity.entries.forEach { amenity ->
            val unset = amenity.set(allSet, false)
            assertFalse(amenity.isSet(unset), amenity.name)
            OnboardingAmenity.entries.filter { it != amenity }.forEach { other ->
                assertTrue(other.isSet(unset), "${other.name} was touched by unsetting ${amenity.name}")
            }
            assertEquals(allSet, amenity.set(unset, true), amenity.name)
        }

        OnboardingAmenity.entries.forEach { amenity ->
            val set = amenity.set(draft, true)
            assertTrue(amenity.isSet(set), amenity.name)
            OnboardingAmenity.entries.filter { it != amenity }.forEach { other ->
                assertFalse(other.isSet(set), "${other.name} was touched by setting ${amenity.name}")
            }
            assertEquals(draft, amenity.set(set, false), "${amenity.name} touched another field")
        }
    }
}
