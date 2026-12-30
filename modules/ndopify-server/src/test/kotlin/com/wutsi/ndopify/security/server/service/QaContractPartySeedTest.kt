package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.platform.mail.verification.EmailAddress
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
class QaContractPartySeedTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        private const val DOMAIN = "qa.example"
        private const val EMAIL = "contract-party@$DOMAIN"
    }

    @Autowired private lateinit var jdbc: JdbcTemplate

    @Autowired private lateinit var dataSource: DataSource

    @Test
    fun `AC5 - the TEST seed creates the contract-party QA persona with E-signature access and its confirmed address`() {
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
            "1|Marc|Locataire (fictif)|PENDING_VERIFICATION",
            listOf(party["tenant_id"], party["first_name"], party["last_name"], party["kyc_status"])
                .joinToString("|"),
        )
        val partyId = (party["id"] as Number).toLong()

        val customer = jdbc.queryForMap(
            "SELECT tenant_id, whatsapp_number FROM T_CUSTOMER WHERE party_id = ?",
            partyId,
        )
        assertEquals("1|+237699000004", "${customer["tenant_id"]}|${customer["whatsapp_number"]}")

        val membership = jdbc.queryForMap(
            "SELECT m.tenant_id, m.deleted, u.email, m.party_id FROM T_MEMBERSHIP m " +
                "JOIN T_USER u ON u.id = m.user_id WHERE m.party_id = ?",
            partyId,
        )
        assertEquals("1|false|$EMAIL|$partyId", listOf(membership["tenant_id"], membership["deleted"], membership["email"], membership["party_id"]).joinToString("|"))

        val applications = jdbc.queryForList(
            "SELECT a.code FROM T_USER_APPLICATION ua " +
                "JOIN T_MEMBERSHIP m ON m.id = ua.membership_id " +
                "JOIN T_APPLICATION a ON a.id = ua.application_id " +
                "WHERE m.party_id = ?",
            String::class.java,
            partyId,
        )
        assertEquals(listOf("e-signature"), applications)
        assertEquals(0, count("T_USER_APPLICATION_ROLE"))
        assertEquals(0, count("T_AGENT"))
        assertEquals(0, count("T_KYC_CASE"))
        assertEquals(0, count("T_KYC_IMAGE"))
        assertEquals(0, count("T_IDENTIFICATION"))
        assertEquals(0, count("T_PAYMENT_METHOD"))
        assertEquals(0, count("T_AUTH_FACTOR"))

        assertEquals(
            listOf(EmailAddress.hash("contract-party@$DOMAIN")),
            jdbc.queryForList("SELECT email_hash FROM T_CONFIRMED_EMAIL", String::class.java),
        )
    }

    @Test
    fun `AC5 - re-applying the seed keeps one account and one customer per persona`() {
        seed()
        val expected = mapOf(
            "T_USER" to 1,
            "T_PARTY" to 1,
            "T_CUSTOMER" to 1,
            "T_MEMBERSHIP" to 1,
            "T_USER_APPLICATION" to 1,
            "T_CONFIRMED_EMAIL" to 1,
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
        dataSource.connection.use { connection ->
            ScriptUtils.executeSqlScript(connection, ByteArrayResource(script().toByteArray()))
        }
    }

    private fun script(): String {
        val dir = File(requireNotNull(javaClass.classLoader.getResource("db/migration/test")).toURI())
        val files = dir.listFiles { file -> Regex("""V[0-9._]+__qa-contract-party\.sql""").matches(file.name) }!!
        assertEquals(1, files.size, "db/migration/test holds one qa-contract-party migration")
        return files.single().readText().replace("\${qaEmailDomain}", DOMAIN)
    }

    private fun count(table: String): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM $table", Int::class.java)!!
}
