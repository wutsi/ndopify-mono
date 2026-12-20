# Sprint 2026-12-19

Resume: lane A free; gated: #786 (analyst revise, session ses_d6c8b2427ffeDURB5vZAka0BU2, GATE question — awaiting user approval of AC1/AC2/AC4/AC5 changes; developer session ses_d6e1b842fffeCWbfQ9tKhQ9n4i to resume after; keeps db lock); merges: none; dropped: none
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

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 752 | In Testing | 805 | merge | done — merged 6787071e9; deploy run attempt 2/3; worktree+branch removed; issue closed | AC1, AC2, AC3, AC4, AC7 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/752-server-resume-cancel-or-expire-an-onboarding-draft.md#qa |
| 759 | In Testing | 806 | merge | done — merged 5eea67f1b; deployed (3/3 main workflows, attempt 1); worktree+branch removed; issue closed | AC1, AC2, AC3, AC5, AC6 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/759-move-the-customer-e-mail-confirmation-page-to-ndopify-web.md#qa |
| 753 | In Testing | 808 | merge | done — merged e41b0e849; deployed (attempt 1/3 green); worktree+branch removed; issue closed | AC1, AC2, AC3, AC4, AC7, AC8, AC10 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/753-server-capture-a-draft-listing-s-position-with-a-location-pi.md#qa |
| 783 | In Testing | 809 | merge | done — merged 8adf793ee; deployed (attempt 1/1 success); worktree+branch removed; issue closed | AC1, AC2, AC3, AC4, AC5 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/783-server-enter-key-facts-as-structured-questions-in-chat-onboa.md#qa |
| 786 | In progress | - | revise | GATE question: approve AC1/AC2/AC4/AC5 changes for eight-step transaction-first flow and sale category/type coverage | - | keeps db lock; revise worktree .worktrees/786-ask-property-category-before-the-type |
