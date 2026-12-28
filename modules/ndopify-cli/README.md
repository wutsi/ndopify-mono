# ndopify-cli

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-cli-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-cli-jacoco.svg)

The operator's investigation CLI: a plain Kotlin/JVM application, with no Spring context and no database. It checks its
configuration, mints and manages a read-only key, proves it with `whoami`, and searches or reads every business entity
through the API's own filters and pages.

## Install

One command, with no clone and no build step:

```bash
curl -fsSL https://raw.githubusercontent.com/wutsi/ndopify-mono/main/modules/ndopify-cli/install.sh | sh
```

It downloads the `ndopify-cli-latest` prerelease (the latest build of `main`), installs the launcher to
`~/.local/bin/ndopify` and its jar to `~/.local/lib/ndopify/ndopify.jar`, and needs `curl`, `tar` and a Java 25+
runtime.
`~/.local/bin` must be on your `PATH`; the installer names the directory to add when it is not. Set `NDOPIFY_PREFIX` on
the `sh` side of the pipe to install under another directory than `~/.local`.

## Configuration

| Variable           | Required | Meaning                                                                  |
|--------------------|----------|--------------------------------------------------------------------------|
| `NDOPIFY_SERVER_URL` | yes    | The ndopify-server base URL: an absolute `http` or `https` URL with a host |
| `NDOPIFY_API_KEY`    | no     | The API key; unset or blank means not configured. Bare `ndopify` shows its presence; `whoami`, `search` and `get` exchange it |

The key's value is never printed, logged or put in an error, except the mint's `apiKey`, which is shown once.

## Usage

```bash
export NDOPIFY_SERVER_URL=https://api.example.com
ndopify              # compact JSON on standard output
ndopify --pretty     # three human lines
ndopify --help        # the commands, the global options and the environment
ndopify search --help # one command's usage, options and an example
```

`ndopify --help` and `ndopify <command> --help` print the command reference to standard output and exit 0; they
need no configuration and no API key.

A bad configuration writes exactly one `ndopify: …` line to standard error and exits 1. The data commands never
prompt, page, read standard input or write colour.

## Key commands

An operator mints a read-only key for one tenant after a one-time admin sign-in, lists its own keys, revokes one, and
proves a key with `whoami`. A key string is `ndk_<tenantId>.<secret>`; it is shown once by `key mint` and should live
in a secret manager, never in a shell history. It expires 90 days after it is minted.

```bash
ndopify whoami                                   # userId, email, tenant, scope, expiry of NDOPIFY_API_KEY
ndopify whoami --pretty                          # four human lines
ndopify key mint --tenant 1 --email admin@example.com --label laptop
ndopify key list --tenant ndopify.com --email admin@example.com   # a domain resolves through GET /v1/tenants
ndopify key revoke 4 --tenant 1 --email admin@example.com
```

`key mint|list|revoke` sign in once with the admin's e-mail and a password: a hidden terminal prompt, or one line
piped on standard input. There is no `--password` flag, and the password is never echoed, stored or logged.
`whoami` never asks for a password.

`--tenant` accepts a numeric id or a domain name; `--pretty` applies to every command. The default output is one
compact JSON object:

- `whoami`: `{"userId":…,"email":…,"tenantId":…,"tenantName":…,"scope":"read-only","expiresAt":…}`
- mint: `{"key":{…},"apiKey":"ndk_<tenantId>.<secret>"}` — the only place a secret is printed
- list: `{"apiKeys":[…]}`, each key with `id`, `label`, `tenantId`, `tenantName`, `scope`, `state`
  (`ACTIVE`, `EXPIRED`, `REVOKED`), `expiresAt`, `createdAt`, and `revokedAt` when revoked
- revoke: the revoked key object

Dates are the API's epoch milliseconds; `--pretty` prints ISO-8601 UTC instants without colour. A refused key or a
failed call writes one `ndopify: …` line to standard error and exits 1; standard output stays empty.

## Search and read

```bash
ndopify search mandates --status APPROVED --limit 20 --offset 0
ndopify search listings --city-id 2370201 --status PUBLISHED --limit 10
ndopify get mandates 42
ndopify get contracts c-1 --pretty
```

`--limit` is required (1..100); `--offset` defaults to 0. A filter flag is the API's kebab-case query parameter; a list
filter repeats (`--id 1 --id 2`). The default output is the API's JSON verbatim; `--pretty` indents the same values.

| Entity | `search` filters | `get` |
|---|---|---|
| agents | id, party-id, city-id, neighborhood-id, mobile-money-number, kyc-status | yes |
| parties | id, email | no |
| customers | id, party-id | yes |
| users | — | yes |
| mandates | id, agent-id, customer-id, city-id, neighborhood-id, mandate-type, listing-type, status, offered-to | yes |
| assignments | id, agent-id, mandate-id, status | yes |
| listings | id, mandate-id, agent-id, property-category, listing-type, property-type, status, city-id, neighborhood-id, furniture-type, min-price, max-price, available-from, rooms | yes |
| matches | mandate-id, listing-id, status | yes |
| visits | mandate-id, match-id, listing-id, agent-id, customer-id, status, scheduled-from, scheduled-to | yes |
| offers | mandate-id, listing-mandate-id | yes |
| contracts | id, status, party-id, contract-party-id | yes |

`search matches` needs a `--mandate-id` or a `--listing-id`, and returns only `ACTIVE` matches without `--status`;
`search offers` needs exactly one of `--mandate-id` and `--listing-mandate-id`. The server refuses the others with
`HTTP_MISSING_PARAMETER`.

The read-only key reaches no KYC case, identification, payment method or mandate document: those reads are refused. A
contract comes back without its document URLs and its parties' signing IP and user agent. Every read is logged without
its content.

## Output

Default JSON, one object with these keys in this order:

```json
{"version":"1.0.0-SNAPSHOT","serverUrl":"https://api.example.com","apiKeyConfigured":false}
```

`--pretty` prints:

```text
ndopify 1.0.0-SNAPSHOT
server: https://api.example.com
api key: not configured
```

## Agent skill

`ndopify skill install` writes the CLI's `SKILL.md` into the coding-agent skill roots it finds:

- `~/.claude/skills` (Claude Code)
- `${XDG_CONFIG_HOME:-$HOME/.config}/opencode/skills` (OpenCode)

Each existing root gets `<root>/ndopify/SKILL.md`; an existing file is replaced, because the skill is a generated
artifact owned by the CLI. `--dir <skills-directory>` installs under that root only, creating it when needed, and skips
detection. When no root is found, the command writes one `ndopify: …` line to standard error naming `--dir` and exits 1.

```bash
ndopify skill install
ndopify skill install --pretty
ndopify skill install --dir ~/.config/other-agent/skills
```

The default output is `{"installed":["<absolute path>", …]}`; `--pretty` prints `installed: <path>` per path. The
command is local: it needs no `NDOPIFY_SERVER_URL` and makes no network call. The skill teaches an agent the read-only
commands and the safety rules, and never reads or prints the key.

## Build & test

Contributors only; the install command above needs neither:

```bash
cd modules/ndopify-cli
mvn -s ../../settings.xml verify   # ktlint, tests, coverage gate
mvn -s ../../settings.xml package  # writes target/ndopify.jar, which bin/ndopify runs
```
