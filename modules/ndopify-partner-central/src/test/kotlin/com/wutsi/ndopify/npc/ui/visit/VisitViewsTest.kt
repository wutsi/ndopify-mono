package com.wutsi.ndopify.npc.ui.visit

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.npc.ui.listing.ListingCards
import com.wutsi.ndopify.visit.dto.Visit
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import org.junit.jupiter.api.Test
import java.net.URLDecoder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisitViewsTest {
    private fun of(
        visit: Visit = VisitFixtures.requested(),
        customer: Customer? = VisitFixtures.CUSTOMER,
        listing: Listing? = VisitFixtures.LISTING,
        images: List<ListingImage>? = VisitFixtures.IMAGES,
        now: Long = VisitFixtures.NOW,
        agent: Agent? = null,
        visitUrl: String = "/visits/${visit.id}",
    ) = VisitViews.of(
        visit,
        customer,
        listing,
        images,
        VisitFixtures.LOCATIONS,
        now,
        VisitFixtures.TENANT,
        VisitFixtures.FORMATTER,
        agent,
        visitUrl,
    )

    @Test
    fun requested() {
        val page = of(VisitFixtures.requested())

        assertEquals(VisitRules.Panel.REQUESTED, page.panel)
        assertEquals("À confirmer", page.tag.label)
        assertEquals("warning", page.tag.style)
        assertEquals("Sur place", page.typeLabel)
        assertEquals("Sandrine Eboa", page.customerName)
        assertEquals("Sandrine", page.customerFirstName)
        assertEquals("+237 6 99 88 77 66", page.phone)
        assertEquals("237699887766", page.phoneDigits)
        assertEquals("/listings/3012?match=9001", page.listing.url)
        assertEquals("Appartement, Bonapriso", page.listing.title)
        assertEquals("240K\u00a0FCFA", page.listing.amount)
        assertEquals(" / mois", page.listing.period)
        assertEquals("https://cdn.ndopify.com/listing/3012/3001.jpg", page.listing.photo?.url)
        assertNull(page.listing.tag)
        assertEquals("sam. 7 novembre 2026 à 10:30", page.requestedAt)
        assertEquals("Je viendrai avec mon mari.", page.note)
        assertEquals("47 h", page.expiresIn)
        assertTrue(page.canCancel)
        assertFalse(page.canCheckIn)
        assertEquals("2026-11-07", page.selectedDay)
        assertEquals("10:30", page.selectedTime)
        assertTrue(page.videoPossible)
    }

    @Test
    fun confirmed() {
        val page = of(VisitFixtures.confirmed())

        assertEquals(VisitRules.Panel.CONFIRMED, page.panel)
        assertEquals("Confirmée", page.tag.label)
        assertEquals("Rue Njo-Njo, portail bleu, Derrière la pharmacie", page.address)
        assertTrue(page.mapUrl!!.startsWith("https://www.openstreetmap.org/"))
        assertEquals("sam. 7 novembre 2026 à 09:30", page.windowFrom)
        assertTrue(page.canCancel)
        assertFalse(page.canCheckIn)
    }

    @Test
    fun window() {
        val page = of(VisitFixtures.window())

        assertEquals(VisitRules.Panel.WINDOW, page.panel)
        assertEquals("À démarrer", page.tag.label)
        assertEquals("info", page.tag.style)
        assertTrue(page.canCheckIn)
        assertTrue(page.canNoShow)
    }

    @Test
    fun `checked in`() {
        val page = of(VisitFixtures.checkedIn())

        assertEquals(VisitRules.Panel.CHECKED_IN, page.panel)
        assertEquals("En cours", page.tag.label)
        assertEquals("820 m", page.distance)
        assertTrue(page.distanceKnown)
        assertTrue(page.checkInFlagged)
        assertEquals("10:05", page.checkedInAt)
        assertEquals("10:15", page.checkOutFrom)
        assertTrue(page.checkOutReady)
        assertFalse(of(VisitFixtures.checkedIn(), now = VisitFixtures.checkedIn().checkedInAt!!.time + 9 * 60_000).checkOutReady)
    }

    @Test
    fun completed() {
        val page = of(VisitFixtures.completed())

        assertEquals(VisitRules.Panel.COMPLETED, page.panel)
        assertEquals("Terminée", page.tag.label)
        assertEquals("30 min", page.duration)
        assertEquals("À 820 m du bien (à vérifier par l'équipe Ndopify)", page.startDistance)
        assertEquals("Client intéressé, reviendra avec son épouse.", page.agentComment)
        assertEquals("Pas intéressé", page.feedbackTag)
        assertEquals("neutral", page.feedbackTone)
        assertEquals("trop cher", page.feedbackReason)
        assertEquals("Un peu cher pour le quartier.", page.feedbackComment)
    }

    @Test
    fun `cancelled by the agent before confirmation`() {
        val page = of(
            VisitFixtures.requested().copy(
                status = VisitStatus.CANCELLED,
                cancelledBy = VisitParty.AGENT,
                cancelledAt = VisitFixtures.date("2026-11-05T06:00:00Z"),
                cancellationReason = "Indisponible.",
            ),
        )

        assertEquals("Demande refusée", page.cancelledTitle)
        assertEquals("Vous avez refusé la demande le jeu. 5 novembre 2026 à 07:00.", page.cancelledText)
        assertEquals("« Indisponible. »", page.cancellationReason)
        assertEquals("sam. 7 novembre 2026 à 10:30", page.plannedAt)
    }

    @Test
    fun `cancelled by the agent after confirmation`() {
        val page = of(
            VisitFixtures.confirmed().copy(
                status = VisitStatus.CANCELLED,
                cancelledBy = VisitParty.AGENT,
                cancelledAt = VisitFixtures.date("2026-11-05T06:00:00Z"),
            ),
        )

        assertEquals("Visite annulée", page.cancelledTitle)
        assertEquals("Par vous, le jeu. 5 novembre 2026 à 07:00.", page.cancelledText)
    }

    @Test
    fun `cancelled by the customer`() {
        val request = of(
            VisitFixtures.requested().copy(
                status = VisitStatus.CANCELLED,
                cancelledBy = VisitParty.CUSTOMER,
                cancelledAt = VisitFixtures.date("2026-11-05T06:00:00Z"),
            ),
        )
        assertEquals("Demande annulée", request.cancelledTitle)
        assertEquals("Sandrine a annulé sa demande le jeu. 5 novembre 2026 à 07:00.", request.cancelledText)

        val visit = of(
            VisitFixtures.confirmed().copy(
                status = VisitStatus.CANCELLED,
                cancelledBy = VisitParty.CUSTOMER,
                cancelledAt = VisitFixtures.date("2026-11-05T06:00:00Z"),
            ),
        )
        assertEquals("Visite annulée", visit.cancelledTitle)
        assertEquals("Sandrine a annulé la visite le jeu. 5 novembre 2026 à 07:00.", visit.cancelledText)
    }

    @Test
    fun expired() {
        val page = of(VisitFixtures.requested().copy(status = VisitStatus.EXPIRED))

        assertEquals(VisitRules.Panel.EXPIRED, page.panel)
        assertEquals(
            "Vous n'avez pas confirmé la demande à temps : elle a expiré le sam. 7 novembre 2026 à 10:30. " +
                "Sandrine peut en faire une nouvelle.",
            page.expiredText,
        )
    }

    @Test
    fun `no show`() {
        val agent = of(
            VisitFixtures.confirmed().copy(status = VisitStatus.NO_SHOW, noShowParty = VisitParty.AGENT),
        )
        assertEquals("Visite non démarrée", agent.noShowTitle)
        assertEquals(
            "Vous n'avez pas démarré la visite : elle est comptée comme une absence de votre part.",
            agent.noShowText,
        )

        val refused = of(
            VisitFixtures.confirmed().copy(
                status = VisitStatus.NO_SHOW,
                noShowParty = VisitParty.CUSTOMER,
                noShowReason = VisitNoShowReason.CODE_REFUSED,
            ),
        )
        assertEquals("Code refusé par le client", refused.noShowTitle)
        assertEquals("Absence enregistrée.", refused.noShowText)

        val absentVideo = of(
            VisitFixtures.confirmed().copy(
                status = VisitStatus.NO_SHOW,
                type = VisitType.VIDEO,
                noShowParty = VisitParty.CUSTOMER,
                noShowReason = VisitNoShowReason.CUSTOMER_ABSENT,
            ),
        )
        assertEquals("Le client ne répond pas", absentVideo.noShowTitle)

        val absent = of(
            VisitFixtures.confirmed().copy(
                status = VisitStatus.NO_SHOW,
                noShowParty = VisitParty.CUSTOMER,
                noShowReason = VisitNoShowReason.CUSTOMER_ABSENT,
            ),
        )
        assertEquals("Client absent", absent.noShowTitle)
    }

    @Test
    fun video() {
        val page = of(VisitFixtures.requested().copy(type = VisitType.VIDEO))
        assertEquals("Visite vidéo", page.typeLabel)
        assertEquals("Rue Njo-Njo, portail bleu, Derrière la pharmacie", page.address)
        assertTrue(page.videoPossible)

        val noNumber = of(
            VisitFixtures.requested(),
            customer = VisitFixtures.CUSTOMER.copy(whatsappNumber = null),
        )
        assertFalse(noNumber.videoPossible)

        val video = of(
            VisitFixtures.requested().copy(type = VisitType.VIDEO),
            customer = VisitFixtures.CUSTOMER.copy(whatsappNumber = null),
        )
        assertTrue(video.videoPossible)
    }

    @Test
    fun `missing customer and listing`() {
        val page = of(VisitFixtures.requested(), customer = null, listing = null)

        assertEquals("Client", page.customerName)
        assertEquals("Le client", page.customerFirstName)
        assertNull(page.phone)
        assertNull(page.phoneDigits)
        assertEquals(ListingCards.unavailable(3012, "/listings/3012?match=9001"), page.listing)
        assertNull(page.address)
        assertNull(page.mapUrl)
    }

    @Test
    fun `no code`() {
        val page = of(VisitFixtures.requested().copy(code = "4827"))

        assertFalse(page.toString().contains("4827"))
    }

    @Test
    fun `time zone`() {
        val page = of(VisitFixtures.requested().copy(requestedAt = VisitFixtures.date("2026-11-07T23:30:00Z")))

        assertEquals("dim. 8 novembre 2026 à 00:30", page.requestedAt)
    }

    @Test
    fun `confirmation names the client and the slot`() {
        assertEquals(
            "Sandrine Eboa, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client.",
            VisitViews.confirmation(
                VisitFixtures.date("2026-11-07T09:30:00Z"),
                VisitFixtures.CUSTOMER,
                VisitFixtures.TENANT,
                VisitFixtures.FORMATTER,
            ),
        )
    }

    @Test
    fun `confirmation without the customer says le client`() {
        assertEquals(
            "Le client, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client.",
            VisitViews.confirmation(
                VisitFixtures.date("2026-11-07T09:30:00Z"),
                null,
                VisitFixtures.TENANT,
                VisitFixtures.FORMATTER,
            ),
        )
    }

    @Test
    fun `the listing link carries the co-brokerage match`() {
        val page = VisitViews.of(
            visit = VisitFixtures.confirmed().copy(listingId = 501, matchId = 9001),
            customer = null,
            listing = null,
            images = null,
            locations = emptyMap(),
            now = VisitFixtures.NOW,
            tenant = VisitFixtures.TENANT,
            formatter = VisitFixtures.FORMATTER,
        )

        assertEquals("/listings/501?match=9001", page.listing.url)
        assertEquals(ListingCards.unavailable(501, "/listings/501?match=9001"), page.listing)
    }

    @Test
    fun `a published listing under offer shows Sous offre`() {
        val page = of(listing = VisitFixtures.LISTING.copy(status = ListingStatus.PUBLISHED, underOffer = true))

        assertEquals("Sous offre", page.listing.tag?.label)
        assertEquals("success", page.listing.tag?.style)
    }

    @Test
    fun `a co-brokerage visit carries the listing agent's card`() {
        val page = of(agent = VisitFixtures.OTHER_AGENT)

        assertEquals("Clarisse Mbarga", page.agent?.name)
        assertEquals("CM", page.agent?.initials)
        assertEquals("https://cdn.ndopify.com/clarisse.jpg", page.agent?.photoUrl)
        assertEquals("/agent?id=30&back=/visits/7001", page.agent?.profileUrl)
        assertEquals("https://wa.me/237699000002", page.agent?.whatsappUrl)
    }

    @Test
    fun `lead when for a request`() {
        val page = of(VisitFixtures.requested())
        assertEquals("sam. 7 novembre 2026 à 10:30", page.leadWhen)
        assertNull(page.slotChanged)
        assertNull(page.agentPhone)
    }

    @Test
    fun `lead when and moved slot for a confirmed visit`() {
        val page = of(VisitFixtures.confirmed().copy(scheduledAt = VisitFixtures.date("2026-11-07T10:00:00Z")))
        assertEquals("sam. 7 novembre 2026 à 11:00", page.leadWhen)
        assertEquals(
            "Créneau modifié : la demande portait sur le sam. 7 novembre 2026 à 10:30. " +
                "Le client a été prévenu par e-mail.",
            page.slotChanged,
        )
    }

    @Test
    fun `no moved slot when the times are equal`() {
        assertNull(of(VisitFixtures.confirmed()).slotChanged)
    }

    @Test
    fun `lead when for a window is today`() {
        assertEquals("Aujourd'hui · 10:30", of(VisitFixtures.window()).leadWhen)
    }

    @Test
    fun `a finished visit has no lead when`() {
        assertNull(of(VisitFixtures.checkedIn()).leadWhen)
    }

    @Test
    fun `the listing agent's phone is formatted`() {
        val page = of(agent = VisitFixtures.OTHER_AGENT)
        assertEquals("+237 6 99 00 00 02", page.agentPhone)
        assertEquals("+237699000002", page.agentPhoneDigits)
    }

    @Test
    fun `the no-show time is formatted`() {
        assertEquals("jeu. 5 novembre 2026 à 10:45", of(VisitFixtures.window()).noShowFrom)
    }

    @Test
    fun `AC4 - the listing agent profile returns to the visit page with its origin`() {
        val visitUrl = "/visits/7001?back=/mandates/204%23matches-title"
        val page = of(agent = VisitFixtures.OTHER_AGENT, visitUrl = visitUrl)

        val profileUrl = page.agent?.profileUrl!!
        assertTrue(profileUrl.startsWith("/agent?id=30&back="), profileUrl)
        assertEquals(visitUrl, URLDecoder.decode(profileUrl.substringAfter("back="), Charsets.UTF_8))
    }
}
