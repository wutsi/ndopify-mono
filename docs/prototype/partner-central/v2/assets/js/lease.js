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

    // #934: the folded prototype ships only the empty and draft states of the approved PRD-008 prototype; sending,
    // awaiting, signed, cancelled and expired belong to #935/#936.
    var DRAFT = { label: "Brouillon", tone: "info", unsent: "Non envoyé" };

    function initLeaseAgreement() {
        var link = $("[data-lease-agreement]");
        if (!link) return;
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
        var draft = params.get("lease") === "draft";
        section.hidden = false;
        var id = params.get("id") || "203";
        var create = $("[data-lease-create]", section);
        var open = $("[data-lease-open]", section);
        var tag = $("[data-lease-tag]", section);
        var empty = $("[data-lease-empty]", section);
        var details = $("[data-lease-details]", section);
        if (!draft) {
            if (tag) tag.hidden = true;
            empty.hidden = false;
            details.hidden = true;
            if (create) {
                create.hidden = false;
                create.href = "mandate/lease-agreement-form.html?id=" + encodeURIComponent(id);
            }
            if (open) open.hidden = true;
            return;
        }
        if (tag) {
            tag.hidden = false;
            setTag(tag, DRAFT.label, DRAFT.tone);
        }
        setTag($("[data-lease-owner-tag]", section), DRAFT.unsent, "");
        setTag($("[data-lease-renter-tag]", section), DRAFT.unsent, "");
        empty.hidden = true;
        details.hidden = false;
        if (create) create.hidden = true;
        if (open) {
            open.hidden = false;
            open.href = "mandate/lease-agreement.html?state=draft";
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

        var edit = requested === "edit" || requested === "invalid";
        if (edit) {
            if (title) title.textContent = "Modifier le contrat de bail";
            if (back) {
                back.href = "lease-agreement.html?state=draft";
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

        var INVALID_ERRORS = {
            ownerIdNumber: "Saisissez un numéro valide (lettres, chiffres et tirets).",
            renterIdNumber: "Saisissez un numéro valide (lettres, chiffres et tirets)."
        };

        if (requested === "invalid") {
            fill();
            setField("ownerIdNumber", "FICTIF 000001 !");
            setField("renterIdNumber", "FICTIF-000002 !");
            clearErrors();
            showErrors(INVALID_ERRORS);
        } else if (edit) {
            fill();
            clearErrors();
        } else {
            clearErrors();
        }

        var cancelLink = $("[data-lease-form-cancel]", form);
        if (cancelLink) {
            cancelLink.href = edit
                ? "lease-agreement.html?state=draft"
                : "../mandate.html?id=203&offers=under-offer&lease=empty";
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
                window.location.href = "lease-agreement.html?state=draft&flash=updated";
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
