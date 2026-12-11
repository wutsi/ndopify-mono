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
  story_title:                 # `<scope>: <capability>`, the scope rendered from the modules a slice touches
    separator: ", "
    prefixes:
      ndopify-server: server
      ndopify-cli: cli
      ndopify-partner-central: npc
      ndopify-esignature: esignature
      ndopify-web: web

sprint:
  # How many story lanes `ship-sprint` may run at once. A lane is a full agent session, so this is also the spend
  # multiplier. The locks still serialize the server and shared-module stories (see the skill).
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
  api_data_principles: .claude/references/engineering/api-and-data-principles.md
  web_principles: .claude/references/engineering/web-principles.md
  operations_principles: .claude/references/engineering/operations-principles.md
  privacy_principles: .claude/references/engineering/privacy-principles.md
  # The shared GitHub token's GraphQL/REST budget, the board snapshot cache and the REST-first read table (GHB-*).
  github_api_budget: .claude/references/github-api-budget.md
  # Project-specific: the product truth every feature extends, and the design system. DESIGN.md is the entry point
  # (frontmatter, overview, index); the rules live under docs/references/design/, not .claude/references/ (the
  # project-agnostic rule sets).
  product_doc: PRODUCT.md
  design_system: DESIGN.md

prototype:
  # The standing prototype, updated when a story is implemented. A story with a PRD builds
  # and approves its prototype in the PRD's prototype/ folder first.
  dir: "docs/prototype/<component>"   # fixed convention; the designer frontmatter is bound to it

deployment:
  # Workflow paths to wait for after a merge. Empty: every run the merge commit starts.
  workflows: []

branch:
  pattern: "<type>/<story-id>-<scope>-<topic>"
  example: "feat/123-add-csv-export"

verification:
  command: "mvn verify"
  notes: "ktlint + tests + coverage gate; ndopify-server needs local MySQL"

version_file: pom.xml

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

shared_modules:
  # Release order. A later module may depend on an earlier one.
  - name: ndopify-dto
    path: modules/ndopify-dto
    release_workflow: ndopify-dto-main.yml
    release_tag: "ndopify-dto-<version>"
    version_property: ndopify-dto.version
  - name: ndopify-web-core
    path: modules/ndopify-web-core
    release_workflow: ndopify-web-core-main.yml
    release_tag: "ndopify-web-core-<version>"
    version_property: ndopify-web-core.version
```

**Static permissions:** the layout is a fixed convention — PRDs in `docs/prd/<NNN>-<slug>/`, standing prototypes in
`docs/prototype/<component>/` — so the agents' frontmatter globs are constants: the product-manager's `edit` permission
is bound to `docs/prd/`, the designer's to `docs/prototype/` and every PRD's `prototype/` folder. The analyst's `edit`
is not path-bound.
