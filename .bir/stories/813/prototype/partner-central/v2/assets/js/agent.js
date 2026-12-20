/*
 * Ndopify Partner Central — another agent's profile (static prototype): agent.html.
 * Loaded after partner-central.js (which only initialises the account menu here).
 * PROTOTYPE: the fixtures stand in for GET /v1/agents/{id} and the agent's published listings; ?id= picks one,
 * ?back= points the back link at the listing the agent came from, ?listings=unavailable shows the failed-read
 * alert with the « Annonces » heading (production renders that state server-side). Server calls are simulated.
 */
(function () {
    "use strict";

    // PROTOTYPE: agents, as GET /v1/agents/{id} would return them.
    var AGENTS = {
        "1001": {
            firstName: "Clarisse", lastName: "Mbarga", verified: true,
            agentType: "INDEPENDANT", city: "Douala",
            neighborhoods: ["Bonapriso", "Akwa", "Bonanjo"],
            joinedAt: "2023-03-14", whatsappNumber: "+237699123456",
            biography: "Démarcheur à Douala, je connais Bonapriso, Akwa et Bonanjo rue par rue. " +
                "J'accompagne les familles et les jeunes actifs de la recherche à la signature du bail, " +
                "avec des biens vérifiés et des visites organisées.",
            // PROTOTYPE: PUBLISHED only, newest first — what GET /v1/listings?agent-id={id} returns for another agent.
            // #721: each as its Listing card shows it — the generated title (short type, then the neighbourhood),
            // the facts (rooms, bathrooms, area), the short price (" / mois" on a rental), furnished, under offer
            // (ListingSummary.underOffer, the one badge a published listing can carry here) and the hero photo.
            listings: [
                {
                    id: 5001, title: "Appartement, Bonapriso", rooms: 2, bathrooms: 1, area: 80,
                    amount: "250K\u00A0FCFA", rental: true, furnished: true,
                    photo: "assets/images/listing-photo-1.svg"
                },
                {
                    id: 5002, title: "Maison, Bonanjo", rooms: 3, bathrooms: 2, area: 150,
                    amount: "400K\u00A0FCFA", rental: true, underOffer: true,
                    photo: "assets/images/listing-photo-2.svg"
                },
                {
                    id: 5003, title: "Villa, Kotto", rooms: 5, bathrooms: 4, area: 450,
                    amount: "85M\u00A0FCFA", rental: false, photo: null
                },
                {
                    id: 5004, title: "Appartement, Bonapriso", rooms: 3, bathrooms: 2, area: 95,
                    amount: "300K\u00A0FCFA", rental: true, photo: "assets/images/listing-photo-2.svg"
                },
                {
                    id: 5005, title: "Studio, Akwa", rooms: 1, bathrooms: 1, area: 28,
                    amount: "110K\u00A0FCFA", rental: true, furnished: true,
                    photo: "assets/images/listing-photo-1.svg"
                },
                {
                    id: 5006, title: "Maison, Bonanjo", rooms: 4, bathrooms: 3, area: 200,
                    amount: "450K\u00A0FCFA", rental: true, photo: "assets/images/listing-photo-3.svg"
                }
            ]
        },
        "1002": {
            firstName: "Paul", lastName: "Etame", verified: true,
            agentType: "REAL_ESTATE_AGENT", city: "Yaoundé",
            neighborhoods: ["Bastos", "Biyem-Assi"],
            joinedAt: "2024-09-02", whatsappNumber: null, biography: "",
            listings: []
        },
        // PROTOTYPE (#803): a long name, meta and many wrapping sector chips, with a WhatsApp number, to check the
        // hero (identity left, action right; own right-aligned row on phones) at 320, 390, 768 and 1440 px.
        "1003": {
            firstName: "Jean-Baptiste", lastName: "Fotso Mballa Nkoulou", verified: true,
            agentType: "REAL_ESTATE_AGENT", city: "Yaoundé",
            neighborhoods: ["Bastos", "Biyem-Assi", "Mendong", "Nkolbisson", "Emana", "Odza", "Mvog-Betsi"],
            joinedAt: "2021-11-08", whatsappNumber: "+237690123987",
            biography: "Agent immobilier à Yaoundé, je connais Bastos, Biyem-Assi et Mendong rue par rue. " +
                "J'accompagne les familles et les investisseurs de la recherche à la signature du bail.",
            listings: []
        }
    };

    var AGENT_TYPE_LABELS = {
        INDEPENDANT: "Démarcheur",
        REAL_ESTATE_AGENT: "Agent immobilier"
    };

    var SINCE_FORMAT = new Intl.DateTimeFormat("fr-FR", { month: "long", year: "numeric" });

    // The Listing card's icons (DESIGN.md › Listing card): the placeholder's house, the facts' bed, bath and area, and
    // the *Meublé* sofa — the shared fragments/listing-facts icons.
    function lineIcon(paths) {
        return '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"' +
            ' stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">' + paths + '</svg>';
    }

    var FACT_ICONS = {
        bed: lineIcon('<path d="M3 18v-5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v5"/><path d="M3 18h18"/>' +
            '<path d="M6 11V8a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v3"/>'),
        bath: lineIcon('<path d="M4 12h16v2a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4z"/><path d="M6 12V6a2 2 0 0 1 4 0"/>' +
            '<path d="m7 20-1 2m11-2 1 2"/>'),
        area: lineIcon('<rect x="4" y="4" width="16" height="16"/><path d="M9 4v5H4m11 11v-5h5"/>'),
        furnished: lineIcon('<path d="M5 11V8a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v3"/>' +
            '<path d="M4 11a2 2 0 0 0-2 2v3h20v-3a2 2 0 0 0-2-2 2 2 0 0 0-2 2v1H6v-1a2 2 0 0 0-2-2z"/>' +
            '<path d="M5 16v2m14-2v2"/>')
    };

    var HOUSE_ICON = '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"' +
        ' aria-hidden="true" focusable="false"><path d="M3 11 12 4l9 7"/><path d="M5 10v10h14V10"/>' +
        '<path d="M10 20v-6h4v6"/></svg>';

    var PAGE_SIZE = 3; // what the prototype shows per page

    // The agent and page currently rendered, for the pager.
    var current = { id: "1001", agent: null, page: 1 };

    function $(selector) {
        return document.querySelector(selector);
    }

    function $all(selector) {
        return Array.prototype.slice.call(document.querySelectorAll(selector));
    }

    function setText(selector, value) {
        var element = $(selector);
        if (element) element.textContent = value;
    }

    function show(selector, visible) {
        var element = $(selector);
        if (element) element.hidden = !visible;
    }

    function fullName(agent) {
        return [agent.firstName, agent.lastName].filter(function (part) {
            return part && part.trim();
        }).join(" ");
    }

    function initials(agent) {
        return ((agent.firstName || "").charAt(0) + (agent.lastName || "").charAt(0)).toUpperCase();
    }

    function formatSince(value) {
        if (!value) return "";
        var date = new Date(value + "T12:00:00");
        if (isNaN(date.getTime())) return "";
        return "Membre depuis " + SINCE_FORMAT.format(date);
    }

    function renderIdentity(agent) {
        var name = fullName(agent);
        setText("[data-agent-name]", name);
        setText("[data-agent-initials]", initials(agent));
        if (name) document.title = name + " — Ndopify Partner Central";

        var type = AGENT_TYPE_LABELS[agent.agentType] || "";
        setText("[data-agent-type]", type);
        show("[data-agent-type]", Boolean(type));

        var city = agent.city || "";
        setText("[data-agent-city]", city);
        show("[data-agent-city]", Boolean(city));
        show("[data-agent-place]", Boolean(city));
        show("[data-agent-dot]", Boolean(type) && Boolean(city));

        var since = formatSince(agent.joinedAt);
        setText("[data-agent-since]", since);
        show("[data-agent-since]", Boolean(since));
        show("[data-agent-verified]", Boolean(agent.verified));
    }

    function renderPhoto(agent) {
        var image = $("[data-agent-photo-image]");
        var initialsElement = $("[data-agent-initials]");
        if (!image || !initialsElement) return;
        if (!agent.photoUrl) {
            image.hidden = true;
            image.removeAttribute("src");
            initialsElement.hidden = false;
            return;
        }
        image.src = agent.photoUrl;
        image.alt = "";
        image.hidden = false;
        initialsElement.hidden = true;
    }

    function renderSectors(agent) {
        var sectors = $("[data-agent-sectors]");
        if (!sectors) return;
        var city = agent.city || "";
        var neighborhoods = agent.neighborhoods || [];
        sectors.hidden = !city && neighborhoods.length === 0;

        setText("[data-agent-sectors-city]", city);
        show("[data-agent-sectors-city]", Boolean(city));

        var chips = $("[data-agent-neighborhoods]");
        if (!chips) return;
        chips.textContent = "";
        neighborhoods.forEach(function (name) {
            var chip = document.createElement("span");
            chip.className = "agent-sectors__chip";
            chip.textContent = name;
            chips.appendChild(chip);
        });
    }

    // The profile page as it is shown now (its page, and the origin it was opened from), for a card's ?back=.
    function profileUrlOf() {
        var query = new URLSearchParams();
        query.set("id", current.id);
        if (current.page > 1) query.set("page", String(current.page));
        var back = new URLSearchParams(window.location.search).get("back");
        if (back) query.set("back", back);
        return "agent.html?" + query.toString();
    }

    // PROTOTYPE: the card opens NPC's listing page read-only, and its back link returns here.
    function listingUrlOf(listing) {
        return "listing.html?id=" + encodeURIComponent(listing.id) +
            "&back=" + encodeURIComponent(profileUrlOf());
    }

    function el(tag, className, text) {
        var node = document.createElement(tag);
        if (className) node.className = className;
        if (text != null) node.textContent = text;
        return node;
    }

    function plural(n, one, many) {
        return n + "\u00A0" + (n > 1 ? many : one);
    }

    // #721: one listing as the shared Listing card — the same markup agent.html renders for page 1 without JS.
    function listingItem(listing) {
        var item = document.createElement("li");
        var card = el("article", "listing-card");

        var media = el("div", "listing-card__media");
        if (listing.photo) {
            var img = document.createElement("img");
            img.src = listing.photo;
            img.alt = "";
            img.width = 360;
            img.height = 240;
            img.loading = "lazy";
            media.appendChild(img);
        } else {
            var placeholder = el("div", "listing-card__placeholder");
            placeholder.innerHTML = HOUSE_ICON;
            placeholder.appendChild(el("span", null, "Aucune photo"));
            media.appendChild(placeholder);
        }

        var body = el("div", "listing-card__body");
        var title = el("h3", "listing-card__title");
        var link = el("a", "listing-card__link");
        link.href = listingUrlOf(listing);
        link.appendChild(el("span", null, listing.title));
        link.appendChild(el("span", "visually-hidden", ", annonce n°\u00A0" + listing.id));
        title.appendChild(link);
        body.appendChild(title);

        var facts = [];
        if (listing.rooms) facts.push(["bed", plural(listing.rooms, "chambre", "chambres")]);
        if (listing.bathrooms) facts.push(["bath", plural(listing.bathrooms, "salle de bains", "salles de bains")]);
        if (listing.area) facts.push(["area", listing.area + "\u00A0m\u00B2"]);
        if (facts.length) {
            var list = el("ul", "listing-facts");
            facts.forEach(function (fact) {
                var li = document.createElement("li");
                li.innerHTML = FACT_ICONS[fact[0]];
                li.appendChild(el("strong", null, fact[1]));
                list.appendChild(li);
            });
            body.appendChild(list);
        }

        var aside = el("div", "listing-card__aside");
        var price = el("p", "listing-card__price");
        price.appendChild(el("strong", null, listing.amount));
        if (listing.rental) price.appendChild(el("span", null, " / mois"));
        aside.appendChild(price);
        if (listing.furnished && listing.rental) {
            var furnished = el("p", "listing-card__furnished");
            furnished.innerHTML = FACT_ICONS.furnished;
            furnished.appendChild(el("span", null, "Meublé"));
            aside.appendChild(furnished);
        }
        // A published listing has no badge; under offer, *Sous offre* (ListingRules' success tone).
        if (listing.underOffer) aside.appendChild(el("span", "status-tag status-tag--success", "Sous offre"));

        card.appendChild(media);
        card.appendChild(body);
        card.appendChild(aside);
        item.appendChild(card);
        return item;
    }

    function listingsUrl(id, page) {
        var params = new URLSearchParams(window.location.search);
        params.set("id", id);
        params.set("page", page);
        return "agent.html?" + params.toString() + "#listings";
    }

    // The URL follows the pager; file:// may refuse history changes, so the page keeps working either way.
    function rememberPage(url, replace) {
        try {
            if (replace) {
                window.history.replaceState({ page: current.page }, "", url);
            } else {
                window.history.pushState({ page: current.page }, "", url);
            }
        } catch (e) {
            /* ignore */
        }
    }

    function setPagerLink(selector, enabled, id, page) {
        var link = $(selector);
        if (!link) return;
        if (!enabled) {
            link.setAttribute("aria-disabled", "true");
            link.removeAttribute("href");
            link.removeAttribute("data-listings-target");
            return;
        }
        link.removeAttribute("aria-disabled");
        link.setAttribute("href", listingsUrl(id, page));
        link.setAttribute("data-listings-target", page);
    }

    function renderListings(agent, id, requestedPage) {
        var section = $("[data-agent-listings]");
        var list = $("[data-agent-listings-list]");
        var pager = $("[data-agent-pagination]");
        if (!section || !list || !pager) return 1;
        var listings = agent.listings || [];
        // PROTOTYPE: production renders its listingsUnavailable alert server-side when the read failed; the empty
        // result after a successful read keeps the section absent.
        var unavailable = new URLSearchParams(window.location.search).get("listings") === "unavailable";
        section.hidden = listings.length === 0 && !unavailable;
        show("[data-agent-listings-unavailable]", unavailable);
        list.hidden = unavailable;
        list.textContent = "";
        if (unavailable || !listings.length) {
            pager.hidden = true;
            return 1;
        }
        var pages = Math.ceil(listings.length / PAGE_SIZE);
        var page = Math.min(Math.max(requestedPage || 1, 1), pages);
        // Before the items: each card's ?back= carries the page being shown.
        current.page = page;
        var start = (page - 1) * PAGE_SIZE;
        listings.slice(start, start + PAGE_SIZE).forEach(function (listing) {
            list.appendChild(listingItem(listing));
        });
        pager.hidden = pages <= 1;
        setText("[data-listings-page]", page);
        setText("[data-listings-pages]", pages);
        setPagerLink("[data-listings-prev]", page > 1, id, page - 1);
        setPagerLink("[data-listings-next]", page < pages, id, page + 1);
        return page;
    }

    function goToListingsPage(page) {
        if (!current.agent) return;
        current.page = renderListings(current.agent, current.id, page);
        rememberPage(listingsUrl(current.id, current.page), false);
        var section = $("[data-agent-listings]");
        if (section) section.scrollIntoView({ block: "start" });
        var status = $("[data-listings-status]");
        var pages = $("[data-listings-pages]");
        if (status && pages) status.textContent = "Page " + current.page + " sur " + pages.textContent;
    }

    function initListingsPager() {
        $all("[data-listings-prev], [data-listings-next]").forEach(function (link) {
            link.addEventListener("click", function (event) {
                if (link.getAttribute("aria-disabled") === "true") {
                    event.preventDefault();
                    return;
                }
                var target = parseInt(link.getAttribute("data-listings-target"), 10);
                if (!target) return;
                event.preventDefault();
                goToListingsPage(target);
            });
        });
        window.addEventListener("popstate", function () {
            if (!current.agent) return;
            var page = parseInt(new URLSearchParams(window.location.search).get("page"), 10) || 1;
            current.page = renderListings(current.agent, current.id, page);
        });
    }

    function renderAbout(agent) {
        var biography = (agent.biography || "").trim();
        setText("[data-agent-bio]", biography);
        show("[data-agent-about]", Boolean(biography));
    }

    function renderContact(agent) {
        var link = $("[data-agent-whatsapp]");
        if (!link) return;
        var digits = (agent.whatsappNumber || "").replace(/\D/g, "");
        link.hidden = !digits;
        if (!digits) {
            link.removeAttribute("href");
            return;
        }
        link.href = "https://wa.me/" + digits;
    }

    function renderAgent(agent, id, requestedPage) {
        renderIdentity(agent);
        renderPhoto(agent);
        renderSectors(agent);
        current.page = renderListings(agent, id, requestedPage);
        renderAbout(agent);
        renderContact(agent);
    }

    // The link that brought the agent here (a listing, once co-brokerage ships): relative URLs only.
    function initBackLink() {
        var link = $("[data-back-link]");
        if (!link) return;
        var back = new URLSearchParams(window.location.search).get("back");
        if (!back || back.indexOf(":") !== -1 || back.indexOf("//") === 0 || back.indexOf("\\") !== -1) return;
        link.href = back;
        // #754: the short label names the origin (production's AgentProfileController.BACK_TO_LISTING).
        link.textContent = "← Annonce";
    }

    document.addEventListener("DOMContentLoaded", function () {
        var page = $("[data-agent]");
        if (!page) return;
        initBackLink();

        var params = new URLSearchParams(window.location.search);
        var id = params.get("id") || "1001";
        var agent = Object.prototype.hasOwnProperty.call(AGENTS, id) ? AGENTS[id] : null;
        if (!agent) {
            page.hidden = true;
            show("[data-agent-missing]", true);
            return;
        }
        current.id = id;
        current.agent = agent;
        var requested = parseInt(params.get("page"), 10) || 1;
        renderAgent(agent, id, requested);
        if (requested !== current.page) {
            rememberPage(listingsUrl(id, current.page), true);
        }
        initListingsPager();
    });
})();
