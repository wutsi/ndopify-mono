package com.wutsi.ndopify.match.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.dto.MatchRejectionReason
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.dto.SearchMatchRequest
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.mapper.MatchMapper
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.SearchNearestLocationRequest
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.orm.ObjectOptimisticLockingFailureException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Optional
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchServiceTest {
    companion object {
        const val TENANT_ID = 1L
        const val AGENT_ID = 10L
        const val CITY_ID = 100L
        const val MANDATE_ID = 1L
        const val LISTING_ID = 11L
        const val N1 = 1001L
        const val N2 = 1002L
    }

    private val matchDao = mock<MatchRepository>()
    private val mandateDao = mock<MandateRepository>()
    private val listingDao = mock<ListingRepository>()
    private val matcher = mock<Matcher>()
    private val locationService = mock<LocationService>()
    private val tenantService = mock<TenantService>()

    // 2026-10-31 23:30 UTC: already 2026-11-01 in Douala (UTC+1)
    private val clock = Clock.fixed(Instant.parse("2026-10-31T23:30:00Z"), ZoneId.of("UTC"))
    private val today = LocalDate.of(2026, 11, 1)

    private val service = MatchService(
        matchDao,
        mandateDao,
        listingDao,
        matcher,
        locationService,
        tenantService,
        clock,
        mock(),
        mock(),
        0.5,
        3.0,
        20,
        0.1, // ndopify.match.ownership-bonus
    )

    private val search = MandateEntity(
        id = MANDATE_ID,
        tenantId = TENANT_ID,
        customerId = 500L,
        agentId = AGENT_ID,
        mandateType = MandateType.SEARCH,
        status = MandateStatus.APPROVED,
        cityId = CITY_ID,
        neighborhoodIds = listOf(N1),
        listingType = ListingType.RENTAL,
    )
    private val listing1 = ListingEntity(
        id = LISTING_ID,
        tenantId = TENANT_ID,
        agent = AgentEntity(id = AGENT_ID),
        status = ListingStatus.PUBLISHED,
        price = 240_000,
    )
    private val listing2 = listing1.copy(id = 12L, price = 200_000)

    // listing2 (id 12) as if its owner had been verified at publication
    private val verifiedListing = listing2.copy(ownershipVerified = true)
    private val otherListing = listing1.copy(id = 20L, price = 90_000, agent = AgentEntity(id = 30L))

    private fun score(total: Double): MatchScore =
        // furniture carries the whole total, so that MatchScore.total == [total] for the test
        MatchScore(0.0, 0.0, 0.0, 0.0, 0.0, total / Matcher.WEIGHT_FURNITURE)

    private fun scored(total: Double): MatchResult = MatchResult.Scored(score(total))
    private val ruledOut = MatchResult.RuledOut(MatchRuleOut.PROPERTY_TYPE, "search=APARTMENT listing=LAND")
    private val ruledOutDocuments =
        MatchResult.RuledOut(MatchRuleOut.TITLE_DOCUMENTS, "required=[LAND_TITLE] declared=[]")

    @BeforeTest
    fun setUp() {
        doReturn(TenantEntity(id = TENANT_ID, timeZone = "Africa/Douala")).whenever(tenantService).findById(TENANT_ID)
        doReturn(search).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)
        doReturn(listOf(LocationEntity(id = N2) to 1.5)).whenever(locationService).searchNearest(any())
        doAnswer { it.arguments[0] }.whenever(matchDao).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate creates the matches`() {
        doReturn(listOf(listing1, listing2)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(eq(search), eq(listing1), any(), eq(today))
        doReturn(scored(0.6)).whenever(matcher).evaluate(eq(search), eq(listing2), any(), eq(today))

        val count = service.matchMandate(MANDATE_ID)

        assertEquals(2, count)
        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao, times(2)).save(captor.capture())
        val first = captor.firstValue
        assertEquals(null, first.id)
        assertEquals(search, first.mandate)
        assertEquals(listing1, first.listing)
        assertEquals(AGENT_ID, first.agentId)
        assertEquals(false, first.coBrokerage)
        assertEquals(MatchStatus.ACTIVE, first.status)
        assertEquals(0.9, first.score, 0.000001)
        assertEquals(18.0, first.furnitureScore, 0.000001)
        assertEquals(0.0, first.neighborhoodScore)
        assertEquals(240_000L, first.listingPrice)
        assertEquals(listing2, captor.secondValue.listing)
        assertEquals(200_000L, captor.secondValue.listingPrice)
        assertEquals(0.6, captor.secondValue.score, 0.000001)
    }

    @Test
    fun `matchMandate persists the type score`() {
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(MatchResult.Scored(score(1.0).copy(type = 0.85)))
            .whenever(matcher).evaluate(eq(search), eq(listing1), any(), eq(today))

        service.matchMandate(MANDATE_ID)

        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(0.85, captor.firstValue.typeScore, 0.000001)
    }

    @Test
    fun `store ranks a verified owner's listing with the bonus`() {
        doReturn(listOf(listing1, verifiedListing)).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.8)).whenever(matcher).evaluate(eq(search), eq(listing1), any(), eq(today))
        doReturn(scored(0.72)).whenever(matcher).evaluate(eq(search), eq(verifiedListing), any(), eq(today))

        assertEquals(2, service.matchMandate(MANDATE_ID))

        val saved = argumentCaptor<MatchEntity>()
        verify(matchDao, times(2)).save(saved.capture())
        assertEquals(0.8, saved.firstValue.rankingScore, 0.000001) // Not verified: the score itself
        assertEquals(0.82, saved.secondValue.rankingScore, 0.000001) // Verified: the score + 0.10
    }

    @Test
    fun `caps a verified owner's rank at 1`() {
        doReturn(listOf(verifiedListing)).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.95)).whenever(matcher).evaluate(eq(search), eq(verifiedListing), any(), eq(today))

        service.matchMandate(MANDATE_ID)

        val saved = argumentCaptor<MatchEntity>()
        verify(matchDao).save(saved.capture())
        assertEquals(1.0, saved.firstValue.rankingScore, 0.000001)
        assertEquals(0.95, saved.firstValue.score, 0.000001) // The relevance keeps its own value
    }

    @Test
    fun `a verified owner's listing below min-score is not stored`() {
        doReturn(listOf(verifiedListing)).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.45)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(0, service.matchMandate(MANDATE_ID))

        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `a re-score recomputes the rank of an existing match`() {
        val existing = MatchEntity(
            id = 9L,
            mandate = search,
            listing = verifiedListing,
            status = MatchStatus.ACTIVE,
            score = 0.6,
            rankingScore = 0.7,
        )
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, verifiedListing)
        doReturn(listOf(verifiedListing)).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.8)).whenever(matcher).evaluate(eq(search), eq(verifiedListing), any(), eq(today))

        service.matchMandate(MANDATE_ID)

        val saved = argumentCaptor<MatchEntity>()
        verify(matchDao).save(saved.capture())
        assertEquals(9L, saved.firstValue.id)
        assertEquals(0.8, saved.firstValue.score, 0.000001)
        assertEquals(0.9, saved.firstValue.rankingScore, 0.000001) // 0.8 + 0.10, not the old 0.7
    }

    @Test
    fun `a zero bonus stores the score as the rank`() {
        val service = MatchService(
            matchDao,
            mandateDao,
            listingDao,
            matcher,
            locationService,
            tenantService,
            clock,
            mock(),
            mock(),
            0.5,
            3.0,
            20,
            0.0,
        )
        doReturn(listOf(verifiedListing)).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.72)).whenever(matcher).evaluate(eq(search), eq(verifiedListing), any(), eq(today))

        service.matchMandate(MANDATE_ID)

        val saved = argumentCaptor<MatchEntity>()
        verify(matchDao).save(saved.capture())
        assertEquals(0.72, saved.firstValue.rankingScore, 0.000001)
    }

    @Test
    fun `acceptInterest ranks the accepted match too`() {
        val verified = listing1.copy(ownershipVerified = true)
        doReturn(Optional.of(verified)).whenever(listingDao).findById(LISTING_ID)
        doReturn(score(0.9)).whenever(matcher).scoreInterest(eq(search), eq(verified), any(), eq(today))
        doReturn(null).whenever(matchDao).findByMandateAndListing(search, verified)

        service.acceptInterest(MANDATE_ID, LISTING_ID)

        val saved = argumentCaptor<MatchEntity>()
        verify(matchDao).save(saved.capture())
        assertEquals(0.9, saved.firstValue.score, 0.000001)
        assertEquals(1.0, saved.firstValue.rankingScore, 0.000001) // 0.9 + 0.10, capped
    }

    @Test
    fun `matchAll matches each open search, skipping one failing`() {
        doReturn(listOf(99L, MANDATE_ID)).whenever(mandateDao)
            .findIdsWithAgent(MandateType.SEARCH, MandateStatus.APPROVED)
        doThrow(RuntimeException("boom")).whenever(mandateDao).findWithNeighborhoodsById(99L)
        doReturn(listOf(listing1, listing2)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(2, service.matchAll())
        verify(matchDao, times(2)).save(any<MatchEntity>())
    }

    @Test
    fun `matchAll without open search`() {
        doReturn(emptyList<Long>()).whenever(mandateDao).findIdsWithAgent(MandateType.SEARCH, MandateStatus.APPROVED)

        assertEquals(0, service.matchAll())
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate skips scores below min-score`() {
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.4)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(0, service.matchMandate(MANDATE_ID))
        verify(matchDao, never()).save(any<MatchEntity>())
        verify(matchDao, never()).delete(any<MatchEntity>())
    }

    @Test
    fun `matchMandate updates an ACTIVE match`() {
        val existing = MatchEntity(
            id = 7L,
            mandate = search,
            listing = listing1,
            status = MatchStatus.ACTIVE,
            score = 0.7,
            listingPrice = 260_000,
            version = 3L,
        )
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, listing1)
        doReturn(scored(0.8)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(1, service.matchMandate(MANDATE_ID))

        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(7L, captor.firstValue.id)
        assertEquals(3L, captor.firstValue.version)
        assertEquals(MatchStatus.ACTIVE, captor.firstValue.status)
        assertEquals(0.8, captor.firstValue.score, 0.000001)
        assertEquals(240_000L, captor.firstValue.listingPrice) // The price it's scored at now
        assertEquals(existing.createdAt, captor.firstValue.createdAt)
    }

    @Test
    fun `matchMandate deletes an ACTIVE match no longer matching`() {
        val existing = MatchEntity(id = 7L, mandate = search, listing = listing1, status = MatchStatus.ACTIVE)
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, listing1)
        doReturn(ruledOut).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(0, service.matchMandate(MANDATE_ID))
        verify(matchDao).delete(existing)
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate deletes an ACTIVE own match ruled out on documents`() {
        val existing = MatchEntity(id = 7L, mandate = search, listing = listing1, status = MatchStatus.ACTIVE)
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, listing1)
        doReturn(ruledOutDocuments).whenever(matcher).evaluate(any(), any(), any(), anyOrNull())

        assertEquals(0, service.matchMandate(MANDATE_ID))

        verify(matchDao).delete(existing)
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate leaves a DISMISSED match`() {
        val existing = MatchEntity(id = 7L, mandate = search, listing = listing1, status = MatchStatus.DISMISSED)
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, listing1)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(0, service.matchMandate(MANDATE_ID))
        verify(matchDao, never()).save(any<MatchEntity>())
        verify(matchDao, never()).delete(any<MatchEntity>())
    }

    @Test
    fun `matchMandate reports NOT_ACTIVE before BELOW_MIN_SCORE`() {
        val existing = MatchEntity(id = 7L, mandate = search, listing = listing1, status = MatchStatus.DISMISSED)
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, listing1)
        doReturn(emptyList<ListingEntity>()).whenever(listingDao)
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(CITY_ID, ListingType.RENTAL, ListingStatus.PUBLISHED, AGENT_ID)
        doReturn(scored(0.4)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(0, service.matchMandate(MANDATE_ID))
        verify(matchDao, never()).save(any<MatchEntity>())
        verify(matchDao, never()).delete(any<MatchEntity>())
    }

    @Test
    fun `matchMandate ignores a LISTING mandate`() {
        assertIgnored(search.copy(mandateType = MandateType.LISTING))
    }

    @Test
    fun `matchMandate ignores a mandate not APPROVED`() {
        assertIgnored(search.copy(status = MandateStatus.CLOSED))
    }

    @Test
    fun `matchMandate ignores a mandate without agent`() {
        assertIgnored(search.copy(agentId = null))
    }

    private fun assertIgnored(mandate: MandateEntity) {
        doReturn(mandate).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)

        assertEquals(0, service.matchMandate(MANDATE_ID))
        verify(listingDao, never()).findByAgentIdAndStatus(any(), any())
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate with empty inventory`() {
        doReturn(emptyList<ListingEntity>()).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)

        assertEquals(0, service.matchMandate(MANDATE_ID))
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate of an unknown mandate`() {
        doReturn(null).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)

        assertFailsWith<NotFoundException> { service.matchMandate(MANDATE_ID) }
    }

    @Test
    fun `a conflict skips the pair`() {
        doReturn(listOf(listing1, listing2)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())
        doThrow(ObjectOptimisticLockingFailureException(MatchEntity::class.java, 7L))
            .doAnswer { it.arguments[0] }
            .whenever(matchDao).save(any<MatchEntity>())

        assertEquals(1, service.matchMandate(MANDATE_ID))

        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao, times(2)).save(captor.capture())
        assertEquals(listing2, captor.secondValue.listing)
    }

    @Test
    fun `a duplicate insert skips the pair`() {
        // Another run (ex: matchListing while matchMandate runs) inserted the same pair meanwhile
        doReturn(listOf(listing1, listing2)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())
        doThrow(DataIntegrityViolationException("Duplicate entry"))
            .doAnswer { it.arguments[0] }
            .whenever(matchDao).save(any<MatchEntity>())

        assertEquals(1, service.matchMandate(MANDATE_ID))

        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao, times(2)).save(captor.capture())
        assertEquals(listing2, captor.secondValue.listing)
    }

    @Test
    fun distances() {
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())

        service.matchMandate(MANDATE_ID)

        verify(locationService).searchNearest(
            SearchNearestLocationRequest(
                ids = listOf(N1),
                type = LocationType.NEIGHBORHOOD,
                parentId = CITY_ID,
                radius = 3.0,
                limit = 20,
            )
        )
        verify(matcher).evaluate(search, listing1, mapOf(N2 to 1.5, N1 to 0.0), today)
    }

    @Test
    fun `no distances without neighborhood`() {
        val mandate = search.copy(neighborhoodIds = emptyList())
        doReturn(mandate).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())

        service.matchMandate(MANDATE_ID)

        verify(locationService, never()).searchNearest(any())
        verify(matcher).evaluate(mandate, listing1, emptyMap(), today)
    }

    @Test
    fun `matchListing matches the agent's open searches`() {
        val search2 = search.copy(id = 2L)
        doReturn(Optional.of(listing1)).whenever(listingDao).findById(LISTING_ID)
        doReturn(listOf(search, search2)).whenever(mandateDao)
            .findByAgentIdAndMandateTypeAndStatus(AGENT_ID, MandateType.SEARCH, MandateStatus.APPROVED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(2, service.matchListing(LISTING_ID))

        verify(matcher).evaluate(eq(search), eq(listing1), any(), eq(today))
        verify(matcher).evaluate(eq(search2), eq(listing1), any(), eq(today))
    }

    @Test
    fun `matchListing ignores a listing not PUBLISHED`() {
        doReturn(Optional.of(listing1.copy(status = ListingStatus.DRAFT))).whenever(listingDao).findById(LISTING_ID)

        assertEquals(0, service.matchListing(LISTING_ID))
        verify(mandateDao, never()).findByAgentIdAndMandateTypeAndStatus(any(), any(), any())
    }

    @Test
    fun `matchListing of a listing whose agent has no open search`() {
        doReturn(Optional.of(listing1)).whenever(listingDao).findById(LISTING_ID)
        doReturn(emptyList<MandateEntity>()).whenever(mandateDao)
            .findByAgentIdAndMandateTypeAndStatus(AGENT_ID, MandateType.SEARCH, MandateStatus.APPROVED)

        assertEquals(0, service.matchListing(LISTING_ID))
        verify(matcher, never()).evaluate(any(), any(), any(), anyOrNull())
    }

    @Test
    fun `matchListing of an unknown listing`() {
        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(LISTING_ID)

        assertFailsWith<NotFoundException> { service.matchListing(LISTING_ID) }
    }

    @Test
    fun `the list sorts by co-brokerage, then rank, then relevance, then id`() {
        doReturn(PageImpl(emptyList<MatchEntity>()))
            .whenever(matchDao).findAll(any<Specification<MatchEntity>>(), any<Pageable>())

        service.search(SearchMatchRequest(mandateIds = listOf(MANDATE_ID)))

        val pageable = argumentCaptor<Pageable>()
        verify(matchDao).findAll(any<Specification<MatchEntity>>(), pageable.capture())
        assertEquals(
            listOf(
                Sort.Order.asc("coBrokerage"),
                Sort.Order.desc("rankingScore"),
                Sort.Order.desc("score"),
                Sort.Order.asc("id"),
            ),
            pageable.firstValue.sort.toList(),
        )
    }

    @Test
    fun `matchMandate falls back to another agent's listing`() {
        doReturn(emptyList<ListingEntity>()).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(listOf(otherListing)).whenever(listingDao)
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(CITY_ID, ListingType.RENTAL, ListingStatus.PUBLISHED, AGENT_ID)
        doReturn(scored(0.8)).whenever(matcher).evaluate(eq(search), eq(otherListing), any(), eq(today))

        assertEquals(1, service.matchMandate(MANDATE_ID))

        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(otherListing, captor.firstValue.listing)
        assertEquals(AGENT_ID, captor.firstValue.agentId)
        assertTrue(captor.firstValue.coBrokerage)
    }

    @Test
    fun `matchMandate does not fall back when an own match is stored`() {
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(1, service.matchMandate(MANDATE_ID))

        verify(listingDao, never())
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(any(), any(), any(), any())
    }

    @Test
    fun `matchMandate does not fall back while a viable own match exists`() {
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(scored(0.4)).whenever(matcher).evaluate(any(), any(), any(), any())
        doReturn(true).whenever(matchDao)
            .existsViableOwnMatch(eq(MANDATE_ID), any(), eq(ListingStatus.PUBLISHED))

        assertEquals(0, service.matchMandate(MANDATE_ID))

        verify(listingDao, never())
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(any(), any(), any(), any())
    }

    @Test
    fun `matchMandate falls back when the only own match is dismissed`() {
        val dismissed = MatchEntity(id = 7L, mandate = search, listing = listing1, status = MatchStatus.DISMISSED)
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(dismissed).whenever(matchDao).findByMandateAndListing(search, listing1)
        doReturn(listOf(otherListing)).whenever(listingDao)
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(CITY_ID, ListingType.RENTAL, ListingStatus.PUBLISHED, AGENT_ID)
        doReturn(scored(0.9)).whenever(matcher).evaluate(eq(search), eq(listing1), any(), eq(today))
        doReturn(scored(0.8)).whenever(matcher).evaluate(eq(search), eq(otherListing), any(), eq(today))

        assertEquals(1, service.matchMandate(MANDATE_ID))

        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(otherListing, captor.firstValue.listing)
        assertTrue(captor.firstValue.coBrokerage)
    }

    @Test
    fun `matchMandate never deletes a co-brokerage match`() {
        val existing = MatchEntity(
            id = 7L,
            mandate = search,
            listing = otherListing,
            status = MatchStatus.ACTIVE,
            coBrokerage = true,
        )
        doReturn(emptyList<ListingEntity>()).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, otherListing)
        doReturn(listOf(otherListing)).whenever(listingDao)
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(CITY_ID, ListingType.RENTAL, ListingStatus.PUBLISHED, AGENT_ID)
        doReturn(ruledOut).whenever(matcher).evaluate(any(), any(), any(), anyOrNull())

        assertEquals(0, service.matchMandate(MANDATE_ID))

        verify(matchDao, never()).delete(any<MatchEntity>())
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate keeps a co-brokerage match ruled out on documents`() {
        val existing = MatchEntity(
            id = 7L,
            mandate = search,
            listing = otherListing,
            status = MatchStatus.ACTIVE,
            coBrokerage = true,
        )
        doReturn(emptyList<ListingEntity>()).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, otherListing)
        doReturn(listOf(otherListing)).whenever(listingDao)
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(CITY_ID, ListingType.RENTAL, ListingStatus.PUBLISHED, AGENT_ID)
        doReturn(ruledOutDocuments).whenever(matcher).evaluate(any(), any(), any(), anyOrNull())

        assertEquals(0, service.matchMandate(MANDATE_ID))

        verify(matchDao, never()).delete(any<MatchEntity>())
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchMandate keeps an ACTIVE co-brokerage match below min score`() {
        val existing = MatchEntity(
            id = 7L,
            mandate = search,
            listing = otherListing,
            status = MatchStatus.ACTIVE,
            coBrokerage = true,
        )
        doReturn(emptyList<ListingEntity>()).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(existing).whenever(matchDao).findByMandateAndListing(search, otherListing)
        doReturn(listOf(otherListing)).whenever(listingDao)
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(CITY_ID, ListingType.RENTAL, ListingStatus.PUBLISHED, AGENT_ID)
        doReturn(scored(0.4)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(0, service.matchMandate(MANDATE_ID))

        verify(matchDao, never()).delete(any<MatchEntity>())
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `matchListing does not create co-brokerage matches`() {
        doReturn(Optional.of(listing1)).whenever(listingDao).findById(LISTING_ID)
        doReturn(listOf(search)).whenever(mandateDao)
            .findByAgentIdAndMandateTypeAndStatus(AGENT_ID, MandateType.SEARCH, MandateStatus.APPROVED)
        doReturn(scored(0.9)).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(1, service.matchListing(LISTING_ID))

        verify(listingDao, never())
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(any(), any(), any(), any())
    }

    @Test
    fun `matchMandate logs the reasons of unruled candidates without storing them`() {
        doReturn(emptyList<ListingEntity>()).whenever(listingDao)
            .findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(listOf(otherListing)).whenever(listingDao)
            .findByCityIdAndListingTypeAndStatusAndAgentIdNot(CITY_ID, ListingType.RENTAL, ListingStatus.PUBLISHED, AGENT_ID)
        doReturn(ruledOut).whenever(matcher).evaluate(any(), any(), any(), any())

        assertEquals(0, service.matchMandate(MANDATE_ID))

        verify(matchDao, never()).save(any<MatchEntity>())
        verify(matchDao, never()).delete(any<MatchEntity>())
    }

    // --- A match at the customer's request (a listing asked for from its public page)

    private fun givenInterest(score: MatchScore?, match: MatchEntity?) {
        doReturn(Optional.of(listing1)).whenever(listingDao).findById(LISTING_ID)
        doReturn(score).whenever(matcher).scoreInterest(eq(search), eq(listing1), any(), eq(today))
        doReturn(match).whenever(matchDao).findByMandateAndListing(search, listing1)
    }

    @Test
    fun `acceptInterest stores an ACCEPTED match under the min score`() {
        givenInterest(score(0.2), null)

        val interest = service.acceptInterest(MANDATE_ID, LISTING_ID)!!

        assertTrue(interest.changed)
        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(MatchStatus.ACCEPTED, captor.firstValue.status)
        assertEquals(0.2, captor.firstValue.score, 0.000001)
        assertEquals(Date(clock.millis()), captor.firstValue.answeredAt)
        assertEquals(listing1.price, captor.firstValue.listingPrice)
    }

    @Test
    fun `AC1 - acceptInterest records when the customer liked the listing`() {
        givenInterest(score(0.9), null)

        service.acceptInterest(MANDATE_ID, LISTING_ID)

        val saved = argumentCaptor<MatchEntity>()
        verify(matchDao).save(saved.capture())
        assertEquals(Date(clock.millis()), saved.firstValue.interestAt)
    }

    @Test
    fun `AC1 - proposeInterest does not mark an accepted like`() {
        givenInterest(score(0.9), null)

        service.proposeInterest(MANDATE_ID, LISTING_ID)

        val saved = argumentCaptor<MatchEntity>()
        verify(matchDao).save(saved.capture())
        assertNull(saved.firstValue.interestAt)
    }

    @Test
    fun `acceptInterest reopens an ACTIVE match`() {
        givenInterest(score(0.9), MatchEntity(id = 9L, mandate = search, listing = listing1, status = MatchStatus.ACTIVE))

        val interest = service.acceptInterest(MANDATE_ID, LISTING_ID)!!

        assertTrue(interest.changed)
        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(MatchStatus.ACCEPTED, captor.firstValue.status)
        assertNotNull(captor.firstValue.answeredAt)
        assertEquals(Date(clock.millis()), captor.firstValue.interestAt)
    }

    @Test
    fun `acceptInterest reopens a REJECTED match and clears its reason`() {
        givenInterest(
            score(0.9),
            MatchEntity(
                id = 9L,
                mandate = search,
                listing = listing1,
                status = MatchStatus.REJECTED,
                rejectionReasonCode = MatchRejectionReason.PRICE,
                rejectionReason = "Trop cher",
            ),
        )

        val interest = service.acceptInterest(MANDATE_ID, LISTING_ID)!!

        assertTrue(interest.changed)
        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(MatchStatus.ACCEPTED, captor.firstValue.status)
        assertNull(captor.firstValue.rejectionReasonCode)
        assertNull(captor.firstValue.rejectionReason)
    }

    @Test
    fun `acceptInterest reopens a DISMISSED match`() {
        assertReopens(MatchStatus.DISMISSED)
    }

    @Test
    fun `acceptInterest reopens a SHORTLISTED match`() {
        assertReopens(MatchStatus.SHORTLISTED)
    }

    @Test
    fun `acceptInterest reopens an EXPIRED match`() {
        assertReopens(MatchStatus.EXPIRED)
    }

    @Test
    fun `acceptInterest reopens a PROPOSED match`() {
        assertReopens(MatchStatus.PROPOSED)
    }

    private fun assertReopens(status: MatchStatus) {
        givenInterest(score(0.9), MatchEntity(id = 9L, mandate = search, listing = listing1, status = status))

        val interest = service.acceptInterest(MANDATE_ID, LISTING_ID)!!

        assertTrue(interest.changed)
        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(MatchStatus.ACCEPTED, captor.firstValue.status)
    }

    @Test
    fun `an accepted match is left untouched`() {
        givenInterest(score(0.9), MatchEntity(id = 9L, mandate = search, listing = listing1, status = MatchStatus.ACCEPTED))

        val interest = service.acceptInterest(MANDATE_ID, LISTING_ID)!!

        assertFalse(interest.changed)
        assertEquals(9L, interest.match.id)
        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `proposeInterest stores a PROPOSED match under the min score`() {
        givenInterest(score(0.2), null)

        val interest = service.proposeInterest(MANDATE_ID, LISTING_ID)!!

        assertTrue(interest.changed)
        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(MatchStatus.PROPOSED, captor.firstValue.status)
        assertEquals(Date(clock.millis()), captor.firstValue.proposedAt)
        assertNull(captor.firstValue.answeredAt)
        assertEquals(listing1.price, captor.firstValue.listingPrice)
        assertEquals(0.2, captor.firstValue.score, 0.000001)
    }

    @Test
    fun `proposeInterest proposes an ACTIVE match`() {
        givenInterest(
            score(0.9),
            MatchEntity(id = 9L, mandate = search, listing = listing1, status = MatchStatus.ACTIVE),
        )

        assertTrue(service.proposeInterest(MANDATE_ID, LISTING_ID)!!.changed)
    }

    @Test
    fun `proposeInterest proposes an EXPIRED match`() {
        givenInterest(
            score(0.9),
            MatchEntity(id = 9L, mandate = search, listing = listing1, status = MatchStatus.EXPIRED),
        )

        assertTrue(service.proposeInterest(MANDATE_ID, LISTING_ID)!!.changed)
    }

    @Test
    fun `proposeInterest leaves a PROPOSED match alone`() = assertNotProposed(MatchStatus.PROPOSED)

    @Test
    fun `proposeInterest leaves an ACCEPTED match alone`() = assertNotProposed(MatchStatus.ACCEPTED)

    @Test
    fun `proposeInterest leaves a REJECTED match and its reason alone`() {
        givenInterest(
            score(0.9),
            MatchEntity(
                id = 9L,
                mandate = search,
                listing = listing1,
                status = MatchStatus.REJECTED,
                rejectionReasonCode = MatchRejectionReason.PRICE,
                rejectionReason = "Trop cher",
            ),
        )

        val interest = service.proposeInterest(MANDATE_ID, LISTING_ID)!!

        assertFalse(interest.changed)
        assertEquals(MatchStatus.REJECTED, interest.match.status)
        assertEquals(MatchRejectionReason.PRICE, interest.match.rejectionReasonCode)
        verify(matchDao, never()).save(any())
    }

    @Test
    fun `proposeInterest leaves a DISMISSED match alone`() = assertNotProposed(MatchStatus.DISMISSED)

    @Test
    fun `proposeInterest of a search without agent is null`() {
        doReturn(search.copy(agentId = null)).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)

        assertNull(service.proposeInterest(MANDATE_ID, LISTING_ID))
    }

    @Test
    fun `proposeInterest of a listing not published is null`() {
        doReturn(Optional.of(listing1.copy(status = ListingStatus.SOLD))).whenever(listingDao).findById(LISTING_ID)

        assertNull(service.proposeInterest(MANDATE_ID, LISTING_ID))
    }

    private fun assertNotProposed(status: MatchStatus) {
        givenInterest(score(0.9), MatchEntity(id = 9L, mandate = search, listing = listing1, status = status))

        val interest = service.proposeInterest(MANDATE_ID, LISTING_ID)!!

        assertFalse(interest.changed)
        assertEquals(status, interest.match.status)
        verify(matchDao, never()).save(any())
    }

    @Test
    fun `acceptInterest refuses the customer's own property`() {
        givenInterest(null, null)

        assertNull(service.acceptInterest(MANDATE_ID, LISTING_ID))

        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `acceptInterest accepts on a search that isn't approved`() {
        val assigned = search.copy(status = MandateStatus.ASSIGNED)
        val listing = listing1
        doReturn(assigned).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)
        doReturn(Optional.of(listing)).whenever(listingDao).findById(LISTING_ID)
        doReturn(score(0.9)).whenever(matcher).scoreInterest(eq(assigned), eq(listing), any(), eq(today))
        doReturn(null).whenever(matchDao).findByMandateAndListing(assigned, listing)

        val interest = service.acceptInterest(MANDATE_ID, LISTING_ID)!!

        assertTrue(interest.changed)
        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(MatchStatus.ACCEPTED, captor.firstValue.status)
    }

    @Test
    fun `a concurrent insert is read back, not accepted twice`() {
        givenInterest(score(0.9), null)
        doThrow(DataIntegrityViolationException("dup")).whenever(matchDao).save(any())
        doReturn(null, MatchEntity(id = 9L, status = MatchStatus.ACCEPTED))
            .whenever(matchDao).findByMandateAndListing(search, listing1)

        val interest = service.acceptInterest(MANDATE_ID, LISTING_ID)!!

        assertFalse(interest.changed)
        assertEquals(9L, interest.match.id)
    }

    @Test
    fun `acceptInterest needs a published listing`() {
        doReturn(Optional.of(listing1.copy(status = ListingStatus.SOLD))).whenever(listingDao).findById(LISTING_ID)

        assertNull(service.acceptInterest(MANDATE_ID, LISTING_ID))

        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `acceptInterest needs an agent`() {
        doReturn(search.copy(agentId = null)).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)

        assertNull(service.acceptInterest(MANDATE_ID, LISTING_ID))

        verify(matchDao, never()).save(any<MatchEntity>())
    }

    @Test
    fun `a stored building match carries its counts' partials`() {
        doReturn(listOf(listing1)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.PUBLISHED)
        doReturn(MatchResult.Scored(score(0.9).copy(units = 0.8, levels = 0.6667)))
            .whenever(matcher).evaluate(eq(search), eq(listing1), any(), eq(today))

        service.matchMandate(MANDATE_ID)

        val captor = argumentCaptor<MatchEntity>()
        verify(matchDao).save(captor.capture())
        assertEquals(0.8, captor.firstValue.unitsScore, 0.000001)
        assertEquals(0.6667, captor.firstValue.levelsScore, 0.000001)
    }

    @Test
    fun `a match stored before this story reads neutral building scores`() {
        val match = MatchMapper().toMatch(MatchEntity(status = MatchStatus.ACTIVE))

        assertEquals(1.0, match.unitsScore)
        assertEquals(1.0, match.levelsScore)
    }
}
