package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.customer.dto.CreateCustomerRequest
import com.wutsi.ndopify.customer.dto.UpdateCustomerRequest
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.CancelMandateRequest
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.SearchMandateRequest
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.dto.UpdateMandateCoBrokerageRequest
import com.wutsi.ndopify.mandate.dto.UpdateMandateRequest
import com.wutsi.ndopify.mandate.dto.UpdateMandateVisitFeeRequest
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.event.ExistingSearchInterestEvent
import com.wutsi.ndopify.mandate.server.event.MandateApprovedEvent
import com.wutsi.ndopify.mandate.server.event.MandateClosedEvent
import com.wutsi.ndopify.mandate.server.event.MandateConfirmationRequestedEvent
import com.wutsi.ndopify.mandate.server.event.MandateCreatedEvent
import com.wutsi.ndopify.party.dto.UpdatePartyRequest
import com.wutsi.ndopify.party.server.service.PartyService
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.security.server.service.CallerService
import com.wutsi.ndopify.security.server.service.ConfirmedEmailService
import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
import jakarta.persistence.EntityManager
import jakarta.persistence.criteria.Predicate
import jakarta.transaction.Transactional
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.Date

@Service
class MandateService(
    private val dao: MandateRepository,
    private val assignmentDao: AssignmentRepository,
    private val em: EntityManager,
    private val clock: Clock,
    private val customerService: CustomerService,
    private val confirmedEmailService: ConfirmedEmailService,
    private val confirmationService: MandateConfirmationService,
    private val partyService: PartyService,
    private val callerService: CallerService,
    private val agentService: AgentService,
    private val eventPublisher: ApplicationEventPublisher,
    private val contractService: ContractService,
    private val mandateContractService: MandateContractService,
    private val dispatcher: MandateDispatcher,
    private val access: MandateAccessService,
    private val approvedNotifier: MandateApprovedNotifier,
    private val originListingResolver: OriginListingResolver,
    private val listingPublication: MandateListingPublication,
    private val tenantService: TenantService,

    // A new mandate's share of its own commission a co-broking agent earns, in % (0..50)
    @param:Value("\${ndopify.mandate.co-brokerage.rate}") private val coBrokerageRate: Int,

    // New SEARCH mandates a customer may create in 24 h, from any public form (attaching to an existing search
    // isn't counted: it creates nothing). Configured by `ndopify.mandate.max-new-searches-per-day` (default 3)
    @param:Value("\${ndopify.mandate.max-new-searches-per-day}") private val maxNewSearchesPerDay: Long,

    private val earnedCommissionDao: EarnedCommissionRepository,
) {
    companion object {
        private const val DAY_MILLIS = 86_400_000L
    }

    @Transactional
    fun search(request: SearchMandateRequest): List<MandateEntity> {
        val spec = Specification<MandateEntity> { root, query, cb ->
            query.distinct(true)

            val predicates = mutableListOf<Predicate>()

            if (request.ids.isNotEmpty()) {
                predicates.add(root.get<Long>("id").`in`(request.ids))
            }
            if (request.agentIds.isNotEmpty()) {
                predicates.add(root.get<Long>("agentId").`in`(request.agentIds))
            }
            if (request.customerIds.isNotEmpty()) {
                predicates.add(root.get<Long>("customerId").`in`(request.customerIds))
            }
            if (request.cityIds.isNotEmpty()) {
                predicates.add(root.get<Long>("cityId").`in`(request.cityIds))
            }
            if (request.neighborhoodIds.isNotEmpty()) {
                predicates.add(root.join<MandateEntity, Long>("neighborhoodIds").`in`(request.neighborhoodIds))
            }
            request.mandateType?.let { mandateType ->
                predicates.add(cb.equal(root.get<Any>("mandateType"), mandateType))
            }
            request.listingType?.let { listingType ->
                predicates.add(cb.equal(root.get<Any>("listingType"), listingType))
            }
            if (request.statuses.isNotEmpty()) {
                predicates.add(root.get<Any>("status").`in`(request.statuses))
            }
            request.closedFrom?.let { from ->
                val ended = listOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)
                predicates.add(
                    cb.or(
                        cb.isNull(root.get<MandateStatus>("status")),
                        cb.not(root.get<MandateStatus>("status").`in`(ended)),
                        cb.greaterThanOrEqualTo(root.get<Date>("closedAt"), Date.from(from)),
                    ),
                )
            }
            request.offeredTo?.let { agentId ->
                // A subquery rather than a join: the mandates offered to the agent, whatever its other assignments
                val sub = query.subquery(Long::class.java)
                val assignment = sub.from(AssignmentEntity::class.java)
                sub.select(assignment.get<MandateEntity>("mandate").get("id"))
                    .where(
                        cb.equal(assignment.get<Long>("agentId"), agentId),
                        cb.equal(assignment.get<Any>("status"), AssignmentStatus.PENDING),
                    )
                predicates.add(root.get<Long>("id").`in`(sub))
            }

            cb.and(*predicates.toTypedArray())
        }

        val mandates = dao.findAll(spec, OffsetLimitPageRequest(request.offset, request.limit, Sort.by("id"))).content
        val ids = mandates.mapNotNull { it.id }
        if (ids.isEmpty()) {
            return mandates
        }
        // Loads the page's neighbourhoods in this transaction: the summary mapper reads them after it commits.
        val withNeighborhoods = dao.findAllWithNeighborhoodsByIds(ids).associateBy { it.id }
        return ids.map { id -> withNeighborhoods.getValue(id) }
    }

    fun findByIdOrNull(id: Long, forUpdate: Boolean = false): MandateEntity? {
        return if (forUpdate) {
            dao.findByIdForUpdate(id)
        } else {
            dao.findById(id).orElse(null)
        }
    }

    fun findById(id: Long, forUpdate: Boolean = false): MandateEntity {
        return findByIdOrNull(id, forUpdate)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
    }

    /** The mandate and its neighbourhoods, loaded in this call: `GET /v1/mandates/{id}` maps them after it returns. */
    fun findWithNeighborhoodsById(id: Long): MandateEntity {
        return dao.findWithNeighborhoodsById(id)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
    }

    fun findAllByIds(ids: Collection<Long>): List<MandateEntity> = dao.findAllById(ids).toList()

    /** The mandate's own per-visit fee, or no fee when none was ever set (a legacy blank currency). */
    fun visitFee(mandate: MandateEntity): Money =
        if (mandate.visitFeeCurrency.isBlank()) Money() else Money(mandate.visitFeeAmount, mandate.visitFeeCurrency)

    /**
     * The co-brokerage share exists only where the flow consumes it: a LISTING mandate (#525). A SEARCH mandate's
     * stored rate is inert, so both co-brokerage endpoints answer 400 MANDATE_NOT_LISTING for it, whatever its status.
     */
    fun ensureIsListing(mandate: MandateEntity) {
        if (mandate.mandateType != MandateType.LISTING) {
            throw BadRequestException(error = Error(code = ErrorCode.MANDATE_NOT_LISTING))
        }
    }

    /**
     * The Earned commission a CLOSED Mandate recorded at Closing (#941, PRD-009 §5.1); null on any other Mandate or one
     * with no record (closed before the record existed, or its contract states no Commission rate).
     */
    fun earnedCommission(mandate: MandateEntity): EarnedCommissionEntity? =
        if (mandate.status == MandateStatus.CLOSED) {
            earnedCommissionDao.findByMandateId(mandate.id ?: return null)
        } else {
            null
        }

    /**
     * The LISTING mandate's co-brokerage offer (the caller runs [ensureIsListing] first). Open: its contract's success
     * commission on the base the mandate names (a sale's price, or a rental's rent × its lease term) times its share;
     * the share alone when one of them is unknown, never a computed zero for a missing figure. CLOSED (#942): the
     * Co-brokerage rate and share recorded at Closing when the Deal was co-brokered and the listing stated a rate,
     * else the configured share rate alone (a same-Agent close, a legacy close) — never a recomputed estimate.
     */
    fun coBrokerage(mandate: MandateEntity): CoBrokerage {
        if (mandate.status == MandateStatus.CLOSED) {
            val recorded = earnedCommission(mandate)
            val share = recorded?.coBrokerageShare
            return if (recorded != null && share != null) {
                CoBrokerage(
                    rate = recorded.coBrokerageRate ?: mandate.coBrokerageRate,
                    amount = Money(share, recorded.currencyCode),
                    base = Money(recorded.base, recorded.currencyCode),
                )
            } else {
                CoBrokerage(mandate.coBrokerageRate)
            }
        }
        val contract = mandate.contractId?.let { contractService.findByIdOrNull(it) }
        val base = CoBrokerageEstimates.base(mandate.listingType, mandate.price, mandate.leaseTerm, mandate.finalPrice)
        return CoBrokerageEstimates.of(
            mandate.coBrokerageRate,
            contract?.successCommissionRate?.toDouble(),
            base,
            mandate.currencyCode,
        )
    }

    /**
     * Sets a LISTING mandate's co-brokerage share: 404 MANDATE_NOT_FOUND, 403 MANDATE_ACCESS_DENIED, 400
     * MANDATE_NOT_LISTING (a SEARCH mandate, whatever its status; see [ensureIsListing]), 409 MANDATE_ALREADY_CLOSED, 409 MANDATE_CO_BROKERAGE_LOCKED (a LISTING mandate whose listing is published), 400
     * HTTP_INVALID_PARAMETER (rate outside 0..50), then 409 MANDATE_VERSION_CONFLICT. It is a mandate condition, not a
     * contract term: the contract keeps its status, its content and its signature request.
     */
    @Transactional
    fun updateCoBrokerage(id: Long, request: UpdateMandateCoBrokerageRequest): MandateEntity {
        val mandate = findByIdForUpdate(id)
        access.ensureCanUpdate(mandate)
        ensureIsListing(mandate)
        ensureNotClosed(mandate)
        if (listingPublication.isPublished(mandate.id!!)) {
            throw ConflictException(error = Error(code = ErrorCode.MANDATE_CO_BROKERAGE_LOCKED))
        }
        if (request.rate !in CoBrokerageEstimates.MIN_RATE..CoBrokerageEstimates.MAX_RATE) {
            throw invalid("rate")
        }
        if (request.version != null && request.version != mandate.version) {
            throw ConflictException(error = Error(code = ErrorCode.MANDATE_VERSION_CONFLICT))
        }
        return dao.save(mandate.copy(coBrokerageRate = request.rate, modifiedAt = Date(clock.millis())))
    }

    /**
     * Sets the mandate's per-visit fee: 404 MANDATE_NOT_FOUND, 403 MANDATE_ACCESS_DENIED, 409
     * MANDATE_ALREADY_CLOSED, 409 MANDATE_VISIT_FEE_LOCKED (a LISTING mandate whose listing is published; every save is
     * refused, even the stored amount), 400 HTTP_INVALID_PARAMETER (`visitFee.amount` < 0 or `visitFee.currency` not
     * the tenant's; see [VisitFees]), then 409 MANDATE_VERSION_CONFLICT. A SEARCH mandate has no listing and so never
     * locks. It is a mandate condition, not a contract term: the contract keeps its status, its content and its
     * signature request.
     */
    @Transactional
    fun updateVisitFee(id: Long, request: UpdateMandateVisitFeeRequest): MandateEntity {
        val mandate = findByIdForUpdate(id)
        access.ensureCanUpdate(mandate)
        ensureNotClosed(mandate)
        if (listingPublication.isPublished(mandate.id!!)) {
            throw ConflictException(error = Error(code = ErrorCode.MANDATE_VISIT_FEE_LOCKED))
        }
        val fee = VisitFees.normalize(request.visitFee, tenantService.findById(TenantContext.get()!!).currencyCode)
        if (request.version != null && request.version != mandate.version) {
            throw ConflictException(error = Error(code = ErrorCode.MANDATE_VERSION_CONFLICT))
        }
        return dao.save(
            mandate.copy(
                visitFeeAmount = fee.amount,
                visitFeeCurrency = fee.currency,
                modifiedAt = Date(clock.millis()),
            )
        )
    }

    /**
     * Creates the mandate. The customer's nationality is checked first (400 `HTTP_INVALID_PARAMETER` on `nationality`
     * when it isn't an ISO 3166-1 alpha-2 code; see [MandateNationality]), before `LISTING_NOT_FOUND` and
     * `MANDATE_RATE_LIMITED`, so a refused code writes nothing. Any new `SEARCH` mandate is capped at
     * `ndopify.mandate.max-new-searches-per-day` (default 3) per customer in 24 h, whichever public form created it; a
     * `LISTING` mandate and an interest attached to an
     * existing search are not counted (they create nothing new). A missing or blank nationality stores none, and it
     * always comes from the request, never from an origin listing: it is a contact fact, not a criterion. The
     * purchase answers are the buyer's brief: a rental keeps no financing, and a sale of any
     * type keeps its documents (empty is a valid answer). The seller's ownership documents are the seller's brief in
     * the same way: any sale keeps them, a rental has none, and they filter nothing. A building sold as a whole
     * keeps its storeys and its units; any other mandate stores neither. The implied price per m² is
     * computed on the page and never stored.
     *
     * A request seeded from a listing (the public page) speaks for the customer whose e-mail it names only when nobody
     * owns that e-mail yet (the visitor is the new customer), or when the caller's party is the party that owns it
     * (`CallerService`). An untrusted request never stores the listing as the search's origin, so `proposeOrigin`
     * cannot accept it at approval.
     */
    @Transactional
    fun create(request: CreateMandateRequest): MandateEntity {
        val nationality = nationality(request.nationality)
        validateRentalTerms(request.securityDeposit, request.advanceRent)
        // A mandate seeded from a listing takes its criteria and budget from the listing, never from the request: the
        // public page can't be turned into an arbitrary search
        val origin = request.originListingId?.let { id ->
            originListingResolver.resolve(id)
                ?: throw NotFoundException(error = Error(code = ErrorCode.LISTING_NOT_FOUND))
        }
        val criteria = origin?.criteria ?: request
        val sale = criteria.listingType == ListingType.SALE
        // A building sold as a whole is captured by its storeys and its units; a rental building keeps today's model
        val buildingSale = sale && criteria.propertyType == PropertyType.BUILDING
        val titleDocuments = criteria.titleDocuments
            .filter { sale && it != TitleDocumentType.UNKNOWN }
            .distinct()
        val ownershipDocuments = criteria.ownershipDocuments
            .filter { sale && it != TitleDocumentType.UNKNOWN }
            .distinct()
        // A request speaks for the customer when nobody owns its e-mail yet (the visitor is the new customer), or when
        // the caller's token is that party's: otherwise a stranger is asking for a listing on someone else's behalf
        val owner = partyService.findByEmailOrNull(request.email)
        val speaksForCustomer = owner == null || owner.id == callerService.findPartyIdOrNull()
        // A signed-in owner of the address, or an address already confirmed (a previous mandate, an OTP sign-in), is
        // trusted: the mandate goes to an agent at once, with no confirmation e-mail
        val callerPartyId = callerService.findPartyIdOrNull()
        val confirmed = (owner != null && callerPartyId != null && owner.id == callerPartyId) ||
            confirmedEmailService.isConfirmed(request.email)
        val customer = customerService.findOrCreate(
            CreateCustomerRequest(
                firstName = request.firstName,
                lastName = request.lastName,
                email = request.email,
                whatsappNumber = request.whatsappNumber,
            )
        )

        val now = Date(clock.millis())
        if (origin != null) {
            // One search of a city and listing type per customer: the listing attaches to it instead of duplicating it
            dao.findFirstByCustomerIdAndMandateTypeAndCityIdAndListingTypeAndStatusNotInOrderByIdDesc(
                customerId = customer.id!!,
                mandateType = MandateType.SEARCH,
                cityId = criteria.cityId,
                listingType = criteria.listingType,
                statuses = listOf(MandateStatus.CLOSED, MandateStatus.CANCELLED),
            )?.let { existing ->
                // The listing the customer asked for is remembered as the search's origin: a search without an agent
                // yet can't have a match, and an approved one records it ACCEPTED (MatchInterestService, and
                // MatchInterestService.proposeOrigin on its approval). A request that doesn't speak for the customer
                // keeps no origin, so its approval accepts nothing.
                val attached = if (speaksForCustomer && existing.originListingId == null) {
                    dao.save(existing.copy(originListingId = origin.id, modifiedAt = now))
                } else {
                    existing
                }
                eventPublisher.publishEvent(
                    ExistingSearchInterestEvent(
                        mandateId = attached.id!!,
                        listingId = origin.id,
                        tenantId = TenantContext.get()!!,
                        accepted = speaksForCustomer,
                    ),
                )
                // The search was still waiting for its address: this confirmed submission dispatches it now (AC7)
                if (attached.status == MandateStatus.PENDING_CONFIRMATION && confirmed) {
                    return confirmationService.confirm(attached)
                }
                return attached
            }
        }
        // A public form can't flood an agent: any new SEARCH mandate is capped per customer, whatever created it.
        // Attaching the interest to an existing search returns above and creates nothing, so it is not counted.
        if (criteria.mandateType == MandateType.SEARCH) {
            val recent = dao.countByCustomerIdAndMandateTypeAndCreatedAtAfter(
                customerId = customer.id!!,
                mandateType = MandateType.SEARCH,
                after = Date(now.time - DAY_MILLIS),
            )
            if (recent >= maxNewSearchesPerDay) {
                throw ConflictException(error = Error(code = ErrorCode.MANDATE_RATE_LIMITED))
            }
        }
        // A fresh token only when the address must be confirmed; the mandate is dispatched by the link's confirmation
        val token = if (confirmed) null else confirmationService.newToken()
        val mandate = dao.save(
            MandateEntity(
                customerId = customer.id ?: -1,
                coBrokerageRate = coBrokerageRate,
                status = if (confirmed) MandateStatus.PENDING_ASSIGNMENT else MandateStatus.PENDING_CONFIRMATION,
                confirmationTokenHash = token?.hash,
                confirmationSentAt = token?.let { now },
                confirmationExpiresAt = token?.let { confirmationService.expiresAt(now) },
                originListingId = origin?.id?.takeIf { origin.published && speaksForCustomer },
                propertyCategory = criteria.propertyCategory,
                mandateType = criteria.mandateType,
                listingType = criteria.listingType,
                financingType = criteria.financingType?.takeIf { sale },
                titleDocuments = titleDocuments,
                ownershipDocuments = ownershipDocuments,
                cityId = criteria.cityId,
                neighborhoodIds = criteria.neighbourhoodIds,
                propertyType = criteria.propertyType,
                furnitureType = criteria.furnitureType,
                rooms = criteria.rooms,
                parkings = criteria.parkings,
                area = criteria.area,
                levels = criteria.levels?.takeIf { buildingSale },
                units = criteria.units?.takeIf { buildingSale },
                waterMeter = criteria.waterMeter,
                dedicatedWaterMeter = criteria.dedicatedWaterMeter,
                waterTank = criteria.waterTank,
                waterWell = criteria.waterWell,
                electricityMeter = criteria.electricityMeter,
                dedicatedElectricityMeter = criteria.dedicatedElectricityMeter,
                generatorSet = criteria.generatorSet,
                solarPanel = criteria.solarPanel,
                roadPaved = criteria.roadPaved,
                trackAccessibleByCar = criteria.trackAccessibleByCar,
                trackInaccessibleByCar = criteria.trackInaccessibleByCar,
                securedFenced = criteria.securedFenced,
                securityGuard = criteria.securityGuard,
                videoSurveillance = criteria.videoSurveillance,
                price = criteria.price.amount,
                pricePeriodicityType = criteria.price.periodicity,
                currencyCode = criteria.price.currency,
                securityDeposit = request.securityDeposit,
                advanceRent = request.advanceRent,
                leaseTerm = request.leaseTerm,
                noticePeriod = request.noticePeriod,
                movingPeriod = request.movingPeriod,
                availableFrom = request.availableFrom,
                preferredContactPeriod = request.preferredContactPeriod,
                nationality = nationality,
                comments = request.comments,
                createdAt = now,
                modifiedAt = now,
            )
        )

        // Offered to an agent after commit by a listener of the events: the confirmation mail when the address must be
        // confirmed, the dispatch itself otherwise.
        if (token == null) {
            eventPublisher.publishEvent(MandateCreatedEvent(mandateId = mandate.id!!, tenantId = TenantContext.get()!!))
        } else {
            eventPublisher.publishEvent(
                MandateConfirmationRequestedEvent(
                    mandateId = mandate.id!!,
                    tenantId = TenantContext.get()!!,
                    token = token.raw,
                ),
            )
        }
        return mandate
    }

    /**
     * Creates an already active LISTING mandate from the property an agent onboarded over Telegram: the mandate is
     * APPROVED on the agent's attestation, with no dispatch, contract or signature, and publishes no event. An invalid
     * rental term is refused first with 400 `HTTP_INVALID_PARAMETER` on `securityDeposit`/`advanceRent` and writes
     * nothing; a sale is priced once (`NONE`), a rental monthly. The optional furnishing and the eleven water,
     * electricity and access amenities are stored as given (an unanswered or unasked one stays null / false); the
     * caller decides from the final property type which answers are sent.
     */
    @Transactional
    fun createOnboarded(request: OnboardedMandate, now: Date = Date(clock.millis())): MandateEntity {
        validateRentalTerms(request.securityDeposit, request.advanceRent)
        return dao.save(
            MandateEntity(
                customerId = request.customerId,
                agentId = request.agentId,
                contractId = null,
                coBrokerageRate = coBrokerageRate,
                propertyCategory = request.propertyCategory,
                status = MandateStatus.APPROVED,
                mandateType = MandateType.LISTING,
                listingType = request.listingType,
                cityId = request.cityId,
                neighborhoodIds = request.neighborhoodIds,
                propertyType = request.propertyType,
                furnitureType = request.furnitureType,
                rooms = request.rooms,
                area = request.area,
                price = request.price,
                pricePeriodicityType = if (request.listingType == ListingType.SALE) {
                    PeriodicityType.NONE
                } else {
                    PeriodicityType.MONTHLY
                },
                currencyCode = request.currencyCode,
                securityDeposit = request.securityDeposit,
                advanceRent = request.advanceRent,
                leaseTerm = request.leaseTerm,
                availableFrom = request.availableFrom,
                waterMeter = request.waterMeter,
                dedicatedWaterMeter = request.dedicatedWaterMeter,
                waterTank = request.waterTank,
                waterWell = request.waterWell,
                electricityMeter = request.electricityMeter,
                dedicatedElectricityMeter = request.dedicatedElectricityMeter,
                generatorSet = request.generatorSet,
                solarPanel = request.solarPanel,
                roadPaved = request.roadPaved,
                trackAccessibleByCar = request.trackAccessibleByCar,
                trackInaccessibleByCar = request.trackInaccessibleByCar,
                attestationText = request.attestationText,
                attestedAt = now,
                attestationSource = request.attestationSource,
                approvedAt = now,
                createdAt = now,
                modifiedAt = now,
            )
        )
    }

    /**
     * Dispatches the mandate now. Returns the PENDING assignment, or null if nothing was offered. Not @Transactional:
     * [MandateDispatcher.dispatch] is, on another bean, so its proxy applies.
     */
    fun dispatch(id: Long): AssignmentEntity? {
        findById(id) // 404 MANDATE_NOT_FOUND, rather than a silent null
        return dispatcher.dispatch(id)
    }

    /**
     * Updates the mandate's search, until its customer signs it: 404 MANDATE_NOT_FOUND, 403 MANDATE_ACCESS_DENIED, 409
     * MANDATE_ALREADY_CLOSED (closed or cancelled), 409 MANDATE_ALREADY_APPROVED, then 409 MANDATE_VERSION_CONFLICT
     * when [UpdateMandateRequest.version] isn't the mandate's: the caller's copy is stale, saving it would overwrite the
     * change made since. A PENDING_APPROVAL mandate goes back to ASSIGNED and its contract is cancelled: the customer
     * mustn't sign the terms of before the change, and request-approval creates a new one. Like a signature, the
     * contract is locked before the mandate. The purchase answers are kept the same way as on create: no financing for
     * a rental, documents for any sale; the seller's ownership documents are kept for any sale too and filter nothing.
     * A building sale keeps its storeys and its units, and any other type clears them. The implied price
     * per m² is never stored. The nationality is checked with the rental terms, before any lock (400
     * `HTTP_INVALID_PARAMETER` on `nationality`, see [MandateNationality]); a missing or blank one keeps the mandate's,
     * so a client that doesn't send it never wipes it. It changes this mandate only, never the customer's others.
     */
    @Transactional
    fun update(id: Long, request: UpdateMandateRequest): MandateEntity {
        validateRentalTerms(request.securityDeposit, request.advanceRent)
        val nationality = nationality(request.nationality)
        val contractId = dao.findContractIdById(id)
        contractId?.let { mandateContractService.lock(it) }

        val mandate = findByIdForUpdate(id)
        access.ensureCanUpdate(mandate)
        ensureNotClosed(mandate)
        if (mandate.status == MandateStatus.APPROVED) {
            throw ConflictException(Error(ErrorCode.MANDATE_ALREADY_APPROVED))
        }
        if (mandate.contractId != contractId) {
            // Replaced meanwhile by request-approval's step 1: not the contract locked above
            throw ConflictException(Error(ErrorCode.MANDATE_VERSION_CONFLICT))
        }
        if (request.version != null && request.version != mandate.version) {
            throw ConflictException(Error(ErrorCode.MANDATE_VERSION_CONFLICT))
        }

        val status = if (mandate.status == MandateStatus.PENDING_APPROVAL) {
            contractId?.let { mandateContractService.cancel(it) }
            MandateStatus.ASSIGNED
        } else {
            mandate.status
        }
        val sale = request.listingType == ListingType.SALE
        // Leaving BUILDING (a sale land, or any rental) drops the counts: only a building sale stores them
        val buildingSale = sale && request.propertyType == PropertyType.BUILDING
        val titleDocuments = request.titleDocuments
            .filter { sale && it != TitleDocumentType.UNKNOWN }
            .distinct()
        val ownershipDocuments = request.ownershipDocuments
            .filter { sale && it != TitleDocumentType.UNKNOWN }
            .distinct()
        return dao.save(
            mandate.copy(
                status = status,
                propertyCategory = request.propertyCategory,
                listingType = request.listingType,
                financingType = request.financingType?.takeIf { sale },
                titleDocuments = titleDocuments,
                ownershipDocuments = ownershipDocuments,
                cityId = request.cityId,
                neighborhoodIds = request.neighbourhoodIds,
                propertyType = request.propertyType,
                furnitureType = request.furnitureType,
                rooms = request.rooms,
                parkings = request.parkings,
                area = request.area,
                levels = request.levels?.takeIf { buildingSale },
                units = request.units?.takeIf { buildingSale },
                waterMeter = request.waterMeter,
                dedicatedWaterMeter = request.dedicatedWaterMeter,
                waterTank = request.waterTank,
                waterWell = request.waterWell,
                electricityMeter = request.electricityMeter,
                dedicatedElectricityMeter = request.dedicatedElectricityMeter,
                generatorSet = request.generatorSet,
                solarPanel = request.solarPanel,
                roadPaved = request.roadPaved,
                trackAccessibleByCar = request.trackAccessibleByCar,
                trackInaccessibleByCar = request.trackInaccessibleByCar,
                securedFenced = request.securedFenced,
                securityGuard = request.securityGuard,
                videoSurveillance = request.videoSurveillance,
                price = request.price.amount,
                pricePeriodicityType = request.price.periodicity,
                currencyCode = request.price.currency,
                securityDeposit = request.securityDeposit,
                advanceRent = request.advanceRent,
                leaseTerm = request.leaseTerm,
                noticePeriod = request.noticePeriod,
                movingPeriod = request.movingPeriod,
                availableFrom = request.availableFrom,
                nationality = nationality ?: mandate.nationality,
                comments = request.comments,
                modifiedAt = Date(clock.millis()),
            )
        )
    }

    /**
     * Corrects the mandate's customer's own details, which every one of that customer's mandate pages shows, for that
     * customer and nobody else ([MandateAccessService.ensureIsCustomer]: no admin bypass, no agent): 404
     * MANDATE_NOT_FOUND, 403 MANDATE_ACCESS_DENIED, 409 MANDATE_ALREADY_CLOSED (closed or cancelled), then 409
     * PARTY_EMAIL_ALREADY_EXISTS when another party already owns the e-mail. A PENDING_APPROVAL mandate whose e-mail
     * changes goes back to ASSIGNED and its contract is cancelled: the customer mustn't sign a contract sent to the
     * old address, and request-approval creates a new one. A name or phone change leaves the contract. Like a
     * signature, the contract is locked before the mandate.
     */
    @Transactional
    fun updateCustomer(id: Long, request: UpdateCustomerRequest) {
        val contractId = dao.findContractIdById(id)
        contractId?.let { mandateContractService.lock(it) }

        val mandate = findByIdForUpdate(id)
        access.ensureIsCustomer(mandate)
        ensureNotClosed(mandate)

        val customer = customerService.findById(mandate.customerId)
        val email = request.email.trim().lowercase()
        val emailChanged = email != customer.party.email.lowercase()
        if (emailChanged && mandate.status == MandateStatus.PENDING_APPROVAL) {
            if (mandate.contractId != contractId) {
                // Replaced meanwhile by request-approval's step 1: not the contract locked above
                throw ConflictException(Error(ErrorCode.MANDATE_VERSION_CONFLICT))
            }
            mandate.contractId?.let { mandateContractService.cancel(it) }
            dao.save(mandate.copy(status = MandateStatus.ASSIGNED, modifiedAt = Date(clock.millis())))
        }

        partyService.update(
            customer.party,
            UpdatePartyRequest(
                firstName = request.firstName.trim(),
                lastName = request.lastName.trim(),
                email = email,
            ),
        )
        customerService.update(customer, request.whatsappNumber.trim())
    }

    /**
     * Approves the PENDING_APPROVAL mandate of a contract that all its parties have signed, and publishes a
     * [MandateApprovedEvent]. Does nothing for a contract that isn't a mandate's, or a mandate no longer waiting for
     * approval (ex: cancelled in the meantime).
     */
    @Transactional
    fun onContractSigned(contractId: String): MandateEntity? {
        val mandate = dao.findIdByContractId(contractId)?.let { id -> dao.findByIdForUpdate(id) }
        if (mandate == null || mandate.status != MandateStatus.PENDING_APPROVAL) {
            return null
        }

        val now = Date(clock.millis())
        val approved = dao.save(
            mandate.copy(
                status = MandateStatus.APPROVED,
                modifiedAt = now,
                approvedAt = now
            )
        )
        eventPublisher.publishEvent(MandateApprovedEvent(mandateId = approved.id!!, tenantId = TenantContext.get()!!))
        return approved
    }

    /**
     * Tells the agent that its mandate is approved: over Telegram when its chat is linked, by e-mail otherwise or as
     * the fallback of a failed send. Nothing is sent once the mandate has moved on (closed or cancelled in the
     * meantime), nor for a mandate without agent or contract. Returns whether a channel delivered it.
     */
    @Transactional
    fun sendApprovedNotification(id: Long): Boolean {
        val mandate = findById(id)
        val agentId = mandate.agentId
        val contractId = mandate.contractId
        if (mandate.status != MandateStatus.APPROVED || agentId == null || contractId == null) {
            return false
        }

        approvedNotifier.send(
            mandate = mandate,
            contract = contractService.findById(contractId),
            customer = customerService.findById(mandate.customerId),
            agent = agentService.findById(agentId),
        )
        return true
    }

    /**
     * Closes both mandates of a deal at the accepted offer's frozen price: each becomes CLOSED carrying [finalPrice],
     * [offerId] as the offer it closed on, [now] as its close date and its own age from its approval, and one
     * [MandateClosedEvent] is published per mandate (the listing and visit listeners take it from there).
     *
     * Locks both mandates by id in ascending order first (the order an acceptance takes, so the two never deadlock),
     * and re-checks under the locks: 404 [ErrorCode.MANDATE_NOT_FOUND] if either is missing, 409
     * [ErrorCode.MANDATE_NOT_UNDER_OFFER] if either left UNDER_OFFER meanwhile (a fall-through, a first close).
     * Nothing is written on a refusal.
     */
    @Transactional
    fun closeOnOffer(
        searchMandateId: Long,
        listingMandateId: Long,
        offerId: Long,
        finalPrice: Long,
        now: Date,
    ): List<MandateEntity> {
        val mandates = listOf(searchMandateId, listingMandateId).distinct().sorted().map { id ->
            // Re-read under the lock: the offer's eager associations may have loaded them first, and Hibernate does not
            // refresh an entity it already holds when the lock query runs (the OfferAcceptanceService pattern).
            findByIdForUpdate(id).also { mandate -> em.refresh(mandate) }
        }
        if (mandates.any { it.status != MandateStatus.UNDER_OFFER }) {
            throw ConflictException(Error(ErrorCode.MANDATE_NOT_UNDER_OFFER))
        }

        return mandates.map { mandate ->
            dao.save(
                mandate.copy(
                    status = MandateStatus.CLOSED,
                    finalPrice = finalPrice,
                    dealOfferId = offerId,
                    closedAt = now,
                    age = age(mandate.approvedAt ?: mandate.createdAt, now),
                    modifiedAt = now,
                )
            ).also { closed ->
                eventPublisher.publishEvent(
                    MandateClosedEvent(mandateId = closed.id!!, tenantId = TenantContext.get()!!)
                )
            }
        }
    }

    /**
     * Parks an APPROVED mandate under an accepted offer: it becomes UNDER_OFFER, so it leaves the dispatch and the
     * match flows until the deal closes. Locks the mandate first, so a concurrent approval, closing or cancellation
     * ends in one outcome: 404 [ErrorCode.MANDATE_NOT_FOUND], 409 [ErrorCode.MANDATE_NOT_APPROVED] unless it is still
     * APPROVED. Publishes no event. Callers that already hold the mandate in their session must lock it before loading
     * it — the lock does not refresh a loaded copy.
     */
    @Transactional
    fun markUnderOffer(id: Long): MandateEntity {
        val mandate = findByIdForUpdate(id)
        if (mandate.status != MandateStatus.APPROVED) {
            throw ConflictException(Error(ErrorCode.MANDATE_NOT_APPROVED))
        }
        return dao.save(
            mandate.copy(
                status = MandateStatus.UNDER_OFFER,
                modifiedAt = Date(clock.millis()),
            )
        )
    }

    /**
     * Reopens a mandate parked by an accepted offer whose deal fell through: it is APPROVED again, back in the
     * dispatch and match flows. Locks the mandate first, so a concurrent closing or cancellation ends in one outcome:
     * 404 [ErrorCode.MANDATE_NOT_FOUND], 409 [ErrorCode.MANDATE_NOT_UNDER_OFFER] unless it is still UNDER_OFFER.
     * Keeps [MandateEntity.approvedAt] (the mandate was approved once) and sets [modifiedAt] to [now]. Publishes no
     * event. Callers that already hold the mandate in their session must lock it before loading it (the lock does not
     * refresh a loaded copy).
     */
    @Transactional
    fun returnToApproved(id: Long, now: Date): MandateEntity {
        val mandate = findByIdForUpdate(id)
        if (mandate.status != MandateStatus.UNDER_OFFER) {
            throw ConflictException(Error(ErrorCode.MANDATE_NOT_UNDER_OFFER))
        }
        return dao.save(mandate.copy(status = MandateStatus.APPROVED, modifiedAt = now))
    }

    /**
     * Cancels a mandate that isn't closed yet, whatever its status. Its PENDING assignment, if any, is expired so the agent
     * can no longer accept it (not re-dispatched: no AssignmentClosedEvent), and its contract, if any, is cancelled so
     * the customer can no longer sign it. Locked, so it can't be closed meanwhile. The contract is locked (and
     * cancelled) before the mandate, like a signature does: a failed check below rolls its cancellation back.
     */
    @Transactional
    fun cancel(id: Long, request: CancelMandateRequest): MandateEntity {
        val contractId = dao.findContractIdById(id)
        contractId?.let { mandateContractService.cancel(it) }

        val mandate = findByIdForUpdate(id)
        access.ensureCanUpdate(mandate)
        ensureNotClosed(mandate)
        if (mandate.contractId != contractId) {
            // Linked meanwhile by request-approval's step 1: a DRAFT, which can't be signed, so locking it now is safe
            mandate.contractId?.let { mandateContractService.cancel(it) }
        }

        val now = Date(clock.millis())
        assignmentDao.findByMandateAndStatusIn(mandate, listOf(AssignmentStatus.PENDING)).forEach { assignment ->
            assignmentDao.save(assignment.copy(status = AssignmentStatus.EXPIRED, modifiedAt = now))
        }

        val cancelled = dao.save(
            mandate.copy(
                status = MandateStatus.CANCELLED,
                cancellationCode = request.cancellationCode ?: MandateCancellationCode.OTHER,
                cancellationReason = request.cancellationReason?.trim()?.ifEmpty { null },
                closedAt = now,
                modifiedAt = now,
            )
        )
        eventPublisher.publishEvent(MandateClosedEvent(mandateId = id, tenantId = TenantContext.get()!!))
        return cancelled
    }

    // The caution and the advance: null (none), or a legacy 0 to 24 months
    private fun validateRentalTerms(securityDeposit: Int?, advanceRent: Int?) {
        if (!RentalTerms.isValid(securityDeposit)) throw invalid("securityDeposit")
        if (!RentalTerms.isValid(advanceRent)) throw invalid("advanceRent")
    }

    private fun nationality(value: String?): String? = try {
        MandateNationality.normalize(value)
    } catch (_: IllegalArgumentException) {
        throw invalid("nationality")
    }

    private fun invalid(name: String) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        ),
    )

    private fun findByIdForUpdate(id: Long): MandateEntity {
        return dao.findByIdForUpdate(id)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
    }

    private fun ensureNotClosed(mandate: MandateEntity) {
        if (mandate.status == MandateStatus.CLOSED || mandate.status == MandateStatus.CANCELLED) {
            throw ConflictException(Error(ErrorCode.MANDATE_ALREADY_CLOSED))
        }
    }

    // Whole days elapsed (a mandate closed the day it's approved is 0 day old)
    private fun age(from: Date, to: Date): Int =
        Duration.ofMillis(to.time - from.time).toDays().toInt().coerceAtLeast(0)
}
