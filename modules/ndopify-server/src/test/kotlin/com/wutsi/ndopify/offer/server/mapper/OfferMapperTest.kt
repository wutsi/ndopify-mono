package com.wutsi.ndopify.offer.server.mapper

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.mapper.MandateDocumentMapper
import com.wutsi.ndopify.mandate.server.service.document.DocumentDataCodec
import com.wutsi.ndopify.mandate.server.service.document.LandTitle
import com.wutsi.ndopify.mandate.server.service.document.PaySlipData
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.util.jpa.JsonHelper
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Maps an offer and the mandate documents it announces; never a page, a path nor a URL. */
class OfferMapperTest {
    private val codec = DocumentDataCodec(JsonHelper(JsonMapper.builder().build()))
    private val clock = mock<Clock>()
    private val mapper = OfferMapper(MandateDocumentMapper(codec), clock)

    private val mandate = MandateEntity(id = 1L)
    private val match = MatchEntity(id = 2L)
    private val listing = ListingEntity(id = 3L, listingType = ListingType.RENTAL)

    private val landTitle = MandateDocumentEntity(
        id = 1002L,
        mandateId = 1L,
        type = DocumentType.LAND_TITLE,
        title = "Titre foncier",
        data = codec.write(
            LandTitle(
                detectedType = "LAND_TITLE",
                titleNumber = "TF-001",
                owners = listOf("Synthetic Owner"),
                valid = true,
                confidence = 0.9,
            )
        ),
        dataVersion = 1,
        issuedAt = LocalDate.of(2026, 2, 1),
    )

    private val paySlip = MandateDocumentEntity(
        id = 1001L,
        mandateId = 1L,
        type = DocumentType.PAY_SLIP,
        title = "Bulletin de paie",
        data = codec.write(
            PaySlipData(
                detectedType = "PAY_SLIP",
                employerName = "Synthetic Corp",
                employeeName = "Synthetic Person",
                payMonth = "2026-08",
                grossSalary = BigDecimal("500000"),
                netSalary = BigDecimal("400000"),
                currency = "XAF",
                valid = true,
                confidence = 0.9,
            )
        ),
        dataVersion = 1,
        issuedAt = LocalDate.of(2026, 8, 1),
    )

    private fun entity() = OfferEntity(
        id = 4L,
        mandate = mandate,
        match = match,
        listing = listing,
        number = "OFF-2026-000001",
        status = OfferStatus.DRAFT,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        advanceRent = 1,
        securityDeposit = 2,
        leaseTerm = 6,
        comment = "Bel appartement",
        documentIds = listOf(1001L, 1002L),
        createdAt = Date(1000),
        modifiedAt = Date(2000),
        version = 3,
    )

    @Test
    fun `toOffer maps the terms and the money`() {
        val offer = mapper.toOffer(entity(), listOf(landTitle, paySlip).map(mapper::toOfferDocument), withDocumentIds = true)

        assertEquals(4, offer.id)
        assertEquals("OFF-2026-000001", offer.number)
        assertEquals(1, offer.mandateId)
        assertEquals(2, offer.matchId)
        assertEquals(3, offer.listingId)
        assertEquals(OfferStatus.DRAFT, offer.status)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(Money(amount = 150000, currency = "XAF", periodicity = PeriodicityType.MONTHLY), offer.price)
        assertEquals(1, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertEquals(6, offer.leaseTerm)
        assertNull(offer.earnestMoney)
        assertEquals("Bel appartement", offer.comment)
        assertEquals(3, offer.version)
        assertEquals(Date(1000), offer.createdAt)
        assertEquals(Date(2000), offer.modifiedAt)
    }

    @Test
    fun `toOffer maps the parties on the offer`() {
        val offer = mapper.toOffer(
            entity(),
            emptyList(),
            withDocumentIds = true,
            sellerName = "Synthetic Owner",
            sellerAgentId = 30,
            buyerAgentId = 20,
        )

        assertEquals("Synthetic Owner", offer.sellerName)
        assertEquals(30, offer.sellerAgentId)
        assertEquals(20, offer.buyerAgentId)
    }

    @Test
    fun `toOffer puts the earnest money in NONE`() {
        val sale = entity().copy(
            listing = ListingEntity(id = 3L, listingType = ListingType.SALE),
            price = 50000000,
            pricePeriodicityType = PeriodicityType.NONE,
            advanceRent = null,
            securityDeposit = null,
            leaseTerm = null,
            earnestMoney = 5000000,
        )

        val offer = mapper.toOffer(sale, emptyList(), withDocumentIds = true)

        assertEquals(ListingType.SALE, offer.listingType)
        assertEquals(PeriodicityType.NONE, offer.price.periodicity)
        assertEquals(Money(amount = 5000000, currency = "XAF", periodicity = PeriodicityType.NONE), offer.earnestMoney)
    }

    @Test
    fun `toOffer maps the announced documents in their order`() {
        val offer = mapper.toOffer(entity(), listOf(landTitle, paySlip).map(mapper::toOfferDocument), withDocumentIds = true)

        assertEquals(listOf(DocumentType.LAND_TITLE, DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertEquals("Titre foncier", offer.documents[0].title)
        assertEquals(LocalDate.of(2026, 2, 1), offer.documents[0].issuedAt)
        assertEquals("TF-001", offer.documents[0].fields.first { it.key == "titleNumber" }.value)
        assertEquals("Synthetic Corp", offer.documents[1].fields.first { it.key == "employerName" }.value)
        assertEquals("500000", offer.documents[1].fields.first { it.key == "grossSalary" }.value)
        assertEquals(listOf(1001L, 1002L), offer.documentIds)
    }

    @Test
    fun `toOffer hides the document ids without the edit right`() {
        val offer = mapper.toOffer(entity(), listOf(landTitle, paySlip).map(mapper::toOfferDocument), withDocumentIds = false)

        assertTrue(offer.documentIds.isEmpty())
        assertEquals(2, offer.documents.size)
    }

    @Test
    fun `documents never carry a page, a path or a URL`() {
        val offer = mapper.toOffer(entity(), listOf(landTitle, paySlip).map(mapper::toOfferDocument), withDocumentIds = true)
        val forbidden = setOf("path", "pages", "url", "data")

        offer.documents.flatMap { it.fields }.forEach { field ->
            assertFalse(forbidden.contains(field.key), field.key)
        }
    }

    @Test
    fun `toOffer maps the send, the closings and the buyer's name`() {
        val sent = entity().copy(
            status = OfferStatus.WITHDRAWN,
            sentAt = Date(3000),
            deadline = Date(4000),
            ownerDeadline = Date(4500),
            withdrawnAt = Date(5000),
            expiredAt = Date(6000),
            linkId = "5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c",
            contentHash = "a".repeat(64),
        )

        val offer = mapper.toOffer(sent, emptyList(), withDocumentIds = false, customerName = "Synthetic Customer")

        assertEquals("Synthetic Customer", offer.customerName)
        assertEquals(Date(3000), offer.sentAt)
        assertEquals(Date(4000), offer.deadline)
        assertEquals(Date(4500), offer.ownerDeadline)
        assertEquals(Date(5000), offer.withdrawnAt)
        assertEquals(Date(6000), offer.expiredAt)
        assertNull(offer.contentHash) // Only the buyer's read carries it
        assertTrue(offer.signatures.isEmpty())
    }

    @Test
    fun `a late offer reads EXPIRED in the page and the thread`() {
        doReturn(5000L).whenever(clock).millis()
        val late = entity().copy(status = OfferStatus.AWAITING_BUYER, deadline = Date(4000))

        assertEquals(OfferStatus.EXPIRED, mapper.toOffer(late, emptyList(), withDocumentIds = true).status)
        assertEquals(OfferStatus.EXPIRED, mapper.toSummary(late).status)
    }

    @Test
    fun `an offer before its deadline, or answered, keeps its status`() {
        doReturn(5000L).whenever(clock).millis()
        val awaiting = entity().copy(status = OfferStatus.AWAITING_BUYER, deadline = Date(6000))
        val signed = entity().copy(status = OfferStatus.BUYER_SIGNED, deadline = Date(4000))

        assertEquals(OfferStatus.AWAITING_BUYER, mapper.toSummary(awaiting).status)
        assertEquals(OfferStatus.BUYER_SIGNED, mapper.toSummary(signed).status)
    }

    @Test
    fun `toSummary maps the thread row`() {
        val summary = mapper.toSummary(entity())

        assertEquals(4, summary.id)
        assertEquals("OFF-2026-000001", summary.number)
        assertEquals(1, summary.mandateId)
        assertEquals(2, summary.matchId)
        assertEquals(3, summary.listingId)
        assertEquals(OfferStatus.DRAFT, summary.status)
        assertEquals(ListingType.RENTAL, summary.listingType)
        assertEquals(Money(amount = 150000, currency = "XAF", periodicity = PeriodicityType.MONTHLY), summary.price)
        assertNull(summary.deadline)
        assertEquals(Date(4000), mapper.toSummary(entity().copy(deadline = Date(4000))).deadline)
        assertNull(summary.ownerDeadline)
        assertEquals(Date(4500), mapper.toSummary(entity().copy(ownerDeadline = Date(4500))).ownerDeadline)
        assertEquals(Date(1000), summary.createdAt)
        assertEquals(Date(2000), summary.modifiedAt)
    }

    @Test
    fun `toSignature gives a signature its public proof, never its evidence`() {
        val signature = mapper.toSignature(answer(OfferSignatureDecision.SIGNED), "https://sign.ndopify.com/")

        assertEquals(OfferSignatureRole.BUYER, signature.role)
        assertEquals(OfferSignatureDecision.SIGNED, signature.decision)
        assertEquals("Synthetic Customer", signature.legalName)
        assertEquals(Date(7000), signature.decidedAt)
        assertEquals("b".repeat(64), signature.signatureHash)
        assertEquals("https://storage.example.com/qr.png", signature.qrCodeUrl)
        assertEquals("https://sign.ndopify.com/verify/offers/4/${"b".repeat(64)}", signature.verifyUrl)
        assertNull(signature.comment)
    }

    @Test
    fun `toSignature has no check page without a portal`() {
        assertNull(mapper.toSignature(answer(OfferSignatureDecision.SIGNED), null).verifyUrl)
        assertNull(mapper.toSignature(answer(OfferSignatureDecision.SIGNED), " ").verifyUrl)
    }

    @Test
    fun `toSignature gives a refusal its comment only`() {
        val signature = mapper.toSignature(answer(OfferSignatureDecision.REFUSED), "https://sign.ndopify.com")

        assertEquals(OfferSignatureDecision.REFUSED, signature.decision)
        assertEquals("Trop cher", signature.comment)
        assertNull(signature.signatureHash)
        assertNull(signature.qrCodeUrl)
        assertNull(signature.verifyUrl)
    }

    @Test
    fun `toSignatureCheck names the offer, the signer and when`() {
        val check = mapper.toSignatureCheck(entity(), answer(OfferSignatureDecision.SIGNED))

        assertEquals("OFF-2026-000001", check.offerNumber)
        assertEquals("Synthetic Customer", check.legalName)
        assertEquals(Date(7000), check.signedAt)
    }

    @Test
    fun `toOffer maps the handoff, the closure and the caller's role`() {
        val closed = entity().copy(
            status = OfferStatus.CLOSED_BY_ACCEPTANCE,
            forwardedAt = Date(3000),
            transmittedAt = Date(4000),
            closedAt = Date(5000),
            closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
        )

        val offer = mapper.toOffer(closed, emptyList(), withDocumentIds = false, callerRole = OfferSignatureRole.OWNER)

        assertEquals(OfferStatus.CLOSED_BY_ACCEPTANCE, offer.status)
        assertEquals(Date(3000), offer.forwardedAt)
        assertEquals(Date(4000), offer.transmittedAt)
        assertEquals(Date(5000), offer.closedAt)
        assertEquals(OfferCloseReason.OTHER_OFFER_ACCEPTED, offer.closeReason)
        assertEquals(OfferSignatureRole.OWNER, offer.callerRole)
    }

    @Test
    fun `toSignature maps a refusal's reason and its relay`() {
        val relayed = answer(OfferSignatureDecision.REFUSED).copy(
            reason = OfferRefusalReason.PRICE,
            relayed = true,
            relayedByAgentId = 30L,
            relayedByName = "John Doe",
        )

        val signature = mapper.toSignature(relayed, "https://sign.ndopify.com")

        assertEquals(OfferRefusalReason.PRICE, signature.reason)
        assertTrue(signature.relayed)
        assertEquals("John Doe", signature.relayedBy)
        assertEquals("Trop cher", signature.comment)
    }

    @Test
    fun `toSignature gives an owner's own refusal no relay`() {
        val own = answer(OfferSignatureDecision.REFUSED).copy(reason = OfferRefusalReason.TERMS)

        val signature = mapper.toSignature(own, null)

        assertEquals(OfferRefusalReason.TERMS, signature.reason)
        assertFalse(signature.relayed)
        assertNull(signature.relayedBy)
    }

    @Test
    fun `toSummary maps the buyer's name, the answers and the closure`() {
        val buyer = answer(OfferSignatureDecision.SIGNED).copy(role = OfferSignatureRole.BUYER, decidedAt = Date(7000))
        val owner = answer(OfferSignatureDecision.REFUSED).copy(
            role = OfferSignatureRole.OWNER,
            decidedAt = Date(8000),
            reason = OfferRefusalReason.PRICE,
        )

        val summary = mapper.toSummary(
            entity().copy(closedAt = Date(9000), closeReason = OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER),
            customerName = "Synthetic Customer",
            signatures = listOf(buyer, owner),
        )

        assertEquals("Synthetic Customer", summary.customerName)
        assertEquals(Date(7000), summary.buyerSignedAt)
        assertEquals(OfferSignatureDecision.REFUSED, summary.ownerDecision)
        assertEquals(Date(8000), summary.ownerDecidedAt)
        assertEquals(Date(9000), summary.closedAt)
        assertEquals(OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER, summary.closeReason)
    }

    @Test
    fun `maps the fall-through fields onto the offer and the summary`() {
        val fallenThrough = entity().copy(
            closedAt = Date(9000),
            closeReason = OfferCloseReason.FALL_THROUGH,
            fallThroughReason = OfferFallThroughReason.BUYER_WITHDRAWS,
            fallThroughComment = "Le client a trouvé ailleurs",
        )

        val offer = mapper.toOffer(fallenThrough, emptyList(), withDocumentIds = false)
        val summary = mapper.toSummary(fallenThrough)

        assertEquals(OfferCloseReason.FALL_THROUGH, offer.closeReason)
        assertEquals(OfferFallThroughReason.BUYER_WITHDRAWS, offer.fallThroughReason)
        assertEquals("Le client a trouvé ailleurs", offer.fallThroughComment)
        assertEquals(OfferFallThroughReason.BUYER_WITHDRAWS, summary.fallThroughReason)
    }

    @Test
    fun `an offer that never fell through reads UNKNOWN`() {
        val offer = mapper.toOffer(entity(), emptyList(), withDocumentIds = false)

        assertEquals(OfferFallThroughReason.UNKNOWN, offer.fallThroughReason)
        assertNull(offer.fallThroughComment)
        assertEquals(OfferFallThroughReason.UNKNOWN, mapper.toSummary(entity()).fallThroughReason)
    }

    @Test
    fun `toSummary never reads a buyer refusal as a signature date`() {
        val buyer = answer(OfferSignatureDecision.REFUSED).copy(role = OfferSignatureRole.BUYER, decidedAt = Date(7000))

        val summary = mapper.toSummary(entity(), customerName = "Other Customer", signatures = listOf(buyer))

        assertEquals("Other Customer", summary.customerName)
        assertNull(summary.buyerSignedAt)
        assertEquals(OfferSignatureDecision.UNKNOWN, summary.ownerDecision)
        assertNull(summary.ownerDecidedAt)
    }

    // Both kinds of answer carry every column, to show what each mapping drops
    private fun answer(decision: OfferSignatureDecision) = OfferSignatureEntity(
        offerId = 4L,
        role = OfferSignatureRole.BUYER,
        decision = decision,
        partyId = 100L,
        legalName = "Synthetic Customer",
        legalEmail = "customer@example.com",
        decidedAt = Date(7000),
        ipAddress = "192.168.1.10",
        userAgent = "Mozilla/5.0",
        signatureSalt = "0".repeat(32),
        signatureHash = "b".repeat(64),
        qrCodeUrl = "https://storage.example.com/qr.png",
        comment = "Trop cher",
    )
}
