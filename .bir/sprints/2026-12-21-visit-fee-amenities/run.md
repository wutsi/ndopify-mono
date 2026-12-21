# Sprint 2026-12-21

Resume: none — sprint complete (4 stories In Testing, merge queue empty, 1 dropped: #836 blocked on #835's unticked AC8 QA)
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 834 | - | server: ask furnishing, water, electricity and access in chat onboarding | - | dto, web-core, server, cli, demo, partner-central, esignature, web | no blocker, priority unset |
| 835 | - | server, partner-central: move the visit fee from the contract to the mandate | - | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #834, priority unset |
| 836 | - | server, dto: drop the visit fee from the contract | - | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #835, priority unset |
| 841 | - | server: add photos to a draft listing from the chat | #748 | dto, web-core, server, cli, demo, partner-central, esignature, web | added mid-run, blocked by #834, priority unset |
| 845 | - | npc: the visit fee does not auto-format as typed, and all editable money fields must auto-format | - | dto, web-core, server, cli, demo, partner-central, esignature, web | added mid-run, no blocker, priority unset; waits lock db |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 834 | In Testing | 842 | merge | done — merged ec9e93c3e (c071ed55); deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC2, AC3, AC4, AC6, AC7 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/834-server-ask-furnishing-water-electricity-and-access-in-chat-o.md#qa; demo: nothing to demo (manual QA starts on server) |
| 835 | In Testing | 843 | merge | done — merged 5c3f91926; 8 deployment runs green attempt 1; worktree+branch removed; issue closed | AC1, AC3, AC8 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/835-server-partner-central-move-the-visit-fee-from-the-contract.md#qa; demo: https://github.com/wutsi/ndopify-mono/issues/835#issuecomment-7924664405 (run 20261221T195141Z) |
| 836 | Ready (dropped) | - | implement | blocked — plan Task 0 precondition unmet: #835's AC8 QA item is unticked on TEST | - | unblock: tick #835's AC8 QA item on TEST, then ship 836; plan re-based on c8a20ca8f |
| 841 | In Testing | 846 | merge | done — merged 2e6036830; deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC2, AC4, AC5, AC6, AC7, AC8 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/841-server-add-photos-to-a-draft-listing-from-the-chat.md#qa; demo: nothing to demo (manual QA starts on server) |
| 845 | In Testing | 847 | merge | done — merged bd5746466; deployed (attempt 1/1 green: partner-central); worktree+branch removed; issue closed | AC1 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/845-npc-the-visit-fee-does-not-auto-format-as-typed-and-all-edit.md#qa; demo: https://github.com/wutsi/ndopify-mono/issues/845#issuecomment-7928760585 (AC1 both viewports) |
