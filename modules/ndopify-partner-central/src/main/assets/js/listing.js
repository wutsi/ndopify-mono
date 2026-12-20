/*
 * Ndopify Partner Central — a listing's pages: its checklist (templates/listing.html), its sections
 * (templates/listing/section.html) and its photos (templates/listing/photos.html). They all work without this file:
 * every form posts to ListingController / ListingSectionController / ListingPhotoController, which check everything
 * again. This script only enhances them:
 * - checklist: "Envoyer pour vérification" while inactive moves the focus to what's left instead of posting;
 * - sections: a button that posted is disabled ("Enregistrement…"), a field's error goes once it's changed; "Le bien"
 *   shows the types of the chosen category and the questions of the type only; "Position GPS" takes the phone's
 *   position (the typed latitude / longitude stay the fallback), with its accuracy and a map link;
 * - photos: each photo taken or chosen is checked, shrunk and sent at once, straight to the storage when the page
 *   loads direct-upload.js (the multipart post otherwise), without "Envoyer les photos", with its progress ("Envoi de
 *   la photo 2 sur 5…", a dimmed tile per photo, the buttons inactive meanwhile); a photo opens in a
 *   full-screen viewer (a <dialog>), swiped or browsed with its buttons and the arrow keys, instead of a new tab.
 * Ported from the prototype (46133897c^:docs/prototype/partner-central/assets/js/partner-central.js: initListing, initListingSection,
 * initListingProperty, initListingGps, initListingPhotos).
 */
(function () {
    "use strict";

    // ListingRules
    var MAX_PHOTOS = 20;
    var MAX_PHOTO_BYTES = 5 * 1024 * 1024;
    // The photos posted together: under spring.servlet.multipart.max-request-size (10 Mo), with room for the rest
    var MAX_REQUEST_BYTES = 9 * 1024 * 1024;
    var PHOTO_TYPES = ["image/jpeg", "image/png", "image/webp"];
    // A shrunk photo's longest side: sharp enough for a listing, light enough to send many at once
    var MAX_SIDE = 1600;
    // Beyond, the phone guessed (indoors, under a roof): the agent takes the position again outside
    var WEAK_ACCURACY = 50;

    // ListingRules.applies: the questions of "Le bien" asked for a type.
    var APPLIES = {
        furniture: function (a) {
            return a.category === "RESIDENTIAL" && ["BUILDING", "LAND"].indexOf(a.type) === -1;
        },
        rooms: function (a) {
            return a.category === "RESIDENTIAL" &&
                ["ROOM", "STUDIO", "BUILDING", "LAND"].indexOf(a.type) === -1;
        },
        bathrooms: function (a) {
            return a.type !== "LAND" && !(a.sale && a.type === "BUILDING");
        },
        kitchens: function (a) {
            return a.category === "RESIDENTIAL" && ["ROOM", "BUILDING", "LAND"].indexOf(a.type) === -1;
        },
        parkings: function (a) {
            return ["ROOM", "LAND"].indexOf(a.type) === -1 && !(a.sale && a.type === "BUILDING");
        },
        levels: function (a) {
            return ["HOUSE", "DUPLEX", "BUILDING"].indexOf(a.type) !== -1;
        },
        units: function (a) {
            return a.sale && a.type === "BUILDING";
        },
        floorLevel: function (a) {
            return ["ROOM", "STUDIO", "APARTMENT", "OFFICE", "RETAIL"].indexOf(a.type) !== -1;
        }
    };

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

    // A form posts once: its button is disabled (with [label], if any) while the next page loads.
    function guardSubmit(form, label) {
        var button = $('[type="submit"]', form);
        if (!button) return;
        form.addEventListener("submit", function (event) {
            if (button.disabled) {
                event.preventDefault();
                return;
            }
            window.setTimeout(function () {
                button.disabled = true;
                if (label) button.textContent = label;
            }, 0);
        });
    }

    function focusFlash(selector) {
        var flash = $(selector);
        if (flash) flash.focus();
    }

    /* ---------- The checklist ---------- */
    // The public page's URL: the system share sheet where there is one, the clipboard otherwise.
    function initShare() {
        var button = $("[data-listing-share]");
        if (!button) return;
        var url = button.getAttribute("data-share-url");
        var title = button.getAttribute("data-share-title") || document.title;
        var label = $("[data-share-label]", button);
        var status = $("[data-share-status]");
        var canShare = typeof navigator.share === "function";
        var canCopy = !!(navigator.clipboard && navigator.clipboard.writeText);
        if (!url || (!canShare && !canCopy)) return;
        button.hidden = false;
        button.addEventListener("click", function () {
            if (canShare) {
                navigator.share({ title: title, url: url }).catch(function () { /* dismissed */ });
                return;
            }
            navigator.clipboard.writeText(url).then(function () {
                label.textContent = "Lien copié";
                if (status) status.textContent = "Lien copié.";
                window.setTimeout(function () {
                    label.textContent = "Partager";
                    if (status) status.textContent = "";
                }, 2000);
            }).catch(function () { /* nothing */ });
        });
    }

    function initListing() {
        initShare();
        initViewer();
        focusFlash("[data-listing-flash]");
        var form = $("[data-listing-send-form]");
        if (!form) return;
        var submit = $("[data-listing-submit]", form);
        var missing = $("[data-listing-missing]");
        form.addEventListener("submit", function (event) {
            if (submit.getAttribute("aria-disabled") === "true") {
                event.preventDefault();
                missing.focus();
            }
        });
        guardSubmit(form, "Envoi…");
    }

    /* ---------- A section ---------- */
    function initProperty(form) {
        function sync() {
            var category = ($('[name="propertyCategory"]:checked', form) || {}).value;
            var sale = document.body.getAttribute("data-sale") === "true";
            $all('[name="propertyType"]', form).forEach(function (radio) {
                var label = radio.closest("[data-categories]");
                var categories = label.getAttribute("data-categories").split(" ");
                // #274: a building sold is stored Commercial; its row stays under Residential for a legacy listing,
                // and a rental offers it there only. #275: a plot of land is sold, never let.
                var fits = (!category || categories.indexOf(category) !== -1) &&
                    (radio.value !== "LAND" || sale) &&
                    (radio.value !== "BUILDING" || category === "RESIDENTIAL" || sale);
                label.hidden = !fits;
                if (!fits) radio.checked = false;
            });
            var answers = {
                category: category,
                type: ($('[name="propertyType"]:checked', form) || {}).value,
                sale: sale
            };
            $all("[data-applies]", form).forEach(function (el) {
                el.hidden = !answers.type || !APPLIES[el.getAttribute("data-applies")](answers);
            });
            // A building sale's étages are a required count; every other type keeps the optional hint.
            var optional = $("[data-levels-optional]", form);
            if (optional) optional.hidden = !!answers.type && APPLIES.units(answers);
        }
        $all('[name="propertyCategory"], [name="propertyType"]', form).forEach(function (radio) {
            radio.addEventListener("change", sync);
        });
        sync();
    }

    function initGps(form) {
        var button = $("[data-gps]", form);
        if (!button || !navigator.geolocation) return;
        var latitude = form.elements.latitude;
        var longitude = form.elements.longitude;
        var accuracy = form.elements.accuracy;
        var result = $("[data-gps-result]", form);
        var weak = $("[data-gps-weak]", form);
        var error = $("#latitude-error", form);
        var manual = $("[data-gps-manual]", form);

        // The phone gives the position: the typed one is only the fallback, back when it can't be had
        manual.hidden = true;
        button.hidden = false;

        function show() {
            var lat = latitude.value.trim();
            var lng = longitude.value.trim();
            result.hidden = !lat || !lng;
            if (result.hidden) return;
            var meters = Number(accuracy.value);
            $("[data-gps-coords]", result).textContent = Number(lat).toFixed(5) + ", " + Number(lng).toFixed(5) +
                (meters ? " (± " + meters + " m)" : "");
            $("[data-gps-map]", result).href = "https://www.google.com/maps/search/?api=1&query=" +
                lat.replace(",", ".") + "," + lng.replace(",", ".");
            weak.hidden = !(meters > WEAK_ACCURACY);
            button.textContent = "Relever à nouveau";
        }

        button.addEventListener("click", function () {
            var label = button.textContent;
            button.disabled = true;
            button.textContent = "Localisation…";
            navigator.geolocation.getCurrentPosition(function (position) {
                button.disabled = false;
                latitude.value = position.coords.latitude;
                longitude.value = position.coords.longitude;
                accuracy.value = Math.round(position.coords.accuracy);
                setFieldError(button, error, null);
                show();
            }, function (e) {
                button.disabled = false;
                button.textContent = label;
                manual.hidden = false;
                setFieldError(button, error, e.code === 1
                    ? "Autorisez l'accès à votre position dans le navigateur, puis réessayez."
                    : "Position introuvable : sortez devant l'entrée du bien et réessayez.");
            }, { enableHighAccuracy: true, timeout: 15000, maximumAge: 0 });
        });
        show();
    }

    function initSection() {
        var form = $("[data-section-form]");
        if (!form || !$("[data-section-submit]", form)) return;
        focusFlash("[data-section-error]");
        var section = document.body.getAttribute("data-section");
        if (section === "property") initProperty(form);
        if (section === "gps") initGps(form);

        // A field's error goes once it's changed
        function clear(event) {
            var name = event.target.name;
            var error = name && $("#" + name + "-error", form);
            if (error) setFieldError(event.target, error, null);
        }
        form.addEventListener("input", clear);
        form.addEventListener("change", clear);
        guardSubmit(form, "Enregistrement…");
    }

    /* ---------- The photos ---------- */
    function shrink(file, callback) {
        var url = URL.createObjectURL(file);
        var img = new Image();
        img.onload = function () {
            URL.revokeObjectURL(url);
            var scale = Math.min(1, MAX_SIDE / Math.max(img.width, img.height));
            var canvas = document.createElement("canvas");
            canvas.width = Math.round(img.width * scale);
            canvas.height = Math.round(img.height * scale);
            canvas.getContext("2d").drawImage(img, 0, 0, canvas.width, canvas.height);
            canvas.toBlob(function (blob) {
                var name = file.name.replace(/\.[^.]*$/, "") + ".jpg";
                callback(blob ? new File([blob], name, { type: "image/jpeg" }) : null);
            }, "image/jpeg", 0.85);
        };
        img.onerror = function () {
            URL.revokeObjectURL(url);
            callback(null);
        };
        img.src = url;
    }

    // The viewer: the photos side by side in a scroll-snap strip, so a swipe moves to the next one natively
    function initViewer() {
        var links = $all("[data-photo-link]");
        // Without <dialog>, each photo still opens in a new tab
        if (!links.length || typeof HTMLDialogElement !== "function") return;
        var smooth = !window.matchMedia("(prefers-reduced-motion: reduce)").matches;
        // The photo shown, and the one the strip is moving to (a second press while it slides goes one further)
        var current = 0;
        var target = 0;
        // What opened the viewer: the photo clicked or "Voir les N photos", never a hidden extra photo
        var opener = null;

        function el(tag, className, text) {
            var node = document.createElement(tag);
            if (className) node.className = className;
            if (text) node.textContent = text;
            return node;
        }

        function button(className, label, icon) {
            var node = el("button", "viewer__button " + className);
            node.type = "button";
            node.setAttribute("aria-label", label);
            node.innerHTML = '<svg class="icon" viewBox="0 0 20 20" aria-hidden="true" focusable="false"><path d="' +
                icon + '" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" ' +
                'stroke-linejoin="round"/></svg>';
            return node;
        }

        var dialog = el("dialog", "viewer");
        dialog.setAttribute("aria-label", "Photos de l'annonce");
        var count = el("p", "viewer__count");
        count.setAttribute("aria-live", "polite");
        var track = el("div", "viewer__track");
        var prev = button("viewer__prev", "Photo précédente", "m12 5-5 5 5 5");
        var next = button("viewer__next", "Photo suivante", "m8 5 5 5-5 5");
        var close = button("viewer__close", "Fermer", "m6 6 8 8M14 6l-8 8");

        links.forEach(function (link, i) {
            var thumb = $("img", link);
            // The photos page puts its note in the item; the listing's gallery has none
            var item = link.closest("li");
            var note = item ? $("[data-photo-note]", item) : null;
            var slide = el("figure", "viewer__slide");
            var img = el("img");
            img.src = link.href;
            img.alt = thumb.alt;
            img.loading = "lazy";
            slide.appendChild(img);
            var caption = (note && note.textContent) || thumb.alt;
            if (caption) slide.appendChild(el("figcaption", null, caption));
            track.appendChild(slide);

            // With JS the photo opens here: the "(nouvel onglet)" hint is for browsers without it
            var hint = $(".visually-hidden", link);
            if (hint) link.removeChild(hint);
            link.setAttribute("aria-haspopup", "dialog");
            link.addEventListener("click", function (event) {
                // Ctrl/Cmd/Shift-click still opens the photo in a tab
                if (event.ctrlKey || event.metaKey || event.shiftKey || event.button !== 0) return;
                event.preventDefault();
                open(i, link);
            });
        });
        // "Voir les N photos": the first one here, in a tab without this script
        $all("[data-photo-open]").forEach(function (button) {
            button.setAttribute("aria-haspopup", "dialog");
            button.addEventListener("click", function (event) {
                if (event.ctrlKey || event.metaKey || event.shiftKey || event.button !== 0) return;
                event.preventDefault();
                open(0, button);
            });
        });
        [count, track, prev, next, close].forEach(function (node) {
            dialog.appendChild(node);
        });
        document.body.appendChild(dialog);

        function show(i) {
            current = i;
            count.textContent = "Photo " + (i + 1) + " sur " + links.length;
            // At the first or last photo, its button goes: the focus moves to the other one first, not to the page
            var first = i === 0;
            var last = i === links.length - 1;
            if (document.activeElement === prev && first) (last ? close : next).focus();
            if (document.activeElement === next && last) (first ? close : prev).focus();
            prev.disabled = first;
            next.disabled = last;
        }

        function go(step) {
            var i = target + step;
            if (i < 0 || i >= links.length) return;
            target = i;
            track.scrollTo({ left: i * track.clientWidth, behavior: smooth ? "smooth" : "auto" });
        }

        function open(i, trigger) {
            opener = trigger || links[i];
            dialog.showModal();
            track.scrollLeft = i * track.clientWidth;
            target = i;
            show(i);
            close.focus();
        }

        // A swipe or a button scrolls the strip: the photo shown is the one it stopped on
        var frame = 0;
        track.addEventListener("scroll", function () {
            window.cancelAnimationFrame(frame);
            frame = window.requestAnimationFrame(function () {
                var i = Math.round(track.scrollLeft / track.clientWidth);
                if (i !== current) show(i);
                if (Math.abs(track.scrollLeft - i * track.clientWidth) < 1) target = i;
            });
        });
        prev.addEventListener("click", function () {
            go(-1);
        });
        next.addEventListener("click", function () {
            go(1);
        });
        close.addEventListener("click", function () {
            dialog.close();
        });
        document.addEventListener("keydown", function (event) {
            if (!dialog.open) return;
            if (event.key === "ArrowLeft") go(-1);
            else if (event.key === "ArrowRight") go(1);
            else return;
            event.preventDefault();
        });
        // Back on the page, the focus is on what opened the viewer: a hidden extra photo is never focused
        dialog.addEventListener("close", function () {
            (opener || links[current]).focus();
        });
    }

    function initPhotos() {
        initViewer();
        var form = $("[data-photo-form]");
        if (!form) return;
        var inputs = $all("[data-photo-input]", form);
        var submit = $("[data-photo-submit]", form);
        var error = $("#photos-error");
        var count = $("[data-photo-count]");
        var live = $("[data-photo-live]");
        var grid = $("[data-photos]");
        var progress = $("[data-photo-progress]");
        var progressText = $("[data-photo-progress-text]");
        var progressBar = $("[data-photo-progress-bar]");
        var existing = $all("[data-photos] > li").length;
        // While photos are shrunk and sent: no other photo can be chosen (the page reloads once they're in)
        var busy = false;

        // Each photo is sent as soon as it's chosen: the button is for browsers without JS
        submit.hidden = true;

        // The inputs stay enabled while busy: a disabled input isn't posted, and the multipart fallback needs its files
        function lock(on) {
            busy = on;
            inputs.forEach(function (input) {
                var label = input.closest("label");
                if (on) label.setAttribute("aria-disabled", "true");
                else label.removeAttribute("aria-disabled");
            });
        }

        inputs.forEach(function (input) {
            // A click on the label or the input (Enter, Space) would open the picker
            input.closest("label").addEventListener("click", function (event) {
                if (busy) event.preventDefault();
            });
        });

        // [text] over the bar, [done] of [total] filled; no total: the bar moves without a value
        function showProgress(text, done, total) {
            if (!progress) return;
            progress.hidden = false;
            progressText.textContent = text;
            if (total) {
                progressBar.max = total;
                progressBar.value = done;
                progressBar.textContent = done + " sur " + total;
            } else {
                progressBar.removeAttribute("value");
                progressBar.textContent = "";
            }
        }

        // A dimmed tile per photo to send, after the photos already in
        function addTiles(files) {
            return files.map(function (file) {
                var tile = document.createElement("li");
                tile.className = "photo photo--pending";
                var img = document.createElement("img");
                img.alt = "";
                img.width = 480;
                img.height = 480;
                try {
                    img.src = URL.createObjectURL(file);
                } catch (e) {
                    // No preview: the tile still says where the photo stands
                }
                var note = document.createElement("p");
                note.className = "photo__note";
                note.textContent = "En attente";
                tile.appendChild(img);
                tile.appendChild(note);
                if (grid) grid.appendChild(tile);
                return tile;
            });
        }

        function setTile(tile, state) {
            if (!tile) return;
            tile.classList.toggle("photo--sending", state === "sending");
            tile.classList.toggle("photo--pending", state !== "sent");
            $(".photo__note", tile).textContent = state === "sent" ? "Envoyée" : "Envoi…";
        }

        function fail(message) {
            setFieldError(inputs[0], error, message);
            inputs.forEach(function (input) {
                input.value = "";
            });
            if (progress) progress.hidden = true;
            lock(false);
            if (message) announce(live, message);
        }

        // Puts the photos in [input] (the others emptied), so the normal form post sends them
        function send(input, files, tiles) {
            (tiles || []).forEach(function (tile) {
                setTile(tile, "sending");
            });
            showProgress(files.length > 1 ? "Envoi de " + files.length + " photos…" : "Envoi de la photo…");
            try {
                var transfer = new DataTransfer();
                files.forEach(function (file) {
                    transfer.items.add(file);
                });
                inputs.forEach(function (other) {
                    if (other !== input) other.value = "";
                });
                input.files = transfer.files;
            } catch (e) {
                // Can't swap the files: the originals are posted, the server checks them
            }
            inputs.forEach(function (other) {
                other.closest("label").setAttribute("aria-disabled", "true");
            });
            count.textContent = "Envoi…";
            announce(live, "Envoi des photos…");
            form.submit();
        }

        // One photo after another, straight to the storage when the page offers it (direct-upload.js); a photo that
        // can't go that way (local storage, no bucket CORS, any error) and the ones after it are posted to the form.
        function sendAll(input, files) {
            var tiles = addTiles(files);
            if (!window.NdDirectUpload) return send(input, files, tiles);
            var action = form.getAttribute("action");
            var total = files.length;
            var i = 0;
            announce(live, total > 1 ? "Envoi de " + total + " photos…" : "Envoi de la photo…");
            (function next() {
                if (i >= total) {
                    // Everything is attached: reload to show the photos (as the form post does)
                    var done = total > 1 ? total + " photos envoyées." : "Photo envoyée.";
                    showProgress(done, total, total);
                    announce(live, done);
                    location.reload();
                    return;
                }
                showProgress(total > 1 ? "Envoi de la photo " + (i + 1) + " sur " + total + "…" : "Envoi de la photo…",
                    i, total);
                setTile(tiles[i], "sending");
                var photo = files[i++];
                window.NdDirectUpload.upload(action, photo).then(function (uploaded) {
                    if (uploaded) {
                        setTile(tiles[i - 1], "sent");
                        existing++;
                        return next();
                    }
                    // Not uploaded directly: the remaining photos go through the normal form post
                    send(input, files.slice(i - 1), tiles.slice(i - 1));
                });
            })();
        }

        inputs.forEach(function (input) {
            input.addEventListener("change", function () {
                var files = Array.prototype.slice.call(input.files || []);
                if (!files.length || busy) return;
                setFieldError(inputs[0], error, null);
                if (existing + files.length > MAX_PHOTOS) return fail(MAX_PHOTOS + " photos au plus.");
                var wrong = files.filter(function (file) {
                    return PHOTO_TYPES.indexOf(file.type) === -1;
                })[0];
                if (wrong) return fail(wrong.name + " n'est pas une photo JPEG, PNG ou WEBP.");

                // One after another: a phone decoding 20 full-size photos at once runs out of memory
                lock(true);
                showProgress(files.length > 1 ? "Préparation des photos…" : "Préparation de la photo…");
                var shrunk = [];
                var total = 0;
                (function next(i) {
                    if (i === files.length) return sendAll(input, shrunk);
                    shrink(files[i], function (small) {
                        var photo = small || files[i];
                        if (photo.size > MAX_PHOTO_BYTES) return fail(photo.name + " dépasse 5 Mo.");
                        total += photo.size;
                        if (total > MAX_REQUEST_BYTES) {
                            return fail("Ces photos sont trop lourdes ensemble : choisissez-en moins à la fois.");
                        }
                        shrunk.push(photo);
                        next(i + 1);
                    });
                })(0);
            });
        });

        $all("[data-photo-delete-form]").forEach(function (deletion) {
            guardSubmit(deletion);
        });
    }

    var pages = {
        listing: initListing,
        "listing-section": initSection,
        "listing-photos": initPhotos
    };

    document.addEventListener("DOMContentLoaded", function () {
        var init = pages[document.body.getAttribute("data-page")];
        if (init) init();
    });
})();
