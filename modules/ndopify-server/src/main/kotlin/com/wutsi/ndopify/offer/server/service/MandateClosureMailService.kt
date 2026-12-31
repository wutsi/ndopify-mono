package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.mail.MandateClosureMailet
import org.springframework.stereotype.Service

/**
 * The closure e-mail of a closed mandate (#941, PRD-009 §5.2): one e-mail per closed mandate to its agent, always by
 * e-mail (even when the agent linked Telegram, PRD-009 D11), sent after the closing commits. Reads the mandate's
 * recorded Earned commission ([EarnedCommissionRepository]) and the Deal's own facts (the Offer that closed it and its
 * Listing); a mandate without a record (its contract states no rate) gets the no-rate copy. A mandate that did not
 * close (a cancellation), without an agent or without a deal offer sends nothing. Returns whether it sent.
 */
@Service
class MandateClosureMailService(
    private val mandateService: MandateService,
    private val offerDao: OfferRepository,
    private val listingService: ListingService,
    private val earnedCommissionDao: EarnedCommissionRepository,
    private val agentService: AgentService,
    private val mailet: MandateClosureMailet,
) {
    fun send(mandateId: Long): Boolean {
        val mandate = mandateService.findByIdOrNull(mandateId) ?: return false
        val agentId = mandate.agentId
        val offerId = mandate.dealOfferId
        if (mandate.status != MandateStatus.CLOSED || agentId == null || offerId == null) {
            return false
        }
        val offer = offerDao.findById(offerId).orElse(null) ?: return false
        val listing = listingService.findById(offer.listing.id ?: return false)
        val commission = earnedCommissionDao.findByMandateId(mandateId)
        mailet.send(
            mandate = mandate,
            agent = agentService.findById(agentId),
            listing = listing,
            offer = offer,
            commission = commission,
        )
        return true
    }
}
