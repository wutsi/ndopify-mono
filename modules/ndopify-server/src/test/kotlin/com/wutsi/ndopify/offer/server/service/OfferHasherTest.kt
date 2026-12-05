package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.LocalDate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The fingerprints of an offer's frozen terms and of a customer's answer, as lowercase SHA-256 hex. */
class OfferHasherTest {
    private val offer = OfferEntity(
        id = 4L,
        listing = ListingEntity(id = 3L, listingType = ListingType.RENTAL),
        number = "OFF-2026-000001",
        status = OfferStatus.DRAFT,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        advanceRent = 1,
        securityDeposit = 2,
        leaseTerm = 6,
        comment = "Bel appartement",
        contentHash = "c0ffee",
    )

    private val documents = listOf(
        OfferDocument(
            type = DocumentType.PAY_SLIP,
            title = "Bulletin de paie",
            fields = listOf(
                DocumentField(key = "employerName", value = "Synthetic Corp", confidence = 0.9),
                DocumentField(key = "grossSalary", value = "500000", confidence = 0.9),
            ),
            issuedAt = LocalDate.of(2026, 8, 1),
        ),
    )

    private val signature = OfferSignatureEntity(
        id = 7L,
        offerId = 4L,
        role = OfferSignatureRole.BUYER,
        decision = OfferSignatureDecision.SIGNED,
        partyId = 100L,
        legalName = "Synthetic Customer",
        legalEmail = "customer@example.com",
        decidedAt = Date(1700000000000),
        ipAddress = "192.0.2.10",
        userAgent = "Mozilla/5.0",
        signatureSalt = "00112233445566778899aabbccddeeff",
    )

    @Test
    fun `the same terms give the same hash`() {
        val hash = OfferHasher.contentHash(offer, documents)

        assertEquals(hash, OfferHasher.contentHash(offer.copy(), documents.map { it.copy() }))
        assertEquals(64, hash.length)
        assertTrue(hash.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `a changed figure gives another hash`() {
        val changed = listOf(
            documents[0].copy(
                fields = listOf(
                    DocumentField(key = "employerName", value = "Synthetic Corp"),
                    DocumentField(key = "grossSalary", value = "650000"),
                ),
            ),
        )

        assertNotEquals(OfferHasher.contentHash(offer, documents), OfferHasher.contentHash(offer, changed))
    }

    @Test
    fun `the field confidence is not part of the terms`() {
        val other = listOf(documents[0].copy(fields = documents[0].fields.map { it.copy(confidence = 0.1) }))

        assertEquals(OfferHasher.contentHash(offer, documents), OfferHasher.contentHash(offer, other))
    }

    @Test
    fun `a changed comment or price gives another hash`() {
        val hash = OfferHasher.contentHash(offer, documents)

        assertNotEquals(hash, OfferHasher.contentHash(offer.copy(comment = "Autre"), documents))
        assertNotEquals(hash, OfferHasher.contentHash(offer.copy(price = 160000), documents))
        assertNotEquals(hash, OfferHasher.contentHash(offer.copy(leaseTerm = 12), documents))
        assertNotEquals(hash, OfferHasher.contentHash(offer, emptyList()))
    }

    @Test
    fun `the signature hash changes with the salt`() {
        val hash = OfferHasher.signatureHash(signature, offer)

        assertEquals(hash, OfferHasher.signatureHash(signature.copy(), offer))
        assertEquals(64, hash.length)
        assertNotEquals(
            hash,
            OfferHasher.signatureHash(signature.copy(signatureSalt = "ffeeddccbbaa99887766554433221100"), offer),
        )
    }

    @Test
    fun `the signature hash covers the evidence and the content`() {
        val hash = OfferHasher.signatureHash(signature, offer)

        assertNotEquals(hash, OfferHasher.signatureHash(signature.copy(ipAddress = "192.0.2.11"), offer))
        assertNotEquals(hash, OfferHasher.signatureHash(signature.copy(decidedAt = Date(1700000000001)), offer))
        assertNotEquals(hash, OfferHasher.signatureHash(signature, offer.copy(contentHash = "decaf")))
    }
}
