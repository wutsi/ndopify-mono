package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.world.DemoLocations.AKWA
import com.wutsi.ndopify.demo.world.DemoLocations.BONANJO
import com.wutsi.ndopify.demo.world.DemoLocations.BONAPRISO
import com.wutsi.ndopify.demo.world.DemoLocations.DOUALA
import com.wutsi.ndopify.demo.world.Personas
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Replays the reads Partner Central's pages make for the busy agent, each copied from its client (named beside it):
 * none may answer `501`, the not-implemented answer whose log line the demo's terminal would show.
 */
class MandatePageReadsTest : DemoTest() {
    private val since = Instant.now().minus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)

    @Test
    fun `AC6 - every read of an approved mandate's page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController.render for the APPROVED sale listing 3002
        val sale = listOf(
            "/v1/mandates/3002", // NdMandateClient.get
            "/v1/mandates/3002/documents", // NdMandateDocumentClient.search
            "/v1/mandates/3002/ownership", // NdMandateClient.ownership (a LISTING in MandateRules.ACTIVE)
            "/v1/offers?listing-mandate-id=3002&limit=100", // NdOfferClient.searchByListingMandate
            "/v1/listings?mandate-id=3002&agent-id=1003&limit=1", // NdListingClient.findIdByMandate
            "/v1/mandates/3002/co-brokerage", // NdMandateClient.coBrokerage (a LISTING)
            "/v1/contracts/ctr-3002", // NdContractClient.get
            "/v1/customers/2002", // NdCustomerClient.get
            "/v1/assignments?mandate-id=3002&status=ACCEPTED", // NdAssignmentClient.accepted
            "/v1/locations?id=$DOUALA&id=$AKWA", // NdLocationClient, through the page's sector lookup
        )
        // MandateController.render for the APPROVED rental search 3003 (MatchRules.tracked and matched)
        val rental = listOf(
            "/v1/mandates/3003", // NdMandateClient.get
            "/v1/mandates/3003/documents", // NdMandateDocumentClient.search
            // NdMatchClient.search, MatchRules.SEARCHED
            "/v1/matches?mandate-id=3003&status=ACCEPTED&status=ACTIVE&status=SHORTLISTED&status=PROPOSED" +
                "&status=EXPIRED&status=REJECTED&status=DISMISSED&limit=100",
            // NdVisitClient.search, VisitRules.COUNTED
            "/v1/visits?agent-id=1003&mandate-id=3003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN" +
                "&status=COMPLETED&limit=20",
            "/v1/mandates/stats?mandate-id=3003", // NdMandateClient.stats
            "/v1/offers?mandate-id=3003&limit=100", // NdOfferClient.search
            "/v1/contracts/ctr-3003", // NdContractClient.get
            "/v1/customers/2003", // NdCustomerClient.get
            "/v1/assignments?mandate-id=3003&status=ACCEPTED", // NdAssignmentClient.accepted
        )

        (sale + rental).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC2 - every read of the Espace agent answers for the busy agent`() {
        val token = signIn(Personas.BUSY_AGENT)

        // HomeController.show
        listOf(
            "/v1/agents/me", // NdAgentClient.me
            "/v1/assignments?agent-id=1003&status=PENDING", // NdAssignmentClient.pending
            "/v1/mandates?offered-to=1003", // NdMandateClient.offered
            // NdMandateClient.active, MandateRules.ACTIVE
            "/v1/mandates?agent-id=1003&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED&status=UNDER_OFFER" +
                "&limit=100",
            // NdMandateClient.ended, MandateRules.ENDED
            "/v1/mandates?agent-id=1003&status=CLOSED&status=CANCELLED&closed-from=$since&limit=100",
            "/v1/listings?mandate-id=3002&mandate-id=3003&agent-id=1003&limit=2", // NdListingClient.searchByMandates
            "/v1/mandates/stats?mandate-id=3002&mandate-id=3003", // NdMandateClient.stats
            "/v1/offers/home?agent-id=1003", // NdOfferClient.home
            "/v1/customers?id=2002&id=2003&limit=2", // NdCustomerClient.search, HomeController.loadMandateCustomers
            // NdVisitClient.search, VisitRules.HOME
            "/v1/visits?agent-id=1003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&status=EXPIRED" +
                "&status=COMPLETED&ended-from=$since&limit=20",
            "/v1/visits/co-brokerage", // NdVisitClient.coBrokerage
            "/v1/locations?id=$DOUALA&id=$AKWA&id=$BONAPRISO&id=$BONANJO", // NdLocationClient
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC3 - the offered mandate's page answers after an accept`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController for the PENDING_ASSIGNMENT mandate 3001: the mandate is the only required read, the others
        // answer the server's 403 to the agent it is only offered to, which the page tolerates.
        assertEquals(200, get("/v1/mandates/3001", token, String::class.java).statusCode.value())
        listOf(
            "/v1/mandates/3001/documents",
            "/v1/customers/2001",
            "/v1/assignments?mandate-id=3001&status=ACCEPTED",
        ).forEach { path -> assertAnswered(path, token) }
    }

    private fun assertAnswered(path: String, token: String) {
        val status = get(path, token, String::class.java).statusCode.value()
        assertTrue(status != 501 && status < 500, "$path answered $status")
    }
}
