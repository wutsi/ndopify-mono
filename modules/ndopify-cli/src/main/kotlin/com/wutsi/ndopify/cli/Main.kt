package com.wutsi.ndopify.cli

import java.io.PrintStream
import kotlin.system.exitProcess

/**
 * Runs one CLI invocation: parses the flag, dispatches the configuration check and maps the outcome to an exit code.
 *
 * Bare `ndopify` prints the JSON check; `--pretty` prints the three human lines; anything else is a usage error. A
 * configuration or usage error writes exactly one `ndopify: …` line to the error stream, leaves the output stream
 * empty, prints no stack trace, and returns 1; a success returns 0 (SEC-5, AC-5).
 */
object Main {
    /** Runs the check and returns the process exit code: 0 on success, 1 on a configuration or usage error. */
    fun run(
        args: Array<String>,
        environment: Map<String, String>,
        out: PrintStream,
        err: PrintStream,
        version: String = Version.current(),
    ): Int {
        val pretty = when {
            args.isEmpty() -> false
            args.contentEquals(arrayOf("--pretty")) -> true
            else -> {
                err.println("ndopify: unknown option: ${args.joinToString(" ")}")
                return 1
            }
        }
        return when (val result = ConfigReader.read(environment)) {
            is ConfigResult.Invalid -> {
                err.println("ndopify: ${result.message}")
                1
            }
            is ConfigResult.Valid -> {
                out.println(if (pretty) Check.pretty(result.config, version) else Check.json(result.config, version))
                0
            }
        }
    }
}

/** The process entry point: exits only on failure, so a successful run lets the JVM exit normally with 0. */
fun main(args: Array<String>) {
    val code = Main.run(args, System.getenv(), System.out, System.err)
    if (code != 0) {
        exitProcess(code)
    }
}
