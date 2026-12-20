/*
 * Ndopify Partner Central — the mandate page (templates/mandate.html), its edit page (templates/mandate/edit.html),
 * its contract page (templates/mandate/contract.html) and the closing wizard (templates/mandate/close.html).
 * All work without this file: the forms post to their
 * controllers, "Annuler" opens its form through ?end=cancel, the closing page parses "240 000" or "240000", and the
 * edit page shows every follow-up question. This script only enhances them:
 * - mandate page: "Annuler le mandat" opens its form in place, "Retour" closes it; the form is checked before posting,
 *   with the server's messages; a button that posted is disabled ("Envoi…", "Annulation…"), so a double click doesn't
 *   post twice; the outcome of the last action gets the focus;
 * - mandate page, *Suivi des correspondances*: "Écarter" / "Annuler" toggle the confirmation in place (?dismiss= without
 *   JS), "Envoyer au client" and "Confirmer" can't post twice;
 * - edit page: the types of the chosen category only, the follow-up questions the shared rule table says the type
 *   asks (#304, window.NdUtil.propertyRules), each folded group's summary kept up to date, the Nationalité group
 *   opened on #nationality-group (#448, the contact card's Modifier), the neighbourhoods a
 *   slim-select over the mandate's city (GET /locations, at most 3) or a native multiple select without it,
 *   amounts formatted as typed, and the implied
 *   rate a sale's price makes (per m² for a plot, per unit for a building; display only);
 * - contract page: the visit fee formatted as typed, like the closing page's rent, and the commission's estimate
 *   updated as the rate is typed (display only);
 * - co-brokerage page: the new estimate previewed as the share is typed, from the saved offer (display only, the
 *   saved line never changes);
 * - closing page: the agreed rent formatted as typed, the same way;
 * - offer form page: the comment counter ("0 / 1 000"), the rent/price delta against the listing's ask (#591,
 *   display only) and the submit's busy state, so a double click can't save twice. Every page still posts
 *   without this file.
 * Ported from the prototype (46133897c^:docs/prototype/partner-central/assets/js/partner-central.js: initMandate, initMandateEdit).
 */
(function () {
    "use strict";

    var MAX_NEIGHBORHOODS = 3;
    // The shared city/neighbourhood helper: slim-select, or the native select when it is off or unavailable (#406).
    var LOCATIONS = window.NdUtil.locations;
    var SUMMARY_LENGTH = 40;
    // FindPropertyRules.MAX_AMOUNT_DIGITS: the server's bound on an amount, applied as it is typed.
    var MAX_AMOUNT_DIGITS = 12;
    // A surface is at most 1 000 000 m² (7 digits), as in the two wizards.
    var MAX_AREA_DIGITS = 7;

    /* ---------- Helpers ---------- */
    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function $all(selector, root) {
        return Array.prototype.slice.call((root || document).querySelectorAll(selector));
    }

    function announce(region, message) {
        if (!region) return;
        region.textContent = "";
        window.setTimeout(function () {
            region.textContent = message;
        }, 50);
    }

    function setFieldError(target, errorEl, message) {
        if (!errorEl || !target) return;
        if (message) {
            errorEl.querySelector("[data-error-text]").textContent = message;
            errorEl.hidden = false;
            target.setAttribute("aria-invalid", "true");
        } else {
            errorEl.hidden = true;
            target.removeAttribute("aria-invalid");
        }
    }

    // "150 000" → 150000; null when empty, NaN when not a positive whole number (spaces and dots as separators).
    function parseAmount(value) {
        var digits = String(value).replace(/[\s.  ]/g, "");
        if (!digits) return null;
        return /^\d+$/.test(digits) && parseInt(digits, 10) > 0 ? parseInt(digits, 10) : NaN;
    }

    // "3" → 3; null when empty, NaN when not a whole number.
    function parseCount(value) {
        var text = String(value || "").trim();
        if (!text) return null;
        return /^\d+$/.test(text) ? parseInt(text, 10) : NaN;
    }

    function formatNumber(amount) {
        return amount.toLocaleString("fr-FR");
    }

    function digitsOf(value) {
        return String(value || "").replace(/\D/g, "").replace(/^0+(?=\d)/, "");
    }

    // "240000" → "240 000": the digits grouped by thousands, capped like the server's amount (or [maxDigits]).
    function formatAmount(value, maxDigits) {
        var digits = digitsOf(value).slice(0, maxDigits || MAX_AMOUNT_DIGITS);
        return digits ? formatNumber(Number(digits)) : "";
    }

    // Regroups an amount's digits by thousands while typing, keeping the caret after the same digit.
    function bindAmount(input, maxDigits) {
        if (!input) return;
        // A value the server sent back as invalid ("abc", "5.5") stays as typed: its error is about that value.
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

    // The tenant's currency ("FCFA"), from the page's body (data-currency).
    function currency() {
        return document.body.getAttribute("data-currency") || "";
    }

    // The tenant's decimal separator ("," or "."), from the page's body (data-decimal-separator).
    function decimalSeparator() {
        return document.body.getAttribute("data-decimal-separator") || ",";
    }

    // 150000 → "150K FCFA / mois" for a rental, "150K FCFA" for a sale, as MandateEditRules.summaries renders it.
    function formatPrice(amount, sale) {
        return window.NdUtil.compactNumber(amount, decimalSeparator()) + "\u00a0" + currency() + (sale ? "" : " / mois");
    }

    // A form's submit button, once pressed: disabled and relabelled, so the form can't be posted twice.
    function guardSubmit(form, label) {
        if (!form) return;
        var button = $('[type="submit"]', form);
        if (!button) return;
        form.addEventListener("submit", function (event) {
            if (event.defaultPrevented) return;
            if (button.getAttribute("aria-disabled") === "true") {
                event.preventDefault();
                return;
            }
            button.setAttribute("aria-disabled", "true");
            button.textContent = label;
        });
    }

    /* ---------- mandate.html ---------- */
    function initMandate() {
        var flash = $("[data-mandate-flash]");
        if (flash) flash.focus();

        // "Voir tous les critères (n)" / "Masquer les critères".
        var more = $("[data-mandate-more]");
        if (more) {
            var moreLabel = $("[data-mandate-more-label]", more);
            var count = moreLabel.getAttribute("data-count");
            more.addEventListener("toggle", function () {
                moreLabel.textContent = more.open ? "Masquer les critères" : "Voir tous les critères (" + count + ")";
            });
        }

        initEnd();
        initMatches();
    }

    /* Suivi des correspondances: "Écarter" opens its confirmation in place, as ?dismiss= does without JS. */
    function initMatches() {
        var section = $("[data-matches-section]");
        if (!section) return;
        var flash = $("[data-match-flash]", section);
        if (flash) flash.focus();

        $all("[data-match]", section).forEach(function (item) {
            var actions = $("[data-match-actions]", item);
            var confirm = $("[data-match-confirm]", item);
            // Sent or answered: nothing to do on it.
            if (!actions || !confirm) return;

            $("[data-match-dismiss]", actions).addEventListener("click", function (event) {
                event.preventDefault();
                actions.hidden = true;
                confirm.hidden = false;
                $("[data-match-dismiss-confirmed]", confirm).focus();
            });
            $("[data-match-dismiss-cancel]", confirm).addEventListener("click", function (event) {
                event.preventDefault();
                confirm.hidden = true;
                actions.hidden = false;
                $("[data-match-dismiss]", actions).focus();
            });

            guardSubmit($("[data-match-send-form]", actions), "Envoi…");
            // The confirmation is the form itself (#628): guard it, not a nested form.
            guardSubmit(confirm, "Envoi…");
        });
    }

    /* Annuler: the button opens its form in place, as ?end=cancel does without JS. */
    function initEnd() {
        var end = $("[data-end]");
        if (!end) return;
        var buttons = $("[data-end-buttons]", end);
        var openers = $all("[data-end-open]", end);
        var opener = null;

        function formOf(mode) {
            return $('[data-end-form="' + mode + '"]', end);
        }

        function open(link) {
            opener = link;
            var mode = link.getAttribute("data-end-open");
            $all("[data-end-form]", end).forEach(function (form) {
                form.hidden = form.getAttribute("data-end-form") !== mode;
            });
            buttons.hidden = true;
            link.setAttribute("aria-expanded", "true");
            var first = $("input, textarea", formOf(mode));
            if (first) first.focus();
        }

        function close() {
            $all("[data-end-form]", end).forEach(function (form) {
                form.hidden = true;
            });
            buttons.hidden = false;
            openers.forEach(function (link) {
                link.setAttribute("aria-expanded", "false");
            });
            if (opener) opener.focus();
        }

        openers.forEach(function (link) {
            var form = formOf(link.getAttribute("data-end-open"));
            link.setAttribute("aria-expanded", form && !form.hidden ? "true" : "false");
            link.setAttribute("role", "button");
            link.addEventListener("click", function (event) {
                event.preventDefault();
                open(link);
            });
        });

        $all("[data-end-back]", end).forEach(function (back) {
            back.addEventListener("click", function (event) {
                event.preventDefault();
                close();
            });
        });

        // Opened by the server (?end=, or an error): focus its first invalid field, else its first field.
        $all("[data-end-form]", end).forEach(function (form) {
            if (form.hidden) return;
            opener = $('[data-end-open="' + form.getAttribute("data-end-form") + '"]', end);
            var invalid = $('[aria-invalid="true"] input, input[aria-invalid="true"], textarea[aria-invalid="true"]', form);
            (invalid || $("input, textarea", form)).focus();
        });

        var cancelForm = formOf("cancel");
        if (cancelForm) {
            var codes = $all('[name="cancellationCode"]', cancelForm);
            var fieldset = codes[0].closest("fieldset");
            var codeError = $("#cancellationCode-error", cancelForm);
            codes.forEach(function (radio) {
                radio.addEventListener("change", function () {
                    setFieldError(fieldset, codeError, null);
                });
            });
            cancelForm.addEventListener("submit", function (event) {
                if (!$('[name="cancellationCode"]:checked', cancelForm)) {
                    event.preventDefault();
                    setFieldError(fieldset, codeError, "Choisissez la raison de l'annulation.");
                    codes[0].focus();
                }
            });
            guardSubmit(cancelForm, "Annulation…");
        }
    }

    /* ---------- mandate/edit.html ---------- */
    function initMandateEdit() {
        var form = $("[data-edit-form]");
        if (!form) return;

        function checked(name) {
            var input = $('[name="' + name + '"]:checked', form);
            return input ? input.value : null;
        }

        // The checked choice's label, as the server wrote it (MandateLabels): no copy of the labels here.
        function checkedLabel(name) {
            var input = $('[name="' + name + '"]:checked', form);
            return input ? input.closest("label").textContent.trim() : null;
        }

        function group(name) {
            return $('[data-group="' + name + '"]', form);
        }

        // The property-type rule table shared by the three pages (#304): the Kotlin rule sets are the source of truth
        // (MandateEditRules, FindPropertyRules), this table mirrors them.
        var RULES = window.NdUtil.propertyRules;
        var sale = form.getAttribute("data-sale") === "true";
        var listingType = sale ? "SALE" : "RENTAL";
        var savedType = checked("propertyType");
        var savedCategory = checked("propertyCategory");
        // A stored rental type the rules no longer offer (a plot of land, #275, or a building, #304) stays visible and
        // checked in its saved usage while it is the saved answer; it is no longer offered once another type is picked.
        var savedLegacy = !sale && !!savedType && RULES.offers(savedType, "RENTAL").length === 0;
        var rateLine = $("[data-rate]", form);

        function typeFits(type, category) {
            return type === "ANY" || RULES.categories(type, listingType).indexOf(category) !== -1;
        }

        // A stored rental building is no longer offered; while it stays the saved answer it keeps the questions it had
        // as a rental — its surface, its furniture, no count (a sale's) nor parking.
        function savedRentalBuilding() {
            return !sale && savedType === "BUILDING" && checked("propertyType") === "BUILDING" &&
                checked("propertyCategory") === savedCategory;
        }

        /*
         * Whether a question applies to the type being chosen. "Indifférent" (a client's search) keeps the questions
         * of its usage: rooms, furniture and parking for a residential one, the surface for a commercial one — or for
         * any purchase, which may match a plot of land.
         */
        function asks(name) {
            var type = checked("propertyType");
            var category = checked("propertyCategory");
            if (name === "documents") return RULES.asksDocuments(listingType);
            if (name === "furnitureType" && savedRentalBuilding()) return true;
            // The group is furnitureType, the rule table's field furniture: map it once, for every branch below.
            var field = name === "furnitureType" ? "furniture" : name;
            if (!type || type === "ANY") {
                if (field === "area") return category === "COMMERCIAL" || sale;
                if (field === "counts") return false;
                return category === "RESIDENTIAL" &&
                    (field === "rooms" || field === "furniture" || field === "parkings");
            }
            return RULES.asks(type, listingType, field);
        }

        // Shows only the questions of the chosen type; a hidden one keeps its answer (the template posts it, the
        // server's rules decide) and never shows an error.
        function syncProperty() {
            var category = checked("propertyCategory");
            $all('[name="propertyType"]', form).forEach(function (input) {
                var label = input.closest("label");
                var keep = savedLegacy && input.value === savedType && input.checked && category === savedCategory;
                var fits = typeFits(input.value, category) || keep;
                label.hidden = !fits;
                if (!fits) input.checked = false;
            });
            // A building sold as a whole is asked its étages and its unités, and no room nor parking; its amenities
            // group (and its fields, without JS) is not on the page.
            var building = asks("counts");
            hide(group("rooms"), !asks("rooms"));
            hide(group("furnitureType"), !asks("furnitureType"));
            hide(group("parkings"), !asks("parkings"));
            hide(group("area"), !asks("area"));
            hide(group("documents"), !asks("documents"));
            hide(group("levels"), !building);
            hide(group("units"), !building);
            hide($("[data-edit-group=amenities]", form), building);
            syncRate();
        }

        function hide(el, hidden) {
            if (el) el.hidden = hidden;
        }

        // A sale's implied rate under the price (#304): price ÷ surface for a plot (per m²), price ÷ unités for a
        // building (per unit), rounded to the nearest 100. Display only, never posted; hidden for anything else.
        function syncRate() {
            if (!rateLine) return;
            var type = checked("propertyType");
            var price = parseAmount(form.elements.priceAmount.value);
            var land = sale && type === "LAND";
            var building = sale && type === "BUILDING";
            var divisor = land ? parseAmount(form.elements.area.value)
                : building ? parseCount(form.elements.units.value) : null;
            var rate = (land || building) && price > 0 && divisor > 0 ? Math.round((price / divisor) / 100) * 100 : 0;
            if (rate <= 0) {
                rateLine.hidden = true;
                rateLine.textContent = "";
                return;
            }
            rateLine.textContent = land
                ? "Soit ≈ " + window.NdUtil.compactNumber(rate, decimalSeparator()) + "\u00a0" + currency() +
                    "/m² pour " + formatNumber(divisor) + " m²"
                : "Soit ≈ " + window.NdUtil.compactNumber(rate, decimalSeparator()) + "\u00a0" + currency() +
                    "/unité pour " + divisor + (divisor > 1 ? " unités" : " unité");
            rateLine.hidden = false;
        }

        var neighborhoods = initNeighborhoods(form, syncSummaries);

        /* Each folded group shows its current value (MandateEditRules.summaries). */
        var SUMMARIES = {
            sector: function () {
                var names = neighborhoods.names();
                return names.length ? names.join(", ") : "Toute la ville";
            },
            property: function () {
                var parts = [checkedLabel("propertyType") || checkedLabel("propertyCategory")];
                var rooms = group("rooms") && !group("rooms").hidden && checked("rooms");
                if (rooms) parts.push(rooms + (rooms === "1" ? " chambre" : " chambres"));
                var levels = group("levels") && !group("levels").hidden && parseCount(form.elements.levels.value);
                if (levels > 0) parts.push(levels + (levels > 1 ? " étages" : " étage"));
                var units = group("units") && !group("units").hidden && parseCount(form.elements.units.value);
                if (units > 0) parts.push(units + (units > 1 ? " unités" : " unité"));
                // #304: a residential type has no surface, so a hidden one isn't summarised either.
                var area = group("area") && !group("area").hidden && parseAmount(form.elements.area.value);
                if (area > 0) parts.push(area + " m²");
                return parts.filter(Boolean).join(" · ");
            },
            amenities: function () {
                var count = $all('[name="amenities"]:checked', form).length;
                if (!count) return "Aucun critère";
                return count + (count > 1 ? " critères" : " critère");
            },
            budget: function () {
                var price = parseAmount(form.elements.priceAmount.value);
                var parts = [price > 0 ? formatPrice(price, sale) : "Montant à indiquer"];
                if (checked("movingPeriod")) parts.push(checkedLabel("movingPeriod"));
                // #445: a rental's lease term, "12 mois"; left out while none is chosen (a sale has no field).
                var lease = form.elements.leaseTerm;
                if (lease && lease.value) parts.push(lease.options[lease.selectedIndex].text);
                return parts.join(" · ");
            },
            comments: function () {
                var text = form.elements.comments.value.trim();
                if (!text) return "Aucune";
                return text.length > SUMMARY_LENGTH ? text.slice(0, SUMMARY_LENGTH) + "…" : text;
            },
            // #448: the chosen country's name as the server wrote it, or "Non renseignée".
            nationality: function () {
                var select = form.elements.nationality;
                var option = select && select.options[select.selectedIndex];
                return option && option.value ? option.textContent.trim() : "Non renseignée";
            }
        };

        function syncSummaries() {
            $all("[data-edit-group]", form).forEach(function (details) {
                var summary = SUMMARIES[details.getAttribute("data-edit-group")];
                if (summary) $("[data-group-value]", details).textContent = summary();
            });
        }

        // "150000" → "150 000" as it's typed; anything else is left for the server to refuse.
        var price = form.elements.priceAmount;
        price.addEventListener("input", function () {
            var amount = parseAmount(price.value);
            if (amount > 0) price.value = formatNumber(amount);
        });
        // The surface is grouped like the price (#304), capped at a usable surface.
        bindAmount(form.elements.area, MAX_AREA_DIGITS);

        form.addEventListener("change", function (event) {
            var name = event.target.name;
            if (name === "propertyCategory" || name === "propertyType") syncProperty();
            var error = $("#" + name + "-error", form);
            if (error) setFieldError(event.target.closest("fieldset") || event.target, error, null);
            syncRate();
            syncSummaries();
        });
        form.addEventListener("input", function (event) {
            var name = event.target.name;
            if (name === "priceAmount" || name === "area" || name === "units" || name === "levels") syncRate();
            syncSummaries();
        });
        guardSubmit(form, "Enregistrement…");

        syncProperty();
        syncSummaries();

        // A group with an error was opened by the server: focus its first invalid field.
        var invalid = $('[aria-invalid="true"]', form);
        if (invalid) {
            var input = invalid.matches("input, textarea, select") ? invalid : $("input, textarea, select", invalid);
            if (input) input.focus();
        } else if (window.location.hash === "#nationality-group") {
            // #448: reached from the contact card's Modifier, the Nationalité group opens on its select.
            var nationality = $("[data-edit-group=nationality]", form);
            if (nationality) {
                nationality.open = true;
                nationality.scrollIntoView({ block: "start" });
                form.elements.nationality.focus({ preventScroll: true });
            }
        }
    }

    /*
     * The mandate's neighbourhoods in its city (GET /locations, at most 3), chosen or removed: slim-select's chips
     * with the library, a native multiple select without it (#406, window.NdUtil.locations). Returns the chosen
     * names, for the sector's summary.
     */
    function initNeighborhoods(form, onChange) {
        var select = $("#neighborhoodIds", form);
        var counter = $("[data-neighborhood-counter]", form);
        var status = $("[data-neighborhood-status]", form);
        var error = $("#neighborhoodIds-error", form);

        // The server rendered the chosen neighbourhoods only: read them before the handle replaces the options.
        var initial = $all("option:checked", select).map(function (option) {
            return option.value;
        });

        function names() {
            return $all("option:checked", select).map(function (option) {
                return option.textContent.trim();
            });
        }

        function updateCounter(announceIt) {
            var count = names().length;
            counter.textContent = count + " sur " + MAX_NEIGHBORHOODS + " sélectionné" + (count > 1 ? "s" : "");
            if (announceIt && count === MAX_NEIGHBORHOODS) {
                announce(status, "Vous avez choisi " + MAX_NEIGHBORHOODS + " quartiers, le maximum.");
            }
        }

        var cityId = select.getAttribute("data-city-id");
        var url = form.getAttribute("data-locations-url");
        var neighborhoods = LOCATIONS.select(select, {
            url: url,
            placeholderText: "Toute la ville",
            ariaLabel: "Quartiers",
            maxSelected: MAX_NEIGHBORHOODS,
            closeOnSelect: false
        });

        select.addEventListener("change", function () {
            updateCounter(true);
            onChange();
            // A failed list flagged the visible control; any new selection answers it, even "Toute la ville" (none).
            setFieldError(neighborhoods.control, error, "");
        });

        if (cityId && url) {
            neighborhoods.showNotice(LOCATIONS.LOADING_NEIGHBORHOODS);
            neighborhoods.setEnabled(false);
            LOCATIONS.neighborhoods(url, cityId).then(
                function (locations) {
                    if (locations.length || initial.length) neighborhoods.setOptions(locations, initial);
                    else neighborhoods.showNotice(LOCATIONS.EMPTY_NEIGHBORHOODS);
                    neighborhoods.setEnabled(true);
                    // The folded sector summary follows the restored selection, never the loading row it replaced.
                    onChange();
                },
                function () {
                    neighborhoods.setOptions([], initial);
                    neighborhoods.setEnabled(true);
                    setFieldError(neighborhoods.control, error, LOCATIONS.ERROR_NEIGHBORHOODS);
                    onChange();
                }
            );
        }

        return { names: names };
    }

    /* ---------- mandate/close.html ---------- */

    // The agreed rent, the one field that takes an amount: "240000" and "240 000" both become "240 000".
    function initMandateClose() {
        bindAmount($("#finalPrice"));
    }

    /* ---------- mandate/contract.html ---------- */

    // The visit fee: "5000" becomes "5 000" as it is typed, like the closing page's rent.
    function initMandateContract() {
        bindAmount($("#visitFee"));
        initCommissionEstimate();
    }

    // The commission in money as the rate is typed: the rate (1..20, two decimals at most, a comma or a dot — what
    // MandateRates accepts) of the base the page renders (data-commission-base: a sale's price, a rental's rent × its
    // lease term). Hidden for an invalid rate, never "0 FCFA" nor "NaN"; the page renders none without a base.
    function initCommissionEstimate() {
        var input = $("#commissionRate");
        var estimate = $("[data-commission-estimate]");
        if (!input || !estimate) return;
        var base = Number(estimate.getAttribute("data-commission-base"));
        var amount = $("[data-commission-estimate-amount]", estimate);
        if (!(base > 0) || !amount) return;
        function render() {
            var typed = input.value.trim();
            var rate = /^\d{1,2}([.,]\d{1,2})?$/.test(typed) ? Number(typed.replace(",", ".")) : NaN;
            if (!(rate >= 1 && rate <= 20)) {
                estimate.hidden = true;
                return;
            }
            amount.textContent = window.NdUtil.compactNumber(Math.round(base * rate / 100), decimalSeparator()) +
                "\u00a0" + currency();
            estimate.hidden = false;
        }
        input.addEventListener("input", render);
        render();
    }

    /* ---------- mandate/co-brokerage.html (#440) ---------- */

    // The new estimate as the agent types, derived from the saved offer: current amount × typed rate ÷ current rate.
    // It is hidden for an empty or invalid value, and shows the typed share alone when the current share is 0 or
    // there is no current amount/base — never "0 FCFA" nor "NaN". The saved line never changes.
    function initMandateCoBrokerage() {
        var input = $("input[name=rate]");
        var panel = $("[data-co-brokerage-current]");
        var preview = $("[data-co-brokerage-preview]");
        if (!input || !panel || !preview) return;
        var currentAmount = panel.hasAttribute("data-current-amount-value")
            ? Number(panel.getAttribute("data-current-amount-value")) : null;
        var currentRate = panel.hasAttribute("data-current-rate-value")
            ? Number(panel.getAttribute("data-current-rate-value")) : null;
        var share = $("[data-preview-share]", preview);
        var amount = $("[data-preview-amount]", preview);
        function render() {
            var typed = input.value.trim();
            var rate = /^\d{1,2}$/.test(typed) ? Number(typed) : null;
            if (rate === null || rate > 50) {
                preview.hidden = true;
                return;
            }
            preview.hidden = false;
            share.textContent = rate + "\u00a0%";
            var value = currentAmount !== null && isFinite(currentAmount) && currentRate > 0 && rate > 0
                ? Math.round(currentAmount * rate / currentRate)
                : null;
            amount.hidden = value === null;
            if (value !== null) {
                amount.textContent = "\u00a0—\u00a0" + window.NdUtil.compactNumber(value, decimalSeparator()) +
                    "\u00a0" + currency();
            }
        }
        input.addEventListener("input", render);
        render();
    }

    /* ---------- offer/form.html (#514) ---------- */

    // #591: the signed delta of the rent/price against the listing's asking price, restated as A types. It only
    // rewrites the delta itself: the input's value (and what the form posts) never changes, and without this
    // script the server-rendered delta stays. The figure is formatted like the server's compactMoney: NdUtil's
    // compactNumber with the tenant's currency and decimal separator, read from the body's data attributes.
    // data-price-period already carries its leading space (" / mois", "" on a sale), so it is appended verbatim.
    function initOfferDelta() {
        $all("[data-price-input]").forEach(function (input) {
            var field = input.closest(".field");
            var out = field && $("[data-price-delta]", field);
            if (!out) return;
            var ask = parseInt(input.getAttribute("data-price-ask"), 10);
            var period = input.getAttribute("data-price-period") || "";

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
                out.textContent = (below ? "-" : "+") +
                    window.NdUtil.compactNumber(Math.abs(value - ask), decimalSeparator()) +
                    "\u00a0" + currency() + period;
                out.classList.add(below ? "field__delta--below" : "field__delta--above");
                out.hidden = false;
            }

            input.addEventListener("input", render);
            render();
        });
    }

    // The comment counter ("0 / 1 000"), the live delta (#591) and the submit's busy state. The form posts without
    // this script: it only prevents a double submit, which would create two drafts or two updates.
    function initOfferForm() {
        var textarea = $("#comment");
        var counter = $("[data-comment-counter]");
        if (textarea && counter) {
            function renderCount() {
                counter.textContent = formatNumber(textarea.value.length) + " / " + formatNumber(1000);
            }
            textarea.addEventListener("input", renderCount);
            renderCount();
        }

        var form = $("form[data-offer-form]");
        if (!form) return;
        form.addEventListener("submit", function () {
            if (form.hasAttribute("data-submitting")) return;
            form.setAttribute("data-submitting", "true");
            var status = $("[data-offer-saving]", form);
            if (status) status.hidden = false;
            var submit = $("[data-offer-submit]", form);
            if (submit) {
                submit.setAttribute("aria-disabled", "true");
                submit.disabled = true;
            }
        });

        initOfferDelta();
    }

    document.addEventListener("DOMContentLoaded", function () {
        var page = document.body.getAttribute("data-page");
        if (page === "mandate") initMandate();
        if (page === "mandate-edit") initMandateEdit();
        if (page === "mandate-close") initMandateClose();
        if (page === "mandate-contract") initMandateContract();
        if (page === "mandate-co-brokerage") initMandateCoBrokerage();
        if (page === "offer-form") initOfferForm();
    });
})();
