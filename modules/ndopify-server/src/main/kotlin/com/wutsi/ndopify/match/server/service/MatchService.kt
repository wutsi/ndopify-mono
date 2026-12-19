package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.dto.SearchMatchRequest
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.SearchNearestLocationRequest
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.Predicate
import jakarta.persistence.criteria.Root
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * Finds, scores and stores the listings of an agent's inventory matching its SEARCH mandates. See
 * `docs/superpowers/plans/2026-10-31-search-listing-matching.md`.
 *
 * Only an APPROVED SEARCH mandate with an agent is matched, against the PUBLISHED listings of that agent. One row per
 * (mandate, listing): a row that isn't ACTIVE (dismissed, kept, proposed...) is never touched; an ACTIVE one is
 * re-scored, or deleted when no longer matching. A run isn't one transaction: each save is its own, so a conflict (the agent dismissed the match meanwhile)
 * only skips that pair, and so does a duplicate insert by a concurrent run (ex: a listing published while
 * its agent's search is approved).
 */
@Service
class MatchService(
    private val dao: MatchRepository,
    private val mandateDao: MandateRepository,
    private val listingDao: ListingRepository,
    private val matcher: Matcher,
    private val locationService: LocationService,
    private val tenantService: TenantService,
    private val clock: Clock,
    private val mandateService: MandateService,
    private val closedListingOfferGrace: ClosedListingOfferGrace,

    @param:Value("\${ndopify.match.min-score}") private val minScore: Double,
    @param:Value("\${ndopify.match.nearby-radius-km}") private val nearbyRadiusKm: Double,
    @param:Value("\${ndopify.match.nearby-max-neighborhoods}") private val nearbyMaxNeighborhoods: Int,
    @param:Value("\${ndopify.match.ownership-bonus}") private val ownershipBonus: Double,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MatchService::class.java)

        // Not proposed (or the proposal expired unanswered) nor dismissed: the agent may still propose or dismiss it
        val OPEN_STATUSES = setOf(MatchStatus.ACTIVE, MatchStatus.SHORTLISTED, MatchStatus.EXPIRED)

        // The own matches that show the agent's inventory still has nothing for the search
        val NON_VIABLE_OWN_STATUSES = setOf(MatchStatus.DISMISSED, MatchStatus.REJECTED)

        // A search whose matches stay readable: active, or parked under offer while its accepted offer is settled
        val LIVE_SEARCH_STATUSES = setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER)

        // A listing that left the market: its ACCEPTED match with a recently ended offer stays for the grace window
        val CLOSED_LISTING_STATUSES = setOf(ListingStatus.CANCELLED, ListingStatus.SOLD, ListingStatus.RENTED)
    }

    fun findById(id: Long): MatchEntity {
        return dao.findById(id).orElse(null)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MATCH_NOT_FOUND))
    }

    /**
     * The matches of the mandates [SearchMatchRequest.mandateIds] and / or of the listings
     * [SearchMatchRequest.listingIds] (both when both are given), in [SearchMatchRequest.statuses] (default: ACTIVE),
     * best rank first (`rankingScore`, the score plus the verified-owner bonus when the listing's owner was verified at
     * publication, capped at 1.0; ties by score then id), all mandates together.
     *
     * A `listing-id` read is the listing's full proposal history (#738): the requested statuses are returned
     * whatever the search mandate's status and whatever the listing's status. A `mandate-id`-only read stays live-only:
     * only while the search mandate is APPROVED or UNDER_OFFER, and besides the matches of PUBLISHED listings, an
     * ACCEPTED match whose listing is CANCELLED, SOLD or RENTED is listed while its newest offer ended within
     * `ndopify.match.closed-listing.days` (inclusive, #724's ending-date rules, #731); no other status or listing is
     * widened. An accepted offer parks the search mandate and the listing's own mandate UNDER_OFFER, so the search's
     * Suivi des biens and the listing's Propositions et visites keep their accepted client; the matcher still runs
     * for APPROVED searches only.
     */
    fun search(request: SearchMatchRequest): List<MatchEntity> {
        val statuses = request.statuses.ifEmpty { listOf(MatchStatus.ACTIVE) }
        val spec = if (request.listingIds.isNotEmpty()) {
            Specification<MatchEntity> { root, _, cb ->
                cb.and(*basePredicates(root, cb, request, statuses, liveSearch = false).toTypedArray())
            }
        } else {
            val kept = if (MatchStatus.ACCEPTED in statuses) {
                val candidates = Specification<MatchEntity> { root, _, cb ->
                    val predicates = basePredicates(root, cb, request, statuses, liveSearch = true)
                    val listing = root.get<ListingEntity>("listing")
                    predicates.add(cb.equal(root.get<Any>("status"), MatchStatus.ACCEPTED))
                    predicates.add(listing.get<ListingStatus>("status").`in`(CLOSED_LISTING_STATUSES))
                    cb.and(*predicates.toTypedArray())
                }
                val ids = dao.findAll(candidates).mapNotNull { it.id }
                if (ids.isEmpty()) emptySet() else closedListingOfferGrace.keptMatchIds(ids, Date(clock.millis()))
            } else {
                emptySet()
            }
            Specification<MatchEntity> { root, _, cb ->
                val predicates = basePredicates(root, cb, request, statuses, liveSearch = true)
                val listing = root.get<ListingEntity>("listing")
                val published = cb.equal(listing.get<ListingStatus>("status"), ListingStatus.PUBLISHED)
                if (kept.isEmpty()) {
                    predicates.add(published)
                } else {
                    val stayed = cb.and(
                        listing.get<ListingStatus>("status").`in`(CLOSED_LISTING_STATUSES),
                        cb.equal(root.get<Any>("status"), MatchStatus.ACCEPTED),
                        root.get<Long>("id").`in`(kept),
                    )
                    predicates.add(cb.or(published, stayed))
                }
                cb.and(*predicates.toTypedArray())
            }
        }

        val sort = Sort.by(
            Sort.Order.asc("coBrokerage"),
            Sort.Order.desc("rankingScore"),
            Sort.Order.desc("score"),
            Sort.Order.asc("id"),
        )
        return dao.findAll(spec, OffsetLimitPageRequest(request.offset, request.limit, sort)).content
    }

    private fun basePredicates(
        root: Root<MatchEntity>,
        cb: CriteriaBuilder,
        request: SearchMatchRequest,
        statuses: List<MatchStatus>,
        liveSearch: Boolean,
    ): MutableList<Predicate> {
        val mandate = root.get<MandateEntity>("mandate")
        val listing = root.get<ListingEntity>("listing")
        val predicates = mutableListOf<Predicate>()
        if (liveSearch) {
            predicates.add(mandate.get<MandateStatus>("status").`in`(LIVE_SEARCH_STATUSES))
        }
        predicates.add(root.get<Any>("status").`in`(statuses))
        if (request.mandateIds.isNotEmpty()) {
            predicates.add(mandate.get<Long>("id").`in`(request.mandateIds))
        }
        if (request.listingIds.isNotEmpty()) {
            predicates.add(listing.get<Long>("id").`in`(request.listingIds))
        }
        return predicates
    }

    /**
     * The agent keeps an ACTIVE match, to propose it later (SHORTLISTED): no longer re-scored, like any match that
     * isn't ACTIVE. 409 MATCH_NOT_ACTIVE otherwise.
     */
    fun shortlist(id: Long): MatchEntity {
        val match = findById(id)
        if (match.status != MatchStatus.ACTIVE) {
            throw ConflictException(error = Error(code = ErrorCode.MATCH_NOT_ACTIVE))
        }
        return dao.save(match.copy(status = MatchStatus.SHORTLISTED, modifiedAt = Date(clock.millis())))
    }

    /**
     * Hides an ACTIVE, SHORTLISTED or EXPIRED match from the agent: it's never re-scored nor re-created. 409 MATCH_NOT_ACTIVE
     * otherwise. Keeps the listing's price the agent said no to (`listingPrice`), to tell a price drop later.
     */
    fun dismiss(id: Long): MatchEntity {
        val match = findById(id)
        if (match.status !in OPEN_STATUSES) {
            throw ConflictException(error = Error(code = ErrorCode.MATCH_NOT_ACTIVE))
        }
        return dao.save(
            match.copy(
                status = MatchStatus.DISMISSED,
                listingPrice = match.listing.price,
                modifiedAt = Date(clock.millis()),
            )
        )
    }

    /**
     * Matches a search mandate against its agent's inventory, then, when no viable own match is left to offer, against
     * the other agents' published listings (co-brokerage). Returns the number of ACTIVE matches stored.
     */
    fun matchMandate(mandateId: Long): Int {
        // With its neighbourhoods: not in a transaction, the lazy collection couldn't be read later
        val mandate = mandateDao.findWithNeighborhoodsById(mandateId)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
        if (mandate.mandateType != MandateType.SEARCH || mandate.status != MandateStatus.APPROVED) {
            LOGGER.info(">>> Mandate#$mandateId - NO_MATCH mandate_status=${mandate.status},  mandate_type=${mandate.mandateType}")
            return 0
        }
        val agentId = mandate.agentId ?: return 0

        val distances = distances(mandate)
        val today = today(mandate.tenantId!!)

        // 1. The agent's own inventory
        val own = listingDao.findByAgentIdAndStatus(agentId, ListingStatus.PUBLISHED)
        val ownCount = matchAll(
            own.map { listing -> Triple(mandate, listing, distances) },
            today,
            "Mandate#$mandateId",
            "own",
        )
        if (ownCount > 0 || hasViableOwnMatch(mandate.id!!)) {
            return ownCount
        }

        // 2. No own match left to offer: fall back to the other agents' listings (co-brokerage)
        val candidates = listingDao.findByCityIdAndListingTypeAndStatusAndAgentIdNot(
            mandate.cityId,
            mandate.listingType,
            ListingStatus.PUBLISHED,
            agentId,
        )
        if (candidates.isEmpty()) {
            LOGGER.info(">>> Mandate#$mandateId - NO_MATCH own_listing_count=${own.size}")
            return 0
        }
        LOGGER.info(">>> Mandate#$mandateId - CO_BROKERAGE candidate_count=${candidates.size}")
        return matchAll(
            candidates.map { listing -> Triple(mandate, listing, distances) },
            today,
            "Mandate#$mandateId",
            "co-brokerage",
        )
    }

    // A PUBLISHED own match that neither the agent nor the customer turned down
    private fun hasViableOwnMatch(mandateId: Long): Boolean =
        dao.existsViableOwnMatch(
            mandateId = mandateId,
            statuses = NON_VIABLE_OWN_STATUSES,
            listingStatus = ListingStatus.PUBLISHED,
        )

    /**
     * Re-matches every APPROVED SEARCH mandate with an agent, as [matchMandate]: catches up on a run lost after an
     * approval or a publication (failed, server stopped, executor queue full), and re-scores against today (a listing's
     * availability gets closer to a search's moving deadline). Safe to re-run: only ACTIVE rows change, and
     * `notifiedAt` is kept, so the agent isn't told twice. A mandate failing is logged and skipped. Returns the number
     * of ACTIVE matches stored.
     */
    fun matchAll(): Int {
        val ids = mandateDao.findIdsWithAgent(MandateType.SEARCH, MandateStatus.APPROVED)
        return ids.sumOf { id ->
            try {
                matchMandate(id)
            } catch (ex: Exception) {
                LOGGER.warn("Unable to match Mandate#$id", ex)
                0
            }
        }
    }

    /** Matches a published listing against its agent's open searches. Returns the number of ACTIVE matches stored. */
    fun matchListing(listingId: Long): Int {
        val listing = listingDao.findById(listingId).orElse(null)
            ?: throw NotFoundException(error = Error(code = ErrorCode.LISTING_NOT_FOUND))
        if (listing.status != ListingStatus.PUBLISHED) {
            LOGGER.info(">>> Listing#$listingId - NO_MATCH listing_status=${listing.status}")
            return 0
        }

        val mandates = mandateDao.findByAgentIdAndMandateTypeAndStatus(
            listing.agent.id!!,
            MandateType.SEARCH,
            MandateStatus.APPROVED,
        )
        if (mandates.isEmpty()) {
            LOGGER.info(">>> Listing#$listingId - NO_MATCH mandate_count=${mandates.size}")
            return 0
        }

        val today = today(listing.tenantId!!)
        return matchAll(
            mandates.map { mandate -> Triple(mandate, listing, distances(mandate)) },
            today,
            "Listing#$listingId",
            "listing",
        )
    }

    private enum class StoreOutcome { STORED, BELOW_MIN_SCORE, NOT_ACTIVE }

    private fun matchAll(
        pairs: List<Triple<MandateEntity, ListingEntity, Map<Long, Double>>>,
        today: LocalDate,
        scope: String,
        phase: String,
    ): Int {
        var matched = 0
        var belowMinScore = 0
        var notActive = 0
        val ruledOut = mutableMapOf<MatchRuleOut, Int>()
        var conflicts = 0
        pairs.forEach { (mandate, listing, distances) ->
            try {
                when (val result = matcher.evaluate(mandate, listing, distances, today)) {
                    is MatchResult.RuledOut -> {
                        ruledOut.merge(result.rule, 1, Int::plus)
                        LOGGER.debug(
                            ">>> Mandate#${mandate.id} Listing#${listing.id} - NO_MATCH reason=${result.rule} ${result.detail}",
                        )
                        discard(mandate, listing)
                    }
                    is MatchResult.Scored -> when (store(mandate, listing, result.score)) {
                        StoreOutcome.STORED -> {
                            matched++
                            LOGGER.info(
                                ">>> Mandate#${mandate.id} Listing#${listing.id} - MATCH score=${result.score.total}",
                            )
                        }
                        StoreOutcome.BELOW_MIN_SCORE -> {
                            belowMinScore++
                            LOGGER.info(
                                ">>> Mandate#${mandate.id} Listing#${listing.id} - " +
                                    "NO_MATCH reason=BELOW_MIN_SCORE score=${result.score.total} min=$minScore",
                            )
                        }
                        StoreOutcome.NOT_ACTIVE -> {
                            notActive++
                            LOGGER.debug(
                                ">>> Mandate#${mandate.id} Listing#${listing.id} - NO_MATCH reason=NOT_ACTIVE",
                            )
                        }
                    }
                }
            } catch (_: ObjectOptimisticLockingFailureException) {
                conflicts++ // The agent dismissed it meanwhile
            } catch (_: DataIntegrityViolationException) {
                conflicts++ // Another run inserted the same pair meanwhile
            }
        }
        LOGGER.info(
            ">>> $scope - MATCH_SUMMARY phase=$phase candidates=${pairs.size} matched=$matched " +
                "below_min_score=$belowMinScore not_active=$notActive ruled_out=$ruledOut",
        )
        return matched
    }

    // An own ACTIVE row is removed when its pair no longer matches; a co-brokerage row is sticky
    private fun discard(mandate: MandateEntity, listing: ListingEntity) {
        if (listing.agent.id == mandate.agentId) {
            val existing = dao.findByMandateAndListing(mandate, listing)
            if (existing != null && existing.status == MatchStatus.ACTIVE) {
                dao.delete(existing)
            }
        }
    }

    // Returns the outcome of the pair: nothing is deleted when the pair isn't ACTIVE, nor for co-brokerage
    private fun store(mandate: MandateEntity, listing: ListingEntity, score: MatchScore, force: Boolean = false): StoreOutcome {
        val coBrokerage = listing.agent.id != mandate.agentId
        val existing = dao.findByMandateAndListing(mandate, listing)
        if (existing != null && existing.status != MatchStatus.ACTIVE) {
            return StoreOutcome.NOT_ACTIVE
        }
        if (!force && score.total < minScore) {
            // A co-brokerage row was valid when created and its own-inventory situation is unchanged: kept (sticky)
            if (existing != null && !coBrokerage) {
                dao.delete(existing)
            }
            return StoreOutcome.BELOW_MIN_SCORE
        }

        val now = Date(clock.millis())
        val match = existing ?: MatchEntity(
            mandate = mandate,
            listing = listing,
            agentId = mandate.agentId!!,
            coBrokerage = coBrokerage,
            status = MatchStatus.ACTIVE,
            createdAt = now,
        )
        dao.save(
            match.copy(
                coBrokerage = coBrokerage,
                score = score.total,
                rankingScore = rank(listing, score.total),
                typeScore = score.type,
                neighborhoodScore = score.neighborhood,
                priceScore = score.price,
                roomsScore = score.rooms,
                unitsScore = score.units,
                levelsScore = score.levels,
                leaseTermScore = score.leaseTerm,
                amenitiesScore = score.amenities,
                availabilityScore = score.availability,
                furnitureScore = score.furniture,
                distanceKm = score.distanceKm,
                missingAmenities = score.missingAmenities,
                listingPrice = listing.price,
                modifiedAt = now,
            )
        )
        return StoreOutcome.STORED
    }

    // A listing whose owner was verified ranks `ownership-bonus` higher, never above 1.0: a bonus, not a strict sort.
    // The raw score keeps deciding min-score and the display.
    private fun rank(listing: ListingEntity, score: Double): Double =
        if (listing.ownershipVerified) minOf(1.0, score + ownershipBonus) else score

    /**
     * The match of (mandate, listing) the customer asked for on the listing's public page: recorded ACCEPTED,
     * `answeredAt` and `interestAt` = now, whatever the row's prior status (ACTIVE, PROPOSED, SHORTLISTED, EXPIRED,
     * DISMISSED, REJECTED: the old rejection reason is cleared). An already-ACCEPTED row is left as is
     * (`changed = false`) and keeps its `interestAt`. The explicit interest bypasses `min-score` and every Matcher rule
     * but the customer's own property. [changed] tells the caller to e-mail the customer once and lets the 24-hour
     * interest nudge pick the like up. Null when the mandate isn't a SEARCH with an agent, the listing isn't
     * PUBLISHED, or it's the customer's own property.
     */
    @Transactional
    fun acceptInterest(mandateId: Long, listingId: Long): Interest? {
        val mandate = mandateDao.findWithNeighborhoodsById(mandateId) ?: return null
        if (mandate.mandateType != MandateType.SEARCH || mandate.agentId == null) {
            return null
        }
        val listing = listingDao.findById(listingId).orElse(null) ?: return null
        if (listing.status != ListingStatus.PUBLISHED) {
            return null
        }
        val score = matcher.scoreInterest(mandate, listing, distances(mandate), today(mandate.tenantId!!)) ?: return null
        val existing = dao.findByMandateAndListing(mandate, listing)
        if (existing?.status == MatchStatus.ACCEPTED) {
            return Interest(existing, changed = false)
        }

        val now = Date(clock.millis())
        val match = existing ?: MatchEntity(
            mandate = mandate,
            listing = listing,
            agentId = mandate.agentId,
            coBrokerage = listing.agent.id != mandate.agentId,
            status = MatchStatus.ACCEPTED,
            createdAt = now,
        )
        return try {
            Interest(dao.save(accepted(match, listing, score, now)), changed = true)
        } catch (_: DataIntegrityViolationException) {
            // A concurrent request inserted the pair: read it, and reopen it only if it isn't accepted yet
            val row = dao.findByMandateAndListing(mandate, listing) ?: return null
            if (row.status == MatchStatus.ACCEPTED) {
                Interest(row, changed = false)
            } else {
                Interest(dao.save(accepted(row, listing, score, now)), changed = true)
            }
        }
    }

    /**
     * The match of (mandate, listing) proposed to the customer for a listing it asked for on the public page without
     * proving it speaks for it: recorded PROPOSED, `proposedAt` = now, when the row is new or open (ACTIVE,
     * SHORTLISTED, EXPIRED). A row in another status (already PROPOSED, ACCEPTED, REJECTED, DISMISSED) is left as is
     * (`changed = false`): an answered row is final, so a stranger can neither re-propose nor reopen it. Same hard
     * rules and score as [acceptInterest]; the customer is e-mailed the proposal and the agent learns nothing until the
     * answer. Null when the mandate isn't a SEARCH with an agent, the listing isn't PUBLISHED, or it's the customer's
     * own property.
     */
    @Transactional
    fun proposeInterest(mandateId: Long, listingId: Long): Interest? {
        val mandate = mandateDao.findWithNeighborhoodsById(mandateId) ?: return null
        if (mandate.mandateType != MandateType.SEARCH || mandate.agentId == null) {
            return null
        }
        val listing = listingDao.findById(listingId).orElse(null) ?: return null
        if (listing.status != ListingStatus.PUBLISHED) {
            return null
        }
        val score = matcher.scoreInterest(mandate, listing, distances(mandate), today(mandate.tenantId!!)) ?: return null
        val existing = dao.findByMandateAndListing(mandate, listing)
        if (existing != null && existing.status !in OPEN_STATUSES) {
            return Interest(existing, changed = false)
        }

        val now = Date(clock.millis())
        val match = existing ?: MatchEntity(
            mandate = mandate,
            listing = listing,
            agentId = mandate.agentId,
            coBrokerage = listing.agent.id != mandate.agentId,
            status = MatchStatus.PROPOSED,
            createdAt = now,
        )
        return try {
            Interest(dao.save(proposed(match, listing, score, now)), changed = true)
        } catch (_: DataIntegrityViolationException) {
            // A concurrent request inserted the pair: read it, and propose it only if it isn't answered yet
            val row = dao.findByMandateAndListing(mandate, listing) ?: return null
            if (row.status !in OPEN_STATUSES) {
                Interest(row, changed = false)
            } else {
                Interest(dao.save(proposed(row, listing, score, now)), changed = true)
            }
        }
    }

    private fun proposed(match: MatchEntity, listing: ListingEntity, score: MatchScore, now: Date): MatchEntity =
        match.copy(
            coBrokerage = listing.agent.id != match.mandate.agentId,
            status = MatchStatus.PROPOSED,
            proposedAt = now,
            score = score.total,
            rankingScore = rank(listing, score.total),
            typeScore = score.type,
            neighborhoodScore = score.neighborhood,
            priceScore = score.price,
            roomsScore = score.rooms,
            unitsScore = score.units,
            levelsScore = score.levels,
            leaseTermScore = score.leaseTerm,
            amenitiesScore = score.amenities,
            availabilityScore = score.availability,
            furnitureScore = score.furniture,
            distanceKm = score.distanceKm,
            missingAmenities = score.missingAmenities,
            listingPrice = listing.price,
            modifiedAt = now,
        )

    private fun accepted(match: MatchEntity, listing: ListingEntity, score: MatchScore, now: Date): MatchEntity =
        match.copy(
            coBrokerage = listing.agent.id != match.mandate.agentId,
            status = MatchStatus.ACCEPTED,
            answeredAt = now,
            interestAt = now,
            rejectionReasonCode = null,
            rejectionReason = null,
            score = score.total,
            rankingScore = rank(listing, score.total),
            typeScore = score.type,
            neighborhoodScore = score.neighborhood,
            priceScore = score.price,
            roomsScore = score.rooms,
            unitsScore = score.units,
            levelsScore = score.levels,
            leaseTermScore = score.leaseTerm,
            amenitiesScore = score.amenities,
            availabilityScore = score.availability,
            furnitureScore = score.furniture,
            distanceKm = score.distanceKm,
            missingAmenities = score.missingAmenities,
            listingPrice = listing.price,
            modifiedAt = now,
        )

    // Distance (km) from each neighbourhood of the mandate's city to the nearest of the mandate's: 0 for its own
    private fun distances(mandate: MandateEntity): Map<Long, Double> {
        if (mandate.neighborhoodIds.isEmpty()) {
            return emptyMap()
        }
        val nearby = locationService.searchNearest(
            SearchNearestLocationRequest(
                ids = mandate.neighborhoodIds,
                type = LocationType.NEIGHBORHOOD,
                parentId = mandate.cityId, // Never a neighbourhood of another city, however close
                radius = nearbyRadiusKm,
                limit = nearbyMaxNeighborhoods,
            )
        ).associate { (location, distance) -> location.id to distance }
        return nearby + mandate.neighborhoodIds.associateWith { 0.0 }
    }

    private fun today(tenantId: Long): LocalDate =
        LocalDate.now(clock.withZone(ZoneId.of(tenantService.findById(tenantId).timeZone)))
}
