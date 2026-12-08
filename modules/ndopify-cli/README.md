# ndopify-cli

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-cli-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-cli-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-cli-jacoco.svg)

The operator's investigation CLI: a plain Kotlin/JVM application, with no Spring context and no database. This first
slice gives support and engineering a local configuration check they can trust before the key and the read-only
searches arrive; it makes no server call and reads no tenant data.

## Install

One command, with no clone and no build step:

```bash
curl -fsSL https://raw.githubusercontent.com/wutsi/ndopify-mono/main/modules/ndopify-cli/install.sh | sh
```

It downloads the `ndopify-cli-latest` prerelease (the latest build of `main`), installs the launcher to
`~/.local/bin/ndopify` and its jar to `~/.local/lib/ndopify/ndopify.jar`, and needs `curl`, `tar` and a Java 25+
runtime.
`~/.local/bin` must be on your `PATH`; the installer prints the line to add when it is not.

## Configuration

| Variable           | Required | Meaning                                                                  |
|--------------------|----------|--------------------------------------------------------------------------|
| `NDOPIFY_SERVER_URL` | yes    | The ndopify-server base URL: an absolute `http` or `https` URL with a host |
| `NDOPIFY_API_KEY`    | no     | The API key; unset or blank means not configured. Bare `ndopify` shows its presence; `whoami` exchanges it |

The key's value is never printed, logged or put in an error, except the mint's `apiKey`, which is shown once.

## Usage

```bash
export NDOPIFY_SERVER_URL=https://api.example.com
ndopify              # compact JSON on standard output
ndopify --pretty     # three human lines
```

A bad configuration writes exactly one `ndopify: …` line to standard error and exits 1. The data commands never
prompt, page, read standard input or write colour.

## Key commands

An operator mints a read-only key for one tenant after a one-time admin sign-in, lists its own keys, revokes one, and
proves a key with `whoami`. A key string is `ndk_<tenantId>.<secret>`; it is shown once by `key mint` and should live
in a secret manager, never in a shell history.

```bash
ndopify whoami                                   # userId, email, tenant, scope, expiry of NDOPIFY_API_KEY
ndopify whoami --pretty                          # four human lines
ndopify key mint --tenant 1 --email admin@example.com --label laptop
ndopify key list   --tenant ndopify.com          # a domain resolves through GET /v1/tenants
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

## Output

Default JSON, one object with these keys in this order:

```json
{"version":"1.0.0","serverUrl":"https://api.example.com","apiKeyConfigured":false}
```

`--pretty` prints:

```text
ndopify 1.0.0
server: https://api.example.com
api key: not configured
```

## Build & test

Contributors only; the install command above needs neither:

```bash
cd modules/ndopify-cli
mvn -s ../../settings.xml verify   # ktlint, tests, coverage gate
mvn -s ../../settings.xml package  # writes target/ndopify.jar and bin/ndopify beside it
```
