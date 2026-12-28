# ndopify-dto

The request/response contracts shared by `ndopify-server`, its clients (`ndopify-partner-central`,
`ndopify-esignature`, `ndopify-web`, `ndopify-web-core`, `ndopify-cli`) and `ndopify-sandbox`. No business logic, and
no dependency on any other module of the repo. Its only dependencies are `jakarta.validation-api` (the
`@NotEmpty` / `@Size`... the server validates), `spring-web` (`@BindParam` on search requests) and `java-jwt`.

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 4,000 B (`DOC-7`).

## Code Organization

One package per server domain, `com.wutsi.ndopify.<domain>.dto` (`agent`, `contract`, `customer`, `listing`,
`mandate`, `match`, `offer`, `party`, `refdata`, `security`, `visit`), plus `common.dto` (`HttpHeader`: the custom header
names, ex: `X-Tenant-ID`; import messages; the direct-upload contract shared by the domains — `PresignUploadRequest`,
`PresignUploadResponse`, `AttachUploadRequest`) and `error.dto` (`ErrorResponse`, `Error`, `Parameter`,
`ParameterType`, `ErrorCode`).

Naming, per resource `<Entity>`:

- `<Entity>` — what get returns (in `Get<Entity>Response`); `<Entity>Summary` — what a search returns (in
  `Search<Entity>Response`), a subset of the fields: never add a field there that a search mustn't hand out (ex:
  `ContractSummary` has no `signedContentUrl`).
- `Create<Entity>Request` / `Create<Entity>Response` (the new id), `Update<Entity>Request` (with `version` when the
  entity is `@Version`-ed), `<Action><Entity>Request` for a transition (ex: `CloseMandateRequest`).
- `Search<Entity>Request` — bound from query parameters: kebab-case names with `@param:BindParam("agent-id")`, a
  list for a multi-valued filter (`statuses`, bound as repeated `status=`), `limit` (default 20) and `offset`.
- Enums are one file each, and start with `UNKNOWN` (the server's converters read an unknown or NULL value as it).
  Values are stored by name: adding or reordering is safe; renaming one needs a migration in ndopify-server.

All DTOs are Kotlin `data class`es whose every field has a default, so that Jackson can build them and a client can
build a partial one. A JSON name Jackson would get wrong needs both `@get:JsonProperty` and `@field:JsonProperty`
(ex: `Tenant.eSignaturePortalUrl`).

`ErrorCode` is an `object` of URNs, `urn:wutsi:ndopify:error:<entity>:<kebab-case-reason>`, grouped by entity in
alphabetical order. The clients compare `ErrorResponse.error.code` against these constants, never against a string.

## Versioning

Never released: every module depends on it at `${project.version}` and builds it from source (CI installs it before
the module; locally the reactor build does, or `-am`). A DTO change ships in the PR of the story that uses it and
redeploys every app, in no set order — so it stays wire-compatible (root `AGENTS.md`, *DTO changes*).

The DTO has no tests: it's covered by the server's endpoint tests and the clients' tests.
