# Sprint 2026-12-23

Resume: none — sprint complete (4 stories shipped: 4 In Testing; merge queue empty; 0 dropped/skipped)
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 860 | - | npc: confirm a requested visit on the home card | - | partner-central | no blocker, priority unset |
| 869 | - | server: leave ended mandates out of the /photos and /position choices in the chat | #748 | server | no blocker, priority unset |
| 871 | - | server: tell Listing and Search mandates apart by emoji in the bot's lists and new-mandate notification | #748 | server | blocked by #869, priority unset |
| 878 | - | server: add native calendar invitations to visit e-mails | - | server | no blocker, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 860 | In Testing | 881 | merge | deployed (attempt 1/1 green: partner-central); worktree+branch removed; issue closed | AC1, AC7 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/860-npc-confirm-a-requested-visit-on-the-home-card.md#qa; demo: https://github.com/wutsi/ndopify-mono/issues/860#issuecomment-8005564044 (couldn't replay AC1 step 1 and AC7 step 1); plan.drift revise done (base 8ce655f65; #857/#862 merged off plan); reviewer approved round 1 (2 non-blocking notes); FRICTION plan: prototype leaves home card form under title-link overlay; FRICTION plan: MandateVisitTemplateTest error test also asserted select#date; FRICTION plan: Task 3 snippet .size() on jsoup Elements failed Kotlin compilation; FRICTION repo: home-visit script fixture hung npm test (home.js countdown interval never clears); FRICTION env: playwright-cli defaulted to chrome channel, used PLAYWRIGHT_MCP_BROWSER=chromium; OFF_PLAN Task 2 Step 1, Task 4 Step 1, Task 1 Step 6 |
| 869 | In Testing | 882 | merge | deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC4 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/869-server-leave-ended-mandates-out-of-the-photos-and-position-c.md#qa; demo: nothing to demo (manual QA starts on server); plan.drift expected (4 commits from #854); reviewer approved round 1 (same-identity COMMENTED, no blocking findings); FRICTION plan: PRD prototype also carried #871's emoji delta, port copied selectively; FRICTION env: full server verify timed out twice under concurrent lanes before passing in background; OFF_PLAN Task 1 README: assumption 20 omits false "standing prototype untouched" clause; OFF_PLAN Task 3 tests: added AC4 unit tests in PhotoUploadServiceTest and PositionCaptureServiceTest and a copy test in OnboardingCopyTest beyond plan's tests |
| 871 | In Testing | 883 | merge | deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC2 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/871-server-tell-listing-and-search-mandates-apart-by-emoji-in-th.md#qa; demo: nothing to demo (manual QA starts on server); plan.drift revise done (base b2d5324d; 9 commits, 6 expected, 3 unexplained from #869 off plan; #854/#869 unlinked from Builds on); reviewer approved round 1 (0 notes; same-identity COMMENTED); FRICTION plan: Task 3 README delta mapped by hand (PRD note lacks standing merged #848/#869 details, assumptions numbered one lower); FRICTION tooling: gh pr checks without --watch blocked past 120 s tool timeout; OFF_PLAN Task 1 AC5 fixture: set PeriodicityType.NONE so identity keeps "150K FCFA" without " / mois"; OFF_PLAN docs/README.md historical #851 samples keep no emoji |
| 878 | In Testing | 880 | merge | deployed (attempt 1/1 green: server); worktree+branch removed; issue closed | AC1, AC2, AC4 (manual) | QA: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/878-server-add-native-calendar-invitations-to-visit-e-mails.md#qa; demo: https://github.com/wutsi/ndopify-mono/issues/878#issuecomment-8005177973 (couldn't replay AC1 step 2, AC2 step 1, AC4 step 2); plan.drift none; reviewer approved round 1 (2 non-blocking notes); FRICTION tooling: gh pr checks --watch exited on transient GitHub GraphQL EOF; FRICTION plan: QA start path /home 404s and scripts need visit booking + Gmail/Outlook/Yahoo not served by mock; FRICTION tooling: playwright-cli defaulted to absent Chrome channel, used PLAYWRIGHT_MCP_BROWSER=chromium |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
