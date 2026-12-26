# Patterns

Part of the [Ndopify design system](../../../DESIGN.md).

## Destructive actions

Never a JavaScript `confirm()`. A destructive action takes two steps, both working without JavaScript:

1. A link (often `btn--danger`) to the same page with a query parameter and an anchor (`?end=cancel#end-title`,
   `?disconnect=1`), which renders the confirmation server-side: what will happen, and what can't be undone.
2. A `btn--danger` submit that names the action ("Confirmer l'annulation", "Déconnecter Telegram", "Supprimer"),
   never "OK" or "Oui", next to a non-danger way back.

The result comes back as an outcome flash (below).

### Danger zone (placement)

An action that deletes or cancels the page's own object (delete a document or a draft offer, cancel a mandate,
disconnect Telegram) sits in a danger zone: the page's last section, after everything else, away from the
page's other actions.

- **Content:** a heading that names the action ("Supprimer le document", "Annuler le mandat"), never "Zone de
  danger" or "Danger"; one sentence on what will happen and what can't be undone; the `btn--danger` link of
  step 1. Several such actions share one section, under a heading that names what they end ("Fin du mandat") or a
  neutral one ("Actions irréversibles").
- **Confirmation:** step 2 renders in the same section, in place of the link, and the link's anchor points at the
  section's heading (`#end-title`).
- **State:** render the section only when the action is possible; never an empty section or a disabled
  `btn--danger`.
- **Other final actions:** an action that ends the object normally (*Fermer le mandat*) is final too, so it shares
  the danger zone with the destructive one (*Annuler le mandat*), each keeping its own style (`btn--outline` and
  `btn--danger`); the reader picks between the ways to end the object in one place.

Exceptions — the action stays where it is, still `btn--danger` and still two steps:

- **The page exists for that decision:** a visit request's *Refuser la demande* sits beside *Accepter*, and
  *Déclarer l'absence* stays in the visit's action panel while the visit is under way. Moving one answer to the
  bottom would hide half of the decision.
- **The action targets an item, not the page's object:** removing a row of a list goes on that row, or on the
  item's own page.
- **The page has nothing else:** when the destructive action is the page's only action (Telegram once
  connected), it needs no separate section.
- **The confirmation view itself:** step 2's `btn--danger` submit is that view's main action, next to the way
  back.
- **Not an object's page:** wizards, forms and public pages have no danger zone; leaving one is *Retour* or
  *Annuler*, never `btn--danger`.

## Confirmations

A step 2 confirmation is the `alert alert--warning` block itself, never an alert nested inside a card:

- the step 2 `<form>` carries `alert alert--warning`; its warning icon comes first, then one `<div>` holding the
  title (the question, `.alert__title`; none in a danger zone, whose kept heading names the action), the consequence,
  the fields, the outcome error and the actions (`.form__actions`);
- the consequence is one or two sentences; say "cannot be undone" only when it is true;
- never an `alert--warning` or `alert--info` inside it; a refused submit's `alert--error` summary is the only nested
  alert and comes first;
- fields keep their white surface; the submit keeps its style (`btn--danger` destructive, `btn--primary`
  consequential), with the way back `btn--outline` first;
- the danger zone (placement above) keeps its heading and anchor, and its confirmation has no title of its own.

A panel that is the page's **next action** and takes it in one step — no confirmation — is the same
`alert alert--warning` block:

- the `<section>` itself carries `alert alert--warning`, its warning icon first, then its content: the title naming
  the state (`.mandate-panel__title`, a noun phrase, never a question), the consequence, and the actions
  (`.mandate-panel__actions`);
- the consequence states before the click what a confirmation would have said — who receives what, how, the date by
  when, and what freezes;
- the primary action is a `POST` form's submit (`btn--primary`), the version the page was read with in a hidden field,
  beside the panel's non-destructive action (`btn--outline` first), so the step works without scripts;
- a panel that cannot take the action is the neutral `.mandate-panel` with its reason, never the warning block.

## Alerts and outcome flashes

Each status (success, info, warning, error) pairs its background and text tokens; add the matching border token
(e.g. `border-success` with `alert-success`) when a bordered treatment is needed.

An action is post-redirect-get: it redirects back to the page with an outcome (a flash attribute, ex: `OUTCOME`), which
the controller turns into a French sentence and a style:

- `error` — the action failed (`FAILED`); `role="alert"`.
- `warning` — nothing was done because the page was out of date (`CHANGED`, a 409) or the action was refused for now
  (rate limited, too early); the sentence says what to do (reload, wait).
- `success` — everything else; `role="status"`.

The flash sits at the top of the section it concerns, is focusable (`tabindex="-1"`, no visible outline on focus) and
says what happened in one sentence ("Annonce n° 3012 envoyée au client."), never a bare "Succès".

### Message length (mobile first)

Alerts, flashes, banners and field errors are read on a 390px phone, at a glance. Keep them compact:

- **Title:** body size (`--step-body`), weight 600, line-height 1.3, whatever its heading level — the `h1`/`h2` is
  for the document outline only. It fits one line at 390 px: about 28 characters at most. The 6-word cap below does
  not guarantee that on its own.
- **Shape:** an optional title (a noun phrase or past participle, 6 words at most, no final period: "Lien envoyé",
  "Code bloqué"), then one sentence, about 20 words at most (two lines at 390px). A second sentence only when it is
  the action.
- **Order:** what happened, then what to do. Leave out the why unless it changes what the user does, and any detail
  they don't need to act (it goes on the item's page, or nowhere — not in a field hint, see [*Field hints*](forms.md#field-hints)).
- **The action** is an imperative or a link with the verb ("Contactez le support", "Voir les documents du mandat"), not
  a description of what the user could do.
- **No padding:** no apology, no "Veuillez", no "Nous vous informons que", and the body never repeats the title.
- **Field errors** are one clause that says what to fix ("Saisissez un numéro mobile."), never why the field exists.

| Before                                                                                                                                                                                                 | After                                                                                                         |
|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| **Publication en cours** — L'annonce est vérifiée. Sa publication est en cours et peut prendre quelques minutes. Si elle n'apparaît pas, vérifiez les documents du mandat, qui sont la cause probable. | **Publication en cours** — Quelques minutes. Si l'annonce n'apparaît pas, vérifiez les documents du mandat.   |
| **Lien envoyé** — Consultez l'adresse e-mail de votre compte et ouvrez le lien depuis l'appareil où Telegram est installé. Il expire dans 15 minutes et ne peut servir qu'une fois.                    | **Lien envoyé** — Ouvrez-le depuis votre e-mail, sur l'appareil où Telegram est installé. Valable 15 minutes. |

`borderColor` isn't one of the DESIGN.md spec's recognized component sub-tokens (only `backgroundColor`, `textColor`,
`typography`, `rounded`,
`padding`, `size`, `height`, `width` are) — the linter will warn on it, but it's kept here anyway since it's the
most direct way to express a real, source-doc-defined border color per component; don't drop it just to silence
the warning.

### State actions

A state section is a `.mandate-panel` or an `.alert` that reports where an item stands. The alert's content fills the
alert, so the sentence never sizes its action. Below 640px, every CTA of a state section is full width, one per row,
whatever the length of the sentence above it; from 640px it keeps its natural or compact width. A long label wraps
inside the button, never widening the page.

## Match fragments (visit and offer)

One `.match-fragment` layout serves the visit and the offer inside a match card on either mandate — a page-level
composition, not a new variant:

- **Column 1:** line 1 holds the decorative icon, the linked title (bold, hint size) and the status badge on one
  unwrapped line — a too-long title ellipsizes, the badge never truncates, and the full title remains the link's
  accessible name (shown in full if space allows); line 2 holds the hint.
- **Column 2:** at most one CTA, in the shipped compact `btn--secondary`. The title is the link; there is no view
  CTA.
- **Empty states:** (« Aucune visite », « Aucune offre ») read at body weight 400.
- **Below 640 px:** the body is row 1 and the CTA its own right-aligned row, for a filled and an empty fragment
  alike.
- **Visit scheduling:** the scheduling CTA appears only when the agent can book.

No new variant, token or component.

## Live regions

A change a script makes without a page load (a status that updates, a list reloaded, "Envoi en cours…", a link copied)
is announced through one `<p class="visually-hidden" role="status">` per region, present in the server-rendered page
(empty) and named by a `data-*-status` attribute (ex: `data-share-status`). An error the script reports uses
`role="alert"` instead. Never announce through a `title`, a toast that disappears, or colour alone.

## Empty states

A list that can be empty says it in one short sentence: the state, then what happens or what to do next after a
colon — "Aucune visite prévue : les demandes de visite apparaîtront ici et vous recevrez un e-mail."; "Aucun bien
correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail." No second
explanatory sentence and no filler. Where the section's own action already names the next step, the bare state is
enough ("Aucune offre", "Aucune visite planifiée"); a placeholder label stays a label ("Aucune photo"). Never
"Aucun résultat" alone. When the section couldn't be read (the server failed), it says so instead ("indisponible
pour le moment") — an error is not an empty list.
