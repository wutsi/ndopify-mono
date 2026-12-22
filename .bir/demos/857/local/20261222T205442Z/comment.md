## Demo — #857 npc: confirm a requested visit inside the match card on the mandate page
local · http://localhost:8081 · PR #866 @ `d4caecc` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — Confirm the requested slot from the card of a search mandate · as busy-agent
**Couldn't replay on mobile** at step 1 ("As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30"): the local demo has no proposal e-mail link and no Customer session to request a visit: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30"): the local demo has no proposal e-mail link and no Customer session to request a visit: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30 | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. As the Agent, reload the mandate page and find the card under "À confirmer" | — | — |
| 3. Click "Confirmer la visite" | — | — |
| 4. Without changing the day or the time, click "Confirmer" | — | — |
| **Expect:** The form opens inside the card with the requested day and 10h30, and "Confirmer la visite" is grey<br>After "Confirmer", the page is still this mandate's, at "Suivi des correspondances"<br>The message "Visite confirmée" names the Customer, the date with its year, and 10:30<br>The card shows "Confirmée" and has no button<br>The Customer receives one confirmation e-mail with that date and time | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC4 — The same on a listing mandate, staying on that mandate · as busy-agent
**Couldn't replay on mobile** at step 1 ("As the Customer of that Search mandate, accept this property from the proposal e-mail and request a visit for the day after tomorrow at 10h30"): the local demo has no proposal e-mail link and no Customer session to request a visit: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("As the Customer of that Search mandate, accept this property from the proposal e-mail and request a visit for the day after tomorrow at 10h30"): the local demo has no proposal e-mail link and no Customer session to request a visit: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. As the Customer of that Search mandate, accept this property from the proposal e-mail and request a visit for the day after tomorrow at 10h30 | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC4-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC4-1-desktop.webp?raw=true" width="360"> |
| 2. As the Agent, reload the Listing mandate's page | — | — |
| 3. On the Customer's card, click "Confirmer la visite", choose 11h00, then click "Confirmer" | — | — |
| **Expect:** The page is still the Listing mandate's, not the Search mandate's<br>The message "Visite confirmée" gives 11:00, and the card shows "Confirmée" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC4-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC4-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC4-prototype-mobile.webp?raw=true" width="220"> | — |

### AC8 — The date field offers only the bookable days on a real phone · as busy-agent
**Couldn't replay on mobile** at step 1 ("On a phone, tap "Confirmer la visite", then the date"): the local demo has no requested visit, the mandate's only visit is confirmed: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. On a phone, tap "Confirmer la visite", then the date | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC8-1-mobile.webp?raw=true" width="220"> | — |
| 2. Try to choose today, then a day more than 7 days ahead | — | — |
| 3. Tap "Retour" | — | — |
| 4. Tap the visit's date to open its page, and try the same days in "Jour" | — | — |
| **Expect:** The phone's own calendar opens in both places<br>Today and the days after the 7th cannot be chosen; if the phone lets you, "Confirmer" answers "Créneau indisponible" on the mandate page and "Ce créneau n'est plus disponible. Choisissez-en un autre." on the visit page<br>Nothing is confirmed | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC8-end-mobile.webp?raw=true" width="220"> | — |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/857/local/20261222T205442Z/images/AC8-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC2 is covered by tests; AC3 is covered by tests; AC5 is covered by tests; AC6 is covered by tests; AC7 is covered by tests; AC9 is covered by tests; AC10 is covered by tests; AC11 is covered by tests.

<!-- bir-demo story=857 target=local run=20261222T205442Z head=d4caecc9255d4380759a9390314ffe0a5287d4ab -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
