/*
 * Ndopify Partner Central — the city and neighbourhood steps without slim-select (#406).
 *
 * PROTOTYPE. The five location steps (Trouver un bien › secteur, Proposer un bien › adresse, Rejoindre › secteur,
 * profile/edit, mandate/edit) keep rendering the plain <select>s of their templates; slim-select only upgrades them.
 * When it is switched off for a deployment (ndopify.partner-central.slim-select.enabled=false), when its script is
 * blocked, slow or unreadable, the selects must work on their own. This file is that native path, and the mock of
 * GET /v1/locations the prototype needs; production's page scripts carry the same behaviour (see the plan).
 *
 * The prototype switch: ?slim=off on any of the five pages adds <meta name="slim-select" content="false"> before
 * the page scripts run (see each page's head), so the page takes this path exactly as a deployment with the setting
 * off would, or a browser where the library never loaded. With the switch absent (or ?slim=on) nothing changes:
 * slim-select still upgrades the fields. ?slim=off also accepts the sample states documented in README.md:
 *   &city=none     no city chosen yet (empty hint, hidden neighbourhood group)
 *   &city=small    a small town outside the 200 cities chosen, its neighbourhoods still offered
 *   &city=empty    a city with no recorded neighbourhood
 *   &locations=loading | &locations=error | &neighborhoods=loading | &neighborhoods=error
 *   &neighbors=3   three neighbourhoods chosen (counter and the announced maximum)
 *
 * DESIGN.md is the token source: this file adds no styling of its own. The multiple select is styled as an ordinary
 * list box in rejoindre.css, next to .input / .select.
 */
(function () {
    "use strict";

    // The server's caps (SearchLocationResponse): the 200 most populated cities, the 200 neighbourhoods of a city.
    var CITY_LIMIT = 200;
    var NEIGHBORHOOD_LIMIT = 200;
    var DELAY_MS = 450;

    var LOADING_CITIES = "Chargement des villes…";
    var LOADING_NEIGHBORHOODS = "Chargement des quartiers…";
    var EMPTY_NEIGHBORHOODS = "Aucun quartier répertorié dans cette ville.";
    var ERROR_CITIES = "Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page.";
    var ERROR_NEIGHBORHOODS = "Nous ne pouvons pas charger les quartiers pour l'instant. Rechargez la page.";

    /*
     * PROTOTYPE: the tenant's cities, largest first, with the neighbourhoods of each. A shortened stand-in for the
     * 200 the endpoint returns — the order, the population tie-break and the caps are what this story reviews.
     * Yaoundé and Douala come first so that their neighbourhood ids stay 1xxx and 2xxx (the ids the wizards' samples
     * already save: 2007 is Bonapriso, 2001 Akwa, 2006 Bonanjo).
     * Akom II is far below the 200 most populated cities: it is never offered, only shown as an already-chosen city
     * (the `?city=small` sample). Mouanko has no recorded neighbourhood (the `?city=empty` sample).
     */
    var CITY_TABLE = [
        {
            id: 2220957, name: "Yaoundé", population: 3700000, quarters: [
                "Bastos", "Biyem-Assi", "Emana", "Ekounou", "Essos", "Etoudi", "Mendong", "Melen", "Mimboman",
                "Mvan", "Mvog-Mbi", "Ngoa-Ekellé", "Nkolbisson", "Nsam", "Odza", "Omnisport", "Santa Barbara"
            ]
        },
        {
            id: 2232593, name: "Douala", population: 3900000, quarters: [
                "Akwa", "Bali", "Bepanda", "Bonabéri", "Bonamoussadi", "Bonanjo", "Bonapriso", "Deïdo", "Kotto",
                "Logbessou", "Logpom", "Makepe", "Ndokoti", "Village", "Japoma"
            ]
        },
        { id: 3001, name: "Bamenda", population: 500000, quarters: ["Mankon", "Mile 4", "Nkwen", "Ntarikon", "Up Station"] },
        { id: 3002, name: "Bafoussam", population: 450000, quarters: ["Djeleng", "Kamkop", "Tamdja", "Tougang"] },
        { id: 3003, name: "Garoua", population: 400000, quarters: ["Djamboutou", "Plateau", "Poumpoumré", "Roumdé Adjia"] },
        { id: 3004, name: "Maroua", population: 350000, quarters: ["Djarengol", "Domayo", "Doualaré", "Kakataré"] },
        { id: 3005, name: "Ngaoundéré", population: 300000, quarters: ["Baladji", "Bamyanga", "Dang", "Mbideng"] },
        { id: 3006, name: "Bertoua", population: 250000, quarters: ["Béka", "Mokolo", "Nkolbikon", "Tigaza"] },
        { id: 3007, name: "Kumba", population: 220000, quarters: ["Buea Road", "Fiango", "Kosala", "Mabanda"] },
        { id: 3008, name: "Limbe", population: 180000, quarters: ["Bota", "Down Beach", "Mile 2", "Mile 4"] },
        { id: 3009, name: "Buea", population: 160000, quarters: ["Bomaka", "Bonduma", "Great Soppo", "Molyko"] },
        { id: 3010, name: "Nkongsamba", population: 120000, quarters: ["Bare", "Ekang", "Nlonako", "Ville"] },
        { id: 3011, name: "Ebolowa", population: 100000, quarters: ["Angalé", "Ebolowa-Si", "Mvog-Betsi", "Nko'ovos"] },
        { id: 3012, name: "Kribi", population: 95000, quarters: ["Afan-Mabé", "Centre", "Dombé", "Mpangou"] },
        // Equal populations: the list breaks the tie by name (Dschang before Foumban).
        { id: 3013, name: "Foumban", population: 90000, quarters: ["Centre", "Kouekong", "Mfomakap", "Njinka"] },
        { id: 3014, name: "Dschang", population: 90000, quarters: ["Centre", "Foto", "Ngui", "Payong"] },
        { id: 3015, name: "Édéa", population: 80000, quarters: ["Centre", "Dibamba", "Ewodi", "Pongo"] },
        { id: 3016, name: "Mbalmayo", population: 75000, quarters: ["Akon", "Centre", "Nkolafamba", "Zamakoe"] },
        { id: 3017, name: "Bafia", population: 70000, quarters: ["Bafia-Si", "Centre", "Kiki", "Omeng"] },
        { id: 3018, name: "Bafang", population: 65000, quarters: ["Babouantou", "Bakou", "Banéka", "Centre"] },
        { id: 3019, name: "Meiganga", population: 60000, quarters: ["Centre", "Garga", "Lombou", "Nganha"] },
        { id: 3020, name: "Guider", population: 55000, quarters: ["Bibémé", "Centre", "Djalingo", "Lam"] },
        { id: 3021, name: "Sangmélima", population: 50000, quarters: ["Centre", "Efoulan", "Mvog-Nam"] },
        { id: 3022, name: "Tiko", population: 45000, quarters: ["Centre", "Likomba", "Mudeka"] },
        { id: 3023, name: "Mora", population: 40000, quarters: ["Centre", "Djafga", "Kolofata Road"] },
        { id: 3024, name: "Yabassi", population: 35000, quarters: ["Centre", "Ndoktou", "Yabassi-Si"] },
        { id: 3025, name: "Mouanko", population: 12000, quarters: [] },
        {
            id: 3099, name: "Akom II", population: 9000, outside: true,
            quarters: ["Akom II centre", "Mintom", "Nkolembou"]
        }
    ];

    var cities = [];
    var neighborhoods = [];
    CITY_TABLE.forEach(function (city, index) {
        cities.push({ id: city.id, name: city.name, population: city.population, outside: !!city.outside });
        city.quarters.forEach(function (name, position) {
            neighborhoods.push({
                id: (index + 1) * 1000 + position + 1, parentId: city.id, name: name
            });
        });
    });

    var citiesById = {};
    cities.forEach(function (city) {
        citiesById[city.id] = city;
    });
    var neighborhoodsById = {};
    neighborhoods.forEach(function (neighborhood) {
        neighborhoodsById[neighborhood.id] = neighborhood;
    });

    /* ---------- The prototype switch ---------- */
    function metaSaysOff() {
        var meta = document.querySelector('meta[name="slim-select"]');
        return !!meta && meta.getAttribute("content") === "false";
    }

    /*
     * The native path: the deployment switched slim-select off, or the library never loaded (CDN blocked, slow, or
     * an old browser that can't parse it). Either way the <select>s must work, and nothing may throw.
     */
    function native() {
        return metaSaysOff() || !window.SlimSelect;
    }

    function params() {
        return new URLSearchParams(window.location.search);
    }

    function sample() {
        var query = params();
        return {
            city: query.get("city"),
            locations: query.get("locations"),
            neighborhoods: query.get("neighborhoods"),
            neighbors: query.get("neighbors")
        };
    }

    /*
     * The sample states are read once, when this file runs, before any page script can rewrite the URL (?etape=… on
     * the wizards replaces the query string). A list that loads later still knows which state it is in.
     */
    var SAMPLE = sample();

    /* ---------- Mock GET /v1/locations ---------- */
    function later(rows) {
        return new Promise(function (resolve) {
            window.setTimeout(function () {
                resolve(rows);
            }, DELAY_MS);
        });
    }

    function never() {
        return new Promise(function () {
            // A frozen loading state, for the prototype's review.
        });
    }

    function failure() {
        return new Promise(function (_, reject) {
            window.setTimeout(function () {
                reject(new Error("PROTOTYPE"));
            }, DELAY_MS);
        });
    }
    // Largest first, equal populations by name.
    function byPopulation(a, b) {
        return (b.population - a.population) || a.name.localeCompare(b.name, "fr");
    }

    function searchCities() {
        var state = SAMPLE;
        if (state.locations === "loading") return never();
        if (state.locations === "error") return failure();
        return later(cities.filter(function (city) {
            return !city.outside;
        }).sort(byPopulation).slice(0, CITY_LIMIT));
    }

    function searchNeighborhoods(cityId) {
        var state = SAMPLE;
        if (state.neighborhoods === "loading") return never();
        if (state.neighborhoods === "error") return failure();
        return later(neighborhoods.filter(function (neighborhood) {
            return neighborhood.parentId === Number(cityId);
        }).sort(function (a, b) {
            return a.name.localeCompare(b.name, "fr");
        }).slice(0, NEIGHBORHOOD_LIMIT));
    }

    function cityByName(name) {
        return cities.filter(function (city) {
            return city.name === name;
        })[0] || null;
    }

    function neighborhoodIds(cityId, names) {
        return neighborhoods.filter(function (neighborhood) {
            return neighborhood.parentId === Number(cityId) && (names || []).indexOf(neighborhood.name) !== -1;
        }).map(function (neighborhood) {
            return neighborhood.id;
        });
    }

    /* ---------- Rendering the native <select>s ---------- */
    function setOptions(select, options) {
        select.innerHTML = "";
        options.forEach(function (option) {
            var el = document.createElement("option");
            el.value = option.value;
            el.textContent = option.text;
            if (option.disabled) el.disabled = true;
            if (option.selected) el.selected = true;
            select.appendChild(el);
        });
        // The field never locks: the rest of the step stays usable while a list loads or fails.
        select.disabled = false;
    }

    function placeholderOption(text, selected) {
        return { value: "", text: text, disabled: true, selected: selected !== false };
    }

    function announce(region, message) {
        if (!region) return;
        region.textContent = "";
        window.setTimeout(function () {
            region.textContent = message;
        }, 50);
    }

    function setFieldError(target, error, message) {
        if (!error) return;
        if (message) {
            error.querySelector("[data-error-text]").textContent = message;
            error.hidden = false;
            target.setAttribute("aria-invalid", "true");
        } else {
            error.hidden = true;
            target.removeAttribute("aria-invalid");
        }
    }

    function chosen(select) {
        return Array.prototype.filter.call(select.options, function (option) {
            return option.selected && !option.disabled;
        }).map(function (option) {
            return Number(option.value);
        }).filter(Boolean);
    }

    /*
     * Turns the step's two native <select>s into the working fields: the city list (its placeholder, the loading
     * sentence, the chosen city kept after the 200), the neighbourhood list (name order, the chosen ones kept, the
     * loading sentence, the empty city), the counter and its announcement, the city change that empties the
     * neighbourhoods, and the field errors that a failed fetch shows.
     *
     * opts: citySelect, neighborhoodSelect, group, empty, counter, status, cityError, neighborhoodError,
     *       multiple, max, city, neighborhoods, placeholderCity, placeholderNeighborhood,
     *       validateCity, validateNeighborhoods, onLoaded(rows), onChange()
     */
    function mount(opts) {
        var state = SAMPLE;
        var citySelect = opts.citySelect;
        var neighborhoodSelect = opts.neighborhoodSelect;
        var multiple = !!opts.multiple;
        var max = opts.max || 3;
        var cityId = 0;
        var previous = [];
        var firstLoad = true;

        var savedCityId = Number(opts.city) || 0;
        var savedNeighborhoods = (opts.neighborhoods || []).map(Number);
        var fixedCityId = Number(opts.fixedCityId) || 0;

        // The prototype's sample states, on top of the answers the page already has.
        if (fixedCityId) {
            // A page whose city can't change (mandate/edit): only the neighbourhood samples apply.
            savedCityId = fixedCityId;
            savedNeighborhoods = (opts.neighborhoods || []).map(Number);
        } else if (state.city === "none") {
            savedCityId = 0;
            savedNeighborhoods = [];
        } else if (state.city === "small") {
            savedCityId = 3099;
            // Akom II's first neighbourhood, whatever its generated id.
            savedNeighborhoods = neighborhoods.filter(function (neighborhood) {
                return neighborhood.parentId === 3099;
            }).slice(0, 1).map(function (neighborhood) {
                return neighborhood.id;
            });
        } else if (state.city === "empty") {
            savedCityId = 3025;
            savedNeighborhoods = [];
        }

        function remember(rows) {
            if (opts.onLoaded) opts.onLoaded(rows);
        }

        function updateCounter(announceIt) {
            if (!opts.counter) return;
            var count = multiple ? chosen(neighborhoodSelect).length : (Number(neighborhoodSelect.value) ? 1 : 0);
            opts.counter.textContent = count + " sur " + max + " sélectionné" + (count > 1 ? "s" : "");
            if (announceIt && count === max) {
                announce(opts.status, "Vous avez choisi " + max + " quartiers, le maximum.");
            }
        }

        function showNoCity() {
            cityId = 0;
            previous = [];
            if (opts.group) opts.group.hidden = true;
            if (opts.empty) opts.empty.hidden = false;
            setOptions(neighborhoodSelect, []);
            updateCounter(false);
        }

        function neighborhoodOptions(rows, keep) {
            var options = multiple ? [] : [placeholderOption(opts.placeholderNeighborhood)];
            rows.forEach(function (row) {
                options.push({ value: String(row.id), text: row.name, selected: keep.indexOf(row.id) !== -1 });
            });
            // A chosen neighbourhood outside the city's 200 stays selected, appended after them.
            keep.forEach(function (id) {
                var known = rows.some(function (row) {
                    return row.id === Number(id);
                });
                var neighborhood = neighborhoodsById[Number(id)];
                if (!known && neighborhood) {
                    options.push({ value: String(id), text: neighborhood.name, selected: true });
                }
            });
            return options;
        }

        function loadNeighborhoods(keep) {
            if (!cityId) {
                showNoCity();
                return;
            }
            if (opts.group) opts.group.hidden = false;
            if (opts.empty) opts.empty.hidden = true;
            setFieldError(neighborhoodSelect, opts.neighborhoodError, "");
            setOptions(neighborhoodSelect, [
                placeholderOption(LOADING_NEIGHBORHOODS, true)
            ]);
            updateCounter(false);

            searchNeighborhoods(cityId).then(function (rows) {
                remember(rows);
                // The prototype's sample states: three chosen (the announced maximum), or none. Only on the first
                // load, so a city change afterwards behaves like the real step (an empty list, then its own quarters).
                var sampled = firstLoad;
                if (sampled && state.neighbors === "3") {
                    keep = rows.slice(0, max).map(function (row) {
                        return row.id;
                    });
                } else if (sampled && state.neighbors === "0") {
                    keep = [];
                }
                firstLoad = false;
                var options = neighborhoodOptions(rows, keep);
                if (!rows.length && keep.length === 0) {
                    // A city with no recorded neighbourhood: say so inside the list box, never a blank control.
                    options = [placeholderOption(EMPTY_NEIGHBORHOODS, true)];
                }
                setOptions(neighborhoodSelect, options);
                previous = chosen(neighborhoodSelect);
                updateCounter(sampled && state.neighbors === "3");
                if (opts.onChange) opts.onChange();
            }, function () {
                setOptions(neighborhoodSelect, multiple ? [] : [placeholderOption(opts.placeholderNeighborhood, true)]);
                previous = [];
                updateCounter(false);
                setFieldError(neighborhoodSelect, opts.neighborhoodError, ERROR_NEIGHBORHOODS);
                if (opts.onChange) opts.onChange();
            });
        }

        function loadCities() {
            setFieldError(citySelect, opts.cityError, "");
            // Until the list is in, the field says so; the select stays enabled (only the option is unselectable).
            setOptions(citySelect, [placeholderOption(LOADING_CITIES, true)]);
            if (opts.group) opts.group.hidden = true;
            if (opts.empty) opts.empty.hidden = true;

            searchCities().then(function (rows) {
                remember(rows);
                var options = [{ value: "", text: opts.placeholderCity }];
                rows.forEach(function (row) {
                    options.push({ value: String(row.id), text: row.name });
                });
                // The already-chosen city is kept even when it is outside the 200.
                var listed = rows.some(function (row) {
                    return row.id === savedCityId;
                });
                if (savedCityId && !listed) {
                    var saved = citiesById[savedCityId];
                    options.push({
                        value: String(savedCityId),
                        text: saved ? saved.name : "Ville enregistrée"
                    });
                }
                setOptions(citySelect, options);
                citySelect.value = savedCityId ? String(savedCityId) : "";
                cityId = savedCityId;
                if (!cityId) {
                    showNoCity();
                } else {
                    loadNeighborhoods(savedNeighborhoods);
                }
                if (opts.onChange) opts.onChange();
            }, function () {
                // A failed list is the field's error, never an exception: the chosen city, if any, stays selectable.
                var options = [{ value: "", text: opts.placeholderCity }];
                if (savedCityId) {
                    var saved = citiesById[savedCityId];
                    options.push({
                        value: String(savedCityId),
                        text: saved ? saved.name : "Ville enregistrée",
                        selected: true
                    });
                }
                setOptions(citySelect, options);
                citySelect.value = savedCityId ? String(savedCityId) : "";
                cityId = savedCityId;
                if (cityId) {
                    loadNeighborhoods(savedNeighborhoods);
                } else {
                    showNoCity();
                }
                setFieldError(citySelect, opts.cityError, ERROR_CITIES);
                if (opts.onChange) opts.onChange();
            });
        }

        if (!fixedCityId) {
            citySelect.addEventListener("change", function () {
                cityId = Number(citySelect.value) || 0;
                setFieldError(citySelect, opts.cityError, "");
                setFieldError(neighborhoodSelect, opts.neighborhoodError, "");
                // A city change empties the list and its selection, resets the counter, then loads the new city's list.
                previous = [];
                setOptions(neighborhoodSelect, []);
                updateCounter(false);
                if (opts.onChange) opts.onChange();
                loadNeighborhoods([]);
            });
        }

        if (multiple) {
            neighborhoodSelect.addEventListener("change", function () {
                var now = chosen(neighborhoodSelect);
                if (now.length > max) {
                    // The fourth pick is reverted: the one that wasn't selected before the click.
                    var added = now.filter(function (id) {
                        return previous.indexOf(id) === -1;
                    });
                    var reverted = added[added.length - 1];
                    Array.prototype.forEach.call(neighborhoodSelect.options, function (option) {
                        if (Number(option.value) === reverted) option.selected = false;
                    });
                    now = chosen(neighborhoodSelect);
                }
                previous = now;
                updateCounter(true);
                setFieldError(neighborhoodSelect, opts.neighborhoodError, "");
                if (opts.onChange) opts.onChange();
            });
        } else {
            neighborhoodSelect.addEventListener("change", function () {
                updateCounter(false);
                setFieldError(neighborhoodSelect, opts.neighborhoodError, "");
                if (opts.onChange) opts.onChange();
            });
        }

        if (fixedCityId) {
            // The city is read-only (mandate/edit): only its neighbourhood list is loaded and wired.
            cityId = fixedCityId;
            loadNeighborhoods(savedNeighborhoods);
            return {
                cityId: function () {
                    return fixedCityId;
                },
                selected: function () {
                    return chosen(neighborhoodSelect);
                },
                neighborhoodId: function () {
                    return 0;
                },
                fields: [
                    {
                        target: neighborhoodSelect,
                        error: opts.neighborhoodError,
                        touched: function () {
                            return chosen(neighborhoodSelect).length > 0;
                        },
                        validate: opts.validateNeighborhoods
                    }
                ]
            };
        }

        loadCities();

        return {
            cityId: function () {
                return cityId;
            },
            selected: function () {
                return multiple ? chosen(neighborhoodSelect) : [];
            },
            neighborhoodId: function () {
                return Number(neighborhoodSelect.value) || 0;
            },
            fields: [
                {
                    target: citySelect,
                    error: opts.cityError,
                    touched: function () {
                        return cityId > 0;
                    },
                    validate: opts.validateCity
                },
                {
                    target: neighborhoodSelect,
                    error: opts.neighborhoodError,
                    touched: function () {
                        return multiple ? chosen(neighborhoodSelect).length > 0 : !!Number(neighborhoodSelect.value);
                    },
                    validate: opts.validateNeighborhoods
                }
            ]
        };
    }

    window.NdLocationNative = {
        native: native,
        sample: sample,
        cities: searchCities,
        neighborhoods: searchNeighborhoods,
        cityByName: cityByName,
        neighborhoodIds: neighborhoodIds,
        fill: setOptions,
        mount: mount,
        //
        ERROR_CITIES: ERROR_CITIES,
        ERROR_NEIGHBORHOODS: ERROR_NEIGHBORHOODS
    };
})();
