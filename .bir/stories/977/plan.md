# #977 A Chat-onboarded mandate's progress shows Assignment and Approval as skipped: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#977](https://github.com/wutsi/ndopify-mono/issues/977) (bug, `UI: yes`)
**Base:** 97193cb5f5f414e7ddb43fd6a17c94ebe1fce4e5
**Builds on:** none
**Prototype (approved):** [`.bir/stories/977/prototype/README.html`](prototype/README.html) — `prototype/mandate.html`, `prototype/assets/js/partner-central.js`, `prototype/assets/css/partner-central.css`, `prototype/assets/css/home.css`, `prototype/README.md`; delta: the mandate page's progress tracker gains a skipped state for a Chat-onboarded mandate's *Assigné* and *En approbation* steps (filled green mark like done, no date, screen-reader *Sans objet*) at every status, the current step gets a green border and a half-filled green mark scoped to `.mandate-steps`, the phone connector turns green after a skipped step up to the current step, and four Chat-onboarded samples (331–334) cover APPROVED, UNDER_OFFER, CLOSED and CANCELLED

**Stands on:** merged Chat onboarding (`MandateService.createOnboarded`, Telegram `/add`), the shipped four-step mandate tracker (`templates/mandate.html` `.mandate-steps`, `home.css`) and its cancelled red mark, and the now-merged plans of its five former blockers: #940 (`MandateContractRules.roundCommission`/`commission`, `MandateViews.commission` and the standing prototype's `roundCommissionAmount`), #942 (`Mandate.earnedCommission`, `MandateViews`'s recorded Commission row and hints, the standing prototype's closed samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, offers 8080–8082, its `MandateTemplateTest` `AC1`/`AC3` commission tests and its `README.md` row and `## To review #942` section — off its plan, its Task 3 also updated `SandboxPublicListingEndpointsTest` and `VisitOfferPageReadsTest` expectations for the new public closed listings and the busy Agent's home sent offers), #943 (its `performance.html`/`performance.css`, its `README.md` row and `## To review #943` section — off its plan, its Task 2 also updated the Thymeleaf comment in `performance.html` since `total` now marks the closed-deals and commissions totals (DOC-3)), #958 (the closed Listing mandate lost its separate *Offres reçues* list: `fragments/mandate-offers-received.html`, `ReceivedOfferRowView`/`ReceivedOfferSectionView`, `ReceivedOfferViews.section`/`row`/`dateLine` and `.offer-row__answer` are gone; `templates/mandate.html` and the standing prototype's `mandate.html`/`partner-central.js` carry its delta; its `README.md` row and `## To review #958` section — off its plan, its File Structure also updated `templates/offer/received.html`'s header comment and `OriginRulesTest`'s anchor sample to the remaining heading, and its Task 3 Step 1 ran format, compile and the touched test classes before the push instead of `verify.full`, CI ran the full verify) and #959 (one Offer page for every reader; `MandateViews.mainOffer` and the standing prototype's Offer pages, script, index and `README.md` carry its delta, with its row and `## To review #959` section — off its plan, its Task 2 `showPage` role resolution resolved the Listing's Agent from `offer.sellerAgentId` when the listing read fails, keeping the existing failed-listing-read test and the plan's `showListingSide` KDoc). Paths below are relative to the repository root.

**Goal:** A Chat-onboarded Listing mandate — born `APPROVED` on the Agent's Attestation, with no accepted Assignment and no Contract — renders the *Assigné* and *En approbation* steps of its mandate page's progress tracker as **skipped** at every status (`APPROVED`, `UNDER_OFFER`, `CLOSED`, `CANCELLED`): a filled green mark like done, no date, the screen-reader text *Sans objet* (done keeps *Terminé*), never the pending mark. The four steps, their order and the "Étape n sur 4" summary stay; the tracker's current step gets a green border and a half-filled green mark (scoped to `.mandate-steps`, the KYC tracker unchanged); a mandate that went through an Assignment and a signed Contract (or was cancelled before approval), and a mandate whose Contract or Assignment read failed, keep today's steps.

**Architecture:** Partner Central only. `MandateViews.of` derives `skipped` from the mandate's own fields (`contractId == null` with `approvedAt != null`): the steps before `APPROVED` are skipped — never the current step, never `Actif`/`Clôturé`. A skipped step carries no date and is never `done`; `StepView` gains `skipped`. `templates/mandate.html` renders `data-state="skipped"` and the mark's hidden *Sans objet* (`Terminé` stays for done). `partner-central.css` fills the skipped `.tracker__mark` green; `home.css` adds `skipped` to the phone's green connector selector and gives `.mandate-steps li[data-state="current"] .tracker__mark` a green border and a half-filled green background, above the shipped cancelled red rule. The approved prototype delta is folded into `docs/prototype/partner-central/v2/` (mandate page, script, both stylesheets, README). No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-sandbox`, `ndopify-web`, `ndopify-esignature` or API change: the stored mandate is correct.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS/JS in the standing prototype; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup, `node:test` with jsdom (page scripts), Maven with esbuild-bundled assets (`BundledAssetsTest`).

**Spec:** the enriched body of story #977 (AC1–AC7, decisions of 2026-12-30 including the prototype review's revisions, dependencies/risks/assumptions, out of scope) and the approved prototype `.bir/stories/977/prototype/`.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt` | `StepView.skipped: Boolean = false`; KDoc of the steps |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt` | `of`: the steps before `APPROVED` are skipped when `mandate.contractId == null && mandate.approvedAt != null`; a skipped step has no date and is not done; KDoc |
| `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` | The `.mandate-steps` `<ol>`: `data-state="skipped"`, the mark's hidden *Sans objet* beside *Terminé* |
| `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` | `.tracker [data-state="skipped"] .tracker__mark` filled green like done |
| `modules/ndopify-partner-central/src/main/assets/css/home.css` | `skipped` in the green phone connector selector; `.mandate-steps li[data-state="current"] .tracker__mark` green border and half-filled mark |
| `docs/prototype/partner-central/v2/mandate.html`, `assets/js/partner-central.js`, `assets/css/partner-central.css`, `assets/css/home.css`, `README.md` | Fold only #977's approved prototype delta (samples 331–334, Offer 8072, skipped state, current mark, closed label *Clôturé*, `#977` row and `## To review #977`) |
| Tests | `MandateViewsTest` (AC1, AC2, AC3, AC6, AC7), `MandateTemplateTest` (AC1, AC2, AC3, AC6, AC7), `BundledAssetsTest` (AC4, AC5) |

## Global Constraints

- **SOC-1, KISS-1, KISS-5, DRY-1, YAGNI-1.** One rule for "born approved without a Contract" in `MandateViews.of`; no new class, module, DTO field, endpoint, page, configuration key, component, variant, token or CSS value. Reuse the shipped `.tracker`, `.tracker__mark`, `.mandate-steps`, `.tracker__mark .visually-hidden` and `--color-success-fg`.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** A failing regression test first (Task 1); each criterion has an `AC<n>` test at its level: `MandateViewsTest` for the view model, `MandateTemplateTest` for the rendered HTML through the controller, `BundledAssetsTest` for the bundled CSS rules. Assert observable behaviour (the rendered steps, their dates, the hidden text, the bundled rules), not internals.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-1, A11Y-4, DS-1, DS-2, DS-4, DS-5.** Pages stay server-rendered and work without JavaScript: `data-state`, the dates and the *Sans objet* / *Terminé* text come from the template. The phone layout is the design; the current step's half-filled mark is a shape cue beyond colour; every token exists and no one-off styling is added; the approved prototype is ported, not redesigned.
- **DOC-2, DOC-3, DOC-4.** KDoc and comments say why: the skipped rule (born approved without a contract, a failed read keeps its `contractId`), the current mark's scope. French UI copy verbatim from the approved prototype (*Sans objet*, *Terminé*); English code, comments and docs. No `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md` or `MEMORY.md` edit.
- **PRIV-19.** The prototype's Chat-onboarded samples 331–334 are synthetic; production fixtures stay synthetic.
- **Shared files with merged stories.** These files also carry merged #940's, #942's, #943's, #958's and #959's changes; keep them and never revert their tests, rows, hunks or assertions: `MandateView.kt` (#942's `commission`/`commissionHint` KDoc and `StepView.cancelled`), `MandateViews.kt` (#940's `commission` calling `MandateContractRules`, #942's recorded-commission helpers and hints, #959's `mainOffer` `/offers/{id}` links), `templates/mandate.html` (#958's removed *Offres reçues* block and header comment), `MandateViewsTest` and `MandateTemplateTest` (#940/#942/#958/#959's tests and assertions, including #942's `EarnedCommission` import and `AC1`/`AC3` commission tests), `docs/prototype/partner-central/v2/assets/js/partner-central.js` (#940's `roundCommissionAmount` and its call sites, #942's samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, offers 8080–8082 and closed `renderTerms`/`renderCoBrokerage` branches, #958's removal of `renderOffers`/`data-offers`, #959's one-Offer-page reader resolution, listing-side panels, *Côté annonce* block, role back defaults and link generators), `docs/prototype/partner-central/v2/mandate.html` (#958's delta), `docs/prototype/partner-central/v2/README.md` (#940/#942/#943/#958/#959's rows and `## To review` sections).
- **Exact copy kept:** *Assigné*, *En approbation*, *Actif*, *Clôturé*, *Annulé*, *Terminé*, *Sans objet*; « Étape n sur 4 · … »; *Mandat n° …*. The baseline prototype's stale *Fermé* becomes production's *Clôturé* in the standing prototype only; production already labels the closed step *Clôturé*.

## Review Focus

- **The skipped rule resting on a nullable read.** `accepted == null` or `contract == null` also means a failed read; deriving `skipped` from them would render an unknown step as skipped. The rule reads the mandate's own fields (`contractId == null` with `approvedAt != null`), which a failed Contract read keeps distinct (`contractId` set). Pinned by `AC7` tests.
- **The current step's mark leaking to other trackers.** The KYC wizard shares `.tracker`; the new current rule is `.mandate-steps li[data-state="current"] .tracker__mark` and the shared `.tracker [data-state="current"] .tracker__mark` keeps its `--color-accent` border. Pinned by `BundledAssetsTest` `AC4 - …` and by `KycTemplateTest` staying green.
- **A skipped mark or connector missing from the bundled CSS.** `partner-central.css` and `home.css` are bundled by `build-assets.mjs`; the skipped mark, the skipped phone connector and the half-filled current mark must appear in `app.min.css`. Pinned by `BundledAssetsTest` `AC4 - …` and `AC5 - …`.
- **The normal lifecycle or an unreached step toggling.** An approved, closed or cancelled-before-approval mandate keeps its done/current/todo/cancelled marks, dates and `Terminé` text; the step a cancellation left unreached stays `todo`, never `skipped`. Pinned by `AC6` tests and the existing step tests in `MandateViewsTest` / `MandateTemplateTest`.
- **The standing prototype fold reverting a merged story's delta.** Folding from the story prototype whole would drop #940's `roundCommissionAmount`, #942's samples 322/324/325 and `recordedCommissionOf`, #943's *Commissions* row, #958's removed list and #959's Offer pages; apply only #977's hunks and check the markers in Task 4.
- **A skipped step's date or hidden text.** Skipped steps show no date, and their hidden text is *Sans objet* — not *Terminé*; done steps keep *Terminé* and their dates (tenant formatter, never a hard-coded pattern). Pinned by `AC1`–`AC3` tests.

---

### Task 1: Failing regression tests first

Write the regression tests from the bug's `## Reproduction` and `## Expected` through the two surfaces that fail today: the rendered page and the bundled CSS. They compile now and fail on their assertions.

**Files:**
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

- [ ] **Step 1: Add the fixture helper and the AC1–AC3, AC6 template tests.**

Add this import to `MandateTemplateTest` (`com.wutsi.ndopify.mandate.dto.AssignmentSummary`, beside the other `mandate.dto` imports) and this helper beside `listingMandate()`:

```kotlin
    /** A Chat-onboarded Listing mandate: born APPROVED on the Agent's Attestation, no Assignment and no Contract. */
    private fun chatOnboarded(status: MandateStatus, closedAt: Date? = null) = APPROVED.copy(
        mandateType = MandateType.LISTING,
        contractId = null,
        status = status,
        closedAt = closedAt,
    )
```

Add these tests to `MandateTemplateTest`:

```kotlin
    @Test
    fun `AC1 - a closed Chat-onboarded mandate shows Assignment and Approval as skipped`() {
        doReturn(null as AssignmentSummary?).whenever(assignmentClient).accepted(201)
        val page = render(chatOnboarded(MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("ASSIGNED", "PENDING_APPROVAL", "APPROVED", "CLOSED"), steps.map { it.attr("data-step") })
        assertEquals(listOf("skipped", "skipped", "done", "done"), steps.map { it.attr("data-state") })
        assertEquals(
            listOf("Sans objet", "Sans objet", "Terminé", "Terminé"),
            steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
        assertEquals(listOf("", "", "20 oct. 2026", "01 nov. 2026"), steps.map { it.selectFirst("[data-step-date]")?.text() })
        assertEquals(listOf("", "", "", "step"), steps.map { it.attr("aria-current") })
        assertEquals("Étape 4 sur 4 · Clôturé, le 01 nov. 2026", page.selectFirst("[data-step-summary]")?.text())
        assertEquals("Mandat n° 201", page.selectFirst(".mandate__meta")?.text())
    }

    @Test
    fun `AC2 - a cancelled Chat-onboarded mandate shows Assignment and Approval as skipped`() {
        doReturn(null as AssignmentSummary?).whenever(assignmentClient).accepted(201)
        val page = render(
            chatOnboarded(MandateStatus.CANCELLED, closedAt = date("2026-10-19T10:00:00Z")).copy(
                cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
            ),
        )

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("skipped", "skipped", "done", "done"), steps.map { it.attr("data-state") })
        assertEquals(
            listOf("Sans objet", "Sans objet", "Terminé", "Terminé"),
            steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
        assertEquals(listOf("", "", "20 oct. 2026", "19 oct. 2026"), steps.map { it.selectFirst("[data-step-date]")?.text() })
        assertEquals("Annulé", page.selectFirst("[data-step=CLOSED] .mandate-steps__label")?.text())
        assertEquals(listOf(false, false, false, true), steps.map { it.hasClass("mandate-steps__step--cancelled") })
        assertEquals("Étape 4 sur 4 · Annulé, le 19 oct. 2026", page.selectFirst("[data-step-summary]")?.text())
    }

    @Test
    fun `AC3 - an active Chat-onboarded mandate shows Assignment and Approval as skipped`() {
        doReturn(null as AssignmentSummary?).whenever(assignmentClient).accepted(201)

        listOf(
            MandateStatus.APPROVED to "Étape 3 sur 4 · Actif, le 20 oct. 2026",
            MandateStatus.UNDER_OFFER to "Étape 3 sur 4 · Sous offre, le 20 oct. 2026",
        ).forEach { (status, summary) ->
            val page = render(chatOnboarded(status))

            val steps = page.select("[data-mandate-steps] li")
            assertEquals(listOf("skipped", "skipped", "current", "todo"), steps.map { it.attr("data-state") })
            assertEquals(
                listOf("Sans objet", "Sans objet", null, null),
                steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
            )
            assertEquals(listOf("", "", "20 oct. 2026", ""), steps.map { it.selectFirst("[data-step-date]")?.text() })
            assertEquals(listOf("", "", "step", ""), steps.map { it.attr("aria-current") })
            assertEquals(summary, page.selectFirst("[data-step-summary]")?.text())
        }
    }

    @Test
    fun `AC6 - a mandate approved through its contract never marks a step skipped`() {
        val closed = render(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))
        assertEquals(listOf("done", "done", "done", "done"), closed.select("[data-mandate-steps] li").map { it.attr("data-state") })

        val approved = render(APPROVED)
        assertEquals(listOf("done", "done", "current", "todo"), approved.select("[data-mandate-steps] li").map { it.attr("data-state") })
        assertEquals(
            listOf("Terminé", "Terminé", null, null),
            approved.select("[data-mandate-steps] li").map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
    }
```

- [ ] **Step 2: Add the AC4 and AC5 bundled-CSS tests** to `BundledAssetsTest`:

```kotlin
    @Test
    fun `AC4 - the mandate tracker's current step has a green border and a half-filled mark`() {
        val css = resource("public/assets/dist/app.min.css")
        val current = Regex("\\.mandate-steps li\\[data-state=current\\] \\.tracker__mark\\{([^}]*)\\}")
            .find(css)?.groupValues?.get(1).orEmpty()
        assertTrue(current.contains("border-color:var(--color-success-fg)"), "the current step's border turns green: $current")
        assertTrue(
            current.contains("background:linear-gradient(90deg,var(--color-success-fg) 50%,var(--color-bg) 50%)"),
            "the current step's mark is half filled in green: $current",
        )
        assertTrue(
            Regex("\\.tracker \\[data-state=current\\] \\.tracker__mark\\{border-color:var\\(--color-accent\\)\\}").containsMatchIn(css),
            "the shared tracker's current mark stays blue",
        )
    }

    @Test
    fun `AC5 - a skipped step feeds the mandate tracker's green connector`() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex("\\.tracker \\[data-state=skipped\\] \\.tracker__mark\\{border-color:var\\(--color-success-fg\\);background:var\\(--color-success-fg\\)\\}")
                .containsMatchIn(css),
            "the skipped mark is filled green like done",
        )
        assertTrue(
            Regex("\\.mandate-steps li\\[data-state=skipped\\]:has\\(\\+li:not\\(\\[data-state=todo\\]\\)\\):after\\{background:var\\(--color-success-fg\\)\\}")
                .containsMatchIn(css),
            "a skipped step turns the phone connector green like a done step",
        )
    }
```

- [ ] **Step 3: Run them and see them fail (red).**

```bash
cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='MandateTemplateTest,BundledAssetsTest'
```

`MandateTemplateTest`'s AC1–AC3 fail on `data-state` (`todo` or `done` instead of `skipped`), `BundledAssetsTest`'s AC4–AC5 fail on the missing rules. `AC6` and the existing tests pass already: they are the regression guard. Report this red run in the pull request.

---

### Task 2: Port the approved prototype into the view and the template, and fold the standing prototype

The view and the template gain the skipped state; the standing prototype's mandate page, script and README take this story's delta only.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Fold: `docs/prototype/partner-central/v2/mandate.html`, `docs/prototype/partner-central/v2/assets/js/partner-central.js`, `docs/prototype/partner-central/v2/README.md`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

- [ ] **Step 1: `StepView.skipped`** in `MandateView.kt`:

```kotlin
data class StepView(
    val status: String,
    val label: String,
    val date: String?,
    val done: Boolean,
    /** A step the mandate never went through (ex: a Chat-onboarded mandate's steps before Actif): *Sans objet*, no date. */
    val skipped: Boolean = false,
    /** The last step of a cancelled mandate ("Annulé"): its mark is red, not green. */
    val cancelled: Boolean = false,
)
```

Keep #942's `commission` / `commissionHint` KDoc in the same file untouched.

- [ ] **Step 2: The skipped steps in `MandateViews.of`.** Replace the `dates` / `steps` block with:

```kotlin
        val dates = listOf(accepted?.modifiedAt, requestedAt, mandate.approvedAt, mandate.closedAt)
        // #977: a Chat-onboarded mandate is born APPROVED on the Agent's Attestation, with no Assignment and no
        // Contract, so the steps before Actif were never part of its lifecycle. A Contract or Assignment read that
        // failed is not this: the Contract's contractId stays set, and the dates stay unknown.
        val skippedBefore = if (mandate.contractId == null && mandate.approvedAt != null) {
            STEPS.indexOf(MandateStatus.APPROVED)
        } else {
            0
        }
        val steps = STEPS.mapIndexed { i, step ->
            val skipped = i < skippedBefore
            StepView(
                status = step.name,
                label = if (step == MandateStatus.CLOSED && status == MandateStatus.CANCELLED) {
                    MandateRules.tag(MandateStatus.CANCELLED).label
                } else {
                    MandateRules.tag(step).label
                },
                date = if (!skipped && i <= current) format(dates[i]) else null,
                // A mandate ended without a lease may have skipped steps (ex: cancelled before its approval).
                done = !skipped && (if (ended) i == current || dates[i] != null else i < current),
                skipped = skipped,
                cancelled = step == MandateStatus.CLOSED && status == MandateStatus.CANCELLED,
            )
        }
```

The KDoc of `of` gains one sentence: a Chat-onboarded mandate (`contractId == null`, `approvedAt != null`) is born approved, so the steps before `APPROVED` are skipped. Keep #940's `commission` rule, #942's recorded-commission helpers and #959's `mainOffer` untouched.

- [ ] **Step 3: The template** `templates/mandate.html`, the `.mandate-steps` `<ol>`:

```html
                    <ol class="tracker mandate-steps" data-mandate-steps>
                        <li th:each="step, it : ${m.steps}" th:attr="data-step=${step.status},
                                data-state=${step.skipped} ? 'skipped' : (${step.done} ? 'done' : (${it.index == m.currentStep} ? 'current' : 'todo')),
                                aria-current=${it.index == m.currentStep} ? 'step' : null"
                            th:classappend="${step.cancelled} ? 'mandate-steps__step--cancelled'">
                            <span class="tracker__mark"><span class="visually-hidden" th:if="${step.skipped}">Sans objet</span><span class="visually-hidden" th:if="${step.done}">Terminé</span></span>
                            <span class="mandate-steps__text"><span class="mandate-steps__label" th:text="${step.label}">Assigné</span>
                                <span class="mandate-steps__date" data-step-date th:text="${step.date}"></span></span>
                        </li>
                    </ol>
```

A skipped step has `done == false`, so only *Sans objet* renders on its mark. Keep #958's removal of the *Offres reçues* block further down the template.

- [ ] **Step 4: Add the `MandateViewsTest` tests** for AC1, AC2, AC3, AC6, AC7:

```kotlin
    private fun onboarded(status: MandateStatus, closedAt: Date? = null) = APPROVED.copy(
        contractId = null,
        status = status,
        closedAt = closedAt,
    )

    @Test
    fun `AC1 - a closed Chat-onboarded mandate skips Assignment and Approval`() {
        val view = view(onboarded(MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")), contract = null, accepted = null)

        assertEquals(3, view.currentStep)
        assertEquals(listOf(true, true, false, false), view.steps.map { it.skipped })
        assertEquals(listOf(false, false, true, true), view.steps.map { it.done })
        assertEquals(listOf(null, null, "20 oct. 2026", "01 nov. 2026"), view.steps.map { it.date })
        assertEquals("Étape 4 sur 4 · Clôturé, le 01 nov. 2026", view.stepSummary)
    }

    @Test
    fun `AC2 - a cancelled Chat-onboarded mandate skips Assignment and Approval`() {
        val view = view(
            onboarded(MandateStatus.CANCELLED, closedAt = date("2026-10-19T10:00:00Z")).copy(
                cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
            ),
            contract = null,
            accepted = null,
        )

        assertEquals(3, view.currentStep)
        assertEquals(listOf(true, true, false, false), view.steps.map { it.skipped })
        assertEquals(listOf(false, false, true, true), view.steps.map { it.done })
        assertEquals(listOf(false, false, false, true), view.steps.map { it.cancelled })
        assertEquals("Annulé", view.steps.last().label)
        assertEquals("Étape 4 sur 4 · Annulé, le 19 oct. 2026", view.stepSummary)
    }

    @Test
    fun `AC3 - an active Chat-onboarded mandate skips Assignment and Approval`() {
        listOf(
            MandateStatus.APPROVED to "Étape 3 sur 4 · Actif, le 20 oct. 2026",
            MandateStatus.UNDER_OFFER to "Étape 3 sur 4 · Sous offre, le 20 oct. 2026",
        ).forEach { (status, summary) ->
            val view = view(onboarded(status), contract = null, accepted = null)

            assertEquals(2, view.currentStep)
            assertEquals(listOf(true, true, false, false), view.steps.map { it.skipped })
            assertEquals(listOf(false, false, false, false), view.steps.map { it.done })
            assertEquals(listOf(null, null, "20 oct. 2026", null), view.steps.map { it.date })
            assertEquals(summary, view.stepSummary)
        }
    }

    @Test
    fun `AC6 - a mandate approved through its contract never skips a step`() {
        listOf(
            view(MANDATE, contract = null),
            view(PENDING),
            view(APPROVED),
            view(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z"))),
            view(
                PENDING.copy(
                    status = MandateStatus.CANCELLED,
                    closedAt = date("2026-10-19T10:00:00Z"),
                    cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
                ),
            ),
        ).forEach { view ->
            assertTrue(view.steps.none { it.skipped })
        }
    }

    @Test
    fun `AC7 - a failed contract or assignment read never skips a step`() {
        val closed = APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z"))

        val contractFailed = view(closed, contract = null)
        assertEquals(listOf(false, false, false, false), contractFailed.steps.map { it.skipped })
        assertEquals(listOf(true, false, true, true), contractFailed.steps.map { it.done })

        val assignmentFailed = view(closed, accepted = null)
        assertEquals(listOf(false, false, false, false), assignmentFailed.steps.map { it.skipped })
        assertEquals(listOf(false, true, true, true), assignmentFailed.steps.map { it.done })

        val bothFailed = view(closed, contract = null, accepted = null)
        assertEquals(listOf(false, false, false, false), bothFailed.steps.map { it.skipped })
        assertEquals(listOf(false, false, true, true), bothFailed.steps.map { it.done })
    }
```

- [ ] **Step 5: Add the AC7 template test** to `MandateTemplateTest` (a closed mandate with a `contractId` whose Contract read fails keeps today's marks):

```kotlin
    @Test
    fun `AC7 - a failed contract read never marks a step skipped`() {
        doThrow(ResourceAccessException("down")).whenever(contractClient).get("c-201")

        val page = render(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("done", "todo", "done", "done"), steps.map { it.attr("data-state") })
        assertEquals(
            listOf("Terminé", null, "Terminé", "Terminé"),
            steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
    }
```

- [ ] **Step 6: Fold the standing prototype's page, script and README** from `.bir/stories/977/prototype/` into `docs/prototype/partner-central/v2/` — only #977's hunks:

  - `mandate.html`: the three cache tags of the head (`assets/css/partner-central.css?v=20261230a`, `assets/css/home.css?v=20261230a`, `assets/js/partner-central.js?v=20261230a`, from today's `20261218a`/`20261228a`); the `mandate__meta` accepted suffix (`<span data-mandate-accepted-suffix>`, today's plain `data-mandate-accepted` span); the closed step's static label *Fermé* → *Clôturé* (line 405 today). Keep #958's removed *Offres reçues* section and header comment in the same file.
  - `assets/js/partner-central.js`: samples 331–334 and Offer 8072; `SKIPPED_MARK = '<span class="visually-hidden">Sans objet</span>'` beside `DONE_MARK`; `initMandate`'s `render` (today's block at the `$("[data-mandate-accepted]").textContent = formatDate(state.acceptedAt);` line through the `$("[data-step-summary]").textContent` line): the `acceptedSuffix` hiding when there is no `acceptedAt`, the per-step `skipped` (`!!state.chatOnboarded && i < approvalIndex`), the `data-state` / mark text / date rules, the `mandate-steps__step--cancelled` class toggle, the *Clôturé* last label and summary label. **Keep** #942's samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, offers 8080–8082 and closed `renderTerms`/`renderCoBrokerage` branches, #940's `roundCommissionAmount` and its call sites, #958's removal of `renderOffers` and its `data-offers` nodes, and #959's reader resolution (`offerReader`, `?as=…`), listing-side panels, *Côté annonce* block, role back defaults and link generators.
  - `README.md`: the `#977` change-log row after the `#898` row (the last row of *Changes from the current prototype*) and the `## To review #977 — Chat-onboarded mandate progress: skipped steps` section (sample table 331–334, unchanged samples, the rule selectors) after `## To review #959` and before `## Out of scope, never promised here`. Do not copy `README.html` (the standing prototype has none), and keep the merged #940/#942/#943/#958/#959 rows and `## To review` sections.

- [ ] **Step 7: Run the tests.**

```bash
cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='MandateViewsTest,MandateTemplateTest'
```

`MandateViewsTest` and `MandateTemplateTest` pass, including Task 1's AC1–AC3. `BundledAssetsTest`'s AC4–AC5 stay red until Task 3.

---

### Task 3: The CSS rules and their prototype fold

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Fold: `docs/prototype/partner-central/v2/assets/css/partner-central.css`, `docs/prototype/partner-central/v2/assets/css/home.css`

- [ ] **Step 1: The skipped mark** in `partner-central.css`, right after the done rule:

```css
/* A skipped step (a Chat-onboarded mandate's steps before Actif) reads as done: filled green, no date. */
.tracker [data-state="skipped"] .tracker__mark {
    border-color: var(--color-success-fg);
    background: var(--color-success-fg);
}
```

- [ ] **Step 2: The phone connector and the current step's mark** in `home.css`. Replace the connector rule and its comment, and add the current rule before the cancelled rule:

```css
/* Green from done and skipped steps up to the current step only: a step left unreached stays gray, and so does the
 * line to it. */
.mandate-steps li[data-state="done"]:has(+ li:not([data-state="todo"]))::after,
.mandate-steps li[data-state="skipped"]:has(+ li:not([data-state="todo"]))::after {
    background: var(--color-success-fg);
}

/* The current step's mark is half filled in green, so it is not taken for a completed step. */
.mandate-steps li[data-state="current"] .tracker__mark {
    border-color: var(--color-success-fg);
    background: linear-gradient(90deg, var(--color-success-fg) 50%, var(--color-bg) 50%);
}
```

Leave the cancelled rule after it untouched, and leave `.tracker [data-state="current"] .tracker__mark` (blue) in `partner-central.css` untouched: the KYC tracker keeps it.

- [ ] **Step 3: Fold the two stylesheets** from `.bir/stories/977/prototype/assets/css/`: `partner-central.css` gains the skipped mark rule; `home.css` gains the `skipped` connector selector, the current rule and the cancelled rule the production file already ships (the baseline lacked it).

- [ ] **Step 4: Build the assets and run the CSS and template tests.**

```bash
cd modules/ndopify-partner-central && mvn test -Dtest='BundledAssetsTest,MandateTemplateTest,KycTemplateTest'
```

All pass: `BundledAssetsTest`'s AC4–AC5 turn green, and `KycTemplateTest` confirms the shared tracker's current mark is unchanged.

---

### Task 4: Full verification and prototype markers

- [ ] **Step 1: Format and verify the module.**

```bash
cd modules/ndopify-partner-central && mvn antrun:run@ktlint-format && mvn verify
```

`mvn verify` runs ktlint, all tests (including the `node:test` page-script suite on the built `app.min.js`) and the coverage gate. The whole reactor is not needed: no other module changes, and no profile `ordered` path (no migration) is touched.

- [ ] **Step 2: Check the standing prototype kept the merged stories' markers and took this story's delta.**

```bash
grep -n "roundCommissionAmount" docs/prototype/partner-central/v2/assets/js/partner-central.js
grep -n "recordedCommissionOf" docs/prototype/partner-central/v2/assets/js/partner-central.js
grep -n "#977" docs/prototype/partner-central/v2/README.md
grep -n "331:" docs/prototype/partner-central/v2/assets/js/partner-central.js
git diff --stat docs/prototype/partner-central/v2/
```

The first two greps find merged #940's and #942's helpers, the `#940`–`#959` rows and `## To review` sections of `README.md` are still there, the `#977` row and the `331:` sample are present, and `git diff --stat` lists only `mandate.html`, `assets/js/partner-central.js`, `assets/css/partner-central.css`, `assets/css/home.css` and `README.md`.

- [ ] **Step 3: Confirm the served template works without JavaScript.** `MandateTemplateTest` renders the page through Thymeleaf with no script: an onboarded mandate's steps come out `skipped` with *Sans objet* and no date. No change to `GLOBAL` constants or another module.

---

## QA

```yaml
- ac: AC1
  type: covered
  title: A closed Chat-onboarded mandate shows Assignment and Approval as skipped
  note: MandateViewsTest and MandateTemplateTest render a CLOSED Chat-onboarded Listing mandate (contractId null, approvedAt set, no accepted Assignment) through the controller and assert the two skipped marks, their Sans objet text and no dates, the done Actif and Clôturé with their dates and Terminé, the summary line and the meta line without "accepté le"; the rendering is one module's logic from the mandate's own fields, so TEST adds nothing.
- ac: AC2
  type: covered
  title: A cancelled Chat-onboarded mandate shows Assignment and Approval as skipped
  note: MandateViewsTest and MandateTemplateTest render a CANCELLED Chat-onboarded Listing mandate and assert skipped, skipped, Actif done with its date, the last step Annulé with its cancelled red mark and no pending step; one view's logic.
- ac: AC3
  type: covered
  title: An active Chat-onboarded mandate shows Assignment and Approval as skipped
  note: MandateViewsTest and MandateTemplateTest render the APPROVED and UNDER_OFFER Chat-onboarded Listing mandate and assert skip, skip, Actif current with its date and Clôturé pending; one view's logic.
- ac: AC4
  type: covered
  title: The current step of the mandate tracker reads a green border and a half-filled mark
  note: BundledAssetsTest pins the scoped .mandate-steps current rule (green border, half-filled gradient) and the shared .tracker current mark staying blue; MandateTemplateTest pins aria-current on the current step only and KycTemplateTest stays green; the look is CSS in one bundle.
- ac: AC5
  type: covered
  title: On phones a skipped step feeds the green connector like a done step
  note: BundledAssetsTest pins the skipped mark filled green and the skipped step in the green :has(+ li:not([data-state=todo])) connector selector of the bundled CSS; MandateTemplateTest pins the Étape n sur 4 summary; no flow depends on a deployment.
- ac: AC6
  type: covered
  title: A mandate that went through Assignment and a signed Contract keeps its steps
  note: MandateViewsTest and MandateTemplateTest pin that no step is skipped for an assigned, pending-approval, approved, closed or cancelled-before-approval mandate, their done/current/todo/cancelled marks and dates unchanged; the existing step tests stay green.
- ac: AC7
  type: covered
  title: A failed read is not a skipped step
  note: MandateViewsTest pins that a failed Contract read (contractId set, contract null) or accepted-Assignment read (accepted null) keeps the mandate's steps today's and never skipped; MandateTemplateTest renders the page with the client throwing and asserts done/todo/done/done with no skipped mark.
```
