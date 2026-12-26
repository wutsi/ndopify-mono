package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.sandbox.security.SandboxTokenService
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import com.wutsi.ndopify.sandbox.world.SandboxTenant
import org.springframework.http.CacheControl
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseCookie
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The sandbox's sign-in, with no e-mail code, for the browser and for the command line. Both issue the same sandbox token of
 * the persona ([SandboxTokenService.issue]), and an unknown persona answers both with the same `404` listing the keys.
 *
 * `GET /sandbox/sign-in?persona=<key>`, for the browser, sets the access-token cookie of the
 * persona's application to a sandbox token of the persona and redirects to that application's landing page: Partner
 * Central's home for an agent, the contract to sign in the e-signature portal for the contract party. This works
 * because a browser shares the `localhost` cookies across ports, and each portal reads its own cookie only, so a
 * Partner Central session in the same browser is not affected. The cookie is the one the portal writes: same name,
 * `Path=/`, `HttpOnly`, `SameSite=Lax`, never `Secure` (the sandbox is plain `http://localhost`), and as long-lived as the
 * token.
 *
 * `GET /sandbox/access-token?persona=<key>`, for the command line, answers the token itself as the bare `text/plain`
 * body, with no trailing newline (so `$(curl …)` and a cookie value take it as is) and `Cache-Control: no-store`,
 * since it is a credential. It goes nowhere else: no log line, no file. It is the persona's own portal's token (the
 * contract party's is the e-signature portal's), valid for [SandboxTokenService.TTL] or until the mock restarts.
 *
 * Sandbox-only: no other module may declare a `/sandbox/` route (`SandboxIsolationTest`).
 */
@RestController
class SignInEndpoints(
    private val personas: Personas,
    private val tokens: SandboxTokenService,
) {
    companion object {
        const val PARTNER_CENTRAL_COOKIE = "__npc_access_token" // Partner Central's WebCoreConfiguration.ACCESS_TOKEN_COOKIE
        const val E_SIGNATURE_COOKIE = "__nes_access_token" // The e-signature portal's WebCoreConfiguration.ACCESS_TOKEN_COOKIE

        /** Each application's cookie and landing page, by `ApplicationCode`. */
        private val PORTALS: Map<String, Portal> = mapOf(
            ApplicationCode.PARTNER_CENTRAL to Portal(PARTNER_CENTRAL_COOKIE, "${SandboxTenant.PARTNER_CENTRAL_URL}/"),
            ApplicationCode.E_SIGNATURE to Portal(
                E_SIGNATURE_COOKIE,
                "${SandboxTenant.E_SIGNATURE_PORTAL_URL}/sign/${SandboxMandates.PURCHASE_MANDATOR}",
            ),
        )
    }

    /** An application's access-token [cookie] and the page the sign-in lands on ([landingUrl]). */
    data class Portal(val cookie: String, val landingUrl: String)

    @GetMapping("/sandbox/sign-in")
    fun signIn(@RequestParam persona: String): ResponseEntity<String> {
        val found = personas.byKey(persona) ?: return unknownPersona()

        val portal = PORTALS.getValue(found.application)
        val cookie = ResponseCookie.from(portal.cookie, tokens.issue(found))
            .path("/")
            .httpOnly(true)
            .secure(false)
            .sameSite("Lax")
            .maxAge(SandboxTokenService.TTL)
            .build()
        return ResponseEntity.status(HttpStatus.FOUND)
            .header(HttpHeaders.SET_COOKIE, cookie.toString())
            .header(HttpHeaders.LOCATION, portal.landingUrl)
            .build()
    }

    @GetMapping("/sandbox/access-token")
    fun accessToken(@RequestParam persona: String): ResponseEntity<String> {
        val found = personas.byKey(persona) ?: return unknownPersona()

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .contentType(MediaType.TEXT_PLAIN)
            .body(tokens.issue(found))
    }

    /** The answer to a persona key the world does not have, shared by both routes: `404`, the keys, no token. */
    private fun unknownPersona(): ResponseEntity<String> =
        ResponseEntity.status(HttpStatus.NOT_FOUND)
            .contentType(MediaType.TEXT_PLAIN)
            .body("Unknown persona. Use one of: ${personas.all().joinToString(", ") { it.key }}")
}
