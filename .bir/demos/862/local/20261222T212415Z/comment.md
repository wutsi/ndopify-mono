## Demo — #862 npc: schedule a visit from an interested Buyer's Proposal card on the Listing mandate
local · http://localhost:8081 · PR #868 @ `9f08a42` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — The eligible Proposal card offers Planifier une visite · as busy-agent
**Couldn't replay on mobile** at step 3 ("Find the Proposal card of that accepted Buyer"): no accepted Buyer's Proposal card — the Listing mandate's only card is En attente: see its last screenshot.
**Couldn't replay on desktop** at step 3 ("Find the Proposal card of that accepted Buyer"): no accepted Buyer's Proposal card — the Listing mandate's only card is En attente: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the Listing mandate page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Scroll to "Suivi des correspondances" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Find the Proposal card of that accepted Buyer | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-3-desktop.webp?raw=true" width="360"> |
| **Expect:** The card shows "Aucune visite" with the calendar icon<br>The card shows "Planifier une visite" in the same compact light-blue style as on the Buyer's Search mandate<br>No other visit block appears on that card | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC2 — The schedule page opens with that Property and returns to the card · as busy-agent
**Couldn't replay on mobile** at step 1 ("On the accepted Buyer's Proposal card, click "Planifier une visite""): no "Planifier une visite" link — the Listing mandate has no accepted Buyer's Proposal card: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("On the accepted Buyer's Proposal card, click "Planifier une visite""): no "Planifier une visite" link — the Listing mandate has no accepted Buyer's Proposal card: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. On the accepted Buyer's Proposal card, click "Planifier une visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Read the selected Property on the schedule page | — | — |
| 3. Click "← Mandat" | — | — |
| 4. On the Listing mandate page, click "Planifier une visite" again, then click "Annuler" | — | — |
| **Expect:** The schedule page is the Buyer's Search mandate and names the Buyer<br>"Bien accepté par le client" shows that Property preselected<br>"← Mandat" and "Annuler" both return to the Listing mandate at that Proposal card | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC2-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC2-prototype-mobile.webp?raw=true" width="220"> | — |

### AC3 — Booking a Visit returns to the Proposal card with the Visit · as busy-agent
**Couldn't replay on mobile** at step 1 ("On the accepted Buyer's Proposal card, click "Planifier une visite""): no "Planifier une visite" link — the Listing mandate has no accepted Buyer's Proposal card: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("On the accepted Buyer's Proposal card, click "Planifier une visite""): no "Planifier une visite" link — the Listing mandate has no accepted Buyer's Proposal card: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. On the accepted Buyer's Proposal card, click "Planifier une visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC3-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC3-1-desktop.webp?raw=true" width="360"> |
| 2. Choose a day, an hour and "Sur place" | — | — |
| 3. Click "Confirmer la visite" | — | — |
| **Expect:** The page is the Listing mandate page, at that Proposal card<br>The outcome message "Visite planifiée" appears<br>The Proposal card shows the booked Visit as "Confirmée" with its date, hour and "Sur place"<br>The card no longer shows "Aucune visite" nor "Planifier une visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC3-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/862/local/20261222T212415Z/images/AC3-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC4 is covered by tests; AC5 is covered by tests; AC6 is covered by tests; AC7 is covered by tests; AC8 is covered by tests.

<!-- bir-demo story=862 target=local run=20261222T212415Z head=9f08a424697bc10f6346292540b213193bf241d3 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
