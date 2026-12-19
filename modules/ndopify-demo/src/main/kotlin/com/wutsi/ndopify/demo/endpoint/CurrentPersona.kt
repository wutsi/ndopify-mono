package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.security.DemoAuthenticationFilter
import com.wutsi.ndopify.demo.world.Persona
import com.wutsi.ndopify.demo.world.Personas
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Component

/** The signed-in persona of the current request, from the principal [DemoAuthenticationFilter] verified. */
@Component
class CurrentPersona(
    private val personas: Personas,
    private val request: HttpServletRequest,
) {
    fun get(): Persona = personas.byUserId(DemoAuthenticationFilter.principal(request).userId)!!
}
