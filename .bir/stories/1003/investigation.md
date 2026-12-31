# server: TEST QA set-up depends on the Listing verify/publish crons — no endpoint forces verification or publication

Investigated: 2026-12-31, at fdfd4ab36 (origin/main)
Result: root cause found

## Observed

Reported in: test

The TEST QA set-up (`scripts/qa-setup.py`, run by the profile's `environment.test.before` before every
story's check) cannot verify or publish its Listings through the API alone: `POST /v1/listings/{id}/verify` and
`POST /v1/listings/{id}/publish` only move a Listing to `UNDER_VERIFICATION` and `PUBLISHING`, and the actual
verification (image and geo checks) and publication (content generation) run only when the scheduled
`ListingJobs.verify` / `ListingJobs.publish` jobs fire. So the QA set-up waits on the cron. To make it finish fast,
story #971 (commit `8fe0a04a1`, PR #972) shortened the TEST crons but wrote `* * * * * ?`, which in Spring's 6-field
cron means **every second** — the bug filed as #998. #998's fix (PR #999, merge `dd4f03214`) removed the two TEST
overrides, so TEST inherits the base 15-minute schedule (`0 */15 * * * ?`), which is longer than the QA set-up's
600-second poll.

## Expected

The QA set-up should be able to trigger Listing verification and publication directly through an endpoint (force
them), instead of waiting for the cron cadence. The reporter: "I don't want cron jobs to run every second; instead I
prefer the test script to call the endpoint that initiates/forces publishing and verification. If there are admin role
constraints that block this, they should be relaxed in TEST and enforced only in PROD."

## Reproduction

Where: the worktree at origin/main (fdfd4ab36), a fallback from TEST — the reported environment is a shared write
environment and reproducing there would create QA listings and needs `QA_SIGN_IN_SECRET` / `NDOPIFY_SERVER_URL` not
available to this run. The cause is a code-structure defect, and the same code and configuration are what TEST runs.

1. Trace `POST /v1/listings/{id}/verify` → `ListingEndpoints.verify` → `ListingService.verify`
   ([ListingService.kt:393-410](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt#L393-L410)):
   it saves only `status = UNDER_VERIFICATION` and returns. Its own KDoc says "the verification itself being done
   asynchronously (`ListingJobs.verify`)".
2. `POST /v1/listings/{id}/publish` → `ListingService.publish`
   ([ListingService.kt:420-464](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt#L420-L464)):
   it saves only `status = PUBLISHING`; KDoc "its content being generated asynchronously (`ListingJobs.publish`)".
3. The actual work — `ListingVerifierService.verify`
   ([ListingVerifierService.kt:43](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/verifier/ListingVerifierService.kt#L43))
   and `ListingPublisherService.publish`
   ([ListingPublisherService.kt:47](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/publisher/ListingPublisherService.kt#L47))
   — is invoked from nowhere else than the cron jobs
   ([ListingJobs.kt:40](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/job/ListingJobs.kt#L40)
   and [ListingJobs.kt:54](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/job/ListingJobs.kt#L54);
   see `verifier-publisher-callsites.txt`).
4. `scripts/qa_common.py::create_and_publish_listing`
   ([qa_common.py:493-552](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/scripts/qa_common.py#L493-L552))
   calls `/verify`, then `wait_until` for `VERIFIED`, then `/publish`, then `wait_until` for `PUBLISHED`, each bounded
   by `LISTING_POLL_TIMEOUT_SECONDS = 600` ([qa_common.py:30](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/scripts/qa_common.py#L30)).
   The `VERIFIED`/`PUBLISHED` states only happen on the cron.
5. The endpoint tests confirm the endpoints do not finish the job:
   `VerifyListingEndpointTest.verify` asserts `UNDER_VERIFICATION`, not `VERIFIED`
   ([VerifyListingEndpointTest.kt:31](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/VerifyListingEndpointTest.kt#L31));
   `PublishListingEndpointTest.publish` asserts `PUBLISHING`, not `PUBLISHED`
   ([PublishListingEndpointTest.kt:34](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/PublishListingEndpointTest.kt#L34)).
6. `QaSetUpScriptEndpointTest.driveJobs`
   ([QaSetUpScriptEndpointTest.kt:1071-1093](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt#L1071-L1093))
   has to call `jobs.verify()` / `jobs.publish()` directly while the QA command waits, because the `qa` profile turns
   the crons off — the test-side confirmation of the QA set-up's dependence on the jobs.
7. On TEST after #998, `application-test.yml` no longer overrides the Listing crons
   ([application-test.yml:69-71](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/resources/application-test.yml#L69-L71)),
   so TEST inherits the base `0 */15 * * * ?` from `application.yml:356-358` — every 15 minutes.

## Root cause

`ListingService.verify` and `ListingService.publish` only *initiate* the state transitions
(`UNDER_VERIFICATION` / `PUBLISHING`); the actual verification and publication are performed exclusively inside the
scheduled jobs `ListingJobs.verify` and `ListingJobs.publish`, which are the only callers of
`ListingVerifierService.verify` and `ListingPublisherService.publish`. There is therefore no endpoint that forces a
Listing through verification or publication, so `scripts/qa-setup.py` must poll and wait for the cron. That dependence
is what #971 answered by shortening the cron (to an every-second value, the #998 bug), and what #998's revert to the
15-minute schedule now breaks, since 15 minutes exceeds the set-up's 600-second poll.

Confirmed by: the endpoint tests asserting the intermediate statuses (`VerifyListingEndpointTest.kt:31`,
`PublishListingEndpointTest.kt:34`); the grep showing `ListingVerifierService.verify` / `ListingPublisherService.publish`
are referenced only by `ListingJobs` (`verifier-publisher-callsites.txt`); and `qa_common.py`'s `wait_until` polls
(`qa_common.py:531-551`).

There is no admin role constraint blocking the QA set-up today: `ListingAccessService.ensureCanUpdate`
([ListingAccessService.kt:74-77](https://github.com/wutsi/ndopify-mono/blob/fdfd4ab36/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingAccessService.kt#L74-L77))
allows "an admin, or its agent", and the QA personas act as their own agent. So nothing needs relaxing today; if the
fix adds an admin-only force path, the existing `@OpsEndpoint` mechanism plus `ndopify.endpoints.ops` (`true` in TEST,
`false` in PROD) already supports "relaxed in TEST, enforced only in PROD".

## Impact

Every story's check on TEST runs `qa-setup.py` before its checks, so every story's QA depends on this. With the
every-second cron the server burns memory (recurring `R14 (Memory quota exceeded)`, per #998); with the 15-minute cron
the set-up's 600-second poll times out or is flaky depending on where in the 15-minute window it runs. Either way the
QA set-up is fragile until verification and publication can be forced directly.

## Ruled out

- The endpoints already force the work: ruled out — `ListingService.verify`/`publish` only transition the status; the
  verifier/publisher run only in `ListingJobs` (evidence above).
- An admin role constraint blocks the QA personas today: ruled out — `ensureCanUpdate` allows the listing's own agent,
  and the QA personas are agents (`ListingAccessService.kt:74-77`).

## Evidence

- Only `ListingJobs` calls the verifier/publisher services: [verifier-publisher-callsites.txt](evidences/verifier-publisher-callsites.txt)
- Base/TEST/PROD Listing cron configuration: [cron-config.txt](evidences/cron-config.txt)
- Endpoint tests, service code, the QA poll and the `driveJobs` helper: [code-evidence.txt](evidences/code-evidence.txt)
