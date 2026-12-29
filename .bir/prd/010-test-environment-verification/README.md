# Verification on the test environment

**PRD:** PRD-010 · **Status:** ready
**UI:** no
**Created:** 2026-12-29
**Sources:** [`PRODUCT.md`](https://github.com/wutsi/ndopify-mono/blob/main/PRODUCT.md) · conversation with the product
owner of 2026-12-29 (no issue filed) · PRD-005 (the sandbox) · `AGENTS.md` (*Contract signing*, *Token trust*)

## 1. Problem & why now

After a story is deployed, bir's tester checks its acceptance criteria. Today it can only do so in the sandbox, a mock
that keeps no write and applies no business rule. A criterion about saved data, dispatch, a signature's effect or a
server rule is therefore "not verified", and falls to the product owner.

TEST runs the real backend, but the tester cannot use it:

- Partner Central and the E-signature portal accept only the code sent by e-mail, which the tester cannot read.
- No account is reserved for checks, and data found on TEST changes from one day to the next.

Without this, each story that changes the backend waits for a manual check by the owner.

## 2. Users & jobs

The accounts play the roles `PRODUCT.md` defines. The people and tools that use them are internal.

| Persona | Job to be done | Must be able to |
|---|---|---|
| **bir's tester** (AI agent) | Verify a deployed story against the real backend | Sign in as a QA persona, get fresh data for the story, follow the script, post the evidence, clean up |
| **Product owner** | Trust a story marked verified, and check by hand only what needs a person | See evidence from TEST; know what was not verified, and why |
| **Developer** (AI agent) | Give a story the data its checks need | Add a starting state in the story's own pull request |

## 3. Outcomes

**Goals**
- A criterion that depends on the backend is verified on TEST without the owner.
- A check gives the same result whatever else is on TEST.
- No real person receives, sees or appears in a check.

**Success metrics** (names only, no targets)
- Criteria verified on TEST, and criteria left "not verified", with their reason.
- Checks that failed because of the data or the sign-in, not because of the story.

**Non-goals**
- Replacing the sandbox, or automated tests.
- Load, performance or security testing.
- Verification on production.

**Anti-goals**
- A sign-in without a code that works outside TEST, or for an account that is not a QA persona.
- A check that passes on data left by another check.
- QA mandates that reach a real test user, or real data in public evidence.

## 4. Solution overview

TEST gets a fixed set of QA personas, and a TEST-only way to sign in as one of them without the e-mailed code. Before
a story's check, a script creates its data through the product's own API, acting as the personas, so every business rule
applies. The check then runs in the unchanged web apps, and the data is cleaned up. bir uses TEST for what needs the
real backend. The sandbox stays for checks before the merge and for display-only stories.

Rejected alternatives:
- **Reading the code from a mailbox.** The e-mail sign-in is the obstacle itself, and it is slow and rate-limited.
- **A fixed code for the QA addresses.** It weakens the real sign-in path instead of standing apart from it.
- **Data created by a migration or directly in the database.** It skips the business rules, so it can show a state the
  product never produces.
- **The sandbox only.** It cannot prove anything about the backend.

PRD-005 rejected personas on the TEST server. This PRD replaces that rejection, for TEST only. The rest of PRD-005
stands.

## 5. Scope & constraints

**In scope**

*First delivery: sign-in and accounts*
1. A TEST-only sign-in as a QA persona, with the safeguards of §7.
2. The five QA personas (§7), created once on TEST, and the cities reserved for them.
3. The agent instructions updated: the signing exception (§9 #4), and how to use TEST for a check.

*Second delivery: data, then the switch to TEST*

4. A script that creates a story's starting states and cleans them up, from invented templates kept in the repository.
5. An automated test that fails when a contract change breaks a template.
6. bir's profile configured for TEST. This comes last, so that no story loses its automatic check in between.

**Dependency: a small change in bir**, in its own repository, needed before 6:
- bir runs set-up and clean-up steps on TEST, once per story, with the story's number;
- a story's QA can name the sandbox, and bir then checks that whole story there.

**Out of scope**
- Stories about the e-mailed sign-in code, and reading the content of e-mails. The owner checks both by hand.
- Telegram conversations.
- A QA persona for the admin console.
- Any change to the web apps.

**Constraints**
- The repository and its issues are public. So is the evidence.
- TEST sends real e-mail, so persona addresses belong to a domain or mailbox the owner controls.
- An Agent holds at most 5 mandates in progress and 3 unanswered Assignments. Data left behind blocks later checks.
- The tester must be able to tell which commit is deployed, or TEST is not usable for that story.

## 6. Experience

UI: no. No product screen changes.

### Flows

**Verify a story on TEST**
1. The story is merged and deployed.
2. bir confirms that TEST runs the story's commit.
3. The set-up removes anything an earlier check left, then creates the story's starting states, labelled with its number.
4. The tester signs in as the persona each criterion names, and follows the script.
5. It posts the evidence on the story.
6. The clean-up ends the data the check created, whatever the result.

**When something fails**
- The sign-in or the set-up fails: the criteria concerned are "not verified", with the reason. They never fail the story.
- The clean-up fails: the report says so, and the next set-up removes what is left.
- A screenshot would show data that is not QA data: none is posted, and the criterion is left to the owner.

**Check a display-only story:** its QA names the sandbox, and the whole story is checked there.

**Add a starting state:** a story needs one that does not exist, so its own pull request adds it.

### Screens

N/A: no screen is added or changed.

### Content & language

Commands, logs and docs are in English. Persona names and created data are in French and visibly fictitious.

## 7. Roles, data & permissions

**QA personas.** The names are the sandbox's. A script that opens a specific sandbox record still belongs in the
sandbox.

| Persona | Account | Rule |
|---|---|---|
| `busy-agent` | A verified Agent who receives the checks' mandates | The only verified Agent in its reserved city, so Dispatch reaches it and never a real test user |
| `new-agent` | A verified Agent who owns nothing | Must stay empty: alone in a second reserved city, where no check creates a Mandate |
| `rejected-agent` | An Agent whose KYC was rejected | Never verified |
| `contract-party` | The Customer who signs | Its address already counts as confirmed, so its Mandates are dispatched without an e-mail being read |
| `visitor` | No account | Never signed in |

**The sign-in**
- It exists on TEST only, and is off by default.
- It requires a secret. The server does not start with the feature on and no secret.
- It takes a persona's name from the fixed list, never an e-mail address.
- It never opens the admin console.
- A session lasts 1 hour.
- Each sign-in is logged, without its token.

**Permissions.** A persona has the rights of its role and nothing more. `contract-party` signs only the contracts it is
a party to, and every signing check applies.

**Data**
- Invented only: no real person, phone number, address or identity document.
- Created through the product as the personas, never by a migration or directly in the database. The accounts are the one
  exception.
- A check creates what it needs, and never relies on data it finds.
- Public evidence shows QA data only. The secret and the tokens never appear in it.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| The sign-in reaches production | An authentication bypass | The safeguards of §7, and a test that it is absent outside TEST |
| The secret leaks | Access to the QA personas on TEST | Fixed list, 1-hour sessions, no admin console, invented data; the owner replaces the secret |
| Another verified Agent joins a reserved city | A QA mandate reaches a real test user, or `new-agent` stops being empty | The set-up checks this first, and stops if it is not true |
| Two checks run at once, one started by hand | They compete for `busy-agent`, or one removes the other's data | bir verifies a sprint's stories one at a time; do not start another check meanwhile |
| Templates fall behind the product | Set-ups fail | The automated test (§5, 5); states are added only when needed |
| The bir change is late | bir cannot use TEST | The first delivery stands alone; the sandbox stays in use until the switch |

## 9. Decisions & open questions

### Decisions

Made by the product owner on 2026-12-29. The `product` agent proposed #14 and #15, and the owner confirmed them with
the PRD.

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | Verify on TEST what needs the real backend | "We can interact with real backend" | Sandbox only |
| 2 | A TEST-only sign-in as a persona, without the e-mailed code, with the safeguards of §7 | "The email login is a challenge" | Reading a mailbox; a fixed code |
| 3 | The sandbox's persona names, and accounts created once on TEST | QA scripts keep their personas | New names |
| 4 | The tester may sign as `contract-party` on TEST. An exception to "only the contract party signs, no bypass", limited to that account | Signing is part of what must be verified; the checks stay unchanged | Leaving signatures to the owner |
| 5 | A check creates its own data, labelled with the story, through the product | Shared data drifts, and real rules must apply | Existing data; migrations; direct database access |
| 6 | A starting state is added only when a story needs it, in that story's pull request; a test catches broken templates | Keeps upkeep small | A full catalogue at the start |
| 7 | The sandbox stays, for checks before the merge and display-only states | TEST has only merged code | Retiring it |
| 8 | Two deliveries: sign-in and accounts, then data | The first is usable alone | One delivery |
| 9 | bir switches to TEST with the second delivery. Changes the first plan, which switched with the first | Otherwise checks that need data lose their sandbox result | Switching with the sign-in |
| 10 | A small bir change: set-up and clean-up once per story, with its number | Sign-in alone cannot label data, and repeats per criterion and screen size | Creating data at sign-in |
| 11 | A story's QA can name the sandbox | Keeps #7 true after the switch | Every merged story on TEST |
| 12 | Public evidence shows QA data only | The issues are public | Posting any TEST page |
| 13 | Replaces PRD-005's rejection of personas on the TEST server, for TEST only | The mock cannot prove backend behaviour, and the safeguards answer the objection | Keeping it |
| 14 | A second reserved city for `new-agent`. | A verified Agent could otherwise be dispatched a Mandate and stop being empty | One shared city |
| 15 | Clean up after each check, and remove leftovers before the next. | An interrupted check must not block later ones | Clean-up at the end only |

### Open questions

Both are inputs to the first story.

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| 1 | The server's TEST URL. Provided privately, never in this PRD or an issue | Product owner | No |
| 2 | The e-mail domain or mailbox for the persona addresses | Product owner | No |

## 10. Glossary

The canonical terms are in [`GLOSSARY.md`](https://github.com/wutsi/ndopify-mono/blob/main/GLOSSARY.md). One is missing:

| Term | Meaning | Avoid | Change |
|---|---|---|---|
| **QA persona** · *Profil de test* | A fictitious account that plays one role, such as an Agent or a Contract party, so that a story can be verified without a real person's account. It has the rights of its role and nothing more. | test user, dummy account, demo user, bot | add |

## 11. Handoff to design

N/A: UI: no.

- **Story:** [#951](https://github.com/wutsi/ndopify-mono/issues/951) · PRD-010
- **Module(s):** the server, the repository's scripts and agent instructions; the web apps are unchanged
- **Prototype directory:** N/A
- **Plans:** `.bir/stories/<id>/plan.md`, one per story
- **Sample data:** the personas of §7, invented data only
