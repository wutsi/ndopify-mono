package com.wutsi.ndopify.npc.ui.match

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.LISTING_A
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.LISTING_B
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.LISTING_C
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MANDATE
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MATCH_A
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MATCH_B
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MATCH_C
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchRulesTest {
    private val sentAt = date(2026, 10, 28)
    private val answeredAt = date(2026, 10, 29)

    @Test
    fun matched() {
        assertTrue(MatchRules.matched(MANDATE))
        assertFalse(MatchRules.matched(MANDATE.copy(mandateType = MandateType.LISTING)))
        assertFalse(MatchRules.matched(MANDATE.copy(status = MandateStatus.ASSIGNED)))
        assertFalse(MatchRules.matched(MANDATE.copy(status = MandateStatus.CLOSED)))
    }

    @Test
    fun `tracked - a signed search`() {
        assertTrue(MatchRules.tracked(MANDATE))
        assertTrue(MatchRules.tracked(MANDATE.copy(status = MandateStatus.UNDER_OFFER)))
        assertFalse(MatchRules.tracked(MANDATE.copy(status = MandateStatus.ASSIGNED)))
        assertFalse(MatchRules.tracked(MANDATE.copy(mandateType = MandateType.LISTING)))
    }

    @Test
    fun `matched stays for the offer flow`() {
        assertTrue(MatchRules.matched(MANDATE))
        assertFalse(MatchRules.matched(MANDATE.copy(status = MandateStatus.UNDER_OFFER)))
    }

    @Test
    fun `order and actionable include a kept match`() {
        assertTrue(MatchStatus.SHORTLISTED in MatchRules.ORDER)
        assertTrue(MatchStatus.SHORTLISTED in MatchRules.ACTIONABLE)
        assertTrue(MatchStatus.SHORTLISTED in MatchRules.COUNTED)
        assertTrue(MatchStatus.SHORTLISTED in MatchRules.SEARCHED)
        assertEquals(MandateRules.Tag("Retenu", "success"), MatchRules.tag(MATCH_A.copy(status = MatchStatus.SHORTLISTED)))
    }

    @Test
    fun `resendable - sent, answered or not`() {
        assertTrue(MatchStatus.PROPOSED in MatchRules.RESENDABLE)
        assertTrue(MatchStatus.ACCEPTED in MatchRules.RESENDABLE)
        assertFalse(MatchStatus.ACTIVE in MatchRules.RESENDABLE)
        assertFalse(MatchStatus.EXPIRED in MatchRules.RESENDABLE)
        assertFalse(MatchStatus.REJECTED in MatchRules.RESENDABLE)
        assertFalse(MatchStatus.DISMISSED in MatchRules.RESENDABLE)
    }

    @Test
    fun `fit - listing A`() {
        val fit = MatchRules.fit(MATCH_A, MANDATE, LISTING_A)

        assertEquals(
            listOf(
                FitLine(true, "Dans le secteur recherché"),
                FitLine(true, "Dans le budget"),
                FitLine(true, "3 chambres, comme demandé"),
                FitLine(true, "Appartement, comme demandé"),
                FitLine(false, "2 équipements sur 3"),
                FitLine(true, "Disponible avant la date d'emménagement"),
                FitLine(true, "Non meublé, comme demandé"),
            ),
            fit,
        )
    }

    @Test
    fun `fit - listing B`() {
        val fit = MatchRules.fit(MATCH_B, MANDATE, LISTING_B).map { it.text }

        assertEquals(
            listOf(
                "Près du secteur recherché",
                "6\u00a0% au-dessus du budget",
                "4 chambres, une de plus que demandé",
                "Appartement, comme demandé",
                "Les 3 équipements demandés",
                "Disponible avant la date d'emménagement",
                "Non meublé, comme demandé",
            ),
            fit,
        )
    }

    @Test
    fun `fit - listing C`() {
        val fit = MatchRules.fit(MATCH_C, MANDATE, LISTING_C)

        assertEquals(FitLine(false, "2 chambres, une de moins que demandé"), fit[2])
        assertEquals(FitLine(true, "Appartement, comme demandé"), fit[3])
        assertEquals(FitLine(false, "1 équipement sur 3"), fit[4])
        assertEquals(FitLine(false, "Disponible moins d'un mois après la date d'emménagement"), fit[5])
    }

    @Test
    fun `fit - out of the sector, late, wrong rooms, furnished`() {
        val match = MATCH_A.copy(neighborhoodScore = 0.0, roomsScore = 0.0, availabilityScore = 0.0, furnitureScore = 0.0)
        val listing = LISTING_A.copy(rooms = 1, furnitureType = FurnitureType.FULLY_FURNISHED)

        val fit = MatchRules.fit(match, MANDATE, listing).map { it.text }

        assertEquals("Hors du secteur recherché", fit[0])
        assertEquals("1 chambre au lieu de 3", fit[2])
        assertEquals("Disponible plus d'un mois après la date d'emménagement", fit[5])
        assertEquals("Meublé : le client le veut non meublé", fit[6])
    }

    @Test
    fun `a sale match's availability is worded for a purchase`() {
        val search = MANDATE.copy(listingType = ListingType.SALE)

        assertEquals(
            "Disponible avant votre achat",
            MatchRules.fit(MATCH_A, search, LISTING_A).first { it.text.contains("votre achat") }.text,
        )
        assertEquals(
            "Disponible moins d'un mois après votre achat",
            MatchRules.fit(MATCH_C, search, LISTING_C).first { it.text.contains("votre achat") }.text,
        )
        assertEquals(
            "Disponible plus d'un mois après votre achat",
            MatchRules.fit(MATCH_A.copy(availabilityScore = 0.0), search, LISTING_A).first { it.text.contains("votre achat") }.text,
        )
    }

    @Test
    fun `fit - a rental's availability is unchanged`() {
        assertEquals(
            "Disponible avant la date d'emménagement",
            MatchRules.fit(MATCH_A, MANDATE, LISTING_A).first { it.text.contains("emménagement") }.text,
        )
    }

    @Test
    fun `fit - wants furnished`() {
        val mandate = MANDATE.copy(furnitureType = FurnitureType.FULLY_FURNISHED)
        val match = MATCH_A.copy(furnitureScore = 0.0)

        assertEquals("Non meublé : le client le veut meublé", MatchRules.fit(match, mandate, LISTING_A).last().text)
        assertEquals(
            "Meublé, comme demandé",
            MatchRules.fit(MATCH_A, mandate, LISTING_A.copy(furnitureType = FurnitureType.FULLY_FURNISHED)).last().text,
        )
    }

    @Test
    fun `fit - studio without rooms`() {
        val listing = LISTING_A.copy(propertyType = PropertyType.STUDIO, rooms = null)
        val match = MATCH_A.copy(roomsScore = 0.0, typeScore = 0.0)

        val fit = MatchRules.fit(match, MANDATE, listing)

        assertEquals(FitLine(false, "Nombre de chambres non précisé"), fit[2])
    }

    @Test
    fun `fit - no rooms searched`() {
        val fit = MatchRules.fit(MATCH_A, MANDATE.copy(rooms = null), LISTING_A)

        assertEquals(FitLine(true, "3 chambres"), fit[2])
    }

    @Test
    fun `fit - no rooms searched nor listed`() {
        val fit = MatchRules.fit(MATCH_A, MANDATE.copy(rooms = null), LISTING_A.copy(rooms = null)).map { it.text }

        assertEquals(6, fit.size)
        assertFalse(fit.any { it.contains("chambre") })
    }

    @Test
    fun `fit - one amenity asked`() {
        val mandate = MANDATE.copy(generatorSet = false, securedFenced = false)

        assertEquals("L'équipement demandé", MatchRules.fit(MATCH_A.copy(amenitiesScore = 1.0), mandate, LISTING_A)[4].text)
    }

    @Test
    fun `fit - track on foot asked, not an amenity`() {
        val mandate = MANDATE.copy(securedFenced = false, trackInaccessibleByCar = true)
        val match = MATCH_A.copy(amenitiesScore = 0.5)

        assertEquals(FitLine(false, "1 équipement sur 2"), MatchRules.fit(match, mandate, LISTING_A)[4])
    }

    @Test
    fun `fit - only the track on foot asked`() {
        val mandate = MANDATE.copy(generatorSet = false, securedFenced = false, waterTank = false, trackInaccessibleByCar = true)

        val fit = MatchRules.fit(MATCH_A.copy(amenitiesScore = 1.0), mandate, LISTING_A).map { it.text }

        assertEquals(6, fit.size)
        assertFalse(fit.any { it.contains("équipement") })
    }

    @Test
    fun `fit - sparse search`() {
        val mandate = MANDATE.copy(
            generatorSet = false,
            securedFenced = false,
            waterTank = false,
            furnitureType = null,
            neighborhoodIds = emptyList(),
            price = MANDATE.price.copy(amount = 0),
        )

        val fit = MatchRules.fit(MATCH_A.copy(amenitiesScore = 1.0), mandate, LISTING_A).map { it.text }

        assertEquals(
            listOf(
                "Dans le secteur recherché",
                "Dans le budget",
                "3 chambres, comme demandé",
                "Appartement, comme demandé",
                "Disponible avant la date d'emménagement",
            ),
            fit,
        )
    }

    @Test
    fun `fit - unknown furniture searched`() {
        val fit = MatchRules.fit(MATCH_A, MANDATE.copy(furnitureType = FurnitureType.UNKNOWN), LISTING_A)

        assertEquals(6, fit.size)
    }

    @Test
    fun `fit - commercial sibling`() {
        val mandate = MANDATE.copy(
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.OFFICE,
            rooms = null,
        )
        val listing = LISTING_A.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = PropertyType.RETAIL)

        val fit = MatchRules.fit(MATCH_A.copy(typeScore = 0.9), mandate, listing).map { it.text }

        assertTrue("Boutique au lieu de bureau" in fit)
    }

    @Test
    fun `fit - housing sibling elides before a vowel`() {
        val listing = LISTING_A.copy(propertyType = PropertyType.HOUSE)

        val fit = MatchRules.fit(MATCH_A.copy(typeScore = 0.8), MANDATE, listing).map { it.text }

        assertTrue("Maison au lieu d'appartement" in fit)
    }

    @Test
    fun `fit - sibling of an entrepot elides`() {
        val mandate = MANDATE.copy(
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.INDUSTRIAL,
            rooms = null,
        )
        val listing = LISTING_A.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = PropertyType.OFFICE)

        val fit = MatchRules.fit(MATCH_A.copy(typeScore = 0.8), mandate, listing).map { it.text }

        assertTrue("Bureau au lieu d'entrepôt" in fit)
    }

    @Test
    fun `fit - no type in the payload`() {
        // A Match deserialized from an older server has typeScore = 1.0 by default
        val match = jacksonObjectMapper()
            .readValue("""{"mandateId":${MANDATE.id},"listingId":${LISTING_A.id}}""", Match::class.java)

        assertEquals(1.0, match.typeScore)
        assertTrue("Appartement, comme demandé" in MatchRules.fit(match, MANDATE, LISTING_A).map { it.text })
    }

    // A buyer's search for a building sold as a whole: 10 units over 3 levels.
    private val buildingSearch = MANDATE.copy(
        listingType = ListingType.SALE,
        propertyCategory = PropertyCategory.COMMERCIAL,
        propertyType = PropertyType.BUILDING,
        rooms = null,
        units = 10,
        levels = 3,
        price = Money(250_000_000, "XAF", PeriodicityType.NONE),
        furnitureType = null,
        generatorSet = false,
        securedFenced = false,
        waterTank = false,
    )

    private fun building(units: Int?, levels: Int?) = LISTING_A.copy(
        propertyType = PropertyType.BUILDING,
        propertyCategory = PropertyCategory.COMMERCIAL,
        rooms = null,
        units = units,
        levels = levels,
    )

    @Test
    fun `a building pair's fit reads its units and its étages, not its rooms nor amenities`() {
        val fit = MatchRules.fit(MATCH_A, buildingSearch.copy(waterTank = true), building(units = 12, levels = 3))

        assertEquals(
            listOf(
                FitLine(true, "Dans le secteur recherché"),
                FitLine(true, "Dans le budget"),
                FitLine(true, "12 unités, comme demandé"),
                FitLine(true, "3 étages, comme demandé"),
                FitLine(true, "Disponible avant votre achat"),
            ),
            fit,
        )
        assertTrue(fit.none { it.text.contains("chambre") || it.text.contains("équipement") || it.text.contains("meublé") })
    }

    @Test
    fun `a building's counts word their closeness and the singular`() {
        assertEquals(
            FitLine(false, "12 unités au lieu de 10"),
            MatchRules.fit(MATCH_A.copy(unitsScore = 0.8), buildingSearch, building(units = 12, levels = 3))[2],
        )
        assertEquals(
            FitLine(false, "4 étages au lieu de 3"),
            MatchRules.fit(MATCH_A.copy(levelsScore = 0.5), buildingSearch, building(units = 12, levels = 4))[3],
        )
        assertEquals(
            FitLine(false, "1 unité au lieu de 10"),
            MatchRules.fit(MATCH_A.copy(unitsScore = 0.1), buildingSearch, building(units = 1, levels = 3))[2],
        )
        assertEquals(
            FitLine(true, "1 étage, comme demandé"),
            MatchRules.fit(MATCH_A, buildingSearch.copy(levels = 1), building(units = 10, levels = 1))[3],
        )
    }

    @Test
    fun `a building without a count says so and a search without one has no line`() {
        assertEquals(
            FitLine(false, "Nombre d'unités non précisé"),
            MatchRules.fit(MATCH_A, buildingSearch, building(units = null, levels = 3))[2],
        )
        assertEquals(
            FitLine(false, "Nombre d'étages non précisé"),
            MatchRules.fit(MATCH_A, buildingSearch, building(units = 12, levels = null))[3],
        )
        val fit = MatchRules.fit(MATCH_A, buildingSearch.copy(units = null, levels = null), building(units = 12, levels = 3))
        assertEquals(3, fit.size)
        assertTrue(fit.none { it.text.contains("unité") || it.text.contains("étage") })
    }

    @Test
    fun `a sale villa keeps today's fit`() {
        val search = MANDATE.copy(
            listingType = ListingType.SALE,
            propertyType = PropertyType.VILLA,
            rooms = "3",
            price = Money(250_000_000, "XAF", PeriodicityType.NONE),
        )
        val listing = LISTING_A.copy(propertyType = PropertyType.VILLA, units = 12, levels = 3)

        val fit = MatchRules.fit(MATCH_A, search, listing)

        assertEquals(7, fit.size)
        assertEquals(FitLine(true, "3 chambres, comme demandé"), fit[2])
        assertTrue(fit.none { it.text.contains("unité") || it.text.contains("étage") })
    }

    @Test
    fun tag() {
        assertEquals(MandateRules.Tag("Nouveau", "info"), MatchRules.tag(MATCH_A))
        assertEquals(MandateRules.Tag("En attente", "neutral"), MatchRules.tag(MATCH_A.copy(status = MatchStatus.PROPOSED)))
        assertEquals(MandateRules.Tag("Intéressé", "success"), MatchRules.tag(MATCH_A.copy(status = MatchStatus.ACCEPTED)))
        assertEquals(MandateRules.Tag("Expirée", "warning"), MatchRules.tag(MATCH_A.copy(status = MatchStatus.EXPIRED)))
    }

    @Test
    fun answer() {
        val proposed = MATCH_A.copy(status = MatchStatus.PROPOSED, proposedAt = sentAt)

        assertNull(MatchRules.answer(MATCH_A, FORMATTER))
        assertEquals("Envoyé le 28 oct. 2026", MatchRules.answer(proposed, FORMATTER))
        assertEquals(
            "Intéressé le 29 oct. 2026",
            MatchRules.answer(proposed.copy(status = MatchStatus.ACCEPTED, answeredAt = answeredAt), FORMATTER),
        )
        assertEquals("Envoyé le 28 oct. 2026", MatchRules.answer(proposed.copy(status = MatchStatus.ACCEPTED), FORMATTER))
        assertNull(MatchRules.answer(proposed.copy(status = MatchStatus.REJECTED, answeredAt = answeredAt), FORMATTER))
        assertEquals(
            "Envoyé le 28 oct. 2026, sans réponse",
            MatchRules.answer(proposed.copy(status = MatchStatus.EXPIRED), FORMATTER),
        )
    }

    @Test
    fun `outcomes - none`() {
        assertNull(MatchRules.outcomes(emptyList()))
        assertNull(MatchRules.outcomes(listOf(MATCH_A, MATCH_B.copy(status = MatchStatus.PROPOSED))))
    }

    @Test
    fun `outcomes - refused only`() {
        assertEquals("1 refusé", MatchRules.outcomes(listOf(MATCH_A.copy(status = MatchStatus.REJECTED))))
        assertEquals(
            "2 refusés",
            MatchRules.outcomes(
                listOf(MatchStatus.REJECTED, MatchStatus.REJECTED).map { MATCH_A.copy(status = it) },
            ),
        )
    }

    @Test
    fun `outcomes - expired only`() {
        assertEquals("1 sans réponse", MatchRules.outcomes(listOf(MATCH_A.copy(status = MatchStatus.EXPIRED))))
        assertEquals(
            "2 sans réponse",
            MatchRules.outcomes(
                listOf(MatchStatus.EXPIRED, MatchStatus.EXPIRED).map { MATCH_A.copy(status = it) },
            ),
        )
    }

    @Test
    fun `outcomes - refused and expired`() {
        val matches = listOf(
            MATCH_A.copy(status = MatchStatus.REJECTED),
            MATCH_B.copy(status = MatchStatus.EXPIRED),
            MATCH_C,
        )

        assertEquals("1 refusé · 1 sans réponse", MatchRules.outcomes(matches))
    }

    @Test
    fun interest() {
        assertEquals("Aucune personne intéressée", MatchRules.interest(0))
        assertEquals("1\u00A0personne intéressée", MatchRules.interest(1))
        assertEquals("3\u00A0personnes intéressées", MatchRules.interest(3))
    }

    @Test
    fun interestShort() {
        assertEquals("Aucune intéressée", MatchRules.interestShort(0))
        assertEquals("1\u00A0intéressée", MatchRules.interestShort(1))
        assertEquals("3\u00A0intéressées", MatchRules.interestShort(3))
    }

    private fun date(year: Int, month: Int, day: Int): Date =
        Date.from(ZonedDateTime.of(year, month, day, 12, 0, 0, 0, ZoneId.of("Africa/Douala")).toInstant())

    private fun leaseFit(searched: Int?, listed: Int?, score: Double, listingType: ListingType = ListingType.RENTAL) =
        MatchRules.fit(
            MATCH_A.copy(leaseTermScore = score),
            MANDATE.copy(listingType = listingType, leaseTerm = searched),
            LISTING_A.copy(leaseTerm = listed),
        )

    private fun List<FitLine>.leaseLines() = filter { it.text.startsWith("Bail") || it.text.startsWith("Durée du bail") }

    @Test
    fun `fit - rental same lease term`() {
        assertEquals(FitLine(true, "Bail de 12 mois, comme demandé"), leaseFit(12, 12, 1.0).last())
    }

    @Test
    fun `fit - rental other lease term`() {
        assertEquals(FitLine(false, "Bail de 6 mois au lieu de 12"), leaseFit(12, 6, 0.5).last())
    }

    @Test
    fun `fit - rental listing without lease term`() {
        assertEquals(FitLine(false, "Durée du bail non précisée"), leaseFit(12, null, 1.0).last())
    }

    @Test
    fun `fit - rental one month`() {
        assertEquals(FitLine(false, "Bail de 1 mois au lieu de 12"), leaseFit(12, 1, 1.0 / 12).last())
    }

    @Test
    fun `fit - rental search without lease term`() {
        assertEquals(emptyList(), leaseFit(null, 12, 1.0).leaseLines())
    }

    @Test
    fun `fit - sale has no lease line`() {
        assertEquals(emptyList(), leaseFit(12, 12, 1.0, ListingType.SALE).leaseLines())
        assertEquals(
            emptyList(),
            MatchRules.fit(
                MATCH_A,
                buildingSearch.copy(leaseTerm = 12),
                building(units = 10, levels = 3).copy(leaseTerm = 12),
            ).leaseLines(),
        )
    }

    @Test
    fun months() {
        assertEquals("1 mois", MatchRules.months(1))
        assertEquals("12 mois", MatchRules.months(12))
    }
}
