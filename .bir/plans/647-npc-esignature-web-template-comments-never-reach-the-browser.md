# Template comments never reach the browser (#647) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** No plain `<!-- ... -->` comment survives in any Thymeleaf template of the three web apps, so none is copied into a response, and a unit test per app fails (naming file and line) when one is added again. The root `CLAUDE.md` *Code Style* rule that states the convention ships in the same PR.

**Architecture:** `ndopify-partner-central`, `ndopify-esignature` and `ndopify-web`, templates and tests only; no production Kotlin, no DTO, no web-core release. Each app gets one self-contained `TemplateCommentsTest` that scans `src/main/resources/templates/**/*.html`. The rule file `CLAUDE.md` gets one line and a trimmed *Mocks* sentence (carried from the user's uncommitted edit, see Task 1).

**Tech Stack:** Thymeleaf parser-level comments, Kotlin, `kotlin.test`.

**Spec:** story #647 (its body is the design). `UI: no`, `Shared code: none`, no prototype, no PRD.

## Baseline (measured on `origin/main` c5c2cccc2)

| App | Templates | Plain `<!--` comments (lines) | Prototype-only forms |
|---|---|---|---|
| partner-central | 45 | 110 | 0 |
| esignature | 6 | 36 | 0 |
| web | 19 | 27 | 0 |

173 lines in all, matching the story's figure. All templates under the three `templates/` folders are `.html` (no `.txt`, no fragments in another extension); no conditional comment (`<!--[if`) exists. The standing prototypes (`src/main/html/`) and the server's e-mail and contract templates are out of scope and untouched.

## Global Constraints

- Rules this change commits to: DOC-3 and DOC-7 (the convention lands in `CLAUDE.md` in this PR and stays within its 12,000 B budget), TDD-2 (the test asserts the observable fact, the template source carries no plain comment, and is shown failing before any template is touched), KISS-1 and YAGNI-1 (a plain file scan, no Maven or ktlint plugin, no shared abstraction), DRY-4 (the scan is not put in `ndopify-web-core`: that would force a web-core release; the three copies are test code, ~30 lines each, and are not a business rule, so DRY-1 does not bind them), WEB-1 (no visible change, every page still works without JavaScript).
- The converted form is exactly `<!--/* ... */-->`; the comment text stays English. No comment is rewritten except to trim it (AC-4).
- A parser-level comment is removed at render, so a conversion must never change what a page renders apart from the comment: AC-3's existing controller and `<Page>TemplateTest` suites pass **unchanged**. Never edit an existing test to make a conversion pass; a failing one means the conversion broke markup, so fix the template.
- Prototype forms `<!--/*-->` ... `<!--*/-->` and `<!--/*/` ... `/*/-->` are not developer comments and are never converted or flagged (none exists today).
- `src/main/html/` is never touched, deleted or "cleaned up".
- No allow-list entry is added unless a plain comment must really ship to the browser; none does today, so the allow-list starts empty.

## Review Focus

- A plain comment that **wraps markup** (commented-out HTML, or a block that holds `th:` attributes): converting it to `<!--/* ... */-->` is only safe when the wrapped text contains no `*/`. When it contains one, or a nested `<!--/* ... */-->`, the inner `*/-->` ends the outer comment early and the rest of the block leaks into the page or breaks the parse. Check these first (`grep -n '\*/' ` inside each converted comment).
- A comment that sits between two inline elements or inside `<pre>`/`<textarea>`/`<button>`: removing it changes nothing visible, but a unit test asserting exact whitespace could notice; the unchanged suites are the proof.
- `[[...]]` or `th:` text inside a plain comment is still evaluated by Thymeleaf today; a converted comment is not, so a converted comment can no longer fail a render. That is a safe change, but a test that asserted such output would show it.
- The scan must also see a comment whose `<!--` is alone on its line (the multi-line form in `listing.html`, `mandate.html`) and a second `<!--` on the same line as a first.
- Kotlin block comments nest: keep the `<!--/* ... */-->` literals in strings or `//` comments, never inside a KDoc.
- The test must run from the module directory (Maven's working directory), never from an absolute or repository-relative path.
- The `CLAUDE.md` edit must stay ≤ 12,000 B (`DOC-7`); the carried diff measures 11,997 B.

---

### Task 1: The convention in `CLAUDE.md`

The product owner wrote this change in the primary checkout and wants it to ship in #647's PR, not separately. The analyst did not commit, revert or stash it. It applies cleanly to `origin/main`.

**Files:**
- Modify: `CLAUDE.md` (*Testing Conventions* → **Mocks**, and *Code Style*)

- [ ] **Step 1: Check whether it already landed.** On the story's branch (cut from `origin/main`), `grep -n 'A template comment is Thymeleaf' CLAUDE.md`. If the line is there, skip Task 1 (someone committed it separately) and say so in the PR.

- [ ] **Step 2: Apply this exact change** (two hunks; do not reword it):

```diff
@@ -147,7 +147,7 @@ enforces it (ktlint doesn't check semantics); review does.
 
 **Mocks:** `mockito-kotlin` (`com.nhaarman.mockitokotlin2`: `mock`, `doReturn(...).whenever(...)`, `argumentCaptor`,
 `verify`) in every module. Tests mirror the main package (`<package>/<Class>Test.kt`); each module's `CLAUDE.md` has
-its patterns (endpoint tests against MySQL in `ndopify-server`, `MockMvc` and real-Thymeleaf tests in the web apps).
+its patterns.
 
 ## Code Style
 
@@ -155,6 +155,7 @@ its patterns (endpoint tests against MySQL in `ndopify-server`, `MockMvc` and re
 - KDoc on a public class or method says what it is for and the non-obvious rules (error codes in check order, why
   something is deliberately not checked); never a comment that restates the code.
 - UI text, e-mails and contracts are French; code, comments, logs and docs English.
+- A template comment is Thymeleaf's `<!--/* … */-->`, removed at render; a plain `<!-- -->` ships to users.
 
 ### Engineering principles
```

- [ ] **Step 3: Verify the budget.** `wc -c CLAUDE.md` is 11997 (must be ≤ 12000), then `python3 .github/tools/check_agents.py` passes.

- [ ] **Step 4: Commit** `docs(claude): add the template comment rule` with `Refs #647`, on the story's branch, together with or before Task 2. It is the same PR; do not push it to `main` separately.

---

### Task 2: partner-central, the failing test, then the templates

**Files:**
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/TemplateCommentsTest.kt`
- Modify: every `modules/ndopify-partner-central/src/main/resources/templates/**/*.html` that has a plain comment (110 lines today)

- [ ] **Step 1: Write the test (RED).** Same shape in the three apps; only the package changes (`com.wutsi.ndopify.npc`, `...esignature`, `...web`).

```kotlin
package com.wutsi.ndopify.npc

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// A plain HTML comment in a template is copied into every response: it weighs the page and shows how it is built.
// A developer comment is Thymeleaf's parser-level one (an opening `<!--` directly followed by a star and a slash),
// removed at render. The prototype-only forms start the same way and are not flagged.
// (Kotlin block comments nest, so this note stays in line comments: the literals would unbalance a KDoc.)
class TemplateCommentsTest {
    // `<template path>:<line>` to the reason that plain comment must reach the browser. Empty: none does.
    private val allowed = emptyMap<String, String>()

    @Test
    fun noPlainCommentReachesTheBrowser() {
        val root = Path.of("src/main/resources/templates")
        val found =
            Files.walk(root).use { paths ->
                paths.filter { it.toString().endsWith(".html") }.sorted().toList()
            }.flatMap { file ->
                plainCommentLines(file.readLines()).map { "${root.relativize(file)}:$it" }
            }.filterNot { it in allowed }

        assertTrue(
            found.isEmpty(),
            "A plain <!-- --> ships to the browser; write <!--/* ... */--> instead:\n" + found.joinToString("\n"),
        )
    }

    @Test
    fun scannerFlagsAPlainCommentAndSparesThymeleafOnes() {
        val lines =
            listOf(
                "<p>ok</p>",
                "<!-- plain -->", // 2
                "<!--/* parser-level */-->",
                "<!--/*--><p>prototype only</p><!--*/-->",
                "<!--/*/ <p>th</p> /*/-->",
                "<b>x</b> <!--/* a */--> <!-- b -->", // 6
                "<!--", // 7
            )
        assertEquals(listOf(2, 6, 7), plainCommentLines(lines))
    }

    private fun plainCommentLines(lines: List<String>): List<Int> =
        lines.mapIndexedNotNull { index, line -> (index + 1).takeIf { PLAIN_COMMENT.containsMatchIn(line) } }

    private companion object {
        // `<!--` not followed by `/*` (parser-level, or the prototype forms) or by `*/` (the prototype's closing form).
        val PLAIN_COMMENT = Regex("""<!--(?!/\*|\*/)""")
    }
}
```

- [ ] **Step 2: Run it and see it fail for the right reason.** `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=TemplateCommentsTest`. `scannerFlagsAPlainCommentAndSparesThymeleafOnes` passes; `noPlainCommentReachesTheBrowser` fails and lists the 110 `file:line` entries (`mandate.html` among them). Keep this list: it is the work list.

- [ ] **Step 3: Convert every flagged comment.** For each `<!-- ... -->` (single or multi-line): change `<!--` to `<!--/*` and the closing `-->` to `*/-->`; keep the indentation and the text. Then, per AC-4, **delete** a comment instead when it only restates its element, or only cites a story number (`#448`, `#516`, `#632`, ...) with nothing else worth keeping; the story numbers stay in the plans and git history. When a comment mixes both, keep the rule and drop the number. Do not rewrite or reflow the kept text beyond that.
  - A comment whose body contains `*/`, or wraps another comment: do not convert mechanically. Read it, then delete it if it is commented-out markup that nothing uses, or turn its inner `*/` into plain text before converting. Say in the PR which ones you handled this way.
  - A `-->` inside a converted comment's text is harmless, but `*/-->` inside it ends the comment: grep every converted block for it.
  - Keep one blank-free diff per file: no re-indentation, no other change.

- [ ] **Step 4: GREEN and unchanged suites.** `mvn -Pfast test -Dtest=TemplateCommentsTest` passes. Then the whole module: `mvn test` (every existing controller and `*TemplateTest` passes **unchanged**; `git diff --stat -- '*/src/test/*'` shows only the new test file).

- [ ] **Step 5: Commit** `fix(npc): stop template comments reaching the browser` with `Refs #647`.

---

### Task 3: esignature (36 comment lines)

**Files:**
- Create: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/TemplateCommentsTest.kt` (the Task 2 test, package `com.wutsi.ndopify.esignature`)
- Modify: `modules/ndopify-esignature/src/main/resources/templates/**/*.html` (`offer.html` carries ~2,500 B of them, e.g. lines 230 and 527)

- [ ] **Step 1:** Create the test; run `cd modules/ndopify-esignature && mvn -Pfast test -Dtest=TemplateCommentsTest`; it fails listing 36 entries.
- [ ] **Step 2:** Convert or trim as in Task 2 Step 3.
- [ ] **Step 3:** The test passes; `mvn test` passes with no existing test edited.
- [ ] **Step 4:** Commit `fix(esignature): stop template comments reaching the browser` with `Refs #647`.

---

### Task 4: web (27 comment lines)

**Files:**
- Create: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/TemplateCommentsTest.kt` (the Task 2 test, package `com.wutsi.ndopify.web`)
- Modify: `modules/ndopify-web/src/main/resources/templates/**/*.html` (`visit.html` and `match.html` ~900 B each)

- [ ] **Step 1:** Create the test; run `cd modules/ndopify-web && mvn -Pfast test -Dtest=TemplateCommentsTest`; it fails listing 27 entries.
- [ ] **Step 2:** Convert or trim as in Task 2 Step 3.
- [ ] **Step 3:** The test passes; `mvn test` passes with no existing test edited.
- [ ] **Step 4:** Commit `fix(web): stop template comments reaching the browser` with `Refs #647`.

---

### Task 5: Final verification and PR

- [ ] **Step 1:** From the repository root, `grep -rn '<!--' modules/ndopify-{partner-central,esignature,web}/src/main/resources/templates | grep -v '<!--/\*'` prints nothing; `git diff origin/main --stat` shows only `CLAUDE.md`, the three `TemplateCommentsTest.kt` and templates under the three `templates/` folders (nothing in `src/main/html/`, no Kotlin under `src/main`, no `pom.xml`).
- [ ] **Step 2:** `mvn verify` for the three modules (ktlint on the new tests, tests, coverage gate), and `python3 .github/tools/check_agents.py`.
- [ ] **Step 3:** Open the PR with `Refs #647`; its body states the bytes removed per app (before/after size of `src/main/resources/templates`) and lists any comment handled by hand (Task 2 Step 3). No DTO or web-core release is involved.
