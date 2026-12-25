# #904 No empty button on the requested visit card: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#904](https://github.com/wutsi/ndopify-mono/issues/904) (bug, `UI: yes`)
**Base:** 50db5fa51273ef3f58233720e13283510b4aecca
**Builds on:** none
**Prototype (approved with #893, reused unchanged; delta: none):** [`.bir/stories/893/prototype/`](../stories/893/prototype/partner-central/index.html)

**Goal:** On the Espace agent home, a requested Visit's card shows one CTA at a time, with no empty button beside it.

**Architecture:** Partner Central templates only. The card includes `~{fragments/visit-schedule :: button(…)}`, and a Thymeleaf fragment selector matches tag names as well as `th:fragment` names, so it also takes the form's `<button type="submit">`. Renaming the fragment to `scheduleButton`, in its declaration and its one call, removes the second match.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup.

**Spec:** the story body of #904 (`## Root cause`, `AC1`–`AC3`).

Paths are relative to `modules/ndopify-partner-central/`.

## File Structure

| File | Change |
| --- | --- |
| `src/main/resources/templates/fragments/visit-schedule.html` | Fragment `button` becomes `scheduleButton`; the header comment says why |
| `src/main/resources/templates/fragments/visit-card.html` | The one call uses the new name |
| `src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt` | One test per criterion |

## Global Constraints

- **YAGNI-1, SOC-4, KISS-1.** No change to the button's or the form's markup, copy or parameters, nor to any script, stylesheet, controller, DTO or the demo.
- **Remove the cause, not the symptom.** Never hide the extra button with CSS, a script or a condition.
- **DS-5.** Nothing to port: production returns to #893's approved prototype. The standing prototype, `docs/prototype/partner-central/v2/index.html`, already shows one button in the card's actions, so it does not change.
- **TDD-4, TDD-8.** The tests come first and fail before the fix, each named after its `AC<n>`.
- **DOC-2.** The one comment added says why the fragment is not named `button`.
- No data needs repair: the fault is in the rendered HTML only.

## Review Focus

- **A leftover call.** Thymeleaf resolves fragment names at render, so the build does not catch an old name. Task 1's `grep` and tests do.
- **The form's own submit stays.** Only its copy in the card's actions goes; `AC3`'s test pins the one in the form.
- **The new name matches no tag, `id` or other fragment** of `visit-schedule.html`.

---

### Task 1: The card's actions hold only the card's button

**Files:** the three of *File Structure*.

**Interfaces:**
- Consumes: `HomeTemplateTest`'s `render`, `get`, `stubVisits` and `clock`; `VisitFixtures`.
- Produces: the fragment `scheduleButton(v, label, openUrl, open, ctaClass, hide)`, same parameters as `button` today.

- [ ] **Step 1: Write the failing tests** in `HomeTemplateTest`, after `AC1 AC2 - a closed requested card has one button and no old picker`

```kotlin
    @Test
    fun `AC1 - the actions of a requested card whose slot can be booked hold its one button`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

        val actions = render(get("/")).selectFirst("[data-visit-group=requested] [data-visit-actions]")!!

        assertEquals(listOf("a"), actions.children().map { it.tagName() })
        assertEquals("Confirmer la visite", actions.child(0).ownText().trim())
    }

    @Test
    fun `AC2 - the actions of a requested card whose slot can no longer be booked hold its one button`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(requestedAt = VisitFixtures.date("2026-11-20T09:30:00Z")),
                ),
            ),
        )

        val actions = render(get("/")).selectFirst("[data-visit-group=requested] [data-visit-actions]")!!

        assertEquals(listOf("a"), actions.children().map { it.tagName() })
        assertEquals("Déplacer la visite", actions.child(0).ownText().trim())
    }

    @Test
    fun `AC3 - an open requested card has one submit, in its form`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

        val card = render(get("/?visit=7001")).selectFirst("[data-visit-group=requested] [data-visit-card]")!!

        assertTrue(card.selectFirst("[data-visit-schedule]")!!.hasAttr("hidden"))
        val submit = card.select("button").single()
        assertNotNull(submit.closest("[data-visit-schedule-form]"))
        assertEquals("Confirmer la visite", submit.ownText().trim())
    }
```

- [ ] **Step 2: See them fail**

From the repository root:

```bash
mvn -Pfast test -pl modules/ndopify-partner-central -am -Dtest='*TemplateTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the three new tests fail and no other does. AC1 and AC2: `expected: <[a]> but was: <[a, button]>`. AC3: `List has more than one element.`

Keep `*TemplateTest`: with `HomeTemplateTest` alone, the page-script tests that follow in the same phase fail for want of the other pages' fixtures.

- [ ] **Step 3: Rename the fragment**

`visit-schedule.html`, the declaration:

```html
<a th:fragment="scheduleButton(v, label, openUrl, open, ctaClass, hide)"
```

`visit-schedule.html`, the end of the header comment:

```html
  visit-card__form. The button's fragment is not named `button`: a selector matches tag names too, so it would also
  take the form's submit.
*/-->
```

`visit-card.html`, the call in `[data-visit-actions]`:

```html
<th:block th:replace="~{fragments/visit-schedule :: scheduleButton(${v}, ${v.customerName}, ${openUrl}, ${open}, null, true)}"></th:block>
```

- [ ] **Step 4: See them pass**

Run Step 2's command. Expected: `BUILD SUCCESS`, page-script tests included.

```bash
git grep -nE 'visit-schedule :: button|th:fragment="button' -- modules/ndopify-partner-central
```

Expected: no output.

- [ ] **Step 5: Run the component's full verification**

```bash
python3 ~/.bir/kit/scripts/verify.py full partner-central
```

Expected: `All coverage checks have been met.` and `BUILD SUCCESS`.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src
git commit -m "fix(npc): drop the empty button from the requested visit's home card"
```

## Acceptance

| Criterion | Proven by |
| --- | --- |
| AC1 | `HomeTemplateTest` `AC1 - the actions of a requested card whose slot can be booked…` |
| AC2 | `HomeTemplateTest` `AC2 - the actions of a requested card whose slot can no longer be booked…` |
| AC3 | `HomeTemplateTest` `AC3 - an open requested card has one submit, in its form`; opening in place and *Retour*: the existing `home visit` page-script test |

## QA

```yaml
- ac: AC1
  type: manual
  title: A requested visit's card shows Confirmer la visite and no empty button
  as: busy-agent
  start: "partner-central: /"
  steps:
    - Go to "Visites", then "À confirmer"
    - Look at the buttons of each visit's card, without pressing any
  expect:
    - Each card shows exactly one button
    - The button reads "Confirmer la visite", or "Déplacer la visite" when the requested slot can no longer be booked
    - No card shows an empty blue button
  prototype: .bir/stories/893/prototype/partner-central/index.html
  note: The account needs at least one requested visit still to confirm. The script changes nothing, so it can be run again.
- ac: AC2
  type: covered
  title: A card whose slot can no longer be booked shows Déplacer la visite and no empty button
  note: The same template renders both labels, and a test renders the card with an unbookable slot.
- ac: AC3
  type: covered
  title: While the form is open, its submit is the card's only CTA
  note: The server renders the open state and a test reads it; TEST changes nothing in it.
```
