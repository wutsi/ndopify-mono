# Keep a listing mandate's proposal history after approval

**Date:** 2026-12-17 · **Status:** proposed

**Decision:** approach 1 — `GET /v1/matches?listing-id=…` becomes the listing's full proposal-history read; NPC
renders *Suivi des correspondances* after approval and read-only once the mandate has ended.

## Intent

A landlord mandate's *Suivi des correspondances* disappears when the mandate or its listing is no longer published
(mandate #35, cancelled with its listing #14). The agent still needs to consult who was proposed the listing, what
they answered and what happened next. Once a listing mandate is approved, its agent keeps that proposal history for
consultation, including clients who refused or never answered. Closed and cancelled mandates are read-only history:
nothing can be acted on any more.

## Goals

- A LISTING mandate shows *Suivi des correspondances* once approved, whatever its later status (`APPROVED`,
  `UNDER_OFFER`, `CLOSED`, `CANCELLED`) and whatever its listing's status (`PUBLISHED`, `RENTED`, `SOLD`,
  `CANCELLED`, `EXPIRED`, etc.).
- On `APPROVED` and `UNDER_OFFER` mandates every sent proposal has a card: `PROPOSED`, `ACCEPTED`, `REJECTED` and
  `EXPIRED`. Refused and unanswered ones are no longer only counted.
- On `CLOSED` and `CANCELLED` mandates only answered proposals are shown — `ACCEPTED` and `REJECTED`; `PROPOSED`
  (still waiting for an answer that will never come) and `EXPIRED` (never answered) have no value in a history and
  are omitted, not counted.
- On `CLOSED` and `CANCELLED` mandates the section is consult-only: no confirm-visit, transmit-offer or scheduling
  CTA; links to read the visit, offer or own search mandate stay.
- On `APPROVED` and `UNDER_OFFER` mandates the existing actions stay unchanged.

## Non-goals

- No history section for SEARCH mandates beyond today's live rule; the search side's refused/unanswered handling is
  unchanged.
- Never-sent matches (`ACTIVE`, `SHORTLISTED`, `DISMISSED`) are not proposals and stay off the listing section.
- No new endpoint, no change to offer or visit read APIs, no new action on a closed or cancelled mandate.
- A mandate cancelled before approval (`approvedAt` unset) keeps no section.

## Anti-goals

- A refused or expired client presented as actionable, or a closed/cancelled card offering a dead-end action.
- A cancelled mandate losing its history again when the search mandate behind a proposal is closed or cancelled, or
  when the closed-listing grace window ends.

## Constraints

- `GET /v1/matches?listing-id=…` is already restricted to the listing's agent or an admin
  (`ListingAccessService.ensureIsAgent`), never a customer; widening the listing-side read stays inside that check.
- French UI copy; the search side already uses the group label *Terminés* for ended read-only cards (#731).
- The existing 100-match cap per listing stays (same read limit as today).
- Existing error contract stays: a failed matches/mandates read leaves the section out; failed visits or offers reads
  keep the cards and show their warnings.

## Approaches

1. **Widen the listing-side match search to the listing's history (chosen).** `listing-id` searches return matches
   for the requested statuses regardless of the search mandate's or listing's status; `mandate-id`-only searches keep
   today's live-only rule. NPC uses it for the landlord section. Simple, gives the whole history in one read,
   including proposals whose search mandate was later cancelled (e.g. matches #20/#21 on listing #14).
2. **Opt-in `history=true` flag or a dedicated history endpoint.** Keeps the existing search contract for any other
   caller, but adds a DTO field or endpoint and more surface. No other caller needs a live-only listing query today.

## Design

### Server read

- In `MatchService.search`, when `listingIds` is non-empty, drop the `LIVE_SEARCH_STATUSES` predicate and the
  `PUBLISHED` listing / closed-listing-grace predicate; keep the requested id and status filters. A `mandate-id`-only
  request stays live-only. Update the endpoint, request DTO and service KDocs.
- Add server endpoint/service tests: a cancelled listing returns its matches across search-mandate statuses
  (`APPROVED`, `CANCELLED`, other agents) for the listing's agent; a `mandate-id`-only read still hides them; a
  non-agent/customer listing read stays refused.

### NPC section and read-only mode

- `MandateController` resolves the listing for a LISTING mandate once `approvedAt != null` (including `CANCELLED`),
  and reads received offers on a `CANCELLED` mandate too so history cards carry their offer box. `listingClients`
  no longer requires `listing.status == PUBLISHED`; a mandate with no listing yet has no section. The existing
  CLOSED-only *Offres reçues* list stays unchanged.
- `ListingClientsView` (or its rows) carries a read-only flag when the mandate is `CLOSED` or `CANCELLED`:
  - the visit fragment omits *Confirmer la visite*;
  - received offers are built with `mayAct = false` (no *Ouvrir et transmettre*); the offer link remains for
    consultation;
  - no scheduling CTA is rendered.
- The section header and grouping stay as today; on an approved pre-publication listing the empty sentence shows
  until a proposal has been sent. On a closed/cancelled mandate with no accepted or refused proposal the empty
  sentence is history-neutral (no promise that the listing will appear for matching searches), not today's active
  wording.

### All proposals as cards

- The mandate page asks for `MatchRules.SENT` (`PROPOSED`, `ACCEPTED`, `REJECTED`, `EXPIRED`) on `APPROVED` /
  `UNDER_OFFER`, and only `ACCEPTED` / `REJECTED` on `CLOSED` / `CANCELLED`. `ListingViews.PROPOSAL_ROWS` covers all
  `MatchRules.SENT` statuses; `ListingViews.clients` keeps every match it is given.
- Add `ProposalGroup.ENDED("Terminés")` after `UNDER_OFFER`; `REJECTED` and `EXPIRED` rows group there (after live
  groups, newest answer first). Refused tag: `Refusé` (`neutral`); expired keeps `Expirée`.
- `MatchRules.answer` for `REJECTED` reads `Refusé le <date>` from `answeredAt`, else `Envoyé le <date>`.
- Other-agent cards keep their agent card for every shown status (`PROPOSAL_ROWS` filter widened to sent statuses).
- The listing section's outcomes line (`p.outcomes`) is removed — refused/unanswered proposals are either shown or
  deliberately left out on ended mandates — and the empty sentence shows only when `rows` is empty.
  `MatchRules.outcomes` stays for the search section.
- Update NPC controller, view, template and `MandateTemplateTest`/`ListingViewsTest`/`MandateControllerTest`
  coverage: cancelled mandate with cancelled listing, closed mandate showing only accepted/refused cards,
  refused/expired cards in *Terminés* on an active mandate, read-only CTAs absent on closed/cancelled and present on
  approved, empty state when no proposal is shown.

## Left to the builder

- Exact template plumbing for the read-only flag through the shared visit-detail and offer fragments without
  changing the search cards.
- Wording and style details of the refused tag/line against the design system.
- Any existing test that pinned "no section on cancelled/closed listing" updates to the new rule.
