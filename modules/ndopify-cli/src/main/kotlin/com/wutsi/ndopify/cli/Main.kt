package com.wutsi.ndopify.cli

import com.wutsi.ndopify.error.dto.ErrorCode
import java.io.PrintStream
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * Runs one CLI invocation: parses the command, dispatches the configuration check, `whoami`, the `key` commands, the
 * entity `search`/`get` reads and `skill install`, and maps the outcome to an exit code.
 *
 * Bare `ndopify` prints the JSON check; `--pretty` prints the three human lines; `whoami [--pretty]` proves the key's
 * identity; `key mint|list|revoke …` manages the signed-in admin's keys; `search` and `get` read one page or record
 * of a business entity; `skill install [--dir <path>] [--pretty]` writes the embedded agent skill, locally and without
 * reading the configuration. A configuration, usage or server error writes
 * exactly one `ndopify: …` line to the error stream, leaves the output stream empty, prints no stack trace, and
 * returns 1; a success returns 0 (SEC-5, AC-5).
 *
 * `--help` is decided first, before any configuration read, command parsing or password prompt: the tokens written
 * before it select the help, and an unrecognised prefix prints the top-level help. Help is local, prints on standard
 * output and returns 0 on a machine with no `NDOPIFY_SERVER_URL`.
 */
object Main {
    /** Runs the command and returns the process exit code: 0 on success, 1 on a configuration, usage or server error. */
    fun run(
        args: Array<String>,
        environment: Map<String, String>,
        out: PrintStream,
        err: PrintStream,
        version: String = Version.current(),
        transport: HttpTransport = JdkHttpTransport(),
        passwords: PasswordReader = TerminalPasswordReader,
        home: Path = Path.of(System.getProperty("user.home")),
    ): Int {
        val helpAt = args.indexOf("--help")
        if (helpAt >= 0) {
            out.println(Help.text(args.take(helpAt)))
            return 0
        }
        if (args.firstOrNull() == "skill") {
            return installSkill(args, environment, out, err, home)
        }
        return when (args.firstOrNull()) {
            null -> check(environment, out, err, version, pretty = false)
            "--pretty" -> if (args.size == 1) {
                check(environment, out, err, version, pretty = true)
            } else {
                unknown(args, err)
            }
            "whoami" -> whoami(args.drop(1).toTypedArray(), environment, out, err, transport)
            "key" -> KeyCommands.run(args.drop(1).toTypedArray(), environment, out, err, transport, passwords)
            "search", "get" -> read(args, environment, out, err, transport)
            else -> unknown(args, err)
        }
    }

    private fun check(
        environment: Map<String, String>,
        out: PrintStream,
        err: PrintStream,
        version: String,
        pretty: Boolean,
    ): Int = when (val result = ConfigReader.read(environment)) {
        is ConfigResult.Invalid -> {
            err.println("ndopify: ${result.message}")
            1
        }
        is ConfigResult.Valid -> {
            out.println(if (pretty) Check.pretty(result.config, version) else Check.json(result.config, version))
            0
        }
    }

    private fun whoami(
        args: Array<String>,
        environment: Map<String, String>,
        out: PrintStream,
        err: PrintStream,
        transport: HttpTransport,
    ): Int {
        val pretty = when {
            args.isEmpty() -> false
            args.contentEquals(arrayOf("--pretty")) -> true
            else -> {
                err.println("ndopify: unknown option: ${args.joinToString(" ")}")
                return 1
            }
        }
        val config = when (val result = ConfigReader.read(environment)) {
            is ConfigResult.Invalid -> {
                err.println("ndopify: ${result.message}")
                return 1
            }
            is ConfigResult.Valid -> result.config
        }
        val key = when (val result = KeyReader.read(environment)) {
            is KeyResult.Invalid -> {
                err.println("ndopify: ${result.message}")
                return 1
            }
            is KeyResult.Valid -> result.key
        }
        return try {
            val client = ApiClient(config.serverUrl, transport)
            val response = client.whoAmI(client.exchange(key.value, key.tenantId))
            out.println(if (pretty) WhoAmI.pretty(response) else WhoAmI.json(response))
            0
        } catch (ex: ApiCallException) {
            err.println("ndopify: ${CliErrors.message(ex)}")
            1
        } catch (ex: UnreachableException) {
            err.println("ndopify: ${CliErrors.unreachable(ex)}")
            1
        }
    }

    private fun read(
        args: Array<String>,
        environment: Map<String, String>,
        out: PrintStream,
        err: PrintStream,
        transport: HttpTransport,
    ): Int {
        val request = try {
            ReadParser.parse(args.toList())
        } catch (ex: CliException) {
            err.println("ndopify: ${ex.message}")
            return 1
        }
        val config = when (val result = ConfigReader.read(environment)) {
            is ConfigResult.Invalid -> {
                err.println("ndopify: ${result.message}")
                return 1
            }
            is ConfigResult.Valid -> result.config
        }
        val key = when (val result = KeyReader.read(environment)) {
            is KeyResult.Invalid -> {
                err.println("ndopify: ${result.message}")
                return 1
            }
            is KeyResult.Valid -> result.key
        }
        return try {
            val client = ApiClient(config.serverUrl, transport)
            val token = client.exchange(key.value, key.tenantId)
            val body = when (request) {
                is ReadRequest.Search ->
                    client.search(token, request.entity.path, request.filters, request.limit, request.offset)
                is ReadRequest.Get -> client.get(token, request.entity.path, request.id)
            }
            out.println(ReadViews.render(body, request.pretty))
            0
        } catch (ex: CliException) {
            err.println("ndopify: ${ex.message}")
            1
        } catch (ex: ApiCallException) {
            val message = if (request is ReadRequest.Get && ex.status == 404) {
                "not found: ${request.entity.name} ${request.id}"
            } else {
                CliErrors.message(ex)
            }
            err.println("ndopify: $message")
            1
        } catch (ex: UnreachableException) {
            err.println("ndopify: ${CliErrors.unreachable(ex)}")
            1
        }
    }

    private fun installSkill(
        args: Array<String>,
        environment: Map<String, String>,
        out: PrintStream,
        err: PrintStream,
        home: Path,
    ): Int = try {
        if (args.size < 2) {
            throw CliException("missing command: skill install")
        }
        if (args[1] != "install") {
            throw CliException("unknown command: ${args.joinToString(" ")}")
        }
        var pretty = false
        var dir: String? = null
        var index = 2
        while (index < args.size) {
            when (args[index]) {
                "--pretty" -> {
                    if (pretty) throw CliException("duplicate option: --pretty")
                    pretty = true
                }
                "--dir" -> {
                    if (dir != null) throw CliException("duplicate option: --dir")
                    dir = args.getOrNull(++index)?.takeIf { it.isNotBlank() }
                        ?: throw CliException("missing --dir: the harness skills directory")
                }
                else -> throw CliException("unknown option: ${args[index]}")
            }
            index++
        }
        val paths = SkillInstall.write(SkillInstall.roots(dir, home, environment), Skill.text())
        out.println(if (pretty) SkillInstall.pretty(paths) else SkillInstall.json(paths))
        0
    } catch (ex: CliException) {
        err.println("ndopify: ${ex.message}")
        1
    }

    private fun unknown(args: Array<String>, err: PrintStream): Int {
        err.println("ndopify: unknown option: ${args.joinToString(" ")}")
        return 1
    }
}

/** Maps a server refusal to the one plain line the CLI prints: the rule it names, never the key or a token. */
internal object CliErrors {
    fun message(ex: ApiCallException): String = when (ex.code) {
        ErrorCode.API_KEY_EXPIRED -> "the API key has expired"
        ErrorCode.API_KEY_REVOKED -> "the API key has been revoked"
        ErrorCode.API_KEY_INVALID -> "the API key is not valid for this server (check the environment)"
        ErrorCode.API_KEY_TENANT_MISMATCH -> "the API key belongs to another tenant"
        ErrorCode.API_KEY_USER_INVALID -> "the key's user is no longer a member of the tenant"
        ErrorCode.API_KEY_USER_NOT_ADMIN -> "the key's user is no longer an admin"
        ErrorCode.API_KEY_SESSION_REQUIRED -> "this command needs an API key"
        ErrorCode.AUTH_INVALID_CREDENTIALS -> "invalid email or password"
        else -> "the server refused the request: ${ex.code ?: "HTTP ${ex.status}"}"
    }

    fun unreachable(ex: UnreachableException): String =
        "could not reach ${ex.serverUrl}: ${ex.cause?.message ?: "unknown error"}"
}

/** The process entry point: exits only on failure, so a successful run lets the JVM exit normally with 0. */
fun main(args: Array<String>) {
    val code = Main.run(args, System.getenv(), System.out, System.err)
    if (code != 0) {
        exitProcess(code)
    }
}
