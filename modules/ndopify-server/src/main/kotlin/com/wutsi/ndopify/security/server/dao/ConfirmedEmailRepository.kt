package com.wutsi.ndopify.security.server.dao

import com.wutsi.ndopify.security.server.domain.ConfirmedEmailEntity
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.Date

/**
 * The global, hash-only confirmed-address store. The single-statement upsert makes concurrent confirmations of one
 * address idempotent; the first confirmation time is kept.
 */
interface ConfirmedEmailRepository : CrudRepository<ConfirmedEmailEntity, String> {
    @Modifying
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query(
        nativeQuery = true,
        value = """
            INSERT INTO T_CONFIRMED_EMAIL(email_hash, confirmed_at) VALUES (:emailHash, :confirmedAt)
            ON DUPLICATE KEY UPDATE confirmed_at = confirmed_at
        """,
    )
    fun upsert(emailHash: String, confirmedAt: Date)
}
