package com.wutsi.ndopify.cli

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.refdata.dto.SearchTenantResponse
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.ApiKeyState
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import com.wutsi.ndopify.security.dto.WhoAmIResponse
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MainTest {
    private val serverUrl = "https://api.example.com"

    private fun run(
        args: Array<String> = emptyArray(),
        environment: Map<String, String> = mapOf("NDOPIFY_SERVER_URL" to serverUrl),
        version: String = "1.2.3",
        transport: HttpTransport = JdkHttpTransport(),
        passwords: PasswordReader = TerminalPasswordReader,
        home: Path = Files.createTempDirectory("ndopify-home"),
    ): Triple<Int, String, String> {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Main.run(args, environment, PrintStream(out, true), PrintStream(err, true), version, transport, passwords, home)
        return Triple(code, out.toString(), err.toString())
    }

    @Test
    fun `run - JSON on stdout by default`() {
        val (code, out, err) = run()

        assertEquals(0, code)
        assertEquals(
            """{"version":"1.2.3","serverUrl":"https://api.example.com","apiKeyConfigured":false}""" + "\n",
            out,
        )
        assertEquals("", err)
    }

    @Test
    fun `run - --pretty renders the human form`() {
        val (code, out, err) = run(args = arrayOf("--pretty"))

        assertEquals(0, code)
        assertEquals("ndopify 1.2.3\nserver: https://api.example.com\napi key: not configured\n", out)
        assertEquals("", err)
    }

    @Test
    fun `run - a bad configuration is one line on stderr, no stdout, exit 1`() {
        val (code, out, err) = run(environment = emptyMap())

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL\n", err)
    }

    @Test
    fun `run - an unknown option is one line on stderr, exit 1`() {
        val (code, out, err) = run(args = arrayOf("--nope"))

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: unknown option: --nope\n", err)
    }

    @Test
    fun `run - the key's value is reported but never printed`() {
        val secret = "super-secret"
        val (code, out, err) = run(
            environment = mapOf(
                "NDOPIFY_SERVER_URL" to serverUrl,
                "NDOPIFY_API_KEY" to secret,
            ),
        )

        assertEquals(0, code)
        assertTrue(out.contains("\"apiKeyConfigured\":true"))
        assertFalse(out.contains(secret))
        assertFalse(err.contains(secret))
    }

    @Test
    fun `run - the default version is the classpath version`() {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Main.run(
            emptyArray(),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl),
            PrintStream(out, true),
            PrintStream(err, true),
        )

        assertEquals(0, code)
        assertTrue(out.toString().contains("\"version\":\"dev\""))
        assertEquals("", err.toString())
    }

    // ---- whoami ----

    @Test
    fun `whoami - prints the JSON, never the key or the token`() {
        val secret = "A".repeat(43)
        val key = "ndk_1.$secret"
        val me = whoAmI()
        val transport = FakeTransport { request ->
            when {
                request.url.endsWith("/v1/api-keys/exchange") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(AuthenticateResponse("tok-123")))
                request.url.endsWith("/v1/api-keys/me") -> HttpResponse(200, jsonMapper.writeValueAsString(me))
                else -> HttpResponse(404, "")
            }
        }

        val (code, out, err) = run(
            arrayOf("whoami"),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to key),
            transport = transport,
        )

        assertEquals(0, code)
        assertEquals(WhoAmI.json(me) + "\n", out)
        assertEquals("", err)
        assertFalse(out.contains(secret))
        assertFalse(out.contains("tok-123"))
        assertFalse(err.contains(secret))
    }

    @Test
    fun `whoami --pretty - the four lines`() {
        val me = whoAmI()
        val transport = FakeTransport { request ->
            when {
                request.url.endsWith("/v1/api-keys/exchange") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(AuthenticateResponse("tok-123")))
                else -> HttpResponse(200, jsonMapper.writeValueAsString(me))
            }
        }

        val (code, out, err) = run(
            arrayOf("whoami", "--pretty"),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = transport,
        )

        assertEquals(0, code)
        assertEquals(WhoAmI.pretty(me) + "\n", out)
        assertEquals("", err)
    }

    @Test
    fun `whoami - a missing key is one line, exit 1`() {
        val (code, out, err) = run(arrayOf("whoami"))

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals(
            "ndopify: missing NDOPIFY_API_KEY: set it to the key printed by 'ndopify key mint'\n",
            err,
        )
    }

    @Test
    fun `whoami - an expired key names the rule`() {
        val transport = FakeTransport {
            HttpResponse(401, """{"error":{"code":"${ErrorCode.API_KEY_EXPIRED}"}}""")
        }

        val (code, out, err) = run(
            arrayOf("whoami"),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = transport,
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: the API key has expired\n", err)
    }

    // ---- key ----

    @Test
    fun `key mint - signs in once and prints the key once`() {
        val requests = mutableListOf<HttpRequest>()
        val minted = CreateApiKeyResponse(
            key = ApiKey(
                id = 4,
                label = "laptop",
                tenantId = 1,
                tenantName = "Ndopify",
                scope = "read-only",
                state = ApiKeyState.ACTIVE,
                expiresAt = Date.from(Instant.parse("2027-03-06T10:00:00Z")),
                createdAt = Date.from(Instant.parse("2026-12-07T10:00:00Z")),
            ),
            apiKey = "ndk_1.${"A".repeat(43)}",
        )
        val transport = FakeTransport { request ->
            requests += request
            when {
                request.url.endsWith("/v1/auth") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(AuthenticateResponse("tok")))
                request.url.endsWith("/v1/api-keys") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(minted))
                else -> HttpResponse(404, "")
            }
        }

        val (code, out, err) = run(
            arrayOf("key", "mint", "--tenant", "1", "--email", "admin@example.com", "--label", "laptop"),
            transport = transport,
            passwords = PasswordReader { "p@ss" },
        )

        assertEquals(0, code)
        assertEquals(jsonMapper.writeValueAsString(minted) + "\n", out)
        assertEquals("", err)
        assertFalse(out.contains("p@ss"))
        assertFalse(err.contains("p@ss"))
        val auth = requests[0]
        assertEquals("POST", auth.method)
        assertTrue(auth.body!!.contains("\"secret\":\"p@ss\""))
        assertFalse(auth.url.contains("p@ss"))
        assertEquals("Bearer tok", requests[1].headers["Authorization"])
    }

    @Test
    fun `key list - a domain resolves to its tenant, the JSON has no secret`() {
        val requests = mutableListOf<HttpRequest>()
        val keys = SearchApiKeyResponse(
            apiKeys = listOf(
                ApiKey(
                    id = 1,
                    label = "laptop",
                    tenantId = 2,
                    tenantName = "Other",
                    scope = "read-only",
                    state = ApiKeyState.ACTIVE,
                    expiresAt = Date.from(Instant.parse("2027-03-06T10:00:00Z")),
                    createdAt = Date.from(Instant.parse("2026-12-07T10:00:00Z")),
                ),
            ),
        )
        val transport = FakeTransport { request ->
            requests += request
            when {
                request.url.endsWith("/v1/tenants") -> HttpResponse(
                    200,
                    jsonMapper.writeValueAsString(
                        SearchTenantResponse(listOf(Tenant(id = 2, name = "Other", domainName = "ndopify.com"))),
                    ),
                )
                request.url.endsWith("/v1/auth") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(AuthenticateResponse("tok")))
                request.url.endsWith("/v1/api-keys") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(keys))
                else -> HttpResponse(404, "")
            }
        }

        val (code, out, err) = run(
            arrayOf("key", "list", "--tenant", "ndopify.com", "--email", "admin@example.com"),
            transport = transport,
            passwords = PasswordReader { "p@ss" },
        )

        assertEquals(0, code)
        assertEquals(jsonMapper.writeValueAsString(keys) + "\n", out)
        assertEquals("", err)
        val auth = requests.first { it.url.endsWith("/v1/auth") }
        assertEquals("2", auth.headers["X-Tenant-ID"])
    }

    @Test
    fun `key revoke - posts to the key's revoke route`() {
        val requests = mutableListOf<HttpRequest>()
        val revoked = ApiKey(id = 4, label = "laptop", state = ApiKeyState.REVOKED)
        val transport = FakeTransport { request ->
            requests += request
            when {
                request.url.endsWith("/v1/auth") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(AuthenticateResponse("tok")))
                request.url.endsWith("/v1/api-keys/4/revoke") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(revoked))
                else -> HttpResponse(404, "")
            }
        }

        val (code, out, err) = run(
            arrayOf("key", "revoke", "4", "--tenant", "1", "--email", "admin@example.com"),
            transport = transport,
            passwords = PasswordReader { "p@ss" },
        )

        assertEquals(0, code)
        assertEquals(jsonMapper.writeValueAsString(revoked) + "\n", out)
        assertEquals("", err)
        assertTrue(requests.any { it.method == "POST" && it.url.endsWith("/v1/api-keys/4/revoke") })
    }

    @Test
    fun `key - --password is refused before any request`() {
        val requests = mutableListOf<HttpRequest>()

        val (code, out, err) = run(
            arrayOf("key", "mint", "--tenant", "1", "--email", "a@example.com", "--label", "laptop", "--password", "p@ss"),
            transport = FakeTransport {
                requests += it
                HttpResponse(200, "{}")
            },
            passwords = PasswordReader { "p@ss" },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: unknown option: --password p@ss\n", err)
        assertEquals(0, requests.size)
    }

    @Test
    fun `key - a missing password stops before any request`() {
        val requests = mutableListOf<HttpRequest>()

        val (code, out, err) = run(
            arrayOf("key", "mint", "--tenant", "1", "--email", "a@example.com", "--label", "laptop"),
            transport = FakeTransport {
                requests += it
                HttpResponse(200, "{}")
            },
            passwords = PasswordReader { null },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals(
            "ndopify: missing admin password: enter it at the prompt or pipe it on standard input\n",
            err,
        )
        assertEquals(0, requests.size)
    }

    @Test
    fun `key - a wrong password is one line`() {
        val transport = FakeTransport {
            HttpResponse(409, """{"error":{"code":"${ErrorCode.AUTH_INVALID_CREDENTIALS}"}}""")
        }

        val (code, out, err) = run(
            arrayOf("key", "list", "--tenant", "1", "--email", "a@example.com"),
            transport = transport,
            passwords = PasswordReader { "p@ss" },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: invalid email or password\n", err)
    }

    @Test
    fun `key - the required flags are named`() {
        assertEquals(
            "ndopify: missing --tenant: the tenant id or domain name\n",
            run(arrayOf("key", "mint", "--email", "a@example.com", "--label", "laptop")).third,
        )
        assertEquals(
            "ndopify: missing --email: the admin e-mail\n",
            run(arrayOf("key", "mint", "--tenant", "1", "--label", "laptop")).third,
        )
        assertEquals(
            "ndopify: missing --label: a name for the key\n",
            run(arrayOf("key", "mint", "--tenant", "1", "--email", "a@example.com")).third,
        )
        assertEquals(
            "ndopify: missing key id: the key's numeric id\n",
            run(arrayOf("key", "revoke", "--tenant", "1", "--email", "a@example.com")).third,
        )
    }

    @Test
    fun `key - the environment key is never printed`() {
        val sentinel = "ndk_1.${"A".repeat(43)}"
        val transport = FakeTransport { request ->
            when {
                request.url.endsWith("/v1/auth") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(AuthenticateResponse("tok")))
                request.url.endsWith("/v1/api-keys") ->
                    HttpResponse(200, jsonMapper.writeValueAsString(SearchApiKeyResponse()))
                else -> HttpResponse(404, "")
            }
        }

        val (code, out, err) = run(
            arrayOf("key", "list", "--tenant", "1", "--email", "a@example.com"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to sentinel),
            transport = transport,
            passwords = PasswordReader { "p@ss" },
        )

        assertEquals(0, code)
        assertFalse(out.contains(sentinel))
        assertFalse(err.contains(sentinel))
    }

    @Test
    fun `whoami - a bad configuration is one line`() {
        val (code, out, err) = run(arrayOf("whoami"), environment = emptyMap())

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL\n", err)
    }

    @Test
    fun `whoami - a malformed key is one line and its value is not echoed`() {
        val (code, out, err) = run(
            arrayOf("whoami"),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "secret-thing"),
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: invalid NDOPIFY_API_KEY: expected ndk_<tenant>.<secret>\n", err)
    }

    @Test
    fun `whoami - an unknown option is one line`() {
        val (code, out, err) = run(arrayOf("whoami", "--nope"))

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: unknown option: --nope\n", err)
    }

    @Test
    fun `whoami - an unknown server code is named`() {
        val transport = FakeTransport {
            HttpResponse(400, """{"error":{"code":"${ErrorCode.API_KEY_SCOPE_INVALID}"}}""")
        }

        val (code, out, err) = run(
            arrayOf("whoami"),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = transport,
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: the server refused the request: ${ErrorCode.API_KEY_SCOPE_INVALID}\n", err)
    }

    @Test
    fun `whoami - a non-JSON server error is a status line`() {
        val transport = FakeTransport { HttpResponse(500, "boom") }

        val (code, out, err) = run(
            arrayOf("whoami"),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = transport,
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: the server refused the request: HTTP 500\n", err)
    }

    @Test
    fun `whoami - an unreachable server is one plain line`() {
        val transport = FakeTransport {
            throw UnreachableException("https://api.example.com", java.io.IOException("connection refused"))
        }

        val (code, out, err) = run(
            arrayOf("whoami"),
            mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = transport,
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: could not reach https://api.example.com: connection refused\n", err)
    }

    @Test
    fun `run - --pretty with another argument is an unknown option`() {
        val (code, out, err) = run(args = arrayOf("--pretty", "x"))

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: unknown option: --pretty x\n", err)
    }

    // ---- search / get ----

    @Test
    fun `search - exchanges the key and prints the API JSON`() {
        val secret = "ndk_1.${"A".repeat(43)}"
        val body = """{"mandates":[{"id":1,"status":"APPROVED"}]}"""
        val (code, out, err) = run(
            args = arrayOf("search", "mandates", "--status", "APPROVED", "--limit", "5"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to secret),
            transport = FakeTransport { request ->
                if (request.url.endsWith("/v1/api-keys/exchange")) {
                    HttpResponse(200, """{"accessToken":"tok"}""")
                } else {
                    HttpResponse(200, body)
                }
            },
        )

        assertEquals(0, code)
        assertEquals(body + "\n", out)
        assertEquals("", err)
        assertFalse(out.contains(secret))
        assertFalse(err.contains(secret))
    }

    @Test
    fun `get - --pretty indents the same body`() {
        val body = """{"mandate":{"id":42}}"""
        val (code, out, err) = run(
            args = arrayOf("get", "mandates", "42", "--pretty"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = FakeTransport { request ->
                if (request.url.endsWith("/v1/api-keys/exchange")) {
                    HttpResponse(200, """{"accessToken":"tok"}""")
                } else {
                    HttpResponse(200, body)
                }
            },
        )

        assertEquals(0, code)
        assertEquals("{\n  \"mandate\" : {\n    \"id\" : 42\n  }\n}\n", out)
        assertEquals("", err)
    }

    @Test
    fun `search - a refused read is one line and never the key`() {
        val secret = "ndk_1.${"A".repeat(43)}"
        val (code, out, err) = run(
            args = arrayOf("search", "mandates", "--limit", "5"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to secret),
            transport = FakeTransport { request ->
                if (request.url.endsWith("/exchange")) {
                    HttpResponse(200, """{"accessToken":"tok"}""")
                } else {
                    HttpResponse(403, """{"error":{"code":"API_KEY_READ_EXCLUDED"}}""")
                }
            },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: the server refused the request: API_KEY_READ_EXCLUDED\n", err)
        assertFalse(err.contains(secret))
    }

    @Test
    fun `get - not found names the entity and id`() {
        val (code, out, err) = run(
            args = arrayOf("get", "mandates", "42"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = FakeTransport { request ->
                if (request.url.endsWith("/exchange")) {
                    HttpResponse(200, """{"accessToken":"tok"}""")
                } else {
                    HttpResponse(404, """{"error":{"code":"${ErrorCode.MANDATE_NOT_FOUND}"}}""")
                }
            },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: not found: mandates 42\n", err)
    }

    @Test
    fun `search - a bad configuration is one line`() {
        val (code, out, err) = run(args = arrayOf("search", "mandates", "--limit", "5"), environment = emptyMap())

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL\n", err)
    }

    @Test
    fun `search - a missing key is one line`() {
        val (code, out, err) = run(
            args = arrayOf("search", "mandates", "--limit", "5"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl),
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals(
            "ndopify: missing NDOPIFY_API_KEY: set it to the key printed by 'ndopify key mint'\n",
            err,
        )
    }

    @Test
    fun `search - a non-JSON body with --pretty is one line`() {
        val (code, out, err) = run(
            args = arrayOf("search", "mandates", "--limit", "5", "--pretty"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = FakeTransport { request ->
                if (request.url.endsWith("/exchange")) {
                    HttpResponse(200, """{"accessToken":"tok"}""")
                } else {
                    HttpResponse(200, "not json")
                }
            },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: the server returned a body that is not JSON\n", err)
    }

    @Test
    fun `search - an unreachable server is one plain line`() {
        val (code, out, err) = run(
            args = arrayOf("search", "mandates", "--limit", "5"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = FakeTransport {
                throw UnreachableException(serverUrl, java.io.IOException("connection refused"))
            },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: could not reach $serverUrl: connection refused\n", err)
    }

    @Test
    fun `search - a bad page is one line and makes no call`() {
        var called = false
        val (code, out, err) = run(
            args = arrayOf("search", "mandates", "--limit", "0"),
            environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to "ndk_1.${"A".repeat(43)}"),
            transport = FakeTransport {
                called = true
                HttpResponse(500, "")
            },
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: invalid --limit: 0\n", err)
        assertFalse(called)
    }

    // ---- skill ----

    @Test
    fun `skill install - detection writes the skill and prints the installed path`() {
        val home = Files.createTempDirectory("ndopify-home")
        Files.createDirectories(home.resolve(".claude/skills"))
        val path = home.resolve(".claude/skills/ndopify/SKILL.md").toAbsolutePath()

        val (code, out, err) = run(args = arrayOf("skill", "install"), environment = emptyMap(), home = home)

        assertEquals(0, code)
        assertEquals("""{"installed":["$path"]}""" + "\n", out)
        assertEquals("", err)
        assertEquals(Skill.text(), Files.readString(path))
    }

    @Test
    fun `skill install - --dir creates the root and --pretty prints one line per path`() {
        val home = Files.createTempDirectory("ndopify-home")
        val root = home.resolve("agent/skills")
        val path = root.resolve("ndopify/SKILL.md").toAbsolutePath()

        val (code, out, err) = run(
            args = arrayOf("skill", "install", "--dir", root.toString(), "--pretty"),
            environment = emptyMap(),
            home = home,
        )

        assertEquals(0, code)
        assertEquals("installed: $path\n", out)
        assertEquals("", err)
        assertEquals(Skill.text(), Files.readString(path))
    }

    @Test
    fun `skill install - no harness is one line naming --dir`() {
        val home = Files.createTempDirectory("ndopify-home")
        val secret = "ndk_1.${"A".repeat(43)}"

        val (code, out, err) = run(
            args = arrayOf("skill", "install"),
            environment = mapOf("NDOPIFY_API_KEY" to secret),
            home = home,
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: no coding agent found: pass --dir <skills directory>\n", err)
        assertFalse(err.contains(secret))
    }

    @Test
    fun `skill install - usage errors are one line on stderr`() {
        val home = Files.createTempDirectory("ndopify-home")
        val cases = listOf(
            arrayOf("skill") to "missing command: skill install",
            arrayOf("skill", "remove") to "unknown command: skill remove",
            arrayOf("skill", "install", "--dir") to "missing --dir: the harness skills directory",
            arrayOf("skill", "install", "--nope") to "unknown option: --nope",
            arrayOf("skill", "install", "--dir", "a", "--dir", "b") to "duplicate option: --dir",
            arrayOf("skill", "install", "--pretty", "--pretty") to "duplicate option: --pretty",
        )

        cases.forEach { (args, message) ->
            val (code, out, err) = run(args = args, environment = emptyMap(), home = home)
            assertEquals(1, code, args.joinToString(" "))
            assertEquals("", out)
            assertEquals("ndopify: $message\n", err)
        }
    }

    @Test
    fun `skill install - a sentinel key never reaches the output`() {
        val home = Files.createTempDirectory("ndopify-home")
        Files.createDirectories(home.resolve(".claude/skills"))
        val secret = "ndk_1.${"A".repeat(43)}"

        val (code, out, err) = run(
            args = arrayOf("skill", "install", "--pretty"),
            environment = mapOf("NDOPIFY_API_KEY" to secret),
            home = home,
        )

        assertEquals(0, code)
        assertFalse(out.contains(secret))
        assertFalse(err.contains(secret))
    }

    @Test
    fun `skill install - an IO failure is one line and no stdout`() {
        val home = Files.createTempDirectory("ndopify-home")
        val blocked = Files.writeString(home.resolve("blocked"), "file")
        val secret = "ndk_1.${"A".repeat(43)}"

        val (code, out, err) = run(
            args = arrayOf("skill", "install", "--dir", blocked.toString()),
            environment = mapOf("NDOPIFY_API_KEY" to secret),
            home = home,
        )

        assertEquals(1, code)
        assertEquals("", out)
        assertTrue(err.startsWith("ndopify: could not install the skill in "))
        assertFalse(err.contains("Exception"))
        assertFalse(err.contains(secret))
    }

    // ---- help ----

    @Test
    fun `help - --help prints the top-level help on an unconfigured machine`() {
        val (code, out, err) = run(args = arrayOf("--help"), environment = emptyMap())

        assertEquals(0, code)
        assertTrue(out.startsWith("ndopify"))
        assertTrue(out.contains("ndopify search"))
        assertEquals("", err)
    }

    @Test
    fun `help - each command's --help prints its own help, never an error and never a prompt`() {
        val commands = listOf(
            arrayOf("whoami", "--help"),
            arrayOf("key", "mint", "--help"),
            arrayOf("key", "list", "--help"),
            arrayOf("key", "revoke", "--help"),
            arrayOf("search", "--help"),
            arrayOf("get", "--help"),
            arrayOf("skill", "install", "--help"),
            arrayOf("key", "--help"),
            arrayOf("skill", "--help"),
        )

        commands.forEach { args ->
            val (code, out, err) = run(
                args = args,
                environment = emptyMap(),
                passwords = PasswordReader { error("help must not prompt for a password") },
            )

            assertEquals(0, code, "exit code for ${args.toList()}")
            assertTrue(out.contains("Usage:"), "usage for ${args.toList()}")
            assertTrue(out.contains("Example:"), "example for ${args.toList()}")
            assertEquals("", err, "stderr for ${args.toList()}")
        }
    }

    @Test
    fun `help - --help wins over a usage error`() {
        listOf(
            arrayOf("search", "--help"),
            arrayOf("search", "mandates", "--help"),
            arrayOf("get", "--help"),
            arrayOf("key", "mint", "--help"),
            arrayOf("--pretty", "--help"),
        ).forEach { args ->
            val (code, out, err) = run(args = args, environment = emptyMap())

            assertEquals(0, code, "exit code for ${args.toList()}")
            assertTrue(out.contains("Usage:"), "usage for ${args.toList()}")
            assertEquals("", err, "stderr for ${args.toList()}")
        }
    }

    @Test
    fun `help - an unknown command with --help prints the top-level help`() {
        val (code, out, err) = run(args = arrayOf("bogus", "--help"), environment = emptyMap())

        assertEquals(0, code)
        assertTrue(out.contains("ndopify whoami"))
        assertEquals("", err)
    }

    @Test
    fun `help - never prints the key's value`() {
        val secret = "super-secret"
        listOf(arrayOf("--help"), arrayOf("search", "--help")).forEach { args ->
            val (code, out, err) = run(
                args = args,
                environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to secret),
            )

            assertEquals(0, code)
            assertFalse(out.contains(secret))
            assertEquals("", err)
        }
    }

    private fun whoAmI(): WhoAmIResponse = WhoAmIResponse(
        userId = 11,
        email = "admin@example.com",
        tenantId = 1,
        tenantName = "Ndopify",
        scope = "read-only",
        expiresAt = Date.from(Instant.parse("2027-03-06T10:00:00Z")),
    )
}
