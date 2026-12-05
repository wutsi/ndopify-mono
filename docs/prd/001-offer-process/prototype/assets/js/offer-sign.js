/*
 * PRD-001 / #515 — the buyer's sign block: "Signer l'offre" and "Refuser l'offre" wait for the consent box.
 *
 * An enhancement, as the contract sign page's "Signer électroniquement" (esignature.js): the server renders both
 * buttons active, so the page works without JavaScript, and a sign or refuse submitted without the box gets the
 * server's error, nothing recorded (buyer-sign-error, buyer-refuse-error). With JavaScript, both buttons are
 * aria-disabled (still focusable, still announced, described by the box's hint "Cochez la case pour pouvoir signer ou
 * refuser") until the box is ticked; a click while inactive moves the focus to the box.
 */
(function () {
    "use strict";

    Array.prototype.slice.call(document.querySelectorAll("[data-consent-scope]")).forEach(function (scope) {
        var box = scope.querySelector("[data-consent]");
        var submits = Array.prototype.slice.call(scope.querySelectorAll("[data-consent-submit]"));
        if (!box || !submits.length) {
            return;
        }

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
                if (submit.getAttribute("aria-disabled") === "true") {
                    event.preventDefault();
                    box.focus();
                }
            });
        });
        box.addEventListener("change", sync);
        sync();
    });
})();
