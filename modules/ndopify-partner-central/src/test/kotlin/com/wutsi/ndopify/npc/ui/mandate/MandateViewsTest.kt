package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.ContractRenewal
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.EarnedCommission
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.CONTRACT
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.NAMES
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.NOW
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateViewsTest {
    companion object {
        val CUSTOMER = Customer(
            id = 555,
            party = Party(id = 600, firstName = "Ray", lastName = "Sponsible", email = "ray@gmail.com"),
            whatsappNumber = "+237699123456",
        )

        val ACCEPTED = AssignmentSummary(
            id = 7,
            mandateId = 201,
            agentId = 20,
            status = AssignmentStatus.ACCEPTED,
            modifiedAt = date("2026-10-10T10:00:00Z"),
        )

        // Sent on 15 October (the contract's signatureRequestedAt), not edited since.
        val PENDING = MANDATE.copy(
            status = MandateStatus.PENDING_APPROVAL,
            contractId = "c-201",
            preferredContactPeriod = ContactPeriodType.MORNING,
            modifiedAt = date("2026-10-15T10:00:00Z"),
        )

        val APPROVED = PENDING.copy(status = MandateStatus.APPROVED, approvedAt = date("2026-10-20T10:00:00Z"))

        // An approved land purchase requiring two documents.
        val LAND_SALE = APPROVED.copy(
            listingType = ListingType.SALE,
            propertyType = PropertyType.LAND,
            titleDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
            price = Money(15_000_000, "XAF", PeriodicityType.NONE),
        )

        /** The accepted offer a closed mandate names (#520): both customers signed it. */
        val DEAL_OFFER = Offer(
            id = 8002,
            number = "OFF-2026-000042",
            status = com.wutsi.ndopify.offer.dto.OfferStatus.OWNER_APPROVED,
            price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
            closedAt = date("2026-12-22T10:00:00Z"),
            closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.DEAL_CLOSED,
            signatures = listOf(
                OfferSignature(
                    role = OfferSignatureRole.BUYER,
                    decision = OfferSignatureDecision.SIGNED,
                    decidedAt = date("2026-12-10T10:00:00Z"),
                ),
                OfferSignature(
                    role = OfferSignatureRole.OWNER,
                    decision = OfferSignatureDecision.SIGNED,
                    decidedAt = date("2026-12-13T10:00:00Z"),
                ),
            ),
        )

        fun date(iso: String): Date = Date.from(Instant.parse(iso))
    }

    private fun view(
        mandate: com.wutsi.ndopify.mandate.dto.Mandate,
        contract: com.wutsi.ndopify.contract.dto.Contract? = CONTRACT,
        customer: Customer? = CUSTOMER,
        accepted: AssignmentSummary? = ACCEPTED,
        now: Long = NOW,
        dealOffer: Offer? = null,
        dealOfferUnavailable: Boolean = false,
        coBrokerage: CoBrokerage? = null,
        listingPublished: Boolean = false,
        acceptedOffer: OfferSummary? = null,
    ) = MandateViews.of(
        mandate,
        contract,
        customer,
        accepted,
        NAMES,
        now,
        FORMATTER,
        dealOffer = dealOffer,
        dealOfferUnavailable = dealOfferUnavailable,
        coBrokerage = coBrokerage,
        listingPublished = listingPublished,
        acceptedOffer = acceptedOffer,
    )

    @Test
    fun `nationality of the tenant country`() {
        assertEquals(NationalityView("Cameroun", false), view(PENDING.copy(nationality = "CM", expat = false)).nationality)
    }

    @Test
    fun `nationality of an expat`() {
        assertEquals(NationalityView("France", true), view(PENDING.copy(nationality = "FR", expat = true)).nationality)
    }

    @Test
    fun `nationality not given`() {
        assertEquals(NationalityView(null, false), view(PENDING.copy(nationality = null)).nationality)
    }

    @Test
    fun `a sale's co-brokerage reads its share, amount and base`() {
        val view = view(
            PENDING.copy(listingType = ListingType.SALE),
            coBrokerage = CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")),
        )

        assertEquals("50 %", view.coBrokerage!!.parts.share)
        assertEquals(FORMATTER.compactMoney(6_250_000, "XAF"), view.coBrokerage!!.parts.amount)
        assertEquals(FORMATTER.compactMoney(250_000_000, "XAF"), view.coBrokerage!!.parts.base)
        assertTrue(view.coBrokerage!!.editable)
    }

    @Test
    fun `without an estimate the co-brokerage reads the share alone`() {
        val view = view(PENDING, coBrokerage = CoBrokerage(50))

        assertEquals("50 %", view.coBrokerage!!.parts.share)
        assertNull(view.coBrokerage!!.parts.amount)
        assertNull(view.coBrokerage!!.parts.base)
    }

    @Test
    fun `a closed mandate's co-brokerage is read-only`() {
        val view = view(
            MANDATE.copy(status = MandateStatus.CLOSED),
            coBrokerage = CoBrokerage(50),
        )

        assertFalse(view.coBrokerage!!.editable)
    }

    @Test
    fun `a published listing freezes the share`() {
        val view = view(
            APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE),
            coBrokerage = CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")),
            listingPublished = true,
        )

        assertFalse(view.coBrokerage!!.editable)
    }

    @Test
    fun `an unpublished listing keeps the share editable`() {
        val view = view(
            APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE),
            coBrokerage = CoBrokerage(50),
            listingPublished = false,
        )

        assertTrue(view.coBrokerage!!.editable)
    }

    @Test
    fun `no co-brokerage read leaves the section out`() {
        assertNull(view(PENDING).coBrokerage)
    }

    @Test
    fun assigned() {
        val view = view(MANDATE, contract = null)

        assertEquals(201L, view.id)
        assertEquals("Locataire · Maison", view.title)
        assertEquals(MandateRules.Tag("Assigné", "info"), view.tag)
        assertEquals("10 oct. 2026", view.acceptedAt)
        assertEquals(0, view.currentStep)
        assertEquals(
            listOf("ASSIGNED", "PENDING_APPROVAL", "APPROVED", "CLOSED"),
            view.steps.map { it.status },
        )
        assertEquals(listOf("Assigné", "En approbation", "Actif", "Clôturé"), view.steps.map { it.label })
        assertEquals(listOf("10 oct. 2026", null, null, null), view.steps.map { it.date })
        assertEquals(listOf(false, false, false, false), view.steps.map { it.done })
        assertEquals("Étape 1 sur 4 · Assigné, le 10 oct. 2026", view.stepSummary)
        assertTrue(view.editable)
        assertTrue(view.cancellable)
        assertNull(view.requestedAt)
        assertNull(view.signatureTtlDays) // No contract yet
    }

    @Test
    fun `pending approval`() {
        val view = view(PENDING)

        assertEquals(1, view.currentStep)
        assertEquals(listOf("10 oct. 2026", "15 oct. 2026", null, null), view.steps.map { it.date })
        assertEquals(listOf(true, false, false, false), view.steps.map { it.done })
        assertEquals("15 oct. 2026", view.requestedAt)
        assertEquals("22 oct. 2026", view.signatureDeadline)
        assertEquals(7, view.signatureTtlDays) // From the contract's dates
        assertFalse(view.deadlinePassed)
        assertTrue(view.editable)
        assertTrue(view.cancellable)
    }

    @Test
    fun `contract terms`() {
        val view = view(APPROVED, contract = CONTRACT.copy(durationMonths = 3))

        assertTrue(view.hasContract)
        assertEquals("3 mois", view.contractDuration)
    }

    @Test
    fun `contract terms - preview before the contract`() {
        val view = view(MANDATE, contract = null)

        assertFalse(view.hasContract)
        assertFalse(view.contractExpected)
        assertTrue(view.termsPreview)
        assertEquals("6 mois", view.contractDuration)
        assertEquals("8,33 % du loyer total sur la durée du bail signé", view.commission)
    }

    @Test
    fun `contract terms - a contract that cannot be read is not a preview`() {
        val view = view(PENDING, contract = null)

        assertFalse(view.hasContract)
        assertTrue(view.contractExpected)
        assertFalse(view.termsPreview)
        assertNull(view.contractDuration)
        assertNull(view.commission)
    }

    @Test
    fun `a sale contract shows its commission and its amount on the price`() {
        val view = view(
            MANDATE.copy(listingType = ListingType.SALE, price = Money(250_000_000, "XAF", PeriodicityType.NONE)),
            contract = CONTRACT.copy(durationMonths = 6, commissionRate = 7.0),
        )

        assertEquals("7 %\u00A0—\u00A0" + FORMATTER.compactMoney(17_500_000, "XAF"), view.commission)
        assertEquals("Estimée sur le prix du mandat ; le montant définitif dépend de la vente.", view.commissionHint)
    }

    @Test
    fun `a closed sale's commission is on its final price`() {
        val view = view(
            MANDATE.copy(
                listingType = ListingType.SALE,
                price = Money(250_000_000, "XAF", PeriodicityType.NONE),
                finalPrice = 200_000_000,
            ),
            contract = CONTRACT.copy(commissionRate = 5.0),
        )

        assertEquals("5 %\u00A0—\u00A0" + FORMATTER.compactMoney(10_000_000, "XAF"), view.commission)
        assertEquals("Calculée sur le prix de vente final.", view.commissionHint)
    }

    @Test
    fun `a rental contract shows its commission on the rent over the lease term`() {
        val view = view(
            MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = 12),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )

        // 8,33 % of 12 × 250 000 = 249 900 → 250 000
        assertEquals("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(250_000, "XAF"), view.commission)
        assertEquals(
            "Estimée sur 12\u00A0mois de loyer ; le montant définitif dépend du bail\u00A0signé.",
            view.commissionHint,
        )
    }

    @Test
    fun `AC1 - a rental's commission estimate reads a whole thousand`() {
        val view = view(
            MANDATE.copy(listingType = ListingType.RENTAL, price = Money(245_000, "XAF"), leaseTerm = 12),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )

        // 8,33 % of 12 × 245 000 = 244 902 → 245 000; the row reads 245K FCFA, not 244,9K FCFA
        assertEquals("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF"), view.commission)
        assertFalse(view.commission!!.contains("244,9"))
    }

    @Test
    fun `a closed rental's commission note is on the agreed rent`() {
        val view = view(
            MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = 12, finalPrice = 240_000),
            contract = CONTRACT.copy(commissionRate = 10.0),
        )

        // 10 % of 12 × 240 000
        assertEquals("10 %\u00A0—\u00A0" + FORMATTER.compactMoney(288_000, "XAF"), view.commission)
        assertEquals("Calculée sur 12\u00A0mois du loyer convenu.", view.commissionHint)
    }

    @Test
    fun `a rental without a lease term names what its commission applies to`() {
        val view = view(
            MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = null),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )

        assertEquals("8,33 % du loyer total sur la durée du bail signé", view.commission)
        assertNull(view.commissionHint)
    }

    @Test
    fun `a sale without a price names what its commission applies to`() {
        val view = view(
            MANDATE.copy(listingType = ListingType.SALE, price = Money(0, "XAF", PeriodicityType.NONE)),
            contract = CONTRACT.copy(commissionRate = 5.0),
        )

        assertEquals("5 % du prix de vente", view.commission)
        assertNull(view.commissionHint)
    }

    @Test
    fun `no rate, no commission row`() {
        val view = view(MANDATE.copy(listingType = ListingType.RENTAL), contract = CONTRACT.copy(commissionRate = null))

        assertNull(view.commission)
        assertNull(view.commissionHint)
    }

    @Test
    fun `AC1 - a closed rental's commission reads its recorded Commission and the deal's lease term`() {
        val view = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.RENTAL,
                price = Money(200_000, "XAF", PeriodicityType.MONTHLY),
                leaseTerm = 12,
                finalPrice = 300_000,
                earnedCommission = EarnedCommission(
                    rate = 8.33,
                    commission = Money(245_000, "XAF"),
                    base = Money(2_940_000, "XAF"),
                    leaseTerm = 12,
                ),
            ),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )

        // The record's 245 000, never 8,33 % of the mandate's own 200 000 x 12 (199 920 -> 200 000)
        assertEquals("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF"), view.commission)
        assertEquals("Calculée sur 12\u00A0mois du loyer convenu.", view.commissionHint)
    }

    @Test
    fun `AC1 - a closed sale's commission reads its recorded Commission on the final sale price`() {
        val view = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.SALE,
                price = Money(250_000_000, "XAF", PeriodicityType.NONE),
                earnedCommission = EarnedCommission(
                    rate = 5.0,
                    commission = Money(12_000_000, "XAF"),
                    base = Money(240_000_000, "XAF"),
                ),
            ),
            contract = CONTRACT.copy(commissionRate = 5.0),
        )

        assertEquals("5 %\u00A0—\u00A0" + FORMATTER.compactMoney(12_000_000, "XAF"), view.commission)
        assertEquals("Calculée sur le prix de vente final.", view.commissionHint)
    }

    @Test
    fun `AC1 - the recorded commission reads even when the contract cannot be loaded`() {
        val view = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.RENTAL,
                leaseTerm = 12,
                earnedCommission = EarnedCommission(
                    rate = 8.33,
                    commission = Money(245_000, "XAF"),
                    leaseTerm = 12,
                ),
            ),
            contract = null,
        )

        assertEquals("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF"), view.commission)
        assertEquals("Calculée sur 12\u00A0mois du loyer convenu.", view.commissionHint)
    }

    @Test
    fun `AC3 - a closed mandate with no record keeps its contract rate alone`() {
        val rental = view(
            APPROVED.copy(status = MandateStatus.CLOSED, listingType = ListingType.RENTAL),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )
        assertEquals("8,33 % du loyer total sur la durée du bail signé", rental.commission)
        assertNull(rental.commissionHint)

        val sale = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.SALE,
                price = Money(250_000_000, "XAF", PeriodicityType.NONE),
            ),
            contract = CONTRACT.copy(commissionRate = 5.0),
        )
        assertEquals("5 % du prix de vente", sale.commission)
        assertNull(sale.commissionHint)
    }

    @Test
    fun `AC3 - a closed mandate whose contract states no rate has no commission row`() {
        val view = view(
            APPROVED.copy(status = MandateStatus.CLOSED, listingType = ListingType.RENTAL),
            contract = CONTRACT.copy(commissionRate = null),
        )

        assertNull(view.commission)
        assertNull(view.commissionHint)
    }

    @Test
    fun `pending approval - deadline passed`() {
        val view = view(PENDING, now = date("2026-10-23T10:00:00Z").time)

        assertTrue(view.deadlinePassed)
        assertEquals("22 oct. 2026", view.signatureDeadline)
    }

    @Test
    fun approved() {
        val view = view(APPROVED)

        assertEquals(2, view.currentStep)
        assertEquals("20 oct. 2026", view.approvedAt)
        assertEquals("28 mars 2027", view.validUntil)
        assertEquals(listOf(true, true, false, false), view.steps.map { it.done })
        assertEquals("Étape 3 sur 4 · Actif, le 20 oct. 2026", view.stepSummary)
        assertFalse(view.editable)
        assertTrue(view.cancellable)
    }

    @Test
    fun closed() {
        val view = view(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))

        assertEquals(3, view.currentStep)
        assertEquals(listOf(true, true, true, true), view.steps.map { it.done })
        assertEquals("Clôturé", view.steps.last().label)
        assertEquals("01 nov. 2026", view.closedAt)
        assertNull(view.mainOffer)
        assertFalse(view.editable)
        assertFalse(view.cancellable)
    }

    @Test
    fun `AC2 - a closed mandate names its deal offer line`() {
        val view = view(
            APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8002),
            dealOffer = DEAL_OFFER,
        )

        assertEquals(
            MainOfferView(
                number = "OFF-2026-000042",
                href = "/offers/8002?back=/mandates/201",
                tag = MandateRules.Tag("Clôturée", "success"),
                price = "235K\u00A0FCFA / mois",
                date = "clôturée le 22 déc. 2026",
            ),
            view.mainOffer,
        )
        assertFalse(view.dealOfferUnavailable)
    }

    @Test
    fun `AC2 - a closed listing mandate links its received offer page`() {
        val view = view(
            APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED, dealOfferId = 8002),
            dealOffer = DEAL_OFFER,
        )

        assertEquals("/offers/8002?back=/mandates/201", view.mainOffer?.href)
    }

    @Test
    fun `AC4 - a legacy close has no main offer`() {
        val view = view(APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = null))

        assertNull(view.mainOffer)
        assertFalse(view.dealOfferUnavailable)
    }

    @Test
    fun `AC4 - a failed deal offer read has no main offer and marks it unavailable`() {
        val view = view(
            APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8002),
            dealOfferUnavailable = true,
        )

        assertTrue(view.dealOfferUnavailable)
        assertNull(view.mainOffer)
    }

    @Test
    fun `AC5 - a deal offer only shows on a closed mandate`() {
        val view = view(APPROVED, dealOffer = DEAL_OFFER)

        assertNull(view.mainOffer)
        assertFalse(view.dealOfferUnavailable)
    }

    @Test
    fun `AC2 - a closed sale shows its deal offer without a month`() {
        val view = view(
            APPROVED.copy(status = MandateStatus.CLOSED, listingType = ListingType.SALE, dealOfferId = 8002),
            dealOffer = DEAL_OFFER.copy(price = Money(235_000_000, "XAF", PeriodicityType.NONE)),
        )

        assertTrue(view.sale)
        assertEquals("235M\u00A0FCFA", view.mainOffer?.price)
    }

    @Test
    fun `an unknown listing type reads as a rental`() {
        assertFalse(view(MANDATE.copy(listingType = ListingType.UNKNOWN)).sale)
    }

    @Test
    fun `closed - the last step is not cancelled`() {
        assertTrue(view(APPROVED.copy(status = MandateStatus.CLOSED)).steps.none { it.cancelled })
    }

    @Test
    fun `AC1 - an under-offer search mandate shows its accepted offer line`() {
        val view = view(
            APPROVED.copy(status = MandateStatus.UNDER_OFFER),
            acceptedOffer = acceptedOffer(),
        )

        assertEquals(
            MainOfferView(
                number = "OFF-2026-000042",
                href = "/offers/8010?back=/mandates/201%23matches-title",
                tag = MandateRules.Tag("Acceptée", "success"),
                price = "235K\u00A0FCFA / mois",
                date = "accord du propriétaire le 11 déc. 2026",
            ),
            view.mainOffer,
        )
    }

    @Test
    fun `AC1 - an under-offer listing mandate links its received offer page`() {
        val view = view(
            APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER),
            acceptedOffer = acceptedOffer(),
        )

        assertEquals(
            "/offers/8010?back=/mandates/201%23proposals-title",
            view.mainOffer?.href,
        )
    }

    @Test
    fun `AC4 - an under-offer mandate without an accepted offer has no main offer`() {
        val view = view(APPROVED.copy(status = MandateStatus.UNDER_OFFER), acceptedOffer = null)

        assertNull(view.mainOffer)
    }

    @Test
    fun cancelled() {
        // Cancelled before its approval: the steps it skipped aren't done.
        val view = view(
            PENDING.copy(
                status = MandateStatus.CANCELLED,
                closedAt = date("2026-10-19T10:00:00Z"),
                cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
                cancellationReason = "Il reste chez lui",
            ),
        )

        assertEquals(3, view.currentStep)
        assertEquals("Annulé", view.steps.last().label)
        assertEquals(listOf(true, true, false, true), view.steps.map { it.done })
        assertEquals(listOf(false, false, false, true), view.steps.map { it.cancelled })
        assertEquals("Étape 4 sur 4 · Annulé, le 19 oct. 2026", view.stepSummary)
        assertEquals("changement de projet", view.cancellation)
        assertEquals("Il reste chez lui", view.cancellationReason)
        assertFalse(view.cancellable)
    }

    @Test
    fun contact() {
        val contact = view(PENDING).contact!!

        assertEquals("Ray Sponsible", contact.name)
        assertEquals("ray@gmail.com", contact.email)
        assertEquals("+237 6 99 12 34 56", contact.whatsappDisplay)
        assertEquals("237699123456", contact.whatsappDigits)
        assertEquals("+237699123456", contact.whatsapp)
        assertEquals("le matin", contact.period)
    }

    @Test
    fun `contact - foreign number shown as is`() {
        val contact = view(MANDATE, customer = CUSTOMER.copy(whatsappNumber = "+15145550000")).contact!!

        assertEquals("+15145550000", contact.whatsappDisplay)
        assertNull(contact.period)
    }

    @Test
    fun `contact unavailable`() {
        assertNull(view(MANDATE, customer = null).contact)
    }

    @Test
    fun `no accepted assignment`() {
        val view = view(MANDATE, accepted = null)

        assertNull(view.acceptedAt)
        assertEquals("Étape 1 sur 4 · Assigné", view.stepSummary)
    }

    @Test
    fun `contract unavailable`() {
        val view = view(APPROVED, contract = null)

        assertNull(view.requestedAt)
        assertNull(view.signatureDeadline)
        assertNull(view.validUntil)
        assertEquals("20 oct. 2026", view.approvedAt)
    }

    @Test
    fun wording() {
        val renter = view(MANDATE)
        assertEquals("le locataire", renter.words.the)
        assertFalse(renter.owner)

        val owner = view(MANDATE.copy(mandateType = MandateType.LISTING))
        assertEquals("Le propriétaire", owner.words.theUpper)
        assertTrue(owner.owner)
        assertEquals("Propriétaire · Maison", owner.title)
    }

    @Test
    fun `a sale search's page words the buyer`() {
        val view = view(MANDATE.copy(listingType = ListingType.SALE, price = Money(15_000_000, "XAF", PeriodicityType.NONE)))

        assertTrue(view.sale)
        assertEquals("Acheteur · Maison", view.title)
        assertEquals("Acheteur", view.words.role)
        assertEquals(ReviewRowView("Budget", "15M\u00a0FCFA", multiline = true), view.keyCriteria[1])
        assertEquals(ReviewRowView("Achat prévu", "Dans 1 à 3\u00a0mois", multiline = true), view.keyCriteria[2])
    }

    @Test
    fun `a sale listing's page words the owner`() {
        val view = view(
            MANDATE.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.SALE,
                price = Money(45_000_000, "XAF", PeriodicityType.NONE),
            ),
        )

        assertTrue(view.sale)
        assertEquals("Propriétaire · Maison", view.title)
        assertEquals("Propriétaire", view.words.role)
        assertEquals(ReviewRowView("Prix", "45M\u00a0FCFA", multiline = true), view.keyCriteria[1])
        assertEquals(ReviewRowView("Disponibilité", "Dans 1 à 3\u00a0mois", multiline = true), view.keyCriteria[2])
    }

    @Test
    fun criteria() {
        val view = view(MANDATE.copy(waterWell = true))

        assertEquals(
            listOf(
                ReviewRowView("Secteurs", "Bonapriso, Akwa — Douala", multiline = true),
                ReviewRowView("Budget", "250K\u00a0FCFA / mois", multiline = true),
                ReviewRowView("Emménagement", "Dans 1 à 3\u00a0mois", multiline = true),
                ReviewRowView("Type de bien", "Maison, 3 chambres", multiline = true),
                ReviewRowView("Autres précisions", "Près d'une école", multiline = true),
            ),
            view.keyCriteria,
        )
        assertEquals(
            listOf(ReviewRowView("Catégorie", "Résidentiel", multiline = true), ReviewRowView("Meublé", "Indifférent", multiline = true), ReviewRowView("Parking", "Indifférent", multiline = true), ReviewRowView("Accès à l'eau", "Forage", multiline = true)),
            view.moreCriteria,
        )
    }

    @Test
    fun `criteria - a rental's lease term stays visible, after the date`() {
        val view = view(MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = 12))

        assertEquals(ReviewRowView("Durée du bail", "12 mois", multiline = true), view.keyCriteria[3])
        assertEquals(ReviewRowView("Type de bien", "Maison, 3 chambres", multiline = true), view.keyCriteria[4])
        assertTrue(view.moreCriteria.none { it.label == "Durée du bail" })
    }

    @Test
    fun `criteria - one room, no comments`() {
        val view = view(MANDATE.copy(rooms = "1", comments = null))

        assertEquals(ReviewRowView("Type de bien", "Maison, 1 chambre", multiline = true), view.keyCriteria.last())
    }

    @Test
    fun `a land purchase keeps the documents visible and shows the note`() {
        val view = view(LAND_SALE)

        assertTrue(view.titleDocumentsRequired)
        assertTrue(view.keyCriteria.contains(ReviewRowView("Documents exigés", "Titre foncier · Plan de bornage", multiline = true)))
        assertFalse(view.moreCriteria.any { it.label == "Documents exigés" })
    }

    @Test
    fun `a land purchase without documents shows the row, not the note`() {
        val view = view(LAND_SALE.copy(titleDocuments = emptyList()))

        assertFalse(view.titleDocumentsRequired)
        assertTrue(view.keyCriteria.contains(ReviewRowView("Documents exigés", "Aucun document exigé", multiline = true)))
    }

    @Test
    fun `a rental has no documents row nor note`() {
        val view = view(MANDATE)

        assertFalse(view.titleDocumentsRequired)
        assertFalse((view.keyCriteria + view.moreCriteria).any { it.label == "Documents exigés" })
    }

    @Test
    fun `a non-land sale shows its documents and the note`() {
        val view = view(
            APPROVED.copy(
                listingType = ListingType.SALE,
                propertyType = PropertyType.HOUSE,
                titleDocuments = listOf(TitleDocumentType.LAND_TITLE),
            ),
        )

        assertTrue(view.titleDocumentsRequired)
        assertTrue(view.keyCriteria.contains(ReviewRowView("Documents exigés", "Titre foncier", multiline = true)))
    }

    @Test
    fun `a seller's land mandate has no documents exigés row nor note`() {
        val view = view(
            MANDATE.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.SALE,
                propertyType = PropertyType.LAND,
                ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE),
            ),
        )

        assertFalse(view.titleDocumentsRequired)
        assertFalse((view.keyCriteria + view.moreCriteria).any { it.label == "Documents exigés" })
    }

    @Test
    fun `AC5 - a signed contract with auto-renewal on is active with its end date`() {
        val view = view(APPROVED, CONTRACT.copy(autoRenewal = true, validUntil = date("2027-03-28T10:00:00Z")))
        assertTrue(view.renewalActive)
        assertFalse(view.renewalEnded)
        assertNull(view.renewalHistory)
        assertEquals(FORMATTER.date(date("2027-03-28T10:00:00Z")), view.validUntil)
    }

    @Test
    fun `AC5 - auto-renewal off reads Disabled`() {
        val view = view(APPROVED, CONTRACT.copy(autoRenewal = false))
        assertFalse(view.renewalActive)
        assertFalse(view.renewalEnded)
    }

    @Test
    fun `AC5 - a renewed contract lists its history oldest first`() {
        val contract = CONTRACT.copy(
            autoRenewal = true,
            renewalHistory = listOf(
                ContractRenewal(date("2026-05-29T10:00:00Z"), date("2026-11-29T10:00:00Z")),
                ContractRenewal(date("2026-11-29T10:00:00Z"), date("2027-05-29T10:00:00Z")),
            ),
        )
        val view = view(APPROVED, contract)
        assertEquals(
            "Renouvelé le ${FORMATTER.date(date("2026-05-29T10:00:00Z"))} jusqu'au " +
                "${FORMATTER.date(date("2026-11-29T10:00:00Z"))}\n" +
                "Renouvelé le ${FORMATTER.date(date("2026-11-29T10:00:00Z"))} jusqu'au " +
                "${FORMATTER.date(date("2027-05-29T10:00:00Z"))}",
            view.renewalHistory,
        )
    }

    @Test
    fun `AC5 - a closed or cancelled mandate shows renewal off and ended`() {
        val signedContract = CONTRACT.copy(
            signedAt = date("2026-10-20T10:00:00Z"),
            autoRenewal = true,
            renewalEnded = true,
        )
        val closed = APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-12-22T10:00:00Z"))
        val view = view(closed, signedContract)
        assertFalse(view.renewalActive)
        assertTrue(view.renewalEnded)

        val cancelled = APPROVED.copy(status = MandateStatus.CANCELLED, closedAt = date("2026-12-22T10:00:00Z"))
        val cancelledView = view(cancelled, signedContract.copy(renewalEnded = true))
        assertFalse(cancelledView.renewalActive)
        assertTrue(cancelledView.renewalEnded)
    }

    @Test
    fun `AC5 - a closed or cancelled mandate without a signed contract shows no ended note`() {
        val attested = MANDATE.copy(
            status = MandateStatus.CANCELLED,
            approvedAt = date("2026-10-20T10:00:00Z"),
            closedAt = date("2026-12-22T10:00:00Z"),
        )
        val attestedView = view(attested, contract = null)
        assertFalse(attestedView.renewalActive)
        assertFalse(attestedView.renewalEnded)

        val closed = APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-12-22T10:00:00Z"))
        val unsignedView = view(closed, CONTRACT.copy(autoRenewal = true))
        assertFalse(unsignedView.renewalEnded)
    }

    @Test
    fun `AC5 - a preview before any contract is off`() {
        val view = view(MANDATE, contract = null)
        assertFalse(view.renewalActive)
        assertFalse(view.renewalEnded)
        assertNull(view.renewalHistory)
    }

    private fun onboarded(status: MandateStatus, closedAt: Date? = null) = APPROVED.copy(
        contractId = null,
        status = status,
        closedAt = closedAt,
    )

    @Test
    fun `AC1 - a closed Chat-onboarded mandate skips Assignment and Approval`() {
        val view = view(onboarded(MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")), contract = null, accepted = null)

        assertEquals(3, view.currentStep)
        assertEquals(listOf(true, true, false, false), view.steps.map { it.skipped })
        assertEquals(listOf(false, false, true, true), view.steps.map { it.done })
        assertEquals(listOf(null, null, "20 oct. 2026", "01 nov. 2026"), view.steps.map { it.date })
        assertEquals("Étape 4 sur 4 · Clôturé, le 01 nov. 2026", view.stepSummary)
    }

    @Test
    fun `AC2 - a cancelled Chat-onboarded mandate skips Assignment and Approval`() {
        val view = view(
            onboarded(MandateStatus.CANCELLED, closedAt = date("2026-10-19T10:00:00Z")).copy(
                cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
            ),
            contract = null,
            accepted = null,
        )

        assertEquals(3, view.currentStep)
        assertEquals(listOf(true, true, false, false), view.steps.map { it.skipped })
        assertEquals(listOf(false, false, true, true), view.steps.map { it.done })
        assertEquals(listOf(false, false, false, true), view.steps.map { it.cancelled })
        assertEquals("Annulé", view.steps.last().label)
        assertEquals("Étape 4 sur 4 · Annulé, le 19 oct. 2026", view.stepSummary)
    }

    @Test
    fun `AC3 - an active Chat-onboarded mandate skips Assignment and Approval`() {
        listOf(
            MandateStatus.APPROVED to "Étape 3 sur 4 · Actif, le 20 oct. 2026",
            MandateStatus.UNDER_OFFER to "Étape 3 sur 4 · Sous offre, le 20 oct. 2026",
        ).forEach { (status, summary) ->
            val view = view(onboarded(status), contract = null, accepted = null)

            assertEquals(2, view.currentStep)
            assertEquals(listOf(true, true, false, false), view.steps.map { it.skipped })
            assertEquals(listOf(false, false, false, false), view.steps.map { it.done })
            assertEquals(listOf(null, null, "20 oct. 2026", null), view.steps.map { it.date })
            assertEquals(summary, view.stepSummary)
        }
    }

    @Test
    fun `AC6 - a mandate approved through its contract never skips a step`() {
        listOf(
            view(MANDATE, contract = null),
            view(PENDING),
            view(APPROVED),
            view(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z"))),
            view(
                PENDING.copy(
                    status = MandateStatus.CANCELLED,
                    closedAt = date("2026-10-19T10:00:00Z"),
                    cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
                ),
            ),
        ).forEach { view ->
            assertTrue(view.steps.none { it.skipped })
        }
    }

    @Test
    fun `AC7 - a failed contract or assignment read never skips a step`() {
        val closed = APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z"))

        val contractFailed = view(closed, contract = null)
        assertEquals(listOf(false, false, false, false), contractFailed.steps.map { it.skipped })
        assertEquals(listOf(true, false, true, true), contractFailed.steps.map { it.done })

        val assignmentFailed = view(closed, accepted = null)
        assertEquals(listOf(false, false, false, false), assignmentFailed.steps.map { it.skipped })
        assertEquals(listOf(false, true, true, true), assignmentFailed.steps.map { it.done })

        val bothFailed = view(closed, contract = null, accepted = null)
        assertEquals(listOf(false, false, false, false), bothFailed.steps.map { it.skipped })
        assertEquals(listOf(false, false, true, true), bothFailed.steps.map { it.done })
    }

    private fun acceptedOffer() = OfferSummary(
        id = 8010,
        number = "OFF-2026-000042",
        mandateId = 201,
        matchId = 9001,
        listingId = 501,
        status = OfferStatus.OWNER_APPROVED,
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        createdAt = date("2026-12-10T09:14:00Z"),
        modifiedAt = date("2026-12-10T09:14:00Z"),
        ownerDecidedAt = date("2026-12-11T10:00:00Z"),
    )

    @Test
    fun `AC1 - a signed auto-renewal contract before its end date is stoppable`() {
        val view = view(APPROVED, CONTRACT.copy(autoRenewal = true, validUntil = date("2027-03-28T10:00:00Z")))
        assertTrue(view.renewalStoppable)
    }

    @Test
    fun `AC3 - an off, ended or past contract is not stoppable`() {
        assertFalse(
            view(APPROVED, CONTRACT.copy(autoRenewal = false, validUntil = date("2027-03-28T10:00:00Z"))).renewalStoppable,
        )
        assertFalse(
            view(
                APPROVED,
                CONTRACT.copy(autoRenewal = true, renewalEnded = true, validUntil = date("2027-03-28T10:00:00Z")),
            ).renewalStoppable,
        )
        assertFalse(
            view(APPROVED, CONTRACT.copy(autoRenewal = true, validUntil = date("2026-10-01T10:00:00Z"))).renewalStoppable,
        )
        assertFalse(
            view(
                APPROVED.copy(status = MandateStatus.CLOSED),
                CONTRACT.copy(autoRenewal = true, renewalEnded = true, validUntil = date("2027-03-28T10:00:00Z")),
            ).renewalStoppable,
        )
        assertFalse(view(MANDATE, contract = null).renewalStoppable)
    }
}
