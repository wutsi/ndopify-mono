package com.wutsi.ndopify.esignature.ui.offer

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.CONTENT_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LINK_ID
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LISTING
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.NOW
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OFFER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNATURE_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNED
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferSignViewsTest {
    private val tenantContext = mock<TenantContext> {
        on { getTenant() } doReturn TENANT
    }
    private val views = OfferSignViews(Clock.fixed(NOW, ZoneOffset.UTC), tenantContext)

    @Test
    fun `signed out shows nothing of the offer`() {
        assertEquals(OfferSignView(step = OfferSignView.STEP_INTRO), views.intro())
        assertEquals(OfferSignView(step = OfferSignView.STEP_NOT_YOURS), views.notYours())
    }

    @Test
    fun code() {
        val view = views.code(PendingSignIn("offer:$LINK_ID", "sandrine@exemple.com", NOW.toEpochMilli() + 300_000))

        assertEquals(OfferSignView.STEP_CODE, view.step)
        assertEquals("sa•••@exemple.com", view.maskedEmail)
        assertEquals("09:19", view.codeExpiresAt)
        assertNull(view.number)
    }

    @Test
    fun `a rental to sign, in full amounts and the tenant's formats`() {
        val view = views.build(OFFER, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_SIGN, view.step)
        assertEquals("OFF-2026-000042", view.number)
        assertEquals("Location", view.typeLabel)
        assertEquals(false, view.sale)
        assertEquals("Appartement · 2 chambres · Bonapriso, Douala", view.propertyLabel)
        assertEquals("Sandrine Eboa", view.customerName)
        assertEquals(
            listOf(
                OfferTermView("Acheteur", "Sandrine Eboa"),
                OfferTermView("Loyer mensuel", "235 000 FCFA / mois"),
                OfferTermView("Avance", "3 mois"),
                OfferTermView("Caution", "2 mois"),
                OfferTermView("Durée du bail", "12 mois"),
                OfferTermView("Commentaire", "Le client propose 235 000 FCFA par mois.", multiline = true),
            ),
            view.terms.map { it.copy(value = it.value.replace(' ', ' ').replace(' ', ' ')) },
        )
        assertEquals(1, view.documents.size)
        assertEquals("Bulletin de paie", view.documents[0].typeLabel)
        assertEquals("octobre 2026", view.documents[0].title)
        assertEquals(
            listOf("Salaire net : 450 000 FCFA", "Mois de paie : Octobre 2026"),
            view.documents[0].figures.map { it.replace(' ', ' ').replace(' ', ' ') },
        )
        assertEquals("Sandrine Eboa", view.signerName)
        assertEquals("10 déc. 2026", view.signDate)
        assertEquals("16 déc. 2026", view.deadline) // A date only, never a time
        assertEquals(CONTENT_HASH, view.contentHash)
        assertNull(view.signature)
    }

    @Test
    fun `a sale to sign`() {
        val view = views.build(SALE, LISTING.copy(listingType = ListingType.SALE), LOCATIONS, null)

        assertEquals("Vente", view.typeLabel)
        assertTrue(view.sale)
        assertEquals(
            listOf("Acheteur", "Prix", "Arrhes", "Commentaire"),
            view.terms.map { it.label },
        )
        assertEquals("240 000 000 FCFA", view.terms[1].value.replace(' ', ' ').replace(' ', ' '))
    }

    @Test
    fun `the property falls back to the listing number`() {
        assertEquals("Annonce n° 9008", views.build(OFFER, null, emptyMap(), null).propertyLabel)
        assertEquals(
            "Bien",
            views.build(OFFER, Listing(id = 9008, cityId = 99), emptyMap(), null).propertyLabel,
        )
        assertEquals(
            "Immeuble · 12 unités · 4 étages · Douala",
            views.build(
                OFFER,
                Listing(id = 9008, cityId = 22, propertyType = PropertyType.BUILDING, units = 12, levels = 4, listingType = ListingType.SALE),
                LOCATIONS,
                null,
            ).propertyLabel,
        )
    }

    @Test
    fun `the refusal form`() {
        val view = views.build(OFFER, LISTING, LOCATIONS, OfferSignView.STEP_REFUSE)

        assertEquals(OfferSignView.STEP_REFUSE, view.step)
        assertEquals(CONTENT_HASH, view.contentHash)
    }

    @Test
    fun signed() {
        val view = views.build(SIGNED, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_SIGNED, view.step)
        assertEquals("OFF-2026-000042", view.number)
        assertEquals(SIGNATURE_HASH, view.signature?.hash)
        assertEquals("Sandrine Eboa", view.signature?.legalName)
        assertEquals("10 déc. 2026 à 09:14", view.signature?.decidedAt)
        assertEquals(SIGNED.signatures[0].qrCodeUrl, view.signature?.qrCodeUrl)
        assertEquals(SIGNED.signatures[0].verifyUrl, view.signature?.verifyUrl)
        assertNull(view.contentHash)
        assertEquals(6, view.terms.size) // The link keeps showing what was signed
    }

    @Test
    fun `the closed states show nothing of the offer`() {
        listOf(
            REFUSED to OfferSignView.STEP_REFUSED,
            OFFER.copy(status = OfferStatus.WITHDRAWN) to OfferSignView.STEP_WITHDRAWN,
            OFFER.copy(status = OfferStatus.EXPIRED) to OfferSignView.STEP_EXPIRED,
        ).forEach { (offer, step) ->
            assertEquals(OfferSignView(step = step), views.build(offer, LISTING, LOCATIONS, OfferSignView.STEP_REFUSE))
        }
    }

    @Test
    fun `a deadline already past is expired`() {
        val offer = OFFER.copy(deadline = Date.from(Instant.parse("2026-12-10T08:13:00Z")))

        assertEquals(OfferSignView(step = OfferSignView.STEP_EXPIRED), views.build(offer, LISTING, LOCATIONS, null))
    }

    @Test
    fun `an unknown status reads the buyer's answer`() {
        assertEquals(
            OfferSignView.STEP_SIGNED,
            views.build(SIGNED.copy(status = OfferStatus.UNKNOWN), LISTING, LOCATIONS, null).step,
        )
        assertEquals(
            OfferSignView.STEP_REFUSED,
            views.build(REFUSED.copy(status = OfferStatus.UNKNOWN), LISTING, LOCATIONS, null).step,
        )
        assertEquals(
            OfferSignView.STEP_WITHDRAWN,
            views.build(OFFER.copy(status = OfferStatus.UNKNOWN), LISTING, LOCATIONS, null).step,
        )
    }
}
