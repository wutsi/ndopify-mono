package com.wutsi.ndopify.security.server.servlet

import org.springframework.beans.factory.annotation.Value
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.RequestMatcher
import org.springframework.stereotype.Component

/**
 * The two route sets the security filters consult, as one condition: the local storage servlet exists only with
 * `ndopify.storage.default-type=local` (`StorageConfiguration`), so its storage route is token-free only then.
 *
 * It is always tenant-independent, with or without the servlet: a file is not a tenant's data, so the tenant filter
 * never resolves a tenant for it. On S3 the route is not public, and security answers 401 `AUTH_UNAUTHORIZED` — no
 * local file is ever served.
 */
@Component
class PublicRoutes(
    @param:Value("\${ndopify.storage.default-type}") storageType: String,
    @param:Value("\${ndopify.storage.local.servlet-path}") servletPath: String,
) {
    private val matcher = PathPatternRequestMatcher.withDefaults()
    private val storage: RequestMatcher = matcher.matcher("$servletPath/**")

    /** Open without a token: [PublicEndpoints.GLOBAL], plus the local storage route when its servlet exists. */
    val open: List<RequestMatcher> =
        PublicEndpoints.GLOBAL + if (storageType.equals("local", true)) listOf(storage) else emptyList()

    /** Needs no tenant: [PublicEndpoints.GLOBAL], plus the local storage route (a file, never a tenant's data). */
    val tenantIndependent: List<RequestMatcher> = PublicEndpoints.GLOBAL + storage
}
