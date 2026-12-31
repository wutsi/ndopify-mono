# server, npc, esignature, web: the TEST deploy health check polls //actuator/health and fails HTTP 400

Investigated: 2026-12-31, at 0ea38aa25b909bfa223ccdeb42c60b8e1d3d038a
Result: root cause found

## Observed

Reported in: test

Every `*-main.yml` `deploy-test` run started by merging PR #997 (commit 0ea38aa, story #996) failed at its new `Health check` step, on all four deployed apps. The step resolves the app's web URL with `heroku apps:info --app "$HEROKU_APP" --json | jq -r '.app.web_url'`, then polls `<url>/actuator/health`. Heroku's `web_url` ends with a trailing slash, so the polled URL is `https://<app>.herokuapp.com//actuator/health` — a doubled slash — and Heroku's router answers HTTP 400 for the whole 300 s, so the job fails:

```
GET https://ndopify-web-test-97e7bcf0539c.herokuapp.com//actuator/health did not answer HTTP 200 within 300s (last status: 400)
```

Runs 53005128023 (web), 53005127742 (e-signature), 53005127898 (Partner Central) and 53005127664 (server) all concluded `failure` at `deploy-test` with the same doubled-slash URL and `last status: 400`.

## Expected

A successful TEST deploy means the app answers HTTP 200 at `GET /actuator/health` within five minutes (story #996, its AC1–AC4 and its recorded decision). The check must poll the single-slash path `https://<app>.herokuapp.com/actuator/health`, which every TEST app answers HTTP 200 when healthy.

## Reproduction

Where: read-only, in the repository's CI definitions and the deployed TEST apps (the reported environment).

1. Read the `Health check` step of `.github/workflows/ndopify-web-main.yml` at commit 0ea38aa: `url=$(heroku apps:info --app "$HEROKU_APP" --json | jq -r '.app.web_url')`, then `.github/scripts/wait-for-health.sh "$url/actuator/health"`.
2. The failing run's log shows the resolved URL with a doubled slash (Evidence).
3. `curl https://ndopify-web-test-97e7bcf0539c.herokuapp.com//actuator/health` → HTTP 400; the same app's `/actuator/health` (single slash) → HTTP 200 with `{"groups":["liveness","readiness"],"status":"UP"}`.

Result: the healthy app is polled on a URL Heroku rejects, so the check fails after 300 s.

## Root cause

The four workflows' `Health check` steps build the URL by concatenating Heroku's `web_url` (which already ends in `/`) with `/actuator/health`:

- [`.github/workflows/ndopify-server-main.yml:244-245`](https://github.com/wutsi/ndopify-mono/blob/0ea38aa25b909bfa223ccdeb42c60b8e1d3d038a/.github/workflows/ndopify-server-main.yml#L244-L245)
- [`.github/workflows/ndopify-partner-central-main.yml:184-185`](https://github.com/wutsi/ndopify-mono/blob/0ea38aa25b909bfa223ccdeb42c60b8e1d3d038a/.github/workflows/ndopify-partner-central-main.yml#L184-L185)
- [`.github/workflows/ndopify-esignature-main.yml:182-183`](https://github.com/wutsi/ndopify-mono/blob/0ea38aa25b909bfa223ccdeb42c60b8e1d3d038a/.github/workflows/ndopify-esignature-main.yml#L182-L183)
- [`.github/workflows/ndopify-web-main.yml:182-183`](https://github.com/wutsi/ndopify-mono/blob/0ea38aa25b909bfa223ccdeb42c60b8e1d3d038a/.github/workflows/ndopify-web-main.yml#L182-L183)

`heroku apps:info --json` returns `.app.web_url` with a trailing slash (`https://<app>.herokuapp.com/`), so `"$url/actuator/health"` becomes `https://<app>.herokuapp.com//actuator/health`. Heroku's router rejects the empty path segment with HTTP 400, and `wait-for-health.sh` — which polls exactly the URL it is given and passes only on HTTP 200 — reports the 400 and fails at the deadline. The app itself is healthy.

Confirmed by: `curl` against the TEST apps — single slash → HTTP 200 (`status:UP`), double slash → HTTP 400, for web, e-signature and Partner Central; and the four failing run logs, each naming a `//actuator/health` URL with `last status: 400`.

## Impact

Every TEST deploy of the four deployed apps now fails its `deploy-test` job, so a merge to `main` can no longer produce a green deploy: the tester's "last successful `deploy-test` run on `main`" (AGENTS.md, *Verification on TEST*) stops advancing, and the check #996 added to catch a non-booting app instead rejects every healthy one. All four apps carry the identical step, so the same failure recurs in each.

## Ruled out

- **The app is unhealthy or down.** The single-slash `/actuator/health` returns HTTP 200 `{"groups":["liveness","readiness"],"status":"UP"}` on web, e-signature and Partner Central.
- **The jq path `.app.web_url` is wrong or empty.** The run logs resolve the correct per-app hostname, so the field exists and is read correctly.
- **The doubled slash is harmless (the server normalizes it).** `curl …//actuator/health` returns HTTP 400 while `/actuator/health` on the same app returns HTTP 200.
- **The script itself mis-polls.** `wait-for-health.sh` polls exactly the URL it is given and fails only because that URL already has the doubled slash; the defect is in the workflow's URL construction, not the script.

## Evidence

- The four failing runs' `::error::` lines, each a `//actuator/health` URL with `last status: 400`: [failing-health-check-logs.txt](evidences/failing-health-check-logs.txt)
- curl single-slash (HTTP 200) vs double-slash (HTTP 400) on the three public TEST apps: [curl-single-vs-double-slash.txt](evidences/curl-single-vs-double-slash.txt)
