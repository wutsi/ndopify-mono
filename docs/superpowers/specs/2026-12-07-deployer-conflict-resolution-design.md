# Deployer conflict resolution: mechanical fixes, two passes, then the author

## Intent

When the default branch moved under an approved pull request, the deployer resolves the conflict itself when the
resolution has exactly one correct answer, pushes the branch, and sends the PR back to `review` on the new head. A
conflict it cannot resolve mechanically, or a third conflict on the same PR, hands to the story's author instead of
stopping on the user. Today every conflict blocks the merge and waits for a human (`deployer.md:143-147`).

## Why

Merges are serial and branches age, so a conflict is the normal cost of parallel lanes, not an anomaly. Most conflicts
here are mechanical: two lanes appended a lesson to `MEMORY.md`, bumped `ndopify-dto.version` in the same `pom.xml`,
or CI regenerated a coverage badge on `main`. Those have no judgment in them, and a human detour buys nothing. The
semantic conflicts — the same lines of the same source, test or template — still need the author: the deployer has no
plan context and cannot build, so it cannot choose a side.

## Goals

- Resolve a conflicting PR without a human when every conflicted file is on the mechanical allowlist.
- Keep the approval exact: the resolution is a new head, reviewed before it merges.
- Bound the deployer↔reviewer loop per PR (two resolution passes), independent of the reviewer's own rounds.
- Leave the semantic conflict, and the third conflict, to the author, never to a guess.

## Non-goals

- Resolving semantic conflicts, or any file outside the allowlist.
- Building or testing locally: the checks on the new head are the verification (the deployer stays a merge-and-watch
  step, `ship-sprint/SKILL.md:135-139`).
- Changing how the author or the reviewer resolve conflicts in their own procedures.
- Automating a conflict on the default branch itself, or on a PR whose base is not the default branch.

## Anti-goals

- Picking a side between two intents.
- Pushing the default branch, force-pushing, or rewriting the author's commits (rebase is the author's move).
- Merging a head no review approved (`--match-head-commit` stays).
- Bumping a version to a `-SNAPSHOT`, or resolving a `pom.xml` hunk that is not a `shared_modules` version property.
- A resolution pass that is not counted, or more than two.

## Constraints

- The deployer has no plan context, no `verification.command` run and no local build; the reviewer is the check on the
  resolution and the PR's checks are the test.
- The story stays in `tracker.statuses.review` throughout; the deployer never moves it.
- The resolution happens in the story's worktree (`git worktree list`), and the worktree is not removed until the close.
- `edit` and `git push` must be allowed; the default branch is protected, which is the real guard against a bad push.
- The change touches `.claude/agents/deployer.md`, `.claude/agents/reviewer.md`, `.claude/skills/ship-sprint/SKILL.md`
  and this design — no application code.

## Approaches

- **A — mechanical allowlist + two-pass cap (chosen).** The deployer resolves only files with one correct answer, at
  most twice per PR, then hands to the author. The common case never involves a human; a misclassification is caught
  by the reviewer seeing the resolution commit; the pathological case (two PRs fighting over the same lines) is
  bounded and lands with the author, who has the plan.
- **B — resolve any conflict it can defend, capped.** Wider coverage of the no-human goal, but it asks the deployer to
  choose between intents it cannot see, and leans on the reviewer to catch a plausible-looking wrong merge. Rejected:
  the reviewer can catch a dropped hunk, not a subtly wrong one.
- **C — no cap.** Rejected: a re-run rebases the reviewer's round counter, so the pair has no bound; two PRs that keep
  re-conflicting would burn a deployer run plus a review per cycle and drift from the reviewed intent.

## Decisions

- **Detection.** At the gate, after the approval check, read `gh pr view <pr> --json mergeable,mergeStateStatus`.
  `CONFLICTING` + `DIRTY` goes to §2b; `UNKNOWN`/`UNSTABLE` is polled (about 10 tries, 15 seconds apart) before
  deciding; anything else proceeds to §2. A merge refused for a conflict (branch protection or a race that moved the
  base) also routes to §2b once, never looped.
- **Mechanics.** In the story's worktree (created with `git worktree add` only if `git worktree list` lacks it):
  `git fetch origin` then `git merge --no-commit origin/<repository.default_branch>`. Merge, never rebase: no rewrite
  of the author's commits, no force-push.
- **The allowlist (closed).** A conflicted path may be resolved only when it is:
  - `MEMORY.md` — keep both sides' appended lesson lines, in either order (`CLAUDE.md`, *Memory*); a hunk that removes
    or reorders an existing entry is semantic.
  - `version_file` — only hunks on a `shared_modules[].version_property` line: take the higher released version; a
    `-SNAPSHOT` on either side, or any other hunk, is semantic.
  - `.github/badges/*.svg` — take `origin/<default_branch>`'s copy (CI regenerates them on the default branch).
  - Nothing else. `AGENTS.md`/`CLAUDE.md` prose, source, tests, templates, migrations, workflows and `pom.xml` outside
    a version property are semantic even when the edit looks small.
- **Abort.** One semantic path, or an allowlisted file with a hunk outside its class: `git merge --abort`, restore the
  worktree (`git status` clean apart from the local build override), and hand to the author. Nothing is pushed, no
  pass is consumed.
- **Commit and push.** `git add` only the resolved paths, then commit `chore: merge <default_branch> into <branch>` with
  the trailer `Conflict-Pass: <n>/2` (n counted before this pass), the `Co-authored-by`/`AI-Agent: deployer`/
  `AI-Model:` trailers below it, and push `git push origin <branch>` — never the default branch, never `--force`.
- **Pass count.** The PR is the ledger: count the branch commits (not on the default branch) whose body matches
  `^Conflict-Pass: [0-9]+/2`. Two is the cap; a third conflict hands to the author. A rewritten history resets nothing
  for the worse: the author who rewrites is back in the loop anyway.
- **After the push.** The head moved, so the approval no longer covers it: the deployer posts one PR comment (the
  attribution footer), listing the resolved files, the pass number and `NEXT: review <pr>`, and reports
  `OUTCOME: handoff`, `APPROVAL: no`, `STATUS: <review>`, `NEXT: review <pr-number>`. It never merges in that run.
- **Reviewer.** A deployer resolution commit is reviewed as the pass it interrupted: the same round label (or
  `Final`), the same fixer, no new round and no reset of the 3+`Final` budget. The review also checks the merge
  commit's diff against *both* parents for dropped intent, not just the branch diff against the default branch. The
  reviewer never rebases a branch that carries a `Conflict-Pass` merge commit: it already contains the default branch,
  and a rebase would drop the resolution and its count.
- **Permissions and attribution.** `edit` becomes `allow`, `shell` stays `allow`, `git push*` becomes `allow` with the
  reviewer's force-push denies (`--force`, `-f`); `gh pr merge` stays allowed; `gh pr review*`, `gh pr create*`,
  `gh pr close*` and `git push` to the default branch stay forbidden (instruction; branch protection backs it).
- **ship-sprint.** Two lanes sharing a module now converge through the deployer's mechanical resolution; a semantic
  overlap still surfaces as a conflict and is handed over. The merge slot frees on `handoff`, and the reports table
  branches on the deployer's `NEXT`: `review <pr>` dispatches `ship <id> --to-review` (the head moved); `implement
  <id>` dispatches a lane that runs `implement <id>` then `ship <id> --to-review` — never `ship --to-review` alone,
  which would stage the unchanged approved head straight back into the merge queue.
- **Docs.** `docs/agentic-workflow.md`'s agent table and `merge` row describe the new edit/push scope and the
  handoff.
- **Memory.** The `MEMORY.md`-among-the-files paragraph (`deployer.md:145-147`) is replaced by the allowlist class: the
  deployer keeps both lines itself; the user is no longer asked to.

## Out of scope

- The `story` skill's `merge` mode and the `developer` agent.
- Conflict resolution on the default branch, or a cherry-pick that does not apply cleanly in the release step.
- Any semantic merge tooling, or trusting an LLM to choose a side.

## Verification

No automated test covers agent prose. Read-through: the allowlist is closed and names every class; a semantic path
aborts without pushing or consuming a pass; the trailer is the only counter and the cap is two; the merge is
`--match-head-commit` on a reviewed head; the default branch is never pushed; a resolution reports `handoff` with
`NEXT: review`; `ship-sprint`'s lane-free list, merge queue and outcomes table agree with the deployer's report; the
reviewer's budget is not reset by a resolution. Manual scenario: two branches touch `MEMORY.md` and
`ndopify-dto.version`, merge the first, run `merge` on the second, and check the resolution commit, the PR comment, the
report and the second-pass cap.
