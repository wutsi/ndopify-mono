## Demo — #905 demo: the busy agent's visit requests to confirm
local · http://localhost:8081 · PR #906 @ `60489e7` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — The Espace agent home shows two Visits to confirm, one bookable and one to move · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Read the summary at the top of the page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Read the cards under "Visites" > "À confirmer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Read the rest of "Visites" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-3-desktop.webp?raw=true" width="360"> |
| **Expect:** The summary counts 2 "visites à confirmer"<br>The first card is for "Marc Locataire (démo)", today at 14:30, "Sur place · Appartement 2 chambres · Akwa", with the time left to confirm and the button "Déplacer la visite"<br>The second card is for "Marc Locataire (démo)", three days ahead at 10:30, "Sur place · Appartement 2 chambres · Bonapriso", with the time left to confirm and the button "Confirmer la visite"<br>Each card names the listing's agent "Jean Collègue (démo)"<br>The Visit in Bonanjo is still "Confirmée", two days ahead at 10:00 | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC1-end-desktop.webp?raw=true" width="360"> |

### AC2 — Confirming either Visit from its home card shows the success message and saves nothing · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. On the Bonapriso card, click "Confirmer la visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Without changing the day or the time, click the form's "Confirmer la visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-2-desktop.webp?raw=true" width="360"> |
| 3. On the Akwa card, click "Déplacer la visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-3-desktop.webp?raw=true" width="360"> |
| 4. Without changing the day or the time, click the form's "Confirmer la visite" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-4-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-4-desktop.webp?raw=true" width="360"> |
| **Expect:** The Bonapriso form opens with the requested day and 10h30 chosen<br>The message "Visite confirmée" names "Marc Locataire (démo)", the requested date and 10:30<br>The Akwa form opens with tomorrow and 14h30 chosen<br>The message "Visite confirmée" names "Marc Locataire (démo)", tomorrow's date and 14:30<br>After each confirmation, both cards are still under "À confirmer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC2-end-desktop.webp?raw=true" width="360"> |

### AC3 — A requested Visit's page can be confirmed or refused, and stays to confirm · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Read the page | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-1-desktop.webp?raw=true" width="360"> |
| 2. Click "Confirmer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-2-desktop.webp?raw=true" width="360"> |
| 3. Open /visits/8002 again, click "Refuser la demande…", then "Refuser la demande" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-3-desktop.webp?raw=true" width="360"> |
| **Expect:** The page reads "À confirmer", "Sur place", the date three days ahead at 10:30 and the message "Je viendrai avec ma compagne."<br>Confirming opens the rental search's page with "Visite confirmée"<br>Refusing shows "Demande refusée"<br>The Visit's page still reads "À confirmer" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC3-end-desktop.webp?raw=true" width="360"> |

### AC4 — The rental search shows both Visits to confirm and its grown counts · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Read the activity line | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC4-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC4-1-desktop.webp?raw=true" width="360"> |
| 2. Read "Suivi des correspondances" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC4-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC4-2-desktop.webp?raw=true" width="360"> |
| **Expect:** The activity line reads "7 biens · 4 intéressés · 3 visites · 2 offres"<br>The group "À confirmer" counts 2 cards, the one in Akwa then the one in Bonapriso<br>The card in Bonanjo with the draft offer still shows its confirmed Visit | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC4-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/905/local/20261225T195626Z/images/AC4-end-desktop.webp?raw=true" width="360"> |

Not replayed: AC5 is covered by tests; AC6 is covered by tests.

<!-- bir-demo story=905 target=local run=20261225T195626Z head=60489e7043c0ef72654bdc3a19bc63cdf1513fad -->

---
🤖 presenter · anthropic/claude-opus-5-6 · via Claude Code
<!-- ai-agent: presenter; ai-model: anthropic/claude-opus-5-6; ai-harness: claude -->
