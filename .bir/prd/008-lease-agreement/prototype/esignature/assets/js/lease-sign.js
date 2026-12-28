(function () {
    "use strict";

    var params = new URLSearchParams(window.location.search);
    var state = params.get("state");
    if (state !== "to-sign" && state !== "done") return;

    function $(selector) {
        return document.querySelector(selector);
    }

    function $all(selector) {
        return Array.prototype.slice.call(document.querySelectorAll(selector));
    }

    document.addEventListener("DOMContentLoaded", function () {
        $all("[data-blocked]").forEach(function (el) {
            el.hidden = true;
        });
        $all("[data-step]").forEach(function (slide) {
            slide.hidden = true;
        });
        var progressBlock = $("[data-progress-block]");
        var stepsTitle = $("[data-steps-title]");
        var column = $("[data-column]");
        var intro = $("[data-page-intro]");

        if (state === "done") {
            if (progressBlock) progressBlock.hidden = true;
            if (stepsTitle) stepsTitle.hidden = true;
            var doneSlide = $('[data-step="done"]');
            if (doneSlide) doneSlide.hidden = false;
            if (column) column.classList.remove("column--wide");
            if (intro) intro.classList.add("page-intro--center");
            return;
        }

        var signSlide = $('[data-step="sign"]');
        if (signSlide) signSlide.hidden = false;
        if (progressBlock) progressBlock.hidden = false;
        if (stepsTitle) stepsTitle.hidden = false;
        if (column) column.classList.add("column--wide");
        if (intro) intro.classList.remove("page-intro--center");

        var progressLabel = $("[data-progress-label]");
        var progress = $("[data-progress]");
        var progressBar = $("[data-progress-bar]");
        if (progressLabel) progressLabel.textContent = "Étape 3 sur 3";
        if (progress) {
            progress.setAttribute("aria-valuenow", "3");
            progress.setAttribute("aria-valuetext", "Étape 3 sur 3");
        }
        if (progressBar) progressBar.style.transform = "scaleX(1)";
        var date = $("[data-sign-date]");
        if (date) date.textContent = "28 décembre 2026";
        var live = $("[data-live]");
        if (live) live.textContent = "";
    });
})();
