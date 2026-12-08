/*
 * PRD-001 prototype — state switcher.
 *
 * Prototype-only: every state is already server-rendered in the page; this script shows the one named by ?state=
 * (or the page's default), selects the matching offer sheet (rental / sale) and hides the back link on a state that
 * flags itself as having no page to return to. With JavaScript off, the default state — the page's real, no-script
 * render — stays visible. The product pages themselves never depend on it.
 */
(function () {
    "use strict";

    var blocks = Array.prototype.slice.call(document.querySelectorAll("[data-screen-state]"));
    if (!blocks.length) {
        return;
    }

    var params = new URLSearchParams(window.location.search);
    var wanted = params.get("state");
    var flash = params.get("flash");
    var chosen = null;

    Array.prototype.slice.call(document.querySelectorAll("[data-flash]")).forEach(function (block) {
        if (flash && block.getAttribute("data-flash") === flash) {
            block.hidden = false;
        }
    });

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

    // #629: a listing that can't be read keeps its L'annonce section; the section swaps its comparison for the
    // unavailable sentence. The offer line keeps the listing number.
    var listingUnreadable = chosen.hasAttribute("data-listing-unreadable");
    Array.prototype.slice.call(document.querySelectorAll("[data-comparison-content]")).forEach(function (block) {
        block.hidden = listingUnreadable;
    });
    Array.prototype.slice.call(document.querySelectorAll("[data-comparison-unavailable]")).forEach(function (block) {
        block.hidden = !listingUnreadable;
    });

    // #591: an offer with no documents replaces the list with the empty sentence.
    var noDocuments = chosen.hasAttribute("data-no-documents");
    Array.prototype.slice.call(document.querySelectorAll("[data-documents-list]")).forEach(function (block) {
        block.hidden = noDocuments;
    });
    Array.prototype.slice.call(document.querySelectorAll("[data-documents-empty]")).forEach(function (block) {
        block.hidden = !noDocuments;
    });

    var deal = chosen.getAttribute("data-deal") || "rental";
    Array.prototype.slice.call(document.querySelectorAll("[data-sheet]")).forEach(function (sheet) {
        sheet.hidden = sheet.getAttribute("data-sheet") !== deal || chosen.hasAttribute("data-nosheet");
    });

    // Some result states show the alert first and the offer's conditions below it (owner-approved / owner-refused).
    if (chosen.hasAttribute("data-sheet-after")) {
        var chosenSheet = document.querySelector('[data-sheet="' + deal + '"]');
        if (chosenSheet) {
            chosen.parentNode.insertBefore(chosenSheet, chosen.nextSibling);
        }
    }

    Array.prototype.slice.call(document.querySelectorAll("[data-deal-block]")).forEach(function (block) {
        block.hidden = block.getAttribute("data-deal") !== deal;
    });

    Array.prototype.slice.call(document.querySelectorAll("[data-header]")).forEach(function (header) {
        var headerDeal = header.getAttribute("data-deal-block") || header.getAttribute("data-deal");
        var dealMatches = !headerDeal || headerDeal === deal;
        header.hidden = chosen.hasAttribute("data-nosheet") || !dealMatches;
    });

    Array.prototype.slice.call(document.querySelectorAll("[data-screen-bar]")).forEach(function (bar) {
        bar.hidden = bar.getAttribute("data-screen-bar") !== chosen.getAttribute("data-screen-state");
    });

    // A denied or unknown offer has no page to go back to; the shipped view hides the back link too.
    Array.prototype.slice.call(document.querySelectorAll("[data-state-back]")).forEach(function (back) {
        back.hidden = chosen.hasAttribute("data-no-back");
    });

    var title = chosen.getAttribute("data-title");
    if (title) {
        document.title = title;
    }

    var stateName = document.querySelector("[data-state-name]");
    if (stateName) {
        stateName.textContent = chosen.getAttribute("data-state-label") || "";
    }
})();
