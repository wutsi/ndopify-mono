package com.wutsi.ndopify.esignature.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Never stores the sign and offer pages: an accepted answer clears the session, and a Back
 * from the terminal must not restore the signed-in page from the back-forward cache.
 * Assets and the public verify pages keep their own cache headers.
 */
class NoStoreFilter : OncePerRequestFilter() {
    companion object {
        const val CACHE_CONTROL = "no-store"
        private val PREFIXES = listOf("/sign/", "/offers/")
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        PREFIXES.none { prefix -> request.requestURI.startsWith(prefix) }

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        response.setHeader("Cache-Control", CACHE_CONTROL)
        chain.doFilter(request, response)
    }
}
