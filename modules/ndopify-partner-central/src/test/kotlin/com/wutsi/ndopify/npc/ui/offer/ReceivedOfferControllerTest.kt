package com.wutsi.ndopify.npc.ui.offer

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.servlet.view.InternalResourceViewResolver
import kotlin.test.assertEquals

class ReceivedOfferControllerTest {
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        mvc = MockMvcBuilders.standaloneSetup(ReceivedOfferController())
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    @Test
    fun `AC7 - the old received-Offer URL redirects to the Offer page keeping a valid back`() {
        val result = mvc.perform(
            get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title"),
        ).andReturn()

        assertEquals(
            "redirect:/offers/8002?back=/mandates/203%23proposals-title",
            result.modelAndView?.viewName,
        )
    }

    @Test
    fun `AC7 - the old received-Offer URL without a back redirects to the Offer page with its default`() {
        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals("redirect:/offers/8002", result.modelAndView?.viewName)
    }

    @Test
    fun `AC7 - an invalid or foreign back is dropped`() {
        listOf("https://evil.example/x", "javascript:alert(1)", "//evil", "/listings/501").forEach { back ->
            val result = mvc.perform(get("/mandates/203/offers-received/8002").param("back", back)).andReturn()

            assertEquals("redirect:/offers/8002", result.modelAndView?.viewName, back)
        }
    }

    @Test
    fun `AC7 - an unknown offer id redirects home`() {
        val result = mvc.perform(get("/mandates/203/offers-received/abc")).andReturn()

        assertEquals("redirect:/", result.modelAndView?.viewName)
    }
}
