## Demo — #887 npc: move cancelling a visit to the danger zone on the visit page
local · http://localhost:8081 · PR #896 @ `0bf7735` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — A confirmed visit shows the danger zone as its last section · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Open the Visit page from the Espace agent home or from a Mandate | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Scroll to the bottom of the page and read the last section | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Open the same page on a phone and read it again | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-3-desktop.webp?raw=true" width="360"> |
| **Expect:** The last section is headed "Annuler la visite" and says the Visit will be cancelled and the Customer told by e-mail<br>It has one danger-style link "Annuler la visite"<br>The CONFIRMED panel has no cancel link or form<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC2 — A visit in its check-in window keeps the danger zone and only the no-show choice · as busy-agent
**Couldn't replay on mobile** at step 2 ("Wait until 15 minutes after the scheduled time, reload the page and scroll down"): the demo has no visit in its check-in window — its only visit is confirmed 2 days out: see its last screenshot.
**Couldn't replay on desktop** at step 2 ("Wait until 15 minutes after the scheduled time, reload the page and scroll down"): the demo has no visit in its check-in window — its only visit is confirmed 2 days out: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the Visit page before 15 minutes after the scheduled time and scroll down | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Wait until 15 minutes after the scheduled time, reload the page and scroll down | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC2-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC2-2-desktop.webp?raw=true" width="360"> |
| 3. Open "Un problème avec cette visite ?" | — | — |
| **Expect:** In both moments the last section is the danger zone headed "Annuler la visite", with its link<br>The action panel has no cancel option or form<br>Before the threshold "Un problème avec cette visite ?" is not shown<br>From the threshold it offers only the no-show choice, which opens "Déclarer l'absence"<br>For a video Visit the choice reads "Le client ne répond pas"; for an on-site Visit "Le client est absent ou ne répond pas"<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC2-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC2-prototype-mobile.webp?raw=true" width="220"> | — |

### AC3 — The danger zone opens its confirmation in place · as busy-agent
**Couldn't replay on mobile** at step 3 ("Turn JavaScript off in the browser, reload the page and click \"Annuler la visite\" again"): this browser session cannot turn JavaScript off: see its last screenshot.
**Couldn't replay on desktop** at step 3 ("Turn JavaScript off in the browser, reload the page and click \"Annuler la visite\" again"): this browser session cannot turn JavaScript off: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Scroll to the last section and click "Annuler la visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-1-desktop.webp?raw=true" width="360"> |
| 2. Read the confirmation, then click "Retour" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-2-desktop.webp?raw=true" width="360"> |
| 3. Turn JavaScript off in the browser, reload the page and click "Annuler la visite" again | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-3-desktop.webp?raw=true" width="360"> |
| 4. Turn JavaScript back on, reload the page, click "Annuler la visite" and submit "Annuler la visite" | — | — |
| **Expect:** With JavaScript on, the confirmation replaces the link in the same section without leaving the page and focus is in "Raison"<br>In both modes the section keeps its single "Annuler la visite" heading, with no second title, an optional "Raison", "Retour" and a danger-style "Annuler la visite" submit<br>"Retour" brings the link back<br>Submitting shows "Visite annulée : le client est prévenu par e-mail." and the Visit becomes "Annulée"<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC3-prototype-mobile.webp?raw=true" width="220"> | — |

### AC5 — The danger zone keeps the origin from the home and a mandate · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Open a CONFIRMED Visit from the Espace agent home's "Visites" section | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-1-desktop.webp?raw=true" width="360"> |
| 2. Follow the danger-zone "Annuler la visite" link, read the confirmation, then click "Retour" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-2-desktop.webp?raw=true" width="360"> |
| 3. Open the same Visit from a Mandate's "Suivi des correspondances" and repeat | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-3-desktop.webp?raw=true" width="360"> |
| **Expect:** The top "← Accueil" or "← Mandat" link and the danger-zone confirmation and "Retour" keep the same origin<br>Following the link, the confirmation and Retour never send the Agent to another origin<br>The same on a phone | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/887/local/20261224T235746Z/images/AC5-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC4 is covered by tests; AC6 is covered by tests; AC7 is covered by tests; AC8 is covered by tests.

<!-- bir-demo story=887 target=local run=20261224T235746Z head=0bf77357a360e6228dd45e30ec2af6cb52f79ffc -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
