package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.service.ContractSignerService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.service.MandateAccessService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SendOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import com.wutsi.ndopify.offer.server.event.OfferSentEvent
import com.wutsi.ndopify.offer.server.event.OfferWithdrawnEvent
import com.wutsi.ndopify.offer.server.mail.OfferSentMailet
import com.wutsi.ndopify.util.jpa.JsonHelper
import jakarta.transaction.Transactional
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.Date
import java.util.UUID

/**
 * A sends his DRAFT offer to his customer, the buyer: the offer is frozen — its terms are never edited again, and the
 * announced documents' figures are copied into its [OfferSnapshot] with their [OfferHasher.contentHash] — and gets a
 * random link and a deadline of `ndopify.offer.buyer.ttl-days` (7) from now. The buyer is given `e-signature` access
 * and e-mailed the link once the send is committed ([OfferSentEvent]). A sent offer is never edited again: A may only
 * [withdraw] it.
 */
@Service
class OfferSendService(
    private val dao: OfferRepository,
    private val offerService: OfferService,
    private val mandateService: MandateService,
    private val access: MandateAccessService,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val signerService: ContractSignerService,
    private val mailet: OfferSentMailet,
    private val json: JsonHelper,
    private val eventPublisher: ApplicationEventPublisher,
    private val clock: Clock,
    @param:Value("\${ndopify.offer.buyer.ttl-days}") private val buyerTtlDays: Long,
) {
    /**
     * Sends the DRAFT offer to the search mandate's customer. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND]
     * (unknown or of another tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an
     * admin), 409 [ErrorCode.OFFER_NOT_DRAFT] (already sent: another tab, a double tap), 409
     * [ErrorCode.OFFER_VERSION_CONFLICT] (a stale `version`), 409 [ErrorCode.MANDATE_NOT_APPROVED], 409
     * [ErrorCode.MATCH_NOT_ACCEPTED], 409 [ErrorCode.LISTING_NOT_PUBLISHED], then the create's 400
     * [ErrorCode.HTTP_INVALID_PARAMETER] on the terms and on `documentIds` (a document no longer eligible). Nothing is
     * written nor sent on a refusal; a 409 [ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT] (the buyer's address is
     * another party's member) rolls the send back too.
     *
     * The offer is locked first ([OfferRepository.findByIdForUpdate]), so two sends of one offer run one after the
     * other and the second sees it sent: one send, one e-mail.
     */
    @Transactional
    fun send(id: Long, request: SendOfferRequest) {
        val offer = dao.findByIdForUpdate(id) ?: throw NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))
        val mandate = mandateService.findById(offer.mandate.id ?: -1)
        access.ensureIsAgent(mandate)
        if (offer.status != OfferStatus.DRAFT) {
            throw conflict(ErrorCode.OFFER_NOT_DRAFT)
        }
        if (request.version != (offer.version ?: 0)) {
            throw conflict(ErrorCode.OFFER_VERSION_CONFLICT)
        }
        if (mandate.status != MandateStatus.APPROVED) {
            throw conflict(ErrorCode.MANDATE_NOT_APPROVED)
        }
        if (offer.match.status != MatchStatus.ACCEPTED) {
            throw conflict(ErrorCode.MATCH_NOT_ACCEPTED)
        }
        if (offer.listing.status != ListingStatus.PUBLISHED) {
            throw conflict(ErrorCode.LISTING_NOT_PUBLISHED)
        }
        offerService.validate(offer, mandate)

        val documents = offerService.liveDocuments(offer, mandate)
        val now = Date(clock.millis())
        val sent = dao.save(
            offer.copy(
                status = OfferStatus.AWAITING_BUYER,
                linkId = UUID.randomUUID().toString(),
                sentAt = now,
                deadline = Date(now.time + Duration.ofDays(buyerTtlDays).toMillis()),
                contentHash = OfferHasher.contentHash(offer, documents),
                snapshot = OfferSnapshot(documents).write(json),
                modifiedAt = now,
            )
        )

        val customer = customerService.findById(mandate.customerId)
        signerService.grantAccess(customer.party.id ?: -1, customer.party.email)

        eventPublisher.publishEvent(OfferSentEvent(offerId = sent.id!!, tenantId = sent.tenantId!!))
    }

    /**
     * E-mails the buyer his offer's link, once the send is committed. Returns whether it was sent: nothing for an offer
     * no longer awaiting the buyer (withdrawn meanwhile) nor a mandate without agent. Called with `TenantContext` set.
     */
    @Transactional
    fun sendSentEmail(offerId: Long): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        if (offer.status != OfferStatus.AWAITING_BUYER) {
            return false
        }
        val mandate = offer.mandate
        val agent = mandate.agentId?.let { agentId -> agentService.findByIdOrNull(agentId) } ?: return false
        val customer = customerService.findById(mandate.customerId)
        mailet.send(offer, customer, agent)
        return true
    }

    /**
     * A withdraws the offer he sent: it becomes `WITHDRAWN` with its `withdrawnAt`, closed for good, which frees the
     * mandate × listing for a new offer. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND] (unknown or of another
     * tenant), 403 [ErrorCode.MANDATE_ACCESS_DENIED] (the mandate's agent only, never an admin nor the buyer), then
     * under the lock 409 [ErrorCode.OFFER_NOT_WITHDRAWABLE] unless it is `AWAITING_BUYER` and not past its deadline, or
     * `BUYER_SIGNED`: a DRAFT is deleted, never withdrawn, and a refused, withdrawn or expired offer — or one past its
     * deadline the expiry job hasn't closed yet — is already over. Nothing is written on a refusal. Neither the buyer
     * nor the agent is notified.
     *
     * The offer is locked first ([OfferRepository.findByIdForUpdate]), so a withdrawal racing the buyer's answer or the
     * expiry job ends in exactly one outcome.
     */
    @Transactional
    fun withdraw(id: Long) {
        val offer = dao.findByIdForUpdate(id) ?: throw NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))
        val mandate = mandateService.findById(offer.mandate.id ?: -1)
        access.ensureIsAgent(mandate)
        val now = Date(clock.millis())
        // A late offer ([OfferStatuses.isLate]) is already expired. A forwarded offer is still A's until B transmits it
        // to the owner.
        val previous = OfferStatuses.status(offer, now)
        val withdrawable = when (previous) {
            OfferStatus.AWAITING_BUYER, OfferStatus.BUYER_SIGNED, OfferStatus.WITH_AGENT -> true
            else -> false
        }
        if (!withdrawable) {
            throw conflict(ErrorCode.OFFER_NOT_WITHDRAWABLE)
        }
        val stamp = Date(now.time / 1000 * 1000) // To the second, as stored (DATETIME)
        val saved = dao.save(offer.copy(status = OfferStatus.WITHDRAWN, withdrawnAt = stamp, modifiedAt = stamp))
        if (previous == OfferStatus.WITH_AGENT) {
            eventPublisher.publishEvent(OfferWithdrawnEvent(offerId = saved.id!!, tenantId = saved.tenantId!!))
        }
    }

    private fun conflict(code: String): ConflictException = ConflictException(Error(code = code))
}
