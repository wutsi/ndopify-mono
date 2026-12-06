package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.util.Date

/**
 * One customer's answer to an offer — signed or refused — with its evidence: when, from which IP address and browser,
 * as which party, legal name and e-mail. One row per [role] (`UNIQUE(offer_id, role)`). A signature also has its
 * random [signatureSalt], its [signatureHash] (`OfferHasher.signatureHash`) and the QR code of its public check page;
 * a refusal has neither, only its [comment]. The IP address, the user agent and the salt are stored only, never in a
 * DTO nor a log.
 */
@Entity
@Table(name = "T_OFFER_SIGNATURE")
data class OfferSignatureEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors OfferEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    val offerId: Long = -1,
    val role: OfferSignatureRole = OfferSignatureRole.UNKNOWN,
    val decision: OfferSignatureDecision = OfferSignatureDecision.UNKNOWN,
    val partyId: Long = -1,
    val legalName: String = "",
    val legalEmail: String = "",
    val decidedAt: Date = Date(),

    val ipAddress: String? = null,
    val userAgent: String? = null,
    val signatureSalt: String? = null,

    val signatureHash: String? = null,
    val qrCodeUrl: String? = null,

    val comment: String? = null,

    /** Why the customer refused; null for a signature, or a refusal with no reason. */
    val reason: OfferRefusalReason? = null,

    /** A refusal the listing's agent declared on the owner's behalf, instead of the owner's own answer. */
    val relayed: Boolean = false,
    val relayedByAgentId: Long? = null,
    val relayedByName: String? = null,

    val createdAt: Date = Date(),
)
