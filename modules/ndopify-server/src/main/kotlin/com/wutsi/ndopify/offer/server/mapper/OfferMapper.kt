package com.wutsi.ndopify.offer.server.mapper

import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.mapper.MandateDocumentMapper
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.stereotype.Service

/**
 * Maps an offer to its contract: its terms and money in the tenant's currency, its summary for the mandate's thread,
 * and the documents it announces — the live ones' projection for a DRAFT, the frozen snapshot once sent (the caller
 * picks them). A document is only ever projected as its type, title and extracted figures ([toOfferDocument]), never
 * a page, a path, a storage URL nor its raw data. The content hash and the signatures' evidence are not mapped here.
 */
@Service
class OfferMapper(private val documentMapper: MandateDocumentMapper) {
    fun toOffer(
        entity: OfferEntity,
        documents: List<OfferDocument>,
        withDocumentIds: Boolean,
        customerName: String = "",
    ): Offer {
        return Offer(
            id = entity.id ?: -1,
            number = entity.number,
            mandateId = entity.mandate.id ?: -1,
            matchId = entity.match.id ?: -1,
            listingId = entity.listing.id ?: -1,
            status = entity.status,
            listingType = entity.listing.listingType,
            price = Money(entity.price, entity.currencyCode, entity.pricePeriodicityType),
            advanceRent = entity.advanceRent,
            securityDeposit = entity.securityDeposit,
            leaseTerm = entity.leaseTerm,
            earnestMoney = entity.earnestMoney?.let { amount ->
                Money(amount, entity.currencyCode, PeriodicityType.NONE)
            },
            comment = entity.comment,
            documentIds = if (withDocumentIds) entity.documentIds else emptyList(),
            documents = documents,
            customerName = customerName,
            sentAt = entity.sentAt,
            deadline = entity.deadline,
            withdrawnAt = entity.withdrawnAt,
            expiredAt = entity.expiredAt,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            version = entity.version ?: 0,
        )
    }

    fun toSummary(entity: OfferEntity): OfferSummary {
        return OfferSummary(
            id = entity.id ?: -1,
            number = entity.number,
            mandateId = entity.mandate.id ?: -1,
            matchId = entity.match.id ?: -1,
            listingId = entity.listing.id ?: -1,
            status = entity.status,
            listingType = entity.listing.listingType,
            price = Money(entity.price, entity.currencyCode, entity.pricePeriodicityType),
            deadline = entity.deadline,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
        )
    }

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
