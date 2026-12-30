package com.wutsi.ndopify.security.server.endpoint

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.listing.server.job.ListingJobs
import com.wutsi.ndopify.listing.server.service.publisher.ListingContentGenerator
import com.wutsi.ndopify.listing.server.service.publisher.ListingContentInfo
import com.wutsi.ndopify.listing.server.service.verifier.ListingImageInfo
import com.wutsi.ndopify.listing.server.service.verifier.ListingImageInfoExtractor
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.jsoup.parser.Parser
import org.junit.jupiter.api.AfterAll
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaSetUpScriptEndpoint.sql"])
@TestPropertySource(properties = ["ndopify.listing.publish.require-owner-verification=false"])
class QaSetUpScriptEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    companion object {
        private const val STORY = 954
        private const val STORY_UNSIGNED_CONTRACT = 953
        private const val STORY_UNDER_OFFER = 936
        private const val SECRET = "qa-sign-in-secret-not-for-prod"
        private const val EMAIL_DOMAIN = "qa.invalid"
        private const val PARTNER_CENTRAL_URL = "https://ndopify-partner-central-test.example"
        private const val CONTRACT_PARTY_PARTY_ID = 141L
        private const val BUSY_AGENT_ID = 1401L
        private const val BUSY_AGENT_PARTY_ID = 142L
        private const val SECOND_AGENT_ID = 1404L
        private const val SECOND_AGENT_PARTY_ID = 146L
        private const val NEW_AGENT_ID = 1402L
        private const val NEW_AGENT_PARTY_ID = 143L
        private const val REJECTED_AGENT_PARTY_ID = 144L
        private const val BUYER_PARTY_ID = 145L
        private const val BUYER_CUSTOMER_ID = 42L
        private const val CUSTOMER_ID = 41L
        private const val LABEL = "Vérification QA #954 (fictif)"
        private const val STORY_936_LABEL = "Vérification QA #936 (fictif)"
        private const val MAILPIT_USER = "mailpit-user"
        private const val MAILPIT_PASSWORD = "mailpit-secret"
        private const val COMMAND_TIMEOUT_SECONDS = 180L

        // The server's local storage, shared with the servlet that serves the contract content the command downloads
        private val storageDir: Path = Files.createTempDirectory("qa-setup-storage")
        private val mailpit = MailpitStub()

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("ndopify.storage.local.directory") { storageDir.toString() }
            registry.add("ndopify.mail.mailpit.enabled") { "true" }
            registry.add("ndopify.mail.mailpit.url") { "http://127.0.0.1:${mailpit.port}" }
            registry.add("ndopify.mail.mailpit.user") { MAILPIT_USER }
            registry.add("ndopify.mail.mailpit.password") { MAILPIT_PASSWORD }
            registry.add("ndopify.mail.mailpit.qa-domain") { EMAIL_DOMAIN }
        }

        @JvmStatic
        @AfterAll
        fun stopMailpit() {
            mailpit.stop()
        }

        private val ENVIRONMENT_VARIABLES = listOf(
            "QA_SIGN_IN_SECRET",
            "QA_EMAIL_DOMAIN",
            "MAILPIT_SERVER_URL",
            "MAILPIT_USER",
            "MAILPIT_PASSWORD",
        )
    }

    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var contractPartyDao: ContractPartyRepository

    @Autowired
    private lateinit var jobs: ListingJobs

    @MockitoBean
    private lateinit var storageProvider: StorageServiceProvider

    @MockitoBean
    private lateinit var imageExtractor: ListingImageInfoExtractor

    @MockitoBean
    private lateinit var contentGenerator: ListingContentGenerator

    @BeforeTest
    fun setUpDoubles() {
        doReturn(StorageServiceLocal(storageDir.toString(), "/storage", port)).whenever(storageProvider).get()
        doReturn(
            ListingImageInfo(
                title = "Pièce (fictif)",
                description = "Photo (fictif)",
                valid = true,
                quality = 4,
                kind = "PHOTO",
            )
        ).whenever(imageExtractor).extract(any(), any())
        doReturn(
            ListingContentInfo(
                title = "Appartement à louer, 2 chambres, Ville Test Occupée (Quartier Test Occupé 1)",
                summary = "Appartement à louer (fictif)",
                description = "Appartement à louer (fictif)",
                heroImageId = null,
            )
        ).whenever(contentGenerator).generate(any())
        mailpit.clear()
    }

    @Test
    fun `AC1 - the set-up still creates and signs the signed Mandate for a story with no extra state`() {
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
    fun `AC2 - story 953 gets a second Mandate whose contract awaits contract-party's signature`() {
        val run = runSetup(STORY_UNSIGNED_CONTRACT)

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertEquals("Vérification QA #953 (fictif)", printedValue(run.stdout, "label"))
        assertEquals("APPROVED", status("T_MANDATE", printedValue(run.stdout, "mandate").toLong()))
        assertEquals("SIGNED", contractStatus(printedValue(run.stdout, "contract")))

        val unsignedMandateId = printedValue(run.stdout, "unsigned-mandate").toLong()
        val unsignedContractId = printedValue(run.stdout, "unsigned-contract")
        val unsignedLink = printedValue(run.stdout, "unsigned-link")

        val mandate = row("SELECT * FROM T_MANDATE WHERE id = ?", unsignedMandateId)
        assertEquals("PENDING_APPROVAL", mandate["status"])
        assertEquals("LISTING", mandate["mandate_type"])
        assertEquals("RENTAL", mandate["listing_type"])
        assertEquals("Vérification QA #953 (fictif)", mandate["comments"])
        assertEquals(CUSTOMER_ID, (mandate["customer_id"] as Number).toLong())
        assertEquals(BUSY_AGENT_ID, (mandate["agent_id"] as Number).toLong())
        assertEquals(unsignedContractId, mandate["contract_id"])

        val contract = contractDao.findById(unsignedContractId).get()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        val mandator = contractPartyDao.findByContract(contract).single { it.role == ContractPartyRole.MANDATOR }
        assertEquals(CONTRACT_PARTY_PARTY_ID, mandator.partyId)
        assertFalse(mandator.signed)
        assertEquals("/sign/${mandator.id}", unsignedLink)
    }

    @Test
    fun `AC3 - story 936 gets two rental Listing mandates Under offer, one awaiting its Lease agreement's signatures and one cancelled`() {
        val run = runSetup(STORY_UNDER_OFFER)

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertEquals(STORY_936_LABEL, printedValue(run.stdout, "label"))
        assertEquals("APPROVED", status("T_MANDATE", printedValue(run.stdout, "mandate").toLong()))
        assertEquals("SIGNED", contractStatus(printedValue(run.stdout, "contract")))

        val awaiting = printedState(run, "awaiting")
        val cancelled = printedState(run, "cancelled")

        mapOf("awaiting" to awaiting, "cancelled" to cancelled).forEach { (state, printed) ->
            val mandate = row("SELECT * FROM T_MANDATE WHERE id = ?", printed.mandateId)
            assertEquals("UNDER_OFFER", mandate["status"], state)
            assertEquals("LISTING", mandate["mandate_type"], state)
            assertEquals("RENTAL", mandate["listing_type"], state)
            assertEquals(STORY_936_LABEL, mandate["comments"], state)
            assertEquals(CUSTOMER_ID, (mandate["customer_id"] as Number).toLong(), state)
            assertEquals(BUSY_AGENT_ID, (mandate["agent_id"] as Number).toLong(), state)

            val listing = row("SELECT * FROM T_LISTING WHERE mandate_id = ?", printed.mandateId)
            assertEquals("PUBLISHED", listing["status"], state)

            val offer = row("SELECT * FROM T_OFFER WHERE id = ?", printed.offerId)
            assertEquals("OWNER_APPROVED", offer["status"], state)
            assertEquals(null, offer["closed_at"], state)
            assertEquals((listing["id"] as Number).toLong(), (offer["listing_id"] as Number).toLong(), state)
            val searchMandateId = (offer["mandate_id"] as Number).toLong()

            val search = row("SELECT * FROM T_MANDATE WHERE id = ?", searchMandateId)
            assertEquals("UNDER_OFFER", search["status"], state)
            assertEquals("SEARCH", search["mandate_type"], state)
            assertEquals("RENTAL", search["listing_type"], state)
            assertEquals(BUYER_CUSTOMER_ID, (search["customer_id"] as Number).toLong(), state)
            assertEquals(BUSY_AGENT_ID, (search["agent_id"] as Number).toLong(), state)
            assertEquals(STORY_936_LABEL, search["comments"], state)

            val match = row("SELECT * FROM T_MATCH WHERE id = ?", (offer["match_id"] as Number).toLong())
            assertEquals("ACCEPTED", match["status"], state)
            assertEquals(searchMandateId, (match["mandate_id"] as Number).toLong(), state)
            assertEquals((listing["id"] as Number).toLong(), (match["listing_id"] as Number).toLong(), state)

            val contract = contractDao.findById(printed.leaseId).get()
            assertEquals(ContractType.LEASE_AGREEMENT, contract.type, state)
            val parties = contractPartyDao.findByContract(contract)
            val owner = parties.single { it.role == ContractPartyRole.OWNER }
            val renter = parties.single { it.role == ContractPartyRole.RENTER }
            assertEquals(CONTRACT_PARTY_PARTY_ID, owner.partyId, state)
            assertEquals(BUYER_PARTY_ID, renter.partyId, state)
            assertEquals("/sign/${owner.id}", printed.ownerLink, state)
            assertEquals("/sign/${renter.id}", printed.renterLink, state)

            val lease = row("SELECT * FROM T_LEASE_AGREEMENT WHERE contract_id = ?", printed.leaseId)
            assertEquals(printed.offerId, (lease["offer_id"] as Number).toLong(), state)
            assertEquals(printed.mandateId, (lease["mandate_id"] as Number).toLong(), state)

            if (state == "awaiting") {
                assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status, state)
                assertTrue(owner.signed, state)
                assertFalse(renter.signed, state)
            } else {
                assertEquals(ContractStatus.CANCELLED, contract.status, state)
                assertFalse(owner.signed, state)
                assertFalse(renter.signed, state)
            }
        }
    }

    @Test
    fun `AC3 - story 936 stops the set-up with Mailpit's message when its search is refused`() {
        mailpit.searchError = 400 to "Error: no search query"

        val run = runSetup(STORY_UNDER_OFFER)

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains("HTTP 400 mailpit request failed: Error: no search query"), run.output)
    }

    @Test
    fun `AC3 - story 936 without the Mailpit variables stops the set-up before it creates anything`() {
        val run = runSetup(STORY_UNDER_OFFER, env = baseEnv())

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains("MAILPIT_SERVER_URL"), run.output)
        assertEquals(0, mandateCount())
    }

    @Test
    fun `AC5 - another verified Agent in a reserved city stops the set-up before it creates anything`() {
        insertVerifiedAgent(77, "intruder@qa.invalid", 9520001)

        assertReservedCityStopsSetUp(9520001, 77)
    }

    @Test
    fun `AC5 - another verified Agent in Ville Test Nouvelle stops the set-up before it creates anything`() {
        insertVerifiedAgent(78, "intruder@qa.invalid", 9520002)

        assertReservedCityStopsSetUp(9520002, 78)
    }

    @Test
    fun `AC5 - a reserved city without its QA persona as its only verified Agent stops the set-up`() {
        jdbc.update("UPDATE T_PARTY SET kyc_status = 'REJECTED' WHERE id = ?", BUSY_AGENT_PARTY_ID)

        val run = runSetup()

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains("9520001"), run.output)
        assertEquals(0, mandateCount())
    }

    @Test
    fun `AC5 - a QA persona whose address is not at the QA domain stops the set-up before it creates anything`() {
        // The reserved-city guard compares the reserved Agents' party addresses with the same domain: align them so
        // the address guard is the guard that refuses the set-up.
        jdbc.update("UPDATE T_PARTY SET email = 'busy-agent@autre.invalid' WHERE id = ?", BUSY_AGENT_PARTY_ID)
        jdbc.update("UPDATE T_PARTY SET email = 'second-agent@autre.invalid' WHERE id = ?", SECOND_AGENT_PARTY_ID)
        jdbc.update("UPDATE T_PARTY SET email = 'new-agent@autre.invalid' WHERE id = ?", NEW_AGENT_PARTY_ID)

        val run = runSetup(env = baseEnv(emailDomain = "autre.invalid"))

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains("check the persona addresses"), run.output)
        assertTrue(run.output.contains("busy-agent"), run.output)
        assertEquals(0, mandateCount())
    }

    @Test
    fun `AC2 - a missing second Agent in Ville Test Occupée stops the set-up before it creates anything`() {
        jdbc.update("UPDATE T_PARTY SET kyc_status = 'REJECTED' WHERE id = ?", SECOND_AGENT_PARTY_ID)

        val run = runSetup()

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains("9520001"), run.output)
        assertTrue(run.output.contains("busy-agent"), run.output)
        assertTrue(run.output.contains("second-agent"), run.output)
        assertTrue(run.output.contains(BUSY_AGENT_ID.toString()), run.output)
        assertEquals(0, mandateCount())
    }

    @Test
    fun `AC2 - the set-up passes when Ville Test Occupée holds both QA Agents and Ville Test Nouvelle only new-agent`() {
        val run = runSetup()

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        val mandateId = printedValue(run.stdout, "mandate").toLong()
        assertNotNull(printedValue(run.stdout, "contract"))
        assertEquals(LABEL, printedValue(run.stdout, "label"))
        val mandate = row("SELECT * FROM T_MANDATE WHERE id = ?", mandateId)
        assertEquals("APPROVED", mandate["status"])
        assertEquals(9520001L, (mandate["city_id"] as Number).toLong())
        assertEquals(BUSY_AGENT_ID, (mandate["agent_id"] as Number).toLong())
    }

    @Test
    fun `AC3 - the address guard checks the address of the second QA Agent`() {
        jdbc.update("UPDATE T_PARTY SET email = 'busy-agent@autre.invalid' WHERE id = ?", BUSY_AGENT_PARTY_ID)
        jdbc.update("UPDATE T_PARTY SET email = 'second-agent@autre.invalid' WHERE id = ?", SECOND_AGENT_PARTY_ID)
        jdbc.update("UPDATE T_PARTY SET email = 'new-agent@autre.invalid' WHERE id = ?", NEW_AGENT_PARTY_ID)

        val run = runSetup(env = baseEnv(emailDomain = "autre.invalid"))

        assertNotEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        assertTrue(run.output.contains("check the persona addresses"), run.output)
        assertTrue(run.output.contains("second-agent"), run.output)
        assertFalse(run.output.contains("autre.invalid"), run.output)
        assertFalse(run.output.contains("@qa.invalid"), run.output)
        assertEquals(0, mandateCount())
    }

    @Test
    fun `AC4 - the intended Agent takes the Mandate when the other QA Agent declines the first offer`() {
        jdbc.update("UPDATE T_AGENT SET last_assigned_at = NOW() WHERE id = ?", BUSY_AGENT_ID)

        val run = runSetup(STORY)

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        val mandateId = printedValue(run.stdout, "mandate").toLong()
        val mandate = row("SELECT * FROM T_MANDATE WHERE id = ?", mandateId)
        assertEquals(BUSY_AGENT_ID, (mandate["agent_id"] as Number).toLong())
        assertEquals("APPROVED", mandate["status"])
        assertEquals("SIGNED", contractStatus(printedValue(run.stdout, "contract")))
        assertEquals(
            listOf("$BUSY_AGENT_ID|ACCEPTED", "$SECOND_AGENT_ID|DECLINED"),
            jdbc.query(
                "SELECT agent_id, status FROM T_ASSIGNMENT WHERE mandate_id = ? ORDER BY agent_id",
                { rs, _ -> "${rs.getLong("agent_id")}|${rs.getString("status")}" },
                mandateId,
            ),
        )
    }

    @Test
    fun `AC5 - the set-up ends a co-brokered Under-offer leftover held by the two QA Agents`() {
        val first = runSetup(STORY_UNDER_OFFER)
        assertEquals(0, first.exitCode, first.output)
        val awaiting = printedState(first, "awaiting")
        val cancelled = printedState(first, "cancelled")
        val baseMandateId = printedValue(first.stdout, "mandate").toLong()
        val baseContractId = printedValue(first.stdout, "contract")
        val searchMandateIds = listOf(awaiting.offerId, cancelled.offerId).associateWith { offerId ->
            (row("SELECT mandate_id FROM T_OFFER WHERE id = ?", offerId)["mandate_id"] as Number).toLong()
        }
        reassignMandate(searchMandateIds.getValue(awaiting.offerId), SECOND_AGENT_ID)
        reassignMandate(cancelled.mandateId, SECOND_AGENT_ID)
        insertMandate(903, MandateStatus.APPROVED, "Portail bleu", agentId = BUSY_AGENT_ID)
        insertAssignment(903, 903, BUSY_AGENT_ID, "ACCEPTED")

        val second = runSetup(STORY)

        assertEquals(0, second.exitCode, second.output)
        assertNoSecretOrToken(second)
        listOf(awaiting.offerId, cancelled.offerId).forEach { offerId ->
            assertTrue(second.stdout.contains("ended leftover offer: $offerId"), second.stdout)
            val offer = row("SELECT * FROM T_OFFER WHERE id = ?", offerId)
            assertEquals("OWNER_APPROVED", offer["status"])
            assertNotNull(offer["closed_at"])
            assertEquals("FALL_THROUGH", offer["close_reason"])
        }
        (listOf(baseMandateId, awaiting.mandateId, cancelled.mandateId) + searchMandateIds.values).forEach { mandateId ->
            assertTrue(second.stdout.contains("ended leftover mandate: $mandateId"), second.stdout)
            assertEquals("CANCELLED", status("T_MANDATE", mandateId))
        }
        assertEquals("CANCELLED", contractStatus(baseContractId))
        assertEquals("CANCELLED", contractStatus(awaiting.leaseId))
        assertEquals("CANCELLED", contractStatus(cancelled.leaseId))
        assertEquals("APPROVED", status("T_MANDATE", 903))
        val newMandate = row("SELECT * FROM T_MANDATE WHERE id = ?", printedValue(second.stdout, "mandate").toLong())
        assertEquals("APPROVED", newMandate["status"])
        assertEquals(BUSY_AGENT_ID, (newMandate["agent_id"] as Number).toLong())

        // The personas' states are unchanged
        assertEquals(
            "REJECTED",
            row("SELECT kyc_status FROM T_PARTY WHERE id = ?", REJECTED_AGENT_PARTY_ID)["kyc_status"],
        )
        assertEquals(
            "VERIFIED",
            row("SELECT kyc_status FROM T_PARTY WHERE id = ?", BUSY_AGENT_PARTY_ID)["kyc_status"],
        )
        assertEquals(
            "VERIFIED",
            row("SELECT kyc_status FROM T_PARTY WHERE id = ?", SECOND_AGENT_PARTY_ID)["kyc_status"],
        )
        assertEquals(
            0,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_MANDATE WHERE agent_id = ?", Int::class.java, NEW_AGENT_ID),
        )
        assertEquals(
            0,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_ASSIGNMENT WHERE agent_id = ?", Int::class.java, NEW_AGENT_ID),
        )
    }

    @Test
    fun `AC6 - the clean-up ends the labelled Mandates of the story held by either QA Agent`() {
        val setup = runSetup()
        assertEquals(0, setup.exitCode, setup.output)
        val setupMandateId = printedValue(setup.stdout, "mandate").toLong()
        insertMandate(931, MandateStatus.APPROVED, LABEL, agentId = SECOND_AGENT_ID)
        insertAssignment(931, 931, SECOND_AGENT_ID, "ACCEPTED")
        insertMandate(932, MandateStatus.PENDING_ASSIGNMENT, LABEL)
        insertAssignment(932, 932, SECOND_AGENT_ID, "PENDING")
        insertMandate(933, MandateStatus.APPROVED, "Portail bleu", agentId = SECOND_AGENT_ID)
        insertAssignment(933, 933, SECOND_AGENT_ID, "ACCEPTED")

        val run = runCleanup()

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        listOf(setupMandateId, 931L, 932L).forEach { mandateId ->
            assertTrue(run.stdout.contains("ended mandate: $mandateId"), run.stdout)
            assertEquals("CANCELLED", status("T_MANDATE", mandateId))
        }
        assertEquals("APPROVED", status("T_MANDATE", 933))
        assertEquals("ACCEPTED", assignmentStatus(932))
        assertEquals(
            0,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_ASSIGNMENT WHERE mandate_id = 932 AND status = 'PENDING'",
                Int::class.java,
            ),
        )

        val again = runCleanup()

        assertEquals(0, again.exitCode, again.output)
        assertNoSecretOrToken(again)
        assertTrue(again.stdout.contains("nothing to end"), again.stdout)
    }

    @Test
    fun `AC6 - the clean-up ends story 936's data, the accepted Offers falling through then the mandates cancelled`() {
        val setup = runSetup(STORY_UNDER_OFFER)
        assertEquals(0, setup.exitCode, setup.output)
        val awaiting = printedState(setup, "awaiting")
        val cancelled = printedState(setup, "cancelled")
        val baseMandateId = printedValue(setup.stdout, "mandate").toLong()
        val baseContractId = printedValue(setup.stdout, "contract")
        val searchMandateIds = listOf(awaiting.offerId, cancelled.offerId).map { offerId ->
            (row("SELECT mandate_id FROM T_OFFER WHERE id = ?", offerId)["mandate_id"] as Number).toLong()
        }

        val run = runCleanup(STORY_UNDER_OFFER)

        assertEquals(0, run.exitCode, run.output)
        assertNoSecretOrToken(run)
        listOf(awaiting.offerId, cancelled.offerId).forEach { offerId ->
            assertTrue(run.stdout.contains("ended offer: $offerId"), run.stdout)
            val offer = row("SELECT * FROM T_OFFER WHERE id = ?", offerId)
            assertEquals("OWNER_APPROVED", offer["status"])
            assertNotNull(offer["closed_at"])
            assertEquals("FALL_THROUGH", offer["close_reason"])
            assertEquals("OTHER", offer["fall_through_reason"])
        }
        (listOf(baseMandateId, awaiting.mandateId, cancelled.mandateId) + searchMandateIds).forEach { mandateId ->
            assertTrue(run.stdout.contains("ended mandate: $mandateId"), run.stdout)
            assertEquals("CANCELLED", status("T_MANDATE", mandateId))
        }
        assertEquals("CANCELLED", contractStatus(baseContractId))
        assertEquals("CANCELLED", contractStatus(awaiting.leaseId))
        assertEquals("CANCELLED", contractStatus(cancelled.leaseId))

        val again = runCleanup(STORY_UNDER_OFFER)

        assertEquals(0, again.exitCode, again.output)
        assertNoSecretOrToken(again)
        assertTrue(again.stdout.contains("nothing to end"), again.stdout)
    }

    @Test
    fun `AC6 - the clean-up ends the story's open QA-labelled Mandates and leaves the others`() {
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
    fun `AC6 - the clean-up ends a Mandate left midway through a set-up, whatever the check's result`() {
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

    @Test
    fun `AC7 - the set-up ends earlier leftovers of another story, including an Under-offer one`() {
        val first = runSetup(STORY_UNDER_OFFER)
        assertEquals(0, first.exitCode, first.output)
        val awaiting = printedState(first, "awaiting")
        val cancelled = printedState(first, "cancelled")
        val baseMandateId = printedValue(first.stdout, "mandate").toLong()
        val baseContractId = printedValue(first.stdout, "contract")
        val searchMandateIds = listOf(awaiting.offerId, cancelled.offerId).map { offerId ->
            (row("SELECT mandate_id FROM T_OFFER WHERE id = ?", offerId)["mandate_id"] as Number).toLong()
        }
        insertMandate(903, MandateStatus.APPROVED, "Portail bleu", agentId = BUSY_AGENT_ID)
        insertAssignment(903, 903, BUSY_AGENT_ID, "ACCEPTED")

        val second = runSetup(STORY)

        assertEquals(0, second.exitCode, second.output)
        assertNoSecretOrToken(second)
        listOf(awaiting.offerId, cancelled.offerId).forEach { offerId ->
            assertTrue(second.stdout.contains("ended leftover offer: $offerId"), second.stdout)
            val offer = row("SELECT * FROM T_OFFER WHERE id = ?", offerId)
            assertNotNull(offer["closed_at"])
            assertEquals("FALL_THROUGH", offer["close_reason"])
        }
        (listOf(baseMandateId, awaiting.mandateId, cancelled.mandateId) + searchMandateIds).forEach { mandateId ->
            assertTrue(second.stdout.contains("ended leftover mandate: $mandateId"), second.stdout)
            assertEquals("CANCELLED", status("T_MANDATE", mandateId))
        }
        assertEquals("CANCELLED", contractStatus(baseContractId))
        assertEquals("CANCELLED", contractStatus(awaiting.leaseId))
        assertEquals("CANCELLED", contractStatus(cancelled.leaseId))
        assertEquals("APPROVED", status("T_MANDATE", 903))
        assertEquals("APPROVED", status("T_MANDATE", printedValue(second.stdout, "mandate").toLong()))

        // The personas' states are unchanged
        assertEquals(
            "REJECTED",
            row("SELECT kyc_status FROM T_PARTY WHERE id = ?", REJECTED_AGENT_PARTY_ID)["kyc_status"],
        )
        assertEquals(
            "VERIFIED",
            row("SELECT kyc_status FROM T_PARTY WHERE id = ?", BUSY_AGENT_PARTY_ID)["kyc_status"],
        )
        assertEquals(
            0,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_MANDATE WHERE agent_id = ?", Int::class.java, NEW_AGENT_ID),
        )
        assertEquals(
            0,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_ASSIGNMENT WHERE agent_id = ?", Int::class.java, NEW_AGENT_ID),
        )
    }

    @Test
    fun `AC7 - the set-up first ends every open QA-labelled leftover of any story`() {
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
    fun `AC9 - every signed-mandate template value reaches the created Mandate, so a contract change that breaks it fails here`() {
        val template = readTemplate("signed-mandate.json")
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
    fun `AC9 - every template value reaches story 936's Listing, search Mandate, Offer and Lease agreement`() {
        val today = LocalDate.now()
        val availableFrom = today.plusDays(7).toString()
        val leaseStartDate = today.plusDays(30).toString()
        val listingTemplate = readTemplate(
            "listing.json",
            story = STORY_UNDER_OFFER,
            dates = mapOf("availableFrom" to availableFrom),
        )
        val searchTemplate = readTemplate("search-mandate.json", story = STORY_UNDER_OFFER)
        val offerTemplate = readTemplate("offer.json", story = STORY_UNDER_OFFER)
        val leaseTemplate = readTemplate(
            "lease-agreement.json",
            story = STORY_UNDER_OFFER,
            dates = mapOf("leaseStartDate" to leaseStartDate),
        )
        val run = runSetup(STORY_UNDER_OFFER)

        assertEquals(0, run.exitCode, run.output)
        val awaiting = printedState(run, "awaiting")

        val listing = row("SELECT * FROM T_LISTING WHERE mandate_id = ?", awaiting.mandateId)
        val listingId = (listing["id"] as Number).toLong()
        val location = listingTemplate["LOCATION"]
        val gps = listingTemplate["GPS"]
        val property = listingTemplate["PROPERTY"]
        val amenities = listingTemplate["AMENITIES"]
        val terms = listingTemplate["TERMS"]
        assertEquals(location["neighborhoodId"].asLong(), (listing["neighborhood_id"] as Number).toLong())
        assertEquals(location["landmark"].asText(), listing["landmark"])
        assertEquals(location["accessDirections"].asText(), listing["access_directions"])
        assertEquals(gps["latitude"].asDouble(), (listing["latitude"] as Number).toDouble(), 1e-6)
        assertEquals(gps["longitude"].asDouble(), (listing["longitude"] as Number).toDouble(), 1e-6)
        assertEquals(property["propertyCategory"].asText(), listing["property_category"])
        assertEquals(property["propertyType"].asText(), listing["property_type"])
        assertEquals(property["furnitureType"].asText(), listing["furniture_type"])
        assertEquals(property["rooms"].asInt(), (listing["rooms"] as Number).toInt())
        assertEquals(property["bathrooms"].asInt(), (listing["bathrooms"] as Number).toInt())
        assertEquals(property["livingRooms"].asInt(), (listing["living_rooms"] as Number).toInt())
        assertEquals(property["kitchens"].asInt(), (listing["kitchens"] as Number).toInt())
        assertEquals(property["parkings"].asInt(), (listing["parkings"] as Number).toInt())
        assertEquals(property["area"].asInt(), (listing["area"] as Number).toInt())
        assertEquals(amenities["waterTank"].asBoolean(), listing["water_tank"])
        assertEquals(amenities["electricityMeter"].asBoolean(), listing["electricity_meter"])
        assertEquals(amenities["roadPaved"].asBoolean(), listing["road_paved"])
        assertEquals(amenities["securityGuard"].asBoolean(), listing["security_guard"])
        assertEquals(terms["price"].asLong(), (listing["price"] as Number).toLong())
        assertEquals("XAF", listing["currency_code"])
        assertEquals("MONTHLY", listing["price_periodicity_type"])
        assertEquals(terms["securityDeposit"].asInt(), (listing["security_deposit"] as Number).toInt())
        assertEquals(terms["advanceRent"].asInt(), (listing["advance_rent"] as Number).toInt())
        assertEquals(terms["leaseTerm"].asInt(), (listing["lease_term"] as Number).toInt())
        assertEquals(terms["noticePeriod"].asInt(), (listing["notice_period"] as Number).toInt())
        assertEquals(terms["availableFrom"].asText(), textOf("available_from", "T_LISTING", listingId))
        assertEquals(
            5,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_LISTING_IMAGE WHERE listing_id = ? AND mime_type = 'image/jpeg' " +
                    "AND status = 'VERIFIED' AND kind = 'PHOTO'",
                Int::class.java,
                listingId,
            ),
        )

        val offer = row("SELECT * FROM T_OFFER WHERE id = ?", awaiting.offerId)
        val searchMandateId = (offer["mandate_id"] as Number).toLong()
        val search = row("SELECT * FROM T_MANDATE WHERE id = ?", searchMandateId)
        assertEquals(searchTemplate["cityId"].asLong(), (search["city_id"] as Number).toLong())
        assertEquals(searchTemplate["propertyCategory"].asText(), search["property_category"])
        assertEquals(searchTemplate["mandateType"].asText(), search["mandate_type"])
        assertEquals(searchTemplate["listingType"].asText(), search["listing_type"])
        assertEquals(searchTemplate["propertyType"].asText(), search["property_type"])
        assertEquals(searchTemplate["furnitureType"].asText(), search["furniture_type"])
        assertEquals(searchTemplate["rooms"].asText(), search["rooms"])
        assertEquals(searchTemplate["area"].asInt(), (search["area"] as Number).toInt())
        assertEquals(searchTemplate["price"]["amount"].asLong(), (search["price"] as Number).toLong())
        assertEquals(searchTemplate["price"]["currency"].asText(), search["currency_code"])
        assertEquals(searchTemplate["price"]["periodicity"].asText(), search["price_periodicity_type"])
        assertEquals(searchTemplate["securityDeposit"].asInt(), (search["security_deposit"] as Number).toInt())
        assertEquals(searchTemplate["advanceRent"].asInt(), (search["advance_rent"] as Number).toInt())
        assertEquals(searchTemplate["leaseTerm"].asInt(), (search["lease_term"] as Number).toInt())
        assertEquals(searchTemplate["movingPeriod"].asText(), search["moving_period"])
        assertEquals(searchTemplate["preferredContactPeriod"].asText(), search["preferred_contact_period"])
        assertEquals(searchTemplate["comments"].asText(), search["comments"])
        assertEquals(
            searchTemplate["neighbourhoodIds"].map { it.asLong() },
            jdbc.queryForList(
                "SELECT neighborhood_id FROM T_MANDATE_NEIGHBORHOOD WHERE mandate_id = ?",
                Long::class.java,
                searchMandateId,
            ),
        )
        val customer = row(
            "SELECT p.first_name, p.last_name, p.email, c.whatsapp_number FROM T_CUSTOMER c " +
                "JOIN T_PARTY p ON p.id = c.party_id WHERE c.id = (SELECT customer_id FROM T_MANDATE WHERE id = ?)",
            searchMandateId,
        )
        assertEquals(searchTemplate["firstName"].asText(), customer["first_name"])
        assertEquals(searchTemplate["lastName"].asText(), customer["last_name"])
        assertEquals("buyer@$EMAIL_DOMAIN", customer["email"])
        assertEquals(searchTemplate["whatsappNumber"].asText(), customer["whatsapp_number"])

        assertEquals(offerTemplate["price"].asLong(), (offer["price"] as Number).toLong())
        assertEquals("XAF", offer["currency_code"])
        assertEquals("MONTHLY", offer["price_periodicity_type"])
        assertEquals(offerTemplate["advanceRent"].asInt(), (offer["advance_rent"] as Number).toInt())
        assertEquals(offerTemplate["securityDeposit"].asInt(), (offer["security_deposit"] as Number).toInt())
        assertEquals(offerTemplate["leaseTerm"].asInt(), (offer["lease_term"] as Number).toInt())
        assertEquals(offerTemplate["comment"].asText(), offer["comment"])

        val lease = row("SELECT * FROM T_LEASE_AGREEMENT WHERE contract_id = ?", awaiting.leaseId)
        assertEquals(leaseStartDate, textOf("lease_start_date", "T_LEASE_AGREEMENT", awaiting.leaseId, "contract_id"))
        assertEquals(leaseTemplate["ownerIdType"].asText(), lease["owner_id_type"])
        assertEquals(leaseTemplate["ownerIdNumber"].asText(), lease["owner_id_number"])
        assertEquals(leaseTemplate["renterIdType"].asText(), lease["renter_id_type"])
        assertEquals(leaseTemplate["renterIdNumber"].asText(), lease["renter_id_number"])
        assertEquals(leaseTemplate["permittedUse"].asText(), lease["permitted_use"])
        assertEquals(leaseTemplate["restrictions"].asText(), lease["restrictions"])
        assertEquals(leaseTemplate["taxesBearer"].asText(), lease["taxes_bearer"])
        assertEquals(leaseTemplate["upkeepBearer"].asText(), lease["upkeep_bearer"])
        assertEquals(leaseTemplate["structureBearer"].asText(), lease["structure_bearer"])
        assertEquals(leaseTemplate["alterationsBearer"].asText(), lease["alterations_bearer"])
        assertEquals(leaseTemplate["utilitiesBearer"].asText(), lease["utilities_bearer"])
        assertEquals(leaseTemplate["specialConditions"].asText(), lease["special_conditions"])
        assertEquals(
            false,
            jdbc.queryForObject(
                "SELECT auto_renewal FROM T_CONTRACT WHERE id = ?",
                Boolean::class.java,
                awaiting.leaseId,
            ),
        )
    }

    private data class UnderOfferState(
        val mandateId: Long,
        val offerId: Long,
        val leaseId: String,
        val ownerLink: String,
        val renterLink: String,
    )

    private fun printedState(run: Run, state: String) = UnderOfferState(
        mandateId = printedValue(run.stdout, "$state-mandate").toLong(),
        offerId = printedValue(run.stdout, "$state-offer").toLong(),
        leaseId = printedValue(run.stdout, "$state-lease"),
        ownerLink = printedValue(run.stdout, "$state-owner-link"),
        renterLink = printedValue(run.stdout, "$state-renter-link"),
    )

    private fun textOf(column: String, table: String, id: Any, key: String = "id"): String? =
        jdbc.queryForObject(
            "SELECT CAST($column AS CHAR) FROM $table WHERE $key = ?",
            String::class.java,
            id,
        )

    private fun readTemplate(
        name: String,
        story: Int = STORY,
        emailDomain: String = EMAIL_DOMAIN,
        dates: Map<String, String> = emptyMap(),
    ): JsonNode {
        var text = File("../../scripts/qa-templates/$name").readText()
            .replace("{{story}}", story.toString())
            .replace("{{qaEmailDomain}}", emailDomain)
        dates.forEach { (key, value) -> text = text.replace("{{$key}}", value) }
        return ObjectMapper().readTree(text)
    }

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

    private fun baseEnv(emailDomain: String = EMAIL_DOMAIN) = mapOf(
        "QA_SIGN_IN_SECRET" to SECRET,
        "QA_EMAIL_DOMAIN" to emailDomain,
    )

    private fun mailpitEnv() = mapOf(
        "MAILPIT_SERVER_URL" to "http://127.0.0.1:${mailpit.port}",
        "MAILPIT_USER" to MAILPIT_USER,
        "MAILPIT_PASSWORD" to MAILPIT_PASSWORD,
    )

    private fun setupEnv(story: Int, emailDomain: String = EMAIL_DOMAIN) =
        baseEnv(emailDomain) + if (story == STORY_UNDER_OFFER) mailpitEnv() else emptyMap()

    private fun runSetup(story: Int = STORY, env: Map<String, String> = setupEnv(story)): Run =
        run("qa-setup.py", commandArgs(story), env)

    private fun runCleanup(story: Int = STORY): Run =
        run("qa-cleanup.py", commandArgs(story), baseEnv())

    private fun run(script: String, args: List<String>, env: Map<String, String>): Run {
        val builder = ProcessBuilder(listOf("python3", "../../scripts/$script") + args)
        ENVIRONMENT_VARIABLES.forEach { name -> builder.environment().remove(name) }
        builder.environment().putAll(env)
        val process = builder.start()
        val stdout = StringBuilder()
        val stderr = StringBuilder()
        val outReader = Thread { process.inputStream.bufferedReader().use { stdout.append(it.readText()) } }
        val errReader = Thread { process.errorStream.bufferedReader().use { stderr.append(it.readText()) } }
        outReader.start()
        errReader.start()
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(COMMAND_TIMEOUT_SECONDS)
        var timedOut = false
        while (process.isAlive) {
            driveJobs()
            if (System.currentTimeMillis() > deadline) {
                timedOut = true
                process.destroyForcibly()
                break
            }
            Thread.sleep(50)
        }
        process.waitFor(5, TimeUnit.SECONDS)
        outReader.join(5000)
        errReader.join(5000)
        assertFalse(timedOut, "$script timed out")
        return Run(process.exitValue(), stdout.toString(), stderr.toString())
    }

    // Drives the TEST Listing crons' jobs while a command waits for its Listing to be verified and published. The jobs
    // set and clear TenantContext on this thread, so the test's own tenant is restored afterwards.
    private fun driveJobs() {
        val tenant = TenantContext.get()
        try {
            val toVerify = jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_LISTING WHERE status = 'UNDER_VERIFICATION'",
                Int::class.java,
            )!!
            if (toVerify > 0) {
                jobs.verify()
            }
            val toPublish = jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_LISTING WHERE status IN ('VERIFIED', 'PUBLISHING')",
                Int::class.java,
            )!!
            if (toPublish > 0) {
                jobs.publish()
            }
        } finally {
            if (tenant != null) TenantContext.set(tenant) else TenantContext.remove()
        }
    }

    private fun printedValue(stdout: String, key: String): String {
        val line = stdout.lines().map { it.trim() }.firstOrNull { it.startsWith("$key: ") }
        assertNotNull(line, "the output has no '$key: ' line: $stdout")
        return line.removePrefix("$key: ")
    }

    private fun assertNoSecretOrToken(run: Run) {
        listOf(run.stdout, run.stderr).forEach { text ->
            assertFalse(text.contains(SECRET), "the output leaks the secret: $text")
            assertFalse(text.contains(MAILPIT_PASSWORD), "the output leaks the Mailpit password: $text")
            assertFalse(text.contains(MAILPIT_USER), "the output leaks the Mailpit user: $text")
            assertFalse(text.contains("eyJ"), "the output leaks a token: $text")
            assertFalse(text.contains("@qa.invalid"), "the output leaks a persona e-mail address: $text")
            assertFalse(text.contains("@autre.invalid"), "the output leaks a persona e-mail address: $text")
        }
    }

    private fun row(sql: String, vararg args: Any): Map<String, Any?> = jdbc.queryForMap(sql, *args)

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

    private fun reassignMandate(mandateId: Long, agentId: Long) {
        jdbc.update("UPDATE T_MANDATE SET agent_id = ? WHERE id = ?", agentId, mandateId)
        jdbc.update("UPDATE T_LISTING SET agent_id = ? WHERE mandate_id = ?", agentId, mandateId)
        jdbc.update(
            "UPDATE T_ASSIGNMENT SET agent_id = ? WHERE mandate_id = ? AND status = 'ACCEPTED'",
            agentId,
            mandateId,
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

    /** A local stand-in for TEST's hosted Mailpit: the send API, the search endpoint and the message read. */
    private class MailpitStub {
        private val mapper = ObjectMapper()
        private val counter = AtomicInteger()
        private val messages = LinkedHashMap<String, StoredMessage>()
        private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        private val authorization = "Basic " + Base64.getEncoder()
            .encodeToString("$MAILPIT_USER:$MAILPIT_PASSWORD".toByteArray(Charsets.UTF_8))

        data class StoredMessage(val id: String, val subject: String, val html: String, val recipients: List<String>)

        var searchError: Pair<Int, String>? = null

        val port: Int get() = server.address.port

        init {
            server.createContext("/api/v1/send") { exchange -> handle(exchange) { send(exchange) } }
            server.createContext("/api/v1/search") { exchange -> handle(exchange) { search(exchange) } }
            server.createContext("/api/v1/message") { exchange -> handle(exchange) { message(exchange) } }
            server.start()
        }

        fun clear() {
            searchError = null
            synchronized(messages) { messages.clear() }
        }

        fun stop() {
            server.stop(0)
        }

        private fun handle(exchange: HttpExchange, action: () -> Unit) {
            try {
                if (exchange.requestHeaders.getFirst("Authorization") != authorization) {
                    respond(exchange, 401, """{"error":"unauthorized"}""")
                    return
                }
                action()
            } finally {
                exchange.close()
            }
        }

        private fun send(exchange: HttpExchange) {
            val payload = mapper.readTree(exchange.requestBody.readAllBytes())
            val id = "msg-${counter.incrementAndGet()}"
            val recipients = payload.path("To").map { recipient -> recipient.path("Email").asText() }
            val message = StoredMessage(
                id = id,
                subject = payload.path("Subject").asText(),
                html = payload.path("HTML").asText(),
                recipients = recipients,
            )
            synchronized(messages) { messages[id] = message }
            respond(exchange, 200, """{"ID":"$id"}""")
        }

        private fun search(exchange: HttpExchange) {
            searchError?.let { (status, body) ->
                respond(exchange, status, body, "text/plain")
                return
            }
            val query = queryParam(exchange, "query")
            if (query.isNullOrBlank()) {
                respond(exchange, 400, "Error: no search query", "text/plain")
                return
            }
            val listed = synchronized(messages) { messages.values.toList() }
                .filter { message -> message.subject.contains(query, ignoreCase = true) || message.html.contains(query, ignoreCase = true) }
                .reversed()
                .map { message ->
                    mapOf(
                        "ID" to message.id,
                        "Subject" to message.subject,
                        "To" to message.recipients.map { email -> mapOf("Email" to email) },
                    )
                }
            respond(exchange, 200, mapper.writeValueAsString(mapOf("messages" to listed, "total" to listed.size)))
        }

        private fun message(exchange: HttpExchange) {
            val id = exchange.requestURI.path.removePrefix("/api/v1/message/")
            val message = synchronized(messages) { messages[id] }
            if (message == null) {
                respond(exchange, 404, """{"error":"not found"}""")
                return
            }
            respond(
                exchange,
                200,
                mapper.writeValueAsString(
                    mapOf(
                        "ID" to message.id,
                        "Subject" to message.subject,
                        "HTML" to message.html,
                        "To" to message.recipients.map { email -> mapOf("Email" to email) },
                    )
                ),
            )
        }

        private fun queryParam(exchange: HttpExchange, name: String): String? {
            exchange.requestURI.rawQuery.orEmpty().split("&").forEach { pair ->
                val parts = pair.split("=", limit = 2)
                if (parts.size == 2 && URLDecoder.decode(parts[0], Charsets.UTF_8) == name) {
                    return URLDecoder.decode(parts[1], Charsets.UTF_8)
                }
            }
            return null
        }

        private fun respond(exchange: HttpExchange, status: Int, body: String, contentType: String = "application/json") {
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", contentType)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
    }
}
