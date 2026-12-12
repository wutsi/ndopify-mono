package com.wutsi.ndopify.config

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.core.io.ClassPathResource
import org.springframework.orm.jpa.support.OpenEntityManagerInViewInterceptor
import org.springframework.test.context.ActiveProfiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The pool is the only cap on concurrent requests: a request must not bind a persistence context (and its pooled
 * connection) outside its transactions. Spring Boot registers this interceptor only when `spring.jpa.open-in-view` is
 * true, so its absence is the setting's observable effect.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("qa")
class OpenSessionInViewConfigurationTest {
    @Autowired
    private lateinit var context: ApplicationContext

    @Test
    fun `no persistence context is bound to the request`() {
        assertTrue(context.getBeanNamesForType(OpenEntityManagerInViewInterceptor::class.java).isEmpty())
    }

    @Test
    fun `the base configuration disables it`() {
        val source = YamlPropertySourceLoader()
            .load("application.yml", ClassPathResource("application.yml"))
            .single()
        assertEquals("false", source.getProperty("spring.jpa.open-in-view")?.toString())
    }

    @Test
    fun `the deployed profiles do not turn it back on`() {
        listOf("application-prod.yml", "application-test.yml").forEach { name ->
            val source = YamlPropertySourceLoader().load(name, ClassPathResource(name)).single()
            assertNotEquals("true", source.getProperty("spring.jpa.open-in-view")?.toString())
        }
    }
}
