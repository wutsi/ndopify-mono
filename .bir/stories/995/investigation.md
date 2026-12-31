# server: the deployer's Flyway version check misses a cross-folder duplicate

Investigated: 2026-12-31, at 3b54f6a50 (origin/main, still carrying both `V65_0` files)
Result: root cause found

## Observed

Reported in: test

The deployer's ordered-version check (`conflicts.ordered` → `ordered-files.py`) reported `clear` for PR #986 (story #941, the Earned commission closure e-mail), so it merged. That PR added `common/V65_0__earned-commission.sql`, whose Flyway version `65.0` was already taken by `test/V65_0__qa-personas.sql` (story #952, PR #961, merged the day before). TEST loads both folders into one Flyway version space, so the server failed to start and answered HTTP 503 for the whole sprint `2026-12-30-commissions-and-offers`. The check that should have caught the duplicate reported no collision.

## Expected

The deployer's ordered-version check reports a collision whenever a branch adds a migration whose Flyway version is already taken by any file in the same version space — the `flyway.locations` a profile loads together — and hands the PR back before the merge. The profile's `conflicts.ordered` entry is described as making the migration tree one increasing version sequence.

## Reproduction

Where: read-only, in the repository, at the exact base and head the deployer checked at the #941 gate (base `97c975f0`, head `4905f9fe1`).

1. Run the deployer's gate command:

   `python3 ~/.bir/kit/scripts/ordered-files.py check --base 97c975f0130efad90d330ff0f95d3fdc1e7ea1e5 --head 4905f9fe19a7c4e67f0eee926ec2fb09c99e164e --paths 'modules/ndopify-server/src/main/resources/db/migration/**/V*__*.sql' --version '^V([0-9._]+)__'`

2. The last line is `clear` (exit 0), although the added `common/V65_0__earned-commission.sql` and the base's `test/V65_0__qa-personas.sql` both resolve to Flyway version 65.

## Root cause

The check compares versions only within the same directory. `ordered-files.py` groups candidates by `posixpath.dirname` (`ordered-files.py:104-107`) and reports a taken or behind version only against files whose directory equals the added file's. So `common/V65_0` is compared against `common/` (latest `V64_0`) and never against `test/` (which held `V65_0`–`V68_0`). The check assumes each migration folder is its own version sequence, but this repository's Flyway loads several folders into ONE version space per profile: TEST loads `common`+`test`+`seed` (`application-test.yml:19`), LOCAL loads `common`+`local`+`seed` (`application.yml:54`), PROD loads `common`+`local` (`application-prod.yml`). Flyway's resolver rejects a duplicated version, so the server cannot start. The same false assumption is written into the profile: the `conflicts.ordered` comment added in commit `2491dd42` reads "Each folder is its own sequence."

Confirmed by: running the check against the actual merge inputs and getting `clear`; and by the Flyway startup failure recorded in #992.

## Impact

Any story that adds a migration whose version collides with one in another loaded folder ships unchecked and breaks the server on TEST (and locally for `local`) — the exact failure that took TEST down all sprint. #992 renumbers only the `V65_0` file; the check itself still cannot catch the next cross-folder duplicate, so the outage can recur.

## Ruled out

- **The deployer never ran the check:** ruled out — the check is unconditional in the deployer's gate (step 5 of the deploy skill, once per `conflicts.ordered` entry), and running it returns `clear`, so the merge is the same whether or not it was invoked; the missing collision is the check's per-folder scoping, not a skipped step.
- **The profile's `conflicts.ordered` glob not matching `test/`:** ruled out — the glob `modules/ndopify-server/src/main/resources/db/migration/**/V*__*.sql` matches both `common/V65_0__earned-commission.sql` and `test/V65_0__qa-personas.sql`, and the version regex `^V([0-9._]+)__` reads version `65` from both; the two files are simply partitioned into different folders by `posixpath.dirname`.
- **`conflicts.ordered` was absent during the sprint:** ruled out — the entry was added 2026-12-23 (commit `2491dd42`, "check migration versions before a merge"), before the sprint ran 2026-12-31.
- **The collision being invisible to git (two branches editing one file):** ruled out — this is the case the check exists for, and git does report no conflict because the two files are distinct paths; the check's job is exactly to compare versions across paths, which it only does within a folder.

## Evidence

- The reproduced check returns `clear` (exit 0) despite the version-65 collision:
  [ordered-files-output.txt](evidences/ordered-files-output.txt)

  ```
  clear
  exit=0
  ```

- The two colliding files, their extracted versions, and the Flyway `locations` per profile:
  [colliding-files.txt](evidences/colliding-files.txt)

  ```
  common/V65_0__earned-commission.sql  (version "65_0" -> 65)  — added by #941 (PR #986)
  test/V65_0__qa-personas.sql          (version "65_0" -> 65)  — already on main, #952 (PR #961)
  application-test.yml (TEST): common,test,seed
  application.yml       (LOCAL): common,local,seed
  application-prod.yml  (PROD): common,local
  ```

- The TEST startup failure that the collision produces is recorded in #992:
  `org.flywaydb.core.api.FlywayException: Found more than one migration with version 65.0`
