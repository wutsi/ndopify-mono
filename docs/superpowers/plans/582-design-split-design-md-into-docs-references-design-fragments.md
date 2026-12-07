# Split DESIGN.md into Design-Reference Fragments — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make `DESIGN.md` a small entry point — YAML frontmatter, *Overview*, and a one-line-per-rule index — and move every rule's prose into six single-concern fragments under `docs/references/design/`, with no rule changing meaning.

**Architecture:** A pure move. Each rule section is cut from [`DESIGN.md`](https://github.com/wutsi/ndopify-mono/blob/main/DESIGN.md) verbatim and pasted into its fragment, its heading level normalised (a former H3 or H2 becomes the fragment's H2; a former H4 becomes H3) with its heading *text* unchanged. The only text edits are link retargeting, the *Do's and Don'ts* checklist rewritten as links, and three non-rule notes relocated to the section they describe. `DESIGN.md` keeps the frontmatter and *Overview* and gains an index table.

**Tech Stack:** Markdown (GitHub-flavoured, GitHub heading anchors), git, Python 3 for the one-off link check.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/582

## Global Constraints

- **Files touched:** `DESIGN.md`, the six new files under `docs/references/design/`, [`CLAUDE.md`](https://github.com/wutsi/ndopify-mono/blob/main/CLAUDE.md) (*Design system* bullet only) and [`.claude/project-profile.md`](https://github.com/wutsi/ndopify-mono/blob/main/.claude/project-profile.md) (`references:` comment only). `AGENTS.md` is a symlink to `CLAUDE.md`; never edit it as a separate file. Nothing else — no PRD, prototype, stylesheet, module instruction or code file.
- **Heading names are verbatim and unique.** Every heading name in `origin/main`'s `DESIGN.md` except `Overview` survives exactly once across the new tree. The only new headings are `Index`, `Foundations`, `Patterns`, `Forms`, `Values` (`Components` and `Do's and Don'ts` keep their names).
- **One home per rule (DRY-1).** No rule's conditions, values or consequences appear in two files. The checklist carries links and labels only.
- **No content change.** The moved prose is byte-identical apart from the retargeted links, the checklist rewrite and the three relocated notes. Fixing a typo here is out of scope (YAGNI-6).
- **Rule IDs:** DRY-1 (one authoritative home), DRY-2 (do not merge two differently-named rules), SOC-1 (one concern per fragment), DOC-3 (no stale doc left behind), DOC-7 (`CLAUDE.md` stays under its 300-line budget), KISS-1 and KISS-5 (follow the document structure that exists), YAGNI-1 and YAGNI-6 (no new rule, checker or polish), BIND-1 (no new mechanism for the move).
- **Verification is mechanical:** the heading-set check, the anchor-resolution check, the checklist-shape check and the scope diff below are the acceptance proof. Do not commit a new checker script (YAGNI-1); run it as a one-off command.

## Review Focus

1. **A rule silently reworded or dropped while cutting and pasting** — the line diff against `origin/main` must show only the edits this plan names (Task 8's `comm` step).
2. **A heading renamed or duplicated**, which breaks the `DESIGN.md › <heading>` citations in PRDs, prototypes and `docs/pitch/pitch.css` (Tasks 2–7 heading checks; Task 8's set diff).
3. **A link that looks right and points at a wrong or missing anchor** — headings with `&`, parentheses and an apostrophe do not slug the obvious way (Task 7's anchor resolver).
4. **The checklist restating a rule** and re-creating the drift surface it is meant to remove (Task 6's shape check; every item is one link and nothing else).
5. **A parallel lane's new rule lost in the rebase, or an edit outside the allowed scope** (`CLAUDE.md`/profile line creep, a PRD touched) — Task 8's name-status diff.

---

## File Structure

| File | Responsibility |
|---|---|
| `DESIGN.md` | Entry point: frontmatter, *Overview*, *Index* (26 rows). No rule prose. |
| `docs/references/design/foundations.md` | Tokens, typography, layout, elevation, shapes, tokens-in-CSS, and the two contrast notes. |
| `docs/references/design/components.md` | Buttons, status badges, tables, info lists, signature block, cards, navigation, not-yet-specified. |
| `docs/references/design/patterns.md` | Destructive actions/danger zone, alerts and outcome flashes, message length, state actions, live regions, empty states. |
| `docs/references/design/forms.md` | Form fields (identifiers, phone number incl. the CDN note, amount, duration, option groups), field hints, multi-step forms. |
| `docs/references/design/values.md` | Displaying values. |
| `docs/references/design/do-and-donts.md` | The audit list: 28 one-line links, no rule body. |

Every fragment starts with its H1 title and a back-link line:

```markdown
# Foundations

Part of the [Ndopify design system](../../../DESIGN.md).
```

Titles, in the order above: `Foundations`, `Components`, `Patterns`, `Forms`, `Values`, `Do's and Don'ts`.

---

### Task 1: Scaffold the six fragments

**Files:**
- Create: `docs/references/design/foundations.md`, `components.md`, `patterns.md`, `forms.md`, `values.md`, `do-and-donts.md`

**Interfaces:**
- Produces: the six paths and their H1 titles, which every later task appends under.

- [ ] **Step 1: Create the six files with their title and back-link**

Each file contains exactly the template above with its own title. The back-link is relative (`../../../DESIGN.md`) because the fragments sit three levels below the root; no absolute GitHub URL.

- [ ] **Step 2: Verify the files and their back-links**

Run:

```bash
for f in docs/references/design/{foundations,components,patterns,forms,values,do-and-donts}.md; do
  test -f "$f" && echo "$f: $(head -1 "$f")"
done
test -f docs/references/design/../../../DESIGN.md && echo "back-link target exists"
```

Expected: six lines, one per file, each with its `# <Title>`, then `back-link target exists`.

- [ ] **Step 3: Commit**

```bash
git add docs/references/design
git commit -m "docs(design): scaffold the design-reference fragments"
```

---

### Task 2: Move foundations and values out of DESIGN.md

**Files:**
- Modify: `docs/references/design/foundations.md`, `docs/references/design/values.md`, `DESIGN.md`

**Interfaces:**
- Produces: `foundations.md#colors`, `#tokens-in-css`, `#typography`, `#layout`, `#elevation--depth`, `#shapes`; `values.md#displaying-values`.

- [ ] **Step 1: Move the token, type and layout sections into `foundations.md`**

Cut from `DESIGN.md` everything from `## Colors` up to but excluding `## Components` (`Colors`, `Tokens in CSS`, `Typography`, `Layout`, `Elevation & Depth`, `Shapes`) and paste it after the back-link in `foundations.md`, verbatim. Keep the heading levels as they are — they are already H2/H3.

- [ ] **Step 2: Retarget `foundations.md`'s two cross-references**

- `(see *Do's and Don'ts*)` → `(see [*Do's and Don'ts*](do-and-donts.md))`
- `see *Cards*` → `see [*Cards*](components.md#cards)`

- [ ] **Step 3: Move `Displaying values` into `values.md`**

Cut from `DESIGN.md` everything from `### Displaying values` up to but excluding `### Live regions`; paste it after the back-link in `values.md`, and promote the heading to `## Displaying values`. Keep the body verbatim except the two references in Step 4.

- [ ] **Step 4: Retarget `values.md`'s two cross-references**

- `see *Form fields › Amount*` → `see [*Form fields › Amount*](forms.md#form-fields)`
- `see *Form fields › Phone number › Display*` → `see [*Form fields › Phone number › Display*](forms.md#form-fields)`

- [ ] **Step 5: Verify the sections left DESIGN.md and exist once**

Run:

```bash
headings() { grep -rhE '^#{1,6} ' DESIGN.md docs/references/design/*.md | sed -E 's/^#{1,6} //'; }
for h in "Colors" "Tokens in CSS" "Typography" "Layout" "Elevation & Depth" "Shapes" "Displaying values"; do
  echo "$h: $(headings | grep -Fxc "$h")"
done
grep -c '^## Displaying values$' docs/references/design/values.md
```

Expected: every name prints `1`; the last command prints `1`.

- [ ] **Step 6: Commit**

```bash
git add DESIGN.md docs/references/design/foundations.md docs/references/design/values.md
git commit -m "docs(design): move the foundations and value rules to docs/references/design"
```

---

### Task 3: Move the pattern rules

**Files:**
- Modify: `docs/references/design/patterns.md`, `DESIGN.md`

**Interfaces:**
- Produces: `patterns.md#destructive-actions`, `#danger-zone-placement`, `#alerts-and-outcome-flashes`, `#message-length-mobile-first`, `#state-actions`, `#live-regions`, `#empty-states`.

- [ ] **Step 1: Move each pattern section, in their current order, into `patterns.md`**

Cut each block from `DESIGN.md` (from its heading up to but excluding the next heading) and paste it after the back-link in `patterns.md`, in this order: `Destructive actions`, `Danger zone (placement)`, `Alerts and outcome flashes`, `Message length (mobile first)`, `State actions`, `Live regions`, `Empty states`. Promote `Destructive actions`, `Alerts and outcome flashes`, `Live regions` and `Empty states` from H3 to H2; promote `Danger zone (placement)`, `Message length (mobile first)` and `State actions` from H4 to H3. Heading text is unchanged; body verbatim except Step 2.

- [ ] **Step 2: Retarget the one cross-file reference in `Message length (mobile first)`**

`see *Field hints*` → `see [*Field hints*](forms.md#field-hints)`

- [ ] **Step 3: Verify the headings and that DESIGN.md no longer holds them**

Run:

```bash
headings() { grep -rhE '^#{1,6} ' DESIGN.md docs/references/design/*.md | sed -E 's/^#{1,6} //'; }
for h in "Destructive actions" "Danger zone (placement)" "Alerts and outcome flashes" "Message length (mobile first)" "State actions" "Live regions" "Empty states"; do
  echo "$h: $(headings | grep -Fxc "$h")"
done
```

Expected: every name prints `1`.

- [ ] **Step 4: Commit**

```bash
git add DESIGN.md docs/references/design/patterns.md
git commit -m "docs(design): move the pattern rules to docs/references/design"
```

---

### Task 4: Move the component rules

**Files:**
- Modify: `docs/references/design/components.md`, `DESIGN.md`

**Interfaces:**
- Produces: `components.md#buttons`, `#status-badges`, `#tables`, `#info-lists-review`, `#signature-block`, `#cards`, `#navigation`, `#not-yet-specified`.

- [ ] **Step 1: Move each component section, in their current order, into `components.md`**

Cut each block from `DESIGN.md` (from its heading up to but excluding the next heading) and paste it after the back-link in `components.md`, in this order: `Buttons`, `Status badges`, `Tables`, `Info lists (review)`, `Signature block`, `Cards`, `Navigation`, `Not yet specified`. Promote every one from H3 to H2. The old `## Components` container heading is now the fragment's `# Components` title; do not paste it again. Body verbatim except Step 2.

- [ ] **Step 2: Retarget the three cross-file references**

- In `Buttons`: `See *Destructive actions* below.` → `See [*Destructive actions*](patterns.md#destructive-actions).`
- In `Cards`: `same caveat as \`borderColor\` above` → `same caveat as [\`borderColor\`](patterns.md#alerts-and-outcome-flashes)` (drop the now-false "above").
- In `Cards`: `see *Displaying values*` → `see [*Displaying values*](values.md#displaying-values)`.

- [ ] **Step 3: Verify the headings and the container**

Run:

```bash
headings() { grep -rhE '^#{1,6} ' DESIGN.md docs/references/design/*.md | sed -E 's/^#{1,6} //'; }
for h in "Components" "Buttons" "Status badges" "Tables" "Info lists (review)" "Signature block" "Cards" "Navigation" "Not yet specified"; do
  echo "$h: $(headings | grep -Fxc "$h")"
done
grep -c '^# Components$' docs/references/design/components.md
```

Expected: every name prints `1`; the last prints `1`.

- [ ] **Step 4: Commit**

```bash
git add DESIGN.md docs/references/design/components.md
git commit -m "docs(design): move the component rules to docs/references/design"
```

---

### Task 5: Move the form rules and the three non-rule notes

**Files:**
- Modify: `docs/references/design/forms.md`, `docs/references/design/foundations.md`, `DESIGN.md`

**Interfaces:**
- Produces: `forms.md#form-fields`, `#field-hints`, `#multi-step-forms-wizards`.

- [ ] **Step 1: Move the form sections into `forms.md`**

Cut from `DESIGN.md` (from each heading up to but excluding the next heading) and paste after the back-link in `forms.md`, in this order: `Form fields`, `Field hints`, `Multi-step forms (wizards)`. Promote `Form fields` and `Multi-step forms (wizards)` from H3 to H2, and `Field hints` from H4 to H3. Body verbatim except Step 2.

- [ ] **Step 2: Move the pinned-CDN note into the phone-number rule**

The last checklist bullet that starts `When wiring a CDN asset …` becomes a nested bullet under `**Phone number:**`, immediately after its `**Loading:**` bullet, indented with four spaces:

```markdown
    - **CDN:** when wiring the library from a CDN, verify the exact file path exists for the pinned version — some
      versions only publish an unminified CSS build (no `.min.css`); a guessed filename 404s silently and the
      component renders unstyled. For intl-tel-input `25.11.2` specifically, cdnjs lists the version but serves none
      of its files (every path 404s); load it from jsDelivr instead:
      `https://cdn.jsdelivr.net/npm/intl-tel-input@25.11.2/build/` (`css/intlTelInput.min.css`,
      `js/intlTelInput.min.js`, `js/utils.js`, `js/i18n/fr/index.js`).
```

Delete the original bullet from `DESIGN.md`'s checklist.

- [ ] **Step 3: Move the two contrast notes into `foundations.md`'s `Colors` list**

Append them to the end of the `## Colors` bullet list, after the *Status colors* bullet, wording verbatim (only the wrapping and the bold label change):

```markdown
- **Note:** white text on `background-disabled` (`#808080`) measures 3.95:1, also below AA's 4.5:1. WCAG exempts
  disabled controls from the contrast requirement, so this is acceptable for `button-disabled` only — don't reuse
  the pair for anything users must read.
- **Note:** white text on `primary` (`#1d7edf`) measures 4.12:1 contrast, below WCAG AA's 4.5:1 minimum for normal
  text. This comes directly from the source doc's brand color and hover state — don't silently "fix" it by darkening
  `primary` or lightening the button text; flag it to design instead if AA compliance is required.
```

Delete both `Note:` bullets from `DESIGN.md`'s checklist.

- [ ] **Step 4: Verify the form headings and the relocated notes**

Run:

```bash
headings() { grep -rhE '^#{1,6} ' DESIGN.md docs/references/design/*.md | sed -E 's/^#{1,6} //'; }
for h in "Form fields" "Field hints" "Multi-step forms (wizards)"; do
  echo "$h: $(headings | grep -Fxc "$h")"
done
grep -c 'CDN:' docs/references/design/forms.md
grep -c '^\- \*\*Note:\*\* white text on' docs/references/design/foundations.md
grep -c 'When wiring a CDN asset' docs/references/design/do-and-donts.md
```

Expected: `1` for each heading, `1` for the CDN label, `2` for the notes, and `0` for the old CDN sentence (not yet written to the checklist — it is written there as a link in Task 6).

- [ ] **Step 5: Commit**

```bash
git add DESIGN.md docs/references/design/forms.md docs/references/design/foundations.md
git commit -m "docs(design): move the form rules and their notes to docs/references/design"
```

---

### Task 6: Rewrite the checklist as links

**Files:**
- Modify: `docs/references/design/do-and-donts.md`, `DESIGN.md`

**Interfaces:**
- Consumes: every fragment anchor produced by Tasks 2–5.
- Produces: `do-and-donts.md`, 28 link bullets; consumers are `DESIGN.md`'s index and Task 7's link check.

- [ ] **Step 1: Write the 28 checklist items, exactly these, in this order**

```markdown
- Do [use one primary call to action per screen](components.md#buttons).
- Do [keep every button pill-shaped](components.md#buttons).
- Do [alternate the table row backgrounds](components.md#tables).
- Don't [give a secondary or outline button a shadow](foundations.md#elevation--depth).
- Do [give every info list one variant](components.md#info-lists-review).
- Do [draw the hairline between rows, never after the last one](components.md#info-lists-review).
- Do [give a card its white fill, keyline, padding and square corners](components.md#cards).
- Do [repeat the signature block once per signer and name the QR link's signer](components.md#signature-block).
- Do [keep a wizard's forward button last in the row and on the right](forms.md#multi-step-forms-wizards).
- Don't [let "Suivant" submit an incomplete step](forms.md#multi-step-forms-wizards).
- Don't [mix one status's background with another's text or border](foundations.md#colors).
- Do [show an amount short on a page and in full in an input or a contract](values.md#displaying-values).
- Do [pick a badge's tone by what the reader must do](components.md#status-badges).
- Don't [confirm a destructive action with JavaScript `confirm()`](patterns.md#destructive-actions).
- Do [put the actions that delete, cancel or end the page's object in the last section](patterns.md#danger-zone-placement).
- Do [answer every action with an outcome flash](patterns.md#alerts-and-outcome-flashes).
- Do [keep a message to a short title and one sentence](patterns.md#message-length-mobile-first).
- Do [keep an alert title at body size and one line at 390 px](patterns.md#message-length-mobile-first).
- Do [give a state section's CTA the panel's full width below 640 px](patterns.md#state-actions).
- Do [give a field a hint only for a format, unit or limit](forms.md#field-hints).
- Don't [show a date without its year, except "Aujourd'hui" or "Demain"](values.md#displaying-values).
- Don't [re-declare a token's hex in a module stylesheet](foundations.md#tokens-in-css).
- Don't [invent new hex, font-size or spacing values](foundations.md#tokens-in-css).
- Do [stack checkbox and radio options vertically](forms.md#form-fields).
- Do [pair a visually hidden legend with a visible h3 for wizard step titles](forms.md#multi-step-forms-wizards).
- Do [verify a pinned CDN asset's file path before wiring it](forms.md#form-fields).
- Do [store and send phone numbers in E.164 only](forms.md#form-fields).
- Do [keep every form field's name, id and value in English](forms.md#form-fields).
```

Precede the list with one sentence: `The quick audit list: every item links to the rule that holds it, and the rule's conditions and values live there.` Then delete the whole `## Do's and Don'ts` section from `DESIGN.md` (Task 7 writes the index in its place at the end of that file).

- [ ] **Step 2: Verify the checklist shape — links only, no restatement**

Run:

```bash
test "$(grep -c '^- ' docs/references/design/do-and-donts.md)" = 28 && echo "28 items"
grep '^- ' docs/references/design/do-and-donts.md | grep -vcE "^- (Do|Don't) \[[^]]{5,90}\]\([a-z-]+\.md#[a-z-]+\)\.$"
grep -c '^## Do.s and Don.t' DESIGN.md
```

Expected: `28 items`; `0` (every bullet is exactly one Do/Don't, one bracketed label, one link, one period); `0` (the section left `DESIGN.md`).

- [ ] **Step 3: Commit**

```bash
git add DESIGN.md docs/references/design/do-and-donts.md
git commit -m "docs(design): make the do's and don'ts an index of links"
```

---

### Task 7: Write the DESIGN.md index and check every link

**Files:**
- Modify: `DESIGN.md`

**Interfaces:**
- Consumes: all six fragments and their anchors.

- [ ] **Step 1: Add `## Index` after `## Overview`**

```markdown
## Index

A rule's prose lives in exactly one fragment. A citation of the form `DESIGN.md › <heading>` — in a PRD, a
prototype or a stylesheet — resolves to that heading's row below.

| Rule | Home |
| --- | --- |
| [Colors](docs/references/design/foundations.md#colors) | `foundations.md` |
| [Tokens in CSS](docs/references/design/foundations.md#tokens-in-css) | `foundations.md` |
| [Typography](docs/references/design/foundations.md#typography) | `foundations.md` |
| [Layout](docs/references/design/foundations.md#layout) | `foundations.md` |
| [Elevation & Depth](docs/references/design/foundations.md#elevation--depth) | `foundations.md` |
| [Shapes](docs/references/design/foundations.md#shapes) | `foundations.md` |
| [Buttons](docs/references/design/components.md#buttons) | `components.md` |
| [Status badges](docs/references/design/components.md#status-badges) | `components.md` |
| [Tables](docs/references/design/components.md#tables) | `components.md` |
| [Info lists (review)](docs/references/design/components.md#info-lists-review) | `components.md` |
| [Signature block](docs/references/design/components.md#signature-block) | `components.md` |
| [Cards](docs/references/design/components.md#cards) | `components.md` |
| [Navigation](docs/references/design/components.md#navigation) | `components.md` |
| [Not yet specified](docs/references/design/components.md#not-yet-specified) | `components.md` |
| [Destructive actions](docs/references/design/patterns.md#destructive-actions) | `patterns.md` |
| [Danger zone (placement)](docs/references/design/patterns.md#danger-zone-placement) | `patterns.md` |
| [Alerts and outcome flashes](docs/references/design/patterns.md#alerts-and-outcome-flashes) | `patterns.md` |
| [Message length (mobile first)](docs/references/design/patterns.md#message-length-mobile-first) | `patterns.md` |
| [State actions](docs/references/design/patterns.md#state-actions) | `patterns.md` |
| [Live regions](docs/references/design/patterns.md#live-regions) | `patterns.md` |
| [Empty states](docs/references/design/patterns.md#empty-states) | `patterns.md` |
| [Form fields](docs/references/design/forms.md#form-fields) | `forms.md` |
| [Field hints](docs/references/design/forms.md#field-hints) | `forms.md` |
| [Multi-step forms (wizards)](docs/references/design/forms.md#multi-step-forms-wizards) | `forms.md` |
| [Displaying values](docs/references/design/values.md#displaying-values) | `values.md` |
| [Do's and Don'ts](docs/references/design/do-and-donts.md#dos-and-donts) | `do-and-donts.md` |
```

Do not add any rule prose to `DESIGN.md`. The frontmatter and *Overview* stay byte-identical.

- [ ] **Step 2: Verify every index row and every relative link resolves**

Run this one-off checker from the repository root (do not commit it):

```bash
python3 - <<'PY'
import pathlib, re, sys

def slug(h):
    s = h.strip().lower()
    s = "".join(ch for ch in s if ch.isalnum() or ch in " _-")
    return s.replace(" ", "-")

def anchors(p):
    return {slug(m.group(1)) for m in re.finditer(r"^#{1,6} +(.+?)\s*$", p.read_text(), re.M)}

files = [pathlib.Path("DESIGN.md"), *sorted(pathlib.Path("docs/references/design").glob("*.md"))]
bad = []
for f in files:
    for m in re.finditer(r"\]\(([^)\s]+)\)", f.read_text()):
        target = m.group(1)
        if target.startswith(("http://", "https://", "mailto:", "#")):
            continue
        path, _, anchor = target.partition("#")
        p = (f.parent / path).resolve()
        if not p.is_file():
            bad.append(f"{f}: missing file {path}")
        elif anchor and anchor not in anchors(p):
            bad.append(f"{f}: missing #{anchor} in {path}")
print("\n".join(bad) if bad else "all links resolve")
sys.exit(1 if bad else 0)
PY
```

Expected: `all links resolve`.

- [ ] **Step 3: Verify one index row per rule**

```bash
test "$(grep -c '^| \[' DESIGN.md)" = 26 && echo "26 index rows"
```

Expected: `26 index rows`.

- [ ] **Step 4: Commit**

```bash
git add DESIGN.md
git commit -m "docs(design): index the design rules from DESIGN.md"
```

---

### Task 8: Register the entry point and verify the whole move

**Files:**
- Modify: `CLAUDE.md`, `.claude/project-profile.md`

**Interfaces:**
- Consumes: the final tree from Tasks 1–7.

- [ ] **Step 1: Rewrite the *Design system* bullet in `CLAUDE.md`**

Replace the current bullet (keep the bullet list and the surrounding text unchanged; `AGENTS.md` follows through its symlink):

```markdown
- **Design system**: `DESIGN.md` (root) is the entry point — frontmatter, *Overview* and index — and the rules live
  in `docs/references/design/` (foundations, components, patterns, forms, values, do's and don'ts); those are the
  tokens DS-1 binds to. A UI rule shared by several web apps goes there, not in a module's `CLAUDE.md`. Not to be
  confused with `.claude/references/` (the project-agnostic rule sets).
```

- [ ] **Step 2: Rewrite the `references:` comment in `.claude/project-profile.md`**

Keep both keys (`product_doc`, `design_system`) and their values; replace only the three comment lines above them:

```yaml
  # Project-specific: the product truth every feature extends, and the design system. DESIGN.md is the entry point
  # (frontmatter, overview, index); the rules live under docs/references/design/, not .claude/references/ (the
  # project-agnostic rule sets).
```

- [ ] **Step 3: Verify the heading set against the pre-change file**

```bash
git fetch origin
git show origin/main:DESIGN.md | grep -E '^#{1,6} ' | sed -E 's/^#{1,6} //' | sort > /tmp/design-old.headings
grep -hE '^#{1,6} ' DESIGN.md docs/references/design/*.md | sed -E 's/^#{1,6} //' | sort > /tmp/design-new.headings
echo "missing:"; comm -23 /tmp/design-old.headings /tmp/design-new.headings
echo "new:"; comm -13 /tmp/design-old.headings /tmp/design-new.headings
```

Expected: `missing:` prints nothing. `new:` prints exactly `Foundations`, `Forms`, `Index`, `Patterns`, `Values` (one per line; `Components` and `Do's and Don'ts` are old headings).

- [ ] **Step 4: Verify that only the named edits changed the moved prose**

```bash
norm() { grep -v '^$' | grep -v '^---$' | sed -E 's/^#{1,6} /# /'; }
git show origin/main:DESIGN.md | norm | sort > /tmp/design-old.lines
cat DESIGN.md docs/references/design/*.md | norm | sort > /tmp/design-new.lines
comm -23 /tmp/design-old.lines /tmp/design-new.lines
```

Expected output contains only: the old versions of the eight retargeted reference lines, the old 28 checklist items (and their continuation lines), the two old `Note:` items, and the old CDN sentence. Any other line is a rule that was reworded or dropped — restore it verbatim before committing.

- [ ] **Step 5: Verify the scope and the workflow checks**

```bash
git diff --name-status origin/main...HEAD
python3 -m unittest discover -s .github/tools -p 'test_*.py'
python3 .github/tools/check_agents.py
```

Expected: the name-status lists only `DESIGN.md`, `CLAUDE.md`, `.claude/project-profile.md` and the six `docs/references/design/*.md` files (plus `MEMORY.md` only if the groom records a lesson); both Python commands pass.

- [ ] **Step 6: Commit**

```bash
git add CLAUDE.md .claude/project-profile.md
git commit -m "docs(design): register the design-reference entry point"
```

---

## Self-Review

- **Spec coverage:** entry point and index (Task 7), six fragments with the story's grouping (Tasks 2–5, with `Navigation` and `Not yet specified` in `components.md` as the story's list leaves them open), heading names preserved (Tasks 2–8 checks), checklist as links (Task 6), two registration edits (Task 8), no content/UI change (Task 8's `comm` and name-status checks). `UI: no` and `Shared code: none` need no prototype step.
- **Type consistency:** the anchors in the checklist and index (`#elevation--depth`, `#dos-and-donts`, `#info-lists-review`, …) match the heading text the moved sections keep; the link checker resolves them rather than trusting them.
- **Review Focus tests:** each Review Focus line names the task and step that catches it (8/4, 2–8/3, 7/2, 6/2, 8/5).
- **Proportion:** the plan pins only the text this story invents (the 28 links and the 26 index rows); every moved body is named by its heading and copied verbatim, not transcribed.
