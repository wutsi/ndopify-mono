package com.wutsi.ndopify.esignature.ui.offer

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_CLOSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_REFUSED_OWNER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.CONTENT_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LINK_ID
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LISTING
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.NOW
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OFFER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_CLOSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_SIGNATURE_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.RELAYED_OWNER_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNATURE_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.WITH_OWNER
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignedOutNotice
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    fun `signed out after an answer carries only the outcome and the side`() {
        assertEquals(
            OfferSignView(step = OfferSignView.STEP_SIGNED_OUT, outcome = SignedOutNotice.REFUSED, owner = true),
            views.signedOut(SignedOutNotice.REFUSED, owner = true),
        )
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
    fun `AC7 - expired and closed links keep their states with no action`() {
        val buyerStageExpired = OFFER.copy(status = OfferStatus.EXPIRED)
        val ownerStageExpired = OFFER.copy(status = OfferStatus.EXPIRED, transmittedAt = OFFER.sentAt)
        val withdrawn = OFFER.copy(status = OfferStatus.WITHDRAWN)

        assertEquals(
            OfferSignView(step = OfferSignView.STEP_EXPIRED),
            views.build(buyerStageExpired, LISTING, LOCATIONS, null),
        )
        assertEquals(
            OfferSignView(step = OfferSignView.STEP_OWNER_EXPIRED),
            views.build(ownerStageExpired, LISTING, LOCATIONS, null),
        )
        assertEquals(
            OfferSignView(step = OfferSignView.STEP_OWNER_EXPIRED, owner = true),
            views.build(ownerStageExpired.copy(callerRole = OfferSignatureRole.OWNER), LISTING, LOCATIONS, null),
        )
        assertEquals(
            OfferSignView(step = OfferSignView.STEP_OWNER_EXPIRED, owner = true),
            views.build(buyerStageExpired.copy(callerRole = OfferSignatureRole.OWNER), LISTING, LOCATIONS, null),
        )
        assertEquals(
            OfferSignView(step = OfferSignView.STEP_WITHDRAWN),
            views.build(withdrawn, LISTING, LOCATIONS, null),
        )
        assertEquals(
            OfferSignView(step = OfferSignView.STEP_REFUSED),
            views.build(REFUSED, LISTING, LOCATIONS, null),
        )
        assertEquals(
            OfferSignView.STEP_BUYER_REFUSED_OWNER,
            views.build(BUYER_REFUSED_OWNER, LISTING, LOCATIONS, null).step,
        )
        assertEquals(
            OfferSignView.STEP_OWNER_REFUSED,
            views.build(OWNER_REFUSED, LISTING, LOCATIONS, null).step,
        )
        assertEquals(
            OfferSignView(
                step = OfferSignView.STEP_BUYER_CLOSED,
                closeReasonLabel = "Une autre de vos offres a été acceptée : cette offre est fermée.",
            ),
            views.build(BUYER_CLOSED, LISTING, LOCATIONS, null),
        )
        assertEquals(
            OfferSignView(step = OfferSignView.STEP_OWNER_CLOSED, owner = true),
            views.build(OWNER_CLOSED, LISTING, LOCATIONS, null),
        )

        listOf(
            views.build(buyerStageExpired, LISTING, LOCATIONS, null),
            views.build(ownerStageExpired, LISTING, LOCATIONS, null),
            views.build(withdrawn, LISTING, LOCATIONS, null),
            views.build(REFUSED, LISTING, LOCATIONS, null),
            views.build(BUYER_CLOSED, LISTING, LOCATIONS, null),
            views.build(OWNER_CLOSED, LISTING, LOCATIONS, null),
        ).forEach { view ->
            assertTrue(view.terms.isEmpty())
            assertTrue(view.documents.isEmpty())
            assertNull(view.contentHash)
            assertNull(view.signature)
        }
        listOf(
            views.build(BUYER_REFUSED_OWNER, LISTING, LOCATIONS, null),
            views.build(OWNER_REFUSED, LISTING, LOCATIONS, null),
        ).forEach { view -> assertNull(view.contentHash) }
    }

    @Test
    fun `a deadline already past is expired`() {
        val offer = OFFER.copy(deadline = Date.from(Instant.parse("2026-12-10T08:13:00Z")))

        assertEquals(OfferSignView(step = OfferSignView.STEP_EXPIRED), views.build(offer, LISTING, LOCATIONS, null))
    }

    @Test
    fun `the owner reviews the transmitted offer, in full amounts and no deadline`() {
        val view = views.build(WITH_OWNER, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_OWNER_REVIEW, view.step)
        assertTrue(view.owner)
        assertEquals("OFF-2026-000042", view.number)
        assertEquals("Location", view.typeLabel)
        assertEquals("Appartement · 2 chambres · Bonapriso, Douala", view.propertyLabel)
        assertEquals("Sandrine Eboa", view.customerName)
        assertEquals(CONTENT_HASH, view.contentHash)
        assertEquals("10 déc. 2026", view.buyerDecidedDate)
        assertNull(view.deadline)
        assertEquals(
            listOf(
                "235 000 FCFA / mois",
                "3 mois",
                "2 mois",
                "12 mois",
                "Le client propose 235 000 FCFA par mois.",
            ),
            view.terms.drop(1).map { it.value.replace('\u00A0', ' ').replace('\u202F', ' ') },
        )
        assertEquals(
            listOf("Salaire net : 450 000 FCFA", "Mois de paie : Octobre 2026"),
            view.documents[0].figures.map { it.replace('\u00A0', ' ').replace('\u202F', ' ') },
        )
        assertNull(view.signature)
    }

    @Test
    fun `the owner review carries his deadline`() {
        val deadline = Date.from(Instant.parse("2026-12-17T23:59:00Z"))

        val view = views.build(WITH_OWNER.copy(ownerDeadline = deadline), LISTING, LOCATIONS, null)

        assertEquals(TenantFormatter(TENANT).date(deadline), view.ownerDeadline)
    }

    @Test
    fun `the owner's review is past the deadline`() {
        val view = views.build(
            WITH_OWNER.copy(ownerDeadline = Date.from(Instant.parse("2026-12-10T08:13:00Z"))),
            LISTING,
            LOCATIONS,
            null,
        )

        assertEquals(OfferSignView.STEP_OWNER_EXPIRED, view.step)
    }

    @Test
    fun `both sides read the owner's expiry`() {
        val expired = OFFER.copy(
            status = OfferStatus.EXPIRED,
            transmittedAt = Date.from(Instant.parse("2026-12-01T10:00:00Z")),
        )

        assertEquals(OfferSignView.STEP_OWNER_EXPIRED, views.build(expired, LISTING, LOCATIONS, null).step)
        assertEquals(
            OfferSignView.STEP_OWNER_EXPIRED,
            views.build(expired.copy(callerRole = OfferSignatureRole.OWNER), LISTING, LOCATIONS, null).step,
        )
    }

    @Test
    fun `the owner's approval confirmation`() {
        val view = views.build(WITH_OWNER, LISTING, LOCATIONS, OfferSignView.STEP_OWNER_APPROVE_CONFIRM)

        assertEquals(OfferSignView.STEP_OWNER_APPROVE_CONFIRM, view.step)
        assertTrue(view.owner)
        assertEquals(CONTENT_HASH, view.contentHash)
        assertNull(view.deadline)
    }

    @Test
    fun `a blank signature name never borrows the buyer's name for the owner`() {
        val ownerBlank = OWNER_APPROVED.copy(
            signatures = listOf(SIGNED.signatures[0], OWNER_APPROVED.signatures[1].copy(legalName = "")),
        )
        assertEquals("le propriétaire", views.build(ownerBlank, LISTING, LOCATIONS, null).signature?.legalName)

        val buyerBlank = SIGNED.copy(signatures = listOf(SIGNED.signatures[0].copy(legalName = "")))
        assertEquals("Sandrine Eboa", views.build(buyerBlank, LISTING, LOCATIONS, null).signature?.legalName)
    }

    @Test
    fun `the owner's refusal form lists the four reasons`() {
        val view = views.build(WITH_OWNER, LISTING, LOCATIONS, OfferSignView.STEP_OWNER_REFUSE_FORM)

        assertEquals(OfferSignView.STEP_OWNER_REFUSE_FORM, view.step)
        assertEquals(CONTENT_HASH, view.contentHash)
        assertEquals(
            listOf("PRICE" to "Prix", "TERMS" to "Conditions", "PROPERTY_UNAVAILABLE" to "Bien indisponible", "OTHER" to "Autre"),
            view.reasons.map { it.value to it.label },
        )
        assertNull(view.deadline)
    }

    @Test
    fun `the owner's approval shows his own signature as proof`() {
        val view = views.build(OWNER_APPROVED, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_OWNER_APPROVED, view.step)
        assertEquals(OWNER_SIGNATURE_HASH, view.signature?.hash)
        assertEquals("Pierre Ngo", view.signature?.legalName)
        assertEquals("10 déc. 2026 à 09:14", view.signature?.decidedAt)
        assertEquals("OFF-2026-000042", view.number)
        assertNull(view.contentHash)
        assertNull(view.deadline)
    }

    @Test
    fun `the owner's own refusal and a relayed one`() {
        val own = views.build(OWNER_REFUSED, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_OWNER_REFUSED, own.step)
        assertEquals(false, own.relayed)
        assertNull(own.relayedBy)
        assertNull(own.contentHash)
        assertEquals("OFF-2026-000042", own.number)

        val relayed = views.build(RELAYED_OWNER_REFUSED, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_OWNER_REFUSED, relayed.step)
        assertEquals(true, relayed.relayed)
        assertEquals("Brigitte Fotso", relayed.relayedBy)
    }

    @Test
    fun `the owner reads a competing offer closed by the acceptance`() {
        val view = views.build(OWNER_CLOSED, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_OWNER_CLOSED, view.step)
        assertNull(view.number)
        assertNull(view.contentHash)
    }

    @Test
    fun `the buyer reads the owner's answer`() {
        val approved = views.build(BUYER_APPROVED, LISTING, LOCATIONS, null)

        assertEquals(OfferSignView.STEP_BUYER_APPROVED, approved.step)
        assertFalse(approved.owner)
        assertEquals("OFF-2026-000042", approved.number)
        assertEquals("10 déc. 2026", approved.decidedDate)
        assertNull(approved.signature) // The buyer's read carries no owner signature
        assertNull(approved.contentHash)
        assertEquals(6, approved.terms.size) // The frozen sheet stays his reread

        assertEquals(
            OfferSignView.STEP_BUYER_REFUSED_OWNER,
            views.build(BUYER_REFUSED_OWNER, LISTING, LOCATIONS, null).step,
        )
        assertEquals(
            OfferSignView.STEP_BUYER_CLOSED,
            views.build(BUYER_CLOSED, LISTING, LOCATIONS, null).step,
        )
        assertEquals(
            OfferSignView(
                step = OfferSignView.STEP_BUYER_CLOSED,
                closeReasonLabel = "Une autre de vos offres a été acceptée : cette offre est fermée.",
            ),
            views.build(BUYER_CLOSED, LISTING, LOCATIONS, null),
        )
        assertEquals(
            "Une autre offre a été acceptée : cette offre est fermée.",
            views.build(
                BUYER_CLOSED.copy(closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED),
                LISTING,
                LOCATIONS,
                null,
            ).closeReasonLabel,
        )
    }

    @Test
    fun `buyer_statuses_before_the_owner_answers_stay_signed`() {
        listOf(OfferStatus.BUYER_SIGNED, OfferStatus.WITH_AGENT, OfferStatus.WITH_OWNER).forEach { status ->
            assertEquals(
                OfferSignView.STEP_SIGNED,
                views.build(SIGNED.copy(status = status), LISTING, LOCATIONS, null).step,
                status.name,
            )
        }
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
