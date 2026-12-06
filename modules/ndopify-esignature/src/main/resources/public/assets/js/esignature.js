/*
 * Ndopify e-Signature: enhancement of the sign page (templates/sign.html) and of the buyer's offer page
 * (templates/offer.html).
 *
 * The server renders the current step and every step posts without this script. It only:
 * - keeps the code field to digits and enables "Suivant" once the 6 are there,
 * - enables "Signer électroniquement" once the consent box is ticked,
 * - on the offer page, keeps "Signer l'offre" and "Refuser l'offre" aria-disabled (still focusable, still announced)
 *   until the consent box is ticked; a click while inactive moves the focus to the box. Without this script both stay
 *   active, and the server answers a missing consent with the box's error,
 * - shows a busy state on submit, so that a second press does nothing,
 * - moves focus to the code field / the confirmation's heading, so that the new step is announced.
 */
(function () {
    "use strict";

    var CODE_LENGTH = 6;
    var MESSAGES = {
        sending: "Envoi du code…",
        verifying: "Vérification…",
        signing: "Signature en cours…",
        approving: "Approbation en cours…",
        refusing: "Refus en cours…"
    };

    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function setEnabled(button, enabled) {
        button.setAttribute("aria-disabled", enabled ? "false" : "true");
    }

    function isEnabled(button) {
        return button.getAttribute("aria-disabled") !== "true" && button.getAttribute("aria-busy") !== "true";
    }

    // The offer page's two sides: the buyer signs, the owner approves; both may refuse
    function busyLabel(value) {
        if (value === "refuse") return MESSAGES.refusing;
        if (value === "approve") return MESSAGES.approving;
        return MESSAGES.signing;
    }

    // Busy: the label says what's happening (also to a screen reader). The page changes with the response, so the
    // button stays busy until then.
    function setBusy(button, busyLabel) {
        var live = $("[data-live]");
        if (live) live.textContent = busyLabel;
        if (!button.hasAttribute("data-label")) button.setAttribute("data-label", button.textContent);
        button.textContent = busyLabel;
        button.setAttribute("aria-busy", "true");
    }

    // Back from the next page can restore this one from the browser's cache as it was left: buttons busy again
    // for nothing. Give them their label back, then let each form re-run its own enabling.
    var syncs = [];

    function resetBusy() {
        Array.prototype.forEach.call(document.querySelectorAll("[aria-busy]"), function (button) {
            if (button.hasAttribute("data-label")) button.textContent = button.getAttribute("data-label");
            button.removeAttribute("aria-busy");
        });
        var live = $("[data-live]");
        if (live) live.textContent = "";
        syncs.forEach(function (sync) { sync(); });
    }

    // A submit that is disabled or already under way does nothing
    function guard(form, button, busyLabel) {
        form.addEventListener("submit", function (event) {
            if (!isEnabled(button)) {
                event.preventDefault();
                return;
            }
            setBusy(button, busyLabel);
        });
    }

    function bindIntro() {
        var form = $("[data-intro-form]");
        if (form) guard(form, $("[data-submit]", form), MESSAGES.sending);
    }

    function bindCode() {
        var form = $("[data-code-form]");
        if (!form) return;
        var input = $("#code", form);
        var submit = $("[data-submit]", form);

        function sync() {
            // Digits only, whatever was typed or pasted ("123 456", "123-456")
            var digits = input.value.replace(/\D/g, "").slice(0, CODE_LENGTH);
            if (digits !== input.value) input.value = digits;
            setEnabled(submit, digits.length === CODE_LENGTH);
        }

        input.addEventListener("input", function () {
            input.removeAttribute("aria-invalid");
            var error = $("#code-error");
            if (error) error.hidden = true;
            sync();
        });
        guard(form, submit, MESSAGES.verifying);

        var resend = $("[data-resend]", form);
        var resendForm = resend && document.getElementById(resend.getAttribute("form"));
        if (resendForm) {
            resendForm.addEventListener("submit", function (event) {
                if (resend.getAttribute("aria-busy") === "true") {
                    event.preventDefault();
                    return;
                }
                setBusy(resend, MESSAGES.sending);
            });
        }

        syncs.push(sync);
        sync();
        // Straight to the field: the keyboard and the code autofill open at once; the legend is still read on entering
        input.focus();
    }

    function bindSign() {
        var form = $("[data-sign-form]");
        var consent = $("#consent");
        var submit = form && $("[data-submit]", form);
        if (!form || !consent || !submit) return;

        function sync() {
            setEnabled(submit, consent.checked);
        }

        consent.addEventListener("change", sync);
        guard(form, submit, MESSAGES.signing);
        syncs.push(sync);
        sync();
    }

    // The offer's sign step: one form, two submits (action=sign|refuse), both waiting for the one consent box
    function bindConsentGates() {
        Array.prototype.forEach.call(document.querySelectorAll("[data-consent-scope]"), function (scope) {
            var box = $("[data-consent]", scope);
            var submits = Array.prototype.slice.call(scope.querySelectorAll("[data-consent-submit]"));
            if (!box || !submits.length) return;

            function sync() {
                submits.forEach(function (submit) {
                    if (box.checked) {
                        submit.removeAttribute("aria-disabled");
                    } else {
                        submit.setAttribute("aria-disabled", "true");
                    }
                });
            }

            submits.forEach(function (submit) {
                submit.addEventListener("click", function (event) {
                    if (submit.getAttribute("aria-disabled") === "true" || submit.getAttribute("aria-busy") === "true") {
                        event.preventDefault();
                        if (submit.getAttribute("aria-disabled") === "true") box.focus();
                    }
                });
            });
            scope.addEventListener("submit", function (event) {
                var submit = event.submitter;
                if (!submit || submits.indexOf(submit) < 0) return;
                if (!isEnabled(submit)) {
                    event.preventDefault();
                    return;
                }
                // The pressed button's name and value must still be posted: a busy label doesn't change them
                setBusy(submit, busyLabel(submit.value));
            });
            box.addEventListener("change", sync);
            syncs.push(sync);
            sync();
        });
    }

    // The owner's approval confirmation: one submit, no consent box (the review gated it)
    function bindOwnerApprove() {
        var form = $("[data-offer-owner-approve-form]");
        if (form) guard(form, $("[data-submit]", form), MESSAGES.approving);
    }

    // The refusal's confirmation: one submit, and the comment's counter
    function bindRefusal() {
        var form = $("[data-offer-refuse-form]");
        if (!form) return;
        guard(form, $("[data-submit]", form), MESSAGES.refusing);

        var comment = $("textarea[name=comment]", form);
        var counter = $("[data-counter]", form);
        if (comment && counter) {
            comment.addEventListener("input", function () {
                counter.textContent = comment.value.length + " / " + comment.getAttribute("maxlength");
            });
        }
    }

    function focusConfirmation() {
        var title = $("#done-title");
        if (title) title.focus();
    }

    document.addEventListener("DOMContentLoaded", function () {
        bindIntro();
        bindCode();
        bindSign();
        bindConsentGates();
        bindOwnerApprove();
        bindRefusal();
        focusConfirmation();
    });

    window.addEventListener("pageshow", function (event) {
        if (event.persisted) resetBusy();
    });
})();
