# Agent-type labels rename — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Partner Central offers the two agent types as **Démarcheur** / **Agent immobilier** on the *Rejoindre
Ndopify* wizard, its review step, the profile edit page and another agent's profile page, and the wizard's agent-type
error reads « Indiquez si vous êtes démarcheur ou agent immobilier. »; the `AgentType` values, the submitted payloads
and the stored data are unchanged.

**Architecture:** One map, `JoinRules.AGENT_TYPE_LABELS`, is the production source of both labels; `JoinRules.agentType`
is the wizard's (and the profile page's) validation message. The controller hands the map's labels to the three
templates as model attributes, so changing the map and the message renames every page at once; the Thymeleaf fallback
texts are then aligned. The approved prototype under `src/main/html/` (both trees) already carries the new copy and is
not edited by the implementation.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, Jsoup template tests, `kotlin.test`, Maven (`mvn verify`).

**Spec:** story #473 — https://github.com/wutsi/ndopify-mono/issues/473 — with its approved prototype (2026-12-02)
under `modules/ndopify-partner-central/src/main/html/` and `src/main/html/v2/` (`rejoindre.html`,
`profile/edit.html`, `agent.html`, `assets/js/rejoindre.js`, `assets/js/agent.js`).

## Global Constraints

- Only `modules/ndopify-partner-central` changes: no `ndopify-dto`, no `ndopify-server`, no `ndopify-web-core`, no
  database, no migration, no release.
- The two labels are exactly **`Démarcheur`** for `AgentType.INDEPENDANT` and **`Agent immobilier`** for
  `AgentType.REAL_ESTATE_AGENT` — same words on every page, no qualifier, no agency wording.
- The wizard's agent-type error is exactly **`Indiquez si vous êtes démarcheur ou agent immobilier.`** (straight
  apostrophes, no no-break space).
- The `value="INDEPENDANT"` / `value="REAL_ESTATE_AGENT"` attributes, the `AgentType` enum and every request body stay
  unchanged; only display strings move.
- `JoinRules.AGENT_TYPE_LABELS` stays the single production source of both labels (DRY-1); no second map, message
  bundle entry or lookup is added (KISS-1, YAGNI-1).
- The approved prototype under `src/main/html/` is the visual baseline and must not be edited: it already carries the
  new copy (committed with this plan) (DS-5).
- UI copy is French; code, comments and docs are English. The change is server-rendered, so every page works without
  JavaScript (WEB-1, WEB-5).
- Assertions use `kotlin.test` (`assertEquals`, …); `mvn verify` in `modules/ndopify-partner-central` passes (ktlint,
  tests, coverage gate, asset bundle).
- Rule IDs this change commits to: SOC-1, DRY-1, KISS-1, YAGNI-1, TDD-2, DOC-3, WEB-1, WEB-5, DS-5, A11Y-2.

## Review Focus

- **Fallback text inside the templates is invisible to the tests** (the model always supplies the map's value): a
  leftover « Indépendant » / « Rattaché à une agence immobilière » there would only surface if a key went missing —
  the final grep is what proves it gone, not the green suite.
- **The profile edit page's agent-type error** comes from the same `JoinRules.agentType`; the new wording appears
  there too. No separate message may be introduced for that page.
- **The review line is controller-rendered** (`JoinController` puts `agentTypeLabel` in the model, the template prints
  it): changing only the template fallback would leave the review reading the old label.
- **The prototype's JavaScript maps are not production**: `rejoindre.js` (client-side wizard review and its
  validation message) and `agent.js` (mock agents) must already be renamed. The implementation must not edit anything
  under `src/main/html/`.
- **The two enum values must survive**: renaming `INDEPENDANT` / `REAL_ESTATE_AGENT` in a form value, a fixture or a
  request would break the API contract; the grep for leftover labels must not tempt anyone to touch them.
- **`messages.properties` stays untouched**: these labels are not keyed by data ndopify-server sends; adding keys for
  them would split the single source.

---

### Task 1: Rename the labels in the map, the wizard message and the template fallbacks

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/join/JoinRules.kt:21-23,62-66`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/join.html:166,169,386`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/profile/edit.html:80,82`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/agent.html:40`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinControllerTest.kt:189-190,394-399`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt:178-188,334-355`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/profile/ProfileTemplateTest.kt:198-220`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileViewsTest.kt:34`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt:99-110`

**Interfaces:**
- Consumes: `JoinRules.AGENT_TYPE_LABELS: Map<AgentType, String>`, `JoinRules.agentType(AgentType?): String?`,
  `AgentProfileViews.typeLabel: String?`.
- Produces: nothing new — the same map and functions now return the new strings; no signature changes.

- [ ] **Step 1: Write the failing tests**

In `JoinControllerTest`, change the review assertion (line 190) to:

```kotlin
        assertEquals("Démarcheur", model(result)["agentTypeLabel"])
```

and add this test right after `showReview` (line ~192):

```kotlin
    @Test
    fun `showReview - real estate agent`() {
        session.setAttribute(PendingJoin.SESSION_ATTRIBUTE, complete.copy(agentType = AgentType.REAL_ESTATE_AGENT))

        val result = mvc.perform(get("/join?step=review").session(session)).andReturn()

        assertEquals("Agent immobilier", model(result)["agentTypeLabel"])
    }
```

In `JoinControllerTest.experienceInvalid` (line ~398), change the error to:

```kotlin
                "agentType" to "Indiquez si vous êtes démarcheur ou agent immobilier.",
```

In `JoinTemplateTest.experience` (after line 186), add:

```kotlin
        assertEquals(
            listOf("Démarcheur", "Agent immobilier"),
            page.select("input[name=agentType]").map { it.parent()!!.text() },
        )
```

In `JoinTemplateTest.review` (line 347), change the expected map value to:

```kotlin
                "agentType" to "Démarcheur",
```

In `ProfileTemplateTest.edit` (after line 209), add the same radio-label assertion:

```kotlin
        assertEquals(
            listOf("Démarcheur", "Agent immobilier"),
            page.select("input[name=agentType]").map { it.parent()!!.text() },
        )
```

In `AgentProfileViewsTest` (line 34), change the expectation to:

```kotlin
        assertEquals("Démarcheur", view.typeLabel)
```

In `AgentProfileTemplateTest.profile` (line 106), change the expectation to:

```kotlin
        assertEquals("Démarcheur · Douala", page.selectFirst(".agent-hero__meta")?.text())
```

and add this test right after `profile` (line ~118):

```kotlin
    @Test
    fun `profile - real estate agent`() {
        doReturn(AGENT.copy(agentType = AgentType.REAL_ESTATE_AGENT)).whenever(agentClient).get(30)

        val page = render()

        assertEquals("Agent immobilier · Douala", page.selectFirst(".agent-hero__meta")?.text())
    }
```

Add the import `com.wutsi.ndopify.agent.dto.AgentType` to `AgentProfileTemplateTest` (`AGENT` and `doReturn` /
`whenever` are already imported).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=JoinControllerTest,JoinTemplateTest,ProfileTemplateTest,AgentProfileViewsTest,AgentProfileTemplateTest`

Expected: FAIL —
`expected:<Démarcheur> but was:<Indépendant>` (`showReview`, `AgentProfileViewsTest`),
`expected:<Agent immobilier> but was:<Rattaché à une agence immobilière>` (`showReview - real estate agent`),
`expected:<Indiquez si vous êtes démarcheur ou agent immobilier.> but was:<Indiquez si vous êtes indépendant ou rattaché à une agence.>`
(`experienceInvalid`), the review-map mismatch (`JoinTemplateTest.review`), the radio-label mismatches
(`JoinTemplateTest.experience`, `ProfileTemplateTest.edit`), and `expected:<Agent immobilier · Douala> but
was:<Indépendant · Douala>` (`profile - real estate agent`). The template tests build the asset bundle in
`generate-resources`, so a clean run needs network for `npm ci`.

- [ ] **Step 3: Change the map and the message in `JoinRules.kt`**

The map (lines 21-23) becomes:

```kotlin
    val AGENT_TYPE_LABELS: Map<AgentType, String> = linkedMapOf(
        AgentType.INDEPENDANT to "Démarcheur",
        AgentType.REAL_ESTATE_AGENT to "Agent immobilier",
    )
```

`agentType()` (lines 62-66) returns:

```kotlin
            "Indiquez si vous êtes démarcheur ou agent immobilier."
```

Nothing else in the file changes: the keys, the `AgentType.INDEPENDANT` / `AgentType.REAL_ESTATE_AGENT` values and the
`addLabels` model attributes stay as they are.

- [ ] **Step 4: Align the Thymeleaf fallback texts**

The text inside a `th:text` is only the fallback, but it must not keep the old wording. Replace:

- `templates/join.html:166` — fallback `Indépendant` → `Démarcheur`;
- `templates/join.html:169` — fallback `Rattaché à une agence immobilière` → `Agent immobilier`;
- `templates/join.html:386` — the review fallback `Indépendant` → `Démarcheur`;
- `templates/profile/edit.html:80` — fallback `Indépendant` → `Démarcheur`;
- `templates/profile/edit.html:82` — fallback `Rattaché à une agence immobilière` → `Agent immobilier`;
- `templates/agent.html:40` — fallback `Indépendant` → `Démarcheur`.

Leave every tag, attribute, `value=`, `th:checked` and surrounding markup byte-for-byte unchanged.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=JoinControllerTest,JoinTemplateTest,ProfileTemplateTest,AgentProfileViewsTest,AgentProfileTemplateTest`

Expected: PASS — every test of the five classes.

- [ ] **Step 6: Verify no old choice label is left**

Run: `grep -rn -E "Indépendant|Rattaché à une agence immobilière|indépendant ou rattaché" modules/ndopify-partner-central/src`

Expected: no output (the approved prototype was already renamed; the production map, the message, the fallbacks and
the tests now carry the new wording). `INDEPENDANT` / `REAL_ESTATE_AGENT` still appear everywhere they should — this
grep must not be used to touch them.

- [ ] **Step 7: Run the module gate**

Run: `cd modules/ndopify-partner-central && mvn verify`

Expected: `BUILD SUCCESS` — ktlint, every test, the coverage gate and the asset bundle pass.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/join/JoinRules.kt \
  modules/ndopify-partner-central/src/main/resources/templates/join.html \
  modules/ndopify-partner-central/src/main/resources/templates/profile/edit.html \
  modules/ndopify-partner-central/src/main/resources/templates/agent.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/profile/ProfileTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt
git commit -m "feat(npc): offer the agent types as Démarcheur and Agent immobilier"
```
