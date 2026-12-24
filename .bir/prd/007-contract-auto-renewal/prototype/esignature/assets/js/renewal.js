(function () {
    "use strict";

    function ts(year, month, day) {
        return new Date(year, month - 1, day, 12, 0, 0, 0).getTime();
    }

    var LONG_DATE = new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "long", year: "numeric" });

    function formatDate(ms) {
        return LONG_DATE.format(new Date(ms)).replace(/[\s\u202f\u00a0]+/g, "\u00a0");
    }

    function maskEmail(email) {
        var at = email.indexOf("@");
        if (at <= 0) return email;
        var name = email.slice(0, at);
        return name.slice(0, name.length <= 2 ? 1 : 2) + "•••" + email.slice(at);
    }

    var CONTRACTS = {
        "on": {
            id: "204", type: "Mandat de recherche immobilière (location)", number: "MNDT-2026-000204",
            signedAt: ts(2026, 9, 24), end: ts(2027, 3, 24), on: true, history: [],
            email: "sandrine.eboa@example.com"
        },
        "renewed": {
            id: "302", type: "Mandat exclusif de vente", number: "MNDT-2026-000302",
            signedAt: ts(2025, 11, 29), end: ts(2027, 5, 29), on: true,
            history: [
                { renewedAt: ts(2026, 5, 29), until: ts(2026, 11, 29) },
                { renewedAt: ts(2026, 11, 29), until: ts(2027, 5, 29) }
            ],
            email: "c.mbarga@example.com"
        },
        "off": {
            id: "203", type: "Mandat exclusif de mise en location", number: "MNDT-2026-000203",
            signedAt: ts(2026, 12, 5), end: ts(2027, 6, 5), on: false, history: [],
            email: "e.tchoua@example.com"
        },
        "stopped": {
            id: "301", type: "Mandat exclusif de vente", number: "MNDT-2026-000301",
            signedAt: ts(2026, 12, 14), end: ts(2027, 6, 14), on: false, stopped: true, history: [],
            email: "r.essomba@example.com"
        },
        "stopped-agent": {
            id: "204", type: "Mandat de recherche immobilière (location)", number: "MNDT-2026-000204",
            signedAt: ts(2026, 9, 24), end: ts(2027, 3, 24), on: false, stopped: true, history: [],
            email: "sandrine.eboa@example.com"
        },
        "ended": {
            id: "313", type: "Mandat de recherche immobilière (location)", number: "MNDT-2026-000313",
            signedAt: ts(2026, 11, 14), end: ts(2027, 5, 14), on: false, ended: true, history: [],
            email: "b.ngo@example.com"
        }
    };

    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function $all(selector, root) {
        return Array.prototype.slice.call((root || document).querySelectorAll(selector));
    }

    function initSignPage() {
        var params = new URLSearchParams(window.location.search);
        var renewal = params.get("renewal");
        if (renewal === "on" || renewal === "1") {
            $all("[data-renewal-clause]").forEach(function (el) {
                el.hidden = false;
            });
        }
    }

    function initDocumentPage() {
        var params = new URLSearchParams(window.location.search);
        var renewal = params.get("renewal");
        var on = renewal !== "off" && renewal !== "0" && renewal !== "without";
        $all("[data-renewal-clause]").forEach(function (el) {
            el.hidden = !on;
        });
    }

    function initContractPage() {
        var params = new URLSearchParams(window.location.search);
        var stateName = params.get("state") || "on";
        var step = params.get("step") || "contract";
        if (["intro", "code", "contract"].indexOf(step) === -1) step = "contract";
        var stop = params.get("stop");
        var stopConfirm = stop === "1" || stop === "confirm" || stop === "open";
        var stopDone = stop === "done";
        var stopFailed = stop === "failed";
        var contract = CONTRACTS[stateName] || null;

        $all("[data-state-input]").forEach(function (input) {
            input.value = stateName;
        });

        var intro = $('[data-step="intro"]');
        var code = $('[data-step="code"]');
        var view = $('[data-step="contract"]');
        var progressBlock = $("[data-progress-block]");
        var progress = $("[data-progress]");
        var progressLabel = $("[data-progress-label]");
        var progressBar = $("[data-progress-bar]");

        function showStep(name) {
            if (intro) intro.hidden = name !== "intro";
            if (code) code.hidden = name !== "code";
            if (view) view.hidden = name !== "contract";
            var inSignIn = name !== "contract";
            if (progressBlock) progressBlock.hidden = !inSignIn;
            if (inSignIn) {
                var index = name === "code" ? 2 : 1;
                var text = "Étape " + index + " sur 2";
                if (progressLabel) progressLabel.textContent = text;
                if (progress) {
                    progress.setAttribute("aria-valuenow", String(index));
                    progress.setAttribute("aria-valuetext", text);
                }
                if (progressBar) progressBar.style.transform = "scaleX(" + (index === 2 ? "1" : "0.5") + ")";
            }
        }

        showStep(step);

        if (step === "code") {
            var email = contract ? contract.email : "sandrine.eboa@example.com";
            var masked = $("[data-masked-email]");
            if (masked) masked.textContent = maskEmail(email);
        }

        $all("[data-back-intro]").forEach(function (link) {
            link.href = "contract.html?step=intro&state=" + encodeURIComponent(stateName);
        });

        if (!contract) {
            var unavailable = $("[data-contract-unavailable]");
            var content = $("[data-contract-content]");
            if (unavailable) unavailable.hidden = false;
            if (content) content.hidden = true;
            return;
        }

        var badge = $("[data-renewal-badge]", view);
        var typeEl = $("[data-contract-type]", view);
        var numberEl = $("[data-contract-number]", view);
        var signedEl = $("[data-signed-at]", view);
        var validEl = $("[data-valid-until]", view);
        var historyRow = $("[data-history-row]", view);
        var historyLines = $("[data-history-lines]", view);
        var endedNote = $("[data-ended-note]", view);
        var stopSection = $("[data-stop-section]", view);
        var stopLinkRow = $("[data-stop-link-row]", view);
        var stopLink = $("[data-stop-link]", view);
        var stopForm = $("[data-stop-form]", view);
        var stopError = $("[data-stop-error]", view);
        var stopDate = $("[data-stop-date]", view);
        var stopCancel = $("[data-stop-cancel]", view);
        var stopState = $("[data-stop-state]", view);
        var flash = $("[data-stop-flash]", view);

        var effectiveOn = contract.on && !contract.stopped && !contract.ended && !stopDone;

        if (typeEl) typeEl.textContent = contract.type;
        if (numberEl) numberEl.textContent = contract.number;
        if (signedEl) signedEl.textContent = formatDate(contract.signedAt);
        if (validEl) validEl.textContent = formatDate(contract.end);
        if (badge) {
            badge.textContent = effectiveOn ? "Activé" : "Désactivé";
            badge.className = "status-tag" + (effectiveOn ? " status-tag--success" : "");
        }
        if (historyRow && historyLines) {
            var showHistory = contract.history.length > 0;
            historyRow.hidden = !showHistory;
            if (showHistory) {
                historyLines.textContent = contract.history.map(function (entry) {
                    return "Renouvelé le " + formatDate(entry.renewedAt) + " jusqu'au " + formatDate(entry.until);
                }).join("\n");
            }
        }
        if (endedNote) endedNote.hidden = !contract.ended;
        if (flash) {
            flash.hidden = !stopDone;
            if (stopDone) flash.focus();
        }

        var canStop = contract.on && !contract.stopped && !contract.ended && !stopDone;
        if (stopSection) {
            stopSection.hidden = !canStop;
            if (canStop) {
                var base = "contract.html?state=" + encodeURIComponent(stateName);
                if (stopLink) stopLink.href = base + "&stop=1#stop-title";
                if (stopCancel) stopCancel.href = base + "#stop-title";
                if (stopState) stopState.value = stateName;
                if (stopDate) stopDate.textContent = formatDate(contract.end);
                var confirming = stopConfirm || stopFailed;
                if (stopLinkRow) stopLinkRow.hidden = confirming;
                if (stopForm) stopForm.hidden = !confirming;
                if (stopError) stopError.hidden = !stopFailed;
            }
        }
    }

    window.addEventListener("load", function () {
        var page = document.body.getAttribute("data-page");
        if (page === "sign") initSignPage();
        if (page === "document") initDocumentPage();
        if (page === "contract") initContractPage();
    });
})();
