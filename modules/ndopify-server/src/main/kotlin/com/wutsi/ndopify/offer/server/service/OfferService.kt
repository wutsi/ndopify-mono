package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateDocumentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateAccessService
import com.wutsi.ndopify.mandate.server.service.MandateDocumentService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.mandate.server.service.OwnershipDocumentTypes
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.service.MatchService
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import com.wutsi.ndopify.offer.server.mapper.OfferMapper
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.util.jpa.JsonHelper
import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
import jakarta.transaction.Transactional
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.ZoneId
import java.util.Date

/**
 * An agent drafts an offer from an ACCEPTED match of its APPROVED SEARCH mandate. The match is the authority: its
 * PUBLISHED listing is the property, never a client-sent one, and one open offer ([OfferStatuses.isOpen]) exists per
 * mandate × listing. Every read shows the status the offer has now: a late one reads `EXPIRED` ([OfferMapper]).
 * Only a DRAFT is edited or deleted; [OfferSendService] sends it.
 */
@Service
class OfferService(
    private val dao: OfferRepository,
    private val mandateService: MandateService,
    private val matchService: MatchService,
    private val listingService: ListingService,
    private val documentService: MandateDocumentService,
    private val access: MandateAccessService,
    private val offerAccess: OfferAccessService,
    private val mapper: OfferMapper,
    private val numberGenerator: OfferNumberGenerator,
    private val tenantService: TenantService,
    private val customerService: CustomerService,
    private val signatureDao: OfferSignatureRepository,
    private val json: JsonHelper,
    private val clock: Clock,
    @param:Value("\${ndopify.offer.home.ended-days}") private val homeEndedDays: Long,
) {
    companion object {
        const val MAX_COMMENT_LENGTH = 1000
        const val MAX_DOCUMENTS = 5

        /** The home read's bound per group: live and in-grace ended offers, newest first, never a page of history. */
        const val HOME_LIMIT = 100
    }

    /**
     * Creates the DRAFT offer. Errors, in order: 404 [ErrorCode.MANDATE_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an admin), 409 [ErrorCode.MANDATE_NOT_APPROVED],
     * 409 [ErrorCode.MANDATE_NOT_SEARCH], 404 [ErrorCode.MATCH_NOT_FOUND] (unknown or of another mandate), 409
     * [ErrorCode.MATCH_NOT_ACCEPTED], 404 [ErrorCode.LISTING_NOT_FOUND], 409 [ErrorCode.LISTING_NOT_PUBLISHED], 409
     * [ErrorCode.LISTING_UNDER_OFFER] (the listing's mandate is `UNDER_OFFER`), 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `matchId` (the listing's type differs from the mandate's), 409
     * [ErrorCode.OFFER_ALREADY_EXISTS] with `data["offerId"]` (an open offer holds the listing; a refused, withdrawn
     * or expired one frees it, and so does a late one, [OfferStatuses.isLate], before the expiry job closes it), 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on `price`, `earnestMoney`, `leaseTerm`, `advanceRent`, `securityDeposit`,
     * `comment`, then on `documentIds`. Nothing is written on a refusal.
     *
     * The one-open-offer check runs under the mandate's lock, so two creates for the same mandate × listing run one
     * after the other; the number is generated last, in this transaction.
     */
    @Transactional
    fun create(request: CreateOfferRequest): OfferEntity {
        val mandate = mandateService.findById(request.mandateId)
        access.ensureIsAgent(mandate)
        if (mandate.status != MandateStatus.APPROVED) {
            throw conflict(ErrorCode.MANDATE_NOT_APPROVED)
        }
        if (mandate.mandateType != MandateType.SEARCH) {
            throw conflict(ErrorCode.MANDATE_NOT_SEARCH)
        }

        val match = matchService.findById(request.matchId)
        if (match.mandate.id != mandate.id) {
            throw NotFoundException(Error(code = ErrorCode.MATCH_NOT_FOUND))
        }
        if (match.status != MatchStatus.ACCEPTED) {
            throw conflict(ErrorCode.MATCH_NOT_ACCEPTED)
        }

        val listing = listingService.findById(match.listing.id ?: -1)
        if (listing.status != ListingStatus.PUBLISHED) {
            throw conflict(ErrorCode.LISTING_NOT_PUBLISHED)
        }
        if (listing.mandate.status == MandateStatus.UNDER_OFFER) {
            throw conflict(ErrorCode.LISTING_UNDER_OFFER)
        }
        if (listing.listingType != mandate.listingType) {
            throw invalid("matchId", request.matchId)
        }

        // Locked before the existence check: a second create for the same listing waits, then sees the first's row
        mandateService.findById(mandate.id!!, forUpdate = true)
        val now = Date(clock.millis())
        val existing = dao
            .findByMandateIdAndListingIdAndStatusInOrderByIdAsc(mandate.id!!, listing.id!!, OfferStatuses.OPEN)
            .firstOrNull { offer -> OfferStatuses.isOpen(offer, now) }
        if (existing != null) {
            throw conflict(ErrorCode.OFFER_ALREADY_EXISTS, mapOf("offerId" to (existing.id ?: -1)))
        }

        val rental = mandate.listingType == ListingType.RENTAL
        validateTerms(
            request.price,
            request.advanceRent,
            request.securityDeposit,
            request.leaseTerm,
            request.earnestMoney,
            request.comment,
            rental,
        )
        validateDocuments(mandate, request.documentIds)

        // Last, once everything is valid: the sequence stays locked until the commit
        val tenantId = TenantContext.get() ?: throw IllegalStateException("No tenant in context")
        val tenant = tenantService.findById(tenantId)
        val number = numberGenerator.generate(tenantId, now.toInstant(), ZoneId.of(tenant.timeZone))
        return dao.save(
            OfferEntity(
                mandate = mandate,
                match = match,
                listing = listing,
                number = number,
                status = OfferStatus.DRAFT,
                price = request.price,
                currencyCode = tenant.currencyCode, // The tenant's, never a client's
                pricePeriodicityType = if (rental) PeriodicityType.MONTHLY else PeriodicityType.NONE,
                advanceRent = if (rental) request.advanceRent else null,
                securityDeposit = if (rental) request.securityDeposit else null,
                leaseTerm = if (rental) request.leaseTerm else null,
                earnestMoney = if (rental) null else request.earnestMoney,
                comment = request.comment,
                documentIds = request.documentIds,
                createdAt = now,
                modifiedAt = now,
            )
        )
    }

    /**
     * Updates the DRAFT offer in place: the property (mandate, match, listing, number) never changes, only the terms,
     * the comment and the announced documents, from the version read. Errors, in order: 404
     * [ErrorCode.OFFER_NOT_FOUND] (unknown or of another tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's
     * agent only, never an admin), 409 [ErrorCode.OFFER_NOT_DRAFT] once sent, 409 [ErrorCode.MANDATE_NOT_APPROVED]
     * once the mandate left APPROVED, 409 [ErrorCode.MATCH_NOT_ACCEPTED] once its match left ACCEPTED, 409
     * [ErrorCode.OFFER_VERSION_CONFLICT] when `request.version` isn't the offer's, then the same 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] checks as create on `price`, `earnestMoney`, `leaseTerm`, `advanceRent`,
     * `securityDeposit`, `comment`, then on `documentIds`. Nothing is written on a refusal.
     */
    @Transactional
    fun update(id: Long, request: UpdateOfferRequest): Offer {
        val offer = findOrNull(id)
        val mandate = mandateService.findById(offer.mandate.id ?: -1)
        access.ensureIsAgent(mandate)
        ensureDraft(offer)
        if (mandate.status != MandateStatus.APPROVED) {
            throw conflict(ErrorCode.MANDATE_NOT_APPROVED)
        }
        if (offer.match.status != MatchStatus.ACCEPTED) {
            throw conflict(ErrorCode.MATCH_NOT_ACCEPTED)
        }
        if (request.version != (offer.version ?: 0)) {
            throw conflict(ErrorCode.OFFER_VERSION_CONFLICT)
        }

        val rental = offer.listing.listingType == ListingType.RENTAL
        validateTerms(
            request.price,
            request.advanceRent,
            request.securityDeposit,
            request.leaseTerm,
            request.earnestMoney,
            request.comment,
            rental,
        )
        validateDocuments(mandate, request.documentIds)

        val updated = dao.save(
            offer.copy(
                price = request.price,
                advanceRent = if (rental) request.advanceRent else null,
                securityDeposit = if (rental) request.securityDeposit else null,
                leaseTerm = if (rental) request.leaseTerm else null,
                earnestMoney = if (rental) null else request.earnestMoney,
                comment = request.comment,
                documentIds = request.documentIds,
                modifiedAt = Date(clock.millis()),
            )
        )
        return mapper.toOffer(
            entity = updated,
            documents = liveDocuments(updated, mandate),
            withDocumentIds = access.isAgent(mandate),
            customerName = customerName(mandate),
        )
    }

    /**
     * Deletes the DRAFT offer and its document references. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND] (unknown
     * or of another tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an admin), 409
     * [ErrorCode.OFFER_NOT_DRAFT] once sent (a sent offer is withdrawn, never deleted). The mandate is locked before
     * the delete, like create: a create for the same property waits, then sees the row gone, so the property can
     * receive a new offer. The offer is locked first, like a send, so a send racing the delete wins or loses whole.
     */
    @Transactional
    fun delete(id: Long) {
        // Locked first: Hibernate wouldn't refresh an offer already loaded in this transaction
        val offer = dao.findByIdForUpdate(id) ?: throw NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))
        val mandate = mandateService.findById(offer.mandate.id ?: -1)
        access.ensureIsAgent(mandate)
        ensureDraft(offer)
        // The same lock as create's: the property's one-open-offer rule holds across a delete and a create
        mandateService.findById(mandate.id ?: -1, forUpdate = true)
        dao.delete(offer)
    }

    /**
     * The offer's page: 404 [ErrorCode.OFFER_NOT_FOUND] when unknown or of another tenant, 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] for anyone but its search agent, its listing agent or an admin
     * ([OfferAccessService.ensureCanRead]). The search agent and an admin read every status; the listing agent reads
     * only the offers it received ([OfferStatuses.isReceived]: once the buyer's signature transmitted it to the
     * owner or A forwarded it after a failed automatic hand-off, and an expiry that reached the owner), else the
     * same 403 — a DRAFT is the search agent's alone. A DRAFT's documents resolve the mandate's current figures in
     * the mandate's order, a deleted one left out; a sent offer (any other status) shows the ones frozen at sending ([OfferSnapshot]).
     * Only the search agent receives their ids; the listing agent and an admin read the figures alone. The buyer's
     * answers come with their public proof (see [signatures]), never the content hash.
     */
    @Transactional
    fun find(id: Long): Offer {
        val offer = findOrNull(id)
        val mandate = mandateService.findById(offer.mandate.id ?: -1)
        val reader = offerAccess.ensureCanRead(offer)
        if (reader == OfferReadRole.LISTING_AGENT && !OfferStatuses.isReceived(offer)) {
            throw ForbiddenException(Error(code = ErrorCode.MANDATE_ACCESS_DENIED))
        }
        return mapper.toOffer(
            entity = offer,
            documents = documents(offer, mandate),
            withDocumentIds = reader == OfferReadRole.SEARCH_AGENT,
            customerName = customerName(mandate),
            // #629: the parties travel with the agent-side read only (search agent, listing agent or admin) —
            // never the e-signature link reads (OfferAnswerService), which keep today's data.
            sellerName = customerName(offer.listing.mandate),
            sellerAgentId = offer.listing.agent.id ?: -1,
            buyerAgentId = offer.mandate.agentId ?: -1,
            signatures = signatures(offer),
        )
    }

    /**
     * The offer's answers, oldest first, with their public proof (a signature's hash, QR code and check page, a
     * refusal's comment), never their evidence. A DRAFT has none.
     */
    fun signatures(offer: OfferEntity): List<OfferSignature> {
        if (offer.status == OfferStatus.DRAFT) {
            return emptyList()
        }
        val signatures = signatureDao.findByOfferIdOrderByDecidedAtAsc(offer.id ?: -1)
        if (signatures.isEmpty()) {
            return emptyList()
        }
        val portalUrl = tenantService.findById(offer.tenantId ?: -1).eSignaturePortalUrl
        return signatures.map { signature -> mapper.toSignature(signature, portalUrl) }
    }

    /**
     * The mandate's offers, newest first: 404 [ErrorCode.MANDATE_NOT_FOUND], then 403 [ErrorCode.MANDATE_ACCESS_DENIED]
     * for another agent. Summaries only, never a document nor the terms; the buyer's name once, and each answer in one
     * query for the page.
     */
    @Transactional
    fun search(mandateId: Long, limit: Int, offset: Int): List<OfferSummary> {
        val mandate = mandateService.findById(mandateId)
        access.ensureCanRead(mandate)
        val offers = dao.findByMandateIdOrderByIdDesc(mandateId, OffsetLimitPageRequest(offset, limit))
        if (offers.isEmpty()) {
            return emptyList()
        }
        val signatures = signatureDao.findByOfferIdInOrderByDecidedAtAsc(offers.map { offer -> offer.id!! })
            .groupBy { signature -> signature.offerId }
        val customerName = customerName(mandate)
        return offers.map { offer ->
            mapper.toSummary(offer, customerName, signatures[offer.id] ?: emptyList())
        }
    }

    /** The whole number of the mandate's offers, for the search response's total. */
    fun count(mandateId: Long): Long = dao.countByMandateId(mandateId)

    /**
     * The offers a listing received, newest first, summaries only: 404 [ErrorCode.MANDATE_NOT_FOUND], 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] for anyone but the listing mandate's agent or an admin, 400
     * [ErrorCode.MANDATE_NOT_LISTING] for a SEARCH mandate. Only the received offers ([OfferStatuses.isReceived]); each
     * row names its own buyer (the offer's search-mandate customer), the buyer's signature and the owner's answer, the
     * page's signatures loaded in one query.
     */
    @Transactional
    fun searchByListingMandate(mandateId: Long, limit: Int, offset: Int): List<OfferSummary> {
        val listingId = receivedListingId(mandateId) ?: return emptyList()
        val offers = dao.findReceivedByListingId(
            listingId = listingId,
            statuses = OfferStatuses.RECEIVED,
            expired = OfferStatus.EXPIRED,
            page = OffsetLimitPageRequest(offset, limit),
        )
        if (offers.isEmpty()) {
            return emptyList()
        }
        val signatures = signatureDao.findByOfferIdInOrderByDecidedAtAsc(offers.map { offer -> offer.id!! })
            .groupBy { signature -> signature.offerId }
        val names = offers.map { offer -> offer.mandate.customerId }.distinct()
            .associateWith { customerId -> customerName(customerId) }
        return offers.map { offer ->
            mapper.toSummary(
                entity = offer,
                customerName = names[offer.mandate.customerId] ?: "",
                signatures = signatures[offer.id] ?: emptyList(),
            )
        }
    }

    /**
     * The agent home's offers: 401 [ErrorCode.AUTH_UNAUTHORIZED] without a token, 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] for another agent's id (an admin reads any, [OfferAccessService]). Summaries
     * only, never the terms nor a document: [SearchAgentOffersResponse.received] is another agent's buyer on the
     * agent's listings, [SearchAgentOffersResponse.sent] the agent's own — an own-inventory offer is sent only. The
     * live offers plus every ended outcome whose ending date is within the configured grace window (default 7 days,
     * `ndopify.offer.home.ended-days`), newest first; an expired received offer only once it reached the owner, and
     * never a buyer-stage refusal, withdrawal or expiry to the listing's agent.
     */
    @Transactional
    fun home(agentId: Long): SearchAgentOffersResponse {
        offerAccess.ensureIsHomeAgent(agentId)
        val now = Date(clock.millis())
        val page = OffsetLimitPageRequest(0, HOME_LIMIT)
        val sent = dao.findByMandateAgentIdAndStatusInOrderByIdDesc(agentId, OfferStatuses.HOME_SENT, page)
            .filter { OfferStatuses.shownOnHome(it, now, homeEndedDays) }
        val received = dao.findReceivedByListingAgentId(
            agentId,
            OfferStatuses.HOME_RECEIVED,
            OfferStatus.EXPIRED,
            page,
        ).filter { OfferStatuses.shownOnHome(it, now, homeEndedDays) }
        return SearchAgentOffersResponse(
            received = summaries(received),
            sent = summaries(sent),
        )
    }

    /** The whole received set of a listing mandate, for the search response's total. */
    fun countByListingMandate(mandateId: Long): Long {
        val listingId = receivedListingId(mandateId) ?: return 0
        return dao.countReceivedByListingId(listingId, OfferStatuses.RECEIVED, OfferStatus.EXPIRED)
    }

    /**
     * Re-checks a DRAFT's terms and announced documents before it is sent: the same 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] checks as create, in the same order (a document may have been re-read or
     * failed since the draft was saved).
     */
    fun validate(offer: OfferEntity, mandate: MandateEntity) {
        validateTerms(
            offer.price,
            offer.advanceRent,
            offer.securityDeposit,
            offer.leaseTerm,
            offer.earnestMoney,
            offer.comment,
            offer.listing.listingType == ListingType.RENTAL,
        )
        validateDocuments(mandate, offer.documentIds)
    }

    /** The current projection of the documents the offer announces, in the mandate's order: what a send freezes. */
    fun liveDocuments(offer: OfferEntity, mandate: MandateEntity): List<OfferDocument> =
        announcedDocuments(offer, mandate).map { document -> mapper.toOfferDocument(document) }

    /** The documents the offer shows: a DRAFT reads them live, a sent offer its [OfferSnapshot]. */
    fun documents(offer: OfferEntity, mandate: MandateEntity): List<OfferDocument> =
        if (offer.status == OfferStatus.DRAFT) {
            liveDocuments(offer, mandate)
        } else {
            OfferSnapshot.read(offer.snapshot, json)?.documents ?: emptyList()
        }

    fun customerName(mandate: MandateEntity): String = customerName(mandate.customerId)

    // The home page's summaries: one query for the page's signatures, one lookup per distinct buyer.
    private fun summaries(offers: List<OfferEntity>): List<OfferSummary> {
        if (offers.isEmpty()) {
            return emptyList()
        }
        val signatures = signatureDao.findByOfferIdInOrderByDecidedAtAsc(offers.map { offer -> offer.id!! })
            .groupBy { signature -> signature.offerId }
        val names = offers.map { offer -> offer.mandate.customerId }.distinct()
            .associateWith { customerId -> customerName(customerId) }
        return offers.map { offer ->
            mapper.toSummary(
                entity = offer,
                customerName = names[offer.mandate.customerId] ?: "",
                signatures = signatures[offer.id] ?: emptyList(),
            )
        }
    }

    private fun customerName(customerId: Long): String =
        customerService.findByIdOrNull(customerId)?.let { customer -> customer.party.fullName() } ?: ""

    // The listing of a LISTING mandate, after the caller's read access: a SEARCH mandate is a 400
    private fun receivedListingId(mandateId: Long): Long? {
        val mandate = mandateService.findById(mandateId)
        access.ensureCanRead(mandate)
        if (mandate.mandateType != MandateType.LISTING) {
            throw BadRequestException(Error(code = ErrorCode.MANDATE_NOT_LISTING))
        }
        return listingService.findByMandateId(mandateId)?.id
    }

    private fun ensureDraft(offer: OfferEntity) {
        if (offer.status != OfferStatus.DRAFT) {
            throw conflict(ErrorCode.OFFER_NOT_DRAFT)
        }
    }

    private fun findOrNull(id: Long): OfferEntity {
        return dao.findById(id).orElse(null)
            ?: throw NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))
    }

    // The mandate's documents, newest first, restricted to the ids the offer announces: a deleted one is left out
    private fun announcedDocuments(offer: OfferEntity, mandate: MandateEntity): List<MandateDocumentEntity> {
        val ids = offer.documentIds.toSet()
        if (ids.isEmpty()) {
            return emptyList()
        }
        return documentService.search(mandate.id ?: -1).filter { document -> document.id in ids }
    }

    // A rental states a lease term and advance / deposit; a sale states earnest money and no rental field
    private fun validateTerms(
        price: Long,
        advanceRent: Int?,
        securityDeposit: Int?,
        leaseTerm: Int?,
        earnestMoney: Long?,
        comment: String?,
        rental: Boolean,
    ) {
        if (price <= 0) {
            throw invalid("price", price)
        }
        if (rental) {
            if (leaseTerm == null || leaseTerm !in 1..12) {
                throw invalid("leaseTerm", leaseTerm)
            }
            advanceRent?.let { months ->
                if (months !in 0..24) {
                    throw invalid("advanceRent", months)
                }
            }
            securityDeposit?.let { months ->
                if (months !in 0..24) {
                    throw invalid("securityDeposit", months)
                }
            }
        } else if (earnestMoney != null && earnestMoney < 0) {
            throw invalid("earnestMoney", earnestMoney)
        }
        if ((comment?.length ?: 0) > MAX_COMMENT_LENGTH) {
            throw invalid("comment", comment)
        }
    }

    // At most 5 distinct documents, each an EXTRACTED non-identity document of this mandate
    private fun validateDocuments(mandate: MandateEntity, documentIds: List<Long>) {
        if (documentIds.size > MAX_DOCUMENTS || documentIds.distinct().size != documentIds.size) {
            throw invalid("documentIds", documentIds)
        }
        if (documentIds.isEmpty()) {
            return
        }
        val documents = documentService.search(mandate.id ?: -1).associateBy { document -> document.id }
        documentIds.forEach { id ->
            val document = documents[id] ?: throw invalid("documentIds", id)
            if (document.status != DocumentStatus.EXTRACTED || document.type in OwnershipDocumentTypes.IDENTITY) {
                throw invalid("documentIds", id)
            }
        }
    }

    private fun conflict(code: String, data: Map<String, Any>? = null): ConflictException =
        ConflictException(Error(code = code, data = data))

    private fun invalid(name: String, value: Any?): BadRequestException = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD, value = value),
        )
    )
}
