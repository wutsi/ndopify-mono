package com.wutsi.ndopify.mandate.server.mail

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateConfirmationService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MandateConfirmationMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val mandateService = mock<MandateService>()
    private val customerService = mock<CustomerService>()
    private val confirmationService = mock<MandateConfirmationService>()
    private val mailet = MandateConfirmationMailet(
        tenantService,
        mailService,
        mailBodyResolver,
        mandateService,
        customerService,
        confirmationService,
    )

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com/",
        publicPortalUrl = "https://www.ndopify.com/",
    )
    private val mandate = MandateEntity(id = 1L, tenantId = 1L, customerId = 10L)
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray.sponsible@gmail.com"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(mandate).whenever(mandateService).findById(1L)
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(72).whenever(confirmationService).ttlHours
        doReturn("<html>confirmation</html>").whenever(mailBodyResolver).resolve(any(), any())
    }

    @Test
    fun `send the French confirmation e-mail with the link to the confirmation page`() {
        mailet.send(1L, "raw-token")

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(MandateConfirmationMailet.TEMPLATE), context.capture())
        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Ray Sponsible",
                "confirm_url" to "https://www.ndopify.com/confirm-mandate?token=raw-token",
                "ttl_hours" to 72,
            ),
            context.firstValue,
        )
        assertFalse(
            (context.firstValue["confirm_url"] as String).contains("partner.ndopify.com"),
            "the link never points to Partner Central",
        )

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("ray.sponsible@gmail.com", email.firstValue.recipient.email)
        assertEquals("Ray Sponsible", email.firstValue.recipient.displayName)
        assertEquals("Confirmez votre adresse e-mail — Ndopify · mandat 1", email.firstValue.subject)
        assertEquals("fr", email.firstValue.language)
        assertEquals("<html>confirmation</html>", email.firstValue.body)
    }

    @Test
    fun `AC6 - the confirmation subject includes the mandate number`() {
        mailet.send(1L, "raw-token")

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Confirmez votre adresse e-mail — Ndopify · mandat 1", email.firstValue.subject)
    }

    @Test
    fun `a tenant without publicPortalUrl sends nothing and logs neither token nor address`() {
        doReturn(tenant.copy(publicPortalUrl = " ")).whenever(tenantService).findById(1L)
        val logger = LoggerFactory.getLogger(MandateConfirmationMailet::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            mailet.send(1L, "raw-token")
        } finally {
            logger.detachAppender(appender)
        }

        verify(mailService, never()).send(any())
        assertTrue(appender.list.none { it.formattedMessage.contains("raw-token") })
        assertTrue(appender.list.none { it.formattedMessage.contains("ray.sponsible@gmail.com") })
        assertTrue(appender.list.any { it.formattedMessage.contains("tenant_id") })
        assertTrue(appender.list.any { it.formattedMessage.contains("publicPortalUrl") })
    }
}
