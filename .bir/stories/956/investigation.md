# npc: the alert shown after sending the lease agreement has three icons instead of one

Investigated: 2026-12-29, at 731bb6085886d4762e25098880044f2a663e2e90
Result: root cause found

## Observed

Reported in: test

On Partner Central, after the Listing's Agent sends the Lease agreement to the parties, the green success alert *Contrat de bail envoyé au propriétaire et au locataire pour signature.* starts with three icons in a row: a check, a warning triangle and an error cross. The user's screenshot shows it. The user reports that it is not a nice experience.

The faulty lines came with `8ca5e1965`, the work of #935, deployed to test on 2026-12-29.

## Expected

The alert shows one icon, the check of a success. The [prototype baseline of the page](https://github.com/wutsi/ndopify-mono/blob/731bb6085886d4762e25098880044f2a663e2e90/docs/prototype/partner-central/v2/mandate/lease-agreement.html?plain=1#L76-L79) shows this message with that icon alone, and #935 says that its success messages are the approved prototype's.

## Reproduction

Where: a local worktree at `731bb6085`, with a throwaway template test. Reproducing on test needs a Lease agreement to be sent, which is a write, and the sandbox was not needed: the fault is in a template. The user's screenshot from test shows the same three icons in the same order. The build of the last successful deployment to test, [run 52630977369](https://github.com/wutsi/ndopify-mono/actions/runs/52630977369), holds the same faulty template.

1. As the Listing's Agent, open a complete draft Lease agreement in Partner Central.
2. Click *Envoyer aux parties*.
3. Look at the alert at the top of the page.

Result: three icons before the text. The throwaway test rendered the page with the outcome that step 2 leaves, and counted 3 icons.

## Root cause

[`mandate/lease-agreement.html`, lines 75 to 77](https://github.com/wutsi/ndopify-mono/blob/731bb6085886d4762e25098880044f2a663e2e90/modules/ndopify-partner-central/src/main/resources/templates/mandate/lease-agreement.html?plain=1#L75-L77): each of the success, warning and error icons has its condition (`th:if`) and its `th:replace` on the same `<svg>`. Thymeleaf runs `th:replace` (precedence 100) before `th:if` (precedence 300). The `<svg>` is replaced by the icon fragment before its condition is read, so the condition is lost and all three icons are always rendered.

Confirmed by: a trial change in the worktree, since reverted, that evaluated each condition outside the replaced `<svg>`. The same test then counted 1 icon instead of 3, for every message.

## Impact

Every Agent who works on a Lease agreement sees it. It is visual only: the text and the colour of the alert are right. But a success also carries a warning and an error sign.

The same cause affects:

- all six messages of the Lease agreement page: draft saved, changes saved, sent, resent, changed meanwhile, and failure;
- the Lease agreement form, [`mandate/lease-agreement-form.html`, line 73](https://github.com/wutsi/ndopify-mono/blob/731bb6085886d4762e25098880044f2a663e2e90/modules/ndopify-partner-central/src/main/resources/templates/mandate/lease-agreement-form.html?plain=1#L73) (`th:unless`, precedence 400): its error alert shows two icons, a cross and a warning triangle.

A scan of the templates of every module found these two pages only. The existing [test of the messages](https://github.com/wutsi/ndopify-mono/blob/731bb6085886d4762e25098880044f2a663e2e90/modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/LeaseAgreementTemplateTest.kt#L911) checks their text and tone, not their icons.

## Ruled out

- The message is given several styles at once: `LeaseAgreementOutcomes` maps `sent` to `success` alone, and the rendered alert has only the class `alert--success`.
- Several alerts are stacked: the rendered page and the screenshot have one alert, with one text.

## Evidence

- The alert on test, from the user:

![The success alert on test, with a check, a warning triangle and an error cross](evidences/test-lease-agreement-sent-alert.png)

- The build deployed to test holds the faulty lines: [build-deployed-to-test.txt](evidences/build-deployed-to-test.txt)

  ```text
  Run 52630977369 of ndopify-partner-central-main.yml, head 731bb6085886d4762e25098880044f2a663e2e90
  lookup success 2026-12-29T22:50:33Z
  reuse success 2026-12-29T22:51:07Z
  build skipped 2026-12-29T22:50:33Z
  deploy-test success 2026-12-29T22:51:57Z

  ndopify-partner-central.jar, artifact 'appbundle' of that run:
  BOOT-INF/classes/templates/mandate/lease-agreement-form.html
  BOOT-INF/classes/templates/mandate/lease-agreement.html
  BOOT-INF/lib/thymeleaf-3.1.7.RELEASE.jar

  lease-agreement.html:
  75:                    <svg th:if="${v.flash.style == 'success'}" th:replace="~{fragments/icon :: check('icon')}"></svg>
  76:                    <svg th:if="${v.flash.style == 'warning'}" th:replace="~{fragments/icon :: warning}"></svg>
  77:                    <svg th:if="${v.flash.style == 'error'}" th:replace="~{fragments/icon :: close}"></svg>

  lease-agreement-form.html:
  73:                    <svg th:unless="${v.formErrorStyle == 'error'}" th:replace="~{fragments/icon :: warning}"></svg>
  ```

- The number of icons per message, at `731bb6085`: [icon-count-as-is.txt](evidences/icon-count-as-is.txt)

  ```text
  PROBE changed style=warning icons=3
  PROBE error style=error icons=3
  PROBE resent style=success icons=3
  PROBE saved style=success icons=3
  PROBE sent style=success icons=3
  PROBE updated style=success icons=3
  PROBE form class=alert alert--error icons=2
  ```

- The same count with the trial change on the Lease agreement page: [icon-count-trial.txt](evidences/icon-count-trial.txt)

  ```text
  PROBE changed style=warning icons=1
  PROBE error style=error icons=1
  PROBE resent style=success icons=1
  PROBE saved style=success icons=1
  PROBE sent style=success icons=1
  PROBE updated style=success icons=1
  ```

- The precedence of the three Thymeleaf processors, from the 3.1.7 jar: [thymeleaf-precedence.txt](evidences/thymeleaf-precedence.txt)

  ```text
  public final class org.thymeleaf.standard.processor.StandardReplaceTagProcessor extends org.thymeleaf.standard.processor.AbstractStandardFragmentInsertionTagProcessor {
    public static final int PRECEDENCE = 100;
  public final class org.thymeleaf.standard.processor.StandardIfTagProcessor extends org.thymeleaf.standard.processor.AbstractStandardConditionalVisibilityTagProcessor {
    public static final int PRECEDENCE = 300;
  public final class org.thymeleaf.standard.processor.StandardUnlessTagProcessor extends org.thymeleaf.standard.processor.AbstractStandardConditionalVisibilityTagProcessor {
    public static final int PRECEDENCE = 400;
  ```

- The throwaway test that counted the icons: [probe-test.diff](evidences/probe-test.diff)

  Run with `mvn -q -Pfast test -pl modules/ndopify-partner-central -am -Dtest='LeaseAgreementTemplateTest#investigate*' -Dsurefire.failIfNoSpecifiedTests=false`. Maven exited 1 on each run: its later step `page-script-tests` failed, after the counts were printed. Not verified: why that step failed.
