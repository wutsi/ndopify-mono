package com.wutsi.ndopify.web.config

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.security.AccessTokenRenewalFilter
import com.wutsi.ndopify.web.core.service.security.JwtAuthenticationFilter
import com.wutsi.ndopify.web.service.TenantFixtures.TENANT
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.io.ClassPathResource
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers
import org.springframework.security.web.DefaultSecurityFilterChain
import org.springframework.security.web.SecurityFilterChain
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The chain's order: the renewal filter must run before the request is authenticated. */
@SpringBootTest
class SecurityFilterChainTest {
    @Autowired
    private lateinit var chain: SecurityFilterChain

    @Autowired
    private lateinit var context: WebApplicationContext

    @MockitoBean
    private lateinit var tenantContext: TenantContext

    @Test
    fun `renews the access token before authenticating the request`() {
        val filters = (chain as DefaultSecurityFilterChain).filters
        val renewal = filters.indexOfFirst { it is AccessTokenRenewalFilter }
        val jwt = filters.indexOfFirst { it is JwtAuthenticationFilter }

        assertTrue(renewal >= 0, "the renewal filter is in the chain")
        assertTrue(jwt > renewal, "the renewal runs before JwtAuthenticationFilter")
    }

    @Test
    fun `health answers without a session`() {
        val response = mvc().perform(get("/actuator/health")).andReturn().response

        assertEquals(200, response.status)
        assertTrue(response.contentAsString.contains("\"status\":\"UP\""))
    }

    @Test
    fun `logout is open to a post and to nothing else`() {
        doReturn(TENANT).whenever(tenantContext).getTenant()

        assertEquals("/", mvc().perform(post("/logout")).andReturn().response.getHeader("Location"))
        assertEquals(403, mvc().perform(get("/logout")).andReturn().response.status)
    }

    @Test
    fun `AC2 - the confirmation page is open to anonymous GET and POST`() {
        doReturn(TENANT.copy(partnerCentralUrl = "https://partner.ndopify.cm", publicPortalUrl = "https://www.ndopify.cm"))
            .whenever(tenantContext).getTenant()

        val getResponse = mvc().perform(get("/confirm-mandate")).andReturn().response
        assertEquals(200, getResponse.status)
        assertTrue(getResponse.contentAsString.contains("Ce lien n'est pas valide"))

        val postResponse = mvc().perform(post("/confirm-mandate")).andReturn().response
        assertEquals(200, postResponse.status)
        assertTrue(postResponse.contentAsString.contains("Ce lien n'est pas valide"))
    }

    @Test
    fun `the other actuator endpoints are denied`() {
        val response = mvc().perform(get("/actuator/beans")).andReturn().response

        assertEquals(403, response.status)
    }

    @Test
    fun `the test profile exposes only health, without details`() {
        val profile = YamlPropertySourceLoader()
            .load("test", ClassPathResource("application-test.yml"))
            .single()

        assertEquals("health", profile.getProperty("management.endpoints.web.exposure.include"))
        assertEquals("never", profile.getProperty("management.endpoint.health.show-details"))
    }

    private fun mvc(): MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(SecurityMockMvcConfigurers.springSecurity())
        .build()
}
