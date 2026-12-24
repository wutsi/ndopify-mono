# Sprint 2026-12-24

Resume: ship-sprint --resume 2026-12-24-visit-fee-and-renewal; waiting: #886, #887, #889, #890, #891, #893; merges: none; skipped: #888 (epic — 0/3 children closed)
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 886 | - | npc, web: hide the visit fee from the agent and public pages | - | demo, partner-central, web | no blocker, priority unset |
| 887 | - | npc: move cancelling a visit to the danger zone on the visit page | - | partner-central | blocked by #886, priority unset |
| 889 | - | dto, npc, server: auto-renewal is chosen at contract send and written in the contract | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, priority unset |
| 890 | - | dto, esignature, npc, server: a signed contract renews at its end date and shows its renewal history | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, #889, priority unset |
| 891 | - | dto, esignature, npc, server: the agent or the customer stops the next renewal before the end date | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, #889, #890, priority unset |
| 893 | - | npc: the requested visit card on the home page shows two CTAs while its form is open | #860 | partner-central | blocked by #887, #891, #889, #886, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
