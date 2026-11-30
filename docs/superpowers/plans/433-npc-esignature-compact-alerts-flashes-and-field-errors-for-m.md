# Compact alerts, flashes and field errors for mobile — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reword about 40 alerts, flashes, banners and field errors of Partner Central and the e-signature portal to
`DESIGN.md` › *Message length (mobile first)*, in the BFF (templates, Kotlin view code, page scripts) exactly as the
approved prototype already words them.

**Architecture:** Copy-only change in two web apps. Every string lives where it lives today (template literal,
`private const val`, `messages.properties`, page script); only three code shapes move: the add form's
"Choisissez de nouveau les pages." becomes one suffix appended by the controller instead of a tail in five
constants, the expired-piece notice drops its `since` sentence (and the field), and the cancel form's text follows
the mandate's deal type. No route, controller flow, client, DTO, server or web-core change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, jsoup template tests, `kotlin.test` + `mockito-kotlin`, `MockMvc`,
the Node page-script tests (`src/test/js/page-scripts.test.mjs`, run by `npm test` inside `mvn verify`), ktlint.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/433 (the enriched story: *Proposed wording* tables, *Decisions*
1–7, *Added to the scope*, AC-1 to AC-9) and the approved prototype (2026-11-30, pass 4), on `main` from the grooming
commit: Partner Central `modules/ndopify-partner-central/src/main/html/v2/` (pages, `assets/js/partner-central.js`,
`visit.js`, `mandate-documents.js`, `README.md` review table) and the e-signature portal
`modules/ndopify-esignature/src/main/html/` (`sign.html`, `verify.html`, `assets/js/esignature.js`). Where the story
table and the prototype differ, **the prototype wins** (it is the later, approved text). Port it, never redesign it.

## Global Constraints

- Two modules: `modules/ndopify-partner-central`, `modules/ndopify-esignature`. No `ndopify-dto`, `ndopify-server`,
  `ndopify-web-core` or `ndopify-web` change; no release.
- **Blocked by #432.** #432 rewrites `MandateOwnershipViews`' `PENDING` copy, `fragments/mandate-ownership.html` and
  their tests. Start Task 4 only once #432 is merged on `main`, and rebase on it; this plan does not touch the
  `PENDING` copy (`MISSING_ID`, `MISSING_DOCUMENT`, `MISSING_OTHER`, `WAITING`, the in-progress title).
- The French text below is the copy contract, word for word, including `&nbsp;` before `:` `?` in templates
  (` ` in Kotlin only where the constant already uses it). Code, comments, docs in English (`DOC-4`).
- Every changed message stays server-rendered, with its current alert class, `role`, icon, `data-*` hook and link
  target (`WEB-1`, `DS-2`, `DS-5`). No CSS, token, route or behaviour change (`DS-1`). A bracketed action in the
  story becomes the existing link moved onto the verb (AC-6).
- A confirmation shown before the act speaks in the future (`DS-6`): "seront supprimées", "sera fermé".
- Nothing under `src/main/html/` changes in implementation: the prototype is already done. Never delete there.
- `DRY-1`: a message duplicated between Kotlin and `src/main/assets/js/mandate-document.js` changes in both, and the
  page-script test pins the Kotlin text.
- No dead code (`YAGNI-2`): a constant or view field the new copy no longer reads is deleted, with its test.
- Tests: `kotlin.test` assertions, `mockito-kotlin`; each test that asserts an old text asserts the **full** new
  string (`assertEquals` / exact `text()`), never a substring that the old text also contains (`TDD-2`, `TDD-3`).
- Docs ship with the copy (`DOC-3`): template header comments that quote a changed message, and
  `modules/ndopify-partner-central/CLAUDE.md` lines quoting *Un mandat peut avoir 5 documents au plus.* in the
  document-add paragraph (the mandate page's own `documents__limit` line is unchanged and keeps its quote).
- Out of scope, unchanged: the mandate page's `documents__limit` sentence and `MandateDocumentRules.DOCUMENT_LIMIT`,
  the other "Ce mandat n'est pas disponible" locks (`mandate/close.html`, `mandate/visit.html`,
  `mandate/document-new.html`), `MandateDocumentViews` field hints, e-mails, Telegram, `ndopify-web`.
- `mvn verify` passes in both modules (ktlint, Kotlin tests, page-script tests, JaCoCo gate).

## Review Focus

- **The add form saying "Choisissez de nouveau les pages." twice or not at all** — after a refused post on the files
  (server refusal, BFF validation, or the >5 Mo multipart redirect) the `#pages-error` text ends with it exactly
  once; after *Ajoutez au moins une page.* or the mixed selection it is absent; the top `ADD_FAILED` alert never
  gets it. Task 2.
- **A substring assertion passing on the old text** — e.g. `contains("Signature non enregistrée")` would not, but
  `contains("Réessayez dans quelques instants")` would. Every changed assertion pins the full new string. All tasks.
- **The close recap read for each of the seven branches** — singular "sera fermé" when only this mandate closes,
  plural "seront fermés" when a counterpart closes too, and "Définitif." last. Task 4.
- **The cancel form on a SALE mandate** saying "sans bail" — it must say "sans vente"; any other deal type says
  "sans bail". Task 4.
- **A visit confirmation without a customer name** — `who()` returns "le client"; the sentence must start with a
  capital: "Le client, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client." Task 5.
- **The page script drifting from Kotlin** — `mandate-document.js`' `MIXED_SOURCES` and `mixedReplace` copies equal
  `MandateDocumentRules`; the page-script test asserts the new text. Task 2.

---

## File Structure

All paths under `modules/ndopify-partner-central/` unless noted. `K = src/main/kotlin/com/wutsi/ndopify/npc/ui`,
`T = src/main/resources/templates`, tests mirror `K` under `src/test/kotlin/...`.

- Task 1 (esignature): `modules/ndopify-esignature/src/main/resources/templates/sign.html`, `verify.html`,
  `.../esignature/ui/sign/SignController.kt`; tests `SignTemplateTest`, `SignControllerTest`, `VerifyTemplateTest`.
- Task 2 (document add/replace): `K/document/MandateDocumentController.kt`, `K/document/MandateDocumentRules.kt`,
  `T/mandate/document-new.html`, `src/main/assets/js/mandate-document.js`, `CLAUDE.md`; tests
  `MandateDocumentControllerTest`, `MandateDocumentRulesTest`, `MandateDocumentTemplateTest`,
  `src/test/js/page-scripts.test.mjs`.
- Task 3 (document reading/manage): `K/document/MandateDocumentReadingViews.kt`, `K/document/DocumentReadingView.kt`,
  `K/document/DocumentFieldLabels.kt`, `src/main/resources/messages.properties`, `T/mandate/document.html`; tests
  `MandateDocumentReadingViewsTest`, `DocumentFieldLabelsTest`, `MandateDocumentTemplateTest`.
- Task 4 (mandate): `K/mandate/MandateCloseViews.kt`, `K/mandate/MandateOwnershipViews.kt`, `T/mandate.html`,
  `T/mandate/edit.html`, `T/mandate/close.html` (sample text), `T/fragments/mandate-documents.html`,
  `T/fragments/mandate-ownership.html`; tests `MandateCloseViewsTest`, `MandateCloseTemplateTest`,
  `MandateOwnershipViewsTest`, `MandateTemplateTest`, `MandateEditTemplateTest`.
- Task 5 (visit + home): `K/visit/VisitViews.kt`, `T/visit.html`, `T/index.html`; tests `VisitViewsTest`,
  `VisitControllerTest`, `VisitTemplateTest`, `HomeTemplateTest`.
- Task 6 (listing, Telegram, KYC, phone check): `T/listing.html`, `T/listing/section.html`, `T/listing/photos.html`,
  `T/fragments/listing-publication.html`, `T/telegram.html`, `T/kyc.html`, `T/join.html`, `T/find-property.html`,
  `T/offer-property.html`; tests `ListingTemplateTest`, `ListingSectionTemplateTest`, `ListingPhotoTemplateTest`,
  `TelegramTemplateTest`, `JoinTemplateTest`, `JoinControllerTest`, `FindPropertyTemplateTest`,
  `FindPropertyControllerTest`, `OfferPropertyTemplateTest`, `OfferPropertyControllerTest`.

Each task: update the failing assertions to the new text first (red), then change the copy (green), `mvn validate`,
commit with `Refs #433`. The run command is `mvn test -Dtest=<Classes>` in the module, then the module's `mvn verify`
at the end of Task 1 and Task 6.

---

### Task 1: E-signature portal

**Files:** `modules/ndopify-esignature/src/main/resources/templates/sign.html`, `.../templates/verify.html`,
`.../kotlin/com/wutsi/ndopify/esignature/ui/sign/SignController.kt`; tests `SignTemplateTest`, `SignControllerTest`,
`VerifyTemplateTest`.

**Interfaces:** Consumes the existing `contact(senderName)` fragment ("Contactez votre agent, {name}." / fallback),
unchanged. Produces nothing for other tasks.

- [ ] **Step 1: Update the failing tests** to these exact texts:

| State (`view.blocked` / controller) | Title | Body |
|---|---|---|
| `expired` | `Délai de signature dépassé` | `Ce lien ne permet plus de le signer.` + contact line (unchanged) |
| `cancelled` | `Contrat annulé` | `Plus rien à signer. Une erreur ? ` + contact line |
| `not-required` | `Signature non requise` | `Rien à faire de votre côté.` |
| `not-yours` | `Adresse non reconnue` | `Identifiez-vous avec l'adresse qui a reçu ce lien.` |
| `verify.html` invalid (`#invalid-title`, `h2`) | `Signature non valide` | `Aucune signature Ndopify ne correspond à ce QR code : le document a été modifié, ou n'a pas été signé sur Ndopify.` |
| `SignController` no contract for the e-mail | — | `Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien.` |
| `SignController` sign conflict | — | `Signature non enregistrée. Réessayez dans quelques instants.` |

In `SignTemplateTest`, the cancelled test asserts the whole paragraph text with a named sender
(`"Plus rien à signer. Une erreur ? Contactez votre agent, Marie Ngo Biyong."`, jsoup normalises `&nbsp;` to
` `: compare with the template's actual characters). `unavailable` (*Ce contrat n'est pas disponible.*) is
unchanged.

- [ ] **Step 2: Run** `mvn test -Dtest='SignTemplateTest,SignControllerTest,VerifyTemplateTest'` — FAIL on the old texts.
- [ ] **Step 3: Change the copy** in `sign.html`, `verify.html` (one `<p>`, title without its final period) and the
  two `SignController` strings. Keep `role`, classes, icons and the logout form.
- [ ] **Step 4: Run** the tests, then `mvn verify` in `modules/ndopify-esignature` — PASS / BUILD SUCCESS.
- [ ] **Step 5: Commit** `feat(esignature): compact the sign and verify alerts` — `Refs #433`.

---

### Task 2: Document add and page replacement errors (one "Choisissez de nouveau les pages.")

**Files:** `K/document/MandateDocumentController.kt`, `K/document/MandateDocumentRules.kt`,
`T/mandate/document-new.html`, `src/main/assets/js/mandate-document.js`, `CLAUDE.md` (document-add paragraph, the
line quoting the cap notice); tests `MandateDocumentControllerTest`, `MandateDocumentRulesTest`,
`MandateDocumentTemplateTest`, `src/test/js/page-scripts.test.mjs`.

**Interfaces:**
- Produces `MandateDocumentRules.CHOOSE_AGAIN = "Choisissez de nouveau les pages."` and
  `fun MandateDocumentRules.chooseAgain(errors: Map<String, String>): Map<String, String>` — returns `errors` with
  `" $CHOOSE_AGAIN"` appended to `errors["files"]` unless it is absent, `PAGE_REQUIRED` or `MIXED_SOURCES`; other
  keys untouched. `MandateDocumentController.addPage(...)` passes its `errors` through it before
  `model.addAttribute("errors", …)` — the single place, so every re-render after a post (server refusal,
  `validateAdd`, the `too-large` redirect) gets it once. The replacement form is not affected.

- [ ] **Step 1: Write / update the failing tests.**
  - `MandateDocumentRulesTest`: `chooseAgain appends the sentence once to a files error`
    (`mapOf("files" to "Un PDF est vide ou endommagé : envoyez des photos.", "type" to "x")` →
    files `"Un PDF est vide ou endommagé : envoyez des photos. Choisissez de nouveau les pages."`, type `"x"`);
    `chooseAgain leaves the missing-page and mixed errors alone` (`PAGE_REQUIRED`, `MIXED_SOURCES` unchanged; empty
    map unchanged). Mixed-selection assertions become `"Photos ou PDF, pas les deux : choisissez de nouveau les pages."`;
    `replaceHint(PDF) == "PDF d'une page, 5 Mo au plus."`, `replaceHint(IMAGE) == "Photo JPEG, PNG ou WEBP, 5 Mo au plus."`
    (`UNKNOWN` unchanged); `mixedReplace(PDF) == "Ce document est un PDF : remplacez la page par un PDF d'une page."`,
    `mixedReplace(IMAGE) == "Ce document est en photos : remplacez la page par une photo JPEG, PNG ou WEBP."`
    (`UNKNOWN` unchanged).
  - `MandateDocumentControllerTest`, add refused by the server, the rendered `errors["files"]` (model) equals the
    short text + `" Choisissez de nouveau les pages."`:

    | Refusal | Short text |
    |---|---|
    | page cap with the PDF's pages (`ADD_TOO_MANY_PAGES`) | `Plus de 10 pages avec celles du PDF : gardez-en 10 au plus.` |
    | other file refusal (`ADD_INVALID_FILE`) | `Un fichier est illisible : choisissez une photo, ou un PDF non protégé de 10 pages au plus.` |
    | `MANDATE_DOCUMENT_PDF_ENCRYPTED` | `Un PDF est protégé : retirez le mot de passe, ou envoyez des photos.` |
    | `MANDATE_DOCUMENT_PDF_UNREADABLE` | `Un PDF est vide ou endommagé : envoyez des photos.` |
    | `MANDATE_DOCUMENT_PDF_TOO_MANY_PAGES` (not `files`) | `Un PDF dépasse 10 pages : envoyez-en un plus court, ou des photos.` |
    | `?uploadError=too-large` (GET) | `Ce fichier dépasse 5 Mo : choisissez un fichier plus léger.` |

    plus: the mixed refusal renders `MIXED_SOURCES` alone; an empty post renders `Ajoutez au moins une page.` alone;
    a 5xx renders `error == "Document non ajouté. Choisissez de nouveau ses pages, puis réessayez."` and no
    `files` error. Replacement: `REPLACE_INVALID_FILE == "Page non remplacée : choisissez une photo lisible ou un PDF d'une page non protégé."`
    (the PDF-only variant `REPLACE_INVALID_FILE_PDF` and the other `REPLACE_*` texts unchanged).
  - `MandateDocumentTemplateTest` (`document-new.html`): at the cap `[data-new-limit]` has title `5 documents au plus`
    and the paragraph `Supprimez-en un pour en ajouter un autre.` with the link (`data-back-link`, same href) on
    *Supprimez-en un*; with `limitError`, `[data-new-limit-error]` has title `Document non ajouté` and
    `Le mandat a déjà 5 documents. Supprimez-en un, puis réessayez.`, the link on *Supprimez-en un*; no
    *Voir les documents du mandat* link remains in either.
  - `page-scripts.test.mjs`: the mixed-selection message the script shows equals
    `"Photos ou PDF, pas les deux : choisissez de nouveau les pages."` and the mixed replacement texts equal Task 2's
    `mixedReplace` values.
- [ ] **Step 2: Run** `mvn test -Dtest='MandateDocument*Test'` and `npm test` (in the module) — FAIL.
- [ ] **Step 3: Implement.** Replace the controller constants with the short texts above (`ADD_FAILED` as given),
  add `CHOOSE_AGAIN` / `chooseAgain` to `MandateDocumentRules` (KDoc: why once — the chosen files are lost after a
  post; why not after the mixed selection — it says it itself, client side too), call it in `addPage`. Update
  `MIXED_SOURCES`, `replaceHint`, `mixedReplace`, the two copies in `mandate-document.js`, the two notices in
  `document-new.html` and its header comment, and the `CLAUDE.md` line quoting the add page's cap notice.
- [ ] **Step 4: Run** the same tests — PASS; `mvn validate` — BUILD SUCCESS.
- [ ] **Step 5: Commit** `feat(npc): compact the document add and replace errors, choose again said once` — `Refs #433`.

---

### Task 3: Document page — reading, expiry, problem, changed, delete

**Files:** `K/document/MandateDocumentReadingViews.kt`, `K/document/DocumentReadingView.kt`,
`K/document/DocumentFieldLabels.kt`, `src/main/resources/messages.properties`, `T/mandate/document.html`; tests
`MandateDocumentReadingViewsTest`, `DocumentFieldLabelsTest`, `MandateDocumentTemplateTest`.

**Interfaces:** `DocumentExpiryView(date: String, wayOut: String)` — `since` is **removed** (the prototype no longer
says whether the piece was already expired when read; `DOCUMENT_EXPIRED` stays filtered out of `problems`).
`ALREADY_EXPIRED` / `EXPIRED_SINCE` are deleted.

- [ ] **Step 1: Update the failing tests** to:
  - `WAITING_UPLOADED`: `Document reçu. Sa lecture démarre d'elle-même ; ses données s'afficheront ici.`
  - `WAITING_EXTRACTING`: `Lecture en cours : ses données s'afficheront ici.`
  - expiry `wayOut` on an active mandate: `Remplacez ses pages par celles d'une pièce valide, ou supprimez-la.`
    (closed / cancelled way-outs unchanged), for an expired piece with and without `DOCUMENT_EXPIRED` alike.
  - unknown problem (`document.problem.unknown` and the `PROBLEM_UNKNOWN` fallback):
    `Problème signalé : supprimez le document et ajoutez-le de nouveau.`
  - template: `[data-reading-expired]` has the title and `[data-expired-action]` only — no `[data-expired-when]`;
    the changed-version alert title `Document modifié entre-temps`, body
    `Voici son titre actuel : vérifiez-le, puis enregistrez.`; the delete confirmation
    `Ses 2 pages seront supprimées définitivement.` (one page: `Sa page sera supprimée définitivement.`), with no
    second sentence.
- [ ] **Step 2: Run** `mvn test -Dtest='MandateDocumentReadingViewsTest,DocumentFieldLabelsTest,MandateDocumentTemplateTest'` — FAIL.
- [ ] **Step 3: Implement** the constants, `messages.properties`, the view field removal, and `document.html`
  (drop the `data-expired-when` paragraph; the delete sentence's `seront`/`sera` follows the existing page-count
  expression). Update `DocumentReadingView`'s KDoc and the template header comment.
- [ ] **Step 4: Run** — PASS; `mvn validate`.
- [ ] **Step 5: Commit** `feat(npc): compact the document reading, expiry and delete messages` — `Refs #433`.

---

### Task 4: Mandate page, edit lock, close recap, documents and ownership blocks (after #432)

**Files:** `K/mandate/MandateCloseViews.kt`, `K/mandate/MandateOwnershipViews.kt`, `T/mandate.html`,
`T/mandate/edit.html`, `T/mandate/close.html` (static sample of `data-recap-note`), `T/fragments/mandate-documents.html`,
`T/fragments/mandate-ownership.html`; tests `MandateCloseViewsTest`, `MandateCloseTemplateTest`,
`MandateOwnershipViewsTest`, `MandateTemplateTest`, `MandateEditTemplateTest`.

**Interfaces:** Consumes `m.sale` (already on the mandate view, used by `mandate.html`). `MandateCloseViews.note(...)`
keeps its signature.

- [ ] **Step 1: Update the failing tests.**
  - `MandateCloseViewsTest`, one assertion per branch of `note(owner, sale, hasMatch, id)` (`id = 201`):

    | Branch | Note |
    |---|---|
    | owner, sale, match | `Le mandat n° 201 et le mandat de l'acheteur seront fermés, l'annonce marquée vendue. Définitif.` |
    | owner, sale | `Le mandat n° 201 sera fermé, l'annonce marquée vendue. Définitif.` |
    | owner, match | `Le mandat n° 201 et la recherche du client seront fermés, l'annonce retirée du marché. Définitif.` |
    | owner | `Le mandat n° 201 sera fermé, l'annonce retirée du marché. Définitif.` |
    | sale, match | `Le mandat n° 201 et le mandat du vendeur seront fermés, l'annonce marquée vendue. Définitif.` |
    | match | `Le mandat n° 201 et le mandat du bailleur seront fermés, l'annonce retirée du marché. Définitif.` |
    | none | `Le mandat n° 201 sera fermé, aucune annonce retirée du marché. Définitif.` |

  - `MandateTemplateTest`: not-accepted lock title `Mandat non accepté`, body
    `Acceptez-le depuis votre espace agent pour voir le détail et le client.` with a new link on
    *Acceptez-le depuis votre espace agent* to `@{/#mandates-title}` (the home's *Mes mandats*, as the prototype's
    `index.html#mandates-title`; the BFF lock has no link today);
    cancel form text `Le mandat s'arrêtera sans bail. Définitif.` for a RENTAL mandate and
    `Le mandat s'arrêtera sans vente. Définitif.` for a SALE one; documents unavailable and ownership unavailable
    bodies `Rechargez la page dans quelques instants.` (titles unchanged); `VERIFIED` (not overridden) keeps
    `Un propriétaire vérifié est ce qui permet de publier l'annonce.`; `VERIFIED` overridden shows only
    `Par Ndopify, après examen : l'annonce peut être publiée.` (no second hint paragraph); the location hint
    `Localité du titre inconnue : vérifiez que le titre et le mandat désignent le même bien.`
  - `MandateOwnershipViewsTest`: `OVERRIDDEN_TEXT` and `LOCATION_HINT` as above (the `PENDING` assertions are
    #432's, untouched).
  - `MandateEditTemplateTest`: approved lock `Mandat non modifiable` / `Le client l'a approuvé.`; other lock
    `Mandat indisponible` / `Vous ne modifiez que vos mandats non approuvés.`
  - `MandateCloseTemplateTest`: the rendered `data-recap-note` equals the view's note (no hard-coded old text).
- [ ] **Step 2: Run** `mvn test -Dtest='MandateClose*Test,MandateOwnershipViewsTest,MandateTemplateTest,MandateEditTemplateTest'` — FAIL.
- [ ] **Step 3: Implement.** The seven notes; `mandate.html`'s cancel paragraph via
  `th:text="${m.sale} ? '…sans vente. Définitif.' : '…sans bail. Définitif.'"`; the hint paragraph in
  `mandate-ownership.html` gets `th:unless="${section.overriddenText}"`; the other templates and their header
  comments (`mandate-ownership.html`'s overridden description). `close.html`'s static sample text becomes the
  "none" note.
- [ ] **Step 4: Run** — PASS; `mvn validate`.
- [ ] **Step 5: Commit** `feat(npc): compact the mandate locks, close recap and verification texts` — `Refs #433`.

---

### Task 5: Visit page and the home visit/mandate prompts

**Files:** `K/visit/VisitViews.kt`, `T/visit.html`, `T/index.html`; tests `VisitViewsTest`, `VisitControllerTest`,
`VisitTemplateTest`, `HomeTemplateTest`.

**Interfaces:** `VisitViews.confirmation(at, customer, tenant, formatter): String` keeps its signature.

- [ ] **Step 1: Update the failing tests** to:
  - `confirmation`: `"Sandrine Eboa, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client."`;
    without a name `"Le client, … Date, adresse et code envoyés au client."` (first letter capitalised).
    `index.html`'s fallback paragraph: `Date, adresse et code envoyés au client.`
  - `cancelledText` by the agent (not a request): `"Par vous, le <date>."`; the three other branches unchanged.
  - `noShowText` declared by the agent about the client: `"Absence enregistrée."` (the agent's own no-show text
    unchanged).
  - `visit.html`: locked-unavailable title `Visite indisponible`, body `Réessayez dans quelques instants.`
    (`not-yours` body unchanged); code locked title `Code bloqué`, body
    `5 essais échoués. Contactez le support pour débloquer la visite.` with the existing `mailto:` link on
    *Contactez le support*; the no-show line `Client absent ? Déclarez-le` (link, existing href, when `canNoShow`)
    or `Client absent ? Déclarable dès <noShowFrom>.`; far-at-start title `Démarrée à 820 m du bien`, body
    `Ndopify la vérifiera. Terminez-la normalement.`; the CANCELLED panel's last line `Prévue le <plannedAt>.`
    (EXPIRED and NO_SHOW panels keep *Visite prévue le*, as the prototype does).
  - `index.html` refuse confirmation: `Il passera à un autre agent, définitivement.`
- [ ] **Step 2: Run** `mvn test -Dtest='Visit*Test,HomeTemplateTest'` — FAIL.
- [ ] **Step 3: Implement** in `VisitViews` and the two templates (and the `visit.html` header comment quoting
  "Contacter le support Ndopify", if any).
- [ ] **Step 4: Run** — PASS; `mvn validate`.
- [ ] **Step 5: Commit** `feat(npc): compact the visit and home visit messages` — `Refs #433`.

---

### Task 6: Listing locks and publication, Telegram, KYC, phone check

**Files:** `T/listing.html`, `T/listing/section.html`, `T/listing/photos.html`, `T/fragments/listing-publication.html`,
`T/telegram.html`, `T/kyc.html`, `T/join.html` (×2), `T/find-property.html`, `T/offer-property.html`; the tests listed
under *File Structure*.

- [ ] **Step 1: Update the failing tests** to:
  - Listing locked (`listing.html`, `listing/section.html`, `listing/photos.html`): title `Annonce inaccessible`,
    body `Une annonce se crée depuis le mandat approuvé d'un propriétaire.` The unavailable state keeps
    `Annonce indisponible pour le moment` / `Réessayez dans quelques instants.`
  - `listing.html` in verification: `Envoyée le <sentAt>. Nous vérifions l'annonce, puis rédigeons son titre et sa description.`
  - `listing-publication.html` intro: `Quelques minutes. Si l'annonce n'apparaît pas, vérifiez les documents du mandat.`
    as plain text, as in the prototype; the *Voir les documents du mandat* button and the title *Publication en cours*
    are unchanged.
  - `telegram.html`: link sent `Ouvrez-le depuis votre e-mail, sur l'appareil où Telegram est installé. Valable 15 minutes.`
    (title *Lien envoyé*); connected title `Telegram connecté`, body
    `Vos notifications arrivent sur Telegram, et par e-mail si vous le déconnectez.`; disconnect confirmation body
    `Vos notifications reviendront par e-mail.`
  - `kyc.html` status: title `Documents reçus`, body `L'équipe Ndopify les analyse.`
  - phone check (join ×2, find-property, offer-property): title `Vérification du numéro impossible`, body
    `Vérifiez votre connexion, puis rechargez la page.`
- [ ] **Step 2: Run** `mvn test -Dtest='Listing*Test,TelegramTemplateTest,Join*Test,FindProperty*Test,OfferProperty*Test'` — FAIL.
- [ ] **Step 3: Implement** the template copy (and any header comment quoting it).
- [ ] **Step 4: Run** the tests, then `mvn verify` in `modules/ndopify-partner-central` — BUILD SUCCESS
  (page-script tests and the JaCoCo gate included). Grep `src/main/resources`, `src/main/kotlin`,
  `src/main/assets` for each old text of the story's *Now* columns: none left in scope.
- [ ] **Step 5: Commit** `feat(npc): compact the listing, Telegram, KYC and phone-check alerts` — `Refs #433`.
