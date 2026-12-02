# Mandate nationality — design

## Intent

Agents decide whether to take a mandate partly on who the customer is; some prefer expats. The customer's
nationality must be captured up front, with the request, and shown on the mandate page.

## Decisions (user)

- The customer selects a **nationality** as an ISO 3166-1 alpha-2 country code (`CM`, `FR`, …).
- **Expat** is never stored: it is derived as `nationality != tenant.countryCode`.
- The nationality is **stored on the mandate**, not on the customer: each mandate keeps the value given with it,
  and changing it on one mandate never changes another.
- It is displayed on the mandate page in Partner Central.

## Approaches

- **A. On the customer** — one value per person, reused across mandates. Rejected: editing it from one mandate
  would change what every other mandate of that customer shows.
- **B. On the mandate (chosen)** — a snapshot per request; duplicates the value across a customer's mandates, which
  is the point.

## Design

- **DTO**: `nationality: String?` (country code) on `CreateMandateRequest`, `Mandate` (and `UpdateMandateRequest` if
  the agent may correct it — see below). Needs a DTO release.
- **Server**: new column on `T_MANDATE` via a **new** Flyway script; validated as a known ISO country code
  (`Locale.getISOCountries()`).
- **Wizards** (*Trouver un bien*, *Proposer un bien*), step *Vos coordonnées*: a required "Nationalité" select. Options
  from the JDK ISO list with French display names, the tenant's country first, the rest sorted by name.
- **Mandate page** (Partner Central): "Nationalité : <country name>" with an "Expatrié" badge when it differs from the
  tenant's country. Mandates created before this show "Non renseignée", no badge.

## Calls made by Claude (correct if wrong)

- Required in **both** wizards (a seller's request is a mandate too).
- Country list from the JDK, no new reference-data table.
- The agent can correct it on the mandate edit page (`mandate/edit.html`), changing only that mandate.
- UI first: prototype (wizard step 6 of both wizards, mandate page, mandate edit page) for approval before any
  DTO/server/BFF change.

## Non-goals

- Filtering or dispatching mandates by nationality / expat status.
- Storing nationality on the customer or party.
