## Demo — #860 npc: confirm a requested visit on the home card
local · http://localhost:8081 · PR #881 @ `995b020` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — Confirm the requested slot from the home card · as busy-agent
**Couldn't replay on mobile** at step 1 ("As a Customer of one of your mandates, open the link of a proposal e-mail, accept the property and request an on-site visit for the day after tomorrow at 10h30"): no proposal e-mail link or Customer visit request in the demo: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("As a Customer of one of your mandates, open the link of a proposal e-mail, accept the property and request an on-site visit for the day after tomorrow at 10h30"): no proposal e-mail link or Customer visit request in the demo: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. As a Customer of one of your mandates, open the link of a proposal e-mail, accept the property and request an on-site visit for the day after tomorrow at 10h30 | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. As the Agent, open the Espace agent home and find the requested visit card under "Visites" > "À confirmer" | — | — |
| 3. On desktop, check the card is two columns with "Confirmer la visite" on the right; on a phone, check it is two rows with the button below on the right | — | — |
| 4. Click "Confirmer la visite" | — | — |
| 5. Without changing the day or the time, click "Confirmer" | — | — |
| **Expect:** A form opens in the card with the requested day in a date field and 10h30 chosen, while the button is disabled<br>The page stays on the Espace agent home at "Visites"<br>The message "Visite confirmée" names the Customer, the date with its year, and 10:30<br>The card shows "Confirmée" and has no button | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC7 — The date fields offer only the bookable days on a real phone · as busy-agent
**Couldn't replay on mobile** at step 1 ("On a phone, tap \"Confirmer la visite\" on a requested visit card, then tap the day field"): no requested visit card in the demo: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. On a phone, tap "Confirmer la visite" on a requested visit card, then tap the day field | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC7-1-mobile.webp?raw=true" width="220"> | — |
| 2. Try to choose today, then a day more than 7 days ahead | — | — |
| 3. Tap "Retour" | — | — |
| 4. Open "Planifier une visite" for an accepted property from a mandate page and try the same days in "Jour" | — | — |
| **Expect:** The phone's own calendar opens in both places<br>Today and the days after the 7th cannot be chosen; if the phone lets you, confirming answers "Créneau indisponible"<br>Nothing is confirmed | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC7-end-mobile.webp?raw=true" width="220"> | — |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/860/local/20261223T191404Z/images/AC7-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC2 is covered by tests; AC3 is covered by tests; AC4 is covered by tests; AC5 is covered by tests; AC6 is covered by tests; AC8 is covered by tests; AC9 is covered by tests.

<!-- bir-demo story=860 target=local run=20261223T191404Z head=995b02054d527b4709917830e76d876638537f1c -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
