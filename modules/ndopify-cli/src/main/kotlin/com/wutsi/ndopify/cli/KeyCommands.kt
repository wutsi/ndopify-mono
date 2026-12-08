package com.wutsi.ndopify.cli

import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import java.io.PrintStream

/**
 * The `key mint|list|revoke` commands. Each one signs in once with the admin's e-mail and a password read from the
 * terminal (or one piped line), then acts on the signed-in admin's own keys. The password never leaves the sign-in
 * call; the key's plaintext appears only in the mint's output. Failures are exactly one `ndopify: …` line and exit 1;
 * no command reads `NDOPIFY_API_KEY`.
 */
object KeyCommands {
    private val COMMANDS = setOf("mint", "list", "revoke")

    fun run(
        args: Array<String>,
        environment: Map<String, String>,
        out: PrintStream,
        err: PrintStream,
        transport: HttpTransport,
        passwords: PasswordReader,
    ): Int {
        return try {
            execute(args, environment, out, transport, passwords)
            0
        } catch (ex: CliException) {
            err.println("ndopify: ${ex.message}")
            1
        } catch (ex: ApiCallException) {
            err.println("ndopify: ${CliErrors.message(ex)}")
            1
        } catch (ex: UnreachableException) {
            err.println("ndopify: ${CliErrors.unreachable(ex)}")
            1
        }
    }

    private fun execute(
        args: Array<String>,
        environment: Map<String, String>,
        out: PrintStream,
        transport: HttpTransport,
        passwords: PasswordReader,
    ) {
        val command = args.firstOrNull()
            ?: throw CliException("missing command: mint, list or revoke")
        if (command !in COMMANDS) {
            throw CliException("unknown command: $command")
        }
        val flags = parseFlags(args.drop(1), command)
        val tenant = flags.tenant ?: throw CliException("missing --tenant: the tenant id or domain name")
        val email = flags.email ?: throw CliException("missing --email: the admin e-mail")
        if (command == "mint" && flags.label == null) {
            throw CliException("missing --label: a name for the key")
        }
        if (command == "revoke" && flags.id == null) {
            throw CliException("missing key id: the key's numeric id")
        }

        val config = when (val result = ConfigReader.read(environment)) {
            is ConfigResult.Invalid -> throw CliException(result.message)
            is ConfigResult.Valid -> result.config
        }
        val client = ApiClient(config.serverUrl, transport)
        val tenantId = TenantResolver(client).resolve(tenant)
        val password = passwords.read()
            ?: throw CliException("missing admin password: enter it at the prompt or pipe it on standard input")
        val token = client.signIn(tenantId, email, password)

        when (command) {
            "mint" -> {
                val response = client.mint(token, flags.label!!)
                out.println(if (flags.pretty) mintPretty(response) else jsonMapper.writeValueAsString(response))
            }
            "list" -> {
                val response = client.keys(token)
                out.println(if (flags.pretty) listPretty(response) else jsonMapper.writeValueAsString(response))
            }
            "revoke" -> {
                val response = client.revoke(token, flags.id!!)
                out.println(if (flags.pretty) revokePretty(response) else jsonMapper.writeValueAsString(response))
            }
        }
    }

    private class Flags(
        val tenant: String?,
        val email: String?,
        val label: String?,
        val id: Long?,
        val pretty: Boolean,
    )

    private fun parseFlags(tokens: List<String>, command: String): Flags {
        var tenant: String? = null
        var email: String? = null
        var label: String? = null
        var positional: String? = null
        var pretty = false
        var i = 0
        while (i < tokens.size) {
            when (tokens[i]) {
                "--tenant" -> {
                    if (tenant != null) throw CliException("duplicate option: --tenant")
                    tenant = valueAfter(tokens, i, "--tenant")
                    i += 2
                }
                "--email" -> {
                    if (email != null) throw CliException("duplicate option: --email")
                    email = valueAfter(tokens, i, "--email")
                    i += 2
                }
                "--label" -> {
                    if (label != null) throw CliException("duplicate option: --label")
                    label = valueAfter(tokens, i, "--label")
                    i += 2
                }
                "--pretty" -> {
                    pretty = true
                    i += 1
                }
                else -> {
                    if (!tokens[i].startsWith("--") && positional == null) {
                        positional = tokens[i]
                        i += 1
                    } else {
                        throw CliException("unknown option: ${tokens.drop(i).joinToString(" ")}")
                    }
                }
            }
        }

        if (command != "revoke" && positional != null) {
            throw CliException("unknown option: $positional")
        }
        val id = positional?.let {
            it.toLongOrNull() ?: throw CliException("invalid key id: $it")
        }
        return Flags(tenant, email, label, id, pretty)
    }

    private fun valueAfter(tokens: List<String>, index: Int, flag: String): String =
        tokens.getOrNull(index + 1) ?: throw CliException("missing value for $flag")

    fun mintPretty(response: CreateApiKeyResponse): String = buildString {
        appendLine("key #${response.key.id} ${response.key.label}")
        appendLine("tenant: ${response.key.tenantName} (${response.key.tenantId})")
        appendLine("scope: ${response.key.scope}")
        appendLine("state: ${response.key.state.name.lowercase()}")
        appendLine("expires: ${WhoAmI.iso(response.key.expiresAt.toInstant())}")
        append("api key: ${response.apiKey}")
    }

    fun listPretty(response: SearchApiKeyResponse): String {
        if (response.apiKeys.isEmpty()) {
            return "no keys"
        }
        return response.apiKeys.joinToString("\n") { key ->
            "#${key.id} ${key.label} \u00B7 ${key.state.name.lowercase()} \u00B7 " +
                "expires ${WhoAmI.iso(key.expiresAt.toInstant())}"
        }
    }

    fun revokePretty(response: ApiKey): String = buildString {
        appendLine("key #${response.id} ${response.label}")
        append("state: ${response.state.name.lowercase()}")
    }
}
