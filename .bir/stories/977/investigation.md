# npc: mandate progress shows Assignment and Approval as not done on a closed Chat-onboarded mandate

Investigated: 2026-12-30, at 660775f96171dee11eda065d07c941583a7c7507
Result: root cause found

## Observed

Reported in: test

On the mandate page of mandate 57 (a LISTING mandate, status `CLOSED`), the mandate-progress component's four steps render *Assigné* (Assignment) and *En approbation* (Approval) as grey "todo" steps instead of green "done", even though the mandate is closed. Only *Actif* (Approved) and *Clôturé* (Closed) are green. This affects mandates created by Chat onboarding (Telegram `/add`): they are born already approved and never go through an Assignment or a contract signature, so those two steps can never turn green.

## Expected

A closed mandate's progress must not show the Assignment and Approval steps as uncompleted. A Chat-onboarded mandate is created already approved, on the agent's Attestation (GLOSSARY.md, *Chat onboarding*), so those steps were never part of its lifecycle and should be rendered as such — never as pending steps on a closed mandate. The exact rendering (done, skipped, or hidden) is left to the analyst; the current "todo" on a closed mandate is the defect.

## Reproduction

Where: TEST (`ndopify-server-test` / `ndopify-partner-central-test`), read-only, and the code on the default branch (`main`, at `660775f96`).

1. Read mandate 57 with the read-only CLI: `ndopify get mandates 57`.
2. It returns `status: CLOSED`, `approvedAt` equal to `createdAt` (both 2026-12-29T15:19:38 — the signature of a Chat-onboarded mandate, which is born APPROVED), `closedAt` set (2026-12-29T23:18:08), and no `contractId` field (omitted: the server serializes with `default-property-inclusion: non_null`).
3. `ndopify search assignments --mandate-id 57` returns no assignment: `{"assignments":[]}`.
4. Partner Central renders the steps from `MandateViews.of`. For an ended mandate a step is "done" only when `i == currentStep` or its date exists, and the dates are `[accepted Assignment's modifiedAt, contract's signatureRequestedAt, approvedAt, closedAt]`. With no Assignment and no Contract, the first two dates are null, so *Assigné* and *En approbation* render as `data-state="todo"` (grey).

Result: two grey steps on a closed mandate.

## Root cause

`MandateViews.of` (partner-central, [MandateViews.kt, lines 81 to 92](https://github.com/wutsi/ndopify-mono/blob/660775f96171dee11eda065d07c941583a7c7507/modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt#L81-L92)) computes the "done" flag of each progress step for an ended mandate as `i == current || dates[i] != null`, with `dates = listOf(accepted?.modifiedAt, requestedAt, mandate.approvedAt, mandate.closedAt)`. The Assignment step's date is the mandate's accepted Assignment (`accepted`, null when there is none — `MandateController.accepted` → `NdAssignmentClient.accepted`), and the Approval step's date is the contract's `signatureRequestedAt` (`MandateRules.requestedAt(contract)`, null when there is no contract).

A Chat-onboarded mandate is created by `MandateService.createOnboarded` ([MandateService.kt, lines 447 to 493](https://github.com/wutsi/ndopify-mono/blob/660775f96171dee11eda065d07c941583a7c7507/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt#L447-L493)) with `contractId = null`, `status = APPROVED`, `approvedAt = now`, and no dispatch — its KDoc: "APPROVED on the agent's attestation, with no dispatch, contract or signature". So its Assignment and Approval dates are both null and can never become "done", whatever its final status. The component still renders the full four-step lifecycle, leaving two steps grey on a closed mandate.

Confirmed by: mandate 57 on TEST — `status: CLOSED`, `approvedAt == createdAt`, no `contractId`, `{"assignments":[]}` — reproduces the two grey steps, and the code path above explains every symptom. The existing `MandateViewsTest.closed` (`[true, true, true, true]`) covers only a mandate with an accepted Assignment and a Contract; there is no test for an onboarded mandate.

## Impact

Every Chat-onboarded mandate (a Listing mandate created via Telegram `/add`), at every status, shows *Assigné* and *En approbation* as uncompleted; on a closed mandate this reads as if the mandate is stuck or its lifecycle incomplete, which is misleading to the agent. Any other mandate created without an Assignment or without a Contract is affected the same way. It is display-only: the data and the other parts of the page are correct.

## Ruled out

- The steps are grey because of a data error on TEST: the mandate is genuinely `CLOSED` with `approvedAt` and `closedAt` set, and has no assignment or contract, exactly as Chat onboarding stores it.
- The two steps are grey because the mandate is not actually ended: `status` is `CLOSED`, and `currentStep` is the last step (3).
- A cancelled-before-approval path: that path (the APPROVED step not done) is deliberate and already covered; onboarding is a different, uncovered case.

## Evidence

- Mandate 57 on TEST, read-only CLI (`ndopify get mandates 57`): [mandate-57.json](evidences/mandate-57.json)

  ```text
  status: CLOSED, approvedAt: 2026-12-29T15:19:38 (= createdAt), closedAt: 2026-12-29T23:18:08, no contractId
  ```

- The mandate's assignments (`ndopify search assignments --mandate-id 57`): [assignments-mandate-57.json](evidences/assignments-mandate-57.json)

  ```text
  {"assignments":[]}
  ```

- The mandate's listing (created the same second as the mandate, the onboarded draft listing): [listings-mandate-57.json](evidences/listings-mandate-57.json)
