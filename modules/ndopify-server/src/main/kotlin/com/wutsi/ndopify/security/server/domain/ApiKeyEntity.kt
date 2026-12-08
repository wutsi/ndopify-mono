package com.wutsi.ndopify.security.server.domain

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.util.Date

/**
 * A read-only operator key, tenant-scoped: one row per key holding only the SHA-256 hash of its secret, never the
 * plaintext. [scope] is `read-only` (the only scope v1 accepts); the state the API reports is computed from
 * [expiresAt] and [revokedAt], never stored.
 */
@Entity
@Table(name = "T_API_KEY")
data class ApiKeyEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate fills it from the current tenant on insert.
    @TenantId
    val tenantId: Long? = null,

    @ManyToOne
    @JoinColumn(name = "user_id")
    val user: UserEntity = UserEntity(),

    val label: String = "",
    val secretHash: String = "",
    val scope: String = "",
    val expiresAt: Date = Date(),
    val revokedAt: Date? = null,
    val createdAt: Date = Date(),
)
