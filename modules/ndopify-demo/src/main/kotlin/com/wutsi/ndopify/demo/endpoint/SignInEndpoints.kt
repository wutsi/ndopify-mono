package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.security.DemoTokenService
import com.wutsi.ndopify.demo.world.DemoTenant
import com.wutsi.ndopify.demo.world.Personas
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseCookie
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * `GET /demo/sign-in?persona=<key>`: the demo's sign-in, with no e-mail code. It sets Partner Central's access-token
 * cookie to a demo token of the persona and redirects to Partner Central's home. This works because a browser shares
 * the `localhost` cookies across ports. The cookie is the one Partner Central writes: same name, `Path=/`, `HttpOnly`,
 * `SameSite=Lax`, never `Secure` (the demo is plain `http://localhost`), and as long-lived as the token.
 *
 * Demo-only: no other module may declare a `/demo/` route (`DemoIsolationTest`).
 */
@RestController
class SignInEndpoints(
    private val personas: Personas,
    private val tokens: DemoTokenService,
) {
    companion object {
        const val PARTNER_CENTRAL_COOKIE = "__npc_access_token" // Partner Central's WebCoreConfiguration.ACCESS_TOKEN_COOKIE
    }

    @GetMapping("/demo/sign-in")
    fun signIn(@RequestParam persona: String): ResponseEntity<String> {
        val found = personas.byKey(persona)
            ?: return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.TEXT_PLAIN)
                .body("Unknown persona. Use one of: ${personas.all().joinToString(", ") { it.key }}")

        val cookie = ResponseCookie.from(PARTNER_CENTRAL_COOKIE, tokens.issue(found))
            .path("/")
            .httpOnly(true)
            .secure(false)
            .sameSite("Lax")
            .maxAge(DemoTokenService.TTL)
            .build()
        return ResponseEntity.status(HttpStatus.FOUND)
            .header(HttpHeaders.SET_COOKIE, cookie.toString())
            .header(HttpHeaders.LOCATION, "${DemoTenant.PARTNER_CENTRAL_URL}/")
            .build()
    }
}
