# Check image bytes and pixels, and no local storage route on S3 — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every picture that enters `ndopify-server` is typed by its bytes, refused when its header declares more pixels
than `ndopify.image.max-pixels` (40 000 000 by default), and the local-file storage servlet — and its public
`/storage/**` route — exist only where the local storage is the default.

**Architecture:** The rule already exists twice in `platform/image`: `ImagePreviewService` reads a page's dimensions
from its header and refuses over 40 MP before decoding, and `DirectUploadService.check` types a multipart file from its
bytes. This plan lifts both into one component, `ImagePixelLimit` (header read, configured cap), wires it into
`DirectUploadService.check` / `verify` so every multipart upload and every direct-upload attach gets it, makes
`KycService` / `PartyService` / `ListingImageService` store the sniffed type instead of the client's claim, and turns
`ListingVerifierImage`'s full `ImageIO.read` into a header read whose over-cap verdict is `REJECTED` (a verdict, not an
exception). The local servlet is registered under `@ConditionalOnProperty`, and a small `PublicRoutes` bean keeps
`/storage/**` tenant-independent while making it token-free only when that servlet exists.

**Tech Stack:** Kotlin, Spring Boot (Spring Security, `ServletRegistrationBean`, `@ConditionalOnProperty`, `@Value`),
javax.imageio with the JDK readers plus TwelveMonkeys (`imageio-jpeg`, `imageio-webp`), Tika, JUnit 5 / `kotlin.test` /
`mockito-kotlin`, `TestRestTemplate` + MockMvc, Maven with ktlint and JaCoCo.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/361 — the enriched story is the design (*Why*, *Where*,
*Scope*, *Acceptance criteria*, *Assumptions*, *Out of scope*). `DirectUploadService` (#127, #205),
`ImagePreviewService`'s pixel cap and `ImageResizer` are merged on `main`; #351 is the epic.

## Global Constraints

- **`ndopify-server` only.** No `ndopify-dto` nor `ndopify-web-core` change or release, no Partner Central / web /
  e-signature change, no Flyway migration, no entity field, no new `ErrorCode`.
- **Accepted types:** exactly `image/jpeg`, `image/png`, `image/webp` (`DirectUploadService.IMAGE_MIME_TYPES`). HEIC
  and AVIF stay out.
- **The cap:** `ndopify.image.max-pixels: 40000000` in `src/main/resources/application.yml` (the `ndopify.image`
  block, 40 MP = `ImagePreviewService.MAX_PIXELS` and `ImageResizer.ResizeOptions.maxSourcePixels`). The `@Value` has
  no inline default.
- **The detected type is what is stored** — `KycImageEntity.mimeType`, `ListingImageEntity.mimeType`, the storage
  call's content type and the path's extension all come from the sniffed type, never from `file.contentType` and
  never from `file.originalFilename`.
- **Errors, in this order**, for a multipart file: over `MAX_BYTES` (5 MB) → bytes not JPEG/PNG/WEBP → over the pixel
  cap, all 400 `HTTP_INVALID_PARAMETER` with the `file` parameter. For a direct upload (`verify`): path outside the
  prefix → no object → over 5 MB → bytes not JPEG/PNG/WEBP or extension mismatch → over the pixel cap, all 400
  `HTTP_INVALID_PARAMETER` with the `path` parameter; the object is deleted on the last two.
- **An over-cap image already stored is `REJECTED`** by the verifier, with `errorMessage` left `null` (Partner
  Central's photos page already prints *Refusée* for that); `ListingVerifierImage.verify(listing)` never throws for it
  and the other images of the listing are still verified.
- **Local storage:** the `StorageServletLocal` registration and the token-free `/storage/**` route both follow
  `ndopify.storage.default-type=local`; `/storage/**` is always tenant-independent (the tenant filter never resolves a
  tenant for it). On `s3` the route answers 401 `AUTH_UNAUTHORIZED` and no local file is ever served.
- Assertions use `kotlin.test`; mocks use `com.nhaarman.mockitokotlin2`. `mvn validate` (ktlint) and the JaCoCo gate
  must pass; the endpoint and context tests need a local MySQL.
- Code, comments, logs and docs are in English; this story adds no user-facing (French) text.

## Review Focus

1. **A valid image whose header declares an absurd size** — `1 × 1` pixels of data, `IHDR` claiming 100 000 × 100 000 —
   must be refused from the header, with no decode and no `OutOfMemoryError`. Pinned in Task 1
   (`check - over the pixel cap`, `verify - over the pixel cap`), Task 2 (`an over-cap photo is refused`, one per
   endpoint) and Task 3 (`over the pixel cap - rejected before the model reads it`).
2. **A client `Content-Type` that lies must not win** — a PNG posted as `image/gif` is stored as `image/png` in its
   row, its path and the storage call. Pinned in Task 2 (`the detected type wins over the client's`).
3. **The happy paths still pass** — a real 1×1 or 320×200 JPEG/PNG under the cap is accepted on all three endpoints,
   and a real WEBP still is (`passport.webp` fixture). Pinned by the existing 200 tests, whose junk `byteArrayOf(1, 2,
   3)` fixtures this plan replaces with real images.
4. **The direct-upload path keeps its verdicts** — a path outside the prefix, a missing object, an object over 5 MB, a
   type/extension mismatch: same codes, and the rejected object is still deleted. Pinned by the existing
   `DirectUploadServiceTest` cases (only their `readPrefix` stubs change).
5. **One bad image cannot stop a run** — an over-cap image is `REJECTED` while the listing's next image is verified
   and the listing gets its usual `LISTING_NOT_ENOUGH_IMAGES` verdict; nothing is thrown out of the verifier. Pinned in
   Task 3 (`over the pixel cap - the other images are still verified`).

---

### Task 1: `ImagePixelLimit`, and the gate every multipart upload and attach goes through

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/image/ImagePixelLimit.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/storage/upload/DirectUploadService.kt`
  (constructor `:23-26`, companion `:27-32`, `verify` `:61-87`, `check` `:101-114`)
- Modify: `modules/ndopify-server/src/main/resources/application.yml:247-251` (the `image` block)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/image/Images.kt` (test fixtures)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/image/ImagePixelLimitTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/storage/upload/DirectUploadServiceTest.kt`
  (constructor `:32`, `readPrefix` stubs `:83`, `:128`, `:138`, new over-cap cases)
- Modify: `modules/ndopify-server/CLAUDE.md` (`platform/storage` bullet `:898-904`, `platform/image` bullet `:905-916`)

**Interfaces:**
- Produces, in `com.wutsi.ndopify.platform.image`:

  ```kotlin
  @Component
  class ImagePixelLimit(@param:Value("\${ndopify.image.max-pixels}") val maxPixels: Long) {
      fun dimensions(bytes: ByteArray): Pair<Int, Int>?   // header only; null when no reader or an unreadable header
      fun dimensions(file: File): Pair<Int, Int>?
      fun isWithinLimit(bytes: ByteArray): Boolean        // true when the header can't be read (the type check owns those bytes)
  }
  ```

- Produces, in `com.wutsi.ndopify.platform.storage.upload`: `DirectUploadService(storageProvider, pixelLimit, ttl)` —
  `check(file: MultipartFile): String` and `verify(path: String, prefix: String): String` now also refuse over
  `pixelLimit.maxPixels`; `PREFIX_BYTES` disappears (the object is read once, up to `MAX_BYTES`).
- Consumes: `StorageService.readPrefix(path, maxBytes)`, `Tika.detect`, `MimeUtils.getExtensionFromMimeType`.

- [ ] **Step 1: Write the failing `ImagePixelLimit` tests**

Create `Images.kt` next to the tests that need real bytes (Tasks 2 and 3 reuse it):

```kotlin
package com.wutsi.ndopify.platform.image

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Real image bytes for the upload tests: a tiny image whose *data* is small but whose header says what the test needs. */
object Images {
    fun png(width: Int, height: Int): ByteArray = encode("png", width, height)

    fun jpeg(width: Int, height: Int): ByteArray = encode("jpeg", width, height)

    /**
     * A 1x1 PNG whose IHDR declares [width] x [height]: a few bytes on the wire, an image the pixel cap must refuse
     * without allocating [width] x [height] pixels. Tika still types it `image/png` (magic bytes) and ImageIO still
     * reads its dimensions from the header.
     */
    fun headerOnlyPng(width: Int, height: Int): ByteArray {
        val bytes = png(1, 1)
        fun put(offset: Int, value: Int) {
            bytes[offset] = (value ushr 24).toByte()
            bytes[offset + 1] = (value ushr 16).toByte()
            bytes[offset + 2] = (value ushr 8).toByte()
            bytes[offset + 3] = value.toByte()
        }
        put(16, width) // IHDR width: 8 magic bytes, 4 chunk length, 4 chunk type
        put(20, height)
        return bytes
    }

    private fun encode(format: String, width: Int, height: Int): ByteArray {
        val out = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out)
        return out.toByteArray()
    }
}
```

`ImagePixelLimitTest` (plain unit test, no Spring):

```kotlin
class ImagePixelLimitTest {
    private val limit = ImagePixelLimit(300_000)

    @Test
    fun `dimensions come from the header`() {
        assertEquals(Pair(640, 480), limit.dimensions(Images.png(640, 480)))
        assertEquals(Pair(320, 200), limit.dimensions(Images.jpeg(320, 200)))
    }

    @Test
    fun `the bytes need not carry the pixels`() {
        assertEquals(Pair(100_000, 100_000), limit.dimensions(Images.headerOnlyPng(100_000, 100_000)))
    }

    @Test
    fun `bytes that are not an image have no dimensions`() {
        assertNull(limit.dimensions("not an image".toByteArray()))
    }

    @Test
    fun `within the limit`() {
        assertTrue(limit.isWithinLimit(Images.png(320, 200)))      // 64 000 px
    }

    @Test
    fun `over the limit`() {
        assertFalse(limit.isWithinLimit(Images.png(640, 480)))     // 307 200 px
        assertFalse(limit.isWithinLimit(Images.headerOnlyPng(100_000, 100_000)))
    }

    @Test
    fun `bytes without a header are left to the type check`() {
        assertTrue(limit.isWithinLimit("not an image".toByteArray()))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=ImagePixelLimitTest`
Expected: FAIL — `ImagePixelLimit` doesn't exist (compilation error).

- [ ] **Step 3: Implement `ImagePixelLimit`**

```kotlin
package com.wutsi.ndopify.platform.image

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import javax.imageio.ImageInputStream

/**
 * The pixel budget of an image, read from its header: a few KB declaring 100 000 x 100 000 px is refused before any
 * of its pixels is decoded, so an upload can't turn into hundreds of MB of heap.
 */
@Component
class ImagePixelLimit(
    @param:Value("\${ndopify.image.max-pixels}") val maxPixels: Long,
) {
    companion object {
        /** The dimensions live in the header: the bytes are never fully decoded here. */
        private fun dimensions(stream: ImageInputStream?): Pair<Int, Int>? = stream.use { input ->
            ...
        }
    }
    ...
}
```

`dimensions(ImageInputStream)` opens the first reader (`ImageIO.getImageReaders`), sets `reader.input`, returns
`Pair(reader.getWidth(0), reader.getHeight(0))`, returns `null` when there is no reader or `getWidth`/`getHeight`
throws, and always `reader.dispose()`s in a `finally`. `dimensions(bytes)` and `dimensions(file)` wrap it with
`ImageIO.createImageInputStream(ByteArrayInputStream(bytes))` / `ImageIO.createImageInputStream(file)` (null-safe:
`ImageIO.createImageInputStream(...)?.let { ... }`).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=ImagePixelLimitTest`
Expected: PASS (6 tests).

- [ ] **Step 5: Write the failing `DirectUploadService` tests**

Change the constructor (`:32`) to
`DirectUploadService(StorageServiceProvider(StorageType.S3, storage, storage), ImagePixelLimit(300_000), 600)`, and
change the three `readPrefix(path, 4096)` stubs (`:83`, `:128`, `:138`) to
`readPrefix(path, DirectUploadService.MAX_BYTES.toInt())` — the object is now read once, up to the size cap. Then add:

```kotlin
    @Test
    fun `check - over the pixel cap`() {
        val file = MockMultipartFile("page.png", "page.png", "image/png", Images.headerOnlyPng(100_000, 100_000))

        val exception = assertFailsWith<BadRequestException> { service.check(file) }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
        assertEquals("file", exception.error.parameter?.name)
        assertTrue(exception.error.message!!.contains("300000"), exception.error.message)
    }

    @Test
    fun `verify - over the pixel cap`() {
        val path = "listings/101/images/0f8fad5b-d9cb-469f-a165-70867728950e.png"
        doReturn(StoredObject("image/png", 71)).whenever(storage).metadata(path)
        doReturn(Images.headerOnlyPng(100_000, 100_000))
            .whenever(storage).readPrefix(path, DirectUploadService.MAX_BYTES.toInt())

        val exception = assertFailsWith<BadRequestException> { service.verify(path, "listings/101/images") }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
        assertEquals("path", exception.error.parameter?.name)
        verify(storage).delete(path)
    }
```

- [ ] **Step 6: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=DirectUploadServiceTest`
Expected: FAIL — the constructor takes two arguments, and the two over-cap cases find no refusal (the file is
accepted / the object is not deleted).

- [ ] **Step 7: Wire the cap into `DirectUploadService`**

- Constructor: insert `private val pixelLimit: ImagePixelLimit` between `storageProvider` and `ttl`.
- `check(file)`: keep the size check, then read `val bytes = file.bytes` once, `TIKA.detect(bytes)` for the type, then
  `if (!pixelLimit.isWithinLimit(bytes)) throw invalidFile(file, "The image is larger than ${pixelLimit.maxPixels}
  pixels.")` before returning the type.
- `verify(path, prefix)`: replace `TIKA.detect(storage.readPrefix(path, PREFIX_BYTES))` with
  `val bytes = storage.readPrefix(path, MAX_BYTES.toInt())` + `TIKA.detect(bytes)`; after the type/extension check add
  `if (!pixelLimit.isWithinLimit(bytes)) { storage.delete(path); throw invalid(path, "The image at $path is larger than
  ${pixelLimit.maxPixels} pixels.") }`.
- Delete `PREFIX_BYTES`; extend both KDoc blocks with the pixel-cap error and the order (size → type → pixels).

- [ ] **Step 8: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=DirectUploadServiceTest`
Expected: PASS, every existing case included (`verify - path outside the prefix`, `verify - traversal`,
`verify - too large`, `verify - bytes are not an image`, `verify - extension does not match the bytes`,
`check - too large`, `check - not an image`).

- [ ] **Step 9: Add the property and its documentation**

`application.yml`, in the `ndopify.image` block (after `image-kit`):

```yaml
        max-pixels: 40000000               # 40 MP: an image over it is refused from its header, before any decode
```

In `modules/ndopify-server/CLAUDE.md`: the `platform/storage` bullet gains that `verify` also refuses over
`ndopify.image.max-pixels` and deletes the object, and reads the object once (up to 5 MB) to reach the header; the
`platform/image` bullet gains `ImagePixelLimit` (header dimensions, `ndopify.image.max-pixels`, 40 MP, the same budget
as `ImagePreviewService.MAX_PIXELS` and `ImageResizer`).

- [ ] **Step 10: Run the module's validation and commit**

```bash
cd modules/ndopify-server && mvn validate
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/image/ImagePixelLimit.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/storage/upload/DirectUploadService.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/image \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/storage/upload/DirectUploadServiceTest.kt \
  modules/ndopify-server/CLAUDE.md
git commit -m "feat(server): refuse an image over the pixel cap from its header"
```

---

### Task 2: The three picture uploads type the bytes and store the detected type

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt`
  (`upload` `:144-195`, delete `ensureImage` `:641-651`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/PartyService.kt`
  (`uploadPhoto` `:127-157`, companion `:38-41`, delete `ensurePhoto` `:209-224`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingImageService.kt`
  (`upload` `:87-115`, companion `:37-38`, delete `ensureImage` `:160-175`)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/UploadKycImageEndpointTest.kt`
  (the seven stored/attempted cases, `invalid mime type` `:305-318`)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/UpdatePartyPhotoEndpointTest.kt`
  (`photo` `:70-86`, `not an image` `:87-100`)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/UploadListingImageEndpointTest.kt`
  (`webp` `:104-116`, its own `png` helper `:55-59`)
- Modify: `modules/ndopify-server/CLAUDE.md` (the **party** KYC upload sentence `:141-145`, the **party** profile-photo
  paragraph `:133-139`, the **listing** photos paragraph `:557-566`)

**Interfaces:**
- Consumes: `DirectUploadService.check(file): String` and the pixel cap from Task 1.
- Produces: the three `upload` methods store `directUpload.check(file)`'s answer as the content type, the extension and
  the row's `mimeType`; their 400s are `DirectUploadService.check`'s (`HTTP_INVALID_PARAMETER` on `file`), and the KYC
  upload no longer raises `KYC_IMAGE_INVALID_MIME_TYPE`.

- [ ] **Step 1: Replace the junk-byte fixtures and add the failing tests**

The seven cases of `UploadKycImageEndpointTest` that post a picture the server must store or attempt to store —
`upload new image`, `re-upload replaces existing image`, `re-upload with the same extension never overwrites the row's
object`, `case submitted during a re-upload keeps its photo`, `re-upload replaces a direct upload and deletes its
object`, `re-upload of a row with no storage type deletes its object from the default storage` and `case submitted
during the store` — post `byteArrayOf(1, 2, 3)` as `image/jpeg` / `image/png`. Replace each with `Images.jpeg(1, 1)` /
`Images.png(1, 1)` (import `com.wutsi.ndopify.platform.image.Images`), keeping their `MediaType` and their
`assertNewPath(image.path, "jpg" | "png")` expectations — the detected type must still be the one their filename
claims. In `UpdatePartyPhotoEndpointTest.photo`, post `Images.jpeg(1, 1)`. In `UploadListingImageEndpointTest`, replace
its private `png(320, 200)` helper with `Images.png(320, 200)`.

Then add, to each of the three classes:

```kotlin
    @Test
    fun `the detected type wins over the client's`() {
        val response = rest.postForEntity(
            "/v1/parties/100/photo",   // "/v1/listings/101/images/upload", KYC: url("kyc-case-100", KycImageType.FRONT)
            request("me.gif", MediaType.IMAGE_GIF, Images.png(1, 1)),
            Void::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        // party:   verify(storage).store(matches("\\.png$"), any(), eq("image/png"))
        // listing: assertEquals("image/png", dao.findByListingIdOrderById(101L).single().mimeType)
        // KYC:     assertEquals("image/png", image.mimeType); assertNewPath(image.path, "png")
    }

    @Test
    fun `an over-cap photo is refused`() {
        val response = rest.postForEntity(
            "/v1/parties/100/photo",   // same three URLs as above
            request("me.png", MediaType.IMAGE_PNG, Images.headerOnlyPng(100_000, 100_000)),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("file", response.body?.error?.parameter?.name)
        verify(storage, never()).store(any(), any(), any())
    }
```

and change `UploadKycImageEndpointTest.invalid mime type` to expect `HTTP_INVALID_PARAMETER` (its file stays
`front.txt`, `text/plain`, `byteArrayOf(1, 2, 3)`), renaming it `not an image`.

`UploadListingImageEndpointTest.webp` posts `garden.webp` with `byteArrayOf(1, 2, 3)`: rename it
`webp - bytes are not a webp` and expect 400 `HTTP_INVALID_PARAMETER`; add `a real webp is accepted`, posting
`javaClass.getResourceAsStream("/files/identity/cm/passport.webp")!!.readBytes()` as `image/webp` and asserting the
row's `mimeType == "image/webp"` and a `.webp` path.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='UploadKycImageEndpointTest+UpdatePartyPhotoEndpointTest+UploadListingImageEndpointTest'`
Expected: FAIL — `the detected type wins over the client's` gets a 400 (Tika reads `image/png`, the old code compares
the client's `image/gif`), `an over-cap photo is refused` is accepted, `a real webp is accepted` passes only because
the old code trusts the client's type, and the renamed KYC case still answers `KYC_IMAGE_INVALID_MIME_TYPE`.

- [ ] **Step 3: Use `DirectUploadService.check` in the three services**

- `KycService.upload`: replace `ensureImage(file)` and `val mimeType = file.contentType` with
  `val mimeType = directUpload.check(file)`; keep `MimeUtils.getExtensionFromMimeType(mimeType)` and
  `storage.store(path, file.inputStream, mimeType)`. Delete `ensureImage` and the now-unused
  `ErrorCode.KYC_IMAGE_INVALID_MIME_TYPE` import if nothing else in the file uses it. KDoc: replace the
  `400 KYC_IMAGE_INVALID_MIME_TYPE` clause with the upload's 400s — `400 HTTP_INVALID_PARAMETER` (`file`: over 5 MB,
  bytes that aren't JPEG/PNG/WEBP, over `ndopify.image.max-pixels`).
- `PartyService.uploadPhoto`: replace `ensurePhoto(file)` with `directUpload.check(file)`; delete `ensurePhoto` and
  `PHOTO_MIME_TYPES`. KDoc: the last error is now `400 HTTP_INVALID_PARAMETER` (`file`), with the same three reasons.
- `ListingImageService.upload`: replace `ensureImage(file)` with `directUpload.check(file)`; delete `ensureImage` and
  `IMAGE_MIME_TYPES`. KDoc: same wording. (`MimeUtils` stays: the extension still comes from the detected type.)
  Note the empty-file case: `check` answers it as a type failure (`application/octet-stream` is not in the list), which
  is the same 400 the old `file.isEmpty` guard gave.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='UploadKycImageEndpointTest+UpdatePartyPhotoEndpointTest+UploadListingImageEndpointTest+AttachKycImageEndpointTest+AttachPartyPhotoEndpointTest+AttachListingImageEndpointTest+UploadMandateDocumentEndpointTest'`
Expected: PASS. `Attach…EndpointTest` are the regression guard for the direct-upload path; `UploadMandateDocumentEndpointTest`
pins that mandate documents still accept a PDF and an image through the same `check`.

- [ ] **Step 5: Update the module documentation and commit**

`modules/ndopify-server/CLAUDE.md`: the KYC paragraph (`:141-145`) now lists `400 HTTP_INVALID_PARAMETER` (`file`) as
the upload's last error and notes the stored type is the sniffed one; the party profile-photo paragraph (`:133-139`)
and the listing photos paragraph (`:557-566`) say the same for their multipart upload, and that the type, the
extension and the row's `mimeType` come from the bytes.

```bash
cd modules/ndopify-server && mvn validate
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingImageService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/UploadListingImageEndpointTest.kt \
  modules/ndopify-server/CLAUDE.md
git commit -m "feat(server): type an uploaded picture by its bytes"
```

---

### Task 3: The listing verifier reads the header and rejects an over-cap image

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/verifier/ListingVerifierImage.kt`
  (constructor `:36-44`, `verify(listing, image)` `:77-111`, `getDimensions` `:130-139`)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/verifier/ListingVerifierImageTest.kt`
  (constructor `:56`, `serve` fixtures `:74-78`, new cases)
- Modify: `modules/ndopify-server/CLAUDE.md` (**listing** *Send* paragraph, `:570-580`)

**Interfaces:**
- Consumes: `ImagePixelLimit.dimensions(file): Pair<Int, Int>?` and `.maxPixels` (Task 1).
- Produces: `ListingVerifierImage(extractor, dao, tx, clock, imageService, pixelLimit, minImages)`; an image over
  `maxPixels` is saved `REJECTED` with `errorMessage = null`, the extractor is never called for it, and the loop goes
  on with the listing's other images.

- [ ] **Step 1: Write the failing tests**

In `ListingVerifierImageTest`: construct the verifier with `ImagePixelLimit(500_000)` before `2`
(`ListingVerifierImage(extractor, dao, tx, clock, imageService, ImagePixelLimit(500_000), 2)`), and serve two more
paths in `setUp`: `serve("/huge.png", "image/png", Images.headerOnlyPng(100_000, 100_000))` and
`serve("/too-wide.png", "image/png", Images.png(1000, 600))` (600 000 px, over the 500 000 px cap; the existing
`/image.png` is 640 × 480 = 307 200 px and stays under it). Add:

```kotlin
    @Test
    fun `over the pixel cap - rejected before the model reads it`() {
        mockImages(pending = listOf(image(11, path = "/huge.png")), verified = emptyList())

        val result = verifier.verify(listing)

        assertEquals(false, result.success)
        assertEquals(ErrorCode.LISTING_NOT_ENOUGH_IMAGES, result.errorCode)
        val image = argumentCaptor<ListingImageEntity>()
        verify(dao).save(image.capture())
        assertEquals(ImageStatus.REJECTED, image.firstValue.status)
        assertNull(image.firstValue.errorMessage)
        assertNull(image.firstValue.width)
        assertEquals(Date(NOW), image.firstValue.modifiedAt)
        verify(extractor, never()).extract(any(), any())
    }

    @Test
    fun `over the pixel cap - the other images are still verified`() {
        mockImages(pending = listOf(image(11, path = "/too-wide.png"), image(12)), verified = emptyList())
        doReturn(ListingImageInfo(valid = true, quality = 4)).whenever(extractor).extract(any(), any())

        verifier.verify(listing)

        val saved = argumentCaptor<ListingImageEntity>()
        verify(dao, times(2)).save(saved.capture())
        assertEquals(ImageStatus.REJECTED, saved.allValues.single { it.id == 11L }.status)
        assertEquals(ImageStatus.VERIFIED, saved.allValues.single { it.id == 12L }.status)
        verify(extractor, times(1)).extract(any(), any())
    }
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=ListingVerifierImageTest`
Expected: FAIL — the constructor has no `pixelLimit` argument, and `/huge.png` is decoded and handed to the mocked
extractor instead of being rejected.

- [ ] **Step 3: Implement it**

- Add `private val pixelLimit: ImagePixelLimit` after `imageService` in the constructor and import
  `com.wutsi.ndopify.platform.image.ImagePixelLimit`.
- In `verify(listing, image)`, right after the download and before `extractFile`, read
  `val dimension = pixelLimit.dimensions(original)`; when it is non-null and
  `dimension.first.toLong() * dimension.second > pixelLimit.maxPixels`, log a WARN naming the listing, the image id
  and the declared size (no URL beyond the existing line), save `image.copy(status = ImageStatus.REJECTED,
  modifiedAt = Date(clock.millis()))` through `tx.execute`, and `return` — leaving `errorMessage` null so the photos
  page keeps its *Refusée*.
- Replace `getDimensions(file)`'s `ImageIO.read` body with `pixelLimit.dimensions(file) ?: return Pair(null, null)`;
  drop the `ImageIO` / `IOException` imports if they become unused. Extend the class KDoc: the dimensions come from the
  header, an image over `ndopify.image.max-pixels` is `REJECTED` without being decoded, and that verdict never throws.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=ListingVerifierImageTest`
Expected: PASS, including `valid image` (640 × 480 under the cap, `width`/`height` still recorded),
`image format without dimensions` (junk WEBP bytes → no dimensions, as before) and
`verify every pending image`.

- [ ] **Step 5: Update the module documentation and commit**

`modules/ndopify-server/CLAUDE.md`, **listing** *Send* paragraph: the verifier reads each image's dimensions from its
header, rejects an image over `ndopify.image.max-pixels` as `REJECTED` (no message, not a failure of the run) and only
then sends it to the vision model.

```bash
cd modules/ndopify-server && mvn validate
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/verifier \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/verifier \
  modules/ndopify-server/CLAUDE.md
git commit -m "feat(listing): reject an over-cap image before the verifier decodes it"
```

---

### Task 4: The local storage servlet and its route exist only with the local storage

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicRoutes.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/PublicEndpoints.kt`
  (`/storage/**` leaves `GLOBAL` `:30`, `isGlobal` `:51`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet/TenantContextFilter.kt`
  (constructor `:29-33`, `shouldNotFilter` `:37`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/SecurityConfiguration.kt`
  (constructor `:26-29`, `requestMatchers` `:40-45`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/TenantConfiguration.kt`
  (`tenantContextFilter` `:29-33`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/StorageConfiguration.kt`
  (`storageServlet` `:39-42`)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/PublicRoutesTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet/TenantContextFilterTest.kt`
  (filter construction `:48`, the not-filtered paths `:236-253`)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/StorageServletLocalRouteTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/StorageServletDisabledOnS3Test.kt`
- Modify: `modules/ndopify-server/CLAUDE.md` (**Authentication** bullet `:975-985`, `platform/storage` bullet)

**Interfaces:**
- Produces:

  ```kotlin
  @Component
  class PublicRoutes(
      @param:Value("\${ndopify.storage.default-type}") storageType: String,
      @param:Value("\${ndopify.storage.local.servlet-path}") servletPath: String,
  ) {
      /** Open without a token: `PublicEndpoints.GLOBAL`, plus the local storage route when its servlet exists. */
      val open: List<RequestMatcher>
      /** Needs no tenant: `PublicEndpoints.GLOBAL`, plus the local storage route (a file, never a tenant's data). */
      val tenantIndependent: List<RequestMatcher>
  }
  ```

  and `TenantContextFilter(accessTokenService, tenantService, exceptionResolver, routes: PublicRoutes)`,
  `SecurityConfiguration(accessTokenService, exceptionResolver, routes: PublicRoutes)`.
- The `StorageConfiguration.storageServlet()` bean keeps its name and type, under
  `@ConditionalOnProperty(name = ["ndopify.storage.default-type"], havingValue = "local")`.

- [ ] **Step 1: Write the failing `PublicRoutes` test**

```kotlin
class PublicRoutesTest {
    private val storage = "/storage/listings/101/images/a.png"

    @Test
    fun `local storage - the route is public and tenant-independent`() {
        val routes = PublicRoutes("local", "/storage")

        assertTrue(routes.open.any { it.matches(MockHttpServletRequest("GET", storage)) })
        assertTrue(routes.tenantIndependent.any { it.matches(MockHttpServletRequest("GET", storage)) })
        assertTrue(routes.open.any { it.matches(MockHttpServletRequest("GET", "/v1/tenants")) })
    }

    @Test
    fun `s3 - the route is not public but needs no tenant`() {
        val routes = PublicRoutes("s3", "/storage")

        assertFalse(routes.open.any { it.matches(MockHttpServletRequest("GET", storage)) })
        assertTrue(routes.tenantIndependent.any { it.matches(MockHttpServletRequest("GET", storage)) })
    }

    @Test
    fun `s3 - a look-alike path is neither`() {
        val routes = PublicRoutes("s3", "/storage")
        val request = MockHttpServletRequest("GET", "/storagefoo/a.png")

        assertFalse(routes.open.any { it.matches(request) })
        assertFalse(routes.tenantIndependent.any { it.matches(request) })
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=PublicRoutesTest`
Expected: FAIL — `PublicRoutes` doesn't exist.

- [ ] **Step 3: Implement `PublicRoutes` and thread it through the two filters**

Write `PublicRoutes` as in the Interfaces block: `PathPatternRequestMatcher.withDefaults()`, one matcher for
`"$servletPath/**"`, `open = PublicEndpoints.GLOBAL + if (storageType.equals("local", true)) listOf(storage) else
emptyList()`, `tenantIndependent = PublicEndpoints.GLOBAL + storage`. Its KDoc says why the route is always
tenant-independent and only sometimes token-free, and names `StorageConfiguration` as the other half of the condition.

Then: remove `"/storage/**"` from `PublicEndpoints.GLOBAL` (its comment with it) and delete `isGlobal`;
`TenantContextFilter.shouldNotFilter` becomes `routes.tenantIndependent.any { it.matches(request) }`;
`SecurityConfiguration` takes `routes` and calls `.requestMatchers(*routes.open.toTypedArray()).permitAll()`;
`TenantConfiguration` passes the bean into the filter.

- [ ] **Step 4: Make the servlet bean conditional**

`StorageConfiguration.storageServlet()` gains

```kotlin
    @ConditionalOnProperty(name = ["ndopify.storage.default-type"], havingValue = "local")
```

(import `org.springframework.boot.autoconfigure.condition.ConditionalOnProperty`). Its KDoc says the servlet, and so
the token-free route `PublicRoutes` adds with it, exists only where the local storage is the default: on S3 nothing
under `ndopify.storage.local.directory` is reachable.

- [ ] **Step 5: Write the failing route tests**

`StorageServletLocalRouteTest` — the `qa` profile's default storage is `local`:

```kotlin
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("qa")
class StorageServletLocalRouteTest {
    @Autowired
    private lateinit var rest: TestRestTemplate

    @Value("\${ndopify.storage.local.directory}")
    private lateinit var directory: String

    @Test
    fun `local storage - the file is served without a token`() {
        val file = File(directory, "route-test.txt").apply {
            parentFile.mkdirs()
            writeText("served")
        }
        try {
            val response = rest.getForEntity("/storage/route-test.txt", String::class.java)

            assertEquals(HttpStatus.OK, response.statusCode)
            assertEquals("served", response.body)
        } finally {
            file.delete()
        }
    }
}
```

`StorageServletDisabledOnS3Test` — a second context (a `@Nested` class can't override its parent's context
properties), same profile, `s3` as the default storage:

```kotlin
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["ndopify.storage.default-type=s3"],
)
@AutoConfigureTestRestTemplate
@ActiveProfiles("qa")
class StorageServletDisabledOnS3Test {
    @Autowired
    private lateinit var rest: TestRestTemplate

    @Autowired
    private lateinit var context: ApplicationContext

    @Test
    fun `no local file is served`() {
        val response = rest.getForEntity("/storage/route-test.txt", String::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `no storage servlet is registered`() {
        assertTrue(
            context.getBeansOfType(ServletRegistrationBean::class.java).values
                .none { it.servlet is StorageServletLocal },
        )
    }
}
```

- [ ] **Step 6: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='StorageServletLocalRouteTest+StorageServletDisabledOnS3Test'`
Expected: FAIL on the S3 side — without the change the servlet is registered on both, so `no local file is served`
gets a 404 from the servlet (not 401) and `no storage servlet is registered` finds one. The local side passes already.

- [ ] **Step 7: Run them to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='StorageServletLocalRouteTest+StorageServletDisabledOnS3Test+PublicRoutesTest+TenantContextFilterTest'`
Expected: PASS. `TenantContextFilterTest` needs its filter built with `PublicRoutes("local", "/storage")` and
`"/storage/listings/1/images/a.png"` added to the tenant-independent paths.

- [ ] **Step 8: Update the module documentation and commit**

`modules/ndopify-server/CLAUDE.md`: the **Authentication** bullet (`:975-985`) says `PublicEndpoints.GLOBAL` no longer
lists storage, that `PublicRoutes` adds the local storage route to it only with the local storage as the default, and
that `/storage/**` never needs a tenant; the `platform/storage` bullet says the local servlet and its route exist only
with `ndopify.storage.default-type=local`.

```bash
cd modules/ndopify-server && mvn validate
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/servlet \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/SecurityConfiguration.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/TenantConfiguration.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/StorageConfiguration.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/servlet \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/StorageServletLocalRouteTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/StorageServletDisabledOnS3Test.kt \
  modules/ndopify-server/CLAUDE.md
git commit -m "feat(server): register the local storage servlet only for local storage"
```

---

### Task 5: Whole-module verification

**Files:** none (verification only).

**Interfaces:** consumes everything above.

- [ ] **Step 1: Run the module's build, tests and coverage gate**

Run: `cd modules/ndopify-server && mvn verify -Dheadless=true` (needs the local MySQL and the SMTP the suite uses)
Expected: BUILD SUCCESS — ktlint clean, every test green, JaCoCo thresholds met.

- [ ] **Step 2: Re-read the story's acceptance criteria against the code**

Walk the *Acceptance criteria* of #361: bytes → 400 and nothing stored, detected type recorded, over-cap → 400 on the
three endpoints and on attach, verifier rejects an already-stored over-cap image and carries on, `/storage/**` served
in local and a 401 on S3, mandate documents still accept PDFs and images under the cap. Each one names the test that
pins it; a criterion with no test is a missing test, not a passing story.

- [ ] **Step 3: No commit**

Task 5 produces no file change: a failure here goes back to the task that owns it.
