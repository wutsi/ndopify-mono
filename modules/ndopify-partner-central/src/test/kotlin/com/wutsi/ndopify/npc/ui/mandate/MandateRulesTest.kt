package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateRulesTest {

    @Test
    fun tag() {
        assertEquals(MandateRules.Tag("Assigné", "info"), MandateRules.tag(MandateStatus.ASSIGNED))
        assertEquals(MandateRules.Tag("En approbation", "warning"), MandateRules.tag(MandateStatus.PENDING_APPROVAL))
        assertEquals(MandateRules.Tag("Actif", "success"), MandateRules.tag(MandateStatus.APPROVED))
        assertEquals(MandateRules.Tag("Clôturé", "neutral"), MandateRules.tag(MandateStatus.CLOSED))
        assertEquals(MandateRules.Tag("Annulé", "neutral"), MandateRules.tag(MandateStatus.CANCELLED))
        assertEquals(MandateRules.Tag("Sous offre", "success"), MandateRules.tag(MandateStatus.UNDER_OFFER))
    }

    @Test
    fun statuses() {
        assertEquals(
            setOf(
                MandateStatus.ASSIGNED,
                MandateStatus.PENDING_APPROVAL,
                MandateStatus.APPROVED,
                MandateStatus.UNDER_OFFER,
            ),
            MandateRules.ACTIVE,
        )
        assertEquals(setOf(MandateStatus.ASSIGNED, MandateStatus.PENDING_APPROVAL), MandateRules.EDITABLE)
        assertEquals(MandateRules.ACTIVE + MandateStatus.CLOSED + MandateStatus.CANCELLED, MandateRules.SHOWN)
        assertEquals(setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED), MandateRules.ENDED)
    }

    @Test
    fun `closed words`() {
        assertEquals("Clôturé le", MandateRules.closedWord(MandateStatus.CLOSED))
        assertEquals("Annulé le", MandateRules.closedWord(MandateStatus.CANCELLED))
    }

    @Test
    fun `AC2 - received offers show for approved, under-offer, closed and cancelled-after-approval listing mandates`() {
        val base = com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
            .copy(mandateType = MandateType.LISTING)
        assertEquals(
            setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER, MandateStatus.CLOSED),
            MandateRules.RECEIVED_SHOWN,
        )
        listOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER, MandateStatus.CLOSED).forEach {
            assertTrue(MandateRules.receivedOffersShown(base.copy(status = it, approvedAt = Date())))
        }
        assertTrue(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.CANCELLED, approvedAt = Date())))
        assertFalse(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.CANCELLED, approvedAt = null)))
        assertFalse(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.ASSIGNED)))
        assertFalse(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.PENDING_APPROVAL)))
        assertFalse(
            MandateRules.receivedOffersShown(
                base.copy(mandateType = MandateType.SEARCH, status = MandateStatus.CANCELLED, approvedAt = Date()),
            ),
        )
    }

    @Test
    fun `a listing mandate stays listed under offer`() {
        val mandate = com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
        val listing = mandate.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER)

        assertEquals(true, MandateRules.listed(listing))
        assertEquals(false, MandateRules.listed(listing.copy(mandateType = MandateType.SEARCH)))
        assertEquals(false, MandateRules.listed(listing.copy(status = MandateStatus.PENDING_APPROVAL)))
    }

    @Test
    fun words() {
        val owner = MandateRules.words(MandateType.LISTING)
        assertEquals("le propriétaire", owner.the)
        assertEquals("Le propriétaire", owner.theUpper)
        assertEquals("du propriétaire", owner.of)
        assertEquals("son bien", owner.search)
        assertEquals("Son bien", owner.searchUpper)
        assertEquals("au propriétaire", owner.to)
        assertEquals("Propriétaire", owner.role)

        val renter = MandateRules.words(MandateType.SEARCH)
        assertEquals("le locataire", renter.the)
        assertEquals("Le locataire", renter.theUpper)
        assertEquals("du locataire", renter.of)
        assertEquals("sa recherche", renter.search)
        assertEquals("Sa recherche", renter.searchUpper)
        assertEquals("au locataire", renter.to)
        assertEquals("Locataire", renter.role)
    }

    @Test
    fun `a sale's customer is the owner or the buyer`() {
        val seller = MandateRules.words(MandateType.LISTING, ListingType.SALE)
        assertEquals("Propriétaire", seller.role)
        assertEquals("le propriétaire", seller.the)
        assertEquals("Le propriétaire", seller.theUpper)
        assertEquals("du propriétaire", seller.of)
        assertEquals("son bien", seller.search)
        assertEquals("Son bien", seller.searchUpper)
        assertEquals("au propriétaire", seller.to)

        val buyer = MandateRules.words(MandateType.SEARCH, ListingType.SALE)
        assertEquals("Acheteur", buyer.role)
        assertEquals("l'acheteur", buyer.the)
        assertEquals("L'acheteur", buyer.theUpper)
        assertEquals("de l'acheteur", buyer.of)
        assertEquals("sa recherche", buyer.search)
        assertEquals("Sa recherche", buyer.searchUpper)
        assertEquals("à l'acheteur", buyer.to)

        // A rental names the owner and the renter.
        assertEquals("au propriétaire", MandateRules.words(MandateType.LISTING, ListingType.RENTAL).to)
        assertEquals("au locataire", MandateRules.words(MandateType.SEARCH, ListingType.RENTAL).to)
        assertEquals("Propriétaire", MandateRules.words(MandateType.LISTING, ListingType.RENTAL).role)
        assertEquals("Locataire", MandateRules.words(MandateType.SEARCH, ListingType.RENTAL).role)
    }

    @Test
    fun `AC1 - a listing mandate's party words name the proprietaire for a rental and a sale`() {
        listOf(ListingType.RENTAL, ListingType.SALE, null).forEach { type ->
            val words = MandateRules.words(MandateType.LISTING, type)
            assertEquals("le propriétaire", words.the)
            assertEquals("Le propriétaire", words.theUpper)
            assertEquals("du propriétaire", words.of)
            assertEquals("au propriétaire", words.to)
            assertEquals("Propriétaire", words.role)
            assertEquals("son bien", words.search)
            assertEquals("Son bien", words.searchUpper)
        }
    }

    @Test
    fun `AC2 - a rental search's party words name the locataire and a sale's the acheteur`() {
        val renter = MandateRules.words(MandateType.SEARCH, ListingType.RENTAL)
        assertEquals("le locataire", renter.the)
        assertEquals("Le locataire", renter.theUpper)
        assertEquals("du locataire", renter.of)
        assertEquals("au locataire", renter.to)
        assertEquals("Locataire", renter.role)
        assertEquals("sa recherche", renter.search)
        assertEquals("Sa recherche", renter.searchUpper)

        val buyer = MandateRules.words(MandateType.SEARCH, ListingType.SALE)
        assertEquals("Acheteur", buyer.role)
        assertEquals("l'acheteur", buyer.the)
        assertEquals("L'acheteur", buyer.theUpper)
        assertEquals("de l'acheteur", buyer.of)
        assertEquals("à l'acheteur", buyer.to)
    }

    @Test
    fun cancellation() {
        assertEquals("trouvé sans votre aide", MandateRules.cancellation(MandateCancellationCode.FOUND_INDEPENDENTLY))
        assertEquals("critères irréalistes", MandateRules.cancellation(MandateCancellationCode.UNREALISTIC_CRITERIA))
        assertEquals("autre raison", MandateRules.cancellation(MandateCancellationCode.UNKNOWN))
        assertEquals("autre raison", MandateRules.cancellation(null))
    }

    @Test
    fun requestedAt() {
        // The deadline isn't 7 days later: the date comes from the contract, never from the TTL
        val contract = Contract(
            signatureRequestedAt = date("2026-10-15T10:00:00Z"),
            signatureDeadline = date("2026-10-30T10:00:00Z"),
        )

        assertEquals(date("2026-10-15T10:00:00Z"), MandateRules.requestedAt(contract))
        assertNull(MandateRules.requestedAt(Contract(signatureDeadline = date("2026-10-22T10:00:00Z"))))
        assertNull(MandateRules.requestedAt(null))
    }

    @Test
    fun signatureTtlDays() {
        val contract = Contract(
            signatureRequestedAt = date("2026-10-15T10:00:00Z"),
            signatureDeadline = date("2026-10-22T10:00:00Z"),
        )

        assertEquals(7, MandateRules.signatureTtlDays(contract))
        assertEquals(3, MandateRules.signatureTtlDays(contract.copy(signatureDeadline = date("2026-10-18T10:00:00Z"))))
        assertNull(MandateRules.signatureTtlDays(contract.copy(signatureRequestedAt = null)))
        assertNull(MandateRules.signatureTtlDays(contract.copy(signatureDeadline = null)))
        assertNull(MandateRules.signatureTtlDays(null))
    }

    private fun date(iso: String): Date = Date.from(Instant.parse(iso))
}