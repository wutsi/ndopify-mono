## Demo — #856 server: remove e-mail threading and give every e-mail its own subject
local · http://localhost:8081 · PR #863 @ `ec30a5b` · mock backend · mobile, desktop

> A walkthrough, not a verification: run each script yourself and tick the checklist.

### AC1 — Mandate e-mails carry their own event subject ending with the mandate number · as busy-agent
**Couldn't replay on mobile** at step 1 ("With an agent account whose mailbox you can read, open a mandate with an accepted match and schedule two visits on two different dates; open a second mandate with an accepted match and schedule a visit."): the mock does not serve visit scheduling (POST /v1/matches/6007/visits): see its last screenshot.
**Couldn't replay on desktop** at step 1 ("With an agent account whose mailbox you can read, open a mandate with an accepted match and schedule two visits on two different dates; open a second mandate with an accepted match and schedule a visit."): the mock does not serve visit scheduling (POST /v1/matches/6007/visits): see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. With an agent account whose mailbox you can read, open a mandate with an accepted match and schedule two visits on two different dates; open a second mandate with an accepted match and schedule a visit. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC1-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC1-1-desktop.webp?raw=true" width="360"> |
| 2. Read the agent's confirmation e-mails for these visits and open each message's original (raw) source. | — | — |
| 3. Read one more mandate e-mail you can trigger (for example a listing published or a visit cancellation) and its raw source. | — | — |
| **Expect:** Each confirmation e-mail's subject names its event and ends with ` · mandat <id>` using that e-mail's mandate number.<br>The two mandates' subjects differ; the two visits of the same mandate differ by the tenant-formatted visit date.<br>Gmail or Outlook shows the two mandates' e-mails as separate conversations, not grouped under one subject. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC1-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC1-end-desktop.webp?raw=true" width="360"> |

### AC3 — Delivered e-mails carry no threading header and a generated Message-ID · as busy-agent
**Couldn't replay on mobile** at step 1 ("On TEST, trigger an e-mail you can read (for example schedule a visit on an accepted match) and open its raw source in the mailbox (for example Gmail's Show original)."): the local demo has no mailbox; e-mails exist only on TEST: see its last screenshot.
**Couldn't replay on desktop** at step 1 ("On TEST, trigger an e-mail you can read (for example schedule a visit on an accepted match) and open its raw source in the mailbox (for example Gmail's Show original)."): the local demo has no mailbox; e-mails exist only on TEST: see its last screenshot.

| Step | mobile | desktop |
|---|---|---|
| 1. On TEST, trigger an e-mail you can read (for example schedule a visit on an accepted match) and open its raw source in the mailbox (for example Gmail's Show original). | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC3-1-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC3-1-desktop.webp?raw=true" width="360"> |
| 2. Look for the In-Reply-To, References and Thread-Topic headers and read the Message-ID. | — | — |
| **Expect:** No In-Reply-To, References or Thread-Topic header appears on the message.<br>The Message-ID is a mail-client/relay id, not a pinned `mandate-…` or `agent-…` id. | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC3-end-mobile.webp?raw=true" width="220"> | <img src="https://github.com/wutsi/ndopify-mono/blob/bir/.bir/demos/856/local/20261222T195147Z/images/AC3-end-desktop.webp?raw=true" width="360"> |

Not replayed: AC2 is covered by tests; AC4 is covered by tests; AC5 is covered by tests; AC6 is covered by tests.

<!-- bir-demo story=856 target=local run=20261222T195147Z head=ec30a5b099b598e371f512cfb0321cacbb787a74 -->

---
🤖 presenter · deepseek/deepseek-flash · via OpenCode
<!-- ai-agent: presenter; ai-model: deepseek/deepseek-flash; ai-harness: opencode -->
