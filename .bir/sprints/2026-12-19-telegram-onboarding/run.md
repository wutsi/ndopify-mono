# Sprint 2026-12-19

Resume: lane A free; gated: #753 (analyst revise, session ses_d6e9e535dffeCZtB5n5lr6H2Js, GATE question — awaiting user answer on AC8 wording and prototype mirror; dev session ses_d6ea34704ffe771kMwac2N4oAA to resume after; keeps db lock); merges: #806 (deployer, session ses_d6ea34705ffe6qU1YM7zuU3Ib8); dropped: none
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 752 | A | server: resume, cancel or expire an onboarding draft | #748 | server | no open blocker, priority unset |
| 753 | - | server: capture a draft listing's position with a location pin from the chat | #748 | server | blocked by #752, priority unset |
| 759 | - | server, npc, web: move the customer e-mail confirmation page from Partner Central to ndopify-web | - | server, web, partner-central | no blocker, priority unset |
| 783 | - | server: enter key facts as structured questions in chat onboarding | #748 | dto, web-core, server, cli, partner-central, esignature, web | no blocker, priority unset |
| 786 | - | server: ask the property category before the type in chat onboarding | #748 | server | no blocker, priority unset |
| 793 | - | server: make the owner's WhatsApp country code optional in chat onboarding | #748 | server | no open blocker, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|
| 806 | #759 | 2026-12-20T02:51Z |

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 752 | In Testing | 805 | merge | done — merged 6787071e9; deploy run attempt 2/3; worktree+branch removed; issue closed | AC1, AC2, AC3, AC4, AC7 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/752-server-resume-cancel-or-expire-an-onboarding-draft.md#qa |
| 759 | In review | 806 | merge | Round 1 approved on 3faf9b5cc | - | staged to merge queue; branch feat/759-web-confirm-mandate-page |
| 753 | In progress | - | revise | GATE question on revise: approve AC8 system-wide TTL wording; prototype mirror absent on main vs recreate | - | keeps db lock; revise worktree .worktrees/753-capture-listing-position-pin; impl branch feat/753-server-capture-draft-listing-position |
