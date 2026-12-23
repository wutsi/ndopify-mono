## Demo — #878 server: add native calendar invitations to visit e-mails
local · http://localhost:8081 · PR #880 @ `bece80c` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — Visit e-mails show the native calendar card and add the Visit in one tap · as busy-agent
**Couldn't replay on mobile** at step 2 ("Book a future On-site Visit for that match, then open the agent's confirmation e-mail in Gmail, Outlook or Yahoo."): the mock has no visit booking and Gmail/Outlook/Yahoo is outside the allowed origins: see its last screenshot.
**Couldn't replay on desktop** at step 2 ("Book a future On-site Visit for that match, then open the agent's confirmation e-mail in Gmail, Outlook or Yahoo."): the mock has no visit booking and Gmail/Outlook/Yahoo is outside the allowed origins: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. With an agent account whose mailbox you can read, open a published Listing with an accepted match and no open Visit. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Book a future On-site Visit for that match, then open the agent's confirmation e-mail in Gmail, Outlook or Yahoo. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC1-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC1-2-desktop.webp?raw=true" width="360"> |
| 3. Check the calendar card shown in the message, click "Add to calendar", then open the calendar. | — | — |
| 4. When the 24 h reminder arrives, open it too. | — | — |
| **Expect:** The confirmation e-mail shows the native calendar card (Add to calendar / Accept / Maybe / Decline) and no visite-<id>.ics attachment.<br>Adding it creates one one-hour event on the Visit's scheduled date and time, titled "Visite : <Listing title>" with description "Visite sur place du bien <Listing title>.".<br>The event's location is the Listing's neighbourhood and city with "près de <landmark>", and its organizer is the Tenant's name and sender address; no exact address or Check-in code appears.<br>The 24 h reminder shows the same event, does not create a second event, and does not ask for a reply. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC1-end-desktop.webp?raw=true" width="360"> |

### AC2 — Each recipient's invitation lists the right attendees and never leaks Customer data · as busy-agent
**Couldn't replay on mobile** at step 1 ("Book a future On-site co-brokerage Visit on a Listing whose Owner and listing-agent mailboxes you can read."): the mock has no visit booking: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("Book a future On-site co-brokerage Visit on a Listing whose Owner and listing-agent mailboxes you can read."): the mock has no visit booking: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. Book a future On-site co-brokerage Visit on a Listing whose Owner and listing-agent mailboxes you can read. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC2-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC2-1-desktop.webp?raw=true" width="360"> |
| 2. Open the confirmation e-mail of the visiting Customer, of Agent A, of the listing Agent B and of the Owner, and open each event's attendee details. | — | — |
| **Expect:** The Customer's invitation lists the Customer and Agent A only.<br>Agent A's invitation lists Agent A, the Customer and the listing Agent B.<br>The listing Agent B's invitation lists B and A only, with no Customer name, e-mail or other Customer data.<br>The Owner's invitation lists the Owner and the listing Agent B only, with no Customer data and no location.<br>No invitation shows an exact address, access directions, Check-in code, Visit page link or token, WhatsApp number, or a Customer's or Agent's name. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC2-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC2-end-desktop.webp?raw=true" width="360"> |

### AC4 — Owner confirmation and cancellation show the native calendar card without location · as busy-agent
**Couldn't replay on mobile** at step 2 ("Book a future On-site Visit for that match, then read the Owner's confirmation e-mail in a mail client."): the mock has no visit booking and the mail client is outside the allowed origins: see its last screenshot.
**Couldn't replay on desktop** at step 2 ("Book a future On-site Visit for that match, then read the Owner's confirmation e-mail in a mail client."): the mock has no visit booking and the mail client is outside the allowed origins: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. With an agent account on a Listing whose Owner's mailbox you can read, open a published Listing with an accepted match and no open Visit. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC4-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC4-1-desktop.webp?raw=true" width="360"> |
| 2. Book a future On-site Visit for that match, then read the Owner's confirmation e-mail in a mail client. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC4-2-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC4-2-desktop.webp?raw=true" width="360"> |
| 3. Cancel that Visit while the Listing mandate is still live, then read the Owner's cancellation e-mail. | — | — |
| **Expect:** Both Owner e-mails show the native calendar card (request on the confirmation, cancellation on the cancellation) and no visite-<id>.ics attachment.<br>The event has no location: neither the Listing's neighbourhood, city or landmark nor the exact address appears.<br>The Owner's copies show or list only the Owner and the Listing's Agent as attendees, with no visiting Customer name or e-mail.<br>The Owner's recipient, sender, subject and body are the same as before. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC4-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/878/local/20261223T184338Z/images/AC4-end-desktop.webp?raw=true" width="360"> |

Not replayed: AC3 is covered by tests; AC5 is covered by tests.

<!-- bir-demo story=878 target=local run=20261223T184338Z head=bece80cce0797f8331ee8c42fe6523eda2c27446 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
