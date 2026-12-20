/*
 * kyc.html enhancements. Every step works without this file: the form posts its photo to /kyc/{step}.
 * - photos are checked (type, 5 MB) and shrunk in the browser before they're posted, so a 12 MP phone photo
 *   doesn't hit the upload limit, and the preview shows the chosen photo at once;
 * - the profile photo is centre-cropped to a 400 px square first; the KYC photos keep their shape, capped at 2000 px;
 * - the selfie step uses the front camera in the page (getUserMedia) when it can, under an oval guide; otherwise
 *   the <input type="file" capture="user"> that the page already shows is kept;
 * - "Suivant" stays inactive until the step has its photo: one chosen here, or one the case already has;
 * - with direct-upload.js on the page, "Suivant" sends the photo straight to the storage (<action>/presign, PUT,
 *   <action>/attach), then posts the step without it; on any failure the photo is posted with the form, as without JS.
 * The profile photo page (templates/profile/photo.html) is enhanced the same way, as a one-step upload, and also
 * sends the photo straight to the storage when it can (direct-upload.js), falling back to the form post.
 * Ported from the prototype (46133897c^:docs/prototype/partner-central/assets/js/partner-central.js: kycUpload, kycCamera).
 */
(function () {
    "use strict";

    var ACCEPTED_TYPES = ["image/jpeg", "image/png", "image/webp"];
    var MAX_FILE_BYTES = 5 * 1024 * 1024;
    // Long enough for the ID card text to stay readable by the verification.
    var MAX_SIDE = 2000;
    // px, square: the profile photo is shown round at 192 px at most; 400 is 2x that, and the usual profile size.
    var PROFILE_SIDE = 400;
    var SELFIE_MAX_HEIGHT = 1000;

    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function setError(step, message) {
        var input = $(".upload__input", step);
        var error = $(".field__error", step);
        if (!error) return;
        $("[data-error-text]", error).textContent = message;
        error.hidden = !message;
        if (message) input.setAttribute("aria-invalid", "true");
        else input.removeAttribute("aria-invalid");
    }

    // Source doc: a step's button stays inactive until its required field is filled. aria-disabled (not the
    // disabled attribute) keeps it in the tab order, so its aria-describedby hint can still be reached.
    function setActive(button, active) {
        if (active) button.removeAttribute("aria-disabled");
        else button.setAttribute("aria-disabled", "true");
    }

    /* Keeps the upload step's [data-next] in sync with its photo. Returns the refresh, for the photo handlers. */
    function initNext(step) {
        var next = $("[data-next]", step);
        var input = $(".upload__input", step);
        if (!next || !input) return function () {};
        // The server only renders a preview <img> for a photo the case already has.
        var saved = !!$("[data-preview] img", step);

        // Inactive while a chosen photo is being shrunk: the input still holds the original, not yet checked.
        function refresh() {
            var shrinking = input.hasAttribute("data-shrinking");
            // Also inactive while the direct upload runs (data-busy): another photo must not re-enable the button.
            var busy = input.form.hasAttribute("data-busy");
            // data-saved: the direct upload has put the photo in the case (the input was then cleared).
            var inCase = saved || input.form.hasAttribute("data-saved");
            setActive(next, !shrinking && !busy && (inCase || !!(input.files && input.files.length)));
        }

        input.form.addEventListener("submit", function (event) {
            if (next.getAttribute("aria-disabled") === "true") event.preventDefault();
        });
        refresh();
        return refresh;
    }

    function showPreview(step, blob) {
        var preview = $("[data-preview]", step);
        var img = $("img", preview);
        if (!img) {
            img = document.createElement("img");
            img.className = "upload__image";
            img.alt = preview.getAttribute("data-alt");
            preview.insertBefore(img, preview.firstChild);
        }
        img.hidden = false;
        img.src = URL.createObjectURL(blob);
        $("[data-placeholder]", step).hidden = true;
        var label = $("[data-upload-label]", step);
        if (label) label.textContent = "Changer la photo";
        var status = $("[data-upload-status]", step);
        if (status) {
            status.textContent = preview.getAttribute("data-added") ||
                preview.getAttribute("data-alt").replace("Aperçu", "Photo") + " ajoutée.";
        }
    }

    // Puts a photo in the step's file input, so the normal form post sends it. False when the browser can't.
    function useFile(step, file) {
        try {
            var transfer = new DataTransfer();
            transfer.items.add(file);
            $(".upload__input", step).files = transfer.files;
            return true;
        } catch (e) {
            return false;
        }
    }

    // Shrinks a photo in the browser, as a JPEG at 0.85. A profile photo (square) is centre-cropped to a square of at
    // most PROFILE_SIDE, on a white canvas so a transparent PNG doesn't turn black; a KYC photo keeps its shape, capped
    // at MAX_SIDE.
    function shrink(file, square, callback) {
        var url;
        var img = new Image();
        img.onload = function () {
            try {
                URL.revokeObjectURL(url);
                var canvas = document.createElement("canvas");
                var context = canvas.getContext("2d");
                if (square) {
                    var side = Math.min(img.width, img.height);
                    var size = Math.min(side, PROFILE_SIDE);
                    canvas.width = size;
                    canvas.height = size;
                    context.fillStyle = "#ffffff";
                    context.fillRect(0, 0, size, size);
                    context.drawImage(img, (img.width - side) / 2, (img.height - side) / 2, side, side,
                        0, 0, size, size);
                } else {
                    var scale = Math.min(1, MAX_SIDE / Math.max(img.width, img.height));
                    canvas.width = Math.round(img.width * scale);
                    canvas.height = Math.round(img.height * scale);
                    context.drawImage(img, 0, 0, canvas.width, canvas.height);
                }
                canvas.toBlob(function (blob) {
                    callback(blob ? new File([blob], "photo.jpg", { type: "image/jpeg" }) : null);
                }, "image/jpeg", 0.85);
            } catch (e) {
                callback(null); // e.g. out of memory: the original photo is posted
            }
        };
        img.onerror = function () {
            URL.revokeObjectURL(url);
            callback(null);
        };
        try {
            url = URL.createObjectURL(file);
            img.src = url;
        } catch (e) {
            callback(null);
        }
    }

    function initUpload(step, refresh, square) {
        var input = $(".upload__input", step);
        if (!input) return;
        var latest = 0; // the change whose photo the input must hold: an older shrink that ends later is dropped
        input.addEventListener("change", function () {
            var change = ++latest;
            input.removeAttribute("data-shrinking");
            refresh();
            var file = input.files && input.files[0];
            if (!file) return;
            if (ACCEPTED_TYPES.indexOf(file.type) === -1) {
                setError(step, "Format non accepté. Utilisez une photo JPG, PNG ou WEBP.");
                input.value = "";
                refresh();
                return;
            }
            setError(step, "");
            input.setAttribute("data-shrinking", "");
            refresh();
            shrink(file, square, function (small) {
                if (change !== latest) return;
                input.removeAttribute("data-shrinking");
                // Can't shrink (or can't swap the file): post the original and let the server check it.
                var chosen = small && useFile(step, small) ? small : file;
                if (chosen.size > MAX_FILE_BYTES) {
                    var size = (chosen.size / (1024 * 1024)).toFixed(1).replace(".", ",");
                    setError(step, "Cette photo pèse " + size + " Mo. La taille maximale est de 5 Mo.");
                    input.value = "";
                    refresh();
                    return;
                }
                showPreview(step, chosen);
                refresh();
            });
        });
    }

    function cameraProblem(error) {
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

    function initCamera(step, refresh) {
        var video = $("[data-camera-video]", step);
        if (!video) return;
        var guide = $("[data-camera-guide]", step);
        var start = $("[data-camera-start]", step);
        var shoot = $("[data-camera-shoot]", step);
        var fallback = $("[data-camera-fallback]", step);
        var problem = $("[data-camera-problem]", step);
        var preview = $("[data-preview]", step);
        var stream = null;

        var supported = window.isSecureContext && navigator.mediaDevices && navigator.mediaDevices.getUserMedia &&
            typeof DataTransfer === "function";
        if (!supported) return; // keep the file input the page already shows

        // The in-page camera replaces the file input; the input stays in the form to carry the photo.
        fallback.hidden = true;
        start.hidden = false;
        if ($("img", preview)) start.textContent = "Reprendre la photo";

        function setLive(on) {
            var photo = $("img", preview);
            video.hidden = !on;
            guide.hidden = !on;
            shoot.hidden = !on;
            start.hidden = on;
            if (photo) photo.hidden = on;
            $("[data-placeholder]", step).hidden = on || !!photo;
        }

        function stop() {
            if (stream) stream.getTracks().forEach(function (track) { track.stop(); });
            stream = null;
            video.srcObject = null;
            setLive(false);
        }

        function useFallback(message) {
            stop();
            start.hidden = true;
            fallback.hidden = false;
            $("[data-camera-problem-text]", problem).textContent = message;
            problem.hidden = false;
        }

        start.addEventListener("click", function () {
            problem.hidden = true;
            start.disabled = true;
            navigator.mediaDevices
                .getUserMedia({ video: { facingMode: "user", width: { ideal: 1280 }, height: { ideal: 960 } }, audio: false })
                .then(function (opened) {
                    start.disabled = false;
                    stream = opened;
                    video.srcObject = opened;
                    setLive(true);
                    video.play().catch(function () { /* autoplay attribute covers it */ });
                    shoot.focus();
                })
                .catch(function (error) {
                    start.disabled = false;
                    useFallback(cameraProblem(error));
                });
        });

        shoot.addEventListener("click", function () {
            var vw = video.videoWidth;
            var vh = video.videoHeight;
            if (!vw || !vh) return;
            // Crop the centre of the frame to the 3:4 portrait of the preview; drawn as the camera sees it (not mirrored).
            var sw = Math.min(vw, vh * 3 / 4);
            var sh = sw * 4 / 3;
            var scale = Math.min(1, SELFIE_MAX_HEIGHT / sh);
            var canvas = document.createElement("canvas");
            canvas.width = Math.round(sw * scale);
            canvas.height = Math.round(sh * scale);
            canvas.getContext("2d").drawImage(video, (vw - sw) / 2, (vh - sh) / 2, sw, sh, 0, 0, canvas.width, canvas.height);
            stop();
            canvas.toBlob(function (blob) {
                var file = blob && new File([blob], "selfie.jpg", { type: "image/jpeg" });
                if (!file || !useFile(step, file)) {
                    useFallback("La photo n'a pas pu être prise. Prenez votre selfie avec l'appareil photo de votre téléphone.");
                    return;
                }
                showPreview(step, file);
                refresh();
                start.textContent = "Reprendre la photo";
                $("[data-next]", step).focus();
            }, "image/jpeg", 0.85);
        });

        // Never leave the camera on when the agent leaves the page.
        window.addEventListener("pagehide", stop);
    }

    /*
     * "Suivant" on an upload step: the photo goes straight to the storage, then the form posts without it, so the
     * server moves on as usual (the case already has the photo). Local storage, a failed PUT or attach: the form
     * posts the photo, the multipart upload.
     */
    function initKycDirectUpload(form, refresh) {
        var input = $(".upload__input", form);
        if (!input) return;
        var next = $("[data-next]", form);
        var camera = $("[data-camera-start]", form);
        var shoot = $("[data-camera-shoot]", form);
        var sending = false;

        // While it runs, "Suivant" says so and stays inactive (data-busy: initNext's refresh keeps it so), and the photo
        // can't be changed (input and camera disabled): the photo on its way is the step's.
        function setBusy(on) {
            sending = on;
            input.disabled = on;
            if (camera) camera.disabled = on;
            if (shoot) shoot.disabled = on;
            if (on) {
                form.setAttribute("data-busy", "");
                if (next) {
                    next.setAttribute("data-label", next.textContent);
                    next.textContent = "Envoi en cours…";
                }
            } else {
                form.removeAttribute("data-busy");
                if (next && next.hasAttribute("data-label")) {
                    next.textContent = next.getAttribute("data-label");
                    next.removeAttribute("data-label");
                }
                var status = $("[data-upload-status]", form);
                if (status) status.textContent = "";
            }
            refresh();
        }

        form.addEventListener("submit", function (event) {
            // initNext already refused the post ("Suivant" without a photo).
            if (event.defaultPrevented) return;
            var file = input.files && input.files[0];
            if (!file || !window.NdDirectUpload) return;

            event.preventDefault();
            if (sending) return; // a second click while the photo is on its way
            setBusy(true);
            var status = $("[data-upload-status]", form);
            if (status) status.textContent = "Envoi de la photo en cours…";
            window.NdDirectUpload.upload(form.getAttribute("action"), file, { attachTimeout: true })
                .catch(function () {
                    return false;
                })
                .then(function (uploaded) {
                    // Re-enabled, or the fallback would post no photo (a disabled input isn't sent)
                    input.disabled = false;
                    if (uploaded) {
                        form.setAttribute("data-saved", "");
                        input.value = "";
                    }
                    // Native submit: the submit listeners don't run again.
                    form.submit();
                });
        });
        // Back from the next page restores this one from the cache: "Suivant" must work again, if it has a photo.
        // Only when its photo was on its way: otherwise the step's status ("Photo … ajoutée.") stays as it was.
        window.addEventListener("pageshow", function (event) {
            if (event.persisted && sending) setBusy(false);
        });
    }

    function initSubmit(form) {
        var submit = $("[data-submit]", form);
        if (!submit) return;
        form.addEventListener("submit", function () {
            // One submission: a second click would hit an already-submitted case.
            submit.disabled = true;
            submit.textContent = "Envoi en cours…";
            var sending = $("[data-sending]", form);
            if (sending) sending.textContent = "Envoi de votre dossier en cours.";
        });
    }

    // The profile photo page uploads straight to the storage when it can (direct-upload.js): "Enregistrer" still
    // starts it, so the agent can change their mind before. Local storage or any failure posts the form as usual,
    // the file still in its input; without a new photo, the form post keeps the current one.
    function initDirectUpload(form, refresh) {
        if (!window.NdDirectUpload) return;
        var action = form.getAttribute("action");
        var button = $('[type="submit"]', form);
        var label = button && button.textContent;
        var busy = false;

        // While it runs, nothing else shows progress (no page load): the button says so, and stays inactive.
        function setBusy(on) {
            busy = on;
            if (on) form.setAttribute("data-busy", "");
            else form.removeAttribute("data-busy");
            if (!button) return;
            button.textContent = on ? "Envoi en cours…" : label;
            if (on) button.setAttribute("aria-disabled", "true");
            else refresh(); // inactive again only without a photo (initNext)
        }

        form.addEventListener("submit", function (event) {
            if (event.defaultPrevented) return;
            var input = $(".upload__input", form);
            var file = input && input.files && input.files[0];
            if (!file) return;
            event.preventDefault();
            // One upload: a second click while it runs would upload the photo twice.
            if (busy) return;
            setBusy(true);
            window.NdDirectUpload.upload(action, file, { attachTimeout: true }).then(function (uploaded) {
                if (uploaded) {
                    location.assign(action + "/saved");
                } else {
                    // Still busy: the form post leaves the page, and a second click would post it twice.
                    form.submit();
                }
            });
        });
        // Back from the Espace agent restores this page from the cache: "Enregistrer" must work again.
        window.addEventListener("pageshow", function (event) {
            if (event.persisted) setBusy(false);
        });
    }

    // The rejected case's "Soumettre de nouveaux documents": once, a second press would open a second case.
    function initRestart(form) {
        var button = $('[type="submit"]', form);
        if (!button) return;
        form.addEventListener("submit", function (event) {
            if (button.getAttribute("aria-disabled") === "true") {
                event.preventDefault();
                return;
            }
            button.setAttribute("aria-disabled", "true");
            button.setAttribute("data-label", button.textContent);
            button.textContent = "Un instant…";
        });
        // Back from the next page restores this one from the cache: the button must work again.
        window.addEventListener("pageshow", function (event) {
            if (!event.persisted || !button.hasAttribute("data-label")) return;
            button.removeAttribute("aria-disabled");
            button.textContent = button.getAttribute("data-label");
        });
    }

    document.addEventListener("DOMContentLoaded", function () {
        var page = document.body.getAttribute("data-page");
        if (page !== "kyc" && page !== "profile-photo") return;
        var restart = $("[data-restart-form]");
        if (restart) initRestart(restart);
        var form = $("[data-kyc-form]");
        if (!form) return;
        var step = $("[data-step]", form);
        var refresh = initNext(step);
        // Only the profile photo is cropped to a square; the KYC steps keep their shape.
        initUpload(step, refresh, page === "profile-photo");
        initCamera(step, refresh);
        // After initNext: its submit listener runs first, and may refuse the post.
        if (page === "kyc") initKycDirectUpload(form, refresh);
        initSubmit(form);
        // The profile photo's own flow: it goes to "<action>/saved" once attached.
        if (page === "profile-photo") initDirectUpload(form, refresh);
    });
})();
