package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.demo.security.DemoAuthenticationFilter
import com.wutsi.ndopify.demo.security.DemoPrincipal
import com.wutsi.ndopify.demo.world.Persona
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.ErrorCode
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Component

/** The signed-in persona of the current request, from the principal [DemoAuthenticationFilter] verified. */
@Component
class CurrentPersona(
    private val personas: Personas,
    private val request: HttpServletRequest,
) {
    fun get(): Persona = personas.byUserId(principal().userId)!!

    /** The persona, or null for an anonymous visitor: the only form an optional-token route may call. */
    fun getOrNull(): Persona? = DemoAuthenticationFilter.principalOrNull(request)?.let { personas.byUserId(it.userId) }

    fun principal(): DemoPrincipal = DemoAuthenticationFilter.principal(request)

    /**
     * The persona's agent, for an agent route: `403 HTTP_ACCESS_DENIED` for a persona with none (the contract party),
     * so that its token gets the server's refusal on a Partner Central route, never a `500`.
     */
    fun agent(): Agent = get().agent ?: throw AccessDeniedException(ErrorCode.HTTP_ACCESS_DENIED)
}
