package com.wutsi.ndopify.npc.ui.common

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OriginRulesTest {
    @Test
    fun `AC7 - only the Espace agent home and a numeric mandate page are valid origins`() {
        listOf("/", "/#visits-title", "/#home-offers-title").forEach { value ->
            val origin = OriginRules.of(value)
            assertEquals(OriginRules.Kind.HOME, origin?.kind, value)
            assertEquals(value, origin?.url, value)
        }
        listOf(
            "/mandates/204",
            "/mandates/204#matches-title",
            "/mandates/203#proposals-title",
            "/mandates/314#proposals-title",
            "/mandates/203?listing=published#proposals-title",
        ).forEach { value ->
            val origin = OriginRules.of(value)
            assertEquals(OriginRules.Kind.MANDATE, origin?.kind, value)
            assertEquals(value, origin?.url, value)
        }
        listOf(
            null,
            "",
            " ",
            "https://evil.example/x",
            "javascript:alert(1)",
            "//evil.example/x",
            "/\\evil",
            "/listings/501",
            "/mandates/abc",
            "/mandates/204/../x",
            "/?x=1",
            "/mandates/204#bad fragment",
            "/mandates/204\u0000",
        ).forEach { value ->
            assertNull(OriginRules.of(value), value)
        }
    }

    @Test
    fun `withBack keeps an existing query and fragment`() {
        assertEquals(
            "/offers/8002?back=/%23home-offers-title",
            OriginRules.withBack("/offers/8002", "/#home-offers-title"),
        )
        assertEquals(
            "/offers/8002?outcome=sent&back=/mandates/204%23matches-title",
            OriginRules.withBack("/offers/8002?outcome=sent", "/mandates/204#matches-title"),
        )
        assertEquals(
            "/visits/7001?close=refuse&back=/%23visits-title#close-title-refuse",
            OriginRules.withBack("/visits/7001?close=refuse#close-title-refuse", "/#visits-title"),
        )
        assertEquals("/offers/8002", OriginRules.withBack("/offers/8002", null))
    }

    @Test
    fun `suffix encodes the origin for templates`() {
        assertEquals(
            "?back=/mandates/204%23matches-title",
            OriginRules.suffix("/mandates/204#matches-title", '?'),
        )
        assertEquals(
            "&back=/mandates/204%23matches-title",
            OriginRules.suffix("/mandates/204#matches-title", '&'),
        )
        assertEquals("", OriginRules.suffix(null, '?'))
    }

    @Test
    fun `mandate builds the mandate URL with its anchor`() {
        assertEquals("/mandates/204#matches-title", OriginRules.mandate(204, "matches-title"))
        assertEquals("/mandates/314", OriginRules.mandate(314))
    }
}
