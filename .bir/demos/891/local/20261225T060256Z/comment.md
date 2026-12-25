## Demo — #891 dto, esignature, npc, server: the agent or the customer stops the next renewal before the end date
local · http://localhost:8081 · PR #900 @ `477c193` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — The mandate's agent stops the next renewal from the mandate page · as busy-agent
**Couldn't replay on mobile** at step 1 ("Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked, before its end date, and read the "Termes du contrat" section."): no signed mandate in the demo has auto-renewal on — the mock's contracts all answer auto-renewal off: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked, before its end date, and read the "Termes du contrat" section."): no signed mandate in the demo has auto-renewal on — the mock's contracts all answer auto-renewal off: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked, before its end date, and read the "Termes du contrat" section. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Click "Arrêter le renouvellement". | — | — |
| 3. Click "Annuler". | — | — |
| 4. Click "Arrêter le renouvellement" again, then confirm "Arrêter le renouvellement". | — | — |
| **Expect:** "Termes du contrat" shows "Renouvellement automatique" as "Activé", "Valable jusqu'au" with the end date, and the "Arrêter le renouvellement" button.<br>Clicking it shows the confirmation "Le renouvellement automatique sera arrêté. Le contrat prendra fin le <end date> et ne sera pas renouvelé. Cette décision ne peut pas être annulée." with "Annuler" and "Arrêter le renouvellement".<br>"Annuler" returns to the terms unchanged, still "Activé".<br>After confirming, the page shows "Le renouvellement automatique est arrêté.", "Renouvellement automatique" reads "Désactivé" without the green tag, "Valable jusqu'au" and the current term (Durée, Commission, Signé le, history) are unchanged, and no "Arrêter le renouvellement" remains.<br>The same at 390 px and 1440 px, without JavaScript. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC1-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC1-prototype-mobile.webp?raw=true" width="220"> | — |

### AC2 — The customer stops the next renewal from the e-signature contract page · as contract-party
**Couldn't replay on mobile** at step 1 ("Open the "Gérer mon contrat" link of the reminder e-mail (or the contract link), enter the customer's e-mail address and receive the code."): the demo's sign-in link signs the contract party in and serves no e-mail code (POST /v1/otp) — no signed contract has auto-renewal on either: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Open the "Gérer mon contrat" link of the reminder e-mail (or the contract link), enter the customer's e-mail address and receive the code."): the demo's sign-in link signs the contract party in and serves no e-mail code (POST /v1/otp) — no signed contract has auto-renewal on either: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the "Gérer mon contrat" link of the reminder e-mail (or the contract link), enter the customer's e-mail address and receive the code. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Enter the 6-digit code and read the contract page. | — | — |
| 3. Click "Arrêter le renouvellement", then "Annuler". | — | — |
| 4. Click "Arrêter le renouvellement" again and confirm "Arrêter le renouvellement". | — | — |
| 5. Open the link of another party's contract, signed in as this customer. | — | — |
| **Expect:** Signed in, the page shows "Renouvellement automatique" as "Activé", "Valable jusqu'au" with the end date, and an "Arrêter le renouvellement" section.<br>Clicking it shows the confirmation "Le renouvellement automatique sera arrêté. Le contrat prendra fin le <end date> et ne sera pas renouvelé. Cette décision ne peut pas être annulée." with "Annuler" and "Arrêter le renouvellement".<br>"Annuler" returns to the contract unchanged, still "Activé".<br>After confirming, the page shows "Le renouvellement automatique est arrêté.", "Renouvellement automatique" reads "Désactivé" without the green tag, "Valable jusqu'au" and the renewal history are unchanged, and the stop section is gone.<br>Another party's link shows "Contrat non disponible" and no contract data.<br>The same at 390 px and 1440 px, without JavaScript. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC2-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC2-prototype-mobile.webp?raw=true" width="220"> | — |

### AC3 — A stop that cannot apply is refused and a non-renewing contract offers no stop · as busy-agent
**Couldn't replay on mobile** at step 1 ("Open the mandate page and its stop confirmation in two tabs."): no signed mandate in the demo has auto-renewal on — the mandate page shows no stop action to open in a second tab: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Open the mandate page and its stop confirmation in two tabs."): no signed mandate in the demo has auto-renewal on — the mandate page shows no stop action to open in a second tab: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the mandate page and its stop confirmation in two tabs. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC3-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC3-1-desktop.webp?raw=true" width="360"> |
| 2. Confirm "Arrêter le renouvellement" in the first tab, then submit "Arrêter le renouvellement" in the second tab. | — | — |
| 3. Open the mandate page of a signed mandate contract sent without "Renouvellement automatique" and read "Termes du contrat". | — | — |
| 4. As the customer, open the contract page of the stopped contract and of the off contract. | — | — |
| **Expect:** The second tab's stop shows "Le renouvellement n'a pas pu être modifié. Réessayez." and the contract stays "Désactivé" with the same end date.<br>The off contract shows "Renouvellement automatique" as "Désactivé" and no "Arrêter le renouvellement" button on either page.<br>The stopped contract shows no "Arrêter le renouvellement" on either page. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC3-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC3-prototype-mobile.webp?raw=true" width="220"> | — |

### AC4 — A stop e-mails the other side · as busy-agent
**Couldn't replay on mobile** at step 1 ("Confirm "Arrêter le renouvellement" on a signed contract with auto-renewal on, then read the customer's mailbox."): no signed mandate in the demo has auto-renewal on — the mandate page shows no stop action, and the mock sends no e-mail: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Confirm "Arrêter le renouvellement" on a signed contract with auto-renewal on, then read the customer's mailbox."): no signed mandate in the demo has auto-renewal on — the mandate page shows no stop action, and the mock sends no e-mail: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Confirm "Arrêter le renouvellement" on a signed contract with auto-renewal on, then read the customer's mailbox. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC4-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC4-1-desktop.webp?raw=true" width="360"> |
| 2. As the customer (the contract-party account), stop the next renewal of another signed contract with auto-renewal on from its contract page, then read the agent's mailbox. | — | — |
| **Expect:** The customer receives an e-mail whose subject names "Renouvellement automatique arrêté pour votre contrat", naming the agent, the contract type and number, "Le contrat prendra fin le <end date> et ne sera pas renouvelé." and a "Gérer mon contrat" button opening the contract page.<br>The agent receives an e-mail whose subject names "Renouvellement automatique arrêté par votre client", naming the customer, the contract type and number, the same end-date sentence and a "Voir le mandat" button opening the mandate page's "Termes du contrat". | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC4-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC4-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/891/local/20261225T060256Z/images/AC4-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC5 is covered by tests; AC6 is covered by tests.

<!-- bir-demo story=891 target=local run=20261225T060256Z head=477c193b3e23fba7932cf463d5f6701899001d -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
