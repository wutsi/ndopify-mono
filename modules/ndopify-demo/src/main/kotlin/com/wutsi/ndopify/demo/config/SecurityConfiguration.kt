package com.wutsi.ndopify.demo.config

import com.wutsi.ndopify.demo.security.DemoAuthenticationFilter
import com.wutsi.ndopify.demo.security.DemoTokenService
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Registers [DemoAuthenticationFilter] on every path: the mock has no Spring Security. */
@Configuration
class SecurityConfiguration {
    @Bean
    fun demoAuthenticationFilter(tokens: DemoTokenService): FilterRegistrationBean<DemoAuthenticationFilter> =
        FilterRegistrationBean(DemoAuthenticationFilter(tokens)).apply { addUrlPatterns("/*") }
}
