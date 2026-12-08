package com.wutsi.ndopify.cli

import com.wutsi.ndopify.refdata.dto.SearchTenantResponse
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.ApiKeyState
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.PrintStream
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class KeyCommandsTest {
    private val environment = mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com")
    private val expiresAt = Date.from(Instant.parse("2027-03-06T10:00:00Z"))
    private val createdAt = Date.from(Instant.parse("2026-12-07T10:00:00Z"))

    private fun key(id: Long, label: String, state: ApiKeyState = ApiKeyState.ACTIVE) = ApiKey(
        id = id,
        label = label,
        tenantId = 1,
        tenantName = "Ndopify",
        scope = "read-only",
        state = state,
        expiresAt = expiresAt,
        createdAt = createdAt,
        revokedAt = if (state == ApiKeyState.REVOKED) Date.from(Instant.parse("2027-01-01T00:00:00Z")) else null,
    )

    private fun ok(body: String) = HttpResponse(200, body)

    private fun run(
        args: Array<String>,
        transport: HttpTransport,
        passwords: PasswordReader = PasswordReader { "p@ss" },
    ): Triple<Int, String, String> {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = KeyCommands.run(args, environment, PrintStream(out, true), PrintStream(err, true), transport, passwords)
        return Triple(code, out.toString(), err.toString())
    }

    private fun signedIn(operation: String): FakeTransport {
        return FakeTransport { request ->
            when {
                request.url.endsWith("/v1/auth") -> ok(jsonMapper.writeValueAsString(AuthenticateResponse("tok")))
                request.url.endsWith("/v1/tenants") -> ok(
                    jsonMapper.writeValueAsString(
                        SearchTenantResponse(listOf(Tenant(id = 2, name = "Other", domainName = "ndopify.com"))),
                    ),
                )
                else -> ok(operation)
            }
        }
    }

    @Test
    fun `mintPretty - one line per fact and the key`() {
        val minted = CreateApiKeyResponse(key = key(4, "laptop"), apiKey = "ndk_1.${"A".repeat(43)}")

        assertEquals(
            "key #4 laptop\ntenant: Ndopify (1)\nscope: read-only\nstate: active\n" +
                "expires: 2027-03-06T10:00:00Z\napi key: ndk_1.${"A".repeat(43)}",
            KeyCommands.mintPretty(minted),
        )
    }

    @Test
    fun `listPretty - one line per key, or no keys`() {
        val keys = SearchApiKeyResponse(
            apiKeys = listOf(
                key(4, "laptop"),
                key(5, "desktop", ApiKeyState.REVOKED),
            ),
        )

        assertEquals(
            "#4 laptop \u00B7 active \u00B7 expires 2027-03-06T10:00:00Z\n" +
                "#5 desktop \u00B7 revoked \u00B7 expires 2027-03-06T10:00:00Z",
            KeyCommands.listPretty(keys),
        )
        assertEquals("no keys", KeyCommands.listPretty(SearchApiKeyResponse()))
    }

    @Test
    fun `revokePretty - the key and its state`() {
        assertEquals(
            "key #4 laptop\nstate: revoked",
            KeyCommands.revokePretty(key(4, "laptop", ApiKeyState.REVOKED)),
        )
    }

    @Test
    fun `run - pretty mint, list and revoke`() {
        val minted = CreateApiKeyResponse(key = key(4, "laptop"), apiKey = "ndk_1.${"A".repeat(43)}")
        val (mintCode, mintOut, _) = run(
            arrayOf("mint", "--tenant", "1", "--email", "a@example.com", "--label", "laptop", "--pretty"),
            signedIn(jsonMapper.writeValueAsString(minted)),
        )
        assertEquals(0, mintCode)
        assertEquals(KeyCommands.mintPretty(minted) + "\n", mintOut)

        val keys = SearchApiKeyResponse(apiKeys = listOf(key(4, "laptop")))
        val (listCode, listOut, _) = run(
            arrayOf("list", "--tenant", "1", "--email", "a@example.com", "--pretty"),
            signedIn(jsonMapper.writeValueAsString(keys)),
        )
        assertEquals(0, listCode)
        assertEquals(KeyCommands.listPretty(keys) + "\n", listOut)

        val revoked = key(4, "laptop", ApiKeyState.REVOKED)
        val (revokeCode, revokeOut, _) = run(
            arrayOf("revoke", "4", "--tenant", "1", "--email", "a@example.com", "--pretty"),
            signedIn(jsonMapper.writeValueAsString(revoked)),
        )
        assertEquals(0, revokeCode)
        assertEquals(KeyCommands.revokePretty(revoked) + "\n", revokeOut)
    }

    @Test
    fun `run - a missing or unknown command is one line`() {
        assertEquals(
            "ndopify: missing command: mint, list or revoke\n",
            run(emptyArray(), signedIn("{}")).third,
        )
        assertEquals(
            "ndopify: unknown command: bogus\n",
            run(arrayOf("bogus"), signedIn("{}")).third,
        )
    }

    @Test
    fun `run - duplicate options and missing values are one line`() {
        assertEquals(
            "ndopify: duplicate option: --tenant\n",
            run(arrayOf("list", "--tenant", "1", "--tenant", "2"), signedIn("{}")).third,
        )
        assertEquals(
            "ndopify: missing value for --tenant\n",
            run(arrayOf("list", "--tenant"), signedIn("{}")).third,
        )
    }

    @Test
    fun `run - a positional id is only for revoke, and must be numeric`() {
        assertEquals(
            "ndopify: unknown option: 4\n",
            run(arrayOf("list", "--tenant", "1", "4"), signedIn("{}")).third,
        )
        assertEquals(
            "ndopify: invalid key id: abc\n",
            run(arrayOf("revoke", "abc", "--tenant", "1", "--email", "a@example.com"), signedIn("{}")).third,
        )
    }

    @Test
    fun `run - an unknown tenant stops`() {
        assertEquals(
            "ndopify: unknown tenant: acme.io\n",
            run(
                arrayOf("list", "--tenant", "acme.io", "--email", "a@example.com"),
                signedIn("{}"),
            ).third,
        )
    }

    @Test
    fun `run - an unreachable server is one plain line`() {
        val transport = FakeTransport {
            throw UnreachableException("https://api.example.com", IOException("connection refused"))
        }

        val (code, out, err) = run(arrayOf("list", "--tenant", "1", "--email", "a@example.com"), transport)

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: could not reach https://api.example.com: connection refused\n", err)
    }
}
