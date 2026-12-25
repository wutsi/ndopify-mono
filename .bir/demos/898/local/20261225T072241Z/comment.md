## Demo — #898 npc: remove the "Confirmer" button from the requested visit on a mandate page
local · http://localhost:8081 · PR #902 @ `bd1cc74` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — A requested Visit card on a Search mandate has no confirmation · as busy-agent
**Couldn't replay on mobile** at step 1 ("As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30"): the demo has no Customer persona or proposal e-mail link — the mock serves no match accept or visit request, and its world has no requested visit: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30"): the demo has no Customer persona or proposal e-mail link — the mock serves no match accept or visit request, and its world has no requested visit: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30 | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. As the Agent, reload the mandate page and find the card under "À confirmer" | — | — |
| 3. Read the card, then add ?visit=<the requested Visit's id> to the page URL and reload | — | — |
| 4. Click the date and hour of the requested Visit | — | — |
| **Expect:** The card shows the date and hour, "À confirmer", "Sur place" or "Visite vidéo", and the countdown<br>The card has no "Confirmer la visite" nor "Déplacer la visite" button and no form, with or without ?visit= in the URL<br>The date and hour open the Visit page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC2 — A requested Visit card on a Listing mandate has no confirmation · as busy-agent
**Couldn't replay on mobile** at step 1 ("As the Customer of that Proposal's Search mandate, accept this property from the proposal e-mail and request an on-site visit for the day after tomorrow at 10h30"): the demo has no Customer persona or proposal e-mail link — the mock serves no match accept or visit request, and its world has no requested visit: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("As the Customer of that Proposal's Search mandate, accept this property from the proposal e-mail and request an on-site visit for the day after tomorrow at 10h30"): the demo has no Customer persona or proposal e-mail link — the mock serves no match accept or visit request, and its world has no requested visit: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. As the Customer of that Proposal's Search mandate, accept this property from the proposal e-mail and request an on-site visit for the day after tomorrow at 10h30 | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. As the Agent, reload the Listing mandate's page and find the Customer's card under "À confirmer" | — | — |
| 3. Read the card, then add ?visit=<the requested Visit's id> to the page URL and reload | — | — |
| 4. Click the date and hour of the requested Visit | — | — |
| **Expect:** The card shows the date and hour, "À confirmer", the medium and the countdown<br>The card has no "Confirmer la visite" nor "Déplacer la visite" button and no form, with or without ?visit= in the URL<br>The date and hour open the Visit page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC2-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/898/local/20261225T072241Z/images/AC2-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC3 is covered by tests; AC4 is covered by tests; AC5 is covered by tests; AC6 is covered by tests.

<!-- bir-demo story=898 target=local run=20261225T072241Z head=bd1cc741e56095c7fdc40c4677a34506539d359e -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
