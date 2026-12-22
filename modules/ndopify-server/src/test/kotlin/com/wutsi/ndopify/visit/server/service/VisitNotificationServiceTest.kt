package com.wutsi.ndopify.visit.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.visit.dto.VisitInterest
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import com.wutsi.ndopify.visit.server.mail.VisitCancelledMailet
import com.wutsi.ndopify.visit.server.mail.VisitCompletedMailet
import com.wutsi.ndopify.visit.server.mail.VisitConfirmedMailet
import com.wutsi.ndopify.visit.server.mail.VisitExpiredMailet
import com.wutsi.ndopify.visit.server.mail.VisitNoShowMailet
import com.wutsi.ndopify.visit.server.mail.VisitOwnerMailet
import com.wutsi.ndopify.visit.server.mail.VisitReminderMailet
import org.mockito.Mockito.verifyNoInteractions
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.Optional
import kotlin.test.BeforeTest
import kotlin.test.Test

class VisitNotificationServiceTest {
    private val dao = mock<VisitRepository>()
    private val customerService = mock<CustomerService>()
    private val agentService = mock<AgentService>()
    private val listingService = mock<ListingService>()
    private val requestedNotifier = mock<VisitRequestedNotifier>()
    private val feedbackNotifier = mock<VisitFeedbackNotifier>()
    private val reminderNotifier = mock<VisitReminderNotifier>()
    private val confirmedMailet = mock<VisitConfirmedMailet>()
    private val completedMailet = mock<VisitCompletedMailet>()
    private val noShowMailet = mock<VisitNoShowMailet>()
    private val cancelledNotifier = mock<VisitCancelledNotifier>()
    private val cancelledMailet = mock<VisitCancelledMailet>()
    private val reminderMailet = mock<VisitReminderMailet>()
    private val expiredMailet = mock<VisitExpiredMailet>()
    private val coBrokerageVisitNotifier = mock<CoBrokerageVisitNotifier>()
    private val ownerMailet = mock<VisitOwnerMailet>()
    private val logger = DefaultKVLogger()

    private val service = VisitNotificationService(
        dao,
        customerService,
        agentService,
        listingService,
        requestedNotifier,
        feedbackNotifier,
        confirmedMailet,
        completedMailet,
        noShowMailet,
        cancelledNotifier,
        cancelledMailet,
        reminderMailet,
        reminderNotifier,
        expiredMailet,
        coBrokerageVisitNotifier,
        ownerMailet,
        logger,
    )

    private val visit = VisitEntity(
        id = 1L,
        tenantId = 1L,
        matchId = 1L,
        mandateId = 1L,
        listingId = 101L,
        agentId = 20L,
        customerId = 10L,
        status = VisitStatus.REQUESTED,
        type = VisitType.ON_SITE,
    )

    // A, the search agent organizing the visit
    private val agent20 = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
    )

    // B, the listing's owner agent
    private val owner = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe"),
    )
    private val listingMandate = MandateEntity(id = 11L, customerId = 11L)
    private val coBrokerageListing = ListingEntity(id = 101L, mandate = listingMandate, agent = owner)
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Secret", lastName = "Client"),
    )
    private val ownerCustomer = CustomerEntity(
        id = 11L,
        party = PartyEntity(id = 400L, firstName = "Alice", lastName = "Martin", email = "alice@gmail.com"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(Optional.of(visit)).whenever(dao).findById(1L)
        doReturn(coBrokerageListing).whenever(listingService).findById(101L)
        doReturn(agent20).whenever(agentService).findById(20L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(ownerCustomer).whenever(customerService).findById(11L)
    }

    @Test
    fun `requested - the agent is notified`() {
        service.sendRequestedNotification(1L)

        verify(requestedNotifier).send(visit, customer, agent20, coBrokerageListing)
    }

    @Test
    fun `requested - nothing once no longer REQUESTED`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.EXPIRED))).whenever(dao).findById(1L)

        service.sendRequestedNotification(1L)

        verifyNoInteractions(requestedNotifier)
    }

    @Test
    fun `requested - nothing for an unknown visit`() {
        doReturn(Optional.empty<VisitEntity>()).whenever(dao).findById(999L)

        service.sendRequestedNotification(999L)

        verifyNoInteractions(requestedNotifier)
    }

    @Test
    fun `feedback - the agent is notified`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.COMPLETED, interest = VisitInterest.INTERESTED)))
            .whenever(dao).findById(1L)

        service.sendFeedbackNotification(1L)

        verify(feedbackNotifier).send(any(), eq(customer), eq(agent20), eq(coBrokerageListing))
    }

    @Test
    fun `feedback - nothing without an answer`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.COMPLETED, interest = null))).whenever(dao).findById(1L)

        service.sendFeedbackNotification(1L)

        verifyNoInteractions(feedbackNotifier)
    }

    @Test
    fun `feedback - nothing when not COMPLETED`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CONFIRMED, interest = VisitInterest.INTERESTED)))
            .whenever(dao).findById(1L)

        service.sendFeedbackNotification(1L)

        verifyNoInteractions(feedbackNotifier)
    }

    @Test
    fun `confirmed - the listing agent is mailed when the visit belongs to another agent`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)

        service.sendConfirmedEmails(1L)

        verify(coBrokerageVisitNotifier).sendConfirmed(any(), eq(coBrokerageListing), eq(agent20))
    }

    @Test
    fun `confirmed - an own-inventory visit does not mail the listing agent`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)
        doReturn(ListingEntity(id = 101L, mandate = listingMandate, agent = agent20)).whenever(listingService).findById(101L)

        service.sendConfirmedEmails(1L)

        verify(coBrokerageVisitNotifier, never()).sendConfirmed(any(), any(), any())
    }

    @Test
    fun `reminder - the customer is e-mailed and the agent notified`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)

        service.sendReminderNotifications(1L)

        verify(reminderMailet).sendCustomer(any(), eq(customer), eq(agent20), eq(coBrokerageListing))
        verify(reminderNotifier).send(any(), eq(customer), eq(agent20), eq(coBrokerageListing))
    }

    @Test
    fun `reminder - nothing once no longer CONFIRMED`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CANCELLED, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)

        service.sendReminderNotifications(1L)

        verifyNoInteractions(reminderMailet, reminderNotifier)
    }

    @Test
    fun `reminder - nothing for an unknown visit`() {
        doReturn(Optional.empty<VisitEntity>()).whenever(dao).findById(999L)

        service.sendReminderNotifications(999L)

        verifyNoInteractions(reminderMailet, reminderNotifier)
    }

    @Test
    fun `reminder - the listing agent is mailed when the visit belongs to another agent`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)

        service.sendReminderNotifications(1L)

        verify(coBrokerageVisitNotifier).sendReminder(any(), eq(coBrokerageListing), eq(agent20))
    }

    @Test
    fun `cancelled after confirmed - the listing agent is mailed`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CANCELLED, cancelledBy = VisitParty.AGENT, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)

        service.sendCancelledNotification(1L)

        verify(coBrokerageVisitNotifier).sendCancelled(any(), eq(coBrokerageListing), eq(agent20))
    }

    @Test
    fun `cancelled after the listing mandate ended - the listing agent is not mailed`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CANCELLED, cancelledBy = VisitParty.SYSTEM, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)
        doReturn(
            ListingEntity(
                id = 101L,
                mandate = MandateEntity(id = 11L, customerId = 11L, status = MandateStatus.CANCELLED),
                agent = owner,
            ),
        ).whenever(listingService).findById(101L)

        service.sendCancelledNotification(1L)

        verify(coBrokerageVisitNotifier, never()).sendCancelled(any(), any(), any())
        verify(ownerMailet, never()).sendCancelled(any(), any(), any())
    }

    @Test
    fun `cancelled while requested - the listing agent was never told`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CANCELLED, cancelledBy = VisitParty.CUSTOMER, scheduledAt = null)))
            .whenever(dao).findById(1L)

        service.sendCancelledNotification(1L)

        verify(coBrokerageVisitNotifier, never()).sendCancelled(any(), any(), any())
    }

    @Test
    fun `customer cancelled - the agent is notified, not e-mailed`() {
        doReturn(
            Optional.of(
                visit.copy(
                    status = VisitStatus.CANCELLED,
                    cancelledBy = VisitParty.CUSTOMER,
                    scheduledAt = date(2026, 12, 2, 10, 0),
                ),
            ),
        ).whenever(dao).findById(1L)

        service.sendCancelledNotification(1L)

        verify(cancelledNotifier).send(any(), eq(customer), eq(agent20), eq(coBrokerageListing))
        verify(cancelledMailet, never()).sendToCustomer(any(), any(), any(), any())
        verify(cancelledMailet, never()).sendToAgent(any(), any(), any(), any())
    }

    @Test
    fun `agent cancelled - the customer is e-mailed, Telegram is not used`() {
        doReturn(
            Optional.of(
                visit.copy(
                    status = VisitStatus.CANCELLED,
                    cancelledBy = VisitParty.AGENT,
                    scheduledAt = date(2026, 12, 2, 10, 0),
                ),
            ),
        ).whenever(dao).findById(1L)

        service.sendCancelledNotification(1L)

        verify(cancelledMailet).sendToCustomer(any(), eq(customer), eq(agent20), eq(coBrokerageListing))
        verifyNoInteractions(cancelledNotifier)
    }

    @Test
    fun `system cancelled - neither party is notified, the Owner is e-mailed`() {
        doReturn(
            Optional.of(
                visit.copy(
                    status = VisitStatus.CANCELLED,
                    cancelledBy = VisitParty.SYSTEM,
                    scheduledAt = date(2026, 12, 2, 10, 0),
                ),
            ),
        ).whenever(dao).findById(1L)

        service.sendCancelledNotification(1L)

        verifyNoInteractions(cancelledNotifier)
        verify(cancelledMailet, never()).sendToCustomer(any(), any(), any(), any())
        verify(cancelledMailet, never()).sendToAgent(any(), any(), any(), any())
        verify(ownerMailet).sendCancelled(any(), eq(coBrokerageListing), eq(ownerCustomer))
    }

    @Test
    fun `a visit never scheduled - nobody is notified`() {
        listOf(VisitParty.CUSTOMER, VisitParty.AGENT, VisitParty.SYSTEM).forEach { party ->
            doReturn(Optional.of(visit.copy(status = VisitStatus.CANCELLED, cancelledBy = party, scheduledAt = null)))
                .whenever(dao).findById(1L)

            service.sendCancelledNotification(1L)
        }

        verifyNoInteractions(cancelledNotifier)
        verify(cancelledMailet, never()).sendToCustomer(any(), any(), any(), any())
        verify(coBrokerageVisitNotifier, never()).sendCancelled(any(), any(), any())
        verify(ownerMailet, never()).sendCancelled(any(), any(), any())
    }

    @Test
    fun `customer no-show - the listing agent is mailed`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.NO_SHOW, noShowParty = VisitParty.CUSTOMER, noShowReason = VisitNoShowReason.CUSTOMER_ABSENT)))
            .whenever(dao).findById(1L)

        service.sendNoShowEmails(1L)

        verify(coBrokerageVisitNotifier).sendNoShow(any(), eq(coBrokerageListing), eq(agent20))
    }

    @Test
    fun `agent no-show, completion and expiry - no listing-agent mail`() {
        listOf(
            visit.copy(status = VisitStatus.NO_SHOW, noShowParty = VisitParty.AGENT),
            visit.copy(status = VisitStatus.COMPLETED),
            visit.copy(status = VisitStatus.EXPIRED),
        ).forEach { current ->
            doReturn(Optional.of(current)).whenever(dao).findById(1L)
            service.sendNoShowEmails(1L)
            service.sendCompletedEmail(1L)
            service.sendExpiredEmails(1L)
        }

        verify(coBrokerageVisitNotifier, never()).sendNoShow(any(), any(), any())
    }

    @Test
    fun `AC1 - a confirmed visit e-mails the Owner`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)

        service.sendConfirmedEmails(1L)

        verify(ownerMailet).sendConfirmed(
            eq(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))),
            eq(coBrokerageListing),
            eq(ownerCustomer),
        )
    }

    @Test
    fun `AC2 - a cancelled scheduled visit e-mails the Owner while the listing mandate is live`() {
        listOf(VisitParty.CUSTOMER, VisitParty.AGENT, VisitParty.SYSTEM).forEach { party ->
            doReturn(
                Optional.of(
                    visit.copy(
                        status = VisitStatus.CANCELLED,
                        cancelledBy = party,
                        scheduledAt = date(2026, 12, 2, 10, 0),
                    ),
                ),
            ).whenever(dao).findById(1L)

            service.sendCancelledNotification(1L)
        }

        verify(ownerMailet, times(3)).sendCancelled(any(), eq(coBrokerageListing), eq(ownerCustomer))
    }

    @Test
    fun `AC3 - a reschedule e-mails the Owner the cancellation and the new confirmation`() {
        val old = visit.copy(
            id = 1L,
            status = VisitStatus.CANCELLED,
            cancelledBy = VisitParty.CUSTOMER,
            scheduledAt = date(2026, 12, 2, 10, 0),
        )
        val new = visit.copy(
            id = 2L,
            status = VisitStatus.CONFIRMED,
            scheduledAt = date(2026, 12, 4, 15, 0),
        )
        doReturn(Optional.of(old)).whenever(dao).findById(1L)
        doReturn(Optional.of(new)).whenever(dao).findById(2L)

        service.sendCancelledNotification(1L)
        service.sendConfirmedEmails(2L)

        verify(ownerMailet).sendCancelled(eq(old), eq(coBrokerageListing), eq(ownerCustomer))
        verify(ownerMailet).sendConfirmed(eq(new), eq(coBrokerageListing), eq(ownerCustomer))
    }

    @Test
    fun `AC5 - requested, reminder, no-show, completion and expiry never e-mail the Owner`() {
        doReturn(Optional.of(visit)).whenever(dao).findById(1L)
        service.sendRequestedNotification(1L)

        val confirmed = visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))
        doReturn(Optional.of(confirmed)).whenever(dao).findById(1L)
        service.sendReminderNotifications(1L)

        val noShow = confirmed.copy(status = VisitStatus.NO_SHOW, noShowParty = VisitParty.CUSTOMER)
        doReturn(Optional.of(noShow)).whenever(dao).findById(1L)
        service.sendNoShowEmails(1L)

        doReturn(Optional.of(visit.copy(status = VisitStatus.COMPLETED))).whenever(dao).findById(1L)
        service.sendCompletedEmail(1L)

        doReturn(Optional.of(visit.copy(status = VisitStatus.EXPIRED))).whenever(dao).findById(1L)
        service.sendExpiredEmails(1L)

        verifyNoInteractions(ownerMailet)
    }

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Date =
        Date.from(
            LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of("Africa/Douala"))
                .toInstant(),
        )
}
