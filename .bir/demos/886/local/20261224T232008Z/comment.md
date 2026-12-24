## Demo — #886 npc, web: hide the visit fee from the agent and public pages
local · http://localhost:8081 · PR #895 @ `18cbab3` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — The Partner Central mandate page has no visit fee · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Open the mandate page of a mandate that carries a stored visit fee | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Read the page between "Termes du contrat", "Co-courtage" and "L'annonce", then the whole page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Repeat on a mandate with no stored fee | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-3-desktop.webp?raw=true" width="360"> |
| **Expect:** No "Frais de visite" section, no "Modifier" link for a fee and no visit-fee wording anywhere, not even "Aucun frais de visite"<br>"Termes du contrat", "Co-courtage", "L'annonce", the matches and every other section and action are unchanged<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC2 — The Partner Central visit page states no fee · as busy-agent
**Couldn't replay on mobile** at step 3 ("Open an ended visit of the same mandate and read the same block"): the demo has no ended visit — its only visit is confirmed: see its last screenshot.
**Couldn't replay on desktop** at step 3 ("Open an ended visit of the same mandate and read the same block"): the demo has no ended visit — its only visit is confirmed: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the visit page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Read the block under the visit type | — | — |
| 3. Open an ended visit of the same mandate and read the same block | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC2-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC2-3-desktop.webp?raw=true" width="360"> |
| **Expect:** No fee line, neither an amount nor "Aucun frais de visite"<br>The listing card, the visit type, the status panels and every action are unchanged<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC2-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC2-prototype-mobile.webp?raw=true" width="220"> | — |

### AC3 — The direct visit-fee page is no longer reachable · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Type the address in the browser's address bar | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC3-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC3-1-desktop.webp?raw=true" width="360"> |
| 2. Read the page | — | — |
| **Expect:** The app's "Page introuvable" page shows, with "Retour à l'espace agent"<br>No "Frais de visite" form, no field and no visit-fee wording<br>No redirect to the mandate page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC3-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC3-prototype-mobile.webp?raw=true" width="220"> | — |

### AC4 — The public match page states no fee · as contract-party
**Couldn't replay on mobile** at step 1 ("Open the match link"): the local demo has no TEST match link — the demo does not serve the match link page: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Open the match link"): the local demo has no TEST match link — the demo does not serve the match link page: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the match link | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC4-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC4-1-desktop.webp?raw=true" width="360"> |
| 2. Read the conditions note under the listing | — | — |
| 3. On an accepted match whose mandate is approved, read the hint under "Demander une visite" | — | — |
| **Expect:** The conditions note reads "Les visites sont organisées par votre agent." with no fee sentence and no "Aucun frais de visite"<br>The price-card hint reads "<Agent> vous confirme la date par e-mail." with no fee sentence<br>The answers, "Demander une visite" and the visit flow are unchanged<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC4-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC4-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC4-prototype-mobile.webp?raw=true" width="220"> | — |

### AC5 — The public visit-request form and confirmation popups state no fee · as contract-party
**Couldn't replay on mobile** at step 1 ("On a proposed match, click \"Ça m'intéresse\" and read the confirmation popup"): the local demo has no TEST match link — the demo does not serve the match link page: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("On a proposed match, click \"Ça m'intéresse\" and read the confirmation popup"): the local demo has no TEST match link — the demo does not serve the match link page: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. On a proposed match, click "Ça m'intéresse" and read the confirmation popup | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC5-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC5-1-desktop.webp?raw=true" width="360"> |
| 2. Close it, open the same page with the accepted state, click "Demander une visite" and read the form | — | — |
| **Expect:** Neither the popup nor the form carries fee wording, not even "Aucun frais de visite"<br>The popup keeps its title, listing, price, "Planifier une visite" or "Contacter <Agent> sur WhatsApp", and "Fermer"<br>The form keeps its visit type, day, hour, note, contact line and "Envoyer la demande"<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC5-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC5-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC5-prototype-mobile.webp?raw=true" width="220"> | — |

### AC6 — The public visit page states no fee · as contract-party
**Couldn't replay on mobile** at step 1 ("Open the visit link"): the local demo has no TEST visit link — the demo does not serve the visit link page: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Open the visit link"): the local demo has no TEST visit link — the demo does not serve the visit link page: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the visit link | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC6-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC6-1-desktop.webp?raw=true" width="360"> |
| 2. Read the summary under the listing and the agent | — | — |
| 3. Open an ended visit link and read the same place | — | — |
| **Expect:** No fee notice, neither an amount nor "Aucun frais de visite"<br>The listing, the agent, the status block and every action are unchanged<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC6-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC6-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/886/local/20261224T232008Z/images/AC6-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC7 is covered by tests; AC8 is covered by tests.

<!-- bir-demo story=886 target=local run=20261224T232008Z head=18cbab3ae07e55027f9f3268885e9135ba169978 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
