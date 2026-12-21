# Sprint 2026-12-20

Resume: lane A #815 (developer, session ses_d68f45d9bffeB0RnLD71BoqkBh); gated: none; merges: none; dropped: none
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 813 | - | npc, web, server: use the glossary's French terms in UI copy | - | dto, web-core, server, cli, demo, partner-central, esignature, web | no blocker, priority unset |
| 816 | - | server, npc, demo: say assignment, not offer, for a mandate's dispatch in comments and docs | - | server, partner-central, demo | blocked by #813, priority unset |
| 815 | A | dto, server, npc: call assignments, not offers, in the agent stats | - | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #816, priority unset |
| 818 | - | server: show a national WhatsApp example and unblock numbers without country code in chat onboarding | #748 | dto, web-core, server, cli, demo, partner-central, esignature, web | no blocker, priority unset |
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
| 816 | In Testing | 827 | merge | done — merged 7c36e7804; deployed (partner-central-main attempt 2/3 success); worktree+branch removed; issue closed; AC1–AC4 ticked | none (AC1–AC4 covered by tests) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/816-assignment-not-offer-in-server-npc-demo-comments-docs.md#qa |
| 815 | In progress | - | implement | plan revised on bir: base 7c36e7804, #816 merged notes, same components; developer running | - | Plan: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/003-agent-metrics/plans/815-dto-server-npc-call-assignments-not-offers-in-agent-stats.md |
| 818 | In Testing | 826 | merge | done — merged a87a18682; deployed (ndopify-server-main attempt 1/3 success); worktree+branch removed; issue closed; AC6 ticked | AC1, AC2, AC3, AC4, AC5 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/818-server-show-a-national-whatsapp-example-and-unblock-numbers.md#qa |
| 819 | In Testing | 828 | merge | done — merged 64f702a8f; deployed (ndopify-server-main attempt 1/3 success); worktree+branch removed; issue closed; AC3, AC5 ticked | AC1, AC2, AC4, AC6 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/819-server-show-a-single-acknowledgement-per-photo-batch-in-chat.md#qa |
| 817 | Ready | - | - | queued | - | - |
| 824 | Ready | - | - | queued | - | added mid-run; waits on lock:db |
