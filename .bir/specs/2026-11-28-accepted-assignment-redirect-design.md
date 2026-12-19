# Accepting an offer: land on the mandate, tell the agent to call the customer — design

**Date:** 2026-11-28
**Status:** approved (2026-11-28)
**Approach:** A — after the accept, go to the mandate page (where the client's contact and the next step live) with a
success message that says the agent contacts the customer, not the other way round.

## Intent

When an agent accepts an offer in the Espace agent, the page that comes back says:

> **Mandat accepté** — Le client est prévenu et reçoit vos coordonnées : il va vous contacter.

Both halves are wrong in practice:

- **Who calls whom.** The agent has the client's number and the customer's e-mail (sent at the same moment by
  `MandateAssignedMailet`) already says *« Je vous contacterai très prochainement par téléphone… »*. The screen says
  the opposite, so an agent can wait for a call that never comes.
- **Where it lands.** `AssignmentController` always redirects to `/#assignments-title`. The offer card is gone (it is
  no longer PENDING), so the agent lands on a page that no longer says anything about the mandate it just accepted —
  while `/mandates/{id}` shows, right under the title, the client's phone/WhatsApp/e-mail card and the `ASSIGNED`
  panel *« Confirmez sa recherche avec le client, puis envoyez-lui le mandat à signer »* with *Envoyer au client*.
  That is the next action, and it is one page away in the wrong direction.

The prototype already had the right words (`src/main/html/assets/js/partner-central.js`, `closeAccepted`): *« Le
client est prévenu… contactez-le rapidement »*, with a link *« Voir le mandat et contacter le client »*. The
production template only ever took the redirect, and mis-wrote the message.

## Goals

- Accepting an offer lands on the mandate it just assigned: `/mandates/{mandateId}`, the page with the client's
  contact details and the `ASSIGNED` panel.
- The confirmation there says who contacts whom: the customer is informed and gets the agent's details, the agent
  contacts the customer to start.
- The message names the customer as the mandate does (`le client` / `le bailleur` / `le vendeur` / `l'acheteur`,
  `MandateRules.PartyWords`), never a hard-coded `le client`.
- The home page's `accepted` outcome is removed: nothing can produce it any more.
- Decline, closed and error outcomes keep today's behaviour (back to the offers section, message in place).
- Works with and without JavaScript: it is a server redirect, `home.js` does not intercept the accept form.

## Non-goals

- The Telegram bot's accept answer (`« Mandat accepté. »`, `TelegramAssignmentCallbackHandler`): a separate flow that
  could name the next step too, but has no mandate page to open.
- The mandate page's `ASSIGNED` panel wording, the contact card, or the e-mail sent to the customer: all three are
  already right.
- Adding the client's contact to the *Mandats proposés* cards: anti-bypass keeps them hidden until acceptance.
- Any change on ndopify-server, in the DTOs, or in the server's accept endpoint (it still answers 204 with no body).

## Anti-goals

- Accepting before we know which mandate to open, then guessing the mandate: a failed lookup must not accept the
  offer.
- Redirecting to a bogus mandate (`mandateId` missing from the response, `-1`): that is a failure, not a page.
- A second success message on the mandate page that repeats the panel's *envoyez-lui le mandat à signer*.
- Diverging from the prototype's words: the message is the prototype's, minus the "coordonnées now unlocked" part,
  which the contact card above it makes obvious.

## Approaches considered

1. **Accept, then redirect to `/mandates/{mandateId}` with the `outcome` flash** — chosen. One extra read, no new
   endpoint, no DTO change; the agent gets the contact details and the next action in one hop.
2. **Keep returning to the home page, fix the wording and add a link to the mandate** (what the prototype does) —
   rejected: an extra tap on the one page where the next action matters, and the card is already gone.
3. **Have ndopify-server's accept return the accepted assignment (or its mandate id)** — rejected for now: a DTO /
   endpoint contract change and a `ndopify-dto` release for something a `GET /v1/assignments/{id}` answers. Worth doing
   the day the accept has other callers that need the id.

## Design

### `NdAssignmentClient`

New `fun get(id: Long): Assignment` — `GET /v1/assignments/{id}`, body `GetAssignmentResponse`, `.assignment`. Like
the accept and decline, ndopify-server only answers it for the offer's agent (or an admin), from the token.

### `AssignmentController.accept`

1. `client.get(id)` → `mandateId`. A `mandateId <= 0` counts as unreadable.
   - `403` / `404` / `409` → outcome `closed`, back to `/#assignments-title` (today's handling).
   - any other `HttpClientErrorException` / `RestClientException` → outcome `error`, back to `/#assignments-title`.
   - In both cases **the offer is not accepted**: a page we cannot route must not consume the offer.
2. `client.accept(id)`, with today's `closed` / `error` mapping on failure.
3. On success: `redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.ACCEPTED)` and
   `redirect:/mandates/{mandateId}`.

`AssignmentController.ACCEPTED` goes away (the `assignment` flash vocabulary keeps `declined`, `closed`, `error`);
the class KDoc explains the read-before-accept and why the two outcomes live under different flash keys.

### `MandateController`

- New outcome constant `ACCEPTED = "accepted"`, in the `OUTCOME` vocabulary already read by `outcome()`.
- `outcome()` gains, as a `success`:

  > Mandat accepté. {{words.theUpper}} est prévenu et reçoit vos coordonnées : contactez-le dès maintenant pour
  > démarrer l'accompagnement.

  With the four wordings: *Le client…*, *Le bailleur…*, *Le vendeur…*, *L'acheteur…*. It renders in the existing
  `[data-mandate-flash]` alert at the top of `mandate.html`, above the client's contact card.
- No template change: the flash block already renders `outcomeText` / `outcomeStyle`. No other change needed on a
  page whose mandate is not `ASSIGNED`: the server's accept only ever moves a `PENDING_ASSIGNMENT` mandate to
  `ASSIGNED`, and `MandateRules.SHOWN` shows it.

### `templates/index.html`

- Remove the `th:case="'accepted'"` block (`data-assignment-outcome`, *Mandat accepté* / *il va vous contacter* /
  *Voir mes mandats*).
- Update the template's head comment: `assignment` now carries `("declined", "closed" or "error")`.

### `home.css`

`.alert__link` stays (the mandate document pages still use it); only its comment — *« Link under the "Mandat
accepté" message, to the unlocked mandate »* — becomes stale and is reworded for its remaining use. The prototype's
copies (`src/main/html/assets/css/home.css`, `src/main/html/v2/…`) are not touched: the prototype keeps its own
single-page behaviour.

### Prototype

The approved prototype is `modules/ndopify-partner-central/src/main/html/v2/`, and it shows the target state (v1
`src/main/html/` is untouched):

- *Accepter* on an offer navigates to `mandate.html?id=<id>&outcome=accepted`; an already-accepted offer is dropped
  from *Mandats proposés* on load instead of being replayed, so the single-page simulation cannot accept it twice.
- The mandate page renders the accepted flash through the same `[data-mandate-flash]` block, worded per party — cold
  URLs `?id=101` (client), `?id=104` (acheteur), `?id=102` (bailleur), `?id=305` (vendeur, an `ASSIGNED` sample).

The earlier plan to leave the prototype as it was is dropped: without it, nothing would show the state to approve.

Production does not port the simulation: the same behaviour is a server redirect (see *Design*).

### Tests

- `NdAssignmentClientTest`: `get` hits `GET /v1/assignments/7` and returns the body's `Assignment` (id + mandateId);
  a 404 surfaces as `HttpClientErrorException`.
- `AssignmentControllerTest`:
  - `accept` stubs `get(7)` → `mandateId = 201`, asserts `redirect:/mandates/201` and the `outcome` flash
    `accepted`.
  - `accept` with a `get` that answers 404 / 403 / 409 → `closed`, back to `/#assignments-title`, and
    `verify(client, never()).accept(7)`.
  - `accept` with a `get` that times out → `error`, back to `/#assignments-title`, `accept` never called.
  - `accept` with `mandateId = -1` → `error`, `accept` never called.
  - `accept` whose `accept` call fails (409, 500, unreachable) → `closed` / `error` as today, back to the offer.
  - `decline` unchanged.
- `MandateControllerTest`: flash `MandateController.ACCEPTED` on an `ASSIGNED` mandate renders the wording for a
  client (and an `ASSIGNED` `LISTING` mandate renders *Le bailleur…*), `outcomeStyle` `success`.
- `HomeTemplateTest`: drop the `accepted, Mandat accepté` row of the outcome matrix.
- No JavaScript test changes: `home.js` is untouched, and no fixture renders `data-assignment-outcome` from JS.

## What is left to the builder

Whether `get` and `accept` share a private helper with the decline's error mapping or stay two plainly written steps;
the exact `.alert__link` comment wording; whether the `GET`/`POST` pair deserves one log line naming the assignment
and the mandate.
