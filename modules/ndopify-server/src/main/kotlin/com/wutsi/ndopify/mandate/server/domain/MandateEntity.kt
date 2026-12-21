package com.wutsi.ndopify.mandate.server.domain

import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.util.jpa.TitleDocumentTypeListConverter
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.Convert
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.Fetch
import org.hibernate.annotations.FetchMode
import org.hibernate.annotations.TenantId
import java.time.LocalDate
import java.util.Date

@Entity
@Table(name = "T_MANDATE")
data class MandateEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors PartyEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    val customerId: Long = -1,
    val agentId: Long? = null,
    val contractId: String? = null,

    /**
     * The share of this mandate's own commission a co-broking agent earns, in % (0..50); a mandate condition, not a
     * contract term — available from creation, and never written into the document the customer signs.
     */
    val coBrokerageRate: Int = 50,

    /** The per-visit fee paid to the agent at each visit, in whole units of [visitFeeCurrency]; 0 = no fee. */
    val visitFeeAmount: Long = 0,

    /** The currency of [visitFeeAmount]; blank when no fee was ever set (a legacy row). */
    val visitFeeCurrency: String = "",

    /**
     * The subject of the customer's e-mail conversation about the mandate, set by the first e-mail sent and kept:
     * an edit of the mandate's place or type must never split the conversation.
     */
    val conversationSubject: String? = null,

    /**
     * The Message-ID the relay assigned to the conversation's first message, captured from its 250 reply and kept:
     * every later e-mail references it. Null when the relay named none (Mailpit / GreenMail) or for a conversation
     * opened before it was captured; the pinned root is then the fallback.
     */
    val conversationMessageId: String? = null,

    /** The listing the mandate was seeded from; null for a mandate created another way. */
    @Column(name = "origin_listing_id")
    val originListingId: Long? = null,

    val propertyCategory: PropertyCategory = PropertyCategory.UNKNOWN,
    val status: MandateStatus = MandateStatus.UNKNOWN,
    val mandateType: MandateType = MandateType.UNKNOWN,
    val listingType: ListingType = ListingType.UNKNOWN,

    /** How a buyer declares they will pay; null for a rental (a display-only answer). */
    val financingType: FinancingType? = null,

    /** The documents a buyer requires of a sale, whatever its type; empty otherwise (a rental). */
    @Convert(converter = TitleDocumentTypeListConverter::class)
    val titleDocuments: List<TitleDocumentType> = emptyList(),

    /** The documents of ownership the seller declares: every sale, whatever its type; empty otherwise (a rental). */
    @Convert(converter = TitleDocumentTypeListConverter::class)
    val ownershipDocuments: List<TitleDocumentType> = emptyList(),

    val cityId: Long = -1,

    // SUBSELECT, not per-mandate lazy loads: a mandate search maps every row to a DTO that carries its neighbourhoods,
    // which would otherwise be one query per mandate (or per batch of 50 with default_batch_fetch_size).
    @ElementCollection
    @CollectionTable(
        name = "T_MANDATE_NEIGHBORHOOD",
        joinColumns = [JoinColumn(name = "mandate_id")]
    )
    @Column(name = "neighborhood_id")
    @Fetch(FetchMode.SUBSELECT)
    val neighborhoodIds: List<Long> = emptyList(),

    val propertyType: PropertyType? = null,
    val furnitureType: FurnitureType? = null,
    val rooms: String? = null,
    val parkings: String? = null,
    val area: Int? = null,

    /** The building's storeys (worded "étages"); a building sale only. */
    @Column(name = "levels")
    val levels: Int? = null,

    /** The building's dwellings/units; a building sale only. */
    @Column(name = "units")
    val units: Int? = null,

    val waterMeter: Boolean = false,
    val dedicatedWaterMeter: Boolean = false,
    val waterTank: Boolean = false,
    val waterWell: Boolean = false,

    val electricityMeter: Boolean = false,
    val dedicatedElectricityMeter: Boolean = false,
    val generatorSet: Boolean = false,
    val solarPanel: Boolean = false,

    val roadPaved: Boolean = false,
    val trackAccessibleByCar: Boolean = false,
    val trackInaccessibleByCar: Boolean = false,

    val securedFenced: Boolean = false,
    val securityGuard: Boolean = false,
    val videoSurveillance: Boolean = false,

    val price: Long = -1,
    val currencyCode: String = "",
    val pricePeriodicityType: PeriodicityType = PeriodicityType.UNKNOWN,

    val securityDeposit: Int? = null,
    val advanceRent: Int? = null,
    val leaseTerm: Int? = null,
    val noticePeriod: Int? = null,
    val movingPeriod: MovingPeriod = MovingPeriod.UNKNOWN,
    val availableFrom: LocalDate? = null,

    val preferredContactPeriod: ContactPeriodType? = null,

    // The customer's nationality given with this mandate (ISO 3166-1 alpha-2), never the customer's: see
    // MandateNationality
    val nationality: String? = null,

    val comments: String? = null,
    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
    val approvedAt: Date? = null,
    val closedAt: Date? = null,

    val age: Int? = null, // Age in days - age on the market from Approval to Closing.
    val finalPrice: Long? = null,

    // The offer this mandate closed on (#520); null for an open mandate and for a legacy close.
    val dealOfferId: Long? = null,

    // Legacy close columns, kept for old rows only: nothing writes them after #520.
    val dealMatchId: Long? = null,
    val dealOutside: Boolean = false,
    val cancellationCode: MandateCancellationCode? = null,
    val cancellationReason: String? = null,

    /**
     * The admin's override of a LISTING mandate's owner verdict (#377), set and cleared together: a null [reason]
     * means no override; [by] is the admin's user id and [at] the time it was set. Never returned in a DTO nor
     * rendered by a page; it only applies while both kinds of supporting document still exist.
     */
    val ownershipOverrideReason: String? = null,
    val ownershipOverrideBy: Long? = null,
    val ownershipOverrideAt: Date? = null,

    /**
     * The SHA-256 hex of the one-time confirmation token sent to the customer's address, never the raw token: a public
     * form's mandate waits in [MandateStatus.PENDING_CONFIRMATION] until the link is opened. Null for any other mandate.
     */
    val confirmationTokenHash: String? = null,

    /** When the confirmation e-mail was sent; null when none was. */
    val confirmationSentAt: Date? = null,

    /** When the confirmation link dies (sent time + `ndopify.mandate.confirmation.ttl-hours`); null when none was sent. */
    val confirmationExpiresAt: Date? = null,

    /** When the customer confirmed the address through the link; null until then, and for a mandate never confirmed. */
    val confirmationConfirmedAt: Date? = null,

    /**
     * The attestation the agent gave when onboarding the property through Telegram; null for any other mandate. Stored
     * only, never returned in a DTO.
     */
    val attestationText: String? = null,
    @Column(name = "attestation_at")
    val attestedAt: Date? = null,
    val attestationSource: String? = null,

    // Optimistic locking: a write based on a stale read fails (409) instead of silently overwriting the change
    @Version
    val version: Long? = null,
)
