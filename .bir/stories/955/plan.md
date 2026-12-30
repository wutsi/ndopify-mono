# Deployed stories are verified on TEST: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-010
**Story:** [#955](https://github.com/wutsi/ndopify-mono/issues/955) (`UI: no`)
**Base:** ab4610b760eff903fdb99418e75fcfe7453c20cc
**Builds on:** none

**Stands on:** the merged TEST QA work of #952 (PR #961), #953 (PR #962) and #954 (PR #963): the TEST-only QA
sign-in `POST /v1/qa/sign-in` and its secret `QA_SIGN_IN_SECRET`, the five QA personas of TEST (three Agent personas in
two reserved cities, `contract-party` with its confirmed address, `visitor` with no account) and the e-mail domain
placeholder `QA_EMAIL_DOMAIN`, `scripts/qa-sign-in.py <persona> <server-url> <portal-url> <state-file>` (the portal
refused when it is not the persona's application's, the cookie from the token's `application`), `scripts/qa-setup.py
<story-id> <server-url> <partner-central-url>` (ends earlier QA leftovers, guards both reserved cities, creates and
signs the story's Mandate `Vérification QA #<story> (fictif)`), `scripts/qa-cleanup.py <story-id> <server-url>
<partner-central-url>` (ends the story's open QA-labelled Mandates), and the root `AGENTS.md` *Contract signing*
exception (#953) and *TEST checks* bullet (#954). Also merged: PR #949 (`QA persona` in `GLOSSARY.md`), the TEST
tenant seed `modules/ndopify-server/src/main/resources/db/migration/test/V1_2_1__refdata-tenant.sql` with the three
TEST web URLs, the TEST deploy jobs `<module>-main.yml` (`deploy-test`), the root `AGENTS.md` budget
(`.github/scripts/check-agent-docs.sh`, 15,000 B; 14,079 B now, so the new bullet fits without pruning), the same
profile's unchanged `environment.sandbox` block, and `TestEnvironmentTest`
(`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentTest.kt`, which already loads
`.agents/project-profile.yaml` with SnakeYAML in a `ndopify-server` unit test). Paths below are relative to the
repository root.

**Goal:** bir's `tester` checks a deployed story on TEST instead of the sandbox: the repository's bir profile
`.agents/project-profile.yaml` gets an `environment.test` with the TEST URLs, what the TEST pages load, the five QA
personas (signing in with `scripts/qa-sign-in.py`, `visitor` with no account), the profile's set-up and clean-up steps
(`scripts/qa-setup.py {story}` before the checks, `scripts/qa-cleanup.py {story}` after them) and the sandbox's
viewports; the root `AGENTS.md` states how a check uses TEST (the deployed commit, the machine variables, the sandbox
kept for pre-merge and display-only stories) within its 15,000-byte budget; `CONTRIBUTING.md` names the machine
variables; and a unit test pins all three files. No product code, UI, script, migration, DTO or route changes.

**Architecture:** `.agents/project-profile.yaml` gains `environment.test` beside the unchanged `environment.sandbox`
and raises `kit.min_version` to `0.4.28`, the bir release that carries
[wutsi/bir#190](https://github.com/wutsi/bir/pull/190) (which runs `environment.test.before`/`after` once per story
with `{story}` filled and honours a story's `**Environment:** sandbox`). The server URL is private and never
committed: the profile names `${NDOPIFY_SERVER_URL}`, the variable the three web apps' `application-test.yml` and the
`deploy-test` jobs already read; the agent reads it from the environment and fills it in the values. The profile does
not name `QA_SIGN_IN_SECRET` or `QA_EMAIL_DOMAIN`: the QA scripts inherit them from the environment, so the agent never
resolves or echoes a credential. The root `AGENTS.md` gains one compact `- **Verification on TEST**` bullet in
*Cross-module rules* right after #954's `- **TEST checks**` bullet; `CONTRIBUTING.md` *Agent runtime* names the three
variables the checking machine exports. A plain unit test in `ndopify-server`
(`QaTestEnvironmentConfigTest`, the `TestEnvironmentTest` / `QaTestDataInstructionsTest` pattern) parses the profile
YAML and reads the two instruction files; it needs no MySQL, no network and no running server. #954's set-up and
clean-up commands are on the default branch with the arguments the profile calls them with; `scripts/qa_common.py`'s
`busy_agent(server_url, token)` takes the server URL (it reads `GET /v1/agents/me`), an internal of #954's scripts
this story does not call. The switch itself is proved on TEST by this story's own manual QA entries (AC4, AC5), which
run through the new profile.

**Tech Stack:** YAML (`.agents/project-profile.yaml`, the bir project profile schema), Markdown (`AGENTS.md`,
`CONTRIBUTING.md`); Kotlin unit test with `kotlin.test` and SnakeYAML (`org.yaml.snakeyaml.Yaml`, already on the
`ndopify-server` test classpath through `TestEnvironmentTest`); `.github/scripts/check-agent-docs.sh` (byte budget);
Markdown lint not configured. No Maven build change, no production source.

**Spec:** the enriched body of story #955 (AC1–AC5, decisions, dependencies, risks and assumptions, out of scope),
PRD-010 §5.2 (`visitor`), §5.3 (how to use TEST for a check), §5.6 (bir's profile configured for TEST), §6, §7 and §9
(#7, #9, #11, #12) on the `bir` branch
([PRD](../prd/010-test-environment-verification/README.md)), and the bir kit's `kit/PROFILE.md` and
`kit/playbooks/environment/personas.md`. No prototype: the PRD's `UI:` is `no` and the story changes no screen.

## File Structure

| File | Change |
| --- | --- |
| `.agents/project-profile.yaml` | Add `environment.test` (URLs, origins, five QA personas, before/after QA data steps, viewports, `mocked: false`); raise `kit.min_version` to the bir release carrying wutsi/bir#190 (≥ 0.4.28) |
| `AGENTS.md` | Add the `- **Verification on TEST**` bullet in *Cross-module rules* right after #954's `- **TEST checks**` bullet (within 15,000 B) |
| `CONTRIBUTING.md` | Name the three machine variables a check on TEST reads, in *Agent runtime* (numbered item 6), after the badge-free top; no other section changes |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestEnvironmentConfigTest.kt` | New: AC1, AC2, AC3 — parses the profile YAML with SnakeYAML and reads `AGENTS.md` and `CONTRIBUTING.md` |

No change to any module's `src/main`, no script, no migration, no DTO, no route, no test fixture or SQL, no workflow:
`clean.sql`, `scripts/qa-sign-in.py`, `scripts/qa-setup.py`, `scripts/qa-cleanup.py`, `scripts/qa_common.py` and
`scripts/qa-templates/signed-mandate.json` are #952/#953/#954's and are used as their plans define them. No
`AGENTS.md` of a module, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md`, `MEMORY.md` or PRD-010 changes.

## Global Constraints

- **TRUST-5, SEC-4.** No secret or credential enters the repository or the profile: the profile names
  `${NDOPIFY_SERVER_URL}` (a URL, not a credential) and neither `QA_SIGN_IN_SECRET` nor `QA_EMAIL_DOMAIN`; the QA
  scripts read the secret and the domain from the inherited environment. No evidence, comment or plan prints a secret
  or a token (PRD-010 §7, §9 #12).
- **OPS-19.** Configuration is external and per environment: the TEST server URL comes from `NDOPIFY_SERVER_URL` (an
  unset variable makes the agent stop and ask, per the profile's `${NAME}` rule), and the three web URLs are the TEST
  tenant seed's. `environment.sandbox` stays, and no `production` environment is added (bir never verifies on
  production).
- **PRIV-1, PRIV-2, PRIV-13, PRIV-19.** The only data a TEST check uses is the invented QA personas' and the QA
  scripts' invented templates; the persona descriptions name no real person; public evidence shows QA data only.
- **DOC-3, DOC-7.** The instructions change where the rule lives (root `AGENTS.md`, user setup in `CONTRIBUTING.md`),
  not in a module `AGENTS.md`; `AGENTS.md` stays within its 15,000-byte budget with no existing rule weakened or
  removed, checked by `.github/scripts/check-agent-docs.sh`.
- **TDD-1, TDD-2, TDD-3, TDD-8.** A failing unit test first, then the profile and the documents; every criterion has
  an `AC<n>` test named after its label — AC1–AC3 in `QaTestEnvironmentConfigTest`, AC4–AC5 as the story's manual QA
  entries on TEST (the deployed environment is what proves them). Assertions use `kotlin.test`; the test parses the
  profile through SnakeYAML as `TestEnvironmentTest` does, and reads the repository files from the module directory
  (`File("../..", ...)`) as `TestEnvironmentTest` and #953/#954's instruction tests do.
- **DRY-1, KISS-1, DEEP-5.** One source of truth per TEST URL: the profile's `urls` holds it once and the test asserts
  each persona command and the two data steps use the same URL as `urls` (the profile has no variable substitution
  besides `${NAME}` environment variables, which the owner should not have to export for public URLs). Sign-in stays
  in `scripts/qa-sign-in.py` and the data flow in `scripts/qa-setup.py`/`qa-cleanup.py` — the profile only calls them
  with their documented arguments. No new abstraction: one test class, two private helpers in it.
- **Do not change:** the product, its endpoints, the QA sign-in, the personas, the seed migrations, `scripts/`,
  `.agents/project-profile.yaml`'s `environment.sandbox`, `components`, `verify`, `conflicts` or `tracker`, the web
  apps, the sandbox, `ndopify-dto`, `ndopify-web-core`, `ndopify-mail`, `ndopify-cli`, any `modules/*/AGENTS.md`,
  `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md`, `MEMORY.md` or PRD-010.

## Review Focus

- **The profile never carries or names a credential.** No `${QA_SIGN_IN_SECRET}`, no `${QA_EMAIL_DOMAIN}`, no
  secret literal anywhere in `.agents/project-profile.yaml` (the test asserts the two names are absent); the server URL
  stays `${NDOPIFY_SERVER_URL}` so the private TEST server URL is not committed. Every `${NAME}` in the profile is a
  value the checking machine exports (`NDOPIFY_SERVER_URL`), never a credential the persona rules forbid reading.
- **The persona keys and portals match the QA plans' `as:` values.** `environment.test.personas` has exactly the five
  keys `busy-agent`, `new-agent`, `rejected-agent`, `contract-party`, `visitor` (the sandbox's names and the `as:` keys
  of #952/#953/#954's QA); the three Agent personas pass the Partner Central URL to `scripts/qa-sign-in.py`,
  `contract-party` passes the E-signature portal URL (the script refuses a portal that is not the persona's
  application's), and each command ends with `{state}`. `visitor` is `auth: { type: none }`. No persona has `fresh` on
  TEST (the playbook runs `fresh` only in the sandbox).
- **The data steps are one-shot and use the story id.** `before` is one step running
  `python3 scripts/qa-setup.py {story} ${NDOPIFY_SERVER_URL} <partner-central-url>`; `after` is one step running
  `python3 scripts/qa-cleanup.py {story} ...`; neither sets `background` or `ready` (they are not servers — only
  `environment.sandbox.before` starts the app), and both pass the same two URLs as the personas. The set-up removes
  earlier leftovers before creating this story's Mandate (#954), so an interrupted run stays safe.
- **URLs and origins are the TEST ones, once in `urls`.** The three TEST web URLs equal the TEST tenant seed's
  `partnerCentralUrl`, `eSignaturePortalUrl` and `publicPortalUrl`; the origins cover what the TEST pages load (the
  two S3 buckets, ImageKit, Google Fonts, jsDelivr). A read page failing on a blocked origin is fixed by adding the
  origin here, never by a workaround in a QA script.
- **The sandbox is untouched and the kit floor is right.** `environment.sandbox` keeps its `mocked: true` block,
  URLs, origins, `sandbox.sh all` before step, personas and viewports; `kit.min_version` is at least `0.4.28` — the
  release that first carries wutsi/bir#190 (0.4.27 does not: `environment.test.before`/`after` were ignored and a
  story could not name the sandbox). An older kit must stop and ask for `bir.py update` instead of checking without
  set-up; the release carrying bir#190 is `0.4.28`, the kit already installed on the checking machine
  (`~/.bir/kit/VERSION`), so the real TEST check (AC4) can run once the story is deployed. Raise `kit.min_version` in
  the same PR: a developer whose run started on the old profile can finish and push, and every later agent on an
  older kit stops cleanly.
- **Instructions stay lean and inside budget.** The new `AGENTS.md` bullet changes only what a check on TEST needs
  (set-up/clean-up, the deployed commit, the machine variables, `visitor`, the sandbox kept for pre-merge and
  `**Environment:** sandbox`); it repeats no #954 rule; `check-agent-docs.sh` prints `ok   AGENTS.md: 14758 / 15000 B`.
  The machine setup (which variables, where their values come from) is in `CONTRIBUTING.md`, not repeated in full in
  `AGENTS.md`.
- **The test pins behaviour the developer could break without noticing.** It fails if a persona key is dropped or
  renamed, a portal URL is swapped, a URL drifts from `urls`, `before`/`after` loses `{story}` or its script, the
  secret's name enters the profile, the sandbox block is changed, `kit.min_version` drops below the release carrying
  bir#190, or `AGENTS.md` loses the rule or passes 15,000 B.

---

### Task 1: Configure TEST in the bir profile (AC1, AC2)

**Files:**
- Modify: `.agents/project-profile.yaml`

**Steps:**
- [ ] **Step 1:** In `.agents/project-profile.yaml`, raise `kit.min_version` from `"0.4.24"` to `"0.4.28"` — the first
  bir release that carries [wutsi/bir#190](https://github.com/wutsi/bir/pull/190) and runs
  `environment.test.before`/`after` once per story and honours a story's `**Environment:** sandbox` (`0.4.27` is the
  last release without them). The kit installed on this machine is already `0.4.28` (`~/.bir/kit/VERSION`), and its
  `~/.bir/kit/PROFILE.md` documents `environment.<name>.before`/`after` (`{story}` filled once per story, `after`
  always run) and the QA naming the sandbox. Extend the comment above `min_version` with that fact instead of
  replacing the sentence about `0.4.24`:

  ```yaml
  kit:
    # The oldest bir the agents may run on; older, they stop and ask for `bir.py update`. 0.4.24 is the first with the
    # `bir` and `investigator` agents; 0.4.28 is the first that runs `environment.test.before`/`after` once per story
    # and honours a story's `**Environment:** sandbox` (wutsi/bir#190).
    min_version: "0.4.28"
  ```

- [ ] **Step 2:** Add the `environment.test` block to the `environment:` mapping, after the `sandbox` block and before
  `branch:`. Keep `environment.sandbox` exactly as it is, and extend the existing `environment:` comment with one
  line saying a story whose QA names `**Environment:** sandbox` is checked there only:

  ```yaml
  environment:
    # Each environment has its own URLs, origins, personas and screenshot settings.
    # `bir-verify` and `bir-investigate` read them, and so does the `tester`, which `bir-ship` runs on each story it
    # deploys: on `test` when it is configured here, otherwise in `sandbox`; a story whose QA names
    # `**Environment:** sandbox` is checked there only.
    sandbox:
  ```

  The new `test` block, verbatim:

  ```yaml
    test:
      # The TEST deployment (Heroku apps), the real backend: a story's check creates its data through the product, signs
      # in as a QA persona with no e-mail code and cleans up. The server URL is private and read from the environment;
      # the QA scripts read the sign-in secret and the e-mail domain from it too, so the profile does not name them.
      mocked: false
      urls: # by component name; a plan's QA `start:` and the QA scripts name one of these
        server: ${NDOPIFY_SERVER_URL}
        partner-central: https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com
        esignature: https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com
        web: https://ndopify-web-test-97e7bcf0539c.herokuapp.com
      origins: # what the TEST pages load besides their own components: originals, logo, resized photos, fonts, widgets
        - https://com-wutsi-ndopify-test.s3.amazonaws.com
        - https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com
        - https://ik.imagekit.io
        - https://fonts.googleapis.com
        - https://fonts.gstatic.com
        - https://cdn.jsdelivr.net
      before: # once per story before its checks: ends earlier QA leftovers, guards the reserved cities, signs the Mandate
        - run: python3 scripts/qa-setup.py {story} ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com
      after: # once per story, whatever the result
        - run: python3 scripts/qa-cleanup.py {story} ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com
      personas:
        # TEST's QA personas (PRD-010 §7): the same keys as the sandbox's and as the QA plans' `as:` values. Sign-in is
        # the command of #952/#953; no persona has a `fresh` command on TEST (only the sandbox makes users).
        busy-agent:
          description: A verified agent who receives the checks' mandates, alone in Ville Test Occupée (Partner Central)
          auth:
            type: command
            run: python3 scripts/qa-sign-in.py busy-agent ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com {state}
        new-agent:
          description: A verified agent who owns nothing, alone in Ville Test Nouvelle (Partner Central)
          auth:
            type: command
            run: python3 scripts/qa-sign-in.py new-agent ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com {state}
        rejected-agent:
          description: An agent whose KYC was rejected (Partner Central)
          auth:
            type: command
            run: python3 scripts/qa-sign-in.py rejected-agent ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com {state}
        contract-party:
          description: The Customer who signs, whose address counts as confirmed (E-signature portal)
          auth:
            type: command
            run: python3 scripts/qa-sign-in.py contract-party ${NDOPIFY_SERVER_URL} https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com {state}
        visitor:
          description: An anonymous visitor of the public site or Partner Central's public wizards
          auth: { type: none }
      default_viewports: [ mobile, desktop ]
      viewports:
        mobile: { device: "iPhone 13" }
        desktop: { width: 1440, height: 900 }
  ```

- [ ] **Step 3:** Check the block parses and matches the schema: `python3 ~/.bir/tools/bir.py doctor .` reports no
  schema error on `environment.test` (the installed kit is `0.4.28`, so no `requires bir` finding; the pre-existing
  `plans.naming is no longer a setting` finding is out of scope here). The Task 3 test parses the YAML with SnakeYAML
  and proves the block's values.

### Task 2: State how a check uses TEST in the instructions (AC3)

**Files:**
- Modify: `AGENTS.md`
- Modify: `CONTRIBUTING.md`

**Steps:**
- [ ] **Step 1:** In the root `AGENTS.md`, add this bullet in *Cross-module rules*, immediately after #954's
  `- **TEST checks**` bullet and before `- **Formatting**` (`- **DTO changes**` stays last):

  ```markdown
  - **Verification on TEST**: bir's `tester` checks a deployed story on TEST — the profile's `environment.test` runs
    `scripts/qa-setup.py` once before the checks and `scripts/qa-cleanup.py` once after them, and signs in as the QA
    persona each criterion names (`visitor` needs no account). TEST runs the commit of the last successful
    `<module>-main.yml` `deploy-test` run on `main`; the checking machine exports `NDOPIFY_SERVER_URL`,
    `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN`, and the scripts read the last two from the environment only
    (`CONTRIBUTING.md`). The sandbox stays for checks before the merge and for a story whose QA names it
    (`**Environment:** sandbox`).
  ```

  Change nothing else in `AGENTS.md`. The bullet is 679 B, so with `AGENTS.md` at 14,079 B on the default branch the
  file becomes 14,758 B of its 15,000 B budget and needs no pruning (verified with
  `.github/scripts/check-agent-docs.sh`). Should CI still report it over 15,000 B, prune only repetition this bullet
  and #954's make (do not remove a rule): drop `(`CONTRIBUTING.md`)`-style pointers before any rule text, and keep
  the bullet's named facts (`environment.test`, `qa-setup.py`, `qa-cleanup.py`, `visitor`, `deploy-test`,
  `**Environment:** sandbox`, the three variable names).

- [ ] **Step 2:** In `CONTRIBUTING.md`, *Agent runtime*, add a numbered item 6 after the current item 5
  (`doctor .`), without editing items 1–5 or the sections around them:

  ```markdown
  6. For the `tester`'s checks on TEST, export the variables the profile's `environment.test` and the QA scripts
     read:
     - `NDOPIFY_SERVER_URL`: the TEST server base URL (the same variable the three web apps' `test` profile reads);
     - `QA_SIGN_IN_SECRET`: the TEST QA sign-in secret (the `ndopify-server-test` Heroku config var);
     - `QA_EMAIL_DOMAIN`: the owner-controlled e-mail domain of the QA persona addresses.
     The QA scripts read the secret and the domain from the environment only; they never appear in the profile, a
     command line, output or evidence.
  ```

- [ ] **Step 3:** Run `.github/scripts/check-agent-docs.sh` from the repository root. Expected: `ok   AGENTS.md:
  14758 / 15000 B` and every other budget ok.

### Task 3: Pin the profile and the instructions with a unit test (AC1, AC2, AC3)

**Files:**
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestEnvironmentConfigTest.kt`

**Steps:**
- [ ] **Step 1:** Write the failing test `QaTestEnvironmentConfigTest` in
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/`, a plain `kotlin.test` unit test
  (no Spring context, no MySQL) reading the repository files from the module directory (`File("../..", ...)`):

  ```kotlin
  package com.wutsi.ndopify.security.server.service

  import org.yaml.snakeyaml.Yaml
  import java.io.File
  import kotlin.test.Test
  import kotlin.test.assertEquals
  import kotlin.test.assertFalse
  import kotlin.test.assertNull
  import kotlin.test.assertTrue

  class QaTestEnvironmentConfigTest {
      private val root = File("../..")
      private val profileText = File(root, ".agents/project-profile.yaml").readText()
      private val profile = Yaml().load<Map<String, Any?>>(profileText)
      private val test = map(map(profile["environment"])["test"])

      @Test
      fun `AC1 - the profile configures TEST with its URLs, origins, QA personas, data steps and viewports`() {
          assertFalse(profileText.contains("QA_SIGN_IN_SECRET"), "the profile names the sign-in secret")
          assertFalse(profileText.contains("QA_EMAIL_DOMAIN"), "the profile names the e-mail domain")
          assertEquals(false, test["mocked"])

          val urls = map(test["urls"])
          assertEquals("\${NDOPIFY_SERVER_URL}", urls["server"])
          assertEquals(PARTNER_CENTRAL, urls["partner-central"])
          assertEquals(E_SIGNATURE, urls["esignature"])
          assertEquals(PUBLIC_SITE, urls["web"])

          val origins = test["origins"] as List<*>
          listOf(
              "https://com-wutsi-ndopify-test.s3.amazonaws.com",
              "https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com",
              "https://ik.imagekit.io",
              "https://fonts.googleapis.com",
              "https://fonts.gstatic.com",
              "https://cdn.jsdelivr.net",
          ).forEach { assertTrue(it in origins, "missing origin $it") }

          val personas = map(test["personas"])
          assertEquals(setOf("busy-agent", "new-agent", "rejected-agent", "contract-party", "visitor"), personas.keys)
          signIn(personas, "busy-agent", PARTNER_CENTRAL)
          signIn(personas, "new-agent", PARTNER_CENTRAL)
          signIn(personas, "rejected-agent", PARTNER_CENTRAL)
          signIn(personas, "contract-party", E_SIGNATURE)
          assertEquals(mapOf("type" to "none"), map(map(personas["visitor"])["auth"]))
          personas.forEach { (name, value) -> assertNull(map(value)["fresh"], "$name has a fresh command on TEST") }

          val setUp = map((test["before"] as List<*>).single())
          assertEquals("python3 scripts/qa-setup.py {story} \${NDOPIFY_SERVER_URL} $PARTNER_CENTRAL", setUp["run"])
          assertNull(setUp["background"])
          assertNull(setUp["ready"])
          val cleanUp = map((test["after"] as List<*>).single())
          assertEquals("python3 scripts/qa-cleanup.py {story} \${NDOPIFY_SERVER_URL} $PARTNER_CENTRAL", cleanUp["run"])
          assertNull(cleanUp["background"])
          assertNull(cleanUp["ready"])

          assertEquals(listOf("mobile", "desktop"), test["default_viewports"])
          assertEquals(setOf("mobile", "desktop"), map(test["viewports"]).keys)
      }

      @Test
      fun `AC2 - the sandbox stays and the kit floor carries bir#190`() {
          val sandbox = map(map(profile["environment"])["sandbox"])
          assertEquals(true, sandbox["mocked"])
          assertEquals("http://localhost:8081", map(sandbox["urls"])["partner-central"])
          assertEquals("modules/ndopify-sandbox/sandbox.sh all", map((sandbox["before"] as List<*>).single())["run"])
          assertTrue(map(sandbox["personas"]).keys.containsAll(setOf("busy-agent", "contract-party", "visitor")))

          val minVersion = map(profile["kit"])["min_version"] as String
          assertTrue(atLeast(minVersion, "0.4.28"), "kit.min_version $minVersion must carry wutsi/bir#190")
      }

      @Test
      fun `AC3 - the agent instructions tell how a check uses TEST and stay within budget`() {
          val agentsFile = File(root, "AGENTS.md")
          val agents = agentsFile.readText()
          val start = agents.indexOf("- **Verification on TEST**")
          assertTrue(start >= 0, "AGENTS.md has no Verification on TEST rule")
          val end = agents.indexOf("\n- **", start + 1).takeIf { it >= 0 } ?: agents.length
          val rule = agents.substring(start, end)
          listOf(
              "environment.test",
              "qa-setup.py",
              "qa-cleanup.py",
              "visitor",
              "deploy-test",
              "**Environment:** sandbox",
              "NDOPIFY_SERVER_URL",
              "QA_SIGN_IN_SECRET",
              "QA_EMAIL_DOMAIN",
          ).forEach { assertTrue(it in rule, "the Verification on TEST rule does not name $it") }
          assertTrue(agentsFile.readBytes().size <= 15_000, "AGENTS.md is over its 15,000 B budget")

          val contributing = File(root, "CONTRIBUTING.md").readText()
          listOf("NDOPIFY_SERVER_URL", "QA_SIGN_IN_SECRET", "QA_EMAIL_DOMAIN").forEach {
              assertTrue(it in contributing, "CONTRIBUTING.md does not name $it")
          }
      }

      private fun signIn(personas: Map<String, Any?>, name: String, portal: String) {
          val auth = map(map(personas[name])["auth"])
          assertEquals("command", auth["type"], name)
          assertEquals(
              "python3 scripts/qa-sign-in.py $name \${NDOPIFY_SERVER_URL} $portal {state}",
              auth["run"],
              name,
          )
      }

      @Suppress("UNCHECKED_CAST")
      private fun map(value: Any?): Map<String, Any?> = value as Map<String, Any?>

      private fun atLeast(version: String, floor: String): Boolean {
          val actual = version.split(".").map { it.toInt() }
          val required = floor.split(".").map { it.toInt() }
          for (i in 0 until maxOf(actual.size, required.size)) {
              val a = actual.getOrElse(i) { 0 }
              val b = required.getOrElse(i) { 0 }
              if (a != b) {
                  return a > b
              }
          }
          return true
      }

      private companion object {
          const val PARTNER_CENTRAL = "https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com"
          const val E_SIGNATURE = "https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com"
          const val PUBLIC_SITE = "https://ndopify-web-test-97e7bcf0539c.herokuapp.com"
      }
  }
  ```

- [ ] **Step 2:** Run it before Task 1 and Task 2 are done: it fails on `environment.test` being null; the unit test
  turns green (3 tests) once the profile and both documents are in place.

### Task 4: Verification

**Steps:**
- [ ] **Step 1:** Check `git status --porcelain` lists only the four files of this plan (`.agents/project-profile.yaml`,
  `AGENTS.md`, `CONTRIBUTING.md`, `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestEnvironmentConfigTest.kt`).
- [ ] **Step 2:** `python3 ~/.bir/tools/bir.py doctor .` reports no schema error on `environment.test` and no
  `requires bir` finding (the installed kit is `0.4.28`; only the pre-existing `plans.naming` finding remains), and
  `.github/scripts/check-agent-docs.sh` prints `ok   AGENTS.md: 14758 / 15000 B`.
- [ ] **Step 3:** Run the targeted tests and the compile check, not the full suite (bir-implement §3: CI runs the full
  server verify on the pull request, and the pre-existing `Qa*` endpoint tests need MySQL and SMTP):
  `python3 ~/.bir/kit/scripts/verify.py format server` (ktlint), then
  `mvn -B -Pfast -pl modules/ndopify-server -am test -Dtest='QaTestEnvironmentConfigTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (green, 3 tests, no MySQL), then `python3 ~/.bir/kit/scripts/verify.py compile server` (compiles).
- [ ] **Step 4:** Review the root `AGENTS.md` bullet and the `environment.test` block against the *Review Focus*: no
  secret name, `${NDOPIFY_SERVER_URL}` unchanged, five persona keys, right portals, `{story}` in `before`/`after`,
  sandbox untouched, budget ok. Stop once verified; do not run a real TEST check from the pull request.

## QA

```yaml
- ac: AC1
  type: covered
  title: "The profile configures TEST with its URLs, origins, QA personas, data steps and viewports"
  note: "QaTestEnvironmentConfigTest parses .agents/project-profile.yaml and pins the TEST URLs, origins, five personas and their portals, the before/after commands with {story}, the viewports and the absence of a secret; TEST's deployment changes none of the file."
- ac: AC2
  type: covered
  title: "The sandbox stays and the kit floor carries bir#190"
  note: "QaTestEnvironmentConfigTest pins environment.sandbox unchanged and kit.min_version at least 0.4.28, the release that carries wutsi/bir#190; the kit's run-time behaviour is tested in wutsi/bir, not here."
- ac: AC3
  type: covered
  title: "The agent instructions tell how a check uses TEST and stay within budget"
  note: "QaTestEnvironmentConfigTest reads AGENTS.md and CONTRIBUTING.md and asserts the Verification on TEST rule and the three variables; .github/scripts/check-agent-docs.sh enforces the 15,000-byte budget in CI."
- ac: AC4
  type: manual
  title: "The tester checks this story on TEST, not in the sandbox"
  as: busy-agent
  start: "partner-central: /"
  steps:
    - "Open Partner Central on TEST at / — no sign-in page and no e-mail code."
    - "Read the Espace agent page's *Mes mandats* section."
    - "Open the mandate card shown there and read its status."
  expect:
    - "Partner Central opens signed in as Brigitte Occupée (fictif), with no e-mail or code step."
    - "*Mes mandats* shows one active mandate for Marc Locataire (fictif), Location, tagged Actif, in Quartier Test Occupé 1."
    - "The mandate page opens with the status Actif."
  note: "The profile's environment.test set-up creates that Mandate (label Vérification QA #955 (fictif)) before this script and its clean-up cancels it after the story's checks; the check runs in test, never in the sandbox, and the evidence shows QA data only, never a secret or a token."
- ac: AC5
  type: manual
  title: "A visitor check needs no account on TEST"
  as: visitor
  start: "web: /"
  steps:
    - "Open the public site on TEST at /."
  expect:
    - "The public site's home page loads with no sign-in page and no e-mail code."
    - "The tenant's logo and the public search show on the page."
  note: "The visitor persona has no account (auth type none): no session, cookie or e-mail code is created."
```
