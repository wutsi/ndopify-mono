/*
 * PRD-006 prototype — state switcher.
 *
 * Prototype-only: every state is already rendered in the page; this script reveals the one named by ?state= (or the
 * page's default, marked data-default) and writes its name in the prototype strip. With JavaScript off, the default
 * state — the page's real, no-script render — stays visible. It also lets the wizard's "Suivant" link follow the
 * radio picked on the visibility step.
 */
(function () {
    "use strict";

    var blocks = Array.prototype.slice.call(document.querySelectorAll("[data-screen-state]"));
    var params = new URLSearchParams(window.location.search);
    var wanted = params.get("state");
    var chosen = null;

    if (blocks.length) {
        blocks.forEach(function (block) {
            if (block.getAttribute("data-screen-state") === wanted) {
                chosen = block;
            }
        });
        if (!chosen) {
            chosen = blocks.filter(function (block) {
                return block.hasAttribute("data-default");
            })[0] || blocks[0];
        }
        blocks.forEach(function (block) {
            block.hidden = block !== chosen;
        });

        var title = chosen.getAttribute("data-title");
        if (title) {
            document.title = title;
        }
        var stateName = document.querySelector("[data-state-name]");
        if (stateName) {
            stateName.textContent = chosen.getAttribute("data-state-label") || "";
        }
    }

    // Wizard step: "Suivant" follows the visibility radio picked on the pre-rendered step.
    Array.prototype.slice.call(document.querySelectorAll("[data-next-visibility]")).forEach(function (link) {
        link.addEventListener("click", function (event) {
            var step = link.closest("[data-screen-state]");
            var checked = step ? step.querySelector('input[name="internetVisibility"]:checked') : null;
            if (checked) {
                link.setAttribute("href", "offer-property.html?state=" + (checked.value === "AGENTS"
                    ? "review-reserved" : "review-visible"));
            }
        });
    });

    // Review: "Enregistrer mon bien" lands on the confirmation that repeats the review's choice.
    Array.prototype.slice.call(document.querySelectorAll("[data-submit-review]")).forEach(function (link) {
        link.addEventListener("click", function (event) {
            var review = link.closest("[data-screen-state]");
            if (review) {
                var choice = review.getAttribute("data-visibility") || "reserved";
                link.setAttribute("href", "offer-property.html?state=confirmation-" + choice);
            }
        });
    });
})();
