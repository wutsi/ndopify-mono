package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.TenantId
import java.util.Date

/**
 * An agent's proposal, made from one ACCEPTED match of its APPROVED SEARCH mandate: the match's PUBLISHED listing and
 * its rental or sale terms, an optional comment and the ids of the mandate documents it announces. The document rows
 * are references, never a copy: a DRAFT reads their current figures. Sending it freezes them in [snapshot] (see
 * `OfferSnapshot`) with their [contentHash], and gives the buyer a random [linkId] and a [deadline].
 */
@Entity
@Table(name = "T_OFFER")
data class OfferEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors MandateEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    @ManyToOne
    @JoinColumn(name = "mandate_id")
    val mandate: MandateEntity = MandateEntity(),

    @ManyToOne
    @JoinColumn(name = "match_id")
    val match: MatchEntity = MatchEntity(),

    @ManyToOne
    @JoinColumn(name = "listing_id")
    val listing: ListingEntity = ListingEntity(),

    val number: String = "",
    val status: OfferStatus = OfferStatus.UNKNOWN,

    val price: Long = 0,
    val currencyCode: String = "",
    val pricePeriodicityType: PeriodicityType = PeriodicityType.UNKNOWN,
    val advanceRent: Int? = null,
    val securityDeposit: Int? = null,
    val leaseTerm: Int? = null,
    val earnestMoney: Long? = null,
    val comment: String? = null,

    @ElementCollection
    @CollectionTable(
        name = "T_OFFER_DOCUMENT",
        joinColumns = [JoinColumn(name = "offer_id")]
    )
    @Column(name = "document_id")
    val documentIds: List<Long> = emptyList(),

    /** The buyer's link on the e-signature portal: a random UUID, set at sending, never the numeric id. */
    val linkId: String? = null,
    val sentAt: Date? = null,

    /**
     * The buyer's answer deadline: provisional at sending, then anchored to the first buyer e-mail the mail server
     * accepts (`ndopify.offer.buyer.ttl-days` from then); a later resend keeps it (#920).
     */
    val deadline: Date? = null,

    /**
     * The owner's answer deadline: provisional at transmission, then anchored to the first owner e-mail the mail
     * server accepts (`ndopify.offer.owner.ttl-days` from then); a later resend keeps it (#920). Null until
     * transmitted.
     */
    val ownerDeadline: Date? = null,
    val withdrawnAt: Date? = null,
    val expiredAt: Date? = null,

    /** Handed by its search agent to the listing's agent (or straight to the owner, see [transmittedAt]). */
    val forwardedAt: Date? = null,

    /** Handed by the listing's agent to the owner, waiting for his answer. */
    val transmittedAt: Date? = null,

    /**
     * The date the offer reached a terminal closure: an owner refusal (relayed by the listing's agent or not), a
     * closure by acceptance, or the end of an accepted deal (its close or its fall-through), [closeReason] saying
     * which. Null until then, and on the buyer's own refusal, the withdrawal and the expiry.
     */
    val closedAt: Date? = null,
    val closeReason: OfferCloseReason? = null,

    /** Why A declared the accepted deal sans suite; null on an offer that never fell through. */
    val fallThroughReason: OfferFallThroughReason? = null,
    val fallThroughComment: String? = null,

    /** SHA-256 of the terms and figures frozen at sending (`OfferHasher.contentHash`); stored only. */
    val contentHash: String? = null,

    /**
     * The final PDF generated on the owner's answer: its storage path (random, server-only: never a DTO nor a
     * link), the hash of its bytes and when this first copy was recorded. Set once, first one wins
     * (`OfferFinalPdfRecordService`); null until the owner's answer has its PDF.
     */
    val finalPdfPath: String? = null,
    val finalPdfHash: String? = null,
    val finalPdfAt: Date? = null,

    /** The JSON of the `OfferSnapshot` taken at sending: the announced documents' projection, never a file. */
    val snapshot: String? = null,

    /**
     * When the buyer's e-mail first left (accepted by the mail server): the buyer's deadline runs from then (#920).
     * Null until it did; a backfilled offer carries its [sentAt].
     */
    val buyerEmailSentAt: Date? = null,

    /** When the buyer's e-mail was last attempted (the immediate send, the retry job or the Agent's resend). */
    val buyerEmailAttemptAt: Date? = null,

    /** When the owner's e-mail first left (accepted by the mail server): the owner's deadline runs from then. */
    val ownerEmailSentAt: Date? = null,

    /** When the owner's e-mail was last attempted. */
    val ownerEmailAttemptAt: Date? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),

    // Optimistic locking: a write based on a stale read fails (409) instead of silently overwriting the change
    @Version
    val version: Long? = null,
)
