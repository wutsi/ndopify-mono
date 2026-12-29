(function () {
    "use strict";

    var params = new URLSearchParams(window.location.search);

    function $(selector, root) {
        return (root || document).querySelector(selector);
    }

    function $all(selector, root) {
        return Array.prototype.slice.call((root || document).querySelectorAll(selector));
    }

    function setTag(el, text, tone) {
        if (!el) return;
        el.textContent = text || "";
        el.className = "status-tag" + (tone ? " status-tag--" + tone : "");
    }

    var STATES = {
        draft: {
            label: "Brouillon", tone: "info",
            owner: ["Non envoyé", ""], renter: ["Non envoyé", ""],
            unsigned: true
        },
        awaiting: {
            label: "En attente de signature", tone: "info",
            owner: ["En attente de signature", "info"], renter: ["En attente de signature", "info"],
            unsigned: true
        },
        "awaiting-one": {
            label: "En attente de signature", tone: "info",
            owner: ["Signé le 27 décembre 2026", "success"], renter: ["En attente de signature", "info"],
            unsigned: true, renewal: true
        },
        signed: {
            label: "Signé", tone: "success",
            owner: ["Signé le 22 décembre 2026", "success"], renter: ["Signé le 24 décembre 2026", "success"],
            signed: true, renewal: true
        },
        cancelled: {
            label: "Annulé", tone: "",
            owner: ["Non signé", ""], renter: ["Non signé", ""]
        },
        expired: {
            label: "Expiré", tone: "",
            owner: ["Non signé", ""], renter: ["Non signé", ""]
        }
    };

    function stateOf(value) {
        return STATES[value] ? value : null;
    }

    function initLeaseAgreement() {
        var link = $("[data-lease-agreement]");
        if (!link) return;
        var requested = params.get("state");
        if (!stateOf(requested)) requested = "draft";
        var info = STATES[requested];

        setTag($("[data-lease-tag]"), info.label, info.tone);
        setTag($("[data-lease-owner-tag]"), info.owner[0], info.owner[1]);
        setTag($("[data-lease-renter-tag]"), info.renter[0], info.renter[1]);
        var toolbarEdit = $(".page-toolbar [data-lease-edit]");
        if (toolbarEdit) toolbarEdit.hidden = !(requested === "draft" || requested === "awaiting");

        $all("[data-agreement-panel]").forEach(function (panel) {
            panel.hidden = panel.getAttribute("data-agreement-panel") !== requested;
        });
        $all("[data-lease-signed]").forEach(function (el) {
            el.hidden = !info.signed;
        });
        var renewal = $("[data-lease-renewal]");
        if (renewal) setTag(renewal, info.renewal ? "Activé" : "Désactivé", info.renewal ? "success" : "");

        $all("[data-lease-cancel]").forEach(function (el) {
            el.hidden = !info.unsigned;
        });
        var cancelOpen = params.get("cancel") === "1" && !!info.unsigned;
        var cancelLink = $("[data-lease-cancel-link]");
        var cancelForm = $("[data-lease-cancel-form]");
        if (cancelLink) {
            cancelLink.hidden = cancelOpen;
            cancelLink.href = "lease-agreement.html?state=" + encodeURIComponent(requested) + "&cancel=1#cancel-title";
        }
        var cancelBox = $("[data-lease-cancel-box]");
        if (cancelBox) cancelBox.hidden = cancelOpen;
        if (cancelForm) cancelForm.hidden = !cancelOpen;
        var cancelBack = $("[data-lease-cancel-back]");
        if (cancelBack) {
            cancelBack.href = "lease-agreement.html?state=" + encodeURIComponent(requested);
        }

        var back = $("[data-back-link]");
        if (back) {
            back.href = "../mandate.html?id=203&offers=under-offer&lease=" + encodeURIComponent(requested);
        }

        var flash = params.get("flash");
        $all("[data-lease-flash]").forEach(function (el) {
            el.hidden = el.getAttribute("data-lease-flash") !== flash;
        });
    }

    function initMandateLease() {
        var section = $("[data-lease-section]");
        if (!section) return;
        var mandate = $("[data-mandate]");
        if (!mandate || mandate.hidden) {
            section.hidden = true;
            return;
        }
        var dealTag = $("[data-deal-tag]");
        var role = $("[data-contact-role]");
        var status = $("[data-status-tag]");
        var rentalListing = !!dealTag && dealTag.textContent.trim() === "Location" &&
            !!role && role.textContent.trim() === "Bailleur";
        var underOffer = !!status && status.textContent.trim() === "Sous offre";
        if (!rentalListing || !underOffer) {
            section.hidden = true;
            return;
        }
        var state = stateOf(params.get("lease"));
        section.hidden = false;
        var id = params.get("id") || "203";
        var create = $("[data-lease-create]", section);
        var open = $("[data-lease-open]", section);
        var tag = $("[data-lease-tag]", section);

        if (!state) {
            if (tag) tag.hidden = true;
            $("[data-lease-empty]", section).hidden = false;
            $("[data-lease-details]", section).hidden = true;
            if (create) {
                create.hidden = false;
                create.href = "mandate/lease-agreement-form.html?id=" + encodeURIComponent(id);
            }
            if (open) open.hidden = true;
            return;
        }

        var info = STATES[state];
        if (tag) {
            tag.hidden = false;
            setTag(tag, info.label, info.tone);
        }
        setTag($("[data-lease-owner-tag]", section), info.owner[0], info.owner[1]);
        setTag($("[data-lease-renter-tag]", section), info.renter[0], info.renter[1]);
        $("[data-lease-empty]", section).hidden = true;
        $("[data-lease-details]", section).hidden = false;
        $all("[data-lease-signed-only]", section).forEach(function (el) {
            el.hidden = !info.signed;
        });
        var canCreate = state === "expired";
        if (create) {
            create.hidden = !canCreate;
            create.href = "mandate/lease-agreement-form.html?id=" + encodeURIComponent(id);
        }
        if (open) {
            open.hidden = false;
            open.href = "mandate/lease-agreement.html?state=" + encodeURIComponent(state);
        }
    }

    function initLeaseForm() {
        var form = $("[data-lease-form]");
        if (!form) return;
        var requested = params.get("state") || "create";
        var view = $("[data-lease-form-view]");
        var denied = $("[data-lease-denied]");
        var busy = $("[data-lease-busy]");
        var title = $("[data-lease-form-title]");
        var back = $("[data-lease-form-back]");

        if (requested === "denied") {
            view.hidden = true;
            if (denied) denied.hidden = false;
            if (busy) busy.hidden = true;
            if (title) title.textContent = "Contrat de bail";
            if (back) {
                back.href = "../index.html#mandates-title";
                back.textContent = "← Accueil";
            }
            document.title = "Contrat de bail — Ndopify Partner Central";
            return;
        }
        if (denied) denied.hidden = true;
        if (requested === "saving") {
            view.hidden = true;
            if (busy) busy.hidden = false;
            if (title) title.textContent = "Créer le contrat de bail";
            if (back) {
                back.href = "../mandate.html?id=203&offers=under-offer&lease=empty";
                back.textContent = "← Mandat";
            }
            document.title = "Créer le contrat de bail — Ndopify Partner Central";
            return;
        }
        view.hidden = false;
        if (busy) busy.hidden = true;

        var edit = requested === "edit" || requested === "edit-awaiting" || requested === "invalid";
        var awaiting = requested === "edit-awaiting";
        if (edit) {
            if (title) title.textContent = "Modifier le contrat de bail";
            if (back) {
                back.href = awaiting
                    ? "lease-agreement.html?state=awaiting"
                    : "lease-agreement.html?state=draft";
                back.textContent = "← Contrat de bail";
            }
            document.title = "Modifier le contrat de bail — Ndopify Partner Central";
        } else {
            if (title) title.textContent = "Créer le contrat de bail";
            if (back) {
                back.href = "../mandate.html?id=203&offers=under-offer&lease=empty";
                back.textContent = "← Mandat";
            }
            document.title = "Créer le contrat de bail — Ndopify Partner Central";
        }

        var sample = {
            start: "2027-01-01",
            ownerType: "national_id",
            ownerNumber: "FICTIF-000001",
            renterType: "passport",
            renterNumber: "FICTIF-000002",
            permittedUse: "Habitation principale",
            restrictions: "Aucun commerce ni activité professionnelle dans le bien.",
            taxesBearer: "renter",
            upkeepBearer: "renter",
            structureBearer: "owner",
            alterationsBearer: "renter",
            utilitiesBearer: "renter",
            conditions: "Le locataire pourra installer un climatiseur dans le séjour, à ses frais."
        };

        function field(name) {
            return form.elements[name];
        }

        function setField(name, value) {
            if (field(name)) field(name).value = value;
        }

        function fill() {
            setField("leaseStartDate", sample.start);
            setField("ownerIdType", sample.ownerType);
            setField("ownerIdNumber", sample.ownerNumber);
            setField("renterIdType", sample.renterType);
            setField("renterIdNumber", sample.renterNumber);
            setField("permittedUse", sample.permittedUse);
            setField("restrictions", sample.restrictions);
            setField("taxesBearer", sample.taxesBearer);
            setField("upkeepBearer", sample.upkeepBearer);
            setField("structureBearer", sample.structureBearer);
            setField("alterationsBearer", sample.alterationsBearer);
            setField("utilitiesBearer", sample.utilitiesBearer);
            setField("specialConditions", sample.conditions);
        }

        function clearErrors() {
            $all("[data-field-error]", form).forEach(function (error) {
                error.hidden = true;
                var target = document.getElementById(error.id.replace(/-error$/, ""));
                if (target) target.removeAttribute("aria-invalid");
            });
        }

        function showErrors(messages) {
            Object.keys(messages).forEach(function (name) {
                var input = field(name);
                var error = document.getElementById(name + "-error");
                if (input) input.setAttribute("aria-invalid", "true");
                if (error) {
                    var text = $("[data-error-text]", error);
                    if (text) text.textContent = messages[name];
                    error.hidden = false;
                }
            });
        }

        var REQUIRED_ERRORS = {
            leaseStartDate: "Indiquez la date de début du bail.",
            ownerIdType: "Choisissez le type de justificatif d'identité.",
            ownerIdNumber: "Saisissez le numéro du justificatif.",
            renterIdType: "Choisissez le type de justificatif d'identité.",
            renterIdNumber: "Saisissez le numéro du justificatif."
        };
        var INVALID_ERRORS = {
            ownerIdNumber: "Saisissez un numéro valide (lettres, chiffres et tirets).",
            renterIdNumber: "Saisissez un numéro valide (lettres, chiffres et tirets)."
        };

        function missingErrors() {
            var errors = {};
            ["leaseStartDate", "ownerIdType", "ownerIdNumber", "renterIdType", "renterIdNumber"]
                .forEach(function (name) {
                    var input = field(name);
                    if (!input || !input.value || !input.value.trim()) {
                        errors[name] = REQUIRED_ERRORS[name];
                    }
                });
            return errors;
        }

        if (requested === "errors") {
            setField("ownerIdType", sample.ownerType);
            setField("ownerIdNumber", sample.ownerNumber);
            setField("leaseStartDate", "");
            setField("renterIdType", "");
            setField("renterIdNumber", "");
            setField("permittedUse", "");
            setField("restrictions", "");
            setField("specialConditions", "");
            clearErrors();
            showErrors(missingErrors());
        } else if (requested === "invalid") {
            fill();
            setField("ownerIdNumber", "FICTIF 000001 !");
            setField("renterIdNumber", "FICTIF-000002 !");
            clearErrors();
            showErrors(INVALID_ERRORS);
        } else if (edit || awaiting) {
            fill();
            clearErrors();
        } else {
            clearErrors();
        }

        var cancelLink = $("[data-lease-form-cancel]", form);
        if (cancelLink) {
            if (requested === "edit" || requested === "invalid") {
                cancelLink.href = "lease-agreement.html?state=draft";
            } else if (awaiting) {
                cancelLink.href = "lease-agreement.html?state=awaiting";
            } else {
                cancelLink.href = "../mandate.html?id=203&offers=under-offer&lease=empty";
            }
        }

        function validNumber(value) {
            return /^[A-Za-z0-9-]+$/.test((value || "").trim());
        }

        function validateFormats() {
            var errors = {};
            ["ownerIdNumber", "renterIdNumber"].forEach(function (name) {
                var input = field(name);
                if (input && input.value.trim() && !validNumber(input.value)) {
                    errors[name] = INVALID_ERRORS[name];
                }
            });
            clearErrors();
            var names = Object.keys(errors);
            if (!names.length) return true;
            showErrors(errors);
            if (field(names[0])) field(names[0]).focus();
            return false;
        }

        form.addEventListener("submit", function (event) {
            event.preventDefault();
            if (!validateFormats()) return;
            if (edit) {
                window.location.href = awaiting
                    ? "lease-agreement.html?state=awaiting&flash=updated"
                    : "lease-agreement.html?state=draft&flash=updated";
            } else {
                window.location.href = "lease-agreement.html?state=draft&flash=saved";
            }
        });
    }

    document.addEventListener("DOMContentLoaded", function () {
        initMandateLease();
        initLeaseAgreement();
        initLeaseForm();
    });
})();
