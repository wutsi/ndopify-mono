package com.wutsi.ndopify.listing.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.CreateListingRequest
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingSectionStatus
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.SearchListingRequest
import com.wutsi.ndopify.listing.dto.UpdateListingRequest
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.event.ListingPublicationRequestedEvent
import com.wutsi.ndopify.listing.server.event.ListingVerificationRequestedEvent
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.mandate.server.service.OwnershipReasonCodes
import com.wutsi.ndopify.mandate.server.service.OwnershipVerdictService
import com.wutsi.ndopify.mandate.server.service.RentalTerms
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
import jakarta.persistence.criteria.Predicate
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDate
import java.util.Date

/**
 * The changes are checked by [ListingAccessService] (the reads by `ListingEndpoints`): an admin, or the agent.
 * [createForOnboarded] is system-internal and checks no caller access.
 */
@Service
class ListingService(
    private val dao: ListingRepository,
    private val mandateService: MandateService,
    private val agentService: AgentService,
    private val customerService: CustomerService,
    private val publishedNotifier: ListingPublishedNotifier,
    private val sentBackNotifier: ListingSentBackNotifier,
    private val sectionService: ListingSectionService,
    private val locationService: LocationService,
    private val accessService: ListingAccessService,
    private val ownershipVerdictService: OwnershipVerdictService,
    @param:Value("\${ndopify.listing.publish.require-owner-verification}")
    private val requireOwnerVerification: Boolean,
    private val clock: Clock,
    private val eventPublisher: ApplicationEventPublisher,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(ListingService::class.java)

        /**
         * The verdict's reason codes that contradict the seller: read by the publication gate and by
         * `ListingJobs.publish`.
         */
        internal val CONTRADICTION_CODES: Set<String> = setOf(
            OwnershipReasonCodes.ID_NAME_MISMATCH,
            OwnershipReasonCodes.DOCUMENT_NAME_MISMATCH,
            OwnershipReasonCodes.PROPERTY_MISMATCH,
            OwnershipReasonCodes.ID_EXPIRED,
        )
    }

    init {
        if (!requireOwnerVerification) {
            LOGGER.warn(
                "ndopify.listing.publish.require-owner-verification=false: only a contradicted ownership verdict is " +
                    "refused, a PENDING or unusable one is published",
            )
        }
    }

    /** Newest first. */
    fun search(request: SearchListingRequest): List<ListingEntity> {
        val sort = Sort.by(Sort.Direction.DESC, "id")
        return dao.findAll(specification(request), OffsetLimitPageRequest(request.offset, request.limit, sort)).content
    }

    /** The whole filtered set, not the page. */
    fun count(request: SearchListingRequest): Long = dao.count(specification(request))

    private fun specification(request: SearchListingRequest): Specification<ListingEntity> {
        return Specification { root, _, cb ->
            val predicates = mutableListOf<Predicate>()

            if (request.ids.isNotEmpty()) {
                predicates.add(root.get<Long>("id").`in`(request.ids))
            }
            if (request.mandateIds.isNotEmpty()) {
                predicates.add(root.get<MandateEntity>("mandate").get<Long>("id").`in`(request.mandateIds))
            }
            request.agentId?.let { agentId ->
                predicates.add(cb.equal(root.get<Any>("agent").get<Long>("id"), agentId))
            }
            request.propertyCategory?.let { propertyCategory ->
                predicates.add(cb.equal(root.get<Any>("propertyCategory"), propertyCategory))
            }
            request.listingType?.let { listingType ->
                predicates.add(cb.equal(root.get<Any>("listingType"), listingType))
            }
            if (request.statuses.isNotEmpty()) {
                predicates.add(root.get<Any>("status").`in`(request.statuses))
            }
            if (request.propertyTypes.isNotEmpty()) {
                predicates.add(root.get<Any>("propertyType").`in`(request.propertyTypes))
            }
            request.cityId?.let { cityId ->
                predicates.add(cb.equal(root.get<Long>("cityId"), cityId))
            }
            if (request.neighborhoodIds.isNotEmpty()) {
                predicates.add(root.get<Long>("neighborhoodId").`in`(request.neighborhoodIds))
            }
            request.furnitureType?.let { furnitureType ->
                predicates.add(cb.equal(root.get<Any>("furnitureType"), furnitureType))
            }
            request.minPrice?.let { minPrice ->
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice))
            }
            request.maxPrice?.let { maxPrice ->
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice))
            }
            request.availableFrom?.let { date ->
                // Available by that date: from then or earlier, or without a date
                val availableFrom = root.get<LocalDate>("availableFrom")
                predicates.add(cb.or(cb.isNull(availableFrom), cb.lessThanOrEqualTo(availableFrom, date)))
            }
            request.rooms?.trim()?.ifEmpty { null }?.let { rooms ->
                // "2": exactly 2 rooms, "2+": 2 or more. Anything else is ignored
                val count = count(rooms)
                if (count != null) {
                    predicates.add(
                        if (rooms.endsWith("+")) {
                            cb.greaterThanOrEqualTo(root.get("rooms"), count)
                        } else {
                            cb.equal(root.get<Int>("rooms"), count)
                        }
                    )
                }
            }

            cb.and(*predicates.toTypedArray())
        }
    }

    fun findById(id: Long): ListingEntity {
        return dao.findById(id).orElse(null)
            ?: throw NotFoundException(error = Error(code = ErrorCode.LISTING_NOT_FOUND))
    }

    /** The listing of a mandate, if any: one per LISTING mandate. */
    fun findByMandateId(mandateId: Long): ListingEntity? = dao.findByMandateId(mandateId)

    /** The listings of [ids] that exist in the tenant, in one read; a missing one is left out. */
    fun findAllByIds(ids: Collection<Long>): List<ListingEntity> = dao.findAllById(ids).toList()

    /** The VERIFIED listings after [id], in id order: the publish job's keyset page. */
    fun findVerifiedAfter(id: Long, limit: Int): List<ListingEntity> =
        dao.findByStatusAndIdGreaterThanOrderByIdAsc(ListingStatus.VERIFIED, id, OffsetLimitPageRequest(0, limit))

    /**
     * Creates the DRAFT listing of a mandate, from its property: 404 MANDATE_NOT_FOUND, 403 HTTP_ACCESS_DENIED but for
     * an admin or the mandate's agent, 409 MANDATE_NOT_ASSIGNED for a
     * mandate without agent (the listing's agent is the mandate's), 409 LISTING_ALREADY_EXISTS if it already has one.
     */
    @Transactional
    fun create(request: CreateListingRequest): ListingEntity {
        val mandate = mandateService.findById(request.mandateId)
        accessService.ensureCanCreate(mandate)
        return createDraft(mandate, bathrooms = null)
    }

    /**
     * Creates the DRAFT listing of a mandate its agent onboarded over Telegram, with the bathrooms the agent gave.
     * System-internal: the onboarding already authorized it, so no [ListingAccessService] check. 409
     * MANDATE_NOT_ASSIGNED for a mandate without agent, 409 LISTING_ALREADY_EXISTS if it already has one.
     */
    @Transactional
    fun createForOnboarded(mandate: MandateEntity, bathrooms: Int?): ListingEntity {
        return createDraft(mandate, bathrooms)
    }

    /**
     * Saves the GPS position captured from the Telegram position-capture flow on the agent's own DRAFT listing whose
     * mandate has not ended: validates [latitude] (`-90.0..90.0`) and [longitude] (`-180.0..180.0`) before any read
     * or write (throwing [IllegalArgumentException] when out of range), then loads the listing under the tenant
     * filter, re-checks it is [agentId]'s own DRAFT listing whose mandate has not ended ([ListingEntity.isOpenDraftOf]),
     * and saves only `latitude`, `longitude` and `modifiedAt` (plus the optimistic-lock version). Returns null without
     * saving when the listing is missing, another agent's, no longer DRAFT or its mandate has ended. Publishes no
     * event and calls no notifier, access, photo, verifier or publication service; an outside-neighbourhood position
     * is stored as sent.
     */
    @Transactional
    fun updatePositionForAgent(
        listingId: Long,
        agentId: Long,
        latitude: Double,
        longitude: Double,
    ): ListingEntity? {
        if (latitude !in -90.0..90.0) {
            throw IllegalArgumentException("latitude out of range")
        }
        if (longitude !in -180.0..180.0) {
            throw IllegalArgumentException("longitude out of range")
        }
        val listing = dao.findById(listingId).orElse(null) ?: return null
        if (!listing.isOpenDraftOf(agentId)) {
            return null
        }
        return dao.save(
            listing.copy(
                latitude = latitude,
                longitude = longitude,
                modifiedAt = Date(clock.millis()),
            ),
        )
    }

    private fun createDraft(mandate: MandateEntity, bathrooms: Int?): ListingEntity {
        val agentId = mandate.agentId
            ?: throw ConflictException(Error(ErrorCode.MANDATE_NOT_ASSIGNED))
        if (dao.existsByMandate(mandate)) {
            throw ConflictException(Error(ErrorCode.LISTING_ALREADY_EXISTS))
        }

        val now = Date(clock.millis())
        return dao.save(
            ListingEntity(
                mandate = mandate,
                agent = agentService.findById(agentId),
                status = ListingStatus.DRAFT,
                propertyCategory = mandate.propertyCategory,
                listingType = mandate.listingType,
                cityId = mandate.cityId,
                // The mandate's neighbourhoods aren't checked: its first one of the city, if any
                neighborhoodId = mandate.neighborhoodIds.firstOrNull { id -> isNeighborhood(id, mandate.cityId) },
                propertyType = mandate.propertyType,
                furnitureType = mandate.furnitureType,
                rooms = count(mandate.rooms),
                bathrooms = bathrooms,
                parkings = count(mandate.parkings),
                area = mandate.area,
                levels = mandate.levels,
                units = mandate.units,
                waterMeter = mandate.waterMeter,
                dedicatedWaterMeter = mandate.dedicatedWaterMeter,
                waterTank = mandate.waterTank,
                waterWell = mandate.waterWell,
                electricityMeter = mandate.electricityMeter,
                dedicatedElectricityMeter = mandate.dedicatedElectricityMeter,
                generatorSet = mandate.generatorSet,
                solarPanel = mandate.solarPanel,
                roadPaved = mandate.roadPaved,
                trackAccessibleByCar = mandate.trackAccessibleByCar,
                trackInaccessibleByCar = mandate.trackInaccessibleByCar,
                securedFenced = mandate.securedFenced,
                securityGuard = mandate.securityGuard,
                videoSurveillance = mandate.videoSurveillance,
                price = mandate.price,
                currencyCode = mandate.currencyCode,
                pricePeriodicityType = mandate.pricePeriodicityType,
                securityDeposit = mandate.securityDeposit,
                advanceRent = mandate.advanceRent,
                leaseTerm = mandate.leaseTerm,
                noticePeriod = mandate.noticePeriod,
                availableFrom = mandate.availableFrom,
                createdAt = now,
                modifiedAt = now,
            )
        )
    }

    /**
     * Saves one section of a DRAFT listing, which is then VERIFIED on its checklist: only the section's fields, as
     * sent (a null clears an optional field). 404 LISTING_NOT_FOUND, 403 HTTP_ACCESS_DENIED but for an admin or its
     * agent, 409 LISTING_VERSION_CONFLICT if [UpdateListingRequest.version] isn't
     * the listing's, 409 LISTING_NOT_DRAFT once sent; then 400 for no section, PHOTOS (uploaded, not saved), a
     * required field missing or a neighbourhood that isn't one of the listing's city. The city never changes: it's
     * the mandate's, the agent's area. A building sold as a whole has no bathrooms nor parkings, and its AMENITIES
     * section is refused.
     */
    @Transactional
    fun update(id: Long, request: UpdateListingRequest): ListingEntity {
        val listing = findById(id)
        accessService.ensureCanUpdate(listing)
        if (request.version != listing.version) {
            throw ConflictException(Error(ErrorCode.LISTING_VERSION_CONFLICT))
        }
        if (listing.status != ListingStatus.DRAFT) {
            throw ConflictException(Error(ErrorCode.LISTING_NOT_DRAFT))
        }

        val updated = when (request.section) {
            ListingSection.LOCATION -> listing.copy(
                neighborhoodId = required(
                    "neighborhoodId",
                    request.neighborhoodId?.takeIf { id -> isNeighborhood(id, listing.cityId) }
                ),
                landmark = required("landmark", request.landmark?.trim()?.ifEmpty { null }),
                accessDirections = request.accessDirections?.trim()?.ifEmpty { null },
            )

            ListingSection.GPS -> listing.copy(
                latitude = required("latitude", request.latitude?.takeIf { it in -90.0..90.0 }),
                longitude = required("longitude", request.longitude?.takeIf { it in -180.0..180.0 }),
            )

            ListingSection.PROPERTY -> listing.copy(
                propertyCategory = required(
                    "propertyCategory",
                    request.propertyCategory?.takeIf { it != PropertyCategory.UNKNOWN }
                ),
                propertyType = required("propertyType", request.propertyType),
                furnitureType = request.furnitureType,
                rooms = request.rooms,
                // A building sold as a whole has no bathrooms nor parkings
                bathrooms = request.bathrooms.takeIf { !ListingSectionService.soldBuilding(listing) },
                livingRooms = request.livingRooms,
                kitchens = request.kitchens,
                parkings = request.parkings.takeIf { !ListingSectionService.soldBuilding(listing) },
                area = required("area", request.area?.takeIf { it > 0 }),
                levels = request.levels,
                units = request.units,
                floorLevel = request.floorLevel,
            )

            ListingSection.AMENITIES -> {
                if (ListingSectionService.soldBuilding(listing)) {
                    throw invalid("section")
                }
                // The road access is one answer
                val roadAccess = listOf(request.roadPaved, request.trackAccessibleByCar, request.trackInaccessibleByCar)
                if (roadAccess.count { it == true } != 1) {
                    throw invalid("roadPaved")
                }
                listing.copy(
                    waterMeter = request.waterMeter == true,
                    dedicatedWaterMeter = request.dedicatedWaterMeter == true,
                    waterTank = request.waterTank == true,
                    waterWell = request.waterWell == true,
                    electricityMeter = request.electricityMeter == true,
                    dedicatedElectricityMeter = request.dedicatedElectricityMeter == true,
                    generatorSet = request.generatorSet == true,
                    solarPanel = request.solarPanel == true,
                    roadPaved = request.roadPaved == true,
                    trackAccessibleByCar = request.trackAccessibleByCar == true,
                    trackInaccessibleByCar = request.trackInaccessibleByCar == true,
                    securedFenced = request.securedFenced == true,
                    securityGuard = request.securityGuard == true,
                    videoSurveillance = request.videoSurveillance == true,
                )
            }

            ListingSection.TERMS -> listing.copy(
                price = required("price", request.price?.takeIf { it > 0 }),
                securityDeposit = optionalMonths("securityDeposit", request.securityDeposit),
                advanceRent = optionalMonths("advanceRent", request.advanceRent),
                leaseTerm = request.leaseTerm,
                noticePeriod = request.noticePeriod,
                availableFrom = required("availableFrom", request.availableFrom),
            )

            ListingSection.REMARKS -> listing.copy(
                agentRemarks = request.agentRemarks?.trim()?.ifEmpty { null },
            )

            ListingSection.PHOTOS, ListingSection.UNKNOWN -> throw invalid("section")
        }

        val now = Date(clock.millis())
        sectionService.verify(id, request.section, now)
        return dao.save(updated.copy(modifiedAt = now))
    }

    /**
     * Sends a DRAFT listing for verification, once its checklist is done: UNDER_VERIFICATION, the verification itself
     * requested asynchronously by `ListingVerificationRequestedEvent`, handled in `ListingEventListener` (with
     * `ListingJobs.verify` catching up a lost event or a retry). 404 LISTING_NOT_FOUND, 403 HTTP_ACCESS_DENIED but for an admin or its agent, 409 LISTING_NOT_DRAFT once sent, then 409 LISTING_INCOMPLETE
     * while a required section isn't VERIFIED (PHOTOS: fewer than MIN_PHOTOS, one REJECTED, or no PHOTO among them).
     */
    @Transactional
    fun verify(id: Long): ListingEntity {
        val listing = findById(id)
        accessService.ensureCanUpdate(listing)
        if (listing.status != ListingStatus.DRAFT) {
            throw ConflictException(Error(ErrorCode.LISTING_NOT_DRAFT))
        }
        if (sectionService.summaries(listing).any { it.required && it.status != ListingSectionStatus.VERIFIED }) {
            throw ConflictException(Error(ErrorCode.LISTING_INCOMPLETE))
        }

        val saved = dao.save(
            listing.copy(
                status = ListingStatus.UNDER_VERIFICATION,
                modifiedAt = Date(clock.millis()),
            )
        )
        eventPublisher.publishEvent(ListingVerificationRequestedEvent(saved.id!!, saved.tenantId!!))
        return saved
    }

    /**
     * Sends a VERIFIED listing for publication: PUBLISHING, its content being generated asynchronously by
     * `ListingPublicationRequestedEvent`, handled in `ListingEventListener` (with `ListingJobs.publish` catching up a
     * lost event or a retry). 404 LISTING_NOT_FOUND, 403 HTTP_ACCESS_DENIED but for an admin or its agent, then 409
     * LISTING_NOT_VERIFIED, then 409 LISTING_OWNERSHIP_NOT_VERIFIED while the mandate's ownership verdict contradicts
     * the seller (whatever `ndopify.listing.publish.require-owner-verification`) or the flag is on and the verdict is
     * not VERIFIED ([publish]); the same save freezes `ownershipVerified`.
     */
    @Transactional
    fun publish(id: Long): ListingEntity {
        val listing = findById(id)
        accessService.ensureCanUpdate(listing)
        val saved = publish(listing)
        eventPublisher.publishEvent(ListingPublicationRequestedEvent(saved.id!!, saved.tenantId!!))
        return saved
    }

    /**
     * Sends a VERIFIED [listing] for publication: PUBLISHING, retries reset. 409 LISTING_NOT_VERIFIED first, then 409
     * LISTING_OWNERSHIP_NOT_VERIFIED while the mandate's ownership verdict (#297) contradicts the seller — one of its
     * reasons in [CONTRADICTION_CODES], refused whatever `ndopify.listing.publish.require-owner-verification` — or
     * while the flag is on and the verdict is not VERIFIED. The verdict's reasons are in `error.data["reasons"]`, as
     * `code` and (for `*_UNUSABLE`) `details`, never a name, document, path or URL. The verdict is derived in both
     * modes.
     *
     * The same save freezes `ownershipVerified` (`T_LISTING.ownership_verified`, `V22_0`) from the verdict just read:
     * `true` only for `VERIFIED`, `false` otherwise, whichever the flag. Only this save writes it; the `PUBLISHING`
     * second pass (`ListingPublisherService`) writes nothing there, and no read re-derives it; a refused publication
     * saves nothing.
     */
    @Transactional
    fun publish(listing: ListingEntity): ListingEntity {
        if (listing.status != ListingStatus.VERIFIED) {
            throw ConflictException(Error(ErrorCode.LISTING_NOT_VERIFIED))
        }
        val verification = ownershipVerdictService.verify(listing.mandate)
        val verified = verification.status == OwnershipVerificationStatus.VERIFIED
        val contradicted = verification.reasons.any { it.code in CONTRADICTION_CODES }
        if (contradicted || (requireOwnerVerification && !verified)) {
            throw ConflictException(
                Error(
                    code = ErrorCode.LISTING_OWNERSHIP_NOT_VERIFIED,
                    data = mapOf("reasons" to verification.reasons),
                )
            )
        }

        return dao.save(
            listing.copy(
                status = ListingStatus.PUBLISHING,
                retries = 0, // The publication's own attempts (ListingPublisherService.MAX_RETRIES)
                modifiedAt = Date(clock.millis()),
                ownershipVerified = verified,
            )
        )
    }

    /**
     * Notifies the agent of a PUBLISHED listing that it's published: over Telegram when #135's link gives it a chat, by
     * e-mail otherwise (not the customer, for now). Nothing is sent once the listing has moved on (no longer
     * PUBLISHED). Returns whether it was sent.
     */
    @Transactional
    fun sendPublishedNotification(id: Long): Boolean {
        val listing = findById(id)
        if (listing.status != ListingStatus.PUBLISHED) {
            return false
        }

        publishedNotifier.send(
            listing = listing,
            customer = customerService.findById(listing.mandate.customerId),
            agent = listing.agent,
        )
        return true
    }

    /**
     * Notifies the agent of a listing sent back to DRAFT that it must be corrected: over Telegram when #135's link
     * gives it a chat, by e-mail otherwise. Nothing is sent once the listing has moved on (a resubmission may have
     * taken it out of DRAFT) or has no error left: that's the guard of a notice posted after commit, which may run
     * after the agent's next change. The listener swallows a failure, so the notice is never retried. Returns whether
     * it was sent.
     */
    @Transactional
    fun sendSentBackNotification(id: Long): Boolean {
        val listing = findById(id)
        if (listing.status != ListingStatus.DRAFT || listing.errorCodes.isEmpty()) {
            return false
        }

        sentBackNotifier.send(listing, listing.agent)
        return true
    }

    /**
     * Takes the PUBLISHED listing of a closed mandate off the market: SOLD or RENTED (its `listingType`) once the
     * mandate is CLOSED, CANCELLED once it's CANCELLED, with `closedAt`. A listing in any other status (DRAFT, being
     * verified or published...) is left as is, and so is the listing of a mandate that isn't closed, or of an
     * UNKNOWN type. Returns the listing changed, or null. Called by `ListingMandateEventListener` in the mandate's
     * transaction, and by `ListingJobs.close` for a closing it missed.
     */
    @Transactional
    fun onMandateClosed(mandateId: Long): ListingEntity? {
        val mandate = mandateService.findById(mandateId)
        val listing = dao.findByMandate(mandate)
        if (listing == null || listing.status != ListingStatus.PUBLISHED) {
            return null
        }

        val status = when (mandate.status) {
            MandateStatus.CLOSED -> when (listing.listingType) {
                ListingType.SALE -> ListingStatus.SOLD
                ListingType.RENTAL -> ListingStatus.RENTED
                else -> null
            }
            MandateStatus.CANCELLED -> ListingStatus.CANCELLED
            else -> null
        } ?: return null

        val now = Date(clock.millis())
        return dao.save(listing.copy(status = status, closedAt = now, modifiedAt = now))
    }

    /** The PUBLISHED listings whose mandate is closed (CLOSED or CANCELLED): closings [onMandateClosed] missed. */
    fun findPublishedOfClosedMandates(limit: Int): List<ListingEntity> {
        return dao.findByStatusAndMandateStatusIn(
            ListingStatus.PUBLISHED,
            listOf(MandateStatus.CLOSED, MandateStatus.CANCELLED),
            OffsetLimitPageRequest(0, limit, Sort.by(Sort.Direction.ASC, "id")),
        )
    }

    // A neighbourhood of the city
    private fun isNeighborhood(id: Long, cityId: Long): Boolean {
        val location = locationService.findByIdOrNull(id)
        return location?.type == LocationType.NEIGHBORHOOD && location.parentId == cityId
    }

    private fun <T> required(name: String, value: T?): T = value ?: throw invalid(name)

    // Optional: null (none), or a legacy 0 to 24 months
    private fun optionalMonths(name: String, value: Int?): Int? {
        if (!RentalTerms.isValid(value)) throw invalid(name)
        return value
    }

    private fun invalid(name: String) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        )
    )

    // A mandate's count ("2", or "2+" for 2 or more) as a number: 2
    private fun count(value: String?): Int? = value?.trim()?.removeSuffix("+")?.toIntOrNull()
}
