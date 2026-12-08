package com.wutsi.ndopify.security.server.servlet

/**
 * The business entity a read URI names, for the access log: the first path segment after `/v1/` (`/v1/mandates/5` →
 * `mandates`). A URI with no such segment (`/v1`, `/`) is `unknown`, so the line always carries an `entity` value.
 */
object ReadPath {
    fun entity(uri: String): String =
        uri.removePrefix("/v1/").substringBefore('/').takeIf { it.isNotBlank() && it != uri } ?: "unknown"
}
