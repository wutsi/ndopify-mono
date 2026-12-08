package com.wutsi.ndopify.security.dto

/**
 * The scopes an API key may carry. v1 accepts only [READ_ONLY]: a key session can never write (the server refuses
 * every non-GET/HEAD request), and a future agent scope is out of scope.
 */
object ApiKeyScope {
    val READ_ONLY = "read-only"
}
