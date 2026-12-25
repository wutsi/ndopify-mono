## Demo — #890 dto, esignature, npc, server: a signed contract renews at its end date and shows its renewal history
local · http://localhost:8081 · PR #899 @ `c73d80b` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC5 — The mandate page shows the auto-renewal state, end date and renewal history · as busy-agent
**Couldn't replay on mobile** at step 1 ("Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked and read the "Termes du contrat" section."): no signed mandate in the demo has auto-renewal on — the mock's contracts all answer auto-renewal off: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked and read the "Termes du contrat" section."): no signed mandate in the demo has auto-renewal on — the mock's contracts all answer auto-renewal off: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Open the mandate page of a signed mandate contract sent with "Renouvellement automatique" ticked and read the "Termes du contrat" section. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC5-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC5-1-desktop.webp?raw=true" width="360"> |
| 2. Open the mandate page of a signed mandate contract sent without it and read the same section. | — | — |
| 3. Open the mandate page of a mandate that is closed or cancelled and whose contract was signed, and read the section. | — | — |
| **Expect:** The first mandate shows "Renouvellement automatique" as "Activé" with a green tag, and "Valable jusqu'au" with the contract's end date.<br>The second shows "Renouvellement automatique" as "Désactivé" without the green tag, and no "Historique des renouvellements" row.<br>The ended mandate shows "Désactivé" and the note "Le mandat est terminé : le contrat ne sera pas renouvelé.".<br>The rest of the page (Durée, Commission, Signé le, actions) is unchanged, at 390 px and 1440 px. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC5-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC5-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC5-prototype-mobile.webp?raw=true" width="220"> | — |

### AC6 — The customer sees the same on the signed contract page in the e-signature portal · as contract-party
**Couldn't replay on mobile** at step 1 ("While signed out, open the contract link of a signed mandate contract (the "Gérer mon contrat" link the renewal e-mail carries), enter the customer's e-mail address and receive the code."): the demo's sign-in link signs the contract party in and it serves no e-mail code (POST /v1/otp): see its last screenshot.
**Couldn't replay on desktop** at step 1 ("While signed out, open the contract link of a signed mandate contract (the "Gérer mon contrat" link the renewal e-mail carries), enter the customer's e-mail address and receive the code."): the demo's sign-in link signs the contract party in and it serves no e-mail code (POST /v1/otp): see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. While signed out, open the contract link of a signed mandate contract (the "Gérer mon contrat" link the renewal e-mail carries), enter the customer's e-mail address and receive the code. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC6-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC6-1-desktop.webp?raw=true" width="360"> |
| 2. Enter the 6-digit code received in that mailbox and read the page. | — | — |
| 3. Open the same page signed in with a link of another party's contract, and with a link of a contract still awaiting signature. | — | — |
| **Expect:** Signed out, the page shows only "Retrouver mon contrat" then "Saisissez votre code" and nothing of the contract.<br>Signed in, the page shows "Le contrat" with the contract type, reference, "Signé le", "Renouvellement automatique" as "Activé" or "Désactivé" matching the mandate page, and "Valable jusqu'au" with the end date; a closed or cancelled mandate shows "Désactivé" and "Le mandat est terminé : le contrat ne sera pas renouvelé.".<br>Another party's link or an unsigned contract shows "Contrat non disponible" and "Utilisez le lien reçu par e-mail pour ouvrir votre contrat." with no contract data.<br>The page works at 390 px and 1440 px without JavaScript. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC6-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC6-end-desktop.webp?raw=true" width="360"> |
| Prototype | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/890/local/20261225T012619Z/images/AC6-prototype-mobile.webp?raw=true" width="220"> | — |

Not replayed: AC1 is covered by tests; AC2 is covered by tests; AC3 is covered by tests; AC4 is covered by tests; AC7 is covered by tests; AC8 is covered by tests.

<!-- bir-demo story=890 target=local run=20261225T012619Z head=c73d80bc3228462948c4b1bf3ebf11264327e566 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
