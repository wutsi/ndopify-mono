package com.wutsi.ndopify.config

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pins the server's routes in `src/test/resources/openapi/routes.txt`, one `METHOD /path` line per `/v1/` operation,
 * which `ndopify-sandbox`'s route test reads to check that the mock serves only server routes. The live list is the union
 * of the default OpenAPI document and every springdoc group's: a route in no group (ex: `/v1/offers`) is only in the
 * former. Run with `-Dopenapi.routes.write=true` to rewrite the file after a route change.
 */
class OpenApiRoutesTest : BaseEndpointIntegrationTest() {
    companion object {
        private val ROUTES = File("src/test/resources/openapi/routes.txt")
        private val METHODS = setOf("get", "post", "put", "patch", "delete", "head", "options")
    }

    @Test
    fun `AC8 - the server's routes match the committed list`() {
        val live = liveRoutes()

        if (System.getProperty("openapi.routes.write").toBoolean()) {
            ROUTES.writeText(live.joinToString("\n", postfix = "\n"))
            return
        }
        val committed = ROUTES.readLines().filter { it.isNotBlank() }
        val added = live - committed.toSet()
        val removed = committed - live.toSet()
        assertEquals(
            committed,
            live,
            "Added: $added; removed: $removed. Run with -Dopenapi.routes.write=true to rewrite routes.txt",
        )
    }

    @Test
    fun `AC8 - the list includes the routes of no springdoc group`() {
        assertTrue("GET /v1/offers/home" in liveRoutes())
    }

    private fun liveRoutes(): List<String> {
        val config = rest.getForObject("/v3/api-docs/swagger-config", Map::class.java)!!
        val groups = (config["urls"] as? List<*>).orEmpty().map { (it as Map<*, *>)["url"].toString() }
        return (listOf("/v3/api-docs") + groups)
            .flatMap { url -> routes(rest.getForObject(url, Map::class.java)!!) }
            .distinct()
            .sorted()
    }

    private fun routes(document: Map<*, *>): List<String> =
        (document["paths"] as Map<*, *>).flatMap { (path, operations) ->
            (operations as Map<*, *>).keys
                .map { it.toString() }
                .filter { it in METHODS && path.toString().startsWith("/v1/") }
                .map { "${it.uppercase()} $path" }
        }
}
