## Demo — #893 npc: the requested visit card on the home page shows two CTAs while its form is open
local · http://localhost:8081 · PR #901 @ `b5e9b97` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — Confirm the requested slot from the home card · as busy-agent
**Couldn't replay on mobile** at step 1 ("As a Customer of one of your mandates, open the link of a proposal e-mail, accept the property and request an on-site visit for the day after tomorrow at 10h30"): the demo has no Customer persona or proposal e-mail link — the mock serves no match accept or visit request (501), and its world has no requested visit: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("As a Customer of one of your mandates, open the link of a proposal e-mail, accept the property and request an on-site visit for the day after tomorrow at 10h30"): the demo has no Customer persona or proposal e-mail link — the mock serves no match accept or visit request (501), and its world has no requested visit: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. As a Customer of one of your mandates, open the link of a proposal e-mail, accept the property and request an on-site visit for the day after tomorrow at 10h30 | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/893/local/20261225T065117Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/893/local/20261225T065117Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. As the Agent, open the Espace agent home and find the requested visit card under "Visites" > "À confirmer" | — | — |
| 3. On desktop, check the card is two columns with "Confirmer la visite" on the right; on a phone, check it is two rows with the button below on the right | — | — |
| 4. Click "Confirmer la visite" | — | — |
| 5. Without changing the day or the time, click the form's "Confirmer la visite" | — | — |
| **Expect:** A form opens in the card with the requested day in a date field and 10h30 chosen, while the card's "Confirmer la visite" button is hidden<br>The form's only submit reads "Confirmer la visite", with "Retour" beside it<br>The page stays on the Espace agent home at "Visites"<br>The message "Visite confirmée" names the Customer, the date with its year, and 10:30<br>The card shows "Confirmée" and has no button | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/893/local/20261225T065117Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/893/local/20261225T065117Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/893/local/20261225T065117Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC2 is covered by tests; AC3 is covered by tests; AC4 is covered by tests; AC5 is covered by tests.

<!-- bir-demo story=893 target=local run=20261225T065117Z head=b5e9b97fb1d83a658c1a731625b1ebbda40e0785 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
