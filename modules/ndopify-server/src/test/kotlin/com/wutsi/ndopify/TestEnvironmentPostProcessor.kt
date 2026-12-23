package com.wutsi.ndopify

import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.Ordered
import org.springframework.core.env.ConfigurableEnvironment

/**
 * Pins the per-JVM test schema and SMTP port in every `qa` Spring context, before the datasource and Flyway read
 * them. Registered in `META-INF/spring.factories`.
 */
class TestEnvironmentPostProcessor : EnvironmentPostProcessor, Ordered {
    override fun getOrder(): Int = Ordered.LOWEST_PRECEDENCE

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        if (!environment.activeProfiles.contains("qa")) {
            return
        }
        TestEnvironment.prepare(environment)
    }
}
