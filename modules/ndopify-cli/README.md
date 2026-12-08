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
| `NDOPIFY_API_KEY`    | no     | The API key; unset or blank means not configured. Only its presence is shown |

The key's value is never printed, logged or put in an error.

## Usage

```bash
export NDOPIFY_SERVER_URL=https://api.example.com
ndopify              # compact JSON on standard output
ndopify --pretty     # three human lines
```

A bad configuration writes exactly one `ndopify: …` line to standard error and exits 1. The CLI never prompts, pages,
reads standard input or writes colour.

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
