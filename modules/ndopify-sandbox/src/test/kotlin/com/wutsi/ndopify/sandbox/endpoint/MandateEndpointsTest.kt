package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.EarnedCommission
import com.wutsi.ndopify.mandate.dto.GetMandateCoBrokerageResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.GetOwnershipVerificationResponse
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateDocumentResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.mandate.dto.UpdateMandateVisitFeeRequest
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxLocations
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MandateEndpointsTest : SandboxTest() {
    // NdMandateClient.active: MandateRules.ACTIVE, one status each
    private fun active(agentId: Long) =
        "/v1/mandates?agent-id=$agentId&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED&status=UNDER_OFFER&limit=100"

    // NdMandateClient.ended: MandateRules.ENDED from a window's start
    private fun ended(agentId: Long) =
        "/v1/mandates?agent-id=$agentId&status=CLOSED&status=CANCELLED&closed-from=" +
            "${Instant.now().minus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)}&limit=100"

    @Test
    fun `AC1 - Mes mandats holds the busy agent's mandates`() {
        val token = signIn(Personas.BUSY_AGENT)

        val mandates = get(active(1003), token, SearchMandateResponse::class.java).body!!.mandates

        assertEquals(
            listOf(3008L, 3009L, 3005L, 3014L, 3019L, 3013L, 3018L, 3010L, 3017L, 3003L, 3020L, 3025L, 3002L, 3004L, 3012L, 3006L, 3007L),
            mandates.map { it.id },
        )
        assertEquals(
            mapOf(
                3002L to MandateStatus.APPROVED,
                3003L to MandateStatus.APPROVED,
                3004L to MandateStatus.APPROVED,
                3005L to MandateStatus.PENDING_APPROVAL,
                3006L to MandateStatus.APPROVED,
                3007L to MandateStatus.APPROVED,
                3008L to MandateStatus.ASSIGNED,
                3009L to MandateStatus.PENDING_APPROVAL,
                3010L to MandateStatus.APPROVED,
                3012L to MandateStatus.APPROVED,
                3013L to MandateStatus.UNDER_OFFER,
                3014L to MandateStatus.UNDER_OFFER,
                3017L to MandateStatus.UNDER_OFFER,
                3018L to MandateStatus.UNDER_OFFER,
                3019L to MandateStatus.UNDER_OFFER,
                3020L to MandateStatus.UNDER_OFFER,
                3025L to MandateStatus.UNDER_OFFER,
            ),
            mandates.associate { it.id to it.status },
        )
        assertEquals(
            mandates.associate { it.id to if (it.id == 3008L) null else "ctr-${it.id}" },
            mandates.associate { it.id to it.contractId },
        )
        val ended = get(ended(1003), token, SearchMandateResponse::class.java).body!!.mandates
        assertEquals(
            listOf(
                3011L to MandateStatus.CANCELLED,
                3027L to MandateStatus.CLOSED,
                3028L to MandateStatus.CLOSED,
                3029L to MandateStatus.CLOSED,
                3031L to MandateStatus.CLOSED,
                3033L to MandateStatus.CLOSED,
            ),
            ended.map { it.id to it.status },
        )

        // NdMandateClient.searchByIds
        val byIds = get("/v1/mandates?id=3002&id=3001&agent-id=1003&limit=2", token, SearchMandateResponse::class.java)
        assertEquals(listOf(3002L), byIds.body!!.mandates.map { it.id })
    }

    @Test
    fun `AC5 - the busy agent reads its closed mandates' recorded figures`() {
        val token = signIn(Personas.BUSY_AGENT)

        val sale = get("/v1/mandates/3027", token, GetMandateResponse::class.java).body!!.mandate
        assertEquals(MandateStatus.CLOSED, sale.status)
        assertEquals(
            EarnedCommission(
                rate = 5.0,
                commission = Money(12_000_000, "XAF"),
                base = Money(240_000_000, "XAF"),
                earned = Money(12_000_000, "XAF"),
            ),
            sale.earnedCommission,
        )

        // The recorded 245 000, not 8,33 % of its own 200 000 x 12 (199 920 -> 200 000)
        val rental = get("/v1/mandates/3033", token, GetMandateResponse::class.java).body!!.mandate
        assertEquals(Money(245_000, "XAF"), rental.earnedCommission!!.commission)
        assertEquals(Money(2_940_000, "XAF"), rental.earnedCommission!!.base)
        assertEquals(12, rental.earnedCommission!!.leaseTerm)

        val coBrokered = get("/v1/mandates/3029/co-brokerage", token, GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage
        assertEquals(CoBrokerage(50, Money(150_000, "XAF"), Money(3_600_000, "XAF")), coBrokered)
        listOf(3028L, 3031L).forEach { id ->
            val alone = get("/v1/mandates/$id/co-brokerage", token, GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage
            assertEquals(CoBrokerage(50), alone, "$id")
        }

        val noRate = get("/v1/mandates/3031", token, GetMandateResponse::class.java).body!!.mandate
        assertNull(noRate.contractId)
        assertNull(noRate.earnedCommission)

        // The listing's Agent reads its closed Deal's Offer (received), as the server lets it
        val offer = get("/v1/offers/9011", token, GetOfferResponse::class.java).body!!.offer
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertEquals(OfferCloseReason.DEAL_CLOSED, offer.closeReason)
        assertNotNull(offer.closedAt)
        assertEquals(
            listOf(9011L),
            get("/v1/offers?listing-mandate-id=3029&limit=100", token, SearchOfferResponse::class.java).body!!.offers.map { it.id },
        )

        // The other Agent's closed mandates of those Deals stay nobody's to read
        listOf(3030L, 3032L, 3034L).forEach { id ->
            val response = get("/v1/mandates/$id", token, ErrorResponse::class.java)
            assertEquals(403, response.statusCode.value(), "$id")
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code, "$id")
        }
    }

    @Test
    fun `AC2 - the mandate with a pending assignment`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdMandateClient.offered
        val offered = get("/v1/mandates?offered-to=1003", token, SearchMandateResponse::class.java).body!!.mandates
        assertEquals(listOf(3001L), offered.map { it.id })
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, offered.single().status)

        val mandate = get("/v1/mandates/3001", token, GetMandateResponse::class.java).body!!.mandate
        assertNull(mandate.agentId)
        assertNull(mandate.nationality)
        assertNull(mandate.contractId)
    }

    @Test
    fun `AC6 - an approved mandate and its secondary reads`() {
        val token = signIn(Personas.BUSY_AGENT)

        val mandate = get("/v1/mandates/3002", token, GetMandateResponse::class.java).body!!.mandate
        assertEquals(MandateStatus.APPROVED, mandate.status)
        assertEquals(2002L, mandate.customerId)

        val ownership = get("/v1/mandates/3002/ownership", token, GetOwnershipVerificationResponse::class.java)
        assertEquals(OwnershipVerificationStatus.VERIFIED, ownership.body!!.verification.status)
        val share = get("/v1/mandates/3002/co-brokerage", token, GetMandateCoBrokerageResponse::class.java)
        assertEquals(50, share.body!!.coBrokerage.rate)
        assertEquals(
            SearchMandateDocumentResponse(),
            get("/v1/mandates/3002/documents", token, SearchMandateDocumentResponse::class.java).body,
        )
        assertEquals(
            SearchMandateStatsResponse(listOf(MandateStats(mandateId = 3002))),
            get("/v1/mandates/stats?mandate-id=3002", token, SearchMandateStatsResponse::class.java).body,
        )
    }

    @Test
    fun `AC1 - the search's activity counts the visit and the draft`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateStatsService: the matched pool is ACTIVE, PROPOSED, ACCEPTED and EXPIRED; the interested ACCEPTED;
        // the upcoming visits the open ones still in their window; the offers every offer of the mandate
        val stats = get(
            "/v1/mandates/stats?mandate-id=3002&mandate-id=3003&mandate-id=3004",
            token,
            SearchMandateStatsResponse::class.java,
        )
        assertEquals(
            listOf(
                MandateStats(mandateId = 3002),
                MandateStats(mandateId = 3003, properties = 7, interested = 4, upcomingVisits = 3, offers = 2),
                MandateStats(mandateId = 3004),
            ),
            stats.body!!.stats,
        )
    }

    @Test
    fun `AC3 - the new rental and its owner check and co-brokerage share`() {
        val token = signIn(Personas.BUSY_AGENT)

        val mandate = get("/v1/mandates/3004", token, GetMandateResponse::class.java).body!!.mandate
        assertEquals(MandateStatus.APPROVED, mandate.status)
        assertEquals(2004L, mandate.customerId)
        val share = get("/v1/mandates/3004/co-brokerage", token, GetMandateCoBrokerageResponse::class.java).body!!
        assertEquals(240_000L * 12, share.coBrokerage.base!!.amount)
        assertEquals(144_000, share.coBrokerage.amount!!.amount)

        val other = signIn(Personas.NEW_AGENT)
        val response = get("/v1/mandates/3004", other, ErrorResponse::class.java)
        assertEquals(403, response.statusCode.value())
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
    }

    @Test
    fun `AC7 - the other agent's mandates are nobody's to read`() {
        val token = signIn(Personas.BUSY_AGENT)

        val response = get("/v1/mandates/3101", token, ErrorResponse::class.java)
        assertEquals(403, response.statusCode.value())
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
        val ids = get(active(1004), token, SearchMandateResponse::class.java).body!!.mandates.map { it.id }
        assertEquals(
            (3002L..3010L).toSet() + 3012L + 3013L + 3014L + 3017L + 3018L + 3019L + 3020L + 3025L,
            ids.toSet(),
        )
    }

    @Test
    fun `AC1 - the sandbox accepts a visit fee for the persona's own mandate`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get("/v1/mandates/3003", token, GetMandateResponse::class.java).body

        val response = post(
            "/v1/mandates/3003/visit-fee",
            token,
            UpdateMandateVisitFeeRequest(Money(5_000, "XAF"), version = 0),
            String::class.java,
        )

        assertEquals(200, response.statusCode.value())
        assertEquals(before, get("/v1/mandates/3003", token, GetMandateResponse::class.java).body)
    }

    @Test
    fun `AC8 - the sandbox still serves the stored visit fee and accepts its write`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get("/v1/mandates/3003", token, GetMandateResponse::class.java).body!!.mandate.visitFee
        assertEquals(Money(5_000, "XAF"), before)

        val response = post(
            "/v1/mandates/3003/visit-fee",
            token,
            UpdateMandateVisitFeeRequest(Money(2_000, "XAF"), version = 0),
            String::class.java,
        )

        assertEquals(200, response.statusCode.value())
        assertEquals(before, get("/v1/mandates/3003", token, GetMandateResponse::class.java).body!!.mandate.visitFee)
    }

    @Test
    fun `AC4 - another persona's mandate is refused a visit fee`() {
        val token = signIn(Personas.NEW_AGENT)

        val response = post(
            "/v1/mandates/3003/visit-fee",
            token,
            UpdateMandateVisitFeeRequest(Money(5_000, "XAF")),
            ErrorResponse::class.java,
        )

        assertEquals(403, response.statusCode.value())
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
    }

    @Test
    fun `AC6 - a search mandate has no owner check nor co-brokerage share`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf("/v1/mandates/3003/ownership", "/v1/mandates/3003/co-brokerage").forEach { path ->
            val response = get(path, token, ErrorResponse::class.java)
            assertEquals(400, response.statusCode.value(), path)
            assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body!!.error.code, path)
        }
    }

    @Test
    fun `AC7 - the agent a mandate is only offered to reads it but not its agent's sections`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf("/v1/mandates/3001/ownership", "/v1/mandates/3001/co-brokerage", "/v1/mandates/3001/documents")
            .forEach { path ->
                val response = get(path, token, ErrorResponse::class.java)
                assertEquals(403, response.statusCode.value(), path)
                assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code, path)
            }
    }

    @Test
    fun `AC7 - another persona reads none of the busy agent's mandates`() {
        val token = signIn(Personas.NEW_AGENT)

        assertEquals(
            SearchMandateResponse(),
            get("/v1/mandates?agent-id=1003&status=APPROVED", token, SearchMandateResponse::class.java).body,
        )
        assertEquals(
            SearchMandateResponse(),
            get("/v1/mandates?offered-to=1003", token, SearchMandateResponse::class.java).body,
        )
        assertEquals(
            SearchMandateStatsResponse(),
            get("/v1/mandates/stats?mandate-id=3002", token, SearchMandateStatsResponse::class.java).body,
        )

        listOf(
            "/v1/mandates/3001",
            "/v1/mandates/3002",
            "/v1/mandates/3002/ownership",
            "/v1/mandates/3002/co-brokerage",
            "/v1/mandates/3002/documents",
        ).forEach { path ->
            val response = get(path, token, ErrorResponse::class.java)
            assertEquals(403, response.statusCode.value(), path)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code, path)
        }

        val unknown = get("/v1/mandates/9", token, ErrorResponse::class.java)
        assertEquals(404, unknown.statusCode.value())
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, unknown.body!!.error.code)

        assertEquals(401, get("/v1/mandates/3002", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC7 - the empty personas still have no mandate`() {
        mapOf(Personas.NEW_AGENT to 1001L, Personas.REJECTED_AGENT to 1002L).forEach { (persona, id) ->
            val token = signIn(persona)
            listOf(active(id), ended(id), "/v1/mandates?offered-to=$id").forEach { path ->
                assertEquals(SearchMandateResponse(), get(path, token, SearchMandateResponse::class.java).body, path)
            }
        }
    }

    @Test
    fun `AC6 - the interest form's mandate is answered as waiting for its confirmation`() {
        // ListingInterestForm.toRequest: a SEARCH seeded from the listing
        val request = createRequest(MandateType.SEARCH, ListingType.RENTAL, "visiteur@demo.invalid", originListingId = 5101L)

        val response = post("/v1/mandates", null, request, CreateMandateResponse::class.java)

        assertEquals(200, response.statusCode.value())
        assertEquals(
            CreateMandateResponse(
                mandateId = MandateEndpoints.CREATED_MANDATE_ID,
                confirmationRequired = true,
                confirmationTtlHours = 72,
                maskedEmail = "vi•••@demo.invalid",
            ),
            response.body,
        )
    }

    @Test
    fun `AC7 - a wizard's mandate is answered the same way`() {
        listOf(MandateType.LISTING to ListingType.SALE, MandateType.SEARCH to ListingType.RENTAL).forEach { (type, listingType) ->
            val response = post(
                "/v1/mandates",
                null,
                createRequest(type, listingType, "Visiteur@Demo.invalid"),
                CreateMandateResponse::class.java,
            ).body!!
            assertEquals(MandateEndpoints.CREATED_MANDATE_ID, response.mandateId, "$type")
            assertEquals(true, response.confirmationRequired, "$type")
            assertEquals(72, response.confirmationTtlHours, "$type")
            assertEquals("vi•••@demo.invalid", response.maskedEmail, "$type")
        }

        val short = post("/v1/mandates", null, createRequest(MandateType.SEARCH, ListingType.SALE, "ab@demo.invalid"), CreateMandateResponse::class.java)
        assertEquals("a•••@demo.invalid", short.body!!.maskedEmail)
        val single = post("/v1/mandates", null, createRequest(MandateType.SEARCH, ListingType.SALE, "a@demo.invalid"), CreateMandateResponse::class.java)
        assertEquals("•••@demo.invalid", single.body!!.maskedEmail)
    }

    @Test
    fun `AC6 - nothing is kept`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get("/v1/mandates?limit=100", token, SearchMandateResponse::class.java).body

        post("/v1/mandates", null, createRequest(MandateType.SEARCH, ListingType.RENTAL, "visiteur@demo.invalid"), CreateMandateResponse::class.java)
        post("/v1/mandates", token, createRequest(MandateType.LISTING, ListingType.SALE, "visiteur@demo.invalid"), CreateMandateResponse::class.java)

        assertEquals(before, get("/v1/mandates?limit=100", token, SearchMandateResponse::class.java).body)
        assertEquals(404, get("/v1/mandates/${MandateEndpoints.CREATED_MANDATE_ID}", token, String::class.java).statusCode.value())
    }

    @Test
    fun `AC4 - each new search counts its interested match and its visit`() {
        val token = signIn(Personas.BUSY_AGENT)

        val stats = get("/v1/mandates/stats?mandate-id=3006&mandate-id=3007", token, SearchMandateStatsResponse::class.java)
        assertEquals(
            listOf(3006L, 3007L).map { MandateStats(mandateId = it, properties = 1, interested = 1, upcomingVisits = 1) },
            stats.body!!.stats,
        )
    }

    @Test
    fun `AC1 - sending a contract answers success and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)
        val terms = RequestMandateApprovalRequest(durationMonths = 6, commissionRate = 8.33, autoRenewal = true)

        listOf(3008L to terms, 3009L to terms, 3005L to terms, 3008L to null).forEach { (id, request) ->
            val before = get("/v1/mandates/$id", token, GetMandateResponse::class.java).body

            val response = post("/v1/mandates/$id/request-approval", token, request, String::class.java)

            assertEquals(200, response.statusCode.value(), "$id")
            assertEquals(before, get("/v1/mandates/$id", token, GetMandateResponse::class.java).body, "$id")
        }
    }

    @Test
    fun `AC6 - a send the server refuses is refused`() {
        val agent = signIn(Personas.BUSY_AGENT)
        fun assertRefused(id: Long, token: String?, request: RequestMandateApprovalRequest?, status: Int, code: String) {
            val response = post("/v1/mandates/$id/request-approval", token, request, ErrorResponse::class.java)
            assertEquals(status, response.statusCode.value(), "$id $request")
            assertEquals(code, response.body!!.error.code, "$id $request")
        }

        assertRefused(3008, null, null, 401, ErrorCode.AUTH_UNAUTHORIZED)
        listOf(0.5, 20.5, 8.333).forEach { rate ->
            assertRefused(3008, agent, RequestMandateApprovalRequest(commissionRate = rate), 400, ErrorCode.HTTP_INVALID_PARAMETER)
        }
        listOf(0, 37).forEach { months ->
            assertRefused(3008, agent, RequestMandateApprovalRequest(durationMonths = months), 400, ErrorCode.HTTP_INVALID_PARAMETER)
        }
        assertRefused(9, agent, null, 404, ErrorCode.MANDATE_NOT_FOUND)
        assertRefused(3008, signIn(Personas.NEW_AGENT), null, 403, ErrorCode.MANDATE_ACCESS_DENIED)
        assertRefused(3010, agent, null, 409, ErrorCode.MANDATE_CANNOT_BE_APPROVED)
    }

    private fun createRequest(type: MandateType, listingType: ListingType, email: String, originListingId: Long? = null) =
        CreateMandateRequest(
            mandateType = type,
            listingType = listingType,
            originListingId = originListingId,
            cityId = SandboxLocations.DOUALA,
            neighbourhoodIds = listOf(SandboxLocations.BONANJO),
            movingPeriod = MovingPeriod.WITHIN_1_MONTH,
            firstName = "Visiteur",
            lastName = "(démo)",
            email = email,
            whatsappNumber = "+237699000009",
        )
}
