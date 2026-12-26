package com.wutsi.ndopify.sandbox.config

import com.wutsi.ndopify.sandbox.security.SandboxAuthenticationFilter
import com.wutsi.ndopify.sandbox.security.SandboxTokenService
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Registers [SandboxAuthenticationFilter] on every path: the mock has no Spring Security. */
@Configuration
class SecurityConfiguration {
    @Bean
    fun sandboxAuthenticationFilter(tokens: SandboxTokenService): FilterRegistrationBean<SandboxAuthenticationFilter> =
        FilterRegistrationBean(SandboxAuthenticationFilter(tokens)).apply { addUrlPatterns("/*") }
}
