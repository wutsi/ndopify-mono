package com.wutsi.ndopify.security.server.domain

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.Date

/**
 * An address confirmed by its owner, global (no tenant): written by a mandate confirmation and by a successful OTP
 * sign-in, and read before asking for another confirmation. The row keeps only the normalized address's SHA-256 hash,
 * never the plaintext address.
 */
@Entity
@Table(name = "T_CONFIRMED_EMAIL")
data class ConfirmedEmailEntity(
    @Id
    val emailHash: String = "",

    val confirmedAt: Date = Date(),
)
