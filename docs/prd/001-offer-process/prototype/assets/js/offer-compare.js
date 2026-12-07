/*
 * PRD-001 #591 prototype enhancement — the signed price delta on the offer form.
 *
 * The asking figure and the static signed delta are part of the server-rendered page; this script only recomputes the
 * delta as A edits the rent/price field. It never changes the input's value: without JavaScript the asking figure and
 * the static signed delta stay, and the form posts the same value. The currency and the decimal separator come from the
 * body's data attributes (never a hard-coded "FCFA" or ",").
 */
(function () {
    "use strict";

    var body = document.body;
    if (!body || body.getAttribute("data-page") !== "offer-form") {
        return;
    }

    var nbsp = "\u00A0";
    var currency = (body.getAttribute("data-currency") || "FCFA").trim();
    var decimalSeparator = body.getAttribute("data-decimal-separator") || ",";

    function digits(value) {
        return (value || "").replace(/\D/g, "");
    }

    // The tenant's compact money: K with one decimal at most, M/G with two, trailing zeros dropped, half-up. The unit
    // is the smallest that reads under 1000, so 999 950 is 1M, never 1000K.
    function compact(amount) {
        if (amount < 1000) {
            return String(amount);
        }
        var decimals = 1;
        var unit = "K";
        var value = amount / 1000;
        if (amount >= 1000000000) {
            decimals = 2;
            unit = "G";
            value = amount / 1000000000;
        } else if (amount >= 1000000) {
            decimals = 2;
            unit = "M";
            value = amount / 1000000;
        }
        var factor = Math.pow(10, decimals);
        var rounded = Math.round(value * factor) / factor;
        if (rounded >= 1000) {
            if (unit === "K") {
                unit = "M";
            } else if (unit === "M") {
                unit = "G";
            }
            value = rounded / 1000;
            decimals = 2;
            factor = Math.pow(10, decimals);
            rounded = Math.round(value * factor) / factor;
        }
        var text = rounded.toFixed(decimals).replace(".", decimalSeparator).replace(/0+$/, "");
        if (text.slice(-decimalSeparator.length) === decimalSeparator) {
            text = text.slice(0, -decimalSeparator.length);
        }
        return text + unit;
    }

    function render(input, out) {
        var ask = parseInt(input.getAttribute("data-price-ask"), 10);
        var raw = digits(input.value);
        out.classList.remove("field__delta--below", "field__delta--above");
        if (!raw || !isFinite(ask) || ask <= 0) {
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
        var period = input.getAttribute("data-price-period") || "";
        var below = value < ask;
        out.textContent = (below ? "-" : "+") + compact(Math.abs(value - ask)) + nbsp + currency +
            (period ? " " + period : "");
        out.classList.add(below ? "field__delta--below" : "field__delta--above");
        out.hidden = false;
    }

    Array.prototype.slice.call(document.querySelectorAll("[data-price-input]")).forEach(function (input) {
        var field = input.closest(".field");
        var out = field ? field.querySelector("[data-price-delta]") : null;
        if (!out) {
            return;
        }
        input.addEventListener("input", function () {
            render(input, out);
        });
        // Keep the static signed delta in step with the value the page opened with.
        render(input, out);
    });
})();
