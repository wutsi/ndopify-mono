package com.wutsi.ndopify.npc.ui.agent

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import org.springframework.web.util.UriComponentsBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AgentProfileRulesTest {
    @Test
    fun `pages - three per page, at least one`() {
        assertEquals(1, AgentProfileRules.pages(0))
        assertEquals(1, AgentProfileRules.pages(3))
        assertEquals(2, AgentProfileRules.pages(4))
        assertEquals(2, AgentProfileRules.pages(6))
    }

    @Test
    fun `page - clamped to the whole pages`() {
        assertEquals(1, AgentProfileRules.page(6, 0))
        assertEquals(1, AgentProfileRules.page(6, 1))
        assertEquals(2, AgentProfileRules.page(6, 2))
        assertEquals(2, AgentProfileRules.page(6, 99))
    }

    @Test
    fun `pageUrl - id, page and a valid back`() {
        assertEquals("/agent?id=30&page=2", AgentProfileRules.pageUrl(30, 2, null))

        val backUrl = AgentProfileRules.pageUrl(30, 2, "/listings/501")
        assertEquals(
            "/listings/501",
            UriComponentsBuilder.fromUriString(backUrl).build().getQueryParams().getFirst("back"),
        )
    }

    @Test
    fun `AC1 - periodUrl orders default 12 months without period and all time with period all, keeping page and valid back`() {
        assertEquals(
            "/agent?id=30",
            AgentProfileRules.periodUrl(30, AgentStatsPeriod.LAST_12_MONTHS, 1, null),
        )
        assertEquals(
            "/agent?id=30&period=all",
            AgentProfileRules.periodUrl(30, AgentStatsPeriod.ALL_TIME, 1, null),
        )
        assertEquals(
            "/agent?id=30&page=2&back=/listings/501&period=all",
            AgentProfileRules.periodUrl(30, AgentStatsPeriod.ALL_TIME, 2, "/listings/501"),
        )
        assertEquals(
            "/agent?id=30&period=all",
            AgentProfileRules.periodUrl(30, AgentStatsPeriod.ALL_TIME, 1, "javascript:alert(1)"),
        )
    }

    @Test
    fun `back - same-origin paths only`() {
        assertNull(AgentProfileRules.back(null))
        assertNull(AgentProfileRules.back(""))
        assertNull(AgentProfileRules.back("javascript:alert(1)"))
        assertNull(AgentProfileRules.back("//evil.example"))
        assertNull(AgentProfileRules.back("https://evil.example"))
        assertNull(AgentProfileRules.back("/listings\\501"))
        assertEquals("/listings/501", AgentProfileRules.back("/listings/501"))
        assertEquals("/", AgentProfileRules.back("/"))
    }

    @Test
    fun `whatsappUrl - digits only, null without a number`() {
        assertEquals("https://wa.me/237699123456", AgentProfileRules.whatsappUrl("+237699123456"))
        assertNull(AgentProfileRules.whatsappUrl(null))
        assertNull(AgentProfileRules.whatsappUrl(" "))
    }
}
