package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntityTest {
    @Test
    fun `the registry names every entity and the reads the API offers`() {
        assertEquals(
            listOf(
                "agents", "parties", "customers", "users", "mandates", "assignments",
                "listings", "matches", "visits", "offers", "contracts",
            ),
            Entities.ALL.map { it.name },
        )
        assertFalse(Entities.find("users")!!.searchable)
        assertFalse(Entities.find("parties")!!.gettable)
        assertTrue(Entities.ALL.filter { it.name !in setOf("users", "parties") }.all { it.searchable && it.gettable })
        assertEquals("/v1/mandates", Entities.find("mandates")!!.path)
        assertFalse(Entities.find("contracts")!!.numericId)
    }

    @Test
    fun `every searchable entity documents its filters, with the list ones repeatable`() {
        val mandates = Entities.find("mandates")!!
        assertEquals(
            listOf(
                "id", "agent-id", "customer-id", "city-id", "neighborhood-id",
                "mandate-type", "listing-type", "status", "offered-to",
            ),
            mandates.filters.map { it.name },
        )
        assertTrue(mandates.filters.first { it.name == "status" }.repeatable)
        assertFalse(mandates.filters.first { it.name == "mandate-type" }.repeatable)
        assertTrue(Entities.find("parties")!!.filters.any { it.name == "email" })
    }

    @Test
    fun `an unknown name is null`() {
        assertNull(Entities.find("foo"))
    }
}
