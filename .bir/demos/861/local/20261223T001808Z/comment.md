## Demo — #861 server: attach a calendar event to visit e-mails
local · http://localhost:8081 · PR #872 @ `0eb6c75` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — Visit confirmation and reminder e-mails carry the visit calendar · as busy-agent
**Couldn't replay on mobile** at step 2 ("Book a future On-site Visit for that match, then read the agent's confirmation e-mail and open its attachments."): the mock has no visit booking (501) or mailbox: see its last screenshot.
**Couldn't replay on desktop** at step 2 ("Book a future On-site Visit for that match, then read the agent's confirmation e-mail and open its attachments."): the mock has no visit booking (501) or mailbox: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. With an agent account whose mailbox you can read, open a published Listing with an accepted match and no open Visit. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/861/local/20261223T001808Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/861/local/20261223T001808Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Book a future On-site Visit for that match, then read the agent's confirmation e-mail and open its attachments. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/861/local/20261223T001808Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/861/local/20261223T001808Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Open the `visite-<id>.ics` attachment in a calendar. | — | — |
| **Expect:** The agent's confirmation e-mail carries a `visite-<id>.ics` attachment of type `text/calendar` with `method=PUBLISH`.<br>The calendar shows a one-hour event on the Visit's scheduled date and time, titled `Visite : <Listing title>` with description `Visite sur place du bien <Listing title>.`.<br>The event's location is the Listing's neighbourhood and city, with `près de <landmark>`, and no exact address or Check-in code appears in the event.<br>The event's organizer is the Tenant's name and the platform sender address. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/861/local/20261223T001808Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/861/local/20261223T001808Z/images/AC1-end-desktop.webp?raw=true" width="360"> |

Not replayed: AC2 is covered by tests; AC3 is covered by tests; AC4 is covered by tests; AC5 is covered by tests.

<!-- bir-demo story=861 target=local run=20261223T001808Z head=0eb6c75add2d93612f9a5880616689f70d4feba1 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
