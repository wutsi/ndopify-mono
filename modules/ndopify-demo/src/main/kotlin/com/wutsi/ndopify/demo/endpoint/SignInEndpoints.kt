package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.security.DemoTokenService
import com.wutsi.ndopify.demo.world.DemoMandates
import com.wutsi.ndopify.demo.world.DemoTenant
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseCookie
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * `GET /demo/sign-in?persona=<key>`: the demo's sign-in, with no e-mail code. It sets the access-token cookie of the
 * persona's application to a demo token of the persona and redirects to that application's landing page: Partner
 * Central's home for an agent, the contract to sign in the e-signature portal for the contract party. This works
 * because a browser shares the `localhost` cookies across ports, and each portal reads its own cookie only, so a
 * Partner Central session in the same browser is not affected. The cookie is the one the portal writes: same name,
 * `Path=/`, `HttpOnly`, `SameSite=Lax`, never `Secure` (the demo is plain `http://localhost`), and as long-lived as the
 * token.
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
        const val E_SIGNATURE_COOKIE = "__nes_access_token" // The e-signature portal's WebCoreConfiguration.ACCESS_TOKEN_COOKIE

        /** Each application's cookie and landing page, by `ApplicationCode`. */
        private val PORTALS: Map<String, Portal> = mapOf(
            ApplicationCode.PARTNER_CENTRAL to Portal(PARTNER_CENTRAL_COOKIE, "${DemoTenant.PARTNER_CENTRAL_URL}/"),
            ApplicationCode.E_SIGNATURE to Portal(
                E_SIGNATURE_COOKIE,
                "${DemoTenant.E_SIGNATURE_PORTAL_URL}/sign/${DemoMandates.PURCHASE_MANDATOR}",
            ),
        )
    }

    /** An application's access-token [cookie] and the page the sign-in lands on ([landingUrl]). */
    data class Portal(val cookie: String, val landingUrl: String)

    @GetMapping("/demo/sign-in")
    fun signIn(@RequestParam persona: String): ResponseEntity<String> {
        val found = personas.byKey(persona)
            ?: return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.TEXT_PLAIN)
                .body("Unknown persona. Use one of: ${personas.all().joinToString(", ") { it.key }}")

        val portal = PORTALS.getValue(found.application)
        val cookie = ResponseCookie.from(portal.cookie, tokens.issue(found))
            .path("/")
            .httpOnly(true)
            .secure(false)
            .sameSite("Lax")
            .maxAge(DemoTokenService.TTL)
            .build()
        return ResponseEntity.status(HttpStatus.FOUND)
            .header(HttpHeaders.SET_COOKIE, cookie.toString())
            .header(HttpHeaders.LOCATION, portal.landingUrl)
            .build()
    }
}
