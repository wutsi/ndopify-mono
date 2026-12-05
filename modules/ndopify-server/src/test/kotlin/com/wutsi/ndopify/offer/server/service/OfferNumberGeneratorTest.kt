package com.wutsi.ndopify.offer.server.service

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.time.Year
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The OFF-<year>-<sequence> number: one sequence per tenant and year, in the tenant's time zone, with no gap. */
@SpringBootTest
@ActiveProfiles("qa")
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferNumberGeneratorTest.sql"])
class OfferNumberGeneratorTest {
    @Autowired
    private lateinit var generator: OfferNumberGenerator

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    private val zone = ZoneId.of("Africa/Douala")
    private val year = Year.now(zone).value

    private fun generate(tenantId: Long, now: Instant = Instant.now()): String {
        val tx = TransactionTemplate(transactionManager)
        return tx.execute { generator.generate(tenantId, now, zone) }!!
    }

    @Test
    fun `one sequence per tenant and year`() {
        assertEquals("OFF-$year-000001", generate(1L))
        assertEquals("OFF-$year-000002", generate(1L))
        assertEquals("OFF-$year-000001", generate(2L))
        assertEquals("OFF-$year-000003", generate(1L))
    }

    @Test
    fun `a rollback leaves no gap`() {
        val tx = TransactionTemplate(transactionManager)
        assertFailsWith<IllegalStateException> {
            tx.executeWithoutResult {
                generator.generate(1L, Instant.now(), zone)
                throw IllegalStateException("rollback")
            }
        }

        assertEquals("OFF-$year-000001", generate(1L))
    }

    @Test
    fun `year of the tenant time zone`() {
        // Still 2026 in UTC, already 2027 in Douala (UTC+1)
        assertEquals("OFF-2027-000001", generate(1L, Instant.parse("2026-12-31T23:30:00Z")))
    }
}
