package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ByteArrayResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ScriptUtils
import org.springframework.test.context.jdbc.Sql
import java.io.File
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql"])
class QaSecondAgentSeedTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        private const val DOMAIN = "qa.example"
        private const val EMAIL = "second-agent@$DOMAIN"
    }

    @Autowired private lateinit var jdbc: JdbcTemplate

    @Autowired private lateinit var dataSource: DataSource

    @Test
    fun `AC1 - the TEST seed creates the second-agent QA persona as a verified Agent of Ville Test Occupée`() {
        seed()

        assertEquals(
            listOf(EMAIL),
            jdbc.queryForList("SELECT email FROM T_USER", String::class.java),
        )
        val party = jdbc.queryForMap(
            "SELECT id, tenant_id, first_name, last_name, kyc_status FROM T_PARTY WHERE email = ?",
            EMAIL,
        )
        assertEquals(
            "1|Claire|Partagée (fictif)|VERIFIED",
            listOf(party["tenant_id"], party["first_name"], party["last_name"], party["kyc_status"])
                .joinToString("|"),
        )
        val partyId = (party["id"] as Number).toLong()

        val membership = jdbc.queryForMap(
            "SELECT m.tenant_id, m.deleted, u.email, m.party_id FROM T_MEMBERSHIP m " +
                "JOIN T_USER u ON u.id = m.user_id WHERE m.party_id = ?",
            partyId,
        )
        assertEquals(
            "1|false|$EMAIL|$partyId",
            listOf(membership["tenant_id"], membership["deleted"], membership["email"], membership["party_id"])
                .joinToString("|"),
        )

        val applications = jdbc.queryForList(
            "SELECT a.code FROM T_USER_APPLICATION ua " +
                "JOIN T_MEMBERSHIP m ON m.id = ua.membership_id " +
                "JOIN T_APPLICATION a ON a.id = ua.application_id " +
                "WHERE m.party_id = ?",
            String::class.java,
            partyId,
        )
        assertEquals(listOf("partner-central"), applications)
        assertEquals(0, count("T_USER_APPLICATION_ROLE"))
        assertEquals(0, count("T_CUSTOMER"))
        assertEquals(0, count("T_IDENTIFICATION"))
        assertEquals(0, count("T_KYC_IMAGE"))
        assertEquals(0, count("T_PAYMENT_METHOD"))
        assertEquals(0, count("T_AUTH_FACTOR"))

        val agent = jdbc.queryForMap(
            "SELECT id, tenant_id, city_id, agent_type, experience_level, whatsapp_number " +
                "FROM T_AGENT WHERE party_id = ?",
            partyId,
        )
        assertEquals(
            "1|9520001|INDEPENDANT|INTERMEDIATE|+237699000006",
            listOf(
                agent["tenant_id"],
                agent["city_id"],
                agent["agent_type"],
                agent["experience_level"],
                agent["whatsapp_number"],
            ).joinToString("|"),
        )
        assertEquals(
            listOf(9520011L, 9520012L),
            jdbc.queryForList(
                "SELECT neighborhood_id FROM T_AGENT_NEIGHBORHOOD WHERE agent_id = ? ORDER BY neighborhood_id",
                Long::class.java,
                (agent["id"] as Number).toLong(),
            ),
        )
        assertEquals(
            "VERIFIED|null",
            jdbc.queryForMap("SELECT status, error_code FROM T_KYC_CASE WHERE id = 'qa-kyc-second-agent'")
                .let { "${it["status"]}|${it["error_code"]}" },
        )
    }

    @Test
    fun `AC1 - re-applying the seed keeps one account, one Agent and two neighbourhoods`() {
        seed()
        val expected = mapOf(
            "T_USER" to 1,
            "T_PARTY" to 1,
            "T_MEMBERSHIP" to 1,
            "T_USER_APPLICATION" to 1,
            "T_AGENT" to 1,
            "T_AGENT_NEIGHBORHOOD" to 2,
            "T_KYC_CASE" to 1,
            "T_LOCATION" to 3,
        )
        expected.forEach { (table, rows) -> assertEquals(rows, count(table), table) }

        seed()

        expected.forEach { (table, rows) -> assertEquals(rows, count(table), table) }
    }

    private fun seed() {
        jdbc.update(
            "INSERT INTO T_TENANT(id, active, name, domain_name, locales, country_code) " +
                "SELECT 1, true, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM' FROM DUAL " +
                "WHERE NOT EXISTS (SELECT 1 FROM T_TENANT WHERE id = 1)",
        )
        jdbc.update(
            "INSERT INTO T_LOCATION(id, parent_fk, name, ascii_name, type, country) " +
                "SELECT 9520001, NULL, 'Ville Test Occupée', 'Ville-Test-Occupee', 'CITY', 'CM' FROM DUAL " +
                "WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520001)",
        )
        jdbc.update(
            "INSERT INTO T_LOCATION(id, parent_fk, name, ascii_name, type, country) " +
                "SELECT 9520011, 9520001, 'Quartier Test Occupé 1', 'Quartier-Test-Occupe-1', 'NEIGHBORHOOD', 'CM' " +
                "FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520011)",
        )
        jdbc.update(
            "INSERT INTO T_LOCATION(id, parent_fk, name, ascii_name, type, country) " +
                "SELECT 9520012, 9520001, 'Quartier Test Occupé 2', 'Quartier-Test-Occupe-2', 'NEIGHBORHOOD', 'CM' " +
                "FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520012)",
        )
        dataSource.connection.use { connection ->
            ScriptUtils.executeSqlScript(connection, ByteArrayResource(script().toByteArray()))
        }
    }

    private fun script(): String {
        val dir = File(requireNotNull(javaClass.classLoader.getResource("db/migration/test")).toURI())
        val files = dir.listFiles { file -> Regex("""V[0-9._]+__qa-second-agent\.sql""").matches(file.name) }!!
        assertEquals(1, files.size, "db/migration/test holds one qa-second-agent migration")
        return files.single().readText().replace("\${qaEmailDomain}", DOMAIN)
    }

    private fun count(table: String): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM $table", Int::class.java)!!
}
