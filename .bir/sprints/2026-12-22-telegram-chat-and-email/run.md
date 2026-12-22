# Sprint 2026-12-22

Resume: ship-sprint --resume 2026-12-22-telegram-chat-and-email; lane A #852 (developer, session ses_d60ad1943ffeCLDgMdlb4HYfLi); waiting: #853, #854, #857, #858, #861, #862, #865
Ids: none
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 851 | - | server: shorten the draft listing choices in the chat | #748 | server | no blocker, priority unset |
| 852 | A | server: end a /photos upload with Terminer instead of Annuler in the chat | #748 | server | blocked by #851, priority unset |
| 853 | - | server: list the agent's open mandates in the chat, each opening its web page | #748 | server | blocked by #851, #852, priority unset |
| 854 | - | server: use English names for the bot's mandate commands | #748 | server | added mid-run, blocked by #851, #852, #853, priority unset |
| 856 | - | server: remove e-mail threading and give every e-mail its own subject | - | server | no blocker, priority unset |
| 857 | - | npc: confirm a requested visit inside the match card on the mandate page | - | partner-central | added mid-run, no blocker, priority unset |
| 858 | - | server: e-mail the property owner when a visit is confirmed, cancelled or rescheduled | - | server | added mid-run, blocked by #856, priority unset |
| 861 | - | server: attach a calendar event to visit e-mails | - | server | added mid-run, blocked by #856, priority unset |
| 862 | - | npc: schedule a visit from an interested Buyer's Proposal card on the Listing mandate | - | partner-central | added mid-run, blocked by #857, priority unset |
| 865 | - | server: drop the legacy e-mail conversation table and columns | - | server | added mid-run, no blocker, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 852 | Ready | - | implement | plan revised (base fc24d3cd8; Builds on none; #851 blockedBy removed) — developer implementing | - | plan.drift revise: #851 merged off its plan (Task 3/4 test names AC5 instead of AC3); FRICTION kit: shared PRD prototype already carried #853/#854 deltas; FRICTION plan: Task 5 old-copy grep matched README's quoted #841 line, scoped to source/prototype |
| 856 | In Testing | 863 | merge | deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC3 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/856-server-remove-e-mail-threading-and-give-every-e-mail-its-own.md#qa; demo: https://github.com/wutsi/ndopify-mono/issues/856#issuecomment-7965477626 (couldn't replay AC1/AC3: mock lacks visit scheduling, local demo lacks mailbox); FRICTION plan: Task 4's place-based subject omitted MatchProposedMailet's missing LocationService and the detached async mandate's lazy neighbourhoods; OFF_PLAN Task 4 Step 1: injects LocationService in MatchProposedMailet; reloads mandate with findWithNeighborhoodsById for detached mailet; AssignmentWordingTest and OfferWithdrawnMailetTest updated; FRICTION tooling: playwright-cli default Chrome missing; FRICTION plan: presenter AC1/AC3 scripts read TEST mailboxes and schedule visits mock does not serve |
| 851 | In Testing | 859 | merge | deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC2, AC3 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/851-server-shorten-the-draft-listing-choices-in-the-chat.md#qa; demo: nothing to demo — AC1–AC3 start on server, AC4–AC8 covered by tests; FRICTION env: build check ran 17m17s before the merge; FRICTION repo: OtpGeneratorTest.generate collided once in the first full verify; OFF_PLAN Task 3/4 test names: sole-draft tests named AC5 instead of plan's AC3 |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
