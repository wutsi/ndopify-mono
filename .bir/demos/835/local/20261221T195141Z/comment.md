## Demo — #835 server, partner-central: move the visit fee from the contract to the mandate
local · http://localhost:8081 · PR #843 @ `2e43713` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — An agent sets the visit fee of a search mandate from its page · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. In the "Frais de visite" section, click "Modifier" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Type 5000 in "Frais de visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Click "Enregistrer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-3-desktop.webp?raw=true" width="360"> |
| 4. Click "Modifier" again, type the amount the mandate had before, and click "Enregistrer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-4-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-4-desktop.webp?raw=true" width="360"> |
| **Expect:** After the first save, the mandate page shows "Frais de visite enregistrés."<br>The "Frais de visite" section reads "Par visite" 5K FCFA<br>After the second save, the section shows the previous amount again (or "Aucun frais de visite" for 0)<br>"Termes du contrat" has no "Frais de visite" row | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC3 — A listing mandate whose listing is published shows its fee locked · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Look at the "Frais de visite" section | — | — |
| 2. Open /mandates/<the same id>/visit-fee in the address bar | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC3-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC3-2-desktop.webp?raw=true" width="360"> |
| **Expect:** The section shows the fee (or "Aucun frais de visite") and has no "Modifier"<br>Opening the visit-fee page lands back on the mandate page, with no form | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC3-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/835/local/20261221T195141Z/images/AC3-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC2 is covered by tests; AC4 is covered by tests; AC5 is covered by tests; AC6 is covered by tests; AC7 is covered by tests; AC8 starts on server; AC9 is covered by tests.

<!-- bir-demo story=835 target=local run=20261221T195141Z head=2e43713cb37f10739f18d9266a2e1dffd84f70b4 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
