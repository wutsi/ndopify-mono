package com.wutsi.ndopify

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.boot.runApplication
import org.springframework.cache.annotation.EnableCaching
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.transaction.annotation.EnableTransactionManagement

@SpringBootApplication
@EnableAsync
@EnableScheduling
@EnableTransactionManagement
@EnableCaching
@EntityScan(
    basePackages = [
        "com.wutsi.ndopify.agent.server.domain",
        "com.wutsi.ndopify.contract.server.domain",
        "com.wutsi.ndopify.customer.server.domain",
        "com.wutsi.ndopify.listing.server.domain",
        "com.wutsi.ndopify.mandate.server.domain",
        "com.wutsi.ndopify.match.server.domain",
        "com.wutsi.ndopify.offer.server.domain",
        "com.wutsi.ndopify.onboarding.server.domain",
        "com.wutsi.ndopify.party.server.domain",
        "com.wutsi.ndopify.refdata.server.domain",
        "com.wutsi.ndopify.security.server.domain",
        "com.wutsi.ndopify.util.jpa",
        "com.wutsi.ndopify.visit.server.domain",
    ],
)
@EnableJpaRepositories(
    basePackages = [
        "com.wutsi.ndopify.agent.server.dao",
        "com.wutsi.ndopify.contract.server.dao",
        "com.wutsi.ndopify.customer.server.dao",
        "com.wutsi.ndopify.listing.server.dao",
        "com.wutsi.ndopify.mandate.server.dao",
        "com.wutsi.ndopify.match.server.dao",
        "com.wutsi.ndopify.offer.server.dao",
        "com.wutsi.ndopify.onboarding.server.dao",
        "com.wutsi.ndopify.party.server.dao",
        "com.wutsi.ndopify.refdata.server.dao",
        "com.wutsi.ndopify.security.server.dao",
        "com.wutsi.ndopify.visit.server.dao",
    ],
)
class Application

fun main(args: Array<String>) {
    runApplication<Application>(*args)
}
