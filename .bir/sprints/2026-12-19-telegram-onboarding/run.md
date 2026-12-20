# Sprint 2026-12-19

Resume: lane A #759 (reviewer, session ses_d6ea65752ffefRFopE0FKrs62W); merges: #805 (deployer, session ses_d6ebf5e74ffeSpQHYayBq42S78); dropped: none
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
| 805 | #752 | 2026-12-20T02:20Z |

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 752 | In review | 805 | merge | Round 3 approved on head a5c3e9045 at 02:18:49Z (Round 2 minor findings fixed, checks green) | - | re-staged to merge queue; branch feat/752-server-resume-cancel-or-expire-an-onboarding-draft |
| 759 | In review | 806 | review | - | - | branch feat/759-web-confirm-mandate-page; checks 3/3 pass |
