package com.wutsi.ndopify.onboarding.server.domain

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.TenantId
import java.util.Date

/**
 * One agent's pending position-capture selection: the draft listing the agent chose before sending a Telegram
 * location pin. One active selection per tenant and agent ([listingId] is replaced when another listing is chosen);
 * the row is temporary and deleted when the pin is saved, the selection is cancelled or discarded on expiry.
 */
@Entity
@Table(name = "T_POSITION_SELECTION")
data class PositionSelectionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
    @TenantId
    val tenantId: Long? = null,

    val agentId: Long = -1,
    val listingId: Long = -1,

    // Optimistic locking: a write based on a stale read fails instead of silently overwriting the change
    @Version
    val version: Long? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
)
