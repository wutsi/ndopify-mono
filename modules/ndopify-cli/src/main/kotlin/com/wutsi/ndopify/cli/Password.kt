package com.wutsi.ndopify.cli

/**
 * The admin password for a `key` command: a hidden prompt on a terminal, or one line read from standard input when
 * piped. Never a flag, never echoed, stored or logged; null when nothing was entered.
 */
fun interface PasswordReader {
    fun read(): String?
}

/** The real reader: `System.console()` when a terminal is attached, one line of standard input otherwise. */
object TerminalPasswordReader : PasswordReader {
    override fun read(): String? {
        val console = System.console()
        val value = if (console != null) {
            console.readPassword("admin password: ")?.concatToString()
        } else {
            System.`in`.bufferedReader().readLine()
        }
        return value?.trim()?.takeIf { it.isNotEmpty() }
    }
}
