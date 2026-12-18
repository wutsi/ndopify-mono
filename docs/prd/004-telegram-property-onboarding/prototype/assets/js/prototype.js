/*
 * PRD-004 prototype — state switcher.
 *
 * Prototype-only: every state is already server-rendered in the page; this script shows the one named by ?state=
 * (or the page's default), updates the document title, and marks the matching state-index link as current. With
 * JavaScript off, the default state — the page's real, no-JS render — stays visible. In production the bot
 * conversation renders the answer for the state it is in; the pages themselves never depend on this script.
 */
(function () {
    "use strict";

    var blocks = Array.prototype.slice.call(document.querySelectorAll("[data-screen-state]"));
    if (!blocks.length) {
        return;
    }

    var params = new URLSearchParams(window.location.search);
    var wanted = params.get("state");
    var chosen = blocks.filter(function (block) {
        return block.getAttribute("data-screen-state") === wanted;
    })[0] || blocks.filter(function (block) {
        return block.hasAttribute("data-default");
    })[0] || blocks[0];

    blocks.forEach(function (block) {
        block.hidden = block !== chosen;
    });

    var title = chosen.getAttribute("data-title");
    if (title) {
        document.title = title;
    }

    var chosenState = chosen.getAttribute("data-screen-state");
    Array.prototype.slice.call(document.querySelectorAll(".state-index__list a")).forEach(function (link) {
        var target = new URL(link.href, window.location.href).searchParams.get("state");
        if (target === chosenState) {
            link.setAttribute("aria-current", "page");
        } else {
            link.removeAttribute("aria-current");
        }
    });
})();
