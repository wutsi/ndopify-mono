package com.wutsi.ndopify.mandate.server.migration

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.test.context.jdbc.Sql
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals

/** #835's backfill of the visit fee from the contract to its mandate, then from the mandate to its visits. */
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/MandateVisitFeeBackfill.sql"])
class MandateVisitFeeBackfillTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        private const val SCRIPT = "db/migration/common/V55_0__mandate-visit-fee-backfill.sql"
    }

    @Autowired
    private lateinit var dataSource: DataSource

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private fun backfill() {
        ResourceDatabasePopulator(ClassPathResource(SCRIPT)).execute(dataSource)
    }

    private fun mandateFee(id: Long): Pair<Long, String> =
        jdbc.queryForObject(
            "SELECT visit_fee_amount, visit_fee_currency FROM T_MANDATE WHERE id = ?",
            { rs, _ -> rs.getLong(1) to rs.getString(2) },
            id,
        )!!

    private fun visitFee(id: Long): Pair<Long, String> =
        jdbc.queryForObject(
            "SELECT visit_fee_amount, visit_fee_currency FROM T_VISIT WHERE id = ?",
            { rs, _ -> rs.getLong(1) to rs.getString(2) },
            id,
        )!!

    @Test
    fun `AC8 - a contract's fee is copied to its mandate, a blank currency becoming the tenant's`() {
        backfill()

        assertEquals(5000L to "XAF", mandateFee(1))
        assertEquals(3000L to "XAF", mandateFee(2))
    }

    @Test
    fun `AC8 - a mandate without a contract fee keeps no fee`() {
        backfill()

        assertEquals(0L to "", mandateFee(3))
        assertEquals(0L to "", mandateFee(4))
    }

    @Test
    fun `AC8 - an existing visit takes its mandate's fee`() {
        backfill()

        assertEquals(5000L to "XAF", visitFee(1))
    }

    @Test
    fun `AC8 - running the backfill twice changes nothing`() {
        backfill()
        val before = (listOf(1L, 2L, 3L, 4L, 5L).map { mandateFee(it) }) + visitFee(1)

        backfill()

        val after = (listOf(1L, 2L, 3L, 4L, 5L).map { mandateFee(it) }) + visitFee(1)
        assertEquals(before, after)
        assertEquals(7000L to "XAF", mandateFee(5)) // already set: never overwritten by its contract's 5 000
    }
}
