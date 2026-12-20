# Sprint 2026-12-20

Resume: lane A #818 (developer, session ses_d6ab6ff00ffeETgfQvj1p688gU); gated: none; merges: none; dropped: none
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 813 | - | npc, web, server: use the glossary's French terms in UI copy | - | dto, web-core, server, cli, demo, partner-central, esignature, web | no blocker, priority unset |
| 816 | - | server, npc, demo: say assignment, not offer, for a mandate's dispatch in comments and docs | - | server, partner-central, demo | blocked by #813, priority unset |
| 815 | - | dto, server, npc: call assignments, not offers, in the agent stats | - | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #816, priority unset |
| 818 | A | server: show a national WhatsApp example and unblock numbers without country code in chat onboarding | #748 | dto, web-core, server, cli, demo, partner-central, esignature, web | no blocker, priority unset |
| 819 | - | server: show a single acknowledgement per photo batch in chat onboarding | - | server | no blocker, priority unset |
| 817 | - | server: bold the question and show the chosen answer on choice prompts in chat onboarding | #748 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #818, #819, priority unset |
| 824 | - | server: a KYC case whose verifications pass resolves VERIFIED | - | server | added mid-run, no blocker, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 813 | In Testing | 825 | merge | done — merged 88fc2f25c; deployed (attempt 1/1 green: server, partner-central, web); worktree+branch removed; issue closed | none (AC1–AC4 covered by tests) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/813-npc-web-server-use-the-glossary-s-french-terms-in-ui-copy.md#qa |
| 816 | Ready | - | - | queued | - | - |
| 815 | Ready | - | - | queued | - | - |
| 818 | In progress | - | implement | developer running | - | - |
| 819 | Ready | - | - | queued | - | - |
| 817 | Ready | - | - | queued | - | - |
| 824 | Ready | - | - | queued | - | added mid-run; waits on lock:db |
