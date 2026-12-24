# Sprint 2026-12-24

Resume: ship-sprint --resume 2026-12-24-visit-fee-renewal; waiting: #887, #889, #890, #891; dropped: none
Ids: none
Lanes: 1 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 886 | A | npc, web: hide the visit fee from the agent and public pages | - | demo, partner-central, web | no blocker, priority unset |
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

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
