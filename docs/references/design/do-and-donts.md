# Do's and Don'ts

Part of the [Ndopify design system](../../../DESIGN.md).

The quick audit list: every item links to the rule that holds it, and the rule's conditions and values live there.

- Do [use one primary call to action per screen](components.md#buttons).
- Do [keep every button pill-shaped](components.md#buttons).
- Do [alternate the table row backgrounds](components.md#tables).
- Don't [give a secondary or outline button a shadow](foundations.md#elevation--depth).
- Do [give every info list one variant](components.md#info-lists-review).
- Do [draw the hairline between rows, never after the last one](components.md#info-lists-review).
- Do [give a card its white fill, keyline, padding and square corners](components.md#cards).
- Do [repeat the signature block once per signer and name the QR link's signer](components.md#signature-block).
- Do [keep a wizard's forward button last in the row and on the right](forms.md#multi-step-forms-wizards).
- Don't [let "Suivant" submit an incomplete step](forms.md#multi-step-forms-wizards).
- Don't [mix one status's background with another's text or border](foundations.md#colors).
- Do [show an amount short on a page and in full in an input or a contract](values.md#displaying-values).
- Do [pick a badge's tone by what the reader must do](components.md#status-badges).
- Don't [confirm a destructive action with JavaScript `confirm()`](patterns.md#destructive-actions).
- Do [make a step 2 confirmation the warning block itself, never an alert inside it](patterns.md#confirmations).
- Don't [nest a warning or info alert inside a confirmation](patterns.md#confirmations).
- Do [put the actions that delete, cancel or end the page's object in the last section](patterns.md#danger-zone-placement).
- Do [answer every action with an outcome flash](patterns.md#alerts-and-outcome-flashes).
- Do [keep a message to a short title and one sentence](patterns.md#message-length-mobile-first).
- Do [keep an alert title at body size and one line at 390 px](patterns.md#message-length-mobile-first).
- Do [give a state section's CTA the panel's full width below 640 px](patterns.md#state-actions).
- Do [give a field a hint only for a format, unit or limit](forms.md#field-hints).
- Don't [show a date without its year, except "Aujourd'hui" or "Demain"](values.md#displaying-values).
- Don't [re-declare a token's hex in a module stylesheet](foundations.md#tokens-in-css).
- Don't [invent new hex, font-size or spacing values](foundations.md#tokens-in-css).
- Do [stack checkbox and radio options vertically](forms.md#form-fields).
- Do [pair a visually hidden legend with a visible h3 for wizard step titles](forms.md#multi-step-forms-wizards).
- Do [verify a pinned CDN asset's file path before wiring it](forms.md#form-fields).
- Do [store and send phone numbers in E.164 only](forms.md#form-fields).
- Do [keep every form field's name, id and value in English](forms.md#form-fields).
