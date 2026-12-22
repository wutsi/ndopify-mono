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
 * One agent's pending photo-upload selection: the DRAFT listing the agent chose for `/photos`, the opaque channel id
 * of the current batch acknowledgement and how many photos that batch has added and how many it refused at the
 * 20-photo cap. One active selection per tenant and agent (another listing choice replaces it and resets the
 * acknowledgement batch); the row is temporary and deleted on cancel, expiry or when the listing left draft.
 */
@Entity
@Table(name = "T_PHOTO_SELECTION")
data class PhotoSelectionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
    @TenantId
    val tenantId: Long? = null,

    val agentId: Long = -1,
    val listingId: Long = -1,
    val photoAckMessageId: Long? = null,
    val photoAckCount: Int = 0,
    val photoRefusedCount: Int = 0,

    // Optimistic locking: a write based on a stale read fails instead of silently overwriting the change
    @Version
    val version: Long? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
)
