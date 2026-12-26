package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.LocationType

/**
 * The reference locations Partner Central needs: two real cities, each with three real neighbourhoods, at fixed ids.
 * Place names are reference data, not personal data, so they are real (unlike the world's people).
 */
object SandboxLocations {
    const val DOUALA = 2232593L
    const val YAOUNDE = 2220957L
    const val AKWA = 9100001L
    const val BONAPRISO = 9100002L
    const val BONANJO = 9100003L
    const val BASTOS = 9100101L
    const val ESSOS = 9100102L
    const val MVOG_MBI = 9100103L

    val all: List<Location> = listOf(
        city(DOUALA, "Douala", 2768400, 4.0511, 9.7679),
        city(YAOUNDE, "Yaoundé", 2765568, 3.8667, 11.5167),
        neighborhood(AKWA, DOUALA, "Akwa"),
        neighborhood(BONAPRISO, DOUALA, "Bonapriso"),
        neighborhood(BONANJO, DOUALA, "Bonanjo"),
        neighborhood(BASTOS, YAOUNDE, "Bastos"),
        neighborhood(ESSOS, YAOUNDE, "Essos"),
        neighborhood(MVOG_MBI, YAOUNDE, "Mvog-Mbi"),
    )

    private fun city(id: Long, name: String, population: Long, latitude: Double, longitude: Double) =
        Location(
            id = id,
            name = name,
            type = LocationType.CITY,
            country = "CM",
            population = population,
            latitude = latitude,
            longitude = longitude,
        )

    private fun neighborhood(id: Long, parentId: Long, name: String) =
        Location(id = id, parentId = parentId, name = name, type = LocationType.NEIGHBORHOOD, country = "CM")
}
