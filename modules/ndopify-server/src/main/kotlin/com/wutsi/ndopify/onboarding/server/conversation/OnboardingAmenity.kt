package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity

/**
 * The water, electricity and access amenities asked by the onboarding conversation, in the approved prototype's
 * button order, following Partner Central's `npc/ui/mandate/Amenity.kt` (the server cannot depend on the web app):
 * [key] is the DTO field name the callback carries, [label] the French button label verbatim and [group] the
 * question the amenity belongs to. Only the eleven water, electricity and access amenities are asked; security
 * amenities are out of scope.
 */
enum class OnboardingAmenity(
    val key: String,
    val label: String,
    val group: Group,
) {
    WATER_METER("waterMeter", "Compteur d'eau", Group.WATER),
    DEDICATED_WATER_METER("dedicatedWaterMeter", "Compteur d'eau individuel", Group.WATER),
    WATER_TANK("waterTank", "Citerne", Group.WATER),
    WATER_WELL("waterWell", "Forage", Group.WATER),
    ELECTRICITY_METER("electricityMeter", "Compteur électrique", Group.ELECTRICITY),
    DEDICATED_ELECTRICITY_METER(
        "dedicatedElectricityMeter",
        "Compteur électrique individuel",
        Group.ELECTRICITY,
    ),
    GENERATOR_SET("generatorSet", "Groupe électrogène", Group.ELECTRICITY),
    SOLAR_PANEL("solarPanel", "Panneaux solaires", Group.ELECTRICITY),
    ROAD_PAVED("roadPaved", "Route bitumée", Group.ACCESS),
    TRACK_ACCESSIBLE_BY_CAR("trackAccessibleByCar", "Piste accessible en voiture", Group.ACCESS),
    TRACK_INACCESSIBLE_BY_CAR("trackInaccessibleByCar", "Piste accessible à pied seulement", Group.ACCESS),
    ;

    /** The question an amenity belongs to, in asking order: water, electricity, access. */
    enum class Group { WATER, ELECTRICITY, ACCESS }

    /** Whether [draft] has this amenity ticked. */
    fun isSet(draft: OnboardingDraftEntity): Boolean = when (this) {
        WATER_METER -> draft.waterMeter
        DEDICATED_WATER_METER -> draft.dedicatedWaterMeter
        WATER_TANK -> draft.waterTank
        WATER_WELL -> draft.waterWell
        ELECTRICITY_METER -> draft.electricityMeter
        DEDICATED_ELECTRICITY_METER -> draft.dedicatedElectricityMeter
        GENERATOR_SET -> draft.generatorSet
        SOLAR_PANEL -> draft.solarPanel
        ROAD_PAVED -> draft.roadPaved
        TRACK_ACCESSIBLE_BY_CAR -> draft.trackAccessibleByCar
        TRACK_INACCESSIBLE_BY_CAR -> draft.trackInaccessibleByCar
    }

    /** A copy of [draft] with this amenity's field set to [value], without changing any other field. */
    fun set(draft: OnboardingDraftEntity, value: Boolean): OnboardingDraftEntity = when (this) {
        WATER_METER -> draft.copy(waterMeter = value)
        DEDICATED_WATER_METER -> draft.copy(dedicatedWaterMeter = value)
        WATER_TANK -> draft.copy(waterTank = value)
        WATER_WELL -> draft.copy(waterWell = value)
        ELECTRICITY_METER -> draft.copy(electricityMeter = value)
        DEDICATED_ELECTRICITY_METER -> draft.copy(dedicatedElectricityMeter = value)
        GENERATOR_SET -> draft.copy(generatorSet = value)
        SOLAR_PANEL -> draft.copy(solarPanel = value)
        ROAD_PAVED -> draft.copy(roadPaved = value)
        TRACK_ACCESSIBLE_BY_CAR -> draft.copy(trackAccessibleByCar = value)
        TRACK_INACCESSIBLE_BY_CAR -> draft.copy(trackInaccessibleByCar = value)
    }

    companion object {
        /** The amenities of [group] in button order. */
        fun of(group: Group): List<OnboardingAmenity> = entries.filter { it.group == group }

        /** The amenity whose [key] is [key], or null for an unknown key. */
        fun byKey(key: String): OnboardingAmenity? = entries.firstOrNull { it.key == key }
    }
}
