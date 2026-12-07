# A mandate document's ID number is always masked — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A mandate document's identity number (national ID or passport) is masked to `•••• ` plus its last four non-whitespace characters everywhere it is projected or displayed, and never leaves the server in full.

**Architecture:** One small server helper, `IdentityNumberMask`, applies the rule. `MandateDocumentMapper.toFields` — the only projection of a `MandateDocumentEntity`'s extracted data — masks the identity `number` and omits it when the number is shorter than four characters. Every client, Partner Central included, receives the masked value; the stored extraction stays private and unchanged. The offer projection reuses the same mapper but its eligibility rule already excludes identity documents. The mask rule is #600's: its plan (relative, on the design branch: [`600-server-the-final-offer-pdf-s-header-answer-and-parties.md`](600-server-the-final-offer-pdf-s-header-answer-and-parties.md)) applies the same last-four-non-whitespace rule inline in `OfferPartyIdentityService`; this story adds the shared `IdentityNumberMask` and the mandate-document projection, and does not edit that open story's service.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, Maven, `kotlin.test`, `mockito-kotlin`, Jsoup template tests; `ndopify-server` endpoint tests need local MySQL (see root `CLAUDE.md`).

**Spec:** [Story #601](https://github.com/wutsi/ndopify-mono/issues/601) · [PRD-001](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) · approved prototype [`mandate-document.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandate-document.html)

## Global Constraints

- **Mask rule (AC-1, AC-4):** `•••• ` (the account mask's marker) followed by the last four characters of the number after removing every whitespace character; an identity number with fewer than four non-whitespace characters projects no `number` field at all. Never a partial number.
- **Only identity numbers:** `DocumentType.NATIONAL_ID` and `DocumentType.PASSPORT`, and only the `number` key. Reuse the server's `OwnershipDocumentTypes.IDENTITY`; a land title's `titleNumber` and every other field are untouched (AC-3).
- **One projection point:** `MandateDocumentMapper.toFields` masks; no client masks again and no template reformats the value. Partner Central's production template prints the DTO's value unchanged (AC-2).
- **No storage or DTO change:** the extraction's `T_MANDATE_DOCUMENT.data` keeps what the model read; the raw data never leaves the server; no migration, backfill, new DTO field or DTO release. The offer snapshot, content hash, page and PDF are out of scope and unchanged (AC-5).
- **Sibling alignment:** #600's plan (relative, on the design branch: [`600-server-the-final-offer-pdf-s-header-answer-and-parties.md`](600-server-the-final-offer-pdf-s-header-answer-and-parties.md)) applies the same rule in `OfferPartyIdentityService.masked` (`filterNot { it.isWhitespace() }.takeLast(4).takeIf { it.length == 4 }`). Do not diverge from it; `IdentityNumberMask` is the reusable form, and #600's service can call it once both stories land. This story does not edit #600's service (it is not on main at grooming).
- **Contract path (API-1, API-3):** the DTO type, field keys, order and confidence are unchanged; only the value of an identity `number` is narrowed. Partner Central is the only consumer of that value and it displays it unchanged, so no client is redeployed. The plan updates that consumer's test.
- **Privacy:** a full identity number never reaches a page, the page source, a log, an error, an e-mail or a Telegram message; fixtures are synthetic (`Synthetic Person`, `SYNTH-...`) (AC-6, PRIV-19).
- **Approved prototype is the baseline:** the standing prototype's identity samples are updated to the approved masked values; the page is not redesigned (AC-7, DS-5).
- **Rule IDs this change commits to:** `SOC-1`, `DRY-1`, `KISS-1`, `TDD-1`, `TDD-2`, `TDD-3`, `TDD-4`, `YAGNI-1`, `DOC-3`, `API-1`, `API-3`, `SEC-4`, `PRIV-2`, `PRIV-4`, `PRIV-13`, `PRIV-19`, `TEN-2`, `WEB-1`, `DS-5`, `BIND-1`.
- **Verification:** `mvn verify` (root; `ndopify-server` needs local MySQL) plus the focused module commands in each task.

## Review Focus

- **A projection outside `MandateDocumentMapper`.** The raw `data.toFields()` is also read by `DocumentChecks` for validation; the offer snapshot, content hash and final PDF read `OfferDocument`/`MandateDocument` DTOs. A new caller that reads the entity's data and returns it would leak the full number. Confirm the mapper is the only projection and that `DocumentChecks` stays validation-only.
- **The mask spreading to a non-identity field.** A land title's `titleNumber`, an account's `accountLast4` and every other key must stay exactly as they are; the type check must use `OwnershipDocumentTypes.IDENTITY`, not a string or a document title.
- **A short number.** The `mapNotNull` in the mapper drops a null mask; make sure it drops the `number` row rather than keeping a blank value, and that the other identity rows still render.
- **Masking twice or reformatting.** Partner Central's `DocumentFieldValues.of` must render the server's `number` as sent; only `accountLast4` has a display rule. A second mask would produce `•••• ••••`.
- **The offer's frozen content.** A non-identity document's fields feed `OfferSnapshot` and `OfferHasher.contentHash`; the mask must not touch them. A test that the offer mapper still maps a land title/pay slip unchanged protects this.
- **The stale DTO doc.** `DocumentField.value` says "as read"; the server projection now masks the identity `number`. The mapper's KDoc must state the rule, and the DTO's shape must stay unchanged; do not read "as read" as a promise that every projected value is verbatim.
- **The approved prototype drifting.** The standing prototype's CNI/passport samples must be updated to their masked last four; a full sample number left in `mandate-documents.js` would show the old page.

## File Structure

**Server — create**
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/document/IdentityNumberMask.kt` — the mask rule; no dependency on the mapper.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/document/IdentityNumberMaskTest.kt` — the rule's cases.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateDocumentMapperTest.kt` — the projection cases not covered by the HTTP fixture (short number, non-identity field).

**Server — modify**
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateDocumentMapper.kt` — mask the identity `number`, update the KDoc.
- `modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateDocumentEndpoint.sql` — the extracted identity fixture's number becomes a synthetic value of four or more characters.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateDocumentEndpointTest.kt` — assert the masked value and the full number's absence.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateDocumentEndpointTest.kt` — assert the masked identity number in the list.

**Partner Central — modify (tests and the standing prototype; no production Kotlin/template change)**
- `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt` — the identity document page renders the masked *Numéro* and no full number.
- `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/DocumentFieldValuesTest.kt` — a `number` value is rendered as sent.
- `modules/ndopify-partner-central/src/main/html/v2/assets/js/mandate-documents.js` — the CNI samples' `number` values become masked (the standing prototype follows the approved page).

---

### Task 1: Port the approved prototype and pin the Partner Central display

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/mandate-documents.js`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/DocumentFieldValuesTest.kt`

**Interfaces:**
- Consumes: the approved prototype's masked values from [`mandate-document.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandate-document.html); the DTO `DocumentField(key = "number", value = "•••• 6789")` and the existing `templates/mandate/document.html` / `MandateDocumentReadingViews` render path.
- Produces: no production API; the standing prototype's identity samples and the consumer-contract tests later tasks rely on.

- [ ] **Step 1: Update the standing prototype's identity samples to the approved masked values**

In `mandate-documents.js`, the two `NATIONAL_ID` samples' `number` entries (around the `3102` and `3301` samples) currently hold full values. Replace each with the mask of its own last four non-whitespace characters, matching the approved page's rule: `"1038472659"` → `"•••• 2659"` and `"1094738215"` → `"•••• 8215"`. Leave every other field, label and formatter unchanged; no full number remains in the sample data.

- [ ] **Step 2: Write the failing consumer test**

In `MandateDocumentTemplateTest`, add:

```kotlin
@Test
fun `document - an identity number is shown masked and never in full`() {
    doReturn(
        document.copy(
            type = DocumentType.NATIONAL_ID,
            title = "Carte nationale d'identité",
            fields = listOf(
                DocumentField("number", "•••• 6789", 0.96),
                DocumentField("firstName", "Synthetic", 0.95),
                DocumentField("lastName", "Person", 0.95),
            ),
        ),
    ).whenever(documentClient).get(MANDATE_ID, DOCUMENT_ID)

    val reading = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID")).selectFirst("[data-document-reading]")!!
    assertEquals(listOf("Numéro", "Prénom(s)", "Nom"), reading.select(".doc-data .review__term").map { it.text() })
    assertEquals(listOf("•••• 6789", "Synthetic", "Person"), reading.select(".doc-data .review__value").map { it.text() })
    assertFalse(reading.html().contains("1038472659"))
}
```

The test is a consumer contract test: it passes before the server change because the page prints the DTO's value; it goes red only if the page reformats, masks again or drops the row. The red-green for the new masking behavior is Task 2's and Task 3's server tests.

In `DocumentFieldValuesTest`, add:

```kotlin
@Test
fun `an identity number is rendered as sent`() {
    assertEquals("•••• 6789", value("number", "•••• 6789"))
}
```

`DocumentFieldValues` has no `number` branch on purpose: the server sends the masked value, and only `accountLast4` has a display rule.

- [ ] **Step 3: Run the Partner Central tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateDocumentTemplateTest,DocumentFieldValuesTest`
Expected: PASS. If `MandateDocumentTemplateTest` fails on the identity title/type, the same `DocumentType.NATIONAL_ID` fixture must be used; the page's title is the type's label and the type row is hidden when they match.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-partner-central/src/main/html/v2/assets/js/mandate-documents.js \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/DocumentFieldValuesTest.kt
git commit -m "docs(npc): mask the identity number in the document prototype" -m "Refs #601"
```

---

### Task 2: Add the identity-number mask

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/document/IdentityNumberMask.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/document/IdentityNumberMaskTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `object IdentityNumberMask { fun mask(value: String?): String? }` — `"•••• " + last four non-whitespace characters`, or `null` when the number has fewer than four non-whitespace characters.

- [ ] **Step 1: Write the failing test**

```kotlin
package com.wutsi.ndopify.mandate.server.service.document

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IdentityNumberMaskTest {
    @Test
    fun `mask - the marker and the last four characters after the whitespace`() {
        assertEquals("•••• 6789", IdentityNumberMask.mask("AA 0000 6789"))
        assertEquals("•••• 5678", IdentityNumberMask.mask("SYNTH12345678"))
        assertEquals("•••• 1234", IdentityNumberMask.mask(" 12 34 "))
    }

    @Test
    fun `mask - fewer than four characters has no mask`() {
        assertNull(IdentityNumberMask.mask("AA1"))
        assertNull(IdentityNumberMask.mask(" 12 "))
        assertNull(IdentityNumberMask.mask(""))
        assertNull(IdentityNumberMask.mask(null))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=IdentityNumberMaskTest`
Expected: FAIL — `unresolved reference: IdentityNumberMask`.

- [ ] **Step 3: Implement `IdentityNumberMask`**

Create the object in `mandate/server/service/document/` with a public `mask(value: String?): String?`. Remove every whitespace character (`filterNot { it.isWhitespace() }`); return `null` when fewer than four characters remain, else `"•••• " + compact.takeLast(4)`. KDoc: the rule, why the stored extraction keeps the read value, and why a short number returns null rather than a partial mask. The marker is the account mask's `"•••• "`; do not introduce a second symbol.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=IdentityNumberMaskTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/document/IdentityNumberMask.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/document/IdentityNumberMaskTest.kt
git commit -m "feat(server): add the identity-number mask" -m "Refs #601"
```

---

### Task 3: Mask the identity number in the document projection

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateDocumentMapper.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateDocumentMapperTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateDocumentEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateDocumentEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateDocumentEndpointTest.kt`

**Interfaces:**
- Consumes: `IdentityNumberMask.mask(value: String?): String?` from Task 2; `OwnershipDocumentTypes.IDENTITY` (`mandate/server/service/OwnershipDocumentTypes.kt`).
- Produces: `MandateDocumentMapper.toMandateDocument(entity, pages)` returns a `MandateDocument` whose identity `number` field is masked, and whose fields omit `number` when the mask is null. No signature change.

- [ ] **Step 1: Write the failing mapper test**

Create `MandateDocumentMapperTest` with a real `DocumentDataCodec(JsonHelper(JsonMapper()))` (as `OfferMapperTest` does):

```kotlin
private val codec = DocumentDataCodec(JsonHelper(JsonMapper()))
private val mapper = MandateDocumentMapper(codec)

@Test
fun `toFields - an identity number is masked and keeps its confidence`() {
    val entity = document(
        DocumentType.NATIONAL_ID,
        NationalId(detectedType = "NATIONAL_ID", number = "AA 0000 6789", firstName = "Synthetic",
            lastName = "Person", valid = true, confidence = 0.9,
            fieldConfidences = mapOf("number" to 0.9)),
    )
    val number = mapper.toMandateDocument(entity, emptyList()).fields.first { it.key == "number" }
    assertEquals("•••• 6789", number.value)
    assertEquals(0.9, number.confidence)
}

@Test
fun `toFields - a short identity number is omitted`() {
    val entity = document(
        DocumentType.NATIONAL_ID,
        NationalId(detectedType = "NATIONAL_ID", number = "AA1", firstName = "Synthetic",
            lastName = "Person", valid = true),
    )
    assertTrue(mapper.toMandateDocument(entity, emptyList()).fields.none { it.key == "number" })
}

@Test
fun `toFields - a land title's titleNumber is not masked`() {
    val entity = document(
        DocumentType.LAND_TITLE,
        LandTitle(detectedType = "LAND_TITLE", titleNumber = "TF-1", valid = true),
    )
    assertEquals("TF-1", mapper.toMandateDocument(entity, emptyList()).fields.first { it.key == "titleNumber" }.value)
}
```

The `document(type, data)` helper builds a `MandateDocumentEntity(type = type, status = EXTRACTED, data = codec.write(data), dataVersion = codec.version())`.

- [ ] **Step 2: Run the mapper test to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=MandateDocumentMapperTest`
Expected: FAIL — the identity number is still `AA 0000 6789` (or `AA1`), not masked/omitted.

- [ ] **Step 3: Implement the projection mask**

In `MandateDocumentMapper.toFields`, map each non-blank value through a private `projectedValue(type, key, value)` and drop a null result before building the DTO:

```kotlin
return data.toFields().mapNotNull { (key, value) ->
    val text = value?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
    val projected = projectedValue(entity.type, key, text) ?: return@mapNotNull null
    DocumentField(key = key, value = projected, confidence = confidences[key])
}

private fun projectedValue(type: DocumentType, key: String, value: String): String? =
    if (key == "number" && type in OwnershipDocumentTypes.IDENTITY) IdentityNumberMask.mask(value) else value
```

Do not change the field order, confidence or any other key. Update the mapper's KDoc: an identity document's `number` is projected masked; a number too short to mask is omitted; the stored `data` keeps what the model read and never leaves the server.

- [ ] **Step 4: Run the mapper test to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=MandateDocumentMapperTest`
Expected: PASS.

- [ ] **Step 5: Write the failing endpoint assertions**

In `GetMandateDocumentEndpoint.sql`, change the extracted identity fixture (`T_MANDATE_DOCUMENT` id 14) `data` from
`{"detectedType":"NATIONAL_ID","number":"AA1",...}` to a synthetic number of at least four characters, e.g.
`"number":"SYNTH12345678"`. Leave its `expiryDate`, `firstName`, `lastName` and confidences as they are.

In `GetMandateDocumentEndpointTest`, extend `get - the expiry warning and the date are mapped`:

```kotlin
assertEquals("•••• 5678", document.fields.first { it.key == "number" }.value)
```

Add:

```kotlin
@Test
fun `get - an identity number is masked and the full number never leaves the server`() {
    val body = rest.getForEntity("/v1/mandates/100/documents/14", String::class.java).body!!
    assertFalse(body.contains("SYNTH12345678"), body)
    assertTrue(body.contains("•••• 5678"), body)
}
```

In `SearchMandateDocumentEndpointTest`, add:

```kotlin
@Test
fun `search - an identity number is masked`() {
    val documents = rest.getForEntity("/v1/mandates/100/documents", SearchMandateDocumentResponse::class.java)
        .body!!.documents
    val identity = documents.first { it.id == 14L }
    assertEquals("•••• 5678", identity.fields.first { it.key == "number" }.value)
}
```

- [ ] **Step 6: Run the endpoint tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=GetMandateDocumentEndpointTest,SearchMandateDocumentEndpointTest`
Expected: FAIL — the identity value is `SYNTH12345678`, not `•••• 5678`.

- [ ] **Step 7: Run the endpoint tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=GetMandateDocumentEndpointTest,SearchMandateDocumentEndpointTest`
Expected: PASS.

- [ ] **Step 8: Verify no other projection reads the raw data**

Run:

```bash
grep -R "toFields()" modules/ndopify-server/src/main/kotlin
```

Expected: only `MandateDocumentMapper` (the masked projection) and `DocumentChecks` (validation, not a DTO). `OfferMapper.toOfferDocument` goes through `MandateDocumentMapper`; `OfferService.validateDocuments` and `OfferRules.eligible` still exclude `OwnershipDocumentTypes.IDENTITY` — `CreateOfferEndpointTest.rejects an identity document`, `OfferRulesTest.eligible keeps only extracted non-identity documents` and `OfferFormTemplateTest.the documents are the eligible ids, never an identity piece` prove it. No new caller reads `entity.data` into a response. `OfferMapperTest` (land title, pay slip) and `OfferHasherTest` prove the non-identity offer projection and content hash are unchanged.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateDocumentMapper.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateDocumentMapperTest.kt \
  modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateDocumentEndpoint.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateDocumentEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateDocumentEndpointTest.kt
git commit -m "feat(server): mask an identity document's number in the projection" -m "Refs #601"
```

---

## Final verification

- [ ] Run the focused server suite (needs local MySQL):

```bash
cd modules/ndopify-server && mvn test \
  -Dtest=IdentityNumberMaskTest,MandateDocumentMapperTest,GetMandateDocumentEndpointTest,SearchMandateDocumentEndpointTest,OfferMapperTest,OfferHasherTest,CreateOfferEndpointTest
```

Expected: PASS; no full identity number in the endpoint JSON, the offer's non-identity document figures and content hash are unchanged, and an identity document is still refused as an offer document.

- [ ] Run the focused Partner Central suite:

```bash
cd modules/ndopify-partner-central && mvn test \
  -Dtest=MandateDocumentTemplateTest,DocumentFieldValuesTest,OfferRulesTest,OfferFormTemplateTest
```

Expected: PASS; the identity page shows `•••• 6789` and no full number, and the offer form still excludes identity documents.

- [ ] Run the repository verification (root, with local MySQL):

```bash
mvn verify
```

Expected: ktlint, every module's tests and the JaCoCo gate pass. No production change was made in `ndopify-partner-central` beyond the standing prototype; no migration, DTO or `ndopify-web-core` change exists.

## Done when

- A national ID or passport projects `number` as `•••• ` plus its last four non-whitespace characters on both document endpoints and on the Partner Central page; a shorter number projects no `number` field.
- Every other document type and every other field is unchanged; the offer's identity-document exclusion and content hash are unchanged.
- The standing prototype's identity samples are masked; the approved prototype's page is the baseline, not redesigned.
- `mvn verify` passes, and no full identity number appears in a page, a response, a log or an error.
