/*
 * Ndopify Partner Central — the Lease agreement form (templates/mandate/lease-agreement-form.html).
 * The form posts and re-renders every error server-side; this script only:
 * - blocks a submit whose non-blank proof of identity number is not letters, digits and hyphens only (100 characters
 *   at most), showing the server's message under the field;
 * - reveals the busy panel once the form is valid, so a double click can't save twice.
 */
(function () {
    "use strict";

    var INVALID_NUMBER = "Saisissez un numéro valide (lettres, chiffres et tirets).";
    var PROOF_FIELDS = ["ownerIdNumber", "renterIdNumber"];
    var MAX_PROOF_LENGTH = 100;
    var PROOF_PATTERN = /^[A-Za-z0-9-]+$/;

    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function validNumber(value) {
        var text = String(value || "").trim();
        return text.length <= MAX_PROOF_LENGTH && PROOF_PATTERN.test(text);
    }

    function showError(input, error, message) {
        if (input) input.setAttribute("aria-invalid", "true");
        if (!error) return;
        var text = $("[data-error-text]", error);
        if (text) text.textContent = message;
        error.hidden = false;
    }

    function clearError(input, error) {
        if (input) input.removeAttribute("aria-invalid");
        if (error) error.hidden = true;
    }

    function initLeaseForm() {
        var form = $("form[data-lease-form]");
        if (!form) return;
        var view = $("[data-lease-form-view]");
        var busy = $("[data-lease-busy]");

        form.addEventListener("submit", function (event) {
            if (form.getAttribute("data-submitting") === "true") {
                event.preventDefault();
                return;
            }
            var invalid = null;
            PROOF_FIELDS.forEach(function (name) {
                var input = form.elements[name];
                if (!input) return;
                var error = document.getElementById(name + "-error");
                var text = String(input.value || "").trim();
                if (text && !validNumber(text)) {
                    showError(input, error, INVALID_NUMBER);
                    if (!invalid) invalid = input;
                } else {
                    clearError(input, error);
                }
            });
            if (invalid) {
                event.preventDefault();
                invalid.focus();
                return;
            }
            form.setAttribute("data-submitting", "true");
            if (view) view.hidden = true;
            if (busy) busy.hidden = false;
        });
    }

    document.addEventListener("DOMContentLoaded", function () {
        if (document.body.getAttribute("data-page") === "lease-agreement-form") initLeaseForm();
    });
})();
