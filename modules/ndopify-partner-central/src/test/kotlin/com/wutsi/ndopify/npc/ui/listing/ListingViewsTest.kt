package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingSectionStatus
import com.wutsi.ndopify.listing.dto.ListingSectionSummary
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.service.TenantFixtures.TENANT
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageCallout
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferRules
import com.wutsi.ndopify.npc.ui.offer.ReceivedOfferCardView
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BONAPRISO
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.DOUALA
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.CoBrokerageVisitSummary
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingViewsTest {
    companion object {
        val CREATED: Date = Date.from(Instant.parse("2026-10-20T10:00:00Z"))
        val SENT: Date = Date.from(Instant.parse("2026-10-22T10:00:00Z"))

        /** A DRAFT whose location is checked, nothing else yet. */
        val LISTING = Listing(
            id = 501,
            version = 2,
            mandateId = 203,
            agentId = ProfileFixtures.AGENT.id,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            status = ListingStatus.DRAFT,
            cityId = DOUALA,
            neighborhoodId = BONAPRISO,
            landmark = "Derrière l'école publique",
            propertyType = PropertyType.APARTMENT,
            rooms = 2,
            area = 85,
            roadPaved = true,
            waterMeter = true,
            generatorSet = true,
            price = 150_000,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.MONTHLY,
            securityDeposit = 3,
            sections = ListingRules.SECTIONS.map { section ->
                ListingSectionSummary(
                    section = section,
                    status = if (section == ListingSection.LOCATION) ListingSectionStatus.VERIFIED else ListingSectionStatus.TO_VERIFY,
                    required = section != ListingSection.REMARKS,
                )
            },
            createdAt = CREATED,
            modifiedAt = CREATED,
        )

        val COMPLETE = LISTING.copy(
            latitude = 4.0335,
            longitude = 9.6942,
            sections = LISTING.sections.map { it.copy(status = ListingSectionStatus.VERIFIED) },
        )

        /** A seller's villa: a SALE listing, rental terms left over from an earlier answer. */
        val SALE = LISTING.copy(
            listingType = ListingType.SALE,
            propertyType = PropertyType.VILLA,
            price = 45_000_000,
            pricePeriodicityType = PeriodicityType.NONE,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            securityDeposit = 3,
            advanceRent = 2,
            leaseTerm = 12,
            noticePeriod = 1,
            availableFrom = LocalDate.of(2026, 12, 1),
        )

        /** A building sold as a whole: six sections (no amenities), its counts instead of rooms. */
        val BUILDING = LISTING.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.BUILDING,
            rooms = null,
            bathrooms = null,
            parkings = null,
            levels = 3,
            units = 12,
            area = 850,
            price = 250_000_000,
            pricePeriodicityType = PeriodicityType.NONE,
            sections = LISTING.sections.filter { it.section != ListingSection.AMENITIES },
        )

        private fun day(day: Int): Date = Date.from(Instant.parse("2026-10-%02dT10:00:00Z".format(day)))

        /** The published listing's matches sent to a client: 204 and 207 are the agent's searches, 305 another agent's. */
        val PROPOSALS = listOf(
            Match(id = 9001, mandateId = 207, listingId = 501, agentId = ProfileFixtures.AGENT.id, status = MatchStatus.PROPOSED, proposedAt = day(31)),
            Match(id = 9002, mandateId = 204, listingId = 501, agentId = ProfileFixtures.AGENT.id, status = MatchStatus.ACCEPTED, proposedAt = day(28), answeredAt = day(29)),
            // Another agent's search (agent 30)
            Match(id = 9003, mandateId = 305, listingId = 501, agentId = 30, status = MatchStatus.ACCEPTED, proposedAt = day(29), answeredAt = day(30)),
            Match(id = 9004, mandateId = 204, listingId = 501, agentId = ProfileFixtures.AGENT.id, status = MatchStatus.REJECTED, proposedAt = day(25), answeredAt = day(26)),
        )

        /** The agent's own mandates among the matches' (305 isn't: another agent's). */
        val SEARCHES = listOf(
            MandateSummary(id = 204, customerId = 14, agentId = ProfileFixtures.AGENT.id, mandateType = MandateType.SEARCH),
            MandateSummary(id = 207, customerId = 17, agentId = ProfileFixtures.AGENT.id, mandateType = MandateType.SEARCH),
        )

        val CUSTOMERS = listOf(
            CustomerSummary(id = 14, party = Party(firstName = "Sandrine", lastName = "Eboa")),
            CustomerSummary(id = 17, party = Party(firstName = "Carine", lastName = "Ndongo")),
        )

        /** The landlord's answers the listing was created from. */
        val MANDATE = Mandate(
            id = 203,
            agentId = ProfileFixtures.AGENT.id,
            status = MandateStatus.APPROVED,
            mandateType = MandateType.LISTING,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            cityId = DOUALA,
            neighborhoodIds = listOf(BONAPRISO),
            propertyType = PropertyType.APARTMENT,
            rooms = "3",
            area = 85,
            waterMeter = true,
            price = Money(150_000, "XAF", PeriodicityType.MONTHLY),
            securityDeposit = 2,
            availableFrom = LocalDate.of(2026, 11, 1),
        )

        val IMAGES = listOf(
            ListingImage(id = 1, listingId = 501, url = "https://cdn/1.jpg", status = ImageStatus.PENDING_VERIFICATION),
            ListingImage(id = 2, listingId = 501, url = "https://cdn/2.jpg", status = ImageStatus.VERIFIED),
            ListingImage(id = 3, listingId = 501, url = "https://cdn/3.jpg", status = ImageStatus.REJECTED, errorMessage = "Floue"),
        )
    }

    private val formatter = TenantFormatter(TENANT)
    private val locations = ProfileFixtures.LOCATIONS.associateBy { it.id }

    private fun of(listing: Listing = LISTING, images: List<ListingImage>? = IMAGES) =
        ListingViews.of(listing, images, locations, formatter)

    private fun row(view: ListingView, section: ListingSection) = view.rows.first { it.section == section }

    @Test
    fun draft() {
        val view = of()

        assertEquals(501L, view.id)
        assertEquals(203L, view.mandateId)
        assertEquals("Annonce · Appartement, Bonapriso", view.title)
        assertEquals(ListingRules.Tag("Brouillon", "info"), view.tag)
        assertEquals("20 oct. 2026", view.createdAt)
        assertEquals(ListingView.PANEL_DRAFT, view.panel)
        assertNull(view.sentAt)
        assertTrue(view.editable)
        assertFalse(view.sendable)
        assertEquals("1 sections sur 6 vérifiées", view.progress)
        assertEquals(
            "Encore à faire : Position GPS, Le bien, Eau, électricité, accès, Loyer et conditions, " +
                "la photo refusée, 3 photos.",
            view.missing,
        )
    }

    @Test
    fun rows() {
        val view = of()

        assertEquals(ListingRules.SECTIONS, view.rows.map { it.section })
        assertEquals(
            listOf("location", "gps", "property", "amenities", "terms", "photos", "remarks").map { "/listings/501/$it" },
            view.rows.map { it.url },
        )
        assertEquals("Emplacement", row(view, ListingSection.LOCATION).label)
        assertEquals("Bonapriso · Derrière l'école publique", row(view, ListingSection.LOCATION).summary)
        assertEquals(ListingRules.Tag("Vérifié", "success"), row(view, ListingSection.LOCATION).state)
        assertEquals("À relever devant l'entrée du bien", row(view, ListingSection.GPS).summary)
        assertEquals(ListingRules.Tag("À vérifier", "warning"), row(view, ListingSection.GPS).state)
        assertEquals("Appartement · 2 chambres · 85 m²", row(view, ListingSection.PROPERTY).summary)
        assertEquals("Route bitumée · 2 équipements", row(view, ListingSection.AMENITIES).summary)
        assertEquals("150K FCFA / mois · caution 3 mois", row(view, ListingSection.TERMS).summary)
        assertEquals("2 photos · 5 au moins", row(view, ListingSection.PHOTOS).summary)
        assertEquals(ListingRules.Tag("À compléter", "warning"), row(view, ListingSection.PHOTOS).state)
        assertEquals("Aucune remarque", row(view, ListingSection.REMARKS).summary)
        assertEquals(ListingRules.Tag("Facultatif", "neutral"), row(view, ListingSection.REMARKS).state)
    }

    @Test
    fun `a sale listing's checklist reads the price and conditions`() {
        val view = of(SALE)

        assertTrue(view.sale)
        assertEquals("Prix et conditions", row(view, ListingSection.TERMS).label)
        assertEquals("45M\u00a0FCFA", row(view, ListingSection.TERMS).summary)
        assertFalse(row(view, ListingSection.TERMS).summary.contains("caution"))
        assertFalse(view.missing.contains("Loyer"))
    }

    @Test
    fun `a rental listing's checklist is unchanged`() {
        val view = of()

        assertFalse(view.sale)
        assertEquals("Loyer et conditions", row(view, ListingSection.TERMS).label)
    }

    @Test
    fun `rows - other values`() {
        val listing = LISTING.copy(
            neighborhoodId = null,
            landmark = null,
            latitude = 4.03351234,
            longitude = 9.69429876,
            propertyType = PropertyType.STUDIO,
            rooms = 1,
            area = null,
            roadPaved = false,
            waterMeter = false,
            generatorSet = false,
            securityDeposit = null,
            agentRemarks = "Peinture à refaire",
        )
        val view = of(listing, emptyList())

        assertEquals("Annonce · Studio, Douala", view.title)
        assertEquals("Point de repère à noter", row(view, ListingSection.LOCATION).summary)
        assertEquals("4.03351, 9.69430", row(view, ListingSection.GPS).summary)
        assertEquals("Studio · 1 chambre", row(view, ListingSection.PROPERTY).summary)
        assertEquals("Accès à préciser · aucun équipement", row(view, ListingSection.AMENITIES).summary)
        assertEquals("150K FCFA / mois", row(view, ListingSection.TERMS).summary)
        assertEquals("Aucune photo · 5 au moins", row(view, ListingSection.PHOTOS).summary)
        assertEquals("Peinture à refaire", row(view, ListingSection.REMARKS).summary)
        assertEquals(ListingRules.Tag("Ajoutées", "success"), row(view, ListingSection.REMARKS).state)
    }

    @Test
    fun `missing - several refused photos, enough others`() {
        val images = (1L..6L).map { ListingImage(id = it, status = ImageStatus.VERIFIED) } +
            listOf(ListingImage(id = 7, status = ImageStatus.REJECTED), ListingImage(id = 8, status = ImageStatus.REJECTED))
        val listing = COMPLETE.copy(
            sections = COMPLETE.sections.map {
                if (it.section == ListingSection.PHOTOS) it.copy(status = ListingSectionStatus.TO_VERIFY) else it
            },
        )

        val view = of(listing, images)

        assertEquals("Encore à faire : les photos refusées.", view.missing)
        assertEquals("6 photos", row(view, ListingSection.PHOTOS).summary)
    }

    @Test
    fun `missing - photos unknown`() {
        val view = of(LISTING.copy(sections = COMPLETE.sections.map {
            if (it.section == ListingSection.PHOTOS) it.copy(status = ListingSectionStatus.TO_VERIFY) else it
        }), null)

        assertEquals("Encore à faire : Photos.", view.missing)
        assertEquals("", row(view, ListingSection.PHOTOS).summary)
    }

    @Test
    fun complete() {
        val view = of(COMPLETE)

        assertTrue(view.sendable)
        assertEquals("6 sections sur 6 vérifiées", view.progress)
        assertEquals("Tout est vérifié : vous pouvez envoyer l'annonce.", view.missing)
    }

    @Test
    fun sent() {
        val view = of(COMPLETE.copy(status = ListingStatus.UNDER_VERIFICATION, modifiedAt = SENT))

        assertEquals(ListingRules.Tag("En vérification", "warning"), view.tag)
        assertEquals(ListingView.PANEL_SENT, view.panel)
        assertEquals("22 oct. 2026", view.sentAt)
        assertFalse(view.editable)
        assertFalse(view.sendable)
    }

    @Test
    fun `a verified own-agent listing is a neutral publication hold, not an ownership block`() {
        val view = of(COMPLETE.copy(status = ListingStatus.VERIFIED, modifiedAt = SENT))

        assertEquals(ListingRules.Tag("Vérifiée — publication en cours", "warning"), view.tag)
        assertTrue(view.publicationHold)
        assertNull(view.panel)
    }

    @Test
    fun `publication hold does not apply to read-only or other statuses`() {
        val readOnly = ListingViews.of(
            COMPLETE.copy(status = ListingStatus.VERIFIED, modifiedAt = SENT),
            IMAGES,
            locations,
            formatter,
            readOnly = true,
        )
        assertFalse(readOnly.publicationHold)
        assertEquals(ListingRules.Tag("Vérifiée", "success"), readOnly.tag)

        listOf(
            ListingStatus.PUBLISHING,
            ListingStatus.PUBLISHED,
            ListingStatus.RENTED,
            ListingStatus.SOLD,
        ).forEach { status ->
            val view = of(COMPLETE.copy(status = status, publishedAt = SENT))
            assertFalse(view.publicationHold)
        }
    }

    @Test
    fun published() {
        val listing = COMPLETE.copy(
            status = ListingStatus.PUBLISHED,
            publishedAt = SENT,
            title = "Appartement 2 chambres à louer à Bonapriso",
            summary = "Appartement de 85 m² à Bonapriso, Douala.",
        )
        val view = of(listing)

        assertEquals(ListingRules.Tag("Publiée", "success"), view.tag)
        assertNull(view.panel)
        assertEquals("22 oct. 2026", view.publishedAt)
    }

    @Test
    fun closed() {
        val view = of(COMPLETE.copy(status = ListingStatus.RENTED))

        assertNull(view.panel)
        assertFalse(view.editable)
    }

    @Test
    fun `area in the tenant's format`() {
        val view = of(LISTING.copy(area = 1200))

        assertEquals("Appartement · 2 chambres · 1\u00a0200 m²", row(view, ListingSection.PROPERTY).summary)
    }

    @Test
    fun `required sections are the server's`() {
        val sections = LISTING.sections.map {
            if (it.section == ListingSection.REMARKS) it.copy(required = true) else it
        }
        val view = of(LISTING.copy(sections = sections))

        assertEquals("1 sections sur 7 vérifiées", view.progress)
        assertTrue(view.missing.endsWith(", Vos remarques."))
        assertEquals(ListingRules.Tag("À vérifier", "warning"), row(view, ListingSection.REMARKS).state)
    }

    @Test
    fun `no names`() {
        val view = ListingViews.of(LISTING, IMAGES, emptyMap(), formatter)

        assertEquals("Annonce · Appartement", view.title)
        assertEquals("Derrière l'école publique", row(view, ListingSection.LOCATION).summary)
    }

    @Test
    fun section() {
        val view = ListingViews.section(LISTING, ListingSection.PROPERTY, locations, formatter)

        assertEquals(501L, view.listingId)
        assertEquals(203L, view.mandateId)
        assertEquals("property", view.slug)
        assertEquals("Le bien", view.heading)
        assertEquals("Annonce · Appartement, Bonapriso · mandat n° 203", view.meta)
        assertEquals("Le bien · Annonce · Appartement, Bonapriso — Ndopify Partner Central", view.pageTitle)
        assertTrue(view.editable)
        assertNull(view.readonlyText)
    }

    @Test
    fun `section - sent`() {
        val listing = LISTING.copy(status = ListingStatus.UNDER_VERIFICATION, modifiedAt = SENT)
        val view = ListingViews.section(listing, ListingSection.GPS, locations, formatter)

        assertFalse(view.editable)
        assertEquals(
            "Annonce en vérification depuis le 22 oct. 2026 : voici ce que vous avez relevé, il ne peut plus être modifié.",
            view.readonlyText,
        )
    }

    @Test
    fun `section - published`() {
        val listing = LISTING.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)

        assertEquals(
            "Annonce publiée le 22 oct. 2026 : voici ce que vous avez relevé, il ne peut plus être modifié.",
            ListingViews.section(listing, ListingSection.GPS, locations, formatter).readonlyText,
        )
    }

    @Test
    fun `sent back - to fix`() {
        val listing = COMPLETE.copy(
            status = ListingStatus.DRAFT,
            errorCodes = listOf(ErrorCode.LISTING_MISSING_NEIGHBORHOOD, ErrorCode.LISTING_NOT_ENOUGH_IMAGES),
            verifiedAt = SENT,
        )
        val view = of(listing)

        assertEquals(ListingView.PANEL_TO_FIX, view.panel)
        assertEquals(ListingRules.Tag("À corriger", "warning"), view.tag)
        assertEquals(
            listOf(
                "Le quartier du bien n'est pas indiqué.",
                "Pas assez de photos acceptées : il en faut 5 au moins.",
            ),
            view.rejections,
        )
        assertEquals(ListingRules.Tag("À corriger", "warning"), row(view, ListingSection.LOCATION).state)
        assertEquals(ListingRules.Tag("À corriger", "warning"), row(view, ListingSection.PHOTOS).state)
        assertEquals(ListingRules.Tag("Vérifié", "success"), row(view, ListingSection.GPS).state)
        assertTrue(view.editable)
        assertEquals(of(COMPLETE).sendable, view.sendable)
        assertNull(view.sentAt)
    }

    @Test
    fun `draft - no reason`() {
        val view = of(COMPLETE.copy(status = ListingStatus.DRAFT))

        assertEquals(ListingView.PANEL_DRAFT, view.panel)
        assertTrue(view.rejections.isEmpty())
    }

    @Test
    fun `pending verification - sent`() {
        val view = of(COMPLETE.copy(status = ListingStatus.PENDING_VERIFICATION, modifiedAt = SENT))

        assertEquals(ListingView.PANEL_SENT, view.panel)
        assertEquals("22 oct. 2026", view.sentAt)
        assertFalse(view.editable)
    }

    @Test
    fun `an under-offer published listing reads Sous offre`() {
        val view = of(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT, underOffer = true))

        assertTrue(view.underOffer)
        assertEquals(ListingRules.Tag("Sous offre", "success"), view.tag)
    }

    @Test
    fun `a listing not under offer keeps its state`() {
        val published = of(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT))
        assertFalse(published.underOffer)
        assertEquals(ListingRules.Tag("Publiée", "success"), published.tag)

        val sold = of(COMPLETE.copy(status = ListingStatus.SOLD, publishedAt = SENT, underOffer = true))
        assertFalse(sold.underOffer)
        assertEquals(ListingRules.Tag("Fermée", "neutral"), sold.tag)
    }

    @Test
    fun `published - public url`() {
        val listing = COMPLETE.copy(status = ListingStatus.PUBLISHED, url = "/douala/bonapriso/listing/501/appartement")

        assertEquals(
            "https://ndopify.com/douala/bonapriso/listing/501/appartement",
            ListingViews.of(listing, IMAGES, locations, formatter, "https://ndopify.com/").publicUrl,
        )
        assertNull(ListingViews.of(listing, IMAGES, locations, formatter, null).publicUrl)
        assertNull(ListingViews.of(listing.copy(url = null), IMAGES, locations, formatter, "https://ndopify.com").publicUrl)
        assertNull(
            ListingViews.of(listing.copy(status = ListingStatus.PUBLISHING), IMAGES, locations, formatter, "https://ndopify.com")
                .publicUrl,
        )
    }

    @Test
    fun `closed - public url`() {
        val url = "/douala/bonapriso/listing/501/appartement"

        assertEquals(
            "https://ndopify.com$url",
            ListingViews.of(COMPLETE.copy(status = ListingStatus.RENTED, url = url), IMAGES, locations, formatter, "https://ndopify.com/")
                .publicUrl,
        )
        assertEquals(
            "https://ndopify.com$url",
            ListingViews.of(COMPLETE.copy(status = ListingStatus.SOLD, url = url), IMAGES, locations, formatter, "https://ndopify.com/")
                .publicUrl,
        )
        assertNull(
            ListingViews.of(COMPLETE.copy(status = ListingStatus.EXPIRED, url = url), IMAGES, locations, formatter, "https://ndopify.com")
                .publicUrl,
        )
    }

    @Test
    fun `section - sent back`() {
        val listing = LISTING.copy(status = ListingStatus.DRAFT, errorCodes = listOf(ErrorCode.LISTING_MISSING_LAT_LONG))
        val view = ListingViews.section(listing, ListingSection.GPS, locations, formatter)

        assertTrue(view.editable)
        assertNull(view.readonlyText)
    }

    @Test
    fun `section - closed`() {
        val listing = LISTING.copy(status = ListingStatus.RENTED)

        assertEquals(
            "Annonce fermée : voici ce que vous avez relevé, il ne peut plus être modifié.",
            ListingViews.section(listing, ListingSection.GPS, locations, formatter).readonlyText,
        )
    }

    @Test
    fun `owner hints - what the agent changed`() {
        val hints = ListingViews.ownerHints(ListingSectionForm.of(LISTING, formatter), MANDATE, locations, formatter)

        assertEquals(
            mapOf(
                "rooms" to "Indiqué par le propriétaire : 3",
                "amenities" to "Indiqué par le propriétaire : Compteur d'eau",
                "securityDeposit" to "Indiqué par le propriétaire : 2 mois",
                "availableFrom" to "Indiqué par le propriétaire : 01 nov. 2026",
            ),
            hints,
        )
    }

    @Test
    fun `owner hints - every field`() {
        val form = ListingSectionForm(
            neighborhoodId = "3002",
            propertyCategory = "COMMERCIAL",
            propertyType = "OFFICE",
            furnitureType = "UNFURNISHED",
            rooms = "3",
            parkings = "1",
            area = "90",
            roadAccess = "roadPaved",
            price = "160 000",
            securityDeposit = "2",
            advanceRent = "1",
            availableFrom = "2026-11-01",
        )
        val mandate = MANDATE.copy(furnitureType = FurnitureType.FULLY_FURNISHED, parkings = "2+", advanceRent = 3)

        assertEquals(
            mapOf(
                "neighborhoodId" to "Indiqué par le propriétaire : Bonapriso",
                "propertyCategory" to "Indiqué par le propriétaire : Résidentiel",
                "propertyType" to "Indiqué par le propriétaire : Appartement",
                "furnitureType" to "Indiqué par le propriétaire : Meublé",
                "parkings" to "Indiqué par le propriétaire : 2+",
                "area" to "Indiqué par le propriétaire : 85 m²",
                "amenities" to "Indiqué par le propriétaire : Compteur d'eau",
                "price" to "Indiqué par le propriétaire : 150K\u00a0FCFA / mois",
                "advanceRent" to "Indiqué par le propriétaire : 3 mois",
            ),
            ListingViews.ownerHints(form, mandate, locations, formatter),
        )
    }

    @Test
    fun `owner hints - a building's counts`() {
        val mandate = MANDATE.copy(
            listingType = ListingType.SALE,
            propertyType = PropertyType.BUILDING,
            rooms = null,
            area = 850,
            levels = 3,
            units = 12,
        )
        val form = ListingSectionForm.of(BUILDING, formatter)

        val changed = ListingViews.ownerHints(form.copy(levels = "4"), mandate, locations, formatter)
        assertEquals("Indiqué par le propriétaire : 3", changed["levels"])
        assertNull(changed["units"])

        assertEquals(
            "Indiqué par le propriétaire : 12",
            ListingViews.ownerHints(form.copy(units = "10"), mandate, locations, formatter)["units"],
        )
    }

    @Test
    fun `owner hints - nothing the landlord didn't answer`() {
        val form = ListingSectionForm(rooms = "2", landmark = "École")
        val mandate = Mandate(id = 203)

        assertEquals(emptyMap(), ListingViews.ownerHints(form, mandate, locations, formatter))
        assertEquals(emptyMap(), ListingViews.ownerHints(form, null, locations, formatter))
    }

    @Test
    fun `owner hints - the landlord asked no caution`() {
        val form = ListingSectionForm.of(LISTING, formatter)
        val mandate = MANDATE.copy(securityDeposit = 0)

        assertEquals(
            emptyMap(),
            ListingViews.ownerHints(form.copy(securityDeposit = ""), mandate, locations, formatter)
                .filterKeys { it == "securityDeposit" },
        )
        assertEquals(
            "Indiqué par le propriétaire : Aucune",
            ListingViews.ownerHints(form.copy(securityDeposit = "2"), mandate, locations, formatter)["securityDeposit"],
        )
    }

    @Test
    fun `rows - no caution`() {
        val view = of(LISTING.copy(securityDeposit = 0))

        assertEquals("150K\u00a0FCFA / mois · sans caution", row(view, ListingSection.TERMS).summary)
    }

    @Test
    fun photos() {
        val view = ListingViews.photos(IMAGES, editable = true, photosVerified = true)

        assertEquals(listOf(1L, 2L, 3L), view.photos.map { it.id })
        assertEquals(listOf("Photo 1", "Photo 2", "Photo 3"), view.photos.map { it.alt })
        assertEquals(listOf("Envoyée", "Vérifiée", "Floue"), view.photos.map { it.note })
        assertEquals(listOf(false, false, true), view.photos.map { it.rejected })
        assertEquals("Supprimer la photo 3", view.photos[2].deleteLabel)
        assertEquals("2 photos · supprimez la photo refusée et reprenez-la", view.count)
        assertFalse(view.full)
    }

    @Test
    fun `photos - the grid is the 480 variant and the link the 2048 one`() {
        val image = ListingImage(
            id = 1,
            url = "https://cdn/1.jpg",
            variants = listOf(
                ImageVariant(240, 160, "https://ik/1-240.jpg"),
                ImageVariant(480, 320, "https://ik/1-480.jpg"),
                ImageVariant(2048, 1365, "https://ik/1-2048.jpg"),
            ),
        )

        val photo = ListingViews.photos(listOf(image), editable = false, photosVerified = false).photos.single()

        assertEquals("https://ik/1-480.jpg", photo.url)
        assertEquals("https://ik/1-2048.jpg", photo.fullUrl)
    }

    @Test
    fun `photos - counts`() {
        fun count(good: Int, refused: Int = 0, editable: Boolean = true, photosVerified: Boolean = true): String {
            val images = (1..good).map { ListingImage(id = it.toLong(), status = ImageStatus.VERIFIED) } +
                (1..refused).map { ListingImage(id = 100L + it, status = ImageStatus.REJECTED) }
            return ListingViews.photos(images, editable, photosVerified).count
        }

        assertEquals("0 photo · encore 5 au moins", count(0))
        assertEquals("1 photo · encore 4 au moins", count(1))
        assertEquals("5 photos · c'est suffisant, ajoutez-en si utile", count(5))
        assertEquals("6 photos · supprimez les photos refusées et reprenez-la", count(6, refused = 2))
        assertEquals("3 photos", count(3, editable = false))
        assertEquals("5 photos · une photo du bien est encore nécessaire", count(5, photosVerified = false))
        assertEquals("6 photos · supprimez la photo refusée et reprenez-la", count(6, refused = 1, photosVerified = false))
        assertEquals("3 photos · encore 2 au moins", count(3, photosVerified = false))
    }

    @Test
    fun `photos - full at 20`() {
        val images = (1L..20L).map { ListingImage(id = it, status = ImageStatus.VERIFIED) }

        assertTrue(ListingViews.photos(images, editable = true, photosVerified = true).full)
        assertEquals(
            "Refusée",
            ListingViews.photos(
                listOf(ListingImage(id = 1, status = ImageStatus.REJECTED)),
                editable = true,
                photosVerified = true,
            ).photos[0].note,
        )
    }

    private val approved = Mandate(id = 203, status = MandateStatus.APPROVED, mandateType = MandateType.LISTING)

    @Test
    fun `mandate - no listing yet`() {
        val view = ListingViews.forMandate(approved, null, null, locations, null, formatter)!!

        assertEquals("/mandates/203/listing", view.createUrl)
        assertNull(view.card)
        assertNull(view.editUrl)
    }

    @Test
    fun `mandate - draft`() {
        val view = ListingViews.forMandate(approved, 501, LISTING, locations, emptyList(), formatter)!!
        val card = view.card!!

        assertEquals("/listings/501", card.url)
        assertEquals("Appartement, Bonapriso", card.title)
        assertEquals(", annonce n°\u00A0501", card.numberSuffix)
        assertEquals(ListingRules.Tag("Brouillon", "info"), card.tag)
        assertNull(card.photo)
        assertEquals("Aucune photo", card.photoPlaceholder)
        assertEquals("/listings/501", view.editUrl)
    }

    @Test
    fun `mandate - sent`() {
        val listing = COMPLETE.copy(status = ListingStatus.UNDER_VERIFICATION)
        val view = ListingViews.forMandate(approved, 501, listing, locations, IMAGES, formatter)!!

        assertEquals(ListingRules.Tag("En vérification", "warning"), view.card?.tag)
        assertEquals("Appartement, Bonapriso", view.card?.title)
        assertNull(view.editUrl)
    }

    @Test
    fun `mandate - sent back`() {
        val listing = COMPLETE.copy(status = ListingStatus.DRAFT, errorCodes = listOf(ErrorCode.LISTING_MISSING_LAT_LONG))
        val view = ListingViews.forMandate(approved, 501, listing, locations, IMAGES, formatter)!!

        assertEquals(ListingRules.Tag("À corriger", "warning"), view.card?.tag)
        assertEquals("Appartement, Bonapriso", view.card?.title)
        assertEquals("/listings/501", view.editUrl)
    }

    @Test
    fun `mandate - published`() {
        val listing = COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)
        val view = ListingViews.forMandate(approved, 501, listing, locations, IMAGES, formatter)!!
        val card = view.card!!

        assertEquals("Appartement, Bonapriso", card.title)
        assertEquals("https://cdn/1.jpg", card.photo?.url)
        assertNull(card.tag)
        assertNull(view.editUrl)
    }

    @Test
    fun `mandate - facts stated, draft or published`() {
        val stated = COMPLETE.copy(
            rooms = 3,
            bathrooms = 2,
            area = 120,
            parkings = 1,
            furnitureType = FurnitureType.FULLY_FURNISHED,
        )
        val facts = listOf(
            FactView("bed", "3 chambres"),
            FactView("bath", "2 salles de bains"),
            FactView("area", "120 m²"),
        )

        val draft = ListingViews.forMandate(approved, 501, stated, locations, IMAGES, formatter)!!.card!!
        assertEquals(facts, draft.facts)
        assertTrue(draft.furnished)
        val published = stated.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)
        assertEquals(facts, ListingViews.forMandate(approved, 501, published, locations, IMAGES, formatter)!!.card!!.facts)
    }

    @Test
    fun `mandate - no facts when none is stated or the listing is unavailable`() {
        val none = COMPLETE.copy(rooms = null, bathrooms = null, area = null)

        assertEquals(emptyList(), ListingViews.forMandate(approved, 501, none, locations, IMAGES, formatter)!!.card!!.facts)
        assertEquals(emptyList(), ListingViews.forMandate(approved, 501, null, locations, null, formatter)!!.card!!.facts)
    }

    @Test
    fun `mandate - published under offer`() {
        val listing = COMPLETE.copy(status = ListingStatus.PUBLISHED, underOffer = true)
        val view = ListingViews.forMandate(approved, 501, listing, locations, IMAGES, formatter)!!

        assertEquals("Sous offre", view.card?.tag?.label)
        assertNull(view.editUrl)
    }

    @Test
    fun `mandate - listing unavailable`() {
        val view = ListingViews.forMandate(approved, 501, null, locations, null, formatter)!!

        assertEquals(ListingCards.unavailable(501, "/listings/501"), view.card)
        assertNull(view.editUrl)
    }

    @Test
    fun `mandate - images unavailable`() {
        val card = ListingViews.forMandate(approved, 501, COMPLETE, locations, null, formatter)!!.card!!

        assertNull(card.photo)
        assertEquals("Photo indisponible", card.photoPlaceholder)
    }

    @Test
    fun `line - card of a landlord's signed mandate`() {
        val summary = ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED, publishedAt = SENT)

        assertEquals(
            // No number: one line on a phone
            ListingLineView("Annonce", "/listings/501", ListingRules.Tag("Publiée le 22 oct. 2026", "success")),
            ListingViews.line(approved, summary, formatter),
        )
        assertEquals(ListingRules.Tag("Brouillon", "info"), ListingViews.line(approved, summary.copy(status = ListingStatus.DRAFT), formatter)?.tag)
        assertEquals("/mandates/203", ListingViews.line(approved, null, formatter)?.url)
        assertNull(ListingViews.line(approved.copy(mandateType = MandateType.SEARCH), null, formatter))
    }

    @Test
    fun `mandate - none for a search or before approval`() {
        assertNull(ListingViews.forMandate(approved.copy(mandateType = MandateType.SEARCH), null, null, locations, null, formatter))
        assertNull(ListingViews.forMandate(approved.copy(status = MandateStatus.PENDING_APPROVAL), null, null, locations, null, formatter))
    }

    private fun visit(
        id: Long = 7001,
        matchId: Long = 9002,
        mandateId: Long = 204,
        status: VisitStatus = VisitStatus.REQUESTED,
        createdAt: Date? = null,
    ): VisitSummary {
        val base = when (status) {
            VisitStatus.CONFIRMED -> VisitFixtures.confirmed()
            VisitStatus.CHECKED_IN -> VisitFixtures.checkedIn()
            else -> VisitFixtures.requested()
        }
        return VisitFixtures.summary(
            base.copy(
                id = id,
                matchId = matchId,
                mandateId = mandateId,
                listingId = 501,
                customerId = 14,
                status = status,
                createdAt = createdAt ?: base.createdAt,
            ),
        )
    }

    private fun hosted(
        matchId: Long = 9002,
        status: VisitStatus = VisitStatus.CONFIRMED,
        type: VisitType = VisitType.ON_SITE,
        id: Long = 8001,
    ) = CoBrokerageVisitSummary(
        id = id,
        listingId = 501,
        matchId = matchId,
        agentId = VisitFixtures.OTHER_AGENT_ID,
        status = status,
        type = type,
        scheduledAt = date(2026, 11, 22, 10, 30),
    )

    private fun clients(
        visits: List<VisitSummary>? = emptyList(),
        hostedVisits: List<CoBrokerageVisitSummary> = emptyList(),
        coBrokerage: CoBrokerage? = null,
        offers: Map<Long, ReceivedOfferCardView>? = emptyMap(),
        ownOffers: List<OfferSummary>? = emptyList(),
        matches: List<Match> = PROPOSALS,
        mandates: Collection<MandateSummary> = SEARCHES,
        listingPublished: Boolean = false,
        listingMandateId: Long? = null,
        listingMandateApproved: Boolean = false,
        listingUnderOffer: Boolean = false,
        mayAct: Boolean = true,
        readOnly: Boolean = false,
    ) = ListingViews.clients(
        matches, mandates, CUSTOMERS, visits, ProfileFixtures.AGENT.id, TENANT, VisitFixtures.NOW, formatter,
        hostedVisits = hostedVisits,
        coBrokerage = coBrokerage,
        offers = offers,
        ownOffers = ownOffers,
        readOnly = readOnly,
        listingPublished = listingPublished,
        listingMandateId = listingMandateId,
        listingMandateApproved = listingMandateApproved,
        listingUnderOffer = listingUnderOffer,
        mayAct = mayAct,
    )

    /** An own Buyer's Offer from their Search mandate thread, as `NdOfferClient.search` returns it. */
    private fun ownOffer(
        status: OfferStatus,
        matchId: Long = 9002,
        id: Long = 8020,
        mandateId: Long = 204,
        modifiedAt: String = "2026-12-09T09:00:00Z",
        closedAt: Date? = null,
        closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,
        ownerDecidedAt: Date? = null,
    ) = OfferSummary(
        id = id,
        number = "OFF-2026-000042",
        mandateId = mandateId,
        matchId = matchId,
        listingId = 501,
        status = status,
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        createdAt = Date.from(Instant.parse("2026-12-09T09:00:00Z")),
        modifiedAt = Date.from(Instant.parse(modifiedAt)),
        closedAt = closedAt,
        closeReason = closeReason,
        ownerDecidedAt = ownerDecidedAt,
    )

    /**
     * The offer card a match carries. Its badge is the one [OfferRules.receivedTag] gives the status: the brief's
     * fixed "Brouillon" tag contradicted its own *Refusée* assertion.
     */
    private fun offer(
        status: OfferStatus,
        ended: Boolean = false,
        buyer: String = "Ariane Tchouta",
        id: Long = 8010,
    ) = ReceivedOfferCardView(
        id,
        "OFF-2026-000042",
        "/mandates/203/offers-received/$id",
        "235K FCFA / mois",
        "modifiée le 9 déc. 2026",
        OfferRules.receivedTag(status),
        status,
        ended,
        buyer,
        transmittable = status == OfferStatus.WITH_AGENT,
    )

    @Test
    fun proposals() {
        val clients = clients()
        val view = clients.proposals

        assertEquals(2, clients.interested)
        assertFalse(view.readOnly)
        assertFalse(view.visitsUnavailable)
        // Interested first, the latest answer first; the refused one last in Terminés
        assertEquals(
            listOf("Client d'un autre agent", "Sandrine Eboa", "Carine Ndongo", "Sandrine Eboa"),
            view.rows.map { it.client },
        )
        assertEquals(
            listOf(null, "/mandates/204#matches-title", "/mandates/207#matches-title", "/mandates/204#matches-title"),
            view.rows.map { it.url },
        )
        assertEquals(listOf(9003L, 9002L, 9001L, 9004L), view.rows.map { it.matchId })
        assertEquals(listOf("Intéressé", "Intéressé", "En attente", "Refusé"), view.rows.map { it.tag.label })
        assertEquals(
            listOf(
                "Intéressé le 30 oct. 2026",
                "Intéressé le 29 oct. 2026",
                "Envoyé le 31 oct. 2026",
                "Refusé le 26 oct. 2026",
            ),
            view.rows.map { it.sent },
        )
        assertTrue(view.rows.all { it.visit == null })
        assertEquals(listOf("Intéressés", "En attente", "Terminés"), view.groups.map { it.label })
    }

    @Test
    fun `AC4 - every sent status is a card, refused and expired in Terminés`() {
        val expired = Match(
            id = 9005,
            mandateId = 204,
            listingId = 501,
            agentId = ProfileFixtures.AGENT.id,
            status = MatchStatus.EXPIRED,
            proposedAt = day(24),
        )
        val view = clients(matches = PROPOSALS + expired).proposals

        assertEquals(5, view.rows.size)
        val row = view.rows.first { it.matchId == 9005L }
        assertEquals(MandateRules.Tag("Expirée", "warning"), row.tag)
        assertEquals("Envoyé le 24 oct. 2026, sans réponse", row.sent)
        assertEquals(ProposalGroup.ENDED, row.group)
        assertEquals("Terminés", view.groups.last().label)
        assertEquals(listOf(9004L, 9005L), view.groups.last().rows.map { it.matchId }) // newest answer first
        assertEquals(
            listOf("Intéressés", "En attente", "Terminés"),
            view.groups.map { it.label },
        )
        val other = view.rows.first { it.matchId == 9003L }
        assertTrue(other.otherAgent)
        assertEquals("Client d'un autre agent", other.client)
        assertNull(other.url)
    }

    @Test
    fun `AC5 - only the matches given are shown and readOnly is carried`() {
        val answered = PROPOSALS.filter { it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED }
        val view = clients(matches = answered, readOnly = true).proposals

        assertEquals(answered.map { it.id }.sorted(), view.rows.map { it.matchId }.sorted())
        assertTrue(view.readOnly)
        assertFalse(clients(matches = answered).proposals.readOnly)
    }

    @Test
    fun `AC6 - read-only keeps the visit and offer data on the row`() {
        val view = clients(
            visits = listOf(visit()),
            ownOffers = listOf(ownOffer(OfferStatus.WITH_AGENT)),
            listingMandateId = 203,
            readOnly = true,
        ).proposals

        val row = view.rows.first { it.matchId == 9002L }
        assertEquals(VisitStatus.REQUESTED, row.visit?.status)
        assertEquals(OfferStatus.WITH_AGENT, row.offer?.status)
        assertEquals(OfferRules.receivedTag(OfferStatus.WITH_AGENT), row.offer?.tag)
        assertNull(row.offerAction)
        assertTrue(view.readOnly)
    }

    private val approvedSearches = SEARCHES.map { it.copy(status = MandateStatus.APPROVED) }

    @Test
    fun `AC1 AC2 - an eligible own-buyer Proposal card links to the schedule page with its origin`() {
        val view = clients(mandates = approvedSearches, listingPublished = true, listingMandateId = 203).proposals

        val row = view.rows.first { it.matchId == 9002L }
        assertEquals(
            "/mandates/204/visits?match=9002&back=/mandates/203%23proposal-9002-title",
            row.scheduleUrl,
        )
        assertNull(view.rows.first { it.matchId == 9001L }.scheduleUrl)
        assertNull(view.rows.first { it.matchId == 9004L }.scheduleUrl)
    }

    @Test
    fun `AC5 - another agent's accepted Buyer has no schedule link`() {
        val view = clients(mandates = approvedSearches, listingPublished = true, listingMandateId = 203).proposals

        val other = view.rows.first { it.matchId == 9003L }
        assertTrue(other.otherAgent)
        assertNull(other.scheduleUrl)
    }

    @Test
    fun `AC6 - ineligible Proposal cards have no schedule link`() {
        val withVisit = clients(
            visits = listOf(visit()),
            mandates = approvedSearches,
            listingPublished = true,
            listingMandateId = 203,
        ).proposals
        assertNull(withVisit.rows.first { it.matchId == 9002L }.scheduleUrl)

        val completed = clients(
            visits = listOf(visit(status = VisitStatus.COMPLETED)),
            mandates = approvedSearches,
            listingPublished = true,
            listingMandateId = 203,
        ).proposals
        assertNotNull(completed.rows.first { it.matchId == 9002L }.scheduleUrl)

        val hostedVisit = clients(
            hostedVisits = listOf(hosted()),
            mandates = approvedSearches,
            listingPublished = true,
            listingMandateId = 203,
        ).proposals
        assertNull(hostedVisit.rows.first { it.matchId == 9002L }.scheduleUrl)

        val notApproved = clients(
            mandates = SEARCHES.map { it.copy(status = MandateStatus.UNDER_OFFER) },
            listingPublished = true,
            listingMandateId = 203,
        ).proposals
        assertNull(notApproved.rows.first { it.matchId == 9002L }.scheduleUrl)

        val unpublished = clients(
            mandates = approvedSearches,
            listingPublished = false,
            listingMandateId = 203,
        ).proposals
        assertNull(unpublished.rows.first { it.matchId == 9002L }.scheduleUrl)

        val unavailable = clients(
            visits = null,
            mandates = approvedSearches,
            listingPublished = true,
            listingMandateId = 203,
        ).proposals
        assertNull(unavailable.rows.first { it.matchId == 9002L }.scheduleUrl)
    }

    @Test
    fun `AC7 - an ended Listing mandate has no schedule link`() {
        val view = clients(
            mandates = approvedSearches,
            listingPublished = true,
            listingMandateId = 203,
            readOnly = true,
        ).proposals

        assertNull(view.rows.first { it.matchId == 9002L }.scheduleUrl)
    }

    @Test
    fun `AC1 - an own Buyer's newest Offer shows on the Proposal card as on the Match card`() {
        val offers = listOf(
            ownOffer(OfferStatus.OWNER_REFUSED, id = 8020, modifiedAt = "2026-12-09T09:00:00Z"),
            ownOffer(OfferStatus.BUYER_REFUSED, id = 8021, modifiedAt = "2026-12-10T09:00:00Z"),
        )
        val view = clients(
            ownOffers = offers,
            mandates = approvedSearches,
            listingMandateId = 203L,
            listingPublished = true,
            listingMandateApproved = true,
        ).proposals

        val row = view.rows.first { it.matchId == 9002L }
        assertEquals(8021L, row.offer?.offerId)
        assertEquals("/offers/8021?back=/mandates/203%23proposal-9002-title", row.offer?.href)
        assertEquals(OfferRules.tag(OfferStatus.BUYER_REFUSED), row.offer?.tag)
        assertEquals("235K\u00A0FCFA / mois", row.offer?.price)
        assertEquals("refusée le 10 déc. 2026", row.offer?.date)
        assertEquals(OfferStatus.BUYER_REFUSED, row.offer?.status)
        assertTrue(row.offer!!.reofferable)
        assertEquals(
            ProposalOfferActionView(
                "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
                "Faire une offre",
                "offer-new",
            ),
            row.offerAction,
        )
    }

    @Test
    fun `AC2 - an own Offer with the Listing's Agent keeps the listing side's presentation`() {
        val active = clients(
            ownOffers = listOf(ownOffer(OfferStatus.WITH_AGENT, id = 8021)),
            mandates = approvedSearches,
            listingMandateId = 203L,
            listingPublished = true,
            listingMandateApproved = true,
        ).proposals.rows.first { it.matchId == 9002L }
        assertEquals(
            "/mandates/203/offers-received/8021?back=/mandates/203%23proposal-9002-title",
            active.offer?.href,
        )
        assertEquals(OfferRules.receivedTag(OfferStatus.WITH_AGENT), active.offer?.tag)
        assertEquals(
            ProposalOfferActionView(
                "/mandates/203/offers-received/8021?back=/mandates/203%23proposal-9002-title",
                "Ouvrir et transmettre",
                "offer-send",
            ),
            active.offerAction,
        )

        val ended = clients(
            ownOffers = listOf(ownOffer(OfferStatus.WITH_AGENT, id = 8021)),
            mandates = approvedSearches,
            listingMandateId = 203L,
            listingPublished = true,
            listingMandateApproved = true,
            readOnly = true,
        ).proposals.rows.first { it.matchId == 9002L }
        assertEquals(
            "/mandates/203/offers-received/8021?back=/mandates/203%23proposal-9002-title",
            ended.offer?.href,
        )
        assertNull(ended.offerAction)
    }

    @Test
    fun `AC3 - an eligible own Buyer without an Offer offers Faire une offre`() {
        val row = clients(
            ownOffers = emptyList(),
            mandates = approvedSearches,
            listingMandateId = 203L,
            listingPublished = true,
            listingMandateApproved = true,
        ).proposals.rows.first { it.matchId == 9002L }

        assertNull(row.offer)
        assertEquals(
            ProposalOfferActionView(
                "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
                "Faire une offre",
                "offer-new",
            ),
            row.offerAction,
        )
    }

    @Test
    fun `AC3 - a re-offerable ended Offer offers Faire une offre again, an open or closed one does not`() {
        listOf(
            OfferStatus.BUYER_REFUSED,
            OfferStatus.OWNER_REFUSED,
            OfferStatus.EXPIRED,
            OfferStatus.WITHDRAWN,
            OfferStatus.OWNER_APPROVED,
        ).forEach { status ->
            val row = clients(
                ownOffers = listOf(
                    ownOffer(
                        status,
                        closedAt = if (status == OfferStatus.OWNER_APPROVED) Date() else null,
                        closeReason = if (status == OfferStatus.OWNER_APPROVED) OfferCloseReason.FALL_THROUGH else OfferCloseReason.UNKNOWN,
                    ),
                ),
                mandates = approvedSearches,
                listingMandateId = 203L,
                listingPublished = true,
                listingMandateApproved = true,
            ).proposals.rows.first { it.matchId == 9002L }
            assertNotNull(row.offer, status.name)
            assertEquals("Faire une offre", row.offerAction?.label, status.name)
        }
        listOf(
            OfferStatus.DRAFT,
            OfferStatus.AWAITING_BUYER,
            OfferStatus.BUYER_SIGNED,
            OfferStatus.WITH_OWNER,
            OfferStatus.CLOSED_BY_ACCEPTANCE,
            OfferStatus.OWNER_APPROVED,
        ).forEach { status ->
            val row = clients(
                ownOffers = listOf(
                    ownOffer(
                        status,
                        closedAt = if (status == OfferStatus.OWNER_APPROVED) Date() else null,
                    ),
                ),
                mandates = approvedSearches,
                listingMandateId = 203L,
                listingPublished = true,
                listingMandateApproved = true,
            ).proposals.rows.first { it.matchId == 9002L }
            assertNotNull(row.offer, status.name)
            assertNull(row.offerAction, status.name)
        }
    }

    @Test
    fun `AC5 - an own Buyer's card is grouped by its Offer's state as on the Match card`() {
        listOf(
            OfferStatus.DRAFT,
            OfferStatus.BUYER_SIGNED,
            OfferStatus.BUYER_REFUSED,
            OfferStatus.OWNER_REFUSED,
            OfferStatus.EXPIRED,
            OfferStatus.WITHDRAWN,
            OfferStatus.OWNER_APPROVED,
        ).forEach { status ->
            val group = clients(
                ownOffers = listOf(
                    ownOffer(
                        status,
                        closedAt = if (status == OfferStatus.OWNER_APPROVED) Date() else null,
                        closeReason = if (status == OfferStatus.OWNER_APPROVED) OfferCloseReason.FALL_THROUGH else OfferCloseReason.UNKNOWN,
                    ),
                ),
            ).proposals.rows.first { it.matchId == 9002L }.group
            assertEquals(ProposalGroup.TO_DO, group, status.name)
        }
        listOf(
            OfferStatus.AWAITING_BUYER,
            OfferStatus.WITH_AGENT,
            OfferStatus.WITH_OWNER,
            OfferStatus.CLOSED_BY_ACCEPTANCE,
        ).forEach { status ->
            val group = clients(ownOffers = listOf(ownOffer(status))).proposals
                .rows.first { it.matchId == 9002L }.group
            assertEquals(ProposalGroup.WAITING, group, status.name)
        }
        assertEquals(
            ProposalGroup.UNDER_OFFER,
            clients(ownOffers = listOf(ownOffer(OfferStatus.OWNER_APPROVED))).proposals
                .rows.first { it.matchId == 9002L }.group,
        )
        assertEquals(
            ProposalGroup.INTERESTED,
            clients(
                ownOffers = listOf(
                    ownOffer(OfferStatus.OWNER_APPROVED, closedAt = Date.from(Instant.parse("2026-12-20T10:00:00Z"))),
                ),
            ).proposals.rows.first { it.matchId == 9002L }.group,
        )
        assertEquals(
            ProposalGroup.REQUESTED,
            clients(
                visits = listOf(visit()),
                ownOffers = listOf(ownOffer(OfferStatus.DRAFT)),
            ).proposals.rows.first { it.matchId == 9002L }.group,
        )
        assertEquals(
            ProposalGroup.INTERESTED,
            clients(
                ownOffers = emptyList(),
                mandates = approvedSearches,
                listingMandateId = 203L,
                listingPublished = true,
                listingMandateApproved = true,
            ).proposals.rows.first { it.matchId == 9002L }.group,
        )
    }

    @Test
    fun `AC6 - another agent's Buyer keeps its card, no empty box and no Faire une offre`() {
        val view = clients(
            ownOffers = emptyList(),
            mandates = approvedSearches,
            listingMandateId = 203L,
            listingPublished = true,
            listingMandateApproved = true,
        ).proposals

        val other = view.rows.first { it.matchId == 9003L }
        assertTrue(other.otherAgent)
        assertNull(other.offer)
        assertNull(other.offerAction)
        assertEquals(ProposalGroup.INTERESTED, other.group)
    }

    @Test
    fun `AC7 - no Faire une offre on an ineligible own Buyer's card, and an unreadable read flags the section`() {
        fun row(
            ownOffers: List<OfferSummary> = emptyList(),
            mandates: Collection<MandateSummary> = approvedSearches,
            matches: List<Match> = PROPOSALS,
            listingPublished: Boolean = true,
            listingMandateApproved: Boolean = true,
            listingUnderOffer: Boolean = false,
            mayAct: Boolean = true,
            readOnly: Boolean = false,
        ) = clients(
            matches = matches,
            mandates = mandates,
            ownOffers = ownOffers,
            listingMandateId = 203L,
            listingPublished = listingPublished,
            listingMandateApproved = listingMandateApproved,
            listingUnderOffer = listingUnderOffer,
            mayAct = mayAct,
            readOnly = readOnly,
        ).proposals.rows.firstOrNull { it.matchId == 9002L }

        assertEquals("Faire une offre", row()?.offerAction?.label)
        assertNull(row(listingMandateApproved = false)?.offerAction)
        assertNull(row(listingPublished = false)?.offerAction)
        assertNull(row(listingUnderOffer = true)?.offerAction)
        assertNull(row(mayAct = false)?.offerAction)
        assertNull(row(mandates = SEARCHES.map { it.copy(status = MandateStatus.ASSIGNED) })?.offerAction)
        assertNull(
            row(matches = PROPOSALS.map { if (it.id == 9002L) it.copy(status = MatchStatus.PROPOSED) else it })?.offerAction,
        )
        val refused = row(ownOffers = listOf(ownOffer(OfferStatus.OWNER_REFUSED)), listingMandateApproved = false)
        assertNotNull(refused?.offer)
        assertNull(refused?.offerAction)

        val unavailable = clients(ownOffers = null).proposals
        assertTrue(unavailable.offersUnavailable)
        assertTrue(unavailable.rows.all { it.offer == null && it.offerAction == null })
    }

    @Test
    fun `AC8 - an ended Listing mandate shows the own Buyer's Offer read-only`() {
        val row = clients(
            ownOffers = listOf(ownOffer(OfferStatus.OWNER_REFUSED, id = 8021)),
            mandates = approvedSearches,
            listingMandateId = 203L,
            listingPublished = true,
            listingMandateApproved = true,
            readOnly = true,
        ).proposals.rows.first { it.matchId == 9002L }

        assertEquals("/offers/8021?back=/mandates/203%23proposal-9002-title", row.offer?.href)
        assertEquals("Refusée", row.offer?.tag?.label)
        assertNull(row.offerAction)
        assertEquals(ProposalGroup.TO_DO, row.group)
    }

    @Test
    fun `a proposed client is not interested and an accepted one is`() {
        val clients = clients()

        assertFalse(clients.proposals.rows.single { it.matchId == 9001L }.interested)
        assertTrue(clients.proposals.rows.single { it.matchId == 9002L }.interested)
        assertTrue(clients.proposals.rows.single { it.matchId == 9003L }.interested)
    }

    @Test
    fun `a hosted visit sits in its match's card, under visits to come`() {
        val view = clients(hostedVisits = listOf(hosted())).proposals

        val row = view.rows.first { it.matchId == 9002L }
        assertEquals(ProposalGroup.UPCOMING, row.group)
        assertNull(row.visit)
        assertEquals("dim. 22 novembre 2026 à 10:30", row.hostedVisit?.at)
        assertEquals("Sur place", row.hostedVisit?.typeLabel)
        assertFalse(row.hostedVisit!!.inProgress)
        assertEquals("Envoyé le 28 oct. 2026", row.sent)
        assertEquals(listOf("Visites à venir", "Intéressés", "En attente", "Terminés"), view.groups.map { it.label })
    }

    @Test
    fun `a checked-in hosted visit is in progress, a video one says so`() {
        val row = clients(hostedVisits = listOf(hosted(status = VisitStatus.CHECKED_IN, type = VisitType.VIDEO)))
            .proposals.rows.first { it.matchId == 9002L }

        assertTrue(row.hostedVisit!!.inProgress)
        assertEquals("Visite vidéo", row.hostedVisit?.typeLabel)
        assertTrue(row.hostedVisit!!.video)
    }

    @Test
    fun `each hosted visit joins its own match`() {
        val view = clients(hostedVisits = listOf(hosted(matchId = 9002), hosted(matchId = 9001, id = 8002)))
            .proposals

        assertEquals(8001L, view.rows.first { it.matchId == 9002L }.hostedVisit?.id)
        assertEquals(8002L, view.rows.first { it.matchId == 9001L }.hostedVisit?.id)
        assertEquals(2, view.rows.count { it.hostedVisit != null })
    }

    @Test
    fun `a hosted visit without a proposal row is ignored`() {
        val result = clients(hostedVisits = listOf(hosted(matchId = -1), hosted(matchId = 9999)))

        assertTrue(result.proposals.rows.all { it.hostedVisit == null })
        assertEquals(4, result.proposals.rows.size)
        assertEquals(2, result.interested)
    }

    @Test
    fun `an open visit stays in its proposal card`() {
        val view = clients(listOf(visit())).proposals

        val row = view.rows.first()
        assertEquals(9002L, row.matchId)
        assertEquals("Sandrine Eboa", row.client)
        assertEquals(ProposalGroup.REQUESTED, row.group)
        assertEquals("Envoyé le 28 oct. 2026", row.sent)
        assertEquals(VisitStatus.REQUESTED, row.visit?.status)
        assertEquals(listOf("À confirmer", "Intéressés", "En attente", "Terminés"), view.groups.map { it.label })
    }

    @Test
    fun `visits unavailable - every card stays, with a warning`() {
        val view = clients(null).proposals

        assertTrue(view.visitsUnavailable)
        assertEquals(4, view.rows.size)
        assertTrue(view.rows.all { it.visit == null })
    }

    @Test
    fun `confirmed and checked-in visits are upcoming`() {
        val confirmed = clients(listOf(visit(status = VisitStatus.CONFIRMED))).proposals.rows.first { it.matchId == 9002L }
        val checkedIn = clients(listOf(visit(status = VisitStatus.CHECKED_IN))).proposals.rows.first { it.matchId == 9002L }

        assertEquals(ProposalGroup.UPCOMING, confirmed.group)
        assertEquals("Visite confirmée", confirmed.visit?.kindLabel)
        assertEquals(ProposalGroup.UPCOMING, checkedIn.group)
        assertEquals("Visite en cours", checkedIn.visit?.kindLabel)
        assertEquals("1 visite à venir", clients(listOf(visit(status = VisitStatus.CONFIRMED))).stats?.label)
    }

    @Test
    fun `a completed visit is counted, its proposal stays without a visit block`() {
        val view = clients(listOf(visit(status = VisitStatus.COMPLETED)))

        assertTrue(view.proposals.rows.all { it.visit == null })
        assertEquals("1 visite terminée", view.stats?.label)
        assertEquals(ProposalGroup.INTERESTED, view.proposals.rows.first { it.matchId == 9002L }.group)
        assertEquals("/mandates/204#matches-title", view.proposals.rows[1].url)
    }

    @Test
    fun `several visits each stay in their card`() {
        val view = clients(listOf(visit(), visit(id = 7002, matchId = 9001, mandateId = 207))).proposals

        assertEquals(2, view.rows.count { it.visit != null })
        assertEquals(listOf("À confirmer", "Intéressés", "Terminés"), view.groups.map { it.label })
    }

    @Test
    fun `a stale visit is not attached`() {
        val view = clients(
            listOf(
                visit(createdAt = VisitFixtures.date("2026-10-15T10:00:00Z"))
                    .copy(requestedAt = VisitFixtures.date("2026-10-10T10:00:00Z")),
            ),
        ).proposals

        assertTrue(view.rows.all { it.visit == null })
        assertEquals(4, view.rows.size)
        assertEquals("/mandates/204#matches-title", view.rows[1].url)
    }

    @Test
    fun `another agent's visit is ignored`() {
        val view = clients(listOf(visit(matchId = 9003, mandateId = 305))).proposals

        assertTrue(view.rows.all { it.visit == null })
        assertEquals(4, view.rows.size)
        assertNull(view.rows[0].url)
    }

    @Test
    fun `proposals - another agent's client names that agent, linked to its profile`() {
        val view = ListingViews.clients(
            PROPOSALS,
            SEARCHES,
            CUSTOMERS,
            emptyList(),
            ProfileFixtures.AGENT.id,
            TENANT,
            VisitFixtures.NOW,
            formatter,
            mapOf(30L to agent30, ProfileFixtures.AGENT.id to ProfileFixtures.AGENT),
            "/mandates/203#proposals-title",
        ).proposals

        assertEquals(listOf(true, false, false, false), view.rows.map { it.otherAgent })
        assertEquals("Clarisse Mbarga", view.rows[0].agent?.name)
        assertEquals("/agent?id=30&back=/mandates/203%23proposals-title", view.rows[0].agent?.profileUrl)
        assertEquals(listOf(null, null, null), view.rows.drop(1).map { it.agent })
        // Still protected: no client, no mandate
        assertEquals("Client d'un autre agent", view.rows[0].client)
        assertNull(view.rows[0].url)
    }

    @Test
    fun `proposals - another agent's client without that agent's name`() {
        val view = clients().proposals

        assertTrue(view.rows[0].otherAgent)
        assertNull(view.rows[0].agent)
    }

    @Test
    fun `proposals - another agent's mandate is protected even when returned`() {
        val other = SEARCHES[0].copy(agentId = 999)

        val view = ListingViews.clients(PROPOSALS, listOf(other), CUSTOMERS, emptyList(), ProfileFixtures.AGENT.id, TENANT, VisitFixtures.NOW, formatter).proposals

        assertTrue(view.rows.all { it.client == "Client d'un autre agent" && it.url == null })
    }

    @Test
    fun `proposals - without the customer's name, its mandate's number`() {
        val view = ListingViews.clients(PROPOSALS, SEARCHES, emptyList(), emptyList(), ProfileFixtures.AGENT.id, TENANT, VisitFixtures.NOW, formatter).proposals

        assertEquals(
            listOf("Client d'un autre agent", "Mandat n° 204", "Mandat n° 207", "Mandat n° 204"),
            view.rows.map { it.client },
        )
    }

    @Test
    fun `proposals - none sent`() {
        val view = ListingViews.clients(emptyList(), emptyList(), emptyList(), emptyList(), ProfileFixtures.AGENT.id, TENANT, VisitFixtures.NOW, formatter).proposals

        assertTrue(view.rows.isEmpty())
        assertTrue(view.groups.isEmpty())
    }

    @Test
    fun `published owner - the sheet, the public url and the stats`() {
        val listing = COMPLETE.copy(
            status = ListingStatus.PUBLISHED,
            publishedAt = SENT,
            description = "Texte public",
            url = "/douala/bonapriso/listing/501/appartement",
        )
        val view = ListingViews.of(
            listing, IMAGES, locations, formatter, "https://ndopify.com",
            ListingStats(501, 2, 1, 2),
        )

        assertNotNull(view.published)
        assertEquals("Texte public", view.published.description)
        assertEquals("https://ndopify.com/douala/bonapriso/listing/501/appartement", view.publicUrl)
        assertEquals("2\u00A0intéressés · 3\u00A0visites", view.stats)
        assertEquals(7, view.rows.size)
        assertEquals("/mandates/203", view.backUrl)
        assertFalse(view.readOnly)
    }

    @Test
    fun `published co-broker - no public url, stats, checklist or private location`() {
        val listing = COMPLETE.copy(
            status = ListingStatus.PUBLISHED,
            publishedAt = SENT,
            description = "Texte public",
            accessDirections = "Porte de droite",
            url = "/douala/bonapriso/listing/501/appartement",
        )
        val agent = AgentCardView(30, "Clarisse Mbarga", "CM", null, null, "/agent?id=30")
        val view = ListingViews.of(
            listing, IMAGES, locations, formatter, "https://ndopify.com", ListingStats(501, 2, 1, 2),
            readOnly = true, agent = agent, backUrl = "/mandates/204#matches-title",
            backLabel = "← Suivi des correspondances",
        )

        assertEquals("Appartement, Bonapriso", view.title)
        assertTrue(view.readOnly)
        assertNull(view.publicUrl)
        assertNull(view.stats)
        assertTrue(view.rows.isEmpty())
        assertEquals("", view.progress)
        assertEquals("", view.missing)
        assertFalse(view.editable)
        assertNull(view.published?.privateLocation)
        assertEquals(agent, view.agent)
        assertEquals("/mandates/204#matches-title", view.backUrl)
        assertEquals("← Suivi des correspondances", view.backLabel)
    }

    @Test
    fun `AC3 - the listing view defaults to the Mandat back label`() {
        assertEquals("← Mandat", ListingViews.of(COMPLETE, IMAGES, locations, formatter).backLabel)
    }

    @Test
    fun `draft - the checklist stays the page`() {
        val view = of()

        assertNull(view.published)
        assertFalse(view.readOnly)
        assertEquals(7, view.rows.size)
    }

    private val agent30 = ProfileFixtures.AGENT.copy(
        id = 30,
        party = ProfileFixtures.AGENT.party.copy(firstName = "Clarisse", lastName = "Mbarga"),
    )

    private fun agent(id: Long, firstName: String, lastName: String, whatsappNumber: String?): Agent =
        Agent(id = id, party = Party(firstName = firstName, lastName = lastName), whatsappNumber = whatsappNumber)

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Date =
        Date.from(LocalDateTime.of(year, month, day, hour, minute).atZone(ZoneId.of(TENANT.timeZone)).toInstant())

    @Test
    fun `co-brokerage visits - formatted, labelled and linked`() {
        val visits = listOf(
            CoBrokerageVisitSummary(
                id = 2,
                listingId = 501,
                agentId = 21,
                status = VisitStatus.CHECKED_IN,
                type = VisitType.VIDEO,
                scheduledAt = date(2026, 11, 23, 9, 0),
            ),
            CoBrokerageVisitSummary(
                id = 1,
                listingId = 501,
                agentId = 20,
                status = VisitStatus.CONFIRMED,
                type = VisitType.ON_SITE,
                scheduledAt = date(2026, 11, 22, 10, 30),
            ),
        )

        val rows = ListingViews.visits(
            visits,
            mapOf(20L to agent(20, "Serge", "Ngono", "+237699000001")),
            TENANT,
            TenantFormatter(TENANT),
            "/listings/501#visits-title",
        )

        assertEquals(2, rows.size)
        assertEquals("dim. 22 novembre 2026 à 10:30", rows[0].at)
        assertEquals("Sur place", rows[0].typeLabel)
        assertFalse(rows[0].inProgress)
        assertEquals("Serge Ngono", rows[0].agent?.name)
        assertEquals("/agent?id=20&back=/listings/501%23visits-title", rows[0].agent?.profileUrl)
        assertEquals("https://wa.me/237699000001", rows[0].agent?.whatsappUrl)
        assertEquals("SN", rows[0].agent?.initials)
        assertFalse(rows[0].video)

        assertEquals("Visite vidéo", rows[1].typeLabel)
        assertTrue(rows[1].inProgress)
        assertNull(rows[1].agent) // unreadable agent: the row stays, with the generic card
        assertTrue(rows[1].video)
    }

    @Test
    fun `co-brokerage visits - no WhatsApp, no link`() {
        val rows = ListingViews.visits(
            listOf(CoBrokerageVisitSummary(id = 1, listingId = 501, agentId = 20, scheduledAt = date(2026, 11, 22, 10, 30))),
            mapOf(20L to agent(20, "Serge", "Ngono", null)),
            TENANT,
            TenantFormatter(TENANT),
            "/listings/501#visits-title",
        )

        assertEquals("Serge Ngono", rows.single().agent?.name)
        assertNull(rows.single().agent?.whatsappUrl)
    }

    @Test
    fun `co-brokerage visits - blank name means no link, even with a number`() {
        val rows = ListingViews.visits(
            listOf(CoBrokerageVisitSummary(id = 1, listingId = 501, agentId = 20, scheduledAt = date(2026, 11, 22, 10, 30))),
            mapOf(20L to agent(20, "", "", "+237699000001")),
            TENANT,
            TenantFormatter(TENANT),
            "/listings/501#visits-title",
        )

        assertNull(rows.single().agent)
    }

    @Test
    fun `co-brokerage visits - empty stays empty`() {
        assertTrue(
            ListingViews.visits(emptyList(), emptyMap(), TENANT, TenantFormatter(TENANT), "/listings/501#visits-title")
                .isEmpty(),
        )
    }

    @Test
    fun `co-brokerage visits carry the listing on the home block`() {
        val rows = ListingViews.visits(
            listOf(CoBrokerageVisitSummary(id = 1, listingId = 501, agentId = 20, scheduledAt = date(2026, 11, 22, 10, 30))),
            mapOf(20L to agent(20, "Serge", "Ngono", "+237699000001")),
            TENANT,
            TenantFormatter(TENANT),
            "/#co-brokerage-visits-title",
            mapOf(501L to "Appartement 2 chambres · Bonapriso"),
        )

        assertEquals(1L, rows.single().id)
        assertEquals("Appartement 2 chambres · Bonapriso", rows.single().listingTitle)
        assertEquals("/listings/501", rows.single().listingUrl)
        assertEquals("/agent?id=20&back=/%23co-brokerage-visits-title", rows.single().agent?.profileUrl)
        assertEquals("SN", rows.single().agent?.initials)
        assertFalse(rows.single().video)
    }

    @Test
    fun `listing labels read the type, rooms and place`() {
        assertEquals(
            "Appartement 2 chambres · Bonapriso",
            ListingViews.listingLabel(
                ListingSummary(
                    id = 501,
                    cityId = 1000,
                    neighborhoodId = 1001,
                    propertyType = PropertyType.APARTMENT,
                    rooms = 2,
                ),
                mapOf(1001L to Location(id = 1001, name = "Bonapriso")),
            ),
        )
    }

    @Test
    fun `listing labels read a full listing's type, rooms and place`() {
        assertEquals(
            "Appartement 2 chambres · Bonapriso",
            ListingViews.listingLabel(
                Listing(
                    id = 501,
                    cityId = 1000,
                    neighborhoodId = 1001,
                    propertyType = PropertyType.APARTMENT,
                    rooms = 2,
                ),
                mapOf(1001L to Location(id = 1001, name = "Bonapriso")),
            ),
        )
    }

    @Test
    fun `a building sale's checklist is six sections and words its two counts`() {
        val listing = BUILDING.copy(
            sections = BUILDING.sections.map { it.copy(status = ListingSectionStatus.TO_VERIFY) },
        )

        val view = of(listing)

        assertEquals(6, view.rows.size)
        assertEquals(ListingRules.SECTIONS - ListingSection.AMENITIES, view.rows.map { it.section })
        assertEquals("0 sections sur 5 vérifiées", view.progress)
        assertEquals("Immeuble · 3 étages · 12 unités · 850 m²", row(view, ListingSection.PROPERTY).summary)
    }

    @Test
    fun `a building sale's label reads its units and its étages`() {
        assertEquals(
            "Immeuble · 12 unités · 3 étages",
            ListingViews.label(PropertyType.BUILDING, null, 12, 3, ListingType.SALE),
        )
        assertEquals(
            "Immeuble · 1 unité · 1 étage",
            ListingViews.label(PropertyType.BUILDING, null, 1, 1, ListingType.SALE),
        )
        assertEquals(
            "Immeuble · Nombre d'unités non précisé · 3 étages",
            ListingViews.label(PropertyType.BUILDING, null, null, 3, ListingType.SALE),
        )
        assertEquals(
            "Appartement · 2 chambres",
            ListingViews.label(PropertyType.APARTMENT, 2, null, null, ListingType.RENTAL),
        )
        // A rented building keeps today's rooms
        assertEquals(
            "Immeuble · 3 chambres",
            ListingViews.label(PropertyType.BUILDING, 3, null, null, ListingType.RENTAL),
        )
    }

    @Test
    fun `listing labels read a building's counts and place`() {
        assertEquals(
            "Immeuble · 12 unités · 3 étages · Bonapriso",
            ListingViews.listingLabel(
                ListingSummary(
                    id = 501,
                    listingType = ListingType.SALE,
                    cityId = 1000,
                    neighborhoodId = 1001,
                    propertyType = PropertyType.BUILDING,
                    units = 12,
                    levels = 3,
                ),
                mapOf(1001L to Location(id = 1001, name = "Bonapriso")),
            ),
        )
    }

    @Test
    fun `another agent's client proposal shows your co-brokerage`() {
        val view = clients(
            coBrokerage = CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")),
        ).proposals

        val other = view.rows.first { it.otherAgent }
        assertEquals(
            CoBrokerageCallout("Votre co-courtage :", "50 % - 6,25M FCFA"),
            other.coBrokerage,
        )
        assertNull(view.rows.filter { !it.otherAgent }.first().coBrokerage)
    }

    @Test
    fun `an offer waiting for the agent is in A faire, the fallback action on its card`() {
        val view = clients(offers = mapOf(9003L to offer(OfferStatus.WITH_AGENT))).proposals

        val row = view.rows.first { it.matchId == 9003L }
        assertEquals(ProposalGroup.TO_DO, row.group)
        assertEquals(
            ProposalOfferActionView("/mandates/203/offers-received/8010", "Ouvrir et transmettre", "offer-send"),
            row.offerAction,
        )
        assertEquals(listOf("À faire", "Intéressés", "En attente", "Terminés"), view.groups.map { it.label })
    }

    @Test
    fun `an offer with the owner is waiting, ahead of an upcoming visit`() {
        val view = clients(
            visits = listOf(visit(status = VisitStatus.CONFIRMED)),
            ownOffers = listOf(ownOffer(OfferStatus.WITH_OWNER)),
        ).proposals

        assertEquals(ProposalGroup.WAITING, view.rows.first { it.matchId == 9002L }.group)
        assertEquals(listOf("Intéressés", "En attente", "Terminés"), view.groups.map { it.label })
    }

    @Test
    fun `a requested visit leads with its offer line`() {
        val view = clients(
            visits = listOf(visit()),
            ownOffers = listOf(ownOffer(OfferStatus.WITH_OWNER)),
        ).proposals

        assertEquals(ProposalGroup.REQUESTED, view.rows.first { it.matchId == 9002L }.group)
        assertNotNull(view.rows.first { it.matchId == 9002L }.offer)
    }

    @Test
    fun `an accepted offer is under offer, a competing closure is back among the interested`() {
        val accepted = clients(ownOffers = listOf(ownOffer(OfferStatus.OWNER_APPROVED))).proposals
        val closed = clients(
            ownOffers = listOf(
                ownOffer(OfferStatus.OWNER_APPROVED, closedAt = Date.from(Instant.parse("2026-12-20T10:00:00Z"))),
            ),
        ).proposals

        assertEquals(ProposalGroup.UNDER_OFFER, accepted.rows.first { it.matchId == 9002L }.group)
        assertEquals(listOf("Intéressés", "En attente", "Sous offre", "Terminés"), accepted.groups.map { it.label })
        assertEquals(ProposalGroup.INTERESTED, closed.rows.first { it.matchId == 9002L }.group)
        assertEquals(listOf("Intéressés", "En attente", "Terminés"), closed.groups.map { it.label })
    }

    @Test
    fun `an ended received offer is back among the interested`() {
        val view = clients(offers = mapOf(9003L to offer(OfferStatus.OWNER_REFUSED))).proposals

        assertEquals(ProposalGroup.INTERESTED, view.rows.first { it.matchId == 9003L }.group)
        assertEquals("Refusée", view.rows.first { it.matchId == 9003L }.offer!!.tag.label)
    }

    @Test
    fun `a co-brokered client is named by its offer, anonymous without one`() {
        val named = clients(offers = mapOf(9003L to offer(OfferStatus.WITH_OWNER, buyer = "Georges Nkoulou"))).proposals
        val anonymous = clients().proposals

        val row = named.rows.first { it.matchId == 9003L }
        assertEquals("Georges Nkoulou", row.client)
        assertNull(row.url)
        assertTrue(row.otherAgent)
        assertEquals("Client d'un autre agent", anonymous.rows.first { it.matchId == 9003L }.client)
    }

    @Test
    fun `a card with no received offer has no offer line`() {
        val view = clients().proposals

        assertTrue(view.rows.all { it.offer == null })
        assertFalse(view.offersUnavailable)
    }

    @Test
    fun `an unreadable offers read flags the section`() {
        val view = clients(offers = null).proposals

        assertTrue(view.offersUnavailable)
        assertEquals(4, view.rows.size)
        assertTrue(view.rows.all { it.offer == null })
    }
}
