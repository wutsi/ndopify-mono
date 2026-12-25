/*
 * Requested visit's inline schedule form on the Espace agent home (fragments/visit-schedule.html,
 * fragments/visit-card.html): the card's button opens the form in place (?visit= without JS) and is hidden while
 * the form is open, "Retour" closes it, resets its fields and shows the button again, a submitted form's button
 * goes busy, and the outcome of the last action gets the focus. The form posts without this file.
 */
(function () {
    "use strict";

    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function $all(selector, root) {
        return Array.prototype.slice.call((root || document).querySelectorAll(selector));
    }

    function init() {
        var outcome = $("[data-visit-outcome]");
        if (outcome) outcome.focus();

        $all("[data-visit-schedule-form]").forEach(function (form) {
            var button = $("[data-visit-schedule]", form.parentElement);
            if (!button) return;
            var hide = button.hasAttribute("data-visit-schedule-hide");

            button.addEventListener("click", function (event) {
                event.preventDefault();
                if (!hide && button.getAttribute("aria-disabled") === "true") return;
                if (hide) {
                    button.hidden = true;
                } else {
                    button.removeAttribute("href");
                    button.setAttribute("role", "link");
                    button.setAttribute("aria-disabled", "true");
                }
                form.hidden = false;
                var day = $('input[name="date"]', form);
                if (day) day.focus();
            });

            $all("[data-visit-schedule-back]", form).forEach(function (back) {
                back.addEventListener("click", function (event) {
                    event.preventDefault();
                    form.reset();
                    form.hidden = true;
                    button.setAttribute("href", button.getAttribute("data-open-url"));
                    if (hide) {
                        button.hidden = false;
                    } else {
                        button.removeAttribute("role");
                        button.removeAttribute("aria-disabled");
                    }
                    button.focus();
                });
            });

            window.NdUtil.guardSubmit(form, "Envoi…");
        });
    }

    window.NdVisitSchedule = { init: init };
})();
