package com.wutsi.ndopify

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.env.Environment
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("qa")
class TestEnvironmentIntegrationTest {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var environment: Environment

    @Test
    fun `AC2 - the qa Spring context runs on the JVM's own test schema`() {
        val schema = TestEnvironment.schemaName(TestEnvironment.worktreeRoot(), ProcessHandle.current().pid())

        assertEquals(schema, jdbc.queryForObject("SELECT DATABASE()", String::class.java))
        assertTrue(environment.getProperty("spring.datasource.url").orEmpty().contains("/$schema?"))
        val applied = jdbc.queryForObject(
            "SELECT COUNT(*) FROM information_schema.tables " +
                "WHERE table_schema = DATABASE() AND table_name = 'flyway_schema_history'",
            Int::class.java,
        )
        assertEquals(1, applied)
    }
}
