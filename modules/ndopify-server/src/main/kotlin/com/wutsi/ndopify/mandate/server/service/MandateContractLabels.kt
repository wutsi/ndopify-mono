package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.listing.dto.PropertyType

/**
 * The property labels the contract documents print, shared by the mandate contracts and the Lease agreement so both
 * word the same Property the same way (same labels as Partner Central's `MandateLabels`).
 */
internal object MandateContractLabels {
    const val WATER_METER = "Compteur d'eau"
    const val DEDICATED_WATER_METER = "Compteur d'eau individuel"
    const val WATER_TANK = "Citerne"
    const val WATER_WELL = "Forage"
    const val ELECTRICITY_METER = "Compteur électrique"
    const val DEDICATED_ELECTRICITY_METER = "Compteur électrique individuel"
    const val GENERATOR_SET = "Groupe électrogène"
    const val SOLAR_PANEL = "Panneaux solaires"
    const val ROAD_PAVED = "Route bitumée"
    const val TRACK_BY_CAR = "Piste accessible en voiture"
    const val TRACK_ON_FOOT = "Piste accessible à pied seulement"
    const val SECURED_FENCED = "Clôturé et sécurisé"
    const val SECURITY_GUARD = "Gardien"
    const val VIDEO_SURVEILLANCE = "Vidéosurveillance"

    // Same labels as Partner Central's MandateLabels
    private val PROPERTY_TYPES = mapOf(
        PropertyType.ROOM to "Chambre",
        PropertyType.STUDIO to "Studio",
        PropertyType.APARTMENT to "Appartement",
        PropertyType.HOUSE to "Maison",
        PropertyType.VILLA to "Villa",
        PropertyType.DUPLEX to "Duplex",
        PropertyType.RETAIL to "Boutique, local commercial",
        PropertyType.OFFICE to "Bureau",
        PropertyType.INDUSTRIAL to "Entrepôt, local industriel",
        PropertyType.BUILDING to "Immeuble",
        PropertyType.LAND to "Terrain",
    )

    private val ROOMS = mapOf(
        "1" to "1 chambre",
        "2" to "2 chambres",
        "3" to "3 chambres",
        "4" to "4 chambres",
        "5+" to "5 chambres et +",
    )

    fun propertyType(type: PropertyType?): String = PROPERTY_TYPES[type] ?: "Tout type de bien"

    fun rooms(value: String?): String? = value?.let { ROOMS[it] ?: it.ifBlank { null } }

    // "Compteur d'eau, Forage", or null when none is checked (the template leaves the group out)
    fun amenities(vararg amenities: Pair<Boolean, String>): String? =
        amenityList(*amenities).joinToString(", ").ifEmpty { null }

    // The checked labels, in the order they were given (the Lease agreement prints them as a list)
    fun amenityList(vararg amenities: Pair<Boolean, String>): List<String> =
        amenities.filter { (checked, _) -> checked }.map { (_, label) -> label }
}
