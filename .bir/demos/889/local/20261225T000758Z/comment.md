## Demo — #889 dto, npc, server: auto-renewal is chosen at contract send and written in the contract
local · http://localhost:8081 · PR #897 @ `b813321` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — The send page offers auto-renewal, off by default · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Open the mandate page of a mandate whose contract can be sent, then click "Envoyer au client" (or "Renvoyer") | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Read the duration field, the checkbox below it and the block "Ce que le client signera" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| **Expect:** A "Renouvellement automatique" checkbox sits next to the duration, unchecked, with the helper text "Le mandat sera renouvelé automatiquement pour la même durée à chaque échéance. Vous ou le client pourrez arrêter le renouvellement avant l'échéance."<br>"Ce que le client signera" has a "Durée du mandat" row reading "Le présent mandat est conclu pour une durée de 6 mois, à compter de la date de sa signature." with no "Il est renouvelé tacitement..." sentence<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC2 — Ce que le client signera follows the duration and the option · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Disable JavaScript, open the send page and read the "Durée du mandat" row in "Ce que le client signera" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Change "Durée du mandat" to "3 mois" and read the row again | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-2-desktop.webp?raw=true" width="360"> |
| 3. Tick "Renouvellement automatique" and read the row again | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-3-desktop.webp?raw=true" width="360"> |
| 4. Untick it and read the row again | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-4-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-4-desktop.webp?raw=true" width="360"> |
| 5. Tick it again, set "Commission" to "25" and click "Envoyer au client" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-5-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-5-desktop.webp?raw=true" width="360"> |
| **Expect:** With 6 mois and the box unticked the row reads "Le présent mandat est conclu pour une durée de 6 mois, à compter de la date de sa signature." and carries no "Il est renouvelé tacitement..." sentence<br>With 3 mois the row reads "durée de 3 mois, à compter de la date de sa signature."<br>Ticked, the row adds "Il est renouvelé tacitement pour cette même durée à chaque échéance, sauf opposition de l'une des parties notifiée avant l'échéance."; unticked, the sentence disappears<br>After the invalid commission the page shows the commission error under its field, keeps "3 mois" and the ticked box, and the row still shows the 3-month renewal clause<br>The row does not move the fields below it when the duration changes or the box is ticked or unticked<br>The same at 390 px and 1440 px | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC2-prototype-mobile.webp?raw=true" width="220"> | — |

### AC3 — The option is saved with the contract and reopens on the send page · as busy-agent

| Step | mobile | desktop |
|---|---|---|
| 1. Open the send page, tick "Renouvellement automatique", keep the commission valid and click "Envoyer au client" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-1-desktop.webp?raw=true" width="360"> |
| 2. On the mandate page click "Renvoyer" and read the checkbox and "Ce que le client signera" | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-2-desktop.webp?raw=true" width="360"> |
| 3. Untick "Renouvellement automatique", click "Renvoyer", then click "Renvoyer" again and read the checkbox and the clause | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-3-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-3-desktop.webp?raw=true" width="360"> |
| **Expect:** After the first send, reopening the send page shows "Renouvellement automatique" checked and the clause with the renewal sentence<br>After unticking and resending, reopening shows the box unchecked and the clause with no renewal sentence | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/889/local/20261225T000758Z/images/AC3-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC4 is covered by tests; AC5 is covered by tests.

<!-- bir-demo story=889 target=local run=20261225T000758Z head=b813321268df64cf6294521d0c4f51b21ca221df -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
