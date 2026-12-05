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
 * and the mandate documents it announces. A document is only ever referenced by id: the mapper projects its current
 * type, title and extracted figures, never a page, a path, a storage URL nor its raw data.
 */
@Service
class OfferMapper(private val documentMapper: MandateDocumentMapper) {
    fun toOffer(entity: OfferEntity, documents: List<MandateDocumentEntity>, withDocumentIds: Boolean): Offer {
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
            documents = documents.map { document -> toOfferDocument(document) },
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
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
        )
    }

    private fun toOfferDocument(entity: MandateDocumentEntity): OfferDocument {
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
