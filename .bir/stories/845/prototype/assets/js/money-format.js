/*
 * PROTOTYPE #845 — the shared formatter for every editable money field.
 *
 * One marker (`data-kind="amount"`) and one helper: the production change moves mandate.js's bindAmount into
 * util.js and binds every [data-kind="amount"] input once (mandate.js, listing.js, find-property.js and
 * offer-property.js stop carrying their own copies). This file stands in for that shared binding on the state
 * pages, so any amount field can be typed into live: `5000` → `5 000` (AC1, AC2). Production's page-scripts
 * fixtures assert the same result per page, plus the build-time guard (AC3).
 *
 * - Digits are grouped by thousands as they are typed, the caret staying after the same digit.
 * - Amounts keep their 12-digit cap (FindPropertyRules.MAX_AMOUNT_DIGITS).
 * - A value the server sent back as invalid ("-500", "abc") stays as typed on load: its error is about that
 *   value, and the server's validation is unchanged.
 * - Percentages, counts, surfaces, GPS coordinates and verification codes carry no data-kind="amount": the
 *   script never touches them.
 *
 * The offer form's price delta (#591) is NOT part of this story; a small mirror of mandate.js's initOfferDelta
 * is included only so typing on the offer-form state pages keeps the delta coherent with the field.
 */
(function () {
    "use strict";

    var MAX_AMOUNT_DIGITS = 12;

    function digitsOf(value) {
        return String(value || "").replace(/\D/g, "").replace(/^0+(?=\d)/, "");
    }

    // "5000" → "5 000": the digits grouped by thousands, capped like the server's amount (or [maxDigits]).
    function formatAmount(value, maxDigits) {
        var digits = digitsOf(value).slice(0, maxDigits || MAX_AMOUNT_DIGITS);
        return digits ? Number(digits).toLocaleString("fr-FR") : "";
    }

    // Regroups an amount's digits while typing, keeping the caret after the same digit.
    function bindAmount(input, maxDigits) {
        if (!input) return;
        // A value the server sent back as invalid ("-500", "abc") stays as typed on load.
        if (/^[\d\s\u00a0\u202f]*$/.test(input.value)) input.value = formatAmount(input.value, maxDigits);
        input.addEventListener("input", function () {
            var caretDigits = digitsOf(input.value.slice(0, input.selectionStart)).length;
            var formatted = formatAmount(input.value, maxDigits);
            var pos = 0;
            for (var seen = 0; pos < formatted.length && seen < caretDigits; pos++) {
                if (/\d/.test(formatted.charAt(pos))) seen++;
            }
            input.value = formatted;
            input.setSelectionRange(pos, pos);
        });
    }

    /* ---------- existing #591 delta preview, mirrored from mandate.js for the offer-form state pages ---------- */

    function compactNumber(value, decimalSeparator) {
        var separator = decimalSeparator || ",";
        var n = Math.abs(Math.round(Number(value) || 0));
        var sign = Number(value) < 0 ? "-" : "";
        var units = [["K", 3, 1], ["M", 6, 2], ["G", 9, 2]];
        if (n < 1000) return sign + String(n);
        for (var i = 0; i < units.length; i++) {
            var suffix = units[i][0], shift = units[i][1], decimals = units[i][2];
            var factor = Math.pow(10, decimals);
            var scaled = Math.round(n * factor / Math.pow(10, shift));
            if (scaled < 1000 * factor || i === units.length - 1) {
                return sign + (scaled / factor).toFixed(decimals).replace(/\.?0+$/, "").replace(".", separator) + suffix;
            }
        }
    }

    function bindOfferDelta(input) {
        var field = input.closest(".field");
        var out = field && field.querySelector("[data-price-delta]");
        if (!out) return;
        var ask = parseInt(input.getAttribute("data-price-ask"), 10);
        var period = input.getAttribute("data-price-period") || "";
        var currency = document.body.getAttribute("data-currency") || "";
        var separator = document.body.getAttribute("data-decimal-separator") || ",";

        function render() {
            out.classList.remove("field__delta--below", "field__delta--above");
            var raw = String(input.value || "").replace(/\D/g, "");
            if (!raw || !(ask > 0)) {
                out.hidden = true;
                out.textContent = "";
                return;
            }
            var value = parseInt(raw, 10);
            if (value === ask) {
                out.hidden = true;
                out.textContent = "";
                return;
            }
            var below = value < ask;
            out.textContent = (below ? "-" : "+") + compactNumber(Math.abs(value - ask), separator) +
                "\u00a0" + currency + period;
            out.classList.add(below ? "field__delta--below" : "field__delta--above");
            out.hidden = false;
        }

        input.addEventListener("input", render);
        render();
    }

    window.NdAmount = {
        MAX_DIGITS: MAX_AMOUNT_DIGITS,
        format: formatAmount,
        bind: bindAmount
    };

    function init() {
        Array.prototype.forEach.call(document.querySelectorAll('input[data-kind="amount"]'), function (input) {
            bindAmount(input, MAX_AMOUNT_DIGITS);
        });
        Array.prototype.forEach.call(document.querySelectorAll("input[data-price-input]"), bindOfferDelta);
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", init);
    } else {
        init();
    }
})();
