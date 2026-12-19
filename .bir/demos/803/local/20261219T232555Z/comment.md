## Demo — #803 npc: refine the agent profile's WhatsApp contact and section headings
local · http://localhost:8081 · PR #804 @ `a18a1f7` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC2 — The WhatsApp action sits in the identity column below the sectors · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Open Partner Central on TEST and sign in. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Open another agent's profile whose agent has a WhatsApp number (or your own profile from the account menu). | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-2-desktop.webp?raw=true" width="360"> |
| 3. Look at the profile header at desktop width (1440 px), then at 768, 390 and 320 px (narrow the browser window). | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-3-desktop.webp?raw=true" width="360"> |
| 4. Compare with the approved prototype page docs/prototype/partner-central/v2/agent.html (own profile: docs/prototype/partner-central/v2/agent-own.html). | — | — |
| **Expect:** The WhatsApp action sits in the same column as the agent's name, below the sector chips.<br>At 390 and 320 px the action spans the full width of the identity column.<br>At 768 and 1440 px the action is left-aligned with the name at its natural width.<br>The action is visible and clickable, does not overlap or truncate the name, meta, since line or sector chips, and the page has no horizontal scroll at 320, 390, 768 or 1440 px. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC2-prototype-mobile.webp?raw=true" width="220"> | — |

### AC4 — The listings section heading reads « Annonces » on every agent profile · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Open Partner Central on TEST and sign in. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-1-desktop.webp?raw=true" width="360"> |
| 2. Open an agent profile whose agent has at least one published listing. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-2-desktop.webp?raw=true" width="360"> |
| 3. Look at the listings section below Performance at 390 px and at 1440 px. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-3-desktop.webp?raw=true" width="360"> |
| 4. Compare with the approved prototype page docs/prototype/partner-central/v2/agent.html. | — | — |
| **Expect:** The listings section heading reads « Annonces », never « Ses annonces ».<br>A visible gap separates the « Annonces » heading from the first listing card at 390 px and 1440 px. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/803/local/20261219T232555Z/images/AC4-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC1 is covered by tests; AC3 is covered by tests; AC5 is covered by tests.

<!-- bir-demo story=803 target=local run=20261219T232555Z head=a18a1f7641332d6defd546059c7ec7f2ce676b73 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
