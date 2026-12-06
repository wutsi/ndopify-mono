package com.wutsi.ndopify.esignature.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.Instant
import java.time.LocalDate
import java.util.Date

/** A rental offer sent to its buyer, as the approved prototype's sample (synthetic data). */
object OfferFixtures {
    // 08:14 UTC: 09:14 in Douala
    val NOW: Instant = Instant.parse("2026-12-10T08:14:00Z")

    const val LINK_ID = "6f1c2a7e-0b3d-4c8e-9a5f-1b2c3d4e5f60"
    const val CONTENT_HASH = "4f1c0a7e3b2d9c8e5a6f1b0d2c3e4a5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f"
    const val SIGNATURE_HASH = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd"

    val LISTING = Listing(
        id = 9008,
        listingType = ListingType.RENTAL,
        propertyType = PropertyType.APARTMENT,
        rooms = 2,
        cityId = 22,
        neighborhoodId = 11,
    )

    val LOCATIONS = mapOf(11L to Location(id = 11, name = "Bonapriso"), 22L to Location(id = 22, name = "Douala"))

    val OFFER = Offer(
        id = 42,
        number = "OFF-2026-000042",
        listingId = 9008,
        status = OfferStatus.AWAITING_BUYER,
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        advanceRent = 3,
        securityDeposit = 2,
        leaseTerm = 12,
        comment = "Le client propose 235 000 FCFA par mois.",
        documents = listOf(
            OfferDocument(
                type = DocumentType.PAY_SLIP,
                title = "octobre 2026",
                fields = listOf(
                    DocumentField("netSalary", "450000"),
                    DocumentField("currency", "XAF"),
                    DocumentField("payMonth", "2026-10"),
                ),
                issuedAt = LocalDate.of(2026, 10, 31),
            ),
        ),
        customerName = "Sandrine Eboa",
        sentAt = Date.from(Instant.parse("2026-12-09T08:00:00Z")),
        deadline = Date.from(Instant.parse("2026-12-16T08:00:00Z")),
        contentHash = CONTENT_HASH,
    )

    val SALE = OFFER.copy(
        id = 41,
        number = "OFF-2026-000041",
        listingType = ListingType.SALE,
        price = Money(240_000_000, "XAF", PeriodicityType.NONE),
        advanceRent = null,
        securityDeposit = null,
        leaseTerm = null,
        earnestMoney = Money(5_000_000, "XAF"),
        documents = emptyList(),
    )

    val SIGNATURE = OfferSignature(
        role = OfferSignatureRole.BUYER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Sandrine Eboa",
        decidedAt = Date.from(NOW),
        signatureHash = SIGNATURE_HASH,
        qrCodeUrl = "https://storage.ndopify.cm/offer/OFF-2026-000042-abc-signature-buyer.png",
        verifyUrl = "https://sign.ndopify.cm/verify/offers/42/$SIGNATURE_HASH",
    )

    val SIGNED = OFFER.copy(status = OfferStatus.BUYER_SIGNED, contentHash = null, signatures = listOf(SIGNATURE))

    val REFUSED = OFFER.copy(
        status = OfferStatus.BUYER_REFUSED,
        signatures = listOf(
            OfferSignature(
                role = OfferSignatureRole.BUYER,
                decision = OfferSignatureDecision.REFUSED,
                legalName = "Sandrine Eboa",
                decidedAt = Date.from(NOW),
                comment = "Trop cher",
            ),
        ),
    )

    const val OWNER_SIGNATURE_HASH = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"

    /** The owner's own approval: its signature row is the proof the owner's link shows. */
    val OWNER_SIGNATURE = OfferSignature(
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Pierre Ngo",
        decidedAt = Date.from(NOW),
        signatureHash = OWNER_SIGNATURE_HASH,
        qrCodeUrl = "https://storage.ndopify.cm/offer/OFF-2026-000042-def-signature-owner.png",
        verifyUrl = "https://sign.ndopify.cm/verify/offers/42/$OWNER_SIGNATURE_HASH",
    )

    val OWNER_REFUSAL = OfferSignature(
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.REFUSED,
        legalName = "Pierre Ngo",
        decidedAt = Date.from(NOW),
        reason = OfferRefusalReason.PRICE,
        comment = "Prix trop bas",
    )

    val RELAYED_REFUSAL = OWNER_REFUSAL.copy(relayed = true, relayedBy = "Brigitte Fotso")

    /** The offer transmitted to its owner: the owner's link, with the buyer's signature row only. */
    val WITH_OWNER = OFFER.copy(
        status = OfferStatus.WITH_OWNER,
        callerRole = OfferSignatureRole.OWNER,
        signatures = listOf(SIGNATURE),
        forwardedAt = Date.from(Instant.parse("2026-12-09T09:00:00Z")),
        transmittedAt = Date.from(Instant.parse("2026-12-09T10:00:00Z")),
    )

    val OWNER_APPROVED = WITH_OWNER.copy(
        status = OfferStatus.OWNER_APPROVED,
        signatures = listOf(SIGNATURE, OWNER_SIGNATURE),
        modifiedAt = Date.from(NOW),
    )

    val OWNER_REFUSED = WITH_OWNER.copy(
        status = OfferStatus.OWNER_REFUSED,
        signatures = listOf(SIGNATURE, OWNER_REFUSAL),
        modifiedAt = Date.from(NOW),
        closedAt = Date.from(NOW),
    )

    val RELAYED_OWNER_REFUSED = OWNER_REFUSED.copy(signatures = listOf(SIGNATURE, RELAYED_REFUSAL))

    /** The buyer's read after the owner answered: the server sends him only his own signature. */
    val BUYER_APPROVED = OFFER.copy(
        status = OfferStatus.OWNER_APPROVED,
        callerRole = OfferSignatureRole.BUYER,
        signatures = listOf(SIGNATURE),
        modifiedAt = Date.from(NOW),
    )

    val BUYER_REFUSED_OWNER = OFFER.copy(
        status = OfferStatus.OWNER_REFUSED,
        callerRole = OfferSignatureRole.BUYER,
        signatures = listOf(SIGNATURE),
        modifiedAt = Date.from(NOW),
    )

    val BUYER_CLOSED = OFFER.copy(
        status = OfferStatus.CLOSED_BY_ACCEPTANCE,
        callerRole = OfferSignatureRole.BUYER,
        closeReason = OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER,
        signatures = listOf(SIGNATURE),
        modifiedAt = Date.from(NOW),
    )

    val OWNER_CLOSED = WITH_OWNER.copy(
        status = OfferStatus.CLOSED_BY_ACCEPTANCE,
        modifiedAt = Date.from(NOW),
    )
}
