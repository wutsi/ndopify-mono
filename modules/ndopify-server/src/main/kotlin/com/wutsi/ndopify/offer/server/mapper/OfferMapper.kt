package com.wutsi.ndopify.offer.server.mapper

import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.mapper.MandateDocumentMapper
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureCheck
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Maps an offer to its contract: its terms and money in the tenant's currency, its summary for the mandate's thread,
 * and the documents it announces — the live ones' projection for a DRAFT, the frozen snapshot once sent (the caller
 * picks them). A document is only ever projected as its type, title and extracted figures ([toOfferDocument]), never
 * a page, a path, a storage URL nor its raw data. The content hash is mapped for the e-signature link's read of either
 * side, the buyer and the owner (the caller passes it); a signature's evidence (IP address, user agent, salt, e-mail) is
 * never mapped. The parties (the seller's name and both agents' ids) are mapped only when the caller passes them —
 * the offer's agent-side read; the e-signature link reads pass nothing and keep the defaults.
 *
 * Every read maps the status the offer has now ([OfferStatuses.status]): a late offer reads `EXPIRED` for its agent,
 * its thread and its buyer alike, before the expiry job closes it.
 */
@Service
class OfferMapper(
    private val documentMapper: MandateDocumentMapper,
    private val clock: Clock,
) {
    fun toOffer(
        entity: OfferEntity,
        documents: List<OfferDocument>,
        withDocumentIds: Boolean,
        customerName: String = "",
        sellerName: String = "",
        sellerAgentId: Long = -1,
        buyerAgentId: Long = -1,
        signatures: List<OfferSignature> = emptyList(),
        contentHash: String? = null,
        callerRole: OfferSignatureRole = OfferSignatureRole.UNKNOWN,
    ): Offer {
        return Offer(
            id = entity.id ?: -1,
            number = entity.number,
            mandateId = entity.mandate.id ?: -1,
            matchId = entity.match.id ?: -1,
            listingId = entity.listing.id ?: -1,
            status = OfferStatuses.status(entity, now()),
            listingType = entity.listing.listingType,
            price = Money(entity.price, entity.currencyCode, entity.pricePeriodicityType),
            advanceRent = entity.advanceRent,
            securityDeposit = entity.securityDeposit,
            leaseTerm = entity.leaseTerm,
            earnestMoney = entity.earnestMoney?.let { amount ->
                Money(amount, entity.currencyCode, PeriodicityType.NONE)
            },
            comment = entity.comment,
            documentIds = if (withDocumentIds) entity.documentIds.toList() else emptyList(),
            documents = documents,
            customerName = customerName,
            sellerName = sellerName,
            sellerAgentId = sellerAgentId,
            buyerAgentId = buyerAgentId,
            sentAt = entity.sentAt,
            deadline = entity.deadline,
            ownerDeadline = entity.ownerDeadline,
            withdrawnAt = entity.withdrawnAt,
            expiredAt = entity.expiredAt,
            contentHash = contentHash,
            signatures = signatures,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            version = entity.version ?: 0,
            forwardedAt = entity.forwardedAt,
            transmittedAt = entity.transmittedAt,
            closedAt = entity.closedAt,
            closeReason = entity.closeReason ?: OfferCloseReason.UNKNOWN,
            fallThroughReason = entity.fallThroughReason ?: OfferFallThroughReason.UNKNOWN,
            fallThroughComment = entity.fallThroughComment,
            callerRole = callerRole,
        )
    }

    /**
     * The thread's row: the buyer's name and signature, the owner's answer and the closure, on top of the terms. The
     * caller supplies the page's signatures (one query, [com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository]).
     */
    fun toSummary(
        entity: OfferEntity,
        customerName: String = "",
        signatures: List<OfferSignatureEntity> = emptyList(),
    ): OfferSummary {
        val buyer = signatures.firstOrNull { signature ->
            signature.role == OfferSignatureRole.BUYER && signature.decision == OfferSignatureDecision.SIGNED
        }
        val owner = signatures.firstOrNull { signature -> signature.role == OfferSignatureRole.OWNER }
        return OfferSummary(
            id = entity.id ?: -1,
            number = entity.number,
            mandateId = entity.mandate.id ?: -1,
            matchId = entity.match.id ?: -1,
            listingId = entity.listing.id ?: -1,
            status = OfferStatuses.status(entity, now()),
            listingType = entity.listing.listingType,
            price = Money(entity.price, entity.currencyCode, entity.pricePeriodicityType),
            deadline = entity.deadline,
            ownerDeadline = entity.ownerDeadline,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            customerName = customerName,
            buyerSignedAt = buyer?.decidedAt,
            ownerDecision = owner?.decision ?: OfferSignatureDecision.UNKNOWN,
            ownerDecidedAt = owner?.decidedAt,
            closedAt = entity.closedAt,
            closeReason = entity.closeReason ?: OfferCloseReason.UNKNOWN,
            fallThroughReason = entity.fallThroughReason ?: OfferFallThroughReason.UNKNOWN,
        )
    }

    /**
     * An answer and its public proof: the hash, the QR code and the check page's URL
     * (`{eSignaturePortalUrl}/verify/offers/{offerId}/{hash}`, none without a portal) for a signature only, the comment
     * for a refusal only. Never the IP address, the user agent, the salt nor the e-mail.
     */
    fun toSignature(entity: OfferSignatureEntity, eSignaturePortalUrl: String?): OfferSignature {
        val signed = entity.decision == OfferSignatureDecision.SIGNED
        val refused = entity.decision == OfferSignatureDecision.REFUSED
        val hash = if (signed) entity.signatureHash else null
        return OfferSignature(
            role = entity.role,
            decision = entity.decision,
            legalName = entity.legalName,
            decidedAt = entity.decidedAt,
            signatureHash = hash,
            qrCodeUrl = if (signed) entity.qrCodeUrl else null,
            verifyUrl = hash?.let { verifyUrl(eSignaturePortalUrl, entity.offerId, it) },
            comment = if (refused) entity.comment else null,
            reason = if (refused) entity.reason ?: OfferRefusalReason.UNKNOWN else OfferRefusalReason.UNKNOWN,
            relayed = refused && entity.relayed,
            relayedBy = if (refused && entity.relayed) entity.relayedByName else null,
        )
    }

    /** What the public check page shows of a signature: the offer's number, the signer and when. Never the terms. */
    fun toSignatureCheck(offer: OfferEntity, signature: OfferSignatureEntity): OfferSignatureCheck =
        OfferSignatureCheck(
            offerNumber = offer.number,
            legalName = signature.legalName,
            signedAt = signature.decidedAt,
        )

    /** The public check page of a signature, which its QR code opens; null without a portal. */
    fun verifyUrl(eSignaturePortalUrl: String?, offerId: Long, signatureHash: String): String? =
        eSignaturePortalUrl?.takeIf { it.isNotBlank() }?.let { url ->
            "${url.trimEnd('/')}/verify/offers/$offerId/$signatureHash"
        }

    private fun now(): Date = Date(clock.millis())

    /** A mandate document's current projection: what a DRAFT shows, and what a send freezes. */
    fun toOfferDocument(entity: MandateDocumentEntity): OfferDocument {
        val document = documentMapper.toMandateDocument(entity, emptyList())
        return OfferDocument(
            type = document.type,
            title = document.title,
            fields = document.fields,
            issuedAt = document.issuedAt,
            expiresAt = document.expiresAt,
        )
    }
}
