## Demo — #845 npc: the visit fee does not auto-format as typed, and all editable money fields must auto-format
local · http://localhost:8081 · PR #847 @ `780fdd3` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — An agent sets the visit fee of a search mandate from its page · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. In the "Frais de visite" section, click "Modifier" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Type 5000 in "Frais de visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Click "Enregistrer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-3-desktop.webp?raw=true" width="360"> |
| 4. Click "Modifier" again, type the amount the mandate had before, and click "Enregistrer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-4-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-4-desktop.webp?raw=true" width="360"> |
| **Expect:** After the first save, the mandate page shows "Frais de visite enregistrés."<br>The "Frais de visite" section reads "Par visite" 5K FCFA<br>After the second save, the section shows the previous amount again (or "Aucun frais de visite" for 0)<br>"Termes du contrat" has no "Frais de visite" row | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/845/local/20261221T222607Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC2 is covered by tests; AC3 is covered by tests.

<!-- bir-demo story=845 target=local run=20261221T222607Z head=780fdd37558d0919d99c551831ac70838d527f24 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
