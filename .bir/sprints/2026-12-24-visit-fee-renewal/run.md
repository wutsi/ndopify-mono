# Sprint 2026-12-24

Resume: ship-sprint --resume 2026-12-24-visit-fee-renewal; gated: #886 (reviewer, session ses_d55e7e816ffedY4jTQejQpl063, plan); waiting: #887, #889, #890, #891; dropped: none
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 886 | - | npc, web: hide the visit fee from the agent and public pages | - | demo, partner-central, web | no blocker, priority unset |
| 887 | - | npc: move cancelling a visit to the danger zone on the visit page | - | partner-central | blocked by #886, priority unset |
| 889 | - | dto, npc, server: auto-renewal is chosen at contract send and written in the contract | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, priority unset |
| 890 | - | dto, esignature, npc, server: a signed contract renews at its end date and shows its renewal history | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, #889, priority unset |
| 891 | - | dto, esignature, npc, server: the agent or the customer stops the next renewal before the end date | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, #889, #890, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 886 | In review | 892 | review | gate plan (reviewer, ses_d55e7e816ffedY4jTQejQpl063) | - | lane A gated; plan.drift none; developer done 2026-12-24T22:07Z |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
| 886 | reviewer | ses_d55e7e816ffedY4jTQejQpl063 | plan | Plan line 83 (Global Constraints, DOC-2/DOC-3) forbids any AGENTS.md edit, leaving modules/ndopify-web/AGENTS.md:53 stating a visit page shows "the visit fee only while the visit is open (never once ended)"; DOC-3 (MUST) requires dropping that stale clause in this PR → recommended: revise the plan to allow removing the visit-fee clause from that "What a page may show" rule. | - |
