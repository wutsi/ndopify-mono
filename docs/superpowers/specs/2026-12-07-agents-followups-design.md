# Agent workflow follow-ups: the handoff's clock, the NEXT contract, the plan, and the QA

## Intent

Close the audit's remaining cheap items on top of `#572`: make the deployer handoff's freshness test computable (N1),
teach the checker the `NEXT` contract that produced the two Criticals (N2), review the plan itself (G1), document the
failed-QA path (G5), and settle the four small findings N3–N6.

## Why

`#572` shipped a handoff that says "newer than the latest review" but reads neither timestamp, so the rule cannot be
evaluated; its checker verifies outcome enums but not the `NEXT` targets that stranded two stories; the reviewer still
holds code to a plan nobody reviews; and a failed QA has no documented return. The four small findings are the loose
ends the same audit found in the new prose.

## Goals

- The handoff freshness is a comparison the skill can actually make (`submitted_at` vs `createdAt`).
- A `NEXT: <mode>` produced by an agent or a skill must be a known mode and be handled by `story` (and by
  `ship-sprint` for its merge child).
- The reviewer checks plan soundness and reports a bad plan instead of approving code that follows it.
- A failed QA has a documented path: reopen, back to In progress, `story implement`, review, merge.
- The reviewer's conflicting-merge handoff says its fixes are discarded; its commit shape matches the developer's.
- `check_board_labels` also catches a status missing from the docs table.
- A deployer that cannot post its handoff comment blocks instead of reporting success.

## Non-goals

- G3 (permission binding, restricted lane agent), G2 (self-approved trivial fixes), G6 (workflow changes as stories),
  B1 (routing table). They need decisions or a harness that cannot be exercised here.
- Changing the round cap, the review loop or the board vocabulary.

## Decisions

- **Freshness.** `story` reads the reviews as `{body, commit_id, submitted_at}` and the handoff comment with
  `createdAt`; the rule is "the handoff is newer than the review's `submitted_at`". The developer's precondition names
  the same comparison (it reads `gh pr view <pr> --json reviews,comments` on resume).
- **NEXT.** A new checker rule: every `NEXT: (groom|implement|review|merge|ship)` target must be handled by
  `story/SKILL.md` (`NEXT: <mode>` or a `| \`<mode> ` table row); `ship-sprint` must handle `review` and `implement`
  in its reports table. Free-form next actions (`answer the questions`, `approve the prototype`) are left alone — the
  report template allows them.
- **Plan soundness.** A new first bullet in the reviewer's checklist: does the plan deliver the acceptance criteria and
  respect the rules? A plan defect is a finding for the user (the reviewer cannot edit the plan; the author must not
  bend the code to it).
- **QA.** `docs/agentic-workflow.md` *What you still do yourself*: on a failed QA, reopen the issue, move the card to
  In progress, run `story implement <story-id>` (the developer resumes on the branch), then review and merge again.
- **Reviewer handoff shape.** On a conflicting merge it hands off with "the fixes committed in this pass are
  discarded — the author re-fixes the findings"; the merge and the version bump are two commits
  (`chore: merge … into …`, then the bump).
- **Board labels, both ways.** Every profile `tracker.statuses` value must appear in the docs table, and vice versa.
- **Deployer comment failure.** Posting the handoff comment is part of the handoff: if it fails, report
  `OUTCOME: blocked` with the reason — the orchestrator resumes from that comment.

## Verification

`python3 -m unittest discover -s .github/tools -p 'test_*.py'` green, `python3 .github/tools/check_agents.py` exits 0,
and each new rule has a failing fixture. Read-through: the two freshness reads carry the timestamps, the reviewer's
checklist opens with plan soundness, the docs carry the QA path, and the reviewer/deployer wording matches.
