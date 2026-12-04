# Mandate page: contract actions inside an always-visible *Termes du contrat*

## Intent

On a mandate page, the actions that move the contract forward (`Modifier le mandat`, `Envoyer au client` /
`Renvoyer`) live in the progress panel, away from the terms they act on, and the *Termes du contrat* section only
exists once a contract exists. Before sending, the agent cannot see the terms the customer will receive; after
sending, those terms sit under *Offres* / *Biens correspondants*, several screens down on a busy mandate. The agent
should read the contract's terms and act on them in one place, in every state.

Approved by the user on 2026-12-04, choosing option A (default terms before the send) over an empty state.

## Goals

- *Termes du contrat* is always rendered, on every status.
- The two actions live inside it, not in the progress panel.
- Before a contract exists on an *Assigné* mandate, the section shows the terms the send page would pre-fill.
- Once the mandate is signed, closed or cancelled, the section is read-only (no actions).
- Same rendering in the prototype and in production.

## Non-goals

- No inline editing of the terms on the mandate page: they are still confirmed on `mandate/contract.html`.
- The send page's form, validation, outcomes and wording are unchanged.
- The tracker, the panels' status lines and their *Comment ça marche ?* details are unchanged.
- No new design tokens and no new colours.

## Decisions

1. **Placement.** The section moves directly under the progress section, before *Propositions et visites* / *Offres* /
   *Biens correspondants* / *Co-courtage*. The actions cannot sit at the old position without sinking below the
   mandate's lists.
2. **Pre-contract content (option A).** On an *Assigné* mandate with no contract, the section shows the terms the send
   page pre-fills: *Durée 6 mois*, *Commission 5 %* on a sale or *8,33 %* on a rental (on the mandate's base), *Aucun
   frais de visite*, followed by the muted note *« Valeurs par défaut : vous pourrez les ajuster juste avant
   l'envoi. »*. The values come from `MandateContractRules.prefill` (single source of truth), never a second copy of
   the defaults.
3. **Actions.** Two levels, because editing the mandate is not a contract term:
   - **Mandate level.** `Modifier le mandat` moves to the page's top line, opposite *Retour à l'espace agent*
     (`.page-toolbar`), as a `btn--secondary btn--compact` button. It shows only while the mandate is editable
     (*Assigné*, *En approbation*). It leaves the terms section and the progress panel.
   - **Contract level.** The section keeps one action, on the heading's line at the right, as *Ajouter un document*
     does in *Documents*: `btn--secondary btn--compact` (the light-blue fill, not the primary blue), `Envoyer au
     client` on *Assigné* and `Renvoyer` on *En approbation*. Below the title's line on the narrowest phones, per the
     shared head layout.
   - *Actif*, *Fermé*, *Annulé*: no action anywhere.
4. **Panels.** The *Assigné* and *En approbation* panels keep their sentence, their *Envoyé le…* line and their
   *Comment ça marche ?* details; only their action row is removed.
5. **One section-action style.** The *Co-courtage* head's `Modifier` moves from `btn--outline` to
   `btn--secondary btn--compact`, the same light-blue compact style as *Ajouter un document* and the contract action,
   so every section's action on the mandate page reads alike.
5. **Edge cases.**
   - A contract whose secondary read fails on an editable mandate: the actions stay, the rows are replaced by
     *« Les termes du contrat ne peuvent pas être affichés pour le moment. »* — never the defaults, which would be
     wrong for a contract that was sent.
   - An ended mandate (closed or cancelled) with no contract: *« Le contrat n'a pas été envoyé. »*, no rows, no
     actions.
   - Sale vs rental wording, the commission estimate and its hint keep the existing rules.

## Approaches considered

- **A — default terms (chosen).** The agent can judge the offer before sending, and it reuses what the send page will
  pre-fill. Cost: the numbers are a preview, which the note says.
- **B — empty state.** One sentence and the buttons; no numbers to drift. Rejected: the section would say almost
  nothing before the send, which is exactly when the agent needs to see the offer.
- **C — move only the section, keep the actions in the panel.** Rejected: the user wants the actions with the terms,
  and the panel action and the section would still be two places for one step.

## Implementation notes

- Production: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`,
  `MandateView` / `MandateViews`, and `MandateTemplateTest`. Add to the view: whether the terms are a preview, whether
  the contract read failed (`mandate.contractId != null` but no contract), and whether an ended mandate never had one;
  populate `contractDuration`, `commission`, `commissionHint` and `visitFee` for the preview through
  `MandateContractRules.prefill`. The template renders the rows, the preview note, the single contract action and the
  two fallback lines from those flags. The `Modifier le mandat` link moves to a `.page-toolbar` wrapping the back link,
  guarded by `${mandate != null and mandate.editable}` so the locked view shows neither.
- CSS: the section head repeats the *Documents* head layout. Extract `.documents__head` / `.documents__title` into a
  shared `.section-head` / `.section-head__title` in `home.css` and use it for *Termes du contrat* and *Documents*
  (same rules, no visual change), rather than a third copy of the flex rules.
- Prototype: `src/main/html/v2/mandate.html`, its `renderTerms` in `assets/js/partner-central.js`, the
  `--forward-last` media rule (already in production's `src/main/assets/css/home.css`, missing from the prototype's
  copy) and the v2 `README.md`.
- Tests: *Assigné* shows the section, the default rows, the note, `Envoyer au client` in the section and
  `Modifier le mandat` in the page toolbar, and no panel action; *En approbation* shows the contract's rows,
  `Renvoyer` in the section and the toolbar link; *Actif* / *Fermé* / *Annulé* show the rows (or the never-sent line)
  with no actions; a failed contract read shows the unavailable line and no invented terms. Update the existing
  assertions that look for the buttons in the panels.
- The note and the fallback lines use the existing `step-hint` font size and `fg-disabled` colour, not a new token.

## Left to the builder

- A small CSS class for the muted note, reusing the existing tokens.
- The exact selector names for the flags, consistent with the template's `data-*` hooks.
