package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_OFFER
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfferRulesTest {
    @Test
    fun `prefills a rental from the listing`() {
        val form = OfferRules.forListing(RENTAL)

        assertEquals(MandateLabels.formatNumber(300_000), form.rent)
        assertEquals("", form.price)
        assertEquals("3", form.advanceRent)
        assertEquals("2", form.securityDeposit)
        assertEquals("12", form.leaseTerm)
        assertEquals("", form.comment)
        assertEquals(emptyList(), form.documentIds)
    }

    @Test
    fun `a listing lease term of 24 pre-fills none`() {
        val form = OfferRules.forListing(RENTAL.copy(leaseTerm = 24))

        assertEquals("", form.leaseTerm)
    }

    @Test
    fun `a rental without advance nor deposit pre-fills zero`() {
        val form = OfferRules.forListing(RENTAL.copy(advanceRent = null, securityDeposit = null))

        assertEquals("0", form.advanceRent)
        assertEquals("0", form.securityDeposit)
    }

    @Test
    fun `prefills a sale`() {
        val form = OfferRules.forListing(SALE)

        assertEquals(MandateLabels.formatNumber(250_000_000), form.price)
        assertEquals("", form.rent)
        assertEquals("", form.advanceRent)
        assertEquals("", form.securityDeposit)
        assertEquals("", form.leaseTerm)
        assertEquals("", form.earnestMoney)
    }

    @Test
    fun `form of a rental offer`() {
        val form = OfferRules.forOffer(RENTAL_OFFER)

        assertEquals(MandateLabels.formatNumber(235_000), form.rent)
        assertEquals("3", form.advanceRent)
        assertEquals("2", form.securityDeposit)
        assertEquals("12", form.leaseTerm)
        assertEquals(RENTAL_OFFER.comment, form.comment)
        assertEquals(listOf(1L), form.documentIds)
        assertEquals(4L, form.version)
    }

    @Test
    fun `form of a sale offer`() {
        val form = OfferRules.forOffer(SALE_OFFER)

        assertEquals(MandateLabels.formatNumber(240_000_000), form.price)
        assertEquals(MandateLabels.formatNumber(5_000_000), form.earnestMoney)
        assertEquals(SALE_OFFER.comment, form.comment)
        assertEquals(3L, form.version)
    }

    @Test
    fun `errors - a zero rent`() {
        val errors = OfferRules.errors(
            OfferForm(rent = "0", advanceRent = "0", securityDeposit = "0", leaseTerm = "12"),
            RENTAL,
            eligibleIds = emptyList(),
        )

        assertEquals("Saisissez un loyer supérieur à 0.", errors["rent"])
    }

    @Test
    fun `errors - a zero price`() {
        val errors = OfferRules.errors(OfferForm(price = "0"), SALE, eligibleIds = emptyList())

        assertEquals("Saisissez un prix supérieur à 0.", errors["price"])
    }

    @Test
    fun `errors - a missing lease term`() {
        val errors = OfferRules.errors(
            OfferForm(rent = "300 000", advanceRent = "0", securityDeposit = "0", leaseTerm = ""),
            RENTAL,
            eligibleIds = emptyList(),
        )

        assertEquals("Indiquez la durée du bail.", errors["leaseTerm"])
    }

    @Test
    fun `errors - an advance over 24`() {
        val errors = OfferRules.errors(
            OfferForm(rent = "300 000", advanceRent = "25", securityDeposit = "0", leaseTerm = "12"),
            RENTAL,
            eligibleIds = emptyList(),
        )

        assertEquals("L'avance ne peut pas dépasser 24 mois.", errors["advanceRent"])
    }

    @Test
    fun `errors - a deposit over 24`() {
        val errors = OfferRules.errors(
            OfferForm(rent = "300 000", advanceRent = "0", securityDeposit = "25", leaseTerm = "12"),
            RENTAL,
            eligibleIds = emptyList(),
        )

        assertEquals("La caution ne peut pas dépasser 24 mois.", errors["securityDeposit"])
    }

    @Test
    fun `errors - a comment over 1000 characters`() {
        val errors = OfferRules.errors(
            OfferForm(rent = "300 000", advanceRent = "0", securityDeposit = "0", leaseTerm = "12", comment = "x".repeat(1001)),
            RENTAL,
            eligibleIds = emptyList(),
        )

        assertEquals("Le commentaire dépasse 1 000 caractères.", errors["comment"])
    }

    @Test
    fun `errors - a document outside the eligible ones`() {
        val form = OfferForm(
            rent = "300 000",
            advanceRent = "0",
            securityDeposit = "0",
            leaseTerm = "12",
            documentIds = listOf(1, 2),
        )

        val errors = OfferRules.errors(form, RENTAL, eligibleIds = listOf(1))

        assertEquals(
            "Retirez la carte nationale d'identité : les pièces d'identité ne sont jamais jointes.",
            errors["documentIds"],
        )
    }

    @Test
    fun `errors - a valid rental`() {
        val form = OfferForm(
            rent = "300 000",
            advanceRent = "3",
            securityDeposit = "2",
            leaseTerm = "12",
            comment = "Bon dossier.",
            documentIds = listOf(1),
        )

        assertTrue(OfferRules.errors(form, RENTAL, eligibleIds = listOf(1)).isEmpty())
    }

    @Test
    fun `createRequest carries the mandate and the match and no listing`() {
        val form = OfferForm(
            rent = "235 000",
            advanceRent = "3",
            securityDeposit = "2",
            leaseTerm = "12",
            comment = "  Le client propose 235 000 FCFA.  ",
            documentIds = listOf(1, 2),
        )

        val request = OfferRules.createRequest(204, 9008, form)

        assertEquals(204L, request.mandateId)
        assertEquals(9008L, request.matchId)
        assertEquals(235_000L, request.price)
        assertEquals(3, request.advanceRent)
        assertEquals(2, request.securityDeposit)
        assertEquals(12, request.leaseTerm)
        assertEquals("Le client propose 235 000 FCFA.", request.comment)
        assertEquals(listOf(1L, 2L), request.documentIds)
    }

    @Test
    fun `createRequest of a sale carries the earnest money`() {
        val form = OfferForm(price = "240 000 000", earnestMoney = "5 000 000")

        val request = OfferRules.createRequest(204, 9007, form)

        assertEquals(240_000_000L, request.price)
        assertEquals(5_000_000L, request.earnestMoney)
        assertEquals(null, request.advanceRent)
        assertEquals(null, request.leaseTerm)
    }

    @Test
    fun `updateRequest carries the version and no mandate nor match`() {
        val form = OfferForm(
            price = "240 000 000",
            earnestMoney = "5 000 000",
            comment = "Conditions revues.",
            documentIds = listOf(3),
            version = 7,
        )

        val request = OfferRules.updateRequest(form)

        assertEquals(
            UpdateOfferRequest(
                version = 7,
                price = 240_000_000,
                earnestMoney = 5_000_000,
                comment = "Conditions revues.",
                documentIds = listOf(3),
            ),
            request,
        )
    }

    @Test
    fun `eligible keeps only extracted non-identity documents`() {
        val documents = listOf(
            document(1, DocumentType.PAY_SLIP, DocumentStatus.EXTRACTED),
            document(2, DocumentType.PASSPORT, DocumentStatus.EXTRACTED),
            document(3, DocumentType.PROOF_OF_FUNDS, DocumentStatus.UPLOADED),
            document(4, DocumentType.BANK_PRE_APPROVAL, DocumentStatus.EXTRACTED),
            document(5, DocumentType.NATIONAL_ID, DocumentStatus.EXTRACTED),
            document(6, DocumentType.OTHER, DocumentStatus.FAILED),
        )

        assertEquals(listOf(1L, 4L), OfferRules.eligible(documents).map { it.id })
    }

    @Test
    fun `a draft reads Brouillon in neutral`() {
        assertEquals(MandateRules.Tag("Brouillon", "neutral"), OfferRules.tag(OfferStatus.DRAFT))
    }

    @Test
    fun `the sent states read the approved labels and tones`() {
        assertEquals(MandateRules.Tag("Attente client", "neutral"), OfferRules.tag(OfferStatus.AWAITING_BUYER))
        assertEquals(MandateRules.Tag("À transmettre", "warning"), OfferRules.tag(OfferStatus.BUYER_SIGNED))
        assertEquals(
            MandateRules.Tag("Refusée par votre client", "warning"),
            OfferRules.tag(OfferStatus.BUYER_REFUSED),
        )
        assertEquals(MandateRules.Tag("Retirée", "neutral"), OfferRules.tag(OfferStatus.WITHDRAWN))
        assertEquals(MandateRules.Tag("Expirée", "warning"), OfferRules.tag(OfferStatus.EXPIRED))
    }

    @Test
    fun `a draft, an awaiting and a signed offer are open, the others closed`() {
        assertTrue(OfferRules.open(OfferStatus.DRAFT))
        assertTrue(OfferRules.open(OfferStatus.AWAITING_BUYER))
        assertTrue(OfferRules.open(OfferStatus.BUYER_SIGNED))
        assertFalse(OfferRules.open(OfferStatus.BUYER_REFUSED))
        assertFalse(OfferRules.open(OfferStatus.WITHDRAWN))
        assertFalse(OfferRules.open(OfferStatus.EXPIRED))
    }

    @Test
    fun `the type reads Location or Vente`() {
        assertEquals("Location", OfferRules.typeLabel(ListingType.RENTAL))
        assertEquals("Vente", OfferRules.typeLabel(ListingType.SALE))
    }

    @Test
    fun `the price is full and monthly for a rental`() {
        assertEquals(
            FORMATTER.money(235_000) + " / mois",
            OfferRules.price(RENTAL_OFFER.price, FORMATTER),
        )
        assertEquals(
            FORMATTER.money(240_000_000),
            OfferRules.price(SALE_OFFER.price, FORMATTER),
        )
    }

    @Test
    fun `the document label is the shared one`() {
        assertEquals("Bulletin de paie", OfferRules.documentLabel(DocumentType.PAY_SLIP))
    }

    @Test
    fun `the server's field errors are worded as the form words them`() {
        assertEquals(mapOf("price" to OfferRules.PRICE_REQUIRED), OfferRules.serverError("price"))
        assertEquals(mapOf("rent" to OfferRules.RENT_REQUIRED), OfferRules.serverError("rent"))
        assertEquals(mapOf("leaseTerm" to OfferRules.LEASE_TERM_REQUIRED), OfferRules.serverError("leaseTerm"))
        assertEquals(mapOf("advanceRent" to OfferRules.ADVANCE_TOO_LONG), OfferRules.serverError("advanceRent"))
        assertEquals(mapOf("securityDeposit" to OfferRules.DEPOSIT_TOO_LONG), OfferRules.serverError("securityDeposit"))
        assertEquals(mapOf("comment" to OfferRules.COMMENT_TOO_LONG), OfferRules.serverError("comment"))
        assertEquals(mapOf("documentIds" to OfferRules.DOCUMENT_NOT_ELIGIBLE), OfferRules.serverError("documentIds"))
        assertTrue(OfferRules.serverError("matchId").isEmpty())
        assertTrue(OfferRules.serverError(null).isEmpty())
    }

    // #516: the handoff, the owner's answer and a competing offer closed by an acceptance.

    @Test
    fun `the handoff and the owner answer read the approved labels and tones`() {
        assertEquals(MandateRules.Tag("Chez l'agent du bien", "info"), OfferRules.tag(OfferStatus.WITH_AGENT))
        assertEquals(MandateRules.Tag("Chez le propriétaire", "info"), OfferRules.tag(OfferStatus.WITH_OWNER))
        assertEquals(MandateRules.Tag("Acceptée", "success"), OfferRules.tag(OfferStatus.OWNER_APPROVED))
        assertEquals(MandateRules.Tag("Refusée", "warning"), OfferRules.tag(OfferStatus.OWNER_REFUSED))
        assertEquals(MandateRules.Tag("Refusée", "neutral"), OfferRules.tag(OfferStatus.CLOSED_BY_ACCEPTANCE))
    }

    @Test
    fun `the owner's refusal is neutral on the listing side`() {
        assertEquals(MandateRules.Tag("Refusée", "neutral"), OfferRules.tag(OfferStatus.OWNER_REFUSED, forListing = true))
        assertEquals(
            MandateRules.Tag("Refusée", "neutral"),
            OfferRules.tag(OfferStatus.CLOSED_BY_ACCEPTANCE, forListing = true),
        )
    }

    // #520: the accepted offer closed at its price.

    @Test
    fun `a closed accepted offer reads Cloturee in neutral`() {
        assertEquals(
            MandateRules.Tag("Clôturée", "neutral"),
            OfferRules.tag(OfferStatus.OWNER_APPROVED, closed = true),
        )
        assertEquals(
            MandateRules.Tag("Clôturée", "neutral"),
            OfferRules.tag(OfferStatus.OWNER_APPROVED, closed = true, forListing = true),
        )
        assertEquals(
            MandateRules.Tag("Acceptée", "success"),
            OfferRules.tag(OfferStatus.OWNER_APPROVED),
        )
    }

    // #519: the accepted deal fell through.

    @Test
    fun `a fallen-through accepted offer reads Sans suite, warning on A and neutral on B`() {
        assertEquals(
            MandateRules.Tag("Sans suite", "warning"),
            OfferRules.tag(OfferStatus.OWNER_APPROVED, fallThrough = true),
        )
        assertEquals(
            MandateRules.Tag("Sans suite", "neutral"),
            OfferRules.tag(OfferStatus.OWNER_APPROVED, fallThrough = true, forListing = true),
        )
        assertEquals(
            MandateRules.Tag("Acceptée", "success"),
            OfferRules.tag(OfferStatus.OWNER_APPROVED),
        )
    }

    @Test
    fun `a fall-through reason reads its approved label, an unknown one Autre`() {
        assertEquals("Financement de l'acheteur refusé", OfferRules.fallThroughLabel(OfferFallThroughReason.FINANCING_DECLINED))
        assertEquals("Le client renonce", OfferRules.fallThroughLabel(OfferFallThroughReason.BUYER_WITHDRAWS))
        assertEquals("Le bien n'est plus disponible", OfferRules.fallThroughLabel(OfferFallThroughReason.PROPERTY_UNAVAILABLE))
        assertEquals("Autre", OfferRules.fallThroughLabel(OfferFallThroughReason.OTHER))
        assertEquals("Autre", OfferRules.fallThroughLabel(OfferFallThroughReason.UNKNOWN))
        assertEquals("Autre", OfferRules.fallThroughLabel(null))
    }

    @Test
    fun `the handoff states are open, the owner's answer and a closure are not`() {
        assertTrue(OfferRules.open(OfferStatus.WITH_AGENT))
        assertTrue(OfferRules.open(OfferStatus.WITH_OWNER))
        assertFalse(OfferRules.open(OfferStatus.OWNER_APPROVED))
        assertFalse(OfferRules.open(OfferStatus.OWNER_REFUSED))
        assertFalse(OfferRules.open(OfferStatus.CLOSED_BY_ACCEPTANCE))
    }

    @Test
    fun `a buyer-signed offer names the first failed handoff check`() {
        assertEquals(
            "search-mandate",
            OfferRules.forwardBlocked(MandateStatus.CLOSED, MandateStatus.APPROVED, ListingStatus.PUBLISHED),
        )
        assertEquals(
            "listing-mandate",
            OfferRules.forwardBlocked(MandateStatus.APPROVED, MandateStatus.CLOSED, ListingStatus.PUBLISHED),
        )
        assertEquals(
            "listing-unpublished",
            OfferRules.forwardBlocked(MandateStatus.APPROVED, MandateStatus.APPROVED, ListingStatus.RENTED),
        )
        assertEquals(
            "unknown",
            OfferRules.forwardBlocked(MandateStatus.APPROVED, MandateStatus.APPROVED, ListingStatus.PUBLISHED),
        )
        assertEquals(
            "unknown",
            OfferRules.forwardBlocked(MandateStatus.APPROVED, null, ListingStatus.PUBLISHED),
        )
    }

    @Test
    fun `a refusal reason reads its approved label, an unknown one Autre`() {
        assertEquals("Prix", OfferRules.reasonLabel(OfferRefusalReason.PRICE))
        assertEquals("Conditions", OfferRules.reasonLabel(OfferRefusalReason.TERMS))
        assertEquals("Bien indisponible", OfferRules.reasonLabel(OfferRefusalReason.PROPERTY_UNAVAILABLE))
        assertEquals("Autre", OfferRules.reasonLabel(OfferRefusalReason.OTHER))
        assertEquals("Autre", OfferRules.reasonLabel(OfferRefusalReason.UNKNOWN))
        assertEquals("Autre", OfferRules.reasonLabel(null))
    }

    private fun document(id: Long, type: DocumentType, status: DocumentStatus) = MandateDocument(
        id = id,
        type = type,
        status = status,
        fields = listOf(DocumentField("netSalary", "450000")),
    )
}
