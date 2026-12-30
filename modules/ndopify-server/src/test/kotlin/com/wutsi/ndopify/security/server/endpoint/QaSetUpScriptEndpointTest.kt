package com.wutsi.ndopify.security.server.endpoint

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import org.jsoup.parser.Parser
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaSetUpScriptEndpoint.sql"])
class QaSetUpScriptEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    companion object {
        private const val STORY = 954
        private const val SECRET = "qa-sign-in-secret-not-for-prod"
        private const val EMAIL_DOMAIN = "qa.invalid"
        private const val PARTNER_CENTRAL_URL = "https://ndopify-partner-central-test.example"
        private const val CONTRACT_PARTY_PARTY_ID = 141L
        private const val BUSY_AGENT_ID = 1401L
        private const val BUSY_AGENT_PARTY_ID = 142L
        private const val CUSTOMER_ID = 41L
        private const val LABEL = "Vérification QA #954 (fictif)"
        private const val COMMAND_TIMEOUT_SECONDS = 120L

        // The server's local storage, shared with the servlet that serves the contract content the command downloads
        private val storageDir: Path = Files.createTempDirectory("qa-setup-storage")

        @JvmStatic
        @DynamicPropertySource
        fun storageProperties(registry: DynamicPropertyRegistry) {
            registry.add("ndopify.storage.local.directory") { storageDir.toString() }
        }
    }

    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var contractPartyDao: ContractPartyRepository

    @MockitoBean
    private lateinit var storageProvider: StorageServiceProvider

    @BeforeTest
    fun setUpStorage() {
        doReturn(StorageServiceLocal(storageDir.toString(), "/storage", port)).whenever(storageProvider).get()
    }

    @Test
    fun `AC1 - the set-up command creates and signs a Mandate labelled for the story through the product`() {
        val run = runSetup()

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        val mandateId = printedValue(run.stdout, "mandate").toLong()
        val contractId = printedValue(run.stdout, "contract")
        assertEquals(LABEL, printedValue(run.stdout, "label"))

        val mandate = jdbc.queryForMap("SELECT * FROM T_MANDATE WHERE id = ?", mandateId)
        assertEquals("APPROVED", mandate["status"])
        assertEquals("LISTING", mandate["mandate_type"])
        assertEquals("RENTAL", mandate["listing_type"])
        assertEquals(9520001L, (mandate["city_id"] as Number).toLong())
        assertEquals(LABEL, mandate["comments"])
        assertEquals(BUSY_AGENT_ID, (mandate["agent_id"] as Number).toLong())
        assertEquals(contractId, mandate["contract_id"])
        assertEquals(CUSTOMER_ID, (mandate["customer_id"] as Number).toLong())
        assertEquals(
            1,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_CUSTOMER WHERE party_id = ?",
                Int::class.java,
                CONTRACT_PARTY_PARTY_ID,
            ),
        )

        val assignments = jdbc.queryForList(
            "SELECT status FROM T_ASSIGNMENT WHERE mandate_id = ? AND agent_id = ?",
            String::class.java,
            mandateId,
            BUSY_AGENT_ID,
        )
        assertEquals(listOf("ACCEPTED"), assignments)

        val contract = contractDao.findById(contractId).get()
        assertEquals(ContractStatus.SIGNED, contract.status)
        assertNotNull(contract.contentHash)
        val parties = contractPartyDao.findByContract(contract)
        val signer = parties.single { it.role == ContractPartyRole.MANDATOR }
        assertEquals(CONTRACT_PARTY_PARTY_ID, signer.partyId)
        assertTrue(signer.signed)
        assertEquals(ContractHasher.signatureHash(contract, signer), signer.signatureHash)
        assertFalse(parties.single { it.role == ContractPartyRole.AGENT }.signatureRequired)
    }

    @Test
    fun `AC5 - every template value reaches the created Mandate, so a contract change that breaks it fails here`() {
        val template = readTemplate()
        val run = runSetup()

        assertEquals(0, run.exitCode, run.output)
        val mandateId = printedValue(run.stdout, "mandate").toLong()
        val contractId = printedValue(run.stdout, "contract")

        val stored = jdbc.queryForObject(
            "SELECT city_id, property_category, mandate_type, listing_type, property_type, furniture_type, rooms, " +
                "parkings, area, water_tank, electricity_meter, road_paved, security_guard, price, " +
                "price_periodicity_type, currency_code, security_deposit, advance_rent, lease_term, notice_period, " +
                "moving_period, preferred_contact_period, comments FROM T_MANDATE WHERE id = ?",
            { rs, _ ->
                mapOf<String, Any>(
                    "cityId" to rs.getLong("city_id"),
                    "propertyCategory" to rs.getString("property_category"),
                    "mandateType" to rs.getString("mandate_type"),
                    "listingType" to rs.getString("listing_type"),
                    "propertyType" to rs.getString("property_type"),
                    "furnitureType" to rs.getString("furniture_type"),
                    "rooms" to rs.getString("rooms"),
                    "parkings" to rs.getString("parkings"),
                    "area" to rs.getInt("area"),
                    "waterTank" to rs.getBoolean("water_tank"),
                    "electricityMeter" to rs.getBoolean("electricity_meter"),
                    "roadPaved" to rs.getBoolean("road_paved"),
                    "securityGuard" to rs.getBoolean("security_guard"),
                    "priceAmount" to rs.getLong("price"),
                    "pricePeriodicity" to rs.getString("price_periodicity_type"),
                    "priceCurrency" to rs.getString("currency_code"),
                    "securityDeposit" to rs.getInt("security_deposit"),
                    "advanceRent" to rs.getInt("advance_rent"),
                    "leaseTerm" to rs.getInt("lease_term"),
                    "noticePeriod" to rs.getInt("notice_period"),
                    "movingPeriod" to rs.getString("moving_period"),
                    "preferredContactPeriod" to rs.getString("preferred_contact_period"),
                    "comments" to rs.getString("comments"),
                )
            },
            mandateId,
        )
        val expected = mapOf<String, Any>(
            "cityId" to template["cityId"].asLong(),
            "propertyCategory" to template["propertyCategory"].asText(),
            "mandateType" to template["mandateType"].asText(),
            "listingType" to template["listingType"].asText(),
            "propertyType" to template["propertyType"].asText(),
            "furnitureType" to template["furnitureType"].asText(),
            "rooms" to template["rooms"].asText(),
            "parkings" to template["parkings"].asText(),
            "area" to template["area"].asInt(),
            "waterTank" to template["waterTank"].asBoolean(),
            "electricityMeter" to template["electricityMeter"].asBoolean(),
            "roadPaved" to template["roadPaved"].asBoolean(),
            "securityGuard" to template["securityGuard"].asBoolean(),
            "priceAmount" to template["price"]["amount"].asLong(),
            "pricePeriodicity" to template["price"]["periodicity"].asText(),
            "priceCurrency" to template["price"]["currency"].asText(),
            "securityDeposit" to template["securityDeposit"].asInt(),
            "advanceRent" to template["advanceRent"].asInt(),
            "leaseTerm" to template["leaseTerm"].asInt(),
            "noticePeriod" to template["noticePeriod"].asInt(),
            "movingPeriod" to template["movingPeriod"].asText(),
            "preferredContactPeriod" to template["preferredContactPeriod"].asText(),
            "comments" to template["comments"].asText(),
        )
        assertEquals(expected, stored)

        val neighbourhoods = jdbc.queryForList(
            "SELECT neighborhood_id FROM T_MANDATE_NEIGHBORHOOD WHERE mandate_id = ?",
            Long::class.java,
            mandateId,
        )
        assertEquals(template["neighbourhoodIds"].map { it.asLong() }, neighbourhoods)

        val customer = jdbc.queryForObject(
            "SELECT p.first_name, p.last_name, p.email, c.whatsapp_number FROM T_CUSTOMER c " +
                "JOIN T_PARTY p ON p.id = c.party_id WHERE c.id = (SELECT customer_id FROM T_MANDATE WHERE id = ?)",
            { rs, _ ->
                listOf(
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("email"),
                    rs.getString("whatsapp_number"),
                )
            },
            mandateId,
        )
        assertEquals(
            listOf(
                template["firstName"].asText(),
                template["lastName"].asText(),
                template["email"].asText(),
                template["whatsappNumber"].asText(),
            ),
            customer,
        )

        val contract = contractDao.findById(contractId).get()
        val content = Parser.unescapeEntities(contentOf(contract.contentUrl!!), false)
        assertTrue(content.contains(LABEL), "the signed contract's content does not carry the label")
    }

    @Test
    fun `AC2 - the set-up first ends every open QA-labelled leftover of any story`() {
        insertMandate(901, MandateStatus.PENDING_ASSIGNMENT, "Vérification QA #900 (fictif)")
        insertAssignment(901, 901, BUSY_AGENT_ID, "PENDING")
        insertContract("qa-c-902", ContractStatus.SIGNED)
        insertMandate(
            902,
            MandateStatus.APPROVED,
            "Vérification QA #901 (fictif)",
            agentId = BUSY_AGENT_ID,
            contractId = "qa-c-902",
        )
        insertAssignment(902, 902, BUSY_AGENT_ID, "ACCEPTED")
        insertContract("qa-c-plain", ContractStatus.SIGNED)
        insertMandate(
            903,
            MandateStatus.APPROVED,
            "Portail bleu",
            agentId = BUSY_AGENT_ID,
            contractId = "qa-c-plain",
        )
        insertAssignment(903, 903, BUSY_AGENT_ID, "ACCEPTED")

        val run = runSetup()

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.stdout.contains("ended leftover mandate: 901"), run.stdout)
        assertTrue(run.stdout.contains("ended leftover mandate: 902"), run.stdout)
        assertEquals("CANCELLED", status("T_MANDATE", 901))
        assertEquals("CANCELLED", status("T_MANDATE", 902))
        assertEquals("CANCELLED", contractStatus("qa-c-902"))
        assertNotEquals("PENDING", assignmentStatus(901))
        assertEquals("APPROVED", status("T_MANDATE", 903))
        assertEquals("SIGNED", contractStatus("qa-c-plain"))
        val newMandateId = printedValue(run.stdout, "mandate").toLong()
        assertEquals("APPROVED", status("T_MANDATE", newMandateId))
    }

    @Test
    fun `AC3 - another verified Agent in a reserved city stops the set-up before it creates anything`() {
        insertVerifiedAgent(77, "intruder@qa.invalid", 9520001)

        assertReservedCityStopsSetUp(9520001, 77)
    }

    @Test
    fun `AC3 - another verified Agent in Ville Test Nouvelle stops the set-up before it creates anything`() {
        insertVerifiedAgent(78, "intruder@qa.invalid", 9520002)

        assertReservedCityStopsSetUp(9520002, 78)
    }

    @Test
    fun `AC3 - a reserved city without its QA persona as its only verified Agent stops the set-up`() {
        jdbc.update("UPDATE T_PARTY SET kyc_status = 'REJECTED' WHERE id = ?", BUSY_AGENT_PARTY_ID)

        val run = runSetup()

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains("9520001"), run.output)
        assertEquals(0, mandateCount())
    }

    @Test
    fun `AC4 - the clean-up ends the story's open QA-labelled Mandates and leaves the others`() {
        val setup = runSetup()
        assertEquals(0, setup.exitCode, setup.output)
        val mandateId = printedValue(setup.stdout, "mandate").toLong()
        val contractId = printedValue(setup.stdout, "contract")
        insertMandate(911, MandateStatus.APPROVED, "Vérification QA #901 (fictif)", agentId = BUSY_AGENT_ID)
        insertAssignment(911, 911, BUSY_AGENT_ID, "ACCEPTED")
        insertMandate(912, MandateStatus.APPROVED, "Portail bleu", agentId = BUSY_AGENT_ID)
        insertAssignment(912, 912, BUSY_AGENT_ID, "ACCEPTED")

        val run = runCleanup()

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.stdout.contains("ended mandate: $mandateId"), run.stdout)
        assertEquals("CANCELLED", status("T_MANDATE", mandateId))
        assertEquals("CANCELLED", contractStatus(contractId))
        assertEquals(
            0,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_ASSIGNMENT WHERE mandate_id = ? AND status = 'PENDING'",
                Int::class.java,
                mandateId,
            ),
        )
        assertEquals("APPROVED", status("T_MANDATE", 911))
        assertEquals("APPROVED", status("T_MANDATE", 912))

        val again = runCleanup()

        assertEquals(0, again.exitCode, again.output)
        assertNoSecretOrToken(again)
        assertTrue(again.stdout.contains("nothing to end"), again.stdout)
    }

    @Test
    fun `AC4 - the clean-up ends a Mandate left midway through a set-up, whatever the check's result`() {
        insertMandate(921, MandateStatus.PENDING_ASSIGNMENT, LABEL)
        insertAssignment(921, 921, BUSY_AGENT_ID, "PENDING")
        insertContract("qa-c-922", ContractStatus.PENDING_SIGNATURE)
        insertMandate(
            922,
            MandateStatus.PENDING_APPROVAL,
            LABEL,
            agentId = BUSY_AGENT_ID,
            contractId = "qa-c-922",
        )
        insertAssignment(922, 922, BUSY_AGENT_ID, "ACCEPTED")

        val run = runCleanup()

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.stdout.contains("ended mandate: 921"), run.stdout)
        assertTrue(run.stdout.contains("ended mandate: 922"), run.stdout)
        assertEquals("CANCELLED", status("T_MANDATE", 921))
        assertEquals("CANCELLED", status("T_MANDATE", 922))
        assertEquals("CANCELLED", contractStatus("qa-c-922"))
        assertNotEquals("PENDING", assignmentStatus(921))
    }

    private fun readTemplate(): JsonNode =
        ObjectMapper().readTree(
            File("../../scripts/qa-templates/signed-mandate.json").readText()
                .replace("{{story}}", STORY.toString())
                .replace("{{qaEmailDomain}}", EMAIL_DOMAIN),
        )

    private fun contentOf(url: String): String {
        val connection = URI(url).toURL().openConnection()
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        return connection.getInputStream().use { it.readBytes() }.toString(Charsets.UTF_8)
    }

    private data class Run(val exitCode: Int, val stdout: String, val stderr: String) {
        val output: String get() = "$stdout\n$stderr"
    }

    private fun commandArgs(story: Int = STORY) =
        listOf(story.toString(), "http://localhost:$port", PARTNER_CENTRAL_URL)

    private fun runSetup(story: Int = STORY): Run = run("qa-setup.py", commandArgs(story))

    private fun runCleanup(story: Int = STORY): Run =
        run("qa-cleanup.py", commandArgs(story), mapOf("QA_SIGN_IN_SECRET" to SECRET))

    private fun run(
        script: String,
        args: List<String>,
        env: Map<String, String> = mapOf("QA_SIGN_IN_SECRET" to SECRET, "QA_EMAIL_DOMAIN" to EMAIL_DOMAIN),
    ): Run {
        val builder = ProcessBuilder(listOf("python3", "../../scripts/$script") + args)
        builder.environment().remove("QA_SIGN_IN_SECRET")
        builder.environment().remove("QA_EMAIL_DOMAIN")
        builder.environment().putAll(env)
        val process = builder.start()
        val stdout = process.inputStream.bufferedReader().use { it.readText() }
        val stderr = process.errorStream.bufferedReader().use { it.readText() }
        assertTrue(process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS), "$script timed out")
        return Run(process.exitValue(), stdout, stderr)
    }

    private fun printedValue(stdout: String, key: String): String {
        val line = stdout.lines().map { it.trim() }.firstOrNull { it.startsWith("$key: ") }
        assertNotNull(line, "the output has no '$key: ' line: $stdout")
        return line.removePrefix("$key: ")
    }

    private fun assertNoSecretOrToken(run: Run) {
        listOf(run.stdout, run.stderr).forEach { text ->
            assertFalse(text.contains(SECRET), "the output leaks the secret: $text")
            assertFalse(text.contains("eyJ"), "the output leaks a token: $text")
        }
    }

    private fun status(table: String, id: Long): String =
        jdbc.queryForObject("SELECT status FROM $table WHERE id = ?", String::class.java, id)!!

    private fun contractStatus(id: String): String =
        jdbc.queryForObject("SELECT status FROM T_CONTRACT WHERE id = ?", String::class.java, id)!!

    private fun assignmentStatus(id: Long): String =
        jdbc.queryForObject("SELECT status FROM T_ASSIGNMENT WHERE id = ?", String::class.java, id)!!

    private fun mandateCount(): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM T_MANDATE", Int::class.java)!!

    private fun insertMandate(
        id: Long,
        status: MandateStatus,
        comments: String?,
        agentId: Long? = null,
        contractId: String? = null,
    ) {
        jdbc.update(
            "INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, contract_id, city_id, status, mandate_type, " +
                "listing_type, property_category, price, currency_code, comments) " +
                "VALUES (?, 1, ?, ?, ?, 9520001, ?, 'LISTING', 'RENTAL', 'RESIDENTIAL', 150000, 'XAF', ?)",
            id,
            CUSTOMER_ID,
            agentId,
            contractId,
            status.name,
            comments,
        )
    }

    private fun insertAssignment(id: Long, mandateId: Long, agentId: Long, status: String) {
        jdbc.update(
            "INSERT INTO T_ASSIGNMENT(id, tenant_id, mandate_id, agent_id, status, expires_at) " +
                "VALUES (?, 1, ?, ?, ?, '2099-01-01 00:00:00')",
            id,
            mandateId,
            agentId,
            status,
        )
    }

    private fun insertContract(id: String, status: ContractStatus, type: String = "LISTING") {
        jdbc.update(
            "INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months) VALUES (?, 1, ?, ?, ?, 6)",
            id,
            "QA-$id",
            type,
            status.name,
        )
    }

    private fun insertVerifiedAgent(agentId: Long, email: String, cityId: Long) {
        val partyId = 700 + agentId
        jdbc.update(
            "INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status) " +
                "VALUES (?, 1, ?, 'Autre', 'Agent (fictif)', 'VERIFIED')",
            partyId,
            email,
        )
        jdbc.update(
            "INSERT INTO T_AGENT(id, tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id) " +
                "VALUES (?, 1, ?, '+237699000099', 'INDEPENDANT', 'NOVICE', ?)",
            agentId,
            partyId,
            cityId,
        )
    }

    private fun assertReservedCityStopsSetUp(cityId: Long, agentId: Long) {
        val run = runSetup()

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains(cityId.toString()), run.output)
        assertTrue(run.output.contains(agentId.toString()), run.output)
        assertEquals(0, mandateCount())
    }
}
