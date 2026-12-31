# Sprint 2026-12-30

Resume: ask bir to resume the sprint 2026-12-30-commissions-and-offers; gated: #941 (developer, session ses_d364e66d8ffehawckCSiK7CPA8, question); waiting: #942, #943, #958, #959, #977
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 941 | - | mail, server: each closed mandate's Agent receives a closure e-mail with their Earned commission | #939 | mail, server, sandbox | after #934, #940, priority unset |
| 942 | - | dto, npc, sandbox, server: the Agent reads the recorded commission and co-brokerage share on a closed mandate | #939 | dto, web-core, server, cli, sandbox, partner-central, esignature, web | after #936, #935, #934, #940, #941, priority unset |
| 943 | - | dto, npc, sandbox, server: an Agent sees their commissions total on Ma performance for each transaction type and period | #939 | dto, web-core, server, cli, sandbox, partner-central, esignature, web | after #940, #941, #934, #942, priority unset |
| 958 | - | npc: a closed listing mandate repeats its offers in Offres reçues | - | partner-central | after #940, #942, #943, priority unset |
| 959 | - | npc: each Offer has one page, for both the Buyer's Agent and the Listing's Agent | - | partner-central | after #958, #940, #942, #943, priority unset |
| 977 | - | npc: a Chat-onboarded mandate's progress shows Assignment and Approval as skipped | - | partner-central | after #959, #958, #943, #942, #940, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Verify queue

| Story | Shipped at |
|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Verified | QA left | Notes |
|---|---|---|---|---|---|---|---|
| 941 | In review | 986 | implement | gate | - | - | Review F1 (Round 1 — Changes requested, PR #986): the closure e-mail's copy — `Part de co-courtage reçue/due` (MandateClosureMailet.kt:94,96) and `Commission nette` (closure.mjml:39), taken verbatim from the approved PRD-009 prototype and quoted in AC3/AC4 — names the concepts that `GLOSSARY.md` ca… |
| 942 | Ready | - | - | waiting | - | - | - |
| 943 | Ready | - | - | waiting | - | - | - |
| 958 | Ready | - | - | waiting | - | - | - |
| 959 | Ready | - | - | waiting | - | - | - |
| 977 | Ready | - | - | waiting | - | - | - |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
| 941 | developer | ses_d364e66d8ffehawckCSiK7CPA8 | question | prototype: .bir/prd/009-closing-commission-email/prototype/server/mail/closure-agent-sale.html, .bir/prd/009-closing-commission-email/prototype/server/mail/closure-agent-rental.html<br>Review F1 (Round 1 — Changes requested, PR #986): the closure e-mail's copy — `Part de co-courtage reçue/due` (MandateClosureMailet.kt:94,96) and `Commission nette` (closure.mjml:39), taken verbatim from the approved PRD-009 prototype and quoted in AC3/AC4 — names the concepts that `GLOSSARY.md` calls `Part de commission` (Co-brokerage share, line 177) and `Commission acquise` (Earned commission, line 261); PRD-009 §10 proposed only Commission and Earned commission, so those two glossary labels were never changed. `GLOSSARY.md` cannot be edited by an agent, and changing the copy changes the approved prototype and AC3/AC4 — so the choice is the owner's, and no copy was changed and nothing pushed.<br>Q: Should the closure e-mail copy change to the canonical *Part de commission* / *Commission acquise* (which also revises the approved prototype and AC3/AC4), or should the owner update GLOSSARY.md to *Part de co-courtage* / *Commission nette*? → recommended: keep the approved copy and have the owner align GLOSSARY.md via `bir-align` (PRD-009 §6 and the owner's prototype reviews D12/D13/D14/D15 chose this exact copy and AC3/AC4 quote it; §10 simply omitted the Co-brokerage share rename).<br>Decisions recorded: 0. | - |
