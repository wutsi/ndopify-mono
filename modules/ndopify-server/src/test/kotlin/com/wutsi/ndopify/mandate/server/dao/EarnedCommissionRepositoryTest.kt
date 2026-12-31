package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/mandate/EarnedCommissionRepositoryTest.sql",
    ],
)
class EarnedCommissionRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: EarnedCommissionRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `the record is read by mandate for the current tenant only`() {
        TenantContext.set(TENANT_ID)

        assertEquals(245_000L, dao.findByMandateId(1L)?.commissionAmount)
        assertNull(dao.findByMandateId(99L)) // Tenant 2's mandate is not found

        TenantContext.set(2L)
        assertNull(dao.findByMandateId(1L))
        assertEquals(1_000L, dao.findByMandateId(99L)?.commissionAmount)
    }

    @Test
    fun `the agent and closing date index exists`() {
        val count = jdbc.queryForObject(
            "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics " +
                "WHERE table_schema = DATABASE() AND table_name = 'T_EARNED_COMMISSION' " +
                "AND index_name = 'I_EARNED_COMMISSION_agent_closed'",
            Int::class.java,
        )

        assertEquals(1, count)
    }
}
