package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.server.service.CallerService
import org.springframework.stereotype.Service

/**
 * Who may read, sign or refuse an offer through its buyer's link: the buyer himself — the search mandate's customer —
 * signed in to the e-signature portal, the only application that shows him the offer and asks his consent. **No admin
 * bypass, nobody answers on another's behalf**: not the agent, not an admin, not the buyer from another application.
 * The agent's side (send, read, withdraw) is `MandateAccessService`'s.
 */
@Service
class OfferAccessService(
    private val callerService: CallerService,
    private val customerService: CustomerService,
) {
    /**
     * Returns the buyer: 401 without a token, 403 [ErrorCode.OFFER_ACCESS_DENIED] unless the token's application is
     * `e-signature` and its party (through the membership) is the mandate customer's.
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

    private fun accessDenied() = ForbiddenException(error = Error(code = ErrorCode.OFFER_ACCESS_DENIED))
}
