package com.wutsi.ndopify

import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

/**
 * The one Spring configuration of the integration tests. Spring caches a context per distinct configuration, so a test
 * that declares its own `@SpringBootTest` boots the server once more.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("qa")
@Import(AsyncTaskTrackerConfiguration::class)
annotation class ServerIntegrationTest
