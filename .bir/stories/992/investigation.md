# server: TEST fails to start — duplicate Flyway migration version 65.0

Investigated: 2026-12-31, at 97cdd9a56d295aea899f1b322201d7f192d88f75
Result: root cause found

## Observed

Reported in: test

The TEST server (`ndopify-server-test`) cannot restart. The application fails at startup while creating the
`flywayInitializer` bean, with `org.flywaydb.core.api.FlywayException: Found more than one migration with version 65.0`.
Every restart fails the same way, so the server is down on TEST.

## Expected

The server starts and applies its migrations. A deploy of `main` to TEST must not break the server's startup.

## Reproduction

Where: TEST (`ndopify-server-test`), the commit of the last successful `deploy-test` run on `main` — the deployed jar
contains both `db/migration/common/V65_0__earned-commission.sql` and `db/migration/test/V65_0__qa-personas.sql`.

1. Merge `main` (which carries both files) and let it deploy to TEST.
2. The server boots; Flyway validates the migration set and the startup fails.

The failure is on every restart — it needs no interaction, so it cannot be "reproduced on demand" beyond observing the
startup. Read-only observation: the Heroku log is the failure.

## Root cause

Two migrations share Flyway version `65.0`:

- [`common/V65_0__earned-commission.sql`](https://github.com/wutsi/ndopify-mono/blob/97cdd9a56d295aea899f1b322201d7f192d88f75/modules/ndopify-server/src/main/resources/db/migration/common/V65_0__earned-commission.sql) — the Earned commission story (#941), merged 2026-12-31 (PR #986);
- [`test/V65_0__qa-personas.sql`](https://github.com/wutsi/ndopify-mono/blob/97cdd9a56d295aea899f1b322201d7f192d88f75/modules/ndopify-server/src/main/resources/db/migration/test/V65_0__qa-personas.sql) — the TEST QA persona story (#952), merged 2026-12-30 (PR #961).

The TEST profile loads both locations into one migration space
([`application-test.yml#L19`](https://github.com/wutsi/ndopify-mono/blob/97cdd9a56d295aea899f1b322201d7f192d88f75/modules/ndopify-server/src/main/resources/application-test.yml#L19)):

```
locations: "classpath:db/migration/common,classpath:db/migration/test,classpath:db/migration/seed"
```

Flyway's `CompositeMigrationResolver.checkForIncompatibilities` rejects a duplicated version, so the `flywayInitializer`
bean fails and the context aborts with `Unable to start embedded Tomcat`.

Confirmed by: the TEST startup log.

```
Caused by: org.flywaydb.core.api.FlywayException: Found more than one migration with version 65.0
-> .../db/migration/common/V65_0__earned-commission.sql (SQL)
-> .../db/migration/test/V65_0__qa-personas.sql (SQL)
```

## Impact

The TEST server is down: no QA check on TEST can run, since Partner Central, the public site and the e-signature portal
all call it. Only TEST is affected — PROD loads `common`+`local` (no `test/`), and LOCAL loads `common`+`local`+`seed`,
so the two `V65_0` files are never on the same classpath there. The collision is on `main`, so it blocks every story
until resolved.

## Ruled out

- **A checksum mismatch (an already-applied migration was edited):** ruled out — the error is `Found more than one
  migration with version 65.0`, raised by the resolver's `checkForIncompatibilities` before any checksum or SQL runs;
  both files are new additive migrations, not edits.
- **A broken migration's SQL:** ruled out — the failure happens during migration *resolution*, before any migration
  statement is executed.
- **The QA persona migrations (V65–V68 in `test/`) being malformed in themselves:** ruled out — the only incompatibility
  is the version clash with `common/V65_0`; the error names both files and nothing else.

## Evidence

- The TEST startup failure, `FlywayException: Found more than one migration with version 65.0`:
  [heroku-flyway-error.log](evidences/heroku-flyway-error.log)

  ```
  Caused by: org.flywaydb.core.api.FlywayException: Found more than one migration with version 65.0
  -> /app/nested:/app/ndopify-server.jar/!BOOT-INF/classes/!/db/migration/common/V65_0__earned-commission.sql (SQL)
  -> /app/nested:/app/ndopify-server.jar/!BOOT-INF/classes/!/db/migration/test/V65_0__qa-personas.sql (SQL)
  ```
