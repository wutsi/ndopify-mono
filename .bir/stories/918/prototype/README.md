# Story 918 — prototype: show and make an own Buyer's Offer from its Proposal card on the Listing mandate

Baseline: copied from `docs/prototype/partner-central/v2/` — `mandate.html` (the Listing and Search mandate page, with
this story's delta), `offer/new.html`, `offer/show.html`, `offer/received.html` (the new-Offer form, the Offer page and
the received-Offer page, with this story's `back` origin delta), `assets/` (the stylesheets, scripts and images they
load, `assets/js/partner-central.js` with this story's delta) and the rest of the pages as unchanged copies. The
repository baseline stays as it is: this record is the story's reference for the change. Review index with every state
and its URL: `index.html`. Design note: this file (browser copy: `readme.html`).

## Delta — Partner Central

- `partner-central/mandate.html`: the shared Listing Proposal card's Offer box keeps its `data-match-offer-*` hooks and
  `data-proposal-offer-send` CTA, and the CTA also carries `data-proposal-offer-cta` so the same shipped
  `.match-fragment__cta` can serve *Ouvrir et transmettre* or *Faire une offre* (the shipped
  `fragments/match-offer-line` pattern, no new component, variant, token or CSS). The script query string is bumped.
- `partner-central/assets/js/partner-central.js`:
  - **Own Buyer read.** `ownBuyerOf` identifies a Proposal card whose Buyer is the signed-in agent's own (not
    `otherAgent`, and whose `mandateId` is a Search mandate owned by the agent). For an own Buyer, `ownSearchOffers` /
    `newestOwnOffer` read the Buyer's newest Offer from the Search mandate's thread — open first, else the newest
    ended one, like the Match card on the Search mandate — instead of the listing's received offer; the
    `?state=fall-through` display offer is honoured through `endedOffer`. `?offers=unavailable` hides every Offer
    box and leaves the existing *Offres indisponibles* warning, never *Aucune offre*.
  - **Offer box presentation.** `WITH_AGENT` (and legacy `SUBMITTED`, read as the same state) keeps the listing
    side's presentation: number linked to `offer/received.html?id=<offer>&state=to-send&back=<card anchor>`, badge
    *À transmettre* `warning`, and *Ouvrir et transmettre* on an active Listing mandate (none on an ended one, link
    kept). Every other state links `offer/show.html?id=<offer>&back=<card anchor>` (plus `&state=sans-suite` for a
    fall-through) with A's own badge from `proposalOwnOfferTag` (*Brouillon*, *Attente client*, *À transmettre* for
    `BUYER_SIGNED`, *Refusée par votre client*, *Refusée*, *Retirée*, *Expirée*, *Chez le propriétaire*, *Acceptée*,
    *Clôturée*, *Annulée*), compact price (`offerAmount(offer, true)`) and `matchOfferDateText` date. An eligible own
    Buyer with no Offer shows the empty `.match-fragment--empty` *Aucune offre* head and *Faire une offre*; without
    eligibility and without an Offer the box stays hidden (never *Aucune offre*); a re-offerable ended Offer keeps
    its filled box and adds *Faire une offre*.
  - **Eligibility.** `ownOfferAllowed` offers *Faire une offre* only when the Listing mandate is `APPROVED` (not
    under offer, including `?offers=under-offer`), the Listing is `PUBLISHED` and not under offer
    (`listing.underOffer`), the Buyer's Search mandate is `APPROVED`, the searched Match is accepted, and the Buyer
    has no Offer or only a re-offerable ended Offer (`ownOfferReofferable`: buyer refused, owner refused, expired,
    withdrawn or an accepted deal fallen through). Hidden on a closed/cancelled Listing mandate, a non-approved
    Search mandate, a non-accepted Match, an open Offer, a closed-by-acceptance Offer or an accepted-and-closed Offer.
  - **Grouping.** `proposalGroupOf` uses the own Offer's state for an own Buyer card (requested Visit still first):
    draft, buyer signed, re-offerable ended or fall-through -> *À faire*; awaiting buyer, with the Listing's agent,
    with the owner or closed by another acceptance -> *En attente*; accepted (`OWNER_APPROVED`, not ended) ->
    *Sous offre*. Another agent's Buyer and legacy own clients keep today's listing grouping; a refused/expired
    Proposal stays in *Terminés*.
  - **Return origin.** *Faire une offre* opens `offer/new.html?mandate=<buyer-search>&match=<search-match>&back=<encoded
    mandate.html?id=<listing>&...#proposal-<id>-title>`. `initOfferNew` reads the same-origin `back` with `backOrigin`
    (the #765 convention): the form's back link and *Annuler*, its locked views' links and the Offer page opened after
    a draft is saved carry the origin; a missing or foreign origin keeps the Search mandate's Match cards. In
    `initOfferShow`, the back link, *Modifier*, *Envoyer au client*, *Faire une nouvelle offre*, *Ouvrir l'offre
    reçue*, the blocked-send link, the close refusals' links and draft deletion (`&offer=deleted` inserted before the
    card anchor) keep the origin; without one they keep today's Search mandate destinations. The mandate page's
    `offer=deleted` flash keeps its anchor hash. `initReceivedOffer` treats an offer whose Listing mandate and Search
    mandate both belong to the agent as own inventory (no buyer's-agent row).
  - **Fixtures.** Search mandate 208 gains own offer 8060 for the existing card 2081 (Search mandate `ASSIGNED`: the
    Offer shows, no *Faire une offre*). Search mandates 241–251, Matches 9401–9411, Offers 8061–8071 and Proposals
    2131–2141 on Listing mandate 203 cover the own-Buyer Offer states: with agent, awaiting buyer, buyer signed,
    with owner, accepted, owner refused, buyer refused, expired, withdrawn, closed by another acceptance and
    accepted-and-closed. Listing 501's activity figures are pinned in `LISTING_STATS_SAMPLES` to the baseline values
    so the added review cards change no existing activity line.
- `partner-central/offer/new.html`, `partner-central/offer/show.html`, `partner-central/offer/received.html`: only
  the `partner-central.js` query string is bumped; the pages, fields, validation and actions are unchanged (the
  script handles the origin). `partner-central/offer/received.html` is the target of the own `WITH_AGENT` link.
- Every other page and asset under `partner-central/`: baseline copies, unchanged; `partner-central/README.md` is not
  copied (the baseline record stays at `docs/prototype/partner-central/v2/README.md`).
- `README.md`, `index.html`: this note and the review index.

## Journey and states (UX-1, UX-2)

- **Audience and flow.** The signed-in Agent on a Listing mandate page in Partner Central, in *Suivi des
  correspondances*. The module journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
  revision 2026-10-11) fixes the audience — field agents on Android phones, short French sentences in the vouvoiement,
  core fear of being bypassed — but maps onboarding only; the Listing Proposal history flow is the baseline's
  (#738, #741, #862). The flow this story adds: Listing mandate page → *Suivi des correspondances* → an own Buyer's
  Proposal card shows the Buyer's newest Offer (or *Aucune offre*) → the Offer number opens its Offer page (or the
  received Offer page while it waits with the Listing's agent) → *Faire une offre* opens the existing new-Offer form
  for the Buyer's Search mandate and accepted Match with the Proposal card as origin → saving a draft opens the Offer
  page, whose back link, actions and draft deletion return to that same Proposal card; a missing or foreign origin
  falls back to the Buyer's Search mandate's Match cards.
- **Emotional risk points.**
  1. *One Offer state in one place:* an own Buyer's Offer lives in the Buyer's Search mandate thread, not in another
     agent's received offers; the Listing card now reads that same thread as the Search mandate's Match card, so the
     Agent sees the true next step (draft, awaiting buyer, with agent, with owner, accepted, refused, expired...).
  2. *Losing the place:* making or re-making an Offer from the Listing mandate returns to the same Proposal card, not
     to the Buyer's Search mandate; the card anchor is the origin everywhere (back link, *Annuler*, Offer page,
     draft deletion).
  3. *A dead-end action:* *Faire une offre* is absent on an under-offer, unpublished, ended or otherwise ineligible
     Listing mandate, and on an open, closed-by-acceptance or accepted-and-closed Offer; a failed offers read says so
     instead of reading *Aucune offre*.
  4. *Acting for someone else:* another agent's Buyer keeps its unchanged card, its received-offer presentation and
     its *Ouvrir et transmettre*; it never gets an empty Offer box or *Faire une offre*.
  5. *Ended history mistaken for work:* a closed or cancelled Listing mandate shows the own Buyer's newest Offer
     read-only with its link, no *Faire une offre* and no *Ouvrir et transmettre*, and keeps accepted/refused
     Proposals only.
  6. *Breaking the rest of the page:* the Visit block, *Aucune visite* / *Planifier une visite* (#862), another
     agent's Buyer cards, the Search mandate's Match cards, the Offer form/Offer page fields, validation and actions,
     and the rest of the Listing mandate page are unchanged.
- **States covered.**
  - Own Buyer's newest Offer in every state other than `WITH_AGENT` (AC1): Listing mandate 203 / Listing 501
    `PUBLISHED` — 2041 draft (offer 8002), 2132 awaiting buyer (8062), 2133 buyer signed (8063), 2134 with owner
    (8064), 2135 accepted (8065), 2136 owner refused (8066), 2137 buyer refused (8067), 2138 expired (8068), 2139
    withdrawn (8069), 2140 closed by another acceptance (8070), 2141 accepted-and-closed (8071), 2081 refused
    (8060, Search mandate 208 `ASSIGNED`).
  - `WITH_AGENT` listing-side presentation (AC2): 2131 (8061) on 203 and 3041 (8020, legacy `SUBMITTED`) on 301,
    active mandates with the received-offer link and *Ouvrir et transmettre*; 20 (8051) on cancelled 319 read-only
    without the CTA but with the link.
  - Empty and *Faire une offre* (AC3): 2061 (Search mandate 206 / Match 9308) on 203 and 3031 (303 / 9301) on 301 —
    *Aucune offre* + *Faire une offre*; re-offerable ended Offers 2136–2139 + *Faire une offre*; fall-through 2041
    under `&state=fall-through`; open, closed-by-acceptance, accepted-and-closed and refused-outside-eligibility
    cards without *Faire une offre*.
  - Return flow (AC4): `offer/new.html` from 2061 with a valid origin, without one and with a foreign one; draft save
    → `offer/show.html` with the origin; *Modifier*, *Envoyer au client*, *Faire une nouvelle offre*, the blocked
    send and draft deletion (`&offer=deleted`) back to the card; the Offer page 8066 and received page 8061 from the
    card, and received page 8051 read-only on ended 319.
  - Grouping (AC5): requested Visit first (2041 *À confirmer*), *À faire* (2041 draft requested aside, 2081, 2133,
    2136–2139, fall-through 2041), *En attente* (2131, 2132, 2134, 2140), *Sous offre* (2135), *Intéressés* (2061
    with no Offer, 2141 accepted-and-closed), *Terminés* (existing refused/expired Proposals), *Visites à venir*
    (existing confirmed/hosted visits).
  - Another agent's Buyer unchanged (AC6): 2033 (offer 8010 *À transmettre* + *Ouvrir et transmettre* and received
    link to `#proposals-title`), 2044, 2102, 2103, 2104, 3022; legacy 2071 keeps its received box and *En attente*.
  - Ineligible cards and failed read (AC7): `&offers=under-offer`, `?listing=underoffer`, `?listing=draft` (also
    `rejected`, `sent`, `verified`, `closed`, `unavailable`), 2081 (Search mandate not `APPROVED`), 2101 and other
    non-accepted Proposals (no box), `&offers=unavailable` (warning, no box, never *Aucune offre*).
  - Ended Listing mandates (AC8): `id=314` (`CLOSED`, own 9020 offer 8007 *Acceptée*, read-only link to its Offer
    page, no CTA) and `id=319` (`CANCELLED`, own 19 offer 8050 *Expirée*, own 20 offer 8051 *À transmettre* with
    received link, no CTA), accepted/refused history only, slim *Offres reçues* unchanged on 314.
  - Unchanged comparison (AC9): Search mandate `id=204` (and `id=304`) Match cards and grouping, `id=301` another
    agent's Buyer and sale sample, `mandate/visit.html` schedule page from 2061, `partner-central/index.html` home;
    production renders the cards and origin server-side, no JavaScript is required; the prototype keeps its baseline
    script-rendered cards. Loading: none new — the pages are server-rendered; the prototype's cards are its existing
    script-rendered baseline.
  - Widths: 390 px (the design), 768 px and 1440 px.
- **Walk-through (UX-5).** The confused first-timer reads the same Offer vocabulary as the Search mandate's Match
  card (*Aucune offre*, *Brouillon*, *À transmettre*, *Acceptée*...), with the listing-side *À transmettre* wording
  where the Listing's agent is the one to transmit. The keyboard and screen-reader user finds each Offer box's title
  link, state badge and one CTA in reading order inside the Proposal card labelled by the Buyer's name; hidden boxes
  are not focusable and the empty *Aucune offre* is exposed only with *Faire une offre*. The distracted mobile user
  gets the shipped stacked `.match-fragment` (CTA row below at 390 px) and no horizontal scroll. The agent of
  another Buyer, and an ended mandate, show no New-Offer control; a foreign `back` is ignored. Nothing in the map's
  baseline disagrees with this prototype.

## Decisions and assumptions

- **Decisions recorded: 8.**
  1. *Own Buyer definition:* a Proposal card not another agent's whose `mandateId` is a Search mandate owned by the
     signed-in agent; fixtures 2071 and 2091 point to landlord mandates 207 and 209 and stay on the existing
     listing-side path (2071 keeps its received-offer box, no *Faire une offre*).
  2. *Legacy status reading:* `SUBMITTED` = `WITH_AGENT` (so 3041's offer 8020 shows the received page and *Ouvrir et
     transmettre*), `PENDING_OWNER` = `WITH_OWNER`, `PENDING_BUYER` = `AWAITING_BUYER`, `REJECTED` = `OWNER_REFUSED`;
     legacy `ACCEPTED` (closed deal 8007 on 314) stays in the listing's existing group (*Intéressés*), as an
     accepted-and-closed Offer is not *Sous offre*.
  3. *No-Offer grouping:* an own Buyer with no Offer keeps today's listing group (*Intéressés* when accepted without a
     Visit); the decision's grouping table maps an Offer's states, while the empty box and *Faire une offre* show.
  4. *Ordering inside a group* stays the listing's newest answer/sent date (no Match score on a Proposal row).
  5. *Card origin anchor:* an own Buyer's offer links and return origins use `#proposal-<id>-title`; another agent's
     Buyer keeps `#proposals-title`.
  6. *Active mandate CTA:* on an active (`APPROVED` or `UNDER_OFFER`) Listing mandate, an own `WITH_AGENT` Offer keeps
     *Ouvrir et transmettre* (under offer included); an ended mandate shows neither CTA.
  7. *Receipt and stats fixtures:* new synthetic Offers use `selfB: false` so they do not change the existing listing
     stats or received thread; the received page treats an Offer whose Listing and Search mandates both belong to
     the agent as own inventory (no buyer's-agent row); listing 501's activity fixtures are pinned to their baseline
     figures so the added review cards leave the mandate page, home card and listing page lines unchanged.
  8. *Non-approved Search mandate with an Offer:* an own Offer in a re-offerable ended state whose Search mandate is
     not `APPROVED` (2081) still groups *À faire* by its Offer state but has no *Faire une offre*.
- **No design-system question (DS-2):** no new component, variant, token or CSS; the shipped
  `.match__offer.match-fragment`, `.match-fragment--empty`, `.match-fragment__body/__head/__icon/__title/__facts/__cta`,
  `btn btn--secondary btn--compact`, status pills, the existing mandate/offer flash and the #765 `backOrigin` /
  `withBack` convention are reused.
- **Production port:** `partner-central` only; the own-Buyer Offers are read from each Buyer's Search mandate thread
  like the Match card; the Listing page renders the same boxes and origin server-side so the flow works without
  JavaScript. `?offers=under-offer`, `?listing=underoffer`, `?listing=draft…`, `?state=fall-through` and
  `?offers=unavailable` are existing review switches, not routes.
- **Fixtures are synthetic (PRIV-19):** Search mandates 241–251, Matches 9401–9411, Offers 8061–8071, Proposals
  2131–2141 and 208's offer 8060; all existing clients, agents and other offers are the baseline samples.

## Critique (UX-4) — 390, 768 and 1440 px

- **Renders.** Real Playwright Chromium renders at 390×844, 768×1024 and 1440×900 (JavaScript on) for
  `partner-central/mandate.html?id=203&listing=published`, `id=301&listing=published`, `id=319`, `id=314`,
  `&offers=unavailable`, `&offers=under-offer`, `?listing=underoffer`, `?listing=draft`, `?state=fall-through`,
  `partner-central/offer/new.html` with and without a valid origin, `partner-central/offer/show.html?id=8066&back=…`,
  `partner-central/offer/received.html?id=8061&state=to-send&back=…` and `id=8051…`, plus the review index at 390, 768
  and 1440 px. No page error, no console error, and no horizontal scroll (`scrollWidth == clientWidth`) on the page
  and the section at every width; the Offer fragment is one body row with the CTA row below at 390 px and the CTA in
  the right column at 768/1440 px; the *Faire une offre* and *Ouvrir et transmettre* CTAs are 44 px high and keep their
  accessible names (*Ouvrir et transmettre l'offre n° OFF-…*). Screenshots and logs are in `/tmp/designer-918/`,
  outside the tree.
- **Detector.** `impeccable detect` on the rendered pages at the three widths returns only the standing project
  findings: Montserrat as the brand face (`typography.body-md`) and, on the offer pages, the brand primary button's
  white on `--primary` at 4.1:1 (DESIGN.md's `button-primary`, not a silent fix). On `index.html` it adds only
  advisories for the English record prose (the em-dash density and a few one-word last lines, as #898's index). They
  stand: a story prototype does not change a design-system token (DS-1, DS-5), and none names the changed Offer
  fragment or the review index. After the folder move under `partner-central/` every URL was re-rendered at 390 and
  1440 px: no broken asset, no console error, no horizontal scroll; `index.html` renders cleanly at 390, 768 and
  1440 px.
- **Walk-through (UX-5).** Sam (keyboard / screen reader): the Offer number link, badge and CTA sit in reading order
  in the card labelled by the Buyer's name; hidden fragments are not focusable; the empty *Aucune offre* is exposed
  only with its *Faire une offre*. Casey (phone): the shipped `.match-fragment` stacks the CTA below the body, one
  card column, no hover-only state. Riley (another agent's Buyer and an ended mandate keep their cards; a missing or
  foreign `back` is rejected; a failed offers read shows the warning and no empty box). Jordan (same *Aucune offre* +
  *Faire une offre* wording as the Search mandate's Match card and the Offer page's own badge on both mandates; the
  listing-side *À transmettre* wording is kept where the Listing's agent is the one to transmit).
- **Findings fixed.** None: no new visual finding was introduced by the delta; the shipped fragment layout and tokens
  were reused unchanged. **Left standing:** the brand findings above.

## Review URLs — one URL per state

The review index is `index.html`; every link below is listed there with what to look at. All paths are relative to
this story prototype root; existing review switches are `&offers=unavailable`, `&offers=under-offer`,
`?listing=underoffer`, `?listing=draft`, `&state=fall-through`.

| URL | State |
|---|---|
| `partner-central/mandate.html?id=203&listing=published` | Active rental Listing mandate, Listing 501 `PUBLISHED`: 2041 *À confirmer* (requested Visit) + offer 8002 *Brouillon*; 2061 empty *Aucune offre* + *Faire une offre* (`offer/new.html?mandate=206&match=9308&back=…`) and *Planifier une visite*; 2081 offer 8060 *Refusée* (Search mandate 208 `ASSIGNED`: no *Faire une offre*), grouped *À faire*; 2131 offer 8061 with *À transmettre*, received page link and *Ouvrir et transmettre*, grouped *En attente*; 2132 offer 8062 *Attente client* (en attente); 2133 offer 8063 *À transmettre* (buyer signed, no CTA, *À faire*); 2134 offer 8064 *Chez le propriétaire* (en attente); 2135 offer 8065 *Acceptée* (*Sous offre*, no CTA); 2136 offer 8066 *Refusée* + *Faire une offre* (*À faire*); 2137 offer 8067 *Refusée par votre client* + *Faire une offre*; 2138 offer 8068 *Expirée* + *Faire une offre*; 2139 offer 8069 *Retirée* + *Faire une offre*; 2140 offer 8070 *Refusée* (closed by acceptance, no CTA, *En attente*); 2141 offer 8071 *Clôturée* (accepted and closed, no CTA, *Intéressés*). Another agent's Buyers unchanged: 2033 keeps offer 8010 *À transmettre* + *Ouvrir et transmettre* (*À faire*); 2044, 2102, 2103, 2104 unchanged; legacy 2071 keeps its received box and *En attente*; refused/expired proposals and *Terminés* unchanged; activity line unchanged (*128 vues · 6 intéressés · 3 visites · 2 offres*). |
| `partner-central/mandate.html?id=301&listing=published` | Active sale Listing mandate, Listing 601 `PUBLISHED`: 3031 empty *Aucune offre* + *Faire une offre* (sale); 3041 own offer 8020 waiting with the Listing's agent (received page with *state=to-send*, *À transmettre*, *Ouvrir et transmettre*; grouped *En attente*); 3022 another agent's Buyer unchanged (no Offer box, no CTA). |
| `partner-central/mandate.html?id=203&listing=published&state=fall-through` | Fall-through sample: 2041's offer 8002 reads *Annulée* with *Sans suite le …*, *Faire une offre* again, grouped *À faire*. |
| `partner-central/mandate.html?id=203&listing=published&offers=unavailable` | Failed offers read: *Offres indisponibles* warning, cards stay, no Offer box on any card, never *Aucune offre*, no *Faire une offre*. |
| `partner-central/mandate.html?id=203&listing=published&offers=under-offer` | Listing mandate `UNDER_OFFER` (active): no *Faire une offre* anywhere (2061 shows no empty box; 2136–2139 keep their filled box without CTA); 2131 keeps *Ouvrir et transmettre* (active mandate). |
| `partner-central/mandate.html?id=203&listing=underoffer` | Listing `PUBLISHED` under offer: no *Faire une offre* anywhere; 2136–2139 keep their filled box without CTA; 2061 shows no empty box. |
| `partner-central/mandate.html?id=203&listing=draft` (also `rejected`, `sent`, `verified`, `closed`, `unavailable`) | Listing not `PUBLISHED`: no *Faire une offre* anywhere; existing offers still show; 2061's empty box is hidden. |
| `partner-central/mandate.html?id=203` | Listing mandate without a listing: no *Suivi des correspondances* section (unchanged). |
| `partner-central/mandate.html?id=203&listing=published&proposals=none` (also `&proposals=unanswered`) | Existing empty and proposed/expired-only states unchanged. |
| `partner-central/mandate.html?id=314` | `CLOSED` Listing mandate (Listing 4025): own Buyer 9020 shows offer 8007 *Acceptée* read-only, linked `offer/show.html?id=8007&back=mandate.html%3Fid%3D314%23proposal-9020-title`, no *Faire une offre* nor *Ouvrir et transmettre*; history stays accepted/refused only; slim *Offres reçues* unchanged. |
| `partner-central/mandate.html?id=319` | `CANCELLED` Listing mandate (Listing 14): own 19 shows offer 8050 *Expirée* linked to its Offer page (requested Visit keeps it in *À confirmer*), own 20 shows offer 8051 *À transmettre* linked `offer/received.html?id=8051&state=to-send&back=mandate.html%3Fid%3D319%23proposal-20-title` in *En attente*; neither CTA renders; 21 another agent's Buyer unchanged; 22 refused; history accepted/refused only. |
| `partner-central/mandate.html?id=204` (also `id=304`) | Search mandate side unchanged: Match cards, offers, grouping and *Faire une offre* links unchanged (`18 biens · 14 intéressés · 3 visites · 18 offres` on 204). |
| `partner-central/mandate/visit.html?id=206&match=9308&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2061-title` | Unchanged schedule page opened from Proposal card 2061 (*Planifier une visite*): Property *Appartement · 3 chambres — annonce n° 501* preselected; *← Mandat* and *Annuler* return to the Proposal card. |
| `partner-central/offer/new.html?mandate=206&match=9308&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2061-title` | New-Offer form opened from Proposal card 2061: *← Suivi des correspondances* and *Annuler* lead to `../mandate.html?id=203&listing=published#proposal-2061-title`; saving the draft opens `offer/show.html?id=<new>&outcome=draft&back=…` whose *← Mandat*, *Modifier*, *Envoyer au client* and *Faire une nouvelle offre* keep the card origin; deleting the draft returns to `../mandate.html?id=203&listing=published&offer=deleted#proposal-2061-title` with the *Brouillon supprimé…* flash and the card *Aucune offre* + *Faire une offre*. |
| `partner-central/offer/new.html?mandate=206&match=9308` and `…&back=https%3A%2F%2Fevil.example%2F` | Missing or foreign origin: today's fallback, back and *Annuler* to `../mandate.html?id=206#matches-title` (the Buyer's Search mandate's Match cards); saving opens the Offer page back to that Search mandate. |
| `partner-central/offer/show.html?id=8066&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2136-title` | Own ended Offer page (owner refused): *← Mandat* to Proposal card 2136; *Faire une nouvelle offre* keeps the card origin (`new.html?mandate=246&match=9406&back=…`); the page's own fields and actions are unchanged. |
| `partner-central/offer/received.html?id=8061&state=to-send&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2131-title` | Own `WITH_AGENT` received Offer: *← Offres reçues* to Proposal card 2131, *Transmettre au propriétaire* on the active Listing mandate, no buyer's-agent row (own inventory). |
| `partner-central/offer/received.html?id=8051&state=to-send&back=mandate.html%3Fid%3D319%23proposal-20-title` | Ended Listing mandate's received Offer: read-only (#779), no transmission action, back to Proposal card 20. |
| `index.html` | This story's review index: every state above with its URL and what to look at (English record page, `lang="en"`, styled with the Partner Central tokens). |
