package com.wutsi.ndopify.offer.server.mapper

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
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.util.jpa.JsonHelper
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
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
    private val mapper = OfferMapper(MandateDocumentMapper(codec))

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
            withdrawnAt = Date(5000),
            expiredAt = Date(6000),
            linkId = "5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c",
            contentHash = "a".repeat(64),
        )

        val offer = mapper.toOffer(sent, emptyList(), withDocumentIds = false, customerName = "Synthetic Customer")

        assertEquals("Synthetic Customer", offer.customerName)
        assertEquals(Date(3000), offer.sentAt)
        assertEquals(Date(4000), offer.deadline)
        assertEquals(Date(5000), offer.withdrawnAt)
        assertEquals(Date(6000), offer.expiredAt)
        assertNull(offer.contentHash) // Only the buyer's read carries it
        assertTrue(offer.signatures.isEmpty())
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
        assertEquals(Date(1000), summary.createdAt)
        assertEquals(Date(2000), summary.modifiedAt)
    }
}
