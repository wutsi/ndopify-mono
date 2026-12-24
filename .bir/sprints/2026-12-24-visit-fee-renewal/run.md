# Sprint 2026-12-24

Resume: none — sprint complete (0 shipped, 0 skipped, 5 dropped: #886 plan gate refused; #887, #889, #890, #891 blocked by #886; merge queue empty)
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
| 886 | In review | 892 | review | gate plan → dropped (reviewer, ses_d55e7e816ffedY4jTQejQpl063) | - | plan.drift none; developer done 2026-12-24T22:07Z; user refused plan revision (stale visit-fee clause in modules/ndopify-web/AGENTS.md left unchanged); leftover: PR #892 open, branch feat/886-npc-web-hide-visit-fee, worktree /Users/herve/Projects/ndopify-mono/.worktrees/886-npc-web-hide-visit-fee; unblock: revise 886, then ship 886 |
| 887 | Ready | - | - | dropped | - | blocked by #886 (dropped); unblock: ship 886 |
| 889 | Ready | - | - | dropped | - | blocked by #886 (dropped); unblock: ship 886 |
| 890 | Ready | - | - | dropped | - | blocked by #886 (dropped), #889 (dropped); unblock: ship 886, ship 889 |
| 891 | Ready | - | - | dropped | - | blocked by #886 (dropped), #889 (dropped), #890 (dropped); unblock: ship 886, ship 889, ship 890 |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
