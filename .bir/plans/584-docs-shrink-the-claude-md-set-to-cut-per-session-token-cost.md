# Shrink the CLAUDE.md set Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cut the seven agent instruction files from 99,961 B to under 70,000 B without losing a rule, and make the size budget a CI gate instead of a habit.

**Architecture:** Prose-only rewrite of the seven `CLAUDE.md` files, driven by one test: a line stays only if it is a rule an agent could break and no test or KDoc enforces (DOC-3). The cuts come from the ranges issue #584 names — page-by-page narration, per-domain and per-package inventories, issue history, rules restated across the web apps. `DOC-7` gains the byte measure and the test; `.github/tools/check_agents.py` gains a `check_doc_sizes` that fails over the budget, with unit tests, and `.github/workflows/agents.yml` gains `modules/*/CLAUDE.md` in its path filters so a module file change runs it. No Kotlin, no test outside `.github/tools/`, no behaviour.

**Tech Stack:** Markdown instruction files; Python 3 (`pathlib`, `unittest`); the `agents` GitHub Actions workflow; `wc -c` and `grep` for verification.

**Spec:** the enriched body of issue #584 — https://github.com/wutsi/ndopify-mono/issues/584 (the design artifact; no separate spec document).

## Global Constraints

- A line survives only if it is a rule an agent could break and no test or KDoc enforces; a feature's behaviour stays in its KDoc, its tests and its plan, never in an instruction file. (DOC-3)
- Budgets in bytes, measured on the file: `CLAUDE.md` ≤ 12,000 B; each regular module file ≤ 16,000 B; `modules/ndopify-web-core/CLAUDE.md` and `modules/ndopify-dto/CLAUDE.md` ≤ 4,000 B. A cap is a ceiling, not a target. (DOC-7)
- The numbers live once, as constants in `.github/tools/check_agents.py`; each file's scope block states its own number. The checker enforces, the prose declares. (DRY-1, KISS-1)
- One home per shared rule: cross-app facts stay in the root `CLAUDE.md`; the web-app build, PWA and asset detail stays in `modules/ndopify-partner-central/CLAUDE.md`; `ndopify-web` and `ndopify-esignature` point at it rather than restate it. (SOC-3, DRY-1)
- No issue reference (`#NNN`) and no "retired with …" history survives in the seven files; the plans hold them.
- Nothing but the seven instruction files, `.github/tools/check_agents.py`, `.github/tools/test_check_agents.py`, the two `.github/workflows/agents.yml` path filters and `DOC-7` changes. No Kotlin, no module `pom.xml`, no DTO or web-core release, no `DESIGN.md`, no other reference file, no `MEMORY.md`, no UI. (YAGNI-1, DOC-3)
- `AGENTS.md` is a symlink to `CLAUDE.md`; it stays one and is measured once.
- Instruction prose and comments stay in English; the French product copy quoted inside a rule is left as it is. (DOC-4)
- Tests come before the implementation: Task 1's over-budget tests fail before `check_doc_sizes` exists, and `test_repository_is_clean` stays red from Task 1 until Task 8 is done — that red is the progress meter, not a defect. (TDD-1, TDD-2)
- Every task ends in its own commit; a task's commits are its own concern and nothing else.
- The per-file targets below (root 11,500; server 15,500; partner-central 15,000; web 10,000; esignature 7,000) sum with the two small files to about 66,250 B, under the story's 70,000 B ceiling and near its ~59 KB target.

## Review Focus

- A rule deleted with the narration it sat in — esignature's "never a link to the signed PDF" and "the verify page shows only four fields", web's "never the exact address, only city/neighbourhood/landmark", partner-central's "another agent's client is never named or linked", server's "the local file servlet exists only on `local`" and "there is no per-IP limit worth trusting", web's "a SOLD or RENTED listing never shows *Sous offre*". Each task's survival list is the check.
- A file that reaches its budget by deleting cross-cutting rules instead of narration — the cuts must come from the ranges the story names, and a rule moves to a surviving section rather than disappearing.
- The budget table drifting from the prose: the checker says 12,000 / 16,000 / 4,000 and every scope block says the same number for its file — a compliant tree must pass, an over-budget one must fail.
- The checker counting `AGENTS.md` (a symlink to `CLAUDE.md`) twice, or a "fix" replacing the symlink with a copy that doubles the root's cost.
- The `agents` workflow still not triggering on a `modules/*/CLAUDE.md` edit, so the new check never runs.
- A page's statuses or a message's wording left behind, or a rule still stated twice across `ndopify-web` and `ndopify-partner-central` — grep `#NNN`, then read the two files against each other.

---

### Task 1: The byte-budget check, its unit tests and the workflow path

**Files:**
- Modify: `.github/tools/check_agents.py`
- Modify: `.github/tools/test_check_agents.py`
- Modify: `.github/workflows/agents.yml` (the `pull_request` and `push` `paths` lists)

**Interfaces:**
- Produces `check_doc_sizes(root: Path) -> list[str]`, registered in `main`'s check tuple; the module constants `DOC_BUDGET = 12_000`, `MODULE_BUDGET = 16_000`, `SMALL_MODULE_BUDGET = 4_000`, `SMALL_MODULES = {"ndopify-web-core", "ndopify-dto"}`; a finding string of the shape `<path>: <size> B exceeds its <budget> B budget (DOC-7)`. Tasks 3–8 read this finding to know what is left.

- [ ] **Step 1: Write the failing tests**

Append to `CheckAgentsTest` in `.github/tools/test_check_agents.py`, after `test_repository_is_clean`:

```python
    def test_root_doc_one_byte_over_budget(self):
        self.write("CLAUDE.md", "x" * 12_001)
        self.assertTrue(any("CLAUDE.md" in f and "12,000 B" in f for f in self.findings()))

    def test_root_doc_at_budget(self):
        self.write("CLAUDE.md", "x" * 12_000)
        self.assertEqual([], self.findings())

    def test_module_doc_over_budget(self):
        self.write("modules/ndopify-server/CLAUDE.md", "x" * 16_001)
        self.assertTrue(any("ndopify-server/CLAUDE.md" in f and "16,000 B" in f for f in self.findings()))

    def test_module_doc_at_budget(self):
        self.write("modules/ndopify-server/CLAUDE.md", "x" * 16_000)
        self.assertEqual([], self.findings())

    def test_small_module_doc_over_its_budget(self):
        self.write("modules/ndopify-web-core/CLAUDE.md", "x" * 4_001)
        self.assertTrue(any("ndopify-web-core/CLAUDE.md" in f and "4,000 B" in f for f in self.findings()))
```

- [ ] **Step 2: Run the tests to see them fail**

Run: `python3 -m unittest discover -s .github/tools -p 'test_*.py' -v`
Expected: the three `over_budget` tests fail — no finding is produced — and the two `at_budget` tests pass for the wrong reason (no check runs). `test_repository_is_clean` passes.

- [ ] **Step 3: Implement `check_doc_sizes`**

In `.github/tools/check_agents.py`, beside the other module constants near `CONFLICT_PASS`:

```python
DOC_BUDGET = 12_000
MODULE_BUDGET = 16_000
SMALL_MODULE_BUDGET = 4_000
SMALL_MODULES = {"ndopify-web-core", "ndopify-dto"}
```

Add after `check_no_force_push`, with this docstring and shape:

```python
def check_doc_sizes(root: Path) -> list[str]:
    """Every instruction file stays within its byte budget (DOC-7): bytes are what a session pays for it.

    `AGENTS.md` is a symlink to the root file and is never measured on its own. A file that does not exist is not a
    finding; a module under `SMALL_MODULES` has the smaller budget.
    """
```

The body: iterate `[root / "CLAUDE.md"] + sorted(root.glob("modules/*/CLAUDE.md"))`, skip a path that does not exist, take `path.stat().st_size`, pick the budget from `SMALL_MODULE_BUDGET` when `path.parent.name in SMALL_MODULES` and `MODULE_BUDGET` otherwise (`DOC_BUDGET` for the root path), and append `f"{_rel(path, root)}: {size:,} B exceeds its {budget:,} B budget (DOC-7)"` when `size > budget`. Register `check_doc_sizes` in `main`'s tuple after `check_no_force_push`.

- [ ] **Step 4: Run the tests again**

Run: `python3 -m unittest discover -s .github/tools -p 'test_*.py' -v`
Expected: the five new tests pass. `test_repository_is_clean` now **fails**, naming `CLAUDE.md`, `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md` and `modules/ndopify-web/CLAUDE.md` — the four files Tasks 3–6 shrink. `ndopify-esignature` is already under 16,000 B and does not appear; Task 7 still cuts its narration because the story asks for it. That failure is expected until Task 8.

- [ ] **Step 5: Make the workflow run on a module instruction edit**

In `.github/workflows/agents.yml`, add `            - 'modules/*/CLAUDE.md'` immediately after the `            - 'CLAUDE.md'` entry in **both** the `pull_request` and the `push` `paths` lists.

- [ ] **Step 6: Verify the workflow carries both filters**

Run: `grep -c "modules/\*/CLAUDE.md" .github/workflows/agents.yml`
Expected: `2`.

- [ ] **Step 7: Commit**

```bash
git add .github/tools/check_agents.py .github/tools/test_check_agents.py .github/workflows/agents.yml
git commit -m "feat(agents): enforce the CLAUDE.md byte budget in CI"
```

### Task 2: DOC-7 states the byte budget and the keep-test

**Files:**
- Modify: `.claude/references/engineering/coding-principles.md` (the `DOC-7` rule)

**Interfaces:**
- Consumes: nothing.
- Produces: the rule the seven scope blocks point at; Tasks 3–8 cite `DOC-7`, not its text.

- [ ] **Step 1: Replace the DOC-7 rule**

Replace the two lines that begin `- **DOC-7 (MUST).** An agent instructions file stays within its size budget` with:

```markdown
- **DOC-7 (MUST).** An agent instructions file stays within its size budget, measured in bytes because that is what a
  session pays for it (the repository's instructions set the budget; a check enforces it). A line survives only if it
  is a rule an agent could break and no test or KDoc enforces it — a line a gate, a test or the code already settles
  is dropped. A change that would exceed the budget replaces or prunes text in the same PR rather than appending.
```

- [ ] **Step 2: Verify the rule is generic**

Run:

```bash
f=.claude/references/engineering/coding-principles.md
grep -q 'measured in bytes' "$f" && \
grep -q 'no test or KDoc enforces' "$f" && \
grep -q 'replaces or prunes text' "$f" && \
! grep -qiE 'ndopify|modules/|spring boot' "$f" && echo PASS
```

Expected: `PASS` — the file still names no repository, module or framework.

- [ ] **Step 3: Commit**

```bash
git add .claude/references/engineering/coding-principles.md
git commit -m "docs(principles): DOC-7 budgets agent instructions in bytes"
```

### Task 3: The root `CLAUDE.md` — 18,219 B to at most 12,000 B

**Files:**
- Modify: `CLAUDE.md` (target 11,500 B)

**Interfaces:**
- Consumes: the `12,000 B` budget and the finding shape of Task 1; the `DOC-7` wording of Task 2.
- Produces: the scope-block wording Tasks 4–8 reuse (`> **Scope:** … Budget: <n>,000 B …`), and the one home of the cross-app rules the module files point at.

- [ ] **Step 1: Replace the *Size budget* paragraph with the scope and budget block**

Replace the paragraph

```markdown
**Size budget** (`DOC-7`): 300 lines for this file and for each module `CLAUDE.md`. They hold conventions and
cross-cutting rules only. A feature's behaviour (an endpoint, a page, a message, a field, an error sentence) goes in
its KDoc, its tests and its plan, never here (`DOC-3`). An edit that would go over the budget replaces or prunes text
in the same PR.
```

with:

```markdown
**Scope and budget** (`DOC-3`, `DOC-7`): this file holds only conventions and cross-cutting rules. A line stays only
if it is a rule an agent could break and no test or KDoc enforces; a feature's behaviour goes in its KDoc, its tests
and its plan, never here. Budget: 12,000 B, enforced by `.github/tools/check_agents.py`; an edit that would exceed it
replaces or prunes text in the same PR.
```

- [ ] **Step 2: Drop *Key Configuration Files***

Delete the whole `## Key Configuration Files` section (its heading and five bullets), and the blank line that leaves before `## README.md Files`.

- [ ] **Step 3: Compress *Project Status* and *Repository Layout***

One line per module (name — what it is, its package, its port where it has one): `ndopify-dto`, `ndopify-server`, `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web`, `ndopify-web-core`. Keep verbatim in meaning: all six are in the root reactor; the Spring Boot apps deploy to Heroku by their own workflows and the two libraries release to GitHub Packages; there is no SDK, admin console or tracking-server — do not assume one or scaffold code that depends on it; each module has its own `CLAUDE.md`, and module-specific guidance stays there.

*Repository Layout* becomes one bullet per area — `modules/`, `pom.xml` + `settings.xml`, `.github/workflows/` with the per-module `<module>-pr.yml` / `<module>-main.yml` and the badges, `docs/prd/<NNN>-<slug>/` with `plans/` on the `design` branch, `docs/superpowers/` (on `main` only the pointer; plans and specs live on the `design` branch, a story with no PRD files `<id>-<title>.md`, a PRD story under that PRD's `plans/`, an agent change `<YYYY-MM-DD>-<topic>.md`), `.claude/` + the reference sets + `docs/agentic-workflow.md`, `MEMORY.md`.

- [ ] **Step 4: Compress *Build & Test Commands* and *Running the Server***

One block of the commands, one line on which modules need MySQL and which do not, one line on the coverage gate and where the thresholds live:

```bash
mvn install -Dheadless=true            # whole reactor
cd modules/<module-name> && mvn package
mvn test                               # a module's tests; -Dtest=Class / -Dtest=Class#method for one
mvn validate                           # ktlint, part of every build; antrun:run@ktlint-format fixes most
mvn verify                             # ktlint + tests + the JaCoCo coverage gate
```

Keep: `ndopify-server` endpoint tests run against a real MySQL (Flyway-migrated) and need one; the three web apps and `ndopify-web-core` are plain unit / standalone `MockMvc` tests; `ndopify-dto` has none.

*Running the Server* becomes the four one-line commands (server 8080 with Swagger at `/api.html`, partner-central 8081, web 8082, esignature 8083), then keep: the web apps find their tenant by matching the request URL against `partnerCentralUrl` / `publicPortalUrl` / `eSignaturePortalUrl`, so the local seed data points them at `http://localhost:<port>`; first-time setup imports reference data with the `curl "http://localhost:8080/v1/locations/import?country=<ISO>"`.

- [ ] **Step 5: Compress *Environment Setup***

One bullet per requirement, keeping every invariant: JDK 25 and Maven 3.9+; MySQL 8+ with `root` having **no password**; an SMTP server on `localhost:1025` for the server's e-mails; no JWT secret to set locally (a dummy in `application.yml`, `JWT_SECRET` deployed, at least 32 bytes); `DEEPSEEK_API_KEY` for the two Spring AI clients (optional locally, required by the `test` and `prod` profiles, also read by the OpenCode agents); `TELEGRAM_TOKEN` with **no default** — the app does not start without it, a separate dev bot locally, and in webhook mode it also reads `SERVER_URL` and `TELEGRAM_WEBHOOK_SECRET`; `TELEGRAM_BOT_USERNAME` with **no default**, for the connection e-mail's `t.me` deep link; no RabbitMQ or broker is wired; the MTN credentials default to dummy sandbox values.

- [ ] **Step 6: Tighten the remaining sections without dropping a rule**

Keep every rule in *Architecture Overview* (the module-dependency diagram and its three prohibitions: `ndopify-dto` never depends on a module, the web apps never build-depend on `ndopify-server` nor each other, shared web infrastructure lives in `ndopify-web-core` and a fix there needs a release and a version bump), *Cross-module rules* (tenancy, token trust, contract signing, formatting, design system, prototypes, DTO release, memory), *Testing Conventions* (`kotlin.test`, `mockito-kotlin`), *Code Style* (ktlint, KDoc, French UI / English code), *Engineering principles* (the six sets, their registration in the profile, and the binding sentence) and *README.md Files* (CI-managed badges, a targeted edit, never clobber the badge block). Compress wording and examples; merge the two *Engineering principles* paragraphs into one.

- [ ] **Step 7: Verify the size and the surviving rules**

Run:

```bash
f=CLAUDE.md
test "$(wc -c < "$f")" -le 12000 && \
grep -q 'Do not assume' "$f" && \
grep -q 'must never depend on another module' "$f" && \
grep -q 'no admin bypass' "$f" && \
grep -q 'never a hard-coded pattern' "$f" && \
grep -q '401 from it clears' "$f" && \
grep -q 'never serve it' "$f" && \
grep -q 'no password' "$f" && \
grep -q 'no default' "$f" && \
grep -q 'No RabbitMQ' "$f" && \
grep -q 'kotlin.test' "$f" && \
grep -q 'mockito-kotlin' "$f" && \
grep -q 'CI-managed badges' "$f" && \
grep -q 'MEMORY.md' "$f" && \
grep -q -- '-Dheadless=true' "$f" && \
grep -q 'ktlint-format' "$f" && \
! grep -q 'Key Configuration Files' "$f" && \
! grep -nE '#[0-9]{3,}' "$f" && echo PASS
```

Expected: `PASS`. `wc -c CLAUDE.md` prints the new size; the checker lists only the three module files still over budget (server, partner-central, web):

```bash
python3 .github/tools/check_agents.py
```

- [ ] **Step 8: Commit**

```bash
git add CLAUDE.md
git commit -m "docs: shrink the root CLAUDE.md to its byte budget"
```

### Task 4: `modules/ndopify-server/CLAUDE.md` — 23,261 B to at most 16,000 B

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (target 15,500 B)

**Interfaces:**
- Consumes: the `16,000 B` budget and the scope-block wording of Task 3.
- Produces: nothing later tasks use.

- [ ] **Step 1: Delete the `## Domains` inventory (lines 72–96)**

Delete the whole section, heading included. Nothing moves: a domain's DTOs live in `ndopify-dto` (*Code Organization*), the error classes are in *Code Organization*'s errors bullet, and the global, non-tenant-scoped entities are listed in *Multi-Tenancy*.

- [ ] **Step 2: Delete the `## platform` inventory (lines 186–206), keeping its rules as a short section**

Replace it with `## Platform rules` and these rules, one line each (the package names are what the rules are about, not an inventory):

- A direct upload presigns and verifies the browser's upload (`platform/storage`, S3 only: `{url: null}` on local, where the multipart endpoint is the fallback); the local file servlet and its public route exist **only** on `local`.
- Image work is memory-bounded on purpose — dimensions read from the header, subsampled decode, capped concurrency — because the dyno runs `-Xmx300m`.
- There is no per-IP limit worth trusting: behind Heroku's router the client address is a client-supplied `X-Forwarded-For`.
- Telegram runs **one** transport, picked by `ndopify.telegram.transport`: long polling locally (it clears the webhook first) or the webhook in TEST/PROD, which registers `${SERVER_URL}/telegram/webhook`. The webhook is public and protected only by the `X-Telegram-Bot-Api-Secret-Token` header. An update carries no JWT and no tenant: the chat's global `T_AGENT_TELEGRAM` row names the tenant and agent, and `TenantSessionScope.reopen()` replaces the session opened before the tenant was known. The token is never logged.

- [ ] **Step 3: Replace the scope block and tighten the remaining sections**

Replace the `> **Scope:**` line with:

```markdown
> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 16,000 B, enforced by `.github/tools/check_agents.py` (`DOC-7`).
```

Keep every rule in *Code Organization* (the layering, the endpoint/service split, errors and their 401 → 404 → 403 → 409 order, searches, writes, the forced scope, mailets, botlets, jobs, formatting, the one-way domain dependencies), *Cross-cutting rules* (the party's own act, privacy in outputs, no `REJECTED` listing status, async e-mails and their tenant/session handling, conversations, locking and optimistic locking, ops endpoints), *Multi-Tenancy*, *Testing Patterns*, *Database Migrations* and *Custom JPA Utilities*. Compress wording: drop the client-class inventories in *Locking* and *Testing Patterns* to one example each, and the `src/main/resources/` content list to the load-bearing entries (Flyway, MJML, contract templates, `messages.properties`).

- [ ] **Step 4: Verify the size and the surviving rules**

Run:

```bash
f=modules/ndopify-server/CLAUDE.md
test "$(wc -c < "$f")" -le 16000 && \
grep -q 'local file servlet' "$f" && \
grep -q 'no per-IP limit worth trusting' "$f" && \
grep -q 'Telegram runs' "$f" && \
grep -q 'X-Telegram-Bot-Api-Secret-Token' "$f" && \
grep -q 'The token is never logged' "$f" && \
grep -q -- '-Xmx300m' "$f" && \
grep -q 'no admin bypass' "$f" && \
grep -q 'signatureHash' "$f" && \
grep -q 'signedContentUrl' "$f" && \
grep -q 'REJECTED' "$f" && \
grep -q 'AFTER_COMMIT' "$f" && \
grep -q 'contract first' "$f" && \
grep -q 'OpsEndpoint' "$f" && \
grep -q 'NO_TENANT' "$f" && \
grep -q 'never modify an existing migration' "$f" && \
grep -q 'EnumConverter' "$f" && \
! grep -q '^## Domains' "$f" && \
! grep -q '^## platform' "$f" && \
! grep -nE '#[0-9]{3,}' "$f" && echo PASS
```

Expected: `PASS`.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): cut the domain and platform inventories from CLAUDE.md"
```

### Task 5: `modules/ndopify-partner-central/CLAUDE.md` — 18,692 B to at most 16,000 B

**Files:**
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (target 15,000 B)

**Interfaces:**
- Consumes: the `16,000 B` budget and the scope-block wording of Task 3.
- Produces: the one home of the web-app build, PWA and asset detail that Tasks 6 and 7 point at.

- [ ] **Step 1: Delete the `## Pages` table (lines 175–205)**

Delete the whole `## Pages` section — its heading, the sentence under it (`One line per area; …`) and the table — up to `## Testing Patterns`. The rules it held live in *Cross-cutting rules* (the `/locations` proxy answers 401, never the sign-in redirect; a page's actions are post-redirect-get with a flash) and in each controller's KDoc.

- [ ] **Step 2: Drop the retired-wizard history from *Prototype***

Replace the prototype section's last sentence (the one that begins with the backticked `mandate/close.html` and contains `retired with #520`) with: `Never delete anything in it: a page with no route stays as the record.`

- [ ] **Step 3: Replace the scope block and tighten the remaining sections**

Replace the `> **Scope:**` line with the same block as Task 4, with `16,000 B`.

Keep every rule in *Code Organization* (the feature package's five files, the clients on the web-core interceptors, the security/config wiring and the `AccessTokenRenewalFilter`-not-a-`@Bean` rule), *Templates and fragments* (include, never copy; the `head.html` / `user-menu.html` / `agent-card.html` / `review.html` roles; the one `messages.properties` rule), *Assets* (build order, direct upload's `attachTimeout`, slim-select, the `AssetCacheFilter` table, PWA), *Cross-cutting rules* (all four sub-sections), *Parallel reads*, *Testing Patterns* and *Configuration*. Compress wording only: merge *Authentication and identity*'s bullets that restate the root's token trust into one line pointing at the root.

- [ ] **Step 4: Verify the size and the surviving rules**

Run:

```bash
f=modules/ndopify-partner-central/CLAUDE.md
test "$(wc -c < "$f")" -le 16000 && \
grep -q 'never a link' "$f" && \
grep -q 'never copy their markup' "$f" && \
grep -q 'never named nor linked' "$f" && \
grep -q 'never from a form or URL' "$f" && \
grep -q 'Every page works without JavaScript' "$f" && \
grep -q 'no-cache, must-revalidate' "$f" && \
grep -q 'AccessTokenRenewalFilter' "$f" && \
grep -q 'a 409' "$f" && \
grep -q 'only validation' "$f" && \
! grep -q '^## Pages' "$f" && \
! grep -nE '#[0-9]{3,}|retired with' "$f" && echo PASS
```

Expected: `PASS`.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(npc): cut the page table and history from CLAUDE.md"
```

### Task 6: `modules/ndopify-web/CLAUDE.md` — 18,290 B to at most 16,000 B

**Files:**
- Modify: `modules/ndopify-web/CLAUDE.md` (target 10,000 B)

**Interfaces:**
- Consumes: the `16,000 B` budget and the scope-block wording of Task 3; the web-app build/PWA/asset home of Task 5.
- Produces: nothing later tasks use.

- [ ] **Step 1: Delete the page-by-page narration (lines 21–106)**

Delete the `ui/home/` … `ui/visit/` bullets. Keep, as rules in *Code Organization* or *Cross-cutting rules*:

- `ui/<feature>/` is one package per page, as Partner Central's; `ui/home`, `ui/owner` and `ui/agent` build their call to action with `ui/layout/PartnerCentralUrls.of(tenant, path)`, left out when the tenant has no `partnerCentralUrl`.
- The public listing page and the match page share `fragments/listing-body.html` (`ListingPages`); the match page adds the visit fee to the conditions note.
- A SOLD or RENTED listing keeps its public page, showing its last published price — never a closing price — with its conditions left out and no call to action, and it never shows *Sous offre*.
- A customer link's `?token=` goes into the `__nweb_access_token` cookie and is stripped from the address only without a live session; an incoming token never replaces a live session.
- A visit page never shows the exact address or a map, only the city, neighbourhood and landmark; the customer's check-in code shows only on a CONFIRMED visit; the visit fee is stated only while the visit is REQUESTED, CONFIRMED or CHECKED_IN.
- A listing, agent or customer that ndopify-server no longer serves is not an error: its card is omitted, a gone agent's card says "votre agent", a gone customer's contact is hidden.

- [ ] **Step 2: Compress the assets and PWA blocks to this app's own facts, and point at the shared ones**

The web-app build, the asset cache policy and the PWA offline rules have one home, `modules/ndopify-partner-central/CLAUDE.md` *Assets* (Task 5). State them here as one pointer line — "the build (`src/main/assets`, `build-assets.mjs`, the dist never committed), the `AssetCacheFilter` policy and the offline-page rules are Partner Central's *Assets*; what follows is only where this app differs" — then keep only the differences:

- The CSS and JS sources merge in a fixed order and every page loads the two bundles through `fragments/head.html`; the file order is deliberate (append where dependencies allow, never reorder); one page script per page gated on the body's `data-page`; served files have English names; scripts only enhance.
- `/manifest.json` is a controller (`ManifestController`, `.json` because Tomcat has no `.webmanifest` mapping) rendering the tenant's icons **all-or-nothing**: its 192/512/maskable variants, else its `iconUrl` alone with `sizes` omitted, else Ndopify's bundled icons — never mixed, or Chrome could pick Ndopify's 512 and mis-brand the install. `apple-touch-icon` and the web-app title follow the same fallback.
- `sw.js` is generated, handles navigations network-first to `/offline.html`, precaches those two URLs only, and on activate deletes only its own `nweb-offline-` caches. `/offline.html` is self-contained.
- HTML and API responses are never cached: they carry a customer's token and personal data.

- [ ] **Step 3: Replace the scope block and tighten the rest**

Add the scope block (as Task 4, `16,000 B`) under the title. Keep the intro's token rules (`public-portal` token, its cookie, 30-day non-renewable links, a 401 clears), *Code Organization*'s remaining bullets (`ui/logout`, `HttpClientErrorHandler`, `TenantAdvice` restricted to `ui/` so `/actuator/health` answers without a tenant, the clients, `VisitSlots`, `config/` — the public paths live in `SecurityConfiguration` and a new page must be added there or it is denied), the prototype rule (`src/main/html/mvp/`, `v1/`, the root: never serve it, never delete or clean up anything in it), *Testing Patterns* and *Build*.

- [ ] **Step 4: Verify the size and the surviving rules**

Run:

```bash
f=modules/ndopify-web/CLAUDE.md
test "$(wc -c < "$f")" -le 16000 && \
grep -q 'PartnerCentralUrls.of' "$f" && \
grep -q 'never a closing price' "$f" && \
grep -q 'never replaces a live session' "$f" && \
grep -q 'only the city, neighbourhood and landmark' "$f" && \
grep -q 'votre agent' "$f" && \
grep -q 'never cached\|never be cached' "$f" && \
grep -q 'all-or-nothing' "$f" && \
grep -q 'never mix\|never mixed' "$f" && \
grep -q 'reorder' "$f" && \
grep -q 'never serve it' "$f" && \
grep -q 'without a tenant lookup' "$f" && \
! grep -nE '#[0-9]{3,}' "$f" && echo PASS
```

Expected: `PASS`.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-web/CLAUDE.md
git commit -m "docs(web): cut the page walkthroughs from CLAUDE.md"
```

### Task 7: `modules/ndopify-esignature/CLAUDE.md` — 14,633 B to at most 16,000 B

**Files:**
- Modify: `modules/ndopify-esignature/CLAUDE.md` (target 7,000 B)

**Interfaces:**
- Consumes: the `16,000 B` budget and the scope-block wording of Task 3; the web-app build home of Task 5.
- Produces: nothing later tasks use.

- [ ] **Step 1: Delete the page walkthroughs (lines 59–141) and the prototype history (142–145)**

Keep the `## Pages` heading and its first bullets (tenant resolution, the JWT cookie, `SecurityConfiguration`'s public paths, the client list, `ContractContentClient`). Delete the five walkthrough bullets — `The sign page is …`, `templates/sign.html renders …`, `The verify page is …`, `The offer page is …`, `The offer verify page is …` — and the closing prototype paragraph that names the `#515` port. Replace both with these invariants, one or two lines each:

- Signed out, a page shows nothing of the contract or the offer: the intro asks for the e-mail the link went to, `POST /otp` records a `PendingSignIn` in the session, and `?step=code` shows only while that pending sign-in is for **this** link. The e-mail is read from the session, never the form; both pages share `SignInSteps`, keyed per link (`offer:{linkId}`), so a sign-in started from a contract never opens an offer's code step, nor the other way round. A locked account, a wrong code and a throttled request answer with the wait, the remaining attempts and the retry delay from the error's data, never the lock's wording for a throttle.
- Signed in, the contract is found by a `contract-party-id` search that ndopify-server restricts to the caller's party, and the offer by its link id (`NdOfferClient.getByLink`), never its number: another party's is the blocked view with no data, and an unknown one is the 404 page.
- The contract's HTML is downloaded, sanitized with Jsoup `Safelist.relaxed()` and rendered with `th:utext` from the view only; its `contentHash` is the SHA-256 of the raw bytes downloaded, never of the sanitized HTML. A sign request carries the hash of what the signer was shown: a 409 `*_CONTENT_MISMATCH` re-renders the step with the new content and "Le contrat a été modifié depuis son affichage…", and nothing is signed.
- A signature is the party's own act: the URL's contract party, the consumer's `remoteAddr` (from `server.forward-headers-strategy: native`, never the raw `X-Forwarded-For`) and `User-Agent`, and a required consent. No consent sends nothing.
- The verify pages (`/verify/{contractId}/{signatureHash}` and `/verify/offers/{offerId}/{signatureHash}`) are public: no session, no cookie of their own, no `<script>`, `noindex` and `no-referrer`, HTTP 200 for both states. The hash is normalized and must be 64 hex characters (a numeric id for an offer), else invalid without a call. Only the server's `*_SIGNATURE_NOT_FOUND` is the invalid view; any other error (5xx, another 404, I/O) is thrown to the error page, **never** shown as "not valid". Each shows only the number, the signer's legal name, the date and time and the hash — never the terms, the documents or a link to the contract or the offer.
- The offer page shows no contact detail and no identity of the listing's agent or owner, never "vérifié", and never a final-PDF promise. *Signer l'offre* / *Refuser l'offre* stay `aria-disabled` until the consent box is ticked (`data-consent`), the server's consent error being the no-JS fallback.
- One template per page, rendering only the current step, one `<form method="post">` per action so every step posts without JavaScript (a resend button with `form="resend-form"`, since forms cannot nest). Dates and amounts are already formatted by `TenantFormatter`: print them as-is. `esignature.js` only enhances and keeps no state.
- `src/main/html/` is the prototype: never serve it, never delete or "clean up" anything in it; the served pages are `templates/`.

- [ ] **Step 2: Replace the scope block and tighten the rest**

Add the scope block (as Task 4, `16,000 B`) under the title. Keep *Code Organization* (the packages and their classes, the clients, the security wiring) and *Testing Patterns* — including the rule that a change to what the sign, offer or verify pages may show needs a template test asserting it isn't rendered. Keep the intro paragraph's dependency rule (this app depends on `ndopify-dto` and `ndopify-web-core` only, never on partner-central); for the build and assets, point at Partner Central's *Assets* instead of restating them.

- [ ] **Step 3: Verify the size and the surviving rules**

Run:

```bash
f=modules/ndopify-esignature/CLAUDE.md
test "$(wc -c < "$f")" -le 16000 && \
grep -q 'Safelist.relaxed' "$f" && \
grep -q 'raw bytes' "$f" && \
grep -q 'forward-headers-strategy' "$f" && \
grep -q '64 hex' "$f" && \
grep -q 'not valid' "$f" && \
grep -q 'a link to the contract or the offer' "$f" && \
grep -q 'never "vérifié"' "$f" && \
grep -q 'final-PDF promise' "$f" && \
grep -q 'never the form' "$f" && \
grep -q 'noindex' "$f" && \
grep -q 'never serve it' "$f" && \
grep -q 'needs a template test' "$f" && \
! grep -nE '#[0-9]{3,}' "$f" && echo PASS
```

Expected: `PASS`.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-esignature/CLAUDE.md
git commit -m "docs(esignature): keep the page rules, drop the walkthroughs"
```

### Task 8: The scope block in `ndopify-web-core` and `ndopify-dto`

**Files:**
- Modify: `modules/ndopify-web-core/CLAUDE.md`
- Modify: `modules/ndopify-dto/CLAUDE.md`

**Interfaces:**
- Consumes: the scope-block wording of Task 3 and the `4,000 B` budget of Task 1.
- Produces: nothing later tasks use.

- [ ] **Step 1: Add the scope block to each file**

Directly under the intro paragraph of each file (after `# ndopify-web-core` and `# ndopify-dto`'s opening paragraph), add:

```markdown
> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 4,000 B, enforced by `.github/tools/check_agents.py` (`DOC-7`).
```

Change nothing else in these two files: both are already under their cap.

- [ ] **Step 2: Verify both fit and the checker is now green on all seven**

Run:

```bash
python3 .github/tools/check_agents.py; echo "exit=$?"
```

Expected: no output, `exit=0`.

```bash
wc -c CLAUDE.md modules/*/CLAUDE.md
```

Expected: `CLAUDE.md` ≤ 12,000; `ndopify-server`, `ndopify-partner-central`, `ndopify-web` and `ndopify-esignature` ≤ 16,000; `ndopify-web-core` and `ndopify-dto` ≤ 4,000.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-web-core/CLAUDE.md modules/ndopify-dto/CLAUDE.md
git commit -m "docs: state the scope and budget in every module CLAUDE.md"
```

### Task 9: Verify the whole change

**Files:**
- None modified.

**Interfaces:**
- Consumes: Tasks 1–8.
- Produces: the acceptance evidence for the PR body.

- [ ] **Step 1: Run the full agent test suite**

Run: `python3 -m unittest discover -s .github/tools -p 'test_*.py' -v`
Expected: every test passes, `test_repository_is_clean` included.

- [ ] **Step 2: Measure the set**

```bash
wc -c CLAUDE.md modules/*/CLAUDE.md | tail -1
```

Expected: a total at or below 70,000 B (from 99,961 B), and each file at or below its own budget.

- [ ] **Step 3: Prove no history survived and the scope blocks agree**

```bash
! grep -nE '#[0-9]{3,}|retired with' CLAUDE.md modules/*/CLAUDE.md && \
grep -lE 'a line stays only if it is a rule|A line stays only if it is a rule' CLAUDE.md modules/*/CLAUDE.md | wc -l && \
grep -l 'enforced by `.github/tools/check_agents.py`' CLAUDE.md modules/*/CLAUDE.md | wc -l
```

Expected: no output from the first line; `7` from each count — every instruction file states the keep-test and the checker that enforces its budget.

- [ ] **Step 4: Confirm the diff is scoped**

```bash
git diff --stat origin/main...HEAD
git diff --name-only origin/main...HEAD
```

Expected, exactly: `CLAUDE.md`, the six `modules/*/CLAUDE.md`, `.github/tools/check_agents.py`, `.github/tools/test_check_agents.py`, `.github/workflows/agents.yml` and `.claude/references/engineering/coding-principles.md` — no Kotlin, no test outside `.github/tools/`, no `DESIGN.md`, no `pom.xml`, no `MEMORY.md`.

- [ ] **Step 5: Read each file against its survival list**

Read the seven files end to end with this plan's Review Focus beside them, and confirm for each cut range that every rule on that task's list is still stated, that no rule now lives twice across the root and a module file, and that no instruction was weakened while it was shortened.

- [ ] **Step 6: Report**

In the PR body, state the before/after byte table, the five files that were shrunk and the two that only gained their scope block, the checker finding format, and the one judgment call per file: what was cut, what moved, what was kept whole.
