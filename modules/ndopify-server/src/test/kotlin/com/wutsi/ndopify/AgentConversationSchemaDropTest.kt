package com.wutsi.ndopify

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The #865 migration has dropped the legacy e-mail conversation schema.
 */
class AgentConversationSchemaDropTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `AC1 - the legacy e-mail conversation schema is dropped`() {
        val tables = jdbc.queryForObject(
            "SELECT COUNT(*) FROM information_schema.tables " +
                "WHERE table_schema = DATABASE() AND table_name = 'T_AGENT_CONVERSATION'",
            Int::class.java,
        )
        val columns = jdbc.queryForObject(
            "SELECT COUNT(*) FROM information_schema.columns " +
                "WHERE table_schema = DATABASE() AND table_name = 'T_MANDATE' " +
                "AND column_name IN ('conversation_subject', 'conversation_message_id')",
            Int::class.java,
        )

        assertEquals(0, tables)
        assertEquals(0, columns)
    }
}
