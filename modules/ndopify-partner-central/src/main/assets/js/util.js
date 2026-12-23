/*
 * Ndopify Partner Central — shared helpers, exposed as window.NdUtil.
 * Load after intlTelInput.min.js and before the page scripts that use it (e.g. join.js).
 *
 * Phone numbers (DESIGN.md › Form fields › Phone number): intl-tel-input does the work. Its utils.js
 * (libphonenumber) formats as you type, validates, and produces E.164 ("+237677123456") — the only format
 * phone numbers are stored or sent in. Nothing here re-implements that logic.
 */
(function () {
    "use strict";

    // Same version as ndopify-website. jsDelivr, not cdnjs: cdnjs lists 25.11.2 but serves none of its files.
    var ITI_BUILD = "https://cdn.jsdelivr.net/npm/intl-tel-input@25.11.2/build/js/";
    var DEFAULT_COUNTRY = "cm";
    // Cameroon first, then its CEMAC neighbours — same order as ndopify-website.
    var COUNTRY_ORDER = ["cm", "ga", "cg", "td", "cf", "gq"];

    var ready = null;

    /*
     * Loads intl-tel-input's utils.js and its French translations, once per page.
     * Resolves with the translations; formatting, validation and E.164 are available after that.
     * If utils.js cannot be loaded the promise rejects, and phone fields can't be validated.
     */
    function phoneReady() {
        if (!window.intlTelInput) return Promise.reject(new Error("intl-tel-input is not loaded"));
        if (!ready) {
            var utils = window.intlTelInput.attachUtils(function () {
                return import(ITI_BUILD + "utils.js");
            });
            var i18n = import(ITI_BUILD + "i18n/fr/index.js")
                .then(function (module) {
                    return module.default;
                })
                .catch(function () {
                    return {}; // English country names are an acceptable fallback.
                });
            ready = Promise.all([utils || Promise.resolve(), i18n]).then(function (results) {
                return results[1];
            });
        }
        return ready;
    }

    function utils() {
        return window.intlTelInput && window.intlTelInput.utils;
    }

    /* Any spelling of a number ("6 77 12 34 56", "+237 677-12-34-56", "00237…") → E.164, or "" if invalid. */
    function toE164(value, country) {
        var u = utils();
        if (!u || !value) return "";
        if (!u.isValidNumber(value, country || DEFAULT_COUNTRY)) return "";
        return u.formatNumber(value, country || DEFAULT_COUNTRY, u.numberFormat.E164);
    }

    /* E.164 → "+237 6 77 12 34 56" for display. Returns the input unchanged if utils.js isn't loaded. */
    function formatPhone(e164) {
        var u = utils();
        if (!u || !e164) return e164 || "";
        return u.formatNumber(e164, null, u.numberFormat.INTERNATIONAL);
    }

    /*
     * Turns a type="tel" input into an intl-tel-input field. Call after phoneReady() has resolved.
     *   options.name           name of the hidden input (in the input's form) that carries the E.164 value; the caller
     *                          creates it, and the visible input must have no name, so the form posts one value only
     *   options.value          initial number, in E.164
     *   options.onlyCountries  e.g. ["cm"] to lock the country (the dropdown is then hidden)
     *   options.i18n           translations resolved by phoneReady()
     * The hidden input is kept in sync on every change, not only on native submit, so script-driven flows read it too.
     */
    function bindPhone(input, options) {
        options = options || {};
        var locked = options.onlyCountries && options.onlyCountries.length === 1;
        var iti = window.intlTelInput(input, {
            initialCountry: locked ? options.onlyCountries[0] : DEFAULT_COUNTRY,
            onlyCountries: options.onlyCountries || [],
            countryOrder: COUNTRY_ORDER,
            allowDropdown: !locked,
            separateDialCode: true,
            strictMode: true,
            validationNumberTypes: ["MOBILE"],
            i18n: options.i18n || {}
        });
        var hidden = input.form && input.form.querySelector('input[type="hidden"][name="' + options.name + '"]');

        function e164() {
            var u = utils();
            if (!u || !iti.isValidNumberPrecise()) return "";
            return iti.getNumber(u.numberFormat.E164);
        }

        function sync() {
            if (hidden) hidden.value = e164();
        }

        input.addEventListener("input", sync);
        input.addEventListener("countrychange", sync);

        // intl-tel-input keeps the last search text when the country list reopens, so a second search is
        // typed after it ("FranceCameroun") and finds nothing. Start each opening with an empty search.
        input.addEventListener("open:countrydropdown", function () {
            var search = iti.ui && iti.ui.searchInput;
            if (!search || !search.value) return;
            search.value = "";
            search.dispatchEvent(new Event("input"));
        });
        if (options.value) iti.setNumber(options.value);
        sync();

        return {
            iti: iti,
            e164: e164,
            isEmpty: function () {
                return input.value.trim() === "";
            },
            // libphonenumber's reason for an invalid number, as a utils.validationError code (TOO_SHORT, …).
            validationError: function () {
                return iti.getValidationError();
            },
            set: function (value) {
                iti.setNumber(value || "");
                sync();
            }
        };
    }

    /*
     * An amount as a page shows it (#292): "500", "150K", "1,25M", "1,5G". K keeps at most one decimal, M and G
     * two, half-up, trailing zeros dropped; the unit is the smallest whose rounded value reads under 1000
     * ("1M", never "1000K"). Integer scaling, so no double rounding drifts at a boundary.
     * The caller adds the currency (the tenant's, from the body's or form's data-currency) and passes the tenant's
     * decimal separator (its data-decimal-separator), so an English tenant's page keeps its dot.
     */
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

    /*
     * Whole numbers as typed (#845): "150 000" (DESIGN.md › Values: an edited amount is shown in full). Digits are
     * grouped by thousands, capped at [maxDigits], and the caret stays after the same digit. bindNumber is the shared
     * typing behavior; bindAmount also groups a server-rendered digits/spaces value on load and leaves an invalid one
     * ("-500", "abc") as typed. On DOMContentLoaded every editable input marked data-kind="amount" is bound by
     * bindAmount, so no page script binds a money field itself; surfaces call NdUtil.bindNumber directly.
     */
    var MAX_AMOUNT_DIGITS = 12;

    function digitsOf(value) {
        return String(value || "").replace(/\D/g, "").replace(/^0+(?=\d)/, "");
    }

    function formatNumber(digits) {
        return digits ? Number(digits).toLocaleString("fr-FR") : "";
    }

    function bindNumber(input, maxDigits) {
        if (!input) return;
        input.addEventListener("input", function () {
            var caretDigits = digitsOf(input.value.slice(0, input.selectionStart)).length;
            var formatted = formatNumber(digitsOf(input.value).slice(0, maxDigits));
            var pos = 0;
            for (var seen = 0; pos < formatted.length && seen < caretDigits; pos++) {
                if (/\d/.test(formatted.charAt(pos))) seen++;
            }
            input.value = formatted;
            input.setSelectionRange(pos, pos);
        });
    }

    function bindAmount(input) {
        if (!input) return;
        if (/^[\d\s\u00a0\u202f]*$/.test(input.value)) {
            input.value = formatNumber(digitsOf(input.value).slice(0, MAX_AMOUNT_DIGITS));
        }
        bindNumber(input, MAX_AMOUNT_DIGITS);
    }

    function bindMarkedAmounts() {
        Array.prototype.forEach.call(document.querySelectorAll('[data-kind="amount"]'), function (input) {
            if (input.disabled || input.readOnly) return;
            bindAmount(input);
        });
    }

    document.addEventListener("DOMContentLoaded", bindMarkedAmounts);

    function maskEmail(email) {
        var parts = String(email || "").split("@");
        if (parts.length !== 2) return email;
        var name = parts[0];
        var visible = name.length <= 2 ? name.charAt(0) : name.slice(0, 2);
        return visible + "•••@" + parts[1];
    }

    /*
     * The property-type rules the three pages that ask them share (offer-property.html, find-property.html,
     * mandate/edit.html). The server's Kotlin rule sets are the source of truth (OfferPropertyRules, FindPropertyRules,
     * MandateEditRules); these tables only mirror them, so no script keeps a fourth copy.
     *
     * Per type: the categories it is offered under for a rental and for a sale ([]: never offered), and the
     * follow-up questions it asks — rooms, parkings, furniture, area, counts (a building's étages and unités).
     * - A residential type asks no surface; rooms unless it is a studio or a room; parkings (a room included);
     *   furniture on both projects; its documents on a sale.
     * - A commercial type asks its surface and, on a sale, its documents.
     * - A building and a plot of land are sold only. A building asks its étages, its unités and its surface; a plot
     *   of land its surface (required on a sale).
     * Documents: every sale asks them, optional, several or none; a rental never asks them.
     */
    var PROPERTY_RULES = {
        ROOM: {
            rental: ["RESIDENTIAL"], sale: [],
            rooms: false, parkings: true, furniture: true, area: false, counts: false
        },
        STUDIO: {
            rental: ["RESIDENTIAL"], sale: ["RESIDENTIAL"],
            rooms: false, parkings: true, furniture: true, area: false, counts: false
        },
        APARTMENT: {
            rental: ["RESIDENTIAL"], sale: ["RESIDENTIAL"],
            rooms: true, parkings: true, furniture: true, area: false, counts: false
        },
        HOUSE: {
            rental: ["RESIDENTIAL"], sale: ["RESIDENTIAL"],
            rooms: true, parkings: true, furniture: true, area: false, counts: false
        },
        VILLA: {
            rental: ["RESIDENTIAL"], sale: ["RESIDENTIAL"],
            rooms: true, parkings: true, furniture: true, area: false, counts: false
        },
        DUPLEX: {
            rental: ["RESIDENTIAL"], sale: ["RESIDENTIAL"],
            rooms: true, parkings: true, furniture: true, area: false, counts: false
        },
        RETAIL: {
            rental: ["COMMERCIAL"], sale: ["COMMERCIAL"],
            rooms: false, parkings: false, furniture: false, area: true, counts: false
        },
        OFFICE: {
            rental: ["COMMERCIAL"], sale: ["COMMERCIAL"],
            rooms: false, parkings: false, furniture: false, area: true, counts: false
        },
        INDUSTRIAL: {
            rental: ["COMMERCIAL"], sale: ["COMMERCIAL"],
            rooms: false, parkings: false, furniture: false, area: true, counts: false
        },
        BUILDING: {
            rental: [], sale: ["COMMERCIAL"],
            rooms: false, parkings: false, furniture: false, area: true, counts: true
        },
        LAND: {
            rental: [], sale: ["RESIDENTIAL", "COMMERCIAL"],
            rooms: false, parkings: false, furniture: false, area: true, counts: false
        }
    };

    // The three documents a sale may declare (TitleDocumentType, ndopify-dto), in form order.
    var PROPERTY_DOCUMENTS = [
        { value: "LAND_TITLE", label: "Titre foncier" },
        { value: "SURVEY_PLAN", label: "Plan de bornage" },
        { value: "CERTIFICATE_OF_OWNERSHIP", label: "Certificat de propriété" }
    ];

    function propertyRule(type) {
        return Object.prototype.hasOwnProperty.call(PROPERTY_RULES, type) ? PROPERTY_RULES[type] : null;
    }

    // The categories a type is offered under, for a sale when listingType is SALE, for a rental otherwise. An empty
    // list means the project never offers the type (a building and a plot of land are sold only). Exported twice, as
    // `categories` and `offers`: the pages read it to list the fitting types, and to test whether a project still
    // offers a stored one.
    function typeCategories(type, listingType) {
        var rule = propertyRule(type);
        if (!rule) return [];
        return (listingType === "SALE" ? rule.sale : rule.rental).slice();
    }

    // Whether [field] is asked for this type: rooms, parkings, furniture, area, counts. A building's counts are
    // asked on a sale only; every other question is the same on both projects.
    function typeAsks(type, listingType, field) {
        var rule = propertyRule(type);
        if (!rule) return false;
        if (field === "counts") return rule.counts && listingType === "SALE";
        return !!rule[field];
    }

    // A sale asks its ownership documents (optional, several or none); a rental never asks any.
    function asksDocuments(listingType) {
        return listingType === "SALE";
    }

    /*
     * The city and neighbourhood fields (#406), shared by join.js (also /profile), find-property.js, offer-property.js
     * and mandate.js so that no page keeps its own copy. Two paths, one behaviour:
     *
     * - slim-select enhances the two native <select>s (a server-searched city type-ahead, chips for the
     *   neighbourhoods) — what the pages did before;
     * - the native path is taken when the deployment switched slim-select off (the `slim-select` meta reads
     *   "false"), when the library is not loaded (CDN blocked or slow, or a browser too old to parse its bundle) and
     *   when its constructor throws. The <select>s then work on their own: the city list a JSON fetch, the
     *   neighbourhood list another, the chosen values kept.
     *
     * A missing meta means on, so a page rendered without the advice keeps slim-select. `select()` returns one handle
     * over either path, and each page keeps its own wiring (empty hint, counter, "Suivant", field errors, city change):
     *   load()                     city list: native fetches the 200 most populated cities after a loading notice,
     *                              slim resolves at once and searches the server instead
     *   setOptions(rows, keep)      rows [{id, name}] in order; the `keep` values stay selected, as an extra option
     *                              when the list doesn't hold them (a chosen city or neighbourhood outside the caps)
     *   showNotice(text)            one placeholder of that text (a list loading, a city with no neighbourhood): never
     *                              a selection, so a required multiple select it empties is not filled
     *   setEnabled(on)              native: a data-loading attribute, never the disabled attribute, which would drop
     *                              the field from the POST; slim: enable()/disable()
     *   values(), value()           the selection
     *   search(), focusSearch(), isOpen()   slim only; no-ops on the native path
     * The caps: 50 locations per request (LocationController's limit), a short page ends the paging, 20 pages at most
     * for the cities (1 000), the 200 most populated of them offered, 4 pages for a city's neighbourhoods (200).
     */
    var LOCATION_PAGE_SIZE = 50;
    var LOCATION_CITY_PAGES = 20;
    var LOCATION_CITY_LIMIT = 200;
    var LOCATION_NEIGHBORHOOD_PAGES = 4;

    var LOADING_CITIES = "Chargement des villes…";
    var LOADING_NEIGHBORHOODS = "Chargement des quartiers…";
    var EMPTY_NEIGHBORHOODS = "Aucun quartier répertorié dans cette ville.";
    var ERROR_CITIES = "Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page.";
    var ERROR_NEIGHBORHOODS = "Nous ne pouvons pas charger les quartiers pour l'instant. Rechargez la page.";

    /* GET /locations with the server's parameter names (q, id, parent-id, type, limit, offset). Rejects, never throws. */
    function locationSearch(url, params) {
        if (typeof window.fetch !== "function") return Promise.reject(new Error("fetch is not available"));
        var query = new URLSearchParams();
        Object.keys(params).forEach(function (key) {
            [].concat(params[key]).forEach(function (value) {
                query.append(key, value);
            });
        });
        return window.fetch(url + "?" + query.toString(), {
            headers: { Accept: "application/json" },
            credentials: "same-origin"
        }).then(function (response) {
            if (!response.ok) throw new Error("GET /locations: " + response.status);
            return response.json();
        }).then(function (body) {
            return (body && body.locations) || [];
        });
    }

    /* Every location matching params, a page of 50 at a time until a short page or the cap (a city holds many). */
    function locationSearchAll(url, params, maxPages) {
        var all = [];

        function page(index) {
            var paging = { limit: LOCATION_PAGE_SIZE, offset: index * LOCATION_PAGE_SIZE };
            return locationSearch(url, Object.assign(paging, params)).then(function (rows) {
                all = all.concat(rows);
                return rows.length === LOCATION_PAGE_SIZE && index + 1 < maxPages ? page(index + 1) : all;
            });
        }

        return page(0);
    }

    // Accent- and case-insensitive, so "ekelle" matches "Ngoa-Ekellé" and the city tie-break is alphabetical.
    function fold(text) {
        return String(text).normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
    }

    /* The largest cities first, equal populations by name. */
    function compareCities(a, b) {
        if (b.population !== a.population) return b.population - a.population;
        var left = fold(a.name);
        var right = fold(b.name);
        return left < right ? -1 : (left > right ? 1 : 0);
    }

    function locationCities(url) {
        return locationSearchAll(url, { type: "CITY" }, LOCATION_CITY_PAGES).then(function (rows) {
            return rows.slice().sort(compareCities).slice(0, LOCATION_CITY_LIMIT);
        });
    }

    function locationNeighborhoods(url, cityId) {
        return locationSearchAll(
            url,
            { type: "NEIGHBORHOOD", "parent-id": cityId },
            LOCATION_NEIGHBORHOOD_PAGES
        );
    }

    /* The switch is an operations lever: off means the native path, whatever the library says. */
    function slimGiven() {
        var meta = document.querySelector('meta[name="slim-select"]');
        if (meta && meta.getAttribute("content") === "false") return false;
        return typeof window.SlimSelect === "function";
    }

    /* The options a select was rendered with: their labels, for the chosen values a fetched list doesn't hold. */
    function renderedOptions(select) {
        var texts = {};
        var chosen = [];
        Array.prototype.forEach.call(select.options, function (option) {
            if (!option.value) return;
            texts[option.value] = option.textContent;
            if (option.selected) chosen.push(option.value);
        });
        return { texts: texts, chosen: chosen };
    }

    /* The native path: the <select> is the field, filled from the fetches, with the chosen values kept. */
    function nativeLocationSelect(select, settings) {
        var max = settings.maxSelected || 0;
        var rendered = renderedOptions(select);
        var previous = rendered.chosen.slice();

        function chosenValues() {
            return Array.prototype.filter.call(select.options, function (option) {
                return option.selected && option.value !== "";
            }).map(function (option) {
                return option.value;
            });
        }

        function render(options) {
            select.innerHTML = "";
            options.forEach(function (option) {
                var el = document.createElement("option");
                el.value = option.value;
                el.textContent = option.text;
                if (option.disabled) el.disabled = true;
                if (option.selected) el.selected = true;
                select.appendChild(el);
            });
            select.disabled = false;
            previous = chosenValues();
        }

        var handle = {
            native: true,
            slim: null,
            control: select,

            load: function () {
                handle.showNotice(LOADING_CITIES);
                return locationCities(settings.url).then(function (rows) {
                    handle.setOptions(rows, rendered.chosen);
                }, function (error) {
                    // The chosen city stays selectable, so the field can still be posted; the page shows the error.
                    handle.setOptions([], rendered.chosen);
                    throw error;
                });
            },

            setOptions: function (rows, keep) {
                keep = keep || [];
                var options = [];
                if (!select.multiple) {
                    options.push({ value: "", text: settings.placeholderText || "", selected: keep.length === 0 });
                }
                rows.forEach(function (row) {
                    options.push({
                        value: String(row.id),
                        text: row.name,
                        selected: keep.indexOf(String(row.id)) !== -1
                    });
                });
                // A chosen value outside the fetched list stays an option, labelled as the server rendered it.
                keep.forEach(function (value) {
                    var listed = rows.some(function (row) {
                        return String(row.id) === String(value);
                    });
                    if (!listed) options.push({ value: String(value), text: rendered.texts[value] || value, selected: true });
                });
                render(options);
            },

            showNotice: function (text) {
                // A notice is never a selection: a single select shows its text as the placeholder ("" until a
                // choice), a multiple select leaves its selection empty, the text a disabled row of its list box.
                render([{ value: "", text: text, disabled: true, selected: !select.multiple }]);
            },

            setEnabled: function (on) {
                // Never the disabled attribute: a disabled <select> is dropped from the POST and can't be focused.
                if (on) select.removeAttribute("data-loading");
                else select.setAttribute("data-loading", "");
            },

            values: chosenValues,
            value: function () {
                return select.value;
            },
            search: function () {},
            focusSearch: function () {},
            isOpen: function () {
                return false;
            }
        };

        if (max) {
            // At most `max` picks: the extra ones are reverted, diffed against the previous selection, so a phone's
            // picker reporting the whole set at once leaves `max` selected too. Registered before the page's own
            // listener, which then counts the reverted selection.
            select.addEventListener("change", function () {
                var now = chosenValues();
                if (now.length > max) {
                    var added = now.filter(function (value) {
                        return previous.indexOf(value) === -1;
                    });
                    var extra = added.slice(Math.max(0, max - previous.length));
                    Array.prototype.forEach.call(select.options, function (option) {
                        if (option.selected && extra.indexOf(option.value) !== -1) option.selected = false;
                    });
                    now = chosenValues();
                }
                previous = now;
            });
        }

        return handle;
    }

    /* The slim-select path: the library's combobox over the same <select>, which is what the form posts. */
    function slimLocationSelect(select, settings, events) {
        var rendered = renderedOptions(select);
        var slim = new window.SlimSelect({
            select: select,
            settings: Object.assign({
                searchPlaceholder: "Rechercher…",
                searchText: "Aucun résultat",
                searchingText: "Recherche…",
                resultsText: "{count} résultat(s)",
                removeText: "Retirer",
                deselectText: "Effacer",
                maxValuesMessage: "{number} sélectionnés",
                // The dropdown stays anchored under the field on phones too, instead of a full-screen modal.
                modal: "off",
                openPosition: "down",
                contentLocation: select.parentNode
            }, settings),
            events: Object.assign({
                searchFilter: function (option, search) {
                    return fold(option.text).indexOf(fold(search)) !== -1;
                }
            }, events)
        });
        var control = slim.render.main.main;
        control.setAttribute("aria-describedby", select.getAttribute("aria-describedby"));
        select.removeAttribute("aria-describedby");
        // An error the server rendered on the <select> belongs to the visible control now.
        if (select.getAttribute("aria-invalid") === "true") control.setAttribute("aria-invalid", "true");

        return {
            native: false,
            slim: slim,
            control: control,
            load: function () {
                return Promise.resolve();
            },
            setOptions: function (rows, keep) {
                keep = keep || [];
                var options = rows.map(function (row) {
                    return { value: String(row.id), text: row.name, selected: keep.indexOf(String(row.id)) !== -1 };
                });
                if (!select.multiple) {
                    options.unshift({ value: "", text: settings.placeholderText || "", placeholder: true });
                }
                keep.forEach(function (value) {
                    var listed = rows.some(function (row) {
                        return String(row.id) === String(value);
                    });
                    if (!listed) {
                        options.push({ value: String(value), text: rendered.texts[value] || value, selected: true });
                    }
                });
                slim.setData(options);
            },
            showNotice: function (text) {
                slim.setData([{ value: "", text: text, placeholder: true }]);
                slim.disable();
            },
            setEnabled: function (on) {
                if (on) slim.enable();
                else slim.disable();
            },
            values: function () {
                return (slim.getSelected() || []).map(String);
            },
            value: function () {
                return select.value;
            },
            search: function (text) {
                slim.search(text);
            },
            focusSearch: function () {
                // Back in the search box, unless slim-select keeps the keyboard closed (phones: focusSearch is off).
                if (slim.settings && slim.settings.isOpen && slim.settings.focusSearch) slim.render.searchFocus();
            },
            isOpen: function () {
                return !!(slim.settings && slim.settings.isOpen);
            }
        };
    }

    /*
     * A form's submit button, once pressed: disabled and relabelled, so the form can't be posted twice.
     */
    function guardSubmit(form, label) {
        if (!form) return;
        var button = form.querySelector('[type="submit"]');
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

    /*
     * The field's one handle, whatever path it takes. A library that throws while enhancing it is the native path,
     * the same code a deployment with the switch off runs.
     */
    function locationSelect(select, settings, events) {
        settings = settings || {};
        if (slimGiven()) {
            try {
                return slimLocationSelect(select, settings, events);
            } catch (e) {
                // slim-select failed to start: fall through to the native <select>.
            }
        }
        return nativeLocationSelect(select, settings);
    }

    window.NdUtil = {
        guardSubmit: guardSubmit,
        phoneReady: phoneReady,
        bindPhone: bindPhone,
        toE164: toE164,
        formatPhone: formatPhone,
        maskEmail: maskEmail,
        compactNumber: compactNumber,
        bindNumber: bindNumber,
        propertyRules: {
            TYPES: PROPERTY_RULES,
            DOCUMENTS: PROPERTY_DOCUMENTS,
            categories: typeCategories,
            offers: typeCategories,
            asks: typeAsks,
            asksDocuments: asksDocuments
        },
        locations: {
            PAGE_SIZE: LOCATION_PAGE_SIZE,
            CITY_LIMIT: LOCATION_CITY_LIMIT,
            search: locationSearch,
            searchAll: locationSearchAll,
            cities: locationCities,
            neighborhoods: locationNeighborhoods,
            fold: fold,
            select: locationSelect,
            LOADING_CITIES: LOADING_CITIES,
            LOADING_NEIGHBORHOODS: LOADING_NEIGHBORHOODS,
            EMPTY_NEIGHBORHOODS: EMPTY_NEIGHBORHOODS,
            ERROR_CITIES: ERROR_CITIES,
            ERROR_NEIGHBORHOODS: ERROR_NEIGHBORHOODS
        }
    };
})();
