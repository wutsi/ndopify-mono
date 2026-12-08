# ndopify-cli

The operator's read-only investigation CLI (`com.wutsi.ndopify.cli`): a plain Kotlin/JVM application, packaged as an
executable jar and installed with one command. It has no Spring context and no database, and it never depends on
`ndopify-server` at build time.

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 16,000 B, enforced by `.github/tools/check_agents.py` (`DOC-7`).

## Rules

- **Configuration:** comes from `NDOPIFY_SERVER_URL` (required; an absolute `http`/`https` URL with a host) and
  `NDOPIFY_API_KEY` (optional; unset or blank means not configured) only. Never a config file, a command-line value or
  a default that hides a missing server URL.
- **The key:** read by bare `ndopify` only to decide presence, and by `whoami` only to exchange it. Never print, log or
  put its value in an error; the configuration object carries a boolean and the tests assert a sentinel never reaches
  the output. The mint's `apiKey` is the one exception: it is printed once, by `key mint` (`SEC-4`, `TRUST-5`).
- **Streams and exit codes:** standard output carries the command's data, standard error exactly one `ndopify: …`
  line on failure, no stack trace; exit 0 on success and 1 on a configuration, usage or server error. The data
  commands never prompt, page, read stdin or use colour; only `key mint|list|revoke` read the admin password (a hidden
  terminal prompt, or one piped line), never a flag, and never log it.
- **The tenant:** `--tenant` is a numeric id, or a domain name resolved case-insensitively through the public
  `GET /v1/tenants`; an unknown or ambiguous value stops the CLI.
- **HTTP:** every call sets an explicit connect timeout (10 s) and request timeout (30 s); an unreachable server is one
  plain line, never a stack trace.
- **The JSON contract:** the default output is compact JSON on standard output; scripts depend on it, so a change is
  additive or announced (`API-1`). The object's fields and their order are pinned by the renderer's KDoc and tests.
- **The read commands:** `search` and `get` read `NDOPIFY_API_KEY`, exchange it once, and GET only; they never write.
  `Entity.kt` is the single registry of entity names, paths and filter names — the README table mirrors it — and an
  unknown filter is refused before the call (`SEC-1`). `--limit` is required and 1..100; `--offset` defaults to 0. The
  default output is the API's JSON verbatim; `--pretty` indents the same values.
- **The one-line install:** the README's *Install* section is one `curl … | sh` command. `install.sh` reads the
  `ndopify-cli-latest` release's `ndopify-cli.tar.gz`, installs under `${NDOPIFY_PREFIX:-$HOME/.local}`, and never
  edits a shell profile. Keep `install.sh`, the main workflow's archive name and the README command in sync.
- **The agent skill:** `skill install` writes the embedded `src/main/resources/skills/ndopify/SKILL.md`; a change to a
  command, its flags or its entity names updates that file, the `--help` text and the README in the same change. The
  skill is English and states the read-only, one-tenant, no-bulk-extraction and no-key rules.
- **Layout:** `ConfigReader` validates the environment into `CliConfig`; `Check` renders it; `Main.run` dispatches the
  configuration check, `whoami`, the entity `search`/`get` reads, `KeyCommands` and `skill install`, and maps the
  outcome to an exit code; the top-level `main` only exits on failure. `Version` reads the jar manifest and reports
  `dev` on a classpath run.

## Build

`mvn -s ../../settings.xml verify` is the gate (ktlint, `kotlin.test` tests, JaCoCo). `mvn package` writes
`target/ndopify.jar` (shaded, `Main-Class: com.wutsi.ndopify.cli.MainKt`), which `bin/ndopify` runs.
