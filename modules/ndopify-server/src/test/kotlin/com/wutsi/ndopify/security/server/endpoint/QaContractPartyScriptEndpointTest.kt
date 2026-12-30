package com.wutsi.ndopify.security.server.endpoint

import com.fasterxml.jackson.databind.ObjectMapper
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaContractPartyEndpoint.sql"])
class QaContractPartyScriptEndpointTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        private const val SCRIPT = "../../scripts/qa-sign-in.py"
        private const val SECRET = "qa-sign-in-secret-not-for-prod"
        private const val PARTNER_CENTRAL_URL = "https://ndopify-partner-central-test.example"
        private const val E_SIGNATURE_URL = "https://ndopify-esignature-test.example"
        private const val PARTNER_HOST = "ndopify-partner-central-test.example"
        private const val E_SIGNATURE_HOST = "ndopify-esignature-test.example"
    }

    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired private lateinit var tokenService: AccessTokenService

    @TempDir lateinit var dir: File

    private data class Run(val exitCode: Int, val stdout: String, val stderr: String)

    @Test
    fun `AC1 - the sign-in command writes an E-signature portal cookie state for the contract-party persona`() {
        val state = File(dir, "state.json")

        val run = runScript("contract-party", E_SIGNATURE_URL, SECRET, state)

        assertEquals(0, run.exitCode, run.stderr)
        assertTrue(state.exists())
        val cookie = ObjectMapper().readTree(state).get("cookies").single()
        assertEquals("__nes_access_token", cookie.get("name").asText())
        assertEquals(E_SIGNATURE_HOST, cookie.get("domain").asText())
        assertEquals("/", cookie.get("path").asText())
        assertEquals(-1L, cookie.get("expires").asLong())
        assertTrue(cookie.get("httpOnly").asBoolean())
        assertTrue(cookie.get("secure").asBoolean())
        assertEquals("Lax", cookie.get("sameSite").asText())

        val token = cookie.get("value").asText()
        val principal = tokenService.decode(token)
        assertEquals(ApplicationCode.E_SIGNATURE, principal.getApplication())
        assertEquals(141L, principal.getPartyId())
        assertEquals(TENANT_ID, principal.getTenantId())

        assertFalse(run.stdout.contains(token))
        assertFalse(run.stderr.contains(token))
        assertFalse(run.stdout.contains(SECRET))
        assertFalse(run.stderr.contains(SECRET))
        assertTrue(run.stdout.contains("contract-party"), run.stdout)
        assertTrue(run.stdout.contains(E_SIGNATURE_HOST), run.stdout)
        assertTrue(smtp.receivedMessages.isEmpty())
    }

    @Test
    fun `AC1 - the command keeps the Agents' Partner Central state`() {
        val state = File(dir, "busy.json")

        val run = runScript("busy-agent", PARTNER_CENTRAL_URL, SECRET, state)

        assertEquals(0, run.exitCode, run.stderr)
        val cookie = ObjectMapper().readTree(state).get("cookies").single()
        assertEquals("__npc_access_token", cookie.get("name").asText())
        assertEquals(PARTNER_HOST, cookie.get("domain").asText())

        val principal = tokenService.decode(cookie.get("value").asText())
        assertEquals(ApplicationCode.PARTNER_CENTRAL, principal.getApplication())
        assertEquals(142L, principal.getPartyId())
    }

    @Test
    fun `AC1 - the command refuses a portal that is not the persona's and writes no state`() {
        listOf(
            Triple("contract-party", PARTNER_CENTRAL_URL, "contract-party-partner.json"),
            Triple("busy-agent", E_SIGNATURE_URL, "busy-esig.json"),
            Triple("contract-party", "https://unknown.example", "unknown.json"),
        ).forEach { (persona, portal, fileName) ->
            val state = File(dir, fileName)

            val run = runScript(persona, portal, SECRET, state)

            assertNotEquals(0, run.exitCode, "$persona at $portal should be refused")
            assertFalse(state.exists(), "$persona at $portal wrote a state file")
            assertFalse(run.stdout.contains(SECRET))
            assertFalse(run.stderr.contains(SECRET))
            assertFalse(run.stdout.contains("eyJ"), run.stdout)
            assertFalse(run.stderr.contains("eyJ"), run.stderr)
        }
    }

    private fun runScript(persona: String, portalUrl: String, secret: String?, state: File): Run {
        val command = listOf(
            "python3",
            SCRIPT,
            persona,
            "http://localhost:$port",
            portalUrl,
            state.absolutePath,
        )
        val builder = ProcessBuilder(command)
        builder.environment().remove("QA_SIGN_IN_SECRET")
        if (secret != null) {
            builder.environment()["QA_SIGN_IN_SECRET"] = secret
        }
        val process = builder.start()
        val stdout = process.inputStream.bufferedReader().use { it.readText() }
        val stderr = process.errorStream.bufferedReader().use { it.readText() }
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "the sign-in command timed out")
        return Run(process.exitValue(), stdout, stderr)
    }
}
