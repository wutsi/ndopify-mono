package com.wutsi.ndopify.sandbox

import java.io.File

/** The route helpers of the drift checks. */
object Routes {
    /** ndopify-server's committed route list (`OpenApiRoutesTest`), from this module's directory. */
    val SERVER_ROUTES = File("../ndopify-server/src/test/resources/openapi/routes.txt")

    /**
     * A route as the drift checks compare it: the method uppercased, the query string dropped and every path
     * variable written `{}`, so `/v1/agents/{agentId}` and `/v1/agents/{id}` are the same route.
     */
    fun normalise(method: String, path: String): String =
        "${method.uppercase()} ${path.substringBefore('?').replace(Regex("\\{[^}]*}"), "{}")}"

    fun serverRoutes(): Set<String> =
        SERVER_ROUTES.readLines()
            .filter { it.isNotBlank() }
            .map { line -> normalise(line.substringBefore(' '), line.substringAfter(' ')) }
            .toSet()
}
