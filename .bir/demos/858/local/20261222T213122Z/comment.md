## Demo — #858 server: e-mail the property owner when a visit is confirmed, cancelled or rescheduled
local · http://localhost:8081 · PR #867 @ `b355d46` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — Owner receives a confirmation e-mail for every scheduled visit on their listing · as busy-agent
**Couldn't replay on mobile** at step 2 ("Book a future Visit for that match (on-site or video), either from the mandate's visits page or by confirming a requested Visit."): the mock does not serve visit scheduling (POST /v1/matches/6007/visits): see its last screenshot.
**Couldn't replay on desktop** at step 2 ("Book a future Visit for that match (on-site or video), either from the mandate's visits page or by confirming a requested Visit."): the mock does not serve visit scheduling (POST /v1/matches/6007/visits): see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. With an agent account whose Listing's Owner mailbox you can read, open a published Listing with an accepted match and no open visit. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Book a future Visit for that match (on-site or video), either from the mandate's visits page or by confirming a requested Visit. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Read the Owner's confirmation e-mail in that mailbox. | — | — |
| **Expect:** The Owner receives an e-mail with subject `Une visite de votre bien est confirmée le <dd/MM/yyyy> · mandat <listing mandate id>` using the Listing mandate's number.<br>The e-mail names the Listing, the tenant-formatted Visit date and time, and the Visit type (`Sur place` or `Visite vidéo`).<br>The e-mail is signed with the Listing agent's name and WhatsApp contact and shows the reply button; it contains no button or link to a Visit page.<br>It contains no visiting customer name, e-mail, WhatsApp, check-in code, note or exact address. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC1-end-desktop.webp?raw=true" width="360"> |

### AC2 — Owner receives a cancellation e-mail for a scheduled visit while the listing mandate is live · as busy-agent
**Couldn't replay on mobile** at step 2 ("Read the Owner's cancellation e-mail."): the local demo has no mailbox; e-mails exist only on TEST: see its last screenshot.
**Couldn't replay on desktop** at step 2 ("Read the Owner's cancellation e-mail."): the local demo has no mailbox; e-mails exist only on TEST: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. With a confirmed Visit on a Listing whose Owner mailbox you can read, open the Visit page and cancel it as its agent (or have the visiting customer cancel it). | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Read the Owner's cancellation e-mail. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC2-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC2-2-desktop.webp?raw=true" width="360"> |
| 3. Cancel a Visit that was only requested (never scheduled) and read that the Owner mailbox receives nothing new. | — | — |
| **Expect:** The Owner receives an e-mail with subject `La visite de votre bien du <dd/MM/yyyy> est annulée · mandat <listing mandate id>` using the Listing mandate's number.<br>The e-mail names the Listing, the tenant-formatted Visit date and time, and the Visit type.<br>It names no cancellation actor or reason and no visiting customer detail, and has no Visit-page button or link.<br>Cancelling a never-scheduled Visit sends the Owner no e-mail. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/858/local/20261222T213122Z/images/AC2-end-desktop.webp?raw=true" width="360"> |

Not replayed: AC3 is covered by tests; AC4 is covered by tests; AC5 is covered by tests.

<!-- bir-demo story=858 target=local run=20261222T213122Z head=b355d46f6efdce37469922b3bf31b4609190174f -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
