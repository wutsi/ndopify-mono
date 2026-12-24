/*
 * PRD-003 prototype — state switcher and account-menu toggle.
 *
 * Prototype-only: every state is already server-rendered in the page; this script shows the one named by
 * ?state= or ?period= (the period links: ?period=all for all time, the default trailing 12 months otherwise)
 * and toggles the existing account menu. With JavaScript off, the page's default state — its real,
 * server-rendered render (trailing 12 months) — stays visible. Production renders the requested period and
 * states on the server.
 */
(function () {
    "use strict";

    var blocks = Array.prototype.slice.call(document.querySelectorAll("[data-screen-state]"));
    var params = new URLSearchParams(window.location.search);
    var state = params.get("state");
    var period = params.get("period");
    if (!state) {
        if (period === "all") {
            state = "all-time";
        } else if (period === "12m") {
            state = "last-12-months";
        }
    }

    if (blocks.length) {
        var chosen = blocks.filter(function (block) {
            return block.getAttribute("data-screen-state") === state;
        })[0] || blocks.filter(function (block) {
            return block.hasAttribute("data-default");
        })[0] || blocks[0];

        blocks.forEach(function (block) {
            block.hidden = block !== chosen;
        });
    }

    /* Existing account-menu pattern (fragments/user-menu.html): button + hidden list, Escape and outside click close. */
    var toggle = document.querySelector("[data-user-menu-toggle]");
    var list = document.querySelector("[data-user-menu-list]");
    if (toggle && list) {
        function close(returnFocus) {
            list.hidden = true;
            toggle.setAttribute("aria-expanded", "false");
            if (returnFocus) toggle.focus();
        }

        toggle.addEventListener("click", function () {
            var open = toggle.getAttribute("aria-expanded") === "true";
            if (open) {
                close(false);
            } else {
                list.hidden = false;
                toggle.setAttribute("aria-expanded", "true");
            }
        });

        document.addEventListener("keydown", function (event) {
            if (event.key === "Escape" && toggle.getAttribute("aria-expanded") === "true") {
                close(true);
            }
        });

        document.addEventListener("click", function (event) {
            if (!list.hidden && !list.contains(event.target) && !toggle.contains(event.target)) {
                close(false);
            }
        });

        list.addEventListener("focusout", function (event) {
            if (event.relatedTarget && !list.contains(event.relatedTarget) && event.relatedTarget !== toggle) {
                close(false);
            }
        });
    }
})();
