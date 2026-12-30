package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.ByteArrayResource
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ScriptUtils
import org.springframework.test.context.jdbc.Sql
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql"])
class QaPersonasSeedTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        private const val MIGRATION = "db/migration/test/V65_0__qa-personas.sql"
        private const val DOMAIN = "qa.example"
        private val BUSY = "busy-agent@$DOMAIN"
        private val NEW = "new-agent@$DOMAIN"
        private val REJECTED = "rejected-agent@$DOMAIN"
    }

    @Autowired private lateinit var jdbc: JdbcTemplate

    @Autowired private lateinit var dataSource: DataSource

    @Test
    fun `AC7 - the TEST seed creates the three QA persona Agents with their KYC states and partner-central access`() {
        seed()

        val users = jdbc.queryForList("SELECT email FROM T_USER ORDER BY email", String::class.java)
        assertEquals(listOf(BUSY, NEW, REJECTED), users)

        assertEquals(
            "Brigitte|Occupée (fictif)|VERIFIED",
            partyOf(BUSY),
        )
        assertEquals("Nadine|Nouvelle (fictif)|VERIFIED", partyOf(NEW))
        assertEquals("Rémi|Refusé (fictif)|REJECTED", partyOf(REJECTED))

        assertEquals(
            3,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_MEMBERSHIP m JOIN T_USER u ON u.id = m.user_id " +
                    "WHERE m.tenant_id = 1 AND m.deleted = false AND u.email LIKE '%@$DOMAIN'",
                Int::class.java,
            ),
        )

        // Partner Central access only, and no role: the personas never reach the admin console
        assertEquals(
            3,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_USER_APPLICATION ua JOIN T_MEMBERSHIP m ON m.id = ua.membership_id " +
                    "JOIN T_APPLICATION a ON a.id = ua.application_id JOIN T_USER u ON u.id = m.user_id " +
                    "WHERE a.code = 'partner-central' AND u.email LIKE '%@$DOMAIN'",
                Int::class.java,
            ),
        )
        assertEquals(3, count("T_USER_APPLICATION"))
        assertEquals(0, count("T_USER_APPLICATION_ROLE"))
        assertEquals(0, count("T_KYC_IMAGE"))
        assertEquals(0, count("T_IDENTIFICATION"))
        assertEquals(0, count("T_PAYMENT_METHOD"))
        assertEquals(0, count("T_AUTH_FACTOR"))

        // Agents: independent, their phone numbers, joined_at only for the verified ones
        assertEquals(3, count("T_AGENT"))
        assertEquals(
            "INDEPENDANT|INTERMEDIATE|+237699000003|true",
            agentOf(BUSY),
        )
        assertEquals("INDEPENDANT|NOVICE|+237699000001|true", agentOf(NEW))
        assertEquals("INDEPENDANT|NOVICE|+237699000002|false", agentOf(REJECTED))

        // KYC cases
        assertEquals("VERIFIED|null", kycCaseOf("qa-kyc-busy-agent"))
        assertEquals("VERIFIED|null", kycCaseOf("qa-kyc-new-agent"))
        assertEquals("REJECTED|IDENTIFICATION_REJECTED", kycCaseOf("qa-kyc-rejected-agent"))
    }

    @Test
    fun `AC8 - busy-agent and new-agent are each the only verified Agent of a reserved city`() {
        seed()

        val locations = jdbc.query(
            "SELECT id, parent_fk, name, ascii_name, type, country FROM T_LOCATION ORDER BY id",
        ) { rs, _ ->
            listOf(
                rs.getLong("id").toString(),
                rs.getObject("parent_fk")?.toString() ?: "null",
                rs.getString("name"),
                rs.getString("ascii_name"),
                rs.getString("type"),
                rs.getString("country"),
            ).joinToString("|")
        }
        assertEquals(
            listOf(
                "9520001|null|Ville Test Occupée|Ville-Test-Occupee|CITY|CM",
                "9520002|null|Ville Test Nouvelle|Ville-Test-Nouvelle|CITY|CM",
                "9520011|9520001|Quartier Test Occupé 1|Quartier-Test-Occupe-1|NEIGHBORHOOD|CM",
                "9520012|9520001|Quartier Test Occupé 2|Quartier-Test-Occupe-2|NEIGHBORHOOD|CM",
                "9520021|9520002|Quartier Test Nouveau|Quartier-Test-Nouveau|NEIGHBORHOOD|CM",
            ),
            locations,
        )

        assertEquals(9520001L, cityOf(BUSY))
        assertEquals(listOf(9520011L, 9520012L), neighborhoodsOf(BUSY))
        assertEquals(9520001L, cityOf(REJECTED))
        assertEquals(listOf(9520011L), neighborhoodsOf(REJECTED))
        assertEquals(9520002L, cityOf(NEW))
        assertEquals(listOf(9520021L), neighborhoodsOf(NEW))

        assertEquals(listOf(BUSY), verifiedAgentsOf(9520001L))
        assertEquals(listOf(NEW), verifiedAgentsOf(9520002L))
    }

    @Test
    fun `AC7 - re-applying the seed keeps one account and one agent per persona`() {
        seed()
        val expected = mapOf(
            "T_USER" to 3,
            "T_PARTY" to 3,
            "T_MEMBERSHIP" to 3,
            "T_USER_APPLICATION" to 3,
            "T_AGENT" to 3,
            "T_AGENT_NEIGHBORHOOD" to 4,
            "T_KYC_CASE" to 3,
            "T_LOCATION" to 5,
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
        val sql = ClassPathResource(MIGRATION).inputStream.use { it.readBytes().decodeToString() }
            .replace("\${qaEmailDomain}", DOMAIN)
        dataSource.connection.use { connection ->
            ScriptUtils.executeSqlScript(connection, ByteArrayResource(sql.toByteArray()))
        }
    }

    private fun count(table: String): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM $table", Int::class.java)!!

    private fun partyOf(email: String): String {
        val row = jdbc.queryForMap(
            "SELECT p.first_name, p.last_name, p.kyc_status FROM T_PARTY p " +
                "WHERE p.tenant_id = 1 AND p.email = ?",
            email,
        )
        return listOf(row["first_name"], row["last_name"], row["kyc_status"]).joinToString("|")
    }

    private fun agentOf(email: String): String {
        val row = jdbc.queryForMap(
            "SELECT a.agent_type, a.experience_level, a.whatsapp_number, a.joined_at " +
                "FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id WHERE p.email = ?",
            email,
        )
        return listOf(row["agent_type"], row["experience_level"], row["whatsapp_number"], row["joined_at"] != null)
            .joinToString("|")
    }

    private fun kycCaseOf(id: String): String {
        val row = jdbc.queryForMap("SELECT status, error_code FROM T_KYC_CASE WHERE id = ?", id)
        return listOf(row["status"], row["error_code"] ?: "null").joinToString("|")
    }

    private fun cityOf(email: String): Long? =
        jdbc.queryForObject(
            "SELECT a.city_id FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id WHERE p.email = ?",
            Long::class.java,
            email,
        )

    private fun neighborhoodsOf(email: String): List<Long> =
        jdbc.queryForList(
            "SELECT nb.neighborhood_id FROM T_AGENT_NEIGHBORHOOD nb JOIN T_AGENT a ON a.id = nb.agent_id " +
                "JOIN T_PARTY p ON p.id = a.party_id WHERE p.email = ? ORDER BY nb.neighborhood_id",
            Long::class.java,
            email,
        ).filterNotNull()

    private fun verifiedAgentsOf(cityId: Long): List<String> =
        jdbc.queryForList(
            "SELECT u.email FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id " +
                "JOIN T_MEMBERSHIP m ON m.party_id = p.id JOIN T_USER u ON u.id = m.user_id " +
                "WHERE p.tenant_id = 1 AND a.city_id = ? AND p.kyc_status = 'VERIFIED' ORDER BY u.email",
            String::class.java,
            cityId,
        ).filterNotNull()
}
