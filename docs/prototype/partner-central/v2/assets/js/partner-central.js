/*
 * Ndopify Partner Central — shared behaviour (static prototype).
 * Each page sets <body data-page="..."> and gets its own initialiser below.
 * Server calls are simulated; every simulation is marked "PROTOTYPE".
 */
(function () {
    "use strict";

    var OTP_TTL_MS = 5 * 60 * 1000;
    var OTP_MAX_ATTEMPTS = 5;
    var OTP_LOCK_MS = 60 * 60 * 1000;
    var MAX_FILE_BYTES = 5 * 1024 * 1024;
    var ACCEPTED_TYPES = ["image/jpeg", "image/png", "image/webp"];
    var EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

    // PROTOTYPE: accounts the simulated API "knows". Any other address takes the "Rejoindre" branch.
    var KNOWN_EMAILS = ["agent@ndopify.com", "serge@ndopify.com"];
    // PROTOTYPE: this code simulates a wrong code; any other 6-digit code is accepted.
    var WRONG_CODE = "000000";

    var KEYS = {
        email: "npc.email",
        otpExpiry: "npc.otpExpiry",
        otpAttempts: "npc.otpAttempts",
        // While the account is locked, the instant (ms) the lock ends (see initLoginCode).
        otpLockedUntil: "npc.otpLockedUntil",
        front: "npc.kyc.front",
        back: "npc.kyc.back",
        // Status of the submitted dossier: attente, verifie or rejete.
        selfie: "npc.kyc.selfie",
        submitted: "npc.kyc.submitted",
        // Set while a rejected dossier's documents are being sent again.
        resubmit: "npc.kyc.resubmit",
        // The agent's profile, as saved by profile/edit.html and profile/photo.html (see profile.js).
        profile: "npc.profile",
        // Ids of the mandates the agent accepted: their details (mandate.html) are unlocked.
        accepted: "npc.mandates.accepted",
        // Status and dates of each of the agent's mandates, as changed on mandate.html (see stateOf).
        mandates: "npc.mandates.state",
        // The listings of the agent's approved LISTING mandates, by id (see createListing).
        listings: "npc.listings",
        // The agent's decisions on the matches of its search mandates, by mandate then match (see matchStatesOf).
        matches: "npc.matches",
        // The visits' changes made on visit.html, by id (see visit.js)
        visits: "npc.visits",
        // The draft of each mandate being closed on mandate/close.html, by mandate id (see initMandateClose).
        close: "npc.mandate.close",
        // The offers between agents (#486, #487): their terms, their status and their dates, by offer id.
        offers: "npc.offers"
    };

    /* ---------- Storage (fails soft: private mode, quota) ---------- */
    var store = {
        get: function (key) {
            try {
                return window.sessionStorage.getItem(key);
            } catch (e) {
                return null;
            }
        },
        set: function (key, value) {
            try {
                window.sessionStorage.setItem(key, value);
                return true;
            } catch (e) {
                return false;
            }
        },
        remove: function (key) {
            try {
                window.sessionStorage.removeItem(key);
            } catch (e) {
                /* ignore */
            }
        }
    };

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

    function setFieldError(input, errorEl, message) {
        if (message) {
            errorEl.querySelector("[data-error-text]").textContent = message;
            errorEl.hidden = false;
            input.setAttribute("aria-invalid", "true");
        } else {
            errorEl.hidden = true;
            input.removeAttribute("aria-invalid");
        }
    }

    // Source doc: submit buttons stay inactive until the form is valid. aria-disabled (not the disabled
    // attribute) keeps them in the tab order so their aria-describedby explanation can still be reached.
    function setActive(button, active) {
        if (active) button.removeAttribute("aria-disabled");
        else button.setAttribute("aria-disabled", "true");
    }

    function isActive(button) {
        return button.getAttribute("aria-disabled") !== "true";
    }

    // #765: the origin a visit, offer or received-offer page came from, carried as `?back=` (the same-origin path
    // convention of listing.html and agent.html). Only two origins exist: the Espace agent home (`index.html`, with
    // its section anchor) and a mandate page (`mandate.html?id=<id>`, with its anchors). The value is relative to the
    // prototype root; a page under `offer/` prefixes it with `../`. A scheme, a protocol-relative host, a backslash,
    // a parent-directory segment or any other page is dropped so the page keeps its own default link.
    function backOrigin(value) {
        if (!value || /[\u0000-\u001F\u007F]/.test(value)) return null;
        if (value.charAt(0) === "/" || value.indexOf(":") >= 0 || value.indexOf("\\") >= 0) return null;
        var hash = value.indexOf("#");
        var pathAndQuery = hash >= 0 ? value.slice(0, hash) : value;
        var fragment = hash >= 0 ? value.slice(hash + 1) : "";
        if (hash >= 0 && !/^[A-Za-z0-9_-]+$/.test(fragment)) return null;
        var mark = pathAndQuery.indexOf("?");
        var path = mark >= 0 ? pathAndQuery.slice(0, mark) : pathAndQuery;
        var query = mark >= 0 ? pathAndQuery.slice(mark + 1) : "";
        if (path === "index.html") {
            return query ? null : { kind: "home", value: value };
        }
        if (path === "mandate.html") {
            var id = new URLSearchParams(query).get("id");
            return id && /^[0-9]+$/.test(id) ? { kind: "mandate", value: value } : null;
        }
        return null;
    }

    // The mandate page as the agent is reading it — its review switches kept, minus the one-shot outcomes the page
    // consumes on arrival — with the anchor of the block the agent leaves. Relative to the prototype root, like
    // [backOrigin]'s value.
    function mandateBack(anchor) {
        var params = new URLSearchParams(window.location.search);
        ["outcome", "saved", "coBrokerage", "customer", "visit", "visitConfirmed", "closed", "offer"]
            .forEach(function (key) {
                params.delete(key);
            });
        var query = params.toString();
        return "mandate.html" + (query ? "?" + query : "") + (anchor || "");
    }

    // [url] with the same-origin origin [back] appended as `?back=` / `&back=`, encoded so its own query and
    // fragment survive.
    function withBack(url, back) {
        if (!back) return url;
        return url + (url.indexOf("?") >= 0 ? "&" : "?") + "back=" + encodeURIComponent(back);
    }

    function originWithQuery(origin, key, value) {
        var value_ = origin.value;
        var hash = value_.indexOf("#");
        var base = hash >= 0 ? value_.slice(0, hash) : value_;
        var fragment = hash >= 0 ? value_.slice(hash) : "";
        return base + (base.indexOf("?") >= 0 ? "&" : "?") + key + "=" + encodeURIComponent(value) + fragment;
    }

    function withQuery(url, key, value) {
        var hashAt = url.indexOf("#");
        var base = hashAt >= 0 ? url.slice(0, hashAt) : url;
        var hash = hashAt >= 0 ? url.slice(hashAt) : "";
        return base + (base.indexOf("?") >= 0 ? "&" : "?") + key + "=" + encodeURIComponent(value) + hash;
    }

    // Images are created only once there is a photo, so the markup never carries an empty <img>.
    function placeImage(container, src, className) {
        var img = $("img", container);
        if (!img) {
            img = document.createElement("img");
            img.width = 856;
            img.height = 540;
            img.alt = container.getAttribute("data-alt") || "";
            if (className) img.className = className;
            container.appendChild(img);
        }
        img.src = src;
        return img;
    }

    function maskEmail(email) {
        var parts = email.split("@");
        if (parts.length !== 2) return email;
        var name = parts[0];
        var visible = name.length <= 2 ? name.charAt(0) : name.slice(0, 2);
        return visible + "•••@" + parts[1];
    }

    function formatTime(ms) {
        var d = new Date(ms);
        var h = d.getHours();
        var m = String(d.getMinutes()).padStart(2, "0");
        return h + " h " + m;
    }

    // PROTOTYPE: the current code's lock, told the way the served page tells it from the error's data.
    function otpLockedUntil() {
        return Number(store.get(KEYS.otpLockedUntil)) || 0;
    }

    function isOtpLocked() {
        return Date.now() < otpLockedUntil();
    }

    function otpLockMessage() {
        var minutes = Math.max(1, Math.ceil((otpLockedUntil() - Date.now()) / 60000));
        return "Trop de tentatives. Réessayez dans " + minutes + (minutes > 1 ? " minutes." : " minute.");
    }

    function otpRemainingMessage(left) {
        return "Code incorrect. Encore " + left + (left > 1 ? " tentatives" : " tentative") + " avant le blocage de votre compte.";
    }

    // PROTOTYPE: POST /v1/otp's send limit (429 AUTH_RATE_LIMITED, error.data.retryAt). Unlike the lock, the account
    // is not blocked and a code already received still signs in: the sentence names the requests, not the attempts.
    function otpRateLimitedMessage(minutes) {
        return "Trop de demandes de code. Réessayez dans " + minutes + (minutes > 1 ? " minutes." : " minute.");
    }

    function initialsFromEmail(email) {
        if (!email) return "NP";
        var name = email.split("@")[0].replace(/[^a-zA-Z.\-_]/g, "");
        var parts = name.split(/[.\-_]+/).filter(Boolean);
        if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
        return (name.slice(0, 2) || "NP").toUpperCase();
    }

    /* ---------- Header user menu ---------- */
    function initUserMenu() {
        var toggle = $("[data-user-menu-toggle]");
        var list = $("[data-user-menu-list]");
        if (!toggle || !list) return;

        var email = store.get(KEYS.email);
        var initials = initialsFromEmail(email);
        $all("[data-user-initials]").forEach(function (el) {
            el.textContent = initials;
        });
        $all("[data-user-email]").forEach(function (el) {
            if (email) {
                el.textContent = email;
            } else {
                el.hidden = true;
            }
        });

        function close(returnFocus) {
            list.hidden = true;
            toggle.setAttribute("aria-expanded", "false");
            if (returnFocus) toggle.focus();
        }

        toggle.addEventListener("click", function () {
            var open = toggle.getAttribute("aria-expanded") === "true";
            if (open) {
                close(false);
            } else {
                list.hidden = false;
                toggle.setAttribute("aria-expanded", "true");
            }
        });

        document.addEventListener("keydown", function (event) {
            if (event.key === "Escape" && toggle.getAttribute("aria-expanded") === "true") close(true);
        });

        document.addEventListener("click", function (event) {
            if (!list.hidden && !list.contains(event.target) && !toggle.contains(event.target)) close(false);
        });

        list.addEventListener("focusout", function (event) {
            if (event.relatedTarget && !list.contains(event.relatedTarget) && event.relatedTarget !== toggle) {
                close(false);
            }
        });

        $all("[data-logout]").forEach(function (link) {
            link.addEventListener("click", function () {
                Object.keys(KEYS).forEach(function (k) {
                    store.remove(KEYS[k]);
                });
            });
        });
    }

    /* ---------- login.html — step 1: e-mail ---------- */
    function initLoginEmail(root, onCodeSent) {
        var form = $("[data-login-form]", root);
        var input = $("#email", root);
        var error = $("#email-error", root);
        var submit = $("[data-submit]", root);
        var unknown = $("[data-unknown-email]", root);
        var joinHeading = $("#join-title", root);
        var joinLink = $("[data-join-link]", root);

        function validity() {
            var value = input.value.trim();
            if (!value) return "Saisissez votre adresse email.";
            if (!EMAIL_PATTERN.test(value)) return "Cette adresse email semble incomplète. Exemple : nom@exemple.com";
            return "";
        }

        function sync() {
            setActive(submit, validity() === "");
        }

        input.addEventListener("input", function () {
            unknown.hidden = true;
            if (input.getAttribute("aria-invalid") === "true") setFieldError(input, error, validity());
            sync();
        });

        input.addEventListener("blur", function () {
            if (input.value.trim()) setFieldError(input, error, validity());
        });

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            var message = validity();
            setFieldError(input, error, message);
            if (message) {
                input.focus();
                return;
            }
            var email = input.value.trim().toLowerCase();

            if (KNOWN_EMAILS.indexOf(email) === -1) {
                // rejoindre.html pre-fills the address, so the visitor doesn't type it twice.
                joinLink.setAttribute("href", "rejoindre.html?email=" + encodeURIComponent(email));
                unknown.hidden = false;
                joinHeading.focus();
                return;
            }

            // PROTOTYPE: a new code resets the count and the lock — POST /v1/otp answers 200, even while the current
            // code is locked, so the count belongs to the address's current code.
            store.remove(KEYS.otpAttempts);
            store.remove(KEYS.otpLockedUntil);

            store.set(KEYS.email, email);
            store.set(KEYS.otpExpiry, String(Date.now() + OTP_TTL_MS));
            onCodeSent();
        });

        var remembered = store.get(KEYS.email);
        if (remembered && !input.value) input.value = remembered;
        sync();

        // PROTOTYPE: ?error=rate-limited|locked|unknown renders a POST /v1/otp refusal on load, so the state the
        // served page renders from its model (error, email, notice) can be reviewed without submitting.
        var refusal = new URLSearchParams(window.location.search).get("error");
        if (refusal === "rate-limited" || refusal === "locked" || refusal === "unknown") {
            input.value = refusal === "unknown" ? "sandrine.mballa@exemple.com" : "agent@ndopify.com";
            if (refusal === "unknown") {
                joinLink.setAttribute("href", "rejoindre.html?email=" + encodeURIComponent(input.value));
                unknown.hidden = false;
            } else {
                var minutes = 42;
                var message = refusal === "locked"
                    ? "Trop de tentatives. Réessayez dans " + minutes + " minutes."
                    : otpRateLimitedMessage(minutes);
                setFieldError(input, error, message);
            }
            sync();
        }
    }

    /* ---------- login.html — step 2: code ---------- */
    // Listeners are bound once; enter()/leave() run each time the step is shown or hidden.
    function initLoginCode(root) {
        var form = $("[data-code-form]", root);
        var input = $("#code", root);
        var error = $("#code-error", root);
        var submit = $("[data-submit]", root);
        var status = $("[data-status]", root);
        var expiryEl = $("[data-expiry]", root);
        var resend = $("[data-resend]", root);
        var expiryTimer = null;

        function email() {
            return store.get(KEYS.email) || "";
        }

        function expiry() {
            return Number(store.get(KEYS.otpExpiry)) || 0;
        }

        function attempts() {
            return Number(store.get(KEYS.otpAttempts)) || 0;
        }

        function isExpired() {
            return Date.now() >= expiry();
        }

        function codeError() {
            if (isOtpLocked()) return otpLockMessage();
            if (isExpired()) return "Ce code a expiré. Demandez un nouveau code ci-dessous.";
            return "";
        }

        function scheduleExpiry() {
            window.clearTimeout(expiryTimer);
            expiryEl.textContent = formatTime(expiry());
            var remaining = expiry() - Date.now();
            if (remaining <= 0) return;
            expiryTimer = window.setTimeout(function () {
                setFieldError(input, error, codeError());
                if (!isOtpLocked()) announce(status, "Votre code a expiré. Vous pouvez demander un nouveau code.");
                sync();
            }, remaining);
        }

        function validity() {
            var value = input.value.trim();
            if (!value) return "Saisissez le code à 6 chiffres reçu par email.";
            if (!/^\d{6}$/.test(value)) return "Le code contient exactement 6 chiffres.";
            return "";
        }

        function sync() {
            setActive(submit, validity() === "" && !isExpired() && !isOtpLocked());
        }

        input.addEventListener("input", function () {
            var digits = input.value.replace(/\D/g, "").slice(0, 6);
            if (digits !== input.value) input.value = digits;
            if (input.getAttribute("aria-invalid") === "true" && !isExpired() && !isOtpLocked()) {
                setFieldError(input, error, "");
            }
            sync();
        });

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            if (isOtpLocked()) {
                setFieldError(input, error, otpLockMessage());
                input.focus();
                return;
            }
            if (otpLockedUntil() && !isOtpLocked()) {
                // An expired lock starts the count over.
                store.remove(KEYS.otpAttempts);
                store.remove(KEYS.otpLockedUntil);
            }
            if (isExpired()) {
                setFieldError(input, error, "Ce code a expiré. Demandez un nouveau code ci-dessous.");
                input.focus();
                return;
            }
            var message = validity();
            setFieldError(input, error, message);
            if (message) {
                input.focus();
                return;
            }

            if (input.value === WRONG_CODE) {
                var used = attempts() + 1;
                store.set(KEYS.otpAttempts, String(used));
                if (used >= OTP_MAX_ATTEMPTS) {
                    // PROTOTYPE: the 5th wrong code locks the current code, whatever code is asked next (POST /v1/auth).
                    store.set(KEYS.otpLockedUntil, String(Date.now() + OTP_LOCK_MS));
                    setFieldError(input, error, otpLockMessage());
                } else {
                    setFieldError(input, error, otpRemainingMessage(OTP_MAX_ATTEMPTS - used));
                }
                input.select();
                input.focus();
                sync();
                return;
            }

            store.remove(KEYS.otpExpiry);
            store.remove(KEYS.otpAttempts);
            store.remove(KEYS.otpLockedUntil);
            window.location.href = "kyc.html";
        });

        resend.addEventListener("click", function () {
            // PROTOTYPE: a resend is the way out of a lock — POST /v1/otp answers 200, and a new code resets the
            // count and the lock. A real resend calls the API, which applies its own send limit.
            store.remove(KEYS.otpAttempts);
            store.remove(KEYS.otpLockedUntil);
            store.set(KEYS.otpExpiry, String(Date.now() + OTP_TTL_MS));
            input.value = "";
            setFieldError(input, error, "");
            scheduleExpiry();
            sync();
            announce(status, "Nouveau code envoyé à " + maskEmail(email()) + ". Il est valable jusqu'à " + formatTime(expiry()) + ".");
            input.focus();
        });

        return {
            enter: function () {
                $("[data-masked-email]", root).textContent = maskEmail(email());
                input.value = "";
                status.textContent = "";
                setFieldError(input, error, codeError());
                scheduleExpiry();
                sync();
            },
            leave: function () {
                window.clearTimeout(expiryTimer);
            }
        };
    }

    /*
     * login.html — both steps on one page, as slides. Each step is a history entry (?etape=code) so the
     * Back button works, but the URL is never trusted: the code step only opens while a code requested in
     * this session is pending; otherwise (direct link, new tab, after logout) the e-mail step is shown.
     */
    function initLogin() {
        var slides = { email: $('[data-step="email"]'), code: $('[data-step="code"]') };
        var code = initLoginCode(slides.code);

        function state() {
            return window.history.state || {};
        }

        function requestedStep() {
            if (state().step) return state().step;
            return new URLSearchParams(window.location.search).get("etape") === "code" ? "code" : "email";
        }

        function allowed(step) {
            return step === "code" && store.get(KEYS.email) && store.get(KEYS.otpExpiry) ? "code" : "email";
        }

        function urlFor(step) {
            return window.location.pathname + (step === "code" ? "?etape=code" : "");
        }

        function show(step, moveFocus) {
            Object.keys(slides).forEach(function (key) {
                slides[key].hidden = key !== step;
            });
            if (step === "code") code.enter();
            else code.leave();
            if (moveFocus) $("h1", slides[step]).focus();
        }

        function settle(moveFocus) {
            var step = allowed(requestedStep());
            window.history.replaceState({ step: step, depth: state().depth || 0 }, "", urlFor(step));
            show(step, moveFocus);
        }

        initLoginEmail(slides.email, function () {
            window.history.pushState({ step: "code", depth: (state().depth || 0) + 1 }, "", urlFor("code"));
            show("code", true);
        });

        $("[data-change-email]", slides.code).addEventListener("click", function () {
            if (state().depth > 0) {
                window.history.back();
            } else {
                window.history.replaceState({ step: "email", depth: 0 }, "", urlFor("email"));
                show("email", true);
            }
        });

        window.addEventListener("popstate", function () {
            settle(true);
        });
        settle(false);
    }

    /* ---------- Wizard progress ---------- */
    function focusStep(step) {
        step.focus({ preventScroll: true });
        var progress = $(".progress");
        if (progress) progress.scrollIntoView({ block: "start" });
    }

    function setProgress(step, total) {
        var bar = $("[data-progress]");
        if (!bar) return;
        var text = "Étape " + step + " sur " + total;
        bar.setAttribute("aria-valuenow", String(step));
        bar.setAttribute("aria-valuetext", text);
        $("[data-progress-label]").textContent = text;
        $("[data-progress-bar]").style.transform = "scaleX(" + step / total + ")";
    }

    /* ---------- Image downscale for the review slide ---------- */
    // max: the longest side, in pixels (1000 by default).
    function toThumbnail(file, callback, max) {
        var reader = new FileReader();
        reader.onload = function () {
            var img = new Image();
            img.onload = function () {
                max = max || 1000;
                var scale = Math.min(1, max / Math.max(img.width, img.height));
                var canvas = document.createElement("canvas");
                canvas.width = Math.round(img.width * scale);
                canvas.height = Math.round(img.height * scale);
                canvas.getContext("2d").drawImage(img, 0, 0, canvas.width, canvas.height);
                callback(canvas.toDataURL("image/jpeg", 0.8));
            };
            img.onerror = function () {
                callback(null);
            };
            img.src = reader.result;
        };
        reader.onerror = function () {
            callback(null);
        };
        reader.readAsDataURL(file);
    }

    /*
     * kyc.html — the whole identity verification on one page, in three views:
     *   - wizard: recto → verso → selfie → revue as slides. Each slide is a history entry (?etape=verso, ?etape=revue)
     *     so the Back button works, but the URL is never trusted: a slide only opens once every earlier photo
     *     is in this session;
     *   - confirmation: right after the dossier is sent; it has no URL of its own, and a reload shows it again;
     *   - status: once a dossier has been submitted, the page shows only its status (en attente, vérifié, rejeté),
     *     whatever the URL says. A rejected dossier lands on its status, whose button reopens the wizard to send
     *     new documents; reloading keeps that wizard, but coming back to the page later shows the status again.
     */
    var KYC_STEPS = ["recto", "verso", "selfie", "revue"];
    var KYC_SELFIE = 2;
    var KYC_REVIEW = 3;
    // Photos of the dossier, in the order of their slides.
    var KYC_PHOTOS = ["front", "back", "selfie"];
    var KYC_STATUSES = ["attente", "verifie", "rejete"];

    // Photo uploader of one slide (front / back / selfie). onChange runs once a photo is stored.
    function kycUpload(step, onChange) {
        var side = step.getAttribute("data-side");
        var input = $(".upload__input", step);
        var error = $(".field__error", step);
        var preview = $("[data-preview]", step);
        var placeholder = $("[data-placeholder]", step);
        var status = $("[data-upload-status]", step);
        var buttonLabel = $("[data-upload-label]", step);
        var dataKey = KEYS[side];

        // The preview shows the photo; no file name is displayed.
        function showPreview(src) {
            placeImage(preview, src);
            placeholder.hidden = true;
            buttonLabel.textContent = "Changer la photo";
        }

        var saved = store.get(dataKey);
        if (saved) showPreview(saved);

        input.addEventListener("change", function () {
            var file = input.files && input.files[0];
            if (!file) return;

            if (ACCEPTED_TYPES.indexOf(file.type) === -1) {
                setFieldError(input, error, "Format non accepté. Utilisez une photo JPG, PNG ou WEBP.");
                input.value = "";
                return;
            }
            if (file.size > MAX_FILE_BYTES) {
                var size = (file.size / (1024 * 1024)).toFixed(1).replace(".", ",");
                setFieldError(input, error, "Cette photo pèse " + size + " Mo. La taille maximale est de 5 Mo.");
                input.value = "";
                return;
            }

            setFieldError(input, error, "");
            toThumbnail(file, function (thumb) {
                if (!thumb) {
                    setFieldError(input, error, "Impossible de lire cette photo. Essayez avec une autre image.");
                    return;
                }
                use(thumb);
            });
        });

        // Keeps a photo (data URL), whether it comes from a file or from the camera.
        function use(src) {
            setFieldError(input, error, "");
            // If storage is unavailable the preview still shows; the review slide then reports the gap.
            store.set(dataKey, src);
            showPreview(src);
            // Screen readers don't see the preview: say the photo is in.
            announce(status, preview.getAttribute("data-alt").replace("Aperçu", "Photo") + " ajoutée.");
            onChange();
        }

        return {
            input: input,
            use: use,
            done: function () {
                return !!store.get(dataKey);
            }
        };
    }

    /*
     * Selfie: live front camera in the page (getUserMedia), mirrored under an oval guide, captured to a canvas.
     * When the camera can't be used — no support, not HTTPS/localhost, permission refused, no camera — the
     * slide falls back to <input type="file" capture="user">, which opens the phone's own camera app.
     */
    var SELFIE_MAX_HEIGHT = 1000;

    function kycCamera(step, upload) {
        var preview = $("[data-preview]", step);
        var placeholder = $("[data-placeholder]", step);
        var video = $("[data-camera-video]", step);
        var guide = $("[data-camera-guide]", step);
        var start = $("[data-camera-start]", step);
        var shoot = $("[data-camera-shoot]", step);
        var fallback = $("[data-camera-fallback]", step);
        var problem = $("[data-camera-problem]", step);
        var stream = null;
        // Bumped on every stop: a camera that opens after the agent has left the slide is closed at once.
        var session = 0;

        function supported() {
            return !!(window.isSecureContext && navigator.mediaDevices && navigator.mediaDevices.getUserMedia);
        }

        function setLive(on) {
            var photo = $("img", preview);
            video.hidden = !on;
            guide.hidden = !on;
            shoot.hidden = !on;
            start.hidden = on || !fallback.hidden;
            if (photo) photo.hidden = on;
            placeholder.hidden = on || !!photo;
        }

        function stop() {
            session++;
            if (stream) {
                stream.getTracks().forEach(function (track) {
                    track.stop();
                });
            }
            stream = null;
            video.srcObject = null;
            setLive(false);
        }

        function useFallback(message) {
            stop();
            fallback.hidden = false;
            start.hidden = true;
            if (message) {
                $("[data-camera-problem-text]", problem).textContent = message;
                problem.hidden = false;
            }
        }

        function failure(error) {
            var name = error && error.name;
            if (name === "NotAllowedError" || name === "SecurityError") {
                return "Vous n'avez pas autorisé l'accès à la caméra. Autorisez-le dans les réglages de votre " +
                    "navigateur, ou prenez votre selfie avec l'appareil photo de votre téléphone.";
            }
            if (name === "NotFoundError" || name === "OverconstrainedError") {
                return "Aucune caméra n'a été trouvée. Prenez votre selfie avec l'appareil photo de votre téléphone.";
            }
            if (name === "NotReadableError") {
                return "La caméra est utilisée par une autre application. Fermez-la et réessayez, ou prenez votre " +
                    "selfie avec l'appareil photo de votre téléphone.";
            }
            return "La caméra n'a pas pu démarrer. Prenez votre selfie avec l'appareil photo de votre téléphone.";
        }

        start.addEventListener("click", function () {
            if (!isActive(start)) return; // already asking for the camera
            var mine = ++session;
            problem.hidden = true;
            setActive(start, false);
            navigator.mediaDevices
                .getUserMedia({ video: { facingMode: "user", width: { ideal: 1280 }, height: { ideal: 960 } }, audio: false })
                .then(function (opened) {
                    setActive(start, true);
                    if (mine !== session) {
                        opened.getTracks().forEach(function (track) {
                            track.stop();
                        });
                        return;
                    }
                    stream = opened;
                    video.srcObject = opened;
                    setLive(true);
                    video.play().catch(function () {
                        /* autoplay attribute covers it */
                    });
                    shoot.focus();
                })
                .catch(function (error) {
                    setActive(start, true);
                    if (mine === session) useFallback(failure(error));
                });
        });

        shoot.addEventListener("click", function () {
            var vw = video.videoWidth;
            var vh = video.videoHeight;
            if (!vw || !vh) return;
            // Crop the centre of the frame to the 3:4 portrait shown in the preview (object-fit: cover).
            var sw = Math.min(vw, vh * 3 / 4);
            var sh = sw * 4 / 3;
            var scale = Math.min(1, SELFIE_MAX_HEIGHT / sh);
            var canvas = document.createElement("canvas");
            canvas.width = Math.round(sw * scale);
            canvas.height = Math.round(sh * scale);
            // Drawn as the camera sees it, not mirrored: only the live preview is flipped.
            canvas.getContext("2d").drawImage(video, (vw - sw) / 2, (vh - sh) / 2, sw, sh, 0, 0, canvas.width, canvas.height);
            stop();
            upload.use(canvas.toDataURL("image/jpeg", 0.8));
            start.textContent = "Reprendre la photo";
            $("[data-next]", step).focus();
        });

        if (!supported()) useFallback("");
        else if (upload.done()) start.textContent = "Reprendre la photo";

        // Never leave the camera on when the agent leaves the page.
        window.addEventListener("pagehide", stop);

        return {
            leave: stop,
            // Where to send the agent who presses Suivant without a selfie.
            focus: function () {
                (fallback.hidden ? start : upload.input).focus();
            }
        };
    }

    function initKycWizard() {
        var form = $("[data-kyc-form]");
        var slides = KYC_STEPS.map(function (key) {
            return $('[data-step="' + key + '"]', form);
        });
        var views = $all("[data-view]");
        var confirmation = $('[data-view="confirmation"]');
        var heading = $("h1");
        var submit = $("[data-submit]", form);
        var current = 0;

        var uploads = slides.slice(0, KYC_REVIEW).map(function (slide) {
            return kycUpload(slide, function () {
                sync();
            });
        });
        var camera = kycCamera(slides[KYC_SELFIE], uploads[KYC_SELFIE]);

        // Shows the elements of one view; data-view lists every view an element belongs to.
        function setView(name) {
            if (name !== "wizard") camera.leave();
            views.forEach(function (el) {
                el.hidden = el.getAttribute("data-view").split(" ").indexOf(name) === -1;
            });
        }

        // PROTOTYPE: the real status comes from the API. ?statut= sets the status of this session, so each
        // state can be reviewed (?statut=soumission starts over with no dossier).
        function submittedStatus() {
            var requested = new URLSearchParams(window.location.search).get("statut");
            if (requested === "soumission") {
                store.remove(KEYS.submitted);
                store.remove(KEYS.resubmit);
            } else if (KYC_STATUSES.indexOf(requested) !== -1) {
                store.set(KEYS.submitted, requested);
                store.remove(KEYS.resubmit);
            }
            var saved = store.get(KEYS.submitted);
            return KYC_STATUSES.indexOf(saved) !== -1 ? saved : null;
        }

        function showStatus(key, moveFocus) {
            setView("status");
            $all("[data-status]").forEach(function (panel) {
                panel.hidden = panel.getAttribute("data-status") !== key;
            });
            if (moveFocus) heading.focus();
        }

        function firstIncomplete() {
            for (var i = 0; i < uploads.length; i++) {
                if (!uploads[i].done()) return i;
            }
            return KYC_REVIEW;
        }

        function sync() {
            if (current === KYC_REVIEW) setActive(submit, firstIncomplete() === KYC_REVIEW);
            else setActive($("[data-next]", slides[current]), uploads[current].done());
        }

        /* History: each slide is an entry; state = { step, returning, depth } or { done, depth }. */
        function state() {
            return window.history.state || {};
        }

        function urlFor(index) {
            return window.location.pathname + (index > 0 ? "?etape=" + KYC_STEPS[index] : "");
        }

        function requestedStep() {
            if (typeof state().step === "number") return state().step;
            var index = KYC_STEPS.indexOf(new URLSearchParams(window.location.search).get("etape"));
            return index === -1 ? 0 : index;
        }

        // Never open a slide whose predecessors aren't complete, whatever the URL or history entry says.
        function allowed(index) {
            return Math.min(index, firstIncomplete());
        }

        function renderReview() {
            KYC_PHOTOS.forEach(function (side) {
                var src = store.get(KEYS[side]);
                var slot = $('[data-review-image="' + side + '"]', form);
                if (src) placeImage(slot, src, side === "selfie" ? "review__thumb review__thumb--portrait" : "review__thumb");
                $('[data-review-missing="' + side + '"]', form).hidden = !!src;
            });
            $("[data-incomplete]", form).hidden = firstIncomplete() === KYC_REVIEW;
        }

        function show(index, moveFocus) {
            setView("wizard");
            slides.forEach(function (slide, i) {
                slide.hidden = i !== index;
            });
            current = index;
            if (index !== KYC_SELFIE) camera.leave();
            setProgress(index + 1, KYC_STEPS.length);

            var next = $("[data-next]", slides[index]);
            if (next) next.textContent = state().returning ? "Revenir à la revue" : "Suivant";
            if (index === KYC_REVIEW) renderReview();
            sync();

            if (moveFocus) focusStep(slides[index]);
        }

        function go(index, returning) {
            window.history.pushState(
                { step: index, returning: !!returning, depth: (state().depth || 0) + 1 },
                "",
                urlFor(index)
            );
            show(index, true);
        }

        // Step back one history entry when there is one from this wizard, otherwise replace in place.
        function back(index) {
            if (state().depth > 0) {
                window.history.back();
            } else {
                window.history.replaceState({ step: index, returning: false, depth: 0 }, "", urlFor(index));
                show(index, true);
            }
        }

        function next(index) {
            if (!uploads[index].done()) {
                if (index === KYC_SELFIE) camera.focus();
                else uploads[index].input.focus();
                return;
            }
            if (state().returning) back(KYC_REVIEW);
            else go(index + 1);
        }

        function showConfirmation() {
            setView("confirmation");
            confirmation.focus({ preventScroll: true });
            window.scrollTo(0, 0);
        }

        function submitFile() {
            if (!isActive(submit) || firstIncomplete() !== KYC_REVIEW) return;
            setActive(submit, false);
            submit.textContent = "Envoi en cours…";
            announce($("[data-sending]", form), "Envoi de votre dossier en cours.");
            // PROTOTYPE: the real page uploads the three photos, then shows the confirmation on success.
            window.setTimeout(function () {
                store.set(KEYS.submitted, "attente");
                store.remove(KEYS.resubmit);
                KYC_PHOTOS.forEach(function (k) {
                    store.remove(KEYS[k]);
                });
                submit.textContent = "Envoyer mon dossier";
                // The confirmation replaces the review entry: it has no URL, and a reload shows it again.
                window.history.replaceState({ done: true, depth: state().depth || 0 }, "", window.location.pathname);
                showConfirmation();
            }, 600);
        }

        slides.forEach(function (slide, index) {
            var nextButton = $("[data-next]", slide);
            if (nextButton) {
                nextButton.addEventListener("click", function () {
                    next(index);
                });
            }
            // Step 1 has no "Précédent": the wizard is the start of the page. From the review, Next returns to it.
            var prevButton = $("[data-prev]", slide);
            if (prevButton) {
                prevButton.addEventListener("click", function () {
                    if (state().returning) back(KYC_REVIEW);
                    else back(index - 1);
                });
            }
        });

        $all("[data-edit]", form).forEach(function (button) {
            button.addEventListener("click", function () {
                go(KYC_STEPS.indexOf(button.getAttribute("data-edit")), true);
            });
        });

        // The confirmation's entry becomes the status: Back from the status doesn't bring the confirmation back.
        $("[data-show-status]").addEventListener("click", function () {
            window.history.replaceState({ depth: state().depth || 0 }, "", window.location.pathname);
            showStatus(submittedStatus(), true);
        });

        // A rejected dossier: the status invites the agent to send new documents, which reopens the wizard.
        $("[data-restart]").addEventListener("click", function () {
            store.set(KEYS.resubmit, "1");
            window.history.pushState({ step: 0, returning: false, depth: (state().depth || 0) + 1 }, "", urlFor(0));
            show(0, true);
        });

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            if (current === KYC_REVIEW) submitFile();
            else next(current);
        });

        function settle(moveFocus) {
            if (state().done && store.get(KEYS.submitted)) {
                showConfirmation();
                return;
            }
            var status = submittedStatus();
            // Only a wizard entry opened from the rejected status (or its reload) shows the wizard again.
            var resubmitting = status === "rejete" && store.get(KEYS.resubmit) && typeof state().step === "number";
            if (status && !resubmitting) {
                // The status is the page itself: drop ?etape= / ?statut= from the URL.
                window.history.replaceState({ status: true, depth: state().depth || 0 }, "", window.location.pathname);
                showStatus(status, moveFocus);
                return;
            }
            var requested = requestedStep();
            var index = allowed(requested);
            var returning = index === requested && !!state().returning;
            window.history.replaceState({ step: index, returning: returning, depth: state().depth || 0 }, "", urlFor(index));
            show(index, moveFocus);
        }

        window.addEventListener("popstate", function () {
            settle(true);
        });
        settle(false);
    }

    /* ---------- index.html — Espace agent ---------- */
    var URGENT_MS = 15 * 60 * 1000;

    var PROFILE_SAVED = {
        profile: "Votre profil a été mis à jour.",
        photo: "Votre photo de profil a été enregistrée."
    };

    function savedProfile() {
        try {
            return JSON.parse(store.get(KEYS.profile));
        } catch (e) {
            return null;
        }
    }

    // The section only shows while the photo or the biography is missing, or to confirm a save. PROTOTYPE: follows
    // the profile saved by the profile pages; until then, ?profile=complete or ?profile=empty shows the other states.
    function initProfile() {
        var section = $("[data-profile]");
        if (!section) return;
        var params = new URLSearchParams(window.location.search);
        var saved = savedProfile();
        var state = params.get("profile");
        var hasPhoto = saved ? !!saved.photo : state === "complete";
        var hasBio = saved ? !!saved.biography : state !== "empty";

        $("[data-profile-todo=photo]", section).hidden = hasPhoto;
        $("[data-profile-todo=bio]", section).hidden = hasBio;
        $("[data-profile-incomplete]", section).hidden = hasPhoto && hasBio;
        section.hidden = hasPhoto && hasBio;

        // Back from a profile page: confirm the save once, then drop the parameter so a reload doesn't repeat it.
        var message = PROFILE_SAVED[params.get("saved")];
        if (message) {
            $("[data-profile-saved-text]", section).textContent = message;
            $("[data-profile-saved]", section).hidden = false;
            section.hidden = false;
            params.delete("saved");
            var query = params.toString();
            window.history.replaceState(null, "", window.location.pathname + (query ? "?" + query : ""));
        }
    }

    function formatRemaining(ms) {
        var total = Math.max(0, Math.floor(ms / 1000));
        var h = Math.floor(total / 3600);
        var m = Math.floor((total % 3600) / 60);
        var s = total % 60;
        if (h > 0) return h + " h " + String(m).padStart(2, "0") + " min";
        if (m > 0) return m + " min " + String(s).padStart(2, "0") + " s";
        return s + " s";
    }

    function acceptedMandates() {
        try {
            return JSON.parse(store.get(KEYS.accepted)) || [];
        } catch (e) {
            return [];
        }
    }

    // PROTOTYPE: an accepted offer: the mandate becomes the agent's (its page unlocks, it joins "Mes mandats") and
    // leaves "Mandats proposés". mandate.html?id=…&outcome=accepted is production's redirect after the accept, so
    // that URL replays the whole result, the flash included; an id already accepted keeps its own acceptance date.
    function acceptOffer(id) {
        if (!MANDATES[id]) return;
        var ids = acceptedMandates();
        if (ids.indexOf(id) !== -1) return;
        ids.push(id);
        store.set(KEYS.accepted, JSON.stringify(ids));
        saveState(id, { status: "ASSIGNED", acceptedAt: Date.now() });
    }

    function initAssignments() {
        var list = $("[data-assignments]");
        if (!list) return;
        var status = $("[data-assignments-status]");
        var section = $("[data-assignments-section]");
        // Where the focus goes once the last offer is declined: the section is gone.
        var after = $("#mandates-title");
        after.setAttribute("tabindex", "-1");

        // PROTOTYPE: ?assignments=empty shows an agent without offers.
        if (new URLSearchParams(window.location.search).get("assignments") === "empty") {
            $all("[data-assignment]", list).forEach(function (item) {
                item.remove();
            });
        }

        // An offer accepted earlier in the session is no longer proposed, as production's PENDING filter leaves it
        // out: its page is the mandate, with the "accepted" flash (mandate.html?id=…&outcome=accepted).
        var accepted = acceptedMandates();
        $all("[data-assignment]", list).forEach(function (item) {
            if (accepted.indexOf(item.getAttribute("data-mandate-id")) !== -1) item.remove();
        });

        function pending() {
            return $all("[data-assignment]:not([data-closed])", list);
        }

        // No offer: no section at all.
        function syncEmpty() {
            section.hidden = $all("[data-assignment]", list).length === 0;
            syncPrimary();
            updateHomeIntro();
        }

        // Only the first open offer is a primary accept: the rest are secondary.
        function syncPrimary() {
            pending().forEach(function (item, index) {
                var accept = $("[data-accept]", item);
                if (accept) accept.className = "btn " + (index === 0 ? "btn--primary" : "btn--secondary");
            });
        }

        // Replaces the card's actions (and the details' timer) by an outcome message.
        function close(item, kind, title, text) {
            item.setAttribute("data-closed", kind);
            item.removeAttribute("data-urgent");
            $("[data-actions]", item).hidden = true;
            $("[data-decline-confirm]", item).hidden = true;
            $all("[data-timer]", item).forEach(function (el) {
                el.hidden = true;
            });
            var alert = document.createElement("div");
            alert.className = "alert alert--" + kind;
            var body = document.createElement("div");
            var strong = document.createElement("p");
            strong.className = "alert__title";
            strong.textContent = title;
            var p = document.createElement("p");
            p.textContent = text;
            body.appendChild(strong);
            body.appendChild(p);
            alert.appendChild(body);
            $("article", item).appendChild(alert);
        }

        function remove(item) {
            var items = $all("[data-assignment]", list);
            var next = items[items.indexOf(item) + 1] || items[items.indexOf(item) - 1];
            item.remove();
            syncEmpty();
            var target = next ? $("h3", next) : after;
            if (next) target.setAttribute("tabindex", "-1");
            target.focus();
        }

        // The offer that expires first leads; the others follow. Moving the nodes keeps the fixtures' markup readable.
        $all("[data-assignment]", list).slice().sort(function (a, b) {
            return (parseFloat(a.getAttribute("data-expires-in")) || 0) -
                (parseFloat(b.getAttribute("data-expires-in")) || 0);
        }).forEach(function (item) {
            list.appendChild(item);
        });

        $all("[data-assignment]", list).forEach(function (item) {
            var minutes = parseFloat(item.getAttribute("data-expires-in")) || 0;
            item.expiresAt = Date.now() + minutes * 60 * 1000;

            var actions = $("[data-actions]", item);
            var confirm = $("[data-decline-confirm]", item);
            var accept = $("[data-accept]", item);

            accept.addEventListener("click", function () {
                if (!isActive(accept)) return;
                setActive(accept, false);
                accept.textContent = "Acceptation…";
                // PROTOTYPE: simulates POST /v1/assignments/{id}/accept, then production's redirect to the mandate
                // with the "accepted" flash (AssignmentController.accept).
                window.setTimeout(function () {
                    var id = item.getAttribute("data-mandate-id");
                    acceptOffer(id);
                    window.location.href = "mandate.html?id=" + encodeURIComponent(id) + "&outcome=accepted";
                }, 600);
            });

            $("[data-decline]", item).addEventListener("click", function () {
                actions.hidden = true;
                confirm.hidden = false;
                $("[data-decline-cancel]", item).focus();
            });

            $("[data-decline-cancel]", item).addEventListener("click", function () {
                confirm.hidden = true;
                actions.hidden = false;
                $("[data-decline]", item).focus();
            });

            $("[data-decline-confirmed]", item).addEventListener("click", function () {
                // PROTOTYPE: simulates POST /v1/assignments/{id}/decline.
                announce(status, "Mandat refusé. Il sera proposé à un autre agent.");
                remove(item);
            });
        });

        function tick() {
            var now = Date.now();
            pending().forEach(function (item) {
                var left = item.expiresAt - now;
                if (left <= 0) {
                    close(item, "warning", "Délai expiré", "Ce mandat a été proposé à un autre agent.");
                    announce(status, "Un mandat a expiré.");
                    return;
                }
                $all("[data-timer-value]", item).forEach(function (el) {
                    el.textContent = formatRemaining(left);
                });
                if (left < URGENT_MS) item.setAttribute("data-urgent", "");
            });
            syncPrimary();
            updateHomeIntro();
        }

        syncEmpty();
        tick();
        window.setInterval(tick, 1000);
    }

    // The triage header: the day, and what is waiting, so the first screen answers "what now?".
    function updateHomeIntro() {
        var date = $("[data-home-date]");
        if (!date) return;
        date.textContent = new Intl.DateTimeFormat("fr-FR", {
            weekday: "long", day: "numeric", month: "long"
        }).format(new Date());
        var list = $("[data-assignments]");
        var offers = list ? $all("[data-assignment]:not([data-closed])", list) : [];
        var urgent = offers.filter(function (item) {
            return item.hasAttribute("data-urgent");
        }).length;
        var visits = window.NpcVisits && window.NpcVisits.homeCounts
            ? window.NpcVisits.homeCounts() : { requested: 0, today: 0, todayOwn: 0 };
        setHomeCount("offers", offers.length, "mandat à traiter", "mandats à traiter", urgent);
        // #555 / #724: the offers shown on the home — live and in-window ended alike —; 0 when the section is
        // hidden or its read failed.
        var dealSection = $("[data-home-offers-section]");
        var deals = 0;
        if (dealSection && !dealSection.hidden) {
            $all("[data-home-offers-group]", dealSection).forEach(function (group) {
                if (group.hidden) return;
                deals += $all(".offer-row", group).filter(function (row) {
                    return !row.hidden;
                }).length;
            });
        }
        setHomeCount("deals", deals, "offre à suivre", "offres à suivre", 0);
        setHomeCount("requested", visits.requested, "visite à confirmer", "visites à confirmer", 0);
        setHomeCount("today", visits.today, "visite aujourd'hui", "visites aujourd'hui", 0);
        // An agent whose only visit today is hosted lands on the hosted block, not on an empty Visites one.
        var todayItem = $('[data-home-count="today"]');
        var todayLink = todayItem ? $("a", todayItem) : null;
        if (todayLink) {
            todayLink.setAttribute("href",
                visits.todayOwn > 0 ? "#visits-title" : "#co-brokerage-visits-title");
        }
        $("[data-home-counts]").hidden = offers.length + deals + visits.requested + visits.today === 0;
    }

    function setHomeCount(name, count, one, many, urgent) {
        var item = $('[data-home-count="' + name + '"]');
        if (!item) return;
        item.hidden = count === 0;
        $("[data-home-count-value]", item).textContent = count;
        $("[data-home-count-label]", item).textContent = count > 1 ? many : one;
        var tag = $("[data-home-urgent]", item);
        if (tag) {
            tag.hidden = urgent === 0;
            tag.textContent = urgent > 0 ? "· " + urgent + " expire bientôt" : "";
        }
    }

    window.NpcHome = { updateIntro: updateHomeIntro };

    // #555 / #724: ?offers=empty hides the section and its count (nothing runs); ?offers=unavailable shows the
    // error alert with no group and no count; ?offers=ended-only leaves the in-window ended cards (the section
    // and the count remain, and a group without a card is hidden). The default renders the full section without
    // JavaScript.
    function initHomeOffers() {
        var section = $("[data-home-offers-section]");
        if (!section) return;
        var state = new URLSearchParams(window.location.search).get("offers");
        if (state === "empty") {
            section.hidden = true;
        } else if (state === "unavailable") {
            $all("[data-home-offers-group]", section).forEach(function (group) {
                group.hidden = true;
            });
            var error = $("[data-home-offers-error]", section);
            if (error) error.hidden = false;
        } else if (state === "ended-only") {
            $all(".offer-row:not([data-offer-ended])", section).forEach(function (row) {
                row.hidden = true;
            });
            $all("[data-home-offers-group]", section).forEach(function (group) {
                var shown = $all(".offer-row", group).some(function (row) {
                    return !row.hidden;
                });
                group.hidden = !shown;
            });
        }
    }

    function initAgentHome() {
        initProfile();
        initMandates();
        initAssignments();
        initHomeOffers();
        updateHomeIntro();
    }

    /* ---------- The agent's mandates (index.html › Mes mandats, mandate.html) ---------- */

    // PROTOTYPE: the agent's mandates, as GET /v1/mandates/{id} (+ its customer) would return them. 101 to 103 are
    // the offers of index.html, the agent's once accepted; 201 to 203 are already its own, at the status of their
    // initial state (dates in days from now). "fields" is the search, as UpdateMandateRequest names it: once edited
    // (mandate/edit.html), the session's copy replaces it (see fieldsOf). Title and criteria are derived from it.
    // v2: listingType is RENTAL unless set (Mandate.listingType, ndopify-dto); 104 (a buyer's search for a plot of
    // land, offered) and 301 (a seller's villa, signed, its listing to create) are SALE mandates (see isSale).
    var MANDATES = {
        101: {
            party: "client",
            createdAt: -4,
            contact: {
                firstName: "Aïcha",
                lastName: "Mbarga",
                whatsapp: "+237699123456",
                email: "aicha.mbarga@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso", "Akwa"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "2",
                parkings: "1",
                area: 80,
                amenities: ["dedicatedWaterMeter", "waterWell", "dedicatedElectricityMeter", "generatorSet",
                    "roadPaved", "securityGuard"],
                price: 150000,
                movingPeriod: "WITHIN_1_MONTH",
                comments: "Proche d'une école pour mes deux enfants.\nRez-de-chaussée ou premier étage."
            }
        },
        102: {
            party: "bailleur",
            createdAt: -6,
            contact: {
                firstName: "Paul",
                lastName: "Ekwalla",
                whatsapp: "+237677987654",
                email: "paul.ekwalla@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonanjo"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "STUDIO",
                furnitureType: "FULLY_FURNISHED",
                rooms: "1",
                parkings: "0",
                area: 30,
                amenities: ["waterMeter", "electricityMeter", "trackAccessibleByCar", "securedFenced"],
                price: 75000,
                movingPeriod: "WITHIN_3_MONTHS",
                securityDeposit: 2
            }
        },
        103: {
            party: "client",
            createdAt: -2,
            contact: {
                firstName: "Marie-Claire",
                lastName: "Ndjock",
                whatsapp: "+237655443322",
                email: "mc.ndjock@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Akwa", "Bonanjo", "Deïdo"],
                propertyCategory: "COMMERCIAL",
                propertyType: "OFFICE",
                furnitureType: "ANY",
                parkings: "3+",
                area: 150,
                amenities: ["dedicatedWaterMeter", "dedicatedElectricityMeter", "solarPanel", "roadPaved",
                    "securityGuard", "videoSurveillance"],
                price: 400000,
                movingPeriod: "AFTER_3_MONTHS"
            }
        },
        // v2: a buyer's search (SEARCH · SALE), offered: a total budget, no "/ mois", no furniture.
        104: {
            party: "client",
            listingType: "SALE",
            createdAt: -1,
            contact: {
                firstName: "Hervé",
                lastName: "Ngando",
                whatsapp: "+33612345678",
                email: "herve.ngando@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Logbessou", "Japoma"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 500,
                // v2 (#253): the documents this buyer requires of the seller (any one of them is enough, see the note
                // on mandate.html — #256).
                titleDocuments: ["LAND_TITLE", "SURVEY_PLAN"],
                amenities: ["trackAccessibleByCar", "electricityMeter"],
                price: 15000000,
                movingPeriod: "WITHIN_3_MONTHS",
                comments: "J'habite en France : visites en vidéo WhatsApp de préférence.\nTerrain titré pour construire."
            }
        },
        201: {
            party: "client",
            createdAt: -30,
            initial: { status: "ASSIGNED", acceptedAt: -1 },
            contact: {
                firstName: "Jean-Pierre",
                lastName: "Fotso",
                whatsapp: "+237670112233",
                email: "jp.fotso@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Kotto", "Logpom"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "HOUSE",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "2",
                area: 150,
                amenities: ["dedicatedWaterMeter", "waterTank", "dedicatedElectricityMeter", "roadPaved",
                    "securedFenced"],
                price: 250000,
                movingPeriod: "WITHIN_3_MONTHS",
                comments: "Une cour pour garer deux voitures."
            }
        },
        202: {
            party: "client",
            createdAt: -12,
            initial: { status: "PENDING_APPROVAL", acceptedAt: -5, requestedAt: -2 },
            contact: {
                firstName: "Grâce",
                lastName: "Nkoulou",
                whatsapp: "+237691554433",
                email: "grace.nkoulou@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonamoussadi", "Makepe"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "FULLY_FURNISHED",
                rooms: "1",
                parkings: "0",
                amenities: ["waterMeter", "electricityMeter", "trackAccessibleByCar", "securityGuard"],
                price: 120000,
                movingPeriod: "WITHIN_1_MONTH",
                // #427: the rental's co-brokerage estimate uses the rent over the lease term (12 × 120 000).
                leaseTerm: 12
            }
        },
        203: {
            party: "bailleur",
            createdAt: -24,
            initial: { status: "APPROVED", acceptedAt: -24, requestedAt: -21, approvedAt: -19 },
            contact: {
                firstName: "Emmanuel",
                lastName: "Tchoua",
                whatsapp: "+237677001122",
                email: "e.tchoua@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                area: 120,
                amenities: ["dedicatedWaterMeter", "waterWell", "dedicatedElectricityMeter", "generatorSet",
                    "roadPaved", "securityGuard", "videoSurveillance"],
                price: 300000,
                movingPeriod: "WITHIN_1_MONTH",
                // The landlord's terms (offer-property.html), copied into the listing (see createListing)
                securityDeposit: 3,
                advanceRent: 6
            }
        },
        // A signed search: the matcher found listings of the agent's inventory for it (see MATCHES).
        204: {
            party: "client",
            // #835: the mandate's own per-visit fee (5 000 FCFA)
            visitFee: 5000,
            createdAt: -8,
            initial: { status: "APPROVED", acceptedAt: -12, requestedAt: -10, approvedAt: -8 },
            contact: {
                firstName: "Sandrine",
                lastName: "Eboa",
                whatsapp: "+237699887766",
                email: "sandrine.eboa@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                amenities: ["waterTank", "generatorSet", "securedFenced"],
                price: 250000,
                movingPeriod: "WITHIN_3_MONTHS",
                // #446: the searched lease term, read against each match's listing in "Pourquoi ce bien ?"
                leaseTerm: 12
            }
        },
        // A few more active mandates, so the card list has more than one page's worth (see MANDATE_PAGE_SIZE).
        205: {
            party: "client",
            createdAt: -3,
            initial: { status: "ASSIGNED", acceptedAt: -2 },
            contact: {
                firstName: "Yannick",
                lastName: "Mballa",
                whatsapp: "+237655778899",
                email: "y.mballa@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonamoussadi"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "2",
                parkings: "1",
                area: 70,
                amenities: ["waterMeter", "electricityMeter", "trackAccessibleByCar"],
                price: 180000,
                movingPeriod: "WITHIN_1_MONTH",
                // #447: a renter's search with a lease term and some terms (no notice: its row is left out of the
                // contract page's "Ce que le client signera").
                securityDeposit: 2,
                advanceRent: 3,
                leaseTerm: 12
            }
        },
        206: {
            party: "client",
            createdAt: -1,
            initial: { status: "APPROVED", acceptedAt: -10, requestedAt: -9, approvedAt: -7 },
            contact: {
                firstName: "Nadège",
                lastName: "Atangana",
                whatsapp: "+237690112244",
                email: "n.atangana@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "STUDIO",
                furnitureType: "FULLY_FURNISHED",
                rooms: "1",
                parkings: "0",
                area: 35,
                amenities: ["waterMeter", "electricityMeter", "securedFenced"],
                price: 95000,
                movingPeriod: "WITHIN_1_MONTH"
            }
        },
        207: {
            party: "bailleur",
            createdAt: -20,
            initial: { status: "PENDING_APPROVAL", acceptedAt: -7, requestedAt: -5 },
            contact: {
                firstName: "Serge",
                lastName: "Kamga",
                whatsapp: "+237677334455",
                email: "s.kamga@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonanjo"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "DUPLEX",
                furnitureType: "UNFURNISHED",
                rooms: "4",
                parkings: "2",
                area: 200,
                amenities: ["dedicatedWaterMeter", "waterTank", "dedicatedElectricityMeter", "generatorSet",
                    "roadPaved", "securityGuard"],
                price: 450000,
                movingPeriod: "AFTER_3_MONTHS",
                securityDeposit: 3,
                advanceRent: 6,
                // #445: a landlord's 2-month lease, which its listing (sample 707) inherits.
                // #447: its notice and availability date, as listing.mjml prints them.
                leaseTerm: 2,
                noticePeriod: 3,
                availableFrom: isoDate(Date.now() + 30 * 24 * 60 * 60 * 1000)
            }
        },
        // #275: rental mandates stored before land stopped being let. Their saved Terrain stays readable and
        // savable — mandate/edit.html shows it checked and enabled, though a rental no longer offers it. #293 keeps
        // the usage a stored row was saved under (the #290 realignment to Résidentiel is dropped), so a sale offers
        // it under both. 208 a renter's search, 209 a landlord's property; neither has a card on index.html, so they
        // are opened by id (mandate/edit.html?id=208, ?id=209).
        208: {
            party: "client",
            createdAt: -45,
            initial: { status: "ASSIGNED", acceptedAt: -3 },
            contact: {
                firstName: "Bertrand",
                lastName: "Mvondo",
                whatsapp: "+237699445577",
                email: "b.mvondo@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Japoma"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 600,
                amenities: ["waterMeter", "roadPaved", "securedFenced"],
                price: 150000,
                movingPeriod: "WITHIN_3_MONTHS",
                comments: "Terrain pour un atelier de menuiserie, clôturé."
            }
        },
        209: {
            party: "bailleur",
            createdAt: -52,
            initial: { status: "ASSIGNED", acceptedAt: -6 },
            contact: {
                firstName: "Odile",
                lastName: "Ngo Bell",
                whatsapp: "+237677334466",
                email: "odile.ngobell@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Logbessou"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 800,
                amenities: ["waterMeter", "electricityMeter", "trackAccessibleByCar", "securedFenced"],
                price: 200000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2
            }
        },
        // #304: a rental building stored before Immeuble became sale-only. Its type stays checked and enabled in
        // Commercial, its usage saved as stored, and a save keeps it; its surface and its furniture stay the rental
        // questions it had (no count, no document), while its rooms and parking, no longer asked, keep their stored
        // value. No card on index.html: opened by URL.
        210: {
            party: "bailleur",
            createdAt: -40,
            initial: { status: "ASSIGNED", acceptedAt: -8 },
            contact: {
                firstName: "Solange",
                lastName: "Etoundi",
                whatsapp: "+237677554433",
                email: "s.etoundi@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "COMMERCIAL",
                propertyType: "BUILDING",
                // A rental building keeps the rental questions it had: its surface and its furniture.
                area: 300,
                furnitureType: "UNFURNISHED",
                amenities: ["dedicatedWaterMeter", "dedicatedElectricityMeter", "generatorSet", "roadPaved",
                    "securedFenced", "securityGuard"],
                price: 900000,
                movingPeriod: "WITHIN_3_MONTHS",
                securityDeposit: 3,
                advanceRent: 2
            }
        },
        // v2: a seller's villa (LISTING · SALE), signed: its listing is still to create. A sale price, no rental terms.
        301: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -15,
            initial: { status: "APPROVED", acceptedAt: -15, requestedAt: -12, approvedAt: -10 },
            contact: {
                firstName: "Rodrigue",
                lastName: "Essomba",
                whatsapp: "+237699445566",
                email: "r.essomba@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "VILLA",
                rooms: "5",
                parkings: "3+",
                area: 450,
                amenities: ["dedicatedWaterMeter", "waterWell", "dedicatedElectricityMeter", "generatorSet",
                    "roadPaved", "securedFenced", "securityGuard"],
                price: 250000000,
                movingPeriod: "WITHIN_1_MONTH",
                comments: "Titre foncier disponible."
            }
        },
        // v2: a seller's plot of land (LISTING · SALE), signed: no rooms nor parking, its surface and ownership documents.
        302: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -9,
            initial: { status: "APPROVED", acceptedAt: -9, requestedAt: -7, approvedAt: -5 },
            // #427: a non-default co-brokerage share (7 % of 45M, then 40 % of that commission).
            coBrokerageShare: 40,
            contact: {
                firstName: "Carine",
                lastName: "Mbarga",
                whatsapp: "+237655223344",
                email: "c.mbarga@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Yaoundé",
                neighbourhoods: ["Mendong"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 800,
                amenities: ["securedFenced", "roadPaved"],
                price: 45000000,
                movingPeriod: "WITHIN_3_MONTHS",
                ownershipDocuments: ["LAND_TITLE", "SURVEY_PLAN"]
            }
        },
        // v2 (#258): the buyers of the villa of mandate 301 (SEARCH · SALE, signed): closing the seller's mandate on
        // that deal closes the buyer's search too. 303 is also matched on another agent's villa (see MATCHES): closing
        // it there leaves that listing and its mandate alone.
        303: {
            party: "client",
            listingType: "SALE",
            createdAt: -13,
            initial: { status: "APPROVED", acceptedAt: -13, requestedAt: -11, approvedAt: -10 },
            contact: {
                firstName: "Mireille",
                lastName: "Tchoumi",
                whatsapp: "+237690778899",
                email: "m.tchoumi@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "VILLA",
                rooms: "4",
                parkings: "2",
                area: 350,
                amenities: ["dedicatedWaterMeter", "waterTank", "generatorSet", "roadPaved", "securedFenced",
                    "securityGuard"],
                price: 240000000,
                movingPeriod: "WITHIN_1_MONTH",
                comments: "Achat comptant, acte de vente chez le notaire de Bonapriso."
            }
        },
        304: {
            party: "client",
            listingType: "SALE",
            createdAt: -8,
            initial: { status: "APPROVED", acceptedAt: -8, requestedAt: -7, approvedAt: -5 },
            contact: {
                firstName: "Patrice",
                lastName: "Owona",
                whatsapp: "+237677445566",
                email: "p.owona@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "VILLA",
                rooms: "5",
                parkings: "3+",
                area: 400,
                amenities: ["waterWell", "dedicatedElectricityMeter", "generatorSet", "roadPaved", "securedFenced"],
                price: 260000000,
                movingPeriod: "WITHIN_1_MONTH",
                comments: "Prêt bancaire déjà accordé."
            }
        },
        // v2 (#274): a building sold as a whole is captured by two counts, levels and units, instead of rooms,
        // parking and amenities. 305 is a seller's building (LISTING · SALE), signed: its listing is to create; 306 is
        // a buyer's search for one (SEARCH · SALE), signed, with its matches (see MATCHES). A building is offered
        // under Commercial for a sale only.
        305: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -18,
            // Accepted, its contract not sent yet: the building sample's edit page is reachable (only an ASSIGNED
            // or PENDING_APPROVAL mandate is editable), and "Modifier le mandat" opens it.
            initial: { status: "ASSIGNED", acceptedAt: -18 },
            // #427: no contract yet, so the section reads "0 %" alone; the sample covers a zero share.
            coBrokerageShare: 0,
            contact: {
                firstName: "Jacqueline",
                lastName: "Ngo Mback",
                whatsapp: "+237677889900",
                email: "j.ngomback@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "COMMERCIAL",
                propertyType: "BUILDING",
                levels: 3,
                units: 12,
                area: 850,
                amenities: [],
                price: 250000000,
                movingPeriod: "WITHIN_3_MONTHS",
                comments: "Immeuble loué au mois, vendu avec ses baux en cours."
            }
        },
        306: {
            party: "client",
            listingType: "SALE",
            createdAt: -11,
            initial: { status: "APPROVED", acceptedAt: -11, requestedAt: -9, approvedAt: -7 },
            contact: {
                firstName: "Bertrand",
                lastName: "Fouda",
                whatsapp: "+237690334455",
                email: "b.fouda@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "COMMERCIAL",
                propertyType: "BUILDING",
                levels: 3,
                units: 10,
                area: 800,
                amenities: [],
                price: 250000000,
                movingPeriod: "WITHIN_1_MONTH",
                comments: "Achat pour investissement locatif, comptant."
            }
        },
        // v2 (#287): land sellers whose *Le bien* carries the ownership documents: 307 and 308 declared the same two
        // documents (their sent listings are 703 and 704), 309 declared none (its DRAFT is 705). No card on
        // index.html: they open by URL (mandate.html?id=307, listing/bien.html?id=703…), like 208 and 209.
        307: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -26,
            initial: { status: "APPROVED", acceptedAt: -26, requestedAt: -24, approvedAt: -22 },
            contact: {
                firstName: "Étienne",
                lastName: "Abena",
                whatsapp: "+237677556677",
                email: "e.abena@example.com",
                period: "Matin"
            },
            fields: {
                city: "Yaoundé",
                neighbourhoods: ["Nkolbisson"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 600,
                amenities: ["roadPaved", "securedFenced"],
                price: 30000000,
                movingPeriod: "WITHIN_3_MONTHS",
                ownershipDocuments: ["LAND_TITLE", "SURVEY_PLAN"],
                comments: "Terrain borné, vendu avec son plan de bornage."
            }
        },
        308: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -31,
            initial: { status: "APPROVED", acceptedAt: -31, requestedAt: -29, approvedAt: -27 },
            contact: {
                firstName: "Odette",
                lastName: "Ngo Bassong",
                whatsapp: "+237690667788",
                email: "o.ngobassong@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Logbessou"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 1000,
                amenities: ["trackAccessibleByCar", "securedFenced"],
                price: 55000000,
                movingPeriod: "WITHIN_1_MONTH",
                ownershipDocuments: ["LAND_TITLE", "SURVEY_PLAN"],
                comments: "Titre foncier et plan de bornage de 2023."
            }
        },
        309: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -19,
            initial: { status: "APPROVED", acceptedAt: -19, requestedAt: -17, approvedAt: -15 },
            contact: {
                firstName: "Armand",
                lastName: "Fotso",
                whatsapp: "+237655889900",
                email: "a.fotso@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Japoma"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 400,
                amenities: ["trackAccessibleByCar", "electricityMeter"],
                price: 12000000,
                movingPeriod: "WITHIN_3_MONTHS",
                // #287: the seller declared no document at all (the section's empty state).
                ownershipDocuments: [],
                comments: "Terrain non titré, papiers en cours."
            }
        },
        // #304: a land seller (LISTING · SALE) whose three ownership documents and grouped 1 200 m² surface show the
        // edit page's documents fieldset and its price per m². Its area is grouped as stored ("1 200"). No card on
        // index.html: opened by URL.
        310: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -22,
            initial: { status: "ASSIGNED", acceptedAt: -9 },
            contact: {
                firstName: "Lucie",
                lastName: "Ngo Mballa",
                whatsapp: "+237699223344",
                email: "l.ngombella@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Japoma"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "LAND",
                area: 1200,
                amenities: ["roadPaved", "securedFenced"],
                price: 60000000,
                movingPeriod: "WITHIN_3_MONTHS",
                ownershipDocuments: ["LAND_TITLE", "SURVEY_PLAN", "CERTIFICATE_OF_OWNERSHIP"],
                comments: "Terrain borné, vendu avec titre foncier et plan de bornage."
            }
        },
        // #329: a buyer's search (SEARCH · SALE) cancelled after its approval, so that its *Documents* section shows
        // read-only (no add, rename, replace nor delete). No card on index.html: opened by URL.
        311: {
            party: "client",
            listingType: "SALE",
            createdAt: -40,
            initial: { status: "CANCELLED", acceptedAt: -38, requestedAt: -36, approvedAt: -34, closedAt: -3,
                cancellationCode: "FOUND_VIA_OTHER_AGENT" },
            // #427: a cancelled mandate keeps the section readable, without its Modifier link.
            coBrokerageShare: 30,
            contact: {
                firstName: "Blaise",
                lastName: "Nkoulou",
                whatsapp: "+237677334455",
                email: "b.nkoulou@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Makepe", "Kotto"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "VILLA",
                rooms: "3",
                parkings: "1",
                area: 300,
                amenities: ["dedicatedWaterMeter", "dedicatedElectricityMeter", "roadPaved"],
                price: 60000000,
                movingPeriod: "WITHIN_3_MONTHS",
                comments: "Achat avec un prêt bancaire."
            }
        },
        // #375: a seller's villa (LISTING · SALE), signed, whose listing 706 is verified but not yet published; the
        // neutral publication-in-progress block is explained on its own page. No card on index.html: opened by URL,
        // and through listing.html?id=706.
        312: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -6,
            initial: { status: "APPROVED", acceptedAt: -6, requestedAt: -4, approvedAt: -3 },
            contact: {
                firstName: "Léonie",
                lastName: "Ngo Bassong",
                whatsapp: "+237699667788",
                email: "l.ngobassong@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonamoussadi"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "VILLA",
                rooms: "4",
                parkings: "2",
                area: 300,
                amenities: ["dedicatedWaterMeter", "waterWell", "dedicatedElectricityMeter", "generatorSet",
                    "roadPaved", "securedFenced", "securityGuard"],
                price: 180000000,
                movingPeriod: "WITHIN_1_MONTH",
                comments: "Titre foncier disponible, visite en semaine après 17 h."
            }
        },
        // #489: the two sides of one deal, closed on the accepted offer 8007 (see OFFERS). 313 is the buyer's search,
        // 314 the seller's / landlord's listing mandate; both carry the offer's id and its two approval dates, so their
        // closed panels can name it. 315 is a legacy closure, made through the old closing wizard: no offer line.
        313: {
            party: "client",
            createdAt: -46,
            initial: { status: "CLOSED", acceptedAt: -44, requestedAt: -42, approvedAt: -40, closedAt: -2,
                finalPrice: 245000, dealOfferId: "8007", buyerApprovedAt: -6, ownerApprovedAt: -2,
                closedListingId: "4025", closedByMandate: "314" },
            contact: {
                firstName: "Béatrice",
                lastName: "Ngo",
                whatsapp: "+237699332211",
                email: "b.ngo@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                amenities: ["waterTank", "generatorSet", "securedFenced"],
                price: 250000,
                movingPeriod: "WITHIN_1_MONTH",
                leaseTerm: 12
            }
        },
        314: {
            party: "bailleur",
            createdAt: -60,
            initial: { status: "CLOSED", acceptedAt: -58, requestedAt: -55, approvedAt: -52, closedAt: -2,
                finalPrice: 245000, dealOfferId: "8007", buyerApprovedAt: -6, ownerApprovedAt: -2,
                closedClientName: "Béatrice Ngo", closedClientMandate: "313", closedListingId: "4025" },
            contact: {
                firstName: "Rose",
                lastName: "Mbappe",
                whatsapp: "+237677889900",
                email: "r.mbappe@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                area: 110,
                amenities: ["dedicatedWaterMeter", "dedicatedElectricityMeter", "securedFenced"],
                price: 245000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 3,
                leaseTerm: 12
            }
        },
        // The legacy closure: the old wizard closed it, without any offer (no dealOfferId). It keeps that page's
        // record and gains no offer line (#489).
        315: {
            party: "client",
            createdAt: -70,
            initial: { status: "CLOSED", acceptedAt: -68, requestedAt: -66, approvedAt: -64, closedAt: -20,
                finalPrice: 260000 },
            contact: {
                firstName: "Jules",
                lastName: "Atangana",
                whatsapp: "+237690554433",
                email: "j.atangana@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                amenities: ["waterTank", "securedFenced"],
                price: 260000,
                movingPeriod: "WITHIN_3_MONTHS",
                leaseTerm: 12
            }
        },
        // #732: a landlord's mandate cancelled 8 days ago, one day past the home's 7-day grace window: it never
        // enters Mes mandats › Terminés (315, closed 20 days ago, neither). No card on index.html: opened by URL.
        316: {
            party: "bailleur",
            createdAt: -30,
            initial: { status: "CANCELLED", acceptedAt: -28, requestedAt: -26, approvedAt: -24, closedAt: -8,
                cancellationCode: "CHANGE_OF_PLANS" },
            contact: {
                firstName: "Hervé",
                lastName: "Ekambi",
                whatsapp: "+237699440312",
                email: "h.ekambi@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Akwa"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "STUDIO",
                furnitureType: "FURNISHED",
                rooms: "1",
                parkings: "0",
                area: 35,
                amenities: ["dedicatedElectricityMeter"],
                price: 150000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2,
                leaseTerm: 12
            }
        },
        // #737: an approved search with a single match in the pool — the #43 case on TEST: its only match is a
        // stayed ACCEPTED match (its listing cancelled) whose only offer ended, with no visit. Its activity line
        // reads « 1 bien · 1 intéressé · 1 offre », the same figures as its home card. No card on index.html:
        // opened by URL, like 315 and 316.
        317: {
            party: "client",
            createdAt: -9,
            initial: { status: "APPROVED", acceptedAt: -9, requestedAt: -7, approvedAt: -5 },
            contact: {
                firstName: "Nadia",
                lastName: "Talla",
                whatsapp: "+237699112233",
                email: "n.talla@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "2",
                parkings: "1",
                area: 65,
                amenities: ["waterTank", "securedFenced"],
                price: 180000,
                movingPeriod: "WITHIN_1_MONTH",
                leaseTerm: 12
            }
        },
        // #738: a landlord's LISTING mandate cancelled after approval, with its listing 14 CANCELLED too (the
        // observed case of mandate #35 / listing #14, synthetic fixtures). Its *Suivi des correspondances* keeps
        // the history read-only; no listing card. No card on index.html: cancelled 12 days ago, past the home's
        // 7-day window. Kept at 319 to avoid #737's own fixtures.
        319: {
            party: "bailleur",
            createdAt: -45,
            initial: { status: "CANCELLED", acceptedAt: -43, requestedAt: -41, approvedAt: -39, closedAt: -12,
                cancellationCode: "CHANGE_OF_PLANS", closedListingId: "14" },
            contact: {
                firstName: "Denise",
                lastName: "Nkolo",
                whatsapp: "+237699550014",
                email: "d.nkolo@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                area: 110,
                amenities: ["dedicatedWaterMeter", "dedicatedElectricityMeter", "securedFenced"],
                price: 280000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 3,
                leaseTerm: 12
            }
        },
        // #738: a landlord's LISTING mandate cancelled before the customer ever approved it (no approvedAt, no
        // listing): its page renders no *Suivi des correspondances* section. No card on index.html: cancelled
        // 10 days ago, past the home's 7-day window.
        320: {
            party: "bailleur",
            createdAt: -22,
            initial: { status: "CANCELLED", acceptedAt: -21, closedAt: -10, cancellationCode: "OTHER" },
            contact: {
                firstName: "Marthe",
                lastName: "Tchoumi",
                whatsapp: "+237677550019",
                email: "m.tchoumi@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Akwa"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "STUDIO",
                furnitureType: "FURNISHED",
                rooms: "1",
                parkings: "0",
                area: 32,
                amenities: ["waterMeter", "electricityMeter"],
                price: 130000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2,
                leaseTerm: 12
            }
        },
        // #779: a seller's LISTING · SALE mandate closed on its own inventory offer 8052, for the received-offer page's
        // read-only `closed-sale` state. Closed 20 days ago, past the home's 7-day window: no card on index.html.
        321: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -50,
            initial: { status: "CLOSED", acceptedAt: -50, requestedAt: -48, approvedAt: -45, closedAt: -20,
                finalPrice: 230000000, dealOfferId: "8052", buyerApprovedAt: -22, ownerApprovedAt: -20,
                closedClientName: "Patrice Owona", closedListingId: "603" },
            contact: {
                firstName: "Odile",
                lastName: "Manga",
                whatsapp: "+237699550321",
                email: "o.manga@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "VILLA",
                rooms: "4",
                parkings: "2",
                area: 280,
                amenities: ["dedicatedWaterMeter", "dedicatedElectricityMeter", "securedFenced"],
                price: 230000000,
                movingPeriod: "WITHIN_1_MONTH"
            }
        },
        322: {
            party: "bailleur",
            listingType: "SALE",
            createdAt: -40,
            initial: { status: "CLOSED", acceptedAt: -38, requestedAt: -36, approvedAt: -34, closedAt: -1,
                finalPrice: 500000000, dealOfferId: "8080", buyerApprovedAt: -5, ownerApprovedAt: -1,
                closedClientName: "Ariane Tchouta", closedClientMandate: "331" },
            coBrokerageShare: 50,
            contact: {
                firstName: "Léonie",
                lastName: "Ngo Bassong",
                whatsapp: "+237699667788",
                email: "l.ngobassong@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "VILLA",
                rooms: "5",
                parkings: "2",
                area: 400,
                amenities: ["dedicatedWaterMeter", "waterTank", "dedicatedElectricityMeter", "generatorSet",
                    "roadPaved", "securedFenced", "securityGuard"],
                price: 500000000,
                movingPeriod: "WITHIN_1_MONTH",
                comments: "Villa avec titre foncier, visite sur rendez-vous."
            }
        },
        324: {
            party: "bailleur",
            createdAt: -30,
            initial: { status: "CLOSED", acceptedAt: -30, approvedAt: -30, closedAt: -1,
                finalPrice: 180000, dealOfferId: "8082", buyerApprovedAt: -4, ownerApprovedAt: -1,
                closedClientName: "Boris Tchatchoua", closedClientMandate: "333" },
            contact: {
                firstName: "Hervé",
                lastName: "Ekambi",
                whatsapp: "+237699440312",
                email: "h.ekambi@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Akwa"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "STUDIO",
                furnitureType: "FURNISHED",
                rooms: "1",
                parkings: "0",
                area: 35,
                amenities: ["dedicatedElectricityMeter", "waterTank"],
                price: 180000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2,
                leaseTerm: 12,
                comments: "Ajouté depuis le chat."
            }
        },
        325: {
            party: "bailleur",
            createdAt: -35,
            initial: { status: "CLOSED", acceptedAt: -33, requestedAt: -31, approvedAt: -29, closedAt: -1,
                finalPrice: 300000, dealOfferId: "8081", buyerApprovedAt: -6, ownerApprovedAt: -1,
                closedClientName: "Ariane Tchouta", closedClientMandate: "332" },
            coBrokerageShare: 50,
            contact: {
                firstName: "Emmanuel",
                lastName: "Nkolo",
                whatsapp: "+237699771122",
                email: "e.nkolo@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "FURNISHED",
                rooms: "3",
                parkings: "1",
                area: 110,
                amenities: ["dedicatedWaterMeter", "dedicatedElectricityMeter", "securedFenced", "generatorSet"],
                price: 300000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2,
                leaseTerm: 12,
                comments: "Meublé, disponible immédiatement."
            }
        },
        331: {
            party: "bailleur",
            createdAt: -4,
            initial: { status: "APPROVED", approvedAt: -4, chatOnboarded: true },
            contact: {
                firstName: "Clarisse",
                lastName: "Ndongo",
                whatsapp: "+237699550331",
                email: "c.ndongo@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                area: 90,
                amenities: ["waterMeter", "electricityMeter", "securedFenced"],
                price: 200000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2,
                leaseTerm: 12
            }
        },
        332: {
            party: "bailleur",
            createdAt: -34,
            initial: { status: "CLOSED", approvedAt: -34, closedAt: -2, finalPrice: 195000, dealOfferId: "8072",
                buyerApprovedAt: -8, ownerApprovedAt: -2, chatOnboarded: true },
            contact: {
                firstName: "Étienne",
                lastName: "Kamga",
                whatsapp: "+237699550332",
                email: "e.kamga@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonamoussadi"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "FURNISHED",
                rooms: "2",
                parkings: "1",
                area: 72,
                amenities: ["dedicatedWaterMeter", "waterTank", "securedFenced"],
                price: 200000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2,
                leaseTerm: 12
            }
        },
        333: {
            party: "bailleur",
            createdAt: -18,
            initial: { status: "CANCELLED", approvedAt: -18, closedAt: -1, cancellationCode: "CHANGE_OF_PLANS",
                chatOnboarded: true },
            contact: {
                firstName: "Victoire",
                lastName: "Ndjock",
                whatsapp: "+237699550333",
                email: "v.ndjock@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Akwa"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "STUDIO",
                furnitureType: "UNFURNISHED",
                rooms: "1",
                parkings: "0",
                area: 35,
                amenities: ["waterMeter", "electricityMeter"],
                price: 120000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 2,
                advanceRent: 2,
                leaseTerm: 12
            }
        },
        334: {
            party: "bailleur",
            createdAt: -10,
            initial: { status: "UNDER_OFFER", approvedAt: -10, ownerApprovedAt: -2, chatOnboarded: true },
            contact: {
                firstName: "Aristide",
                lastName: "Nguea",
                whatsapp: "+237699550334",
                email: "a.nguea@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "HOUSE",
                furnitureType: "UNFURNISHED",
                rooms: "4",
                parkings: "2",
                area: 180,
                amenities: ["dedicatedElectricityMeter", "generatorSet", "roadPaved", "securedFenced"],
                price: 450000,
                movingPeriod: "WITHIN_1_MONTH",
                securityDeposit: 3,
                advanceRent: 3,
                leaseTerm: 12
            }
        },
        // #738: the search mandates of the new proposal-card samples on mandates 203 / 314 / 319 (the agent's own
        // clients: their cards link to their search mandate page). No card on index.html: opened by URL only.
        231: {
            party: "client",
            createdAt: -18,
            initial: { status: "APPROVED", acceptedAt: -18, requestedAt: -16, approvedAt: -14 },
            contact: {
                firstName: "Yolande",
                lastName: "Tchana",
                whatsapp: "+237699550231",
                email: "y.tchana@example.com",
                period: "Matin"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"],
                price: 300000,
                movingPeriod: "WITHIN_1_MONTH",
                leaseTerm: 12
            }
        },
        232: {
            party: "client",
            createdAt: -16,
            initial: { status: "APPROVED", acceptedAt: -16, requestedAt: -14, approvedAt: -12 },
            contact: {
                firstName: "Éric",
                lastName: "Foning",
                whatsapp: "+237699550232",
                email: "e.foning@example.com",
                period: "Soirée"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"],
                price: 280000,
                movingPeriod: "WITHIN_1_MONTH",
                leaseTerm: 12
            }
        },
        233: {
            party: "client",
            createdAt: -20,
            initial: { status: "APPROVED", acceptedAt: -20, requestedAt: -18, approvedAt: -16 },
            contact: {
                firstName: "Pascale",
                lastName: "Meno",
                whatsapp: "+237699550233",
                email: "p.meno@example.com",
                period: "Après-midi"
            },
            fields: {
                city: "Douala",
                neighbourhoods: ["Bonapriso"],
                propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT",
                furnitureType: "UNFURNISHED",
                rooms: "3",
                parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"],
                price: 310000,
                movingPeriod: "WITHIN_1_MONTH",
                leaseTerm: 12
            }
        },
        241: {
            party: "client",
            createdAt: -14,
            initial: { status: "APPROVED", acceptedAt: -14, requestedAt: -12, approvedAt: -10 },
            contact: { firstName: "Aline", lastName: "Ngo Bakang", whatsapp: "+237690550241",
                email: "a.ngobakang@example.com", period: "Matin" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        242: {
            party: "client",
            createdAt: -13,
            initial: { status: "APPROVED", acceptedAt: -13, requestedAt: -11, approvedAt: -9 },
            contact: { firstName: "Boris", lastName: "Tchatchoua", whatsapp: "+237690550242",
                email: "b.tchatchoua@example.com", period: "Soirée" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        243: {
            party: "client",
            createdAt: -12,
            initial: { status: "APPROVED", acceptedAt: -12, requestedAt: -10, approvedAt: -8 },
            contact: { firstName: "Diane", lastName: "Kengne", whatsapp: "+237690550243",
                email: "d.kengne@example.com", period: "Matin" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        244: {
            party: "client",
            createdAt: -11,
            initial: { status: "APPROVED", acceptedAt: -11, requestedAt: -9, approvedAt: -7 },
            contact: { firstName: "Eugène", lastName: "Ndjock", whatsapp: "+237690550244",
                email: "e.ndjock@example.com", period: "Après-midi" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        245: {
            party: "client",
            createdAt: -15,
            initial: { status: "APPROVED", acceptedAt: -15, requestedAt: -13, approvedAt: -11 },
            contact: { firstName: "Florence", lastName: "Nkolo", whatsapp: "+237690550245",
                email: "f.nkolo@example.com", period: "Matin" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        246: {
            party: "client",
            createdAt: -16,
            initial: { status: "APPROVED", acceptedAt: -16, requestedAt: -14, approvedAt: -12 },
            contact: { firstName: "Gaston", lastName: "Talla", whatsapp: "+237690550246",
                email: "g.talla@example.com", period: "Soirée" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        247: {
            party: "client",
            createdAt: -17,
            initial: { status: "APPROVED", acceptedAt: -17, requestedAt: -15, approvedAt: -13 },
            contact: { firstName: "Hortense", lastName: "Ewodo", whatsapp: "+237690550247",
                email: "h.ewodo@example.com", period: "Matin" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        248: {
            party: "client",
            createdAt: -18,
            initial: { status: "APPROVED", acceptedAt: -18, requestedAt: -16, approvedAt: -14 },
            contact: { firstName: "Ismaël", lastName: "Tankeu", whatsapp: "+237690550248",
                email: "i.tankeu@example.com", period: "Après-midi" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        249: {
            party: "client",
            createdAt: -19,
            initial: { status: "APPROVED", acceptedAt: -19, requestedAt: -17, approvedAt: -15 },
            contact: { firstName: "Josiane", lastName: "Mboum", whatsapp: "+237690550249",
                email: "j.mboum@example.com", period: "Matin" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        250: {
            party: "client",
            createdAt: -20,
            initial: { status: "APPROVED", acceptedAt: -20, requestedAt: -18, approvedAt: -16 },
            contact: { firstName: "Kévin", lastName: "Ndoumbe", whatsapp: "+237690550250",
                email: "k.ndoumbe@example.com", period: "Soirée" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        },
        251: {
            party: "client",
            createdAt: -21,
            initial: { status: "APPROVED", acceptedAt: -21, requestedAt: -19, approvedAt: -17 },
            contact: { firstName: "Laurette", lastName: "Ebongue", whatsapp: "+237690550251",
                email: "l.ebongue@example.com", period: "Matin" },
            fields: {
                city: "Douala", neighbourhoods: ["Bonapriso"], propertyCategory: "RESIDENTIAL",
                propertyType: "APARTMENT", furnitureType: "UNFURNISHED", rooms: "3", parkings: "1",
                amenities: ["waterMeter", "electricityMeter", "securedFenced"], price: 300000,
                movingPeriod: "WITHIN_1_MONTH", leaseTerm: 12
            }
        }
    };

    /*
     * #448: the nationality given with each mandate (Mandate.nationality, ISO 3166-1 alpha-2), kept in its "fields"
     * as UpdateMandateRequest names it: a mandate's own value, never the customer's (another mandate of the same
     * customer keeps its own). 202's customer and offer 103's are French (expats: 103's card on index.html shows the
     * Expat badge), 102, 201 and 208 were created before #448 and have none ("Non renseignée"); every other one is
     * Cameroonian. 104 lives in France but is Cameroonian: the phone's
     * country says nothing about the nationality.
     */
    var TENANT_COUNTRY = "CM";
    var NATIONALITY_SAMPLES = { 103: "FR", 202: "FR", 102: null, 201: null, 208: null };
    Object.keys(MANDATES).forEach(function (id) {
        var f = MANDATES[id].fields;
        if (f.nationality !== undefined) return;
        f.nationality = Object.prototype.hasOwnProperty.call(NATIONALITY_SAMPLES, id)
            ? NATIONALITY_SAMPLES[id] : TENANT_COUNTRY;
    });

    // #448: the French names of the countries the prototype lists — the subset the wizards' and the edit page's
    // selects carry (production: Locale.getISOCountries(), Locale.FRENCH display names, a French Collator).
    var COUNTRY_NAMES = {
        CM: "Cameroun", ZA: "Afrique du Sud", DZ: "Algérie", DE: "Allemagne", BE: "Belgique", BJ: "Bénin",
        BF: "Burkina Faso", CA: "Canada", CN: "Chine", CG: "Congo-Brazzaville", CD: "Congo-Kinshasa",
        CI: "Côte d’Ivoire", ES: "Espagne", US: "États-Unis", FR: "France", GA: "Gabon", GH: "Ghana",
        GQ: "Guinée équatoriale", IN: "Inde", IT: "Italie", LB: "Liban", ML: "Mali", MA: "Maroc", NE: "Niger",
        NG: "Nigeria", CF: "République centrafricaine", GB: "Royaume-Uni", RU: "Russie", SN: "Sénégal",
        CH: "Suisse", TD: "Tchad", TG: "Togo", TN: "Tunisie", ZW: "Zimbabwe"
    };

    // "Cameroun", "France", or "Non renseignée" for none (a mandate created before #448) or an unknown code.
    function nationalityLabel(code) {
        return (code && COUNTRY_NAMES[code]) || "Non renseignée";
    }

    // Expat is derived, never stored: a known nationality other than the tenant's country.
    function isExpat(code) {
        return !!code && !!COUNTRY_NAMES[code] && code !== TENANT_COUNTRY;
    }

    /* ---------- v2: sale or rental (Mandate.listingType) ---------- */

    // A SALE mandate: a buyer's search or a seller's property. Everything else is a RENTAL, as before.
    function isSale(id) {
        return !!MANDATES[id] && MANDATES[id].listingType === "SALE";
    }

    // A displayed amount, short and in the tenant's French form (#292): "500 FCFA", "150K FCFA", "1,25M FCFA",
    // "1,5G FCFA". K keeps at most one decimal, M and G two, half-up, trailing zeros dropped, and the unit is
    // bumped after rounding (999 950 → "1M FCFA", never "1000K FCFA"). The prototype hard-codes the French comma
    // and FCFA; production reads the tenant's locale and currency symbol (TenantFormatter.compactMoney).
    function formatMoney(amount) {
        var n = Math.abs(Number(amount) || 0);
        var sign = Number(amount) < 0 ? "-" : "";
        function rounded(value, decimals) {
            var factor = Math.pow(10, decimals);
            return Math.round(value * factor) / factor;
        }
        function text(value, decimals) {
            return String(value.toFixed(decimals)).replace(/\.?0+$/, "").replace(".", ",");
        }
        var value;
        if (n < 1000) {
            value = String(n);
        } else {
            var k = rounded(n / 1000, 1);
            if (k < 1000) {
                value = text(k, 1) + "K";
            } else {
                var m = rounded(n / 1000000, 2);
                value = m < 1000 ? text(m, 2) + "M" : text(rounded(n / 1000000000, 2), 2) + "G";
            }
        }
        return sign + value + "\u00A0FCFA";
    }

    // The mandate's price as a card shows it: short, "/ mois" for a rental only.
    function formatPriceOf(id, amount) {
        return formatMoney(amount) + (isSale(id) ? "" : " / mois");
    }

    // The mandate's type badge ("Vente" / "Location"): a status pill of the type variant, beside the status on the
    // mandate page and on its cards. It is static markup ([data-deal-tag]); this sets its label from the mandate, so a
    // rental reads "Location" too.
    function setDealTag(tag, id) {
        if (!tag || !MANDATES[id]) return;
        tag.className = "status-tag status-tag--type";
        tag.textContent = isSale(id) ? "Vente" : "Location";
    }

    /*
     * The page's sale wording: on a SALE mandate, an element with data-sale-text takes that text (its rental text is
     * the markup's), [data-rental-only] is hidden — its fields disabled and no longer required, so they aren't
     * validated — and [data-sale-only] shown (its fields enabled). A RENTAL page is left as written.
     */
    function applyDealWording(sale, root) {
        root = root || document;
        $all("[data-sale-text]", root).forEach(function (el) {
            if (!el.hasAttribute("data-rental-text")) el.setAttribute("data-rental-text", el.textContent);
            el.textContent = sale ? el.getAttribute("data-sale-text") : el.getAttribute("data-rental-text");
        });
        function toggle(selector, show) {
            $all(selector, root).forEach(function (el) {
                el.hidden = !show;
                $all("input, select, textarea", el).forEach(function (control) {
                    control.disabled = !show;
                    if (!show) control.required = false;
                });
            });
        }
        toggle("[data-rental-only]", !sale);
        toggle("[data-sale-only]", sale);
    }

    /* The search's labels, as the find-property wizard words them. "ANY" is the UI's "Indifférent". */
    var CATEGORY_LABELS = { RESIDENTIAL: "Résidentiel", COMMERCIAL: "Commercial" };
    var PROPERTY_TYPE_LABELS = {
        ROOM: "Chambre",
        STUDIO: "Studio",
        APARTMENT: "Appartement",
        HOUSE: "Maison",
        VILLA: "Villa",
        DUPLEX: "Duplex",
        RETAIL: "Boutique, local commercial",
        OFFICE: "Bureau",
        INDUSTRIAL: "Entrepôt, local industriel",
        BUILDING: "Immeuble",
        LAND: "Terrain",
        ANY: "Indifférent"
    };
    // In the title ("Locataire · Boutique"): one word.
    var PROPERTY_TYPE_SHORT = { RETAIL: "Boutique", INDUSTRIAL: "Entrepôt", ANY: "Tout type" };
    var FURNITURE_LABELS = { FULLY_FURNISHED: "Oui", UNFURNISHED: "Non", ANY: "Indifférent" };
    var PARKING_LABELS = { "0": "Aucune", "3+": "3+", ANY: "Indifférent" };
    // A land sale's ownership documents (TitleDocumentType, ndopify-dto): the only criteria a villa, apartment, …
    // sale or a rental never shows.
    var OWNERSHIP_DOCUMENT_LABELS = {
        LAND_TITLE: "Titre foncier",
        SURVEY_PLAN: "Plan de bornage",
        CERTIFICATE_OF_OWNERSHIP: "Certificat de propriété"
    };
    var MOVING_LABELS = {
        WITHIN_1_MONTH: "Dans moins de 1 mois",
        WITHIN_3_MONTHS: "Dans 1 à 3 mois",
        AFTER_3_MONTHS: "Dans plus de 3 mois"
    };
    var AMENITY_GROUPS = [
        ["Accès à l'eau", [["waterMeter", "Compteur d'eau"], ["dedicatedWaterMeter", "Compteur d'eau individuel"],
            ["waterTank", "Citerne"], ["waterWell", "Forage"]]],
        ["Accès à l'électricité", [["electricityMeter", "Compteur électrique"],
            ["dedicatedElectricityMeter", "Compteur électrique individuel"], ["generatorSet", "Groupe électrogène"],
            ["solarPanel", "Panneaux solaires"]]],
        ["Accès routier", [["roadPaved", "Route bitumée"], ["trackAccessibleByCar", "Piste accessible en voiture"],
            ["trackInaccessibleByCar", "Piste accessible à pied seulement"]]],
        ["Sécurité", [["securedFenced", "Clôturé et sécurisé"], ["securityGuard", "Gardien"],
            ["videoSurveillance", "Vidéosurveillance"]]]
    ];

    // The visit's kind, as an icon: a camera for a video call, a house on site. Its words for screen readers.
    var VISIT_ICONS = {
        VIDEO: '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true" focusable="false"><rect x="2" y="6" width="14" height="12" rx="2"/><path d="m16 10 6-3v10l-6-3z"/></svg>',
        IN_PERSON: '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true" focusable="false"><path d="M3 11 12 4l9 7"/><path d="M5 10v10h14V10"/><path d="M10 20v-6h4v6"/></svg>'
    };

    function fieldsOf(id) {
        var saved = mandateStates()[id];
        return saved && saved.fields ? saved.fields : MANDATES[id].fields;
    }

    // The customer's details, as mandate/customer-edit.html saves them (the mandate copy's "contact").
    function contactOf(id) {
        var saved = mandateStates()[id];
        return saved && saved.contact ? saved.contact : MANDATES[id].contact;
    }

    // "Aïcha Mbarga"
    function contactName(contact) {
        return [contact.firstName, contact.lastName].filter(Boolean).join(" ");
    }

    // The kind of mandate, before its title (cards, mandate page): a magnifying glass for a search (the agent looks
    // for a property), a key for a listing (the owner's property, to let). Not a house: the visit cards use one for
    // "Sur place". Decorative: the title says "Locataire" / "Propriétaire".
    var KIND_ICONS = {
        search: '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>',
        listing: '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><circle cx="7.5" cy="15.5" r="4.5"/><path d="m10.7 12.3 9.8-9.8M17 6l3 3M14.5 8.5l2 2"/></svg>'
    };

    function setKindIcon(el, id) {
        if (el) el.innerHTML = KIND_ICONS[MANDATES[id].party === "bailleur" ? "listing" : "search"];
    }

    function titleOf(id) {
        var f = fieldsOf(id);
        var type = PROPERTY_TYPE_SHORT[f.propertyType] || PROPERTY_TYPE_LABELS[f.propertyType] || "Tout type";
        // "Propriétaire", as the public site's menu says it (not "Bailleur"); v2: "Vendeur" / "Acheteur" for a sale
        var owner = MANDATES[id].party === "bailleur";
        var role = isSale(id) ? (owner ? "Vendeur" : "Acheteur") : (owner ? "Propriétaire" : "Locataire");
        return role + " · " + type;
    }

    // Who the mandate is for: the card's title. Null when the customer couldn't be loaded: the card then keeps the
    // role and type as its title (see render in initMandates).
    function clientNameOf(id) {
        var contact = contactOf(id);
        return contact ? contactName(contact) : null;
    }

    // The search as [term, value] rows: sector, amount and date first (a card's three facts), then the rest.
    // [noDocuments] is the PROTOTYPE's ?documents=none (a land purchase requiring no document).
    function criteriaOf(id, noDocuments) {
        var f = fieldsOf(id);
        var owner = MANDATES[id].party === "bailleur";
        var sale = isSale(id);
        var n = f.neighbourhoods.length;
        // v2: a sale reads "Prix" (a seller's asking price) / "Budget" (a buyer's), no "/ mois", and "Achat prévu" /
        // "Disponibilité"; it has no furniture.
        var priceTerm = sale ? (owner ? "Prix" : "Budget") : (owner ? "Loyer" : "Budget");
        var dateTerm = owner ? "Disponibilité" : (sale ? "Achat prévu" : "Emménagement");
        var rows = [
            [n > 1 ? "Secteurs" : "Secteur", (n ? f.neighbourhoods.join(", ") : "Toute la ville") + " — " + f.city],
            [priceTerm, formatPriceOf(id, f.price)],
            [dateTerm, MOVING_LABELS[f.movingPeriod]],
            ["Catégorie", CATEGORY_LABELS[f.propertyCategory]],
            ["Type de propriété", PROPERTY_TYPE_LABELS[f.propertyType] || "Indifférent"]
        ];
        // #445: a rental's lease term, right after the date; a sale, or a rental created before #445, has no row.
        if (!sale && f.leaseTerm) rows.splice(3, 0, ["Durée du bail", f.leaseTerm + " mois"]);
        if (f.furnitureType && !sale) rows.push(["Meublé", FURNITURE_LABELS[f.furnitureType]]);
        if (f.rooms) rows.push(["Chambres", f.rooms]);
        if (f.parkings) rows.push(["Parking", PARKING_LABELS[f.parkings] || f.parkings]);
        // v2 (#274): a building sold is captured by its levels and its units, never by rooms or parking. A buyer
        // answers "Indifférent" (stored as null); a seller declares them.
        if (sale && f.propertyType === "BUILDING") {
            rows.push(["Étages", f.levels == null ? "Indifférent" : String(f.levels)]);
            rows.push(["Unités", f.units == null ? "Indifférent" : String(f.units)]);
        }
        if (f.area) rows.push([owner ? "Surface" : "Surface souhaitée", f.area + " m²"]);
        // v2 (#253): a land purchase's required documents (the same TitleDocumentType enum as the seller's ownership
        // documents), after the surface; "Aucun document exigé" when the buyer requires none. The mandate page keeps
        // this row visible, with the note of #256 under it.
        if (sale && !owner && f.propertyType === "LAND") {
            var documents = (noDocuments ? [] : f.titleDocuments || []).map(function (doc) {
                return OWNERSHIP_DOCUMENT_LABELS[doc];
            }).filter(Boolean);
            rows.push(["Documents exigés", documents.join(" · ") || "Aucun document exigé"]);
        }
        // v2: a land sale's ownership documents (a villa, apartment, … sale or a rental never shows the row).
        if (sale && f.propertyType === "LAND" && f.ownershipDocuments && f.ownershipDocuments.length) {
            rows.push(["Document de propriété", f.ownershipDocuments.map(function (id) {
                return OWNERSHIP_DOCUMENT_LABELS[id];
            }).filter(Boolean).join(" · ")]);
        }
        AMENITY_GROUPS.forEach(function (group) {
            var labels = group[1].filter(function (a) {
                return f.amenities.indexOf(a[0]) !== -1;
            }).map(function (a) {
                return a[1];
            });
            if (labels.length) rows.push([group[0], labels.join(", ")]);
        });
        if (f.comments) rows.push(["Autres précisions", f.comments]);
        return rows;
    }

    var DAY_MS = 24 * 60 * 60 * 1000;
    // Assigné, En approbation, Actif: listed in "Mes mandats". CLOSED is "Fermé" (lease signed), CANCELLED "Annulé".
    // #516: UNDER_OFFER stays an active mandate (the deal is parked, not concluded).
    var ACTIVE_STATUSES = ["ASSIGNED", "PENDING_APPROVAL", "APPROVED", "UNDER_OFFER"];
    // A triage page: five mandates on the home page, the rest folded ("Voir les N autres mandats").
    var MANDATE_PAGE_SIZE = 5;
    // #732: ndopify.partner-central.home.ended-days, the home's grace window — an ended mandate (CLOSED, CANCELLED)
    // stays in Mes mandats › Terminés this many days after its closedAt (inclusive), as the ended visits do
    // (visit.js's GRACE) and the Offres intro copy says. Mirrors ndopify-server's ndopify.offer.home.ended-days.
    var HOME_ENDED_DAYS = 7;
    var ENDED_STATUSES = ["CLOSED", "CANCELLED"];
    // The ended card's tag and date wording: production's MandateRules tags (Clôturé / Annulé, neutral).
    var ENDED_TAGS = { CLOSED: ["Clôturé", "Clôturé le "], CANCELLED: ["Annulé", "Annulé le "] };
    // ndopify.contract.signature.ttl-days and ndopify.mandate.contract.duration-months.
    var SIGNATURE_TTL_DAYS = 7;
    var CONTRACT_MONTHS = 6;
    // ndopify.mandate.contract.sale-commission-rate and .rental-commission-rate (#424): the page's prefilled rate
    // when the mandate has no contract yet. A sale's commission is a percentage of the final sale price; a rental's,
    // of the signed lease's total rent over its duration — one month per 12 is 8,33 %.
    var SALE_COMMISSION_RATE = "5";
    var RENTAL_COMMISSION_RATE = "8,33";
    // The contract each sample's mandate carries, as GET /v1/mandates/{id}'s terms read it (#424): only the values
    // that differ from the defaults (6 months, the type's commission rate). A mandate with a requestedAt has one; a
    // sample absent here keeps the defaults. 202 is a rental whose contract states 10 %, the "Renvoyer" case; 302 is
    // a seller's sale at 7 %.
    var CONTRACT_TERMS = {
        202: { commissionRate: "10" },
        302: { commissionRate: "7" }
    };

    var RECORDED_COMMISSIONS = {
        301: { rate: "5", base: 240000000, leaseTerm: null, coBrokerageShare: null },
        304: { rate: "5", base: 240000000, leaseTerm: null, coBrokerageShare: null },
        313: { rate: "8,33", base: 2940000, leaseTerm: 12, coBrokerageShare: null },
        314: { rate: "8,33", base: 2940000, leaseTerm: 12, coBrokerageShare: null },
        322: { rate: "5", base: 500000000, leaseTerm: null, coBrokerageShare: 12500000 },
        325: { rate: "8,33", base: 3600000, leaseTerm: 12, coBrokerageShare: 150000 }
    };

    var STATUS_TAGS = {
        ASSIGNED: ["Assigné", "info"],
        PENDING_APPROVAL: ["En approbation", "warning"],
        APPROVED: ["Actif", "success"],
        UNDER_OFFER: ["Sous offre", "success"],
        CLOSED: ["Fermé", "neutral"],
        CANCELLED: ["Annulé", "neutral"]
    };

    // MandateCancellationCode, as the cancel form words them.
    var CANCELLATION_LABELS = {
        FOUND_INDEPENDENTLY: "trouvé sans votre aide",
        FOUND_VIA_OTHER_AGENT: "trouvé par un autre agent",
        CHANGE_OF_PLANS: "changement de projet",
        UNREALISTIC_CRITERIA: "critères irréalistes",
        UNSATISFACTORY_SERVICE: "insatisfait du service",
        OTHER: "autre raison"
    };

    var DATE_FORMAT = new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "long", year: "numeric" });
    // Where room is short (a status tag): "26 oct. 2026", as the tenant's dateFormat in the served pages.
    // The cards' dates (Mes mandats, Suivi des correspondances), as the BFF's tenant dateFormat: "1 nov. 2026".
    var SHORT_DATE_FORMAT = new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "short", year: "numeric" });
    var CHECK_MARK = '<svg class="icon" viewBox="0 0 20 20" aria-hidden="true" focusable="false"><circle cx="10" cy="10" r="8.25" fill="none" stroke="currentColor" stroke-width="1.5"/><path d="m6.5 10.25 2.5 2.5 4.5-5" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/></svg>';
    // A done tracker step: filled by CSS, the state is carried for screen readers only.
    var DONE_MARK = '<span class="visually-hidden">Terminé</span>';
    var SKIPPED_MARK = '<span class="visually-hidden">Sans objet</span>';

    function formatDate(ms) {
        return DATE_FORMAT.format(new Date(ms));
    }

    function formatShortDate(ms) {
        return SHORT_DATE_FORMAT.format(new Date(ms));
    }

    // A date that never breaks inside itself ("1 déc. 2026" alone on its line), for a list row or a wrapped sentence.
    function tightDate(text) {
        return text.replace(/ /g, "\u00A0");
    }

    // "2 décembre 2026 à 10h30", for a hosted co-brokerage visit's slot
    function formatVisitAt(ms) {
        var d = new Date(ms);
        return formatDate(ms) + " à " + (d.getHours() < 10 ? "0" : "") + d.getHours() + "h" +
            (d.getMinutes() < 10 ? "0" : "") + d.getMinutes();
    }

    function addMonths(ms, months) {
        var d = new Date(ms);
        d.setMonth(d.getMonth() + months);
        return d.getTime();
    }

    function signatureDeadline(state) {
        return state.requestedAt + SIGNATURE_TTL_DAYS * DAY_MS;
    }

    // Anti-bypass: an agent only sees its own mandates, the offers it accepted included.
    function ownsMandate(id) {
        var mandate = MANDATES[id];
        return !!mandate && (!!mandate.initial || acceptedMandates().indexOf(id) !== -1);
    }

    function mandateStates() {
        try {
            return JSON.parse(store.get(KEYS.mandates)) || {};
        } catch (e) {
            return {};
        }
    }

    // { status, acceptedAt, requestedAt?, approvedAt?, closedAt?, finalPrice?, cancellationCode?, cancellationReason? }
    // A date is stored in days from now in the fixtures; every other number (a final price, a share) stays as it is.
    var MANDATE_DATE_KEYS = ["acceptedAt", "requestedAt", "approvedAt", "closedAt", "buyerApprovedAt",
        "ownerApprovedAt", "forwardedAt", "answeredAt", "withdrawnAt", "submittedAt", "editedAt"];

    function stateOf(id) {
        var saved = mandateStates()[id];
        if (saved) return saved;
        var initial = MANDATES[id].initial || { status: "ASSIGNED", acceptedAt: 0 };
        var state = {};
        Object.keys(initial).forEach(function (key) {
            var value = initial[key];
            state[key] = typeof value === "number" && MANDATE_DATE_KEYS.indexOf(key) !== -1
                ? Date.now() + value * DAY_MS : value;
        });
        return state;
    }

    function saveState(id, state) {
        var states = mandateStates();
        states[id] = state;
        store.set(KEYS.mandates, JSON.stringify(states));
    }

    // The contract a mandate carries, as GET /v1/mandates/{id}'s terms read it (#424), or null when it was never
    // sent: { durationMonths, commissionRate }. A rate sent from mandate/contract.html is kept in the session's state;
    // otherwise the sample's own value, else the type's default. The rate is a string, as typed ("8,33" or "8.33"),
    // so the page can prefill the contract's field with the agent's own notation. The visit fee is the mandate's own
    // (visitFeeOf), never a contract term since #835.
    function contractOf(id) {
        var state = stateOf(id);
        if (!state.requestedAt) return null;
        var terms = CONTRACT_TERMS[id] || {};
        return {
            durationMonths: state.durationMonths || terms.durationMonths || CONTRACT_MONTHS,
            commissionRate: state.commissionRate != null ? state.commissionRate
                : terms.commissionRate != null ? terms.commissionRate : defaultCommissionRate(id)
        };
    }

    function defaultCommissionRate(id) {
        return isSale(id) ? SALE_COMMISSION_RATE : RENTAL_COMMISSION_RATE;
    }

    /* ---------- Co-brokerage (#427) ---------- */

    // A mandate's co-brokerage share: the percentage of its own commission a co-broking agent earns. A whole
    // number from 0 to 50, 50 by default; a mandate field, never a clause of the customer's contract.
    var CO_BROKERAGE_MAX_SHARE = 50;
    var CO_BROKERAGE_DEFAULT_SHARE = 50;

    function coBrokerageShareOf(id) {
        var saved = mandateStates()[id];
        var share = saved && saved.coBrokerageShare != null ? saved.coBrokerageShare
            : MANDATES[id] && MANDATES[id].coBrokerageShare != null ? MANDATES[id].coBrokerageShare
                : CO_BROKERAGE_DEFAULT_SHARE;
        var n = Number(share);
        return isFinite(n)
            ? Math.min(CO_BROKERAGE_MAX_SHARE, Math.max(0, Math.round(n)))
            : CO_BROKERAGE_DEFAULT_SHARE;
    }

    // The server's estimate: the contract's rate times the mandate's base — its price (the final price / agreed rent
    // once the deal is closed) times the lease term on a rental — times the share. `amount: null` when a figure is
    // missing (no contract, no price, no lease term): the page then shows the share alone, never 0 FCFA.
    function coBrokerageOf(id) {
        var state = stateOf(id);
        var fields = fieldsOf(id);
        var sale = isSale(id);
        var share = coBrokerageShareOf(id);
        var contract = contractOf(id);
        var rate = contract ? Number(String(contract.commissionRate).replace(",", ".")) : NaN;
        // PROTOTYPE: ?price=none is the state of a mandate whose price isn't known.
        var noPrice = new URLSearchParams(window.location.search).get("price") === "none";
        // The final price (the agreed rent on a rental) replaces the mandate's price once the deal is closed.
        var price = state.finalPrice || (noPrice ? 0 : fields.price || 0);
        var base = sale ? price : price * (fields.leaseTerm || 0);
        if (!contract || !isFinite(rate) || !(base > 0)) {
            return { share: share, amount: null, base: null, sale: sale };
        }
        var commission = roundCommissionAmount(base * rate / 100);
        return {
            share: share,
            amount: roundCommissionAmount(commission * share / 100),
            base: base,
            sale: sale,
            leaseTerm: sale ? null : fields.leaseTerm
        };
    }

    function roundCommissionAmount(amount) {
        if (!(amount > 0)) return 0;
        return Math.max(1000, Math.round(amount / 1000) * 1000);
    }

    // The co-brokerage figure of a match card or the read-only listing: "50 % - 150K FCFA", the share alone when
    // no figure is known (never 0 FCFA). It follows the label "Co-courtage :" and is the only bold part.
    function coBrokerageFigure(info) {
        var share = info.share + "\u00A0%";
        return info.amount == null ? share : share + " - " + formatMoney(info.amount);
    }

    // A card's co-brokerage line: the label ("Co-courtage" / "Votre co-courtage") with its colon, then the bold
    // figure right beside it: the share, and the compact amount after a dash when the base is computable.
    function fillCoBrokerageHighlight(block, info, label) {
        if (!block) return;
        block.hidden = !info;
        if (!info) return;
        $("[data-co-brokerage-label]", block).textContent = label + "\u00A0:";
        $("[data-co-brokerage-share]", block).textContent = info.share + "\u00A0%";
        var amount = $("[data-co-brokerage-amount]", block);
        amount.hidden = info.amount == null;
        if (info.amount != null) amount.textContent = " - " + formatMoney(info.amount);
    }

    // "8,33" / "8.33" / "8" → "8,33" / "8,33" / "8": the tenant's rate format (TenantFormatter.rate), at most two
    // decimals, trailing zeros dropped. Anything unreadable reads as typed.
    function formatRate(rate) {
        var n = Number(String(rate).replace(",", "."));
        return isFinite(n)
            ? new Intl.NumberFormat("fr-FR", { maximumFractionDigits: 2 }).format(n)
            : String(rate);
    }

    // A mandate's commission, in the co-brokerage's format: "7 % — 17,5M FCFA", the rate then its amount on the
    // mandate's base (a sale's price, the final one once closed; a rental's rent × its lease term). Without a base it
    // names what the rate applies to: "8,33 % du loyer total sur la durée du bail signé" / "7 % du prix de vente",
    // the rental's last two words kept together so a phone never leaves "signé" alone on the second line.
    function commissionBase(id) {
        var fields = fieldsOf(id);
        var noPrice = new URLSearchParams(window.location.search).get("price") === "none";
        var price = stateOf(id).finalPrice || (noPrice ? 0 : fields.price || 0);
        return isSale(id) ? price : price * (fields.leaseTerm || 0);
    }

    function commissionLabel(id, rate) {
        var base = commissionBase(id);
        var value = Number(String(rate).replace(",", "."));
        if (base > 0 && isFinite(value)) {
            return formatRate(rate) + " %\u00A0—\u00A0" + formatMoney(roundCommissionAmount(base * value / 100));
        }
        return formatRate(rate) + " % " +
            (isSale(id) ? "du prix de vente" : "du loyer total sur la durée du bail\u00A0signé");
    }

    // The commission row's note, like the co-brokerage's: what the amount was computed on. Only with an amount (a
    // base); an estimate until the deal is closed, then the final figure's own sentence.
    function commissionHint(id) {
        if (!(commissionBase(id) > 0)) return null;
        var closed = !!stateOf(id).finalPrice;
        var months = fieldsOf(id).leaseTerm + "\u00A0mois";
        if (isSale(id)) {
            return closed
                ? "Calculée sur le prix de vente final."
                : "Estimée sur le prix du mandat ; le montant définitif dépend de la vente.";
        }
        return closed
            ? "Calculée sur " + months + " du loyer convenu."
            : "Estimée sur " + months + " de loyer ; le montant définitif dépend du bail\u00A0signé.";
    }

    function recordedCommissionOf(id) {
        var record = RECORDED_COMMISSIONS[id];
        if (!record) return null;
        var value = Number(String(record.rate).replace(",", "."));
        return {
            rate: record.rate,
            base: record.base,
            leaseTerm: record.leaseTerm,
            amount: isFinite(value) ? roundCommissionAmount(record.base * value / 100) : null,
            coBrokerageShare: record.coBrokerageShare
        };
    }

    function partyWords(mandate) {
        var owner = mandate.party === "bailleur";
        // v2: a sale's parties are the seller and the buyer
        if (mandate.listingType === "SALE") {
            return {
                the: owner ? "le vendeur" : "l'acheteur",
                The: owner ? "Le vendeur" : "L'acheteur",
                of: owner ? "du vendeur" : "de l'acheteur",
                search: owner ? "son bien" : "sa recherche",
                Search: owner ? "Son bien" : "Sa recherche"
            };
        }
        return {
            the: owner ? "le bailleur" : "le client",
            The: owner ? "Le bailleur" : "Le client",
            of: owner ? "du bailleur" : "du client",
            search: owner ? "son bien" : "sa recherche",
            Search: owner ? "Son bien" : "Sa recherche"
        };
    }

    // "le vendeur" → "au vendeur", "l'acheteur" → "à l'acheteur": where a contract went when its e-mail is unknown.
    function partyTo(words) {
        return words.the.indexOf("le ") === 0 ? "au " + words.the.slice(3) : "à " + words.the;
    }

    function setStatusTag(el, status) {
        var tag = STATUS_TAGS[status];
        el.textContent = tag[0];
        el.className = "status-tag status-tag--" + tag[1];
    }

    /* ---------- Matches: listings of the agent's inventory that fit one of its signed searches ---------- */

    // PROTOTYPE: GET /v1/matches?mandate-id= (best score first), with the listing of each. Only an APPROVED SEARCH
    // mandate has matches (the matcher runs when it's signed): 204 has them now, 201 once its signature is simulated.
    // availableIn: days from now (0: available now). fit: the partial scores of Matcher, as words, true when full.
    // #446: a rental search that states a lease term (204, 12 months) ends its fit with the lease line — "Bail de 12
    // mois, comme demandé", "Bail de 6 mois au lieu de 12", or "Durée du bail non précisée" when the listing (nor its
    // mandate) states none; a search without a term (201) and a sale (303, 304, 306) have none. Scores are not recomputed.
    var MATCHES = {
        204: [
            // Sent 3 days ago; the client asked for a visit on ndopify-web's proposition.html (visit 7001 of visit.js,
            // to confirm on visit.html: "visit" is only the fallback of a page without visit.js).
            {
                id: "9001", listingId: "3012", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 240000, availableIn: 31, score: 0.95,
                initial: { status: "PROPOSED", sentAt: -3, answer: "ACCEPTED", answeredAt: -2,
                    visit: { in: 5, time: "10h30", type: "IN_PERSON" } },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"], [true, "3 chambres, comme demandé"],
                    [false, "2 équipements sur 3 : Clôturé et sécurisé, Citerne. Manque : Groupe électrogène"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                id: "9002", listingId: "3027", propertyType: "APARTMENT", rooms: 2, neighbourhood: "Bonapriso",
                price: 200000, availableIn: 106, score: 0.745,
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [false, "2 chambres, une de moins que demandé"],
                    [false, "1 équipement sur 3 : Clôturé et sécurisé. Manque : Groupe électrogène, Citerne"],
                    [false, "Disponible moins d'un mois après la date d'emménagement"],
                    [true, "Non meublé, comme demandé"],
                    [false, "Durée du bail non précisée"]]
            },
            {
                id: "9003", listingId: "3041", propertyType: "APARTMENT", rooms: 4, neighbourhood: "Bonanjo",
                distanceKm: 1.5, price: 265000, availableIn: 0, score: 0.58,
                fit: [[false, "À 1,5 km du secteur recherché"], [false, "6 % au-dessus du budget"],
                    [false, "4 chambres, une de plus que demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible dès maintenant"], [true, "Non meublé, comme demandé"],
                    [false, "Bail de 6 mois au lieu de 12"]]
            },
            // Sent to the client 3 days ago, answered on the public portal (ndopify-web's proposition.html): its visit
            // is confirmed (visit 7004 of visit.js).
            {
                id: "9004", listingId: "2987", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 245000, availableIn: 15, score: 0.9,
                initial: { status: "PROPOSED", sentAt: -3, answer: "ACCEPTED", answeredAt: -2,
                    visit: { in: 2, time: "10h00", type: "IN_PERSON" } },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"], [true, "3 chambres, comme demandé"],
                    [false, "2 équipements sur 3. Manque : Groupe électrogène"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                id: "9005", listingId: "2990", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 270000, availableIn: 40, score: 0.62,
                initial: { status: "PROPOSED", sentAt: -3, answer: "REJECTED", answeredAt: -3, reason: "PRICE" },
                fit: [[true, "Dans le secteur recherché"], [false, "8 % au-dessus du budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                id: "9006", listingId: "3002", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonanjo",
                distanceKm: 0.8, price: 235000, availableIn: 25, score: 0.79,
                // Liked the next day, with a video visit asked (visit 7019 of visit.js)
                initial: { status: "PROPOSED", sentAt: -1, answer: "ACCEPTED", answeredAt: -0.5,
                    visit: { in: 3, time: "18h00", type: "VIDEO" } },
                fit: [[false, "À 0,8 km du secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [false, "1 équipement sur 3 : Citerne"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            // The landlord's listing of mandate 203 (see cardListingOf): liked despite its price, so that closing
            // this search on it also closes the landlord's mandate, the deal's other side.
            {
                id: "9008", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.72,
                initial: { status: "PROPOSED", sentAt: -2, answer: "ACCEPTED", answeredAt: -1 },
                fit: [[true, "Dans le secteur recherché"], [false, "20 % au-dessus du budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible dès maintenant"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            // #486: an accepted match with no offer yet (the "Faire une offre" state, before a draft exists).
            {
                id: "9011", listingId: "3050", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 255000, availableIn: 12, score: 0.81,
                initial: { status: "PROPOSED", sentAt: -2, answer: "ACCEPTED", answeredAt: -1 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            // #518: an accepted match whose owner-expired offer (8014) frees it again: the card keeps the offer's
            // number and badge and offers Faire une offre.
            {
                id: "2975", listingId: "2975", propertyType: "APARTMENT", rooms: 1, neighbourhood: "Makepe",
                price: 210000, availableIn: 0, score: 0.7,
                initial: { status: "PROPOSED", sentAt: -10, answer: "ACCEPTED", answeredAt: -9 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"], [true, "1 chambre, comme demandé"],
                    [true, "Disponible dès maintenant"], [true, "Non meublé, comme demandé"]]
            },
            // Sent 2 days ago, no answer yet: the agent can e-mail the link again, the status left as is.
            {
                id: "9010", listingId: "3019", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 260000, availableIn: 18, score: 0.76,
                initial: { status: "PROPOSED", sentAt: -2 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"], [true, "3 chambres, comme demandé"],
                    [false, "2 équipements sur 3 : Clôturé et sécurisé. Manque : Groupe électrogène"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            // Co-brokerage: another agent's published listing (Clarisse Mbarga's, see agent.js). Its card opens the
            // read-only listing page, with that agent's contact instead of a customer.
            {
                id: "9009", listingId: "5001", propertyType: "APARTMENT", rooms: 2, neighbourhood: "Bonapriso",
                price: 250000, availableIn: 0, score: 0.72, coBrokerage: true,
                agent: { id: "1001", name: "Clarisse Mbarga", whatsappNumber: "+237699123456" },
                // #427: what Clarisse's mandate shares: 50 % of its commission, 150K FCFA (rent 250K × 12,
                // 10 % of that over the signed lease, then 50 %).
                coBrokerageShare: 50, coBrokerageAmount: 150000,
                // The client accepted and asked for a visit: the card names its organizer (Clarisse), never her customer.
                initial: { status: "PROPOSED", sentAt: -2, answer: "ACCEPTED", answeredAt: -1,
                    visit: { in: 2, time: "14h00", type: "IN_PERSON",
                        agent: { id: "1001", firstName: "Clarisse", lastName: "Mbarga",
                            whatsappNumber: "+237699123456", whatsappDisplay: "+237 6 99 12 34 56" } } },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [false, "2 chambres, une de moins que demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible dès maintenant"], [false, "Meublé : le client le veut vide"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            // Sent 9 days ago, never answered: expired by the server after 7 days (MatchJobs.expire), to send again.
            {
                id: "9007", listingId: "3010", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 250000, availableIn: 10, score: 0.74,
                initial: { status: "EXPIRED", sentAt: -9 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [false, "2 équipements sur 3. Manque : Citerne"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            // #731: accepted matches whose listing left the published market (CANCELLED, RENTED, SOLD) and whose
            // newest offer ended within the 3-day grace window stay in *Suivi des correspondances*. 9012..9017 are
            // readable closed listings (the own inventory, or a publicly readable closed listing): the card keeps its
            // identity, facts, fit and link. 9018 is another agent's cancelled listing that can't be read: the card
            // keeps the fallback identity "Annonce n° 5002", plain text, with no facts nor fit. The offers are
            // 8031..8037 (see OFFERS). 9019, 9021, 9022 and 9023 are excluded by the read — no offer, still-open
            // newest offer, ending older than the window, not accepted — and render nowhere.
            {
                // Buyer refused, ended yesterday; listing 3061 cancelled (readable).
                id: "9012", listingId: "3061", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 245000, availableIn: 0, score: 0.86, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -7, answer: "ACCEPTED", answeredAt: -6 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                // Owner refused, ended 2 days ago; listing 3062 rented (closed, readable).
                id: "9013", listingId: "3062", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 250000, availableIn: 0, score: 0.83, listingStatus: "RENTED",
                initial: { status: "PROPOSED", sentAt: -8, answer: "ACCEPTED", answeredAt: -7 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                // Withdrawn by the agent, ended 2 days ago; listing 3063 cancelled (readable).
                id: "9014", listingId: "3063", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 240000, availableIn: 0, score: 0.8, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -6, answer: "ACCEPTED", answeredAt: -5 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [false, "2 équipements sur 3. Manque : Citerne"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                // Expired at the owner's deadline, ended 2 days ago; listing 3064 cancelled (readable).
                id: "9015", listingId: "3064", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 255000, availableIn: 0, score: 0.78, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -9, answer: "ACCEPTED", answeredAt: -8 },
                fit: [[true, "Dans le secteur recherché"], [false, "2 % au-dessus du budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                // Expired at the buyer's deadline, ended yesterday; listing 3065 rented (closed, readable).
                id: "9016", listingId: "3065", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 235000, availableIn: 0, score: 0.76, listingStatus: "RENTED",
                initial: { status: "PROPOSED", sentAt: -6, answer: "ACCEPTED", answeredAt: -5 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [false, "1 équipement sur 3 : Clôturé et sécurisé"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                // Closed by another acceptance, ended 2 days ago; listing 3066 rented (closed, readable).
                id: "9017", listingId: "3066", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 260000, availableIn: 0, score: 0.74, listingStatus: "RENTED",
                initial: { status: "PROPOSED", sentAt: -10, answer: "ACCEPTED", answeredAt: -9 },
                fit: [[true, "Dans le secteur recherché"], [false, "4 % au-dessus du budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            {
                // Another agent's cancelled listing, unreadable: the fallback identity "Annonce n° 5002", the
                // existing co-brokerage footer's "un autre agent", the stayed offer line, no link nor action.
                id: "9018", listingId: "5002", propertyType: "APARTMENT", rooms: 2, neighbourhood: "Bonapriso",
                price: 240000, availableIn: 0, score: 0.72, listingStatus: "CANCELLED",
                listingUnreadable: true, coBrokerage: true,
                initial: { status: "PROPOSED", sentAt: -8, answer: "ACCEPTED", answeredAt: -7 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [false, "2 chambres, une de moins que demandé"], [true, "Les 3 équipements demandés"],
                    [true, "Disponible dès maintenant"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            },
            // #731 excluded fixtures — the server read leaves these out, so they never render on the page.
            {
                // Accepted, listing cancelled, no offer at all.
                id: "9019", listingId: "3067", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 250000, availableIn: 0, score: 0.7, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -6, answer: "ACCEPTED", answeredAt: -5 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"]]
            },
            {
                // Accepted, listing cancelled, newest offer (8038) still open with the owner.
                id: "9021", listingId: "3068", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 250000, availableIn: 0, score: 0.69, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -6, answer: "ACCEPTED", answeredAt: -5 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"]]
            },
            {
                // Accepted, listing cancelled, ended offer (8039) older than the 3-day window (4 days ago).
                id: "9022", listingId: "3069", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 245000, availableIn: 0, score: 0.68, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -10, answer: "ACCEPTED", answeredAt: -9 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"]]
            },
            {
                // Not accepted (sent, unanswered), listing cancelled: no other match status is kept.
                id: "9023", listingId: "3070", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 245000, availableIn: 0, score: 0.66, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -4 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Les 3 équipements demandés"]]
            }
        ],
        201: [
            {
                id: "9101", listingId: "3055", propertyType: "HOUSE", rooms: 3, neighbourhood: "Kotto",
                price: 230000, availableIn: 20, score: 0.88,
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"], [true, "3 chambres, comme demandé"],
                    [false, "4 équipements sur 5. Manque : Citerne"],
                    [true, "Disponible avant la date d'emménagement"], [true, "Non meublée, comme demandé"]]
            },
            {
                id: "9102", listingId: "3060", propertyType: "HOUSE", rooms: 4, neighbourhood: "Logpom",
                price: 260000, availableIn: 45, score: 0.67,
                fit: [[true, "Dans le secteur recherché"], [false, "4 % au-dessus du budget"],
                    [false, "4 chambres, une de plus que demandé"], [false, "3 équipements sur 5. Manque : Citerne, Route bitumée"],
                    [true, "Disponible avant la date d'emménagement"], [false, "Meublée : le client la veut vide"]]
            }
        ],
        206: [
            {
                id: "9308", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.74,
                initial: { status: "PROPOSED", sentAt: -4, answer: "ACCEPTED", answeredAt: -2 },
                fit: [[true, "Dans le secteur recherché"], [false, "Plus de trois fois le budget"],
                    [true, "Les 3 équipements demandés"], [false, "3 chambres au lieu d'une seule"],
                    [true, "Disponible dès maintenant"], [false, "Non meublé : le client le veut meublé"]]
            }
        ],
        // v2 (#258): the buyers of the seller's villa (mandates 303 and 304): the villa of mandate 301 (its published
        // listing 601, see cardListingOf), and for 303 another agent's villa: closing the search on that one leaves it
        // and its mandate with that agent, the co-brokerage rule of a sale as of a rental.
        303: [
            {
                id: "9301", listingId: "601", propertyType: "VILLA", rooms: 5, neighbourhood: "Bonapriso",
                price: 250000000, availableIn: 0, score: 0.91,
                initial: { status: "PROPOSED", sentAt: -6, answer: "ACCEPTED", answeredAt: -4 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "5 chambres, une de plus que souhaité"], [true, "Disponible avant votre achat"]]
            },
            {
                id: "9302", listingId: "5021", propertyType: "VILLA", rooms: 4, neighbourhood: "Bonapriso",
                price: 230000000, availableIn: 30, score: 0.84, coBrokerage: true,
                agent: { id: "1001", name: "Clarisse Mbarga", whatsappNumber: "+237699123456" },
                // #427: another agent's sale whose base can't be computed here: the card reads the share alone.
                coBrokerageShare: 40, coBrokerageAmount: null,
                initial: { status: "PROPOSED", sentAt: -4, answer: "ACCEPTED", answeredAt: -2 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "4 chambres, comme souhaité"], [false, "Pas disponible avant votre achat"]]
            }
        ],
        304: [
            {
                id: "9303", listingId: "601", propertyType: "VILLA", rooms: 5, neighbourhood: "Bonapriso",
                price: 250000000, availableIn: 0, score: 0.87,
                initial: { status: "PROPOSED", sentAt: -3, answer: "ACCEPTED", answeredAt: -1 },
                fit: [[true, "Dans le secteur recherché"], [false, "4 % au-dessus du budget"],
                    [true, "5 chambres, comme souhaité"], [true, "Disponible avant votre achat"]]
            }
        ],
        // v2 (#274): a buyer's search for a building (306): its matches are buildings too. Their title and fit lines
        // word the levels and the units, never the rooms, the amenities nor the furniture; a listing that didn't
        // declare a count says so ("Nombre d'unités non précisé"). 9305 is the sample listing 701 of mandate 305.
        306: [
            {
                id: "9305", listingId: "701", propertyType: "BUILDING", units: 12, levels: 3,
                neighbourhood: "Bonapriso", price: 250000000, availableIn: 0, score: 0.93,
                initial: { status: "ACTIVE" },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "12 unités, comme demandé"], [true, "3 étages, comme demandé"],
                    [true, "Disponible avant votre achat"]]
            },
            {
                id: "9306", listingId: "6027", propertyType: "BUILDING", units: 20, levels: 3,
                neighbourhood: "Bonapriso", price: 240000000, availableIn: 0, score: 0.78,
                initial: { status: "ACTIVE" },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "20 unités au lieu de 10"], [true, "3 étages, comme demandé"],
                    [true, "Disponible avant votre achat"]]
            },
            {
                id: "9307", listingId: "6031", propertyType: "BUILDING", units: null, levels: 3,
                neighbourhood: "Bonapriso", price: 250000000, availableIn: 20, score: 0.71,
                initial: { status: "ACTIVE" },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [false, "Nombre d'unités non précisé"], [true, "3 étages, comme demandé"],
                    [false, "Pas disponible avant votre achat"]]
            }
        ],
        // #737: the #43 case — a single ACCEPTED match whose listing 4017 left the market (CANCELLED) and whose
        // only offer (8040) ended: it stays as a stayed card (#731) and counts in the search's activity line.
        317: [
            {
                id: "9317", listingId: "4017", propertyType: "APARTMENT", rooms: 2, neighbourhood: "Bonapriso",
                price: 175000, availableIn: 0, score: 0.88, listingStatus: "CANCELLED",
                initial: { status: "PROPOSED", sentAt: -6, answer: "ACCEPTED", answeredAt: -5 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "2 chambres, comme demandé"], [false, "1 équipement sur 2 : Clôturé et sécurisé"],
                    [true, "Disponible dès maintenant"], [true, "Non meublé, comme demandé"],
                    [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        241: [
            {
                id: "9401", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.82,
                initial: { status: "PROPOSED", sentAt: -12, answer: "ACCEPTED", answeredAt: -10 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        242: [
            {
                id: "9402", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.81,
                initial: { status: "PROPOSED", sentAt: -11, answer: "ACCEPTED", answeredAt: -9 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        243: [
            {
                id: "9403", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.8,
                initial: { status: "PROPOSED", sentAt: -10, answer: "ACCEPTED", answeredAt: -8 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        244: [
            {
                id: "9404", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.79,
                initial: { status: "PROPOSED", sentAt: -11, answer: "ACCEPTED", answeredAt: -9 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        245: [
            {
                id: "9405", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.78,
                initial: { status: "PROPOSED", sentAt: -15, answer: "ACCEPTED", answeredAt: -13 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        246: [
            {
                id: "9406", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.77,
                initial: { status: "PROPOSED", sentAt: -16, answer: "ACCEPTED", answeredAt: -14 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        247: [
            {
                id: "9407", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.76,
                initial: { status: "PROPOSED", sentAt: -17, answer: "ACCEPTED", answeredAt: -15 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        248: [
            {
                id: "9408", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.75,
                initial: { status: "PROPOSED", sentAt: -18, answer: "ACCEPTED", answeredAt: -16 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        249: [
            {
                id: "9409", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.74,
                initial: { status: "PROPOSED", sentAt: -19, answer: "ACCEPTED", answeredAt: -17 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        250: [
            {
                id: "9410", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.73,
                initial: { status: "PROPOSED", sentAt: -20, answer: "ACCEPTED", answeredAt: -18 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ],
        251: [
            {
                id: "9411", listingId: "501", propertyType: "APARTMENT", rooms: 3, neighbourhood: "Bonapriso",
                price: 300000, availableIn: 0, score: 0.72,
                initial: { status: "PROPOSED", sentAt: -21, answer: "ACCEPTED", answeredAt: -19 },
                fit: [[true, "Dans le secteur recherché"], [true, "Dans le budget"],
                    [true, "3 chambres, comme demandé"], [true, "Bail de 12 mois, comme demandé"]]
            }
        ]
    };

    // ACTIVE: new, to look at. SHORTLISTED: kept by the agent, to send. PROPOSED: sent to the client.
    // DISMISSED: set aside, never proposed again for this mandate (the server's DISMISSED).
    // EXPIRED: sent, but the client didn't answer within 7 days: can be sent again, or set aside.
    // NOTE: the server has ACTIVE and DISMISSED only; SHORTLISTED and PROPOSED are the next plans' statuses.
    var MATCH_TAGS = {
        ACTIVE: ["Nouveau", "info"],
        SHORTLISTED: ["Retenu", "success"],
        PROPOSED: ["Envoyé", "neutral"],
        EXPIRED: ["Expirée", "warning"]
    };
    // The client's answer to a PROPOSED match, on the public portal: interested (then maybe a visit) or not.
    // NOTE: not on the server yet either (the plan's ACCEPTED / REJECTED, and the visit request).
    var ANSWER_TAGS = {
        ACCEPTED: ["Intéressé", "success"],
        VISIT: ["Visite demandée", "warning"],
        REJECTED: ["Refusé", "neutral"]
    };
    // #630: the visit badge, as production's VisitRules tags it.
    var VISIT_TAGS = {
        REQUESTED: ["À confirmer", "warning"],
        CONFIRMED: ["Confirmée", "success"],
        CHECKED_IN: ["En cours", "info"],
        COMPLETED: ["Terminée", "success"],
        CANCELLED: ["Annulée", "neutral"],
        EXPIRED: ["Expirée", "neutral"],
        NO_SHOW: ["Absence", "warning"]
    };

    // #630: the visit inside a mandate card (Suivi des correspondances, both mandates) is a `.match-fragment`,
    // the same block in both, so a card carries the visit it led to instead of the page showing a separate
    // Visites section. Line 1: the calendar icon, the linked date-and-hour title and the state badge. Line 2:
    // the medium with its type icon, then the countdown while the visit is requested. The title opens the
    // visit. The block carries the state itself, since the card's header tag is hidden when a visit renders.
    // #738: `readOnly` (an ended listing mandate's history) keeps the title link and badge but omits the countdown.
    function fillVisit(box, visit, label, cardAgent, cardHasAgent, readOnly) {
        if (!box) return;
        if (!visit) {
            box.hidden = true;
            return;
        }
        box.hidden = false;
        var status = visit.status || "REQUESTED";
        box.setAttribute("data-state", status.toLowerCase());
        if (status === "REQUESTED" && visit.expiresAt) box.setAttribute("data-expires-at", visit.expiresAt);
        else box.removeAttribute("data-expires-at");
        var video = visit.type === "VIDEO";
        var icon = $("[data-visit-icon]", box);
        if (icon) icon.innerHTML = VISIT_ICONS[video ? "VIDEO" : "IN_PERSON"];
        $("[data-visit-kind]", box).textContent = video ? "Visite vidéo" : "Sur place";
        var set = VISIT_TAGS[status] || VISIT_TAGS.REQUESTED;
        var tag = $("[data-visit-tag]", box);
        if (tag) {
            tag.hidden = false;
            tag.textContent = set[0];
            tag.className = "status-tag status-tag--" + set[1];
        }
        var at = visit.at;
        var whenLabel = formatShortDate(at) + " à " + visit.time;
        $("[data-visit-when]", box).textContent = whenLabel;
        // #765: the visit page returns to this mandate's Suivi des correspondances (the block the agent leaves).
        // A listing proposal card is filled before it is appended to its list, so its template's own attribute
        // tells it apart from a search match card.
        var visitAnchor = box.closest("[data-listing-proposals]") || box.hasAttribute("data-proposal-visit")
            ? "#proposals-title" : "#matches-title";
        var visitUrl = visit.id
            ? withBack("visit.html?id=" + encodeURIComponent(visit.id), mandateBack(visitAnchor)) : null;
        var titleLink = $("[data-visit-title]", box);
        if (titleLink) {
            titleLink.href = visitUrl || "visit.html";
            var context = $("[data-visit-context]", box);
            if (context) {
                context.textContent = " — " + (label ? label + ", " : "") +
                    (video ? "visite vidéo" : "visite sur place");
            }
        }
        var timer = $("[data-visit-timer]", box);
        if (status === "REQUESTED" && visit.expiresAt && !readOnly) {
            var left = Math.max(0, visit.expiresAt - Date.now());
            timer.hidden = false;
            $("[data-visit-left]", box).textContent = window.NpcVisits.formatLeft(left);
            if (left < 12 * 60 * 60 * 1000) box.setAttribute("data-urgent", "");
            else box.removeAttribute("data-urgent");
        } else {
            timer.hidden = true;
            box.removeAttribute("data-urgent");
        }
        // Another agent's listing: the standard agent footer, unless the card above already names that same agent.
        var agentCard = $("[data-visit-agent-card]", box);
        if (agentCard) {
            var currentMandate = new URLSearchParams(window.location.search).get("id") || "";
            var anchor = box.closest("[data-listing-proposals]") ? "#proposals-title" : "#matches-title";
            var showAgent = visit.agent && !cardHasAgent &&
                (!cardAgent || String(cardAgent.id) !== String(visit.agent.id));
            agentCard.hidden = !showAgent;
            if (showAgent) {
                fillAgentCard(agentCard, visit.agent,
                    "mandate.html?id=" + encodeURIComponent(currentMandate) + anchor);
            }
        }
    }

    // The read-only visit another agent hosts on the listing, inside its match's proposal card: the slot, the type,
    // and "En cours" once checked in. No listing line (the card is the listing), no organizer card (the card's agent
    // footer names it), no link to the visit page (the listing's agent has none), and never the other agent's
    // customer, note, code, address, report or feedback.
    function fillHostedVisit(box, visit) {
        if (!box) return;
        if (!visit) {
            box.hidden = true;
            return;
        }
        box.hidden = false;
        var video = visit.type === "VIDEO";
        box.setAttribute("data-state", (visit.status || "CONFIRMED").toLowerCase());
        $("[data-hosted-visit-when]", box).textContent = formatVisitAt(visit.at);
        $all("[data-hosted-visit-type-icon]", box).forEach(function (el) {
            if (el.getAttribute("data-hosted-visit-type-icon") === (video ? "VIDEO" : "ON_SITE")) {
                el.removeAttribute("hidden");
            } else {
                el.setAttribute("hidden", "");
            }
        });
        $("[data-hosted-visit-type]", box).textContent = video ? "Visite vidéo" : "Sur place";
        $("[data-hosted-visit-progress]", box).hidden = visit.status !== "CHECKED_IN";
    }

    // proposition.html's "Pas pour moi" reasons.
    var REJECTION_LABELS = {
        PRICE: "trop cher",
        LOCATION: "le quartier ne convient pas",
        SIZE: "trop petit ou trop grand",
        AMENITIES: "il manque des équipements",
        AVAILABILITY: "disponible trop tard",
        OTHER: "autre raison"
    };

    function allMatchStates() {
        try {
            return JSON.parse(store.get(KEYS.matches)) || {};
        } catch (e) {
            return {};
        }
    }

    function matchStatesOf(mandateId) {
        return allMatchStates()[mandateId] || {};
    }

    function saveMatchState(mandateId, matchId, state) {
        var all = allMatchStates();
        all[mandateId] = all[mandateId] || {};
        all[mandateId][matchId] = state;
        store.set(KEYS.matches, JSON.stringify(all));
    }

    // Only a client's signed search is matched (SEARCH, APPROVED).
    function hasMatches(mandateId) {
        return MANDATES[mandateId].party !== "bailleur" && stateOf(mandateId).status === "APPROVED";
    }

    // The mandate's matches with their status, best score first.
    function matchesOf(mandateId) {
        if (!hasMatches(mandateId)) return [];
        var states = matchStatesOf(mandateId);
        return (MATCHES[mandateId] || []).map(function (match) {
            var state = states[match.id] || initialMatchState(match);
            var copy = {};
            Object.keys(match).forEach(function (key) {
                copy[key] = match[key];
            });
            ["status", "sentAt", "answer", "answeredAt", "reason", "visit"].forEach(function (key) {
                copy[key] = state[key];
            });
            // The match's visit as visit.html left it (visit.js): null once cancelled, expired or missed
            var visit = window.NpcVisits && window.NpcVisits.forMatch(match.id);
            if (visit !== undefined && copy.status === "PROPOSED") copy.visit = visit;
            return copy;
        }).filter(function (m) {
            // #731: on a listing no longer published the read returns only its in-window accepted match with an
            // ended offer; its other matches (no offer, open offer, older ending, another status) are left out.
            return !matchListingClosed(m) || !!stayedOfferOfMatch(m);
        });
    }

    // PROTOTYPE: a match's initial state, its dates in days from now (the visit's day too).
    function initialMatchState(match) {
        var initial = match.initial;
        if (!initial) return { status: "ACTIVE" };
        var state = {};
        Object.keys(initial).forEach(function (key) {
            var value = initial[key];
            state[key] = typeof value === "number" ? Date.now() + value * DAY_MS : value;
        });
        if (initial.visit) {
            state.visit = { at: atTime(Date.now() + initial.visit.in * DAY_MS, initial.visit.time),
                time: initial.visit.time, type: initial.visit.type };
            if (initial.visit.agent) state.visit.agent = initial.visit.agent;
        }
        return state;
    }

    // A fixture's day plus its "10h30" / "10:30": the timestamp the cards read, in the tenant's time.
    function atTime(dayMs, time) {
        var d = new Date(dayMs);
        var p = time.split(/[h:]/);
        d.setHours(Number(p[0]), Number(p[1]), 0, 0);
        return d.getTime();
    }

    // ACCEPTED, VISIT (accepted, with a visit asked) or REJECTED; null while the client hasn't answered.
    function answerOf(match) {
        if (match.status !== "PROPOSED" || !match.answer) return null;
        return match.answer === "ACCEPTED" && match.visit ? "VISIT" : match.answer;
    }

    // The visit the client asked for: "mardi 3 novembre à 10h00, sur place".
    function visitLabel(visit) {
        var day = new Intl.DateTimeFormat("fr-FR", { weekday: "long", day: "numeric", month: "long" })
            .format(new Date(visit.at));
        return day + " à " + visit.time + (visit.type === "VIDEO" ? ", en vidéo" : ", sur place");
    }

    function countMatches(matches, status) {
        return matches.filter(function (m) {
            return m.status === status;
        }).length;
    }

    /* ---------- Offers between agents (#486, #487, #489) ---------- */

    /*
     * An offer is the negotiation record of a match: A (the search's agent) writes it, its own customer approves it on
     * the e-signature portal, B (the listing's agent) forwards it to its owner, who approves it — and that approval
     * closes both mandates (#484's design, 2026-12-02). A match has one open offer at most; once sent, the terms never
     * change (a counter-offer is a new offer).
     *
     * PROTOTYPE: the offers, as GET /v1/offers/{id} would return them. `selfA` / `selfB` say which side the signed-in
     * agent is on: the same agent on both for an own-inventory match (the page then carries both sides' actions), B
     * only for the offers of another agent's search on its listing, A only for its own search on another agent's
     * listing (co-brokerage). Dates are days from now; the offer's sides are never in the DTO, they only decide what
     * this prototype shows. `documents` are the buyer's announced documents: a type and a title, never their content.
     */
    var OFFERS = {
        // Match 9001 · the agent's own inventory (listing 3012): the buyer approved, B has not forwarded yet.
        8001: {
            matchId: "9001", searchMandateId: "204", listingMandateId: null, listingId: "3012",
            listingType: "RENTAL", selfA: true, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: null,
            price: 235000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client propose 235 000 FCFA par mois, avec 3 mois d'avance. Bail de 12 mois.",
            documents: [],
            initial: { status: "SUBMITTED", createdAt: -4, submittedAt: -3, buyerApprovedAt: -1 }
        },
        // Match 9008 · the deal this sample walks end to end (search 204, the agent's listing 501 of mandate 203):
        // DRAFT → sent → buyer approved → forwarded → owner approved → both mandates closed.
        8002: {
            matchId: "9008", searchMandateId: "204", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Emmanuel Tchoua",
            price: 245000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12, comment: "",
            documents: [],
            initial: { status: "DRAFT", createdAt: -1 }
        },
        // Match 9006 · sent to the buyer, waiting for the buyer's answer. #515: the state is AWAITING_BUYER (the
        // earlier sample's PENDING_BUYER), frozen at sending with a 7-day deadline (a date only).
        8008: {
            matchId: "9006", searchMandateId: "204", listingMandateId: null, listingId: "3002",
            listingType: "RENTAL", selfA: true, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonanjo", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: null,
            price: 230000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client demande un bail de 12 mois.", documents: [],
            initial: { status: "AWAITING_BUYER", createdAt: -2, sentAt: -1, deadline: 6 }
        },
        // Match 9004 · forwarded to the owner, the 48 h deadline is the only thing left.
        8009: {
            matchId: "9004", searchMandateId: "204", listingMandateId: null, listingId: "2987",
            listingType: "RENTAL", selfA: true, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: null,
            price: 245000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé, bail de 12 mois.", documents: [],
            initial: { status: "PENDING_OWNER", createdAt: -4, submittedAt: -3, buyerApprovedAt: -2,
                forwardedAt: -1, expiresAt: 1 }
        },
        // Match 9009 · another agent's listing (5001, Clarisse Mbarga): the match's four ended offers, newest first.
        8003: {
            matchId: "9009", searchMandateId: "204", listingMandateId: null, listingId: "5001",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Clarisse Mbarga",
            price: 230000, advanceRent: 2, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client propose 230 000 FCFA.", documents: [],
            initial: { status: "REJECTED_BY_BUYER", createdAt: -10, submittedAt: -9, answeredAt: -8 }
        },
        8004: {
            matchId: "9009", searchMandateId: "204", listingMandateId: null, listingId: "5001",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Clarisse Mbarga",
            price: 245000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client hésite encore.", documents: [],
            initial: { status: "WITHDRAWN", createdAt: -8, submittedAt: -7, withdrawnAt: -6 }
        },
        8005: {
            matchId: "9009", searchMandateId: "204", listingMandateId: null, listingId: "5001",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Clarisse Mbarga",
            price: 250000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "EXPIRED", createdAt: -7, submittedAt: -6, buyerApprovedAt: -5, forwardedAt: -4,
                expiresAt: -2 }
        },
        8006: {
            matchId: "9009", searchMandateId: "204", listingMandateId: null, listingId: "5001",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Clarisse Mbarga",
            price: 240000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client accepte 3 mois d'avance et 2 mois de caution.", documents: [],
            initial: { status: "REJECTED", createdAt: -5, submittedAt: -4, buyerApprovedAt: -3, forwardedAt: -3,
                answeredAt: -1, answeredBy: "OWNER_AGENT", rejectionReason: "TERMS",
                rejectionComment: "Le propriétaire veut un bail de 2 ans minimum." }
        },
        // The deal behind the two closed mandate samples (313 a search, 314 a listing): accepted, both mandates closed.
        8007: {
            matchId: "9020", searchMandateId: "313", listingMandateId: "314", listingId: "4025",
            listingType: "RENTAL", selfA: true, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Béatrice Ngo", ownerName: "Rose Mbappe",
            price: 245000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Bail de 12 mois, entrée au 1er janvier.", documents: [
                { type: "NATIONAL_ID", title: "Carte nationale d'identité" },
                { type: "PAY_SLIP", title: "Bulletin de paie — novembre 2026" }
            ],
            initial: { status: "ACCEPTED", createdAt: -9, submittedAt: -8, buyerApprovedAt: -6, forwardedAt: -6,
                expiresAt: -4, answeredAt: -2, answeredBy: "OWNER", ownerApprovedAt: -2 }
        },
        // Listing 501 (mandate 203): offers received from another agent's buyers, from SUBMITTED onwards.
        8010: {
            matchId: "9501", searchMandateId: null, listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Ariane Tchouta", ownerName: "Emmanuel Tchoua",
            price: 295000, advanceRent: 2, securityDeposit: 3, leaseTerm: 12,
            comment: "L'acheteuse emménage dans un mois.", documents: [
                { type: "NATIONAL_ID", title: "Carte nationale d'identité" },
                { type: "PAY_SLIP", title: "Bulletin de paie — octobre 2026" }
            ],
            initial: { status: "SUBMITTED", createdAt: -2, submittedAt: -2, buyerApprovedAt: -1 }
        },
        8011: {
            matchId: "9502", searchMandateId: null, listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Georges Nkoulou", ownerName: "Emmanuel Tchoua",
            price: 300000, advanceRent: 3, securityDeposit: 3, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            // #518: the owner's seven-day deadline runs from the transmission, a date only.
            initial: { status: "PENDING_OWNER", createdAt: -3, submittedAt: -2, buyerApprovedAt: -2, forwardedAt: -1,
                expiresAt: 1, ownerDeadline: 6 }
        },
        8012: {
            matchId: "9503", searchMandateId: null, listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Léa Mballa", ownerName: "Emmanuel Tchoua",
            price: 285000, advanceRent: 2, securityDeposit: 2, leaseTerm: 12,
            comment: "L'acheteuse propose 285 000 FCFA.",
            documents: [{ type: "PROOF_OF_FUNDS", title: "Relevé de compte — octobre 2026" }],
            initial: { status: "REJECTED", createdAt: -7, submittedAt: -6, buyerApprovedAt: -5, forwardedAt: -4,
                answeredAt: -3, answeredBy: "OWNER_AGENT", rejectionReason: "PRICE",
                rejectionComment: "Le propriétaire ne descend pas sous 290 000 FCFA." }
        },
        // #518 · the listing side: the owner never answered before his deadline. The row keeps its trace
        // (délai dépassé le …) and opens B's expired page; #515's buyer-stage expiry is never shown here (AC-9).
        8013: {
            matchId: "9505", searchMandateId: null, listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Ariane Tchouta", ownerName: "Emmanuel Tchoua",
            price: 285000, advanceRent: 2, securityDeposit: 3, leaseTerm: 12,
            comment: "L'acheteuse maintient son offre.", documents: [],
            initial: { status: "EXPIRED", createdAt: -10, submittedAt: -9, buyerApprovedAt: -9, forwardedAt: -8,
                transmittedAt: -8, ownerDeadline: -2, expiresAt: -2 }
        },
        // #518 · the search side: the owner-expired offer of match 2975. It stays in the Offres thread and its
        // accepted match card keeps the number and badge while offering Faire une offre again.
        8014: {
            matchId: "2975", searchMandateId: "204", listingMandateId: null, listingId: "2975",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Makepe", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Clarisse Mbarga",
            price: 205000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Au prix demandé.", documents: [],
            initial: { status: "EXPIRED", createdAt: -11, sentAt: -10, submittedAt: -10, buyerApprovedAt: -9,
                forwardedAt: -9, transmittedAt: -9, ownerDeadline: -1, expiresAt: -1 }
        },
        // Listing 601 (mandate 301, a sale): own inventory — the agent's buyer and the agent's seller, both sides.
        8020: {
            matchId: "9303", searchMandateId: "304", listingMandateId: "301", listingId: "601",
            listingType: "SALE", selfA: true, selfB: true,
            property: { type: "VILLA", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Patrice Owona", ownerName: "Rodrigue Essomba",
            price: 240000000, depositAmount: 5000000,
            comment: "Offre à 240M FCFA, arrhes de 5M à la signature.", documents: [
                { type: "NATIONAL_ID", title: "Carte nationale d'identité" },
                { type: "BANK_PRE_APPROVAL", title: "Accord de principe — prêt immobilier" },
                { type: "PROOF_OF_FUNDS", title: "Relevé de compte — Afriland First Bank" }
            ],
            initial: { status: "SUBMITTED", createdAt: -3, submittedAt: -3, buyerApprovedAt: -1 }
        },
        8021: {
            matchId: "9504", searchMandateId: null, listingMandateId: "301", listingId: "601",
            listingType: "SALE", selfA: false, selfB: true,
            property: { type: "VILLA", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Léa Mballa", ownerName: "Rodrigue Essomba",
            price: 235000000, depositAmount: 0,
            comment: "L'acheteuse propose 235M FCFA.", documents: [],
            initial: { status: "REJECTED", createdAt: -6, submittedAt: -5, buyerApprovedAt: -5, forwardedAt: -4,
                answeredAt: -2, answeredBy: "OWNER", rejectionReason: "PRICE",
                rejectionComment: "Le vendeur refuse sous 245M FCFA." }
        },
        // #731: the ended offers of the stayed matches 9012..9018 (search 204), each ending within the 3-day grace
        // window; the card keeps the outcome's existing badge, tone and date wording. 8038 (open) and 8039 (ended
        // 4 days ago) belong to the excluded matches 9021 and 9022.
        8031: {
            matchId: "9012", searchMandateId: "204", listingMandateId: null, listingId: "3061",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Solange Tchoumi",
            price: 235000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client propose 235 000 FCFA par mois.", documents: [],
            initial: { status: "BUYER_REFUSED", createdAt: -4, sentAt: -3, deadline: 4, decidedAt: -1,
                refusalComment: "Le loyer dépasse mon budget." }
        },
        8032: {
            matchId: "9013", searchMandateId: "204", listingMandateId: null, listingId: "3062",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Bertrand Nkomo",
            price: 240000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "OWNER_REFUSED", createdAt: -8, sentAt: -7, submittedAt: -7, buyerApprovedAt: -6,
                forwardedAt: -6, transmittedAt: -5, deadline: 3, answeredAt: -2, answeredBy: "OWNER",
                rejectionReason: "PRICE", rejectionComment: "Le propriétaire ne descend pas sous 250 000 FCFA." }
        },
        8033: {
            matchId: "9014", searchMandateId: "204", listingMandateId: null, listingId: "3063",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Odile Manga",
            price: 230000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client propose 230 000 FCFA.", documents: [],
            initial: { status: "WITHDRAWN", createdAt: -5, sentAt: -4, submittedAt: -4, buyerApprovedAt: -3,
                deadline: 3, withdrawnAt: -2 }
        },
        8034: {
            matchId: "9015", searchMandateId: "204", listingMandateId: null, listingId: "3064",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Serge Etoundi",
            price: 245000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé, bail de 12 mois.", documents: [],
            initial: { status: "EXPIRED", createdAt: -9, sentAt: -8, submittedAt: -8, buyerApprovedAt: -7,
                forwardedAt: -7, transmittedAt: -6, expiresAt: -2, ownerDeadline: -2, expiredAt: -2 }
        },
        8035: {
            matchId: "9016", searchMandateId: "204", listingMandateId: null, listingId: "3065",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Léonie Abena",
            price: 230000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client demande un bail de 12 mois.", documents: [],
            initial: { status: "EXPIRED", createdAt: -6, sentAt: -5, deadline: -1, expiredAt: -1 }
        },
        8036: {
            matchId: "9017", searchMandateId: "204", listingMandateId: null, listingId: "3066",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Gaston Njoya",
            price: 250000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "CLOSED_BY_ACCEPTANCE", createdAt: -9, sentAt: -8, submittedAt: -8,
                buyerApprovedAt: -7, forwardedAt: -7, transmittedAt: -6, deadline: 1, acceptedOfferId: "8050",
                closeReason: "OTHER_OFFER_ACCEPTED", closedAt: -2, answeredAt: -6, answeredBy: "OWNER" }
        },
        8037: {
            matchId: "9018", searchMandateId: "204", listingMandateId: null, listingId: "5002",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Paul Etame",
            price: 240000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client propose 240 000 FCFA par mois.", documents: [],
            initial: { status: "EXPIRED", createdAt: -6, sentAt: -5, deadline: -1, expiredAt: -1 }
        },
        8038: {
            matchId: "9021", searchMandateId: "204", listingMandateId: null, listingId: "3068",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Bertrand Nkomo",
            price: 250000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "WITH_OWNER", createdAt: -5, sentAt: -4, submittedAt: -4, buyerApprovedAt: -3,
                forwardedAt: -3, transmittedAt: -2, ownerDeadline: 4, expiresAt: 4 }
        },
        8039: {
            matchId: "9022", searchMandateId: "204", listingMandateId: null, listingId: "3069",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Odile Manga",
            price: 235000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client propose 235 000 FCFA.", documents: [],
            initial: { status: "EXPIRED", createdAt: -9, sentAt: -8, deadline: -4, expiredAt: -4 }
        },
        8072: {
            matchId: null, searchMandateId: null, listingMandateId: "332", listingId: "708",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonamoussadi", city: "Douala" },
            buyerName: "Ariane Mballa", ownerName: "Étienne Kamga",
            price: 195000, advanceRent: 2, securityDeposit: 2, leaseTerm: 12,
            comment: "Bail de 12 mois.", documents: [],
            initial: { status: "OWNER_APPROVED", createdAt: -12, submittedAt: -11, buyerApprovedAt: -9,
                forwardedAt: -9, answeredAt: -2, answeredBy: "OWNER", ownerApprovedAt: -2 }
        },
        8080: {
            matchId: "9701", searchMandateId: "331", listingMandateId: "322", listingId: "604",
            listingType: "SALE", selfA: false, selfB: true,
            property: { type: "VILLA", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Ariane Tchouta", ownerName: "Léonie Ngo Bassong",
            price: 500000000, depositAmount: 10000000,
            comment: "Offre au prix demandé, financement déjà accordé.", documents: [],
            initial: { status: "ACCEPTED", createdAt: -10, submittedAt: -9, buyerApprovedAt: -5, forwardedAt: -5,
                expiresAt: -3, answeredAt: -1, answeredBy: "OWNER", ownerApprovedAt: -1 }
        },
        8081: {
            matchId: "9702", searchMandateId: "332", listingMandateId: "325", listingId: "605",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Ariane Tchouta", ownerName: "Emmanuel Nkolo",
            price: 300000, advanceRent: 2, securityDeposit: 2, leaseTerm: 12,
            comment: "Bail de 12 mois, entrée au 1er janvier.", documents: [],
            initial: { status: "ACCEPTED", createdAt: -11, submittedAt: -10, buyerApprovedAt: -6, forwardedAt: -6,
                expiresAt: -4, answeredAt: -1, answeredBy: "OWNER", ownerApprovedAt: -1 }
        },
        8082: {
            matchId: "9703", searchMandateId: "333", listingMandateId: "324", listingId: "606",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "STUDIO", neighbourhood: "Akwa", city: "Douala" },
            buyerName: "Boris Tchatchoua", ownerName: "Hervé Ekambi",
            price: 180000, advanceRent: 2, securityDeposit: 2, leaseTerm: 12,
            comment: "Studio meublé, bail de 12 mois.", documents: [],
            initial: { status: "ACCEPTED", createdAt: -9, submittedAt: -8, buyerApprovedAt: -4, forwardedAt: -4,
                expiresAt: -2, answeredAt: -1, answeredBy: "OWNER", ownerApprovedAt: -1 }
        },
        // #737: the single ended offer of search 317's stayed match 9317 (#43's expired offer); ended yesterday,
        // within #731's grace window, so the stayed card and the search's activity line both count it.
        8040: {
            matchId: "9317", searchMandateId: "317", listingMandateId: null, listingId: "4017",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Nadia Talla", ownerName: "Solange Tchoumi",
            price: 175000, advanceRent: 2, securityDeposit: 2, leaseTerm: 12,
            comment: "Le client propose 175 000 FCFA par mois.", documents: [],
            initial: { status: "EXPIRED", createdAt: -5, sentAt: -4, deadline: -1, expiredAt: -1 }
        },
        // #738: listing 14 (mandate 319, CANCELLED): the expired offer of accepted match 19 and the
        // still-with-agent offer of accepted match 20 — their history cards keep the offer box read-only, with no
        // *Ouvrir et transmettre*. Read from the listing side only (selfA false) so #737's search-mandate activity
        // fixtures (204's 18 offres; 231–233) stay unchanged; the card carries each offer through its received box.
        8050: {
            matchId: "19", searchMandateId: "204", listingMandateId: "319", listingId: "14",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Sandrine Eboa", ownerName: "Denise Nkolo",
            price: 275000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre à 275 000 FCFA par mois, bail de 12 mois.", documents: [],
            initial: { status: "EXPIRED", createdAt: -31, submittedAt: -30, buyerApprovedAt: -30, forwardedAt: -29,
                transmittedAt: -29, ownerDeadline: -22, expiresAt: -22 }
        },
        8051: {
            matchId: "20", searchMandateId: "231", listingMandateId: "319", listingId: "14",
            listingType: "RENTAL", selfA: false, selfB: true,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Yolande Tchana", ownerName: "Denise Nkolo",
            price: 280000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "WITH_AGENT", createdAt: -20, submittedAt: -19, buyerApprovedAt: -18, forwardedAt: -18,
                transmittedAt: -18, deadline: 3 }
        },
        // #779: the closed sale of mandate 321 (listing 603), both sides of the inventory; the received-offer page's
        // read-only `closed-sale` state (Vente conclue, no action).
        8052: {
            matchId: "9510", searchMandateId: null, listingMandateId: "321", listingId: "603",
            listingType: "SALE", selfA: true, selfB: true,
            property: { type: "VILLA", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Patrice Owona", ownerName: "Odile Manga",
            price: 230000000, depositAmount: 0,
            comment: "Offre à 230M FCFA, vente au comptant.", documents: [
                { type: "NATIONAL_ID", title: "Carte nationale d'identité" },
                { type: "PROOF_OF_FUNDS", title: "Relevé de compte — novembre 2026" }
            ],
            initial: { status: "OWNER_APPROVED", createdAt: -24, submittedAt: -23, buyerApprovedAt: -22,
                decidedAt: -22, forwardedAt: -22, answeredAt: -20, answeredBy: "OWNER", ownerApprovedAt: -20,
                closedAt: -20 }
        },
        8060: {
            matchId: "9316", searchMandateId: "208", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Carine Ndongo", ownerName: "Emmanuel Tchoua",
            price: 295000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "OWNER_REFUSED", createdAt: -7, sentAt: -7, submittedAt: -6, buyerApprovedAt: -6,
                forwardedAt: -5, transmittedAt: -5, deadline: 2, answeredAt: -2, answeredBy: "OWNER",
                rejectionReason: "PRICE", rejectionComment: "Le propriétaire ne descend pas sous 300 000 FCFA." }
        },
        8061: {
            matchId: "9401", searchMandateId: "241", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Aline Ngo Bakang", ownerName: "Emmanuel Tchoua",
            price: 290000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre à 290 000 FCFA par mois.", documents: [],
            initial: { status: "WITH_AGENT", createdAt: -4, sentAt: -4, submittedAt: -3, buyerApprovedAt: -3,
                decidedAt: -3, forwardedAt: -2, transmittedAt: -2, deadline: 3 }
        },
        8062: {
            matchId: "9402", searchMandateId: "242", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Boris Tchatchoua", ownerName: "Emmanuel Tchoua",
            price: 295000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "AWAITING_BUYER", createdAt: -3, sentAt: -2, deadline: 5 }
        },
        8063: {
            matchId: "9403", searchMandateId: "243", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Diane Kengne", ownerName: "Emmanuel Tchoua",
            price: 285000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre à 285 000 FCFA par mois.", documents: [],
            initial: { status: "BUYER_SIGNED", createdAt: -4, sentAt: -3, deadline: 4, decidedAt: -1 }
        },
        8064: {
            matchId: "9404", searchMandateId: "244", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Eugène Ndjock", ownerName: "Emmanuel Tchoua",
            price: 300000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "WITH_OWNER", createdAt: -6, sentAt: -6, submittedAt: -5, buyerApprovedAt: -5,
                decidedAt: -5, forwardedAt: -4, transmittedAt: -3, deadline: 2, ownerDeadline: 6 }
        },
        8065: {
            matchId: "9405", searchMandateId: "245", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Florence Nkolo", ownerName: "Emmanuel Tchoua",
            price: 290000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre à 290 000 FCFA par mois.", documents: [],
            initial: { status: "OWNER_APPROVED", createdAt: -8, sentAt: -8, submittedAt: -7, buyerApprovedAt: -7,
                decidedAt: -7, forwardedAt: -6, transmittedAt: -5, deadline: 1, answeredAt: -1,
                answeredBy: "OWNER", ownerApprovedAt: -1 }
        },
        8066: {
            matchId: "9406", searchMandateId: "246", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Gaston Talla", ownerName: "Emmanuel Tchoua",
            price: 280000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre à 280 000 FCFA par mois.", documents: [],
            initial: { status: "OWNER_REFUSED", createdAt: -9, sentAt: -9, submittedAt: -8, buyerApprovedAt: -8,
                decidedAt: -8, forwardedAt: -7, transmittedAt: -6, deadline: 2, answeredAt: -1,
                answeredBy: "OWNER", rejectionReason: "PRICE",
                rejectionComment: "Le propriétaire ne descend pas sous 295 000 FCFA." }
        },
        8067: {
            matchId: "9407", searchMandateId: "247", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Hortense Ewodo", ownerName: "Emmanuel Tchoua",
            price: 295000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "BUYER_REFUSED", createdAt: -4, sentAt: -3, deadline: 4, decidedAt: -1,
                refusalComment: "Le loyer dépasse mon budget." }
        },
        8068: {
            matchId: "9408", searchMandateId: "248", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Ismaël Tankeu", ownerName: "Emmanuel Tchoua",
            price: 300000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "EXPIRED", createdAt: -9, sentAt: -8, deadline: -1, expiredAt: -1 }
        },
        8069: {
            matchId: "9409", searchMandateId: "249", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Josiane Mboum", ownerName: "Emmanuel Tchoua",
            price: 290000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre à 290 000 FCFA par mois.", documents: [],
            initial: { status: "WITHDRAWN", createdAt: -5, sentAt: -4, submittedAt: -3, buyerApprovedAt: -3,
                deadline: 3, withdrawnAt: -1 }
        },
        8070: {
            matchId: "9410", searchMandateId: "250", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Kévin Ndoumbe", ownerName: "Emmanuel Tchoua",
            price: 285000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre à 285 000 FCFA par mois.", documents: [],
            initial: { status: "CLOSED_BY_ACCEPTANCE", createdAt: -8, sentAt: -7, submittedAt: -6,
                buyerApprovedAt: -6, decidedAt: -6, forwardedAt: -5, transmittedAt: -4, deadline: 2,
                acceptedOfferId: "8888", closeReason: "OTHER_OFFER_ACCEPTED", closedAt: -1,
                answeredAt: -5, answeredBy: "OWNER" }
        },
        8071: {
            matchId: "9411", searchMandateId: "251", listingMandateId: "203", listingId: "501",
            listingType: "RENTAL", selfA: true, selfB: false,
            property: { type: "APARTMENT", neighbourhood: "Bonapriso", city: "Douala" },
            buyerName: "Laurette Ebongue", ownerName: "Emmanuel Tchoua",
            price: 295000, advanceRent: 3, securityDeposit: 2, leaseTerm: 12,
            comment: "Offre au prix demandé.", documents: [],
            initial: { status: "OWNER_APPROVED", createdAt: -10, sentAt: -9, submittedAt: -8,
                buyerApprovedAt: -8, decidedAt: -8, forwardedAt: -7, transmittedAt: -6, deadline: 1,
                answeredAt: -4, answeredBy: "OWNER", ownerApprovedAt: -4, closedAt: -1 }
        }
    };

    // A closed offer is a record; an open one is what a new offer must wait for (one open offer per match).
    // #516: WITH_AGENT and WITH_OWNER stay open until the owner answers.
    var OFFER_OPEN = ["DRAFT", "PENDING_BUYER", "SUBMITTED", "PENDING_OWNER", "AWAITING_BUYER", "BUYER_SIGNED",
        "WITH_AGENT", "WITH_OWNER"];
    // The listing side reads an offer from the buyer's signature onwards; never a draft, a pending buyer or a buyer's no.
    // #516: B's received thread also carries the buyer-signed offer, the handoff, the owner's answer and a closure.
    // #552: B sees an offer only once it reached him; a buyer-signed offer is A's alone. #592: it reaches him when
    // the signature transmits it to the owner, or when A forwards it after a failed automatic hand-off.
    var OFFER_VISIBLE_TO_B = ["SUBMITTED", "PENDING_OWNER", "ACCEPTED", "REJECTED", "WITHDRAWN", "EXPIRED", "CLOSED",
        "WITH_AGENT", "WITH_OWNER", "OWNER_APPROVED", "OWNER_REFUSED", "CLOSED_BY_ACCEPTANCE"];
    // The mandate's Offres section lists the offers to follow: every open or accepted one, never a rejected, closed,
    // expired or withdrawn one (a refusal or a closed offer is not something to act on; its own page keeps it).
    // #516: an owner-refused or acceptance-closed offer keeps its trace in the thread, so both are shown.
    var OFFER_SECTION_HIDDEN = ["REJECTED", "REJECTED_BY_BUYER", "EXPIRED", "WITHDRAWN", "CLOSED"];
    // The tone says what the reader must do (DESIGN.md, Status badges): info while nothing is asked of the agent,
    // warning when the agent has something to do, success when the deal is done, neutral once it is over.
    // #515 (approved 2026-12-05): Attente client is neutral (the customer's move), À transmettre warning (A's next
    // move, #516's send), Refusée par votre client and Expirée warning (A may offer again), Retirée neutral.
    var OFFER_TAGS = {
        DRAFT: ["Brouillon", "info"],
        AWAITING_BUYER: ["Attente client", "neutral"],
        BUYER_SIGNED: ["À transmettre", "warning"],
        BUYER_REFUSED: ["Refusée par votre client", "warning"],
        // #516: the handoff, the owner's answer and the competing offers closed by an acceptance.
        WITH_AGENT: ["Chez l'agent du bien", "info"],
        WITH_OWNER: ["Chez le propriétaire", "info"],
        OWNER_APPROVED: ["Acceptée", "success"],
        OWNER_REFUSED: ["Refusée", "neutral"],
        CLOSED_BY_ACCEPTANCE: ["Refusée", "neutral"],
        PENDING_BUYER: ["Attente client", "info"],
        SUBMITTED: ["Transmise", "info"],
        PENDING_OWNER: ["Chez le propriétaire", "info"],
        ACCEPTED: ["Acceptée", "success"],
        REJECTED_BY_BUYER: ["Refusée", "neutral"],
        REJECTED: ["Refusée", "neutral"],
        WITHDRAWN: ["Retirée", "neutral"],
        EXPIRED: ["Expirée", "warning"],
        CLOSED: ["Close", "neutral"]
    };
    var OFFER_REJECTION_REASONS = {
        PRICE: "Prix", TERMS: "Conditions", PROPERTY_UNAVAILABLE: "Bien indisponible", OTHER: "Autre"
    };
    // #519: the reasons A gives when a deal falls through (OfferCloseReason), as the approved page words them. A
    // thread row shortens the one it samples; the offer pages keep the full sentence.
    var OFFER_FALL_THROUGH_REASONS = {
        FINANCING_DECLINED: "Le financement de l'acheteur est refusé",
        BUYER_WITHDRAWS: "Le client renonce",
        PROPERTY_UNAVAILABLE: "Le bien n'est plus disponible",
        OTHER: "Autre"
    };
    var OFFER_FALL_THROUGH_SHORT = { FINANCING_DECLINED: "Financement de l'acheteur refusé" };

    function fallThroughReason(offer, short) {
        var code = offer.fallThroughReason || "OTHER";
        return (short && OFFER_FALL_THROUGH_SHORT[code]) || OFFER_FALL_THROUGH_REASONS[code] ||
            OFFER_FALL_THROUGH_REASONS.OTHER;
    }
    // The types an offer can announce (the search mandate's `DocumentType` values the buyer's pieces use).
    var OFFER_DOCUMENT_TYPES = {
        NATIONAL_ID: "Carte nationale d'identité",
        PASSPORT: "Passeport",
        PAY_SLIP: "Bulletin de paie",
        BANK_PRE_APPROVAL: "Accord de principe bancaire",
        PROOF_OF_FUNDS: "Justificatif de fonds",
        EMPLOYMENT_CONTRACT: "Contrat de travail",
        OTHER: "Autre document"
    };
    // PROTOTYPE: the search mandate's own documents, which prefill the form's picker when it has some (204 has none).
    var MANDATE_OFFER_DOCUMENTS = {
        303: [
            { type: "NATIONAL_ID", title: "Carte nationale d'identité" },
            { type: "BANK_PRE_APPROVAL", title: "Accord de principe — prêt immobilier" },
            { type: "PROOF_OF_FUNDS", title: "Relevé de compte — Afriland First Bank" }
        ],
        304: [
            { type: "NATIONAL_ID", title: "Carte nationale d'identité" },
            { type: "PAY_SLIP", title: "Bulletin de paie — octobre 2026" },
            { type: "BANK_PRE_APPROVAL", title: "Accord de principe — prêt immobilier" }
        ]
    };

    function offerRecords() {
        try {
            return JSON.parse(store.get(KEYS.offers)) || {};
        } catch (e) {
            return {};
        }
    }

    // A fixture's state: its dates, in days from now, become timestamps; its terms and sides are copied as they are.
    function initialOfferRecord(fixture) {
        var record = JSON.parse(JSON.stringify(fixture));
        var initial = record.initial || {};
        delete record.initial;
        Object.keys(initial).forEach(function (key) {
            var value = initial[key];
            record[key] = typeof value === "number" ? Date.now() + value * DAY_MS : value;
        });
        return record;
    }

    // The offer as the session left it, or its fixture; null for an unknown or a deleted one.
    function offerRecord(id) {
        var stored = offerRecords()[id];
        if (stored) return stored.deleted ? null : stored;
        if (!OFFERS[id]) return null;
        var record = initialOfferRecord(OFFERS[id]);
        record.id = String(id);
        return record;
    }

    function allOfferRecords() {
        var stored = offerRecords();
        var ids = Object.keys(OFFERS).concat(Object.keys(stored).filter(function (id) {
            return !OFFERS[id];
        }));
        return ids.map(function (id) {
            return offerRecord(id);
        }).filter(function (offer) {
            return !!offer;
        });
    }

    function saveOfferRecord(record) {
        var all = offerRecords();
        all[record.id] = record;
        store.set(KEYS.offers, JSON.stringify(all));
    }

    // The last thing that happened to the offer: what its lists sort on, newest first.
    function offerLastAt(offer) {
        return Math.max(offer.createdAt || 0, offer.submittedAt || 0, offer.buyerApprovedAt || 0,
            offer.forwardedAt || 0, offer.answeredAt || 0, offer.withdrawnAt || 0, offer.ownerApprovedAt || 0,
            offer.sentAt || 0, offer.decidedAt || 0, offer.expiredAt || 0, offer.transmittedAt || 0,
            offer.closedAt || 0);
    }

    // #515: the buyer has 7 days from the send (ndopify.offer.buyer.ttl-days); the deadline is shown as a date only.
    var OFFER_BUYER_TTL_DAYS = 7;

    // #515: "9 déc. 2026 à 14:32", the send, the signature, the refusal and the withdrawal.
    function offerDateTime(ms) {
        var d = new Date(ms);
        return formatShortDate(ms) + " à " + String(d.getHours()).padStart(2, "0") + ":" +
            String(d.getMinutes()).padStart(2, "0");
    }

    // #515: an offer awaiting the buyer past its deadline is no longer withdrawable, even before the job closes it.
    // #552: a forwarded offer stays A's until B transmits it to the owner.
    function offerWithdrawable(offer) {
        return offer.status === "BUYER_SIGNED" || offer.status === "WITH_AGENT" ||
            (offer.status === "AWAITING_BUYER" && (!offer.deadline || offer.deadline > Date.now()));
    }

    function offerIsOpen(offer) {
        return OFFER_OPEN.indexOf(offer.status) !== -1;
    }

    function offerShownInSection(offer) {
        return OFFER_SECTION_HIDDEN.indexOf(offer.status) === -1;
    }

    // The offers of one match, newest first; a match has one open offer at most.
    function offersOfMatch(matchId) {
        return allOfferRecords().filter(function (offer) {
            return String(offer.matchId) === String(matchId);
        }).sort(function (a, b) {
            return offerLastAt(b) - offerLastAt(a);
        });
    }

    function openOfferOfMatch(matchId) {
        return offersOfMatch(matchId).filter(offerIsOpen)[0] || null;
    }

    // What a search's agent reads: every offer of the search's matches, newest first. The mandate page's Offres
    // section keeps the offers to follow (offerShownInSection); the match cards read the same records.
    function offersOfSearch(mandateId) {
        return allOfferRecords().filter(function (offer) {
            return offer.selfA && String(offer.searchMandateId) === String(mandateId);
        }).sort(function (a, b) {
            return offerLastAt(b) - offerLastAt(a);
        });
    }

    // What the listing's side reads: its listing's offers from SUBMITTED onwards, newest first. The Offres section
    // keeps the offers to follow (offerShownInSection).
    function offersOfListing(listingId) {
        return allOfferRecords().filter(function (offer) {
            return offer.selfB && String(offer.listingId) === String(listingId) &&
                OFFER_VISIBLE_TO_B.indexOf(offer.status) !== -1;
        }).sort(function (a, b) {
            return offerLastAt(b) - offerLastAt(a);
        });
    }

    function buyerSideOf(offer) {
        return !!offer && !!offer.selfA && !!offer.searchMandateId;
    }

    function listingSideOf(offer) {
        return !!offer && (!!offer.selfB || (!!offer.listingMandateId && ownsMandate(offer.listingMandateId)));
    }

    function offerReader(offer, override) {
        var visibleToB = OFFER_VISIBLE_TO_B.indexOf(offer.status) !== -1;
        var buyer = buyerSideOf(offer);
        var listing = listingSideOf(offer);
        if (override === "admin") return { a: false, b: false, both: false, admin: true, locked: null };
        if (override === "a" || override === "buyer") {
            return buyer ? { a: true, b: false, both: false, locked: null } : { a: false, b: false, both: false, locked: "other" };
        }
        if (override === "b" || override === "listing") {
            if (!listing) return { a: false, b: false, both: false, locked: "other" };
            return visibleToB ? { a: false, b: true, both: false, locked: null } : { a: false, b: false, both: false, locked: "stage" };
        }
        if (override === "both") {
            return buyer && listing && visibleToB ? { a: true, b: true, both: true, locked: null }
                : { a: false, b: false, both: false, locked: "stage" };
        }
        if (buyer) return { a: true, b: listing && visibleToB, both: listing, locked: null };
        if (listing) return visibleToB ? { a: false, b: true, both: false, locked: null }
            : { a: false, b: false, both: false, locked: "stage" };
        return { a: false, b: false, both: false, locked: "other" };
    }

    // The status pill: the same state, worded and toned for what the reader must do (forward, or nothing).
    function offerTag(offer, reader) {
        if (offer.status === "SUBMITTED" && reader.b) return ["À transmettre", "warning"];
        if (offer.status === "PENDING_OWNER" && reader.b && !reader.a) return ["Attente du propriétaire", "info"];
        // #519/#629: a fall-through keeps the offer accepted but reopens both mandates; its badge reads Annulée
        // in the error tone on both sides (the panel keeps « Sans suite », also danger-toned).
        if (offer.status === "OWNER_APPROVED" && offer.closeReason === "FALL_THROUGH") {
            return ["Annulée", "error"];
        }
        // #520/#629: the deal is closed at its price; the badge reads Clôturée in success.
        if (offer.status === "OWNER_APPROVED" && offer.closedAt) return ["Clôturée", "success"];
        // #516: B reads a refusal as neutral, A as the warning that lets it offer again; a closure is neutral.
        if (offer.status === "OWNER_REFUSED") {
            return reader.a && !reader.b ? ["Refusée", "warning"] : ["Refusée", "neutral"];
        }
        return OFFER_TAGS[offer.status];
    }

    // #629: Les parties as plain info-list rows (never the boxed agent card): the role, the full name in normal
    // weight, then the shipped light-blue WhatsApp button (btn btn--secondary btn--compact), no icon, no number.
    function offerPartiesList(container, rows) {
        container.textContent = "";
        rows.forEach(function (party) {
            if (!party.name) return;
            var item = document.createElement("div");
            item.className = "review__item";
            var dt = document.createElement("dt");
            dt.className = "review__term";
            dt.textContent = party.role;
            var dd = document.createElement("dd");
            dd.className = "review__value";
            dd.textContent = party.name;
            if (party.whatsapp) {
                var link = document.createElement("a");
                link.className = "btn btn--secondary btn--compact";
                link.href = party.whatsapp;
                link.target = "_blank";
                link.rel = "noopener";
                link.setAttribute("aria-label", "WhatsApp \u2014 " + party.name);
                link.textContent = "WhatsApp";
                dd.appendChild(document.createTextNode(" "));
                dd.appendChild(link);
            }
            item.appendChild(dt);
            item.appendChild(dd);
            container.appendChild(item);
        });
    }

    function offerAmount(offer, compact) {
        var value = compact ? formatMoney(offer.price) : formatAmount(offer.price) + "\u00A0FCFA";
        return value + (offer.listingType === "SALE" ? "" : " / mois");
    }

    // #557: an offer line's relevant date, worded as production's OfferLabels: the buyer's deadline while he must
    // sign, the owner's answer, the closure, the offer's last change otherwise; a fall-through keeps its declaration
    // date ("Sans suite le …"). Shared by the search page's match cards and the listing's client cards (#596).
    function matchOfferDateText(offer) {
        if (offer.closeReason === "FALL_THROUGH" && offer.closedAt) {
            return "Sans suite le " + formatShortDate(offer.closedAt);
        }
        var last = offerLastAt(offer);
        switch (offer.status) {
            case "AWAITING_BUYER":
            case "PENDING_BUYER":
                return offer.deadline ? "à signer avant le " + formatShortDate(offer.deadline)
                    : "modifiée le " + formatShortDate(last);
            case "BUYER_SIGNED":
            case "SUBMITTED":
                return "signée le " + formatShortDate(last);
            case "BUYER_REFUSED":
            case "REJECTED_BY_BUYER":
                return "refusée le " + formatShortDate(last);
            case "WITHDRAWN":
                return "retirée le " + formatShortDate(last);
            case "EXPIRED":
                return offer.deadline && !offer.ownerDeadline
                    ? "non signée avant le " + formatShortDate(offer.deadline)
                    : "modifiée le " + formatShortDate(last);
            case "WITH_AGENT":
                return "envoyée à l'agent du bien le " + formatShortDate(last);
            case "OWNER_APPROVED":
            case "ACCEPTED":
                return "accord du propriétaire le " + formatShortDate(offer.ownerApprovedAt || offer.answeredAt || last);
            case "OWNER_REFUSED":
            case "REJECTED":
                return "refusée le " + formatShortDate(offer.answeredAt || last);
            case "CLOSED_BY_ACCEPTANCE":
            case "CLOSED":
                return "fermée le " + formatShortDate(offer.closedAt || last);
            default:
                return "modifiée le " + formatShortDate(last);
        }
    }

    // #731: a search mandate keeps an ACCEPTED match whose listing left the published market (CANCELLED, SOLD,
    // RENTED) while its newest offer ended within the grace window — default 3 days, inclusive from the offer's
    // ending date, the same ending-date rules as #724 (production's OfferStatuses.endedAt). The prototype's constant
    // stands for the server's configurable window. Every other match on such a listing is not part of the read.
    var MATCH_ENDED_DAYS = 3;
    var CLOSED_LISTING_STATUSES = ["CANCELLED", "SOLD", "RENTED"];

    function matchListingClosed(match) {
        return !!match && CLOSED_LISTING_STATUSES.indexOf(match.listingStatus) !== -1;
    }

    // The offer's ending date, as production's OfferStatuses.endedAt reads it; null while the offer is still live.
    function offerEndedAt(offer) {
        if (!offer) return null;
        switch (offer.status) {
            case "EXPIRED":
                return offer.ownerDeadline || offer.deadline || offer.expiredAt || offer.modifiedAt ||
                    offerLastAt(offer);
            case "BUYER_REFUSED":
            case "REJECTED_BY_BUYER":
                return offer.decidedAt || offer.answeredAt || offerLastAt(offer);
            case "WITHDRAWN":
                return offer.withdrawnAt || offerLastAt(offer);
            case "OWNER_REFUSED":
            case "REJECTED":
                return offer.closedAt || offer.answeredAt || offerLastAt(offer);
            case "CLOSED_BY_ACCEPTANCE":
            case "CLOSED":
                return offer.closedAt || offerLastAt(offer);
            case "OWNER_APPROVED":
                return offer.closedAt || null;
            default:
                return null;
        }
    }

    function newestOfferOfMatch(matchId) {
        return offersOfMatch(matchId)[0] || null;
    }

    // The ended offer that earns an accepted match its stay on the mandate page, or null.
    function stayedOfferOfMatch(match) {
        if (!match || !matchListingClosed(match)) return null;
        var answer = answerOf(match);
        if (answer !== "ACCEPTED" && answer !== "VISIT") return null;
        var newest = newestOfferOfMatch(match.id);
        var endedAt = offerEndedAt(newest);
        if (endedAt == null) return null;
        return endedAt >= Date.now() - MATCH_ENDED_DAYS * DAY_MS ? newest : null;
    }

    function isStayedMatch(match) {
        return !!stayedOfferOfMatch(match);
    }

    // #596: B's badge on a listing's client card, as production's OfferRules.receivedTag: a forwarded offer is B's
    // next move (*À transmettre*), one with the owner is his answer to wait for; every other status keeps the shared
    // label read for the listing side.
    function receivedOfferTag(status) {
        if (status === "WITH_AGENT") return ["À transmettre", "warning"];
        if (status === "WITH_OWNER") return ["Attente du propriétaire", "info"];
        return offerTag({ status: status }, { a: false, b: true });
    }

    // #596: B's received page state of a listing offer, by status (initReceivedOffer's STATES), for the card's link.
    var RECEIVED_OFFER_STATES = {
        WITH_AGENT: "to-send",
        WITH_OWNER: "with-owner",
        // #738: the closed mandate's history card reads its accepted offer with the approved state.
        ACCEPTED: "approved",
        OWNER_APPROVED: "approved",
        OWNER_REFUSED: "refused",
        CLOSED_BY_ACCEPTANCE: "closed-by-acceptance",
        EXPIRED: "expired"
    };

    function offerPropertyLine(offer) {
        return (PROPERTY_TYPE_LABELS[offer.property.type] || offer.property.type) + " · " +
            offer.property.neighbourhood + " · " + offer.property.city + " · annonce n°\u00A0" + offer.listingId;
    }

    // #514: the server generates an offer's number (OFF-<year>-<sequence>); the fixtures carry a numeric id.
    function offerNumber(id) {
        var n = parseInt(id, 10);
        return "OFF-" + new Date().getFullYear() + "-" + ("000000" + (isNaN(n) ? 0 : n)).slice(-6);
    }

    // The terms prefilled from the listing when it states them, else from the search (a rental's lease term).
    function offerDefaults(match, mandateId) {
        var search = fieldsOf(mandateId);
        var sale = isSale(mandateId);
        var listingMandate = match ? listingMandateOf(match.listingId) : null;
        var listing = listingMandate && MANDATES[listingMandate] ? fieldsOf(listingMandate) : null;
        // Another agent's published rental (5001) states its own terms: the form starts from them, not from the
        // search's budget.
        if (!listing && match && String(match.listingId) === "5001") listing = CO_BROKERAGE_LISTING.fields;
        return {
            price: listing && listing.price ? listing.price : match ? match.price : 0,
            advanceRent: listing && listing.advanceRent != null ? listing.advanceRent : 3,
            securityDeposit: listing && listing.securityDeposit != null ? listing.securityDeposit : 2,
            leaseTerm: sale ? null : (listing && listing.leaseTerm) || search.leaseTerm || 12,
            sale: sale,
            property: { type: match ? match.propertyType : search.propertyType,
                neighbourhood: match ? match.neighbourhood : (search.neighbourhoods || [])[0],
                city: search.city },
            documents: (MANDATE_OFFER_DOCUMENTS[mandateId] || []).slice(0, 5)
        };
    }

    // The next free offer number, after the fixtures' and the session's.
    function nextOfferId() {
        var ids = Object.keys(OFFERS).concat(Object.keys(offerRecords())).map(Number).filter(isFinite);
        return String(Math.max.apply(null, ids.concat([8100])) + 1);
    }

    // The accepted match of a search, as the offer form and the match card read it.
    function acceptedMatchOf(mandateId, matchId) {
        if (!hasMatches(mandateId)) return null;
        var match = matchesOf(mandateId).filter(function (m) {
            return String(m.id) === String(matchId);
        })[0];
        if (!match) return null;
        var answer = answerOf(match);
        return answer === "ACCEPTED" || answer === "VISIT" ? match : null;
    }

    // The owner's approval closes the deal: both mandates, the listing, the competing open offers (#484's design).
    function closeDealOnOffer(offer) {
        var price = offer.price;
        function closeMandate(mandateId, counterpart, isListingSide) {
            if (!mandateId || !MANDATES[mandateId] || !ownsMandate(mandateId)) return;
            var state = stateOf(mandateId);
            if (state.status === "CLOSED" || state.status === "CANCELLED") return;
            state.status = "CLOSED";
            state.closedAt = offer.ownerApprovedAt || Date.now();
            state.finalPrice = price;
            state.dealOfferId = offer.id;
            state.buyerApprovedAt = offer.buyerApprovedAt;
            state.ownerApprovedAt = offer.ownerApprovedAt || state.closedAt;
            if (offer.listingId) state.closedListingId = String(offer.listingId);
            if (counterpart) state.closedByMandate = counterpart;
            if (isListingSide) {
                state.closedClientName = offer.buyerName;
                state.closedClientMandate = offer.searchMandateId || null;
            }
            saveState(mandateId, state);
        }
        closeMandate(offer.searchMandateId, offer.listingMandateId, false);
        closeMandate(offer.listingMandateId, offer.searchMandateId, true);
        // The listing goes off the market, when this prototype has it in the session.
        var listing = listingById(offer.listingId);
        if (listing) {
            listing.status = listingIsSale(listing) ? "SOLD" : "RENTED";
            listing.closedAt = Date.now();
            saveListing(listing);
        }
        // Every other open offer of the same listing or search loses to the deal, silently.
        allOfferRecords().forEach(function (other) {
            if (other.id === offer.id || !offerIsOpen(other)) return;
            if (String(other.listingId) === String(offer.listingId) ||
                String(other.matchId) === String(offer.matchId)) {
                other.status = "CLOSED";
                other.closedAt = Date.now();
                saveOfferRecord(other);
            }
        });
    }

    // Append the cards under a visible group label, in the order the caller sorted them. #630: a heading
    // carries its count only when the group holds more than one card.
    function appendGrouped(list, items, groupOf, labels, itemOf, titleClass) {
        var counts = {};
        items.forEach(function (item) {
            var key = groupOf(item);
            counts[key] = (counts[key] || 0) + 1;
        });
        var last = null;
        items.forEach(function (item, index) {
            var key = groupOf(item);
            if (key !== last) {
                var group = document.createElement("li");
                group.className = "assignments__group";
                group.setAttribute("role", "presentation");
                group.setAttribute("data-card-group", key);
                var title = document.createElement("p");
                title.className = titleClass || "assignments__group-title";
                title.textContent = labels[key] + (counts[key] > 1 ? " (" + counts[key] + ")" : "");
                group.appendChild(title);
                list.appendChild(group);
                last = key;
            }
            list.appendChild(itemOf(item, index));
        });
    }

    // PROTOTYPE: GET /v1/mandates/stats?mandate-id= for an approved search: its pool, interested clients, visits
    // and offers — the stats read model the home card shows (#737). The pool is the matches in play (ACTIVE,
    // PROPOSED, ACCEPTED, EXPIRED; a refused proposal is left out), the interested are the client's ACCEPTED
    // answers (including a visit asked), the visits are visit.js's open and completed ones for the mandate, and
    // the offers are every offer of the mandate whatever its state (#737: an ended offer counts, as the home card
    // counts it).
    //
    // #737: a stayed card (an ACCEPTED match whose listing left the market, #731) is in the pool and its ended
    // offer counts: the mandate page shows the home card's figures — for #43, « 1 bien · 1 intéressé · 1 offre » —
    // instead of filtering the stayed match out.
    //
    // #645: the activity line is one component (.activity-stats) with one zero rule: a count of 0 is left out, and a
    // line with nothing left is "" (the caller hides the line; no "Aucun bien correspondant" any more). A segment
    // keeps its no-break spaces so that a long line wraps between counts, never inside one.
    //
    // PROTOTYPE (#645): ?activity=all|one|partial|none|long forces every line's counts, to see each state without
    // seeding data (add ?listing=published to Mes mandats and the mandate page for 203's listing line).
    // PROTOTYPE (#737): ?stats=unavailable simulates a failed stats read (5xx or network): every activity line is
    // left out, the rest of the page intact — no alert, no empty band, no fallback figure.
    var ACTIVITY_MOCKS = {
        all: { properties: 6, interested: 3, visits: 3, views: 128, offers: 1 },
        // #659: every count at 1, to read the singular wording ("1 bien · 1 intéressé · 1 visite"), which no sample
        // carries.
        one: { properties: 1, interested: 1, visits: 1, views: 1, offers: 1 },
        partial: { properties: 6, interested: 0, visits: 2, views: 128, offers: 0 },
        none: { properties: 0, interested: 0, visits: 0, views: 0, offers: 0 },
        long: { properties: 126, interested: 112, visits: 118, views: 12480, offers: 14 }
    };

    function activityMock() {
        return ACTIVITY_MOCKS[new URLSearchParams(window.location.search).get("activity")] || null;
    }

    // #737: PROTOTYPE ?stats=unavailable — the stats read failed (5xx or network): the line is left out.
    function statsUnavailable() {
        return new URLSearchParams(window.location.search).get("stats") === "unavailable";
    }

    function activityLine(parts) {
        return parts.filter(Boolean).map(function (part) {
            return part.replace(/ /g, "\u00a0");
        }).join(" · ");
    }

    // #659: one wording for the interested count, wherever an activity line counts interested clients — a search's or
    // a listing's, on Mes mandats, the mandate page and the listing page: "N intéressé(s)", masculine and concise. The
    // line's visually-hidden prefix already says what it counts, so the noun "personnes" is redundant; the figure
    // counts clients, so no feminine form either.
    function interestedLabel(n) {
        return plural(n, "intéressé", "intéressés");
    }

    function searchStatsOf(mandateId) {
        if (statsUnavailable()) {
            return { properties: 0, visits: 0, offers: 0, label: "" };
        }
        var matches = matchesOf(mandateId);
        // #737: every match in the stats read model counts, stayed cards included, and every offer of the
        // mandate whatever its state (#486's offers-to-follow filter is the Offres section's rule, not this one).
        var properties = matches.filter(function (m) {
            return ["ACTIVE", "PROPOSED", "ACCEPTED", "EXPIRED"].indexOf(m.status) !== -1 &&
                answerOf(m) !== "REJECTED";
        }).length;
        var interested = matches.filter(function (m) {
            return m.status === "ACCEPTED" || answerOf(m) === "ACCEPTED" || answerOf(m) === "VISIT";
        }).length;
        var visits = window.NpcVisits ? window.NpcVisits.countForMandate(mandateId) : 0;
        var offers = offersOfSearch(mandateId).length;
        var mock = activityMock();
        if (mock) {
            properties = mock.properties;
            interested = mock.interested;
            visits = mock.visits;
            offers = mock.offers;
        }
        var parts = [];
        if (properties) parts.push(properties + (properties > 1 ? " biens" : " bien"));
        if (interested) parts.push(interestedLabel(interested));
        if (visits) parts.push(visits + (visits > 1 ? " visites" : " visite"));
        if (offers) parts.push(offers + (offers > 1 ? " offres" : " offre"));
        return {
            properties: properties,
            visits: visits,
            offers: offers,
            label: activityLine(parts)
        };
    }

    function matchTitle(match) {
        var type = PROPERTY_TYPE_LABELS[match.propertyType];
        // v2 (#274): a building is described by its units and its levels, where another property has its rooms. A
        // count the listing didn't declare says so rather than showing nothing.
        if (match.propertyType === "BUILDING") {
            var units = match.units == null ? "Nombre d'unités non précisé"
                : plural(match.units, "unité", "unités");
            var levels = match.levels == null ? "Nombre d'étages non précisé"
                : plural(match.levels, "étage", "étages");
            return type + " · " + units + " · " + levels;
        }
        // A plot of land has no rooms (a sale's match)
        return type + (match.rooms ? " · " + match.rooms + (match.rooms > 1 ? " chambres" : " chambre") : "");
    }

    function matchAvailability(match) {
        return match.availableIn <= 0 ? "Libre maintenant" : "Dès le " + formatShortDate(Date.now() + match.availableIn * DAY_MS);
    }

    // PROTOTYPE: a published listing's matches sent to a client (GET /v1/matches?listing-id=&status=PROPOSED&
    // status=ACCEPTED&status=REJECTED), by the listing's mandate, in the shape of matchesOf's. Dates in days from now
    // (the visit's day too). 102's listing has none: the empty view.
    // A search of the signed-in agent has its client's name and mandate (204 is the only one of this prototype, the
    // others' mandate pages show the locked view). Another agent's search (otherAgent) protects that agent's mandate:
    // neither its client nor its mandate is on the page, only what the client answered about this listing.
    // #427: an otherAgent card also shows the listing mandate's own co-brokerage share and estimate; an own-client
    // card shows none.
    // #596: `offer` names the received offer that sits on the card and the status the card reads it at, so one sample
    // covers each of the six groups: an offer waiting for the listing's agent (*À faire*), one with the owner
    // (*En attente*), a running accepted offer (*Sous offre*) and an ended one (*Intéressés*). The offer's number,
    // amount and dates stay the shared offer records' (see OFFERS).
    var LISTING_PROPOSALS = {
        203: [
            { id: "2041", mandateId: "204", client: "Sandrine Eboa", sentAt: -3, answer: "ACCEPTED", answeredAt: -2,
                visit: { id: "7301", in: 2, time: "10h00", type: "IN_PERSON", status: "REQUESTED" } },
            // A confirmed visit and an offer with the owner: the offer leads, *En attente*.
            { id: "2071", mandateId: "207", client: "Hervé Mbarga", sentAt: -4, answer: "ACCEPTED", answeredAt: -4,
                visit: { id: "7302", in: 1, time: "09h30", type: "IN_PERSON", status: "CONFIRMED" },
                offer: { id: "8011", status: "WITH_OWNER" } },
            // Another agent's client, whose search agent organizes a visit on this listing (see HOSTED_LISTING_VISITS);
            // his received offer is the only source that names him.
            { id: "2033", otherAgent: true, agent: { id: "1001", name: "Clarisse Mbarga", whatsappNumber: "+237699123456" },
                sentAt: -2, answer: "ACCEPTED", answeredAt: -1, offer: { id: "8010", status: "WITH_AGENT" } },
            // A second hosted visit, from another agent: confirmed, no offer, so he stays anonymous.
            { id: "2044", otherAgent: true, agent: { id: "1002", name: "Paul Etame", whatsappNumber: "+237699654321" },
                sentAt: -5, answer: "ACCEPTED", answeredAt: -3 },
            { id: "2061", mandateId: "206", client: "Nadège Atangana", sentAt: -4, answer: "ACCEPTED",
                answeredAt: -2, offer: { id: "8007", status: "OWNER_APPROVED" } },
            { id: "2081", mandateId: "208", client: "Carine Ndongo", sentAt: -1, answer: "ACCEPTED", answeredAt: -1,
                offer: { id: "8012", status: "OWNER_REFUSED" } },
            { id: "2091", mandateId: "209", client: "Rodrigue Essomba", sentAt: -6, answer: "REJECTED", answeredAt: -5,
                reason: "PRICE" },
            // #738: an active listing mandate shows every sent proposal. A waiting one (own and another agent's),
            // a refused one with no answer date (Envoyé le …), an expired one (Envoyé le …, sans réponse) and
            // another agent's refused and expired clients keep their agent card.
            { id: "2101", mandateId: "231", client: "Yolande Tchana", sentAt: -2 },
            { id: "2102", otherAgent: true, agent: { id: "1001", name: "Clarisse Mbarga", whatsappNumber: "+237699123456" },
                sentAt: -2 },
            { id: "2103", otherAgent: true, agent: { id: "1002", name: "Paul Etame", whatsappNumber: "+237699654321" },
                sentAt: -5, answer: "REJECTED", answeredAt: -4 },
            { id: "2104", otherAgent: true, agent: { id: "1001", name: "Clarisse Mbarga", whatsappNumber: "+237699123456" },
                sentAt: -8, status: "EXPIRED" },
            { id: "2111", mandateId: "232", client: "Éric Foning", sentAt: -9, status: "EXPIRED" },
            { id: "2121", mandateId: "233", client: "Pascale Meno", sentAt: -4, answer: "REJECTED" },
            { id: "2131", mandateId: "241", client: "Aline Ngo Bakang", sentAt: -12, answer: "ACCEPTED",
                answeredAt: -10 },
            { id: "2132", mandateId: "242", client: "Boris Tchatchoua", sentAt: -11, answer: "ACCEPTED",
                answeredAt: -9 },
            { id: "2133", mandateId: "243", client: "Diane Kengne", sentAt: -10, answer: "ACCEPTED",
                answeredAt: -8 },
            { id: "2134", mandateId: "244", client: "Eugène Ndjock", sentAt: -11, answer: "ACCEPTED",
                answeredAt: -9 },
            { id: "2135", mandateId: "245", client: "Florence Nkolo", sentAt: -15, answer: "ACCEPTED",
                answeredAt: -13 },
            { id: "2136", mandateId: "246", client: "Gaston Talla", sentAt: -16, answer: "ACCEPTED",
                answeredAt: -14 },
            { id: "2137", mandateId: "247", client: "Hortense Ewodo", sentAt: -17, answer: "ACCEPTED",
                answeredAt: -15 },
            { id: "2138", mandateId: "248", client: "Ismaël Tankeu", sentAt: -18, answer: "ACCEPTED",
                answeredAt: -16 },
            { id: "2139", mandateId: "249", client: "Josiane Mboum", sentAt: -19, answer: "ACCEPTED",
                answeredAt: -17 },
            { id: "2140", mandateId: "250", client: "Kévin Ndoumbe", sentAt: -20, answer: "ACCEPTED",
                answeredAt: -18 },
            { id: "2141", mandateId: "251", client: "Laurette Ebongue", sentAt: -21, answer: "ACCEPTED",
                answeredAt: -19 }
        ],
        // v2 (#258): the sale of the seller's villa (mandate 301, its listing published by ?listing=published): the
        // two buyers whose search closes with it are the closing wizard's candidates; another agent's buyer is only
        // shown here, never proposed as a counterpart.
        301: [
            { id: "3031", mandateId: "303", client: "Mireille Tchoumi", sentAt: -6, answer: "ACCEPTED", answeredAt: -4 },
            { id: "3041", mandateId: "304", client: "Patrice Owona", sentAt: -3, answer: "ACCEPTED", answeredAt: -1 },
            { id: "3022", otherAgent: true, agent: { id: "1002", name: "Paul Etame", whatsappNumber: "+237699654321" },
                sentAt: -5, answer: "ACCEPTED", answeredAt: -2 }
        ],
        // #738: the CLOSED listing mandate 314 (listing 4025, closed on offer 8007): read-only history. Only the
        // accepted client (Béatrice Ngo, the deal's offer 8007) and the refused one are shown; the proposed and
        // expired fixtures below are omitted and not counted. Their cards are the only received offers (#958).
        314: [
            { id: "9020", mandateId: "313", client: "Béatrice Ngo", sentAt: -51, answer: "ACCEPTED", answeredAt: -49,
                offer: { id: "8007", status: "ACCEPTED" } },
            { id: "4026", mandateId: "232", client: "Éric Foning", sentAt: -36, answer: "REJECTED", answeredAt: -34 },
            { id: "4027", mandateId: "231", client: "Yolande Tchana", sentAt: -20 },
            { id: "4028", mandateId: "233", client: "Pascale Meno", sentAt: -38, status: "EXPIRED" }
        ],
        // #738: the CANCELLED listing mandate 319 with its CANCELLED listing 14 (the observed case: three accepted
        // matches, an expired offer on match 19). Matches 19 and 20 carry a requested visit and a WITH_AGENT offer —
        // the fixtures that would show *Confirmer la visite* and *Ouvrir et transmettre* on an active mandate; on
        // this read-only history neither CTA renders and their visit/offer links stay. Match 21 is another agent's
        // client; match 22 is refused; the proposed (23) and expired (24) fixtures are omitted and not counted.
        // Kept at 319 (away from #737's own fixtures); its offers are 8050/8051.
        319: [
            { id: "19", mandateId: "204", client: "Sandrine Eboa", sentAt: -32, answer: "ACCEPTED", answeredAt: -30,
                visit: { id: "7301", in: 2, time: "10h00", type: "IN_PERSON", status: "REQUESTED" },
                offer: { id: "8050", status: "EXPIRED" } },
            { id: "20", mandateId: "231", client: "Yolande Tchana", sentAt: -28, answer: "ACCEPTED", answeredAt: -27,
                offer: { id: "8051", status: "WITH_AGENT" } },
            { id: "21", otherAgent: true, agent: { id: "1001", name: "Clarisse Mbarga", whatsappNumber: "+237699123456" },
                sentAt: -25, answer: "ACCEPTED", answeredAt: -24 },
            { id: "22", mandateId: "232", client: "Éric Foning", sentAt: -21, answer: "REJECTED", answeredAt: -19 },
            { id: "23", mandateId: "233", client: "Pascale Meno", sentAt: -10 },
            { id: "24", otherAgent: true, agent: { id: "1002", name: "Paul Etame", whatsappNumber: "+237699654321" },
                sentAt: -15, status: "EXPIRED" }
        ]
    };

    // PROTOTYPE: the visits another agent organizes on the landlord's published listing, from
    // GET /v1/visits/co-brokerage?listing-id=. Each one is attached to its proposal card by its match id
    // (CoBrokerageVisitSummary.matchId), never by agent + listing. One is checked in (En cours), one is confirmed,
    // and 2079 has no proposal card on this page (a lingering visit, a listing no longer published): it is never
    // rendered here, and the Espace agent still lists it.
    var HOSTED_LISTING_VISITS = [
        { matchId: "2033", at: Date.now() - 30 * 60 * 1000, type: "VIDEO", status: "CHECKED_IN" },
        { matchId: "2044", in: 1, time: "14h00", type: "IN_PERSON", status: "CONFIRMED" },
        { matchId: "2079", in: 2, time: "10h00", type: "IN_PERSON", status: "CONFIRMED" }
    ];

    // The hosted visit of a match, by id; null when none (or when its card isn't on this page).
    function hostedVisitOf(matchId) {
        var found = null;
        HOSTED_LISTING_VISITS.forEach(function (v) {
            if (String(v.matchId) === String(matchId)) found = v;
        });
        if (!found) return null;
        return {
            matchId: found.matchId,
            at: found.in != null ? atTime(Date.now() + found.in * DAY_MS, found.time) : found.at,
            type: found.type,
            status: found.status
        };
    }

    // The card's received offer, as production's ReceivedOfferViews.byMatch builds it: the sample names the listing's
    // offer record and the status the card reads it at; the record carries the number, the amount and the dates.
    // `ended` is OfferRules.ended: an accepted offer whose deal closed, so it no longer parks its card under offer.
    function listingCardOffer(proposal) {
        if (!proposal.offer) return null;
        var record = offerRecord(proposal.offer.id);
        if (!record) return null;
        var offer = JSON.parse(JSON.stringify(record));
        offer.status = proposal.offer.status;
        offer.ended = offer.status === "OWNER_APPROVED" && !!offer.closedAt;
        return offer;
    }

    function ownBuyerOf(m) {
        if (!m || m.otherAgent || !m.mandateId) return false;
        var search = MANDATES[m.mandateId];
        return !!search && search.party !== "bailleur" && ownsMandate(m.mandateId);
    }

    function ownSearchOffers(m, listingId, searchMatch, endedOffer) {
        if (endedOffer && String(endedOffer.searchMandateId) === String(m.mandateId) &&
            String(endedOffer.listingId) === String(listingId)) {
            return [endedOffer];
        }
        return allOfferRecords().filter(function (offer) {
            if (String(offer.searchMandateId) !== String(m.mandateId)) return false;
            if (searchMatch) return String(offer.matchId) === String(searchMatch.id);
            return String(offer.listingId) === String(listingId);
        }).sort(function (a, b) {
            return offerLastAt(b) - offerLastAt(a) || (Number(b.id) || 0) - (Number(a.id) || 0);
        });
    }

    function newestOwnOffer(m, listingId, searchMatch, endedOffer, offersUnavailable) {
        if (offersUnavailable) return null;
        var offers = ownSearchOffers(m, listingId, searchMatch, endedOffer);
        var open = offers.filter(offerIsOpen)[0] || null;
        if (open) return open;
        var offer = offers[0] || null;
        if (offer) offer.ended = (offer.status === "OWNER_APPROVED" || offer.status === "ACCEPTED") && !!offer.closedAt;
        return offer;
    }

    function ownOfferListingSide(offer) {
        return !!offer && (offer.status === "WITH_AGENT" || offer.status === "SUBMITTED");
    }

    function ownOfferReofferable(offer) {
        if (!offer) return true;
        var status = offer.status;
        if (["BUYER_REFUSED", "OWNER_REFUSED", "REJECTED", "EXPIRED", "WITHDRAWN"].indexOf(status) !== -1) return true;
        return (status === "OWNER_APPROVED" || status === "ACCEPTED") && offer.closeReason === "FALL_THROUGH";
    }

    function proposalOwnOfferTag(offer) {
        if (offer.closeReason === "FALL_THROUGH") return offerTag(offer, { a: true, b: false });
        if (ownOfferListingSide(offer)) return ["À transmettre", "warning"];
        if (offer.status === "PENDING_OWNER") return ["Chez le propriétaire", "info"];
        if (offer.status === "OWNER_REFUSED" || offer.status === "REJECTED") return ["Refusée", "warning"];
        return offerTag(offer, { a: true, b: false });
    }

    // The listing's proposals, as PROPOSED / EXPIRED matches with their dates (see initialMatchState), each carrying
    // the hosted visit attached to it by match id and its newest received offer. PROTOTYPE: ?proposals=none empties
    // the section; ?proposals=unanswered keeps only the proposed and expired fixtures (to check the ended mandate's
    // history-neutral empty sentence — they are omitted there and never counted).
    function listingProposalsOf(mandateId) {
        var params = new URLSearchParams(window.location.search);
        var proposalsState = params.get("proposals");
        if (proposalsState === "none") return [];
        var list = (LISTING_PROPOSALS[mandateId] || []).map(function (p) {
            var match = initialMatchState({ initial: p });
            match.id = p.id;
            // #738: EXPIRED is a sent status of its own; accepted and refused keep the prototype's PROPOSED + answer.
            match.status = p.status || "PROPOSED";
            match.otherAgent = !!p.otherAgent;
            match.agent = p.agent || null;
            match.mandateId = p.mandateId;
            match.client = p.client;
            match.hostedVisit = hostedVisitOf(p.id);
            match.offer = listingCardOffer(p);
            // The visit asked on the public portal, with the status it reached on visit.html. Its deadline follows
            // the requested slot in this prototype.
            if (match.visit) {
                match.visit.status = p.visit.status || "REQUESTED";
                match.visit.id = p.visit.id;
                match.visit.expiresAt = match.visit.status === "REQUESTED"
                    ? Math.max(Date.now() + 48 * 60 * 60 * 1000, match.visit.at)
                    : null;
            }
            return match;
        });
        if (proposalsState === "unanswered") {
            list = list.filter(function (m) {
                return (m.status === "PROPOSED" && !answerOf(m)) || m.status === "EXPIRED";
            });
        }
        return list;
    }

    function isEndedMandateStatus(status) {
        return status === "CLOSED" || status === "CANCELLED";
    }

    // #596 / #738: the groups of a listing's client cards, in whose turn it is — production's ProposalGroup order: a
    // requested visit leads, then an offer waiting for the listing's agent (*À faire*), an offer with the buyer or the
    // owner (*En attente*), a running accepted offer (*Sous offre*), an upcoming or hosted visit, the interested
    // clients, and the rest (*En attente*); #738 adds the read-only *Terminés* group after them, for refused and
    // expired proposals.
    var PROPOSAL_GROUPS = ["requested", "upcoming", "to-do", "interested", "waiting", "under-offer", "ended"];
    var PROPOSAL_GROUP_LABELS = {
        requested: "À confirmer",
        upcoming: "Visites à venir",
        "to-do": "À faire",
        interested: "Intéressés",
        waiting: "En attente",
        "under-offer": "Sous offre",
        ended: "Terminés"
    };

    // The card's group, by the first matching rule (production's ListingViews.group): #738 puts refused and expired
    // proposals in the final *Terminés* group; then a requested visit leads even with an offer; then an offer waiting
    // for B, one with the buyer or the owner, a running accepted offer; then the upcoming or hosted visit, the
    // accepted client, and the rest. An ended offer falls through to the card's visit or answer, so its line keeps
    // its badge and no action.
    function proposalGroupOf(m, offer) {
        // #738: refused and expired proposals are history, after the live groups.
        if (answerOf(m) === "REJECTED" || m.status === "EXPIRED") return "ended";
        var visit = m.visit;
        var visitStatus = visit ? (visit.status || "REQUESTED") : null;
        if (visitStatus === "REQUESTED") return "requested";
        if (m.ownBuyer && offer) {
            var status = offer.status;
            if (status === "DRAFT" || status === "BUYER_SIGNED" || status === "BUYER_REFUSED" ||
                status === "OWNER_REFUSED" || status === "REJECTED" || status === "EXPIRED" ||
                status === "WITHDRAWN") return "to-do";
            if ((status === "OWNER_APPROVED" || status === "ACCEPTED") && offer.closeReason === "FALL_THROUGH") {
                return "to-do";
            }
            if (status === "OWNER_APPROVED" && !offer.closedAt) return "under-offer";
            if (status === "AWAITING_BUYER" || status === "PENDING_BUYER" || status === "WITH_AGENT" ||
                status === "SUBMITTED" || status === "WITH_OWNER" || status === "PENDING_OWNER" ||
                status === "CLOSED_BY_ACCEPTANCE") return "waiting";
        }
        if (offer && offer.status === "WITH_AGENT") return "to-do";
        if (offer && (offer.status === "AWAITING_BUYER" || offer.status === "WITH_OWNER")) return "waiting";
        if (offer && offer.status === "OWNER_APPROVED" && !offer.ended) return "under-offer";
        if (visitStatus === "CONFIRMED" || visitStatus === "CHECKED_IN") return "upcoming";
        if (m.hostedVisit) return "upcoming";
        if (answerOf(m) === "ACCEPTED") return "interested";
        return "waiting";
    }

    // A group's own order, as production's compare: the soonest visit first while one must come or be confirmed; the
    // latest answer first elsewhere (the refused answer's date, else the sent date; an expired proposal's sent date).
    function proposalGroupKey(m, group) {
        if (group === "requested") return m.visit.expiresAt || m.visit.at;
        if (group === "upcoming") return m.hostedVisit ? m.hostedVisit.at : (m.visit ? m.visit.at : 0);
        return -(m.answeredAt || m.sentAt || 0);
    }

    // A landlord's mandate page, once approved: who the listing was sent to (its proposals), grouped by whose turn it
    // is. #738: on an active mandate every sent proposal is a card; an ended one shows only accepted and refused cards.
    var PROPOSAL_TAGS = {
        VISIT: ANSWER_TAGS.VISIT,
        ACCEPTED: ANSWER_TAGS.ACCEPTED,
        REJECTED: ANSWER_TAGS.REJECTED,
        EXPIRED: ["Expirée", "warning"],
        NONE: ["En attente", "neutral"]
    };

    function proposalSearchMatch(m, listingId) {
        if (!m || m.otherAgent || !m.mandateId || !listingId) return null;
        if (!hasMatches(m.mandateId)) return null;
        var found = null;
        matchesOf(m.mandateId).forEach(function (sm) {
            if (String(sm.listingId) === String(listingId)) found = sm;
        });
        return found;
    }

    function savedProposalVisit(m, listingId) {
        var searchMatch = proposalSearchMatch(m, listingId);
        if (!searchMatch) return null;
        var states = matchStatesOf(m.mandateId);
        var state = states[searchMatch.id];
        if (!state || !state.visit) return null;
        var status = state.visit.status || "REQUESTED";
        return status === "REQUESTED" || status === "CONFIRMED" || status === "CHECKED_IN" ? state.visit : null;
    }

    function savedProposalVisitBySearchMatch(mandateId, searchMatchId, listingId) {
        var found = null;
        (LISTING_PROPOSALS[mandateId] || []).forEach(function (p) {
            if (found) return;
            var m = { id: p.id, otherAgent: !!p.otherAgent, mandateId: p.mandateId };
            var sm = proposalSearchMatch(m, listingId);
            if (sm && String(sm.id) === String(searchMatchId)) {
                var visit = savedProposalVisit(m, listingId);
                if (visit) found = { client: p.client, visit: visit };
            }
        });
        return found;
    }

    // #738: `hasListing` is the mandate's listing existence whatever its status; the section needs an approved
    // listing mandate with a listing, and only the ended one is read-only.
    function renderListingProposals(box, mandateId, hasListing, endedOffer, currentListing) {
        if (!box) return;
        var state = stateOf(mandateId);
        var listed = hasListing && state.approvedAt != null;
        box.hidden = !listed;
        if (box.hidden) return;
        var readOnly = isEndedMandateStatus(state.status);
        var params = new URLSearchParams(window.location.search);
        var listing = currentListing || cardListingOf(mandateId);
        var listingId = listing ? listing.id : null;
        var listingPublished = !!listing && listing.status === "PUBLISHED";
        var activeListingMandate = state.status === "APPROVED" || state.status === "UNDER_OFFER";
        // #596: the approved offers- and visits-unavailable states. A failed read leaves the cards without that
        // information — no offer lines, or no visits — and the section says so; it never reads as an empty list.
        var offersUnavailable = params.get("offers") === "unavailable" ||
            params.get("state") === "closed-offer-unavailable";
        var visitsUnavailable = params.get("visits") === "unavailable";
        var matches = listingProposalsOf(mandateId);
        // #738: on an ended mandate only answered proposals are history: proposed and expired are omitted and not
        // counted anywhere in the section.
        if (readOnly) {
            matches = matches.filter(function (m) {
                var answer = answerOf(m);
                return answer === "ACCEPTED" || answer === "VISIT" || answer === "REJECTED";
            });
        }
        // #519 / #596: the ended offer of a fallen-through deal stays on its client's card — badge Sans suite and
        // declaration date — matched by its search mandate, as the search page matches it by its match id.
        if (endedOffer) {
            matches.forEach(function (m) {
                if (String(m.mandateId) === String(endedOffer.searchMandateId)) {
                    m.offer = endedOffer;
                }
            });
        }
        matches.forEach(function (m) {
            if (offersUnavailable) m.offer = null;
            m.ownBuyer = ownBuyerOf(m);
            m.searchMatch = m.ownBuyer ? proposalSearchMatch(m, listingId) : null;
            m.ownOffer = m.ownBuyer ? newestOwnOffer(m, listingId, m.searchMatch, endedOffer, offersUnavailable) : null;
            if (visitsUnavailable) {
                m.visit = null;
                m.hostedVisit = null;
            } else if (!m.visit) {
                var savedVisit = savedProposalVisit(m, listingId);
                if (savedVisit) m.visit = savedVisit;
            }
        });
        function ownOfferAllowed(m, ownOffer) {
            if (offersUnavailable || readOnly) return false;
            if (state.status !== "APPROVED" || params.get("offers") === "under-offer") return false;
            if (!listing || listing.status !== "PUBLISHED" || listing.underOffer) return false;
            if (!m.searchMatch || (answerOf(m.searchMatch) !== "ACCEPTED" && answerOf(m.searchMatch) !== "VISIT")) {
                return false;
            }
            if (!MANDATES[m.mandateId] || stateOf(m.mandateId).status !== "APPROVED") return false;
            return ownOfferReofferable(ownOffer);
        }
        function cardOfferOf(m) {
            return m.ownBuyer ? m.ownOffer : (m.offer || null);
        }
        var empty = $("[data-proposals-empty]", box);
        empty.hidden = matches.length > 0;
        // #738: an ended mandate's empty sentence is history-neutral — it makes no promise that the listing will
        // appear for matching searches; an active listing keeps the existing wording until a proposal is sent.
        empty.textContent = readOnly
            ? "Ce mandat s'est terminé sans proposition acceptée ou refusée."
            : "Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des correspondances des clients dont la recherche correspond.";
        var offersAlert = $("[data-proposals-offers-unavailable]", box);
        offersAlert.hidden = !offersUnavailable;
        if (offersUnavailable) {
            var reload = "mandate.html?id=" + encodeURIComponent(mandateId);
            if (params.get("listing")) reload += "&listing=" + encodeURIComponent(params.get("listing"));
            if (params.get("state") === "closed-offer-unavailable") reload += "&state=closed-offer-unavailable";
            $("[data-proposals-offers-reload]", offersAlert).href = reload;
        }
        $("[data-proposals-visits-unavailable]", box).hidden = !visitsUnavailable;

        // #738: no refused/expired filter and no outcomes line any more — every sent proposal is a card (or was
        // omitted above on an ended mandate).
        var shown = matches.slice().sort(function (a, b) {
            var groupA = proposalGroupOf(a, cardOfferOf(a));
            var groupB = proposalGroupOf(b, cardOfferOf(b));
            return PROPOSAL_GROUPS.indexOf(groupA) - PROPOSAL_GROUPS.indexOf(groupB) ||
                proposalGroupKey(a, groupA) - proposalGroupKey(b, groupB);
        });
        var list = $("[data-proposals-list]", box);
        var template = $("[data-proposals-template]", box);
        list.textContent = "";
        list.hidden = shown.length === 0;
        appendGrouped(list, shown, function (m) {
            return proposalGroupOf(m, cardOfferOf(m));
        }, PROPOSAL_GROUP_LABELS, function (m, index) {
            var item = template.content.firstElementChild.cloneNode(true);
            var offer = m.offer || null;
            var fallThrough = !!offer && offer.closeReason === "FALL_THROUGH";
            var answer = answerOf(m) || "NONE";
            var expired = m.status === "EXPIRED";
            var visit = answer === "VISIT" ? m.visit : null;
            var hosted = m.hostedVisit;
            var key = m.id || (visit && visit.id) || m.mandateId || "other-" + index;
            item.id = "proposal-" + key;
            var title = $(".assignment__type", item);
            var titleId = item.id + "-title";
            title.id = titleId;
            $("article", item).setAttribute("aria-labelledby", titleId);
            var row = $("[data-proposal-link]", item);
            if (m.otherAgent) {
                // Another agent's client: no link to a mandate the agent can't open. Only his received offer may name
                // him; without one he stays anonymous. #738: the same for every shown sent status.
                var plain = document.createElement("span");
                plain.setAttribute("data-proposal-client", "");
                plain.textContent = (offer && offer.buyerName) || "Client d'un autre agent";
                row.replaceWith(plain);
            } else {
                row.href = "mandate.html?id=" + encodeURIComponent(m.mandateId) + "#matches-title";
                $("[data-proposal-client]", item).textContent = m.client;
            }
            var tag = $("[data-proposal-tag]", item);
            if (visit || hosted) {
                // The visit block carries the state: no second tag on the header.
                tag.hidden = true;
            } else {
                tag.hidden = false;
                var t = expired ? PROPOSAL_TAGS.EXPIRED : (PROPOSAL_TAGS[answer] || PROPOSAL_TAGS.NONE);
                tag.textContent = t[0];
                tag.className = "status-tag status-tag--" + t[1];
            }
            // #738: a refused card reads "Refusé le <date>" from its answer date, else "Envoyé le <date>"; an expired
            // one keeps "Envoyé le <date>, sans réponse". The date never breaks inside itself at 390 px.
            var sentText = "Envoyé le " + tightDate(formatShortDate(m.sentAt));
            var summary;
            if (answer === "REJECTED") {
                summary = m.answeredAt ? "Refusé le " + tightDate(formatShortDate(m.answeredAt)) : sentText;
            } else if (expired) {
                summary = sentText + ", sans réponse";
            } else {
                summary = sentText;
                if (m.answeredAt && !visit && !hosted) {
                    summary += " · intéressé le " + tightDate(formatShortDate(m.answeredAt));
                }
            }
            $("[data-proposal-summary]", item).textContent = summary;
            // #596: only another agent's client may be named by his received offer; an own client's visit keeps the
            // card's own name (his offer's buyer is always him, but never assume it). #738: on an ended mandate the
            // visit stays readable (title link) without its countdown.
            fillVisit($("[data-proposal-visit]", item), visit,
                (m.otherAgent && offer && offer.buyerName) || (m.otherAgent ? "Client d'un autre agent" : m.client),
                m.agent, false, readOnly);
            fillHostedVisit($("[data-proposal-hosted-visit]", item), hosted);
            var scheduleBox = $("[data-proposal-schedule]", item);
            if (scheduleBox) {
                var scheduleMatch = proposalSearchMatch(m, listingId);
                var scheduleMatchAccepted = !!scheduleMatch &&
                    (answerOf(scheduleMatch) === "ACCEPTED" || answerOf(scheduleMatch) === "VISIT");
                var canSchedule = !readOnly && !visitsUnavailable && activeListingMandate && listingPublished &&
                    !m.otherAgent && !hosted && answer === "ACCEPTED" && !m.visit && scheduleMatchAccepted;
                scheduleBox.hidden = !canSchedule;
                if (canSchedule) {
                    var scheduleLink = $("[data-proposal-schedule-link]", scheduleBox);
                    scheduleLink.href = withBack("mandate/visit.html?id=" + encodeURIComponent(m.mandateId) +
                        "&match=" + encodeURIComponent(scheduleMatch.id), mandateBack("#" + item.id + "-title"));
                    scheduleLink.setAttribute("aria-label", "Planifier une visite — " + m.client +
                        " · annonce n° " + listingId);
                }
            }
            // #630 / #741: the client's newest received offer as a `.match-fragment`, the search card's layout. The
            // listing's agent never makes an offer, so the fragment renders only when the client has a received
            // offer — without one there is no fragment at all (never the empty « Aucune offre », no box, no CTA),
            // and a failed offers read already cleared the offer, leaving the warning instead. Row 1 the linked
            // number and B's badge, row 2 the compact price and the date; *Ouvrir et transmettre* once, only while
            // the offer waits for the listing's agent (À faire) on an active mandate — #738 keeps the offer box and
            // its link on an ended mandate too, without the CTA.
            var offerBox = $("[data-proposal-offer]", item);
            var offerHead = $("[data-match-offer-head]", offerBox);
            var offerFacts = $("[data-match-offer-facts]", offerBox);
            var offerNone = $("[data-match-offer-none]", offerBox);
            var send = $("[data-proposal-offer-cta]", offerBox);
            offerBox.hidden = true;
            offerBox.classList.remove("match-fragment--empty");
            offerHead.hidden = true;
            offerFacts.hidden = true;
            offerNone.hidden = true;
            send.hidden = true;
            send.textContent = "Ouvrir et transmettre";
            send.removeAttribute("data-proposal-offer-send");
            send.removeAttribute("data-match-offer-new");
            send.removeAttribute("aria-label");
            if (!offersUnavailable && m.ownBuyer) {
                var ownOffer = m.ownOffer;
                var ownReoffer = ownOfferAllowed(m, ownOffer);
                var ownLink = $("[data-match-offer-link]", offerBox);
                var newOfferHref = "offer/new.html?mandate=" + encodeURIComponent(m.mandateId) +
                    "&match=" + encodeURIComponent(m.searchMatch ? m.searchMatch.id : "") +
                    "&back=" + encodeURIComponent(mandateBack("#" + item.id + "-title"));
                if (ownOffer) {
                    var ownFallThrough = ownOffer.closeReason === "FALL_THROUGH";
                    var ownListingSide = ownOfferListingSide(ownOffer);
                    offerBox.hidden = false;
                    offerHead.hidden = false;
                    offerFacts.hidden = false;
                    ownLink.href = withBack("offer/show.html?id=" + encodeURIComponent(ownOffer.id) +
                        (ownFallThrough ? "&state=sans-suite" : ""),
                        mandateBack("#" + item.id + "-title"));
                    ownLink.textContent = "Offre n° " + offerNumber(ownOffer.id);
                    var ownTag = proposalOwnOfferTag(ownOffer);
                    var ownPill = $("[data-match-offer-tag]", offerBox);
                    ownPill.hidden = false;
                    ownPill.textContent = ownTag[0];
                    ownPill.className = "status-tag status-tag--" + ownTag[1];
                    $("[data-match-offer-price]", offerBox).textContent = offerAmount(ownOffer, true);
                    $("[data-match-offer-date]", offerBox).textContent = " · " + tightDate(matchOfferDateText(ownOffer));
                    if (ownListingSide) {
                        if (!readOnly) {
                            send.hidden = false;
                            send.setAttribute("data-proposal-offer-send", "");
                            send.textContent = "Ouvrir et transmettre";
                            send.href = ownLink.href;
                            send.setAttribute("aria-label", "Ouvrir et transmettre l'offre n° " +
                                offerNumber(ownOffer.id));
                        }
                    } else if (ownReoffer) {
                        send.hidden = false;
                        send.setAttribute("data-match-offer-new", "");
                        send.textContent = "Faire une offre";
                        send.href = newOfferHref;
                    }
                } else if (ownReoffer) {
                    offerBox.hidden = false;
                    offerBox.classList.add("match-fragment--empty");
                    offerNone.hidden = false;
                    send.hidden = false;
                    send.setAttribute("data-match-offer-new", "");
                    send.textContent = "Faire une offre";
                    send.href = newOfferHref;
                }
            } else if (!offersUnavailable && offer) {
                var offerLink = $("[data-match-offer-link]", offerBox);
                // #765: the received-offer page returns to this listing's Suivi des correspondances.
                offerBox.hidden = false;
                offerHead.hidden = false;
                offerFacts.hidden = false;
                offerLink.href = withBack("offer/show.html?id=" + encodeURIComponent(offer.id) +
                    (fallThrough ? "&state=sans-suite" : ""),
                    mandateBack("#proposals-title"));
                offerLink.textContent = "Offre n° " + offerNumber(offer.id);
                // #519 / #596: the ended offer reads Sans suite (neutral on the listing side) and its declaration date.
                var offerTagText = fallThrough ? offerTag(offer, { a: false, b: true }) : receivedOfferTag(offer.status);
                var offerPill = $("[data-match-offer-tag]", offerBox);
                offerPill.hidden = false;
                offerPill.textContent = offerTagText[0];
                offerPill.className = "status-tag status-tag--" + offerTagText[1];
                $("[data-match-offer-price]", offerBox).textContent = offerAmount(offer, true);
                $("[data-match-offer-date]", offerBox).textContent = " · " + (fallThrough
                    ? "sans suite le " + tightDate(formatShortDate(offer.closedAt))
                    : tightDate(matchOfferDateText(offer)));
                send.hidden = readOnly || offer.status !== "WITH_AGENT";
                if (!send.hidden) {
                    send.hidden = false;
                    send.href = offerLink.href;
                    send.setAttribute("data-proposal-offer-send", "");
                    send.textContent = "Ouvrir et transmettre";
                    send.setAttribute("aria-label", "Ouvrir et transmettre l'offre n° " + offerNumber(offer.id));
                }
            }
            // #427: another agent's client only — the listing mandate's own share and estimate, in a highlighted
            // block under the title, above the visit info; an own-client proposal card shows nothing.
            var ownCoBrokerage = $("[data-proposal-co-brokerage]", item);
            if (ownCoBrokerage) {
                var ownInfo = m.otherAgent && m.agent ? coBrokerageOf(mandateId) : null;
                fillCoBrokerageHighlight(ownCoBrokerage, ownInfo, "Votre co-courtage");
            }
            // Another agent's client: their agent sits in the standard footer, at the bottom of the card, for every
            // shown sent status (#738).
            var agentCard = $("[data-agent-card]", item);
            agentCard.hidden = !(m.otherAgent && m.agent);
            if (m.otherAgent && m.agent) {
                fillAgentCard(agentCard, m.agent,
                    "mandate.html?id=" + encodeURIComponent(mandateId) + "#proposals-title");
            }
            return item;
        }, "matches__group-title");
    }

    // PROTOTYPE: a published listing's audience, by mandate id — the page views of its public page
    // (GET /v1/listings/views?listing-ids=) and the visits of the property (GET /v1/visits?listing-id=). 203 is the
    // prototype's published listing (?listing=published); any other starts empty, like a listing just published.
    var LISTING_ACTIVITY = {
        203: { views: 128, visits: 3 }
    };

    // #737: the listing stats read model (GET /v1/listings/stats?listing-ids=) for an ended listing mandate's
    // samples, whatever the listing's status: the clients it interested, its visits and the offers it received
    // (ListingStats: interested, upcomingVisits + completedVisits, offers). 4025 is 314's rented listing (the deal
    // closed on offer 8007), 4026 is 316's cancelled listing (#35 / listing #14: one interested client, no visit,
    // no received offer); #738's 319 / listing 14 keeps its three accepted clients and its one offer to follow.
    var LISTING_STATS_SAMPLES = {
        "501": { views: 128, interested: 6, visits: 3, offers: 2 },
        "4025": { interested: 1, visits: 1, offers: 1 },
        "4026": { interested: 1, visits: 0, offers: 0 },
        "14": { interested: 3, visits: 0, offers: 1 }
    };

    // #737: the listing of a CLOSED or CANCELLED listing mandate sample. Production reads the mandate's listing
    // whatever its status (no longer only PUBLISHED): 314's deal took its listing 4025 off the market (RENTED);
    // 316's landlord cancelled its listing 4026; #738's 319 has its cancelled listing 14.
    // ?listing=none hides it (an ended mandate with no listing).
    var ENDED_LISTING_SAMPLES = {
        "314": { id: "4025", mandateId: "314", status: "RENTED" },
        "316": { id: "4026", mandateId: "316", status: "CANCELLED" },
        "319": { id: "14", mandateId: "319", status: "CANCELLED" }
    };

    // A listing's line: "128 vues · 2 intéressés · 3 visites · 2 offres" — one stats read model for the mandate
    // page, the home card and the listing page (#737): the interested are its ACCEPTED matches (the clients it
    // interested, with or without a visit), the visits are all those of the property, and the offers are the ones
    // it received; an ended listing mandate's sample reads LISTING_STATS_SAMPLES. #659: the count reads
    // "N intéressé(s)" on every page — this one, Mes mandats and the listing page — like the search's line, through
    // interestedLabel; #643's mandate-page "2 intéressées" and the "personnes" noun are gone. #645: a zero count is
    // left out; "" when all are (the caller hides the line). #737: a failed stats read (?stats=unavailable) leaves
    // the line out.
    function statsSummary(mandateId, listingId) {
        if (statsUnavailable()) return "";
        var listing = cardListingOf(mandateId);
        var id = listingId != null ? listingId : (listing ? listing.id : null);
        var fixture = id != null ? LISTING_STATS_SAMPLES[String(id)] : null;
        var activity = LISTING_ACTIVITY[String(mandateId)] || { views: 0, visits: 0 };
        var interested;
        var offers;
        if (fixture) {
            activity = { views: fixture.views || 0, visits: fixture.visits };
            interested = fixture.interested;
            offers = fixture.offers;
        } else {
            interested = listingProposalsOf(mandateId).filter(function (m) {
                return m.answer === "ACCEPTED";
            }).length;
            // #486: the offers to follow, as the Offres section lists them (open and accepted, never a rejected,
            // expired or withdrawn one), left out at 0 (#645).
            offers = id != null ? offersOfListing(id).filter(offerShownInSection).length : 0;
        }
        var mock = activityMock();
        if (mock) {
            activity = { views: mock.views, visits: mock.visits };
            interested = mock.interested;
            offers = mock.offers;
        }
        // #645: a zero count is left out; "" when all are (the caller hides the line).
        return activityLine([
            activity.views ? activity.views.toLocaleString("fr-FR") + (activity.views > 1 ? " vues" : " vue") : null,
            interested ? interestedLabel(interested) : null,
            activity.visits ? plural(activity.visits, "visite", "visites") : null,
            offers ? plural(offers, "offre", "offres") : null
        ]);
    }

    // PROTOTYPE: ?listing=published shows 203 with a published listing, without going through listing.html. A sale's
    // seller sample (301) gets the same shortcut with a numbered listing, 601, so that the closing flow can record the
    // deal on it and take it off the market as SOLD.
    var SIMULATED_SALE_LISTING = { mandateId: "301", id: "601", publishedAt: -5 };

    function simulatedPublishedSaleListing(mandateId) {
        if (String(mandateId) !== SIMULATED_SALE_LISTING.mandateId) return null;
        return { id: SIMULATED_SALE_LISTING.id, mandateId: SIMULATED_SALE_LISTING.mandateId,
            status: "PUBLISHED", publishedAt: Date.now() + SIMULATED_SALE_LISTING.publishedAt * DAY_MS };
    }

    function cardListingOf(mandateId) {
        var listingParam = new URLSearchParams(window.location.search).get("listing");
        // #737: ?listing=none hides the listing (an ended listing mandate with no listing: no line).
        if (listingParam === "none") return null;
        var listing = listingOf(mandateId);
        if (listing) return listing;
        // #737: a CLOSED or CANCELLED listing mandate's sample keeps its listing whatever its status.
        var ended = ENDED_LISTING_SAMPLES[String(mandateId)];
        if (ended) return Object.assign({}, ended);
        // #632: ?listing=draft shows 203 with a draft listing (no photo yet), like ?listing=published below.
        if (listingParam === "draft" && String(mandateId) === "203") {
            return { id: "501", mandateId: "203", status: "DRAFT", photos: [] };
        }
        if (listingParam !== "published") return null;
        if (String(mandateId) === "203") {
            return { id: "501", mandateId: "203", status: "PUBLISHED", publishedAt: Date.now() - 5 * DAY_MS };
        }
        return simulatedPublishedSaleListing(mandateId);
    }

    // The simulated listing, written to the session when the closing records the deal on it: its sections were checked
    // before its publication, so listing.html?id=601 then says it's sold.
    function simulatedSaleListingSaved(mandateId) {
        if (!simulatedPublishedSaleListing(mandateId)) return null;
        var listing = listingOf(mandateId) || createListing(mandateId, SIMULATED_SALE_LISTING.id);
        listing.status = "PUBLISHED";
        listing.publishedAt = Date.now() + SIMULATED_SALE_LISTING.publishedAt * DAY_MS;
        LISTING_SECTIONS.forEach(function (section) {
            listing.checked[section.key] = listing.publishedAt;
        });
        listing.photos = [1, 2, 3, 4, 5].map(function (n) {
            return { id: n, src: "assets/images/listing-" + n + ".jpg", status: "VERIFIED" };
        });
        saveListing(listing);
        return listing;
    }

    function initMandates() {
        var list = $("[data-mandates]");
        if (!list) return null;
        var empty = $("[data-mandates-empty]");
        var template = $("[data-mandate-template]");
        var more = $("[data-mandate-more]");
        var moreList = $("[data-mandate-more-list]");
        var moreLabel = $("[data-mandate-more-label]");
        // #732: the read-only Terminés group and the active read's warning.
        var endedGroup = $("[data-mandate-group=\"ended\"]");
        var endedList = endedGroup ? $("[data-mandate-ended-list]", endedGroup) : null;
        var endedTemplate = $("[data-mandate-ended-template]");
        var unavailableAlert = $("[data-mandates-unavailable]");
        // PROTOTYPE: ?mandates=empty (no mandate at all), ended-only (no active one), ended-empty (none ended within
        // the window), ended-unavailable (the ended read failed: Terminés is left out, no banner), unavailable (the
        // active read failed: the warning, Terminés still shown).
        var mandatesState = new URLSearchParams(window.location.search).get("mandates");
        var activeUnavailable = mandatesState === "unavailable";

        function cards() {
            return $all("[data-mandate-card]", list).concat($all("[data-mandate-card]", moreList));
        }

        function endedCount() {
            return endedList && !endedGroup.hidden ? $all("[data-mandate-card]", endedList).length : 0;
        }

        // The empty state only when there is neither an active nor an ended card (and the active read succeeded).
        function syncEmpty() {
            var none = cards().length === 0;
            list.hidden = none;
            empty.hidden = !none || endedCount() > 0 || activeUnavailable;
        }

        // The triage order: what the agent must act on first (Assigné), then what waits for the client's signature,
        // then the active mandates, then those parked under offer; newest first within each group.
        var RANK = { ASSIGNED: 0, PENDING_APPROVAL: 1, APPROVED: 2, UNDER_OFFER: 3 };

        function rankOf(id) {
            var rank = RANK[stateOf(id).status];
            return rank === undefined ? 99 : rank;
        }

        // Five cards, the rest folded behind "Voir les N autres mandats".
        function layout() {
            var items = cards();
            items.sort(function (a, b) {
                var ida = a.getAttribute("data-mandate-id");
                var idb = b.getAttribute("data-mandate-id");
                var rank = rankOf(ida) - rankOf(idb);
                if (rank) return rank;
                return (MANDATES[idb].createdAt || 0) - (MANDATES[ida].createdAt || 0);
            });
            items.forEach(function (item, i) {
                (i < MANDATE_PAGE_SIZE ? list : moreList).appendChild(item);
            });
            var folded = Math.max(0, items.length - MANDATE_PAGE_SIZE);
            more.hidden = folded === 0;
            moreLabel.textContent = folded === 1
                ? "Voir l'autre mandat" : "Voir les " + folded + " autres mandats";
            syncEmpty();
        }

        // Title and facts too: the search may have been edited since the page was written.
        function render(item, id) {
            var state = stateOf(id);
            var name = clientNameOf(id);
            $("[data-mandate-link]", item).textContent = name || titleOf(id);
            var kind = $("[data-mandate-kind-label]", item);
            if (kind) {
                kind.textContent = name ? titleOf(id) : "";
                kind.hidden = !name;
            }
            setKindIcon($("[data-mandate-kind]", item), id);
            setDealTag($("[data-deal-tag]", item), id);
            var facts = $(".assignment__facts", item);
            facts.textContent = "";
            criteriaOf(id).slice(0, 3).forEach(function (row, i) {
                var div = document.createElement("div");
                var dt = document.createElement("dt");
                var dd = document.createElement("dd");
                dt.textContent = row[0];
                // The card names the neighbourhoods only; the city is the agent's.
                dd.textContent = i === 0 ? row[1].split(" — ")[0] : row[1];
                div.appendChild(dt);
                div.appendChild(dd);
                facts.appendChild(div);
            });
            setStatusTag($("[data-status-tag]", item), state.status);
            // A client's static card has no listing line: only 203 (here) and 102 (the template) are landlords'
            var listingLine = $("[data-listing-line]", item);
            if (listingLine) {
                var listing = cardListingOf(id);
                listingLine.hidden = !canList(id);
                if (canList(id)) fillListingLine(listingLine, id, listing, false);
                // Published: its activity (views, interested clients, visits, offers) — the same stats read model
                // as the mandate page (#737).
                var stats = $("[data-listing-stats]", item);
                var statsText = statsSummary(id, listing && listing.id);
                stats.hidden = !canList(id) || !listing || listing.status !== "PUBLISHED" || !statsText;
                $("[data-listing-stats-text]", stats).textContent = statsText;
            }
            // A signed search: its pool, the client's interest, its visits and its offers, linking to Suivi des
            // correspondances — the same stats read model as the mandate page (#737). A search parked under offer
            // keeps no activity line (MatchRules.matched is APPROVED only, #550).
            var searchStatsBox = $("[data-search-stats]", item);
            if (searchStatsBox) {
                var search = hasMatches(id) && state.status !== "UNDER_OFFER";
                var summary = search ? searchStatsOf(id) : null;
                // #645: nothing to count, no line.
                searchStatsBox.hidden = !search || !summary.label;
                if (search && summary.label) {
                    $("[data-search-stats-link]", searchStatsBox).textContent = summary.label;
                    $("[data-search-stats-link]", searchStatsBox).href =
                        "mandate.html?id=" + encodeURIComponent(id) + "#matches-title";
                }
            }
        }

        function card(id) {
            var item = template.content.firstElementChild.cloneNode(true);
            var titleId = "mandate-" + id + "-title";
            item.setAttribute("data-mandate-id", id);
            $("article", item).setAttribute("aria-labelledby", titleId);
            $("h3", item).id = titleId;
            $("[data-mandate-link]", item).href = "mandate.html?id=" + id;
            return item;
        }

        // An accepted offer: placed by the same status-then-date order as the existing cards.
        function add(id) {
            if ($all('[data-mandate-id="' + id + '"]', list).length ||
                $all('[data-mandate-id="' + id + '"]', moreList).length) return;
            var item = card(id);
            render(item, id);
            list.appendChild(item);
            layout();
        }

        // #732: CLOSED and CANCELLED mandates whose closedAt is on or after now − HOME_ENDED_DAYS, newest closed
        // first (to the minute, then by id). Each card is the Mes mandats card, read-only: its neutral tag, the close
        // date in the tenant's date format, no listing line, no activity line, no control.
        function renderEnded() {
            if (!endedGroup) return;
            var now = Date.now();
            var from = now - HOME_ENDED_DAYS * DAY_MS;
            var failed = mandatesState === "ended-unavailable";
            var ids = (failed || mandatesState === "ended-empty" || mandatesState === "empty") ? []
                : Object.keys(MANDATES).filter(function (id) {
                    if (!ownsMandate(id)) return false;
                    var state = stateOf(id);
                    return ENDED_STATUSES.indexOf(state.status) !== -1 && state.closedAt != null &&
                        state.closedAt >= from;
                });
            var closedAt = {};
            ids.forEach(function (id) {
                closedAt[id] = Math.floor(stateOf(id).closedAt / 60000);
            });
            ids.sort(function (a, b) {
                return (closedAt[b] - closedAt[a]) || (Number(a) - Number(b));
            });
            endedList.textContent = "";
            ids.forEach(function (id) {
                endedList.appendChild(endedCard(id));
            });
            endedGroup.hidden = ids.length === 0;
        }

        function endedCard(id) {
            var item = endedTemplate.content.firstElementChild.cloneNode(true);
            var state = stateOf(id);
            var titleId = "mandate-" + id + "-title";
            var name = clientNameOf(id);
            var words = ENDED_TAGS[state.status];
            item.setAttribute("data-mandate-id", id);
            $("article", item).setAttribute("aria-labelledby", titleId);
            $("h4", item).id = titleId;
            var link = $("[data-mandate-link]", item);
            link.href = "mandate.html?id=" + encodeURIComponent(id);
            link.textContent = name || titleOf(id);
            var kind = $("[data-mandate-kind-label]", item);
            kind.textContent = name ? titleOf(id) : "";
            kind.hidden = !name;
            setKindIcon($("[data-mandate-kind]", item), id);
            setDealTag($("[data-deal-tag]", item), id);
            var tag = $("[data-status-tag]", item);
            tag.className = "status-tag status-tag--neutral";
            tag.textContent = words[0];
            var facts = $(".assignment__facts", item);
            criteriaOf(id).slice(0, 3).forEach(function (row, i) {
                var div = document.createElement("div");
                var dt = document.createElement("dt");
                var dd = document.createElement("dd");
                dt.textContent = row[0];
                dd.textContent = i === 0 ? row[1].split(" — ")[0] : row[1];
                div.appendChild(dt);
                div.appendChild(dd);
                facts.appendChild(div);
            });
            $("[data-mandate-closed-on]", item).textContent = words[1] + tightDate(formatShortDate(state.closedAt));
            return item;
        }

        if (unavailableAlert) unavailableAlert.hidden = !activeUnavailable;

        if (mandatesState === "empty" || mandatesState === "ended-only" || activeUnavailable) {
            $all("[data-mandate-card]", list).forEach(function (item) {
                item.remove();
            });
        } else if (new URLSearchParams(window.location.search).get("mandates") === "under-offer") {
            // PROTOTYPE: ?mandates=under-offer parks the search and listing samples (204, 203) under offer.
            ["203", "204"].forEach(function (id) {
                var state = stateOf(id);
                state.status = "UNDER_OFFER";
                saveState(id, state);
            });
        } else {
            acceptedMandates().forEach(add);
        }

        $all("[data-mandate-card]", list).concat($all("[data-mandate-card]", moreList)).forEach(function (item) {
            var id = item.getAttribute("data-mandate-id");
            if (ACTIVE_STATUSES.indexOf(stateOf(id).status) === -1) item.remove();
            else render(item, id);
        });
        renderEnded();
        layout();
        return { add: add };
    }

    // ContactPeriodType, as "à appeler …" ends.
    var CONTACT_PERIOD_PHRASES = { Matin: "le matin", "Après-midi": "l'après-midi", "Soirée": "le soir" };

    // "+237699123456" → "+237 6 99 12 34 56" (Cameroon numbers; others are shown as they are).
    function displayPhone(e164) {
        var m = /^\+237(\d)(\d{2})(\d{2})(\d{2})(\d{2})$/.exec(e164);
        return m ? "+237 " + m.slice(1).join(" ") : e164;
    }

    // The standard co-broker footer (the prototype of fragments/agent-card.html): photo or initials on the left, the
    // hyperlinked name, WhatsApp on the right. Without a readable agent, the generic person icon and "un autre agent",
    // unlinked and without WhatsApp. [back] is where the profile link returns; [agent] may carry only a name.
    function fillAgentCard(box, agent, back) {
        if (!box) return;
        box.hidden = false;
        var photo = $("[data-agent-photo]", box);
        var initials = $("[data-agent-initials]", box);
        var generic = $("[data-agent-generic]", box);
        var nameLink = $("[data-agent-link]", box);
        var fallback = $("[data-agent-fallback]", box);
        var whatsapp = $("[data-agent-whatsapp]", box);
        var fullName = agent
            ? ([agent.firstName, agent.lastName].filter(Boolean).join(" ") || agent.name || "").trim()
            : "";
        var initialsText = fullName.split(/\s+/).filter(Boolean).map(function (part) {
            return part.charAt(0);
        }).join("").slice(0, 2).toUpperCase();

        nameLink.hidden = !fullName;
        fallback.hidden = !!fullName;
        if (fullName) {
            $("[data-agent-name]", box).textContent = fullName;
            nameLink.href = "agent.html?id=" + encodeURIComponent(agent.id) + "&back=" + encodeURIComponent(back);
        }
        photo.hidden = !(agent && agent.photoUrl);
        if (agent && agent.photoUrl) photo.src = agent.photoUrl;
        initials.hidden = !fullName || !!(agent && agent.photoUrl);
        initials.textContent = initialsText;
        generic.hidden = !!fullName || !!(agent && agent.photoUrl);

        var number = agent && agent.whatsappNumber;
        whatsapp.hidden = !number;
        if (number) whatsapp.href = "https://wa.me/" + number.replace(/\D/g, "");
    }

    // The status wizard: Assigné > En approbation > Actif > Fermé.
    var MANDATE_STEPS = ["ASSIGNED", "PENDING_APPROVAL", "APPROVED", "CLOSED"];

    function initMandate() {
        var params = new URLSearchParams(window.location.search);
        var id = params.get("id");
        // #520: the closed mandate samples of the approved mandate-search.html / mandate-listing.html. closed /
        // closed-sale name the offer that closed the mandate, closed-legacy is a close before offers existed and
        // closed-offer-unavailable a failed offer read on a closed mandate. The state only fills a sample: ?id= still
        // picks the mandate (314 the listing, 301 the sale listing).
        var CLOSED_SAMPLES = {
            "closed": { id: "313" },
            "closed-sale": { id: "304", finalPrice: 240000000, dealOfferId: "8020", buyerApprovedAt: -6,
                ownerApprovedAt: -1, closedAt: -1 },
            "closed-legacy": { id: "315" },
            "closed-offer-unavailable": { id: "313", offerUnavailable: true }
        };
        var closedSample = CLOSED_SAMPLES[params.get("state")];
        if (!id && closedSample) id = closedSample.id;
        // #519: the fall-through sample. Both mandates are active again (nothing is closed): ?state=fall-through
        // opens the search (204), ?id=203 reads the listing. The ended offer is a display copy, never saved, so
        // the ordinary threads are unchanged.
        var fallThrough = params.get("state") === "fall-through";
        if (fallThrough && !id) id = "204";
        // Production's redirect after an accepted offer lands here with the "accepted" flash: the mandate is the
        // agent's, so the page's own access check must see it that way (a cold URL included).
        if (params.get("outcome") === "accepted") acceptOffer(id);
        // PROTOTYPE: ?documents=none shows a land purchase that requires no document ("Aucun document exigé", no note).
        var noDocuments = params.get("documents") === "none";
        if (!ownsMandate(id)) {
            $("[data-mandate-locked]").hidden = false;
            return;
        }
        // #756: the visit page's confirmation lands here with its outcome flash (prototype: ?visitConfirmed=<visitId>).
        // Resolved before render() so the visit's card in Suivi des correspondances reads it confirmed; a cold review
        // URL seeds the confirmation when the visit is still requested.
        var confirmedVisitId = params.get("visitConfirmed");
        var confirmedVisit = confirmedVisitId && window.NpcVisits
            ? window.NpcVisits.confirmed(confirmedVisitId, id) : null;
        // #466: a send redirects here with its outcome. sent / resent put the sample PENDING_APPROVAL with a fresh
        // deadline, as the send would have, before anything renders (a cold URL replays that state too).
        var sendOutcome = params.get("outcome");
        if (sendOutcome === "sent" || sendOutcome === "resent") {
            var sentState = stateOf(id);
            sentState.status = "PENDING_APPROVAL";
            sentState.requestedAt = Date.now();
            saveState(id, sentState);
        }
        var mandate = MANDATES[id];
        var p = partyWords(mandate);
        var c = contactOf(id);
        // #519: the accepted offer ended without a deal. A display copy of the deal sample 8002 (both sides,
        // search 204 and listing 203), its accepted terms kept and its end recorded; never saved.
        var fallThroughOffer = null;
        if (fallThrough) {
            var today = Date.now();
            fallThroughOffer = initialOfferRecord(OFFERS["8002"]);
            fallThroughOffer.id = "8002";
            fallThroughOffer.status = "OWNER_APPROVED";
            fallThroughOffer.createdAt = today - 12 * DAY_MS;
            fallThroughOffer.submittedAt = today - 11 * DAY_MS;
            fallThroughOffer.decidedAt = today - 10 * DAY_MS;
            fallThroughOffer.buyerApprovedAt = fallThroughOffer.decidedAt;
            fallThroughOffer.forwardedAt = today - 9 * DAY_MS;
            fallThroughOffer.transmittedAt = fallThroughOffer.forwardedAt;
            fallThroughOffer.ownerApprovedAt = today - 2 * DAY_MS;
            fallThroughOffer.answeredAt = fallThroughOffer.ownerApprovedAt;
            fallThroughOffer.answeredBy = "OWNER";
            fallThroughOffer.closedAt = today - DAY_MS;
            fallThroughOffer.closeReason = "FALL_THROUGH";
            fallThroughOffer.fallThroughReason = "FINANCING_DECLINED";
            fallThroughOffer.fallThroughComment = "La banque a refusé le prêt le 19 décembre.";
        }
        document.title = titleOf(id) + " — Ndopify Partner Central";
        $("[data-mandate-title]").textContent = titleOf(id);
        setKindIcon($("[data-mandate-kind]"), id);
        setDealTag($("[data-deal-tag]"), id);
        applyDealWording(isSale(id));
        $all("[data-edit-link]").forEach(function (a) {
            a.href = "mandate/edit.html?id=" + encodeURIComponent(id);
        });
        $("[data-mandate-number]").textContent = id;
        $("[data-contact-title]").textContent = p.The;
        $("[data-search-title]").textContent = p.Search;
        $all("[data-party-label]").forEach(function (el) {
            el.textContent = p.the;
        });
        $all("[data-party-label-cap]").forEach(function (el) {
            el.textContent = p.The;
        });
        $all("[data-party-of]").forEach(function (el) {
            el.textContent = p.of;
        });
        $all("[data-search-label]").forEach(function (el) {
            el.textContent = p.search;
        });
        $all("[data-party-email]").forEach(function (el) {
            el.textContent = c.email;
        });
        $all("[data-signature-ttl]").forEach(function (el) {
            el.textContent = SIGNATURE_TTL_DAYS;
        });
        // The unboxed contact: role, name and best time to call, then the number (tel:) with its WhatsApp button, then
        // the e-mail. "Modifier" corrects it until the mandate is closed.
        var name = contactName(c);
        $("[data-contact-role]").textContent = isSale(id)
            ? (mandate.party === "bailleur" ? "Vendeur" : "Acheteur")
            : (mandate.party === "bailleur" ? "Bailleur" : "Client");
        $('[data-contact="name"]').textContent = name;
        // Hide the whole "· à appeler" phrase, not just its value.
        $("[data-contact-period]").hidden = !c.period;
        $('[data-contact="period"]').textContent = CONTACT_PERIOD_PHRASES[c.period] || c.period || "";
        $(".contact-card__phone").hidden = !c.whatsapp;
        if (c.whatsapp) {
            var tel = $('[data-contact="phone"]');
            tel.href = "tel:" + c.whatsapp;
            tel.setAttribute("aria-label", "Appeler " + name + " au " + displayPhone(c.whatsapp));
            $("[data-contact-number]", tel).textContent = displayPhone(c.whatsapp);
            $('[data-contact="whatsapp"]').href = "https://wa.me/" + c.whatsapp.replace(/\D/g, "");
            $('[data-contact="whatsapp"]').setAttribute("aria-label", "Écrire à " + name + " sur WhatsApp");
        }
        // The e-mail is optional: hide its row rather than leaving an empty mailto: link and an orphan icon.
        $("[data-contact-email-line]").hidden = !c.email;
        var mail = $('[data-contact="email"]');
        mail.href = c.email ? "mailto:" + c.email : "";
        mail.textContent = c.email || "";
        mail.setAttribute("aria-label", c.email ? "Adresse e-mail : " + c.email : "");
        // #448: the mandate's nationality (not the customer's), and the "Expat" profile badge when it isn't the
        // tenant's country; "Non renseignée", no badge, for a mandate created before.
        var nationality = fieldsOf(id).nationality;
        $('[data-contact="nationality"]').textContent = nationalityLabel(nationality);
        $("[data-contact-expat]").hidden = !isExpat(nationality);
        // The nationality is corrected through "Modifier le mandat" (mandate/edit.html), not from the card.

        function criterion(list, row) {
            var item = document.createElement("div");
            item.className = "review__item";
            var dt = document.createElement("dt");
            dt.className = "review__term";
            dt.textContent = row[0];
            var dd = document.createElement("dd");
            dd.className = "review__value review__multiline";
            dd.textContent = row[1];
            item.appendChild(dt);
            item.appendChild(dd);
            list.appendChild(item);
        }

        // Visible: sector, amount, date, the type with its rooms ("Maison, 3 chambres"), then the client's comments.
        // Folded: everything else. A land purchase's "Documents exigés" also stays visible (with the note at the end
        // of the visible list, #256): what filters the matches must reach an agent who never opens the folded list.
        var rows = criteriaOf(id, noDocuments);
        var byTerm = {};
        rows.forEach(function (row) {
            byTerm[row[0]] = row[1];
        });
        var rooms = byTerm["Chambres"];
        var key = rows.slice(0, 3).concat([["Type de bien", byTerm["Type de propriété"] +
            (rooms ? ", " + rooms + (rooms === "1" ? " chambre" : " chambres") : "")]]);
        // v2 (#274): a building's two counts stay among the visible criteria — they qualify the property as much as
        // its type, and the agent reads them before any other.
        ["Étages", "Unités"].forEach(function (term) {
            if (byTerm[term]) key.push([term, byTerm[term]]);
        });
        // #445: a rental's lease term stays visible too, next to its rent: it is the base of the commission.
        if (byTerm["Durée du bail"]) key.splice(3, 0, ["Durée du bail", byTerm["Durée du bail"]]);
        if (byTerm["Autres précisions"]) key.push(["Autres précisions", byTerm["Autres précisions"]]);
        if (byTerm["Documents exigés"]) key.push(["Documents exigés", byTerm["Documents exigés"]]);
        var rest = rows.slice(3).filter(function (row) {
            return ["Type de propriété", "Chambres", "Étages", "Unités", "Autres précisions",
                "Documents exigés", "Durée du bail"].indexOf(row[0]) === -1;
        });
        key.forEach(function (row) {
            criterion($("[data-mandate-key-criteria]"), row);
        });
        rest.forEach(function (row) {
            criterion($("[data-mandate-criteria]"), row);
        });
        // The note explains the filter, never a refused listing: a land purchase requiring at least one document only
        // (a rental, a non-land sale or a seller's mandate has none). ?documents=none requires none, so no note.
        var documentsNote = $("[data-mandate-documents-note]");
        documentsNote.hidden = noDocuments || !isSale(id) || MANDATES[id].party === "bailleur" ||
            fieldsOf(id).propertyType !== "LAND" || (fieldsOf(id).titleDocuments || []).length === 0;
        var more = $("[data-mandate-more]");
        var moreLabel = $("[data-mandate-more-label]");
        more.hidden = rest.length === 0;
        function syncMore() {
            moreLabel.textContent = more.open ? "Masquer les critères" : "Voir tous les critères (" + rest.length + ")";
        }
        more.addEventListener("toggle", syncMore);
        syncMore();

        var flash = $("[data-mandate-flash]");

        // The outcome flash the server renders: success unless the outcome says otherwise (#466). A warning keeps
        // role="status" (it happened, nothing failed); an error takes role="alert". The icon follows the tone, and
        // the sentence already says what happened, so colour is never the only cue.
        function showFlash(text, tone) {
            tone = tone || "success";
            flash.className = "alert alert--" + tone;
            flash.setAttribute("role", tone === "error" ? "alert" : "status");
            $all("[data-mandate-flash-icon]", flash).forEach(function (icon) {
                icon.hidden = icon.getAttribute("data-mandate-flash-icon") !== tone;
            });
            $("[data-mandate-flash-text]").textContent = text;
            flash.hidden = false;
            flash.focus();
        }

        function fill(selector, text) {
            $all(selector).forEach(function (el) {
                el.textContent = text;
            });
        }

        // #632, #737: the search's activity line under the steps — the signed search's stats read model, the same
        // figures as the home card, a stayed match and its ended offer included. APPROVED only (MatchRules.matched):
        // a search parked under offer (?offers=under-offer), or any other status, renders none; all-zero stats
        // render no line; a failed stats read (?stats=unavailable) leaves the line out and the rest intact.
        function renderMandateStats(state) {
            var line = $("[data-mandate-search-stats]");
            var search = MANDATES[id].party !== "bailleur" && state.status === "APPROVED" &&
                params.get("matches") !== "empty";
            var stats = search ? searchStatsOf(id) : null;
            line.hidden = !search || !stats.label;
            if (!line.hidden) $("[data-mandate-search-stats-text]", line).textContent = stats.label;
        }

        // The contract's terms (#257, #424), the section above the Documents one: always shown. Before the contract on
        // an ASSIGNED mandate, the duration and commission the send page would pre-fill, with the note that they can
        // be adjusted before sending; an ended mandate without a contract says it was never sent. Then the contract's
        // own values, and the signing dates once signed. The visit fee (#835) is a mandate condition, its own section.
        function renderTerms(state) {
            var section = $("[data-terms-section]");
            var contract = contractOf(id);
            section.hidden = false;
            $("[data-page-edit]").hidden = state.status !== "ASSIGNED" && state.status !== "PENDING_APPROVAL";
            $all("[data-terms-actions]", section).forEach(function (row) {
                row.hidden = row.getAttribute("data-terms-actions") !== state.status;
            });
            var dl = $("dl.review", section);
            var emptyEl = $("[data-terms-empty]", section);
            var defaultHint = $("[data-terms-default-hint]", section);
            var preview = !contract && state.status === "ASSIGNED";
            dl.hidden = !(contract || preview);
            emptyEl.hidden = contract || preview;
            defaultHint.hidden = !preview;
            if (!contract && !preview) return;
            if (!contract) {
                $("[data-terms-duration]").textContent = CONTRACT_MONTHS + " mois";
                $("[data-terms-commission]").textContent = commissionLabel(id, defaultCommissionRate(id));
                var note = commissionHint(id);
                var noteEl = $("[data-terms-commission-hint]");
                noteEl.hidden = note == null;
                if (note) $("[data-terms-commission-hint-text]", noteEl).textContent = note;
                $("[data-terms-signed]").hidden = true;
                $("[data-terms-valid]").hidden = true;
                $("[data-terms-requested]").hidden = true;
                $("[data-terms-deadline]").hidden = true;
                return;
            }
            $("[data-terms-duration]").textContent = contract.durationMonths + " mois";
            var commissionText;
            var commissionNote;
            if (state.status === "CLOSED") {
                var recorded = recordedCommissionOf(id);
                if (recorded) {
                    commissionText = formatRate(recorded.rate) + " %\u00A0—\u00A0" + formatMoney(recorded.amount);
                    commissionNote = isSale(id)
                        ? "Calculée sur le prix de vente final."
                        : "Calculée sur " + recorded.leaseTerm + "\u00A0mois du loyer convenu.";
                } else {
                    commissionText = formatRate(contract.commissionRate) + " % " +
                        (isSale(id) ? "du prix de vente" : "du loyer total sur la durée du bail\u00A0signé");
                    commissionNote = null;
                }
            } else {
                commissionText = commissionLabel(id, contract.commissionRate);
                commissionNote = commissionHint(id);
            }
            $("[data-terms-commission]").textContent = commissionText;
            var commissionHintEl = $("[data-terms-commission-hint]");
            commissionHintEl.hidden = commissionNote == null;
            if (commissionNote) $("[data-terms-commission-hint-text]", commissionHintEl).textContent = commissionNote;
            // #632: while pending approval, the send date and the signature deadline join the terms; the
            // deadline reads "(dépassé)" once passed, as the removed panel said it.
            var pendingApproval = state.status === "PENDING_APPROVAL" && !!state.requestedAt;
            $("[data-terms-requested]").hidden = !pendingApproval;
            $("[data-terms-deadline]").hidden = !pendingApproval;
            if (pendingApproval) {
                $("[data-requested-at]").textContent = formatDate(state.requestedAt);
                var deadlineDate = signatureDeadline(state);
                $("[data-signature-deadline]").textContent =
                    formatDate(deadlineDate) + (deadlineDate < Date.now() ? " (dépassé)" : "");
            }
            var signed = !!state.approvedAt;
            $("[data-terms-signed]").hidden = !signed;
            $("[data-terms-valid]").hidden = !signed;
            if (signed) {
                $("[data-terms-signed-at]").textContent = formatDate(state.approvedAt);
                $("[data-terms-valid-until]").textContent =
                    formatDate(addMonths(state.approvedAt, contract.durationMonths));
            }
        }

        // #427: the mandate's co-brokerage share, with the server's estimate when it can be computed. Shown on every
        // status; the Modifier link only while the mandate is active (ASSIGNED, PENDING_APPROVAL, APPROVED). The
        // amount is omitted, with the base, whenever a figure is missing: the row then reads the share alone.
        //
        // #440: a LISTING mandate whose listing is published freezes the share (the server answers 409
        // MANDATE_CO_BROKERAGE_LOCKED): no Modifier. An unpublished listing and a CLOSED / CANCELLED mandate keep
        // today's render.
        //
        // #525: the section belongs to a LISTING mandate only. The co-brokerage offer agents see comes from a
        // listing's mandate, so a SEARCH mandate's share has no effect and its page renders no section (and no
        // Modifier link) at all.
        // #835: the mandate's per-visit fee, a mandate condition in its own section: its compact amount, or "Aucun
        // frais de visite" for 0; "Modifier" only while the mandate is active and, for a LISTING mandate, its listing
        // is not published (the server's 409 MANDATE_VISIT_FEE_LOCKED). A SEARCH mandate never locks.
        function visitFeeOf(id) {
            var saved = mandateStates()[id];
            var fee = saved && saved.visitFee != null ? saved.visitFee
                : MANDATES[id] && MANDATES[id].visitFee != null ? MANDATES[id].visitFee : 0;
            var n = Number(fee);
            return isFinite(n) && n > 0 ? Math.round(n) : 0;
        }

        function renderVisitFee(state) {
            var section = $("[data-visit-fee]");
            if (!section) return;
            var fee = visitFeeOf(id);
            $("[data-visit-fee-value]", section).textContent = fee > 0
                ? formatAmount(fee) + "\u00A0FCFA" : "Aucun frais de visite";
            var edit = $("[data-visit-fee-edit]", section);
            if (!edit) return;
            var listing = cardListingOf(id);
            var published = MANDATES[id].party === "bailleur" && !!listing &&
                listing.status === "PUBLISHED" && !!listing.publishedAt;
            edit.hidden = ACTIVE_STATUSES.indexOf(state.status) === -1 || published;
            edit.href = "mandate/visit-fee.html?id=" + encodeURIComponent(id);
            edit.setAttribute("aria-label", "Modifier les frais de visite du mandat n° " + id);
        }

        function coBrokerageFrozen(state) {
            if (MANDATES[id].party !== "bailleur") return false;
            if (ACTIVE_STATUSES.indexOf(state.status) === -1) return false;
            var listing = cardListingOf(id);
            return !!listing && listing.status === "PUBLISHED" && !!listing.publishedAt;
        }

        function renderCoBrokerage(state) {
            var section = $("[data-co-brokerage]");
            if (!section) return;
            // #525: absent on a SEARCH mandate, unchanged on a LISTING one (the static markup is 301's render).
            if (MANDATES[id].party !== "bailleur") {
                section.hidden = true;
                return;
            }
            section.hidden = false;
            var info;
            if (state.status === "CLOSED") {
                var recorded = recordedCommissionOf(id);
                var recordedShare = recorded && recorded.coBrokerageShare != null ? recorded.coBrokerageShare : null;
                info = {
                    share: coBrokerageShareOf(id),
                    amount: recordedShare,
                    base: recordedShare != null ? recorded.base : null
                };
            } else {
                info = coBrokerageOf(id);
            }
            var frozen = coBrokerageFrozen(state);
            var edit = $("[data-co-brokerage-edit]", section);
            edit.hidden = frozen || ACTIVE_STATUSES.indexOf(state.status) === -1;
            edit.href = "mandate/co-brokerage.html?id=" + encodeURIComponent(id);
            $("[data-co-brokerage-share]", section).textContent = info.share + "\u00A0%";
            var amount = $("[data-co-brokerage-amount]", section);
            var base = $("[data-co-brokerage-base]", section);
            amount.hidden = info.amount == null;
            base.hidden = info.amount == null;
            if (info.amount != null) {
                $("[data-co-brokerage-amount-value]", section).textContent = formatMoney(info.amount);
                $("[data-co-brokerage-base-value]", section).textContent = formatMoney(info.base);
            }
        }

        // #514: the server generates an offer's number (OFF-<year>-<sequence>); the prototype's fixtures carry a
        // numeric id, so the walk shows that shape until the page reads the server's number.
        function formatOfferNumber(id) {
            var n = parseInt(id, 10);
            return "OFF-" + new Date().getFullYear() + "-" + ("000000" + (isNaN(n) ? 0 : n)).slice(-6);
        }

        // #514: the offer of an accepted match, in a grey box like the visit detail: its linked number ("Offre n°
        // OFF-2026-000042", AC-3 asks for the linked number, not a hidden one) and its status badge, or "Aucune offre"
        // on an approved search that can still take one (fillMatchOffer hides the whole fragment when neither an
        // offer nor a new-offer action applies). "Faire une offre" (a secondary button, shown by fillMatchOffer when
        // the match can take one) sits at the right of that line, inside the box. The price is on the card's facts
        // line and the offer page. No "Voir l'offre" button and no history: the mandate's Offres section lists every
        // offer.
        function fillOfferLink(link, offer) {
            // #765: the offer page returns to this search's Suivi des correspondances.
            link.href = withBack("offer/show.html?id=" + encodeURIComponent(offer.id),
                mandateBack("#matches-title"));
            link.textContent = "Offre n\u00B0 " + formatOfferNumber(offer.id);
        }

        // The card's badge: PENDING_OWNER reads the party (le bailleur / le vendeur), short enough for the one line;
        // the offer page keeps "Chez le propriétaire".
        function matchOfferTag(offer) {
            if (offer.status === "PENDING_OWNER") {
                return ["Chez " + (offer.listingType === "SALE" ? "le vendeur" : "le bailleur"), "info"];
            }
            // #519/#629: the fell-through offer keeps its accepted terms; the deal is over (Annulée, error).
            if (offer.closeReason === "FALL_THROUGH") return ["Annulée", "error"];
            return offerTag(offer, { a: true, b: !!offer.selfB });
        }

        // #557: the card line's offer and its relevant date are the module's, shared with the listing's client cards.
        // #630: the fragments render only when the client is interested (production's match.status ACCEPTED —
        // answerOf's ACCEPTED, a visit asked included); a sent, unanswered match shows neither.
        function fillMatchOffer(item, match) {
            var box = $("[data-match-offer]", item);
            if (!box) return;
            var answer = answerOf(match);
            if (answer !== "ACCEPTED" && answer !== "VISIT") {
                box.hidden = true;
                return;
            }
            // #557: ?offers=unavailable leaves the cards without their offer lines (never "Aucune offre").
            if (params.get("offers") === "unavailable") {
                box.hidden = true;
                return;
            }
            var open = openOfferOfMatch(match.id);
            var history = offersOfMatch(match.id).filter(function (offer) {
                return !offerIsOpen(offer);
            });
            var head = $("[data-match-offer-head]", item);
            var facts = $("[data-match-offer-facts]", item);
            var link = $("[data-match-offer-link]", item);
            var tag = $("[data-match-offer-tag]", item);
            var none = $("[data-match-offer-none]", item);
            var again = $("[data-match-offer-new]", item);
            var dateEl = $("[data-match-offer-date]", item);
            again.href = "offer/new.html?mandate=" + encodeURIComponent(id) + "&match=" + encodeURIComponent(match.id);
            // #557: under offer, no card offers a new one (production's `matched` is APPROVED only). ?offers=under-offer
            // is the prototype's review state and is never saved, so read the switch here too.
            var underOffer = stateOf(id).status === "UNDER_OFFER" || params.get("offers") === "under-offer";
            // #731: a stayed card shows its ended offer line; the existing CTA returns only for a refused or expired
            // offer (withdrawn and closed-by-acceptance keep none), as the user asked at prototype review.
            var stayed = isStayedMatch(match);
            // #519: the fall-through's ended offer takes the box; the match can take a new offer again.
            var fellThrough = !!fallThroughOffer && String(match.id) === String(fallThroughOffer.matchId);
            var shown = fellThrough ? fallThroughOffer
                : stayed ? stayedOfferOfMatch(match) : open || history[0] || null;
            if (shown) {
                box.hidden = false;
                fillOfferLink(link, shown);
                // #557: the offer's compact price, then its relevant date, before the badge.
                $("[data-match-offer-price]", item).textContent = offerAmount(shown, true);
                dateEl.hidden = false;
                // A date never breaks inside itself ("2026" alone on a line), as the other cards' dates.
                dateEl.textContent = " · " + tightDate(matchOfferDateText(shown));
                if (fellThrough) link.href += "&state=sans-suite";
                var shownTag = matchOfferTag(shown);
                tag.hidden = false;
                tag.textContent = shownTag[0];
                tag.className = "status-tag status-tag--" + shownTag[1];
                // #630: the filled `.match-fragment` — head and facts shown, the empty state hidden.
                box.classList.remove("match-fragment--empty");
                head.hidden = false;
                facts.hidden = false;
                none.hidden = true;
                // #731 review: on a stayed card the existing CTA returns for a refused (buyer or owner) or expired
                // (buyer- or owner-stage) newest offer; withdrawn and closed-by-acceptance keep none. Its destination
                // is the existing new-offer page, which locks a no-longer-published listing ("Ce bien n'est plus
                // publié") — no new flow nor offer lifecycle change.
                var stayedReofferable = ["BUYER_REFUSED", "REJECTED_BY_BUYER", "OWNER_REFUSED", "REJECTED",
                    "EXPIRED"].indexOf(shown.status) !== -1;
                again.hidden = underOffer || (stayed ? !stayedReofferable : (!!open && !fellThrough));
            } else {
                // #741: without an offer the fragment renders only when a new offer can be made — an approved
                // search with no open offer. Under offer, or a stayed card, no action applies: no offer fragment at
                // all (no empty « Aucune offre », no box), as on the listing side. Otherwise the empty « Aucune
                // offre » fragment, same breakpoint as a filled one.
                var canOffer = !stayed && !underOffer;
                again.hidden = !canOffer;
                if (!canOffer) {
                    box.hidden = true;
                    box.classList.remove("match-fragment--empty");
                    head.hidden = true;
                    facts.hidden = true;
                    tag.hidden = true;
                    none.hidden = true;
                    dateEl.hidden = true;
                    return;
                }
                box.hidden = false;
                box.classList.add("match-fragment--empty");
                head.hidden = true;
                facts.hidden = true;
                tag.hidden = true;
                none.hidden = false;
            }
            if (!shown) dateEl.hidden = true;
        }

        // #486 / #487: a received offer row's date, as production's ReceivedOfferViews.dateLine words it for B — the
        // listing side reads the buyer's approval while the offer waits to be sent, the owner's deadline while he
        // answers, and each other status's step; the closed mandate's slim list keeps it (#596).
        function offerDateText(offer, listingSide) {
            // The listing side keeps the two actionable dates of #487's received list: when the buyer approved, and
            // the owner's deadline. Every other row reads the date of its last step, without repeating the badge.
            if (listingSide && offer.status === "SUBMITTED") {
                return "accord de l'acheteur le " + tightDate(formatShortDate(offer.buyerApprovedAt));
            }
            if (listingSide && offer.status === "PENDING_OWNER") {
                // #518: the owner's answer is awaited until his deadline, a date only (an older record has none).
                return offer.ownerDeadline
                    ? "réponse attendue avant le " + tightDate(formatShortDate(offer.ownerDeadline))
                    : "transmise au propriétaire le " + tightDate(formatShortDate(offer.forwardedAt)) +
                        " · réponse attendue";
            }
            // #515: the buyer's side of a sent offer, each row its step's date; a deadline is a date only.
            if (offer.status === "AWAITING_BUYER") {
                return "Envoyée le " + tightDate(formatShortDate(offer.sentAt)) + " · à signer avant le " +
                    tightDate(formatShortDate(offer.deadline));
            }
            if (offer.status === "BUYER_SIGNED") return "Signée le " + tightDate(formatShortDate(offer.decidedAt));
            if (offer.status === "BUYER_REFUSED") return "Refusée le " + tightDate(formatShortDate(offer.decidedAt));
            // #518: the owner let the deadline pass (the buyer-stage expiry below has no owner deadline).
            // The listing thread reads it lower-case, as the approved mandate-listing row does.
            if (offer.status === "EXPIRED" && offer.ownerDeadline) {
                return (listingSide ? "délai dépassé le " : "Délai dépassé le ") +
                    tightDate(formatShortDate(offer.ownerDeadline));
            }
            if (offer.status === "EXPIRED" && offer.deadline) {
                return "Non signée avant le " + tightDate(formatShortDate(offer.deadline));
            }
            if (offer.status === "WITHDRAWN" && offer.sentAt) {
                return "Retirée le " + tightDate(formatShortDate(offer.withdrawnAt));
            }
            if (offer.status === "DRAFT") {
                return "Créée le " + tightDate(formatShortDate(offer.createdAt)) + " · à finir ou à supprimer";
            }
            // #516: the handoff, the owner's answer and a competing closure, each with its reason and no deadline.
            if (offer.status === "WITH_AGENT") {
                return listingSide
                    ? "accord de l'acheteur le " + tightDate(formatShortDate(offer.decidedAt))
                    : "Envoyée à l'agent du bien le " + tightDate(formatShortDate(offer.forwardedAt));
            }
            if (offer.status === "WITH_OWNER") {
                return "Transmise au propriétaire le " +
                    tightDate(formatShortDate(offer.transmittedAt || offer.forwardedAt)) +
                    " · réponse attendue";
            }
            if (offer.status === "OWNER_APPROVED") {
                return (listingSide ? "accord du propriétaire le " : "Accord du propriétaire le ") +
                    tightDate(formatShortDate(offer.ownerApprovedAt));
            }
            if (offer.status === "OWNER_REFUSED") {
                var reason = OFFER_REJECTION_REASONS[offer.rejectionReason] || OFFER_REJECTION_REASONS.OTHER;
                return (offer.answeredBy === "OWNER_AGENT" ? "refus relayé le " : "refus déclaré le ") +
                    tightDate(formatShortDate(offer.answeredAt)) + " · " + reason;
            }
            if (offer.status === "CLOSED_BY_ACCEPTANCE") {
                return (offer.closeReason === "BUYER_ACCEPTED_OTHER_OFFER"
                    ? "Votre client a accepté une autre offre" : "fermée par l'acceptation de l'offre n°\u00A0" +
                        offerNumber(offer.acceptedOfferId)) + " · fermée le " +
                    tightDate(formatShortDate(offer.closedAt));
            }
            return "le " + tightDate(formatShortDate(offerLastAt(offer)));
        }

        // #516: the accepted offer of the mandate's under-offer sample; the first of its own received/offered thread.
        function acceptedOfferOfMandate() {
            var listingSide = MANDATES[id].party === "bailleur";
            var listing = listingSide && canList(id) ? cardListingOf(id) : null;
            var list = listingSide ? (listing ? offersOfListing(listing.id) : []) : offersOfSearch(id);
            return list[0] || null;
        }

        // #520: a failed offer read of a closed mandate says so in its own Offre section instead of an empty or
        // broken list; #924 drops the closed alert's own offer line and leaves the main Offer out.
        function renderClosedOffer(state) {
            var unavailableBox = $("[data-closed-offer-unavailable]");
            var unavailable = !!(closedSample && closedSample.offerUnavailable);
            if (unavailableBox) unavailableBox.hidden = !unavailable;
            if (unavailable) {
                var reload = $("[data-offer-unavailable-reload]");
                if (reload) {
                    reload.href = "mandate.html?id=" + encodeURIComponent(id) +
                        "&state=closed-offer-unavailable";
                }
            }
        }

        // #924: the mandate's main Offer above the contact card — the accepted Offer while under offer, the deal
        // Offer when a closed mandate closed on one — as the shared .match__offer.match-fragment line: linked number,
        // badge, compact price, date, no CTA. A listing mandate links the received-offer page, a search mandate the
        // Offer page; under offer the origin is the Suivi des correspondances, a closed deal the mandate page. A
        // legacy close, an unreadable deal Offer or a missing accepted Offer shows no line.
        function renderMainOffer(state, underOffer, acceptedOffer) {
            var box = $("[data-main-offer]");
            if (!box) return;
            var listingSide = MANDATES[id].party === "bailleur";
            var linkHref = "";
            var tagText = "";
            var dateText = "";
            var offer = null;
            if (underOffer) {
                if (!acceptedOffer || params.get("accepted") === "none") {
                    box.hidden = true;
                    return;
                }
                offer = JSON.parse(JSON.stringify(acceptedOffer));
                offer.status = "OWNER_APPROVED";
                offer.ownerApprovedAt = state.ownerApprovedAt || acceptedOffer.ownerApprovedAt || acceptedOffer.answeredAt;
                delete offer.closedAt;
                delete offer.closeReason;
                linkHref = withBack("offer/show.html?id=" + encodeURIComponent(acceptedOffer.id) +
                    "&state=" + (listingSide ? "approved" : "accepted"),
                    mandateBack(listingSide ? "#proposals-title" : "#matches-title"));
                tagText = "Acceptée";
                dateText = matchOfferDateText(offer);
            } else if (state.status === "CLOSED" && state.dealOfferId &&
                !(closedSample && closedSample.offerUnavailable)) {
                var deal = offerRecord(String(state.dealOfferId));
                if (!deal) {
                    box.hidden = true;
                    return;
                }
                offer = deal;
                var closedState = isSale(id) ? "closed-sale" : "closed";
                linkHref = withBack("offer/show.html?id=" + encodeURIComponent(state.dealOfferId) +
                    "&state=" + closedState, mandateBack(""));
                tagText = "Clôturée";
                dateText = "clôturée le " + formatShortDate(state.closedAt);
            } else {
                box.hidden = true;
                return;
            }
            box.hidden = false;
            var link = $("[data-main-offer-link]", box);
            link.href = linkHref;
            link.textContent = "Offre n\u00B0 " + offerNumber(offer.id);
            var pill = $("[data-main-offer-tag]", box);
            pill.hidden = false;
            pill.textContent = tagText;
            pill.className = "status-tag status-tag--success";
            $("[data-main-offer-price]", box).textContent = offerAmount(offer, true);
            var dateEl = $("[data-main-offer-date]", box);
            dateEl.hidden = false;
            dateEl.textContent = " · " + tightDate(dateText);
        }

        function render() {
            var state = stateOf(id);
            // #520: the closed samples fill the fixture: a deal at the offer's price, with both approval dates.
            if (closedSample) {
                state.status = "CLOSED";
                if (closedSample.finalPrice) state.finalPrice = closedSample.finalPrice;
                if (closedSample.dealOfferId) state.dealOfferId = closedSample.dealOfferId;
                ["buyerApprovedAt", "ownerApprovedAt", "closedAt"].forEach(function (key) {
                    if (closedSample[key]) state[key] = Date.now() + closedSample[key] * DAY_MS;
                });
                if (params.get("state") === "closed-sale") {
                    if (MANDATES[id].party === "bailleur") {
                        state.closedListingId = state.closedListingId || "601";
                    }
                    if (id === "304") state.closedByMandate = "301";
                    if (id === "301") {
                        state.closedClientName = state.closedClientName || "Patrice Owona";
                        state.closedClientMandate = "304";
                    }
                }
                saveState(id, state);
            }
            // #516: ?offers=under-offer is the approved "Sous offre" state, on a search or a listing mandate. The
            // accepted offer is the mandate's own first received offer; nothing is saved.
            var underOffer = params.get("offers") === "under-offer";
            var acceptedOffer = underOffer ? acceptedOfferOfMandate() : null;
            if (underOffer) {
                state.status = "UNDER_OFFER";
                state.dealOfferId = acceptedOffer ? acceptedOffer.id : null;
                state.ownerApprovedAt = Date.now() - DAY_MS;
            }
            var closed = state.status === "CLOSED" || state.status === "CANCELLED";
            var current = closed ? MANDATE_STEPS.length - 1
                : state.status === "UNDER_OFFER" ? MANDATE_STEPS.indexOf("APPROVED")
                    : MANDATE_STEPS.indexOf(state.status);
            var dates = [state.acceptedAt, state.requestedAt, state.approvedAt, state.closedAt];
            var approvalIndex = MANDATE_STEPS.indexOf("APPROVED");
            var acceptedSuffix = $("[data-mandate-accepted-suffix]");
            var accepted = $("[data-mandate-accepted]");
            if (acceptedSuffix) acceptedSuffix.hidden = !state.acceptedAt;
            if (accepted) accepted.textContent = state.acceptedAt ? formatDate(state.acceptedAt) : "";
            setStatusTag($("[data-status-tag]"), state.status);
            // #520: a closed mandate's tag carries its close date, as the approved prototype reads it.
            if (state.status === "CLOSED") {
                $("[data-status-tag]").textContent = "Clôturé le " + formatDate(state.closedAt);
            }
            $all("[data-step]").forEach(function (li, i) {
                var skipped = !!state.chatOnboarded && i < approvalIndex;
                // A mandate closed without a lease may skip steps (ex: cancelled before its approval): never done.
                var done = !skipped && (closed ? i === current || !!dates[i] : i < current);
                li.setAttribute("data-state", skipped ? "skipped" : done ? "done" : i === current ? "current" : "todo");
                $(".tracker__mark", li).innerHTML = skipped ? SKIPPED_MARK : done ? DONE_MARK : "";
                if (i === current) li.setAttribute("aria-current", "step");
                else li.removeAttribute("aria-current");
                $("[data-step-date]", li).textContent = !skipped && i <= current && dates[i] ? formatDate(dates[i]) : "";
                if (state.status === "CANCELLED" && i === MANDATE_STEPS.length - 1) {
                    li.classList.add("mandate-steps__step--cancelled");
                } else {
                    li.classList.remove("mandate-steps__step--cancelled");
                }
            });
            var label = state.status === "CANCELLED" ? "Annulé"
                : state.status === "CLOSED" ? "Clôturé" : STATUS_TAGS[state.status][0];
            $('[data-step="CLOSED"] .mandate-steps__label').textContent = state.status === "CANCELLED" ? "Annulé" : "Clôturé";
            var date = dates[current];
            $("[data-step-summary]").textContent = "Étape " + (current + 1) + " sur " + MANDATE_STEPS.length + " · " +
                label + (date ? ", le " + tightDate(formatDate(date)) : "");

            // #632: only the CLOSED / CANCELLED alerts remain; the per-status panels are gone.
            $all("[data-panel]").forEach(function (panel) {
                panel.hidden = panel.getAttribute("data-panel") !== state.status;
            });
            // #924: the mandate's main Offer above the contact card, in the slot the Sous offre alert held.
            renderMainOffer(state, underOffer, acceptedOffer);
            if (state.requestedAt) {
                var deadline = signatureDeadline(state);
                fill("[data-requested-at]", formatDate(state.requestedAt));
                fill("[data-signature-deadline]", formatDate(deadline) + (deadline < Date.now() ? " (dépassé)" : ""));
            }
            if (closed) {
                fill("[data-closed-at]", tightDate(formatDate(state.closedAt)));
            }
            if (state.status === "CLOSED") {
                renderClosedOffer(state);
            }
            if (state.status === "CANCELLED") {
                fill("[data-cancellation-label]", CANCELLATION_LABELS[state.cancellationCode]);
                var reason = $("[data-cancellation-reason]");
                reason.textContent = state.cancellationReason || "";
                reason.hidden = !state.cancellationReason;
            }

            renderListing(state);
            renderMatches();
            renderMandateStats(state);
            renderTerms(state);
            renderCoBrokerage(state);
            renderVisitFee(state);

            $("[data-close]").hidden = closed;
        }

        // #632, #721: a signed listing mandate's *L'annonce* section: the creation control and one empty sentence
        // before a listing exists, then the Listing card (DESIGN.md › Listing card), the whole card one link.
        var listingSection = $("[data-listing-section]");
        var listingCreateForm = $("[data-listing-create-form]", listingSection);
        var listingCreate = $("[data-listing-create]", listingSection);

        // The shipped listing title without its "Annonce · " prefix, from the mandate's fields when the sample
        // listing carries none (the simulated published listing of ?listing=published).
        function listingSummaryTitle(mandateId) {
            var f = fieldsOf(mandateId);
            var type = PROPERTY_TYPE_SHORT[f.propertyType] || PROPERTY_TYPE_LABELS[f.propertyType] || "Bien";
            return type + ", " + (f.neighbourhoods[0] || f.city);
        }

        var LISTING_FACT_SAMPLES = {
            all: { rooms: 3, bathrooms: 2, area: 120 },
            some: { rooms: 2, area: 85 },
            none: {},
            wrap: { rooms: 12, bathrooms: 10, area: 1250 }
        };
        var factList = $("[data-listing-facts]");
        var factIcons = {};
        $all("li", factList).forEach(function (li, index) {
            factIcons[["bed", "bath", "area"][index]] = $(".icon", li).cloneNode(true);
        });

        // #721: the card's badge, with ListingRules' wording and tones: every status but *Publiée* (null: no badge);
        // a closed listing (rented, sold, expired, cancelled) is *Fermée*, neutral.
        var CARD_CLOSED_STATUSES = ["RENTED", "SOLD", "EXPIRED", "CANCELLED"];

        function listingCardTag(listing, underOffer) {
            if (CARD_CLOSED_STATUSES.indexOf(listing.status) !== -1) return ["Fermée", "neutral"];
            var key = listingTag({ status: listing.status, rejection: listing.rejection, underOffer: underOffer });
            return key === "PUBLISHED" ? null : LISTING_TAGS[key];
        }

        // PROTOTYPE: ?listing= on mandate 203 picks the card's sample (see mandate.html's L'annonce comment).
        var LISTING_CARD_SAMPLES = {
            draft: { status: "DRAFT", photos: [] },
            rejected: { status: "DRAFT", rejection: true, photos: [] },
            sent: { status: "PENDING" },
            verified: { status: "VERIFIED" },
            underoffer: { status: "PUBLISHED", underOffer: true },
            closed: { status: "RENTED" },
            unavailable: { unavailable: true }
        };

        function listingCardOf(mandateId) {
            var param = new URLSearchParams(window.location.search).get("listing");
            var sample = String(mandateId) === "203" ? LISTING_CARD_SAMPLES[param] : null;
            if (sample) {
                var card = { id: "501", mandateId: "203", photos: [{ src: "assets/images/listing-photo-1.svg" }] };
                Object.keys(sample).forEach(function (key) {
                    card[key] = sample[key];
                });
                return card;
            }
            var listing = cardListingOf(mandateId);
            if (listing && !listing.photos) {
                // The simulated published listings carry no photos: the prototype's stand-in hero.
                listing.photos = [{ src: isSale(mandateId) ? "assets/images/listing-photo-3.svg"
                    : "assets/images/listing-photo-1.svg" }];
            }
            return listing;
        }

        // #632, #737: the listing's activity line under the steps. A LISTING mandate shows it while its listing is
        // PUBLISHED (APPROVED, UNDER_OFFER — ?listing=underoffer included, published too), and since #737 on a
        // CLOSED or CANCELLED mandate too, whatever the listing's status (CANCELLED, RENTED, SOLD, PUBLISHED), as
        // long as the mandate has a listing. No listing, a not-yet-published listing on an active mandate, or a
        // failed/empty stats read renders no line. The line adds no section, proposal, image, action nor link.
        function listingStatsText(state) {
            if (statsUnavailable() || MANDATES[id].party !== "bailleur") return "";
            var active = state.status === "APPROVED" || state.status === "UNDER_OFFER";
            var ended = state.status === "CLOSED" || state.status === "CANCELLED";
            if (!active && !ended) return "";
            // An active mandate keeps the listing card's own samples (?listing=draft|…|underoffer|closed|…); an
            // ended one reads the mandate's listing whatever its status (its sample fixture, or the session's).
            var listing = active ? listingCardOf(id) : cardListingOf(id);
            if (!listing || (active && listing.status !== "PUBLISHED")) return "";
            return statsSummary(id, listing.id);
        }

        function renderListing(state) {
            var show = canList(id);
            // #632: *L'annonce* stays a signed active listing mandate's (APPROVED, UNDER_OFFER); an ended mandate
            // gains no card, image, ownership or action.
            listingSection.hidden = !show;
            var listing = show ? listingCardOf(id) : null;
            var published = !!listing && listing.status === "PUBLISHED";
            // #737: the listing's activity line sits directly under the steps; see listingStatsText for its gates.
            var statsLine = $("[data-listing-stats]");
            var statsText = listingStatsText(state);
            statsLine.hidden = !statsText;
            $("[data-listing-stats-text]", statsLine).textContent = statsText;

            // #738: a LISTING mandate approved at least once keeps its *Suivi des correspondances* whatever its
            // later status and its listing's status, whenever it has a listing. An ended mandate (CLOSED, CANCELLED)
            // renders it read-only, with no *L'annonce* card; without a listing or cancelled before approval it is
            // left out. (#737 passes the rendered state in; use it rather than re-reading the fixture.)
            var hasListing = show ? !!listing
                : state.approvedAt != null && !!(listingOf(id) || state.closedListingId);
            renderListingProposals($("[data-listing-proposals]"), id, hasListing, fallThroughOffer, listing);
            if (!show) return;
            var action = $("[data-listing-action]", listingSection);
            var empty = $("[data-listing-empty]", listingSection);
            var card = $("[data-listing-card]", listingSection);
            card.hidden = !listing;
            empty.hidden = !!listing;
            listingCreateForm.hidden = !!listing;
            // #721: the head's one button, on a draft only; the card is the link to the listing otherwise.
            action.hidden = !listing || listing.status !== "DRAFT";
            if (!listing) return;
            var url = "listing.html?id=" + encodeURIComponent(listing.id);
            action.href = url;
            $("[data-listing-link]", card).href = url;
            $("[data-listing-number]", card).textContent = ", annonce n° " + listing.id;

            // The hero: the listing's first photo, else the placeholder — "Photo indisponible" when the images (or
            // the listing itself) could not be read, "Aucune photo" when it has none.
            var heroImg = $("[data-listing-hero]", card);
            var heroPlaceholder = $("[data-listing-hero-placeholder]", card);
            var imagesUnavailable = listing.unavailable ||
                new URLSearchParams(window.location.search).get("images") === "unavailable";
            var photo = !imagesUnavailable && listing.photos && listing.photos.length ? listing.photos[0] : null;
            heroImg.hidden = !photo;
            heroPlaceholder.hidden = !!photo;
            if (photo) {
                heroImg.src = photo.src;
                heroImg.alt = "";
            }
            $("[data-listing-hero-placeholder-text]", heroPlaceholder).textContent =
                imagesUnavailable ? "Photo indisponible" : "Aucune photo";

            // #721: one title rule for every status, a draft included: short type, then the neighbourhood else the
            // city. A listing that cannot be loaded reads "Annonce", and nothing else renders.
            $("[data-listing-title]", card).textContent = listing.unavailable ? "Annonce"
                : listing.fields ? listingTitle(listing) : listingSummaryTitle(id);
            var aside = $("[data-listing-aside]", card);
            if (listing.unavailable) {
                factList.hidden = true;
                aside.hidden = true;
                return;
            }
            aside.hidden = false;
            renderListingFacts(factList, listing);

            // The price, short (TenantFormatter.compactMoney): " / mois" on a rental only.
            var sale = isSale(id);
            var price = Number((listing.fields && listing.fields.price) || fieldsOf(id).price) || 0;
            $("[data-listing-price]", card).hidden = !price;
            $("[data-listing-amount]", card).textContent = formatMoney(price);
            $("[data-listing-period]", card).hidden = sale;
            // *Meublé* only when furnished, never *Non meublé*, never on a sale. PROTOTYPE: &furnished=1.
            var furniture = (listing.fields || fieldsOf(id)).furnitureType;
            var furnished = !sale && (furniture === "FULLY_FURNISHED" ||
                new URLSearchParams(window.location.search).get("furnished") === "1");
            $("[data-listing-furnished]", card).hidden = !furnished;

            var underOffer = !!listing.underOffer || stateOf(id).status === "UNDER_OFFER";
            var tag = listingCardTag(listing, underOffer);
            var tagEl = $("[data-listing-status-tag]", card);
            tagEl.hidden = !tag;
            if (tag) {
                tagEl.textContent = tag[0];
                tagEl.className = "status-tag status-tag--" + tag[1];
            }
        }

        // #643, #721: the card's facts — rooms, bathrooms, area (furnishing is the card's own *Meublé* line; no
        // parking). Only stated facts; none stated renders no list. PROTOTYPE: ?facts= picks the sample — all
        // (default), some, none, wrap (long values, to see the line break between facts); without it a saved listing
        // reads its own fields.
        function renderListingFacts(list, listing) {
            var sample = new URLSearchParams(window.location.search).get("facts");
            var f = sample ? LISTING_FACT_SAMPLES[sample] : null;
            if (!f) f = listing.fields || (String(id) === "203" ? LISTING_FACT_SAMPLES.all : fieldsOf(id));
            var items = [];
            var rooms = Number(f.rooms) || 0;
            var bathrooms = Number(f.bathrooms) || 0;
            var area = Number(f.area) || 0;
            if (rooms > 0) items.push(["bed", rooms + (rooms > 1 ? " chambres" : " chambre")]);
            if (bathrooms > 0) items.push(["bath", bathrooms + (bathrooms > 1 ? " salles de bains" : " salle de bains")]);
            if (area > 0) items.push(["area", String(area).replace(/\B(?=(\d{3})+(?!\d))/g, " ") + " m²"]);
            list.textContent = "";
            items.forEach(function (item) {
                var li = document.createElement("li");
                var strong = document.createElement("strong");
                strong.textContent = item[1];
                li.appendChild(factIcons[item[0]].cloneNode(true));
                li.appendChild(strong);
                list.appendChild(li);
            });
            list.hidden = !items.length;
        }

        // PROTOTYPE: simulates POST /v1/listings { mandateId }, then opens the listing.
        listingCreateForm.addEventListener("submit", function (event) {
            event.preventDefault();
            if (!isActive(listingCreate)) return;
            setActive(listingCreate, false);
            listingCreate.textContent = "Création…";
            window.setTimeout(function () {
                var listing = listingOf(id) || createListing(id);
                window.location.href = "listing.html?id=" + encodeURIComponent(listing.id);
            }, 500);
        });

        /* Suivi des correspondances (#557): each match is sent to the client or set aside (Écarter); no Retenir, no group send. */
        var matchBox = $("[data-matches-section]");
        var matchList = $("[data-match-list]", matchBox);
        var matchTemplate = $("[data-match-template]");
        var matchFlash = $("[data-match-flash]", matchBox);
        // One pending visit is the page's primary: the routine sends step back while it waits.
        var pendingVisitCount = 0;

        function showMatchFlash(text) {
            $("[data-match-flash-text]", matchFlash).textContent = text;
            matchFlash.hidden = false;
        }

        function setMatch(matchId, state) {
            saveMatchState(id, matchId, state);
            renderMatches();
        }

        function fact(list, term, value, className) {
            var div = document.createElement("div");
            var dt = document.createElement("dt");
            var dd = document.createElement("dd");
            if (className) dd.className = className;
            dt.className = "visually-hidden";
            dt.textContent = term;
            dd.textContent = value;
            div.appendChild(dt);
            div.appendChild(dd);
            list.appendChild(div);
        }

        function matchItem(match) {
            var item = matchTemplate.content.firstElementChild.cloneNode(true);
            var titleId = "match-" + match.id + "-title";
            item.id = "match-" + match.id;
            item.setAttribute("data-match-id", match.id);
            $("article", item).setAttribute("aria-labelledby", titleId);
            // #731: a stayed card (listing off the market, newest offer ended within the grace window) is read-only.
            // A readable closed listing keeps its identity and link; an unreadable listing (another agent's
            // cancelled) keeps the fallback identity "Annonce n° <id>", plain text, without a dead link, facts or fit.
            var stayed = isStayedMatch(match);
            var unreadable = stayed && (params.get("matches") === "partial" || !!match.listingUnreadable);
            if (stayed) item.setAttribute("data-match-stayed", "");
            if (unreadable) item.setAttribute("data-listing-unreadable", "");
            var listingLink = $("[data-match-link]", item);
            if (unreadable) {
                var plainTitle = document.createElement("span");
                plainTitle.id = titleId;
                plainTitle.setAttribute("data-match-title", "");
                plainTitle.textContent = "Annonce n\u00B0 " + match.listingId;
                listingLink.replaceWith(plainTitle);
            } else {
                var title = $("[data-match-title]", item);
                title.id = titleId;
                title.textContent = matchTitle(match);
                $("[data-match-ref]", item).textContent = match.listingId;
                // #754: a co-brokerage match card carries ?match= (production's MatchViews listingUrl), so the
                // read-only listing page returns to the search's *Suivi des correspondances*.
                listingLink.href = "listing.html?id=" + encodeURIComponent(match.listingId) +
                    (match.coBrokerage ? "&match=" + encodeURIComponent(match.id) : "");
            }
            var tag = $("[data-match-tag]", item);
            var answer = answerOf(match);
            if (answer === "VISIT") {
                // The visit block carries the state: no second tag on the header.
                tag.hidden = true;
            } else {
                tag.hidden = false;
                var t = MATCH_TAGS[match.status];
                if (answer) t = ANSWER_TAGS[answer];
                tag.textContent = match.status === "PROPOSED" && !answer ? "En attente" : t[0];
                tag.className = "status-tag status-tag--" + t[1];
            }
            // Sent: one line of provenance; a visit the client asked for fills its own block below, since that's
            // what the agent acts on. The card stays in place while the visit is open.
            var statusLine = $("[data-match-status]", item);
            var answerLine = $("[data-match-answer]", item);
            var answerShown = match.status === "PROPOSED" || match.status === "EXPIRED";
            answerLine.hidden = !answerShown;
            if (match.status === "EXPIRED") {
                answerLine.textContent = "Envoyé le " + formatShortDate(match.sentAt) + ", sans réponse";
            }
            if (match.status === "PROPOSED") {
                var sentText = "Envoyé le " + formatShortDate(match.sentAt);
                // The server's line keeps only the latest step: "Intéressé le ..." (MatchRules.answer).
                answerLine.textContent = answer === "ACCEPTED" && match.answeredAt
                    ? "Intéressé le " + formatShortDate(match.answeredAt)
                    : sentText;
            }
            fillVisit(
                $("[data-match-visit]", item),
                answer === "VISIT" ? match.visit : null,
                matchTitle(match) + " · annonce n° " + match.listingId,
                match.agent,
                match.coBrokerage
            );
            // #630: an accepted property with no visit yet books it from this card, with its property
            // preselected — the empty « Aucune visite » fragment, only while the mandate can book (APPROVED,
            // never under offer, as production's schedulable gate). #731: never on a stayed card — its listing is
            // gone, so there is no visit to schedule.
            var schedule = $("[data-match-schedule]", item);
            if (schedule) {
                schedule.hidden = stayed || answer !== "ACCEPTED" || stateOf(id).status === "UNDER_OFFER";
                if (!schedule.hidden) {
                    var scheduleLink = $("[data-match-schedule-link]", schedule);
                    scheduleLink.href = "mandate/visit.html?id=" + encodeURIComponent(id) +
                        "&match=" + encodeURIComponent(match.id);
                    scheduleLink.setAttribute("aria-label",
                        "Planifier une visite — " + matchTitle(match) + " · annonce n° " + match.listingId);
                }
            }
            fillMatchOffer(item, match);
            // One line: the terms are for screen readers only, the values say it all.
            var facts = $("[data-match-facts]", item);
            if (unreadable) {
                // Unreadable listing: no facts, no fit — the fallback identity, the offer line and the interest line.
                facts.hidden = true;
            } else {
                fact(facts, "Correspondance", Math.round(match.score * 100) + " %");
                fact(facts, "Quartier", match.neighbourhood + (match.distanceKm
                    ? " (à " + String(match.distanceKm).replace(".", ",") + " km)" : ""));
            }
            // Co-brokerage: the listing agent sits in the standard footer, at the bottom of the card, named once
            // even when the client's visit is on that same listing. #427: their mandate's share and estimate sit in a
            // highlighted block under the title, above the facts and the visit, the rate the leading figure; an
            // own-inventory match shows nothing.
            var coBrokerage = $("[data-match-co-brokerage]", item);
            if (coBrokerage) {
                var coBrokerageInfo = match.coBrokerage && match.coBrokerageShare != null
                    ? { share: match.coBrokerageShare, amount: match.coBrokerageAmount }
                    : null;
                fillCoBrokerageHighlight(coBrokerage, coBrokerageInfo, "Co-courtage");
            }
            var agentCard = $("[data-agent-card]", item);
            agentCard.hidden = !match.coBrokerage;
            if (match.coBrokerage) {
                fillAgentCard(agentCard, match.agent,
                    "mandate.html?id=" + encodeURIComponent(id) + "#matches-title");
            }
            var fitBox = $(".assignment__details", item);
            if (unreadable) {
                fitBox.hidden = true;
            } else {
                // In bold: what the agent looks at first. A sale's card reads "Prix", without " / mois".
                fact(facts, isSale(id) ? "Prix" : "Loyer", formatPriceOf(id, match.price), "match__rent");
                // #731: a closed listing has no availability to claim ("Libre maintenant" would be untrue).
                if (!stayed) fact(facts, "Disponibilité", matchAvailability(match));
                var fit = $("[data-match-fit]", item);
                match.fit.forEach(function (row) {
                    var li = document.createElement("li");
                    li.className = "match__fit-item" + (row[0] ? " match__fit-item--full" : "");
                    li.innerHTML = row[0] ? CHECK_MARK : '<svg class="icon" viewBox="0 0 20 20" aria-hidden="true" focusable="false"><circle cx="10" cy="10" r="8.25" fill="none" stroke="currentColor" stroke-width="1.5"/><path d="M6.5 10h7" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/></svg>';
                    var span = document.createElement("span");
                    span.innerHTML = '<span class="visually-hidden">' + (row[0] ? "Oui : " : "En partie : ") + "</span>";
                    span.appendChild(document.createTextNode(row[1]));
                    li.appendChild(span);
                    fit.appendChild(li);
                });
            }

            var actions = $("[data-match-actions]", item);
            var confirm = $("[data-match-confirm]", item);
            // Sent: nothing left to do here; the client answers on the public portal. Expired: send it again or set it
            // aside, like a new one.
            actions.hidden = match.status === "PROPOSED";

            var send = $("[data-match-send]", item);
            send.className = "btn " + (pendingVisitCount > 0 ? "btn--secondary" : "btn--primary");
            send.addEventListener("click", function () {
                if (!isActive(send)) return;
                // PROTOTYPE: simulates POST /v1/matches/{id}/propose: the client gets the listing's link by e-mail.
                setActive(send, false);
                send.textContent = "Envoi…";
                window.setTimeout(function () {
                    setMatch(match.id, { status: "PROPOSED", sentAt: Date.now() });
                    showMatchFlash("Annonce n° " + match.listingId + " envoyée à " + c.email + ".");
                }, 600);
            });
            $("[data-match-dismiss]", item).addEventListener("click", function () {
                actions.hidden = true;
                confirm.hidden = false;
                $("[data-match-dismiss-confirmed]", confirm).focus();
            });
            $("[data-match-dismiss-cancel]", confirm).addEventListener("click", function () {
                confirm.hidden = true;
                actions.hidden = false;
                $("[data-match-dismiss]", item).focus();
            });
            $("[data-match-dismiss-confirmed]", confirm).addEventListener("click", function () {
                // PROTOTYPE: simulates POST /v1/matches/{id}/dismiss.
                setMatch(match.id, { status: "DISMISSED" });
                showMatchFlash("Annonce n° " + match.listingId + " écartée : elle ne vous sera plus proposée pour ce mandat.");
            });
            // Sent and unanswered, or answered with interest: the client may have lost the link, or needs a fresh one
            // to book a visit. A match whose visit is open has nothing left to resend. #731: a stayed card's listing
            // is gone — the link is not resent, and the card keeps only its interest line.
            var resendActions = $("[data-match-resend-actions]", item);
            var resend = match.status === "PROPOSED" && !match.visit && !stayed;
            resendActions.hidden = !resend;
            statusLine.hidden = !answerShown && !resend;
            if (resend) {
                $("[data-match-resend]", item).addEventListener("click", function () {
                    // PROTOTYPE: simulates POST /v1/matches/{id}/resend: a fresh link, the status is unchanged.
                    showMatchFlash("Lien renvoyé à " + c.email + ".");
                });
            }
            return item;
        }

        function renderMatches() {
            var show = hasMatches(id);
            matchBox.hidden = !show;
            if (!show) return;
            var matches = matchesOf(id);
            // #731 review switches (prototype only, not routes): ?matches=stayed-only shows the stayed cards alone;
            // ?matches=stayed-empty omits them (live groups only); ?matches=empty shows the existing empty state;
            // ?matches=partial renders every stayed card with the unreadable-listing fallback (see matchItem).
            var matchesState = params.get("matches");
            if (matchesState === "empty") {
                matches = [];
            } else if (matchesState === "stayed-empty") {
                matches = matches.filter(function (m) {
                    return !isStayedMatch(m);
                });
            } else if (matchesState === "stayed-only") {
                matches = matches.filter(function (m) {
                    return isStayedMatch(m);
                });
            }
            // #557: ?offers=unavailable leaves the cards without their offer lines, and the section says so.
            var offersUnavailable = params.get("offers") === "unavailable";
            $("[data-offers-unavailable]", matchBox).hidden = !offersUnavailable;
            // Neither set aside nor refused by the client.
            var shown = matches.filter(function (m) {
                return m.status !== "DISMISSED" && answerOf(m) !== "REJECTED";
            });

            // #557: whose turn it is, first match wins (production's MatchViews.group): new or kept matches first,
            // then a visit the client asked for (ahead of a waiting offer), then the agent's own actions on a live
            // deal, then what waits on someone else, an accepted offer last. #731: a stayed card (listing off the
            // market, ended offer in the grace window) is read-only, so it sits after every live group in its own
            // group — never in *À faire* or *En attente*, where the agent would look for an action that isn't there.
            function visitOf(m) {
                return answerOf(m) === "VISIT" ? (m.visit || {}) : null;
            }

            function offerOf(m) {
                if (fallThroughOffer && String(m.id) === String(fallThroughOffer.matchId)) return fallThroughOffer;
                return offersUnavailable ? null : (offersOfMatch(m.id)[0] || null);
            }

            function groupOf(m) {
                if (isStayedMatch(m)) return "ended";
                var visit = visitOf(m);
                var visitStatus = visit ? (visit.status || "REQUESTED") : null;
                var offer = offerOf(m);
                var status = offer ? offer.status : null;
                if (m.status === "ACTIVE" || m.status === "SHORTLISTED") return "new";
                if (visitStatus === "REQUESTED") return "requested";
                if (status === "DRAFT" || status === "BUYER_SIGNED") return "todo";
                if (["BUYER_REFUSED", "EXPIRED", "WITHDRAWN", "OWNER_REFUSED"].indexOf(status) !== -1) return "todo";
                if (status === "OWNER_APPROVED" && offer.closeReason === "FALL_THROUGH") return "todo";
                if (status === "OWNER_APPROVED") return "under-offer";
                if (["AWAITING_BUYER", "WITH_AGENT", "WITH_OWNER", "CLOSED_BY_ACCEPTANCE",
                    "PENDING_BUYER", "SUBMITTED", "PENDING_OWNER"].indexOf(status) !== -1) return "waiting";
                var answer = answerOf(m);
                if (answer === "ACCEPTED" || answer === "VISIT") return visit ? "waiting" : "todo";
                if (m.status === "EXPIRED") return "todo";
                return "waiting";
            }

            var GROUP_ORDER = ["new", "requested", "todo", "waiting", "under-offer", "ended"];
            var GROUP_LABELS = {
                new: "Nouveaux · Retenus",
                requested: "À confirmer",
                todo: "À faire",
                waiting: "En attente",
                "under-offer": "Sous offre",
                ended: "Terminés"
            };

            function isUpcoming(m) {
                var visit = visitOf(m);
                var status = visit ? (visit.status || "REQUESTED") : null;
                return status === "CONFIRMED" || status === "CHECKED_IN";
            }

            shown.sort(function (a, b) {
                var byGroup = GROUP_ORDER.indexOf(groupOf(a)) - GROUP_ORDER.indexOf(groupOf(b));
                if (byGroup) return byGroup;
                var group = groupOf(a);
                // #731: the newest ending first in *Terminés*, as the home's ended outcomes (#724, #726, #732).
                if (group === "ended") {
                    var endedA = offerEndedAt(stayedOfferOfMatch(a)) || 0;
                    var endedB = offerEndedAt(stayedOfferOfMatch(b)) || 0;
                    if (endedA !== endedB) return endedB - endedA;
                    return b.score - a.score;
                }
                if (group === "requested") {
                    return ((visitOf(a) || {}).expiresAt || 0) - ((visitOf(b) || {}).expiresAt || 0);
                }
                if (group === "waiting") {
                    var aUpcoming = isUpcoming(a);
                    var bUpcoming = isUpcoming(b);
                    if (aUpcoming && bUpcoming) {
                        return ((visitOf(a) || {}).at || 0) - ((visitOf(b) || {}).at || 0);
                    }
                    if (aUpcoming) return -1;
                    if (bUpcoming) return 1;
                }
                return b.score - a.score;
            });
            pendingVisitCount = shown.filter(function (m) {
                return answerOf(m) === "VISIT" && (m.visit.status || "REQUESTED") === "REQUESTED";
            }).length;
            matchList.textContent = "";
            // #630: no summary line; each heading carries its count only when the group holds more than one card.
            appendGrouped(matchList, shown, groupOf, GROUP_LABELS, matchItem, "matches__group-title");
            matchList.hidden = shown.length === 0;
            // None at all: those refused are still a match.
            $("[data-match-empty]", matchBox).hidden = shown.length > 0 || countMatches(matches, "PROPOSED") > 0;

            // What the cards hide or only tag individually, in one small line: refused and unanswered.
            var refused = matches.filter(function (m) {
                return answerOf(m) === "REJECTED";
            }).length;
            var expired = countMatches(matches, "EXPIRED");
            var outcomes = [];
            if (refused) outcomes.push(refused + (refused > 1 ? " refusés" : " refusé"));
            if (expired) outcomes.push(expired + " sans réponse");
            var outcomeLine = $("[data-match-outcomes]", matchBox);
            outcomeLine.hidden = outcomes.length === 0;
            outcomeLine.textContent = outcomes.join(" · ");

            var dismissed = countMatches(matches, "DISMISSED");
            var dismissedNote = $("[data-match-dismissed]", matchBox);
            dismissedNote.hidden = dismissed === 0;
            dismissedNote.textContent = dismissed + (dismissed > 1 ? " biens écartés" : " bien écarté") +
                " : ils ne vous seront plus proposés pour ce mandat.";
        }

        function update(changes) {
            var state = stateOf(id);
            Object.keys(changes).forEach(function (key) {
                state[key] = changes[key];
            });
            saveState(id, state);
            render();
        }

        // Approuver / Renvoyer: PROTOTYPE, simulates POST /v1/mandates/{id}/request-approval.
        $all("[data-request-approval]").forEach(function (button) {
            var label = button.textContent;
            button.addEventListener("click", function () {
                if (!isActive(button)) return;
                var again = stateOf(id).status === "PENDING_APPROVAL";
                setActive(button, false);
                button.textContent = "Envoi…";
                window.setTimeout(function () {
                    update({ status: "PENDING_APPROVAL", requestedAt: Date.now() });
                    setActive(button, true);
                    button.textContent = label;
                    showFlash((again ? "Mandat renvoyé à " : "Mandat envoyé à ") + c.email + " pour signature.");
                }, 600);
            });
        });

        /* Fermer has its own page (mandate/close.html): a link, not a form here. Annuler stays, one form. */
        var closeBox = $("[data-close]");
        var buttons = $("[data-close-buttons]", closeBox);
        var cancelForm = $('[data-close-form="cancel"]', closeBox);
        var cancelSubmit = $("[data-cancel-submit]", cancelForm);
        var cancelBack = $("[data-cancel-back]", cancelForm);
        var codes = $all('[name="cancellationCode"]', cancelForm);
        var codeError = $("#cancellationCode-error", cancelForm);
        var opener = null;

        function closeEnd(returnFocus) {
            cancelForm.hidden = true;
            cancelForm.reset();
            buttons.hidden = false;
            if (opener) opener.setAttribute("aria-expanded", "false");
            if (returnFocus && opener) opener.focus();
        }

        $all("[data-close-open]", buttons).forEach(function (button) {
            button.addEventListener("click", function () {
                opener = button;
                buttons.hidden = true;
                button.setAttribute("aria-expanded", "true");
                setFieldError(codes[0], codeError, null);
                cancelForm.hidden = false;
                codes[0].focus();
            });
        });

        cancelBack.addEventListener("click", function () {
            closeEnd(true);
        });

        codes.forEach(function (radio) {
            radio.addEventListener("change", function () {
                setFieldError(codes[0], codeError, null);
            });
        });

        cancelForm.addEventListener("submit", function (event) {
            event.preventDefault();
            if (!isActive(cancelSubmit)) return;
            var code = $('[name="cancellationCode"]:checked', cancelForm);
            if (!code) {
                setFieldError(codes[0], codeError, "Choisissez la raison de l'annulation.");
                codes[0].focus();
                return;
            }

            // PROTOTYPE: simulates POST /v1/mandates/{id}/cancel (cancellationCode, reason).
            setActive(cancelSubmit, false);
            cancelSubmit.textContent = "Annulation…";
            window.setTimeout(function () {
                setActive(cancelSubmit, true);
                cancelSubmit.textContent = "Confirmer l'annulation";
                closeEnd(false);
                update({
                    status: "CANCELLED",
                    closedAt: Date.now(),
                    cancellationCode: code.value,
                    cancellationReason: $("#cancellationReason", cancelForm).value.trim()
                });
                showFlash("Mandat annulé. Il ne figure plus dans vos mandats en cours.");
            }, 600);
        });

        function scrollToHash() {
            if (!window.location.hash) return;
            var target = document.getElementById(decodeURIComponent(window.location.hash.slice(1)));
            if (target) target.scrollIntoView();
        }

        render();
        scrollToHash();
        $("[data-mandate]").hidden = false;

        var params = new URLSearchParams(window.location.search);
        // Back from an accepted offer: production redirects here with the "accepted" flash (AssignmentController),
        // the customer having been told the agent would call. The contact card just below carries the number.
        if (params.get("outcome") === "accepted") {
            showFlash("Mandat accepté. " + p.The + " est prévenu et reçoit vos coordonnées : contactez-le dès " +
                "maintenant pour démarrer l'accompagnement.");
            params.delete("outcome");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }
        // Back from mandate/contract.html (#466): the send's outcome, worded as the server words it on this page,
        // where the agent reads the mandate's new status and the next step. The URL drops it after it is shown.
        var sentTo = c.email ? "à " + c.email : partyTo(p);
        var outcomeFlashes = {
            sent: ["success", "Mandat envoyé " + sentTo + " pour signature."],
            resent: ["success", "Mandat renvoyé " + sentTo + " pour signature."],
            "email-conflict": ["error", "L'adresse e-mail " + p.of + " est déjà utilisée par un autre compte : " +
                "corrigez-la avant de demander sa signature."],
            error: ["error", "Action impossible pour le moment. Réessayez dans quelques instants."],
            changed: ["warning", "Ce mandat a changé entre-temps : vérifiez son état avant de recommencer."]
        };
        var sentOutcome = outcomeFlashes[params.get("outcome")];
        if (sentOutcome) {
            showFlash(sentOutcome[1], sentOutcome[0]);
            params.delete("outcome");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }
        if (params.get("saved")) {
            showFlash(stateOf(id).status === "PENDING_APPROVAL"
                ? "Mandat modifié. Renvoyez-le pour que " + p.the + " signe la nouvelle version."
                : "Mandat modifié.");
            params.delete("saved");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }
        // Back from mandate/co-brokerage.html: the share was saved (#427).
        if (params.get("coBrokerage") === "saved") {
            showFlash("Co-courtage enregistré.");
            params.delete("coBrokerage");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }

        // Back from mandate/customer-edit.html: the customer's details were corrected.
        var customer = params.get("customer");
        if (customer) {
            showFlash("Coordonnées " + p.of + " enregistrées." + (customer === "unsent"
                ? " Le mandat est revenu à « Assigné » : envoyez-le à nouveau pour signature."
                : ""));
            params.delete("customer");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }

        // Back from mandate/visit.html: the visit was planned for the client.
        var planned = params.get("visit");
        if (planned) {
            var plannedMatch = matchesOf(id).filter(function (m) {
                return m.id === planned;
            })[0];
            if (plannedMatch && plannedMatch.visit) {
                showFlash("Visite planifiée le " + window.NpcVisits.formatAt(plannedMatch.visit.at) + " : " + name +
                    " a reçu la date, l'adresse et son code par e-mail.");
            } else if (MANDATES[id].party === "bailleur") {
                var plannedListing = listingCardOf(id);
                var plannedProposal = savedProposalVisitBySearchMatch(id, planned,
                    plannedListing ? plannedListing.id : null);
                if (plannedProposal) {
                    showFlash("Visite planifiée le " + window.NpcVisits.formatAt(plannedProposal.visit.at) + " : " +
                        plannedProposal.client + " a reçu la date, l'adresse et son code par e-mail.");
                }
            }
            params.delete("visit");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString() +
                (window.location.hash || ""));
            scrollToHash();
        }

        // Back from visit.html after confirming a requested visit (#756): one success flash on the mandate page,
        // consumed by this render — the URL drops the switch, so a reload shows no flash. The same wording serves an
        // on-site and a video visit: the video call reminder stays on the visit page's confirmed panel and the card
        // reads "Visite vidéo"; the flash keeps one sentence (two lines at 390 px).
        if (confirmedVisitId) {
            if (confirmedVisit) {
                showFlash("Visite confirmée : le client a reçu date, adresse et code par e-mail.");
            }
            params.delete("visitConfirmed");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }

        // Back from mandate/close.html: its wizard closed this mandate (and the deal's other mandate).
        if (params.get("closed")) {
            var closedState = stateOf(id);
            var closedText = "Mandat fermé : félicitations pour " + (isSale(id) ? "cette vente !" : "ce bail !");
            if (closedState.closedClientName && closedState.closedClientMandate) {
                closedText += " La recherche de " + closedState.closedClientName + " est fermée aussi.";
            } else if (closedState.closedByMandate) {
                closedText += " Le mandat " + (isSale(id) ? "du vendeur" : "du bailleur") + " n° " +
                    closedState.closedByMandate + " est fermé aussi.";
            }
            showFlash(closedText);
            params.delete("closed");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }

        // Back from offer/show.html: a draft was deleted (#486). Its match can take a new offer.
        if (params.get("offer") === "deleted") {
            showFlash("Brouillon supprimé. Vous pouvez faire une nouvelle offre pour ce bien.", "warning");
            params.delete("offer");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString() +
                (window.location.hash || ""));
        }
    }

    /* ---------- mandate/customer-edit.html — correct the customer's details ---------- */

    // CustomerEditRules.CUSTOMER_EDITABLE: the mandate isn't CLOSED or CANCELLED.
    var CUSTOMER_EDITABLE_STATUSES = ["ASSIGNED", "PENDING_APPROVAL", "APPROVED"];
    var NAME_RE = /^\p{L}[\p{L}' .-]*$/u;
    var EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

    // intl-tel-input's validation errors (util.js): the same wording as the join wizard.
    var PHONE_ERRORS = {
        1: "Cet indicatif de pays n'existe pas. Choisissez votre pays dans la liste.",
        2: "Ce numéro est trop court. Vérifiez qu'il ne manque pas de chiffre.",
        3: "Ce numéro est trop long. Vérifiez qu'il n'y a pas de chiffre en trop."
    };
    var PHONE_LOADING = "Vérification du numéro en cours de chargement. Réessayez dans un instant.";
    var PHONE_UNAVAILABLE = "Nous ne pouvons pas vérifier ce numéro pour l'instant. Rechargez la page.";

    /*
     * A phone field whose intl-tel-input controller arrives later (util.js loads utils.js asynchronously).
     * Until then — or for good, if it can't load — the number counts as invalid, so the form can't be saved.
     */
    function lazyPhone(input, options) {
        var phone = null;
        var failed = false;
        return {
            bind: function (i18n) {
                options.i18n = i18n;
                phone = window.NdUtil.bindPhone(input, options);
            },
            fail: function () {
                failed = true;
            },
            e164: function () {
                return phone ? phone.e164() : "";
            },
            validity: function (emptyMessage) {
                if (!phone) return failed ? PHONE_UNAVAILABLE : PHONE_LOADING;
                if (input.value.trim() === "") return emptyMessage;
                if (phone.e164()) return "";
                return PHONE_ERRORS[phone.validationError()] ||
                    "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 77 12 34 56";
            }
        };
    }

    function initCustomerEdit() {
        var id = new URLSearchParams(window.location.search).get("id");
        var back = "../mandate.html?id=" + encodeURIComponent(id || "");
        $all("[data-back-link]").forEach(function (a) {
            a.href = back;
        });
        var lockedBox = $("[data-customer-locked]");
        if (!ownsMandate(id)) {
            lockedBox.hidden = false;
            return;
        }
        var mandate = MANDATES[id];
        var state = stateOf(id);
        if (CUSTOMER_EDITABLE_STATUSES.indexOf(state.status) === -1) {
            $("[data-customer-locked-title]").textContent = "Mandat non modifiable";
            $("[data-customer-locked-text]").textContent = "Il est fermé ou annulé.";
            lockedBox.hidden = false;
            return;
        }

        var c = contactOf(id);
        var p = partyWords(mandate);
        var form = $("[data-customer-form]");
        var submit = $("[data-customer-submit]", form);
        var phoneInput = $("#whatsappNumber", form);
        var whatsapp = lazyPhone(phoneInput, { name: "whatsappNumber", value: c.whatsapp || "" });
        var FIELDS = ["firstName", "lastName", "email", "whatsappNumber"];

        document.title = "Modifier les coordonnées " + p.of + " — Mandat n° " + id +
            " — Ndopify Partner Central";
        $("[data-customer-title]").textContent = "Coordonnées " + p.of;
        $("[data-customer-meta]").textContent = "Mandat n° " + id + " · " + titleOf(id);
        $("[data-customer-resend]").hidden = state.status !== "PENDING_APPROVAL";

        function field(name) {
            return form.elements[name];
        }

        // The phone's visible input carries no name; intl-tel-input's hidden one does.
        function target(name) {
            return name === "whatsappNumber" ? phoneInput : field(name);
        }

        form.elements.firstName.value = c.firstName || "";
        form.elements.lastName.value = c.lastName || "";
        form.elements.email.value = c.email || "";

        function errors() {
            var found = {};
            var firstName = field("firstName").value.trim();
            var lastName = field("lastName").value.trim();
            var email = field("email").value.trim();
            if (!firstName) found.firstName = "Saisissez le prénom.";
            else if (!NAME_RE.test(firstName)) found.firstName = "Le prénom ne peut contenir que des lettres.";
            if (!lastName) found.lastName = "Saisissez le nom.";
            else if (!NAME_RE.test(lastName)) found.lastName = "Le nom ne peut contenir que des lettres.";
            if (!email) found.email = "Saisissez l'adresse email.";
            else if (!EMAIL_RE.test(email)) {
                found.email = "Cette adresse email semble incomplète. Exemple : nom@exemple.com";
            }
            var phone = whatsapp.validity("Saisissez le numéro WhatsApp.");
            if (phone) found.whatsappNumber = phone;
            return found;
        }

        function render(found) {
            FIELDS.forEach(function (name) {
                setFieldError(target(name), $("#" + name + "-error", form), found[name]);
            });
            setActive(submit, Object.keys(found).length === 0);
        }

        render(errors());
        form.addEventListener("input", function () {
            render(errors());
        });

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            var found = errors();
            render(found);
            var first = FIELDS.filter(function (name) {
                return !!found[name];
            })[0];
            if (first) {
                target(first).focus();
                return;
            }

            // PROTOTYPE: simulates POST /v1/mandates/{id}/customer (UpdateCustomerRequest). A changed e-mail on a
            // mandate out for signature cancels its contract and puts it back to ASSIGNED
            // (MandateService.updateCustomer); a name or phone change leaves the contract.
            var email = field("email").value.trim().toLowerCase();
            var wasPending = state.status === "PENDING_APPROVAL";
            var emailChanged = email !== (c.email || "").trim().toLowerCase();
            var saved = stateOf(id);
            if (emailChanged && wasPending) saved.status = "ASSIGNED";
            saved.contact = {
                firstName: field("firstName").value.trim(),
                lastName: field("lastName").value.trim(),
                email: email,
                whatsapp: whatsapp.e164(),
                period: c.period
            };
            saveState(id, saved);
            setActive(submit, false);
            submit.textContent = "Enregistrement…";
            window.location.href = back + "&customer=" + (emailChanged && wasPending ? "unsent" : "saved");
        });

        $("[data-customer]").hidden = false;

        // intl-tel-input arrives with util.js's utils.js: until then the save button stays inactive.
        if (!window.NdUtil) {
            whatsapp.fail();
            render(errors());
        } else {
            window.NdUtil.phoneReady().then(
                function (i18n) {
                    whatsapp.bind(i18n);
                    phoneInput.addEventListener("countrychange", function () {
                        render(errors());
                    });
                    render(errors());
                },
                function () {
                    whatsapp.fail();
                    render(errors());
                }
            );
        }
    }

    /* ---------- mandate/visit.html — the agent books a visit for the client ---------- */

    /* ---------- offer/show.html — one offer, A's and B's copy (#486, #487) ---------- */

    function initOfferShow() {
        var params = new URLSearchParams(window.location.search);
        // #765: the top back link returns to the origin (?back=) when it is valid, else to the reader's mandate;
        // every self-navigation keeps that origin.
        var origin = backOrigin(params.get("back"));
        var backQuery = origin ? "&back=" + encodeURIComponent(origin.value) : "";
        function setOfferBack(defaultHref, defaultLabel, mandateLabel) {
            var link = $("[data-back-link]");
            if (origin) {
                link.href = "../" + origin.value;
                link.textContent = origin.kind === "home" ? "← Accueil" : mandateLabel;
            } else {
                link.href = defaultHref;
                link.textContent = defaultLabel;
            }
        }
        // #516 review switch: ?state=<name> is the approved offer-a.html state, with the offer and the reader it needs;
        // ?id= / ?as= / ?status= still override it.
        var STATE_ALIASES = {
            "awaiting": { id: "8008", status: "AWAITING_BUYER" },
            "awaiting-overdue": { id: "8008", status: "AWAITING_BUYER", overdue: "1" },
            "signed": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "search-mandate" },
            "forward-confirm": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "search-mandate", forward: "1" },
            "signed-listing": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "listing-mandate" },
            "signed-unpublished": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "listing-unpublished" },
            "signed-generic": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "unknown" },
            "with-b": { id: "8003", status: "WITH_AGENT", as: "a" },
            "with-b-own": { id: "8001", status: "WITH_AGENT" },
            "with-owner": { id: "8003", status: "WITH_OWNER", as: "a" },
            "with-owner-own": { id: "8001", status: "WITH_OWNER" },
            "relay-form-own": { id: "8001", status: "WITH_OWNER", decline: "1" },
            "refused-own": { id: "8001", status: "OWNER_REFUSED", relayed: "1" },
            "accepted": { id: "8002", status: "OWNER_APPROVED" },
            "refused": { id: "8003", status: "OWNER_REFUSED", as: "a", relayed: "1" },
            "accepted-sale": { id: "8020", status: "OWNER_APPROVED" },
            "closed-by-acceptance": { id: "8003", status: "CLOSED_BY_ACCEPTANCE", as: "a" },
            // #518: the owner did not answer before his deadline (or the job expired it); ?status=EXPIRED alone is
            // #515's buyer-stage expiry.
            "expired": { id: "8003", status: "EXPIRED", as: "a", ownerExpired: "1" },
            // #520: the close of an accepted offer, its busy submit, and the closed offer, rental and sale.
            "close-confirm": { id: "8002", status: "OWNER_APPROVED", close: "1" },
            "close-confirm-sale": { id: "8020", status: "OWNER_APPROVED", close: "1" },
            "close-busy": { id: "8002", status: "OWNER_APPROVED", busy: "1" },
            "close-busy-sale": { id: "8020", status: "OWNER_APPROVED", busy: "1" },
            "closed": { id: "8002", status: "OWNER_APPROVED", closed: "1" },
            "closed-sale": { id: "8020", status: "OWNER_APPROVED", closed: "1" },
            // #519: a fall-through, its confirmation, its two validation failures and its busy submit (the sale
            // reuses the rental result, as the approved matrix does). ?flash=sans-suite is its success flash.
            "sans-suite": { id: "8002", status: "OWNER_APPROVED", fallThrough: "1" },
            "sans-suite-form": { id: "8002", status: "OWNER_APPROVED", sansSuite: "1" },
            "sans-suite-form-sale": { id: "8020", status: "OWNER_APPROVED", sansSuite: "1" },
            "sans-suite-form-error": { id: "8002", status: "OWNER_APPROVED", sansSuite: "1",
                sansSuiteError: "reason" },
            "sans-suite-form-too-long": { id: "8002", status: "OWNER_APPROVED", sansSuite: "1",
                sansSuiteError: "comment" },
            "sans-suite-busy": { id: "8002", status: "OWNER_APPROVED", sansSuiteBusy: "1" },
            "sans-suite-busy-sale": { id: "8020", status: "OWNER_APPROVED", sansSuiteBusy: "1" }
        };
        var alias = STATE_ALIASES[params.get("state")] || {};
        // A bare ?status=EXPIRED opens 8003's sample (#515's review URL); other statuses need an ?id=.
        var id = params.get("id") || alias.id ||
            (params.get("status") === "EXPIRED" ? "8003" : null);
        var record = id ? offerRecord(id) : null;
        var locked = $("[data-offer-locked]");
        var page = $("[data-offer]");
        var override = params.get("as") || alias.as;

        function lock(text, title) {
            page.hidden = true;
            locked.hidden = false;
            document.title = (title || "Offre indisponible") + " — Ndopify Partner Central";
            if (title) $("[data-offer-locked-title]").textContent = title;
            if (text) $("[data-offer-locked-text]").textContent = text;
            // #754: production renders no top back link on an unknown / denied offer; this prototype repoints it
            // to the Espace agent, so its short label follows the destination (#765: a valid origin still wins).
            setOfferBack("../index.html#mandates-title", "← Accueil", "← Mandat");
        }

        if (!record) {
            lock("Vérifiez le lien reçu, ou revenez aux offres du mandat.", "Offre introuvable");
            return;
        }
        // #515 review switch: ?status=AWAITING_BUYER|BUYER_SIGNED|BUYER_REFUSED|EXPIRED|WITHDRAWN shows this offer in
        // that state with sample dates (not saved), as the approved offer-a.html's states do.
        var SIGNATURE_HASH = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd";
        var SAMPLE_STATES = {
            AWAITING_BUYER: { sentAt: -1, deadline: 6 },
            BUYER_SIGNED: { sentAt: -2, deadline: 5, decidedAt: -1, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH },
            BUYER_REFUSED: { sentAt: -2, deadline: 5, decidedAt: -1,
                refusalComment: "Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA." },
            EXPIRED: { sentAt: -8, deadline: -1, expiredAt: -1 },
            WITHDRAWN: { sentAt: -2, deadline: 5, withdrawnAt: -1 },
            // #516: the handoff, the owner's answer and the competing offers closed by an acceptance.
            WITH_AGENT: { sentAt: -3, deadline: 4, decidedAt: -2, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -1 },
            // #518: seven days from the transmission (ndopify.offer.owner.ttl-days), a date only.
            WITH_OWNER: { sentAt: -4, deadline: 3, decidedAt: -3, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -2, transmittedAt: -1, ownerDeadline: 6 },
            OWNER_APPROVED: { sentAt: -5, deadline: 2, decidedAt: -4, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -3, transmittedAt: -2, answeredAt: -1,
                answeredBy: "OWNER", ownerApprovedAt: -1 },
            OWNER_REFUSED: { sentAt: -5, deadline: 2, decidedAt: -4, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -3, transmittedAt: -2, answeredAt: -1,
                answeredBy: "OWNER", rejectionReason: "TERMS",
                rejectionComment: "Le propriétaire veut un bail de 2 ans minimum." },
            CLOSED_BY_ACCEPTANCE: { sentAt: -6, deadline: 1, decidedAt: -5, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -4, transmittedAt: -3, acceptedOfferId: "8002",
                closeReason: "BUYER_ACCEPTED_OTHER_OFFER", closedAt: -1 }
        };
        var sampleName = params.get("status") || alias.status;
        var sample = SAMPLE_STATES[sampleName];
        if (sample && record.searchMandateId) {
            record.status = sampleName;
            Object.keys(sample).forEach(function (key) {
                var value = sample[key];
                record[key] = typeof value === "number" ? Date.now() + value * DAY_MS : value;
            });
            // The alias that closes on the other side's acceptance names the accepted offer.
            if (params.get("state") === "closed-by-acceptance") record.closeReason = "BUYER_ACCEPTED_OTHER_OFFER";
            // The own-inventory outcome is the refusal B relayed for its owner, not the owner's own signature.
            if (alias.relayed) {
                record.answeredBy = "OWNER_AGENT";
                record.relayedBy = "Marlyse Tchana";
            }
            // #518: the owner's expiry keeps the transmission and the missed owner deadline, not the buyer's.
            if (alias.ownerExpired) {
                record.forwardedAt = Date.now() - 8 * DAY_MS;
                record.transmittedAt = record.forwardedAt;
                record.ownerDeadline = Date.now() - DAY_MS;
            }
            if (alias.overdue === "1") {
                record.sentAt = record.sentAt || Date.now() - 8 * DAY_MS;
                record.deadline = Date.now() - DAY_MS;
            }
        }
        // #520: the close samples. closed keeps the offer's accepted status (OWNER_APPROVED) and adds the deal's
        // close; close-confirm (?close=1 too) opens the confirmation, close-busy its busy render.
        var closeRequested = alias.close === "1" || params.get("close") === "1";
        var closeBusy = alias.busy === "1";
        if (alias.closed === "1") record.closedAt = record.closedAt || Date.now() - DAY_MS;
        // #519: the fall-through. The offer keeps its accepted status; the declaration records its end (closedAt,
        // closeReason FALL_THROUGH, the reason and the optional comment) and both mandates stay approved. The
        // confirmation, its failures and its busy render are the close's in-place pattern, in the same zone.
        var sansSuiteRequested = alias.sansSuite === "1";
        var sansSuiteError = alias.sansSuiteError || null;
        var sansSuiteBusy = alias.sansSuiteBusy === "1";
        if (alias.fallThrough === "1") {
            record.closedAt = record.closedAt || Date.now() - DAY_MS;
            record.closeReason = "FALL_THROUGH";
            record.fallThroughReason = record.fallThroughReason || "FINANCING_DECLINED";
            record.fallThroughComment = record.fallThroughComment || "La banque a refusé le prêt le 19 décembre.";
        }
        if (alias.blocked) record.forwardBlocked = alias.blocked;
        var reader = offerReader(record, override);
        if (!reader.a && !reader.b && !reader.admin) {
            lock(reader.locked === "stage"
                ? "Elle n'a pas encore été approuvée par l'acheteur : l'agent du bien la verra à ce moment-là."
                : "Elle concerne le mandat d'un autre agent.");
            return;
        }

        var sale = record.listingType === "SALE";
        var tag = offerTag(record, reader);
        document.title = "Offre n° " + record.id + " — Ndopify Partner Central";
        $("[data-offer-number]").textContent = record.id;
        $("[data-offer-meta]").textContent = offerPropertyLine(record);
        var dealTag = $("[data-offer-deal-tag]");
        dealTag.textContent = sale ? "Vente" : "Location";
        var tagEl = $("[data-offer-tag]");
        tagEl.textContent = tag[0];
        tagEl.className = "status-tag status-tag--" + tag[1];

        // Back to the origin (#765) or to the side this reader acts on; B's page keeps the published-listing
        // shortcut it was opened with.
        var defaultBack;
        if ((reader.a || reader.admin) && record.searchMandateId) {
            var searchState = MANDATES[record.searchMandateId] ? stateOf(record.searchMandateId) : null;
            var searchClosed = !!searchState &&
                (searchState.status === "CLOSED" || searchState.status === "CANCELLED");
            defaultBack = "../mandate.html?id=" + encodeURIComponent(record.searchMandateId) +
                (searchClosed ? "" : "#matches-title");
        } else if (record.listingMandateId) {
            var listingState = MANDATES[record.listingMandateId] ? stateOf(record.listingMandateId) : null;
            var listingClosed = !!listingState &&
                (listingState.status === "CLOSED" || listingState.status === "CANCELLED");
            defaultBack = "../mandate.html?id=" + encodeURIComponent(record.listingMandateId) +
                (listingClosed ? "" : "&listing=published#proposals-title");
        } else {
            defaultBack = "../index.html#mandates-title";
        }
        setOfferBack(defaultBack, "← Mandat", "← Mandat");

        var flash = $("[data-offer-flash]");
        function showFlash(text, tone, title, link) {
            tone = tone || "success";
            flash.className = "alert alert--" + tone;
            flash.setAttribute("role", tone === "error" ? "alert" : "status");
            $all("[data-offer-flash-icon]", flash).forEach(function (icon) {
                if (icon.getAttribute("data-offer-flash-icon") === tone) icon.removeAttribute("hidden");
                else icon.setAttribute("hidden", "");
            });
            var flashTitle = $("[data-offer-flash-title]", flash);
            flashTitle.textContent = title || "";
            flashTitle.hidden = !title;
            $("[data-offer-flash-text]").textContent = text;
            // #520: a refused close names the way forward (the page or the mandates), as the approved flash does.
            var flashLink = $("[data-offer-flash-link]", flash);
            flashLink.hidden = !link;
            if (link) {
                flashLink.textContent = link[0];
                flashLink.href = link[1];
            }
            flash.hidden = false;
            flash.focus();
        }

        var OUTCOME_FLASHES = {
            draft: ["success", "Brouillon enregistré. Vous pouvez encore le modifier avant de l'envoyer à votre client."],
            // #515 (approved 2026-12-05): the send and the withdrawal; a 409 says what changed, with its title.
            sent: ["success", "Offre envoyée à votre client."],
            resent: ["success", "Un e-mail a été renvoyé au client."],
            "rate-limited": ["warning", "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."],
            changed: ["warning", "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."],
            error: ["error", "Action impossible pour le moment. Réessayez dans quelques instants."],
            withdrawn: ["success", "Offre retirée."],
            "already-sent": ["warning", "Elle attend la signature de votre client.", "Offre déjà envoyée"],
            "send-changed": ["warning", "Le brouillon a changé entre-temps. Relisez-le, puis envoyez-le.",
                "Offre non envoyée"],
            // #516: the handoff (A to B) and the transmission (B, or A on its own inventory, to the owner). No owner
            // deadline is shown in this slice (#518).
            "sent-to-b": ["success", "Offre envoyée à l'agent du bien."],
            forwarded: ["success", "Offre transmise au propriétaire."],
            declined: ["success", "Refus déclaré. L'agent de l'acheteur est prévenu."],
            accepted: ["success", "Offre acceptée : le mandat est clôturé et l'annonce retirée du marché."],
            // #520: the close and its refusals. A refused close is a warning flash: nothing was written and the
            // page keeps its way forward. The approved prototype's links point at the page or the mandates.
            closed: ["success", "Location clôturée."],
            "sale-closed": ["success", "Vente clôturée."],
            // #519: the fall-through declared; both mandates are active again.
            "sans-suite": ["success", "Sans suite enregistré."],
            "close-changed": ["warning", "L'offre a changé entre-temps. Vérifiez ses conditions, puis confirmez de nouveau.",
                "Clôture non enregistrée"],
            "close-not-accepted": ["warning", "L'offre n'est plus acceptée : elle ne peut pas être clôturée.",
                "Clôture impossible",
                ["Voir le mandat", origin
                    ? "../" + origin.value
                    : record.searchMandateId
                        ? "../mandate.html?id=" + encodeURIComponent(record.searchMandateId)
                        : "../index.html#mandates-title"]],
            "close-not-under-offer": ["warning", "Un des deux mandats n'est plus sous offre.", "Clôture impossible",
                ["Voir les mandats", origin
                    ? "../" + origin.value
                    : record.searchMandateId
                        ? "../mandate.html?id=" + encodeURIComponent(record.searchMandateId)
                        : "../index.html#mandates-title"]]
        };
        var outcome = OUTCOME_FLASHES[params.get("outcome") || params.get("flash")];
        if (outcome) showFlash(outcome[1], outcome[0], outcome[2], outcome[3]);

        // #515: a send refused because the draft can no longer leave (?outcome=send-unpublished|send-match|
        // send-mandate): a warning flash with the reason and the way back; the draft keeps only its deletion.
        var BLOCKED_SENDS = {
            "send-unpublished": ["L'annonce n° " + record.listingId + " n'est plus publiée.", "Voir les biens du mandat",
                "#matches-title", "L'annonce n'étant plus publiée, ce brouillon ne peut plus partir."],
            "send-match": ["Votre client n'a plus accepté ce bien.", "Voir les biens du mandat", "#matches-title",
                "Votre client n'ayant plus accepté ce bien, ce brouillon ne peut plus partir."],
            "send-mandate": ["Le mandat n° " + record.searchMandateId + " n'est plus actif.", "Voir le mandat", "",
                "Le mandat n'étant plus actif, ce brouillon ne peut plus partir."]
        };
        var blocked = record.status === "DRAFT" ? BLOCKED_SENDS[params.get("outcome")] : null;
        if (blocked) {
            var blockedBox = $("[data-offer-blocked]");
            $("[data-offer-blocked-text]", blockedBox).textContent = blocked[0] + " ";
            var blockedLink = $("[data-offer-blocked-link]", blockedBox);
            blockedLink.textContent = blocked[1];
            blockedLink.href = origin
                ? "../" + origin.value
                : "../mandate.html?id=" + encodeURIComponent(record.searchMandateId) + blocked[2];
            blockedBox.hidden = false;
            blockedBox.focus();
        }
        // #516 / #628: ?forward=1 (production's no-JS step 2) or ?state=forward-confirm opens the hand-off's
        // confirmation in place of the signed state's action.
        var forwarding = params.get("forward") === "1" || alias.forward === "1";

        // A refused action (the server's 409): the page keeps its state and says what to do. A forward asks for
        // nothing, and a refusal keeps its reason and comment in the form, so nothing the agent typed is lost.
        var OFFER_ERRORS = {
            OFFER_OWNER_EMAIL_MISSING:
                "Votre propriétaire n'a pas d'adresse e-mail : ajoutez-la avant de transmettre l'offre.",
            OFFER_PARTY_MEMBERSHIP_CONFLICT:
                "L'adresse e-mail de votre propriétaire est déjà utilisée par un autre compte : corrigez-la avant de transmettre l'offre.",
            LISTING_NOT_PUBLISHED:
                "Ce bien n'est plus publié : l'offre ne peut pas être transmise. L'agent de l'acheteur doit la retirer.",
            OFFER_NOT_SUBMITTED:
                "Cette offre n'est plus à transmettre : elle a changé entre-temps. Rechargez la page.",
            OFFER_NOT_OPEN:
                "Cette offre n'est plus ouverte : elle a changé entre-temps. Rechargez la page.",
            // #516's status refusals: the offer moved on while the page was open.
            OFFER_NOT_BUYER_SIGNED:
                "Cette offre n'attend plus l'envoi à l'agent du bien : elle a changé entre-temps. Rechargez la page.",
            OFFER_NOT_WITH_AGENT:
                "Cette offre n'attend plus votre transmission : elle a changé entre-temps. Rechargez la page.",
            OFFER_NOT_WITH_OWNER:
                "Cette offre n'attend plus la réponse du propriétaire : elle a changé entre-temps. Rechargez la page."
        };
        var error = OFFER_ERRORS[params.get("error")];
        if (error) {
            $("[data-offer-error-text]").textContent = error;
            $("[data-offer-error]").hidden = false;
        }

        // The state panel: one title, its sentences, its actions; the tone follows what is left to do.
        var stateBox = $("[data-offer-state]");
        var stateTitle = $("[data-offer-state-title]");
        var stateBody = $("[data-offer-state-body]");
        var stateActions = $("[data-offer-state-actions]");
        var dates = $("[data-offer-dates]");
        var signatureSection = $("[data-offer-signatures]");
        var signatureList = $("[data-offer-signatures-list]");
        var declineForm = $("[data-offer-decline]");
        var refusal = $("[data-offer-refusal]");
        var refusalOpen = $("[data-offer-decline-open]", refusal);
        var ending = $("[data-offer-ending]");
        var endingButtons = $("[data-offer-ending-buttons]");
        var endingForm = $("[data-offer-ending-form]");
        var endingOpen = $("[data-offer-ending-open]");
        var endingTitle = $("[data-offer-ending-title-text]");
        var endingLead = $("[data-offer-ending-lead]");
        var endingText = $("[data-offer-ending-text]");
        var endingSubmit = $("[data-offer-ending-submit]");
        var prototypeBox = $("[data-offer-prototype]");
        var buyerApprove = $("[data-offer-buyer-approve]");
        var ownerApprove = $("[data-offer-owner-approve]");
        var buyerSign = $("[data-offer-buyer-sign]");
        var buyerRefuse = $("[data-offer-buyer-refuse]");
        var buyerExpire = $("[data-offer-buyer-expire]");

        function paragraph(text, className) {
            var p = document.createElement("p");
            if (className) p.className = className;
            p.textContent = text;
            return p;
        }

        function linkParagraph(text, href, label) {
            var p = document.createElement("p");
            p.appendChild(document.createTextNode(text + " "));
            var a = document.createElement("a");
            a.href = href;
            a.textContent = label;
            p.appendChild(a);
            return p;
        }

        function reasonLabel(record) {
            return OFFER_REJECTION_REASONS[record.rejectionReason] || OFFER_REJECTION_REASONS.OTHER;
        }

        // A new offer is possible only while the search mandate still stands: a closed deal leaves no match to offer on.
        function searchActive() {
            return !!record.searchMandateId && !!MANDATES[record.searchMandateId] &&
                stateOf(record.searchMandateId).status === "APPROVED";
        }

        // #519: the fall-through's facts, as the approved offer-a.html lists them: the declaration, its reason and
        // the optional Précisions (omitted when empty, never an empty row).
        function fallThroughFacts() {
            var list = document.createElement("dl");
            list.className = "review review--reference";
            function item(label, value) {
                if (!value) return;
                var row = document.createElement("div");
                row.className = "review__item";
                var dt = document.createElement("dt");
                dt.className = "review__term";
                dt.textContent = label;
                var dd = document.createElement("dd");
                dd.className = "review__value";
                dd.textContent = value;
                row.appendChild(dt);
                row.appendChild(dd);
                list.appendChild(row);
            }
            item("Déclarée le", formatDate(record.closedAt));
            item("Motif", fallThroughReason(record));
            item("Précisions", record.fallThroughComment ? "« " + record.fallThroughComment + " »" : "");
            return list;
        }

        // The state's words. A reads the buyer's side, B the owner's; an own-inventory page carries both.
        function stateContent() {
            var title = "";
            var body = [];
            var tone = "in-progress";
            var forward = false;
            var transmit = false;
            var received = false;
            var newOffer = false;
            var draftOffer = false;
            var fixed = record.forwardedAt || record.submittedAt;
            switch (record.status) {
                case "DRAFT":
                    title = "Brouillon";
                    if (blocked) {
                        body.push(blocked[3]);
                        break;
                    }
                    if (reader.a) {
                        tone = "warning";
                        title = "Offre à envoyer";
                        var buyer = record.buyerName || "Votre client";
                        var signBy = tightDate(formatShortDate(Date.now() + OFFER_BUYER_TTL_DAYS * DAY_MS));
                        body.push(buyer + " la recevra par e-mail, à signer avant le " + signBy + ".");
                        body.push("Une fois envoyée, l'offre ne pourra plus être modifiée.");
                        draftOffer = true;
                        break;
                    }
                    body.push("Ce brouillon n'est pas encore parti chez votre client.");
                    break;
                // #515: sent to the buyer, frozen; he signs or refuses it from the link he received.
                case "AWAITING_BUYER":
                    title = "Envoyée à votre client";
                    body.push((record.buyerName || "Votre client") + " la signe ou la refuse depuis le lien reçu par e-mail.");
                    break;
                // #592: the buyer's signature transmits the offer to the owner. When a handoff check failed the
                // signature stands, the offer stays buyer-signed and A hands it over; the panel names the failed
                // check, in the server's order.
                case "BUYER_SIGNED":
                    title = "Signée par votre client";
                    var reason = "";
                    if (record.forwardBlocked === "search-mandate") {
                        reason = " : le mandat de recherche n'est plus actif";
                    } else if (record.forwardBlocked === "listing-mandate") {
                        reason = " : le mandat de l'annonce n'est plus actif";
                    } else if (record.forwardBlocked === "listing-unpublished") {
                        reason = " : l'annonce n°\u00A0" + record.listingId + " n'est plus publiée";
                    }
                    body.push("L'envoi automatique n'a pas eu lieu" + reason + ". Envoyez l'offre à l'agent du bien, " +
                        "qui la transmettra au propriétaire.");
                    forward = true;
                    break;
                // #552: A handed the offer to the listing's agent; B transmits it to the owner. On A's own
                // inventory, A opens the listing mandate's received offer page and transmits from there.
                case "WITH_AGENT":
                    tone = "info";
                    if (reader.b && !reader.a) {
                        title = "Offre à transmettre";
                        body.push("L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur " +
                            (record.buyerName || "") + " a signé l'offre : transmettez-la à votre propriétaire," +
                            " qui répond depuis le lien reçu par e-mail.");
                        transmit = true;
                    } else if (record.selfB) {
                        // #592: the automatic hand-off failed; A opens the received page and transmits from there.
                        title = "Chez l'agent du bien";
                        body.push("L'envoi automatique au propriétaire n'a pas eu lieu. Vous êtes aussi l'agent de " +
                            "l'annonce n°\u00A0" + record.listingId +
                            " : ouvrez l'offre reçue pour la transmettre à votre propriétaire.");
                        received = true;
                    } else {
                        title = "Chez l'agent du bien";
                        body.push("Envoyée à l'agent du bien le " + formatDate(record.forwardedAt) +
                            ". Il la transmet au propriétaire. Vous pouvez encore la retirer tant qu'elle n'est pas " +
                            "chez le propriétaire.");
                    }
                    break;
                // #518: with the owner; his answer is awaited until his deadline.
                case "WITH_OWNER":
                    tone = "info";
                    title = reader.b ? "Chez votre propriétaire" : "Chez le propriétaire";
                    body.push("La réponse du propriétaire est attendue.");
                    break;
                // #516: the owner approved; both mandates are parked under offer and the listing stays visible.
                // #520: the deal then closed at the offer's price; the offer keeps its accepted status and is over.
                case "OWNER_APPROVED":
                    tone = "success";
                    // #519: a fall-through ends the deal without a close. The offer keeps its accepted terms;
                    // both mandates are active again and the listing takes offers. A may offer again.
                    if (record.closeReason === "FALL_THROUGH") {
                        tone = "error";
                        title = "Sans suite";
                        body.push("Les deux mandats sont de nouveau actifs et l'annonce accepte les offres.");
                        body.push(fallThroughFacts());
                        newOffer = reader.a && searchActive();
                        break;
                    }
                    if (record.closedAt) {
                        // #560: the alert states only the closure date; the price and both approval dates stay in
                        // the Conditions de l'offre sheet and the Signature section below.
                        title = sale ? "Vente conclue" : "Location conclue";
                        body.push("Clôturée le " + formatDate(record.closedAt) + ".");
                        break;
                    }
                    title = "Offre acceptée";
                    body.push("Le propriétaire a accepté l'offre le " + formatDate(record.ownerApprovedAt) +
                        ". Les deux mandats sont sous offre ; l'annonce reste visible et visitable sans accepter " +
                        "d'autres offres.");
                    break;
                // #516: the owner refused, or B relayed the owner's refusal; A may offer again.
                case "OWNER_REFUSED":
                    tone = "warning";
                    title = "Offre refusée";
                    body.push("Refusée le " + formatDate(record.answeredAt) +
                        (record.rejectionReason ? " — " + reasonLabel(record) + "." : "."));
                    if (record.rejectionComment) body.push("« " + record.rejectionComment + " »");
                    if (record.answeredBy === "OWNER_AGENT") {
                        body.push("Refus déclaré par l'agent du bien, pour le compte du propriétaire.");
                    }
                    newOffer = reader.a && searchActive();
                    break;
                // #516: a competing offer closed by the acceptance of another one, on either side.
                case "CLOSED_BY_ACCEPTANCE":
                    tone = "info";
                    title = "Offre fermée";
                    if (record.closeReason === "BUYER_ACCEPTED_OTHER_OFFER") {
                        body.push("Votre client a accepté une autre offre" +
                            (record.acceptedOfferId ? ", l'offre n°\u00A0" + offerNumber(record.acceptedOfferId) : "") +
                            ", le " + formatDate(record.closedAt) + " : cette offre s'arrête là.");
                    } else {
                        body.push("Votre propriétaire a accepté une autre offre" +
                            (record.acceptedOfferId ? ", l'offre n°\u00A0" + offerNumber(record.acceptedOfferId) : "") +
                            ", le " + formatDate(record.closedAt) + " : cette offre est fermée par cette acceptation.");
                    }
                    break;
                case "BUYER_REFUSED":
                    tone = "warning";
                    title = "Offre refusée par votre client";
                    body.push("Elle est close : faites une nouvelle offre si votre client le souhaite.");
                    newOffer = reader.a && searchActive();
                    break;
                case "PENDING_BUYER":
                    title = "En attente de l'accord de votre client";
                    body.push("Envoyée à " + (record.buyerName || "votre client") + " le " + formatDate(record.submittedAt) +
                        ". Il l'approuve ou la refuse depuis le lien reçu par e-mail.");
                    break;
                case "SUBMITTED":
                    if (reader.b) {
                        title = "Offre à transmettre";
                        body.push("L'acheteur " + record.buyerName + " a approuvé l'offre le " +
                            formatDate(record.buyerApprovedAt) + ". Transmettez-la à votre propriétaire : il approuve " +
                            "ou refuse depuis le lien reçu par e-mail.");
                        transmit = true;
                    } else {
                        title = "Transmise à l'agent du bien";
                        body.push("Votre client a approuvé l'offre le " + formatDate(record.buyerApprovedAt) +
                            ". L'agent du bien la transmet au propriétaire.");
                    }
                    break;
                case "PENDING_OWNER":
                    // A legacy #487 state: #518's owner deadline and expiry are read on #516's WITH_OWNER state;
                    // this one keeps its facts only.
                    if (reader.a && !reader.b) {
                        title = "Chez le propriétaire";
                        body.push("Transmise au propriétaire le " + formatDate(record.forwardedAt) +
                            ". La réponse est attendue.");
                    } else if (reader.b) {
                        title = "Chez votre propriétaire";
                        body.push("Transmise le " + formatDate(record.forwardedAt) + ". La réponse de votre " +
                            "propriétaire est attendue. L'acheteur " + record.buyerName + " a approuvé l'offre le " +
                            formatDate(record.buyerApprovedAt) + ".");
                    }
                    break;
                case "ACCEPTED":
                    tone = "success";
                    title = "Offre acceptée";
                    body.push("Acceptée le " + formatDate(record.ownerApprovedAt) +
                        ". Le mandat est clôturé et l'annonce retirée du marché.");
                    break;
                case "REJECTED_BY_BUYER":
                    tone = "info";
                    title = "Refusée par votre client";
                    body.push("Refusée le " + formatDate(record.answeredAt) +
                        ". Vous pouvez faire une nouvelle offre si le bien est toujours libre.");
                    newOffer = searchActive();
                    break;
                case "REJECTED":
                    tone = "info";
                    title = "Offre refusée";
                    body.push("Refusée le " + formatDate(record.answeredAt) + " — " + reasonLabel(record) + ".");
                    if (record.rejectionComment) body.push("« " + record.rejectionComment + " »");
                    if (record.answeredBy === "OWNER_AGENT") {
                        body.push("Refus déclaré par l'agent du bien, pour le compte du propriétaire.");
                    }
                    newOffer = reader.a && searchActive();
                    break;
                case "WITHDRAWN":
                    tone = "info";
                    title = "Offre retirée";
                    if (record.sentAt && !record.forwardedAt) {
                        // #515: withdrawn before or after the buyer's signature.
                        body.push("Vous l'avez retirée : plus personne n'a à y répondre.");
                        newOffer = reader.a && searchActive();
                        break;
                    }
                    body.push(reader.a
                        ? "Vous l'avez retirée le " + formatDate(record.withdrawnAt) + ". Le propriétaire n'a pas eu à répondre."
                        : "L'agent de l'acheteur l'a retirée le " + formatDate(record.withdrawnAt) + ".");
                    newOffer = reader.a && searchActive();
                    break;
                case "EXPIRED":
                    tone = "warning";
                    title = "Offre expirée";
                    if (record.deadline && !record.forwardedAt) {
                        // #515: the buyer did not sign before the deadline.
                        body.push("Votre client ne l'a pas signée à temps : faites une nouvelle offre si besoin.");
                    } else {
                        // #518: the owner did not answer before his deadline.
                        body.push("Le propriétaire n'a pas répondu à temps.");
                    }
                    newOffer = reader.a && searchActive();
                    break;
                case "CLOSED":
                    tone = "info";
                    title = "Offre close";
                    body.push("Le mandat ou l'annonce a changé avant la réponse : cette offre n'est plus valable.");
                    newOffer = false;
                    break;
            }
            return { title: title, body: body, tone: tone, forward: forward, transmit: transmit, received: received,
                newOffer: newOffer, draft: draftOffer };
        }

        // #543: one signature block per signer, the shipped .signature-qr inside a card; the same markup repeats for
        // every signed signature. The QR image alone is the link and its alt names the signer, so two blocks stay
        // distinct.
        var SIGNED_STATUSES = ["BUYER_SIGNED", "WITH_AGENT", "WITH_OWNER", "OWNER_APPROVED", "OWNER_REFUSED",
            "CLOSED_BY_ACCEPTANCE"];

        function signatureBlock(label) {
            var block = document.createElement("article");
            block.className = "signature card";
            var title = document.createElement("h3");
            title.className = "signature__title";
            title.textContent = label;
            block.appendChild(title);
            var box = document.createElement("div");
            box.className = "signature-qr";
            var code = document.createElement("a");
            code.className = "signature-qr__code";
            code.href = "#";
            var img = document.createElement("img");
            img.src = "../assets/images/qr-placeholder.svg";
            img.width = 96;
            img.height = 96;
            var name = record.legalName || record.buyerName || "Votre client";
            img.alt = "Vérifier la signature de " + name + " (QR code)";
            code.appendChild(img);
            box.appendChild(code);
            var lines = document.createElement("div");
            lines.className = "signature-qr__lines";
            lines.appendChild(paragraph(name, "signature__name"));
            lines.appendChild(paragraph("Signée le " + offerDateTime(record.decidedAt)));
            var hash = document.createElement("p");
            hash.appendChild(document.createTextNode("Hash\u00A0: "));
            var value = document.createElement("span");
            value.className = "hash";
            value.textContent = record.signatureHash || "";
            hash.appendChild(value);
            lines.appendChild(hash);
            box.appendChild(lines);
            block.appendChild(box);
            return block;
        }

        function renderSignatures() {
            // #629: no Signature section any more; the panels keep their own dates.
            if (!signatureList || !signatureSection) return;
            signatureList.textContent = "";
            if (SIGNED_STATUSES.indexOf(record.status) !== -1) {
                signatureList.appendChild(signatureBlock("Votre client"));
            }
            signatureSection.hidden = !signatureList.firstChild;
        }

        function renderSentDates(row) {
            if (record.status === "DRAFT") {
                row("Créée le", formatShortDate(record.createdAt));
                return;
            }
            // #520: a closed offer keeps its close facts in the panel's body; the dates list adds none.
            if (record.closedAt && record.status === "OWNER_APPROVED") {
                return;
            }
            // #518: the owner's expiry reads the transmission and the missed deadline, as the approved page does.
            if (record.status === "EXPIRED" && record.transmittedAt) {
                row("Transmise au propriétaire", offerDateTime(record.transmittedAt));
                row("Délai dépassé le", formatShortDate(record.ownerDeadline || record.expiredAt));
                return;
            }
            row("Envoyée au client", offerDateTime(record.sentAt));
            if (record.status === "AWAITING_BUYER") row("À signer avant le", formatShortDate(record.deadline));
            if (record.status === "BUYER_REFUSED") {
                row("Refusée le", offerDateTime(record.decidedAt));
                if (record.refusalComment) row("Précisions", "« " + record.refusalComment + " »");
            }
            // #515: the buyer did not sign before his deadline.
            if (record.status === "EXPIRED") row("Délai dépassé le", formatShortDate(record.deadline));
            if (record.status === "WITHDRAWN") row("Retirée le", offerDateTime(record.withdrawnAt));
            // #516: the handoff, the owner's answer and the competing closure add their own dates; the buyer's
            // signature is in the Signature section (#543).
            if (record.status === "WITH_AGENT") {
                row("Envoyée à l'agent du bien", offerDateTime(record.forwardedAt));
            }
            if (record.status === "WITH_OWNER") {
                row("Transmise au propriétaire", offerDateTime(record.transmittedAt || record.forwardedAt));
                // #518: the owner's seven-day deadline, a date only.
                row("Réponse attendue avant", formatShortDate(record.ownerDeadline));
            }
            if (record.status === "OWNER_APPROVED" ||
                record.status === "OWNER_REFUSED" || record.status === "CLOSED_BY_ACCEPTANCE") {
                row("Transmise au propriétaire", offerDateTime(record.transmittedAt || record.forwardedAt));
            }
            if (record.status === "OWNER_APPROVED") {
                row("Accord du propriétaire", offerDateTime(record.ownerApprovedAt));
            }
            if (record.status === "OWNER_REFUSED") {
                row(record.answeredBy === "OWNER_AGENT" ? "Refus relayé" : "Refus du propriétaire",
                    formatDate(record.answeredAt) + (record.rejectionReason ? " · " + reasonLabel(record) : ""));
                if (record.rejectionComment) row("Précisions", "« " + record.rejectionComment + " »");
            }
            if (record.status === "CLOSED_BY_ACCEPTANCE") {
                row("Fermée le", offerDateTime(record.closedAt));
                row("Motif", record.closeReason === "BUYER_ACCEPTED_OTHER_OFFER"
                    ? "Votre client a accepté une autre offre" : "Votre propriétaire a accepté une autre offre");
            }
        }

        function renderDates() {
            dates.textContent = "";
            function row(label, value) {
                if (!value) return;
                var item = document.createElement("div");
                item.className = "review__item";
                var dt = document.createElement("dt");
                dt.className = "review__term";
                dt.textContent = label;
                var dd = document.createElement("dd");
                dd.className = "review__value";
                if (value instanceof Node) {
                    dd.appendChild(value);
                } else {
                    dd.textContent = typeof value === "string" ? value : formatDate(value);
                }
                item.appendChild(dt);
                item.appendChild(dd);
                dates.appendChild(item);
            }
            // #515: a draft and the buyer's side of a sent offer read the approved rows.
            if (record.status === "DRAFT" || record.sentAt) {
                renderSentDates(row);
                return;
            }
            row("Créée le", record.createdAt);
            row("Envoyée à l'acheteur", record.submittedAt);
            row("Accord de l'acheteur", record.buyerApprovedAt);
            row("Transmise au propriétaire", record.forwardedAt);
            row("Réponse attendue avant",
                record.status === "EXPIRED" ? tightDate(formatVisitAt(record.expiresAt)) : null);
            row("Accord du propriétaire", record.ownerApprovedAt);
            if (record.status === "REJECTED" || record.status === "REJECTED_BY_BUYER") {
                row("Refusée le", record.answeredAt);
            }
            row("Retirée le", record.withdrawnAt);
        }

        function canResendBuyer() {
            return reader.a && record.status === "AWAITING_BUYER" && record.deadline &&
                record.deadline > Date.now();
        }

        function resendBuyerForm() {
            var form = document.createElement("form");
            form.method = "post";
            form.setAttribute("data-offer-resend-form", "");
            var button = document.createElement("button");
            button.type = "submit";
            button.className = "btn btn--outline";
            button.setAttribute("data-offer-resend", "");
            button.textContent = "Renvoyer l'e-mail";
            form.appendChild(button);
            form.addEventListener("submit", function (event) {
                event.preventDefault();
                if (button.getAttribute("aria-disabled") === "true") return;
                button.setAttribute("aria-disabled", "true");
                var url = new URL(window.location.href);
                url.searchParams.delete("flash");
                url.searchParams.set("outcome", "resent");
                window.location.href = url.toString();
            });
            return form;
        }

        function renderState() {
            if (!override) reader = offerReader(record, null);
            var liveTag = offerTag(record, reader);
            tagEl.textContent = liveTag[0];
            tagEl.className = "status-tag status-tag--" + liveTag[1];
            var content = stateContent();
            if (reader.admin) {
                content.forward = false;
                content.transmit = false;
                content.received = false;
                content.newOffer = false;
                content.draft = false;
            }
            var resend = canResendBuyer();
            var isAlert = content.tone !== "in-progress";
            stateBox.className = (isAlert ? "alert alert--" + content.tone : "mandate-panel") + " offer-state";
            stateBox.setAttribute("role", isAlert ? "status" : "region");
            var icons = $("[data-offer-state-icons]", stateBox);
            icons.hidden = !isAlert;
            $all("[data-offer-state-icon]", stateBox).forEach(function (icon) {
                if (icon.getAttribute("data-offer-state-icon") === content.tone) icon.removeAttribute("hidden");
                else icon.setAttribute("hidden", "");
            });
            stateTitle.textContent = content.title;
            stateBody.textContent = "";
            content.body.forEach(function (item) {
                if (typeof item === "string") stateBody.appendChild(paragraph(item));
                else if (item) stateBody.appendChild(item);
            });
            // The accepted offer names the mandate it closed, on the side this reader can open.
            if (record.status === "ACCEPTED") {
                if (reader.a && record.searchMandateId) {
                    stateBody.appendChild(linkParagraph("Le mandat de votre client est fermé.",
                        "../mandate.html?id=" + encodeURIComponent(record.searchMandateId), "Voir le mandat"));
                } else if (reader.b && record.listingMandateId) {
                    stateBody.appendChild(linkParagraph("Le mandat du bien est fermé.",
                        "../mandate.html?id=" + encodeURIComponent(record.listingMandateId) + "&listing=published",
                        "Voir le mandat du bien"));
                }
            }
            stateActions.textContent = "";
            stateActions.hidden = (!content.forward && !content.transmit && !content.received && !content.newOffer &&
                !resend) || (content.forward && forwarding);
            if (resend) stateActions.appendChild(resendBuyerForm());
            syncDraftActions(content.draft);
            syncForward(content.forward && forwarding);
            if (content.forward) {
                var forward = document.createElement("button");
                forward.type = "button";
                forward.className = "btn btn--primary";
                forward.setAttribute("data-offer-forward", "");
                forward.textContent = "Envoyer à l'agent du bien";
                forward.addEventListener("click", onForward);
                stateActions.appendChild(forward);
            }
            if (content.received) {
                var received = document.createElement("a");
                received.className = "btn btn--primary";
                received.setAttribute("data-offer-received", "");
                received.href = "show.html?state=to-send-own" + backQuery;
                received.textContent = "Ouvrir l'offre reçue";
                stateActions.appendChild(received);
            }
            if (content.transmit) {
                var transmit = document.createElement("button");
                transmit.type = "button";
                transmit.className = "btn btn--primary";
                transmit.setAttribute("data-offer-transmit", "");
                transmit.textContent = "Transmettre au propriétaire";
                transmit.addEventListener("click", onTransmit);
                stateActions.appendChild(transmit);
            }
            if (content.newOffer) {
                var again = document.createElement("a");
                again.className = "btn btn--primary";
                again.href = "new.html?mandate=" + encodeURIComponent(record.searchMandateId) +
                    "&match=" + encodeURIComponent(record.matchId) + backQuery;
                again.textContent = "Faire une nouvelle offre";
                stateActions.appendChild(again);
            }
            // #520: a closed offer has no action left but the closed mandate's record. A fall-through (#519) is not
            // a close: both mandates are active again, so it keeps only its new-offer action.
            if (record.status === "OWNER_APPROVED" && record.closedAt && record.closeReason !== "FALL_THROUGH") {
                var closedMandate = document.createElement("a");
                closedMandate.className = "btn btn--outline";
                closedMandate.href = closedMandateHref();
                closedMandate.textContent = "Voir le mandat fermé";
                stateActions.appendChild(closedMandate);
                stateActions.hidden = false;
            }
            renderDates();
            renderSignatures();
            syncEnding();
            syncClose();
            syncPrototype();
            // #629: the relayed refusal is gone; a refusal relayed before still reads in the dates list.
            if (refusal && declineForm && refusalOpen) {
                refusal.hidden = true;
                declineForm.hidden = true;
            }
        }

        function canEnd() {
            if (record.status === "AWAITING_BUYER" || record.status === "BUYER_SIGNED") {
                return reader.a && offerWithdrawable(record);
            }
            return reader.a && (record.status === "DRAFT" || record.status === "PENDING_BUYER" ||
                record.status === "SUBMITTED" || record.status === "PENDING_OWNER" ||
                record.status === "WITH_AGENT");
        }

        var draftActions = $("[data-offer-draft-actions]");
        function syncDraftActions(open) {
            draftActions.hidden = !open;
            if (!open) return;
            $("[data-offer-edit]", draftActions).href = "new.html?offer=" + encodeURIComponent(record.id) + backQuery;
        }
        draftActions.addEventListener("submit", function (event) {
            event.preventDefault();
            var submit = $("[data-offer-send]", draftActions);
            if (submit.getAttribute("aria-disabled") === "true") return;
            submit.setAttribute("aria-disabled", "true");
            var now = Date.now();
            record.status = "AWAITING_BUYER";
            record.sentAt = now;
            record.deadline = now + OFFER_BUYER_TTL_DAYS * DAY_MS;
            saveOfferRecord(record);
            window.location.href = "show.html?id=" + encodeURIComponent(record.id) + "&outcome=sent" + backQuery;
        });

        // #516 / #628: the hand-off's confirmation, in the signed state's panel. Production renders it server-side
        // on ?forward=1 and posts it; here the action opens it in place and the submit runs the same simulation.
        var forwardForm = $("[data-offer-forward-form]");
        function syncForward(open) {
            forwardForm.hidden = !open;
            if (!open) return;
            $("[data-offer-forward-back]", forwardForm).href = "show.html?state=signed" + backQuery;
        }
        forwardForm.addEventListener("submit", function (event) {
            event.preventDefault();
            var submit = $("[data-offer-forward-submit]", forwardForm);
            if (submit.getAttribute("aria-disabled") === "true") return;
            submit.setAttribute("aria-disabled", "true");
            submit.textContent = "Envoi…";
            window.setTimeout(function () {
                var own = !!record.selfB;
                record.forwardedAt = Date.now();
                transition({ status: own ? "WITH_OWNER" : "WITH_AGENT", transmittedAt: own ? Date.now() : null },
                    own ? "Offre transmise au propriétaire." : "Offre envoyée à l'agent du bien.");
            }, 600);
        });

        function syncEnding() {
            var possible = canEnd();
            ending.hidden = !possible;
            if (!possible) {
                endingForm.hidden = true;
                endingButtons.hidden = false;
                endingLead.hidden = false;
                return;
            }
            var draft = record.status === "DRAFT";
            // #515: the withdrawal of an offer the buyer has, or has signed.
            var buyerText = record.status === "BUYER_SIGNED"
                ? "La signature de votre client tombera avec l'offre, et d'autres conditions demanderont une nouvelle offre. Définitif."
                : record.status === "WITH_AGENT"
                    ? "L'agent du bien ne pourra plus la transmettre au propriétaire, et d'autres conditions demanderont une nouvelle offre. Définitif."
                    : "Le lien de votre client ne permettra plus de la signer, et d'autres conditions demanderont une nouvelle offre. Définitif.";
            endingOpen.textContent = draft ? "Supprimer le brouillon" : "Retirer l'offre";
            // #527: the danger zone's heading names the action and stays when the confirmation opens.
            endingTitle.textContent = draft ? "Supprimer le brouillon" : "Retirer l'offre";
            endingLead.textContent = draft
                ? "Le brouillon et ses conditions seront supprimés, sans retour possible."
                : "L'offre s'arrêtera ici, sans retour possible : d'autres conditions demanderont une nouvelle offre.";
            endingText.textContent = draft
                ? "Le brouillon " + record.id + " sera supprimé et le bien pourra recevoir une autre offre. Définitif."
                : record.status === "AWAITING_BUYER" || record.status === "BUYER_SIGNED" ||
                    record.status === "WITH_AGENT" ? buyerText
                    : "Le propriétaire n'aura pas à répondre, et d'autres conditions demanderont une nouvelle offre avec " +
                    "un nouvel accord de votre client. Définitif.";
            endingSubmit.textContent = draft ? "Supprimer le brouillon" : "Retirer l'offre";
        }

        // #520: the accepted offer's close, in the Fin de l'offre zone: the action, the server-rendered confirmation
        // (full price, offer number, listing) and the submit's busy render. Only the search mandate's agent closes.
        var closeSection = $("[data-offer-close]");
        var closeBusySection = $("[data-offer-close-busy]");
        var closeButtons = $("[data-offer-close-buttons]", closeSection);
        var closeOpen = $("[data-offer-close-open]", closeSection);
        var closeLead = $("[data-offer-close-lead]", closeSection);
        var closeForm = $("[data-offer-close-form]", closeSection);
        var closeSubmit = $("[data-offer-close-submit]", closeForm);
        // #519: the fall-through's confirmation, in the same Fin de l'offre zone, and its busy render. The approved
        // over-1 000 sample keeps its crafted Précisions (the server checks a crafted post too).
        var SANS_SUITE_LONG_COMMENT = "Le dossier de prêt a été refusé par la banque le 19 décembre 2026. Le client avait pourtant fourni tous ses bulletins de paie et son accord de principe, mais l'établissement a demandé un apport supplémentaire que le client ne peut pas réunir avant la fin du mois. Nous avons cherché une autre banque pendant plusieurs jours, sans succès : les délais de traitement dépassent la date de disponibilité du bien et le propriétaire ne souhaite pas attendre davantage. Le client renonce donc à l'appartement et préfère reporter sa recherche au mois de janvier, le temps de reconstituer son apport. Il a visité deux autres biens avec le même budget et souhaite que nous le recontactions à ce moment-là. Le propriétaire a été informé par l'agent du bien et confirme qu'il remettra l'appartement en location dès aujourd'hui. Aucun autre engagement n'a été pris entre les parties, et le client ne demande pas de remboursement puisque aucun versement n'a été effectué. Il souhaite garder le lien avec notre agence et remercie le propriétaire pour sa compréhension. Nous restons disponibles pour une nouvelle offre dès que sa situation financière sera stabilisée.";
        var sansSuiteSection = $("[data-offer-sans-suite-form]", closeSection);
        var sansSuiteOpenButton = $("[data-offer-sans-suite-open]", closeSection);
        var sansSuiteSummary = $("[data-offer-sans-suite-summary]", sansSuiteSection);
        var sansSuiteSummaryList = $("[data-offer-sans-suite-summary-list]", sansSuiteSection);
        var sansSuiteReasonGroup = $("[data-offer-sans-suite-reason-group]", sansSuiteSection);
        var sansSuiteReasons = $all('input[name="reason"]', sansSuiteSection);
        var sansSuiteReasonError = $("#sansSuiteReason-error", sansSuiteSection);
        var sansSuiteComment = $("[data-offer-sans-suite-comment]", sansSuiteSection);
        var sansSuiteCommentError = $("#sansSuiteComment-error", sansSuiteSection);
        var sansSuiteCounter = $("[data-offer-sans-suite-counter]", sansSuiteSection);
        var sansSuiteSubmit = $("[data-offer-sans-suite-submit]", sansSuiteSection);
        var sansSuiteBusySection = $("[data-offer-sans-suite-busy]");
        var closeFormOpen = false;
        var sansSuiteFormOpen = sansSuiteRequested || !!sansSuiteError;

        function canClose() {
            return reader.a && record.status === "OWNER_APPROVED" && !record.closedAt;
        }

        // The closed record this prototype keeps for each side and deal type (mandate.html samples).
        function closedMandateHref() {
            if (sale) {
                return reader.a ? "../mandate.html?id=304&state=closed-sale"
                    : "../mandate.html?id=301&state=closed-sale";
            }
            return reader.a ? "../mandate.html?id=313&state=closed" : "../mandate.html?id=314&state=closed";
        }

        // The two in-place confirmations share the zone: at most one is open, and the action row makes way for it.
        function syncCloseForms() {
            sansSuiteSection.hidden = !sansSuiteFormOpen;
            closeForm.hidden = !closeFormOpen;
            var chosen = closeFormOpen || sansSuiteFormOpen;
            closeButtons.hidden = chosen;
            closeLead.hidden = chosen;
            closeOpen.setAttribute("aria-expanded", closeFormOpen ? "true" : "false");
            sansSuiteOpenButton.setAttribute("aria-expanded", sansSuiteFormOpen ? "true" : "false");
        }

        function openCloseForm() {
            closeFormOpen = true;
            sansSuiteFormOpen = false;
            syncCloseForms();
            closeSubmit.focus();
        }

        function openSansSuiteForm() {
            closeFormOpen = false;
            sansSuiteFormOpen = true;
            syncCloseForms();
            sansSuiteReasons[0].focus();
        }

        function syncClose() {
            var possible = canClose();
            var busy = closeBusy || sansSuiteBusy;
            closeSection.hidden = !possible || busy;
            closeBusySection.hidden = !possible || !closeBusy;
            sansSuiteBusySection.hidden = !possible || !sansSuiteBusy;
            if (!possible) return;
            var price = offerAmount(record, false);
            var word = sale ? "vente" : "location";
            var priceWord = sale ? "prix" : "loyer";
            closeLead.textContent = "Clôturer ferme les deux mandats au " + priceWord +
                " de l'offre, sans retour possible.";
            closeOpen.textContent = "Clôturer la " + word;
            $("[data-offer-close-number]", closeSection).textContent = offerNumber(record.id);
            $("[data-offer-close-listing]", closeSection).textContent = record.listingId;
            $("[data-offer-close-price-label]", closeSection).textContent =
                sale ? "Prix de clôture" : "Loyer de clôture";
            $("[data-offer-close-price]", closeSection).textContent = price;
            $("[data-offer-close-text]", closeSection).textContent = "Clôturer la " + word + " ? Les deux mandats " +
                "se fermeront au " + priceWord + " de " + price + ", l'annonce n°\u00A0" + record.listingId +
                " sera retirée du marché et ses visites en cours annulées.";
            $("[role=status]", closeBusySection).textContent = "Clôture de la " + word + " en cours.";
            $("[role=status]", sansSuiteBusySection).textContent = "Déclaration Sans suite" +
                (sale ? " de la vente" : "") + " en cours.";
            closeForm.action = "show.html?id=" + encodeURIComponent(record.id) + "&state=" +
                (sale ? "closed-sale" : "closed") + "&flash=" + (sale ? "sale-closed" : "closed") + backQuery;
            if (closeRequested) {
                closeRequested = false;
                openCloseForm();
            } else if (sansSuiteRequested) {
                sansSuiteRequested = false;
                openSansSuiteForm();
            } else {
                syncCloseForms();
            }
        }

        closeOpen.addEventListener("click", openCloseForm);
        $("[data-offer-close-cancel]", closeForm).addEventListener("click", function () {
            closeFormOpen = false;
            syncCloseForms();
            closeOpen.focus();
        });
        closeForm.addEventListener("submit", function (event) {
            event.preventDefault();
            if (closeSubmit.getAttribute("aria-disabled") === "true") return;
            closeSubmit.setAttribute("aria-disabled", "true");
            closeSection.hidden = true;
            closeBusySection.hidden = false;
            window.setTimeout(function () {
                // The deal's close, recorded on the offer (its status stays OWNER_APPROVED); the closed state's own
                // URL carries it, so the other samples stay untouched by a review.
                record.closedAt = Date.now();
                record.ownerApprovedAt = record.ownerApprovedAt || record.closedAt;
                window.location.href = "show.html?id=" + encodeURIComponent(record.id) + "&state=" +
                    (sale ? "closed-sale" : "closed") + "&flash=" + (sale ? "sale-closed" : "closed") + backQuery;
            }, 600);
        });

        function counterText(n) {
            return String(n).replace(/\B(?=(\d{3})+(?!\d))/g, "\u00A0") + " / 1\u00A0000";
        }

        function updateSansSuiteCounter() {
            sansSuiteCounter.textContent = counterText(sansSuiteComment.value.length);
        }

        function showSansSuiteErrors(errors) {
            sansSuiteSummaryList.textContent = "";
            errors.forEach(function (item) {
                setFieldError(item.input, item.error, item.message);
                var li = document.createElement("li");
                var link = document.createElement("a");
                link.href = "#" + item.id;
                link.textContent = item.summary;
                li.appendChild(link);
                sansSuiteSummaryList.appendChild(li);
            });
            sansSuiteSummary.hidden = false;
            sansSuiteSummary.focus();
        }

        // The confirmation's checks, as the server's: a reason is required, the Précisions are 1 000 at most.
        function sansSuiteErrors() {
            var errors = [];
            if (!$('input[name="reason"]:checked', sansSuiteSection)) {
                errors.push({ id: "sansSuiteReason", input: sansSuiteReasonGroup, error: sansSuiteReasonError,
                    summary: "La raison", message: "Indiquez la raison de la fin de l'offre." });
            }
            if (sansSuiteComment.value.length > 1000) {
                errors.push({ id: "sansSuiteComment", input: sansSuiteComment, error: sansSuiteCommentError,
                    summary: "Les précisions", message: "Les précisions dépassent 1 000 caractères." });
            }
            return errors;
        }

        sansSuiteOpenButton.addEventListener("click", openSansSuiteForm);
        sansSuiteComment.addEventListener("input", updateSansSuiteCounter);
        $("[data-offer-sans-suite-cancel]", sansSuiteSection).addEventListener("click", function () {
            sansSuiteFormOpen = false;
            sansSuiteSummary.hidden = true;
            setFieldError(sansSuiteReasonGroup, sansSuiteReasonError, null);
            setFieldError(sansSuiteComment, sansSuiteCommentError, null);
            syncCloseForms();
            sansSuiteOpenButton.focus();
        });
        sansSuiteSection.addEventListener("submit", function (event) {
            event.preventDefault();
            if (sansSuiteSubmit.getAttribute("aria-disabled") === "true") return;
            var errors = sansSuiteErrors();
            if (errors.length) {
                showSansSuiteErrors(errors);
                return;
            }
            sansSuiteSubmit.setAttribute("aria-disabled", "true");
            closeSection.hidden = true;
            sansSuiteBusySection.hidden = false;
            window.setTimeout(function () {
                // The fall-through: the offer keeps its accepted status and records its end; both mandates are
                // approved again (nothing is closed), so the result page only reads the declaration.
                record.closedAt = Date.now();
                record.closeReason = "FALL_THROUGH";
                record.fallThroughReason = $('input[name="reason"]:checked', sansSuiteSection).value;
                record.fallThroughComment = sansSuiteComment.value.trim();
                saveOfferRecord(record);
                window.location.href = "show.html?id=" + encodeURIComponent(record.id) +
                    "&state=sans-suite&flash=sans-suite" + backQuery;
            }, 600);
        });

        // The prototype's two approvals, marked as such: the customers answer on the e-signature portal.
        function syncPrototype() {
            if (reader.admin) {
                prototypeBox.hidden = true;
                return;
            }
            // #515: the buyer signs, refuses or lets the deadline pass on the e-signature portal.
            var awaiting = record.status === "AWAITING_BUYER" && reader.a;
            buyerSign.hidden = !awaiting;
            buyerRefuse.hidden = !awaiting;
            buyerExpire.hidden = !awaiting;
            if (awaiting) {
                prototypeBox.hidden = false;
                buyerApprove.hidden = true;
                ownerApprove.hidden = true;
                $("[data-offer-prototype-text]").textContent =
                    "Votre client signe ou refuse depuis le portail de signature, hors de cette page.";
                return;
            }
            var showBuyerDemo = record.status === "PENDING_BUYER" && reader.a;
            var showOwnerDemo = record.status === "PENDING_OWNER";
            prototypeBox.hidden = !showBuyerDemo && !showOwnerDemo;
            buyerApprove.hidden = !showBuyerDemo;
            ownerApprove.hidden = !showOwnerDemo;
            if (showBuyerDemo) {
                $("[data-offer-prototype-text]").textContent =
                    "Votre client approuve ou refuse depuis le portail de signature, hors de cette page.";
            } else if (showOwnerDemo) {
                $("[data-offer-prototype-text]").textContent =
                    "Le propriétaire approuve ou refuse depuis le portail de signature, hors de cette page.";
            }
        }

        function canRelay() {
            // #516: B may relay the owner's refusal from the handoff or once the owner has the offer.
            return record.status === "SUBMITTED" || record.status === "PENDING_OWNER" ||
                record.status === "WITH_AGENT" || record.status === "WITH_OWNER";
        }

        function showDecline(show) {
            if (!declineForm || !refusalOpen) return;
            declineForm.hidden = !show;
            refusalOpen.setAttribute("aria-expanded", show ? "true" : "false");
            if (show) {
                var first = $('input[name="rejectionReason"]', declineForm);
                if (first) first.focus();
            } else {
                refusalOpen.focus();
            }
        }

        // The terms, in full: this sheet is the offer both customers approve, not a card.
        var terms = $("[data-offer-terms]");
        terms.textContent = "";
        function term(label, value) {
            if (!value) return;
            var item = document.createElement("div");
            item.className = "review__item";
            var dt = document.createElement("dt");
            dt.className = "review__term";
            dt.textContent = label;
            var dd = document.createElement("dd");
            dd.className = "review__value" + (label === "Commentaire" ? " review__multiline" : "");
            dd.textContent = value;
            item.appendChild(dt);
            item.appendChild(dd);
            terms.appendChild(item);
        }
        // #629: the buyer is named in Les parties above, never in Conditions de l'offre.
        term(sale ? "Prix" : "Loyer mensuel", offerAmount(record, false));
        if (!sale) {
            term("Avance", record.advanceRent ? record.advanceRent + " mois" : "Aucune");
            term("Caution", record.securityDeposit ? record.securityDeposit + " mois" : "Aucune");
            term("Durée du bail", record.leaseTerm ? record.leaseTerm + " mois" : "");
        } else if (record.depositAmount > 0) {
            term("Arrhes", formatAmount(record.depositAmount) + "\u00A0FCFA");
        }
        term("Commentaire", record.comment);

        // #629: Les parties above Conditions: seller, seller's agent, buyer, buyer's agent — the signed-in agent
        // omitted (both on own inventory); the customers always show.
        var partiesList = $("[data-offer-parties-list]");
        if (partiesList) {
            var ownInventory = record.selfA && record.selfB && !reader.admin;
            var partyRows = [{role: sale ? "Vendeur" : "Propriétaire", name: sale ? "M. Etoundi" : "Mme Ngo Bassong"}];
            if (!ownInventory && (reader.a || reader.admin)) {
                partyRows.push({role: sale ? "Agent du vendeur" : "Agent du propriétaire",
                    name: "Marlyse Tchana", whatsapp: "https://wa.me/237677123456"});
            }
            partyRows.push({role: sale ? "Acheteur" : "Locataire", name: record.buyerName});
            if (!ownInventory && (reader.b || reader.admin)) {
                partyRows.push({role: "Agent de l'acheteur", name: "Clarisse Mbarga",
                    whatsapp: "https://wa.me/237677123458"});
            }
            offerPartiesList(partiesList, partyRows);
        }

        var documents = $("[data-offer-documents]");
        var documentsEmpty = $("[data-offer-documents-empty]");
        var documentCount = (record.documents || []).length;
        documents.textContent = "";
        (record.documents || []).forEach(function (doc) {
            var li = document.createElement("li");
            var type = document.createElement("span");
            type.className = "offer-documents__type";
            type.textContent = OFFER_DOCUMENT_TYPES[doc.type] || OFFER_DOCUMENT_TYPES.OTHER;
            li.appendChild(type);
            if (doc.title && doc.title !== type.textContent) {
                var title = document.createElement("span");
                title.className = "offer-documents__title";
                title.textContent = doc.title;
                li.appendChild(title);
            }
            documents.appendChild(li);
        });
        documents.hidden = !documentCount;
        documentsEmpty.hidden = !!documentCount;

        function transition(changes, message) {
            Object.keys(changes).forEach(function (key) {
                record[key] = changes[key];
            });
            saveOfferRecord(record);
            renderState();
            showFlash(message);
        }

        // #516: A hands the offer to the listing's agent, or straight to the owner on its own inventory.
        function onForward() {
            var button = $("[data-offer-forward]", stateActions);
            if (!button || button.getAttribute("aria-disabled") === "true") return;
            // #628: step 1 opens the confirmation in place; the form's submit runs the hand-off.
            forwarding = true;
            renderState();
            var title = $("#forward-title");
            if (title) title.focus();
        }

        // #516: B (or A on its own inventory) transmits the offer to the owner. No deadline is set in this slice.
        function onTransmit() {
            var button = $("[data-offer-transmit]", stateActions);
            if (!button || button.getAttribute("aria-disabled") === "true") return;
            button.setAttribute("aria-disabled", "true");
            button.textContent = "Transmission…";
            window.setTimeout(function () {
                record.transmittedAt = Date.now();
                transition({ status: "WITH_OWNER" }, "Offre transmise au propriétaire.");
            }, 600);
        }

        // #515: the buyer's three answers, simulated (the e-signature portal records them).
        buyerSign.addEventListener("click", function () {
            if (record.status !== "AWAITING_BUYER") return;
            transition({ status: "BUYER_SIGNED", decidedAt: Date.now(), legalName: record.buyerName,
                signatureHash: "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd" },
            "Votre client a signé l'offre.");
        });
        buyerRefuse.addEventListener("click", function () {
            if (record.status !== "AWAITING_BUYER") return;
            transition({ status: "BUYER_REFUSED", decidedAt: Date.now(),
                refusalComment: "Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA." },
            "Votre client a refusé l'offre.");
        });
        buyerExpire.addEventListener("click", function () {
            if (record.status !== "AWAITING_BUYER") return;
            transition({ status: "EXPIRED", deadline: Date.now() - 1, expiredAt: Date.now() },
                "Votre client n'a pas signé à temps.");
        });

        $("[data-offer-buyer-approve]").addEventListener("click", function () {
            if (record.status !== "PENDING_BUYER") return;
            transition({ status: "SUBMITTED", buyerApprovedAt: Date.now() },
                "Votre client a approuvé l'offre. L'agent du bien la reçoit.");
        });

        $("[data-offer-owner-approve]").addEventListener("click", function () {
            if (record.status !== "PENDING_OWNER") return;
            var now = Date.now();
            record.ownerApprovedAt = now;
            record.answeredAt = now;
            record.answeredBy = "OWNER";
            record.status = "ACCEPTED";
            saveOfferRecord(record);
            closeDealOnOffer(record);
            renderState();
            showFlash("Offre acceptée : le mandat est clôturé et l'annonce retirée du marché.");
        });

        // #629: no relayed refusal any more (the form is gone); the block stays guarded for older samples.
        if (declineForm) {
        var declineSubmit = $("[data-offer-decline-submit]", declineForm);
        var reasonError = $("#rejectionReason-error", declineForm);
        var reasons = $all('input[name="rejectionReason"]', declineForm);
        // The group, not one radio: the error's text and border belong to the four options (the wizards' pattern).
        var reasonGroup = reasons[0].closest(".choices");
        reasons.forEach(function (radio) {
            radio.addEventListener("change", function () {
                setFieldError(reasonGroup, reasonError, null);
            });
        });
        $("[data-offer-decline-cancel]", declineForm).addEventListener("click", function () {
            showDecline(false);
        });
        declineForm.addEventListener("submit", function (event) {
            event.preventDefault();
            var reason = $('input[name="rejectionReason"]:checked', declineForm);
            if (!reason) {
                setFieldError(reasonGroup, reasonError, "Choisissez la raison du refus.");
                reasons[0].focus();
                return;
            }
            declineSubmit.setAttribute("aria-disabled", "true");
            declineSubmit.textContent = "Enregistrement…";
            window.setTimeout(function () {
                record.rejectionReason = reason.value;
                record.rejectionComment = $("#rejectionComment", declineForm).value.trim();
                record.answeredAt = Date.now();
                record.answeredBy = "OWNER_AGENT";
                // #516: a relayed refusal marks the owner's referee; the legacy #487 states keep their own symbol.
                var relayed = record.status === "WITH_AGENT" || record.status === "WITH_OWNER";
                if (relayed) record.relayedBy = "Marlyse Tchana";
                transition({ status: relayed ? "OWNER_REFUSED" : "REJECTED" },
                    "Refus déclaré. L'agent de l'acheteur est prévenu.");
            }, 600);
        });

        }
        // Withdraw (or delete a draft): a confirmation, named on its button, never a confirm().
        endingOpen.addEventListener("click", function () {
            endingButtons.hidden = true;
            endingLead.hidden = true;
            endingOpen.setAttribute("aria-expanded", "true");
            endingForm.hidden = false;
            endingSubmit.focus();
        });
        $("[data-offer-ending-cancel]", endingForm).addEventListener("click", function () {
            endingForm.hidden = true;
            endingButtons.hidden = false;
            endingLead.hidden = false;
            endingOpen.setAttribute("aria-expanded", "false");
            endingOpen.focus();
        });
        endingForm.addEventListener("submit", function (event) {
            event.preventDefault();
            endingSubmit.setAttribute("aria-disabled", "true");
            if (record.status === "DRAFT") {
                var all = offerRecords();
                all[record.id] = { id: record.id, deleted: true };
                store.set(KEYS.offers, JSON.stringify(all));
                window.location.href = origin
                    ? "../" + originWithQuery(origin, "offer", "deleted")
                    : "../mandate.html?id=" + encodeURIComponent(record.searchMandateId) + "&offer=deleted#matches-title";
                return;
            }
            endingSubmit.textContent = "Retrait…";
            window.setTimeout(function () {
                record.withdrawnAt = Date.now();
                transition({ status: "WITHDRAWN" }, record.sentAt ? "Offre retirée."
                    : "Offre retirée. Le propriétaire n'aura pas à répondre.");
            }, 600);
        });

        // #516: a competing offer closed by an acceptance shows only its reason and facts; the sheet belongs to the
        // accepted offer, not to this one.
        // #629: a competing closure keeps Les parties and L'annonce; only Conditions and Documents belong to
        // the accepted offer.
        $all('[aria-labelledby="offer-terms-title"], [aria-labelledby="offer-documents-title"]').forEach(function (section) {
            section.hidden = record.status === "CLOSED_BY_ACCEPTANCE";
        });
        renderState();
        // #519: the validation samples re-render the confirmation with the answers kept (the server's own
        // re-render, pre-rendered here): the reason missing, or the crafted Précisions over 1 000.
        updateSansSuiteCounter();
        if (sansSuiteError === "reason") {
            sansSuiteComment.value = "Le client attend encore la réponse de sa banque.";
            updateSansSuiteCounter();
            showSansSuiteErrors(sansSuiteErrors());
        } else if (sansSuiteError === "comment") {
            sansSuiteComment.value = SANS_SUITE_LONG_COMMENT;
            $('input[name="reason"][value="FINANCING_DECLINED"]', sansSuiteSection).checked = true;
            updateSansSuiteCounter();
            showSansSuiteErrors(sansSuiteErrors());
        }
        if ((params.get("decline") === "1" || alias.decline === "1") && reader.b && canRelay()) showDecline(true);
        // #515: ?withdraw=1#withdraw-title opens the withdrawal's confirmation in the danger zone.
        if (params.get("withdraw") === "1" && !ending.hidden && record.status !== "DRAFT") {
            endingButtons.hidden = true;
            endingLead.hidden = true;
            endingOpen.setAttribute("aria-expanded", "true");
            endingForm.hidden = false;
        }
    }

    /* ---------- offer/new.html — write and save a draft (#514) ---------- */

    // PROTOTYPE: the accepted match's listing may have left the market; ?listing=unpublished opens the locked view.
    // #731: a match whose listing is closed (or unreadable) never takes a new offer.
    function listingUnpublished(match) {
        if (new URLSearchParams(window.location.search).get("listing") === "unpublished") return true;
        if (matchListingClosed(match)) return true;
        var listingMandate = match ? listingMandateOf(match.listingId) : null;
        var listing = listingMandate ? listingOf(listingMandate) : null;
        return !!listing && listing.status !== "PUBLISHED";
    }

    function initOfferNew() {
        var params = new URLSearchParams(window.location.search);
        var editId = params.get("offer");
        var record = editId ? offerRecord(editId) : null;
        var mandateId = record ? record.searchMandateId : params.get("mandate");
        var matchId = record ? record.matchId : params.get("match");
        var locked = $("[data-offer-form-locked]");
        var page = $("[data-offer-form]");
        var form = $("[data-offer-form]", page);
        var back = $("[data-back-link]");
        var cancelLink = $("[data-cancel-link]");
        var origin = backOrigin(params.get("back"));
        var backQuery = origin ? "&back=" + encodeURIComponent(origin.value) : "";
        var mandateHref = origin
            ? "../" + origin.value
            : "../mandate.html?id=" + encodeURIComponent(mandateId || "") + "#matches-title";
        back.href = mandateHref;
        cancelLink.href = mandateHref;
        if (origin && origin.kind === "home") back.textContent = "← Accueil";

        function lock(title, text, linkLabel, linkHref) {
            page.hidden = true;
            locked.hidden = false;
            document.title = title + " — Ndopify Partner Central";
            $("[data-offer-form-locked-title]").textContent = title;
            $("[data-offer-form-locked-text]").textContent = text;
            var link = $("[data-offer-form-locked-link]");
            link.hidden = !linkLabel;
            if (linkLabel) {
                link.textContent = linkLabel;
                link.href = linkHref;
            }
        }

        if (record && record.status !== "DRAFT") {
            lock("Cette offre n'est plus modifiable", "Une offre envoyée ne change plus : retirez-la et faites-en une nouvelle.",
                "Voir l'offre", "show.html?id=" + encodeURIComponent(record.id) + backQuery);
            return;
        }
        if (record && !record.selfA) {
            lock("Cette offre n'est pas la vôtre", "Vous ne modifiez que les offres de vos propres mandats.",
                "Voir l'offre", "show.html?id=" + encodeURIComponent(record.id) + backQuery);
            return;
        }
        if (!ownsMandate(mandateId) || !MANDATES[mandateId]) {
            lock("Ce mandat n'est pas disponible", "Vous ne faites une offre que pour le client d'un de vos mandats.",
                "Retour à l'espace agent", "../index.html#mandates-title");
            return;
        }
        var sale = isSale(mandateId);
        if (stateOf(mandateId).status !== "APPROVED") {
            lock("Le mandat n'est pas actif",
                "Le mandat doit être signé par votre client avant de pouvoir enregistrer une offre. Envoyez-lui le " +
                "contrat, puis revenez ici.", "Voir le mandat", mandateHref);
            return;
        }
        var match = acceptedMatchOf(mandateId, matchId);
        if (!match) {
            lock("Ce bien n'est pas accepté",
                "Votre client doit avoir accepté ce bien avant que vous puissiez faire une offre. Une offre ne peut " +
                "être faite que sur un bien correspondant que votre client a accepté.",
                "Retour au suivi des correspondances", mandateHref);
            return;
        }
        // #556: the sample's listing is under offer (the server refuses a new offer with LISTING_UNDER_OFFER).
        if (params.get("listing") === "under-offer") {
            lock("Ce bien est sous offre", "L'annonce reste visible et visitable, mais n'accepte plus d'offres.",
                "Retour au suivi des correspondances", mandateHref);
            return;
        }
        if (listingUnpublished(match)) {
            lock("Ce bien n'est plus publié",
                "L'annonce n° " + match.listingId + " a été retirée du marché : aucune offre ne peut être faite sur ce " +
                "bien. Votre client peut accepter un autre bien correspondant.",
                "Retour au suivi des correspondances", mandateHref);
            return;
        }
        var open = openOfferOfMatch(match.id);
        if (open && (!record || open.id !== record.id)) {
            lock("Offre déjà faite",
                "Votre mandat a déjà l'offre n° " + offerNumber(open.id) + " sur ce bien. Ouvrez-la pour la " +
                "modifier, ou supprimez-la pour faire une nouvelle offre sur ce même bien.",
                "Voir l'offre", "show.html?id=" + encodeURIComponent(open.id) + backQuery);
            return;
        }

        // A refused submit came back here with the server's code and the answers below; never a lost form.
        var FORM_ERRORS = {
            OFFER_ALREADY_OPEN:
                "Une offre est déjà en cours sur ce bien. Suivez-la ou retirez-la avant d'en faire une autre.",
            LISTING_NOT_PUBLISHED:
                "Ce bien n'est plus publié : l'offre ne peut pas être envoyée.",
            MANDATE_NOT_APPROVED:
                "Le mandat de votre client n'est plus actif : l'offre ne peut pas être envoyée.",
            OFFER_BUYER_EMAIL_MISSING:
                "Votre client n'a pas d'adresse e-mail : ajoutez-la à son profil avant d'envoyer l'offre.",
            OFFER_PARTY_MEMBERSHIP_CONFLICT:
                "L'adresse e-mail de votre client est déjà utilisée par un autre compte : corrigez-la avant d'envoyer l'offre."
        };
        var serverError = FORM_ERRORS[params.get("error")];
        if (serverError) {
            $("[data-offer-form-error-text]").textContent = serverError;
            $("[data-offer-form-error]").hidden = false;
        }

        var defaults = offerDefaults(match, mandateId);
        var terms = record || {
            price: defaults.price, advanceRent: defaults.advanceRent, securityDeposit: defaults.securityDeposit,
            leaseTerm: defaults.leaseTerm, depositAmount: null, comment: "",
            documents: defaults.documents
        };
        document.title = (record ? "Modifier l'offre" : "Faire une offre") + " — Ndopify Partner Central";
        if (!record) $(".page-intro h1", page).textContent = "Faire une offre";
        $("[data-offer-form-meta]").textContent = offerPropertyLine({
            property: defaults.property, listingId: match.listingId
        });
        if (sale) applyDealWording(true, form);
        // #591: Le bien is a section title over its value; the asking figures sit beside their fields below.
        $("[data-offer-property]").textContent =
            (PROPERTY_TYPE_LABELS[defaults.property.type] || defaults.property.type) + " · " +
            defaults.property.neighbourhood + " · " + defaults.property.city;

        // The month selects: 0 says "none" in words, as the wizards' duration fields do.
        function fillMonths(select, noneLabel) {
            select.textContent = "";
            var none = document.createElement("option");
            none.value = "0";
            none.textContent = noneLabel;
            select.appendChild(none);
            for (var n = 1; n <= 24; n++) {
                var option = document.createElement("option");
                option.value = String(n);
                option.textContent = n + (n === 1 ? " mois" : " mois");
                select.appendChild(option);
            }
        }
        var advance = $("[data-advance]", form);
        var deposit = $("[data-security-deposit]", form) || $("#securityDeposit", form);
        fillMonths(advance, "Pas d'avance");
        fillMonths(deposit, "Pas de caution");
        var lease = $("[data-lease-term]", form);
        lease.textContent = "";
        var choose = document.createElement("option");
        choose.value = "";
        choose.textContent = "Choisissez une durée";
        lease.appendChild(choose);
        for (var m = 1; m <= 12; m++) {
            var option = document.createElement("option");
            option.value = String(m);
            option.textContent = m + " mois";
            lease.appendChild(option);
        }

        var rent = $("#rent", form);
        var price = $("#price", form);
        var depositAmount = $("#depositAmount", form);
        var comment = $("[data-comment]", form);
        var counter = $("[data-comment-counter]", form);
        bindAmount(rent);
        bindAmount(price);
        bindAmount(depositAmount);
        if (record || !sale) {
            rent.value = formatAmount(terms.price);
            advance.value = String(terms.advanceRent || 0);
            deposit.value = String(terms.securityDeposit || 0);
            lease.value = terms.leaseTerm ? String(terms.leaseTerm) : "";
        }
        if (sale) {
            price.value = formatAmount(terms.price);
            depositAmount.value = terms.depositAmount ? formatAmount(terms.depositAmount) : "";
        }

        // #591: each term field carries the listing's asking figure for that term; the rent/price field pairs it
        // with a signed compact delta that restates as A types (never changing his input).
        function askText(id, text) {
            var hint = document.getElementById(id);
            if (!hint) return;
            hint.hidden = !text;
            if (text) hint.textContent = text;
        }

        function monthsAsk(value, noneLabel) {
            if (value === null || value === undefined || value === "") return "";
            return "Demandé : " + (value ? value + " mois" : noneLabel);
        }

        if (rent) rent.setAttribute("data-price-ask", String(defaults.price || ""));
        if (price) price.setAttribute("data-price-ask", String(defaults.price || ""));
        askText("rent-ask", defaults.price ? "Demandé : " + formatAmount(defaults.price) + "\u00A0FCFA / mois" : "");
        askText("priceSale-ask", defaults.price ? "Demandé : " + formatAmount(defaults.price) + "\u00A0FCFA" : "");
        askText("advanceRent-ask", monthsAsk(terms.advanceRent, "Pas d'avance"));
        askText("securityDeposit-ask", monthsAsk(terms.securityDeposit, "Pas de caution"));
        askText("leaseTerm-ask", monthsAsk(terms.leaseTerm, ""));

        [rent, price].forEach(function (input) {
            if (!input) return;
            var field = input.closest(".field");
            var out = field ? field.querySelector("[data-price-delta]") : null;
            if (!out) return;

            function renderDelta() {
                var ask = parseInt(input.getAttribute("data-price-ask"), 10);
                var raw = String(input.value || "").replace(/\D/g, "");
                out.classList.remove("field__delta--below", "field__delta--above");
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
                var period = input.getAttribute("data-price-period") || "";
                out.textContent = (below ? "-" : "+") + formatMoney(Math.abs(value - ask)) +
                    (period ? " " + period : "");
                out.classList.add(below ? "field__delta--below" : "field__delta--above");
                out.hidden = false;
            }

            input.addEventListener("input", renderDelta);
            renderDelta();
        });

        comment.value = terms.comment || "";
        function syncCounter() {
            counter.textContent = comment.value.length + " / 1 000";
        }
        comment.addEventListener("input", syncCounter);
        syncCounter();

        // The documents picker: up to five rows, each a type and its title, prefilled from the mandate's documents.
        var list = $("[data-offer-document-list]", form);
        var add = $("[data-document-add]", form);
        var cap = $("[data-document-cap]", form);
        var rowTemplate = list.firstElementChild.cloneNode(true);
        function rows() {
            return $all("[data-offer-document]", list);
        }
        function renumber() {
            rows().forEach(function (row, index) {
                $("[data-document-rank]", row).textContent = "Document " + (index + 1);
                var type = $("[data-document-type]", row);
                var title = $("[data-document-title]", row);
                if (type) {
                    type.id = "documentType" + (index + 1);
                    var label = $("label[for^='documentType']", row);
                    if (label) label.setAttribute("for", type.id);
                }
                if (title) {
                    title.id = "documentTitle" + (index + 1);
                    var label = $("label[for^='documentTitle']", row);
                    if (label) label.setAttribute("for", title.id);
                }
            });
            var full = rows().length >= 5;
            add.hidden = full;
            cap.hidden = !full;
        }
        function addRow(doc, force) {
            if (!force && rows().length >= 5) return;
            var row = rowTemplate.cloneNode(true);
            list.appendChild(row);
            var type = $("[data-document-type]", row);
            var title = $("[data-document-title]", row);
            type.value = doc && OFFER_DOCUMENT_TYPES[doc.type] ? doc.type : "";
            title.value = doc ? doc.title || "" : "";
            $("[data-document-remove]", row).addEventListener("click", function () {
                row.remove();
                renumber();
            });
            type.addEventListener("change", function () {
                if (!title.value && OFFER_DOCUMENT_TYPES[type.value]) {
                    title.placeholder = OFFER_DOCUMENT_TYPES[type.value];
                }
            });
            renumber();
        }
        list.textContent = "";
        var initialDocs = (terms.documents || []).slice(0, 5);
        if (!initialDocs.length) addRow(null);
        initialDocs.forEach(addRow);
        add.addEventListener("click", function () {
            addRow(null);
        });

        var saveButton = $("[data-offer-save]", form);

        function values() {
            var documents = rows().map(function (row) {
                var type = $("[data-document-type]", row).value;
                var title = $("[data-document-title]", row).value.trim();
                return type ? { type: type, title: title || OFFER_DOCUMENT_TYPES[type] } : null;
            }).filter(Boolean);
            return {
                price: Number(digitsOf(sale ? price.value : rent.value)) || 0,
                advanceRent: sale ? null : Number(advance.value) || 0,
                securityDeposit: sale ? null : Number(deposit.value) || 0,
                leaseTerm: sale ? null : Number(lease.value) || null,
                depositAmount: sale ? Number(digitsOf(depositAmount.value)) || null : null,
                comment: comment.value.trim(),
                documents: documents
            };
        }

        function collectRecord() {
            var data = values();
            var base = record || {
                id: nextOfferId(), matchId: match.id, searchMandateId: mandateId,
                listingMandateId: listingMandateOf(match.listingId), listingId: String(match.listingId),
                listingType: sale ? "SALE" : "RENTAL", selfA: true, selfB: !match.coBrokerage,
                property: defaults.property,
                buyerName: contactName(contactOf(mandateId)),
                ownerName: null, createdAt: Date.now()
            };
            Object.keys(data).forEach(function (key) {
                base[key] = data[key];
            });
            return base;
        }

        function clearErrors() {
            $all(".field__error", form).forEach(function (error) {
                error.hidden = true;
            });
            $all(".input[aria-invalid='true']", form).forEach(function (input) {
                input.removeAttribute("aria-invalid");
            });
            $("[data-offer-errors-summary]").hidden = true;
            $("[data-offer-errors-list]").textContent = "";
        }

        function showErrors(errors) {
            var summary = $("[data-offer-errors-summary]");
            var list = $("[data-offer-errors-list]");
            list.textContent = "";
            errors.forEach(function (error) {
                var input = $("#" + error.id, form);
                var errorEl = $("#" + error.id + "-error", form);
                if (input && errorEl) setFieldError(input, errorEl, error.message);
                var li = document.createElement("li");
                var link = document.createElement("a");
                link.href = "#" + error.id;
                link.textContent = error.message;
                li.appendChild(link);
                list.appendChild(li);
            });
            summary.hidden = false;
            summary.focus();
        }

        // The server's create and update accept the same conditions for a draft and for a send: a positive amount, a
        // rental's advance, deposit and lease term, a comment of 1 000 characters at most and five documents at most.
        // Saving a draft validates them too — a draft is editable later, never incomplete.
        function validate() {
            var data = values();
            var errors = [];
            var rawAmount = digitsOf(sale ? price.value : rent.value);
            if (!rawAmount) {
                errors.push({ id: sale ? "price" : "rent",
                    message: sale ? "Indiquez le prix de vente." : "Indiquez le loyer mensuel." });
            } else if (!(data.price > 0)) {
                errors.push({ id: sale ? "price" : "rent",
                    message: sale ? "Indiquez un prix supérieur à 0." : "Indiquez un loyer supérieur à 0." });
            }
            if (!sale && !data.leaseTerm) {
                errors.push({ id: "leaseTerm", message: "Indiquez la durée du bail." });
            }
            if (comment.value.trim().length > 1000) {
                errors.push({ id: "comment", message: "Le commentaire fait plus de 1 000 caractères." });
            }
            if (data.documents.length > 5) {
                errors.push({ id: "offer-documents",
                    message: "Retirez un document : cinq au plus peuvent être annoncés." });
            }
            return errors;
        }

        function invalid(errors) {
            if (!errors.length) return false;
            showErrors(errors);
            var first = $("#" + errors[0].id, form);
            if (first && !$("[data-offer-errors-summary]").hidden) $("[data-offer-errors-summary]").focus();
            return true;
        }

        function go(record, outcome) {
            saveOfferRecord(record);
            window.location.href = "show.html?id=" + encodeURIComponent(record.id) + "&outcome=" + outcome + backQuery;
        }

        saveButton.addEventListener("click", function (event) {
            event.preventDefault();
            if (saveButton.getAttribute("aria-disabled") === "true") return;
            clearErrors();
            if (invalid(validate())) return;
            var draft = collectRecord();
            draft.status = "DRAFT";
            saveButton.setAttribute("aria-disabled", "true");
            saveButton.textContent = "Enregistrement…";
            window.setTimeout(function () {
                go(draft, "draft");
            }, 500);
        });

        // A seeded count above the cap (a hand-edited URL): the page says it and keeps six announced documents for
        // review, so that saving re-checks the limit instead of accepting them.
        if (params.get("error") === "documents") {
            while (rows().length < 6) {
                addRow({ type: "OTHER", title: "Document " + (rows().length + 1) }, true);
            }
            rows().forEach(function (row, index) {
                var type = $("[data-document-type]", row);
                var title = $("[data-document-title]", row);
                if (!type.value) type.value = "OTHER";
                if (!title.value) title.value = "Document " + (index + 1);
            });
            $("[data-offer-form-error-text]").textContent =
                "Cinq documents au plus peuvent être annoncés : retirez-en un avant d'enregistrer ou d'envoyer l'offre.";
            $("[data-offer-form-error]").hidden = false;
        }

        // Enter in a field submits the form: it saves the draft, never a native post.
        form.addEventListener("submit", function (event) {
            event.preventDefault();
            saveButton.click();
        });
    }

    function initMandateVisit() {
        var params = new URLSearchParams(window.location.search);
        var id = params.get("id");
        var defaultBack = "../mandate.html?id=" + encodeURIComponent(id || "");
        var origin = backOrigin(params.get("back"));
        var back = origin ? "../" + origin.value : defaultBack;
        $all("[data-back-link]").forEach(function (a) {
            a.href = back;
        });
        if (origin && origin.kind === "home") {
            var topBack = $(".back-link [data-back-link]");
            if (topBack) topBack.textContent = "← Accueil";
        }
        var lockedBox = $("[data-visit-locked]");
        if (!ownsMandate(id)) {
            lockedBox.hidden = false;
            return;
        }
        var state = stateOf(id);
        // #731: a closed listing can't be booked — only matches still on a published listing are candidates.
        var candidates = hasMatches(id) ? matchesOf(id).filter(function (m) {
            return answerOf(m) === "ACCEPTED" && !matchListingClosed(m);
        }) : [];
        if (state.status !== "APPROVED" || !candidates.length) {
            $("[data-visit-locked-title]").textContent = "Aucune visite à planifier";
            $("[data-visit-locked-text]").textContent = state.status !== "APPROVED"
                ? "Le mandat n'est plus actif : une visite ne s'y planifie plus."
                : "Le client n'a aucun bien accepté sans visite : il n'y a rien à planifier pour l'instant.";
            lockedBox.hidden = false;
            return;
        }

        var c = contactOf(id);
        document.title = "Planifier la visite — Mandat n° " + id + " — Ndopify Partner Central";
        $("[data-visit-meta]").textContent = "Mandat n° " + id + " · " + contactName(c);
        var form = $("[data-visit-form]");
        var property = $("[data-visit-property]");
        candidates.forEach(function (m) {
            property.appendChild(new Option(matchTitle(m) + " — annonce n° " + m.listingId, m.id));
        });
        // #509: the match card links here with its match id; an absent or unknown one keeps the first accepted
        // property, so a hand-edited URL never leaves the picker without a choice.
        var wantedMatch = new URLSearchParams(window.location.search).get("match");
        if (wantedMatch && candidates.some(function (m) {
            return String(m.id) === wantedMatch;
        })) {
            property.value = wantedMatch;
        }
        // #860: the day is a date field bounded to the seven bookable days, the first one preselected.
        var day = $("[data-visit-day]");
        var time = $("[data-visit-time]");
        var days = window.NpcVisits.days();
        day.min = days[0].value;
        day.max = days[days.length - 1].value;
        day.value = days[0].value;
        window.NpcVisits.times().forEach(function (t) {
            time.appendChild(new Option(t.value.replace(":", "h"), t.value));
        });

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            var matchId = property.value;
            var match = candidates.filter(function (m) {
                return m.id === matchId;
            })[0];
            if (!match) return;
            var at = new Date(day.value + "T" + time.value + ":00").getTime();
            // PROTOTYPE: simulates POST /v1/matches/{id}/visits: the client is e-mailed the date, address, code.
            saveMatchState(id, match.id, {
                status: match.status,
                sentAt: match.sentAt,
                answer: match.answer,
                answeredAt: match.answeredAt,
                reason: match.reason,
                visit: {
                    status: "CONFIRMED",
                    at: at,
                    time: time.value.replace(":", "h"),
                    type: $("[data-visit-type]").value
                }
            });
            window.location.href = withQuery(back, "visit", match.id);
        });

        $("[data-visit]").hidden = false;
    }

    /* ---------- mandate/edit.html — edit a mandate before its approval ---------- */

    var EDITABLE_STATUSES = ["ASSIGNED", "PENDING_APPROVAL"];
    var MAX_NEIGHBOURHOODS = 3;
    var AMENITY_KEYS = [];
    AMENITY_GROUPS.forEach(function (group) {
        group[1].forEach(function (a) {
            AMENITY_KEYS.push(a[0]);
        });
    });

    // "150 000" → 150000; null when empty, NaN when not a positive whole number.
    function parseAmount(value) {
        var digits = value.replace(/[\s.]/g, "");
        if (!digits) return null;
        return /^\d+$/.test(digits) && parseInt(digits, 10) > 0 ? parseInt(digits, 10) : NaN;
    }

    // A count ("12", "3"): null when empty, NaN when not a whole number; 0 is a number here, the bounds judge it.
    function parseCount(value) {
        var text = String(value == null ? "" : value).trim();
        if (!text) return null;
        return /^\d+$/.test(text) ? parseInt(text, 10) : NaN;
    }

    var MAX_AMOUNT_DIGITS = 12;
    // A surface is at most 1 000 000 m² (7 digits), as in the two wizards.
    var MAX_AREA_DIGITS = 7;

    function digitsOf(value) {
        return String(value || "").replace(/\D/g, "").replace(/^0+(?=\d)/, "");
    }

    // "5000" → "5 000": the digits grouped by thousands, capped like the server's amount (or [maxDigits]).
    function formatAmount(value, maxDigits) {
        var digits = digitsOf(value).slice(0, maxDigits || MAX_AMOUNT_DIGITS);
        return digits ? Number(digits).toLocaleString("fr-FR") : "";
    }

    // Regroups an amount's digits by thousands while typing, keeping the caret after the same digit.
    // A value made of anything else ("abc", "5.5") is left for the server to refuse, as typed.
    function bindAmount(input, maxDigits) {
        if (!input) return;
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

    // A sale's read-only rate: price ÷ surface for a plot (per m²), price ÷ unités for a building (per unit), rounded
    // to the nearest 100 FCFA (#304). 0 when the price or the second term is missing or unusable; display only.
    function rateOfSale(sale, type, price, divisor) {
        var measured = type === "LAND" || type === "BUILDING";
        if (!sale || !measured || !(Number(price) > 0) || !(Number(divisor) > 0)) return 0;
        return Math.round((Number(price) / Number(divisor)) / 100) * 100;
    }

    // "≈ 56,3K FCFA/m² pour 800 m²" / "≈ 20,83M FCFA/unité pour 12 unités": a rate to read, short like every displayed
    // amount (#292); the surface stays a grouped count, the unit count a plain count. formatMoney carries the
    // prototype's FCFA; production uses the tenant's currency symbol.
    function rateText(rate, divisor, type) {
        if (type === "LAND") {
            return "≈ " + formatMoney(rate) + "/m² pour " + formatAmount(divisor) + " m²";
        }
        return "≈ " + formatMoney(rate) + "/unité pour " + divisor +
            (Number(divisor) > 1 ? " unités" : " unité");
    }

    function initMandateEdit() {
        var id = new URLSearchParams(window.location.search).get("id");
        $all("[data-back-link]").forEach(function (a) {
            a.href = "../mandate.html?id=" + encodeURIComponent(id || "");
        });
        if (!ownsMandate(id)) {
            $("[data-edit-locked]").hidden = false;
            return;
        }
        var state = stateOf(id);
        // Source doc: no edit once approved.
        if (EDITABLE_STATUSES.indexOf(state.status) === -1) {
            $("[data-edit-locked-title]").textContent = "Mandat non modifiable";
            $("[data-edit-locked-text]").textContent = "Le client l'a approuvé.";
            $("[data-edit-locked]").hidden = false;
            return;
        }

        var mandate = MANDATES[id];
        var owner = mandate.party === "bailleur";
        var f = fieldsOf(id);
        var form = $("[data-edit-form]");
        var submit = $("[data-edit-submit]", form);
        // The shared type rules (#304), and the mandate's own document field: a landlord declares its ownership
        // documents, a client search the documents it requires from the seller.
        var RULES = window.NdUtil.propertyRules;
        var listingType = isSale(id) ? "SALE" : "RENTAL";
        var documentKey = owner ? "ownershipDocuments" : "titleDocuments";
        var savedDocuments = f[documentKey] || [];
        var rateLine = $("[data-rate]", form);

        document.title = "Modifier le mandat " + id + " — Ndopify Partner Central";
        $("[data-edit-title]").textContent = titleOf(id);
        $("[data-edit-number]").textContent = id;
        $("[data-city]").textContent = f.city;
        $("[data-party-of]").textContent = partyWords(mandate).of;
        $("[data-edit-resend]").hidden = state.status !== "PENDING_APPROVAL";

        // A client's search or a landlord's property: wording, and no "Indifférent" for a property that exists.
        // v2: a sale's own label when it has one (data-label-sale-tenant / -owner), else the rental one.
        var sale = isSale(id);
        $all("[data-label-tenant]").forEach(function (el) {
            var rental = el.getAttribute(owner ? "data-label-owner" : "data-label-tenant");
            var saleLabel = el.getAttribute(owner ? "data-label-sale-owner" : "data-label-sale-tenant");
            el.textContent = sale && saleLabel ? saleLabel : rental;
        });
        applyDealWording(sale, form);
        if (owner) {
            $all("[data-tenant-only]", form).forEach(function (el) {
                el.remove();
            });
        }

        function field(name) {
            return form.elements[name];
        }

        function checked(name) {
            var input = $('[name="' + name + '"]:checked', form);
            return input ? input.value : null;
        }

        function check(name, value) {
            var input = value == null ? null : $('[name="' + name + '"][value="' + value + '"]', form);
            if (input) input.checked = true;
        }

        /* Pre-fill */
        check("propertyCategory", f.propertyCategory);
        check("propertyType", f.propertyType);
        check("rooms", f.rooms);
        check("furnitureType", f.furnitureType);
        check("parkings", f.parkings);
        // #304: the price and the surface are grouped as stored, and regrouped as typed (the caret kept after the
        // same digit); the surface is a 7-digit count, like the wizards'.
        field("price").value = formatAmount(f.price);
        bindAmount(field("price"));
        field("area").value = formatAmount(f.area, MAX_AREA_DIGITS);
        bindAmount(field("area"), MAX_AREA_DIGITS);
        // v2 (#274): a building's two counts, prefilled; no other type shows nor sends them.
        field("levels").value = f.levels == null ? "" : String(f.levels);
        field("units").value = f.units == null ? "" : String(f.units);
        f.amenities.forEach(function (key) {
            field(key).checked = true;
        });
        savedDocuments.forEach(function (document) {
            var box = $('[name="documents"][value="' + document + '"]', form);
            if (box) box.checked = true;
        });
        check("movingPeriod", f.movingPeriod);
        // #445: a rental's lease term, preselected; an old rental mandate has none ("Choisissez une durée"). A sale
        // never shows it: production doesn't render the field.
        $('[data-group="leaseTerm"]', form).hidden = sale;
        field("leaseTerm").value = f.leaseTerm == null ? "" : String(f.leaseTerm);
        field("comments").value = f.comments || "";
        // #448: the mandate's nationality, preselected. "Non renseignée" is an option only while the mandate has none
        // (created before #448): once set, a nationality is corrected, never cleared.
        var unsetNationality = $("[data-nationality-unset]", form);
        if (f.nationality && COUNTRY_NAMES[f.nationality]) unsetNationality.remove();
        field("nationality").value = f.nationality && COUNTRY_NAMES[f.nationality] ? f.nationality : "";
        // #448: reached from the contact card's Modifier (#nationality-group), the group opens unfolded.
        if (window.location.hash === "#nationality-group") {
            var nationalityGroup = $('[data-edit-group="nationality"]', form);
            nationalityGroup.open = true;
            window.setTimeout(function () {
                nationalityGroup.scrollIntoView({ block: "start" });
                field("nationality").focus({ preventScroll: true });
            }, 0);
        }

        /* Dependent fields */
        var neighborhoodSelect = $("#neighborhoodIds", form);
        var neighborhoodCounter = $("[data-neighborhood-counter]", form);

        /*
         * #406: the neighbourhoods are one native <select multiple>, as production renders them. With slim-select it
         * is today's combobox; without it (the deployment setting, or a library that never loaded) it is an ordinary
         * list box whose city can't change. Either way the chosen values stay selected, at most three.
         */
        function initNeighborhoods() {
            if (!window.NdLocationNative || !neighborhoodSelect) return;
            var city = window.NdLocationNative.cityByName(f.city);
            if (!city) return;
            neighborhoodSelect.setAttribute("data-city-id", String(city.id));

            // The server rendered the chosen neighbourhoods only: keep their ids, in the mandate's order.
            var saved = (f.neighbourhoods || []).map(function (name) {
                var ids = window.NdLocationNative.neighborhoodIds(city.id, [name]);
                return { id: ids[0], name: name };
            }).filter(function (item) {
                return item.id;
            });
            var savedIds = saved.map(function (item) {
                return item.id;
            });
            if (neighborhoodCounter) {
                neighborhoodCounter.textContent = saved.length + " sur " + MAX_NEIGHBOURHOODS +
                    (saved.length > 1 ? " sélectionnés" : " sélectionné");
            }

            if (window.NdLocationNative.native()) {
                window.NdLocationNative.mount({
                    neighborhoodSelect: neighborhoodSelect,
                    group: $('[data-group="neighborhoodIds"]', form),
                    counter: neighborhoodCounter,
                    status: $("[data-neighborhood-status]", form),
                    neighborhoodError: $("#neighborhoodIds-error", form),
                    multiple: true,
                    max: MAX_NEIGHBOURHOODS,
                    fixedCityId: city.id,
                    neighborhoods: savedIds,
                    placeholderNeighborhood: "Toute la ville",
                    // Facultatif: a chosen neighbourhood outside the city's 200 stays selected, nothing is required.
                    validateNeighborhoods: function () {
                        return "";
                    },
                    onChange: function () {
                        syncSummaries();
                    }
                });
                return;
            }

            // Today's combobox over the same <select>; the city's neighbourhoods come from the same mock endpoint.
            var initialOptions = saved.map(function (item) {
                return { value: String(item.id), text: item.name };
            });
            window.NdLocationNative.fill(neighborhoodSelect, initialOptions.map(function (option) {
                return { value: option.value, text: option.text, selected: true };
            }));
            var slim = new window.SlimSelect({
                select: neighborhoodSelect,
                settings: {
                    placeholderText: "Toute la ville",
                    ariaLabel: "Quartiers",
                    searchPlaceholder: "Rechercher…",
                    searchText: "Aucun résultat",
                    searchingText: "Recherche…",
                    removeText: "Retirer",
                    deselectText: "Effacer",
                    maxValuesMessage: "{number} sélectionnés",
                    maxSelected: MAX_NEIGHBOURHOODS,
                    closeOnSelect: false,
                    modal: "off",
                    openPosition: "down",
                    contentLocation: neighborhoodSelect.parentNode
                }
            });
            var control = slim.render.main.main;
            control.setAttribute("aria-describedby", neighborhoodSelect.getAttribute("aria-describedby"));
            neighborhoodSelect.removeAttribute("aria-describedby");
            slim.disable();
            window.NdLocationNative.neighborhoods(city.id).then(function (rows) {
                slim.setData(rows.map(function (row) {
                    return { value: String(row.id), text: row.name, selected: savedIds.indexOf(row.id) !== -1 };
                }));
                slim.enable();
                if (neighborhoodCounter) {
                    neighborhoodCounter.textContent = saved.length + " sur " + MAX_NEIGHBOURHOODS +
                        (saved.length > 1 ? " sélectionnés" : " sélectionné");
                }
                syncSummaries();
            }, function () {
                slim.enable();
                setFieldError(control, $("#neighborhoodIds-error", form),
                    window.NdLocationNative.ERROR_NEIGHBORHOODS);
            });
            neighborhoodSelect.addEventListener("change", function () {
                var count = $all("option:checked", neighborhoodSelect).length;
                if (neighborhoodCounter) {
                    neighborhoodCounter.textContent = count + " sur " + MAX_NEIGHBOURHOODS +
                        (count > 1 ? " sélectionnés" : " sélectionné");
                }
                setFieldError(control, $("#neighborhoodIds-error", form), "");
            });
        }

        /*
         * The shared rule table says what each type asks (#304). A stored rental type the rules no longer offer (a
         * plot of land, #275, or a building) stays visible and checked in its saved usage, and is no longer offered
         * once another type is picked (the exception needs it still checked).
         */
        var savedLegacy = !sale && !!f.propertyType && !RULES.offers(f.propertyType, "RENTAL");

        function typeFits(type, category) {
            return type === "ANY" || RULES.categories(type, listingType).indexOf(category) !== -1;
        }

        // A stored rental building is no longer offered, but while it stays the saved answer it keeps the questions it
        // had as a rental: its surface and its furniture (a rental rule #304 doesn't name, so unchanged), no count
        // (a sale's), nor parking (a building is counted by its units).
        function savedRentalBuilding() {
            return !sale && f.propertyType === "BUILDING" && checked("propertyType") === "BUILDING" &&
                checked("propertyCategory") === f.propertyCategory;
        }

        /*
         * Whether a question applies to the type being chosen. "Indifférent" (a client's answer) keeps the questions
         * of its usage: rooms, furniture and parking for a residential one, the surface for a commercial one — or for
         * any purchase, which may match a plot of land.
         */
        function asks(name) {
            var type = checked("propertyType");
            var category = checked("propertyCategory");
            if (name === "documents") return RULES.asksDocuments(listingType);
            if (name === "furnitureType" && savedRentalBuilding()) return true;
            if (!type || type === "ANY") {
                if (name === "area") return category === "COMMERCIAL" || sale;
                if (name === "counts") return false;
                return category === "RESIDENTIAL" &&
                    (name === "rooms" || name === "furnitureType" || name === "parkings");
            }
            return RULES.asks(type, listingType, name);
        }

        function syncProperty() {
            var category = checked("propertyCategory");
            $all('[name="propertyType"]', form).forEach(function (input) {
                var label = input.closest("label");
                var keep = savedLegacy && input.value === f.propertyType && input.checked &&
                    category === f.propertyCategory;
                var fits = typeFits(input.value, category) || keep;
                label.hidden = !fits;
                if (!fits) input.checked = false;
            });
            // v2 (#274): a building sold keeps its levels and units, no rooms nor parking, and its amenities group
            // leaves the page (a building's utilities aren't checked).
            var building = sale && checked("propertyType") === "BUILDING";
            $('[data-group="rooms"]', form).hidden = !asks("rooms");
            $('[data-group="furnitureType"]', form).hidden = !asks("furnitureType");
            $('[data-group="parkings"]', form).hidden = !asks("parkings");
            $('[data-group="area"]', form).hidden = !asks("area");
            $('[data-group="documents"]', form).hidden = !asks("documents");
            $('[data-group="levels"]', form).hidden = !asks("counts");
            $('[data-group="units"]', form).hidden = !asks("counts");
            $('[data-edit-group="amenities"]', form).hidden = building;
            syncRate();
        }

        // A sale's rate under the price, computed as the price, the surface or the units change (#304): the surface
        // of a plot (per m²) or the units of a building (per unit). Display only, never posted.
        function syncRate() {
            var type = checked("propertyType");
            var price = parseAmount(field("price").value);
            var divisor = type === "LAND" ? parseAmount(field("area").value) : parseCount(field("units").value);
            var rate = rateOfSale(sale, type, price, divisor);
            if (rate <= 0) {
                rateLine.hidden = true;
                rateLine.textContent = "";
                return;
            }
            rateLine.textContent = "Soit " + rateText(rate, divisor, type);
            rateLine.hidden = false;
        }

        function visible(name) {
            var group = $('[data-group="' + name + '"]', form);
            return !!group && !group.hidden;
        }

        // The amenities are a folded page group ([data-edit-group]), not a field group.
        function amenitiesShown() {
            var group = $('[data-edit-group="amenities"]', form);
            return !!group && !group.hidden;
        }

        /* Each folded group shows its current value. */
        var SUMMARIES = {
            sector: function () {
                var names = $all("option:checked", neighborhoodSelect).map(function (option) {
                    return option.textContent.trim();
                });
                return names.length ? names.join(", ") : "Toute la ville";
            },
            property: function () {
                var parts = [PROPERTY_TYPE_LABELS[checked("propertyType")] || CATEGORY_LABELS[checked("propertyCategory")]];
                var rooms = visible("rooms") && checked("rooms");
                if (rooms) parts.push(rooms + (rooms === "1" ? " chambre" : " chambres"));
                var levels = visible("levels") && parseCount(field("levels").value);
                if (levels > 0) parts.push(levels + (levels > 1 ? " étages" : " étage"));
                var units = visible("units") && parseCount(field("units").value);
                if (units > 0) parts.push(units + (units > 1 ? " unités" : " unité"));
                // #304: a residential non-land property asks no surface, so a hidden one isn't summarised either.
                var area = visible("area") && parseAmount(field("area").value);
                if (area > 0) parts.push(formatAmount(area, MAX_AREA_DIGITS) + " m²");
                return parts.join(" · ");
            },
            amenities: function () {
                var count = AMENITY_KEYS.filter(function (key) {
                    return field(key).checked;
                }).length;
                return count ? count + (count > 1 ? " critères" : " critère") : "Aucun critère";
            },
            budget: function () {
                var price = parseAmount(field("price").value);
                var parts = [price > 0 ? formatPriceOf(id, price) : "Montant à indiquer"];
                if (checked("movingPeriod")) parts.push(MOVING_LABELS[checked("movingPeriod")]);
                // #445: a rental's lease term, "12 mois"; left out while none is chosen.
                var lease = visible("leaseTerm") && leaseTermOf(field("leaseTerm").value);
                if (lease) parts.push(lease + " mois");
                return parts.join(" · ");
            },
            comments: function () {
                var text = field("comments").value.trim();
                return text ? (text.length > 40 ? text.slice(0, 40) + "…" : text) : "Aucune";
            },
            // #448: "France", or "Non renseignée"; the badge is the mandate page's, not the summary's.
            nationality: function () {
                return nationalityLabel(field("nationality").value);
            }
        };

        function syncSummaries() {
            $all("[data-edit-group]", form).forEach(function (group) {
                $("[data-group-value]", group).textContent = SUMMARIES[group.getAttribute("data-edit-group")]();
            });
        }

        /* Errors */
        var ERRORS = {
            price: sale
                ? "Indiquez " + (owner ? "le prix" : "le budget") + ", en FCFA."
                : "Indiquez " + (owner ? "le loyer" : "le budget") + ", en FCFA par mois.",
            movingPeriod: owner ? "Indiquez quand le bien est disponible."
                : sale ? "Indiquez quand l'achat est prévu." : "Indiquez la date d'emménagement.",
            rooms: "Indiquez le nombre de chambres.",
            furnitureType: "Indiquez si le bien est meublé.",
            area: "Indiquez la surface en m², ou laissez le champ vide.",
            // #445: the same sentence as the two wizards'.
            leaseTerm: "Indiquez la durée du bail."
        };

        // #445: a whole number of months between 1 and 12, else null (an empty or hand-edited value).
        function leaseTermOf(value) {
            var n = Number(value);
            return value !== "" && Number.isInteger(n) && n >= 1 && n <= 12 ? n : null;
        }

        function errorTarget(name) {
            return $('[name="' + name + '"]', form);
        }

        function clearError(name) {
            setFieldError(errorTarget(name), $("#" + name + "-error", form), null);
        }

        // A building's counts: absent (empty) and out of bounds have their own words, in the page's tone.
        var COUNTS = [
            { name: "levels", noun: "d'étages", max: 30 },
            { name: "units", noun: "d'unités", max: 500 }
        ];

        function countError(count) {
            var value = parseCount(field(count.name).value);
            if (value == null) return "Indiquez le nombre " + count.noun + ".";
            if (isNaN(value) || value < 1 || value > count.max) {
                return "Indiquez un nombre entier, de 1 à " + count.max + ".";
            }
            return "";
        }

        function validate() {
            var invalid = [];
            if (!(parseAmount(field("price").value) > 0)) invalid.push("price");
            if (!checked("movingPeriod")) invalid.push("movingPeriod");
            if (visible("leaseTerm") && !leaseTermOf(field("leaseTerm").value)) invalid.push("leaseTerm");
            if (visible("rooms") && !checked("rooms")) invalid.push("rooms");
            if (visible("furnitureType") && !checked("furnitureType")) invalid.push("furnitureType");
            // #304: a hidden surface (a residential non-land property) is never in error.
            if (visible("area") && isNaN(parseAmount(field("area").value))) invalid.push("area");
            Object.keys(ERRORS).forEach(function (name) {
                setFieldError(errorTarget(name), $("#" + name + "-error", form),
                    invalid.indexOf(name) !== -1 ? ERRORS[name] : null);
            });
            COUNTS.forEach(function (count) {
                var message = visible(count.name) ? countError(count) : "";
                if (message) invalid.push(count.name);
                setFieldError(errorTarget(count.name), $("#" + count.name + "-error", form), message);
            });
            return invalid;
        }

        form.addEventListener("change", function (event) {
            var name = event.target.name;
            if (name === "propertyCategory" || name === "propertyType") syncProperty();
            if (ERRORS[name] || $("#" + name + "-error", form)) clearError(name);
            syncRate();
            syncSummaries();
        });

        form.addEventListener("input", function (event) {
            if (ERRORS[event.target.name] || $("#" + event.target.name + "-error", form)) {
                clearError(event.target.name);
            }
            if (event.target.name === "price" || event.target.name === "area" ||
                event.target.name === "units" || event.target.name === "levels") {
                syncRate();
            }
            syncSummaries();
        });

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            if (!isActive(submit)) return;
            var invalid = validate();
            if (invalid.length) {
                // The first error's group is unfolded, so the agent sees what to fix.
                var target = errorTarget(invalid[0]);
                target.closest("details").open = true;
                target.focus();
                return;
            }

            // A question the page doesn't show keeps the mandate's stored answer: a hidden field is never cleared
            // (#304 correction). A field the page shows saves the agent's answer.
            function stored(key) {
                return f[key] == null ? null : f[key];
            }

            var area = visible("area") ? parseAmount(field("area").value) : null;
            var fields = {
                city: f.city,
                neighbourhoods: $all("option:checked", neighborhoodSelect).map(function (option) {
                    return option.textContent.trim();
                }),
                propertyCategory: checked("propertyCategory"),
                propertyType: checked("propertyType"),
                furnitureType: visible("furnitureType") ? checked("furnitureType") : stored("furnitureType"),
                rooms: visible("rooms") ? checked("rooms") : stored("rooms"),
                parkings: visible("parkings") ? checked("parkings") : stored("parkings"),
                // v2 (#274): a building keeps its two counts; no other type saves one.
                levels: visible("levels") ? parseCount(field("levels").value) : stored("levels"),
                units: visible("units") ? parseCount(field("units").value) : stored("units"),
                area: visible("area") ? area || null : stored("area"),
                amenities: amenitiesShown() ? AMENITY_KEYS.filter(function (key) {
                    return field(key).checked;
                }) : (f.amenities || []),
                price: parseAmount(field("price").value),
                movingPeriod: checked("movingPeriod"),
                // #445: a rental saves the chosen lease term; a sale keeps its stored value (null).
                leaseTerm: visible("leaseTerm") ? leaseTermOf(field("leaseTerm").value) : stored("leaseTerm"),
                comments: field("comments").value.trim() || null,
                // #448: the chosen country; "Non renseignée" kept saves none (the server keeps a missing value).
                nationality: field("nationality").value || stored("nationality")
            };
            // #304: the documents of a sale, saved into the mandate's own field (ownershipDocuments for a landlord's
            // property, titleDocuments for a client's search); a rental keeps whatever the mandate already had.
            fields[documentKey] = sale && visible("documents")
                ? $all('[name="documents"]:checked', form).map(function (box) {
                    return box.value;
                })
                : (f[documentKey] || []);
            // The other document list isn't edited here: it travels unchanged (as the production UpdateMandateRequest
            // does for the documents the page doesn't own).
            var otherDocuments = owner ? "titleDocuments" : "ownershipDocuments";
            if (f[otherDocuments] && f[otherDocuments].length) fields[otherDocuments] = f[otherDocuments];
            // Not on this page either: the purchase's financing and the rental's other terms travel unchanged, or
            // the update would clear them (as the production MandateEditRules.request does). #445: the lease term
            // is on the page now (above).
            ["financingType", "securityDeposit", "advanceRent", "availableFrom", "noticePeriod"]
                .forEach(function (key) {
                    if (Object.prototype.hasOwnProperty.call(f, key)) fields[key] = f[key];
                });

            // PROTOTYPE: simulates POST /v1/mandates/{id} with the whole search (UpdateMandateRequest).
            setActive(submit, false);
            submit.textContent = "Enregistrement…";
            window.setTimeout(function () {
                var current = stateOf(id);
                current.fields = fields;
                current.editedAt = Date.now();
                saveState(id, current);
                window.location.href = "../mandate.html?id=" + encodeURIComponent(id) + "&saved=1";
            }, 600);
        });

        initNeighborhoods();
        syncProperty();
        syncSummaries();
        $("[data-edit]").hidden = false;

        // #445 PROTOTYPE: ?errors=1 shows the page as the server re-renders a refused POST — every error shown and
        // the first one's group unfolded (ex: ?id=201&errors=1, a rental saved without a lease term).
        if (new URLSearchParams(window.location.search).get("errors") === "1") {
            var refused = validate();
            if (refused.length) errorTarget(refused[0]).closest("details").open = true;
        }
    }


    /*
     * ---------- listing.html, listing/*.html — the listing of an approved LISTING mandate ----------
     * The agent creates it from the mandate (POST /v1/listings: a DRAFT, pre-filled from the landlord's answers),
     * visits the property, checks each section of the checklist (POST /v1/listings/{id}) and adds the photos
     * (POST /v1/listings/{id}/images/upload), then sends it to be checked. Once checked, it's published, its title,
     * summary and description written by AI from the audit, the photos and the remarks: the agent never writes them.
     * PROTOTYPE: ndopify-server has neither a submit nor a publish endpoint yet, nor any check that the mandate is an
     * approved LISTING one; "PENDING" stands for the listing being checked.
     */
    var LISTING_SECTIONS = [
        { key: "location", label: "Emplacement", page: "emplacement.html" },
        { key: "gps", label: "Position GPS", page: "position.html" },
        { key: "property", label: "Le bien", page: "bien.html" },
        { key: "amenities", label: "Eau, électricité, accès", page: "equipements.html" },
        { key: "terms", label: "Loyer et conditions", page: "conditions.html" },
        { key: "photos", label: "Photos", page: "photos.html" },
        { key: "remarks", label: "Vos remarques", page: "remarques.html", optional: true }
    ];
    var MIN_LISTING_PHOTOS = 5;
    var MAX_LISTING_PHOTOS = 20;
    // A DRAFT sent back by the check is "À corriger" (see listingTag).
    var LISTING_TAGS = {
        // No listing yet: the mandate's line only (index.html's card, mandate.html's panel)
        NONE: ["À créer", "neutral"],
        DRAFT: ["Brouillon", "info"],
        REJECTED: ["À corriger", "warning"],
        PENDING: ["En vérification", "warning"],
        // #375: verified but not yet published. The neutral hold label is opt-in: the listing page only, on the
        // listing's own agent's VERIFIED listing; no ownership verdict is read, no owner verification is claimed,
        // and Partner Central cannot read whether publication is blocked (see listingTag).
        VERIFIED: ["Vérifiée", "success"],
        VERIFIED_HOLD: ["Vérifiée — publication en cours", "warning"],
        // Publication has started: today's "En vérification" tag and panel (as PENDING).
        PUBLISHING: ["En vérification", "warning"],
        PUBLISHED: ["Publiée", "success"],
        // #556: a PUBLISHED listing whose mandate is under offer, on the listing page only (see listingTag).
        UNDER_OFFER: ["Sous offre", "success"],
        RENTED: ["Loué", "warning"],
        SOLD: ["Vendu", "warning"]
    };
    var LISTING_FURNITURE_LABELS = { FULLY_FURNISHED: "Meublé", UNFURNISHED: "Non meublé" };
    var ROAD_ACCESS_KEYS = ["roadPaved", "trackAccessibleByCar", "trackInaccessibleByCar"];
    var SECTION_SAVED = {
        location: "Emplacement enregistré.",
        gps: "Position GPS enregistrée.",
        property: "Caractéristiques du bien enregistrées.",
        amenities: "Équipements enregistrés.",
        terms: "Loyer et conditions enregistrés.",
        remarks: "Remarques enregistrées."
    };

    // PROTOTYPE: another agent's published listing, matched to search 204 (co-brokerage), as GET /v1/listings/5001
    // would return it. It is not in the session: it belongs to Clarisse Mbarga (agent.js's 1001), never to this agent.
    var CO_BROKERAGE_LISTING = {
        id: 5001,
        mandateId: "1111",
        status: "PUBLISHED",
        createdAt: Date.now() - 42 * DAY_MS,
        publishedAt: Date.now() - 30 * DAY_MS,
        // #427: what Clarisse's mandate shares with the agent who brings the deal: 50 % of its commission,
        // 150K FCFA (250 000 FCFA × 12 months, 10 % of the total rent, then 50 %).
        coBrokerageShare: 50,
        coBrokerageAmount: 150000,
        agent: {
            id: "1001", firstName: "Clarisse", lastName: "Mbarga", photoUrl: null,
            whatsappNumber: "+237699123456", whatsappDisplay: "+237 6 99 12 34 56"
        },
        fields: {
            city: "Douala",
            neighbourhood: "Bonapriso",
            landmark: "À deux pas du carrefour Bonapriso",
            accessDirections: "Immeuble bleu, 3e étage, porte de droite.",
            latitude: 4.0483,
            longitude: 9.7042,
            accuracy: 8,
            propertyCategory: "RESIDENTIAL",
            propertyType: "APARTMENT",
            furnitureType: "FULLY_FURNISHED",
            rooms: 2,
            bathrooms: 1,
            livingRooms: 1,
            kitchens: 1,
            parkings: 1,
            area: 80,
            amenities: ["waterTank", "generatorSet", "securedFenced", "dedicatedWaterMeter",
                "dedicatedElectricityMeter", "securityGuard"],
            price: 250000,
            securityDeposit: 2,
            advanceRent: 1,
            availableFrom: isoDate(Date.now() + 7 * DAY_MS),
            agentRemarks: "Le bien est libre depuis le 1er novembre. Visites possibles en semaine après 17 h."
        },
        // Every section checked on site, and the 5 verified photos the check needs.
        checked: { location: 1, gps: 1, property: 1, amenities: 1, terms: 1 },
        photos: [1, 2, 3, 4, 5].map(function (n) {
            return { id: n, src: "assets/images/listing-" + n + ".jpg", status: "VERIFIED" };
        })
    };

    function listings() {
        try {
            return JSON.parse(store.get(KEYS.listings)) || {};
        } catch (e) {
            return {};
        }
    }

    // false when the session is full (photos)
    function saveListing(listing) {
        var all = listings();
        all[listing.id] = listing;
        return store.set(KEYS.listings, JSON.stringify(all));
    }

    // A mandate has one listing at most (409 LISTING_ALREADY_EXISTS).
    function listingOf(mandateId) {
        var all = listings();
        var id = Object.keys(all).filter(function (key) {
            return all[key].mandateId === String(mandateId);
        })[0];
        return id ? all[id] : null;
    }

    // v2: a listing of a SALE mandate (a seller's property): "Prix et conditions", a price with no "/ mois", no
    // rental terms. Another agent's listing (CO_BROKERAGE_LISTING) isn't in MANDATES: a rental.
    function listingIsSale(listing) {
        return !!listing && isSale(listing.mandateId);
    }

    // The checklist's label of a section: the terms of a sale are its price.
    function sectionLabel(s, listing) {
        return s.key === "terms" && listingIsSale(listing) ? "Prix et conditions" : s.label;
    }

    // v2 (#274): a building sold is one property, not an inventory: its checklist has no "Eau, électricité, accès"
    // row, which then isn't required to send it for verification. Every other type keeps the seven sections.
    function isBuildingListing(listing) {
        return listingIsSale(listing) && !!listing.fields && listing.fields.propertyType === "BUILDING";
    }

    function sectionsOf(listing) {
        return LISTING_SECTIONS.filter(function (s) {
            return !(s.key === "amenities" && isBuildingListing(listing));
        });
    }

    // Set by initListingSection: the section page's listing is a sale (ownerText, LISTING_APPLIES).
    var currentListingSale = false;

    // Only a signed LISTING mandate (a landlord's) gets a listing; under offer it keeps it (MandateRules.listed).
    function canList(mandateId) {
        var status = stateOf(mandateId).status;
        return ownsMandate(mandateId) && MANDATES[mandateId].party === "bailleur" &&
            (status === "APPROVED" || status === "UNDER_OFFER");
    }

    // The listing's status as a tag. #375: the hold variant is opt-in — only the listing page passes [hold], for the
    // listing's own agent's VERIFIED listing (verified but not yet published; no ownership verdict is read, no owner
    // verification is claimed, no ownership read; it is not blocked by owner); every other page (and the mandate's
    // line) keeps "Vérifiée", and every other status is unchanged.
    // #556: *Sous offre* is the listing page's own variant too, for a PUBLISHED listing whose mandate is under offer;
    // every other caller keeps the status's wording.
    function listingTag(listing, hold) {
        if (listing.underOffer && listing.status === "PUBLISHED") return "UNDER_OFFER";
        if (listing.status === "VERIFIED") return hold ? "VERIFIED_HOLD" : "VERIFIED";
        return listing.status === "DRAFT" && listing.rejection ? "REJECTED" : listing.status;
    }

    // The listing's line of a landlord's approved mandate ([data-listing-line]): "Annonce n° 501" and its status tag,
    // "Annonce" "À créer" before it's created; just "Annonce" on index.html's card (numbered false), so that it fits
    // one line on a phone with its tag. [data-listing-number] is a link: the listing, or the mandate (where it's
    // created) on index.html's card.
    function fillListingLine(line, mandateId, listing, numbered) {
        var tag = listing ? listingTag(listing) : "NONE";
        var number = $("[data-listing-number]", line);
        number.textContent = listing && numbered ? "Annonce n° " + listing.id : "Annonce";
        if (number.tagName === "A") {
            number.href = listing ? "listing.html?id=" + encodeURIComponent(listing.id)
                : "mandate.html?id=" + encodeURIComponent(mandateId);
        }
        var tagEl = $("[data-listing-status-tag]", line);
        tagEl.textContent = LISTING_TAGS[tag][0] +
            (tag === "PUBLISHED" ? " le " + formatShortDate(listing.publishedAt) : "");
        tagEl.className = "status-tag status-tag--" + LISTING_TAGS[tag][1];
    }

    // A mandate's count ("2", or "3+" for 3 or more) as a number, as ListingService.create does: 3
    function countOf(value) {
        var n = parseInt(value, 10);
        return isNaN(n) ? null : n;
    }

    function isoDate(ms) {
        var d = new Date(ms);
        return d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0") + "-" +
            String(d.getDate()).padStart(2, "0");
    }

    function plural(n, one, many) {
        return n + " " + (n > 1 ? many : one);
    }

    // PROTOTYPE: simulates POST /v1/listings { mandateId }. "owner" keeps the landlord's answers, so that each section
    // shows what the agent changed. [id] is the sample's fixed number (a simulated published listing).
    function createListing(mandateId, id) {
        var f = fieldsOf(mandateId);
        var fields = {
            city: f.city,
            neighbourhood: f.neighbourhoods[0] || "",
            landmark: "",
            accessDirections: "",
            latitude: null,
            longitude: null,
            // Not in UpdateListingRequest: shown next to the position only
            accuracy: null,
            propertyCategory: f.propertyCategory,
            propertyType: f.propertyType,
            // v2: a sale has no furniture question
            furnitureType: isSale(mandateId) ? null : f.furnitureType || null,
            rooms: countOf(f.rooms),
            bathrooms: null,
            livingRooms: null,
            kitchens: null,
            // v2 (#287): a plot of land is asked no parking; its answer is saved empty.
            parkings: f.propertyType === "LAND" ? null : countOf(f.parkings),
            area: f.area || null,
            // v2 (#274): a building's two counts pre-fill its "Le bien"; no other type carries a unit count.
            levels: f.levels || null,
            units: isSale(mandateId) && f.propertyType === "BUILDING" ? f.units || null : null,
            floorLevel: null,
            amenities: f.amenities.slice(),
            // v2 (#287): a land sale's ownership documents, pre-filled from the seller's declaration (none for any
            // other listing: the section offers them only for a SALE · LAND).
            ownershipDocuments: isSale(mandateId) && f.propertyType === "LAND"
                ? (f.ownershipDocuments || []).slice() : [],
            price: f.price,
            securityDeposit: f.securityDeposit || null,
            advanceRent: f.advanceRent || null,
            // #445: a rental listing inherits its mandate's lease term (ListingService); a sale has none.
            leaseTerm: isSale(mandateId) ? null : f.leaseTerm || null,
            noticePeriod: null,
            // PROTOTYPE: the mandates of this prototype have no availableFrom (V7_2)
            availableFrom: f.availableFrom || isoDate(Date.now() + 14 * DAY_MS),
            agentRemarks: ""
        };
        var ids = Object.keys(listings()).map(Number);
        var listing = {
            id: id || (ids.length ? Math.max.apply(null, ids) + 1 : 501),
            mandateId: String(mandateId),
            status: "DRAFT",
            createdAt: Date.now(),
            fields: fields,
            owner: JSON.parse(JSON.stringify(fields)),
            // When each section was last saved: a section counts once the agent has checked it on site
            checked: {},
            // { id, src, status: PENDING_VERIFICATION | VERIFIED | REJECTED, errorMessage? }, oldest first
            photos: []
        };
        saveListing(listing);
        return listing;
    }

    /*
     * v2 (#274): the building sample's listing, 701, created from mandate 305 on first visit (the session then keeps
     * it, like any DRAFT the agent creates). Its "Le bien" is already filled — Immeuble, 850 m², 3 levels, 12 units,
     * no bathrooms nor parking — and its other sections start like the other samples' (nothing checked, no photo).
     * ?id=701 opens it; a session cleared of its listings brings it back.
     */
    var BUILDING_LISTING_SAMPLE = { id: "701", mandateId: "305" };

    /*
     * v2 (#287): a land sale's listing, created from its seller's mandate on first visit like the building's.
     *   702 — DRAFT from mandate 302: 800 m², no parking, the seller's two documents pre-checked.
     *   703 — sent from mandate 307: the agent kept the seller's two documents (checked, read-only).
     *   704 — sent from mandate 308: the agent recorded none of the seller's documents (the owner line remains).
     *   705 — DRAFT from mandate 309: the seller declared no document at all (the empty state).
     * A sent sample is shown as it was audited: every section checked, five verified photos, its place and GPS
     * recorded. Each sample has its own mandate, so it keeps the mandate's single listing (listingOf).
     */
    var LAND_LISTING_SAMPLES = {
        "702": { mandateId: "302" },
        "703": {
            mandateId: "307", sent: true, documents: ["LAND_TITLE", "SURVEY_PLAN"],
            neighbourhood: "Nkolbisson", landmark: "Derrière l'école publique de Nkolbisson",
            accessDirections: "Portail vert au fond de la rue, à 200 m du carrefour.",
            latitude: 3.8578, longitude: 11.4489, accuracy: 9
        },
        "704": {
            mandateId: "308", sent: true, documents: [],
            neighbourhood: "Logbessou", landmark: "En face de la station-service du carrefour",
            accessDirections: "Deuxième parcelle après le château d'eau, clôture en parpaings.",
            latitude: 4.0865, longitude: 9.7768, accuracy: 7
        },
        "705": { mandateId: "309" }
    };

    /*
     * #375: a VERIFIED listing, verified but not yet published. From seller 312, whose own mandate it is, so it
     * never competes with the published 501 (203) nor the villa 601 (301). Every section was checked on site and its
     * five photos verified, and the listing passed its own check. The page shows a neutral *Publication en cours*
     * block: no ownership verdict is read, no owner verification is claimed, no publication gate is read; the
     * mandate's documents are only a likely cause, not an assertion. Nothing is published or retried here.
     */
    var VERIFIED_LISTING_SAMPLE = { id: "706", mandateId: "312", createdDaysAgo: 4, submittedDaysAgo: 2 };

    function ensureVerifiedSampleListing(id) {
        if (String(id) !== VERIFIED_LISTING_SAMPLE.id || listings()[id]) return;
        if (!ownsMandate(VERIFIED_LISTING_SAMPLE.mandateId)) return;
        var listing = createListing(VERIFIED_LISTING_SAMPLE.mandateId, VERIFIED_LISTING_SAMPLE.id);
        listing.createdAt = Date.now() - VERIFIED_LISTING_SAMPLE.createdDaysAgo * DAY_MS;
        listing.status = "VERIFIED";
        listing.submittedAt = Date.now() - VERIFIED_LISTING_SAMPLE.submittedDaysAgo * DAY_MS;
        listing.fields.neighbourhood = "Bonamoussadi";
        listing.fields.landmark = "À 200 m du carrefour Bonamoussadi";
        listing.fields.accessDirections = "Portail vert, 3e maison à droite après la pharmacie.";
        listing.fields.latitude = 4.09215;
        listing.fields.longitude = 9.7412;
        listing.fields.accuracy = 8;
        listing.fields.agentRemarks = "Villa libre depuis le 1er décembre. Visites en semaine après 17 h.";
        LISTING_SECTIONS.forEach(function (section) {
            listing.checked[section.key] = listing.submittedAt;
        });
        listing.photos = [1, 2, 3, 4, 5].map(function (n) {
            return { id: n, src: "assets/images/listing-" + n + ".jpg", status: "VERIFIED" };
        });
        saveListing(listing);
    }

    function ensureBuildingSampleListing(id) {
        if (String(id) !== BUILDING_LISTING_SAMPLE.id || listings()[id]) return;
        if (!ownsMandate(BUILDING_LISTING_SAMPLE.mandateId)) return;
        var listing = createListing(BUILDING_LISTING_SAMPLE.mandateId, BUILDING_LISTING_SAMPLE.id);
        saveListing(listing);
    }

    /*
     * #445: a DRAFT listing of landlord 207, whose mandate states a 2-month lease: its *Loyer et conditions* opens on
     * "2 mois" (listing/conditions.html?id=707), a choice the old 6/12/24/36 list didn't have, and a save that
     * doesn't touch it keeps 2 months.
     */
    var LEASE_LISTING_SAMPLE = { id: "707", mandateId: "207" };

    function ensureLeaseSampleListing(id) {
        if (String(id) !== LEASE_LISTING_SAMPLE.id || listings()[id]) return;
        if (!ownsMandate(LEASE_LISTING_SAMPLE.mandateId)) return;
        saveListing(createListing(LEASE_LISTING_SAMPLE.mandateId, LEASE_LISTING_SAMPLE.id));
    }

    function ensureLandSampleListing(id) {
        var sample = LAND_LISTING_SAMPLES[id];
        if (!sample || listings()[id] || !ownsMandate(sample.mandateId)) return;
        var listing = createListing(sample.mandateId, id);
        if (sample.sent) {
            // The agent's audit: the seller's documents, or none of them (704).
            listing.fields.ownershipDocuments = sample.documents.slice();
            listing.fields.neighbourhood = sample.neighbourhood;
            listing.fields.landmark = sample.landmark;
            listing.fields.accessDirections = sample.accessDirections;
            listing.fields.latitude = sample.latitude;
            listing.fields.longitude = sample.longitude;
            listing.fields.accuracy = sample.accuracy;
            listing.status = "PENDING";
            listing.submittedAt = Date.now() - 2 * DAY_MS;
            LISTING_SECTIONS.forEach(function (section) {
                listing.checked[section.key] = listing.submittedAt;
            });
            listing.photos = [1, 2, 3, 4, 5].map(function (n) {
                return { id: n, src: "assets/images/listing-" + n + ".jpg", status: "VERIFIED" };
            });
        }
        saveListing(listing);
    }

    // PROTOTYPE: ?id=701 / ?id=702 to 705 seed their sample listing on the first visit; ?id=706 (#375) too.
    function ensureSampleListing(id) {
        ensureBuildingSampleListing(id);
        ensureLeaseSampleListing(id);
        ensureLandSampleListing(id);
        ensureVerifiedSampleListing(id);
    }

    function goodPhotos(listing) {
        return listing.photos.filter(function (photo) {
            return photo.status !== "REJECTED";
        }).length;
    }

    function sectionDone(listing, key) {
        // A photo refused by the check is deleted (or replaced) before sending again
        if (key === "photos") return goodPhotos(listing) >= MIN_LISTING_PHOTOS && goodPhotos(listing) === listing.photos.length;
        if (key === "remarks") return true;
        return !!listing.checked[key];
    }

    // What's left before sending: "Emplacement, 2 photos".
    function missingSections(listing) {
        return sectionsOf(listing).filter(function (s) {
            return !s.optional && !sectionDone(listing, s.key);
        }).map(function (s) {
            if (s.key !== "photos") return sectionLabel(s, listing);
            var refused = listing.photos.length - goodPhotos(listing);
            var short = MIN_LISTING_PHOTOS - goodPhotos(listing);
            return [refused ? (refused > 1 ? "les photos refusées" : "la photo refusée") : null,
                short > 0 ? plural(short, "photo", "photos") : null].filter(Boolean).join(", ");
        });
    }

    function listingTitle(listing) {
        var f = listing.fields;
        var type = PROPERTY_TYPE_SHORT[f.propertyType] || PROPERTY_TYPE_LABELS[f.propertyType] || "Bien";
        return type + ", " + (f.neighbourhood || f.city);
    }

    // PROTOTYPE: no public portal here, the shared link is a stub.
    function publicUrlOf(listing) {
        return "https://ndopify.com/listing/" + encodeURIComponent(listing.id);
    }

    function amenityLabels(keys) {
        var labels = [];
        AMENITY_GROUPS.forEach(function (group) {
            group[1].forEach(function (a) {
                if (keys.indexOf(a[0]) !== -1) labels.push(a[1]);
            });
        });
        return labels;
    }

    // The checklist row's one line: the section's main values.
    function sectionSummary(listing, key) {
        var f = listing.fields;
        switch (key) {
            case "location":
                return [f.neighbourhood, f.landmark || "Point de repère à noter"].join(" · ");
            case "gps":
                return f.latitude != null
                    ? f.latitude.toFixed(5) + ", " + f.longitude.toFixed(5) + (f.accuracy ? " (± " + f.accuracy + " m)" : "")
                    : "À relever devant l'entrée du bien";
            case "property":
                // v2 (#274): a building reads its units and levels where a home reads its rooms.
                return [PROPERTY_TYPE_LABELS[f.propertyType], f.rooms != null ? plural(f.rooms, "chambre", "chambres") : null,
                    f.units != null ? plural(f.units, "unité", "unités") : null,
                    f.levels != null ? plural(f.levels, "étage", "étages") : null,
                    f.area ? f.area + " m²" : null].filter(Boolean).join(" · ");
            case "amenities":
                var road = f.amenities.filter(function (a) {
                    return ROAD_ACCESS_KEYS.indexOf(a) !== -1;
                });
                var others = f.amenities.length - road.length;
                return [road.length ? amenityLabels(road)[0] : "Accès à préciser",
                    others ? plural(others, "équipement", "équipements") : "aucun équipement"].join(" · ");
            case "terms":
                if (listingIsSale(listing)) return formatMoney(f.price);
                return formatMoney(f.price) + " / mois" +
                    (f.securityDeposit ? " · caution " + f.securityDeposit + " mois" : "");
            case "photos":
                var n = goodPhotos(listing);
                return (n ? plural(n, "photo", "photos") : "Aucune photo") +
                    (n < MIN_LISTING_PHOTOS ? " · " + MIN_LISTING_PHOTOS + " au moins" : "");
            default:
                return f.agentRemarks || "Aucune remarque";
        }
    }

    // [label, tag style] of a checklist row.
    function sectionState(listing, key) {
        var done = sectionDone(listing, key);
        if (key === "remarks") return listing.fields.agentRemarks ? ["Ajoutées", "success"] : ["Facultatif", "neutral"];
        if (done) return ["Vérifié", "success"];
        if (listing.rejection && listing.rejection.sections.indexOf(key) !== -1) return ["À corriger", "warning"];
        return [key === "photos" ? "À compléter" : "À vérifier", "warning"];
    }

    // The listing's agent card: the standard footer's contents, in its own box (photo or initials, name, WhatsApp).
    // Its profile link returns to the listing as it is shown, so the back chain survives the detour.
    function renderCoBrokerageAgent(agent, listingUrl) {
        fillAgentCard($("[data-agent-card]"), agent, listingUrl);
    }

    function initListing() {
        var params = new URLSearchParams(window.location.search);
        var id = params.get("id");
        var readOnly = id === String(CO_BROKERAGE_LISTING.id);
        // #556: ?under-offer=1 overlays the state on the read-only sample (its own mandate is under offer); the
        // owner's lens is recorded by the approved PRD page (docs/prd/001-offer-process/prototype/listing.html).
        var underOffer = readOnly && params.get("under-offer") === "1";
        // v2 (#274): ?id=701 seeds the building sample's DRAFT listing on its first visit.
        ensureSampleListing(id);
        var listing = readOnly ? CO_BROKERAGE_LISTING : listings()[id];
        if (underOffer) listing = Object.assign({}, listing, { underOffer: true });
        if (!listing || (!readOnly && !ownsMandate(listing.mandateId))) {
            $("[data-listing-locked]").hidden = false;
            // The static markup is ?id=706's render (#375): the locked view replaces it, as the script does everywhere.
            $("[data-listing]").hidden = true;
            // #754: the locked / unavailable view keeps production's fallback (a link to the Espace agent's mandates).
            $all("[data-mandate-link]").forEach(function (a) {
                a.href = "index.html#mandates-title";
                a.textContent = "← Accueil";
            });
            return;
        }
        // Another agent's listing belongs to another agent's mandate: never link to it. ?match= (a co-brokerage
        // match) returns to the search it came from; a ?back= (the profile's card) returns there; else the Espace agent.
        // #754: the short labels match production's ListingController (match > back > read-only > own listing).
        var back = params.get("back");
        // A same-origin path only: no scheme (`:`), no protocol-relative host, no backslash (the server's rule).
        var sameOrigin = back && back.indexOf(":") < 0 && back.indexOf("//") !== 0 && back.charAt(0) !== "\\" ? back : null;
        var matchId = readOnly ? params.get("match") : null;
        var mandateLink;
        var mandateLabel;
        if (matchId) {
            mandateLink = "mandate.html?id=204#match-9009-title";
            mandateLabel = "← Suivi des correspondances";
        } else if (sameOrigin) {
            mandateLink = sameOrigin;
            mandateLabel = "← Agent";
        } else if (readOnly) {
            mandateLink = "index.html";
            mandateLabel = "← Accueil";
        } else {
            mandateLink = "mandate.html?id=" + encodeURIComponent(listing.mandateId);
            mandateLabel = "← Mandat";
        }
        $all("[data-mandate-link]").forEach(function (a) {
            a.href = mandateLink;
            a.textContent = mandateLabel;
        });
        if (readOnly) {
            var listingUrl = "listing.html?id=" + encodeURIComponent(id) +
                (params.get("match") ? "&match=" + encodeURIComponent(params.get("match")) : "") +
                (sameOrigin ? "&back=" + encodeURIComponent(sameOrigin) : "");
            renderCoBrokerageAgent(listing.agent, listingUrl);
        }

        var share = $("[data-listing-share]");
        var shareLabel = $("[data-share-label]", share);
        var shareStatus = $("[data-share-status]");
        share.addEventListener("click", function () {
            var url = share.getAttribute("data-share-url");
            if (!url) return;
            var title = share.getAttribute("data-share-title") || document.title;
            if (typeof navigator.share === "function") {
                navigator.share({ title: title, url: url }).catch(function () { /* dismissed */ });
                return;
            }
            if (!navigator.clipboard || !navigator.clipboard.writeText) return;
            navigator.clipboard.writeText(url).then(function () {
                shareLabel.textContent = "Lien copié";
                shareStatus.textContent = "Lien copié.";
                window.setTimeout(function () {
                    shareLabel.textContent = "Partager";
                    shareStatus.textContent = "";
                }, 2000);
            }).catch(function () { /* nothing */ });
        });

        $("[data-listing-mandate]").textContent = listing.mandateId;
        $("[data-listing-created]").textContent = formatShortDate(listing.createdAt);

        var flash = $("[data-listing-flash]");
        var list = $("[data-checklist]");
        var template = $("[data-checklist-template]");
        var submit = $("[data-listing-submit]");
        var missing = $("[data-listing-missing]");

        /*
         * #375: a VERIFIED listing (the listing's own agent, not the read-only lens) reads the neutral hold label and
         * one neutral *Publication en cours* block above the checklist. No ownership verdict is read, no owner
         * verification is claimed, no publication gate is read, no ownership call; no reason is listed; the mandate's
         * documents are only a likely cause. The block's one action opens the mandate's
         * Documents section; it is not owner verification. No loading, empty or error state is added because there
         * is no new read.
         */
        function publicationHref() {
            return "mandate.html?id=" + encodeURIComponent(listing.mandateId) + "#documents-title";
        }

        // The one neutral block, server-rendered: shown exactly when the tag is the hold label; everything else as today.
        function renderPublication(hold) {
            var block = $("[data-listing-publication]");
            if (!block) return;
            block.hidden = !hold;
            var link = $("[data-listing-publication-link]", block);
            if (link) link.href = publicationHref();
        }

        function showFlash(text) {
            $("[data-listing-flash-text]").textContent = text;
            flash.hidden = false;
            flash.focus();
        }

        function render() {
            listing = readOnly ? CO_BROKERAGE_LISTING : listings()[id];
            if (underOffer) listing = Object.assign({}, listing, { underOffer: true });
            // #375: a VERIFIED listing (the listing's own agent, not the read-only lens) reads the neutral hold
            // label; no ownership verdict is read, no ownership call; every other status renders as today.
            var hold = listing.status === "VERIFIED" && !readOnly;
            var tag = listingTag(listing, hold);
            var editable = listing.status === "DRAFT";
            var title = (readOnly ? "" : "Annonce · ") + listingTitle(listing);
            document.title = title + " — Ndopify Partner Central";
            $("[data-listing-title]").textContent = title;
            $("[data-listing-meta]").hidden = readOnly;
            $("[data-listing-origin]").hidden = !readOnly;
            $("[data-listing-agent]").hidden = !readOnly;
            var agentList = $("[data-listing-agent-list]");
            if (agentList) agentList.hidden = !readOnly;
            // #427: the listing agent's co-brokerage share and estimate, in the "Bien d'un autre agent" block. The
            // figure belongs to the listing's mandate, so it reads the same with or without a ?match=.
            var coBrokerage = $("[data-listing-co-brokerage]");
            if (coBrokerage) {
                var coBrokerageInfo = readOnly && listing.coBrokerageShare != null
                    ? { share: listing.coBrokerageShare, amount: listing.coBrokerageAmount }
                    : null;
                coBrokerage.hidden = !coBrokerageInfo;
                if (coBrokerageInfo) {
                    $("[data-listing-co-brokerage-value]", coBrokerage).textContent = coBrokerageFigure(coBrokerageInfo);
                }
            }
            var tagEl = $("[data-listing-tag]");
            tagEl.textContent = LISTING_TAGS[tag][0] +
                (listing.status === "PUBLISHED" && tag !== "UNDER_OFFER" ? " le " + formatShortDate(listing.publishedAt) : "");
            // The hold label is a sentence: its pill wraps instead of widening the page on a phone.
            tagEl.className = "status-tag status-tag--" + LISTING_TAGS[tag][1] +
                (tag === "VERIFIED_HOLD" ? " status-tag--hold" : "");
            // #556: the one sentence the state adds, on the read-only lens only; the owner's agent keeps its page.
            $("[data-listing-under-offer]").hidden = !(listing.underOffer && readOnly);

            // A VERIFIED listing's *En vérification* panel gives way to the neutral *Publication en cours* block;
            // PUBLISHING keeps today's panel.
            var panelTag = tag === "PUBLISHING" ? "PENDING" : tag;
            var holdTag = tag === "VERIFIED_HOLD";
            $all("[data-listing-panel]").forEach(function (panel) {
                panel.hidden = readOnly || holdTag || panel.getAttribute("data-listing-panel") !== panelTag;
            });
            renderPublication(holdTag);
            if (listing.rejection) $("[data-rejection-reason]").textContent = listing.rejection.reason;
            if (listing.submittedAt) $("[data-submitted-at]").textContent = formatDate(listing.submittedAt);
            // PROTOTYPE: no public portal here, the link goes to a stub
            var publicUrl = ["PUBLISHED", "RENTED", "SOLD"].indexOf(listing.status) !== -1 ? publicUrlOf(listing) : null;
            $("[data-listing-public]").hidden = !publicUrl;
            if (publicUrl) {
                $("[data-listing-public-url]").href = publicUrl;
                share.setAttribute("data-share-url", publicUrl);
                share.setAttribute("data-share-title", "Annonce · " + listingTitle(listing));
                share.hidden = !(typeof navigator.share === "function" ||
                    (navigator.clipboard && navigator.clipboard.writeText));
            } else {
                share.hidden = true;
            }
            // Published: its activity (views, interested clients, visits, offers) — the same stats read model as
            // the mandate page (#737). Never another agent's.
            var stats = $("[data-listing-stats]");
            var statsText = readOnly || listing.status !== "PUBLISHED" ? ""
                : statsSummary(listing.mandateId, listing.id);
            stats.hidden = !statsText;
            $("[data-listing-stats-text]", stats).textContent = statsText;

            var done = sectionsOf(listing).filter(function (s) {
                return !s.optional && sectionDone(listing, s.key);
            }).length;
            $("[data-checklist-progress]").textContent = done + " sections sur " +
                (sectionsOf(listing).length - 1) + " vérifiées";

            // Each row opens its section: to edit it while a draft, to view it (read-only) once sent.
            // Another agent's listing has no section pages here: its rows are plain text.
            list.textContent = "";
            sectionsOf(listing).forEach(function (s) {
                var item = template.content.firstElementChild.cloneNode(true);
                var row = document.createElement(readOnly ? "div" : "a");
                row.className = "checklist__row";
                if (!readOnly) row.href = "listing/" + s.page + "?id=" + encodeURIComponent(id);
                while (item.firstChild) row.appendChild(item.firstChild);
                item.appendChild(row);
                $("[data-section-title]", item).textContent = sectionLabel(s, listing);
                $("[data-section-summary]", item).textContent = sectionSummary(listing, s.key);
                var state = sectionState(listing, s.key);
                var stateEl = $("[data-section-state]", item);
                stateEl.textContent = state[0];
                stateEl.className = "status-tag status-tag--" + state[1];
                list.appendChild(item);
            });

            var left = missingSections(listing);
            $("[data-listing-send]").hidden = readOnly || !editable;
            setActive(submit, left.length === 0);
            missing.textContent = left.length ? "Encore à faire : " + left.join(", ") + "." :
                "Tout est vérifié : vous pouvez envoyer l'annonce.";
        }

        function update(changes) {
            var current = listings()[id];
            Object.keys(changes).forEach(function (key) {
                current[key] = changes[key];
            });
            saveListing(current);
            render();
        }

        // PROTOTYPE: there's no submit endpoint yet (see above).
        submit.addEventListener("click", function () {
            if (!isActive(submit)) {
                missing.focus();
                return;
            }
            setActive(submit, false);
            submit.textContent = "Envoi…";
            window.setTimeout(function () {
                submit.textContent = "Envoyer pour vérification";
                update({ status: "PENDING", submittedAt: Date.now(), rejection: null });
                showFlash("Annonce envoyée. Nous vous préviendrons dès sa publication.");
            }, 600);
        });

        // PROTOTYPE: the check publishes the listing, its texts written by AI.
        $("[data-simulate-publish]").addEventListener("click", function () {
            var photos = listings()[id].photos.map(function (photo) {
                photo.status = "VERIFIED";
                return photo;
            });
            update({ status: "PUBLISHED", publishedAt: Date.now(), photos: photos });
            showFlash("L'annonce est publiée.");
        });

        // PROTOTYPE: the check sends it back, with a photo refused and the landmark to make clearer.
        $("[data-simulate-rejection]").addEventListener("click", function () {
            var current = listings()[id];
            var photo = current.photos.filter(function (p) {
                return p.status !== "REJECTED";
            })[0];
            if (photo) {
                photo.status = "REJECTED";
                photo.errorMessage = "Photo floue : reprenez-la à la lumière du jour.";
            }
            delete current.checked.location;
            current.status = "DRAFT";
            current.rejection = {
                at: Date.now(),
                reason: "Une photo est floue, et le point de repère ne suffit pas pour trouver le bien.",
                sections: ["location", "photos"]
            };
            saveListing(current);
            render();
            showFlash("L'annonce vous a été renvoyée pour correction.");
        });

        render();
        $("[data-listing]").hidden = false;

        var saved = params.get("saved");
        if (saved && SECTION_SAVED[saved]) {
            // v2: a sale's terms are its price
            showFlash(saved === "terms" && listingIsSale(listing) ? "Prix et conditions enregistrés." : SECTION_SAVED[saved]);
            params.delete("saved");
            window.history.replaceState(null, "", window.location.pathname + "?" + params.toString());
        }
    }

    /* listing/*.html: one section of the checklist. Its form only holds the section's fields. */

    // The questions of "Le bien" that apply to a property type (as offer-property.js: a plot of land is sold only,
    // under either use, and asks neither rooms, bathrooms, kitchens nor parking — #273, #275, #293).
    var LISTING_APPLIES = {
        furniture: function (a) {
            // v2: furniture is a rental question only
            return !currentListingSale && a.propertyCategory === "RESIDENTIAL" && a.propertyType !== "BUILDING";
        },
        rooms: function (a) {
            // v2 (#287): a plot of land is asked no room, as in *Proposer un bien* (#273).
            return a.propertyCategory === "RESIDENTIAL" && a.propertyType !== "LAND" &&
                ["ROOM", "STUDIO", "BUILDING"].indexOf(a.propertyType) === -1;
        },
        bathrooms: function (a) {
            // v2 (#274): a building sold as a whole asks neither bathrooms nor parking: it is counted by its units.
            return a.propertyType !== "LAND" && !(currentListingSale && a.propertyType === "BUILDING");
        },
        kitchens: function (a) {
            // v2 (#287): no kitchen either for a plot of land.
            return a.propertyCategory === "RESIDENTIAL" && a.propertyType !== "LAND" &&
                ["ROOM", "BUILDING"].indexOf(a.propertyType) === -1;
        },
        parkings: function (a) {
            // v2 (#274): a building sold as a whole asks no parking (nor parking spaces); a rental building keeps it.
            // v2 (#287): a plot of land has no parking question, whatever the mandate's use.
            return a.propertyType !== "ROOM" && a.propertyType !== "LAND" &&
                !(currentListingSale && a.propertyType === "BUILDING");
        },
        levels: function (a) {
            return ["HOUSE", "DUPLEX", "BUILDING"].indexOf(a.propertyType) !== -1;
        },
        // v2 (#274): a building sold is captured by its units, next to its levels; no other type asks a count of units.
        units: function (a) {
            return currentListingSale && a.propertyType === "BUILDING";
        },
        // v2 (#287): the ownership documents of a sale of land only (a rental, or the sale of another type, has none).
        ownershipDocuments: function (a) {
            return currentListingSale && a.propertyType === "LAND";
        },
        floorLevel: function (a) {
            return ["ROOM", "STUDIO", "APARTMENT", "OFFICE", "RETAIL"].indexOf(a.propertyType) !== -1;
        }
    };

    function fillListingForm(form, f) {
        $all("input, select, textarea", form).forEach(function (el) {
            var name = el.name;
            if (!name) return;
            // v2 (#287): the ownership documents of a land sale, checked one by one (an empty list is valid).
            if (name === "ownershipDocuments") {
                el.checked = (f.ownershipDocuments || []).indexOf(el.value) !== -1;
                return;
            }
            if (el.type === "checkbox") el.checked = f.amenities.indexOf(name) !== -1;
            else if (name === "roadAccess") el.checked = f.amenities.indexOf(el.value) !== -1;
            else if (el.type === "radio") el.checked = String(f[name]) === el.value;
            else if (el.getAttribute("data-kind") === "amount") el.value = f[name] ? f[name].toLocaleString("fr-FR") : "";
            else el.value = f[name] == null ? "" : f[name];
        });
    }

    // The section's values, as UpdateListingRequest names them. A question hidden for the type is saved empty.
    function readListingForm(form) {
        var values = {};
        var amenities = null;
        var documents = null;
        $all("input, select, textarea", form).forEach(function (el) {
            var name = el.name;
            if (!name) return;
            var hidden = !!el.closest("[hidden]");
            // v2 (#287): the ownership documents are their own list, not amenities; hidden ones aren't saved.
            if (name === "ownershipDocuments") {
                documents = documents || [];
                if (el.checked && !hidden) documents.push(el.value);
                return;
            }
            if (el.type === "checkbox" || name === "roadAccess") {
                amenities = amenities || [];
                if (el.checked && !hidden) amenities.push(el.type === "checkbox" ? name : el.value);
                return;
            }
            if (el.type === "radio") {
                if (!(name in values)) values[name] = null;
                if (el.checked && !hidden) values[name] = el.value;
                return;
            }
            var v = hidden ? "" : el.value.trim();
            var kind = el.getAttribute("data-kind");
            if (kind === "amount") values[name] = parseAmount(v);
            else if (kind === "int") values[name] = v === "" ? null : /^\d+$/.test(v) ? parseInt(v, 10) : NaN;
            else if (kind === "number") values[name] = v === "" ? null : Number(v);
            else values[name] = v;
        });
        if (amenities) values.amenities = amenities;
        if (documents) values.ownershipDocuments = documents;
        return values;
    }

    function ownerText(name, value) {
        switch (name) {
            case "propertyCategory":
                return CATEGORY_LABELS[value];
            case "propertyType":
                return PROPERTY_TYPE_LABELS[value];
            case "furnitureType":
                return LISTING_FURNITURE_LABELS[value];
            case "price":
                return formatMoney(value) + (currentListingSale ? "" : " / mois");
            case "securityDeposit":
            case "advanceRent":
                return value + " mois";
            case "area":
                return value + " m²";
            case "availableFrom":
                return formatDate(new Date(value + "T00:00").getTime());
            case "amenities":
                return amenityLabels(value).join(", ") || "aucun équipement";
            // v2 (#287): a land sale's declared documents, one per line's worth of labels, " · " between them.
            case "ownershipDocuments":
                return value.map(function (id) {
                    return OWNERSHIP_DOCUMENT_LABELS[id];
                }).filter(Boolean).join(" · ") || "Aucun document déclaré";
            default:
                return String(value);
        }
    }

    // "Indiqué par le propriétaire : …" under each field the agent changed from the landlord's answer.
    function syncOwnerHints(form, owner) {
        var values = readListingForm(form);
        $all("[data-owner-for]", form).forEach(function (hint) {
            var name = hint.getAttribute("data-owner-for");
            var was = owner[name];
            var now = values[name];
            var same = name === "amenities" || name === "ownershipDocuments"
                ? (was || []).slice().sort().join() === (now || []).slice().sort().join()
                : String(was == null ? "" : was) === String(now == null ? "" : now);
            hint.hidden = was == null || was === "" || same;
            hint.textContent = "Indiqué par le propriétaire : " + (was == null ? "" : ownerText(name, was));
        });
    }

    // [name, message] of each invalid field.
    var LISTING_RULES = {
        location: function (v) {
            var errors = [];
            if (!v.neighbourhood) errors.push(["neighbourhood", "Choisissez le quartier du bien."]);
            if (!v.landmark) errors.push(["landmark", "Indiquez un point de repère connu : école, carrefour, commerce…"]);
            return errors;
        },
        gps: function (v) {
            return v.latitude == null ? [["latitude", "Relevez la position GPS depuis le bien."]] : [];
        },
        property: function (v, form) {
            var errors = [];
            function shown(name) {
                var el = $('[name="' + name + '"]', form);
                return el && !el.closest("[hidden]");
            }
            if (!v.propertyCategory) errors.push(["propertyCategory", "Choisissez l'usage du bien."]);
            if (!v.propertyType) errors.push(["propertyType", "Choisissez le type de bien."]);
            if (shown("furnitureType") && !v.furnitureType) {
                errors.push(["furnitureType", "Indiquez si le bien est meublé."]);
            }
            ["rooms", "bathrooms", "livingRooms", "kitchens", "parkings", "levels", "units", "floorLevel", "area"]
                .forEach(function (name) {
                    if (!shown(name)) return;
                    // v2 (#274): a building sold is counted by its levels and its units, both required and bounded.
                    var building = currentListingSale && v.propertyType === "BUILDING";
                    var required = ["rooms", "bathrooms", "area"].indexOf(name) !== -1 ||
                        (building && (name === "levels" || name === "units"));
                    if (v[name] == null && required) errors.push([name, "Indiquez ce nombre, compté sur place."]);
                    else if (isNaN(v[name])) errors.push([name, "Indiquez un nombre entier."]);
                    else if (name === "area" && !(v.area > 0)) errors.push([name, "Indiquez la surface en m²."]);
                    else if (name === "levels" && building && (v.levels < 1 || v.levels > 30)) {
                        errors.push([name, "Indiquez un nombre d'étages, de 1 à 30."]);
                    } else if (name === "units" && (v.units < 1 || v.units > 500)) {
                        errors.push([name, "Indiquez un nombre d'unités, de 1 à 500."]);
                    }
                });
            return errors;
        },
        amenities: function (v) {
            var road = (v.amenities || []).filter(function (a) {
                return ROAD_ACCESS_KEYS.indexOf(a) !== -1;
            });
            return road.length ? [] : [["roadAccess", "Indiquez l'accès routier au bien."]];
        },
        terms: function (v) {
            var errors = [];
            // v2: a sale's price is a total, and it has no deposit
            if (currentListingSale) {
                if (v.price === null) errors.push(["price", "Indiquez le prix de vente."]);
                else if (isNaN(v.price)) errors.push(["price", "Indiquez le prix de vente en chiffres, en FCFA."]);
            } else {
                if (v.price === null) errors.push(["price", "Indiquez le loyer mensuel."]);
                else if (isNaN(v.price)) errors.push(["price", "Indiquez le loyer en chiffres, en FCFA par mois."]);
                if (!v.securityDeposit) errors.push(["securityDeposit", "Choisissez la caution demandée."]);
            }
            if (!v.availableFrom) errors.push(["availableFrom", "Indiquez la date à laquelle le bien est libre."]);
            else if (new Date(v.availableFrom + "T00:00").getTime() > Date.now() + 365 * DAY_MS) {
                errors.push(["availableFrom", "Choisissez une date dans les 12 prochains mois."]);
            }
            return errors;
        },
        remarks: function () {
            return [];
        }
    };

    function showListingErrors(form, errors) {
        $all(".field__error", form).forEach(function (el) {
            el.hidden = true;
        });
        $all("[aria-invalid]", form).forEach(function (el) {
            el.removeAttribute("aria-invalid");
        });
        errors.forEach(function (error) {
            var input = $('[data-field="' + error[0] + '"]', form) || $('[name="' + error[0] + '"]', form);
            setFieldError(input, $("#" + error[0] + "-error", form), error[1]);
        });
        if (errors.length) {
            var first = $('[data-field="' + errors[0][0] + '"]', form) || $('[name="' + errors[0][0] + '"]', form);
            first.focus();
        }
    }

    function initListingProperty(form) {
        function sync() {
            var category = ($('[name="propertyCategory"]:checked', form) || {}).value;
            $all('[name="propertyType"]', form).forEach(function (radio) {
                // v2 (#275): a plot of land is sold, never let, so a rental never offers *Terrain* at all — a rental
                // land stored before #275 is hidden too. v2 (#293): a sale offers it under Résidentiel and Commercial
                // alike (its data-categories), one row for both.
                // v2 (#274): a building sold is stored *Commercial*, which keeps the listing's usage: its row stays
                // offered under Résidentiel too (a legacy listing stored there), and a rental offers it there only.
                var fits = radio.closest("[data-categories]").getAttribute("data-categories").split(" ")
                    .indexOf(category) !== -1 && (radio.value !== "LAND" || currentListingSale) &&
                    (radio.value !== "BUILDING" || category === "RESIDENTIAL" || currentListingSale);
                radio.closest(".choice").hidden = !fits;
                if (!fits) radio.checked = false;
            });
            var a = {
                propertyCategory: category,
                propertyType: ($('[name="propertyType"]:checked', form) || {}).value
            };
            $all("[data-applies]", form).forEach(function (el) {
                el.hidden = !a.propertyType || !LISTING_APPLIES[el.getAttribute("data-applies")](a);
            });
            // v2 (#274): a building's levels are a required count, every other type keeps them optional.
            var optional = $("[data-levels-optional]", form);
            if (optional) optional.hidden = !!a.propertyType && LISTING_APPLIES.units(a);
        }
        $all('[name="propertyCategory"], [name="propertyType"]', form).forEach(function (radio) {
            radio.addEventListener("change", sync);
        });
        sync();
    }

    function initListingGps(form) {
        var button = $("[data-gps]", form);
        var result = $("[data-gps-result]", form);
        var weak = $("[data-gps-weak]", form);
        var error = $("#latitude-error", form);

        function show() {
            var lat = form.elements.latitude.value;
            var lng = form.elements.longitude.value;
            var accuracy = Number(form.elements.accuracy.value);
            result.hidden = !lat;
            if (!lat) return;
            $("[data-gps-coords]", result).textContent = Number(lat).toFixed(5) + ", " + Number(lng).toFixed(5) +
                (accuracy ? " (± " + accuracy + " m)" : "");
            $("[data-gps-map]", result).href = "https://www.google.com/maps/search/?api=1&query=" + lat + "," + lng;
            // Indoors or under a roof the phone guesses: the agent takes it again outside, at the door
            weak.hidden = !(accuracy > 50);
            button.textContent = "Relever à nouveau";
        }

        function set(coords) {
            form.elements.latitude.value = coords.latitude;
            form.elements.longitude.value = coords.longitude;
            form.elements.accuracy.value = Math.round(coords.accuracy);
            setFieldError(button, error, null);
            show();
        }

        button.addEventListener("click", function () {
            if (!navigator.geolocation) {
                setFieldError(button, error, "Ce navigateur ne donne pas la position : utilisez celui de votre téléphone.");
                return;
            }
            var label = button.textContent;
            setActive(button, false);
            button.textContent = "Localisation…";
            navigator.geolocation.getCurrentPosition(function (position) {
                setActive(button, true);
                set(position.coords);
            }, function (e) {
                setActive(button, true);
                button.textContent = label;
                setFieldError(button, error, e.code === 1
                    ? "Autorisez l'accès à votre position dans le navigateur, puis réessayez."
                    : "Position introuvable : sortez devant l'entrée du bien et réessayez.");
            }, { enableHighAccuracy: true, timeout: 15000, maximumAge: 0 });
        });

        // PROTOTYPE: a position in Bonapriso, for a computer without GPS.
        $("[data-simulate-gps]", form).addEventListener("click", function () {
            set({ latitude: 4.0335 + Math.random() / 1000, longitude: 9.6942 + Math.random() / 1000, accuracy: 8 });
        });

        show();
    }

    function initListingPhotos(listing, readonly) {
        var grid = $("[data-photos]");
        var template = $("[data-photo-template]");
        var count = $("[data-photo-count]");
        var error = $("#photos-error");
        var inputs = $all("[data-photo-input]");
        var live = $("[data-photo-live]");
        var progress = $("[data-photo-progress]");
        var progressText = $("[data-photo-progress-text]");
        var progressBar = $("[data-photo-progress-bar]");
        // The photos chosen and not sent yet, sent one after another ({ file, preview, sending }); the batch counts
        // the photos of the current run, so the progress reads "photo 3 sur 5" even after the first ones went
        var queue = [];
        var batch = 0;
        var sent = 0;

        function render() {
            listing = listings()[listing.id];
            grid.textContent = "";
            listing.photos.forEach(function (photo, i) {
                var item = template.content.firstElementChild.cloneNode(true);
                var img = $("img", item);
                img.src = photo.src;
                img.alt = "Photo " + (i + 1);
                var rejected = photo.status === "REJECTED";
                item.classList.toggle("photo--rejected", rejected);
                var note = $("[data-photo-note]", item);
                note.textContent = rejected ? photo.errorMessage : photo.status === "VERIFIED" ? "Vérifiée" : "Envoyée";
                $("[data-photo-delete]", item).hidden = !!readonly;
                $("[data-photo-delete]", item).setAttribute("aria-label", "Supprimer la photo " + (i + 1));
                $("[data-photo-delete]", item).addEventListener("click", function () {
                    // PROTOTYPE: ndopify-server can't delete a listing's image yet.
                    var current = listings()[listing.id];
                    current.photos = current.photos.filter(function (p) {
                        return p.id !== photo.id;
                    });
                    saveListing(current);
                    render();
                    announce(live, "Photo " + (i + 1) + " supprimée.");
                });
                grid.appendChild(item);
            });
            queue.forEach(function (waiting) {
                var tile = document.createElement("li");
                tile.className = "photo photo--pending" + (waiting.sending ? " photo--sending" : "");
                var img = document.createElement("img");
                img.src = waiting.preview;
                img.alt = "";
                img.width = 480;
                img.height = 480;
                var note = document.createElement("p");
                note.className = "photo__note";
                note.textContent = waiting.sending ? "Envoi…" : "En attente";
                tile.appendChild(img);
                tile.appendChild(note);
                grid.appendChild(tile);
            });
            progress.hidden = !queue.length;
            if (queue.length) {
                progressText.textContent = batch > 1
                    ? "Envoi de la photo " + (sent + 1) + " sur " + batch + "…"
                    : "Envoi de la photo…";
                progressBar.max = batch;
                progressBar.value = sent;
                progressBar.textContent = sent + " sur " + batch;
            }
            var good = goodPhotos(listing);
            var refused = listing.photos.length - good;
            count.textContent = plural(good, "photo", "photos") + (readonly ? "" : refused
                ? " · supprimez " + (refused > 1 ? "les photos refusées" : "la photo refusée") + " et reprenez-la"
                : good < MIN_LISTING_PHOTOS ? " · encore " + (MIN_LISTING_PHOTOS - good) + " au moins"
                    : " · c'est suffisant, ajoutez-en si utile");
            var full = listing.photos.length + queue.length >= MAX_LISTING_PHOTOS;
            // No new photo while a batch is sent: the page reloads once it's done (in production)
            inputs.forEach(function (input) {
                input.disabled = full || queue.length > 0;
                if (queue.length) input.closest("label").setAttribute("aria-disabled", "true");
                else input.closest("label").removeAttribute("aria-disabled");
            });
        }

        // Sends the first photo of the queue, then the next one
        function pump() {
            var item = queue[0];
            if (!item || item.sending) return;
            item.sending = true;
            render();
            // PROTOTYPE: simulates presign → PUT → attach (POST /v1/listings/{id}/images), kept small for the
            // session's storage, and slow enough to see the progress
            toThumbnail(item.file, function (src) {
                window.setTimeout(function () {
                    queue.shift();
                    URL.revokeObjectURL(item.preview);
                    sent++;
                    var current = listings()[listing.id];
                    if (src) {
                        current.photos.push({ id: Date.now() + Math.random(), src: src, status: "PENDING_VERIFICATION" });
                        if (!saveListing(current)) {
                            setFieldError(inputs[0], error, "Mémoire du prototype pleine : supprimez des photos.");
                        }
                    } else {
                        setFieldError(inputs[0], error, item.file.name + " ne peut pas être lue.");
                    }
                    if (!queue.length) {
                        announce(live, plural(sent, "photo envoyée", "photos envoyées") + ". " + count.textContent);
                        batch = 0;
                        sent = 0;
                    }
                    render();
                    pump();
                }, 900);
            }, 480);
        }

        // Each photo is sent as soon as it's taken, so a visit cut short loses nothing.
        function add(file) {
            if (ACCEPTED_TYPES.indexOf(file.type) === -1) {
                setFieldError(inputs[0], error, file.name + " n'est pas une photo JPEG, PNG ou WEBP.");
                return;
            }
            if (file.size > MAX_FILE_BYTES) {
                setFieldError(inputs[0], error, file.name + " dépasse 5 Mo.");
                return;
            }
            if (listings()[listing.id].photos.length + queue.length >= MAX_LISTING_PHOTOS) {
                setFieldError(inputs[0], error, MAX_LISTING_PHOTOS + " photos au plus.");
                return;
            }
            queue.push({ file: file, preview: URL.createObjectURL(file), sending: false });
            batch++;
        }

        if (readonly) {
            $("[data-photo-actions]").hidden = true;
            $(".photo-tips").hidden = true;
            $(".form__actions [data-back-link]").textContent = "Retour à l'annonce";
        }
        inputs.forEach(function (input) {
            input.addEventListener("change", function () {
                setFieldError(inputs[0], error, null);
                Array.prototype.forEach.call(input.files, add);
                input.value = "";
                if (!queue.length) return;
                announce(live, batch > 1 ? "Envoi de " + batch + " photos…" : "Envoi de la photo…");
                render();
                pump();
            });
        });
        render();
    }

    // A sent section: its answers only (the choices not taken and the empty fields left out), nothing to act on.
    function showListingReadonly(form, listing) {
        syncOwnerHints(form, listing.owner);
        form.classList.add("listing-readonly");
        $all(".field, fieldset.choices", form).forEach(function (group) {
            var answered = $all("input, select, textarea", group).some(function (el) {
                return el.type === "checkbox" || el.type === "radio" ? el.checked : el.value.trim() !== "";
            });
            if (!answered) group.hidden = true;
        });
        $all("input, select, textarea, button", form).forEach(function (el) {
            el.disabled = true;
        });
        $all("[data-gps], [data-gps-prototype], [data-gps-hint], [data-gps-weak], [data-section-submit], [data-documents-hint]", form)
            .forEach(function (el) {
                el.hidden = true;
            });
        $all(".form__actions [data-back-link]", form).forEach(function (a) {
            a.textContent = "Retour à l'annonce";
            a.className = "btn btn--primary";
        });
        form.addEventListener("submit", function (event) {
            event.preventDefault();
        });
    }

    function initListingSection() {
        var section = document.body.getAttribute("data-section");
        var id = new URLSearchParams(window.location.search).get("id");
        ensureSampleListing(id);
        var listing = listings()[id];
        var back = "../listing.html?id=" + encodeURIComponent(id);
        $all("[data-back-link]").forEach(function (a) {
            a.href = back;
        });
        // #754: only the top back link is shortened; the form's own Annuler / Terminé / Retour à l'annonce keeps
        // its wording. A locked or unavailable listing falls back to the Espace agent (production's template).
        $all(".back-link [data-back-link]").forEach(function (a) {
            a.href = back;
            a.textContent = "← Annonce";
        });
        var locked = $("[data-section-locked]");
        if (!listing || !ownsMandate(listing.mandateId)) {
            locked.hidden = false;
            $all(".back-link [data-back-link]").forEach(function (a) {
                a.href = "../index.html#mandates-title";
                a.textContent = "← Accueil";
            });
            return;
        }
        // v2 (#274): a building's checklist has no "Eau, électricité, accès" row, so its section page is not part of
        // the visit: a hand-typed URL goes back to the checklist, as a section that no longer opens does.
        if (section === "amenities" && isBuildingListing(listing)) {
            window.location.replace(back);
            return;
        }
        // v2: a sale's wording and fields (data-sale-text, data-rental-only)
        currentListingSale = listingIsSale(listing);
        applyDealWording(currentListingSale);
        // Sent: nothing changes during the check nor once published, the section is only shown
        var readonly = listing.status !== "DRAFT";
        if (readonly) {
            $("[data-section-readonly-text]").textContent = (listing.status === "PUBLISHED"
                ? "Annonce publiée le " + formatDate(listing.publishedAt)
                : "Annonce en vérification depuis le " + formatDate(listing.submittedAt)) +
                " : voici ce que vous avez relevé, il ne peut plus être modifié.";
            $("[data-section-readonly]").hidden = false;
            // The instruction is for the visit
            $("[data-section-content] .page-intro > p:last-child").hidden = true;
        }
        document.title = $("[data-section-content] h1").textContent + " · " + listingTitle(listing) + " — Ndopify Partner Central";
        $("[data-section-meta]").textContent = "Annonce · " + listingTitle(listing) + " · mandat n° " +
            listing.mandateId;
        $("[data-section-content]").hidden = false;
        if (section === "photos") {
            initListingPhotos(listing, readonly);
            return;
        }

        var form = $("[data-section-form]");
        fillListingForm(form, listing.fields);
        if (section === "property") initListingProperty(form);
        if (section === "gps") initListingGps(form);
        if (readonly) {
            showListingReadonly(form, listing);
            return;
        }
        if (section === "terms") form.elements.availableFrom.min = isoDate(Date.now());
        function sync(event) {
            syncOwnerHints(form, listing.owner);
            // A field's error goes once it's changed
            var name = event && event.target.name;
            var error = name && $("#" + name + "-error", form);
            if (error) setFieldError(event.target, error, null);
        }
        form.addEventListener("input", sync);
        form.addEventListener("change", sync);
        sync();

        var submit = $("[data-section-submit]", form);
        form.addEventListener("submit", function (event) {
            event.preventDefault();
            if (!isActive(submit)) return;
            var values = readListingForm(form);
            var errors = LISTING_RULES[section](values, form);
            showListingErrors(form, errors);
            if (errors.length) return;
            // PROTOTYPE: simulates POST /v1/listings/{id} (UpdateListingRequest: every field, with the version)
            setActive(submit, false);
            submit.textContent = "Enregistrement…";
            window.setTimeout(function () {
                var current = listings()[id];
                Object.keys(values).forEach(function (key) {
                    current.fields[key] = values[key];
                });
                current.checked[section] = Date.now();
                saveListing(current);
                window.location.href = back + "&saved=" + section;
            }, 500);
        });
    }

    /* ---------- mandate/close.html — close a mandate (counterpart, rent, confirmation) ---------- */

    function closeDrafts() {
        try {
            return JSON.parse(store.get(KEYS.close)) || {};
        } catch (e) {
            return {};
        }
    }

    function closeDraft(mandateId) {
        return closeDrafts()[mandateId] || {};
    }

    function saveCloseDraft(mandateId, draft) {
        var all = closeDrafts();
        all[mandateId] = draft;
        store.set(KEYS.close, JSON.stringify(all));
    }

    function clearCloseDraft(mandateId) {
        var all = closeDrafts();
        delete all[mandateId];
        store.set(KEYS.close, JSON.stringify(all));
    }

    // Only a match the client answered interested is evidence of the deal (a visit request is an accepted match too).
    function interestedMatch(m) {
        var answer = answerOf(m);
        return m.status === "ACCEPTED" || answer === "ACCEPTED" || answer === "VISIT";
    }

    // The clients a landlord's rental may have been made with: the interested ones among the listing's Propositions.
    // Another agent's client can't be named nor its mandate closed.
    function closeClients(mandateId) {
        if (MANDATES[mandateId].party !== "bailleur") return [];
        var listing = cardListingOf(mandateId);
        if (!listing || listing.status !== "PUBLISHED") return [];
        return listingProposalsOf(mandateId).filter(function (m) {
            return !m.otherAgent && interestedMatch(m);
        });
    }

    // The listings a search may have ended on: the interested matches only.
    function closeListings(mandateId) {
        if (MANDATES[mandateId].party === "bailleur") return [];
        // #731: a stayed match's listing is off the market, never a candidate to close on.
        return matchesOf(mandateId).filter(function (m) {
            return interestedMatch(m) && !matchListingClosed(m);
        });
    }

    // The client's interest, as the closing lists word it: "Intéressé le 29 oct. · visite le 5 nov.".
    function interestLabel(m) {
        if (!interestedMatch(m)) return "En attente de réponse";
        var text = "Intéressé" + (m.answeredAt ? " le " + formatShortDate(m.answeredAt) : "");
        if (answerOf(m) === "VISIT" && m.visit && m.visit.at) text += " · visite le " + formatShortDate(m.visit.at);
        return text;
    }

    // One client, as a choice: "Sandrine Eboa / Intéressé le 29 oct. · visite le 5 nov.".
    function closeClientOption(m, index) {
        var label = document.createElement("label");
        label.className = "choice";
        var input = document.createElement("input");
        input.type = "radio";
        input.name = "closeCounterpart";
        input.value = m.mandateId ? String(m.mandateId) : "client-" + index;
        label.appendChild(input);

        var text = document.createElement("span");
        text.textContent = m.client;
        var meta = document.createElement("span");
        meta.className = "close-client__meta";
        meta.textContent = interestLabel(m);
        text.appendChild(meta);
        label.appendChild(text);
        return label;
    }

    // One listing, as a choice: "Appartement · 3 chambres, Bonapriso — annonce n° 3012 / 240K FCFA / mois · Intéressé…".
    // A sale's search reads the sale price, no "/ mois"; another agent's listing names that agent.
    function closeListingOption(m, mandateId) {
        var label = document.createElement("label");
        label.className = "choice";
        var input = document.createElement("input");
        input.type = "radio";
        input.name = "closeCounterpart";
        input.value = String(m.listingId);
        label.appendChild(input);

        var text = document.createElement("span");
        text.textContent = matchTitle(m) + ", " + m.neighbourhood + " — annonce n° " + m.listingId;
        var meta = document.createElement("span");
        meta.className = "close-client__meta";
        meta.textContent = formatPriceOf(mandateId, m.price) +
            (isSale(mandateId) && m.coBrokerage && m.agent ? " · chez " + m.agent.name : "") + " · " +
            interestLabel(m);
        text.appendChild(meta);
        label.appendChild(text);
        return label;
    }

    // A client whose search the prototype knows (204): its mandate is closed with this one.
    function ownSearchOf(client) {
        return client && client.mandateId && MANDATES[client.mandateId] && ownsMandate(client.mandateId)
            ? client.mandateId : null;
    }

    // The mandate of the listing, when the prototype models it: only 501 (mandate 203) and the sale sample's published
    // listing 601 (mandate 301) have one; the fixtures' other listings don't. Served, every listing has its mandate:
    // close it only when it's the agent's.
    function listingMandateOf(listingId) {
        if (String(listingId) === "501") return "203";
        if (String(listingId) === SIMULATED_SALE_LISTING.id) return SIMULATED_SALE_LISTING.mandateId;
        var all = listings();
        var key = Object.keys(all).filter(function (k) {
            return String(all[k].id) === String(listingId);
        })[0];
        return key ? all[key].mandateId : null;
    }

    function listingById(listingId) {
        var all = listings();
        var key = Object.keys(all).filter(function (k) {
            return String(all[k].id) === String(listingId);
        })[0];
        return key ? all[key] : null;
    }

    // "Appartement · 3 chambres, Bonapriso · annonce n° 501", without the listing when there's none.
    function closeDealLabel(mandateId) {
        var f = fieldsOf(mandateId);
        var rooms = countOf(f.rooms);
        var label = (PROPERTY_TYPE_LABELS[f.propertyType] || "Bien") +
            (rooms ? " · " + plural(rooms, "chambre", "chambres") : "");
        if (f.neighbourhoods[0]) label += ", " + f.neighbourhoods[0];
        var listing = cardListingOf(mandateId);
        return listing ? label + " · annonce n° " + listing.id : label;
    }

    function initMandateClose() {
        var query = new URLSearchParams(window.location.search);
        var id = query.get("id");
        // The prototype's ?listing=published (a published listing without going through listing.html) goes along.
        var backParams = new URLSearchParams(window.location.search);
        backParams.delete("step");
        backParams.delete("counterpart");
        backParams.delete("counterparts");
        $all("[data-back-link]").forEach(function (a) {
            a.href = "../mandate.html?" + backParams.toString();
        });

        if (!ownsMandate(id)) {
            $("[data-close-locked]").hidden = false;
            return;
        }
        // v2: a sale closes on the sale price (no periodicity), with the buyer / seller words.
        var sale = isSale(id);
        applyDealWording(sale, document);
        var initial = stateOf(id);
        if (initial.status !== "APPROVED") {
            $("[data-close-locked-title]").textContent = initial.status === "CLOSED" ||
                initial.status === "CANCELLED"
                ? "Ce mandat n'est plus actif" : "Ce mandat ne peut pas encore être fermé";
            $("[data-close-locked-text]").textContent = initial.status === "CLOSED" ||
                initial.status === "CANCELLED"
                ? "Il ne figure plus dans vos mandats en cours."
                : sale ? "Ce mandat se ferme une fois le contrat signé par " +
                    partyWords(MANDATES[id]).the + "."
                    : "Un mandat se ferme une fois approuvé par le client.";
            $("[data-close-locked]").hidden = false;
            return;
        }

        var mandate = MANDATES[id];
        var owner = mandate.party === "bailleur";
        var form = $("[data-close-form]");
        var next = $("[data-close-next]", form);
        var back = $("[data-close-back]", form);
        var stepsBox = $("[data-close-steps]", form);
        var counterpartBox = $("[data-close-counterparts]", form);
        var counterpartError = $("#counterpart-error", form);
        var price = $("#finalPrice", form);
        var priceError = $("#finalPrice-error", form);

        // Step 1 is the deal's other side: the client / buyer of a listing, the listing of a search.
        var counterpartStep = owner ? "client" : "listing";
        $('[data-close-step="counterpart"]', form).setAttribute("data-close-step", counterpartStep);
        $("[data-counterpart-legend]", form).textContent = owner
            ? (sale ? "À quel acheteur le bien a-t-il été vendu ?" : "Avec quel client le bien a-t-il été loué ?")
            : "Sur quel bien la recherche s'est-elle conclue ?";
        $("[data-counterpart-hint]", form).textContent = owner
            ? (sale ? "Les acheteurs qui ont répondu intéressés. Il peut aussi avoir été vendu autrement."
                : "Les clients qui ont répondu intéressés. Il peut aussi avoir été loué autrement.")
            : (sale ? "Les biens qui ont intéressé l'acheteur. Il peut aussi avoir acheté ailleurs."
                : "Les biens qui ont intéressé le client. Il peut aussi avoir trouvé ailleurs.");
        $all("[data-none]", form).forEach(function (el) {
            el.hidden = el.getAttribute("data-none") !== (owner ? "client" : "listing");
        });

        var candidates = owner ? closeClients(id) : closeListings(id);
        var draft = closeDraft(id);
        // The landlord's listing, only for a listing mandate (a search has none of its own).
        var listing = owner ? cardListingOf(id) : null;
        var STEP_LABELS = {
            client: sale ? "Acheteur" : "Client", listing: "Bien", price: sale ? "Prix" : "Loyer",
            confirm: "Confirmation"
        };

        document.title = "Fermer le mandat " + id + " — Ndopify Partner Central";
        $("[data-close-title]").textContent = titleOf(id);
        $("[data-close-number]").textContent = id;

        // PROTOTYPE: the counterpart step's two failures. ?counterparts=unavailable, the list it needs couldn't be
        // read (ndopify-server failing): nothing closes. ?counterpart=gone, the answer kept from the step is no longer
        // in the list (its search closed meanwhile, another tab): the served wizard starts again on the step.
        if (query.get("counterparts") === "unavailable") {
            $("[data-close-unavailable-text]").textContent = owner
                ? (sale ? "Les acheteurs du bien n'ont pas pu être lus." : "Les clients du bien n'ont pas pu être lus.")
                : "Les biens de la recherche n'ont pas pu être lus.";
            var retry = new URLSearchParams(window.location.search);
            retry.delete("counterparts");
            $("[data-close-retry]").href = "close.html?" + retry.toString();
            $("[data-close-unavailable]").hidden = false;
            return;
        }
        var keptCounterpart = owner ? draft.client : draft.listing;
        var gone = query.get("counterpart") === "gone" ||
            (keptCounterpart !== undefined && keptCounterpart !== "none" && candidates.length > 0 &&
                !counterpartChosen());
        if (gone) {
            draft = {};
            saveCloseDraft(id, draft);
            $("[data-counterpart-conflict-title]").textContent = owner
                ? (sale ? "L'acheteur choisi n'est plus disponible." : "Le client choisi n'est plus disponible.")
                : "Le bien choisi n'est plus disponible.";
            $("[data-counterpart-conflict-text]").textContent =
                "Choisissez-en un autre : ce mandat n'a pas encore été fermé.";
            $("[data-counterpart-conflict]").hidden = false;
        }

        // The step is skipped when there is no candidate at all (nothing to pick from).
        var steps = (candidates.length ? [counterpartStep] : []).concat(["price", "confirm"]);

        function chosenClient() {
            if (draft.client === undefined || draft.client === "none") return null;
            return candidates.filter(function (m) {
                return String(m.mandateId) === draft.client;
            })[0] || null;
        }

        function chosenMatch() {
            if (draft.listing === undefined || draft.listing === "none") return null;
            return candidates.filter(function (m) {
                return String(m.listingId) === draft.listing;
            })[0] || null;
        }

        function counterpartChosen() {
            if (owner) {
                return draft.client === "none" || candidates.some(function (m) {
                    return String(m.mandateId) === draft.client;
                });
            }
            return draft.listing === "none" || candidates.some(function (m) {
                return String(m.listingId) === draft.listing;
            });
        }

        // The steps are answered in order: a step beyond the first missing one isn't shown (a server redirect).
        function stepComplete(name) {
            if (name === counterpartStep) return counterpartChosen();
            if (name === "price") return typeof draft.price === "number" && draft.price > 0;
            return true;
        }

        var firstIncomplete = steps.findIndex(function (name) {
            return !stepComplete(name);
        });
        if (firstIncomplete === -1) firstIncomplete = steps.length - 1;
        var requested = steps.indexOf(query.get("step"));
        var step = requested === -1 ? 0 : Math.min(requested, firstIncomplete);

        // The prototype's ?listing=published survives the steps, like the served session keeps the draft.
        function stepUrl(name) {
            var params = new URLSearchParams(window.location.search);
            params.set("id", id);
            params.set("step", name);
            return "close.html?" + params.toString();
        }

        function goTo(name) {
            window.location.href = stepUrl(name);
        }

        function renderCounterparts() {
            counterpartBox.textContent = "";
            candidates.forEach(function (m, index) {
                var label = owner ? closeClientOption(m, index) : closeListingOption(m, id);
                var input = $("input", label);
                input.checked = owner ? draft.client === input.value : draft.listing === input.value;
                counterpartBox.appendChild(label);
            });
            var none = $('[data-none="' + (owner ? "client" : "listing") + '"] input', form);
            none.checked = (owner ? draft.client : draft.listing) === "none";
        }

        // The rent step starts at the property's price; for an outside property, the search's budget.
        function defaultPrice() {
            if (owner) return fieldsOf(id).price;
            var match = chosenMatch();
            return match ? match.price : fieldsOf(id).price;
        }

        function fillRecap() {
            var client = owner ? chosenClient() : null;
            var searchId = owner ? ownSearchOf(client) : null;
            var match = owner ? null : chosenMatch();
            var counterpart = match ? listingMandateOf(match.listingId) : null;

            $("[data-recap-listing]", form).textContent = owner
                ? closeDealLabel(id)
                : (match ? matchTitle(match) + ", " + match.neighbourhood + " · annonce n° " + match.listingId
                    : "Un bien hors de vos annonces");
            $("[data-recap-client]", form).textContent = owner
                ? (client ? client.client + (searchId
                    ? (sale ? " — son mandat sera aussi fermé" : " — sa recherche sera aussi fermée") : "")
                    : sale ? "Aucun acheteur de vos recherches" : "Aucun client de vos recherches")
                : contactName(contactOf(id));
            $("[data-recap-price]", form).textContent = formatPriceOf(id, draft.price);

            // What confirming does: this mandate, the listing, the deal's other mandate when the agent owns it. Another
            // agent's listing stays on the market with its own mandate: never claimed as withdrawn here.
            // #433: what will happen, in the future, ending "Définitif." (MandateCloseViews says the same).
            var note;
            var closes = ["Le mandat n° " + id];
            var listingNote = "";
            if (owner) {
                if (client && searchId) closes.push(sale
                    ? "le mandat de l'acheteur " + client.client + " n° " + searchId
                    : "la recherche de " + client.client);
                if (listing) listingNote = "l'annonce n° " + listing.id + (sale ? " marquée vendue" : " retirée du marché");
            } else if (match && !(sale && match.coBrokerage)) {
                closes.push("le mandat " + (sale ? "du vendeur" : "du bailleur") + (counterpart ? " n° " + counterpart : ""));
                listingNote = "l'annonce n° " + match.listingId + (sale ? " marquée vendue" : " retirée du marché");
            }
            note = closes.join(" et ") + (closes.length > 1 ? " seront fermés" : " sera fermé");
            if (!owner && sale && match && match.coBrokerage) {
                note += " ; l'annonce n° " + match.listingId + ", gérée par " +
                    (match.agent && match.agent.name ? match.agent.name : "un autre agent") + ", reste sur le marché";
            } else if (listingNote) {
                note += ", " + listingNote;
            } else if (!owner) {
                note += ", aucune annonce retirée du marché";
            }
            $("[data-recap-note]", form).textContent = note + ". Définitif.";
        }

        function render() {
            var current = steps[step];
            $all("[data-close-step]", form).forEach(function (el) {
                el.hidden = el.getAttribute("data-close-step") !== current;
            });

            stepsBox.textContent = "";
            steps.forEach(function (name, i) {
                var li = document.createElement("li");
                li.className = "close-steps__item";
                li.setAttribute("data-done", i < step ? "true" : "false");
                if (i === step) li.setAttribute("aria-current", "step");
                var mark = document.createElement("span");
                mark.className = "close-steps__mark";
                mark.textContent = i < step ? "✓" : String(i + 1);
                li.appendChild(mark);
                var label = document.createElement("span");
                label.textContent = STEP_LABELS[name];
                li.appendChild(label);
                stepsBox.appendChild(li);
            });

            back.textContent = step === 0 ? "Retour au mandat" : "Précédent";
            next.textContent = current === "confirm" ? "Confirmer la fermeture" : "Continuer";
            if (current === counterpartStep) renderCounterparts();
            if (current === "price") {
                price.value = (typeof draft.price === "number" ? draft.price : defaultPrice())
                    .toLocaleString("fr-FR");
            }
            if (current === "confirm") fillRecap();

            var first = $("input", $('[data-close-step="' + current + '"]', form));
            (first || next).focus();
        }

        // A client's search, closed with the landlord's mandate (one deal = one match).
        function closeSearchMandate(mandateId, amount, listingId) {
            if (!mandateId || !MANDATES[mandateId] || !ownsMandate(mandateId)) return;
            var state = stateOf(mandateId);
            if (state.status === "CLOSED" || state.status === "CANCELLED") return;
            state.status = "CLOSED";
            state.closedAt = Date.now();
            state.finalPrice = amount;
            state.closedByMandate = id;
            if (listingId) state.closedListingId = listingId;
            saveState(mandateId, state);
        }

        // The landlord's mandate, closed with the search: only when the listing is the agent's own.
        function closeListingMandate(mandateId, amount, listingId, clientName, searchId) {
            if (!mandateId || !MANDATES[mandateId] || !ownsMandate(mandateId)) return;
            var state = stateOf(mandateId);
            if (state.status === "CLOSED" || state.status === "CANCELLED") return;
            state.status = "CLOSED";
            state.closedAt = Date.now();
            state.finalPrice = amount;
            state.closedClientName = clientName;
            state.closedClientMandate = searchId;
            state.closedListingId = listingId;
            saveState(mandateId, state);
        }

        function confirmClose() {
            var client = owner ? chosenClient() : null;
            var searchId = owner ? ownSearchOf(client) : null;
            var match = owner ? null : chosenMatch();
            var counterpart = match ? listingMandateOf(match.listingId) : null;

            var changes = { status: "CLOSED", closedAt: Date.now(), finalPrice: draft.price };
            if (owner) {
                if (listing) changes.closedListingId = listing.id;
                changes.closedClientName = client ? client.client : null;
                changes.closedClientMandate = searchId;
                // v2: a sale closed without a counterpart records the outside deal; a rental records nothing, as before.
                if (sale && !client) changes.closedOutside = true;
            } else if (match) {
                changes.closedListingId = match.listingId;
                if (counterpart) changes.closedByMandate = counterpart;
            }

            setActive(next, false);
            next.textContent = "Fermeture…";
            window.setTimeout(function () {
                // PROTOTYPE: ListingService.onMandateClosed → SOLD for a sale, RENTED for a rental. A listing the agent
                // never created (the samples' ?listing=published) is written to the session now, so that it's SOLD.
                var saved = owner
                    ? (listingOf(id) || (listing && simulatedSaleListingSaved(id)))
                    : (match ? (listingById(match.listingId) ||
                        simulatedSaleListingSaved(listingMandateOf(match.listingId))) : null);
                if (saved) {
                    saved.status = listingIsSale(saved) ? "SOLD" : "RENTED";
                    saved.closedAt = Date.now();
                    saveListing(saved);
                }
                if (owner) {
                    closeSearchMandate(searchId, draft.price, listing ? listing.id : null);
                } else if (match && counterpart) {
                    closeListingMandate(counterpart, draft.price, match.listingId, contactName(contactOf(id)), id);
                }

                var state = stateOf(id);
                Object.keys(changes).forEach(function (key) {
                    state[key] = changes[key];
                });
                saveState(id, state);
                clearCloseDraft(id);
                window.location.href = "../mandate.html?id=" + encodeURIComponent(id) + "&closed=1";
            }, 600);
        }

        // No preselection: the agent answers, "none" (another client / an outside property) included.
        form.addEventListener("change", function (event) {
            if (event.target.name === "closeCounterpart") {
                setFieldError($('[name="closeCounterpart"]', form), counterpartError, null);
            }
        });

        price.addEventListener("input", function () {
            setFieldError(price, priceError, null);
        });

        back.addEventListener("click", function () {
            if (step === 0) {
                clearCloseDraft(id);
                window.location.href = "../mandate.html?id=" + encodeURIComponent(id);
                return;
            }
            goTo(steps[step - 1]);
        });

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            if (!isActive(next)) return;
            var current = steps[step];

            if (current === counterpartStep) {
                var input = $('[name="closeCounterpart"]:checked', form);
                if (!input) {
                    setFieldError($('[name="closeCounterpart"]', form), counterpartError,
                        owner ? (sale ? "Choisissez l'acheteur, ou « vendu à un autre acheteur »."
                            : "Choisissez le client, ou « loué à un autre client ».")
                            : "Choisissez le bien, ou « un bien hors de vos annonces ».");
                    $('[name="closeCounterpart"]', form).focus();
                    return;
                }
                if (owner) draft.client = input.value;
                else draft.listing = input.value;
                saveCloseDraft(id, draft);
                goTo("price");
                return;
            }
            if (current === "price") {
                var digits = price.value.replace(/[\s.]/g, "");
                var amount = parseInt(digits, 10);
                if (!/^\d+$/.test(digits) || !(amount > 0)) {
                    setFieldError(price, priceError, sale ? "Indiquez le prix de vente final, en FCFA."
                        : "Indiquez le loyer convenu, en FCFA par mois.");
                    price.focus();
                    return;
                }
                draft.price = amount;
                saveCloseDraft(id, draft);
                goTo("confirm");
                return;
            }
            confirmClose();
        });

        render();
        $("[data-close-page]").hidden = false;
    }

    /* ---------- mandate/contract.html ---------- */

    // The commission field's one message, whatever the mistake: MandateContractRules words the server's.
    var COMMISSION_ERROR = "Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.";

    // 1 to 20, a comma or a dot, two decimals at most — what MandateContractRules accepts, checked again on the page.
    function validCommission(value) {
        var typed = String(value).trim();
        if (!/^\d{1,2}([.,]\d{1,2})?$/.test(typed)) return false;
        var rate = Number(typed.replace(",", "."));
        return rate >= 1 && rate <= 20;
    }

    // #447: the contract templates' own words for the moving period (MandateContractGenerator), not the mandate
    // page's "Dans moins de 1 mois".
    var CONTRACT_MOVING_LABELS = {
        WITHIN_1_MONTH: "Dans moins d'1 mois",
        WITHIN_3_MONTHS: "Dans 1 à 3 mois",
        AFTER_3_MONTHS: "Dans plus de 3 mois"
    };

    // An amount as a contract prints it: in full, never short ("150 000 FCFA"). PROTOTYPE: fr-FR grouping and FCFA;
    // production's TenantFormatter (monetaryFormat, currency symbol).
    function contractMoney(amount) {
        return Number(amount || 0).toLocaleString("fr-FR").replace(/[\u202f\u00a0]/g, "\u00A0") + "\u00A0FCFA";
    }

    // "Ce que le client signera" (#447): the identity line and the [term, value, hint?] rows of the mandate's terms,
    // in the order and words of the contract template the mandate's type picks (search.mjml, listing.mjml,
    // search_sale.mjml, listing_sale.mjml). An unset optional term is left out; a rental's missing lease term is
    // "non précisée" with its hint. [noCustomer] / [noLocations] are the PROTOTYPE's ?customer=unavailable /
    // ?locations=unavailable: the identity line then leaves the name / the place out.
    function contractPreviewOf(id, noCustomer, noLocations) {
        var f = fieldsOf(id);
        var owner = MANDATES[id].party === "bailleur";
        var type = f.propertyType && f.propertyType !== "ANY" ? PROPERTY_TYPE_LABELS[f.propertyType]
            : "Tout type de bien";
        var identity = [type];
        if (!noLocations) {
            var n = f.neighbourhoods || [];
            identity.push(f.city + (n.length ? " — " + n.join(", ") : ""));
        }
        var contact = noCustomer ? null : contactOf(id);
        if (contact) identity.push(contactName(contact).replace(/ /g, "\u00A0"));
        var rows = [];
        if (isSale(id)) {
            rows.push([owner ? "Prix de vente demandé" : "Budget maximum", contractMoney(f.price)]);
            return { identity: identity, rows: rows };
        }
        rows.push([owner ? "Loyer demandé" : "Loyer maximum", contractMoney(f.price) + " / mois"]);
        function months(value) {
            return value + "\u00A0mois";
        }
        if (f.securityDeposit > 0) rows.push(["Caution", months(f.securityDeposit)]);
        if (f.advanceRent > 0) rows.push(["Avance sur loyer", months(f.advanceRent)]);
        rows.push(f.leaseTerm > 0 ? ["Durée du bail", months(f.leaseTerm)]
            : ["Durée du bail", "non précisée", "Sans durée du bail, la commission ne peut pas être estimée\u00A0: " +
                "modifiez le mandat pour\u00A0l'indiquer."]);
        if (f.noticePeriod > 0) rows.push(["Préavis", months(f.noticePeriod)]);
        if (owner) {
            if (f.availableFrom) {
                rows.push(["Disponible à partir du", formatShortDate(new Date(f.availableFrom + "T00:00").getTime())]);
            }
        } else if (CONTRACT_MOVING_LABELS[f.movingPeriod]) {
            rows.push(["Emménagement souhaité", CONTRACT_MOVING_LABELS[f.movingPeriod]]);
        }
        return { identity: identity, rows: rows };
    }

    function renderContractPreview(id, resend, params) {
        var preview = contractPreviewOf(id, params.get("customer") === "unavailable",
            params.get("locations") === "unavailable");
        $("[data-preview-identity]").textContent = preview.identity.join(" · ");
        var list = $("[data-preview-terms]");
        list.textContent = "";
        preview.rows.forEach(function (row) {
            var item = document.createElement("div");
            item.className = "review__item";
            var term = document.createElement("dt");
            term.className = "review__term";
            term.textContent = row[0];
            var value = document.createElement("dd");
            value.className = "review__value";
            value.textContent = row[1];
            if (row[2]) {
                var hint = document.createElement("p");
                hint.className = "contract-preview__hint";
                hint.textContent = row[2];
                value.appendChild(hint);
            }
            item.appendChild(term);
            item.appendChild(value);
            list.appendChild(item);
        });
        var edit = $("[data-preview-edit]");
        edit.href = "edit.html?id=" + encodeURIComponent(id);
        // On PENDING_APPROVAL only: saving the edit page cancels the contract out for signature (server side).
        $("[data-preview-warning]").hidden = !resend;
        if (resend) edit.setAttribute("aria-describedby", "contract-preview-warning");
        else edit.removeAttribute("aria-describedby");
    }

    function initMandateContract() {
        // The static page is a rental's form (201, the back link's mandate); ?id= picks the sample and its wording.
        var params = new URLSearchParams(window.location.search);
        var id = params.get("id") || "201";
        if (!MANDATES[id]) return;
        var p = partyWords(MANDATES[id]);
        var resend = stateOf(id).status === "PENDING_APPROVAL";
        renderContractPreview(id, resend, params);
        var to = partyTo(p);
        $("[data-contract-title]").textContent = "Envoyer le mandat " + to;
        $("[data-contract-intro]").textContent = "Confirmez les conditions que " + p.the + " acceptera en signant.";
        $("[data-contract-submit]").textContent = resend ? "Renvoyer" : "Envoyer " + to;
        $("[data-contract-email]").textContent = contactOf(id).email;
        $all("[data-back-link]").forEach(function (a) {
            a.href = "../mandate.html?id=" + encodeURIComponent(id);
        });
        // A rental words the commission with its own base; every mandate carries the field (#424).
        applyDealWording(isSale(id));

        var form = $("[data-contract-form]");
        var input = $("#commissionRate");
        var error = $("[data-commission-error]");
        // The contract's own rate when it has one, else the type's default (5 % a sale, 8,33 % a rental).
        var contract = contractOf(id);
        input.value = contract ? contract.commissionRate : defaultCommissionRate(id);

        // The commission in money as the agent types: the typed rate on the mandate's base — a sale's price, a
        // rental's rent × its lease term, as the co-brokerage estimate (CoBrokerageEstimates.base). PROTOTYPE: the
        // base comes from the sample; the served page reads it from data-commission-base. Hidden without a base or
        // for a rate outside 1..20 (never "0 FCFA" nor "NaN").
        var estimate = $("[data-commission-estimate]");
        var fields = fieldsOf(id);
        var noPrice = new URLSearchParams(window.location.search).get("price") === "none";
        var price = noPrice ? 0 : fields.price || 0;
        var base = isSale(id) ? price : price * (fields.leaseTerm || 0);
        function renderEstimate() {
            if (!(base > 0) || !validCommission(input.value)) {
                estimate.hidden = true;
                return;
            }
            var rate = Number(input.value.trim().replace(",", "."));
            $("[data-commission-estimate-amount]", estimate).textContent = formatMoney(roundCommissionAmount(base * rate / 100));
            $("[data-commission-estimate-base]", estimate).textContent = " (sur " + formatMoney(base) + ")";
            estimate.hidden = false;
        }
        renderEstimate();

        input.addEventListener("input", function () {
            if (input.getAttribute("aria-invalid") === "true") setFieldError(input, error, null);
            renderEstimate();
        });
        form.addEventListener("submit", function (event) {
            event.preventDefault();
            if (!validCommission(input.value)) {
                setFieldError(input, error, COMMISSION_ERROR);
                input.focus();
                return;
            }
            // PROTOTYPE: simulates POST /v1/mandates/{id}/contract — the terms are stored on the contract and the
            // mandate goes back to the client's signature (PENDING_APPROVAL).
            var next = stateOf(id);
            next.status = "PENDING_APPROVAL";
            next.requestedAt = Date.now();
            next.commissionRate = input.value.trim();
            next.durationMonths = Number($("#contractDuration").value);
            saveState(id, next);
            // #466: a successful send lands on the mandate page with its outcome, where the agent reads the new
            // status and the next step.
            window.location.href = "../mandate.html?id=" + encodeURIComponent(id) + "&outcome=" +
                (resend ? "resent" : "sent");
        });
    }

    /* ---------- mandate/co-brokerage.html (#427, preview #440) ---------- */

    // The field's one message, whatever the mistake: a whole number from 0 to 50.
    var CO_BROKERAGE_ERROR = "Indiquez un nombre entier de 0 à 50.";

    function initMandateCoBrokerage() {
        var params = new URLSearchParams(window.location.search);
        var id = params.get("id") || "301";
        if (!MANDATES[id]) return;
        // #525: a SEARCH mandate has no co-brokerage offer to edit — its share is never consumed. Production
        // redirects a direct URL to the mandate page (no form, no error page, no change notice); the prototype does
        // the same client-side, the form page itself unchanged for a LISTING mandate.
        if (MANDATES[id].party !== "bailleur") {
            window.location.replace("../mandate.html?id=" + encodeURIComponent(id));
            return;
        }
        document.title = "Modifier le co-courtage — Ndopify Partner Central";
        $all("[data-back-link]").forEach(function (a) {
            a.href = "../mandate.html?id=" + encodeURIComponent(id);
        });
        applyDealWording(isSale(id));

        // #440: the current offer above the field — the share, its compact amount and base when the server can
        // compute them, or the share alone (never "0 FCFA" nor "null"). The basis sentence is applyDealWording's
        // (a sale's final price, a rental's total rent over its duration).
        var current = coBrokerageOf(id);
        $("[data-current-share]").textContent = current.share + "\u00A0%";
        var currentAmount = $("[data-current-amount]");
        var currentBase = $("[data-current-base]");
        currentAmount.hidden = current.amount == null;
        currentBase.hidden = current.amount == null;
        if (current.amount != null) {
            currentAmount.textContent = "\u00A0—\u00A0" + formatMoney(current.amount);
            currentBase.textContent = " (sur\u00A0" + formatMoney(current.base) + ")";
        }

        var form = $("[data-co-brokerage-form]");
        var input = $("#coBrokerageShare");
        var error = $("[data-co-brokerage-error]");
        input.value = String(coBrokerageShareOf(id));
        // PROTOTYPE: ?value= keeps the answer of an invalid submit; ?errors=invalid reopens the form with its error.
        if (params.get("value") != null) input.value = params.get("value");
        // #440 follow-up: the new estimate as the agent types, in addition to the saved offer. It is derived from
        // the current server estimate — its amount and share — so no commission rate is invented:
        // newAmount = currentAmount × newShare / currentShare, rounded by the commission rule (half-up to the nearest
        // 1 000). Without a current
        // amount/base, with a current share of 0 or with a typed 0, the typed share alone (never "0 FCFA" nor
        // "NaN"). Hidden as long as the field is empty or not a whole number 0..50.
        var preview = $("[data-co-brokerage-preview]");
        var previewShare = $("[data-preview-share]", preview);
        var previewAmount = $("[data-preview-amount]", preview);
        function renderPreview() {
            var typed = input.value.trim();
            if (!/^\d{1,2}$/.test(typed) || Number(typed) > CO_BROKERAGE_MAX_SHARE) {
                preview.hidden = true;
                return;
            }
            var rate = Number(typed);
            preview.hidden = false;
            previewShare.textContent = rate + "\u00A0%";
            var amount = current.amount != null && current.share > 0 && rate > 0
                ? roundCommissionAmount(current.amount * rate / current.share)
                : null;
            previewAmount.hidden = amount == null;
            if (amount != null) previewAmount.textContent = "\u00A0—\u00A0" + formatMoney(amount);
        }
        input.addEventListener("input", renderPreview);
        renderPreview();
        input.addEventListener("input", function () {
            if (input.getAttribute("aria-invalid") === "true") setFieldError(input, error, null);
        });
        form.addEventListener("submit", function (event) {
            event.preventDefault();
            var typed = input.value.trim();
            if (!/^\d{1,2}$/.test(typed) || Number(typed) > CO_BROKERAGE_MAX_SHARE) {
                setFieldError(input, error, CO_BROKERAGE_ERROR);
                input.focus();
                return;
            }
            // PROTOTYPE: simulates POST /v1/mandates/{id}/co-brokerage; production redirects to the mandate page.
            var next = stateOf(id);
            next.coBrokerageShare = Number(typed);
            saveState(id, next);
            window.location.href = "../mandate.html?id=" + encodeURIComponent(id) + "&coBrokerage=saved";
        });
        if (params.get("errors") === "invalid") {
            setFieldError(input, error, CO_BROKERAGE_ERROR);
            input.focus();
        }
    }

    // For the pages' own scripts (visit.js): the helpers they share with this file.
    window.NPC = {
        store: store,
        $: $,
        $all: $all,
        announce: announce,
        setFieldError: setFieldError,
        setActive: setActive,
        isActive: isActive,
        displayPhone: displayPhone,
        fillAgentCard: fillAgentCard,
        backOrigin: backOrigin,
        withBack: withBack
    };

    /* ---------- offer/received.html — B's offer page (#516) ---------- */

    /*
     * The offer received on the listing's mandate: B transmits it to the owner and relays the owner's refusal. It
     * never accepts for the owner and never edits the terms. ?state= picks the approved offer-b.html state, ?id= and
     * ?status= still override it. The full sheet is the buyer's frozen offer, in full amounts.
     */
    function initReceivedOffer() {
        var params = new URLSearchParams(window.location.search);
        var admin = params.get("as") === "admin";
        // #765: the top back link returns to the origin (?back=) when it is valid, else to the listing's mandate;
        // the transmit outcome keeps that origin.
        var origin = backOrigin(params.get("back"));
        var backQuery = origin ? "&back=" + encodeURIComponent(origin.value) : "";
        function setReceivedBack(defaultHref) {
            var link = $("[data-back-link]");
            if (origin) {
                link.href = "../" + origin.value;
                link.textContent = origin.kind === "home" ? "← Accueil" : "← Offres reçues";
            } else {
                link.href = defaultHref;
                link.textContent = "← Offres reçues";
            }
        }
        function defaultReceivedBack(offer, mandateOverride) {
            var listingMandateId = mandateOverride || (offer && offer.listingMandateId);
            if (!listingMandateId) return "../mandate.html?id=203&listing=published#proposals-title";
            var listingState = MANDATES[listingMandateId] ? stateOf(listingMandateId) : null;
            var closed = !!listingState &&
                (listingState.status === "CLOSED" || listingState.status === "CANCELLED");
            return "../mandate.html?id=" + encodeURIComponent(listingMandateId) +
                (closed ? "#proposals-title" : "&listing=published#proposals-title");
        }
        var HASH = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd";
        var STATES = {
            "to-send": { id: "8010", status: "WITH_AGENT" },
            // #592: A's own listing, the fallback reached from offer/show.html's *Ouvrir l'offre reçue*.
            "to-send-own": { id: "8010", status: "WITH_AGENT" },
            "with-owner": { id: "8011", status: "WITH_OWNER" },
            "with-owner-overdue": { id: "8011", status: "WITH_OWNER", overdue: "1" },
            "approved": { id: "8010", status: "OWNER_APPROVED" },
            "refused": { id: "8012", status: "OWNER_REFUSED" },
            "closed-by-acceptance": { id: "8012", status: "CLOSED_BY_ACCEPTANCE" },
            "relay-form": { id: "8011", status: "WITH_OWNER", relay: "1" },
            "forward-error": { id: "8010", status: "WITH_AGENT", error: "OFFER_OWNER_EMAIL_MISSING" },
            "to-send-sale": { id: "8021", status: "WITH_AGENT" },
            "with-owner-sale": { id: "8021", status: "WITH_OWNER" },
            "relay-form-sale": { id: "8021", status: "WITH_OWNER", relay: "1" },
            // #518: the owner did not answer before his deadline; B may still declare the refusal he heard.
            "expired": { id: "8011", status: "EXPIRED" },
            // #520: the deal closed; the offer keeps its accepted status and B has nothing left to do.
            "closed": { id: "8010", status: "OWNER_APPROVED", closed: "1" },
            "closed-sale": { id: "8021", status: "OWNER_APPROVED", closed: "1" },
            // #519: the deal fell through; both mandates are active again and the offer keeps its accepted terms.
            "sans-suite": { id: "8010", status: "OWNER_APPROVED", fallThrough: "1" }
        };
        var alias = STATES[params.get("state")] || {};
        // #592: the signature transmits the offer, so with-owner is the page's default; to-send is the fallback.
        var id = params.get("id") || alias.id || "8011";
        var record = offerRecord(id);
        var signatureSection = $("[data-received-signatures]");
        var signatureList = $("[data-received-signatures-list]");
        var page = $("[data-received]");
        if (!record) {
            $("[data-received-locked]").hidden = false;
            page.hidden = true;
            setReceivedBack(defaultReceivedBack(null));
            return;
        }
        // #779: the received-offer page is consult-only on an ended LISTING mandate (CLOSED, or CANCELLED once the
        // customer had signed): no transmission, and each state's panel and live-step rows read in the past. A
        // CANCELLED mandate never signed, another mandate's offer and a non-listing mandate are the denied view.
        // PROTOTYPE: ?mandate= forces the mandate the page is opened under (e.g. 320, cancelled before approval);
        // ?listing=unavailable shows L'annonce's unavailable sentence.
        var listedMandateId = record.listingMandateId;
        var pageMandateId = params.get("mandate") || listedMandateId;
        var pageMandate = pageMandateId && MANDATES[pageMandateId] ? stateOf(pageMandateId) : null;
        var mandateListed = !!pageMandate && MANDATES[pageMandateId].party === "bailleur" &&
            (pageMandate.status === "APPROVED" || pageMandate.status === "UNDER_OFFER" ||
                pageMandate.status === "CLOSED" ||
                (pageMandate.status === "CANCELLED" && pageMandate.approvedAt != null));
        var sameMandate = !params.get("mandate") || String(params.get("mandate")) === String(listedMandateId);
        if (!sameMandate || !mandateListed) {
            $("[data-received-locked]").hidden = false;
            page.hidden = true;
            setReceivedBack(defaultReceivedBack(record, pageMandateId));
            return;
        }
        var readOnly = pageMandate.status === "CLOSED" || pageMandate.status === "CANCELLED";
        setReceivedBack(defaultReceivedBack(record));
        var stateName = params.get("state") in STATES ? params.get("state") : null;
        var status = params.get("status") || alias.status;
        if (status) record.status = status;
        // #552: B sees an offer only after the handoff; a buyer-signed offer is A's alone. #592: the handoff is the
        // signature's transmission to the owner, or A's forward when a handoff check failed.
        if (record.status === "BUYER_SIGNED") {
            $("[data-received-locked]").hidden = false;
            page.hidden = true;
            return;
        }
        // The sample's dates, as the approved offer-b.html shows them. Nothing is saved: a review leaves the session
        // where it was.
        var now = Date.now();
        if (stateName) {
            record.sentAt = record.sentAt || now - 6 * DAY_MS;
            record.decidedAt = record.decidedAt || now - 5 * DAY_MS;
            record.legalName = record.legalName || record.buyerName;
            record.signatureHash = record.signatureHash || HASH;
        }
        if (record.status === "WITH_AGENT") record.forwardedAt = record.forwardedAt || now - DAY_MS;
        if (record.status === "WITH_OWNER") {
            record.transmittedAt = record.transmittedAt || now - DAY_MS;
            // #518: seven days from the transmission, a date only.
            record.ownerDeadline = record.ownerDeadline || now + 6 * DAY_MS;
        }
        if (alias.overdue === "1") record.ownerDeadline = now - DAY_MS;
        // #518: the owner-expired sample keeps the transmission and the missed deadline. B never sees a
        // buyer-stage expiry (AC-9), so every EXPIRED sample on this page is the owner's: override them.
        if (record.status === "EXPIRED") {
            record.transmittedAt = now - 8 * DAY_MS;
            record.ownerDeadline = now - DAY_MS;
            record.forwardedAt = record.forwardedAt || record.transmittedAt;
        }
        if (record.status === "OWNER_APPROVED") record.ownerApprovedAt = record.ownerApprovedAt || now - DAY_MS;
        // #520: the deal closed after the owner's approval.
        if (alias.closed === "1") record.closedAt = record.closedAt || now - DAY_MS;
        // #519: the fall-through records the end (the reason and the optional Précisions) while the offer keeps
        // its accepted terms; nothing is closed on either mandate.
        if (alias.fallThrough === "1") {
            record.closedAt = record.closedAt || now - DAY_MS;
            record.closeReason = "FALL_THROUGH";
            record.fallThroughReason = record.fallThroughReason || "FINANCING_DECLINED";
            record.fallThroughComment = record.fallThroughComment || "La banque a refusé le prêt le 19 décembre.";
        }
        if (record.status === "OWNER_REFUSED") {
            record.answeredAt = record.answeredAt || now - DAY_MS;
            // The approved `refused` sample is the owner's own refusal; a relayed one keeps the agent's mark.
            if (!record.relayedBy) {
                record.answeredBy = "OWNER";
                record.rejectionReason = "TERMS";
                record.rejectionComment = "Je veux un bail de 2 ans minimum.";
            }
        }
        if (record.status === "CLOSED_BY_ACCEPTANCE") {
            record.closedAt = record.closedAt || now - DAY_MS;
            record.acceptedOfferId = record.acceptedOfferId || "8002";
            record.closeReason = record.closeReason || "OTHER_OFFER_ACCEPTED";
        }
        var sale = record.listingType === "SALE";
        var ownerWord = sale ? "vendeur" : "propriétaire";

        function receivedKey() {
            switch (record.status) {
                // #520: the deal closed on the accepted offer; the offer keeps its accepted status.
                // #519: the fall-through keeps it too, with both mandates active again.
                case "OWNER_APPROVED":
                    return record.closeReason === "FALL_THROUGH" ? "fall-through"
                        : record.closedAt ? "deal-closed" : "approved";
                case "ACCEPTED": return "approved";
                case "OWNER_REFUSED":
                case "REJECTED": return "refused";
                case "CLOSED_BY_ACCEPTANCE":
                case "CLOSED": return "closed";
                // #518: an expiry on B's page is the owner's: the buyer-stage expiry never reaches B (AC-9).
                case "EXPIRED": return "expired";
                case "WITH_OWNER":
                case "PENDING_OWNER": return "with-owner";
                default: return "to-send";
            }
        }
        var KEY_OF_STATE = {
            "to-send": "to-send", "to-send-own": "to-send", "with-owner": "with-owner", "approved": "approved",
            "refused": "refused",
            "closed-by-acceptance": "closed", "relay-form": "with-owner", "forward-error": "to-send",
            "to-send-sale": "to-send", "with-owner-sale": "with-owner", "relay-form-sale": "with-owner",
            "with-owner-overdue": "with-owner",
            "closed": "deal-closed", "closed-sale": "deal-closed", "expired": "expired", "sans-suite": "fall-through"
        };
        var key = stateName ? KEY_OF_STATE[stateName] : receivedKey();
        var relayOpen = params.get("state") === "relay-form" || params.get("state") === "relay-form-sale" ||
            alias.relay === "1";

        $("[data-received-number]").textContent = offerNumber(record.id);
        $("[data-received-meta]").textContent = offerPropertyLine(record) + " · acheteur : " + record.buyerName;
        var dealTag = $("[data-received-deal-tag]");
        dealTag.textContent = sale ? "Vente" : "Location";
        var TAGS = {
            "to-send": ["À transmettre", "warning"],
            "with-owner": ["Chez le propriétaire", "info"],
            "approved": ["Acceptée", "success"],
            "refused": ["Refusée", "neutral"],
            "closed": ["Refusée", "neutral"],
            // #520/#629: the offer is still accepted (OWNER_APPROVED) but reads Clôturée in success.
            "deal-closed": ["Clôturée", "success"],
            // #518: the owner did not answer in time; the property can be offered again.
            "expired": ["Expirée", "warning"],
            // #519/#629: the deal fell through; the badge reads Annulée in error, the panel stays Sans suite.
            "fall-through": ["Annulée", "error"]
        };
        var tag = TAGS[key];
        // #779: on an ended mandate the live tags read in the past/neutral too: nothing is left to transmit or to wait for.
        if (readOnly && key === "to-send") tag = ["Non transmise", "neutral"];
        if (readOnly && key === "with-owner") tag = ["Transmise", "info"];
        var tagEl = $("[data-received-tag]");
        tagEl.textContent = tag[0];
        tagEl.className = "status-tag status-tag--" + tag[1];
        document.title = "Offre n° " + offerNumber(record.id) + " — Ndopify Partner Central";

        var FLASHES = {
            forwarded: ["success", "Offre transmise à votre " + ownerWord + "."],
            "refused-relay": ["success", "Refus transmis à l'agent de l'acheteur."],
            resent: ["success", "Un e-mail a été renvoyé au client."],
            "rate-limited": ["warning", "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."],
            changed: ["warning", "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."],
            error: ["error", "Action impossible pour le moment. Réessayez dans quelques instants."]
        };
        var flashEl = $("[data-received-flash]");
        var flash = !readOnly && FLASHES[params.get("flash") || params.get("outcome")];
        if (flash) {
            var flashTone = flash[0];
            flashEl.className = "alert alert--" + flashTone;
            flashEl.setAttribute("role", flashTone === "error" ? "alert" : "status");
            $all("[data-received-flash-icon]", flashEl).forEach(function (icon) {
                if (icon.getAttribute("data-received-flash-icon") === flashTone) icon.removeAttribute("hidden");
                else icon.setAttribute("hidden", "");
            });
            $("[data-received-flash-text]", flashEl).textContent = flash[1];
            flashEl.hidden = false;
            flashEl.focus();
        }
        var ERRORS = {
            OFFER_OWNER_EMAIL_MISSING:
                "Votre " + ownerWord + " n'a pas d'adresse e-mail : ajoutez-la avant de transmettre l'offre.",
            OFFER_PARTY_MEMBERSHIP_CONFLICT:
                "L'adresse e-mail de votre " + ownerWord + " est déjà utilisée par un autre compte : corrigez-la " +
                "avant de transmettre l'offre.",
            LISTING_NOT_PUBLISHED: "Ce bien n'est plus publié : l'offre ne peut pas être transmise.",
            OFFER_NOT_BUYER_SIGNED: "Cette offre n'attend plus la transmission : elle a changé entre-temps.",
            OFFER_NOT_WITH_AGENT: "Cette offre n'attend plus votre transmission : elle a changé entre-temps.",
            OFFER_NOT_WITH_OWNER: "Cette offre n'attend plus la réponse de votre " + ownerWord +
                " : elle a changé entre-temps."
        };
        var error = !readOnly && ERRORS[params.get("error") || alias.error];
        if (error) {
            $("[data-received-error-text]").textContent = error;
            $("[data-received-error]").hidden = false;
        }

        function paragraph(text, className) {
            var p = document.createElement("p");
            if (className) p.className = className;
            p.textContent = text;
            return p;
        }

        function dateTime(ms) {
            var d = new Date(ms);
            return formatShortDate(ms) + " à " + String(d.getHours()).padStart(2, "0") + ":" +
                String(d.getMinutes()).padStart(2, "0");
        }

        // #558: the signed answers leave the dates list for the same Signature section as A's page. One block per
        // signer, the shipped .signature-qr inside a card; the QR image alone is the link and its alt names the
        // signer, so two blocks stay distinct. The owner's sample is the approved offer-b.html's.
        var OWNER_NAME = "Mme Ngo Bassong";
        var OWNER_HASH = "3f9c2e7a1b4d8f60c5e9a2d7b1f84c0e6a3d9f2b7c1e5a8d4f0b6c3e9a2d7f51";

        function signatureBlock(label, name, at, hash) {
            var block = document.createElement("article");
            block.className = "signature card";
            var title = document.createElement("h3");
            title.className = "signature__title";
            title.textContent = label;
            block.appendChild(title);
            var box = document.createElement("div");
            box.className = "signature-qr";
            var code = document.createElement("a");
            code.className = "signature-qr__code";
            code.href = "#";
            var img = document.createElement("img");
            img.src = "../assets/images/qr-placeholder.svg";
            img.width = 96;
            img.height = 96;
            img.alt = "Vérifier la signature de " + name + " (QR code)";
            code.appendChild(img);
            box.appendChild(code);
            var lines = document.createElement("div");
            lines.className = "signature-qr__lines";
            lines.appendChild(paragraph(name, "signature__name"));
            lines.appendChild(paragraph("Signée le " + dateTime(at)));
            var hashLine = document.createElement("p");
            hashLine.appendChild(document.createTextNode("Hash\u00A0: "));
            var value = document.createElement("span");
            value.className = "hash";
            value.textContent = hash;
            hashLine.appendChild(value);
            lines.appendChild(hashLine);
            box.appendChild(lines);
            block.appendChild(box);
            return block;
        }

        function renderSignatures() {
            // #629: no Signature section any more; the dates list keeps the offer's own dates.
            if (!signatureList || !signatureSection) return;
            signatureList.textContent = "";
            signatureList.appendChild(signatureBlock(
                "L'acheteur",
                record.legalName || record.buyerName,
                record.decidedAt || record.buyerApprovedAt,
                record.signatureHash || HASH,
            ));
            if (record.status === "OWNER_APPROVED") {
                signatureList.appendChild(signatureBlock(
                    "Votre propriétaire",
                    OWNER_NAME,
                    record.ownerApprovedAt || record.answeredAt,
                    OWNER_HASH,
                ));
            }
            signatureSection.hidden = !signatureList.firstChild;
        }

        var dates = $("[data-received-dates]");
        dates.textContent = "";
        function row(label, value) {
            if (!value) return;
            var item = document.createElement("div");
            item.className = "review__item";
            var dt = document.createElement("dt");
            dt.className = "review__term";
            dt.textContent = label;
            var dd = document.createElement("dd");
            dd.className = "review__value";
            if (value instanceof Node) dd.appendChild(value);
            else dd.textContent = value;
            item.appendChild(dt);
            item.appendChild(dd);
            dates.appendChild(item);
        }
        if (key === "with-owner" || key === "approved" || key === "refused" || key === "closed" ||
            key === "deal-closed") {
            row("Transmise au " + ownerWord,
                dateTime(record.transmittedAt || record.forwardedAt || record.answeredAt || record.closedAt ||
                    record.buyerApprovedAt || record.submittedAt));
        }
        // #518: the owner's deadline on the open state, and the missed one on the expired state, a date only.
        // #779: on an ended mandate the recorded deadline keeps its date, as a neutral échéance (no open expectation).
        if (key === "with-owner") {
            row(readOnly ? "Échéance de réponse" : "Réponse attendue avant", formatShortDate(record.ownerDeadline));
        }
        if (key === "expired") {
            row("Transmise au " + ownerWord, dateTime(record.transmittedAt || record.forwardedAt));
            row("Délai dépassé le", formatShortDate(record.ownerDeadline));
        }
        if (key === "approved") row("Accord du " + ownerWord, dateTime(record.ownerApprovedAt || record.answeredAt));
        if (key === "refused") {
            row(record.relayedBy ? "Refus relayé" : "Refus du " + ownerWord,
                formatDate(record.answeredAt) + (record.rejectionReason ? " · " +
                    (OFFER_REJECTION_REASONS[record.rejectionReason] || OFFER_REJECTION_REASONS.OTHER) : ""));
            if (record.rejectionComment) row("Précisions", "« " + record.rejectionComment + " »");
        }
        if (key === "closed") {
            row("Fermée le", dateTime(record.closedAt || record.answeredAt));
            row("Motif", "Fermée par l'acceptation de l'offre n°\u00A0" + offerNumber(record.acceptedOfferId || "8002"));
        }
        // #520: the deal closed at the offer's price; the full amount and both approval dates, no action.
        if (key === "deal-closed") {
            row(sale ? "Prix de clôture" : "Loyer de clôture", offerAmount(record, false));
            row("Accord de l'acquéreur", formatDate(record.decidedAt || record.buyerApprovedAt));
            row("Accord du propriétaire", formatDate(record.ownerApprovedAt));
            row("Clôturée le", formatDate(record.closedAt));
        }
        // #519: the fall-through's declaration, its reason and the optional Précisions (no empty row).
        if (key === "fall-through") {
            row("Déclarée le", formatDate(record.closedAt));
            row("Motif", fallThroughReason(record));
            if (record.fallThroughComment) row("Précisions", "« " + record.fallThroughComment + " »");
        }
        dates.hidden = !dates.children.length;
        // #558: the signed answers, after the sheet, beside the offer's own dates.
        renderSignatures();

        // The state panel: one sentence and the actions left to B. No Accepter, no edit.
        var stateBox = $("[data-received-state]");
        var stateTitle = $("[data-received-state-title]");
        var stateBody = $("[data-received-state-body]");
        var stateActions = $("[data-received-state-actions]");
        // #520's close date is read only by the deal-closed state; computing it here keeps a state without one
        // (with-owner, approved, refused, …) from failing on formatDate(undefined).
        var closedAtText = record.closedAt ? formatDate(record.closedAt) : "";
        var tones = {
            // #592: the signature tried to transmit it; this panel is the failed automatic hand-off, A sent it on.
            "to-send": ["in-progress", "Offre à transmettre",
                "L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur " + record.buyerName +
                " a signé l'offre : transmettez-la à votre " + ownerWord +
                ", qui répond depuis le lien reçu par e-mail."],
            "with-owner": ["info", "Chez votre " + ownerWord,
                "La réponse de votre " + ownerWord + " est attendue."],
            // #518: the owner let the deadline pass; B may still declare the refusal he heard, never transmit.
            "expired": ["warning", "Délai dépassé",
                "Votre " + ownerWord + " n'a pas répondu à temps."],
            "approved": ["success", "Votre " + ownerWord + " a accepté",
                "L'annonce reste visible et visitable sous offre, sans accepter d'offres."],
            "refused": ["info", "Votre " + ownerWord + " a refusé",
                record.relayedBy ? "Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en est prévenu."
                    : "L'agent de l'acheteur en est prévenu."],
            "closed": ["info", "Offre fermée",
                "Votre " + ownerWord + " a accepté une autre offre : cette offre est fermée par cette acceptation " +
                "et ne demande plus rien de votre part."],
            // #520: the deal closed. The offer is still accepted; the mandates and the listing carry the close.
            "deal-closed": ["success", sale ? "Vente conclue" : "Location conclue",
                "Le mandat d'annonce a été clôturé le " + closedAtText +
                " et l'annonce retirée du marché."],
            // #519: the buyer's agent ended the project. Both mandates are active again; B does nothing.
            "fall-through": ["error", "Sans suite",
                "L'agent de l'acheteur a mis fin au projet : les deux mandats sont de nouveau actifs et l'annonce a " +
                "retiré la mention Sous offre. Aucune action n'est attendue de votre part."]
        };
        // #779: on an ended mandate every state reads in the past/neutral: no instruction to transmit, no open owner
        // answer, no "sous offre" promise, no returning mandates. The deal closed at the offer's price already reads
        // in the past and is unchanged.
        if (readOnly) {
            tones["to-send"] = ["info", "Offre non transmise",
                "Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre " + ownerWord + "."];
            tones["with-owner"] = ["info", "Offre transmise",
                "Le mandat s'est terminé avant la réponse de votre " + ownerWord + "."];
            tones["expired"] = ["warning", "Délai dépassé",
                "Votre " + ownerWord + " n'a pas répondu avant la fin du délai."];
            tones["approved"] = ["success", "Offre acceptée",
                "Le mandat s'est terminé après l'acceptation du " + ownerWord + "."];
            tones["refused"] = ["info", record.relayedBy ? "Refus relayé" : "Refus du " + ownerWord,
                record.relayedBy
                    ? "Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en a été prévenu."
                    : "L'agent de l'acheteur a été prévenu de ce refus."];
            tones["closed"] = ["info", "Offre fermée",
                "Votre " + ownerWord + " avait accepté une autre offre : cette offre a été fermée par cette " +
                "acceptation."];
            tones["fall-through"] = ["error", "Sans suite",
                "L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé."];
        }
        var content = tones[key];
        var isAlert = content[0] !== "in-progress";
        stateBox.className = (isAlert ? "alert alert--" + content[0] : "mandate-panel") + " offer-state";
        stateBox.setAttribute("role", isAlert ? "status" : "region");
        var icons = $("[data-received-state-icons]", stateBox);
        icons.hidden = !isAlert;
        $all("[data-received-state-icon]", stateBox).forEach(function (icon) {
            // SVG elements do not reflect .hidden as an attribute, so set/remove the attribute itself.
            if (icon.getAttribute("data-received-state-icon") === content[0]) icon.removeAttribute("hidden");
            else icon.setAttribute("hidden", "");
        });
        stateTitle.textContent = content[1];
        stateBody.textContent = "";
        stateBody.appendChild(paragraph(content[2]));
        if (key === "approved") {
            var link = document.createElement("p");
            var a = document.createElement("a");
            a.href = "../listing.html?id=" + encodeURIComponent(record.listingId);
            // #779: the listing link stays, its label promises nothing about an under-offer/visitable listing.
            a.textContent = readOnly ? "Voir l'annonce" : "Voir l'annonce sous offre";
            link.appendChild(a);
            stateBody.appendChild(link);
        }
        // #590: the panel keeps only its own action, the transmission; the refusal is the page's last section.
        // #779: an ended mandate is consult-only: no Transmettre au propriétaire, even for a WITH_AGENT offer.
        // #920: the with-owner alert offers Renvoyer l'e-mail while the owner's deadline has not passed.
        var resend = !readOnly && !admin && key === "with-owner" && record.ownerDeadline &&
            record.ownerDeadline > Date.now();
        stateActions.textContent = "";
        stateActions.hidden = readOnly || admin || (key !== "to-send" && !resend);
        if (!readOnly && !admin && key === "to-send") {
            var transmit = document.createElement("button");
            transmit.type = "button";
            transmit.className = "btn btn--primary";
            transmit.setAttribute("data-received-transmit", "");
            transmit.textContent = "Transmettre au " + ownerWord;
            transmit.addEventListener("click", onTransmit);
            stateActions.appendChild(transmit);
        }
        if (resend) {
            var resendForm = document.createElement("form");
            resendForm.method = "post";
            resendForm.setAttribute("data-received-resend-form", "");
            var resendButton = document.createElement("button");
            resendButton.type = "submit";
            resendButton.className = "btn btn--outline";
            resendButton.setAttribute("data-received-resend", "");
            resendButton.textContent = "Renvoyer l'e-mail";
            resendForm.appendChild(resendButton);
            resendForm.addEventListener("submit", function (event) {
                event.preventDefault();
                if (resendButton.getAttribute("aria-disabled") === "true") return;
                resendButton.setAttribute("aria-disabled", "true");
                var url = new URL(window.location.href);
                url.searchParams.delete("outcome");
                url.searchParams.set("flash", "resent");
                window.location.href = url.toString();
            });
            stateActions.appendChild(resendForm);
        }

        // #629: Les parties above Conditions: seller, buyer, buyer's agent — B (the seller's agent) omitted,
        // both agents omitted on own inventory; the customers always show.
        var partiesList = $("[data-received-parties-list]");
        if (partiesList) {
            var ownInventory = record.selfA && (record.selfB || (!!record.searchMandateId &&
                !!record.listingMandateId && ownsMandate(record.searchMandateId) && ownsMandate(record.listingMandateId)));
            var partyRows = [{role: sale ? "Vendeur" : "Propriétaire", name: sale ? "M. Etoundi" : "Mme Ngo Bassong"},
                {role: sale ? "Acheteur" : "Locataire", name: record.buyerName}];
            if (!ownInventory) {
                partyRows.push({role: "Agent de l'acheteur", name: "Clarisse Mbarga",
                    whatsapp: "https://wa.me/237677123458"});
            }
            offerPartiesList(partiesList, partyRows);
        }

        // The frozen sheet, in full amounts: this is the offer B transmits, not a card.
        var terms = $("[data-received-terms]");
        terms.textContent = "";
        function term(label, value) {
            if (!value) return;
            var item = document.createElement("div");
            item.className = "review__item";
            var dt = document.createElement("dt");
            dt.className = "review__term";
            dt.textContent = label;
            var dd = document.createElement("dd");
            dd.className = "review__value" + (label === "Commentaire" ? " review__multiline" : "");
            dd.textContent = value;
            item.appendChild(dt);
            item.appendChild(dd);
            terms.appendChild(item);
        }
        term(sale ? "Prix" : "Loyer mensuel", offerAmount(record, false));
        if (!sale) {
            term("Avance", record.advanceRent ? record.advanceRent + " mois" : "Aucune");
            term("Caution", record.securityDeposit ? record.securityDeposit + " mois" : "Aucune");
            term("Durée du bail", record.leaseTerm ? record.leaseTerm + " mois" : "");
        } else if (record.depositAmount > 0) {
            term("Arrhes", formatAmount(record.depositAmount) + "\u00A0FCFA");
        }
        term("Commentaire", record.comment);

        var documents = $("[data-received-documents]");
        var documentsEmpty = $("[data-received-documents-empty]");
        documents.textContent = "";
        (record.documents || []).forEach(function (doc) {
            var li = document.createElement("li");
            var type = document.createElement("span");
            type.className = "offer-documents__type";
            type.textContent = OFFER_DOCUMENT_TYPES[doc.type] || OFFER_DOCUMENT_TYPES.OTHER;
            li.appendChild(type);
            if (doc.title && doc.title !== type.textContent) {
                var title = document.createElement("span");
                title.className = "offer-documents__title";
                title.textContent = doc.title;
                li.appendChild(title);
            }
            documents.appendChild(li);
        });
        documents.hidden = !(record.documents || []).length;
        documentsEmpty.hidden = !!(record.documents || []).length;

        // #629: a competing closure keeps Les parties and L'annonce; Conditions (with Documents) belong to the
        // accepted offer.
        var sheet = $('[aria-labelledby="received-terms-title"]');
        if (sheet) sheet.hidden = key === "closed";

        // #629: no relayed refusal any more: the danger zone is gone, a refusal relayed before still reads
        // in the dates list. The block below only runs if a sample still carries the zone.
        if ($("[data-received-danger]")) {
        // #590: the danger zone, the page's last section, rendered only when the relay is possible.
        var relayZone = $("[data-received-danger]");
        var relayStep = $("[data-received-relay-step]");
        $("[data-received-owner-word]", relayZone).textContent = ownerWord;
        relayZone.hidden = readOnly || !(key === "to-send" || key === "with-owner" || key === "expired");
        var relayBox = $("[data-received-relay]");
        var relayForm = $("[data-received-relay] form");
        var reasonError = $("#received-relay-reason-error", relayForm);
        var reasons = $all('input[name="reason"]', relayForm);
        var reasonGroup = reasons.length ? reasons[0].closest(".choices") : null;
        reasons.forEach(function (radio) {
            radio.addEventListener("change", function () {
                setFieldError(reasonGroup, reasonError, null);
            });
        });
        function showRelay(show) {
            relayStep.hidden = show;
            relayBox.hidden = !show;
            $("[data-received-relay-open]", relayZone).setAttribute("aria-expanded", show);
            if (show) reasons[0].focus();
        }
        $("[data-received-relay-open]", relayZone).addEventListener("click", function () {
            showRelay(true);
        });
        $("[data-received-relay-cancel]", relayForm).addEventListener("click", function () {
            showRelay(false);
        });
        relayForm.addEventListener("submit", function (event) {
            event.preventDefault();
            var reason = $('input[name="reason"]:checked', relayForm);
            if (!reason) {
                setFieldError(reasonGroup, reasonError, "Choisissez la raison du refus.");
                reasons[0].focus();
                return;
            }
            var submit = $("[data-received-relay-submit]", relayForm);
            submit.setAttribute("aria-disabled", "true");
            record.rejectionReason = reason.value;
            record.rejectionComment = $("#received-relay-comment", relayForm).value.trim();
            record.answeredAt = Date.now();
            record.answeredBy = "OWNER_AGENT";
            record.relayedBy = "Marlyse Tchana";
            record.status = "OWNER_REFUSED";
            // Persist B's relayed refusal before the redirect: the canned `refused` sample only fills an answer the
            // stored record does not already carry.
            saveOfferRecord(record);
            window.location.href = "show.html?id=" + encodeURIComponent(record.id) +
                "&state=refused&flash=refused-relay" + backQuery;
        });
            if (!readOnly && relayOpen && (key === "to-send" || key === "with-owner" || key === "expired")) {
                showRelay(true);
            }
        }
        // #779 PROTOTYPE: ?listing=unavailable renders L'annonce's existing unavailable sentence (failed listing read).
        var listingSection = $("[data-received-listing]");
        if (listingSection) {
            var listingDown = params.get("listing") === "unavailable";
            var listingUnavailable = $("[data-received-listing-unavailable]", listingSection);
            var listingContent = $("[data-received-listing-content]", listingSection);
            if (listingUnavailable) listingUnavailable.hidden = !listingDown;
            if (listingContent) listingContent.hidden = listingDown;
        }
        function onTransmit() {
            var button = $("[data-received-transmit]", stateActions);
            if (!button || button.getAttribute("aria-disabled") === "true") return;
            button.setAttribute("aria-disabled", "true");
            button.textContent = "Transmission…";
            record.transmittedAt = Date.now();
            record.status = "WITH_OWNER";
            saveOfferRecord(record);
            window.location.href = "show.html?id=" + encodeURIComponent(record.id) +
                "&state=with-owner&flash=forwarded" + backQuery;
        }
    }

    /* ---------- mandate/visit-fee.html (#845) ---------- */

    // The visit fee is grouped by thousands as it is typed, like every money field (#845).
    function initMandateVisitFee() {
        bindAmount($("#visitFee"));
    }

    function initOfferPage() {
        var params = new URLSearchParams(window.location.search);
        var origin = backOrigin(params.get("back"));
        var backQuery = origin ? "&back=" + encodeURIComponent(origin.value) : "";
        var SIGNATURE_HASH = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd";
        var SANS_SUITE_LONG_COMMENT = "Le dossier de prêt a été refusé par la banque le 19 décembre 2026 : le client avait pourtant fourni tous ses bulletins de paie et son accord de principe, mais l'établissement a demandé un apport supplémentaire que le client ne peut pas réunir avant la fin du mois. Nous avons cherché une autre banque pendant plusieurs jours, sans succès : les délais de traitement dépassent la date de disponibilité du bien et le propriétaire ne souhaite pas attendre davantage. ";
        while (SANS_SUITE_LONG_COMMENT.length <= 1150) SANS_SUITE_LONG_COMMENT += SANS_SUITE_LONG_COMMENT;
        var STATE_ALIASES = {
            "awaiting": { id: "8008", status: "AWAITING_BUYER" },
            "awaiting-buyer": { id: "8008", status: "AWAITING_BUYER" },
            "awaiting-overdue": { id: "8008", status: "AWAITING_BUYER", deadlineOverdue: "1" },
            "draft": { id: "8002", status: "DRAFT" },
            "signed": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "search-mandate" },
            "forward-confirm": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "search-mandate", forward: "1" },
            "signed-listing": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "listing-mandate" },
            "signed-unpublished": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "listing-unpublished" },
            "signed-generic": { id: "8003", status: "BUYER_SIGNED", as: "a", blocked: "unknown" },
            "with-b": { id: "8003", status: "WITH_AGENT", as: "a" },
            "with-b-own": { id: "8001", status: "WITH_AGENT" },
            "with-owner": { id: "8003", status: "WITH_OWNER", as: "a" },
            "with-owner-own": { id: "8001", status: "WITH_OWNER" },
            "with-owner-own-overdue": { id: "8001", status: "WITH_OWNER", ownerOverdue: "1" },
            "relay-form-own": { id: "8001", status: "WITH_OWNER" },
            "refused-own": { id: "8001", status: "OWNER_REFUSED", relayed: "1" },
            "expired-own": { id: "8001", status: "EXPIRED", ownerExpired: "1" },
            "withdrawn-own": { id: "8001", status: "WITHDRAWN" },
            "accepted": { id: "8002", status: "OWNER_APPROVED" },
            "refused": { id: "8003", status: "OWNER_REFUSED", as: "a", relayed: "1" },
            "accepted-sale": { id: "8020", status: "OWNER_APPROVED" },
            "closed-by-acceptance": { id: "8003", status: "CLOSED_BY_ACCEPTANCE", as: "a" },
            "expired": { id: "8003", status: "EXPIRED", as: "a", ownerExpired: "1" },
            "close-confirm": { id: "8002", status: "OWNER_APPROVED", close: "1" },
            "close-confirm-sale": { id: "8020", status: "OWNER_APPROVED", close: "1" },
            "close-busy": { id: "8002", status: "OWNER_APPROVED", busy: "1" },
            "close-busy-sale": { id: "8020", status: "OWNER_APPROVED", busy: "1" },
            "closed": { id: "8002", status: "OWNER_APPROVED", closed: "1" },
            "closed-sale": { id: "8020", status: "OWNER_APPROVED", closed: "1" },
            "sans-suite": { id: "8002", status: "OWNER_APPROVED", fallThrough: "1" },
            "sans-suite-form": { id: "8002", status: "OWNER_APPROVED", sansSuite: "1" },
            "sans-suite-form-sale": { id: "8020", status: "OWNER_APPROVED", sansSuite: "1" },
            "sans-suite-form-error": { id: "8002", status: "OWNER_APPROVED", sansSuite: "1",
                sansSuiteError: "reason" },
            "sans-suite-form-too-long": { id: "8002", status: "OWNER_APPROVED", sansSuite: "1",
                sansSuiteError: "comment" },
            "sans-suite-busy": { id: "8002", status: "OWNER_APPROVED", sansSuiteBusy: "1" },
            "sans-suite-busy-sale": { id: "8020", status: "OWNER_APPROVED", sansSuiteBusy: "1" },
            "to-send": { id: "8010", status: "WITH_AGENT" },
            "to-send-own": { id: "8010", status: "WITH_AGENT" },
            "with-owner-overdue": { id: "8011", status: "WITH_OWNER", ownerOverdue: "1" },
            "approved": { id: "8010", status: "OWNER_APPROVED" },
            "relay-form": { id: "8011", status: "WITH_OWNER" },
            "relay-form-sale": { id: "8021", status: "WITH_OWNER" },
            "forward-error": { id: "8010", status: "WITH_AGENT", error: "OFFER_OWNER_EMAIL_MISSING" },
            "to-send-sale": { id: "8021", status: "WITH_AGENT" },
            "with-owner-sale": { id: "8021", status: "WITH_OWNER" },
            "refused-relayed": { id: "8012", status: "OWNER_REFUSED", relayed: "1" }
        };
        function normalizeAs(value) {
            if (value === "a" || value === "buyer") return "buyer";
            if (value === "b" || value === "listing") return "listing";
            if (value === "both") return "both";
            if (value === "admin") return "admin";
            return null;
        }
        var rawState = params.get("state");
        var alias = STATE_ALIASES[rawState] || {};
        var explicitId = params.get("id");
        var overrideRaw = normalizeAs(params.get("as")) ||
            (explicitId ? null : normalizeAs(alias.as));
        var id = explicitId || alias.id || (params.get("status") === "EXPIRED" ? "8003" : null);
        var record = id ? offerRecord(id) : null;
        var locked = $("[data-offer-locked]");
        var page = $("[data-offer]");
        var backLink = $("[data-back-link]");
        function mandateState(mandateId) {
            return mandateId && MANDATES[mandateId] ? stateOf(mandateId) : null;
        }
        function mandateListed(mandateId) {
            if (!mandateId) return null;
            var state = mandateState(mandateId);
            if (!state || MANDATES[mandateId].party !== "bailleur") return false;
            if (state.status === "APPROVED" || state.status === "UNDER_OFFER" || state.status === "CLOSED") return true;
            return state.status === "CANCELLED" && state.approvedAt != null;
        }
        function mandateEnded(mandateId) {
            var state = mandateState(mandateId);
            return !!state && (state.status === "CLOSED" || state.status === "CANCELLED");
        }
        function setBackLink(defaultHref, defaultLabel, listingLabel) {
            if (origin) {
                backLink.href = "../" + origin.value;
                backLink.textContent = origin.kind === "home" ? "← Accueil" : (listingLabel || "← Mandat");
            } else {
                backLink.href = defaultHref;
                backLink.textContent = defaultLabel;
            }
        }
        function lock(kind, title, text, listingBack) {
            page.hidden = true;
            locked.hidden = false;
            locked.className = "alert alert--" + kind;
            $all("[data-offer-locked-icon]", locked).forEach(function (icon) {
                if (icon.getAttribute("data-offer-locked-icon") === kind) icon.removeAttribute("hidden");
                else icon.setAttribute("hidden", "");
            });
            $("[data-offer-locked-title]").textContent = title;
            $("[data-offer-locked-text]").textContent = text;
            document.title = title + " — Ndopify Partner Central";
            var mandateId = params.get("mandate") || (record && record.listingMandateId);
            if (listingBack && mandateId && MANDATES[mandateId]) {
                setBackLink("../mandate.html?id=" + encodeURIComponent(mandateId) +
                    (mandateEnded(mandateId) ? "" : "&listing=published") + "#proposals-title",
                    "← Offres reçues", "← Offres reçues");
            } else {
                setBackLink("../index.html#mandates-title", "← Accueil", listingBack ? "← Offres reçues" : "← Mandat");
            }
        }
        if (rawState === "unavailable" || params.get("unavailable") === "1") {
            lock("warning", "Offre indisponible", "Réessayez dans quelques instants.", false);
            return;
        }
        if (!record) {
            lock("info", "Offre introuvable", "Vérifiez le lien reçu, ou revenez aux offres du mandat.", false);
            return;
        }
        var sale = record.listingType === "SALE";
        var ownerWord = sale ? "vendeur" : "propriétaire";
        var SAMPLE_STATES = {
            DRAFT: { },
            AWAITING_BUYER: { sentAt: -1, deadline: 6 },
            BUYER_SIGNED: { sentAt: -2, deadline: 5, decidedAt: -1, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH },
            BUYER_REFUSED: { sentAt: -2, deadline: 5, decidedAt: -1,
                refusalComment: "Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA." },
            EXPIRED: { sentAt: -8, deadline: -1, expiredAt: -1 },
            WITHDRAWN: { sentAt: -2, deadline: 5, withdrawnAt: -1 },
            WITH_AGENT: { sentAt: -3, deadline: 4, decidedAt: -2, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -1 },
            WITH_OWNER: { sentAt: -4, deadline: 3, decidedAt: -3, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -2, transmittedAt: -1, ownerDeadline: 6 },
            OWNER_APPROVED: { sentAt: -5, deadline: 2, decidedAt: -4, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -3, transmittedAt: -2, answeredAt: -1,
                answeredBy: "OWNER", ownerApprovedAt: -1 },
            OWNER_REFUSED: { sentAt: -5, deadline: 2, decidedAt: -4, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -3, transmittedAt: -2, answeredAt: -1,
                answeredBy: "OWNER", rejectionReason: "TERMS",
                rejectionComment: "Le propriétaire veut un bail de 2 ans minimum." },
            CLOSED_BY_ACCEPTANCE: { sentAt: -6, deadline: 1, decidedAt: -5, legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH, forwardedAt: -4, transmittedAt: -3, acceptedOfferId: "8002",
                closeReason: "BUYER_ACCEPTED_OTHER_OFFER", closedAt: -1 }
        };
        var sampleName = params.get("status") || alias.status;
        var sample = SAMPLE_STATES[sampleName];
        if (sample) {
            record.status = sampleName;
            Object.keys(sample).forEach(function (key) {
                var value = sample[key];
                record[key] = typeof value === "number" ? Date.now() + value * DAY_MS : value;
            });
            if (rawState === "closed-by-acceptance") record.closeReason = "BUYER_ACCEPTED_OTHER_OFFER";
        }
        var listingIntent = overrideRaw === "listing" ||
            (!overrideRaw && !buyerSideOf(record) && listingSideOf(record));
        if (alias.relayed && !(listingIntent && rawState === "refused")) {
            record.answeredBy = "OWNER_AGENT";
            record.relayedBy = "Marlyse Tchana";
        }
        if (alias.ownerExpired) {
            record.forwardedAt = Date.now() - 8 * DAY_MS;
            record.transmittedAt = record.forwardedAt;
            record.ownerDeadline = Date.now() - DAY_MS;
        }
        if (alias.deadlineOverdue === "1" || (alias.overdue === "1" && record.status === "AWAITING_BUYER")) {
            record.sentAt = record.sentAt || Date.now() - 8 * DAY_MS;
            record.deadline = Date.now() - DAY_MS;
        }
        if (alias.ownerOverdue === "1") record.ownerDeadline = Date.now() - DAY_MS;
        var closeRequested = alias.close === "1" || params.get("close") === "1";
        var closeBusy = alias.busy === "1";
        if (alias.closed === "1") record.closedAt = record.closedAt || Date.now() - DAY_MS;
        var sansSuiteRequested = alias.sansSuite === "1";
        var sansSuiteError = alias.sansSuiteError || null;
        var sansSuiteBusy = alias.sansSuiteBusy === "1";
        if (alias.fallThrough === "1") {
            record.closedAt = record.closedAt || Date.now() - DAY_MS;
            record.closeReason = "FALL_THROUGH";
            record.fallThroughReason = record.fallThroughReason || "FINANCING_DECLINED";
            record.fallThroughComment = record.fallThroughComment || "La banque a refusé le prêt le 19 décembre.";
        }
        if (alias.blocked) record.forwardBlocked = alias.blocked;
        if (record.status === "SUBMITTED") record.status = "WITH_AGENT";
        if (listingIntent) {
            var bNow = Date.now();
            if (rawState) {
                record.sentAt = record.sentAt || bNow - 6 * DAY_MS;
                record.decidedAt = record.decidedAt || bNow - 5 * DAY_MS;
                record.legalName = record.legalName || record.buyerName;
                record.signatureHash = record.signatureHash || SIGNATURE_HASH;
            }
            if (record.status === "WITH_AGENT") record.forwardedAt = record.forwardedAt || bNow - DAY_MS;
            if (record.status === "WITH_OWNER" || record.status === "PENDING_OWNER") {
                record.transmittedAt = record.transmittedAt || bNow - DAY_MS;
                record.ownerDeadline = record.ownerDeadline || bNow + 6 * DAY_MS;
            }
            if (alias.ownerOverdue === "1") record.ownerDeadline = bNow - DAY_MS;
            if (record.status === "EXPIRED") {
                record.transmittedAt = bNow - 8 * DAY_MS;
                record.ownerDeadline = bNow - DAY_MS;
                record.forwardedAt = record.forwardedAt || record.transmittedAt;
            }
            if (record.status === "OWNER_APPROVED" || record.status === "ACCEPTED") {
                record.ownerApprovedAt = record.ownerApprovedAt || bNow - DAY_MS;
            }
            if (alias.closed === "1") record.closedAt = record.closedAt || bNow - DAY_MS;
            if (alias.fallThrough === "1") {
                record.closedAt = record.closedAt || bNow - DAY_MS;
                record.closeReason = "FALL_THROUGH";
                record.fallThroughReason = record.fallThroughReason || "FINANCING_DECLINED";
                record.fallThroughComment = record.fallThroughComment || "La banque a refusé le prêt le 19 décembre.";
            }
            if (record.status === "OWNER_REFUSED") {
                record.answeredAt = record.answeredAt || bNow - DAY_MS;
                if (!record.relayedBy) {
                    record.answeredBy = "OWNER";
                    record.rejectionReason = "TERMS";
                    record.rejectionComment = "Je veux un bail de 2 ans minimum.";
                }
            }
            if (record.status === "CLOSED_BY_ACCEPTANCE" || record.status === "CLOSED") {
                record.closedAt = record.closedAt || bNow - DAY_MS;
                record.acceptedOfferId = record.acceptedOfferId || "8002";
                record.closeReason = record.closeReason || "OTHER_ACCEPTED";
            }
        }
        if (record.status === "WITH_AGENT") {
            if (!record.sentAt) record.sentAt = record.submittedAt || record.buyerApprovedAt || Date.now() - 2 * DAY_MS;
            if (!record.forwardedAt) record.forwardedAt = record.buyerApprovedAt || record.submittedAt || Date.now() - DAY_MS;
        }
        var reader = offerReader(record, overrideRaw);
        if (!reader.a && !reader.b && !reader.admin) {
            var listingDenied = listingIntent || (!buyerSideOf(record) && listingSideOf(record));
            if (reader.locked === "stage") {
                if (listingDenied) {
                    lock("warning", "Cette offre n'est pas disponible",
                        "Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise.",
                        true);
                } else {
                    lock("warning", "Cette offre n'est pas disponible",
                        "Elle n'a pas encore été approuvée par l'acheteur : l'agent du bien la verra à ce moment-là.",
                        false);
                }
            } else if (listingDenied) {
                lock("warning", "Cette offre n'est pas disponible",
                    "Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise.", true);
            } else {
                lock("warning", "Cette offre n'est pas disponible", "Elle concerne le mandat d'un autre agent.", false);
            }
            return;
        }
        var listingOnly = reader.b && !reader.a;
        var pageMandateId = params.get("mandate") || record.listingMandateId;
        var sameMandate = !params.get("mandate") || !record.listingMandateId ||
            String(params.get("mandate")) === String(record.listingMandateId);
        var readOnly = false;
        if (listingOnly) {
            var listed = mandateListed(pageMandateId);
            if (listed === false || !sameMandate) {
                lock("warning", "Cette offre n'est pas disponible",
                    "Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise.", true);
                return;
            }
            if (listed === true) readOnly = mandateEnded(pageMandateId);
        }
        function searchBack() {
            return record.searchMandateId
                ? "../mandate.html?id=" + encodeURIComponent(record.searchMandateId) + "#matches-title"
                : "../index.html#mandates-title";
        }
        var defaultBack;
        var defaultLabel;
        if (reader.admin) {
            defaultBack = searchBack();
            defaultLabel = record.searchMandateId ? "← Mandat" : "← Accueil";
        } else if (listingOnly) {
            if (record.listingMandateId) {
                defaultBack = "../mandate.html?id=" + encodeURIComponent(record.listingMandateId) +
                    (mandateEnded(record.listingMandateId) ? "" : "&listing=published") + "#proposals-title";
                defaultLabel = "← Offres reçues";
            } else {
                defaultBack = "../index.html#mandates-title";
                defaultLabel = "← Accueil";
            }
        } else if (reader.both) {
            defaultBack = searchBack();
            defaultLabel = record.searchMandateId ? "← Suivi des correspondances" : "← Accueil";
        } else {
            defaultBack = searchBack();
            defaultLabel = record.searchMandateId ? "← Mandat" : "← Accueil";
        }
        setBackLink(defaultBack, defaultLabel, listingOnly ? "← Offres reçues" : "← Mandat");

        var flash = $("[data-offer-flash]");
        function showFlash(text, tone, title, link) {
            tone = tone || "success";
            flash.className = "alert alert--" + tone;
            flash.setAttribute("role", tone === "error" ? "alert" : "status");
            $all("[data-offer-flash-icon]", flash).forEach(function (icon) {
                if (icon.getAttribute("data-offer-flash-icon") === tone) icon.removeAttribute("hidden");
                else icon.setAttribute("hidden", "");
            });
            var flashTitle = $("[data-offer-flash-title]", flash);
            flashTitle.textContent = title || "";
            flashTitle.hidden = !title;
            $("[data-offer-flash-text]").textContent = text;
            var flashLink = $("[data-offer-flash-link]", flash);
            flashLink.hidden = !link;
            if (link) {
                flashLink.textContent = link[0];
                flashLink.href = link[1];
            }
            flash.hidden = false;
            flash.focus();
        }
        var OUTCOME_FLASHES = {
            draft: ["success", "Brouillon enregistré. Vous pouvez encore le modifier avant de l'envoyer à votre client."],
            sent: ["success", "Offre envoyée à votre client."],
            resent: ["success", "Un e-mail a été renvoyé au client."],
            "rate-limited": ["warning", "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."],
            changed: ["warning", "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."],
            error: ["error", "Action impossible pour le moment. Réessayez dans quelques instants."],
            withdrawn: ["success", "Offre retirée."],
            "already-sent": ["warning", "Elle attend la signature de votre client.", "Offre déjà envoyée"],
            "send-changed": ["warning", "Le brouillon a changé entre-temps. Relisez-le, puis envoyez-le.",
                "Offre non envoyée"],
            "sent-to-b": ["success", "Offre envoyée à l'agent du bien."],
            forwarded: ["success", "Offre transmise au propriétaire."],
            declined: ["success", "Refus déclaré. L'agent de l'acheteur est prévenu."],
            "refused-relay": ["success", "Refus transmis à l'agent de l'acheteur."],
            accepted: ["success", "Offre acceptée : le mandat est clôturé et l'annonce retirée du marché."],
            closed: ["success", "Location clôturée."],
            "sale-closed": ["success", "Vente clôturée."],
            "sans-suite": ["success", "Sans suite enregistré."],
            "close-changed": ["warning", "L'offre a changé entre-temps. Vérifiez ses conditions, puis confirmez de nouveau.",
                "Clôture non enregistrée"],
            "close-not-accepted": ["warning", "L'offre n'est plus acceptée : elle ne peut pas être clôturée.",
                "Clôture impossible",
                ["Voir le mandat", origin ? "../" + origin.value
                    : record.searchMandateId ? "../mandate.html?id=" + encodeURIComponent(record.searchMandateId)
                        : "../index.html#mandates-title"]],
            "close-not-under-offer": ["warning", "Un des deux mandats n'est plus sous offre.", "Clôture impossible",
                ["Voir les mandats", origin ? "../" + origin.value
                    : record.searchMandateId ? "../mandate.html?id=" + encodeURIComponent(record.searchMandateId)
                        : "../index.html#mandates-title"]]
        };
        var outcomeKey = params.get("outcome") || params.get("flash");
        var outcome = OUTCOME_FLASHES[outcomeKey];
        if (outcomeKey === "forwarded") {
            outcome = ["success", listingOnly ? "Offre transmise à votre " + ownerWord + "."
                : "Offre transmise au propriétaire."];
        }
        if (outcome && !(listingOnly && readOnly)) {
            showFlash(outcome[1], outcome[0], outcome[2], outcome[3]);
        }
        var BLOCKED_SENDS = {
            "send-unpublished": ["L'annonce n° " + record.listingId + " n'est plus publiée.", "Voir les biens du mandat",
                "#matches-title", "L'annonce n'étant plus publiée, ce brouillon ne peut plus partir."],
            "send-match": ["Votre client n'a plus accepté ce bien.", "Voir les biens du mandat", "#matches-title",
                "Votre client n'ayant plus accepté ce bien, ce brouillon ne peut plus partir."],
            "send-mandate": ["Le mandat n° " + record.searchMandateId + " n'est plus actif.", "Voir le mandat", "",
                "Le mandat n'étant plus actif, ce brouillon ne peut plus partir."]
        };
        var blocked = record.status === "DRAFT" ? BLOCKED_SENDS[params.get("outcome")] : null;
        if (blocked) {
            var blockedBox = $("[data-offer-blocked]");
            $("[data-offer-blocked-text]", blockedBox).textContent = blocked[0] + " ";
            var blockedLink = $("[data-offer-blocked-link]", blockedBox);
            blockedLink.textContent = blocked[1];
            blockedLink.href = origin ? "../" + origin.value
                : "../mandate.html?id=" + encodeURIComponent(record.searchMandateId) + blocked[2];
            blockedBox.hidden = false;
            blockedBox.focus();
        }
        var forwarding = params.get("forward") === "1" || alias.forward === "1";
        var OFFER_ERRORS = {
            OFFER_OWNER_EMAIL_MISSING:
                "Votre propriétaire n'a pas d'adresse e-mail : ajoutez-la avant de transmettre l'offre.",
            OFFER_PARTY_MEMBERSHIP_CONFLICT:
                "L'adresse e-mail de votre propriétaire est déjà utilisée par un autre compte : corrigez-la avant de transmettre l'offre.",
            LISTING_NOT_PUBLISHED:
                "Ce bien n'est plus publié : l'offre ne peut pas être transmise. L'agent de l'acheteur doit la retirer.",
            OFFER_NOT_SUBMITTED:
                "Cette offre n'est plus à transmettre : elle a changé entre-temps. Rechargez la page.",
            OFFER_NOT_OPEN:
                "Cette offre n'est plus ouverte : elle a changé entre-temps. Rechargez la page.",
            OFFER_NOT_BUYER_SIGNED:
                "Cette offre n'attend plus l'envoi à l'agent du bien : elle a changé entre-temps. Rechargez la page.",
            OFFER_NOT_WITH_AGENT:
                "Cette offre n'attend plus votre transmission : elle a changé entre-temps. Rechargez la page.",
            OFFER_NOT_WITH_OWNER:
                "Cette offre n'attend plus la réponse du propriétaire : elle a changé entre-temps. Rechargez la page."
        };
        var LISTING_ERRORS = {
            OFFER_OWNER_EMAIL_MISSING:
                "Votre " + ownerWord + " n'a pas d'adresse e-mail : ajoutez-la avant de transmettre l'offre.",
            OFFER_PARTY_MEMBERSHIP_CONFLICT:
                "L'adresse e-mail de votre " + ownerWord + " est déjà utilisée par un autre compte : corrigez-la avant de transmettre l'offre.",
            LISTING_NOT_PUBLISHED: "Ce bien n'est plus publié : l'offre ne peut pas être transmise.",
            OFFER_NOT_BUYER_SIGNED: "Cette offre n'attend plus la transmission : elle a changé entre-temps.",
            OFFER_NOT_WITH_AGENT: "Cette offre n'attend plus votre transmission : elle a changé entre-temps.",
            OFFER_NOT_WITH_OWNER: "Cette offre n'attend plus la réponse de votre " + ownerWord +
                " : elle a changé entre-temps."
        };
        var errorKey = params.get("error") || alias.error;
        var error = errorKey ? (listingOnly ? (LISTING_ERRORS[errorKey] || OFFER_ERRORS[errorKey])
            : OFFER_ERRORS[errorKey]) : null;
        if (error && !(listingOnly && readOnly)) {
            $("[data-offer-error-text]").textContent = error;
            var errorTitle = $("[data-offer-error-title]");
            errorTitle.textContent = listingOnly ? "Transmission impossible" : "";
            errorTitle.hidden = !listingOnly;
            $("[data-offer-error]").hidden = false;
        }

        var stateBox = $("[data-offer-state]");
        var stateTitle = $("[data-offer-state-title]");
        var stateBody = $("[data-offer-state-body]");
        var stateActions = $("[data-offer-state-actions]");
        var dates = $("[data-offer-dates]");
        var draftActions = $("[data-offer-draft-actions]");
        var forwardForm = $("[data-offer-forward-form]");
        var ending = $("[data-offer-ending]");
        var endingButtons = $("[data-offer-ending-buttons]");
        var endingForm = $("[data-offer-ending-form]");
        var endingOpen = $("[data-offer-ending-open]");
        var endingTitle = $("[data-offer-ending-title-text]");
        var endingLead = $("[data-offer-ending-lead]");
        var endingText = $("[data-offer-ending-text]");
        var endingSubmit = $("[data-offer-ending-submit]");
        var listingSide = $("[data-offer-listing-side]");
        var listingSideBody = $("[data-offer-listing-side-body]");
        var listingSideActions = $("[data-offer-listing-side-actions]");
        var prototypeBox = $("[data-offer-prototype]");
        var buyerApprove = $("[data-offer-buyer-approve]");
        var ownerApprove = $("[data-offer-owner-approve]");
        var buyerSign = $("[data-offer-buyer-sign]");
        var buyerRefuse = $("[data-offer-buyer-refuse]");
        var buyerExpire = $("[data-offer-buyer-expire]");
        var closeSection = $("[data-offer-close]");
        var closeBusySection = $("[data-offer-close-busy]");
        var closeButtons = $("[data-offer-close-buttons]", closeSection);
        var closeOpen = $("[data-offer-close-open]", closeSection);
        var closeLead = $("[data-offer-close-lead]", closeSection);
        var closeForm = $("[data-offer-close-form]", closeSection);
        var closeSubmit = $("[data-offer-close-submit]", closeForm);
        var sansSuiteSection = $("[data-offer-sans-suite-form]", closeSection);
        var sansSuiteOpenButton = $("[data-offer-sans-suite-open]", closeSection);
        var sansSuiteSummary = $("[data-offer-sans-suite-summary]", sansSuiteSection);
        var sansSuiteSummaryList = $("[data-offer-sans-suite-summary-list]", sansSuiteSection);
        var sansSuiteReasonGroup = $("[data-offer-sans-suite-reason-group]", sansSuiteSection);
        var sansSuiteReasons = $all('input[name="reason"]', sansSuiteSection);
        var sansSuiteReasonError = $("#sansSuiteReason-error", sansSuiteSection);
        var sansSuiteComment = $("[data-offer-sans-suite-comment]", sansSuiteSection);
        var sansSuiteCommentError = $("#sansSuiteComment-error", sansSuiteSection);
        var sansSuiteCounter = $("[data-offer-sans-suite-counter]", sansSuiteSection);
        var sansSuiteSubmit = $("[data-offer-sans-suite-submit]", sansSuiteSection);
        var sansSuiteBusySection = $("[data-offer-sans-suite-busy]");
        var closeFormOpen = false;
        var sansSuiteFormOpen = sansSuiteRequested || !!sansSuiteError;

        function paragraph(text, className) {
            var p = document.createElement("p");
            if (className) p.className = className;
            p.textContent = text;
            return p;
        }
        function linkParagraph(text, href, label) {
            var p = document.createElement("p");
            p.appendChild(document.createTextNode(text + " "));
            var a = document.createElement("a");
            a.href = href;
            a.textContent = label;
            p.appendChild(a);
            return p;
        }
        function reasonLabel(offer) {
            return OFFER_REJECTION_REASONS[offer.rejectionReason] || OFFER_REJECTION_REASONS.OTHER;
        }
        function toggleSvgIcons(root, attr, tone) {
            $all("[" + attr + "]", root).forEach(function (icon) {
                if (icon.getAttribute(attr) === tone) icon.removeAttribute("hidden");
                else icon.setAttribute("hidden", "");
            });
        }
        function searchActive() {
            return !!record.searchMandateId && !!MANDATES[record.searchMandateId] &&
                stateOf(record.searchMandateId).status === "APPROVED";
        }
        function fallThroughFacts() {
            var list = document.createElement("dl");
            list.className = "review review--reference";
            function item(label, value) {
                if (!value) return;
                var row = document.createElement("div");
                row.className = "review__item";
                var dt = document.createElement("dt");
                dt.className = "review__term";
                dt.textContent = label;
                var dd = document.createElement("dd");
                dd.className = "review__value";
                dd.textContent = value;
                row.appendChild(dt);
                row.appendChild(dd);
                list.appendChild(row);
            }
            item("Déclarée le", formatDate(record.closedAt));
            item("Motif", fallThroughReason(record));
            item("Précisions", record.fallThroughComment ? "« " + record.fallThroughComment + " »" : "");
            return list;
        }
        function stateContentBuyer() {
            var title = "";
            var body = [];
            var tone = "in-progress";
            var forward = false;
            var newOffer = false;
            var draftOffer = false;
            switch (record.status) {
                case "DRAFT":
                    title = "Brouillon";
                    if (blocked) {
                        body.push(blocked[3]);
                        break;
                    }
                    if (reader.a) {
                        tone = "warning";
                        title = "Offre à envoyer";
                        var buyer = record.buyerName || "Votre client";
                        var signBy = tightDate(formatShortDate(Date.now() + OFFER_BUYER_TTL_DAYS * DAY_MS));
                        body.push(buyer + " la recevra par e-mail, à signer avant le " + signBy + ".");
                        body.push("Une fois envoyée, l'offre ne pourra plus être modifiée.");
                        draftOffer = true;
                        break;
                    }
                    body.push("Ce brouillon n'est pas encore parti chez votre client.");
                    break;
                case "AWAITING_BUYER":
                    title = "Envoyée à votre client";
                    body.push((record.buyerName || "Votre client") + " la signe ou la refuse depuis le lien reçu par e-mail.");
                    break;
                case "BUYER_SIGNED":
                    title = "Signée par votre client";
                    var reason = "";
                    if (record.forwardBlocked === "search-mandate") {
                        reason = " : le mandat de recherche n'est plus actif";
                    } else if (record.forwardBlocked === "listing-mandate") {
                        reason = " : le mandat de l'annonce n'est plus actif";
                    } else if (record.forwardBlocked === "listing-unpublished") {
                        reason = " : l'annonce n°\u00A0" + record.listingId + " n'est plus publiée";
                    }
                    body.push("L'envoi automatique n'a pas eu lieu" + reason + ". Envoyez l'offre à l'agent du bien, " +
                        "qui la transmettra au propriétaire.");
                    forward = true;
                    break;
                case "WITH_AGENT":
                    tone = "info";
                    title = "Chez l'agent du bien";
                    body.push("Envoyée à l'agent du bien le " + formatDate(record.forwardedAt) +
                        ". Il la transmet au propriétaire. Vous pouvez encore la retirer tant qu'elle n'est pas " +
                        "chez le propriétaire.");
                    break;
                case "WITH_OWNER":
                    tone = "info";
                    title = "Chez le propriétaire";
                    body.push("La réponse du propriétaire est attendue.");
                    break;
                case "OWNER_APPROVED":
                    tone = "success";
                    if (record.closeReason === "FALL_THROUGH") {
                        tone = "error";
                        title = "Sans suite";
                        body.push("Les deux mandats sont de nouveau actifs et l'annonce accepte les offres.");
                        body.push(fallThroughFacts());
                        newOffer = reader.a && searchActive();
                        break;
                    }
                    if (record.closedAt) {
                        title = sale ? "Vente conclue" : "Location conclue";
                        body.push("Clôturée le " + formatDate(record.closedAt) + ".");
                        break;
                    }
                    title = "Offre acceptée";
                    body.push("Le propriétaire a accepté l'offre le " + formatDate(record.ownerApprovedAt) +
                        ". Les deux mandats sont sous offre ; l'annonce reste visible et visitable sans accepter " +
                        "d'autres offres.");
                    break;
                case "OWNER_REFUSED":
                    tone = "warning";
                    title = "Offre refusée";
                    body.push("Refusée le " + formatDate(record.answeredAt) +
                        (record.rejectionReason ? " — " + reasonLabel(record) + "." : "."));
                    if (record.rejectionComment) body.push("« " + record.rejectionComment + " »");
                    if (record.answeredBy === "OWNER_AGENT") {
                        body.push("Refus déclaré par l'agent du bien, pour le compte du propriétaire.");
                    }
                    newOffer = reader.a && searchActive();
                    break;
                case "CLOSED_BY_ACCEPTANCE":
                    tone = "info";
                    title = "Offre fermée";
                    if (record.closeReason === "BUYER_ACCEPTED_OTHER_OFFER") {
                        body.push("Votre client a accepté une autre offre" +
                            (record.acceptedOfferId ? ", l'offre n°\u00A0" + offerNumber(record.acceptedOfferId) : "") +
                            ", le " + formatDate(record.closedAt) + " : cette offre s'arrête là.");
                    } else {
                        body.push("Votre propriétaire a accepté une autre offre" +
                            (record.acceptedOfferId ? ", l'offre n°\u00A0" + offerNumber(record.acceptedOfferId) : "") +
                            ", le " + formatDate(record.closedAt) + " : cette offre est fermée par cette acceptation.");
                    }
                    break;
                case "BUYER_REFUSED":
                    tone = "warning";
                    title = "Offre refusée par votre client";
                    body.push("Elle est close : faites une nouvelle offre si votre client le souhaite.");
                    newOffer = reader.a && searchActive();
                    break;
                case "PENDING_BUYER":
                    title = "En attente de l'accord de votre client";
                    body.push("Envoyée à " + (record.buyerName || "votre client") + " le " + formatDate(record.submittedAt) +
                        ". Il l'approuve ou la refuse depuis le lien reçu par e-mail.");
                    break;
                case "PENDING_OWNER":
                    title = "Chez le propriétaire";
                    body.push("Transmise au propriétaire le " + formatDate(record.forwardedAt) +
                        ". La réponse est attendue.");
                    break;
                case "ACCEPTED":
                    tone = "success";
                    title = "Offre acceptée";
                    body.push("Acceptée le " + formatDate(record.ownerApprovedAt) +
                        ". Le mandat est clôturé et l'annonce retirée du marché.");
                    break;
                case "REJECTED_BY_BUYER":
                    tone = "info";
                    title = "Refusée par votre client";
                    body.push("Refusée le " + formatDate(record.answeredAt) +
                        ". Vous pouvez faire une nouvelle offre si le bien est toujours libre.");
                    newOffer = searchActive();
                    break;
                case "REJECTED":
                    tone = "info";
                    title = "Offre refusée";
                    body.push("Refusée le " + formatDate(record.answeredAt) + " — " + reasonLabel(record) + ".");
                    if (record.rejectionComment) body.push("« " + record.rejectionComment + " »");
                    if (record.answeredBy === "OWNER_AGENT") {
                        body.push("Refus déclaré par l'agent du bien, pour le compte du propriétaire.");
                    }
                    newOffer = reader.a && searchActive();
                    break;
                case "WITHDRAWN":
                    tone = "info";
                    title = "Offre retirée";
                    if (record.sentAt && !record.forwardedAt) {
                        body.push("Vous l'avez retirée : plus personne n'a à y répondre.");
                        newOffer = reader.a && searchActive();
                        break;
                    }
                    body.push(reader.a
                        ? "Vous l'avez retirée le " + formatDate(record.withdrawnAt) + ". Le propriétaire n'a pas eu à répondre."
                        : "L'agent de l'acheteur l'a retirée le " + formatDate(record.withdrawnAt) + ".");
                    newOffer = reader.a && searchActive();
                    break;
                case "EXPIRED":
                    tone = "warning";
                    title = "Offre expirée";
                    if (record.deadline && !record.forwardedAt) {
                        body.push("Votre client ne l'a pas signée à temps : faites une nouvelle offre si besoin.");
                    } else {
                        body.push("Le propriétaire n'a pas répondu à temps.");
                    }
                    newOffer = reader.a && searchActive();
                    break;
                case "CLOSED":
                    tone = "info";
                    title = "Offre close";
                    body.push("Le mandat ou l'annonce a changé avant la réponse : cette offre n'est plus valable.");
                    break;
                default:
                    break;
            }
            return { title: title, body: body, tone: tone, forward: forward, newOffer: newOffer, draft: draftOffer };
        }
        function listingKey() {
            switch (record.status) {
                case "OWNER_APPROVED":
                    if (record.closeReason === "FALL_THROUGH") return "fall-through";
                    return record.closedAt ? "deal-closed" : "approved";
                case "ACCEPTED":
                    return "approved";
                case "OWNER_REFUSED":
                case "REJECTED":
                    return "refused";
                case "CLOSED_BY_ACCEPTANCE":
                case "CLOSED":
                    return "closed";
                case "EXPIRED":
                    return "expired";
                case "WITH_OWNER":
                case "PENDING_OWNER":
                    return "with-owner";
                case "WITHDRAWN":
                    return "withdrawn";
                default:
                    return "to-send";
            }
        }
        function listingStateContent() {
            var key = listingKey();
            var content = { key: key, tone: "in-progress", title: "", body: [], link: null };
            if (readOnly) {
                var readOnlyStates = {
                    "to-send": ["info", "Offre non transmise",
                        "Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre " + ownerWord + "."],
                    "with-owner": ["info", "Offre transmise",
                        "Le mandat s'est terminé avant la réponse de votre " + ownerWord + "."],
                    "expired": ["warning", "Délai dépassé",
                        "Votre " + ownerWord + " n'a pas répondu avant la fin du délai."],
                    "approved": ["success", "Offre acceptée",
                        "Le mandat s'est terminé après l'acceptation du " + ownerWord + "."],
                    "refused": ["info", record.relayedBy ? "Refus relayé" : "Refus du " + ownerWord,
                        record.relayedBy
                            ? "Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en a été prévenu."
                            : "L'agent de l'acheteur a été prévenu de ce refus."],
                    "closed": ["info", "Offre fermée",
                        "Votre " + ownerWord + " avait accepté une autre offre : cette offre a été fermée par cette acceptation."],
                    "fall-through": ["error", "Sans suite",
                        "L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé."]
                };
                if (readOnlyStates[key]) {
                    content.tone = readOnlyStates[key][0];
                    content.title = readOnlyStates[key][1];
                    content.body = [readOnlyStates[key][2]];
                }
            }
            if (content.title) {
                if (key === "approved") {
                    content.link = ["Voir l'annonce", "../listing.html?id=" + encodeURIComponent(record.listingId)];
                }
                return content;
            }
            switch (key) {
                case "to-send":
                    content.title = "Offre à transmettre";
                    content.body = ["L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur " +
                        (record.buyerName || "") + " a signé l'offre : transmettez-la à votre " + ownerWord +
                        ", qui répond depuis le lien reçu par e-mail."];
                    break;
                case "with-owner":
                    content.tone = "info";
                    content.title = "Chez votre " + ownerWord;
                    content.body = ["La réponse de votre " + ownerWord + " est attendue."];
                    break;
                case "expired":
                    content.tone = "warning";
                    content.title = "Délai dépassé";
                    content.body = ["Votre " + ownerWord + " n'a pas répondu à temps."];
                    break;
                case "approved":
                    content.tone = "success";
                    content.title = "Votre " + ownerWord + " a accepté";
                    content.body = ["L'annonce reste visible et visitable sous offre, sans accepter d'offres."];
                    content.link = ["Voir l'annonce sous offre", "../listing.html?id=" + encodeURIComponent(record.listingId)];
                    break;
                case "refused":
                    content.tone = "info";
                    content.title = "Votre " + ownerWord + " a refusé";
                    content.body = [record.relayedBy
                        ? "Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en est prévenu."
                        : "L'agent de l'acheteur en est prévenu."];
                    break;
                case "closed":
                    content.tone = "info";
                    content.title = "Offre fermée";
                    content.body = ["Votre " + ownerWord + " a accepté une autre offre : cette offre est fermée par cette acceptation et ne demande plus rien de votre part."];
                    break;
                case "deal-closed":
                    content.tone = "success";
                    content.title = sale ? "Vente conclue" : "Location conclue";
                    content.body = ["Le mandat d'annonce a été clôturé le " +
                        (record.closedAt ? formatDate(record.closedAt) : "") + " et l'annonce retirée du marché."];
                    break;
                case "fall-through":
                    content.tone = "error";
                    content.title = "Sans suite";
                    content.body = ["L'agent de l'acheteur a mis fin au projet : les deux mandats sont de nouveau actifs et l'annonce a retiré la mention Sous offre. Aucune action n'est attendue de votre part."];
                    break;
                case "withdrawn":
                    content.tone = "info";
                    content.title = "Offre retirée";
                    content.body = ["L'agent de l'acheteur l'a retirée le " + formatDate(record.withdrawnAt) + "."];
                    break;
                default:
                    content.title = "Offre à transmettre";
                    content.body = [];
                    break;
            }
            return content;
        }
        function pageTag() {
            if (listingOnly) {
                var key = listingKey();
                var tags = {
                    "to-send": readOnly ? ["Non transmise", "neutral"] : ["À transmettre", "warning"],
                    "with-owner": readOnly ? ["Transmise", "info"] : ["Chez le propriétaire", "info"],
                    "approved": ["Acceptée", "success"],
                    "refused": ["Refusée", "neutral"],
                    "closed": ["Refusée", "neutral"],
                    "deal-closed": ["Clôturée", "success"],
                    "expired": ["Expirée", "warning"],
                    "fall-through": ["Annulée", "error"],
                    "withdrawn": ["Retirée", "neutral"]
                };
                return tags[key] || ["À transmettre", "warning"];
            }
            if (reader.admin) return offerTag(record, { a: false, b: false, admin: false });
            return offerTag(record, reader);
        }
        function bDateTime(ms) {
            var d = new Date(ms);
            return formatShortDate(ms) + " à " + String(d.getHours()).padStart(2, "0") + ":" +
                String(d.getMinutes()).padStart(2, "0");
        }
        function renderDates(asListing) {
            dates.textContent = "";
            function row(label, value) {
                if (!value) return;
                var item = document.createElement("div");
                item.className = "review__item";
                var dt = document.createElement("dt");
                dt.className = "review__term";
                dt.textContent = label;
                var dd = document.createElement("dd");
                dd.className = "review__value";
                if (value instanceof Node) dd.appendChild(value);
                else dd.textContent = typeof value === "string" ? value : formatDate(value);
                item.appendChild(dt);
                item.appendChild(dd);
                dates.appendChild(item);
            }
            if (asListing) {
                var key = listingKey();
                if (key === "with-owner" || key === "approved" || key === "refused" || key === "closed" ||
                    key === "deal-closed") {
                    row("Transmise au " + ownerWord,
                        bDateTime(record.transmittedAt || record.forwardedAt || record.answeredAt || record.closedAt ||
                            record.buyerApprovedAt || record.submittedAt));
                }
                if (key === "with-owner") {
                    row(readOnly ? "Échéance de réponse" : "Réponse attendue avant",
                        record.ownerDeadline ? formatShortDate(record.ownerDeadline) : "");
                }
                if (key === "expired") {
                    row("Transmise au " + ownerWord, bDateTime(record.transmittedAt || record.forwardedAt));
                    row("Délai dépassé le", record.ownerDeadline ? formatShortDate(record.ownerDeadline) : "");
                }
                if (key === "approved") {
                    row("Accord du " + ownerWord, bDateTime(record.ownerApprovedAt || record.answeredAt));
                }
                if (key === "refused") {
                    row(record.relayedBy ? "Refus relayé" : "Refus du " + ownerWord,
                        record.answeredAt ? formatDate(record.answeredAt) + (record.rejectionReason ? " · " +
                            reasonLabel(record) : "") : "");
                    if (record.rejectionComment) row("Précisions", "« " + record.rejectionComment + " »");
                }
                if (key === "closed") {
                    row("Fermée le", bDateTime(record.closedAt || record.answeredAt));
                    row("Motif", "Fermée par l'acceptation de l'offre n°\u00A0" + offerNumber(record.acceptedOfferId || "8002"));
                }
                if (key === "deal-closed") {
                    row(sale ? "Prix de clôture" : "Loyer de clôture", offerAmount(record, false));
                    row("Accord de l'acquéreur", formatDate(record.decidedAt || record.buyerApprovedAt));
                    row("Accord du propriétaire", formatDate(record.ownerApprovedAt));
                    row("Clôturée le", formatDate(record.closedAt));
                }
                if (key === "fall-through") {
                    row("Déclarée le", formatDate(record.closedAt));
                    row("Motif", fallThroughReason(record));
                    if (record.fallThroughComment) row("Précisions", "« " + record.fallThroughComment + " »");
                }
                dates.hidden = !dates.children.length;
                return;
            }
            function renderSentDates() {
                if (record.status === "DRAFT") {
                    row("Créée le", formatShortDate(record.createdAt));
                    return;
                }
                if (record.closedAt && record.status === "OWNER_APPROVED") return;
                if (record.status === "EXPIRED" && record.transmittedAt) {
                    row("Transmise au propriétaire", bDateTime(record.transmittedAt));
                    row("Délai dépassé le", formatShortDate(record.ownerDeadline || record.expiredAt));
                    return;
                }
                row("Envoyée au client", bDateTime(record.sentAt));
                if (record.status === "AWAITING_BUYER") row("À signer avant le", formatShortDate(record.deadline));
                if (record.status === "BUYER_REFUSED") {
                    row("Refusée le", bDateTime(record.decidedAt));
                    if (record.refusalComment) row("Précisions", "« " + record.refusalComment + " »");
                }
                if (record.status === "EXPIRED") row("Délai dépassé le", formatShortDate(record.deadline));
                if (record.status === "WITHDRAWN") row("Retirée le", bDateTime(record.withdrawnAt));
                if (record.status === "WITH_AGENT") row("Envoyée à l'agent du bien", bDateTime(record.forwardedAt));
                if (record.status === "WITH_OWNER" || record.status === "PENDING_OWNER") {
                    row("Transmise au propriétaire", bDateTime(record.transmittedAt || record.forwardedAt));
                    row("Réponse attendue avant", record.ownerDeadline ? formatShortDate(record.ownerDeadline) : "");
                }
                if (record.status === "OWNER_APPROVED" || record.status === "OWNER_REFUSED" ||
                    record.status === "CLOSED_BY_ACCEPTANCE") {
                    row("Transmise au propriétaire", bDateTime(record.transmittedAt || record.forwardedAt));
                }
                if (record.status === "OWNER_APPROVED") {
                    row("Accord du propriétaire", bDateTime(record.ownerApprovedAt));
                }
                if (record.status === "OWNER_REFUSED") {
                    row(record.answeredBy === "OWNER_AGENT" ? "Refus relayé" : "Refus du propriétaire",
                        formatDate(record.answeredAt) + (record.rejectionReason ? " · " + reasonLabel(record) : ""));
                    if (record.rejectionComment) row("Précisions", "« " + record.rejectionComment + " »");
                }
                if (record.status === "CLOSED_BY_ACCEPTANCE") {
                    row("Fermée le", bDateTime(record.closedAt));
                    row("Motif", record.closeReason === "BUYER_ACCEPTED_OTHER_OFFER"
                        ? "Votre client a accepté une autre offre" : "Votre propriétaire a accepté une autre offre");
                }
            }
            if (record.status === "DRAFT" || record.sentAt) {
                renderSentDates();
            } else {
                row("Créée le", record.createdAt);
                row("Envoyée à l'acheteur", record.submittedAt);
                row("Accord de l'acheteur", record.buyerApprovedAt);
                row("Transmise au propriétaire", record.forwardedAt);
                row("Réponse attendue avant",
                    record.status === "EXPIRED" ? tightDate(formatVisitAt(record.expiresAt)) : null);
                row("Accord du propriétaire", record.ownerApprovedAt);
                if (record.status === "REJECTED" || record.status === "REJECTED_BY_BUYER") {
                    row("Refusée le", record.answeredAt);
                }
                row("Retirée le", record.withdrawnAt);
            }
            dates.hidden = false;
        }
        function renderBuyerState() {
            var content = stateContentBuyer();
            if (reader.admin) {
                content.forward = false;
                content.newOffer = false;
                content.draft = false;
            }
            var resend = reader.a && record.status === "AWAITING_BUYER" && record.deadline &&
                record.deadline > Date.now();
            var isAlert = content.tone !== "in-progress";
            stateBox.className = (isAlert ? "alert alert--" + content.tone : "mandate-panel") + " offer-state";
            stateBox.setAttribute("role", isAlert ? "status" : "region");
            var icons = $("[data-offer-state-icons]", stateBox);
            icons.hidden = !isAlert;
            toggleSvgIcons(stateBox, "data-offer-state-icon", content.tone);
            stateTitle.textContent = content.title;
            stateBody.textContent = "";
            content.body.forEach(function (item) {
                if (typeof item === "string") stateBody.appendChild(paragraph(item));
                else if (item) stateBody.appendChild(item);
            });
            if (record.status === "ACCEPTED" && !reader.admin) {
                if (reader.a && record.searchMandateId) {
                    stateBody.appendChild(linkParagraph("Le mandat de votre client est fermé.",
                        "../mandate.html?id=" + encodeURIComponent(record.searchMandateId), "Voir le mandat"));
                } else if (reader.b && record.listingMandateId) {
                    stateBody.appendChild(linkParagraph("Le mandat du bien est fermé.",
                        "../mandate.html?id=" + encodeURIComponent(record.listingMandateId) + "&listing=published",
                        "Voir le mandat du bien"));
                }
            }
            stateActions.textContent = "";
            if (resend) {
                var resendForm = document.createElement("form");
                resendForm.method = "post";
                resendForm.setAttribute("data-offer-resend-form", "");
                var resendButton = document.createElement("button");
                resendButton.type = "submit";
                resendButton.className = "btn btn--outline";
                resendButton.setAttribute("data-offer-resend", "");
                resendButton.textContent = "Renvoyer l'e-mail";
                resendForm.appendChild(resendButton);
                resendForm.addEventListener("submit", onResend);
                stateActions.appendChild(resendForm);
            }
            syncDraftActions(content.draft && !reader.admin);
            syncForward(content.forward && forwarding && !reader.admin);
            if (content.forward && !forwarding && !reader.admin) {
                var forwardButton = document.createElement("button");
                forwardButton.type = "button";
                forwardButton.className = "btn btn--primary";
                forwardButton.setAttribute("data-offer-forward", "");
                forwardButton.textContent = "Envoyer à l'agent du bien";
                forwardButton.addEventListener("click", onForward);
                stateActions.appendChild(forwardButton);
            }
            if (content.newOffer && !reader.admin) {
                var again = document.createElement("a");
                again.className = "btn btn--primary";
                again.href = "new.html?mandate=" + encodeURIComponent(record.searchMandateId) +
                    "&match=" + encodeURIComponent(record.matchId) + backQuery;
                again.textContent = "Faire une nouvelle offre";
                stateActions.appendChild(again);
            }
            if (record.status === "OWNER_APPROVED" && record.closedAt && record.closeReason !== "FALL_THROUGH" &&
                !reader.admin) {
                var closedMandate = document.createElement("a");
                closedMandate.className = "btn btn--outline";
                closedMandate.href = closedMandateHref();
                closedMandate.textContent = "Voir le mandat fermé";
                stateActions.appendChild(closedMandate);
            }
            stateActions.hidden = stateActions.children.length === 0;
        }
        function renderListingState() {
            var content = listingStateContent();
            var isAlert = content.tone !== "in-progress";
            stateBox.className = (isAlert ? "alert alert--" + content.tone : "mandate-panel") + " offer-state";
            stateBox.setAttribute("role", isAlert ? "status" : "region");
            var icons = $("[data-offer-state-icons]", stateBox);
            icons.hidden = !isAlert;
            toggleSvgIcons(stateBox, "data-offer-state-icon", content.tone);
            stateTitle.textContent = content.title;
            stateBody.textContent = "";
            content.body.forEach(function (item) {
                stateBody.appendChild(paragraph(item));
            });
            if (content.link) {
                var linkPara = document.createElement("p");
                var linkEl = document.createElement("a");
                linkEl.href = content.link[1];
                linkEl.textContent = content.link[0];
                linkPara.appendChild(linkEl);
                stateBody.appendChild(linkPara);
            }
            stateActions.textContent = "";
            syncDraftActions(false);
            syncForward(false);
            if (content.key === "to-send" && !readOnly) {
                stateActions.appendChild(transmitButton());
            } else if (content.key === "with-owner" && !readOnly && record.ownerDeadline &&
                record.ownerDeadline > Date.now()) {
                stateActions.appendChild(resendListingForm());
            }
            stateActions.hidden = stateActions.children.length === 0;
        }
        function listingSideAvailable() {
            var mandateId = params.get("mandate") || record.listingMandateId;
            if (!mandateId) return true;
            var listed = mandateListed(mandateId);
            if (listed === false) return false;
            if (mandateEnded(mandateId)) return false;
            return true;
        }
        function renderListingSide() {
            var key = record.status === "WITH_AGENT" ? "to-send"
                : record.status === "WITH_OWNER" || record.status === "PENDING_OWNER" ? "with-owner"
                    : record.status === "OWNER_APPROVED" && !record.closedAt &&
                        record.closeReason !== "FALL_THROUGH" ? "approved" : null;
            var show = !!reader.both && !!reader.a && !!reader.b && !!key && listingSideAvailable();
            listingSide.hidden = !show;
            listingSideBody.textContent = "";
            listingSideActions.textContent = "";
            if (!show) {
                listingSideActions.hidden = true;
                return;
            }
            var action = null;
            if (key === "to-send") {
                listingSideBody.appendChild(paragraph("L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur " +
                    (record.buyerName || "") + " a signé l'offre : transmettez-la à votre " + ownerWord +
                    ", qui répond depuis le lien reçu par e-mail."));
                action = "transmit";
            } else if (key === "with-owner") {
                listingSideBody.appendChild(paragraph("La réponse de votre " + ownerWord + " est attendue."));
                if (record.ownerDeadline && record.ownerDeadline > Date.now()) action = "resend";
            } else if (key === "approved") {
                listingSideBody.appendChild(paragraph("L'annonce reste visible et visitable sous offre, sans accepter d'offres."));
                var p = document.createElement("p");
                var a = document.createElement("a");
                a.href = "../listing.html?id=" + encodeURIComponent(record.listingId);
                a.textContent = "Voir l'annonce sous offre";
                p.appendChild(a);
                listingSideBody.appendChild(p);
            }
            if (action === "transmit") listingSideActions.appendChild(transmitButton());
            if (action === "resend") listingSideActions.appendChild(resendListingForm());
            listingSideActions.hidden = !action;
        }
        function transmitButton() {
            var button = document.createElement("button");
            button.type = "button";
            button.className = "btn btn--primary";
            button.setAttribute("data-offer-transmit", "");
            button.textContent = "Transmettre au " + ownerWord;
            button.addEventListener("click", function () {
                onTransmit(button);
            });
            return button;
        }
        function onResend(event) {
            event.preventDefault();
            var submit = event.currentTarget.querySelector("button");
            if (submit && submit.getAttribute("aria-disabled") === "true") return;
            if (submit) submit.setAttribute("aria-disabled", "true");
            var url = new URL(window.location.href);
            url.searchParams.delete("flash");
            url.searchParams.set("outcome", "resent");
            if (record.status === "WITH_OWNER") {
                url.searchParams.set("state", reader.both ? "with-owner-own" : "with-owner");
            } else if (record.status === "AWAITING_BUYER" && !url.searchParams.get("state")) {
                url.searchParams.set("state", "awaiting");
            }
            window.location.href = url.toString();
        }
        function resendListingForm() {
            var form = document.createElement("form");
            form.method = "post";
            form.setAttribute("data-offer-resend-form", "");
            var button = document.createElement("button");
            button.type = "submit";
            button.className = "btn btn--outline";
            button.setAttribute("data-offer-resend", "");
            button.textContent = "Renvoyer l'e-mail";
            form.appendChild(button);
            form.addEventListener("submit", onResend);
            return form;
        }
        function onTransmit(button) {
            if (!button || button.getAttribute("aria-disabled") === "true") return;
            button.setAttribute("aria-disabled", "true");
            button.textContent = "Transmission…";
            window.setTimeout(function () {
                var now = Date.now();
                record.transmittedAt = now;
                record.ownerDeadline = now + 7 * DAY_MS;
                transition({ status: "WITH_OWNER" },
                    listingOnly ? "Offre transmise à votre " + ownerWord + "." : "Offre transmise au propriétaire.");
            }, 600);
        }
        function onForward() {
            var button = $("[data-offer-forward]", stateActions);
            if (button && button.getAttribute("aria-disabled") === "true") return;
            forwarding = true;
            renderState();
            var title = $("#forward-title");
            if (title) title.focus();
        }
        function syncDraftActions(open) {
            draftActions.hidden = !open;
            if (!open) return;
            $("[data-offer-edit]", draftActions).href = "new.html?offer=" + encodeURIComponent(record.id) + backQuery;
        }
        draftActions.addEventListener("submit", function (event) {
            event.preventDefault();
            var submit = $("[data-offer-send]", draftActions);
            if (submit.getAttribute("aria-disabled") === "true") return;
            submit.setAttribute("aria-disabled", "true");
            var now = Date.now();
            record.status = "AWAITING_BUYER";
            record.sentAt = now;
            record.deadline = now + OFFER_BUYER_TTL_DAYS * DAY_MS;
            saveOfferRecord(record);
            window.location.href = "show.html?id=" + encodeURIComponent(record.id) + "&outcome=sent" + backQuery;
        });
        function syncForward(open) {
            forwardForm.hidden = !open;
            if (!open) return;
            $("[data-offer-forward-back]", forwardForm).href = "show.html?state=signed" + backQuery;
        }
        forwardForm.addEventListener("submit", function (event) {
            event.preventDefault();
            var submit = $("[data-offer-forward-submit]", forwardForm);
            if (submit.getAttribute("aria-disabled") === "true") return;
            submit.setAttribute("aria-disabled", "true");
            submit.textContent = "Envoi…";
            window.setTimeout(function () {
                var own = listingSideAvailable() && (record.selfA && listingSideOf(record)) && reader.both;
                record.forwardedAt = Date.now();
                transition({ status: own ? "WITH_OWNER" : "WITH_AGENT", transmittedAt: own ? Date.now() : null },
                    own ? "Offre transmise au propriétaire." : "Offre envoyée à l'agent du bien.");
            }, 600);
        });
        function canEnd() {
            if (record.status === "AWAITING_BUYER" || record.status === "BUYER_SIGNED") {
                return reader.a && offerWithdrawable(record);
            }
            return reader.a && (record.status === "DRAFT" || record.status === "PENDING_BUYER" ||
                record.status === "SUBMITTED" || record.status === "PENDING_OWNER" ||
                record.status === "WITH_AGENT");
        }
        function syncEnding() {
            var possible = canEnd();
            ending.hidden = !possible;
            if (!possible) {
                endingForm.hidden = true;
                endingButtons.hidden = false;
                endingLead.hidden = false;
                return;
            }
            var draft = record.status === "DRAFT";
            var buyerText = record.status === "BUYER_SIGNED"
                ? "La signature de votre client tombera avec l'offre, et d'autres conditions demanderont une nouvelle offre. Définitif."
                : record.status === "WITH_AGENT"
                    ? "L'agent du bien ne pourra plus la transmettre au propriétaire, et d'autres conditions demanderont une nouvelle offre. Définitif."
                    : "Le lien de votre client ne permettra plus de la signer, et d'autres conditions demanderont une nouvelle offre. Définitif.";
            endingOpen.textContent = draft ? "Supprimer le brouillon" : "Retirer l'offre";
            endingTitle.textContent = draft ? "Supprimer le brouillon" : "Retirer l'offre";
            endingLead.textContent = draft
                ? "Le brouillon et ses conditions seront supprimés, sans retour possible."
                : "L'offre s'arrêtera ici, sans retour possible : d'autres conditions demanderont une nouvelle offre.";
            endingText.textContent = draft
                ? "Le brouillon " + record.id + " sera supprimé et le bien pourra recevoir une autre offre. Définitif."
                : record.status === "AWAITING_BUYER" || record.status === "BUYER_SIGNED" ||
                    record.status === "WITH_AGENT" ? buyerText
                    : "Le propriétaire n'aura pas à répondre, et d'autres conditions demanderont une nouvelle offre avec " +
                    "un nouvel accord de votre client. Définitif.";
            endingSubmit.textContent = draft ? "Supprimer le brouillon" : "Retirer l'offre";
        }
        function canClose() {
            return reader.a && record.status === "OWNER_APPROVED" && !record.closedAt;
        }
        function closedMandateHref() {
            if (sale) {
                return reader.a ? "../mandate.html?id=304&state=closed-sale"
                    : "../mandate.html?id=301&state=closed-sale";
            }
            return reader.a ? "../mandate.html?id=313&state=closed" : "../mandate.html?id=314&state=closed";
        }
        function syncCloseForms() {
            sansSuiteSection.hidden = !sansSuiteFormOpen;
            closeForm.hidden = !closeFormOpen;
            var chosen = closeFormOpen || sansSuiteFormOpen;
            closeButtons.hidden = chosen;
            closeLead.hidden = chosen;
            closeOpen.setAttribute("aria-expanded", closeFormOpen ? "true" : "false");
            sansSuiteOpenButton.setAttribute("aria-expanded", sansSuiteFormOpen ? "true" : "false");
        }
        function openCloseForm() {
            closeFormOpen = true;
            sansSuiteFormOpen = false;
            syncCloseForms();
            closeSubmit.focus();
        }
        function openSansSuiteForm() {
            closeFormOpen = false;
            sansSuiteFormOpen = true;
            syncCloseForms();
            sansSuiteReasons[0].focus();
        }
        function syncClose() {
            var possible = canClose();
            var busy = closeBusy || sansSuiteBusy;
            closeSection.hidden = !possible || busy;
            closeBusySection.hidden = !possible || !closeBusy;
            sansSuiteBusySection.hidden = !possible || !sansSuiteBusy;
            if (!possible) return;
            var price = offerAmount(record, false);
            var word = sale ? "vente" : "location";
            var priceWord = sale ? "prix" : "loyer";
            closeLead.textContent = "Clôturer ferme les deux mandats au " + priceWord +
                " de l'offre, sans retour possible.";
            closeOpen.textContent = "Clôturer la " + word;
            $("[data-offer-close-number]", closeSection).textContent = offerNumber(record.id);
            $("[data-offer-close-listing]", closeSection).textContent = record.listingId;
            $("[data-offer-close-price-label]", closeSection).textContent =
                sale ? "Prix de clôture" : "Loyer de clôture";
            $("[data-offer-close-price]", closeSection).textContent = price;
            $("[data-offer-close-text]", closeSection).textContent = "Clôturer la " + word + " ? Les deux mandats " +
                "se fermeront au " + priceWord + " de " + price + ", l'annonce n°\u00A0" + record.listingId +
                " sera retirée du marché et ses visites en cours annulées.";
            $("[role=status]", closeBusySection).textContent = "Clôture de la " + word + " en cours.";
            $("[role=status]", sansSuiteBusySection).textContent = "Déclaration Sans suite" +
                (sale ? " de la vente" : "") + " en cours.";
            closeForm.action = "show.html?id=" + encodeURIComponent(record.id) + "&state=" +
                (sale ? "closed-sale" : "closed") + "&flash=" + (sale ? "sale-closed" : "closed") + backQuery;
            if (closeRequested) {
                closeRequested = false;
                openCloseForm();
            } else if (sansSuiteRequested) {
                sansSuiteRequested = false;
                openSansSuiteForm();
            } else {
                syncCloseForms();
            }
        }
        closeOpen.addEventListener("click", openCloseForm);
        $("[data-offer-close-cancel]", closeForm).addEventListener("click", function () {
            closeFormOpen = false;
            syncCloseForms();
            closeOpen.focus();
        });
        closeForm.addEventListener("submit", function (event) {
            event.preventDefault();
            if (closeSubmit.getAttribute("aria-disabled") === "true") return;
            closeSubmit.setAttribute("aria-disabled", "true");
            closeSection.hidden = true;
            closeBusySection.hidden = false;
            window.setTimeout(function () {
                record.closedAt = Date.now();
                record.ownerApprovedAt = record.ownerApprovedAt || record.closedAt;
                window.location.href = "show.html?id=" + encodeURIComponent(record.id) + "&state=" +
                    (sale ? "closed-sale" : "closed") + "&flash=" + (sale ? "sale-closed" : "closed") + backQuery;
            }, 600);
        });
        function counterText(n) {
            return String(n).replace(/\B(?=(\d{3})+(?!\d))/g, "\u00A0") + " / 1\u00A0000";
        }
        function updateSansSuiteCounter() {
            sansSuiteCounter.textContent = counterText(sansSuiteComment.value.length);
        }
        function showSansSuiteErrors(errors) {
            sansSuiteSummaryList.textContent = "";
            errors.forEach(function (item) {
                setFieldError(item.input, item.error, item.message);
                var li = document.createElement("li");
                var link = document.createElement("a");
                link.href = "#" + item.id;
                link.textContent = item.summary;
                li.appendChild(link);
                sansSuiteSummaryList.appendChild(li);
            });
            sansSuiteSummary.hidden = false;
            sansSuiteSummary.focus();
        }
        function sansSuiteErrors() {
            var errors = [];
            if (!$('input[name="reason"]:checked', sansSuiteSection)) {
                errors.push({ id: "sansSuiteReason", input: sansSuiteReasonGroup, error: sansSuiteReasonError,
                    summary: "La raison", message: "Indiquez la raison de la fin de l'offre." });
            }
            if (sansSuiteComment.value.length > 1000) {
                errors.push({ id: "sansSuiteComment", input: sansSuiteComment, error: sansSuiteCommentError,
                    summary: "Les précisions", message: "Les précisions dépassent 1 000 caractères." });
            }
            return errors;
        }
        sansSuiteOpenButton.addEventListener("click", openSansSuiteForm);
        sansSuiteComment.addEventListener("input", updateSansSuiteCounter);
        $("[data-offer-sans-suite-cancel]", sansSuiteSection).addEventListener("click", function () {
            sansSuiteFormOpen = false;
            sansSuiteSummary.hidden = true;
            setFieldError(sansSuiteReasonGroup, sansSuiteReasonError, null);
            setFieldError(sansSuiteComment, sansSuiteCommentError, null);
            syncCloseForms();
            sansSuiteOpenButton.focus();
        });
        sansSuiteSection.addEventListener("submit", function (event) {
            event.preventDefault();
            if (sansSuiteSubmit.getAttribute("aria-disabled") === "true") return;
            var errors = sansSuiteErrors();
            if (errors.length) {
                showSansSuiteErrors(errors);
                return;
            }
            sansSuiteSubmit.setAttribute("aria-disabled", "true");
            closeSection.hidden = true;
            sansSuiteBusySection.hidden = false;
            window.setTimeout(function () {
                record.closedAt = Date.now();
                record.closeReason = "FALL_THROUGH";
                record.fallThroughReason = $('input[name="reason"]:checked', sansSuiteSection).value;
                record.fallThroughComment = sansSuiteComment.value.trim();
                saveOfferRecord(record);
                window.location.href = "show.html?id=" + encodeURIComponent(record.id) +
                    "&state=sans-suite&flash=sans-suite" + backQuery;
            }, 600);
        });
        function syncPrototype() {
            if (reader.admin || listingOnly) {
                prototypeBox.hidden = true;
                return;
            }
            var awaiting = record.status === "AWAITING_BUYER" && reader.a;
            buyerSign.hidden = !awaiting;
            buyerRefuse.hidden = !awaiting;
            buyerExpire.hidden = !awaiting;
            if (awaiting) {
                prototypeBox.hidden = false;
                buyerApprove.hidden = true;
                ownerApprove.hidden = true;
                $("[data-offer-prototype-text]").textContent =
                    "Votre client signe ou refuse depuis le portail de signature, hors de cette page.";
                return;
            }
            var showBuyerDemo = record.status === "PENDING_BUYER" && reader.a;
            var showOwnerDemo = record.status === "PENDING_OWNER";
            prototypeBox.hidden = !showBuyerDemo && !showOwnerDemo;
            buyerApprove.hidden = !showBuyerDemo;
            ownerApprove.hidden = !showOwnerDemo;
            if (showBuyerDemo) {
                $("[data-offer-prototype-text]").textContent =
                    "Votre client approuve ou refuse depuis le portail de signature, hors de cette page.";
            } else if (showOwnerDemo) {
                $("[data-offer-prototype-text]").textContent =
                    "Le propriétaire approuve ou refuse depuis le portail de signature, hors de cette page.";
            }
        }
        function transition(changes, message) {
            Object.keys(changes).forEach(function (key) {
                record[key] = changes[key];
            });
            saveOfferRecord(record);
            renderState();
            showFlash(message);
        }
        buyerSign.addEventListener("click", function () {
            if (record.status !== "AWAITING_BUYER") return;
            transition({ status: "BUYER_SIGNED", decidedAt: Date.now(), legalName: record.buyerName,
                signatureHash: SIGNATURE_HASH }, "Votre client a signé l'offre.");
        });
        buyerRefuse.addEventListener("click", function () {
            if (record.status !== "AWAITING_BUYER") return;
            transition({ status: "BUYER_REFUSED", decidedAt: Date.now(),
                refusalComment: "Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA." },
            "Votre client a refusé l'offre.");
        });
        buyerExpire.addEventListener("click", function () {
            if (record.status !== "AWAITING_BUYER") return;
            transition({ status: "EXPIRED", deadline: Date.now() - 1, expiredAt: Date.now() },
                "Votre client n'a pas signé à temps.");
        });
        buyerApprove.addEventListener("click", function () {
            if (record.status !== "PENDING_BUYER") return;
            transition({ status: "SUBMITTED", buyerApprovedAt: Date.now() },
                "Votre client a approuvé l'offre. L'agent du bien la reçoit.");
        });
        ownerApprove.addEventListener("click", function () {
            if (record.status !== "PENDING_OWNER") return;
            var now = Date.now();
            record.ownerApprovedAt = now;
            record.answeredAt = now;
            record.answeredBy = "OWNER";
            record.status = "ACCEPTED";
            saveOfferRecord(record);
            closeDealOnOffer(record);
            renderState();
            showFlash("Offre acceptée : le mandat est clôturé et l'annonce retirée du marché.");
        });
        endingOpen.addEventListener("click", function () {
            endingButtons.hidden = true;
            endingLead.hidden = true;
            endingOpen.setAttribute("aria-expanded", "true");
            endingForm.hidden = false;
            endingSubmit.focus();
        });
        $("[data-offer-ending-cancel]", endingForm).addEventListener("click", function () {
            endingForm.hidden = true;
            endingButtons.hidden = false;
            endingLead.hidden = false;
            endingOpen.setAttribute("aria-expanded", "false");
            endingOpen.focus();
        });
        endingForm.addEventListener("submit", function (event) {
            event.preventDefault();
            endingSubmit.setAttribute("aria-disabled", "true");
            if (record.status === "DRAFT") {
                var all = offerRecords();
                all[record.id] = { id: record.id, deleted: true };
                store.set(KEYS.offers, JSON.stringify(all));
                window.location.href = origin
                    ? "../" + originWithQuery(origin, "offer", "deleted")
                    : "../mandate.html?id=" + encodeURIComponent(record.searchMandateId) + "&offer=deleted#matches-title";
                return;
            }
            endingSubmit.textContent = "Retrait…";
            window.setTimeout(function () {
                record.withdrawnAt = Date.now();
                transition({ status: "WITHDRAWN" }, record.sentAt ? "Offre retirée."
                    : "Offre retirée. Le propriétaire n'aura pas à répondre.");
            }, 600);
        });

        var terms = $("[data-offer-terms]");
        terms.textContent = "";
        function term(label, value) {
            if (!value) return;
            var item = document.createElement("div");
            item.className = "review__item";
            var dt = document.createElement("dt");
            dt.className = "review__term";
            dt.textContent = label;
            var dd = document.createElement("dd");
            dd.className = "review__value" + (label === "Commentaire" ? " review__multiline" : "");
            dd.textContent = value;
            item.appendChild(dt);
            item.appendChild(dd);
            terms.appendChild(item);
        }
        term(sale ? "Prix" : "Loyer mensuel", offerAmount(record, false));
        if (!sale) {
            term("Avance", record.advanceRent ? record.advanceRent + " mois" : "Aucune");
            term("Caution", record.securityDeposit ? record.securityDeposit + " mois" : "Aucune");
            term("Durée du bail", record.leaseTerm ? record.leaseTerm + " mois" : "");
        } else if (record.depositAmount > 0) {
            term("Arrhes", formatAmount(record.depositAmount) + "\u00A0FCFA");
        }
        term("Commentaire", record.comment);

        var partiesList = $("[data-offer-parties-list]");
        if (partiesList) {
            var partyRows = [{ role: sale ? "Vendeur" : "Propriétaire", name: sale ? "M. Etoundi" : "Mme Ngo Bassong" }];
            if (!(reader.b || reader.both) || reader.admin) {
                partyRows.push({ role: sale ? "Agent du vendeur" : "Agent du propriétaire",
                    name: "Marlyse Tchana", whatsapp: "https://wa.me/237677123456" });
            }
            partyRows.push({ role: sale ? "Acheteur" : "Locataire", name: record.buyerName });
            if (!reader.a || reader.admin) {
                partyRows.push({ role: "Agent de l'acheteur", name: "Clarisse Mbarga",
                    whatsapp: "https://wa.me/237677123458" });
            }
            offerPartiesList(partiesList, partyRows);
        }

        var documents = $("[data-offer-documents]");
        var documentsEmpty = $("[data-offer-documents-empty]");
        documents.textContent = "";
        (record.documents || []).forEach(function (doc) {
            var li = document.createElement("li");
            var type = document.createElement("span");
            type.className = "offer-documents__type";
            type.textContent = OFFER_DOCUMENT_TYPES[doc.type] || OFFER_DOCUMENT_TYPES.OTHER;
            li.appendChild(type);
            if (doc.title && doc.title !== type.textContent) {
                var title = document.createElement("span");
                title.className = "offer-documents__title";
                title.textContent = doc.title;
                li.appendChild(title);
            }
            documents.appendChild(li);
        });
        documents.hidden = !(record.documents || []).length;
        documentsEmpty.hidden = !!(record.documents || []).length;

        var listingSection = $("#offer-listing-title").closest("section");
        var listingUnavailable = $("[data-offer-listing-unavailable]", listingSection);
        var listingContent = $("[data-offer-listing-content]", listingSection);
        if (params.get("listing") === "unavailable") {
            listingUnavailable.hidden = false;
            listingContent.hidden = true;
        } else {
            listingUnavailable.hidden = true;
            listingContent.hidden = false;
        }

        var tagEl = $("[data-offer-tag]");
        function renderState() {
            if (record.status === "SUBMITTED") record.status = "WITH_AGENT";
            if (!overrideRaw) reader = offerReader(record, null);
            listingOnly = reader.b && !reader.a;
            var liveTag = pageTag();
            tagEl.textContent = liveTag[0];
            tagEl.className = "status-tag status-tag--" + liveTag[1];
            if (listingOnly) renderListingState();
            else renderBuyerState();
            renderListingSide();
            renderDates(listingOnly);
            syncEnding();
            syncClose();
            syncPrototype();
        }
        document.title = "Offre n° " + record.id + " — Ndopify Partner Central";
        $("[data-offer-number]").textContent = record.id;
        $("[data-offer-meta]").textContent = offerPropertyLine(record) +
            (listingOnly && record.buyerName ? " · acheteur : " + record.buyerName : "");
        $("[data-offer-deal-tag]").textContent = sale ? "Vente" : "Location";
        renderState();
        updateSansSuiteCounter();
        if (sansSuiteError === "reason") {
            sansSuiteComment.value = "Le client attend encore la réponse de sa banque.";
            updateSansSuiteCounter();
            showSansSuiteErrors(sansSuiteErrors());
        } else if (sansSuiteError === "comment") {
            sansSuiteComment.value = SANS_SUITE_LONG_COMMENT;
            $('input[name="reason"][value="FINANCING_DECLINED"]', sansSuiteSection).checked = true;
            updateSansSuiteCounter();
            showSansSuiteErrors(sansSuiteErrors());
        }
        if (params.get("withdraw") === "1" && !ending.hidden && record.status !== "DRAFT") {
            endingButtons.hidden = true;
            endingLead.hidden = true;
            endingOpen.setAttribute("aria-expanded", "true");
            endingForm.hidden = false;
        }
    }

    /* ---------- Boot ---------- */
    var pages = {
        login: initLogin,
        "kyc-wizard": initKycWizard,
        "agent-home": initAgentHome,
        mandate: initMandate,
        "mandate-edit": initMandateEdit,
        "mandate-close": initMandateClose,
        "mandate-contract": initMandateContract,
        "mandate-co-brokerage": initMandateCoBrokerage,
        "mandate-visit": initMandateVisit,
        "mandate-visit-fee": initMandateVisitFee,
        "customer-edit": initCustomerEdit,
        "offer-show": initOfferPage,
        "offer-received": initReceivedOffer,
        "offer-new": initOfferNew,
        listing: initListing,
        "listing-section": initListingSection
    };

    document.addEventListener("DOMContentLoaded", function () {
        initUserMenu();
        var init = pages[document.body.getAttribute("data-page")];
        if (init) init();
    });
})();
