package com.wutsi.ndopify.onboarding.server.domain

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.util.Date

/**
 * One temporary property photo attached to an onboarding draft, stored under a non-public draft prefix and kept in
 * the order it was sent. Deleted with its draft on confirmation or restart, and purged by the draft TTL job; it is
 * never exposed through a public URL.
 */
@Entity
@Table(name = "T_ONBOARDING_DRAFT_PHOTO")
data class OnboardingDraftPhotoEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
    @TenantId
    val tenantId: Long? = null,

    val draftId: Long = -1,
    val path: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0,
    val createdAt: Date = Date(),
)
