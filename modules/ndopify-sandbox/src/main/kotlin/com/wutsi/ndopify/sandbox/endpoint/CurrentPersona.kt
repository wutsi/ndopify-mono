package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.sandbox.security.SandboxAuthenticationFilter
import com.wutsi.ndopify.sandbox.security.SandboxPrincipal
import com.wutsi.ndopify.sandbox.world.Persona
import com.wutsi.ndopify.sandbox.world.Personas
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Component

/** The signed-in persona of the current request, from the principal [SandboxAuthenticationFilter] verified. */
@Component
class CurrentPersona(
    private val personas: Personas,
    private val request: HttpServletRequest,
) {
    fun get(): Persona = personas.byUserId(principal().userId)!!

    /** The persona, or null for an anonymous visitor: the only form an optional-token route may call. */
    fun getOrNull(): Persona? = SandboxAuthenticationFilter.principalOrNull(request)?.let { personas.byUserId(it.userId) }

    fun principal(): SandboxPrincipal = SandboxAuthenticationFilter.principal(request)

    /**
     * The persona's agent, for an agent route: `403 HTTP_ACCESS_DENIED` for a persona with none (the contract party),
     * so that its token gets the server's refusal on a Partner Central route, never a `500`.
     */
    fun agent(): Agent = get().agent ?: throw AccessDeniedException(ErrorCode.HTTP_ACCESS_DENIED)
}
