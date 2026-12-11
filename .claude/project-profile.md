# Project profile

The agent instructions in `.claude/agents/` are project-agnostic. This file supplies the repository values they read
before acting. Keep project values here, not in the agent instructions.

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`) and the
touched module's instructions win over this profile. The profile wins over the agents' generic defaults. An agent stops
and asks when a value it needs is missing. Only `platform: github` (with `tracker.provider: github-projects`) is
supported.

**Models:** the agent files never name a model. OpenCode reads them from `opencode.jsonc` (`agents.<id>.model`); Claude
Code from `agent_models.claude` below, which whoever dispatches an agent passes as the subagent tool's `model`.

```yaml
platform: github

repository:
  default_branch: main
  story_ref: "Refs #<id>"
  merge_method: merge          # merge | squash | rebase

tracker:
  provider: github-projects
  project: ndopify             # board title, matched exactly by `gh project list`
  statuses:
    backlog: Backlog
    triaged: Triaged
    ready: Ready
    in_progress: In progress
    review: In review
    deploying: Deploying
    in_testing: In Testing
    done: Done
  issue_labels:                # the labels `prd-to-story` files with
    epic: enhancement
    story: enhancement
  story_title:                 # `<scope>: <capability>`, the scope = components[].title_prefix of what a slice touches
    separator: ", "

product:
  ui_language: fr              # UI copy, e-mails and contracts; code, comments, logs and docs stay English

sprint:
  # How many story lanes `ship-sprint` may run at once. A lane is a full agent session, so this is also the spend
  # multiplier. The locks (components[].locks) still serialize the stories that share a resource (see the skill).
  lanes: 4
  # Minutes of silence before `ship-sprint`'s alarm wakes the root to re-read the run file and resume a lane that
  # never reported. It is the backstop for a lost subagent notification, so it costs one root step per interval.
  watchdog: 40

design:
  # Long-lived branch holding the process records: story plans (plans.dir and every PRD's plans/) and design specs
  # (docs/superpowers/specs). Never merged into repository.default_branch.
  branch: design

plans:
  # A story whose epic cites a PRD files its plan under that PRD: <prd.dir>/<NNN>-<slug>/<prd_subdir>/.
  # Every other story files it under dir.
  dir: docs/superpowers/plans
  prd_subdir: plans
  naming:
    pattern: "<id>-<title>.md"
    title: "lowercase; accents removed; non-alphanumeric runs collapsed to '-'"
    max_title_length: 60
  publish: push        # push the plan to design.branch — never the default branch

prd:
  # One folder per PRD: <NNN>-<slug>/ with README.md, prototype/ and images/.
  # A UI story with a PRD builds and approves its prototype in that folder; prototype.dir
  # stays the standing prototype the implementation updates.
  dir: docs/prd

references:
  # Project-agnostic documents the agents read before acting. The values in this
  # profile and in the repository's agent instructions bind them.
  coding_principles: .claude/references/engineering/coding-principles.md
  security_principles: .claude/references/engineering/security-principles.md
  # Multi-tenant repositories only: TEN-* (isolation, tenant context, cross-tenant writes, tenant keys).
  tenancy_principles: .claude/references/engineering/tenancy-principles.md
  api_data_principles: .claude/references/engineering/api-and-data-principles.md
  web_principles: .claude/references/engineering/web-principles.md
  operations_principles: .claude/references/engineering/operations-principles.md
  privacy_principles: .claude/references/engineering/privacy-principles.md
  # The shared GitHub token's GraphQL/REST budget, the board snapshot cache and the REST-first read table (GHB-*).
  github_api_budget: .claude/references/github-api-budget.md
  # What differs between harnesses: attribution trailers and footers, model sources, helper subagent names.
  harnesses: .claude/references/harnesses.md
  # Project-specific: the product truth every feature extends, and the design system. DESIGN.md is the entry point
  # (frontmatter, overview, index); the rules live under docs/references/design/, not .claude/references/ (the
  # project-agnostic rule sets).
  product_doc: PRODUCT.md
  design_system: DESIGN.md

prototype:
  # The standing prototype, updated when a story is implemented. A story with a PRD builds
  # and approves its prototype in the PRD's prototype/ folder first.
  dir: "docs/prototype/<component>"   # fixed convention (components[].prototype); the designer frontmatter is bound to it

deployment:
  # Workflow paths to wait for after a merge. Empty: every run the merge commit starts.
  workflows: []

branch:
  pattern: "<type>/<story-id>-<scope>-<topic>"
  example: "feat/123-add-csv-export"

verify:
  # The default commands for every component; a component's own `verify` overrides them key by key. Placeholders:
  # {path} is the component's path, {tests} the comma-joined test classes (or Class#method) the change touches.
  full: "mvn -pl {path} -am verify"                      # whole suite + formatter check + coverage gate
  fast: "mvn -Pfast -pl {path} -am test -Dtest='{tests}' -Dsurefire.failIfNoSpecifiedTests=false"
  compile: "mvn -Pfast -pl {path} -am test-compile"
  format: "mvn -pl {path} antrun:run@ktlint-format"      # the formatter's fix; `full` fails on what it leaves
  coverage_gate: true                                    # `full` fails when coverage drops below the gate
  notes: "Maven reactor: -am builds the in-repo libraries from source first"

components:
  # Every deployable or shared unit of the repository. A path outside every component (root build files, workflows)
  # touches them all. `kind`: library (no deployment of its own) | service | web | cli. `depends_on`: components it
  # builds against; a change to one is verified in its dependents too. `locks`: resources its verification holds
  # (see `locks`). `prototype`: the standing prototype of a web component.
  - name: dto
    path: modules/ndopify-dto
    kind: library
    title_prefix: dto
  - name: web-core
    path: modules/ndopify-web-core
    kind: library
    title_prefix: web-core
    depends_on: [dto]
  - name: server
    path: modules/ndopify-server
    kind: service
    title_prefix: server
    depends_on: [dto]
    locks: [db]
    verify:
      notes: "endpoint tests need a local MySQL (root, no password) and SMTP on localhost:1025"
  - name: cli
    path: modules/ndopify-cli
    kind: cli
    title_prefix: cli
    depends_on: [dto]
  - name: partner-central
    path: modules/ndopify-partner-central
    kind: web
    title_prefix: npc
    depends_on: [dto, web-core]
    prototype: docs/prototype/partner-central
  - name: esignature
    path: modules/ndopify-esignature
    kind: web
    title_prefix: esignature
    depends_on: [dto, web-core]
    prototype: docs/prototype/esignature
  - name: web
    path: modules/ndopify-web
    kind: web
    title_prefix: web
    depends_on: [dto, web-core]
    prototype: docs/prototype/web

locks:
  # A resource two verifications cannot use at once; `ship-sprint` runs one story per lock.
  db: "the server's endpoint tests share one MySQL schema and one GreenMail port (3025)"

conflicts:
  # Files CI regenerates on the default branch: the deployer takes the default branch's copy in a merge conflict.
  generated:
    - ".github/badges/*.svg"

agent_models:
  # The model each workflow agent runs on, per harness, for a harness that takes the model at dispatch: the
  # dispatcher (the story skill for the analyst, developer, reviewer and deployer; the analyst or product-manager
  # for the designer) passes agent_models.<harness>.<agent> as the subagent tool's `model`. A harness with no entry
  # here passes none. OpenCode has none: its models are in opencode.jsonc. An agent started by hand, outside a
  # dispatcher, runs on the session's model.
  claude:                      # Claude Code aliases: opus | sonnet | haiku | inherit
    product-manager: opus
    analyst: sonnet
    designer: sonnet
    developer: sonnet
    reviewer: opus
    deployer: haiku

```

**Static permissions:** the layout is a fixed convention — PRDs in `docs/prd/<NNN>-<slug>/`, standing prototypes in
`docs/prototype/<component>/` — so the agents' frontmatter globs are constants: the product-manager's `edit` permission
is bound to `docs/prd/`, the designer's to `docs/prototype/` and every PRD's `prototype/` folder. The analyst's `edit`
is not path-bound.
