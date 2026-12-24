# ndopify-esignature — standing prototype

The signer-facing pages, static: `sign.html`, `offer.html`, `verify.html`, `verify-offer.html` and their `assets/`.
They are the standing prototype the served Thymeleaf `templates/` are ported from. **Never serve this folder**, and
never delete or "clean up" anything in it.

`offer.html` is the offer page, opened by the link of the "offre à signer" e-mail (`/offers/{linkId}` in production).
`?state=` picks the state, `?flash=content-changed` the warning; without JavaScript the default state, `buyer-sign`,
stays visible. The offer is one link for two parties: the server tells the page the caller's role (never a claim acted
on by the page), and the buyer and the owner each see only their own view.

## States

- **#515, the buyer:** `buyer-sign` (default), `buyer-sign-sale`, `buyer-sign-error`, `buyer-refuse-form`,
  `buyer-refuse-error`, `buyer-signed-done` and `buyer-refused` (#593: terminal, no offer data), `buyer-signed`
  (the proof: QR, date and time, hash; reached again after re-signing in, no final-PDF promise), `buyer-withdrawn`,
  `buyer-expired`; signed out, `signin-intro`, `signin-intro-error`, `signin-code`, `signin-code-error`; `not-yours`.
  Flash `content-changed`.
- **#516, the owner and the buyer's outcome:** `owner-review`, `owner-review-sale`, `owner-approve-confirm`,
  `owner-approved` and `owner-refused` (#593: terminal, no offer data), `owner-refuse-form`; `buyer-approved`,
  `buyer-refused-owner`. No outcome flash.
  The owner reads the frozen sheet in full, the buyer's name, the negotiation-record sentence and the consent « J'ai
  lu l'offre et je réponds en tant que propriétaire du bien. »; *Approuver l'offre* / *Refuser l'offre*, the four
  refusal reasons and *Précisions* (1 000 max). The buyer's outcome is read-only: no decision, no owner identity or
  contact, no PDF promise.
- **#518, the owner's deadline:** `owner-review` and `owner-review-sale` add *Réponse attendue avant le*
  `18 décembre 2026` / `13 décembre 2026` to the info list, beside the buyer's approval sentence. `expired` is the
  shared buyer/owner view: the `info` alert *Cette offre a expiré*, *Le délai est dépassé. Aucune réponse n'a été
  enregistrée.*, *Contactez votre agent si vous souhaitez reprendre l'offre*, no action; it shows no offer header or
  sheet, so no buyer or owner identity, contact or term crosses sides. `buyer-expired` (#515) stays. No new
  component: the deadline is a `review review--reference` row and the state uses the shipped `alert--info`.
- **#631, the sign and decision forms:** `buyer-sign`, `buyer-sign-sale`, `buyer-sign-error` and
  `buyer-refuse-error` carry no section head, no « À signer » badge and no read-the-terms sentence;
  `owner-review` and `owner-review-sale` carry no section head and no « À décider » badge. Each form keeps its
  accessible name (`aria-label`) and its `--space-4` top gap.

## Confirmations (#628)

The step 2 confirmation is itself the `alert alert--warning` block (`DESIGN.md` › *Confirmations*): the warning icon,
then one `div` holding the question (`alert__title`), the consequence, the fields and the actions. No alert nests
inside; the fields keep their white surface, the submit keeps its style, the way back is `btn--outline` and first, and
the actions are full width below 640 px.

- `buyer-refuse-form`: *Refuser cette offre ?* — the agent is warned and the offer stops.
- `owner-refuse-form`: *Refuser cette offre ?* — the buyer's agent is warned and the offer stops.
- `owner-approve-confirm`: *Approuver cette offre ?* — both mandates pass under offer, the listing stops taking
  offers, and the approval cannot be refused afterwards.

Review those three `?state=` URLs at 390, 768 and 1440 px.

## Sections and empty state (#743)

The offer sheet is the portal's page section: `<div class="section-list" data-sheets>` holds the rental and sale
`<section class="section offer-sheet" data-sheet="…">` blocks; only one is shown, and the other hidden, so the list
never leaves a gap. A `.section` has no margin, padding or border of its own; the list's `--space-5` gap separates
sections and `> * + *` inside a section is `--space-3`. `h2` is the section label at `--step-h3` (the shared base rule)
and `h3` a sub-block title in Lora at `--step-h4`; the `.offer-sheet h2/h3`, `.confirmation h2` and
`.sign-block__title` overrides are removed. Alert titles (`h1.alert__title`, `h2.alert__title`) keep their body-size
rule and the contract's legal HTML (`.contract h3` / `h4`) keeps its own scale. States that show no sheet
(`data-nosheet`) hide the whole list; a `data-sheet-after` state moves the list below its outcome alert. The
no-documents message of the offer sheet is the shared `.section-empty` light box (`--space-4` inset, light surface fill,
centred text).

Review URLs: `offer.html` (default rental sheet, sale with `?state=buyer-sign-sale`), `offer.html?state=buyer-signed`
(the sheet below its outcome alert), `offer.html?state=expired` (no sheet), `offer.html?docs=none` (the empty
documents state, *Aucun document annoncé.*), `favicon.html` (its five sections in a `.section-list`), plus
`sign.html`, `verify.html` and `verify-offer.html` for the shared base headings and panels. Walk them at 390, 768 and
1440 px; `assets/js/esignature.js` only reveals the state, picks the sheet and toggles the documents state.

## Rules

- **Completing an answer (#593):** the POST clears the session, and the render that follows is the terminal
  confirmation: the recorded outcome and « Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page. » —
  never an offer or contract number, property, name, term, document, date, hash or QR. A reload, Back or a later
  visit is the intro (the short-lived marker is consumed when the page renders). The proof (`buyer-signed`) is
  reached by reopening the link and signing in again. The two refusal terminals reuse the neutral `info` icon (the
  former `alert--info` outcome icon) inside the existing `.confirmation__mark`, not the error/close icon: the refusal
  was recorded, not failed. They color it with the page-level `confirmation__mark--refused` exception
  (`--color-error-fg`); the signed/approved terminals keep the success tone. The terminal title stays an `h2` and
  reads at the `--step-h3` token (1.6rem) so it fits on one line on desktop; the phone keeps the same readable size.
- **Amounts:** full `money` with non-breaking groups on the offer sheet, the decision statements and the document
  figures (`235&nbsp;000&nbsp;FCFA / mois`); a free-text comment and a quoted customer's words keep their own wording.
  Production calls `TenantFormatter` and never hard-codes a currency, a pattern or `&nbsp;`.
- **No final-PDF promise** (#521). The #515 buyer deadline and the #518 owner deadline are dates only, never a
  countdown.
- **One link, two roles:** the same sign-in steps (e-mail then code) for the buyer and the owner; neither page shows
  the other party's contact, an identity document, a file, a page, a path or a URL.
- **No JavaScript required:** every state is a server render; `assets/js/esignature.js` only reveals the chosen state,
  picks the rental or sale sheet, shows the `?docs=none` documents state and keeps the consent-gated submits disabled
  until the box is ticked. Without JavaScript the default buyer-sign state and its documents show.
- **Sections (#743):** one `.section` block contract across the three apps — see *Sections and empty state* above;
  `docs/references/design/components.md` › *Sections* is the canonical entry, proposed in the gate design note.
