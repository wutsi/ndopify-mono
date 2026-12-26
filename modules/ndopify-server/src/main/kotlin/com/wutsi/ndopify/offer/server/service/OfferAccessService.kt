package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.CallerService
import org.springframework.stereotype.Service

/** The side of the handoff an offer read comes from: the search agent's, the listing agent's or an admin's. */
enum class OfferReadRole { SEARCH_AGENT, LISTING_AGENT, ADMIN }

/**
 * Who may read or act on an offer through its whole handoff, which exposes a buyer's financial data: the search
 * agent (A) reads and writes it, the listing agent (B) reads it to transmit or relay it, and the buyer and the owner
 * answer from the e-signature portal. **No admin bypass on an act, nobody acts on another's behalf**: an admin reads,
 * never edits, signs or refuses. The agent's mandate-level rules stay `MandateAccessService`'s.
 */
@Service
class OfferAccessService(
    private val callerService: CallerService,
    private val customerService: CustomerService,
    private val agentService: AgentService,
) {
    /** The customer an offer answers as, with the side of the handoff that customer is on. */
    data class OfferParty(val role: OfferSignatureRole, val customer: CustomerEntity)

    /**
     * Returns the buyer: 401 without a token, 403 [ErrorCode.OFFER_ACCESS_DENIED] unless the token's application is
     * `e-signature` and its party (through the membership) is the search mandate's customer.
     */
    fun ensureIsBuyer(offer: OfferEntity): CustomerEntity {
        val principal = callerService.getPrincipal()
        if (principal.getApplication() != ApplicationCode.E_SIGNATURE) {
            throw accessDenied()
        }

        val partyId = callerService.findPartyIdOrNull(principal)
        val customer = customerService.findByIdOrNull(offer.mandate.customerId) ?: throw accessDenied()
        if (partyId == null || customer.party.id != partyId) {
            throw accessDenied()
        }
        return customer
    }

    /**
     * Returns the owner: 401 without a token, 403 [ErrorCode.OFFER_ACCESS_DENIED] unless the token's application is
     * `e-signature` and its party is the listing mandate's customer's.
     */
    fun ensureIsOwner(offer: OfferEntity): CustomerEntity {
        val principal = callerService.getPrincipal()
        if (principal.getApplication() != ApplicationCode.E_SIGNATURE) {
            throw accessDenied()
        }

        val partyId = callerService.findPartyIdOrNull(principal)
        val owner = customerService.findByIdOrNull(offer.listing.mandate.customerId) ?: throw accessDenied()
        if (partyId == null || owner.party.id != partyId) {
            throw accessDenied()
        }
        return owner
    }

    /**
     * Returns which party the caller is: the buyer or the owner, from an `e-signature` token. 401 without a token, 403
     * [ErrorCode.OFFER_ACCESS_DENIED] for anyone else — an agent, an admin, a customer of neither side.
     */
    fun ensureIsParty(offer: OfferEntity): OfferParty {
        val principal = callerService.getPrincipal()
        if (principal.getApplication() != ApplicationCode.E_SIGNATURE) {
            throw accessDenied()
        }

        val partyId = callerService.findPartyIdOrNull(principal) ?: throw accessDenied()
        buyer(offer, partyId)?.let { return OfferParty(OfferSignatureRole.BUYER, it) }
        owner(offer, partyId)?.let { return OfferParty(OfferSignatureRole.OWNER, it) }
        throw accessDenied()
    }

    /**
     * For what only the search agent may do with the offer (forward it, edit or withdraw it): 401 without a token, 403
     * [ErrorCode.MANDATE_ACCESS_DENIED] for any other caller, an admin included — an admin never acts on an offer.
     */
    fun ensureIsSearchAgent(offer: OfferEntity) {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            throw mandateAccessDenied()
        }

        val agentId = findAgentId(principal)
        if (agentId == null || agentId != offer.mandate.agentId) {
            throw mandateAccessDenied()
        }
    }

    /**
     * For what only the listing agent may do with the offer (transmit it to the owner, relay the owner's refusal):
     * 401 without a token, 403 [ErrorCode.MANDATE_ACCESS_DENIED] for any other caller, an admin included.
     */
    fun ensureIsListingAgent(offer: OfferEntity) {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            throw mandateAccessDenied()
        }

        val agentId = findAgentId(principal)
        if (agentId == null || agentId != offer.listing.agent.id) {
            throw mandateAccessDenied()
        }
    }

    /**
     * For what either side of the offer may do where no customer's answer is waited for (the resend of an offer's
     * e-mail, #920): 401 without a token, 403 [ErrorCode.MANDATE_ACCESS_DENIED] for an admin, another agent, or the
     * listing's agent before the offer reached the listing side ([OfferStatuses.isReceived]).
     */
    fun ensureIsOfferAgent(offer: OfferEntity) {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            throw mandateAccessDenied()
        }
        val agentId = findAgentId(principal) ?: throw mandateAccessDenied()
        val allowed = agentId == offer.mandate.agentId ||
            (agentId == offer.listing.agent.id && OfferStatuses.isReceived(offer))
        if (!allowed) {
            throw mandateAccessDenied()
        }
    }

    /**
     * Returns which side of the handoff the caller reads as: [OfferReadRole.SEARCH_AGENT] (every status, the document
     * ids), [OfferReadRole.LISTING_AGENT] (only once it was transmitted to the owner or forwarded by the buyer's
     * agent, [OfferStatuses.RECEIVED]) or
     * [OfferReadRole.ADMIN] (every status, no document ids). The listing agent's status gate is [OfferService.find]'s,
     * which owns the offer's clock. 401 without a token, 403 [ErrorCode.MANDATE_ACCESS_DENIED] for anyone else.
     */
    fun ensureCanRead(offer: OfferEntity): OfferReadRole {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            return OfferReadRole.ADMIN
        }

        val agentId = findAgentId(principal) ?: throw mandateAccessDenied()
        return when (agentId) {
            offer.mandate.agentId -> OfferReadRole.SEARCH_AGENT
            offer.listing.agent.id -> OfferReadRole.LISTING_AGENT
            else -> throw mandateAccessDenied()
        }
    }

    /**
     * For the agent home's own read: 401 without a token, 403 [ErrorCode.MANDATE_ACCESS_DENIED] for another agent's
     * id (without confirming that agent exists). An admin may read any agent's home; the read never writes.
     */
    fun ensureIsHomeAgent(agentId: Long) {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) return
        val callerAgentId = findAgentId(principal) ?: throw mandateAccessDenied()
        if (callerAgentId != agentId) throw mandateAccessDenied()
    }

    private fun buyer(offer: OfferEntity, partyId: Long): CustomerEntity? =
        customerService.findByIdOrNull(offer.mandate.customerId)?.takeIf { it.party.id == partyId }

    private fun owner(offer: OfferEntity, partyId: Long): CustomerEntity? =
        customerService.findByIdOrNull(offer.listing.mandate.customerId)?.takeIf { it.party.id == partyId }

    private fun findAgentId(principal: JwtPrincipal): Long? =
        callerService.findPartyIdOrNull(principal)
            ?.let { partyId -> agentService.findByPartyIdOrNull(partyId) }
            ?.id

    private fun accessDenied() = ForbiddenException(error = Error(code = ErrorCode.OFFER_ACCESS_DENIED))

    private fun mandateAccessDenied() = ForbiddenException(error = Error(code = ErrorCode.MANDATE_ACCESS_DENIED))
}
