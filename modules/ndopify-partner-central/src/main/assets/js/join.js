/*
 * Ndopify Partner Central — "Rejoindre Ndopify" wizard (templates/join.html).
 * The server drives the wizard (JoinController): it renders one step at a time, validates what each step posts and
 * keeps the answers in the HTTP session. This script only enhances the current step's fields, and every step still
 * posts without it:
 * - phone numbers: intl-tel-input formats them and posts E.164 ("+237677123456");
 * - city: a type-ahead over GET /locations?type=CITY&q=… (slim-select), or the tenant's 200 most populated cities in
 *   a native <select> when slim-select is off or unavailable (window.NdUtil.locations, #406);
 * - neighbourhoods: the chosen city's, loaded from GET /locations?type=NEIGHBORHOOD&parent-id=…, at most 3 — chips
 *   with slim-select, a native multiple select without it;
 * - "Utiliser mon numéro WhatsApp" fills the Mobile Money field and locks it;
 * - "Suivant" stays inactive until every required field of the step is filled (the server still validates them);
 * - the review's submit button can't be pressed twice.
 * The profile page (templates/profile/edit.html) is enhanced the same way: one form, the same fields, plus the
 * biography's character counter ([data-char-counter]).
 */
(function () {
    "use strict";

    var MAX_NEIGHBORHOODS = 3;
    var MIN_CITY_SEARCH = 2;
    // The shared city/neighbourhood helper: slim-select, or the native selects when it is off or unavailable (#406).
    var LOCATIONS = window.NdUtil.locations;

    var PHONE_ERRORS = {
        1: "Cet indicatif de pays n'existe pas. Choisissez votre pays dans la liste.",
        2: "Ce numéro est trop court. Vérifiez qu'il ne manque pas de chiffre.",
        3: "Ce numéro est trop long. Vérifiez qu'il n'y a pas de chiffre en trop."
    };
    var PHONE_INVALID = "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 77 12 34 56";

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
        if (!errorEl) return;
        if (message) {
            errorEl.querySelector("[data-error-text]").textContent = message;
            errorEl.hidden = false;
            target.setAttribute("aria-invalid", "true");
        } else {
            errorEl.hidden = true;
            target.removeAttribute("aria-invalid");
        }
    }

    /* ---------- "Suivant" ---------- */
    // Source doc: a step's button stays inactive until its required fields are filled. aria-disabled (not the
    // disabled attribute) keeps it in the tab order, so its aria-describedby hint can still be reached.
    function setActive(button, active) {
        if (active) button.removeAttribute("aria-disabled");
        else button.setAttribute("aria-disabled", "true");
    }

    function isFilled(form, field) {
        if (field.type === "radio" || field.type === "checkbox") {
            return !!form.querySelector('input[name="' + field.name + '"]:checked');
        }
        if (field.multiple) return field.selectedOptions.length > 0;
        return field.value.trim() !== "";
    }

    /*
     * Keeps the step's [data-next] in sync with its [required] fields. Returns the refresh, for the changes no
     * input/change event reports (a value set by script, slim-select reloading its options).
     */
    function initNext(form) {
        var next = $("[data-next]", form);
        var fields = $all("[required]", form);
        if (!next || !fields.length) return function () {};

        function refresh() {
            setActive(next, fields.every(function (field) {
                return isFilled(form, field);
            }));
        }

        form.addEventListener("input", refresh);
        form.addEventListener("change", refresh);
        // Enter in a text field submits the form too: not while the step is incomplete.
        form.addEventListener("submit", function (event) {
            if (next.getAttribute("aria-disabled") === "true") event.preventDefault();
        });
        refresh();
        return refresh;
    }

    /* ---------- Phone fields ---------- */
    /*
     * Binds intl-tel-input to every phone field of the step once its utils.js is in. The visible input gives its
     * name to a hidden input carrying E.164, so the form posts exactly one value. Until then — or for good, if
     * utils.js can't load — the visible input keeps its name and posts what was typed: the server validates it.
     */
    function initPhones(form) {
        var inputs = $all('input[type="tel"][name]', form);
        if (!inputs.length) return Promise.resolve([]);

        return window.NdUtil.phoneReady().then(
            function (i18n) {
                return inputs.map(function (input) {
                    var name = input.getAttribute("name");
                    var hidden = document.createElement("input");
                    hidden.type = "hidden";
                    hidden.name = name;
                    input.removeAttribute("name");
                    input.insertAdjacentElement("afterend", hidden);
                    var phone = window.NdUtil.bindPhone(input, {
                        name: name,
                        value: input.value.trim(),
                        i18n: i18n,
                        // MTN Mobile Money and Orange Money accounts here are Cameroonian: locked to +237.
                        onlyCountries: name === "mobileMoneyNumber" ? ["cm"] : undefined
                    });
                    return { input: input, phone: phone, error: $("#" + input.id + "-error") };
                });
            },
            function () {
                $all("[data-phone-unavailable]", form).forEach(function (el) {
                    el.hidden = false;
                });
                return [];
            }
        );
    }

    function phoneError(field) {
        if (field.phone.isEmpty() || field.input.readOnly) return ""; // empty: the server's message
        if (field.phone.e164()) return "";
        return PHONE_ERRORS[field.phone.validationError()] || PHONE_INVALID;
    }

    /* ---------- Step: area ---------- */
    function initSector(form, refresh) {
        var url = form.getAttribute("data-locations-url");
        var citySelect = $("#cityId", form);
        var neighborhoodSelect = $("#neighborhoodIds", form);
        var group = $('[data-group="neighborhoodIds"]', form);
        var empty = $("[data-neighborhoods-empty]", form);
        var counter = $("[data-neighborhood-counter]", form);
        var status = $("[data-neighborhood-status]", form);
        var cityError = $("#cityId-error", form);
        var neighborhoodError = $("#neighborhoodIds-error", form);

        // The server rendered the chosen neighbourhoods only. Read them before the handle replaces the options.
        var initial = $all("option:checked", neighborhoodSelect).map(function (option) {
            return option.value;
        });

        function toOption(location, selected) {
            return { value: String(location.id), text: location.name, selected: !!selected };
        }

        var city = LOCATIONS.select(citySelect, {
            url: url,
            placeholderText: "Choisissez une ville",
            ariaLabel: "Ville principale d'intervention",
            searchPlaceholder: "Tapez le nom de votre ville…"
        }, {
            // Thousands of cities: the server searches them (accent-insensitive prefix), not the browser.
            search: function (search) {
                if (search.trim().length < MIN_CITY_SEARCH) {
                    return Promise.reject("Tapez au moins " + MIN_CITY_SEARCH + " lettres.");
                }
                return LOCATIONS.search(url, { type: "CITY", q: search.trim(), limit: 20 }).then(
                    function (locations) {
                        return locations.map(function (location) {
                            return toOption(location, String(location.id) === citySelect.value);
                        });
                    },
                    function () {
                        return Promise.reject("Recherche impossible pour le moment. Réessayez.");
                    }
                );
            }
        });
        var neighborhoods = LOCATIONS.select(neighborhoodSelect, {
            url: url,
            placeholderText: "Choisissez vos quartiers",
            ariaLabel: "Quartiers",
            maxSelected: MAX_NEIGHBORHOODS,
            closeOnSelect: false
        });

        function selected() {
            return neighborhoods.values();
        }

        // slim-select applies setData() asynchronously: a fresh list passes its own count.
        function updateCounter(announceIt, count) {
            if (count === undefined) count = selected().length;
            counter.textContent = count + " sur " + MAX_NEIGHBORHOODS + " sélectionné" + (count > 1 ? "s" : "");
            if (announceIt && count === MAX_NEIGHBORHOODS) {
                announce(status, "Vous avez choisi " + MAX_NEIGHBORHOODS + " quartiers, le maximum.");
            }
        }

        // Each city change loads that city's neighbourhoods once; typing then filters them in the browser.
        var pending = 0;

        function loadNeighborhoods(keep) {
            var cityId = city.value();
            var request = ++pending;
            empty.hidden = !!cityId;
            group.hidden = !cityId;
            if (!cityId) {
                neighborhoods.setOptions([], []);
                updateCounter(false, 0);
                refresh();
                return;
            }
            neighborhoods.showNotice(LOCATIONS.LOADING_NEIGHBORHOODS);
            neighborhoods.setEnabled(false);
            updateCounter(false, keep.length);
            // The loading notice emptied a complete selection: "Suivant" follows at once.
            refresh();
            LOCATIONS.neighborhoods(url, cityId).then(
                function (locations) {
                    if (request !== pending) return; // the city changed again meanwhile
                    if (locations.length || keep.length) neighborhoods.setOptions(locations, keep);
                    else neighborhoods.showNotice(LOCATIONS.EMPTY_NEIGHBORHOODS);
                    neighborhoods.setEnabled(true);
                    refresh();
                    updateCounter(false, keep.length);
                },
                function () {
                    if (request !== pending) return;
                    neighborhoods.setOptions([], keep);
                    neighborhoods.setEnabled(true);
                    refresh();
                    setFieldError(neighborhoods.control, neighborhoodError, LOCATIONS.ERROR_NEIGHBORHOODS);
                }
            );
        }

        var loading = city.load();
        // The native loading notice replaces the chosen city: "Suivant" is inactive until the list is in.
        refresh();
        loading.then(
            function () {
                loadNeighborhoods(initial);
                refresh();
            },
            function () {
                // A failed city list is its field's error; the chosen city stays selectable and its neighbourhoods load.
                setFieldError(city.control, cityError, LOCATIONS.ERROR_CITIES);
                if (city.value()) loadNeighborhoods(initial);
                refresh();
            }
        );
        citySelect.addEventListener("change", function () {
            loadNeighborhoods([]);
            refresh();
            setFieldError(neighborhoods.control, neighborhoodError, "");
            setFieldError(city.control, cityError, "");
        });
        neighborhoodSelect.addEventListener("change", function () {
            // The list stays open after a pick: empty its search box, so the next neighbourhood can be typed at once.
            neighborhoods.search("");
            neighborhoods.focusSearch();
            updateCounter(true);
            refresh();
            if (selected().length) setFieldError(neighborhoods.control, neighborhoodError, "");
        });
    }

    /* ---------- Step: payment ---------- */
    function initSameAsWhatsapp(form, phones, refresh) {
        var same = $("#sameAsWhatsapp", form);
        var momo = phones.filter(function (field) {
            return field.input.id === "mobileMoneyNumber";
        })[0];
        var whatsapp = $("[data-whatsapp-number]", form);
        if (!same) return;

        function sync(moveFocus) {
            var input = momo ? momo.input : $("#mobileMoneyNumber", form);
            var number = whatsapp.getAttribute("data-e164");
            // Checked, the server takes the WhatsApp number from the session: the field just shows it.
            if (same.checked) {
                if (momo) momo.phone.set(number);
                else input.value = number;
                setFieldError(input, $("#mobileMoneyNumber-error", form), "");
            } else if (moveFocus) {
                input.focus();
            }
            input.readOnly = same.checked;
            refresh();
        }

        same.addEventListener("change", function () {
            sync(true);
        });
        sync(false);
    }

    /* ---------- Character counters ---------- */
    // "120 sur 500 caractères" under a textarea with a maxlength, kept in sync as the agent types.
    function initCounters(form) {
        $all("[data-char-counter]", form).forEach(function (field) {
            var counter = document.getElementById(field.getAttribute("data-char-counter"));
            var max = field.getAttribute("maxlength");
            if (!counter || !max) return;
            field.addEventListener("input", function () {
                counter.textContent = field.value.length + " sur " + max + " caractères";
            });
        });
    }

    /* ---------- Page ---------- */
    function initJoin() {
        var form = $("[data-join-form]");
        if (!form) return; // the confirmation

        // Enter in a dropdown's search box picks a result; it mustn't submit the step.
        form.addEventListener("keydown", function (event) {
            if (event.key === "Enter" && event.target.closest(".iti__dropdown-content, .ss-search")) {
                event.preventDefault();
            }
        });

        var refresh = initNext(form);
        var phones = [];
        initPhones(form).then(function (fields) {
            phones = fields;
            initSameAsWhatsapp(form, phones, refresh);
        });
        // Shown numbers (review, "Utiliser mon numéro WhatsApp") in the international format, once utils.js is in.
        window.NdUtil.phoneReady().then(function () {
            $all("[data-phone], [data-whatsapp-number]").forEach(function (el) {
                el.textContent = window.NdUtil.formatPhone(el.textContent.trim());
            });
        }, function () {
            /* E.164 stays readable */
        });

        if ($("#cityId", form)) initSector(form, refresh);
        initCounters(form);

        form.addEventListener("submit", function (event) {
            // A number intl-tel-input can't read would reach the server empty: say why here instead.
            var invalid = null;
            phones.forEach(function (field) {
                var message = phoneError(field);
                setFieldError(field.input, field.error, message);
                if (message && !invalid) invalid = field;
            });
            if (invalid) {
                event.preventDefault();
                invalid.input.focus();
                return;
            }

            var submit = $("[data-submit]", form);
            if (submit) {
                if (submit.getAttribute("aria-disabled") === "true") {
                    event.preventDefault();
                    return;
                }
                submit.setAttribute("aria-disabled", "true");
                submit.setAttribute("data-label", submit.textContent);
                submit.textContent = submit.getAttribute("data-busy-label") || "Envoi en cours…";
                announce($("[data-sending]", form),
                    submit.getAttribute("data-busy-status") || "Envoi de votre candidature en cours.");
            }
        });
    }

    // Back from the next page restores this one from the cache: the submit button must work again.
    window.addEventListener("pageshow", function (event) {
        var submit = $("[data-submit]");
        if (!event.persisted || !submit || !submit.hasAttribute("data-label")) return;
        submit.removeAttribute("aria-disabled");
        submit.textContent = submit.getAttribute("data-label");
    });

    document.addEventListener("DOMContentLoaded", function () {
        var page = document.body.getAttribute("data-page");
        if (page === "join" || page === "profile-edit") initJoin();
    });
})();
