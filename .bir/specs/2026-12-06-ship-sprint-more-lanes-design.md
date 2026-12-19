# Ship sprint in more lanes — design

Short design (2026-12-06). Scope: the `ship-sprint` skill and the profile value it reads. Supersedes the
*two lanes* non-goal of `2026-11-27-ship-sprint-parallel-lanes-design.md`; the serial merge slot stays.

## Intent

Ship more stories per day. Two lanes were the throughput limit, but not the only serializer: the 2026-12-06 queue
had eight `ndopify-partner-central`-only stories waiting behind dto stories that run alone.

## Constraints found in this repository

1. `ndopify-server` endpoint tests share one MySQL schema and one GreenMail port (3025): two suites at once corrupt
   each other. No enabler exists yet, so server stories stay serial.
2. A shared-module release and its `fix dependencies` commit both edit the root `pom.xml`: two shared-module stories
   at once race the version and the tag.
3. Two merges to the default branch, and their Heroku deployments, race. Merges stay serial.
4. One Heroku app per module and one machine: each lane is a full agent session running builds, so lanes are capped.

## Approaches

- **A — skill-only, N lanes under per-resource locks** (chosen): server lock, shared lock; every other story runs
  beside any story that shares no lock.
- **B — also isolate the server suite** (schema + GreenMail port per lane): unlocks parallel server stories, but it is
  a separate change to `ndopify-server`'s tests. Deferred.
- **C — stop serializing a whole shared-module story** (chosen): only the release path is exclusive, so a dto story may
  run beside a plain story; two shared-module stories still never overlap.

## Decided

- The profile supplies `sprint.lanes`, four when absent. It is the lane cap and the spend multiplier.
- Story locks: **server** (`modules/ndopify-server`) and **shared** (`shared_modules[].path`, `version_file`,
  `.github/workflows/`). Two running stories share no lock; a story may take both.
- Fill free lanes with the earliest queued story whose blockers are closed and whose locks are free; a held lock never
  idles a lane. An open blocker still in the queue is a wait, not a stop.
- A gated child frees its lane and resumes when answered, even if every lane is full: it is short, and its questions
  live only in its session.
- The merge child is not a lane, does not count against the cap, and still runs alone, in approval order.
- The run file records `Lanes: <n> of <cap>` and one resume clause per lane.

## Deferred

- Approach B (per-lane schema and mail port) to lift the server lock.
- Raising `sprint.lanes` beyond four once cost and local build load are understood.
