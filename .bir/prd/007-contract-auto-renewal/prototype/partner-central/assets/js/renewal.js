(function () {
    "use strict";

    var KEY = "npc.mandates.state";
    var DAY = 24 * 60 * 60 * 1000;
    var NOW = Date.now();

    function ts(year, month, day) {
        return new Date(year, month - 1, day, 12, 0, 0, 0).getTime();
    }

    var SEEDS = {
        "202": { status: "PENDING_APPROVAL", acceptedAt: ts(2026, 12, 19), requestedAt: ts(2026, 12, 22) },
        "203": { status: "APPROVED", acceptedAt: ts(2026, 11, 30), requestedAt: ts(2026, 12, 3), approvedAt: ts(2026, 12, 5) },
        "204": { status: "APPROVED", acceptedAt: ts(2026, 9, 20), requestedAt: ts(2026, 9, 22), approvedAt: ts(2026, 9, 24) },
        "301": { status: "APPROVED", acceptedAt: ts(2026, 12, 9), requestedAt: ts(2026, 12, 12), approvedAt: ts(2026, 12, 14) },
        "302": { status: "APPROVED", acceptedAt: ts(2025, 11, 24), requestedAt: ts(2025, 11, 26), approvedAt: ts(2025, 11, 29) },
        "313": {
            status: "CLOSED", acceptedAt: ts(2026, 11, 10), requestedAt: ts(2026, 11, 12), approvedAt: ts(2026, 11, 14),
            closedAt: ts(2026, 12, 22), finalPrice: 245000, dealOfferId: "8007", buyerApprovedAt: ts(2026, 12, 18),
            ownerApprovedAt: ts(2026, 12, 22), closedListingId: "4025", closedByMandate: "314"
        }
    };

    var RENEWAL = {
        "201": { on: false },
        "202": { on: true },
        "203": { on: false },
        "204": { on: true },
        "301": { on: false, stopped: true, stoppedBy: "customer" },
        "302": {
            on: true,
            history: [
                { renewedAt: ts(2026, 5, 29), until: ts(2026, 11, 29) },
                { renewedAt: ts(2026, 11, 29), until: ts(2027, 5, 29) }
            ]
        },
        "313": { on: true, ended: true }
    };

    function readStates() {
        try {
            return JSON.parse(window.sessionStorage.getItem(KEY)) || {};
        } catch (e) {
            return {};
        }
    }

    function writeStates(states) {
        try {
            window.sessionStorage.setItem(KEY, JSON.stringify(states));
        } catch (e) {
            return false;
        }
        return true;
    }

    function seed() {
        var states = readStates();
        var changed = false;
        Object.keys(SEEDS).forEach(function (id) {
            if (!states[id]) {
                states[id] = SEEDS[id];
                changed = true;
            }
        });
        if (changed) writeStates(states);
    }

    var LONG_DATE = new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "long", year: "numeric" });

    function formatDate(ms) {
        return LONG_DATE.format(new Date(ms)).replace(/[\s\u202f\u00a0]+/g, "\u00a0");
    }

    function addMonths(ms, months) {
        var d = new Date(ms);
        d.setMonth(d.getMonth() + months);
        return d.getTime();
    }

    function infoOf(id, stopDone) {
        var states = readStates();
        var st = states[id] || {};
        var cfg = RENEWAL[id] || { on: false };
        var on = cfg.on;
        if (st.autoRenewal != null) on = !!st.autoRenewal;
        if (st.renewalStopped) on = false;
        var stopped = !!cfg.stopped || !!st.renewalStopped || !!stopDone;
        var ended = !!cfg.ended || st.status === "CLOSED" || st.status === "CANCELLED";
        var signed = !!st.approvedAt;
        var pending = st.status === "PENDING_APPROVAL";
        var status = st.status || (id === "201" ? "ASSIGNED" : "APPROVED");
        var duration = Number(st.durationMonths || 6);
        var history = cfg.history || [];
        var end = null;
        if (signed) {
            end = history.length ? history[history.length - 1].until : addMonths(st.approvedAt, duration);
        }
        return {
            on: on,
            effectiveOn: on && !stopped && !ended,
            stopped: stopped,
            stoppedBy: cfg.stoppedBy || st.renewalStoppedBy || (stopDone ? "agent" : null),
            ended: ended,
            signed: signed,
            pending: pending,
            status: status,
            duration: duration,
            end: end,
            history: history
        };
    }

    function durationSentence(months, on) {
        var text = "Le présent mandat est conclu pour une durée de " + months +
            " mois, à compter de la date de sa signature.";
        if (on) {
            text += " Il est renouvelé tacitement pour cette même durée à chaque échéance, sauf opposition de " +
                "l'une des parties notifiée avant\u00A0l'échéance.";
        }
        return text;
    }

    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function $all(selector, root) {
        return Array.prototype.slice.call((root || document).querySelectorAll(selector));
    }

    var COMMISSION_ERROR = "Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.";

    function validCommission(value) {
        var typed = String(value).trim();
        if (!/^\d{1,2}([.,]\d{1,2})?$/.test(typed)) return false;
        var rate = Number(typed.replace(",", "."));
        return rate >= 1 && rate <= 20;
    }

    function initContractPage() {
        var params = new URLSearchParams(window.location.search);
        var id = params.get("id") || "201";
        if (params.get("state") === "unavailable") {
            var alert = $("[data-contract-unavailable]");
            if (alert) alert.hidden = false;
            $all(".page-intro, [data-contract-preview], [data-contract-form]").forEach(function (el) {
                el.hidden = true;
            });
            return;
        }
        var checkbox = $("[data-auto-renewal]");
        var select = $("#contractDuration");
        var clause = $("[data-preview-clause]");
        var input = $("#commissionRate");
        var error = $("[data-commission-error]");
        if (!checkbox || !select || !clause) return;

        var states = readStates();
        var st = states[id] || {};
        var cfg = RENEWAL[id] || { on: false };
        var checked = st.autoRenewal != null ? !!st.autoRenewal : !!cfg.on;
        var forced = params.get("renewal");
        if (forced === "1" || forced === "on") checked = true;
        if (forced === "0" || forced === "off") checked = false;
        checkbox.checked = checked;
        if (st.durationMonths) select.value = String(st.durationMonths);

        function renderClause() {
            clause.textContent = durationSentence(Number(select.value) || 6, checkbox.checked);
        }

        checkbox.addEventListener("change", renderClause);
        select.addEventListener("change", renderClause);
        renderClause();

        if (params.get("error") === "commission" || params.get("errors") === "commission") {
            if (input) {
                input.value = params.get("commission") || "25";
                input.setAttribute("aria-invalid", "true");
            }
            if (error) {
                var text = $("[data-error-text]", error);
                if (text) text.textContent = COMMISSION_ERROR;
                error.hidden = false;
            }
        }

        var form = $("[data-contract-form]");
        if (form) {
            form.addEventListener("submit", function () {
                if (input && error && !validCommission(input.value)) return;
                var latest = readStates();
                var next = latest[id] || {};
                next.autoRenewal = checkbox.checked;
                next.durationMonths = Number(select.value) || 6;
                latest[id] = next;
                writeStates(latest);
            });
        }
    }

    function initMandatePage() {
        var section = $("[data-terms-section]");
        if (!section || section.hidden) return;
        var params = new URLSearchParams(window.location.search);
        var id = params.get("id");
        if (!id) return;
        var stop = params.get("stop");
        var stopDone = stop === "done";
        var stopConfirm = stop === "1" || stop === "confirm" || stop === "open";
        var stopFailed = stop === "failed";

        var badge = $("[data-renewal-badge]", section);
        var historyRow = $("[data-renewal-history]", section);
        var historyLines = $("[data-renewal-history-lines]", section);
        var validUntil = $("[data-terms-valid-until]", section);
        var endedNote = $("[data-renewal-ended-note]", section);
        var stopBlock = $("[data-renewal-stop]", section);
        var stopLinkRow = $("[data-renewal-stop-link-row]", section);
        var stopLink = $("[data-renewal-stop-link]", section);
        var stopForm = $("[data-renewal-stop-form]", section);
        var stopError = $("[data-renewal-stop-error]", section);
        var stopDate = $("[data-renewal-stop-date]", section);
        var stopCancel = $("[data-renewal-stop-cancel]", section);
        var stopId = stopForm ? stopForm.querySelector('input[name="id"]') : null;
        var flash = $("[data-renewal-flash]", section);
        var focused = false;

        function apply() {
            var info = infoOf(id, stopDone);
            var signedRow = $("[data-terms-signed]", section);
            var signed = info.signed || (signedRow && !signedRow.hidden);
            if (badge) {
                badge.textContent = info.effectiveOn ? "Activé" : "Désactivé";
                badge.className = "status-tag" + (info.effectiveOn ? " status-tag--success" : "");
            }
            if (historyRow && historyLines) {
                var showHistory = signed && info.history.length > 0;
                historyRow.hidden = !showHistory;
                if (showHistory) {
                    historyLines.textContent = info.history.map(function (entry) {
                        return "Renouvelé le " + formatDate(entry.renewedAt) + " jusqu'au " + formatDate(entry.until);
                    }).join("\n");
                }
            }
            if (signed && info.end != null && validUntil) {
                validUntil.textContent = formatDate(info.end);
            }
            if (endedNote) endedNote.hidden = !(info.ended && signed);
            if (flash) {
                flash.hidden = !stopDone;
                if (stopDone && !focused) {
                    focused = true;
                    flash.focus();
                }
            }
            if (stopBlock) {
                var canStop = signed && info.effectiveOn && !info.ended && info.status !== "CLOSED" &&
                    info.status !== "CANCELLED";
                stopBlock.hidden = !canStop;
                if (canStop) {
                    var base = "mandate.html?id=" + encodeURIComponent(id);
                    if (stopLink) stopLink.href = base + "&stop=1#stop-title";
                    if (stopCancel) stopCancel.href = base + "#stop-title";
                    if (stopId) stopId.value = id;
                    if (stopDate && info.end != null) stopDate.textContent = formatDate(info.end);
                    var confirming = stopConfirm || stopFailed;
                    if (stopLinkRow) stopLinkRow.hidden = confirming;
                    if (stopForm) stopForm.hidden = !confirming;
                    if (stopError) stopError.hidden = !stopFailed;
                }
            }
        }

        apply();
        if (typeof MutationObserver !== "undefined") {
            var observer = new MutationObserver(function (records) {
                var relevant = records.some(function (record) {
                    var target = record.target;
                    return target && target.matches &&
                        target.matches("[data-terms-signed], [data-terms-valid], [data-terms-default-hint], " +
                            "dl.review, [data-terms-requested]");
                });
                if (relevant) window.setTimeout(apply, 0);
            });
            observer.observe(section, { attributes: true, attributeFilter: ["hidden"], subtree: true });
        }
    }

    seed();

    window.addEventListener("load", function () {
        var page = document.body.getAttribute("data-page");
        if (page === "mandate-contract") initContractPage();
        if (page === "mandate") initMandatePage();
    });
})();
