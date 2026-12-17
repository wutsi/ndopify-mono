package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The home's ended-offer grace window is configurable: setting 5 days excludes a 6-day-old ending that the default
 * 7-day window admits.
 */
@TestPropertySource(properties = ["ndopify.offer.home.ended-days=5"])
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/OfferReceivedEndpoint.sql",
        "/db/test/offer/HomeEndedOffer.sql",
    ]
)
class HomeEndedOfferWindowEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Test
    fun `AC4 - the configured window changes the boundary`() {
        val sent = rest.getForEntity("/v1/offers/home?agent-id=20", SearchAgentOffersResponse::class.java)
        assertEquals(HttpStatus.OK, sent.statusCode)
        assertTrue(sent.body!!.sent.any { it.id == 7101L })
        assertFalse(sent.body!!.sent.any { it.id == 7112L })
        assertFalse(sent.body!!.sent.any { it.id == 7109L })

        userId = 12L
        val received = rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)
        assertEquals(HttpStatus.OK, received.statusCode)
        assertTrue(received.body!!.received.any { it.id == 7201L })
        assertFalse(received.body!!.received.any { it.id == 7210L })
        assertFalse(received.body!!.received.any { it.id == 7209L })
    }
}
