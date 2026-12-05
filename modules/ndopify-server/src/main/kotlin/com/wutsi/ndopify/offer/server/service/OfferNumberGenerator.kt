package com.wutsi.ndopify.offer.server.service

import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import java.time.Instant
import java.time.ZoneId

/**
 * Generates the offer numbers, `OFF-<year>-<sequence>` (ex: OFF-2026-000042): one sequence per tenant and year, in
 * T_OFFER_SEQUENCE. Must run in the transaction creating the offer: the increment locks the sequence's row until it
 * commits, and is undone if it rolls back, so the numbers have no gap.
 */
@Service
class OfferNumberGenerator(private val em: EntityManager) {
    companion object {
        const val PREFIX = "OFF"
    }

    fun generate(tenantId: Long, now: Instant, timeZone: ZoneId): String {
        val year = now.atZone(timeZone).year // The tenant's year: matters around New Year
        return "%s-%d-%06d".format(PREFIX, year, next(tenantId, year))
    }

    // One statement creates the year's sequence or increments it, so two first offers of a year can't race.
    // LAST_INSERT_ID(expr) is per connection: concurrent transactions never read each other's value
    private fun next(tenantId: Long, year: Int): Long {
        em.createNativeQuery(
            "INSERT INTO T_OFFER_SEQUENCE(tenant_id, year, value) " +
                "VALUES (:tenantId, :year, LAST_INSERT_ID(1)) " +
                "ON DUPLICATE KEY UPDATE value = LAST_INSERT_ID(value + 1)"
        )
            .setParameter("tenantId", tenantId)
            .setParameter("year", year)
            .executeUpdate()
        return (em.createNativeQuery("SELECT LAST_INSERT_ID()").singleResult as Number).toLong()
    }
}
