package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import org.apache.commons.codec.digest.DigestUtils

/**
 * SHA-256 fingerprints of an offer, as lowercase hex (64 characters), one input per line (a null as an empty line).
 * Changing the order or the fields changes every hash computed from then on: the stored ones can't be recomputed.
 *
 * [contentHash] covers what the buyer reads and signs: the number, the listing's id and type, the price, its currency
 * and periodicity, the advance, the deposit, the lease term, the earnest money, the comment, then each frozen
 * document's type, title, fields (`key=value`, in order; the extraction's confidence is not a term) and dates.
 *
 * [signatureHash] covers an answer, in the `ContractHasher.signatureHash` order: its random salt, the offer's id and
 * content hash, the role, the decision, the party id, the legal name and e-mail, when (epoch millis), from which IP
 * address and user agent. The salt (`ContractHasher.newSalt`) keeps the published hash from being brute-forced back to
 * its guessable inputs.
 */
object OfferHasher {
    fun contentHash(offer: OfferEntity, documents: List<OfferDocument>): String =
        DigestUtils.sha256Hex(
            (
                listOf(
                    offer.number,
                    offer.listing.id?.toString(),
                    offer.listing.listingType.name,
                    offer.price.toString(),
                    offer.currencyCode,
                    offer.pricePeriodicityType.name,
                    offer.advanceRent?.toString(),
                    offer.securityDeposit?.toString(),
                    offer.leaseTerm?.toString(),
                    offer.earnestMoney?.toString(),
                    offer.comment,
                ) + documents.flatMap { document -> lines(document) }
                ).joinToString("\n") { it ?: "" }
        )

    fun signatureHash(signature: OfferSignatureEntity, offer: OfferEntity): String =
        DigestUtils.sha256Hex(
            listOf(
                signature.signatureSalt,
                offer.id?.toString(),
                offer.contentHash,
                signature.role.name,
                signature.decision.name,
                signature.partyId.toString(),
                signature.legalName,
                signature.legalEmail,
                signature.decidedAt.time.toString(),
                signature.ipAddress,
                signature.userAgent,
            ).joinToString("\n") { it ?: "" }
        )

    private fun lines(document: OfferDocument): List<String?> =
        listOf(document.type.name, document.title) +
            document.fields.map { field -> "${field.key}=${field.value ?: ""}" } +
            listOf(document.issuedAt?.toString(), document.expiresAt?.toString())
}
