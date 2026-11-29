# Web and UX principles

**Audience:** the `designer` agent before it builds a prototype, the `analyst` agent when a story changes a page, the
`developer` agent while porting the prototype into templates, and the `reviewer` agent when reviewing a pull request.
The rule IDs below are the vocabulary reviews cite (`WEB-1`, not "it looks broken without JavaScript"). The
prototype process in §1 governs how the prototype comes to exist; §2–§4 govern what it must do once built.

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`), the
touched module's instructions and the story's plan win over this document, except where the plan requires a MUST
violation — a plan defect, not an override (§0). The approved prototype wins only on appearance, never on behaviour,
access or truth (§5). This document wins over the agents' generic defaults. When they disagree, they win and this file
is wrong — fix it.

**Portability:** this document is project-agnostic: it names no repository, module or framework, and its code samples
are illustrative. The placeholders — "the design tokens", "the product language", "the module's formatter" — bind to
what the repository's agent instructions designate. The three design skills named below — `ux-journey-architect`,
`power-design`, `impeccable` — are the ones the story workflow installs; a repository that installs others substitutes
them by role.

## 0. How to read this

Every rule carries an ID and one of three levels, the same as the coding principles:

| Level | Meaning for the agent doing the work | Meaning for the reviewer |
| --- | --- | --- |
| **MUST** | Do it, or stop and ask. | Blocking finding. |
| **SHOULD** | Do it unless there is a reason not to. | Finding, unless the PR states the reason. |
| **CONSIDER** | Weigh it, decide, move on. | Suggestion at most. |

**Deviation protocol.** You may break a MUST. You may not break it silently. Any deviation goes in the PR description:

```
Deviation: WEB-1 — the map needs JavaScript to render, so the page ships a static
address and a link to an external map as the no-JavaScript path (story AC-2).
```

A deviation with a real reason is engineering. A deviation without one is a finding. A prototype has no PR yet: its
deviation goes in the design note that accompanies the gate.

**Binding.** Before applying these rules, read the repository's agent instructions and the touched module's: they name
the design tokens, the product language, the formatter, the prototype directory and the accessibility target. If they
are silent on a mechanism a rule depends on, the binding is undecided: ask, do not choose.

**BIND-1 (MUST).** If the repository has no mechanism that a rule depends on, report it — do not invent one as part of
an unrelated story.

**Plan defect.** A plan that requires a MUST violation is a plan defect, not an override. Raise it — the developer
before starting, the reviewer as a finding against the plan — and never inherit it.

**The governing question.** *Can a customer on a mid-range phone, on a weak connection, holding it one-handed, with no
JavaScript and no patience, complete this task?* If a rule stops serving that question in a specific case, say so
rather than obeying its letter.

---

## 1. Prototype design process

> The prototype decides the look; these rules make sure the look was decided, not stumbled into.

This section binds the agent that builds a prototype, before any markup exists. It governs how the page comes to
exist; §2–§4 govern what it must do once built, in the prototype and in the template alike.

- **UX-1 (MUST).** Journey first. Read the journey map the repository keeps for the module, and name in the
  prototype's design note the flow, the audience it serves, and the emotional risk points this story touches. A flow
  the map does not cover is a question for the human, not an invention: say so in the note and ask.
- **UX-2 (MUST).** States come from the map's pain points, not from the happy path. Enumerate the states §4 names —
  empty, loading, error, success, partial, denied — plus the interrupted-and-returning state the risk points imply,
  and name each in the design note. A state the map names and the prototype does not show is a finding.
- **UX-3 (MUST).** The prototype is built from the repository's design tokens and brand document, in the product
  language, with the design skills' numeric floor. Where a skill's threshold and §3–§4 disagree, the stricter value
  wins; where the repository's instructions are silent, `BIND-1` applies.
- **UX-4 (MUST).** Critique before the gate. Run the design skills' critique — the detector and the critique rubric —
  at 390, 768 and 1440 px, and fix every finding or list it in the design note with the reason it stands. A
  prototype is not reported ready with a finding that is neither fixed nor justified.
- **UX-5 (SHOULD).** Walk the flow as the map's personas — the confused first-timer, the keyboard and screen-reader
  user, the distracted mobile user — and record any requirement they add. Where the map already carries a baseline
  for them, say where the prototype disagrees with it.

The record lives where the builder can write: in the prototype tree or in the gate's design note. The module's journey
map is updated by whoever owns it, from that note — the prototype agent does not edit it.

---

## 2. Baseline: works before it is enhanced

> The page is the product; the script is an improvement.

- **WEB-1 (MUST).** Every page and every flow works with JavaScript disabled: server-rendered HTML, real links, real
  form submissions, real navigation. A script enhances; it never enables the task.
- **WEB-2 (MUST).** Nothing that matters is client-only: no data fetched only by script, no validation refusal that
  only exists in the browser, no route reachable only by script. The server refuses and explains, whatever the client.
- **WEB-3 (MUST).** Mobile-first: the phone layout is the design and desktop is the widening. One readable column,
  actions within thumb reach, no hover-only affordance, no horizontal scroll for content.
- **WEB-4 (MUST).** A link shared into a chat carries its preview without JavaScript: title, description, image,
  canonical URL in the document head. The preview is the first impression of the page and often the only one.
- **WEB-5 (MUST).** The product language is the page's language: the document declares it, user-visible text is in it,
  dates and amounts go through the module's formatter, and no hard-coded pattern, currency symbol or month name
  appears in a template.
- **WEB-6 (MUST).** There is a performance budget: the first view paints on a slow mobile connection with the page's
  own CSS and no blocking third-party script; images carry their dimensions and load lazily when off-screen; fonts are
  subset or system.
- **WEB-7 (SHOULD).** A third-party script is a decision, not a convenience: it is named in the PR with its purpose,
  loaded asynchronously, and removable without touching the flow.

### Anti-patterns

```html
<!-- Violates WEB-1 and WEB-2: without JavaScript the page is an empty shell. -->
<div id="app"></div>
<script src="/app.js"></script>
```

Also: a `<div onclick>` where a link or a button belongs; a form that posts only through `fetch`; a date rendered as
`MM/DD/YYYY` in a product that reads it another way; a carousel that hides every item from the keyboard.

### Reviewer checks

- Disable JavaScript and walk the flow. What breaks first?
- Does the server enforce and explain every rule the browser also enforces?
- Is this previewable when pasted into a chat application?
- Which formatter does this date or amount go through?

---

## 3. Accessibility

> AA is the floor, not the goal.

- **A11Y-1 (MUST).** Semantic HTML first: landmarks, headings in document order, lists for lists, tables for tabular
  data, a real `button` for an action and a real link for navigation. ARIA only fills a gap the HTML does not cover.
- **A11Y-2 (MUST).** Every control has a programmatic name and a visible label. A placeholder is not a label; an icon
  alone is not a name.
- **A11Y-3 (MUST).** Every action is reachable and operable by keyboard, focus is visible, focus order follows the
  reading order, nothing traps focus, and repeated navigation has a skip link.
- **A11Y-4 (MUST).** Contrast meets the target in the repository's instructions (4.5:1 for body text, 3:1 for large
  text and meaningful boundaries). Color never carries meaning alone: errors, statuses and required fields also say so
  in text, shape or icon.
- **A11Y-5 (MUST).** Forms declare their purpose (`autocomplete`, `type`, input mode), identify errors in text next to
  the field and in a summary at the top, move focus to the summary or the first error, and preserve what the user
  typed when the submission fails.
- **A11Y-6 (MUST).** Interactive targets meet the target size in the repository's instructions, spacing included.
- **A11Y-7 (MUST).** Motion respects the reduced-motion preference, nothing flashes, and nothing autoplays with sound.
- **A11Y-8 (SHOULD).** At 200% zoom and at the narrowest supported width, content reflows without loss and without
  horizontal scrolling.
- **A11Y-9 (SHOULD).** An image that conveys meaning has alternative text; a decorative one is explicitly empty. A
  video or audio has a text alternative.

### Anti-patterns

```html
<!-- Violates A11Y-2, A11Y-4 and A11Y-5: an unnamed control, a red-only error, and a lost form. -->
<input placeholder="E-mail" class="error">
<span style="color:#e00">Erreur</span>
```

Also: a modal that never receives focus; a table used for layout; a status badge that is green or red with no word; an
error summary that lists fields but links nowhere.

### Reviewer checks

- Tab through the page. Can I reach and operate everything, and can I see where I am?
- If I cannot see color, what do I lose?
- Submit the form wrong. Where is focus, what does the page say, and is my input still there?
- Is there a heading level skipped, or a heading used because it is big?

---

## 4. Design system and content

> Tokens make the page consistent; real copy makes it credible.

- **DS-1 (MUST).** Colors, spacing, radii, shadows, type and breakpoints come from the design tokens the repository
  designates. No hard-coded hex, no arbitrary pixel, no one-off component styling.
- **DS-2 (MUST).** Reuse the existing component or pattern. A new variant is named, added to the design system
  documentation, and used more than once; a variant used once is a page-level exception, labelled as one.
- **DS-3 (MUST).** Every state is designed and implemented: empty, loading, error, success, partial and permission
  denied. An empty list says why it is empty and what to do next; an error says what failed and what to do now.
- **DS-4 (MUST).** Copy is real: no lorem ipsum, no invented testimonial, figure, certification or feature. Never
  imply progress that has not happened, and never promise something the code does not do.
- **DS-5 (MUST).** An approved prototype is ported, not redesigned. A deviation is named in the PR and shown to the
  approver; the prototype tree is never served as production.
- **DS-6 (SHOULD).** Irreversible and consequential actions name what they will do on the button, ask once, and
  announce the result. Destructive and constructive actions are not adjacent without separation.
- **DS-7 (SHOULD).** URLs are readable, stable and shareable. A route that moves keeps a redirect; a filtered or
  paginated view encodes its state in the URL.
- **DS-8 (SHOULD).** The page is usable offline or on a failing network as far as the flow allows: the form keeps its
  input, the retry is explicit, and a timeout is a message, not a spinner forever.
- **DS-9 (CONSIDER).** The design skills' detector may be run on a changed template; its findings there are advisory.
  A template is judged on behaviour, access and truth (§2–§4), and its look is the approved prototype's (`DS-5`).

### Anti-patterns

```css
/* Violates DS-1: a magic number that will not follow the next theme or density change. */
.card { color: #1d7edf; margin-top: 37px; }
```

Also: a "coming soon" badge without a story; a success screen shown before the server confirmed; a confirmation dialog
whose button says "OK"; an empty state that reads "Aucun résultat" and stops there.

### Reviewer checks

- Does this color, size or radius exist as a token? If not, why is it a new one?
- Which state is missing from this diff: empty, loading, error, success, denied?
- Is every sentence on the page true today?
- Does the diff match the approved prototype? If not, is the deviation stated?

---

## 5. When the principles collide

| Conflict | Resolution |
| --- | --- |
| WEB baseline vs KISS | **The no-JavaScript path is the baseline.** It is the requirement, not an extra layer. |
| Design system vs a better component | **The system wins.** A new pattern is a design-system change with its own review. |
| Accessibility vs a visual idea | **AA wins.** Restyle the idea; do not lower the floor. |
| DS-4 vs marketing | **Truth wins.** No claim without the code, the data or the approval behind it. |
| WEB-5 vs DRY | **One message per meaning.** A string reused under a second meaning is a copy defect, not reuse. |
| Performance vs feature | **The budget is part of the feature.** A feature that breaks the first view is not done. |
| This document vs another rule set | **The stricter rule wins.** A genuine tie stops and asks; nothing in another rule set licenses weakening a rule here. |
| This document vs the prototype | **The approved prototype wins on appearance; these rules win on behaviour, access and truth.** |
| A design skill's rule vs this document | **The stricter value wins.** The skills own method and thresholds; this document owns behaviour, access and truth. |
| Prototype craft vs the production port | **The prototype holds the look; `DS-5` carries it across.** A template is not re-critiqued. |

When a case is genuinely not covered here, stop and ask the human rather than picking a side silently.

---

## 6. Definition of done

Copy into the PR body when the story changes a page or a user-visible flow.

- [ ] The prototype behind this change was approved with its journey, states and critique record (UX-1–UX-4)
- [ ] The flow completes with JavaScript disabled (WEB-1, WEB-2)
- [ ] The phone layout is the design; nothing is hover-only (WEB-3)
- [ ] The shared link shows a correct title, description and image (WEB-4)
- [ ] Every date, amount and message is in the product language through its formatter (WEB-5)
- [ ] The first view meets the performance budget; third-party scripts are justified (WEB-6, WEB-7)
- [ ] Semantic HTML, named controls, visible focus, keyboard operation (A11Y-1, A11Y-2, A11Y-3)
- [ ] Contrast and non-color cues meet the target (A11Y-4)
- [ ] Forms identify errors in text and keep the user's input (A11Y-5)
- [ ] Target sizes, reduced motion and zoom are handled (A11Y-6, A11Y-7, A11Y-8)
- [ ] Every token used exists; no one-off styling (DS-1, DS-2)
- [ ] Empty, loading, error, success, partial and denied states exist (DS-3)
- [ ] Every sentence is true and the prototype was ported, not redesigned (DS-4, DS-5)
- [ ] A `Deviation:` line for every MUST that was not followed

---

## 7. Reviewer protocol

- **Cite the rule, not your taste.** "WEB-1: this step posts through `fetch` and has no form fallback" is reviewable.
  "I don't like the layout" is not.
- **Blocking** is a MUST, or a rule whose violation cannot be reverted cheaply. **Finding** is a SHOULD without a
  stated reason. **Suggestion** is a CONSIDER. Nothing else blocks.
- **Walk the flow, do not read the diff.** Disable JavaScript, narrow the window, tab through it, submit it wrong.
- **A prototype is the reference for looks, not for rules.** If the prototype breaks a MUST, the implementation does
  not inherit the break: say so and route it to the approver.
- **The designer's record is evidence, not an artefact.** Read the journey, state and critique note as support for
  the approved prototype; do not re-run the critique on the template (`DS-9`).
