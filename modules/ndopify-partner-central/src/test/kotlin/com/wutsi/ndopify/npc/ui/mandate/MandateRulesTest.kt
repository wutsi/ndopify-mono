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
        assertEquals("le bailleur", owner.the)
        assertEquals("Le bailleur", owner.theUpper)
        assertEquals("du bailleur", owner.of)
        assertEquals("son bien", owner.search)
        assertEquals("Son bien", owner.searchUpper)
        assertEquals("au bailleur", owner.to)

        val client = MandateRules.words(MandateType.SEARCH)
        assertEquals("le client", client.the)
        assertEquals("Le client", client.theUpper)
        assertEquals("du client", client.of)
        assertEquals("sa recherche", client.search)
        assertEquals("Sa recherche", client.searchUpper)
        assertEquals("au client", client.to)
    }

    @Test
    fun `a sale's customer is the seller or the buyer`() {
        val seller = MandateRules.words(MandateType.LISTING, ListingType.SALE)
        assertEquals("Vendeur", seller.role)
        assertEquals("le vendeur", seller.the)
        assertEquals("Le vendeur", seller.theUpper)
        assertEquals("du vendeur", seller.of)
        assertEquals("son bien", seller.search)
        assertEquals("Son bien", seller.searchUpper)
        assertEquals("au vendeur", seller.to)

        val buyer = MandateRules.words(MandateType.SEARCH, ListingType.SALE)
        assertEquals("Acheteur", buyer.role)
        assertEquals("l'acheteur", buyer.the)
        assertEquals("L'acheteur", buyer.theUpper)
        assertEquals("de l'acheteur", buyer.of)
        assertEquals("sa recherche", buyer.search)
        assertEquals("Sa recherche", buyer.searchUpper)
        assertEquals("à l'acheteur", buyer.to)

        // A rental keeps the landlord's and the client's words.
        assertEquals("au bailleur", MandateRules.words(MandateType.LISTING, ListingType.RENTAL).to)
        assertEquals("au client", MandateRules.words(MandateType.SEARCH, ListingType.RENTAL).to)
        assertEquals("Bailleur", MandateRules.words(MandateType.LISTING, ListingType.RENTAL).role)
        assertEquals("Client", MandateRules.words(MandateType.SEARCH, ListingType.RENTAL).role)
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