/*
 * Runs the built page scripts (target/classes/public/assets/dist/app.min.js) on pages the Thymeleaf template tests
 * rendered (target/script-fixtures/, see ScriptFixtures.kt), in jsdom: a script that throws while a step loads — as
 * offer-property.js did on every step but the first (#304) — or stops showing the questions of the chosen type fails
 * the build. The CDN libraries (slim-select, intl-tel-input) aren't loaded: the scripts must cope without them, as
 * they do when the CDN is down.
 *
 * Run by Maven after the Kotlin tests (`mvn test`), or `npm test` once they have run.
 */
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync, existsSync } from "node:fs";
import { JSDOM, VirtualConsole } from "jsdom";

const BUNDLE = "target/classes/public/assets/dist/app.min.js";
const FIXTURES = "target/script-fixtures";

/*
 * Loads a fixture with the bundle in place of its <script> tags, and collects every error the scripts raise. Resolves
 * once the page has loaded: jsdom fires DOMContentLoaded, where the page scripts start, after the constructor returns.
 *
 * options.slim:  injects a fake window.SlimSelect (never the CDN library), returned as `slim` — the constructions.
 * options.meta:  "false" turns the slim-select <meta> of a fixture that renders it off, as a deployment would.
 * options.fetch: the /locations stub. It must be in place before DOMContentLoaded, where the pages fetch.
 * options.url:   the page's URL (its hash, ex: the edit page's #nationality-group), localhost:8081/ by default.
 */
async function load(name, options = {}) {
    const file = `${FIXTURES}/${name}.html`;
    assert.ok(existsSync(file), `${file} is missing: run the Kotlin template tests first (mvn test)`);
    const bundle = readFileSync(BUNDLE, "utf8");
    let html = readFileSync(file, "utf8").replace(/<script\b[^>]*\bsrc=[^>]*>\s*<\/script>/g, "");
    if (options.meta === "false") html = html.replace('content="true"', 'content="false"');
    html = html.replace("</body>", () => `<script>${bundle}</script></body>`);
    const errors = [];
    const virtualConsole = new VirtualConsole();
    virtualConsole.on("jsdomError", (error) => errors.push(error.message));
    let slim = null;
    const dom = new JSDOM(html, {
        url: options.url || "http://localhost:8081/",
        runScripts: "dangerously",
        virtualConsole,
        beforeParse(window) {
            // jsdom has no matchMedia, which every browser has (listing.js's viewer reads prefers-reduced-motion)
            window.matchMedia = (query) => ({
                matches: false, media: query, addEventListener() {}, removeEventListener() {}
            });
            // ... nor scrollIntoView (the edit page's #nationality-group scrolls to its group)
            if (!window.Element.prototype.scrollIntoView) window.Element.prototype.scrollIntoView = function () {};
            // ... nor DataTransfer, which the documents' add form uses to carry its chosen pages into the native input
            window.DataTransfer = function () {
                this.items = { add() {} };
                this.files = null;
            };
            if (options.slim) slim = fakeSlimSelect(window);
            if (options.fetch) window.fetch = options.fetch;
        }
    });
    if (dom.window.document.readyState !== "complete") {
        await new Promise((resolve) => dom.window.addEventListener("load", resolve));
    }
    return { window: dom.window, document: dom.window.document, errors, slim };
}

/*
 * The slim-select the CDN would load, enough for the pages: it records its constructions and answers what they read
 * from the library. A page that never constructs it took the native path.
 */
function fakeSlimSelect(window) {
    const built = [];
    window.SlimSelect = function (options) {
        built.push(options);
        const control = window.document.createElement("div");
        control.className = "ss-main input select";
        options.select.parentNode.appendChild(control);
        const instance = {
            render: { main: { main: control }, searchFocus() {} },
            settings: Object.assign({}, options.settings),
            data: [],
            enabled: true,
            setData(data) {
                instance.data = data;
            },
            enable() {
                instance.enabled = true;
            },
            disable() {
                instance.enabled = false;
            },
            getSelected() {
                return instance.data.filter((row) => row.selected).map((row) => row.value);
            },
            search() {}
        };
        return instance;
    };
    return built;
}

/*
 * GET /locations as the pages fetch it, per type, sliced by offset/limit like LocationController does.
 *   cities, neighborhoods: the rows; neighborhoods is keyed by parent id.
 *   fail: "CITY" | "NEIGHBORHOOD" | "all" rejects.
 *   hold: a type that never answers (a list still loading).
 *   slowNeighborhoodOf: a city whose first neighbourhood answer arrives 60 ms late, after a later city's.
 * Returns the stub and the calls it received ("CITY:0", "NEIGHBORHOOD:50", …).
 */
function stubLocations(options = {}) {
    const cities = options.cities || [];
    const neighborhoods = options.neighborhoods || {};
    const calls = [];
    let slow = options.slowNeighborhoodOf;
    const fetch = (url) => {
        const query = new URL(url, "http://localhost:8081/").searchParams;
        const type = query.get("type");
        const offset = Number(query.get("offset") || 0);
        const limit = Number(query.get("limit") || 20);
        calls.push(`${type}:${offset}`);
        if (options.fail === "all" || options.fail === type) return Promise.reject(new Error("offline"));
        if (options.hold === type) return new Promise(() => {});
        const rows = type === "NEIGHBORHOOD" ? (neighborhoods[query.get("parent-id")] || []) : cities;
        const answer = { ok: true, json: () => Promise.resolve({ locations: rows.slice(offset, offset + limit) }) };
        if (type === "NEIGHBORHOOD" && String(slow) === query.get("parent-id")) {
            slow = null;
            return new Promise((resolve) => setTimeout(() => resolve(answer), 60));
        }
        return Promise.resolve(answer);
    };
    return { fetch, calls };
}

/* A city row of the stub: the pages order them by population, then name. */
function city(id, name, population) {
    return { id, name, population };
}

function neighborhood(id, parentId, name) {
    return { id, parentId, name };
}

function visible(document, selector) {
    const el = document.querySelector(selector);
    assert.ok(el, `${selector} is not on the page`);
    return !el.closest("[hidden]");
}

function choose(page, name, value) {
    const input = page.document.querySelector(`input[name="${name}"][value="${value}"]`);
    assert.ok(input, `${name}=${value} is not offered`);
    input.checked = true;
    input.dispatchEvent(new page.window.Event("change", { bubbles: true }));
}

/* Types [text] at the end of the field, as the browser reports it: one input event, the caret after the text. */
function type(page, selector, text) {
    const input = page.document.querySelector(selector);
    input.value = text;
    input.setSelectionRange(text.length, text.length);
    input.dispatchEvent(new page.window.Event("input", { bubbles: true }));
    return input.value;
}

const ALL_FIXTURES = [
    "offer-property", "offer-terms-sale", "offer-features-residential-sale", "offer-features-commercial-sale",
    "offer-features-residential-rental", "find-property-residential-sale", "find-budget-building-sale",
    "listing-photos", "mandate-document-new", "mandate-document", "mandate-document-pdf", "mandate-document-image",
    "mandate-co-brokerage", "mandate-contract",
    /* #447: the contract page of a sent mandate, with its preview warning. */
    "mandate-contract-pending",
    /* #406: the five location steps, loaded as a browser without slim-select and without /locations does. */
    "join-area", "join-area-empty", "find-area", "offer-address", "profile-edit", "mandate-edit",
    /* #445: a rental's edit page, with its lease-term select. */
    "mandate-edit-rental",
    /* #448: the two contact steps sent back without a nationality, with their error summary. */
    "find-contact-errors", "offer-contact-errors",
    /* #514: the offer form, with its comment counter and busy submit. */
    "offer-form",
    /* #628: the mandate page, with two matches whose Rejeter opens its confirmation in place. */
    "mandate",
    /* #845: the sale offer form and the listing terms section, editable and sent. */
    "offer-form-sale", "listing-terms", "listing-terms-sent",
    /* #860: the Espace agent home's requested visit card with its inline form. */
    "home-visit",
    /* #887: the confirmed visit page whose danger zone opens its cancel confirmation in place. */
    "visit-confirm",
    /* #934: the Lease agreement form (create, edit, error) and the draft agreement page. */
    "lease-agreement-form-create", "lease-agreement-form-edit", "lease-agreement-form-error", "lease-agreement",
    /* #935: the edit-awaiting and missing-field forms and the awaiting, one-signed, signed and expired pages. */
    "lease-agreement-form-edit-awaiting", "lease-agreement-form-send-errors",
    "lease-agreement-awaiting", "lease-agreement-awaiting-one", "lease-agreement-signed", "lease-agreement-expired",
    /* #936: the cancelled agreement page. */
    "lease-agreement-cancelled",
    /* #940: the commission estimates round half-up to the nearest 1 000 on the contract and co-brokerage pages. */
    "mandate-contract-rounding", "mandate-co-brokerage-rounding"
];

for (const name of ALL_FIXTURES) {
    test(`${name}: the page scripts load without an error`, async () => {
        assert.deepEqual((await load(name)).errors, []);
    });
}

for (const name of ["find-contact-errors", "offer-contact-errors"]) {
    test(`${name}: the contact step opens on its error summary (#448)`, async () => {
        const { document, errors } = await load(name);
        assert.deepEqual(errors, []);
        assert.equal(document.activeElement, document.querySelector("[data-error-summary]"));
    });
}

test("offer form: the comment counter follows the typed comment and the submit goes busy (#514)", async () => {
    const page = await load("offer-form");
    assert.deepEqual(page.errors, []);
    const comment = page.document.querySelector("#comment");
    comment.value = "Bonjour";
    comment.dispatchEvent(new page.window.Event("input", { bubbles: true }));
    const counter = page.document.querySelector("[data-comment-counter]");
    assert.equal(counter.textContent.replace(/[\u00A0\u202F]/g, " "), "7 / 1 000");

    const form = page.document.querySelector("form[data-offer-form]");
    form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));
    assert.equal(page.document.querySelector("[data-offer-submit]").getAttribute("aria-disabled"), "true");
    assert.equal(page.document.querySelector("[data-offer-saving]").hidden, false);
});

test("offer form: the signed delta follows the typed rent (#591)", async () => {
    const page = await load("offer-form");
    assert.deepEqual(page.errors, []);
    const delta = page.document.querySelector("#rent-delta");
    assert.equal(delta.hidden, true, "equal, hidden");
    type(page, "#rent", "235000");
    assert.equal(delta.hidden, false);
    assert.equal(delta.textContent.replace(/\u00a0/g, " "), "-65K FCFA / mois");
    assert.ok(delta.classList.contains("field__delta--below"));
    type(page, "#rent", "320000");
    assert.equal(delta.textContent.replace(/\u00a0/g, " "), "+20K FCFA / mois");
    assert.ok(delta.classList.contains("field__delta--above"));
    type(page, "#rent", "300000");
    assert.equal(delta.hidden, true);
});

const MONEY_FIXTURES = {
    "offer-form": ["#rent"],
    "offer-form-sale": ["#price", "#earnestMoney"],
    "listing-terms": ["#price"],
    "mandate-edit": ["#priceAmount"],
    "mandate-edit-rental": ["#priceAmount"],
    "find-budget-building-sale": ["#priceAmount"],
    "offer-terms-sale": ["#priceAmount"]
};

for (const [name, selectors] of Object.entries(MONEY_FIXTURES)) {
    for (const selector of selectors) {
        test(`AC2 - ${name} ${selector} formats 5000 as 5 000 while typing`, async () => {
            const page = await load(name);
            assert.deepEqual(page.errors, []);
            const input = page.document.querySelector(selector);
            assert.ok(input, `${selector} is on ${name}`);
            assert.equal(input.getAttribute("data-kind"), "amount");
            assert.equal(type(page, selector, "5000"), "5\u202f000");
            assert.equal(input.selectionStart, input.value.length, "the caret stays after the last typed digit");
        });
    }
}

test("AC2 - the shared amount formatter caps a value at 12 digits", async () => {
    const page = await load("offer-form");
    assert.deepEqual(page.errors, []);
    assert.equal(type(page, "#rent", "1234567890123"), "123\u202f456\u202f789\u202f012");
});

test("AC2 - a disabled money field is left as rendered", async () => {
    const page = await load("listing-terms-sent");
    assert.deepEqual(page.errors, []);
    const input = page.document.querySelector("#price");
    assert.equal(input.disabled, true);
    assert.equal(input.value, "150\u00a0000");
});

test("AC2 - mandate edit: the budget summary follows the typed amount", async () => {
    const { fetch } = stubLocations({});
    const page = await load("mandate-edit-rental", { fetch });
    const summary = page.document.querySelector('[data-edit-group="budget"] [data-group-value]');
    assert.equal(type(page, "#priceAmount", "5000"), "5\u202f000");
    assert.ok(summary.textContent.replace(/[\u00a0\u202f]/g, " ").includes("5K FCFA"), summary.textContent);
});

test("mandate, co-brokerage: the new estimate is previewed as the share is typed", async () => {
    const { document, errors } = await load("mandate-co-brokerage");
    assert.deepEqual(errors, []);
    const input = document.querySelector("input[name=rate]");
    const preview = document.querySelector("[data-co-brokerage-preview]");
    assert.equal(preview.hidden, false);
    input.value = "30";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(document.querySelector("[data-preview-share]").textContent.replace(/\u00A0/g, " "), "30 %");
    assert.equal(document.querySelector("[data-preview-amount]").textContent.replace(/\u00A0/g, " "), " — 3,75M FCFA");
    input.value = "51";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(preview.hidden, true);
});

test("mandate, contract: the commission in money follows the typed rate", async () => {
    const { document, errors } = await load("mandate-contract");
    assert.deepEqual(errors, []);
    const input = document.querySelector("#commissionRate");
    const estimate = document.querySelector("[data-commission-estimate]");
    const amount = () => document.querySelector("[data-commission-estimate-amount]").textContent.replace(/\u00A0/g, " ");
    assert.equal(estimate.hidden, false);
    assert.equal(amount(), "12,5M FCFA");
    const typed = (value) => {
        input.value = value;
        input.dispatchEvent(new document.defaultView.Event("input"));
    };
    typed("7,5");
    assert.equal(estimate.hidden, false);
    assert.equal(amount(), "18,75M FCFA");
    typed("21");
    assert.equal(estimate.hidden, true);
    typed("abc");
    assert.equal(estimate.hidden, true);
    typed("3");
    assert.equal(estimate.hidden, false);
    assert.equal(amount(), "7,5M FCFA");
});

test("offer-property, terms: the price is grouped by thousands as it is typed", async () => {
    const page = await load("offer-terms-sale");
    assert.equal(type(page, "#priceAmount", "50000000"), "50 000 000");
    assert.equal(type(page, "#priceAmount", "1234567890123"), "123 456 789 012", "12 digits at most");
});

test("offer-property, features: no follow-up question before a type, a sale's documents excepted", async () => {
    const page = await load("offer-features-residential-sale");
    for (const group of ["furnitureType", "rooms", "hasParking", "parkings", "area"]) {
        assert.equal(visible(page.document, `[data-group="${group}"]`), false, group);
    }
    assert.equal(visible(page.document, '[data-group="ownershipDocuments"]'), true);
});

test("offer-property, features: an apartment sale asks its furniture, rooms and parking, no surface", async () => {
    const page = await load("offer-features-residential-sale");
    choose(page, "propertyType", "APARTMENT");
    for (const group of ["furnitureType", "rooms", "hasParking"]) {
        assert.equal(visible(page.document, `[data-group="${group}"]`), true, group);
        assert.ok(page.document.querySelector(`input[name="${group}"]`).required, `${group} required`);
    }
    assert.equal(visible(page.document, '[data-group="area"]'), false);
    choose(page, "hasParking", "YES");
    assert.equal(visible(page.document, '[data-group="parkings"]'), true);
});

test("offer-property, features: a studio sale asks no rooms", async () => {
    const page = await load("offer-features-residential-sale");
    choose(page, "propertyType", "STUDIO");
    assert.equal(visible(page.document, '[data-group="rooms"]'), false);
    assert.equal(visible(page.document, '[data-group="furnitureType"]'), true);
});

test("offer-property, features: a land sale groups its surface and shows its price per m²", async () => {
    const page = await load("offer-features-residential-sale");
    choose(page, "propertyType", "LAND");
    assert.equal(visible(page.document, '[data-group="area"]'), true);
    assert.equal(visible(page.document, '[data-group="rooms"]'), false);
    assert.equal(type(page, "#area", "1200"), "1 200");
    const rate = page.document.querySelector("[data-price-per-sqm]");
    assert.equal(rate.hidden, false);
    assert.match(rate.textContent, /\/m² pour 1 200 m²$/);
});

test("offer-property, features: a building sale asks its counts and shows its price per unit", async () => {
    const page = await load("offer-features-commercial-sale");
    assert.equal(visible(page.document, "[data-building-counts]"), false);
    choose(page, "propertyType", "BUILDING");
    assert.equal(visible(page.document, "[data-building-counts]"), true);
    assert.equal(visible(page.document, '[data-group="area"]'), true);
    type(page, "#units", "8");
    const rate = page.document.querySelector("[data-price-per-unit]");
    assert.equal(rate.hidden, false);
    assert.match(rate.textContent, /\/unité pour 8 unités$/);
});

test("offer-property, features: a rental offers no building", async () => {
    const page = await load("offer-features-residential-rental");
    assert.equal(page.document.querySelector('input[name="propertyType"][value="BUILDING"]'), null);
    choose(page, "propertyType", "ROOM");
    assert.equal(visible(page.document, '[data-group="rooms"]'), false);
    assert.equal(visible(page.document, '[data-group="hasParking"]'), true);
    assert.equal(visible(page.document, '[data-group="ownershipDocuments"]'), false);
});

test("find-property, property: a purchase's questions follow its type", async () => {
    const page = await load("find-property-residential-sale");
    choose(page, "propertyType", "APARTMENT");
    assert.equal(visible(page.document, '[data-group="rooms"]'), true);
    assert.equal(visible(page.document, '[data-group="area"]'), false);
    choose(page, "propertyType", "LAND");
    assert.equal(visible(page.document, '[data-group="rooms"]'), false);
    assert.equal(visible(page.document, '[data-group="area"]'), true);
    assert.ok(page.document.querySelector("#area").required);
    assert.equal(visible(page.document, '[data-group="titleDocuments"]'), true);
});

test("find-property, budget: a building purchase shows its price per unit as the budget is typed", async () => {
    const page = await load("find-budget-building-sale");
    assert.equal(type(page, "#priceAmount", "1234567890123"), "123 456 789 012", "12 digits at most");
    assert.equal(type(page, "#priceAmount", "300000000"), "300 000 000");
    const rate = page.document.querySelector("[data-price-per-unit]");
    assert.equal(rate.hidden, false);
    assert.match(rate.textContent, /\/unité pour 12 unités$/);
});

/* Chooses [count] photos in the gallery input: jsdom decodes no image, so the page stays on "Préparation…". */
function choosePhotos(page, count) {
    page.window.URL.createObjectURL = () => "blob:photo";
    page.window.URL.revokeObjectURL = () => {};
    const input = page.document.querySelectorAll("[data-photo-input]")[1];
    const files = Array.from({ length: count }, (_, i) => new page.window.File(["x"], `p${i}.jpg`, { type: "image/jpeg" }));
    Object.defineProperty(input, "files", { value: files, configurable: true });
    input.dispatchEvent(new page.window.Event("change", { bubbles: true }));
    return input;
}

test("listing photos: choosing photos shows the progress and makes the buttons inactive", async () => {
    const page = await load("listing-photos");
    const progress = page.document.querySelector("[data-photo-progress]");
    assert.equal(progress.hidden, true);
    assert.equal(page.document.querySelector("[data-photo-submit]").hidden, true);

    const input = choosePhotos(page, 3);

    assert.equal(progress.hidden, false);
    assert.equal(page.document.querySelector("[data-photo-progress-text]").textContent, "Préparation des photos…");
    for (const label of page.document.querySelectorAll("[data-photo-actions] label")) {
        assert.equal(label.getAttribute("aria-disabled"), "true");
    }
    // Inactive, not disabled: the multipart fallback posts the input's files
    assert.equal(input.disabled, false);
    const click = new page.window.MouseEvent("click", { bubbles: true, cancelable: true });
    input.closest("label").dispatchEvent(click);
    assert.equal(click.defaultPrevented, true);
    assert.deepEqual(page.errors, []);
});

test("listing photos: a photo refused before sending hides the progress again", async () => {
    const page = await load("listing-photos");
    choosePhotos(page, 21);

    assert.equal(page.document.querySelector("[data-photo-progress]").hidden, true);
    assert.equal(page.document.querySelector("#photos-error").hidden, false);
    for (const label of page.document.querySelectorAll("[data-photo-actions] label")) {
        assert.equal(label.hasAttribute("aria-disabled"), false);
    }
});

/* ---------- #329: a mandate's documents ---------- */

function pageFile(page, name, type = "image/jpeg", size = 2048) {
    return new page.window.File([new Uint8Array(size)], name, { type });
}

/* The second "data-page-input" is "Choisir des fichiers" (several); the first one takes a photo. */
function choosePages(page, files) {
    const input = page.document.querySelectorAll("[data-page-input]")[1];
    Object.defineProperty(input, "files", { value: files, configurable: true });
    input.dispatchEvent(new page.window.Event("change", { bubbles: true }));
    return input;
}

async function eventually(predicate, label) {
    for (let i = 0; i < 200; i++) {
        if (predicate()) return;
        await new Promise((resolve) => setTimeout(resolve, 10));
    }
    assert.fail(label);
}

test("mandate documents, add: the chosen pages are listed by name and size, with no image", async () => {
    const page = await load("mandate-document-new");

    choosePages(page, [pageFile(page, "IMG_2041.jpg"), pageFile(page, "IMG_2042.jpg", "image/png", 2 * 1024 * 1024)]);

    const rows = page.document.querySelectorAll("[data-pages-list] li");
    assert.equal(rows.length, 2);
    assert.equal(rows[0].querySelector("[data-page-index]").textContent, "Page 1");
    assert.equal(rows[0].querySelector("[data-page-name]").textContent, "IMG_2041.jpg");
    assert.equal(rows[0].querySelector("[data-page-size]").textContent, "2 Ko");
    assert.equal(rows[1].querySelector("[data-page-index]").textContent, "Page 2");
    assert.equal(rows[1].querySelector("[data-page-size]").textContent, "2 Mo");
    assert.equal(page.document.querySelectorAll("[data-pages-list] img").length, 0);
    assert.equal(page.document.querySelector("[data-pages-count]").textContent, "2 pages sur 10 au plus");
    assert.equal(page.document.querySelector("[data-new-submit]").hasAttribute("aria-disabled"), false);

    // Removable before sending: the second one leaves
    rows[1].querySelector("[data-page-remove]").dispatchEvent(new page.window.Event("click", { bubbles: true }));
    assert.equal(page.document.querySelectorAll("[data-pages-list] li").length, 1);
    assert.deepEqual(page.errors, []);
});

test("mandate documents, add: a 6 Mo page shows the size error and keeps Ajouter inactive", async () => {
    const page = await load("mandate-document-new");

    choosePages(page, [pageFile(page, "IMG_2041.jpg", "image/jpeg", 6 * 1024 * 1024)]);

    const error = page.document.querySelector("#pages-error");
    assert.equal(error.hidden, false);
    assert.equal(error.querySelector("[data-error-text]").textContent,
        "« IMG_2041.jpg » dépasse 5 Mo : reprenez la photo, ou choisissez une image plus légère.");
    assert.equal(page.document.querySelector("[data-pages-list]").hidden, true);
    assert.equal(page.document.querySelector("[data-new-submit]").getAttribute("aria-disabled"), "true");
});

test("mandate documents, add: a page that can't be stored posts the form, never creates a document", async () => {
    const page = await load("mandate-document-new");
    let created = false;
    let submitted = false;
    let put = 0;
    page.window.HTMLFormElement.prototype.submit = function () {
        submitted = true;
    };
    page.window.fetch = (url, options) => {
        if (String(url).endsWith("/presign")) {
            return Promise.resolve({
                ok: true, redirected: false,
                json: () => Promise.resolve({ url: "https://s3/put", path: "mandate/301/documents/page" })
            });
        }
        if (String(url).endsWith("/create")) {
            created = true;
            return Promise.resolve({ ok: true, redirected: false, json: () => Promise.resolve({ documentId: 1 }) });
        }
        put += 1;
        return Promise.resolve({ ok: put === 1, redirected: false });
    };

    choosePages(page, [pageFile(page, "IMG_2041.jpg"), pageFile(page, "IMG_2042.jpg")]);
    page.document.querySelector("#documentType").value = "PASSPORT";
    page.document.querySelector("[data-new-form]")
        .dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

    await eventually(() => submitted, "the form was not posted after a failed page");
    assert.equal(created, false, "no document is created when a page couldn't be stored");
    assert.equal(put, 2, "the second page's PUT failed");
});

test("mandate documents, add: the pages are stored then the document created", async () => {
    const page = await load("mandate-document-new");
    const calls = [];
    page.window.HTMLFormElement.prototype.submit = () => assert.fail("the form must not be posted");
    page.window.fetch = (url, options) => {
        calls.push(String(url));
        if (String(url).endsWith("/presign")) {
            return Promise.resolve({
                ok: true, redirected: false,
                json: () => Promise.resolve({ url: "https://s3/put", path: "mandate/301/documents/page" })
            });
        }
        if (String(url).endsWith("/create")) {
            const body = JSON.parse(options.body);
            assert.deepEqual(body.paths, ["mandate/301/documents/page", "mandate/301/documents/page"]);
            assert.equal(body.type, "LAND_TITLE");
            assert.equal(body.title, null);
            return Promise.resolve({ ok: true, redirected: false, json: () => Promise.resolve({ documentId: 42 }) });
        }
        return Promise.resolve({ ok: true, redirected: false });
    };

    choosePages(page, [pageFile(page, "IMG_2041.jpg"), pageFile(page, "IMG_2042.jpg")]);
    page.document.querySelector("#documentType").value = "LAND_TITLE";
    page.document.querySelector("[data-new-form]")
        .dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

    await eventually(() => calls.some((url) => url.endsWith("/create")), "the document was not created");
    assert.equal(calls.filter((url) => url.endsWith("/create")).length, 1);
});

test("mandate documents, document page: the delete confirmation opens in place", async () => {
    const page = await load("mandate-document");

    const open = page.document.querySelector("[data-delete-open]");
    const confirm = page.document.querySelector("[data-delete-confirm]");
    const lead = page.document.querySelector("[data-delete-lead]");
    const buttons = open.closest(".mandate-close__buttons");
    assert.ok(lead, "the step-1 lead is on the page");
    assert.ok(buttons, "the step-1 buttons wrapper is on the page");
    assert.equal(confirm.hidden, true);
    assert.equal(lead.hidden, false);
    assert.equal(buttons.hidden, false);
    open.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
    assert.equal(confirm.hidden, false);
    assert.equal(lead.hidden, true);
    assert.equal(buttons.hidden, true);
    assert.equal(page.document.activeElement.id, "delete-title");
    assert.equal(open.getAttribute("aria-expanded"), "true");
    page.document.querySelector("[data-delete-cancel]")
        .dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
    assert.equal(confirm.hidden, true);
    assert.equal(lead.hidden, false);
    assert.equal(buttons.hidden, false);
    assert.deepEqual(page.errors, []);
});

test("mandate documents, document page: a replacement goes straight to the storage", async () => {
    const page = await load("mandate-document");
    const calls = [];
    page.window.HTMLFormElement.prototype.submit = () => assert.fail("the form must not be posted");
    page.window.fetch = (url, options) => {
        calls.push(String(url));
        if (String(url).endsWith("/presign")) {
            return Promise.resolve({
                ok: true, redirected: false,
                json: () => Promise.resolve({ url: "https://s3/put", path: "mandate/301/documents/b.png" })
            });
        }
        return Promise.resolve({ ok: true, redirected: false, json: () => Promise.resolve({ pageId: 2002 }) });
    };

    const form = page.document.querySelectorAll("[data-page-replace] form")[1];
    const input = form.querySelector("input[type=file]");
    Object.defineProperty(input, "files", { value: [pageFile(page, "page.jpg")], configurable: true });
    form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

    await eventually(() => calls.some((url) => url.endsWith("/attach")), "the page was not attached");
    assert.ok(calls.some((url) => url.endsWith("/pages/2002/presign")), calls.join(", "));
    assert.ok(calls.some((url) => url.endsWith("/pages/2002/attach")), calls.join(", "));
});

test("mandate documents, document page: a replacement without a file shows its error", async () => {
    const page = await load("mandate-document");

    const form = page.document.querySelectorAll("[data-page-replace] form")[0];
    const submitted = form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

    assert.equal(submitted, false, "the browser must not post the form");
    assert.equal(form.querySelector(".field__error").hidden, false);
    assert.equal(form.querySelector("[data-error-text]").textContent,
        "Choisissez la nouvelle page : une photo ou un PDF.");
});

/* ---------- #366: a PDF next to the photos ---------- */

test("mandate documents, add: a PDF is a PDF row and the count says its pages count on send", async () => {
    const page = await load("mandate-document-new");

    choosePages(page, [pageFile(page, "scan.pdf", "application/pdf", 512 * 1024)]);

    const rows = page.document.querySelectorAll("[data-pages-list] li");
    assert.equal(rows.length, 1);
    assert.equal(rows[0].querySelector("[data-page-index]").textContent, "PDF");
    assert.equal(rows[0].querySelector("[data-page-name]").textContent, "scan.pdf");
    assert.equal(page.document.querySelector("[data-pages-count]").textContent,
        "1 fichier choisi · 10 pages au plus. Les pages d'un PDF comptent à l'envoi.");
    assert.deepEqual(page.errors, []);
});

test("mandate documents, add: a PDF over 5 Mo shows the PDF size error and keeps Ajouter inactive", async () => {
    const page = await load("mandate-document-new");

    choosePages(page, [pageFile(page, "scan.pdf", "application/pdf", 6 * 1024 * 1024)]);

    const error = page.document.querySelector("#pages-error");
    assert.equal(error.hidden, false);
    assert.equal(error.querySelector("[data-error-text]").textContent,
        "« scan.pdf » dépasse 5 Mo : choisissez un PDF plus léger, ou envoyez ses pages en photos.");
    assert.equal(page.document.querySelector("[data-new-submit]").getAttribute("aria-disabled"), "true");
});

test("mandate documents, add: an add holding a PDF posts the whole form, never a presign", async () => {
    const page = await load("mandate-document-new");
    const calls = [];
    page.window.HTMLFormElement.prototype.submit = function () {
        calls.push("submit");
    };
    page.window.fetch = (url) => {
        calls.push(String(url));
        return Promise.resolve({ ok: true, redirected: false, json: () => Promise.resolve({}) });
    };

    choosePages(page, [pageFile(page, "scan.pdf", "application/pdf")]);
    page.document.querySelector("#documentType").value = "LAND_TITLE";
    page.document.querySelector("[data-new-form]")
        .dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

    await eventually(() => calls.includes("submit"), "the form was not posted");
    assert.equal(calls.filter((call) => call.endsWith("/presign")).length, 0, "a PDF is never presigned");
    assert.equal(calls.filter((call) => call.endsWith("/create")).length, 0, "the form creates the document");
    assert.equal(page.document.querySelector("[data-new-submit]").textContent, "Envoi du document…");
});

test("mandate documents, document page: a PDF replacement posts the form, never a presign", async () => {
    const page = await load("mandate-document");
    const calls = [];
    page.window.fetch = (url) => {
        calls.push(String(url));
        return Promise.resolve({ ok: true, redirected: false, json: () => Promise.resolve({ pageId: 2002 }) });
    };

    const form = page.document.querySelectorAll("[data-page-replace] form")[1];
    const input = form.querySelector("input[type=file]");
    Object.defineProperty(input, "files", { value: [pageFile(page, "scan.pdf", "application/pdf")], configurable: true });
    // Not cancelled: the browser posts the multipart form, the server rendering the PDF's one page
    const posted = form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

    assert.equal(posted, true, "the browser must post the form");
    assert.equal(calls.filter((call) => call.endsWith("/presign")).length, 0, "a PDF is never presigned");
    assert.equal(calls.filter((call) => call.endsWith("/attach")).length, 0, "a PDF is never attached");
    assert.equal(form.querySelector(".field__error").hidden, true);
});

/* ---------- #369: the mandate's caps and a document's kind ---------- */

const MIXED_SOURCES = "Photos ou PDF, pas les deux : choisissez de nouveau les pages.";

function submit(form) {
    return form.dispatchEvent(new form.ownerDocument.defaultView.Event("submit", { bubbles: true, cancelable: true }));
}

test("mandate documents, add: photos and a PDF are refused before sending", async () => {
    const page = await load("mandate-document-new");
    page.window.HTMLFormElement.prototype.submit = () => assert.fail("a mixed selection must not be posted");

    choosePages(page, [pageFile(page, "IMG_2041.jpg"), pageFile(page, "scan.pdf", "application/pdf")]);
    page.document.querySelector("#documentType").value = "LAND_TITLE";

    assert.equal(page.document.querySelector("#pages-error [data-error-text]").textContent, MIXED_SOURCES);
    assert.equal(submit(page.document.querySelector("[data-new-form]")), false, "the browser must not post the form");
});

test("mandate documents, add: two PDFs are refused before sending", async () => {
    const page = await load("mandate-document-new");
    page.window.HTMLFormElement.prototype.submit = () => assert.fail("a mixed selection must not be posted");

    choosePages(page, [
        pageFile(page, "a.pdf", "application/pdf"),
        pageFile(page, "b.pdf", "application/pdf")
    ]);
    page.document.querySelector("#documentType").value = "LAND_TITLE";

    assert.equal(page.document.querySelector("#pages-error [data-error-text]").textContent, MIXED_SOURCES);
    assert.equal(submit(page.document.querySelector("[data-new-form]")), false, "the browser must not post the form");
});

test("mandate documents, add: a stale tab at the cap refuses the 6th document", async () => {
    const page = await load("mandate-document-new");
    page.window.HTMLFormElement.prototype.submit = () => assert.fail("the 6th document must not be posted");

    const form = page.document.querySelector("[data-new-form]");
    form.setAttribute("data-documents-count", "5");
    choosePages(page, [pageFile(page, "IMG_2041.jpg")]);
    page.document.querySelector("#documentType").value = "LAND_TITLE";

    assert.equal(submit(form), false, "the browser must not post the form");
    const limit = page.document.querySelector("[data-new-limit-error]");
    assert.equal(limit.hidden, false);
    assert.match(limit.textContent, /Document non ajouté\s*Le mandat a déjà 5 documents\./);
});

test("mandate documents, document page: a PDF document refuses a photo replacement", async () => {
    const page = await load("mandate-document-pdf");
    const form = page.document.querySelectorAll("[data-page-replace] form")[0];
    const input = form.querySelector("input[type=file]");
    Object.defineProperty(input, "files", { value: [pageFile(page, "page.jpg")], configurable: true });

    assert.equal(submit(form), false, "the browser must not post the form");
    assert.equal(
        form.querySelector("[data-error-text]").textContent,
        "Ce document est un PDF : remplacez la page par un PDF d'une page."
    );
});

test("mandate documents, document page: an image document refuses a PDF replacement", async () => {
    const page = await load("mandate-document-image");
    const form = page.document.querySelectorAll("[data-page-replace] form")[0];
    const input = form.querySelector("input[type=file]");
    Object.defineProperty(input, "files", {
        value: [pageFile(page, "scan.pdf", "application/pdf")],
        configurable: true
    });

    assert.equal(submit(form), false, "the browser must not post the form");
    assert.equal(
        form.querySelector("[data-error-text]").textContent,
        "Ce document est en photos : remplacez la page par une photo JPEG, PNG ou WEBP."
    );
});

test("mandate documents, document page: a PDF document's oversized PDF suggests no photo", async () => {
    const page = await load("mandate-document-pdf");
    const form = page.document.querySelectorAll("[data-page-replace] form")[0];
    const input = form.querySelector("input[type=file]");
    Object.defineProperty(input, "files", {
        value: [pageFile(page, "scan.pdf", "application/pdf", 6 * 1024 * 1024)],
        configurable: true
    });

    assert.equal(submit(form), false, "the browser must not post the form");
    assert.equal(form.querySelector("[data-error-text]").textContent,
        "« scan.pdf » dépasse 5 Mo : choisissez un PDF plus léger.");
});

/* ---------- #406: the city and neighbourhood selects without slim-select ---------- */

const YAOUNDE = 2220957;
const DOUALA = 2232593;

function selectedValues(select) {
    return Array.from(select.options).filter((option) => option.selected).map((option) => option.value);
}

function labels(select) {
    return Array.from(select.options).map((option) => option.textContent.trim());
}

/* Picks [value] one at a time, as a native multiple select reports it. */
function pick(page, select, value) {
    const option = Array.from(select.options).find((candidate) => candidate.value === value);
    assert.ok(option, `${value} is not offered`);
    option.selected = true;
    select.dispatchEvent(new page.window.Event("change", { bubbles: true }));
}

test("join-area: the city list is the tenant's cities, largest first, with the chosen city kept", async () => {
    const { fetch } = stubLocations({
        cities: [
            city(1, "Akom II", 9000), city(2, "Bafoussam", 450000), city(3, "Foumban", 90000),
            city(4, "Dschang", 90000), city(YAOUNDE, "Yaoundé", 3700000)
        ],
        neighborhoods: { [YAOUNDE]: [] }
    });
    const page = await load("join-area", { fetch });
    const select = page.document.querySelector("#cityId");

    await eventually(() => select.options.length === 6, `the city list is ${select.options.length} long`);
    assert.deepEqual(labels(select).slice(1), ["Yaoundé", "Bafoussam", "Dschang", "Foumban", "Akom II"]);
    assert.equal(select.value, String(YAOUNDE));
    assert.equal(select.options[1].selected, true, "the chosen city is selected");
    assert.deepEqual(page.errors, []);
});

test("join-area: the chosen city outside the list stays an option", async () => {
    const cities = Array.from({ length: 250 }, (_, i) => city(1000 + i, `Ville ${i + 1}`, 1000000 - i));
    const { fetch } = stubLocations({ cities, neighborhoods: { [YAOUNDE]: [] } });
    const page = await load("join-area", { fetch });
    const select = page.document.querySelector("#cityId");

    // The placeholder, the 200 most populated of the 250 fetched, then the chosen city outside that list.
    await eventually(() => select.options.length === 202, `the city list is ${select.options.length} long`);
    const last = select.options[select.options.length - 1];
    assert.equal(last.value, String(YAOUNDE));
    assert.equal(last.textContent, "Yaoundé");
    assert.equal(last.selected, true);
    assert.equal(select.value, String(YAOUNDE));
});

test("join-area: a city change empties then reloads the neighbourhoods", async () => {
    const { fetch } = stubLocations({
        cities: [city(YAOUNDE, "Yaoundé", 3700000), city(DOUALA, "Douala", 3900000)],
        neighborhoods: {
            [YAOUNDE]: [neighborhood(1001, YAOUNDE, "Bastos"), neighborhood(1002, YAOUNDE, "Essos")],
            [DOUALA]: [
                neighborhood(2001, DOUALA, "Akwa"), neighborhood(2002, DOUALA, "Bonapriso"),
                neighborhood(2003, DOUALA, "Bonanjo")
            ]
        }
    });
    const page = await load("join-area", { fetch });
    const citySelect = page.document.querySelector("#cityId");
    const select = page.document.querySelector("#neighborhoodIds");
    await eventually(() => select.options.length === 2, "Yaoundé's neighbourhoods never loaded");

    citySelect.value = String(DOUALA);
    citySelect.dispatchEvent(new page.window.Event("change", { bubbles: true }));

    assert.deepEqual(labels(select), ["Chargement des quartiers…"], "the previous city's list is emptied first");
    assert.equal(page.document.querySelector("[data-neighborhood-counter]").textContent, "0 sur 3 sélectionné");
    assert.equal(page.document.querySelector("#neighborhoodIds-error").hidden, true);

    await eventually(() => select.options.length === 3, "Douala's neighbourhoods never loaded");
    assert.deepEqual(labels(select), ["Akwa", "Bonapriso", "Bonanjo"]);
    assert.deepEqual(selectedValues(select), []);
    assert.deepEqual(page.errors, []);
});

test("join-area: an earlier city's late answer does not overwrite the new city's", async () => {
    const SLOW = 999;
    const { fetch } = stubLocations({
        cities: [city(YAOUNDE, "Yaoundé", 3700000), city(DOUALA, "Douala", 3900000), city(SLOW, "Lente", 1000)],
        neighborhoods: {
            [YAOUNDE]: [neighborhood(1001, YAOUNDE, "Bastos"), neighborhood(1002, YAOUNDE, "Essos")],
            [DOUALA]: [neighborhood(2001, DOUALA, "Akwa"), neighborhood(2002, DOUALA, "Bonapriso")],
            [SLOW]: [neighborhood(9001, SLOW, "Tardive")]
        },
        slowNeighborhoodOf: SLOW
    });
    const page = await load("join-area", { fetch });
    const citySelect = page.document.querySelector("#cityId");
    const select = page.document.querySelector("#neighborhoodIds");
    await eventually(() => select.options.length === 2, "Yaoundé's list never loaded");

    citySelect.value = String(SLOW);
    citySelect.dispatchEvent(new page.window.Event("change", { bubbles: true }));
    citySelect.value = String(DOUALA);
    citySelect.dispatchEvent(new page.window.Event("change", { bubbles: true }));

    await eventually(() => select.options.length === 2, "Douala's list never loaded");
    await new Promise((resolve) => setTimeout(resolve, 150));
    assert.deepEqual(labels(select), ["Akwa", "Bonapriso"], "the slow city's answer overwrote the new one");
});

const YAOUNDE_NEIGHBORHOODS = [
    neighborhood(1001, YAOUNDE, "Bastos"), neighborhood(1002, YAOUNDE, "Essos"),
    neighborhood(1003, YAOUNDE, "Emana"), neighborhood(1004, YAOUNDE, "Mendong"),
    neighborhood(1005, YAOUNDE, "Melen")
];

test("join-area: a fourth neighbourhood is reverted and the maximum announced", async () => {
    const { fetch } = stubLocations({
        cities: [city(YAOUNDE, "Yaoundé", 3700000)],
        neighborhoods: { [YAOUNDE]: YAOUNDE_NEIGHBORHOODS }
    });
    const page = await load("join-area", { fetch });
    const select = page.document.querySelector("#neighborhoodIds");
    await eventually(() => select.options.length === 5, "the neighbourhoods never loaded");

    pick(page, select, "1003");
    assert.deepEqual(selectedValues(select), ["1001", "1002", "1003"]);

    pick(page, select, "1004");

    assert.deepEqual(selectedValues(select), ["1001", "1002", "1003"]);
    assert.equal(select.options[3].selected, false);
    assert.equal(page.document.querySelector("[data-neighborhood-counter]").textContent, "3 sur 3 sélectionnés");
    await eventually(
        () => page.document.querySelector("[data-neighborhood-status]").textContent ===
            "Vous avez choisi 3 quartiers, le maximum.",
        "the maximum was not announced"
    );
    assert.deepEqual(page.errors, []);
});

test("join-area: a whole set of five picks keeps three", async () => {
    const { fetch } = stubLocations({
        cities: [city(YAOUNDE, "Yaoundé", 3700000)],
        neighborhoods: { [YAOUNDE]: YAOUNDE_NEIGHBORHOODS }
    });
    const page = await load("join-area", { fetch });
    const select = page.document.querySelector("#neighborhoodIds");
    await eventually(() => select.options.length === 5, "the neighbourhoods never loaded");

    for (const option of select.options) option.selected = true;
    select.dispatchEvent(new page.window.Event("change", { bubbles: true }));

    assert.equal(selectedValues(select).length, 3, "a picker delivering five picks leaves three");
    assert.equal(select.options[3].selected, false);
    assert.equal(select.options[4].selected, false);
    assert.equal(page.document.querySelector("[data-neighborhood-counter]").textContent, "3 sur 3 sélectionnés");
    assert.deepEqual(page.errors, []);
});

test("join-area: the initial city loading does not leave an emptied step submittable", async () => {
    const { fetch } = stubLocations({
        hold: "CITY",
        neighborhoods: { [YAOUNDE]: [neighborhood(1001, YAOUNDE, "Bastos")] }
    });
    const page = await load("join-area", { fetch });
    const citySelect = page.document.querySelector("#cityId");
    const next = page.document.querySelector("[data-next]");

    assert.deepEqual(labels(citySelect), ["Chargement des villes…"]);
    assert.equal(citySelect.value, "");
    assert.equal(next.getAttribute("aria-disabled"), "true", "the loading notice emptied the required city");
    assert.deepEqual(page.errors, []);
});

test("join-area: a city with no neighbourhoods keeps the step incomplete", async () => {
    const { fetch } = stubLocations({
        cities: [city(YAOUNDE, "Yaoundé", 3700000), city(DOUALA, "Douala", 3900000)],
        neighborhoods: { [YAOUNDE]: [neighborhood(1001, YAOUNDE, "Bastos")], [DOUALA]: [] }
    });
    const page = await load("join-area", { fetch });
    const citySelect = page.document.querySelector("#cityId");
    const select = page.document.querySelector("#neighborhoodIds");
    const next = page.document.querySelector("[data-next]");
    await eventually(() => citySelect.options.length === 3, `the city list is ${citySelect.options.length} long`);

    citySelect.value = String(DOUALA);
    citySelect.dispatchEvent(new page.window.Event("change", { bubbles: true }));

    await eventually(
        () => labels(select).length === 1 && labels(select)[0] === "Aucun quartier répertorié dans cette ville.",
        `the empty city is not said: ${JSON.stringify(labels(select))}`
    );
    assert.deepEqual(selectedValues(select), [], "the empty notice is not a selection");
    assert.equal(page.document.querySelector("[data-neighborhood-counter]").textContent, "0 sur 3 sélectionné");
    assert.equal(next.getAttribute("aria-disabled"), "true", "an empty list leaves the step incomplete");
    assert.deepEqual(page.errors, []);
});

test("join-area: an empty city list without a chosen city keeps only the placeholder", async () => {
    const { fetch } = stubLocations({ cities: [] });
    const page = await load("join-area-empty", { fetch });
    const citySelect = page.document.querySelector("#cityId");

    await eventually(
        () => labels(citySelect).length === 1 && labels(citySelect)[0] === "Choisissez une ville",
        `the city select reads ${JSON.stringify(labels(citySelect))}`
    );
    assert.equal(citySelect.value, "");
    assert.equal(page.document.querySelector("[data-next]").getAttribute("aria-disabled"), "true");
    assert.deepEqual(page.errors, []);
});

test("join-area: a failed city list without a chosen city is the city field's error", async () => {
    const { fetch } = stubLocations({ fail: "CITY" });
    const page = await load("join-area-empty", { fetch });
    const citySelect = page.document.querySelector("#cityId");
    const error = page.document.querySelector("#cityId-error");

    await eventually(() => error.hidden === false, "the city list's failure is not shown");
    assert.equal(
        error.querySelector("[data-error-text]").textContent,
        "Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page."
    );
    assert.equal(citySelect.getAttribute("aria-invalid"), "true");
    assert.deepEqual(labels(citySelect), ["Choisissez une ville"], "the city field keeps a usable placeholder");
    assert.equal(page.document.querySelector("[data-next]").getAttribute("aria-disabled"), "true");
    assert.deepEqual(page.errors, []);
});

test("join-area: a failed city list is the city field's error", async () => {
    const { fetch } = stubLocations({
        fail: "CITY",
        neighborhoods: { [YAOUNDE]: [neighborhood(1001, YAOUNDE, "Bastos")] }
    });
    const page = await load("join-area", { fetch });
    const citySelect = page.document.querySelector("#cityId");
    const error = page.document.querySelector("#cityId-error");

    await eventually(() => error.hidden === false, "the city list's failure is not shown");
    assert.equal(
        error.querySelector("[data-error-text]").textContent,
        "Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page."
    );
    assert.equal(citySelect.getAttribute("aria-invalid"), "true");
    assert.equal(citySelect.value, String(YAOUNDE), "a failed city list keeps the chosen city");
    // Criterion 5: the chosen city's neighbourhoods still load, and the ones the list doesn't hold stay selected.
    await eventually(
        () => page.document.querySelectorAll("#neighborhoodIds option").length === 2,
        "the neighbourhoods did not load after the city list failed"
    );
    assert.deepEqual(page.errors, []);
});

test("join-area: the city select is never disabled while its list loads", async () => {
    const { fetch } = stubLocations({
        hold: "CITY",
        neighborhoods: { [YAOUNDE]: [neighborhood(1001, YAOUNDE, "Bastos")] }
    });
    const page = await load("join-area", { fetch });
    const citySelect = page.document.querySelector("#cityId");

    await new Promise((resolve) => setTimeout(resolve, 30));
    assert.equal(citySelect.disabled, false, "a disabled select is dropped from the POST");
    assert.deepEqual(labels(citySelect), ["Chargement des villes…"]);
    assert.equal(citySelect.getAttribute("aria-invalid"), null);
});

/* ---------- #628: the mandate page's matches ---------- */

test("mandate page: each match's Rejeter opens its own confirmation in place and Confirmer goes busy", async () => {
    const page = await load("mandate");
    assert.deepEqual(page.errors, []);

    const items = page.document.querySelectorAll("[data-matches-section] [data-match]");
    assert.equal(items.length, 2);
    const parts = Array.from(items).map((item) => ({
        actions: item.querySelector("[data-match-actions]"),
        confirm: item.querySelector("[data-match-confirm]")
    }));
    const click = (element) =>
        element.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));

    for (let index = 0; index < parts.length; index++) {
        const { actions, confirm } = parts[index];
        assert.ok(actions, "the match's actions are on the page");
        assert.ok(confirm, "the match's confirmation is on the page");
        // The confirmation is the form itself (#628): the script guards that form, not a nested one.
        assert.equal(confirm.tagName, "FORM");
        assert.equal(actions.hidden, false);
        assert.equal(confirm.hidden, true);

        click(actions.querySelector("[data-match-dismiss]"));
        assert.equal(actions.hidden, true);
        assert.equal(confirm.hidden, false);
        const other = parts[1 - index];
        assert.equal(other.actions.hidden, false, "the other match's actions stay visible");
        assert.equal(other.confirm.hidden, true, "the other match's confirmation stays hidden");

        click(confirm.querySelector("[data-match-dismiss-cancel]"));
        assert.equal(confirm.hidden, true);
        assert.equal(actions.hidden, false);
    }

    // Confirmer gets the guardSubmit busy guard on the form itself: one post, then no second.
    const confirm = parts[0].confirm;
    const confirmed = confirm.querySelector("[data-match-dismiss-confirmed]");
    const submit = () =>
        confirm.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));
    assert.equal(submit(), true, "the first submit posts");
    assert.equal(confirmed.getAttribute("aria-disabled"), "true");
    assert.equal(confirmed.textContent.trim(), "Envoi…");
    assert.equal(submit(), false, "a second submit is prevented");
    assert.deepEqual(page.errors, []);
});

test("AC1 AC2 - home visit: the button hides while its form is open, Retour shows it and the submit goes busy", async () => {
    const page = await load("home-visit");
    assert.deepEqual(page.errors, []);
    const card = page.document.querySelector("[data-visit-card]");
    const button = card.querySelector("[data-visit-schedule]");
    const form = card.querySelector("[data-visit-schedule-form]");
    const date = form.querySelector("input[name=date]");
    assert.equal(form.hidden, true);
    assert.equal(button.hidden, false);

    button.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
    assert.equal(form.hidden, false);
    assert.equal(button.hidden, true);
    assert.equal(button.hasAttribute("aria-disabled"), false);
    assert.equal(page.document.activeElement, date);

    date.value = "2026-11-09";
    card.querySelector("[data-visit-schedule-back]").dispatchEvent(
        new page.window.MouseEvent("click", { bubbles: true, cancelable: true })
    );
    assert.equal(form.hidden, true);
    assert.equal(date.value, "2026-11-07");
    assert.equal(button.hidden, false);
    assert.equal(button.getAttribute("href"), "/?visit=7001#visit-7001-title");
    assert.equal(page.document.activeElement, button);

    button.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
    assert.equal(button.hidden, true);
    form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));
    assert.equal(form.querySelector('[type="submit"]').getAttribute("aria-disabled"), "true");
});

test("AC3 - the visit danger zone opens its confirmation in place and Retour restores the link", async () => {
    const page = await load("visit-confirm");
    assert.deepEqual(page.errors, []);
    const { document } = page;
    const zone = document.querySelector("[data-visit-cancel]");
    const link = zone.querySelector("[data-close-open=cancel]");
    const form = zone.querySelector("#visit-cancel-form");

    link.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
    assert.equal(zone.querySelector("[data-close-buttons]").hidden, true);
    assert.equal(zone.querySelector("[data-close-lead]").hidden, true);
    assert.equal(form.hidden, false);
    assert.equal(document.activeElement, form.querySelector("textarea[name=reason]"));

    form.querySelector("[data-close-back]")
        .dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
    assert.equal(form.hidden, true);
    assert.equal(zone.querySelector("[data-close-buttons]").hidden, false);
    assert.equal(zone.querySelector("[data-close-lead]").hidden, false);
    assert.equal(document.activeElement, link);
});

test("mandate-edit: a rental's budget summary follows the chosen lease term", async () => {
    const { fetch } = stubLocations({});
    const page = await load("mandate-edit-rental", { fetch });
    const summary = page.document.querySelector('[data-edit-group="budget"] [data-group-value]');
    const lease = page.document.querySelector("#leaseTerm");

    const text = () => summary.textContent.replace(/[\u00a0\u202f]/g, " ");

    // An old rental mandate has no lease term yet: the summary leaves it out.
    assert.equal(text(), "250K FCFA / mois · Dans 1 à 3 mois");
    lease.value = "6";
    lease.dispatchEvent(new page.window.Event("change", { bubbles: true }));

    assert.equal(text(), "250K FCFA / mois · Dans 1 à 3 mois · 6 mois");
    assert.deepEqual(page.errors, []);
});

test("mandate-edit: #nationality-group opens the Nationalité group on its select (#448)", async () => {
    const { document, errors } = await load("mandate-edit", { url: "http://localhost:8081/mandates/201/edit#nationality-group" });
    assert.deepEqual(errors, []);
    const group = document.querySelector("[data-edit-group=nationality]");
    assert.equal(group.open, true);
    assert.equal(document.activeElement, document.querySelector("#nationality"));
});

test("mandate-edit: the Nationalité group stays folded without its hash (#448)", async () => {
    const { document, errors } = await load("mandate-edit");
    assert.deepEqual(errors, []);
    assert.equal(document.querySelector("[data-edit-group=nationality]").open, false);
});

test("mandate-edit: the chosen neighbourhoods stay selected", async () => {
    const { fetch } = stubLocations({
        neighborhoods: {
            [DOUALA]: [
                neighborhood(3002, DOUALA, "Akwa"), neighborhood(3003, DOUALA, "Bonanjo"),
                neighborhood(3001, DOUALA, "Bonapriso")
            ]
        }
    });
    const page = await load("mandate-edit", { fetch });
    const select = page.document.querySelector("#neighborhoodIds");

    await eventually(() => select.options.length === 3, `the list is ${select.options.length} long`);
    assert.deepEqual(selectedValues(select).sort(), ["3001", "3002"]);
    assert.equal(page.document.querySelector("[data-neighborhood-counter]").textContent, "2 sur 3 sélectionnés");
    assert.deepEqual(page.errors, []);
});

test("mandate-edit: the folded sector summary follows the restored neighbourhoods", async () => {
    const { fetch } = stubLocations({
        neighborhoods: {
            [DOUALA]: [
                neighborhood(3002, DOUALA, "Akwa"), neighborhood(3003, DOUALA, "Bonanjo"),
                neighborhood(3001, DOUALA, "Bonapriso")
            ]
        }
    });
    const page = await load("mandate-edit", { fetch });
    const select = page.document.querySelector("#neighborhoodIds");
    const summary = page.document.querySelector('[data-edit-group="sector"] [data-group-value]');

    await eventually(() => select.options.length === 3, `the list is ${select.options.length} long`);
    await eventually(
        () => summary.textContent === "Akwa, Bonapriso",
        `the sector summary reads ${JSON.stringify(summary.textContent)}`
    );
    assert.deepEqual(selectedValues(select).sort(), ["3001", "3002"]);
    assert.deepEqual(page.errors, []);
});

test("mandate-edit: a failed neighbourhood list keeps the sector summary off the loading row", async () => {
    const { fetch } = stubLocations({ fail: "NEIGHBORHOOD" });
    const page = await load("mandate-edit", { fetch });
    const error = page.document.querySelector("#neighborhoodIds-error");
    const summary = page.document.querySelector('[data-edit-group="sector"] [data-group-value]');

    await eventually(() => error.hidden === false, "the failure is not shown");
    assert.equal(summary.textContent, "Bonapriso, Akwa", "the summary keeps the chosen neighbourhoods");
    assert.deepEqual(page.errors, []);
});

test("mandate-edit: clearing every slim-select neighbourhood after a failed list clears its error", async () => {
    const { fetch } = stubLocations({ fail: "NEIGHBORHOOD" });
    const page = await load("mandate-edit", { fetch, slim: true });
    const control = page.document.querySelector(".ss-main");
    const select = page.document.querySelector("#neighborhoodIds");

    assert.ok(control, "the combobox is in place");
    await eventually(
        () => control.getAttribute("aria-invalid") === "true",
        "the failure is not shown on the visible control"
    );

    // "Toute la ville" is a valid answer: removing the last chip clears the visible control's error too.
    for (const option of select.options) option.selected = false;
    assert.deepEqual(selectedValues(select), []);
    select.dispatchEvent(new page.window.Event("change", { bubbles: true }));

    assert.equal(control.getAttribute("aria-invalid"), null, "a new selection answers the error");
    assert.equal(page.document.querySelector("#neighborhoodIds-error").hidden, true);
    assert.deepEqual(page.errors, []);
});

test("mandate-edit: a failed neighbourhood list is its field's error", async () => {
    const { fetch } = stubLocations({ fail: "NEIGHBORHOOD" });
    const page = await load("mandate-edit", { fetch });
    const select = page.document.querySelector("#neighborhoodIds");
    const error = page.document.querySelector("#neighborhoodIds-error");

    await eventually(() => error.hidden === false, "the failure is not shown");
    assert.equal(
        error.querySelector("[data-error-text]").textContent,
        "Nous ne pouvons pas charger les quartiers pour l'instant. Rechargez la page."
    );
    assert.equal(select.getAttribute("aria-invalid"), "true");
    assert.deepEqual(page.errors, []);
});

test("join-area: the switch off still takes the native path with a SlimSelect present", async () => {
    const { fetch, calls } = stubLocations({
        cities: [city(YAOUNDE, "Yaoundé", 3700000)],
        neighborhoods: { [YAOUNDE]: [] }
    });
    const page = await load("join-area", { fetch, slim: true, meta: "false" });

    assert.equal(page.slim.length, 0, "slim-select is not constructed when the switch is off");
    await eventually(() => calls.includes("CITY:0"), "the city list was not fetched");
    assert.ok(page.document.querySelector(`#cityId option[value="${YAOUNDE}"]`));
    assert.deepEqual(page.errors, []);
});

test("lease agreement form: an invalid proof number blocks submit and shows its error (#934)", async () => {
    for (const name of ["lease-agreement-form-create", "lease-agreement-form-edit"]) {
        const page = await load(name);
        assert.deepEqual(page.errors, []);
        page.window.HTMLFormElement.prototype.submit = () => assert.fail(`${name} must not be posted`);
        const form = page.document.querySelector("form[data-lease-form]");
        const input = form.querySelector("#ownerIdNumber");
        input.value = "FICTIF 000001 !";

        const submitted = form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

        assert.equal(submitted, false, `${name}: the browser must not post the form`);
        const error = form.querySelector("#ownerIdNumber-error");
        assert.equal(error.hidden, false, name);
        assert.equal(
            error.querySelector("[data-error-text]").textContent,
            "Saisissez un numéro valide (lettres, chiffres et tirets).",
            name
        );
        assert.equal(input.getAttribute("aria-invalid"), "true", name);
        assert.equal(page.document.querySelector("[data-lease-busy]").hidden, true, name);
        assert.equal(page.document.querySelector("[data-lease-form-view]").hidden, false, name);
        assert.deepEqual(page.errors, []);
    }
});

test("lease agreement form: a valid submit shows the busy panel (#934)", async () => {
    for (const name of ["lease-agreement-form-create", "lease-agreement-form-edit"]) {
        const page = await load(name);
        assert.deepEqual(page.errors, []);
        page.window.HTMLFormElement.prototype.submit = () => {};
        const form = page.document.querySelector("form[data-lease-form]");

        form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));

        assert.equal(page.document.querySelector("[data-lease-busy]").hidden, false, name);
        assert.equal(page.document.querySelector("[data-lease-form-view]").hidden, true, name);
        assert.equal(form.getAttribute("data-submitting"), "true", name);
        assert.deepEqual(page.errors, []);
    }
});

test("lease agreement: the draft agreement page loads with no script error (#934)", async () => {
    const page = await load("lease-agreement");

    assert.deepEqual(page.errors, []);
    assert.equal(page.document.body.getAttribute("data-page"), "lease-agreement");
    assert.equal(page.document.querySelector("[data-lease-edit]").textContent.trim(), "Modifier");
});

test("lease agreement: the cancelled agreement page loads with no script error (#936)", async () => {
    const page = await load("lease-agreement-cancelled");

    assert.deepEqual(page.errors, []);
    assert.equal(page.document.body.getAttribute("data-page"), "lease-agreement");
    assert.equal(
        page.document.querySelector("[data-agreement-panel=cancelled] h2").textContent.trim(),
        "Contrat de bail annulé"
    );
});

test("AC2 - mandate, contract: the commission estimate rounds half-up to the nearest 1 000", async () => {
    const { document, errors } = await load("mandate-contract-rounding");
    assert.deepEqual(errors, []);
    const input = document.querySelector("#commissionRate");
    const estimate = document.querySelector("[data-commission-estimate]");
    const amount = () => document.querySelector("[data-commission-estimate-amount]").textContent.replace(/\u00A0/g, " ");
    assert.equal(estimate.hidden, false);
    assert.equal(amount(), "245K FCFA");
    assert.equal(
        document.querySelector("[data-commission-estimate-base]").textContent.replace(/\u00A0/g, " "),
        " (sur 2,94M FCFA)"
    );
    const typed = (value) => {
        input.value = value;
        input.dispatchEvent(new document.defaultView.Event("input"));
    };
    typed("8");
    assert.equal(amount(), "235K FCFA");
    typed("8,33");
    assert.equal(amount(), "245K FCFA");
    typed("21");
    assert.equal(estimate.hidden, true);
});

test("AC3 - mandate, co-brokerage: the typed preview rounds half-up to the nearest 1 000", async () => {
    const { document, errors } = await load("mandate-co-brokerage-rounding");
    assert.deepEqual(errors, []);
    const input = document.querySelector("input[name=rate]");
    const amount = document.querySelector("[data-preview-amount]");
    assert.equal(
        document.querySelector("[data-current-amount]").textContent.replace(/\u00A0/g, " "),
        " — 123K FCFA"
    );
    input.value = "30";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(amount.textContent.replace(/\u00A0/g, " "), " — 74K FCFA");
    input.value = "50";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(amount.textContent.replace(/\u00A0/g, " "), " — 123K FCFA");
});

test("find-area: the switch on keeps the combobox and fetches no city", async () => {
    const { fetch, calls } = stubLocations({
        neighborhoods: { [YAOUNDE]: [neighborhood(1001, YAOUNDE, "Bastos")] }
    });
    const page = await load("find-area", { fetch, slim: true });

    assert.ok(page.slim.length > 0, "slim-select is constructed when the switch is on");
    assert.ok(page.document.querySelector(".ss-main"), "the combobox is in place");
    await eventually(() => calls.some((call) => call.startsWith("NEIGHBORHOOD")), "the neighbourhoods were not loaded");
    assert.equal(
        calls.filter((call) => call.startsWith("CITY")).length, 0,
        "the combobox searches the server, it never lists every city"
    );
    assert.deepEqual(page.errors, []);
});
