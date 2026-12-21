# Sprint 2026-12-21

Resume: lane A #835 (developer, session ses_d664ceaf4ffeV0A7nZSxUdsbAu); merges: none
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 834 | staged | server: ask furnishing, water, electricity and access in chat onboarding | - | dto, web-core, server, cli, demo, partner-central, esignature, web | no blocker, priority unset |
| 835 | A | server, partner-central: move the visit fee from the contract to the mandate | - | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #834, priority unset |
| 836 | - | server, dto: drop the visit fee from the contract | - | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #835, priority unset |
| 841 | - | server: add photos to a draft listing from the chat | #748 | dto, web-core, server, cli, demo, partner-central, esignature, web | added mid-run, blocked by #834, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 834 | In Testing | 842 | merge | done — merged ec9e93c3e (c071ed55); deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC2, AC3, AC4, AC6, AC7 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/834-server-ask-furnishing-water-electricity-and-access-in-chat-o.md#qa; demo: nothing to demo (manual QA starts on server) |
| 835 | In progress | - | implement | running | - | plan drift: 2 expected commits from #834 |
| 836 | Ready | - | - | - | - | - |
| 841 | Ready | - | - | - | - | - |
