package com.wutsi.ndopify.visit.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.platform.logger.KVLogger
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import com.wutsi.ndopify.visit.server.domain.VisitStatuses
import com.wutsi.ndopify.visit.server.mail.VisitCancelledMailet
import com.wutsi.ndopify.visit.server.mail.VisitCompletedMailet
import com.wutsi.ndopify.visit.server.mail.VisitConfirmedMailet
import com.wutsi.ndopify.visit.server.mail.VisitExpiredMailet
import com.wutsi.ndopify.visit.server.mail.VisitNoShowMailet
import com.wutsi.ndopify.visit.server.mail.VisitOwnerMailet
import com.wutsi.ndopify.visit.server.mail.VisitReminderMailet
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * The visit's asynchronous notifications: the e-mails and Telegram messages sent after a visit change is committed.
 * Each method reads the visit again and sends only when it is still in the status the event announced; a visit that
 * moved on is not notified. Called by `VisitEventListener` with `TenantContext` already set.
 */
@Service
class VisitNotificationService(
    private val dao: VisitRepository,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val listingService: ListingService,
    private val requestedNotifier: VisitRequestedNotifier,
    private val feedbackNotifier: VisitFeedbackNotifier,
    private val confirmedMailet: VisitConfirmedMailet,
    private val completedMailet: VisitCompletedMailet,
    private val noShowMailet: VisitNoShowMailet,
    private val cancelledNotifier: VisitCancelledNotifier,
    private val cancelledMailet: VisitCancelledMailet,
    private val reminderMailet: VisitReminderMailet,
    private val reminderNotifier: VisitReminderNotifier,
    private val expiredMailet: VisitExpiredMailet,
    private val coBrokerageVisitNotifier: CoBrokerageVisitNotifier,
    private val ownerMailet: VisitOwnerMailet,
    private val logger: KVLogger,
) {
    /**
     * Notifies the agent of the request: Telegram when its chat is linked, the e-mail otherwise or as the fallback.
     * Called by `VisitEventListener`; nothing when the visit is no longer REQUESTED.
     */
    @Transactional
    fun sendRequestedNotification(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.REQUESTED) {
            return
        }
        logger.add("visit_id", visitId)
        requestedNotifier.send(
            visit = visit,
            customer = customerService.findById(visit.customerId),
            agent = agentService.findById(visit.agentId),
            listing = listingService.findById(visit.listingId),
        )
    }

    /**
     * Notifies the visit's agent of the customer's answer. Called by `VisitEventListener`; nothing without one.
     */
    @Transactional
    fun sendFeedbackNotification(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.COMPLETED || visit.interest == null) {
            return
        }
        logger.add("visit_id", visitId)
        feedbackNotifier.send(
            visit = visit,
            customer = customerService.findById(visit.customerId),
            agent = agentService.findById(visit.agentId),
            listing = listingService.findById(visit.listingId),
        )
    }

    /**
     * Notifies the customer, the agent and the Listing's Owner; the listing agent of a co-brokerage visit over
     * Telegram when B's chat is linked, the e-mail otherwise or as the fallback. Called by `VisitEventListener`;
     * nothing when no longer CONFIRMED.
     */
    @Transactional
    fun sendConfirmedEmails(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.CONFIRMED || visit.scheduledAt == null) {
            return
        }
        logger.add("visit_id", visitId)
        val agent = agentService.findById(visit.agentId)
        val listing = listingService.findById(visit.listingId)
        confirmedMailet.send(
            visit = visit,
            customer = customerService.findById(visit.customerId),
            agent = agent,
            listing = listing,
        )
        if (visit.agentId != listing.agent.id) {
            coBrokerageVisitNotifier.sendConfirmed(visit, listing, agent)
        }
        ownerMailet.sendConfirmed(
            visit = visit,
            listing = listing,
            owner = customerService.findById(listing.mandate.customerId),
        )
    }

    /** E-mails the customer that the visit is over. Called by `VisitEventListener`; nothing when not COMPLETED. */
    @Transactional
    fun sendCompletedEmail(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.COMPLETED) {
            return
        }
        logger.add("visit_id", visitId)
        completedMailet.send(
            visit = visit,
            customer = customerService.findById(visit.customerId),
            agent = agentService.findById(visit.agentId),
            listing = listingService.findById(visit.listingId),
        )
    }

    /**
     * Notifies the no-show: the customer only when it caused it, both sides when the agent did; the listing agent of
     * a co-brokerage visit over Telegram or by e-mail. Called by `VisitEventListener`; nothing when not NO_SHOW.
     */
    @Transactional
    fun sendNoShowEmails(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.NO_SHOW || visit.noShowParty == null) {
            return
        }
        logger.add("visit_id", visitId)
        val agent = agentService.findById(visit.agentId)
        val listing = listingService.findById(visit.listingId)
        noShowMailet.send(
            visit = visit,
            customer = customerService.findById(visit.customerId),
            agent = agent,
            listing = listing,
        )
        if (visit.agentId != listing.agent.id && visit.noShowParty == VisitParty.CUSTOMER) {
            coBrokerageVisitNotifier.sendNoShow(visit, listing, agent)
        }
    }

    /**
     * Notifies the side a party left behind, once the visit had a slot: a customer cancellation reaches the agent over
     * Telegram or e-mail, an agent cancellation reaches the customer by e-mail. A `SYSTEM` cancellation (the mandate
     * ended) notifies neither the customer nor the agent, while the Listing agent's co-brokerage e-mail is untouched.
     * The Listing's Owner is e-mailed whenever a scheduled visit is cancelled while the Listing's mandate is still
     * live (including a `SYSTEM` cancellation from the Search mandate ending); ending the Listing's own mandate mails
     * the Owner nothing. Called by `VisitEventListener`; nothing when the visit isn't `CANCELLED`.
     */
    @Transactional
    fun sendCancelledNotification(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.CANCELLED || visit.cancelledBy == null || visit.scheduledAt == null) {
            return
        }
        logger.add("visit_id", visitId)
        val agent = agentService.findById(visit.agentId)
        val listing = listingService.findById(visit.listingId)
        val customer = customerService.findById(visit.customerId)
        when (visit.cancelledBy) {
            VisitParty.CUSTOMER -> cancelledNotifier.send(visit, customer, agent, listing)
            VisitParty.AGENT -> cancelledMailet.sendToCustomer(visit, customer, agent, listing)
            else -> Unit // SYSTEM: the platform's own cancellation is not notified
        }
        if (notifyListingAgentOfCancellation(visit, listing)) {
            coBrokerageVisitNotifier.sendCancelled(visit, listing, agent)
        }
        if (listingMandateLive(listing)) {
            ownerMailet.sendCancelled(
                visit = visit,
                listing = listing,
                owner = customerService.findById(listing.mandate.customerId),
            )
        }
    }

    /**
     * Whether the Listing's mandate is still live: an ended one means there is nothing left to host, and the Owner is
     * party to that ending.
     */
    private fun listingMandateLive(listing: ListingEntity): Boolean =
        listing.mandate.status !in VisitStatuses.ENDED_MANDATE_STATUSES

    /**
     * Whether B still needs the co-brokerage cancellation: another agent's confirmed visit, on a listing whose mandate
     * is still live. When the listing's mandate already ended, B is party to that ending (they caused it, or it was
     * decided on their mandate): mailing them the visit cancellation too is noise, and there is nothing left to host.
     */
    private fun notifyListingAgentOfCancellation(visit: VisitEntity, listing: ListingEntity): Boolean =
        visit.agentId != listing.agent.id &&
            visit.scheduledAt != null &&
            listingMandateLive(listing)

    /**
     * Notifies both sides of the 24 h reminder: the customer by e-mail, the agent over Telegram when its chat is
     * linked, the e-mail otherwise or as the fallback; the listing agent of a co-brokerage visit over Telegram or by
     * e-mail. Called by `VisitEventListener`; nothing when the visit is no longer CONFIRMED.
     */
    @Transactional
    fun sendReminderNotifications(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.CONFIRMED || visit.scheduledAt == null) {
            return
        }
        logger.add("visit_id", visitId)
        val agent = agentService.findById(visit.agentId)
        val listing = listingService.findById(visit.listingId)
        val customer = customerService.findById(visit.customerId)
        reminderMailet.sendCustomer(visit, customer, agent, listing)
        reminderNotifier.send(visit, customer, agent, listing)
        if (visit.agentId != listing.agent.id) {
            coBrokerageVisitNotifier.sendReminder(visit, listing, agent)
        }
    }

    /** E-mails both sides an expired request. Called by `VisitEventListener`; nothing when not EXPIRED. */
    @Transactional
    fun sendExpiredEmails(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.EXPIRED) {
            return
        }
        logger.add("visit_id", visitId)
        expiredMailet.send(
            visit = visit,
            customer = customerService.findById(visit.customerId),
            agent = agentService.findById(visit.agentId),
            listing = listingService.findById(visit.listingId),
        )
    }
}
