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
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaSignInEndpoint.sql"])
class QaSignInScriptEndpointTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        private const val SCRIPT = "../../scripts/qa-sign-in.py"
        private const val SECRET = "qa-sign-in-secret-not-for-prod"
        private const val PARTNER_CENTRAL_URL = "https://ndopify-partner-central-test.example"
        private const val HOST = "ndopify-partner-central-test.example"
    }

    @Value("\${local.server.port}")
    private var port: Int = 0

    @Autowired private lateinit var tokenService: AccessTokenService

    @TempDir lateinit var dir: File

    private data class Run(val exitCode: Int, val stdout: String, val stderr: String)

    @Test
    fun `AC1 - the sign-in command writes a Partner Central cookie state for the named persona`() {
        val state = File(dir, "state.json")

        val run = runScript("busy-agent", SECRET, state)

        assertEquals(0, run.exitCode, run.stderr)
        assertTrue(state.exists())
        val cookie = ObjectMapper().readTree(state).get("cookies").single()
        assertEquals("__npc_access_token", cookie.get("name").asText())
        assertEquals(HOST, cookie.get("domain").asText())
        assertEquals("/", cookie.get("path").asText())
        assertEquals(-1L, cookie.get("expires").asLong())
        assertTrue(cookie.get("httpOnly").asBoolean())
        assertTrue(cookie.get("secure").asBoolean())
        assertEquals("Lax", cookie.get("sameSite").asText())

        val token = cookie.get("value").asText()
        val principal = tokenService.decode(token)
        assertEquals(1001L, principal.getUserId())
        assertEquals(1101L, principal.getPartyId())
        assertEquals(TENANT_ID, principal.getTenantId())
        assertEquals(ApplicationCode.PARTNER_CENTRAL, principal.getApplication())

        assertFalse(run.stdout.contains(token))
        assertFalse(run.stderr.contains(token))
        assertFalse(run.stdout.contains(SECRET))
        assertFalse(run.stderr.contains(SECRET))
        assertTrue(run.stdout.contains("busy-agent"), run.stdout)
        assertTrue(run.stdout.contains(HOST), run.stdout)

        assertEquals(
            setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            Files.getPosixFilePermissions(state.toPath()),
        )
    }

    @Test
    fun `AC1 - the command fails cleanly without the secret or for an unknown persona`() {
        val noSecretState = File(dir, "no-secret.json")
        val noSecret = runScript("busy-agent", null, noSecretState)
        assertNotEquals(0, noSecret.exitCode)
        assertFalse(noSecretState.exists())

        val unknownState = File(dir, "nobody.json")
        val unknown = runScript("nobody", SECRET, unknownState)
        assertNotEquals(0, unknown.exitCode)
        assertTrue(unknown.stderr.contains("http:invalid-parameter"), unknown.stderr)
        assertFalse(unknown.stderr.contains(SECRET))
        assertFalse(unknown.stdout.contains(SECRET))
        assertFalse(unknownState.exists())
    }

    @Test
    fun `AC1 - the command reads no e-mail code`() {
        val state = File(dir, "state.json")

        assertEquals(0, runScript("busy-agent", SECRET, state).exitCode)

        assertTrue(smtp.receivedMessages.isEmpty())
    }

    private fun runScript(persona: String, secret: String?, state: File): Run {
        val command = listOf(
            "python3",
            SCRIPT,
            persona,
            "http://localhost:$port",
            PARTNER_CENTRAL_URL,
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
