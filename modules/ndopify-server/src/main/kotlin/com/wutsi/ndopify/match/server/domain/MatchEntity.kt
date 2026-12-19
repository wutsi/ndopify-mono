package com.wutsi.ndopify.match.server.domain

import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.dto.MatchRejectionReason
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.util.jpa.StringListConverter
import jakarta.persistence.Convert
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

/** A listing of the agent's inventory matching one of its SEARCH mandates: one per (mandate, listing). */
@Entity
@Table(name = "T_MATCH")
data class MatchEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors PartyEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    @ManyToOne
    @JoinColumn(name = "mandate_id")
    val mandate: MandateEntity = MandateEntity(),

    @ManyToOne
    @JoinColumn(name = "listing_id")
    val listing: ListingEntity = ListingEntity(),

    val agentId: Long = -1L,
    // The listing belongs to another agent's inventory: the search had no own match (co-brokerage fallback)
    val coBrokerage: Boolean = false,
    val status: MatchStatus = MatchStatus.UNKNOWN,

    val score: Double = 0.0,

    // The relevance with the verified-owner bonus, capped at 1.0: what the lists order by. Internal to the server,
    // the agent reads score (ranking_score, V23_0)
    val rankingScore: Double = 0.0,
    val typeScore: Double = 1.0,
    val neighborhoodScore: Double = 0.0,
    val priceScore: Double = 0.0,
    val roomsScore: Double = 0.0,
    val unitsScore: Double = 1.0,
    val levelsScore: Double = 1.0,
    val leaseTermScore: Double = 1.0,
    val amenitiesScore: Double = 0.0,
    val availabilityScore: Double = 0.0,
    val furnitureScore: Double = 0.0,

    // From the listing's neighbourhood to the nearest searched one: 0 inside, null when not nearby or none searched
    val distanceKm: Double? = null,

    // The amenities searched that the listing lacks, by field name of the DTOs (ex: waterTank)
    @Convert(converter = StringListConverter::class)
    val missingAmenities: List<String> = emptyList(),

    // The listing's price when last scored, or when dismissed, proposed or rejected: a later price below it is a price
    // drop, the reason to propose again a match turned down
    val listingPrice: Long = -1,

    // Why the customer rejected it: its reason, then in its own words
    val rejectionReasonCode: MatchRejectionReason? = null,
    val rejectionReason: String? = null,

    // When the agent was e-mailed about it (MatchJobs.notifyAgents): null until then, kept by a re-score
    val notifiedAt: Date? = null,

    val proposedAt: Date? = null,
    val answeredAt: Date? = null, // When the customer accepted or rejected it

    // When the customer asked for the listing on its public page (MatchInterestService); null for a proposal-accepted match
    val interestAt: Date? = null,

    // When the agent last resent the link; throttles a repeated resend (MatchProposalService.resend)
    val resentAt: Date? = null,

    // When the customer was reminded that its accepted match still has no visit (MatchVisitReminderService)
    val visitRemindedAt: Date? = null,

    // When the agent was nudged that its accepted match still has no visit (MatchVisitAgentNudgeService)
    val agentVisitNudgedAt: Date? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),

    // Optimistic locking: a re-score never overwrites a dismiss made meanwhile, nor the other way round
    @Version
    val version: Long? = null,
)
