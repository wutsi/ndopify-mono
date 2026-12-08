package com.wutsi.ndopify.cli

/**
 * Renders the CLI's help: the top-level command reference, the `key` and `skill` family helps, and one help per leaf
 * command.
 *
 * The entity and filter reference is rendered from [Entities.ALL], the single registry of entity names and filters, so
 * the help cannot drift from the code. [Main.run] calls [text] before it reads the configuration, dispatches a
 * command or prompts for a password: help is local, prints on standard output and exits 0 on an unconfigured machine.
 * Every renderer returns text with no trailing newline; the caller's `println` adds the one newline.
 */
object Help {
    /**
     * The help selected by the tokens written before `--help`: a known command prefix picks its help, an empty prefix
     * or `--pretty` the top-level help, and an unrecognised prefix falls back to the top-level help too.
     */
    fun text(prefix: List<String>): String = when (prefix.firstOrNull()) {
        null, "--pretty" -> top()
        "whoami" -> whoami()
        "key" -> when (prefix.getOrNull(1)) {
            "mint" -> keyMint()
            "list" -> keyList()
            "revoke" -> keyRevoke()
            else -> key()
        }
        "search" -> search()
        "get" -> get()
        "skill" -> if (prefix.getOrNull(1) == "install") skillInstall() else skill()
        else -> top()
    }

    /** The command inventory, the global options and the environment variables. */
    fun top(): String = buildString {
        appendLine("ndopify — the read-only investigation CLI for the ndopify API")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify [--pretty]                     check the configuration")
        appendLine("  ndopify whoami [--pretty]              show the API key's user, tenant, scope and expiry")
        appendLine("  ndopify key mint …                     mint a read-only API key")
        appendLine("  ndopify key list …                     list the signed-in admin's API keys")
        appendLine("  ndopify key revoke …                   revoke one API key")
        appendLine("  ndopify search <entity> …              search one page of a business entity")
        appendLine("  ndopify get <entity> <id> …            read one record")
        appendLine("  ndopify skill install …                install the embedded agent skill")
        appendLine("  ndopify --help                         show this help")
        appendLine()
        appendLine("Global options:")
        appendLine("  --help    show the CLI's or a command's help; needs no configuration")
        appendLine("  --pretty  the human output form; the default is compact JSON")
        appendLine()
        appendLine("Environment:")
        appendLine("  NDOPIFY_SERVER_URL  required by every command except help and skill install")
        appendLine("  NDOPIFY_API_KEY     optional; whoami proves it, search and get read with it")
        appendLine()
        append("Run `ndopify <command> --help` for a command's usage, options and an example.")
    }

    /** `whoami`: prove the key's identity. */
    fun whoami(): String = buildString {
        appendLine("ndopify whoami — prove the API key's identity")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify whoami [--pretty]")
        appendLine()
        appendLine("Options:")
        appendLine("  --pretty  print four human lines instead of one JSON object")
        appendLine()
        appendLine("Example:")
        appendLine("  ndopify whoami --pretty")
        appendLine()
        append("Requires NDOPIFY_SERVER_URL and NDOPIFY_API_KEY.")
    }

    /** The `key` family: its three subcommands. */
    fun key(): String = buildString {
        appendLine("ndopify key — mint, list or revoke the signed-in admin's API keys")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify key mint --tenant <id|domain> --email <admin> --label <name> [--pretty]")
        appendLine("  ndopify key list --tenant <id|domain> --email <admin> [--pretty]")
        appendLine("  ndopify key revoke <key-id> --tenant <id|domain> --email <admin> [--pretty]")
        appendLine()
        appendLine("Each command signs in once with the admin's e-mail and a password read from the terminal, or one piped line.")
        appendLine()
        appendLine("Example:")
        appendLine("  ndopify key list --tenant ndopify.com --email admin@example.com")
        appendLine()
        append("Run `ndopify key <command> --help` for a command's options and an example.")
    }

    /** `key mint`: mint a read-only key for one tenant. */
    fun keyMint(): String = buildString {
        appendLine("ndopify key mint — mint a read-only API key for one tenant")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify key mint --tenant <id|domain> --email <admin> --label <name> [--pretty]")
        appendLine()
        appendLine("Options:")
        appendLine("  --tenant <id|domain>  the tenant id, or a domain resolved through GET /v1/tenants")
        appendLine("  --email <address>     the admin signing in")
        appendLine("  --label <name>        the key's label")
        appendLine("  --pretty              print five key lines plus the apiKey, which is printed once either way")
        appendLine()
        appendLine("Example:")
        append("  ndopify key mint --tenant 1 --email admin@example.com --label laptop")
    }

    /** `key list`: list the signed-in admin's keys. */
    fun keyList(): String = buildString {
        appendLine("ndopify key list — list the signed-in admin's API keys")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify key list --tenant <id|domain> --email <admin> [--pretty]")
        appendLine()
        appendLine("Options:")
        appendLine("  --tenant <id|domain>  the tenant id, or a domain resolved through GET /v1/tenants")
        appendLine("  --email <address>     the admin signing in")
        appendLine("  --pretty              print one line per key instead of one JSON object")
        appendLine()
        appendLine("Example:")
        append("  ndopify key list --tenant ndopify.com --email admin@example.com")
    }

    /** `key revoke`: revoke one key of the signed-in admin. */
    fun keyRevoke(): String = buildString {
        appendLine("ndopify key revoke — revoke one API key of the signed-in admin")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify key revoke <key-id> --tenant <id|domain> --email <admin> [--pretty]")
        appendLine()
        appendLine("Options:")
        appendLine("  <key-id>              the key's numeric id, from `ndopify key list`")
        appendLine("  --tenant <id|domain>  the tenant id, or a domain resolved through GET /v1/tenants")
        appendLine("  --email <address>     the admin signing in")
        appendLine("  --pretty              print two human lines instead of one JSON object")
        appendLine()
        appendLine("Example:")
        append("  ndopify key revoke 4 --tenant 1 --email admin@example.com")
    }

    /** `search`: the entity and filter grammar, rendered from [Entities.ALL]. */
    fun search(): String = buildString {
        appendLine("ndopify search — search one page of a business entity")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify search <entity> --limit <n> [--offset <n>] [--<filter> <value>]… [--pretty]")
        appendLine()
        appendLine("Options:")
        appendLine("  --limit <n>         required; 1..${Entities.MAX_LIMIT}")
        appendLine("  --offset <n>        the page's offset; defaults to 0")
        appendLine("  --<filter> <value>  one of the filters below; a filter marked * repeats (--id 1 --id 2)")
        appendLine("  --pretty            indent the same JSON by two spaces")
        appendLine()
        appendLine("Entities and their search filters (a * filter repeats):")
        Entities.ALL.filter { it.searchable }.forEach { entity ->
            appendLine(
                "  " + entity.name.padEnd(14) + entity.filters.joinToString(" ") { filter ->
                    "--${filter.name}" + if (filter.repeatable) "*" else ""
                },
            )
        }
        appendLine()
        appendLine("Example:")
        append("  ndopify search mandates --status APPROVED --limit 20")
    }

    /** `get`: the entities readable by id, and the ones that are not, rendered from [Entities.ALL]. */
    fun get(): String = buildString {
        appendLine("ndopify get — read one business record by id")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify get <entity> <id> [--pretty]")
        appendLine()
        appendLine("Options:")
        appendLine("  <entity>  one of the entities below")
        appendLine("  <id>      the record's id; numeric, except a contract's string id")
        appendLine("  --pretty  indent the same JSON by two spaces")
        appendLine()
        appendLine("Entities readable by id:")
        appendLine("  " + Entities.ALL.filter { it.gettable }.joinToString(", ") { it.name })
        appendLine()
        appendLine(
            Entities.ALL.filterNot { it.gettable }.joinToString(", ") { it.name } +
                " cannot be read by id; use search.",
        )
        appendLine()
        appendLine("Example:")
        append("  ndopify get mandates 42 --pretty")
    }

    /** The `skill` family: its one subcommand. */
    fun skill(): String = buildString {
        appendLine("ndopify skill — install the CLI's embedded agent skill locally")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify skill install [--dir <skills-directory>] [--pretty]")
        appendLine()
        appendLine("The skill is written for a coding agent; the command is local and needs no configuration.")
        appendLine()
        appendLine("Example:")
        appendLine("  ndopify skill install")
        appendLine()
        append("Run `ndopify skill install --help` for its options and an example.")
    }

    /** `skill install`: write the embedded skill into the coding-agent skill roots. */
    fun skillInstall(): String = buildString {
        appendLine("ndopify skill install — write the embedded agent skill into the coding-agent skill roots")
        appendLine()
        appendLine("Usage:")
        appendLine("  ndopify skill install [--dir <skills-directory>] [--pretty]")
        appendLine()
        appendLine("Options:")
        appendLine("  --dir <skills-directory>  install under this skills root only, creating it; without it every existing")
        appendLine("                            ~/.claude/skills and \${XDG_CONFIG_HOME:-\$HOME/.config}/opencode/skills is used")
        appendLine("  --pretty                  print one `installed: <path>` line per written path")
        appendLine()
        appendLine("Local: reads no configuration and makes no network call.")
        appendLine()
        appendLine("Example:")
        append("  ndopify skill install --dir ~/.config/other-agent/skills")
    }
}
