package com.wutsi.ndopify.esignature.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class PageCacheConfiguration {
    @Bean
    fun noStoreFilter(): NoStoreFilter = NoStoreFilter()
}
