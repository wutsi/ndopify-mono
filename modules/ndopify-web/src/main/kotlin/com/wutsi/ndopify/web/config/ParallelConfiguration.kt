package com.wutsi.ndopify.web.config

import com.wutsi.ndopify.web.core.client.Parallel
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The executor behind a page's parallel REST calls (see [Parallel]). */
@Configuration
class ParallelConfiguration {
    @Bean(destroyMethod = "close")
    fun parallel(): Parallel = Parallel()
}
