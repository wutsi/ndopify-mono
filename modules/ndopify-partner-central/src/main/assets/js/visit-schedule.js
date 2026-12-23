/*
 * Requested visit's inline schedule form (fragments/visit-schedule.html), shared by the Espace agent home
 * (index.html) and the mandate page (mandate.html): the card's button opens the form in place (?visit= without JS),
 * "Retour" closes it and resets its fields, a submitted form's button goes busy, and the outcome of the last action
 * gets the focus. The form posts without this file.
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

            button.addEventListener("click", function (event) {
                event.preventDefault();
                if (button.getAttribute("aria-disabled") === "true") return;
                button.removeAttribute("href");
                button.setAttribute("role", "link");
                button.setAttribute("aria-disabled", "true");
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
                    button.removeAttribute("role");
                    button.removeAttribute("aria-disabled");
                    button.focus();
                });
            });

            window.NdUtil.guardSubmit(form, "Envoi…");
        });
    }

    window.NdVisitSchedule = { init: init };
})();
