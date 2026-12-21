package com.wutsi.ndopify.contract.server

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The #836 migration has dropped the contract's visit fee: it lives on the mandate and the visit since #835.
 */
class ContractVisitFeeColumnsDropTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `AC1 - the contract table has no visit-fee column`() {
        assertTrue(columns("%") > 0, "T_CONTRACT should exist")
        assertEquals(0, columns("visit\\_fee%"))
    }

    private fun columns(pattern: String): Int = jdbc.queryForObject(
        "SELECT COUNT(*) FROM information_schema.columns " +
            "WHERE table_schema = DATABASE() AND UPPER(table_name) = 'T_CONTRACT' AND column_name LIKE ?",
        Int::class.java,
        pattern,
    )!!
}
