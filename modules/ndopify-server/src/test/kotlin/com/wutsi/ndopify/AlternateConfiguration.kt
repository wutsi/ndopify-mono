package com.wutsi.ndopify

import org.springframework.test.context.TestPropertySource

/**
 * The values other than the default of the settings whose effect is tested, all in one Spring context: a
 * `@TestPropertySource` per test would boot the server once for each. Add a setting here when it changes nothing for
 * the other tests that use this annotation.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@TestPropertySource(
    properties = [
        "ndopify.endpoints.ops=false",
        "ndopify.listing.publish.require-owner-verification=false",
        "ndopify.match.closed-listing.days=5",
        "ndopify.offer.home.ended-days=5",
        "ndopify.qa.sign-in.enabled=false",
        "ndopify.security.otp.max-failed-attempts=2",
        "ndopify.security.password.max-failed-attempts=2",
    ],
)
annotation class AlternateConfiguration
