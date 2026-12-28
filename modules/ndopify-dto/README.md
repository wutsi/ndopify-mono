# ndopify-dto

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-dto-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-dto-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-dto-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-dto-pr.yml)

Shared request/response DTOs and contracts for Ndopify. This module has no business logic — it exists purely to be
a dependency of `ndopify-server` and of its clients: `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web`,
`ndopify-web-core` and `ndopify-cli`, and of `ndopify-sandbox` (and, in the future, other consumers such as SDKs).

## Packages

All packages live under `com.wutsi.ndopify.<package>.dto`.

| Package    | Contents                                                                                                  |
|------------|-----------------------------------------------------------------------------------------------------------|
| `agent`    | Agent DTOs: `Agent`, `AgentSummary`, create/update/search requests and responses, `AgentType`, `ExperienceLevel`, `AgentDocumentType`; `AgentStats`, `AgentStatsPeriod` |
| `common`   | Cross-cutting DTOs: `HttpHeader` constants, `ImportResponse`, `ImportMessage`, the direct upload (`PresignUploadRequest`, `PresignUploadResponse`, `AttachUploadRequest`) |
| `contract` | `Contract`, `ContractSummary`, `ContractParty`, `ContractRenewal`, `ContractSignature` (public check of a signature), create/search/content (`SetContractRequest`)/sign requests, `ContractStatus`, `ContractType`, `ContractPartyRole` |
| `customer` | `Customer`, `CustomerSummary`, create/update/search requests and responses                                       |
| `error`    | The shared error contract: `ErrorCode`, `Error`, `ErrorResponse`, `Parameter`, `ParameterType`            |
| `listing`  | The property a LISTING mandate offers: `Listing`, `ListingSummary`, `ListingImage`, the checklist (`ListingSection`, `ListingSectionSummary`), create/update/search requests, `ListingStatus`, `ListingSectionStatus`, `ImageStatus`; `ListingStats` (the activity line's counts), `SearchListingStatsRequest` / `SearchListingStatsResponse` (aggregated matches and visits, one row per listing, no counters on `Listing`); plus the property vocabulary shared with mandates: `PropertyCategory`, `PropertyType`, `ListingType`, `FurnitureType`, `MovingPeriod`, `ContactPeriodType` |
| `mandate`  | `Mandate`, `MandateSummary`, create/update/search/close/cancel requests, `MandateStatus`, `MandateType`, `MandateCancellationCode`; the offers to agents: `Assignment`, `AssignmentSummary`, `AssignmentStatus`, search requests; the public form's confirmation (`MandateConfirmation`, `ConfirmMandateRequest`), its documents (`MandateDocument`, `MandateDocumentPage`, `DocumentType`, `DocumentStatus`), the owner's verification (`OwnershipVerification`), `CoBrokerage`, `MandateStats` |
| `match`    | `Match`, `GetMatchResponse`, search/propose/reject requests, `RunMatchResponse`, `MatchStatus`, `MatchRejectionReason` |
| `offer`    | `Offer`, `OfferSummary`, `OfferDocument`, `OfferSignature`, create/update/send/sign/refuse/forward/transmit/relay-refusal/close/fall-through/search requests, `OfferStatus` and the reason enums |
| `party`    | Party, identification (and images), KYC case/verification, and payment method DTOs and enums              |
| `refdata`  | Reference data: `Tenant`, `Location` (+ search, nearest-location search), `Application`, `ApplicationCode`, `Role`, `RoleCode`, `AuthType`, `Money`, `MoMoGatewayType`, `StorageType`, `KycErrorCode`, `PeriodicityType`, etc. |
| `security` | `AuthenticateRequest` / `AuthenticateResponse`, `CreateOtpRequest`, `User` / `GetUserResponse`, `GoogleOneTapPayload`, `JwtPrincipal`; the API keys: `ApiKey`, `ApiKeyScope`, `ApiKeyState`, create/exchange/search DTOs, `WhoAmIResponse` |
| `visit`    | `Visit`, `VisitSummary`, request/schedule/check-in/check-out/no-show/cancel/feedback requests, search requests, `VisitStatus`, `VisitType`, `VisitInterest`, `VisitNoShowReason`, `VisitParty` |

## Build

```bash
cd modules/ndopify-dto
mvn package
```

## Code Quality

```bash
mvn validate                          # ktlint check (runs automatically on build)
mvn antrun:run@ktlint-format          # auto-format
```

## Versioning

Not released or published: `ndopify-server`, `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web`,
`ndopify-web-core`, `ndopify-cli` and `ndopify-sandbox` depend on it at `${project.version}` and build it from source,
so a change here ships in the same pull request as the code that uses it.

## Conventions

- Pure data classes only — no persistence (JPA) annotations, no business logic, and no Spring annotations except
  `@BindParam` on `Search*Request` fields whose query-parameter name differs from the field (e.g.
  `SearchLocationRequest.keyword` ← `q`). `spring-web` is an `<optional>` dependency for that purpose only, so
  consumers don't inherit it.
- Enums and constants that are part of an API contract (e.g. `IdentificationType`, `KycStatus`, `StorageType`)
  belong here, not in `ndopify-server`.
- `ndopify-dto` must never depend on another module of this repository.
