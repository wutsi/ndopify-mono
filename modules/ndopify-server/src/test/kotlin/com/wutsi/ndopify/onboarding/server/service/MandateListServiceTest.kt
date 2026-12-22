package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.MandateListRules
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateListServiceTest {
    companion object {
        private const val TENANT_ID = 1L
        private const val AGENT_ID = 20L
        private const val BASE = "https://npc.example"
    }

    private val tenant = TenantEntity(
        id = TENANT_ID,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
        partnerCentralUrl = BASE,
    )
    private val agent = AgentEntity(
        id = AGENT_ID,
        party = PartyEntity(id = 200L, firstName = "Aïcha", lastName = "T.", kycStatus = KycStatus.VERIFIED),
    )
    private val unverifiedAgent = agent.copy(
        party = agent.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION),
    )
    private val mandateDao = mock<MandateRepository>()
    private val agentService = mock<AgentService>()
    private val tenantService = mock<TenantService>()
    private val labels = mock<MandateListLabels>()
    private val service = MandateListService(mandateDao, agentService, tenantService, labels)

    @BeforeTest
    fun setUp() {
        TenantContext.set(TENANT_ID)
        doReturn(tenant).whenever(tenantService).findById(TENANT_ID)
        doReturn(agent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)
        doAnswer { invocation ->
            "📋 n° ${invocation.getArgument<MandateEntity>(0).id}"
        }.whenever(labels).of(any(), any())
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    private fun mandates(ids: List<Long>) = ids.map { MandateEntity(id = it) }

    private fun stubMandates(list: List<MandateEntity>) {
        doReturn(list).whenever(mandateDao).findOpenByAgentId(AGENT_ID, MandateListRules.ACTIVE)
    }

    private fun rows(ids: List<Long>) = ids.map {
        ChatButton("📋 n° $it", url = "$BASE/mandates/$it")
    }

    @Test
    fun `AC2 - the list shows the agent's open mandates newest first five per page with URL buttons and Suivant`() {
        val all = mandates(listOf(216L, 214L, 208L, 203L, 197L, 195L, 193L))
        stubMandates(all)

        val reply = service.start(AGENT_ID)

        assertFalse(reply.inPlace)
        val message = reply.messages.single()
        assertEquals("Mes mandats en cours\n7 mandats · page 1 sur 2", message.text)
        assertEquals(
            rows(listOf(216L, 214L, 208L, 203L, 197L)) +
                ChatButton(OnboardingCopy.MANDATES_NEXT, action = OnboardingActions.mandatesPage(2)),
            message.buttons,
        )
        verify(mandateDao).findOpenByAgentId(AGENT_ID, MandateListRules.ACTIVE)
        for (listed in all.take(5)) {
            verify(labels).of(listed, tenant)
        }
        for (unlisted in all.drop(5)) {
            verify(labels, never()).of(unlisted, tenant)
        }
    }

    @Test
    fun `AC3 - each mandate button opens the tenant Partner Central mandate page and trims a trailing slash`() {
        doReturn(tenant.copy(partnerCentralUrl = "$BASE/")).whenever(tenantService).findById(TENANT_ID)
        stubMandates(mandates(listOf(203L)))

        val message = service.start(AGENT_ID).messages.single()

        val button = message.buttons.single()
        assertEquals("📋 n° 203", button.label)
        assertEquals("$BASE/mandates/203", button.url)
        assertNull(button.action)
    }

    @Test
    fun `AC4 - the middle page shows Précédent then Suivant and page taps return one in-place message`() {
        stubMandates(mandates(listOf(216L, 214L, 208L, 203L, 197L, 195L, 193L, 191L, 190L, 188L, 186L, 185L)))

        val first = service.start(AGENT_ID).messages.single()
        assertEquals("Mes mandats en cours\n12 mandats · page 1 sur 3", first.text)
        assertEquals(
            rows(listOf(216L, 214L, 208L, 203L, 197L)) +
                ChatButton(OnboardingCopy.MANDATES_NEXT, action = OnboardingActions.mandatesPage(2)),
            first.buttons,
        )
        assertFalse(first.buttons.any { it.label == OnboardingCopy.MANDATES_PREVIOUS })

        val middle = service.onAction(AGENT_ID, OnboardingActions.mandatesPage(2))!!
        assertTrue(middle.inPlace)
        val middleMessage = middle.messages.single()
        assertEquals("Mes mandats en cours\n12 mandats · page 2 sur 3", middleMessage.text)
        assertEquals(
            rows(listOf(195L, 193L, 191L, 190L, 188L)) +
                ChatButton(OnboardingCopy.MANDATES_PREVIOUS, action = OnboardingActions.mandatesPage(1)) +
                ChatButton(OnboardingCopy.MANDATES_NEXT, action = OnboardingActions.mandatesPage(3)),
            middleMessage.buttons,
        )
        assertEquals(
            listOf(OnboardingCopy.MANDATES_PREVIOUS, OnboardingCopy.MANDATES_NEXT),
            middleMessage.buttons.takeLast(2).map { it.label },
        )

        val last = service.onAction(AGENT_ID, OnboardingActions.mandatesPage(3))!!
        assertTrue(last.inPlace)
        val lastMessage = last.messages.single()
        assertEquals("Mes mandats en cours\n12 mandats · page 3 sur 3", lastMessage.text)
        assertEquals(
            rows(listOf(186L, 185L)) +
                ChatButton(OnboardingCopy.MANDATES_PREVIOUS, action = OnboardingActions.mandatesPage(2)),
            lastMessage.buttons,
        )
        assertFalse(lastMessage.buttons.any { it.label == OnboardingCopy.MANDATES_NEXT })
    }

    @Test
    fun `AC5 - five mandates or fewer show the total alone with no page number or controls`() {
        stubMandates(mandates(listOf(216L, 214L, 208L)))
        val three = service.start(AGENT_ID).messages.single()
        assertEquals("Mes mandats en cours\n3 mandats", three.text)
        assertEquals(rows(listOf(216L, 214L, 208L)), three.buttons)
        assertFalse(
            three.buttons.any {
                it.label == OnboardingCopy.MANDATES_PREVIOUS || it.label == OnboardingCopy.MANDATES_NEXT
            },
        )

        stubMandates(mandates(listOf(216L)))
        val one = service.start(AGENT_ID).messages.single()
        assertEquals("Mes mandats en cours\n1 mandat", one.text)
        assertEquals(rows(listOf(216L)), one.buttons)
    }

    @Test
    fun `AC6 - a page tap re-reads current mandates and clamps a vanished page to the current last page`() {
        stubMandates(mandates(listOf(216L, 214L, 208L, 203L, 197L, 195L, 193L)))
        service.start(AGENT_ID)

        stubMandates(mandates(listOf(216L, 214L, 208L, 203L)))
        val clamped = service.onAction(AGENT_ID, OnboardingActions.mandatesPage(2))!!
        assertTrue(clamped.inPlace)
        val message = clamped.messages.single()
        assertEquals("Mes mandats en cours\n4 mandats", message.text)
        assertEquals(rows(listOf(216L, 214L, 208L, 203L)), message.buttons)
        assertFalse(
            message.buttons.any {
                it.label == OnboardingCopy.MANDATES_PREVIOUS || it.label == OnboardingCopy.MANDATES_NEXT
            },
        )

        stubMandates(emptyList())
        val empty = service.onAction(AGENT_ID, OnboardingActions.mandatesPage(2))!!
        assertTrue(empty.inPlace)
        assertEquals(OnboardingCopy.mandatesEmpty().messages.single().text, empty.messages.single().text)
    }

    @Test
    fun `AC7 - no open mandate returns the empty reply with Ajouter un bien`() {
        stubMandates(emptyList())

        val reply = service.start(AGENT_ID)

        assertFalse(reply.inPlace)
        val message = reply.messages.single()
        assertEquals("Mes mandats en cours\nVous n'avez aucun mandat en cours.", message.text)
        assertEquals(
            listOf(ChatButton("Ajouter un bien", action = OnboardingActions.START)),
            message.buttons,
        )
        verify(labels, never()).of(any(), any())
    }

    @Test
    fun `AC8 - an unverified agent gets the KYC reply on start and null on a page action`() {
        doReturn(unverifiedAgent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        val reply = service.start(AGENT_ID)

        assertEquals(OnboardingCopy.unverified(tenant.partnerCentralUrl), reply)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.mandatesPage(2)))
        verify(mandateDao, never()).findOpenByAgentId(any(), any())
        verify(labels, never()).of(any(), any())
    }

    @Test
    fun `AC10 - a tenant without Partner Central URL gets the refusal on start and in place on a page action`() {
        for (url in listOf(null, "   ")) {
            doReturn(tenant.copy(partnerCentralUrl = url)).whenever(tenantService).findById(TENANT_ID)

            val start = service.start(AGENT_ID)
            assertEquals(OnboardingCopy.mandatesUnavailable(), start)
            assertFalse(start.inPlace)

            val action = service.onAction(AGENT_ID, OnboardingActions.mandatesPage(2))
            assertEquals(OnboardingCopy.mandatesUnavailable().copy(inPlace = true), action)
        }
        verify(mandateDao, never()).findOpenByAgentId(any(), any())
        verify(labels, never()).of(any(), any())
    }
}
