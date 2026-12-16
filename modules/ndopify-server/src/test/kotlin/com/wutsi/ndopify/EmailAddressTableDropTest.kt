package com.wutsi.ndopify

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The #718 migration has dropped the e-mail verification cache.
 */
class EmailAddressTableDropTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `AC1 - the e-mail verification cache table is dropped`() {
        val count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM information_schema.tables " +
                "WHERE table_schema = DATABASE() AND table_name LIKE 'T\\_EMAIL%'",
            Int::class.java,
        )

        assertEquals(0, count)
    }
}
