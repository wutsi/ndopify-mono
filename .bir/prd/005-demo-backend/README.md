# Demo backend

**PRD:** PRD-005 · **Status:** ready
**UI:** no
**Created:** 2026-12-18
**Sources:** `PRODUCT.md` · conversation with the product owner of 2026-12-18 (no issue filed) · `AGENTS.md` (*Token
trust*, *Prototypes*) · `privacy-principles.md`

## 1. Problem & why now

A demo or an acceptance-criterion check needs a signed-in agent whose data is in every state. Today that means TEST,
which is hard to use for this:

- Partner Central and the e-signature portal sign in by e-mail code only. The code is stored hashed and e-mailed
  after the commit, TEST sends real e-mails, and code sends are rate-limited.
- Shared TEST accounts drift, because one run changes the state the next run needs.
- A late state, such as an approved mandate with a signed contract, matches at each stage or a draft offer, takes a
  long chain of real steps to reach.

As a result, a sales demo needs preparation, and most criteria wait for a deployment and a hand-built account.

## 2. Users & jobs

The world shows the agents and contract parties `PRODUCT.md` defines. The people who use it are internal.

| Persona | Job to be done | Must be able to |
|---|---|---|
| **Product owner** | Run a live demo from a laptop and check a story's criteria on its branch | Start the mock and one web app with one command, sign in as a chosen persona, and find every state the demo needs without preparing data |
| **Developer (agent)** | Change the API contract safely | See the mock break when the contract changes, and update the world in the same pull request |

## 3. Outcomes

**Goals**
- A demo needs no TEST account, no e-mail and no preparation.
- Criteria that end on a screen can be checked before a deployment.
- The same check gives the same result on every run.

**Success metrics** (names only, no targets)
- Requests the mock answered with "not implemented", taken from its log.
- Checks that failed because of the world, not because of the story.

**Non-goals**
- Replacing TEST, or the manual checks of sign-in, e-mails, signatures and server rules.
- A deployed demo environment or a public sandbox.
- Persisting writes.
- Simulating business rules.

**Anti-goals**
- A demo token or route that works against TEST or production.
- Real people's data in the world.
- A world that shows a state the real server no longer produces.
- A second implementation of the server's workflows.

## 4. Solution overview

The solution is a new module, `ndopify-demo`, that is never deployed. It is a Kotlin mock of `ndopify-server`, it
depends only on `ndopify-dto`, and it listens on `127.0.0.1` only. The three web apps stay unchanged: they start
pointed at the mock through their existing server base-URL setting. The mock serves one demo tenant whose portal URLs
are the local ones, so tenant resolution works unchanged. It answers from one shared demo world, built in code from
the real DTO classes and organised by persona. It accepts writes but does not keep them. A start script launches the
mock and a chosen web app.

Rejected alternatives:
- **Provisioning from `ndopify-cli`.** It is the read-only investigation CLI, and its read-only key must stay safe to
  hand to an agent.
- **A TEST-only persona catalogue in the server.** It would re-implement the workflows, writing end states directly
  would drift from the real rules, and it would need clean-up and isolation tooling.
- **A test inbox, or a fixed sign-in code for a QA domain.** The fixed code is an authentication bypass in production
  code. The inbox keeps both the drift and the rate limits.

## 5. Scope & constraints

**In scope**

1. `ndopify-demo`, a mock of the server's API that the web apps call unchanged. It listens on the loopback interface
   only and serves one demo tenant.
2. The demo world: personas and the entities they own (§7), built from the real DTOs. Ids are fixed and readable, and
   dates are relative to the moment the mock starts.
3. World rules:
   - add entities, never change existing ones;
   - attach each entity to the persona it fits, never to one criterion;
   - add a new persona only when a whole account must differ.
4. Sign-in as a persona, with a demo token the mock creates on demand.
5. Writes get a plausible answer and are not kept, so every run starts from the same world.
6. A request the mock does not know gets an explicit "not implemented" answer, and the mock logs it.
7. Drift checks:
   - the world compiles against the DTOs;
   - a test compares the mock's routes with the server's OpenAPI;
   - a test asserts that no other module declares the demo routes;
   - a review rule in the module's `AGENTS.md` covers business-rule drift.
8. A start script that runs the mock and one web app.
9. The order of work: the Partner Central world first, then the e-signature portal, then the public site.

**Out of scope**
- These cannot be shown truthfully, so the owner checks them manually: sign-in by e-mail code, e-mails and Telegram
  messages, the real effect of a signature, server-side rules, and flows that need a write to persist across steps.
- Deploying the mock.
- Changing the web apps or `ndopify-server`.
- Touching `docs/prototype/`.
- **Possible follow-ups:**
  - a `demo <persona> [app]` skill that opens the browser already signed in;
  - a `demo` QA entry type in the plan's `## QA`, and its bir-kit integration;
  - a periodic replay of the world against TEST.

**Constraints**
- The mock depends on `ndopify-dto` only and is part of the build, so a contract change breaks it at compile time.
- No other module depends on the mock.
- The demo tenant's id exists nowhere else.
- The tenant's formatting applies to the world's dates and amounts.
- The world holds synthetic data only.

## 6. Experience

UI: no. No product screen changes. The surfaces are a script and the existing web apps showing the world.

### Flows

- **Live demo:** the owner runs the start script for an app. The mock and the app start, the owner signs in as the busy
  agent, and every state is already there. Actions answer as if they worked, and a restart brings the world back.
- **Check a criterion on a branch:** on the story's branch, the owner starts the mock and the app, opens the persona,
  and checks the criterion. Re-running the check gives the same result.
- **Grow the world:** when a state is missing, one entity is added to the persona it fits.
- **Contract change:** when a pull request changes a DTO, the mock stops compiling or the route test fails, and the
  same pull request updates the world.
- **Failure:** when a page calls an unknown route, the mock answers "not implemented" and logs it, and the page shows
  its normal error state.

### Surfaces

| Surface | Purpose | Data shown | Roles | States |
|---|---|---|---|---|
| Start script | Launch the mock and one web app | The app, its local URL, the mock's log | Owner | started, port in use, build failed |
| Web apps on the mock | Show a persona's world | The world, through the existing screens | Owner, demo audience | as each screen already defines |

### Content & language

Commands, logs and docs are in English. The world's own text (names, addresses, remarks, titles) is in French, as a
tenant's data would be, and is visibly fictitious.

## 7. Roles, data & permissions

- **Busy agent.** Carries most states at once and is also the sales-demo persona:
  - an assignment pending;
  - approved mandates with a signed contract;
  - a listing to fix and a published listing;
  - matches at each stage;
  - an upcoming visit;
  - a draft offer.
- **Edge personas:** a new agent (empty pages), an agent whose KYC was rejected, an admin, and a contract party for the
  e-signature portal.
- **Customers** are data, never sign-in accounts.
- **Tokens.** The mock creates each token for a named persona. Tokens are short-lived and carry the demo tenant id.
  They are signed with a random key that the mock makes at each start and holds only in memory. The key is never the
  real JWT secret and is never committed or logged.
- **Why the tokens are safe.** The web apps read claims without checking the signature, and only `ndopify-server`
  checks signatures. A demo token sent to TEST or production is refused, and the cookie is cleared.
- **Data.** Synthetic only: no real person, phone number, e-mail or document. Identity documents are placeholders.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| The world shows a state the server no longer produces | A demo or check passes on a false state | Review rule in the module's `AGENTS.md`; the contract-changing pull request updates the world |
| A demo route or token reaches a deployed module | An authentication bypass | Routes live only in `ndopify-demo`, asserted by a test; random in-memory key; the server checks every signature |
| The mock is reachable from the network | Others on the network read the demo | Listens on loopback only |
| The world grows into per-criterion data | It becomes the burden this PRD avoids | Add-only and per persona; a new persona only for a wholly different account |

Assumptions: the web apps keep reading claims without checking signatures (§9 #9), and their server base-URL setting
stays configurable (§9 #2).

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | A mock module, `ndopify-demo`, never deployed, depending on `ndopify-dto` only, loopback only | Unblocks demos and checks without touching auth, TEST or the server | CLI provisioning; a server persona catalogue; a test inbox; a fixed code |
| 2 | The web apps stay unchanged, pointed at the mock by their existing base-URL setting | No demo code in a deployed module | A demo profile in each app |
| 3 | One demo tenant with local portal URLs and an id found nowhere else | Tenant resolution works unchanged | Reusing a real tenant id |
| 4 | One shared world organised by persona; the busy agent carries most states; customers are data | One world to maintain, and the busy agent doubles as the sales demo | A world per story or per criterion; customer accounts |
| 5 | Add, never change; fixed readable ids; dates relative to the mock's start | Checks stay stable and the demo never goes stale | Editing entities; fixed calendar dates |
| 6 | Writes are accepted and not persisted | Every run starts from the same world | An in-memory store |
| 7 | The world follows the API contract, not the database schema; the pull request that changes the contract updates the world | The contract is what the web apps see | Mirroring the schema |
| 8 | An unknown request gets an explicit "not implemented" answer and is logged; a test compares routes with the server's OpenAPI; business-rule drift is handled by a review rule | Gaps become visible, and the check is cheap now | Silent empty answers; a replay against TEST now |
| 9 | Demo tokens use a random in-memory key per start, are short-lived and carry the demo tenant id; demo routes exist only in `ndopify-demo`, asserted by a test | Every real server refuses them, and there is no secret to leak | The real secret; a committed key; a fixed code |
| 10 | Not demoable means checked manually by the owner: sign-in, e-mails, a signature's effect, server rules, persisted flows | The mock cannot show them truthfully | Faking them in the mock |
| 11 | Narrow scope: the mock, world, personas, tokens, drift checks and start script only; the `demo` skill, the `demo` QA type and bir-kit integration are follow-ups | Owner's call: deliver the backend first | Building them here |
| 12 | The owner runs checks against the mock on the pull-request branch, before the merge, with no deployment; the developer may use the mock to check its own work, but that is not QA | QA stays the owner's, as the kit says | Checks only after the merge; the developer's run counting as QA |
| 13 | Order of work: Partner Central, then the e-signature portal, then the public site | Partner Central sets the bar (`PRODUCT.md`) | All three at once |
| 14 | `UI: no`, no prototype; `docs/prototype/` untouched | No product screen changes | — |
| 15 | E-mails can be shown: the mock sends the server's own templates to a private inbox on the same machine, one e-mail per story, first the mandate confirmation (#915). Amends #10 and the e-mails left out of §5; when the server sends an e-mail and with what data is still checked on TEST | Agreed with the product owner on 2026-12-25: a journey stopped at "check your e-mail" | An SMTP server or message store of our own; copies of the templates in the mock |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| 1 | The story and epic are not filed | Product owner | No |

## 10. Glossary

| Term | Meaning |
|---|---|
| **Demo backend / mock** | `ndopify-demo`, a local stand-in for `ndopify-server` that answers from the demo world |
| **Demo world** | The fixed set of synthetic entities the mock serves, built from the DTOs |
| **Persona** | A sign-in account of the world that owns its entities |
| **Demo tenant** | The one tenant the mock serves, with local URLs and an id that exists nowhere else |
| **Demo token** | A short-lived token the mock signs for a persona with a key held only in its memory |

## 11. Handoff to design

- **Story:** #766 · PRD-005
- **Module(s):** a new `modules/ndopify-demo` (packaging is the plan's); reads `ndopify-dto`; the web apps run
  unchanged
- **Prototype directory:** N/A (UI: no)
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** none new; see the flows in §6
- **Sample data:** the personas of §7, synthetic only
- **Design constraints:** no visual surface; existing screens and `DESIGN.md` apply unchanged
