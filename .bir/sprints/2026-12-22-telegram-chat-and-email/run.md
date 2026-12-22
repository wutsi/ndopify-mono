# Sprint 2026-12-22

Resume: ship-sprint --resume 2026-12-22-telegram-chat-and-email; lane A #856 (developer, session ses_d60e87a9bffd2zVyp57vJ1iuh8); waiting: #852, #853, #854, #858, #861
Ids: none
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 851 | - | server: shorten the draft listing choices in the chat | #748 | server | no blocker, priority unset |
| 852 | - | server: end a /photos upload with Terminer instead of Annuler in the chat | #748 | server | blocked by #851, priority unset |
| 853 | - | server: list the agent's open mandates in the chat, each opening its web page | #748 | server | blocked by #851, #852, priority unset |
| 854 | - | server: use English names for the bot's mandate commands | #748 | server | added mid-run, blocked by #851, #852, #853, priority unset |
| 856 | A | server: remove e-mail threading and give every e-mail its own subject | - | server | no blocker, priority unset |
| 858 | - | server: e-mail the property owner when a visit is confirmed, cancelled or rescheduled | - | server | added mid-run, blocked by #856, priority unset |
| 861 | - | server: attach a calendar event to visit e-mails | - | server | added mid-run, blocked by #856, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 851 | In Testing | 859 | merge | deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC2, AC3 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/851-server-shorten-the-draft-listing-choices-in-the-chat.md#qa; demo: nothing to demo — AC1–AC3 start on server, AC4–AC8 covered by tests; FRICTION env: build check ran 17m17s before the merge; FRICTION repo: OtpGeneratorTest.generate collided once in the first full verify; OFF_PLAN Task 3/4 test names: sole-draft tests named AC5 instead of plan's AC3 |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
