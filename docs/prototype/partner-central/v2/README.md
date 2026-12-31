# ndopify-partner-central — v2 prototype: property sales

Partner Central's prototype with property sales next to rentals. A full copy of `../` (the current prototype, left as
is), then changed. It goes with the public site's v2 prototype (`docs/prototype/web/v2/`), whose
*Acheter* and *Vendre* pages link to the wizards here with `?type=SALE`. Never serve this folder, and never delete or
"clean up" anything in it.

Ndopify matches a customer with a verified agent through a mandate; sales add two mandates, not a catalogue:

| Customer | Mandate | Entry |
|---|---|---|
| Buyer | SEARCH · SALE | `find-property.html?type=SALE` |
| Seller | LISTING · SALE | `offer-property.html?type=SALE` |

The DTOs already carry `listingType` (`SALE` / `RENTAL`) and `PeriodicityType.NONE`. Every verified agent handles
rentals and sales (decided 2026-11-22): no mandate is filtered on a specialisation, and no page asks for one.

## Changes from the current prototype

| Page | Change |
|---|---|
| `find-property.html` (*Trouver un bien*) | Step 1 asks *Vous souhaitez : Louer / Acheter* (`listingType`, required, preselected from `?type=`). For a purchase: no *Chambre*, *Terrain* offered under both *Résidentiel* and *Commercial* (no rooms asked; its surface required), no furniture question, *Budget total* in FCFA (periodicity `NONE`, at least 1 000 000 FCFA), *Quand souhaitez-vous acheter ?* (same `MovingPeriod` values), the financing (*Comptant* / *Prêt bancaire* / *Transfert depuis l'étranger* / *Pas encore décidé*, required, review *Financement*; a rental sends none) and, for a *Terrain* purchase only, *Quels documents exigez-vous ?* (three documents, optional: *Titre foncier* / *Plan de bornage* / *Certificat de propriété*, review *Documents exigés*) and, as the budget is typed, the implied price per m² (display only, nothing stored); review *Achat, usage …* / *Achat prévu*. The sale reassurance names a verified agent of the area, not a sale specialist. |
| `offer-property.html` (*Proposer un bien*) | Step 1 asks *Mettre en location / Vendre*, preselected from `?type=`. For a sale: *Prix de vente souhaité* in FCFA (periodicity `NONE`, at least 1 000 000 FCFA), no advance, deposit or furniture (sent as null), no *Chambre*, *Terrain* under both *Résidentiel* and *Commercial*; *Disponible à partir du* kept. A sale of a *Terrain* asks its *Document de propriété* (*Titre foncier* / *Plan de bornage* / *Certificat de propriété*, optional and several, review *Document de propriété*; sent only for a SALE · LAND, none is a valid answer). A sale of a *Terrain* also shows, as its surface is typed, the implied price per m² (asking price ÷ surface, rounded to the nearest 100 FCFA, display only, never stored). Rental/sale wordings are `data-for="RENTAL"` / `data-for="SALE"` pairs. *Quitter* and the confirmation go to the public site's `/owner/sell` for a sale, `/owner` for a rental. |
| `offer-property.html` (*Proposer un bien*, #273) | The sale's *Caractéristiques* step no longer blocks a *Terrain* nor loses its documents. #304 removed the old preview: no follow-up question — rooms, furniture, parking/places, surface, a building's counts — shows until a type is chosen, and *Document de propriété* is shown for every sale from the step's first render; a chosen *Terrain* asks its surface and keeps the documents, another type asks its own questions and the documents stay. A sold *Terrain* labels the surface *Surface du terrain estimée* and, once a surface is typed, shows *Soit ≈ 56,3K FCFA/m² pour 800 m²* (asking price ÷ surface, rounded to the nearest 100, display only). Its review's *Conditions* reads the total price short (*45M FCFA*, no " par mois"), then — for a land sale only — the same rate line. The rate reads short like every displayed amount (#292), with the tenant's currency in production (FCFA in this prototype); the surface stays a grouped count. Without its surface, a land sale's step says *Indiquez la surface du terrain.* Land stays sale-only here: the rental offering is unchanged. The project pill next to the step count and under the confirmation's title belongs to #278 (see its row). |
| `find-property.html`, `offer-property.html`, `mandate/edit.html` (#275) | Land is sold or bought, never let: both wizards offer *Terrain* under neither use when *Louer* / *Mettre en location* is chosen (a posted `propertyType=LAND` is refused — *Choisissez le type de bien.* on *Proposer un bien*, and the type step never completes with it on *Trouver un bien*), and offer it under both *Résidentiel* and *Commercial* for *Acheter* / *Vendre* (#293). Only the rental's *Commercial* description drops "terrain…" (`data-for` pair, like the *Résidentiel* one); the sale's residential one names "terrain à bâtir…" and its commercial one no longer names it. A rental mandate whose stored type is *Terrain* keeps it readable: `mandate/edit.html` shows it checked and enabled in its saved *Résidentiel* category (208 a renter's search, 209 a landlord's property), saves it unchanged, and stops offering it once another type is picked; a sale mandate offers it under both usages (104), under whichever one was picked (#293). The sale's documents, surface and rate are untouched. #290 takes the same rule to a listing's *Le bien*: a rental never shows *Terrain* (a legacy rental *Terrain* included), a sale shows it under *Résidentiel* and *Commercial* (#293) with no rooms, living rooms, bathrooms, kitchens, parkings, levels nor floor level; the stored usage stays the one the user picked (no row is realigned any more: a stored `COMMERCIAL` land, from a new answer or an import, stays commercial). |
| `find-property.html`, `offer-property.html` (#278) | The project is visible on every step after the first. From step 2 on, a read-only pill sits at the right end of the step-count line — *Vente* / *Location* on *Proposer un bien*, *Achat* / *Location* on *Trouver un bien* — and the confirmation repeats the word under its title (*Vente* under *Bien enregistré*, *Achat* under *Demande envoyée*, never inside the heading). Step 1 (*Quel est votre projet ?*) shows its own choice only, with no pill. The pill is text, never a control: no button, link nor ARIA role, not focusable, its word preceded by a visually hidden *Projet :*; it stays on the step count's line and the header row wraps under it only when both can't fit on a phone. It is the page's `data-for="RENTAL"` / `data-for="SALE"` pair, so the confirmation follows the submitted `listingType`; in production the server renders it from the saved `listingType`, so it shows without JavaScript. One definition serves both wizards: `.progress__head`, `.project-tag` and `.confirmation__head` live in `partner-central.css`. |
| `rejoindre.html` (sign-up), `profile/edit.html` | No agent specialisation (every verified agent handles rentals and sales): the experience step keeps its *Depuis combien de temps exercez-vous ?* and *Comment exercez-vous ?* answers, the profile keeps its experience, city, neighbourhoods and biography. |
| `index.html` (Espace agent) | Every offer and *Mes mandats* card has a *Vente* / *Location* type badge, a status pill of the ink-keyline variant: on a *Mes mandats* card it hugs its own word under the party and type, never the client's name width (#276). A sale's title reads *Acheteur* (a buyer's search) / *Vendeur* (a seller's listing), its facts *Budget* / *Prix* with no "/ mois" and *Achat prévu* / *Disponibilité*. Samples: sale offer **104** (a buyer's plot of land, 15M FCFA) and sale mandate **301** (a seller's villa, 250M FCFA, signed, listing to create). |
| `mandate.html` | For a sale: *Acheteur* / *Vendeur* and a *Vente* type badge, contact role *Acheteur* / *Vendeur*, criteria *Budget* / *Prix* with no "/ mois" and *Achat prévu* / *Disponibilité*, no furniture or other rental term; the next step addresses the buyer (*Proposez des biens à l'acheteur…*) or the seller (*… présentez le bien aux acheteurs*). Closing and cancel text for a sale (*Vente conclue*, *acte de vente*). #276: the type and the status are two pills of the same class, siblings of the title and outside the heading, one after the other on its line; below 640 px the pair takes its own line under the title (sale and rental alike). |
| `mandate.html` | The closed panel of a sale records the deal like the wizard that produced it: *Acheteur : …*, *Annonce n° … vendue*, *Vendu à un autre acheteur* for a deal closed without a counterpart, and the notice *félicitations pour cette vente !* (#258). |
| `mandate.html` | A buyer's land purchase (#253/#256): *Documents exigés* (*Titre foncier · Plan de bornage*, or *Aucun document exigé*) stays among the **visible** criteria, with the note that a land for sale whose seller declared none of them is not proposed (*Un seul de ces documents déclaré suffit*). `?documents=none` shows a buyer who requires none: no note. |
| `mandate.html` | *Termes du contrat* (#257, #424): a section after the progress and before *Sa recherche*, above *Vérification du propriétaire*, once the mandate has a contract — *Durée*, the *Commission* whatever the mandate's type (a rental *8,33 % du loyer total sur la durée du bail signé*, a sale *7 % du prix de vente*), *Frais de visite* (*Aucun frais de visite* for 0, *5 000 FCFA* for 204), then *Signé le* / *Valable jusqu'au* once signed. It reads the contract's own rate (202's rental states 10 %) and duration. A mandate not sent yet (104, 201, 305) has no section at all, hence no commission row. |
| `mandate/contract.html` | Every mandate's **Commission** field (#257, #424), in % of the base the mandate states: a sale's final sale price (suffix `% du prix`, hint naming it, default 5), a rental's total rent over the signed lease (suffix `% du loyer total`, hint *Du loyer total sur la durée du bail signé, due seulement si le bail se conclut grâce à vous. Réglée directement à vous.*, default 8,33). 1 to 20 with two decimals at most, comma or dot, pre-filled from the contract (302 7 %, 301 5 %, 202 10 %, 104 and 201 their type's default as they have none); required, enabled on both types, and posted without JavaScript (the static render is a rental's form). Its field error: *Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.* Its label reads *Commission*, with a visually hidden *en pourcentage* since the suffix is decorative. The button reads *Renvoyer* on a PENDING_APPROVAL mandate (202). |
| `mandate/close.html` | For a sale: the counterpart step is *Acheteur* (a listing) / *Bien* (a search), *À quel acheteur le bien a-t-il été vendu ?*, *Vendu à un autre acheteur* / *Un bien hors de vos annonces*; the price step *Prix* / *Prix de vente final* in FCFA with no " / mois"; the recap *Acheteur* / *Prix de vente final*, its note naming the seller's / buyer's mandate; the request carries `PeriodicityType.NONE` (MONTHLY for a rental). Closing a buyer's search on another agent's listing leaves that listing on the market with its mandate: the note says so. |
| `mandate/edit.html` | For a sale: the group *Budget et achat* (a buyer) / *Prix et disponibilité* (a seller), the *Budget* / *Prix* field in FCFA with no " / mois", no caution, advance, lease term, notice or furniture; its missing-price error names the *budget* / the *prix*. Rental unchanged. |
| `listing.html`, `listing/conditions.html` | A sale listing's checklist row is *Prix et conditions*, its summary the sale price only. The conditions section is *Prix et conditions*: *Prix* and the date the property is free, the rental-only terms (caution, advance, lease term, notice, furniture) hidden and saved empty; the location and GPS hints say *acheteurs*, not *locataires*. |
| Match cards (*Biens correspondants*, *Propositions*) | A sale's card reads *Prix* (no "/ mois") and *Disponibilité*, and its fit lines say *Disponible avant votre achat*. |
| `offline.html` | Its links to the production stylesheet and icon go one level up (`../../resources/…`). |
| `find-property.html` | A building purchased as a whole is captured by two counts (#274): the *bien* step asks *Nombre d'étages* (1–30) and *Nombre d'unités* (1–500), both required, each with an *Indifférent* checkbox (stored as null), and shows no *Places de parking*; the amenities step leaves the wizard, so that branch reads *Étape X sur 6* (progress track, the steps' legends, *Précédent*/Suivant and `?etape=` follow it) and the review reads the counts in the *Bien recherché* line (*Immeuble · 3 étages · 12 unités · 850 m² minimum*; *étages indifférents · unités indifférentes* when blank), with no amenity line. A rental building keeps the seven steps and its questions. `?sample=` seeds: `building`, `building-any`, `building-review`, `building-review-any`, `rental-building`. |
| `offer-property.html` | A building sale (#274): *Immeuble entier* is offered under *Commercial* only for a sale — and for no rental at all since #304, which made the type sale-only in the shared rule table (`util.js`); the *Caractéristiques* step asks no *Parking ou garage* nor *Combien de places ?* and requires *Étages* and *Unités* (as the buyer's counts, without *Indifférent*); the amenities step leaves the wizard (six steps, same progress and `?etape=` handling) and the review reads both counts in its *Caractéristiques* line, with no *Équipements* line. `?sample=building` opens *Caractéristiques* of that branch, `?sample=building-review` its review. |
| `mandate.html` | A building sale (#274): 305 is a seller's building of 3 étages and 12 units (250M, Bonapriso, *Commercial* · *Immeuble*): its criteria read *Étages* 3 and *Unités* 12 among the visible ones, with no amenity, parking or bedroom row; 306 is a buyer's search for a building of 10 units and 3 étages (250M), whose matches read "12 unités · 3 étages" (and "20 unités au lieu de 10", "Nombre d'unités non précisé") with *Pourquoi ce bien ?* worded in units and étages only. 305 is Assigné, so its edit page is reachable. |
| `mandate/edit.html` | A building sale (#274): the *Le bien* group shows *Étages* (1–30) and *Unités* (1–500), prefilled from the mandate, and hides *Chambres*, *Places de parking* and the whole *Équipements* group; the group's summary counts them ("Immeuble · 3 étages · 12 unités · 850 m²"), and both fields refuse empty, 0, out-of-bound and non-numeric values. Other types are unchanged. |
| `listing.html`, `listing/bien.html` | A building's listing (#274): `?id=701` seeds a DRAFT for mandate 305 (Immeuble, 850 m², 3 étages, 12 units, no bathrooms nor parking); its checklist has six rows (no *Eau, électricité, accès*, not required to send it) and *Le bien* keeps the listing's usage: *Immeuble entier* is offered under *Commercial* for a sale — the category a sale stores — and under *Résidentiel* for a building stored there (a legacy row), while a rental building offers it under *Résidentiel* only; *Étages* and *Unités*, both required, with neither *Salles de bains* nor *Places de parking*; `listing/equipements.html?id=701` goes back to the checklist. Other types keep the seven sections. |
| `listing/bien.html`, `assets/js/partner-central.js` (#287) | *Le bien* of a sale listing for a plot of land: no *Places de parking* (an office, a retail or an industrial listing keeps it; a land mandate stores no parking), and a new *Document de propriété (facultatif)* fieldset under the surface — *Titre foncier*, *Plan de bornage*, *Certificat de propriété*, one option per line at every width, none required, several selectable, with the hint that the agent checks them at the audit. Shown for a SALE · LAND only, hidden for another type and for a rental (a hidden answer is saved empty), and pre-filled from the seller's declaration when the listing is created. Layout: every field takes a full row (*Usage*, *Type de bien*, *Ameublement*, each count, *Surface*, *Document de propriété*) and every option of every fieldset sits alone on its row — no two-column count grid and no `choices__grid--2` on this page, at 390 px as at 1024 px. If the agent's answer differs from the seller's, the standard *Indiqué par le propriétaire : Titre foncier · Plan de bornage* line shows under the fieldset (*Aucun document déclaré* when the seller declared none). Once sent, the documents are read-only with the other answers; a section with none still shows the seller's declaration, the fieldset hiding around that line. Samples: `?id=702` (DRAFT from mandate 302, 800 m², its two documents checked), `?id=703` (sent, documents checked), `?id=704` (sent, none recorded by the agent but declared by the seller), `?id=705` (DRAFT, the seller declared none). |
| `assets/js/find-property.js`, `offer-property.js`, `partner-central.js` | #274's logic: the branch's own step list (six for a building sale), the counts' fields and messages, the listing's sections and rules, the building samples (305, 306, 701) and their matches. |
| `assets/js/util.js`, `offer-property.js`, `find-property.js`, `partner-central.js` (#304) | One type-rule table, `window.NdUtil.propertyRules` in `util.js`, now read by the three page scripts instead of the four copies that disagreed (`WITHOUT_ROOMS`, `WITHOUT_FURNITURE`, `WITHOUT_PARKING(S)`, the category maps): per type, its categories for a rental and for a sale, and the questions it asks. *Immeuble* and *Terrain* are sold only; a residential type asks its rooms (not a *Studio*, not a *Chambre*), its parkings (a *Chambre* included), its furniture on both projects, its documents on a sale, and no surface; a commercial type asks its surface and, on a sale, its documents; a sold building asks its *Étages* and *Unités*. The documents are the same three (`DOCUMENTS`); the rate maths (price ÷ surface, price ÷ units, rounded to the nearest 100) stays in the page scripts, mirrored from the same rules. |
| `offer-property.html` (#304) | The sale's *Document de propriété* is asked whatever the type (optional, several or none; *Aucun document déclaré* on the review), and a rental never shows nor sends it. The *Caractéristiques* step follows the one rule table: no follow-up question shows until a type is chosen (the *Document de propriété* excepted, for a sale); a residential sale asks its *Ameublement* (new on a sale) and no *Surface estimée* any more; a *Chambre* asks *Parking ou garage* and *Combien de places ?*; *Immeuble entier* is sold only; a sold *Terrain* keeps its *Surface du terrain estimée* and its rate per m², a sold *Immeuble* shows its price per unit under *Unités* (*Soit ≈ 20,83M FCFA/unité pour 12 unités*), and the review repeats the rate after the price. *Prix de vente souhaité* and *Surface estimée* are grouped as typed. |
| `find-property.html` (#304) | Every purchase asks *Quels documents exigez-vous ?* whatever the type (optional, several or none; *Aucun document exigé* on the review), never a rental; *Ameublement* is asked on a residential purchase (the buyer keeps *Indifférent*); *Places de parking* for every residential type, *Chambre* included, and none for a commercial type, a building or a plot; a residential non-land property asks no *Surface minimale*; *Immeuble* and *Terrain* are bought only. The *budget* step shows the price per m² of a *Terrain* and, new, the price per unit of an *Immeuble* (*Soit ≈ 20,83M FCFA/unité pour 12 unités*, hidden while *Indifférent*), and the review repeats the rate under the *Budget total*. The *Budget total* and the surface are grouped as typed. |
| `mandate/edit.html` (#304) | The rules of the two wizards: a residential non-land mandate asks no *Surface* (sale included), furniture on a sale (*Indifférent* only for a client), *Places de parking* for a residential type (*Chambre* included) and none for a commercial type, a building or a plot, a sold building its *Étages* / *Unités* and no rooms, parkings nor amenities, *Immeuble* sold only. A sale gets a *Document de propriété* (LISTING) / *Documents exigés* (SEARCH) fieldset, pre-filled, optional and saved on the mandate's own list; it also shows its price per m² (*Terrain*) or per unit (*Immeuble*) under the price field (*Prix* / *Budget*). *Prix* and *Surface* are grouped as typed and re-shown. A stored rental *Immeuble* keeps its type and its rental questions (*Surface* and *Ameublement*); every question the page doesn't ask keeps the mandate's stored answer (201 keeps its 150 m²). |
| `mandate.html`, `mandate/document-new.html`, `mandate/document.html`, `assets/js/mandate-documents.js`, `assets/css/documents.css`, `assets/images/doc-sample-*.svg`, `assets/js/partner-central.js` (#329) | A mandate's **documents**, on LISTING and SEARCH mandates alike. The mandate page gets a *Documents* section before *Sa recherche*: one row per document, newest first, the whole row a link to its page — the type, the agent's title under it only when it differs from the type's name, the status pill (*Reçu* `UPLOADED`, *En cours d'analyse* `EXTRACTING`, *Analysé* `EXTRACTED`, *À corriger* `FAILED` — no *Expiré* status: an expired piece keeps its status and takes #331's *Expirée* marker) and *Ajouté le 25/11/2026 · 2 pages* (tenant date format with the year); *Ajouter un document* beside the title, in the contact block's WhatsApp button style (`btn--secondary btn--compact`), the same in the empty and the list states. States: empty (with a one-line hint of what to add for that mandate: identity and ownership for a seller / landlord, identity and financing for a buyer / client), unavailable (the rest of the page unchanged), a flash after an add or a delete, read-only on a closed or cancelled mandate (no add). *Ajouter un document* is its own page: the type (a native select, the mandate's suggested types first, then *Autres types*), an optional *Titre* (placeholder the type's name, 100 at most) and the pages (one native multiple input without JS; with JS *Prendre une photo* / *Choisir des fichiers*, then the chosen files listed in order with their name and size read in the browser — *Page 1 · IMG_2041.jpg · 1,8 Mo*, each removable, no thumbnail —, shrink to 2000 px and *Envoi de la page 2 sur 3…*). The document page shows **no image** (no preview, thumbnail nor size): its type, title, status and one upload date (*Ajouté le 25/11/2026*), then its pages in order as plain rows (*Page 1*, *Page 2*…), each with *Voir* (a new tab; production's href is the page's presigned URL, here a sample asset) and its own folded *Remplacer* form, then *Renommer* (field errors, the version-conflict message); *Supprimer le document* is the page's last section, the danger zone (`?delete=1#delete-title` confirmation without JS, in place with it). New sample mandate **311**: a buyer's search cancelled after its approval, for the read-only states. |
| `mandate/document.html`, `mandate.html`, `assets/js/mandate-documents.js`, `assets/css/documents.css` (#331) | What was read on a document, **on its page and before its pages**. `EXTRACTED` with `fields`: one row per value, in the server's order, its French label by key (`FIELD_LABELS`, production's message bundle; an unknown key reads *Autre donnée*) and its value by kind — a date in the tenant's dateFormat with the year (`14/06/2019`), a pay month as *Octobre 2026*, the short amount of #292 with the document's currency (*350K FCFA*), *•••• 0123*, a grouped surface (*500 m²*), *Solde* / *Attesté* for `amountKind`; `currency` is never a row, no confidence, no JSON and nothing of the pages. A value the page can't read shows as sent, a null or blank one has no row. `EXTRACTED` without fields (an older payload) reads *Aucune donnée lue : vérifiez la pièce, qui reste consultable.* with its *Analysé* status; `UPLOADED` / `EXTRACTING` show a hint that the reading happens on its own. `FAILED` shows one instruction per problem code, in the server's order (wrong type, unreadable document, missing page, doubtful required field, unreadable expiry date, failed extraction; an unknown code reads a generic instruction) and no field row — `DOCUMENT_EXPIRED` is a warning, never an instruction. A piece whose `expiresAt` is before today (tenant clock and zone) gets the notice *Pièce expirée le …*, saying whether it was already expired when it was read (the server's `DOCUMENT_EXPIRED` warning) or has expired since, and the way out (*remplacez ses pages par celles de la nouvelle pièce, ou supprimez-la et ajoutez la nouvelle*); today or later, or no `expiresAt`, no notice. The mandate page's *Documents* section adds the *Expirée* pill beside an expired document's status, and nothing else of the reading. All of it is server-rendered (no JavaScript needed); on a `CLOSED` / `CANCELLED` mandate the reading stays readable with no action of its own (*Voir* only), and its expiry notice keeps the piece consultable instead of naming the way out. The stale *Expiré* status of the dropped #332 is gone (an expired piece is `EXTRACTED` + a warning, or expired since). | A mandate's **documents**, on LISTING and SEARCH mandates alike. The mandate page gets a *Documents* section before *Sa recherche*: one row per document, newest first, the whole row a link to its page — the type, the agent's title under it only when it differs from the type's name, the status pill (*Reçu* `UPLOADED`, *En cours d'analyse* `EXTRACTING`, *Analysé* `EXTRACTED`, *À corriger* `FAILED` — no *Expiré* status: an expired piece keeps its status and takes #331's *Expirée* marker) and *Ajouté le 25/11/2026 · 2 pages* (tenant date format with the year); *Ajouter un document* beside the title, in the contact block's WhatsApp button style (`btn--secondary btn--compact`), the same in the empty and the list states. States: empty (with a one-line hint of what to add for that mandate: identity and ownership for a seller / landlord, identity and financing for a buyer / client), unavailable (the rest of the page unchanged), a flash after an add or a delete, read-only on a closed or cancelled mandate (no add). *Ajouter un document* is its own page: the type (a native select, the mandate's suggested types first, then *Autres types*), an optional *Titre* (placeholder the type's name, 100 at most) and the pages (one native multiple input without JS; with JS *Prendre une photo* / *Choisir des fichiers*, then the chosen files listed in order with their name and size read in the browser — *Page 1 · IMG_2041.jpg · 1,8 Mo*, each removable, no thumbnail —, shrink to 2000 px and *Envoi de la page 2 sur 3…*). The document page shows **no image** (no preview, thumbnail nor size): its type, title, status and one upload date (*Ajouté le 25/11/2026*), then its pages in order as plain rows (*Page 1*, *Page 2*…), each with *Voir* (a new tab; production's href is the page's presigned URL, here a sample asset) and its own folded *Remplacer* form, then *Renommer* (field errors, the version-conflict message); *Supprimer le document* is the page's last section, the danger zone (`?delete=1#delete-title` confirmation without JS, in place with it). New sample mandate **311**: a buyer's search cancelled after its approval, for the read-only states. |
| `mandate/document-new.html`, `mandate/document.html`, `assets/js/mandate-documents.js` (#366) | PDFs next to photos. The add form's hint names them (*Une photo par page, dans l'ordre (recto, puis verso). JPEG, PNG, WEBP ou PDF, 5 Mo par fichier, 10 pages au plus. Les pages d'un PDF sont ajoutées à sa place, dans son ordre.*), the native multiple input and the JS picker accept `application/pdf` (*Choisir des fichiers* — *Prendre une photo* keeps images only), and the chosen list shows a PDF by its name and size under *PDF* (no thumbnail) while images keep *Page N*; with a PDF the count line counts files and says its pages count at sending, since the browser can't know them. Submitting with a PDF posts the whole multipart form after the browser shrinks each image (*Envoi du document…*, the bar indeterminate), never presign → PUT → create; images alone keep their direct upload (*Envoi de la page 2 sur 3…*). A PDF over 5 Mo is refused in the browser before any call; ndopify-server's refusals (over 5 Mo, password-protected, empty or damaged, more than 10 pages) come back as the pages field's error, the type and title kept and the pages to choose again: `?errors=pdf-size`, `pdf-protected`, `pdf-unreadable`, `pdf-pages` (`?errors=file` now shows a Word file). The per-page *Remplacer* takes a photo or a one-page PDF (`?replaceError=pdf-size`, `pdf-protected`, `pdf-unreadable`, `pdf-pages&page=2`: the row's box open with the French message, the page unchanged); a PDF posts its form, an image keeps shrinking and attaching. Without JavaScript every input posts the form. A page rendered from a PDF is an ordinary *Page N* of the document page (*Voir* only). |
| `mandate.html`, `mandate/document-new.html`, `mandate/document.html`, `assets/js/mandate-documents.js`, `assets/css/documents.css` (#369) | The mandate's document limits. The Documents section's head counts the stored documents against the cap as a compact *5/5* right after the title — its visually hidden label reads *5 documents sur 5* — all types together, on a LISTING and a SEARCH alike; the compact count keeps *Ajouter un document* on the heading's line at 390 px (if space runs out, the count wraps under the title, never the action). At 5 it hides *Ajouter un document* and shows *Un mandat peut avoir 5 documents au plus.* in its place (the count stays). A read-only mandate keeps its hint and no action; an unavailable list keeps the action and shows no count. The add page at 5 shows the cap notice and a way back instead of the form — the same page, nothing posts — and its hint names the caps (*5 documents par mandat, 10 pages au plus, soit des photos soit un PDF*), with #366's photo order, file types, *5 Mo par fichier* and PDF-pages sentence. With JS a list mixing photos with a PDF (or two PDFs) is refused before sending; without JS the server's 400 is the pages field's error (`?errors=mixed`), and `?errors=pages` (over 10 pages once the PDF is expanded) and `?errors=limit` (the 6th document, the form kept with its type and title) are the other refusals. A document's page names its kind — *PDF* / *Photos*, *Photos ou PDF* for a grandfathered document — and its *Remplacer* takes that kind only (a photo for an image document, a one-page PDF for a PDF document), the hint saying so and `?replaceError=mixed&page=2` for the wrong kind. Samples: 301 and 303 are at 5, 302 and 201 below; 3103 is a PDF document, 3102 an image one. |
| `mandate/document-preview.html`, `mandate/document.html`, `assets/js/mandate-documents.js`, `assets/css/documents.css`, `assets/css/partner-central.css` (#372) | A page of a document opens as a **page of the app**, in the same tab: *Voir* no longer has `target="_blank"` nor `rel`, its hidden hint reads only *la page N*, and its href becomes the new page route `/mandates/{id}/documents/{documentId}/pages/{pageId}` (production's *Voir* href was the app's JPEG route `/pages/{pageId}/preview`, in a new tab; that route stays the preview page's image source). The viewer is one compact bar on the overlay: its whole left side is a single link to the document page at `#pages-title` — the decorative arrow and the document's title, its visually hidden suffix reading *— retour au document* — with *Page N sur M* at its right, on ONE line at every width (the title truncates with an ellipsis, the rank never does); the page's image sits below, centred and never larger than the screen. No site header, account menu, footer nor nav, and no JavaScript is needed for the page, the link or the image (the viewport keeps its default scaling, so pinch-zoom still works). The image is the app's authenticated `…/pages/{pageId}/preview` route, the only source in the HTML: no storage URL, page path nor presigned URL. An image that fails (a 502, a signed-out session) leaves the bar and its way back in place; a 404 is production's error page. The viewer follows the layout language of the production listing's full-screen `viewer__*` (dark overlay, image centred) without a `<dialog>`, and `partner-central.css` gains production's `--color-overlay` / `--color-on-overlay` tokens. Samples: the land title (2 pages), a single-page plan, a read-only cancelled mandate. |
| `mandate.html`, `assets/js/mandate-ownership.js`, `assets/css/ownership.css` (#298) | A seller's / landlord's **owner verification**, on a LISTING mandate only, in a *Vérification du propriétaire* section before the Documents section (same block, after the day's work and before *Sa recherche*, below *Termes du contrat* since #424). The shipped verdict (#297, `ndopify-dto` 0.0.112) is a status and its reasons only — a reason is a code plus, for `*_UNUSABLE`, the document's `problemCodes`; it carries **no evidence date and no document type nor title**, so the section shows neither. One block per state, server-rendered, and a status pill on `VERIFIED` / `FAILED` only: `PENDING`, two framings, no status pill either way (the block says it) — with a missing piece a warning block, *Pièces manquantes*, one line per missing piece with what counts (*une carte nationale d'identité (recto et verso) ou un passeport* / *un titre foncier ou un certificat de propriété*), with no action of its own (the intro's Documents link and the Documents section's *Ajouter un document* are the way to fix it); with no reason (a piece `UPLOADED` / `EXTRACTING`) nothing is missing, so an info block, *Vérification en cours*, says the reading is in progress and offers *Voir les documents*. `VERIFIED` — *Propriétaire vérifié*, the hint that a verified owner is what allows publication (#299) and *Voir l'annonce* only when the mandate has a listing (no dead link, no date). `FAILED` — *Propriétaire non vérifié*, warning styling, one block per reason code: the check's kind (*La pièce d'identité* for `OWNERSHIP_ID_*`, *Le document de propriété* for `OWNERSHIP_DOCUMENT_*`, never a type nor an agent title), its French wording (a `*_MISSING` code reads *n'a pas encore été ajouté(e)*, never *n'a pas pu être vérifié(e)*), its action (*reprenez la photo* / *changez son type* / *ajoutez un titre*), and for `*_UNUSABLE` the failed document's problem codes worded as the document page words them (#331); no manual review, and no document id, page, path, URL, extracted value, type nor agent title anywhere in the section (the Documents rows below name each piece's type, title and status). `UNAVAILABLE` — a failed read or `UNKNOWN` only makes this section say *Vérification indisponible*. Absent on a SEARCH mandate, on a CLOSED / CANCELLED one, and (production) no ownership request is made for them. |

| `listing.html`, `assets/js/partner-central.js`, `assets/css/listing.css` (#375) | A `VERIFIED` listing (the listing's own agent) is verified but not yet published. The tag reads *Vérifiée — publication en cours* (warning; the pill wraps inside the page on a phone) and the *En vérification* panel gives way to one neutral *Publication en cours* block above the checklist: title *Publication en cours*, body *Quelques minutes. Si l'annonce n'apparaît pas, vérifiez les documents du mandat.* (#433), one action *Voir les documents du mandat* opening `/mandates/{id}#documents-title`. The wording is neutral and valid whether publication is automatic or waiting on a check; **no ownership read**, **no ownership verdict**, no `GET /v1/mandates/{id}/ownership`, no owner verification is claimed, Partner Central cannot read whether publication is blocked; no reason is listed; the mandate's documents are only a likely cause, not an assertion; no #298/#376/#377 owner-verification wording is reused (`assets/js/ownership-copy.js` is untouched; this block reads none of it). Nothing to publish or retry here; no manual review; the public page is untouched. **No loading, empty or error state** is added for this block because there is no new read. Every other status, and the read-only lens of another agent, render as today; `LISTING_TAGS` gains the neutral hold label on `VERIFIED_HOLD`, opt-in for the listing page only (`listingTag`), while every other status and the mandate's line are unchanged; server-rendered, no JavaScript required. |
| `mandate.html`, `assets/js/mandate-ownership.js` (#377) | A `VERIFIED` owner verdict **overridden by Ndopify** is a state of its own, never worded as a document check. The status pill reads *Vérifiée par Ndopify* (success) and the intro loses its *à partir des pièces de la section Documents* clause; the success block reads *Propriétaire vérifié*, then *Ndopify a vérifié le propriétaire après examen de sa situation.* — never that the documents passed — and keeps #298's publication hint (*Un propriétaire vérifié est ce qui permet de publier l'annonce.*) and *Voir l'annonce* when the mandate has a listing (same read, same no-dead-link rule). It shows no date, no reason, no admin identity and no admin reason (the verdict carries none of them). The non-overridden `VERIFIED` state reads exactly as today, every other state is untouched, and a SEARCH, `CLOSED` or `CANCELLED` mandate still has no section; every state stays server-rendered. #433 shortens the overridden body to one sentence: *Par Ndopify, après examen : l'annonce peut être publiée.* |
| `mandate.html`, `assets/js/mandate-ownership.js`, `assets/js/ownership-copy.js`, `assets/css/ownership.css` (#376) | The owner verdict's **city comparison**. The verdict gains `location` — the mandate's city, the title's locality, and `UNKNOWN` / `MATCH` / `MISMATCH` / `UNRESOLVED`. `UNKNOWN` and `MATCH` show nothing. `UNRESOLVED` is a **neutral hint** under the state's block, whatever the status (`PENDING`, `VERIFIED`, or `FAILED` for another check): the two places side by side (*Ville du mandat* / *Localité du titre*), *La localité du titre n'a pas pu être rattachée à une ville connue : vérifiez que le titre et le mandat désignent le même bien.* and *Vérifier le titre dans Documents* (`#documents-title`) — info styling, no status change, no blocking; a blank place reads *non précisée* and both blank hides the hint. `MISMATCH` is a `FAILED` `OWNERSHIP_PROPERTY_MISMATCH` reason: *Le document de propriété*, the same two places, *Le document désigne un bien dans une autre ville que celle du mandat : il ne justifie pas la propriété de ce bien.* and *Vérifiez le document dans Documents : il doit désigner un bien situé dans la ville du mandat.* — no document id, type, title, page, path, storage URL nor other extracted value, and the failed block's *Corriger dans les documents* stays. #433 shortens the `UNRESOLVED` sentence to *Localité du titre inconnue : vérifiez que le titre et le mandat désignent le même bien.* |
| `mandate.html`, `mandate/document.html`, `assets/js/mandate-documents.js`, `assets/js/mandate-ownership.js`, `assets/js/ownership-copy.js`, `assets/css/documents.css`, `assets/css/ownership.css` (#402) | Failures say why, and the Documents head fits a phone. **Document page**: the `FAILED` heading reads *Ce document n'a pas pu être vérifié* for every code (it was *… n'a pas pu être lu*), and the new code `DOCUMENT_INVALID` reads *Le document n'a pas pu être vérifié. Vérifiez qu'il s'agit bien d'une pièce authentique, lisible et complète : remplacez ses pages par des photos plus nettes, droites et sans reflet, ou supprimez-le et ajoutez-le de nouveau.* — `DOCUMENT_UNREADABLE` keeps its *n'a pas pu être lu* text (the resizer's refusal), and an unknown code the generic instruction; `?codes=DOCUMENT_INVALID` renders it from any `FAILED` sample. **Ownership**: the `FAILED` alert is cut to the cause — one sentence per reason, the piece it looked at in bold: *La pièce d'identité* *n'a pas pu être vérifiée.* / *est expirée.* / *n'est pas au nom du propriétaire.*, *Le document de propriété* *n'a pas pu être vérifié.* / *ne désigne pas le propriétaire.*, *Le titre* *désigne un bien à Yaoundé, le mandat à Douala.* (`OWNERSHIP_PROPERTY_MISMATCH`, the two places inline, no `<dl>`), and *Un document* *n'a pas pu être vérifié.* for an unknown code — with no per-reason action, no document instruction list, no places list and no *Corriger dans les documents* button; the intro is cut to *À partir des pièces de la section Documents.*, with *la section Documents* linked to `#documents-title` — the section's only way to the fix, whatever the status (the #377 overridden state keeps its own party sentence, without the documents clause) (`OwnershipReasonView` loses `action` and `problems`; `.ownership__problems` / `.ownership__action` are removed and the reason separator tightens to `--space-2`). **Documents header**: the compact *n/5* pill beside the title and its screen-reader duplicate are gone; the count opens the intro — *2 documents sur 5. Identité et propriété du vendeur, jamais publiés.*, the singular *1 document sur 5.*, the piece names (*propriété* / *financement*, *vendeur* / *bailleur* / *acheteur* / *client*) following the mandate kind — so *Documents* and *Ajouter un document* share one line at 390 and 360 px with the intro at two lines at most; at the cap the head keeps *Un mandat peut avoir 5 documents au plus.* in place of the button and the intro drops the count, as does an unavailable list (the count isn't known). |
| `find-property.html`, `offer-property.html`, `rejoindre.html`, `profile/edit.html`, `mandate/edit.html`, `assets/js/location-native.js`, `assets/css/rejoindre.css` (#406) | The five location steps without slim-select. The same `<select>`s now work on their own when the deployment switches the library off (`ndopify.partner-central.slim-select.enabled=false`) or when its CDN script is blocked, slow or unparsable: the city is a native select of the tenant's 200 most populated cities, largest first (equal populations by name), the already-chosen city kept as the last option even when outside the 200; the neighbourhood is a native select — single on *Proposer un bien* (*Choisissez le quartier*), multiple on the four others, 200 at most in name order, the chosen values kept. While a list loads the field says so (*Chargement des villes…* / *Chargement des quartiers…*) and the select is never disabled; a failed fetch is the field's error (*Nous ne pouvons pas charger les villes/quartiers pour l'instant. Rechargez la page.*) with `aria-invalid="true"`, and nothing throws; a city change empties the neighbourhood select and its selection, resets the counter to *0 sur 3 sélectionné*, then loads the new city's list; a fourth pick is reverted, three stay selected and the hidden `role="status"` line announces *Vous avez choisi 3 quartiers, le maximum.* The native multiple is an ordinary list box — no chevron, no `appearance: none` shadow, five rows tall, scrolling, the browser's selected-option highlight — at 390 px as at 1024 px; the single selects keep today's pill and chevron. `mandate/edit.html`'s sector group replaces its checkboxes with production's `#neighborhoodIds` select (`data-city-id`, `data-locations-url`), the combobox when the library is on. The prototype switch: `?slim=off` adds `<meta name="slim-select" content="false">` before the page scripts and leaves today's view untouched when absent. |
| `index.html`, `mandate.html`, `assets/js/partner-central.js` (#409) | Accepting an offer (*Accepter*) leaves the Espace agent for the mandate it just assigned — production's `/mandates/{id}`, `mandate.html?id=<id>&outcome=accepted` here — where the existing success alert above the contact card reads *Mandat accepté. Le client / Le bailleur / Le vendeur / L'acheteur est prévenu et reçoit vos coordonnées : contactez-le dès maintenant pour démarrer l'accompagnement.* (the party from `partyWords`, never a hard-coded *Le client*), then the contact card (phone, WhatsApp, e-mail) and the *Assigné* panel *Confirmez sa recherche avec le client, puis envoyez-lui le mandat à signer* with *Envoyer au client*: the agent calls the customer, as the customer's e-mail says. An offer accepted earlier in the session is no longer listed under *Mandats proposés* (production returns only PENDING assignments), never replayed as an inline *Mandat accepté* card: that card and its *Voir le mandat et contacter le client* link are gone, and the offers section keeps *Refuser* and the deadline's *Délai expiré* warning. |
| `telegram.html`, `assets/css/telegram.css`, `assets/js/telegram.js` (#358) | The e-mailed connection **link** replaces the 6-digit code. Step 1 *Demandez votre lien* posts to ask for it (*Recevoir mon lien par e-mail*, demoted to *Recevoir un nouveau lien* once one is sent), the copy saying the link expires in 15 minutes and serves once. Step 2 has no action: the page can't show the token, so it says to open the link where Telegram is installed (and on the phone if the e-mail's button doesn't open). Step 3 is *Appuyez sur Démarrer* in the bot's conversation, and the page says it then shows the connected state. A connected agent sees *Votre compte Telegram est connecté.*, no steps, and a *Déconnecter Telegram* action (danger, not the page's primary) whose warning panel asks *Déconnecter Telegram ?* and says what comes back to e-mail; confirming lands on the not-connected page with *Telegram déconnecté. Vos notifications arrivent de nouveau par e-mail.* Error messages now read *Votre compte Telegram est déjà connecté.* / *L'envoi du lien a échoué. Réessayez dans quelques instants.* No code, no token, and no part of one is ever on the page. |
| `mandate.html`, `assets/js/partner-central.js`, `assets/css/visit.css` (#425) | The visit another agent hosts on the landlord's listing sits **inside its own match's proposal card**, attached by `matchId` (`CoBrokerageVisitSummary.matchId`), never by agent + listing, and the mandate page's *Visites d'autres agents* section is gone (the Espace agent's block is unchanged). A card carrying one moves to *Visites à venir* like the agent's own client's visit, and its header status tag hides. The read-only block shows the slot, the type (*Sur place* / *Visite vidéo*) and the *En cours* pill once checked in — no listing line (the card is the listing), no second agent card (the card's footer names the organizer), no visit-page link, and never A's customer, note, code, address, report or feedback. A hosted visit with no proposal card (a lingering visit, a listing no longer published) renders nothing, not an error. |
| `mandate.html`, `mandate/co-brokerage.html`, `listing.html`, `assets/js/partner-central.js`, `assets/css/home.css`, `assets/css/listing.css` (#427) | A mandate states its **co-brokerage share** and shows the estimated amount. A new *Co-courtage* section sits just above *Termes du contrat*, after *Propositions et visites* / *Biens correspondants*: the share (a whole number 0–50, 50 by default), then the server's estimate when the contract's rate and a base are known — a sale's price (the final price once closed), a rental's rent × its lease term — as *50 % — 6,25M FCFA (sur 250M FCFA)* (the amount and the base in the tenant's compact money format, K/M/G, never a full grouped number); the share alone when no contract, price or lease term is known (never 0 FCFA). The section carries no hint of its own (revision 2026-12-04): *Termes du contrat*'s commission hint already words the same estimate caveat. *Modifier* opens `mandate/co-brokerage.html` while the mandate is active (Assigné, En approbation, Actif) and is absent on a closed or cancelled mandate, whose section stays readable. The page is one field (*Co-courtage*, whole number 0–50), one *Enregistrer* action, a plain form that posts without JavaScript, and returns to the mandate page with *Co-courtage enregistré.*; an invalid answer reopens it with one French error and the answer kept. A co-brokerage match card adds its own highlighted block under its title, above the facts and the visit: the label *Co-courtage de l'agent du bien :*, then the share as the leading figure in a filled badge (*50 %*) and the compact amount beside it (*— 150K FCFA*), or the share alone when not computable; an own-inventory match and a failed co-brokerage read show no block (no separate error line). `listing.html?id=5001`'s *Bien d'un autre agent* block keeps the same wording as a quiet line, with or without a `?match=` — deliberately not the card's block. A published listing's *Propositions et visites* card for another agent's client (301's 3022, 203's 2033/2044) carries the listing agent's own highlighted block under its title, above the visit info, the rate leading: *Votre co-courtage : 50 % — 6,25M FCFA* (or the share alone); an own-client proposal card shows nothing. Revision 2026-11-30: the rate was a subdued info line; it is now the card's leading figure (`.co-brokerage-highlight`, one named variant used by both cards). Not a contract term: `mandate/contract.html` is unchanged. |
| `mandate.html`, `mandate/co-brokerage.html`, `assets/js/partner-central.js`, `assets/css/home.css` (#440) | The share **freezes once the mandate's listing is published**. On a LISTING mandate whose listing is published (`?listing=published` on 301 / 203), the *Co-courtage* section is read-only: no *Modifier*, the share and estimate still read. The frozen/estimate hint is gone (revision 2026-12-04): no hint under the row, since the contract's commission hint already words the estimate. A SEARCH mandate, an unpublished listing and a CLOSED / CANCELLED mandate keep their existing states; a direct `mandate/co-brokerage.html` URL on a frozen mandate redirects to the mandate page in production (409 `MANDATE_CO_BROKERAGE_LOCKED`), which this static prototype records in its note instead. The form page repeats the current offer above its field — *Votre co-courtage actuel*, the share, the compact amount and the base, *50 % — 6,25M FCFA (sur 250M FCFA)* (the base in parentheses, #440's amendment of #427's comma), then one sentence: *Votre part s'applique au prix final de la transaction.* (sale) or *… au total des loyers sur la durée de la location.* (rental); without an estimate the share alone, never *0 FCFA* nor *null*. As the field changes, a live *Nouveau co-courtage (estimation)* line adds the new amount, derived from the current amount and share (`newAmount = currentAmount × newRate ÷ currentRate`, rounded to the whole unit) — the share alone when there is no current amount/base, the current share is 0 or the typed share is 0, never `0 FCFA` nor `NaN`; it is hidden while the field is empty or not a whole number 0..50. The row's `.review__item` loses its bottom border; the sections' own spacing carries the separation. The match / proposal `.co-brokerage-highlight__share` drops its filled `--step-h4` badge: same size as the card's facts, bold 700, the compact amount beside it, the label still naming whose share it is. `listing.html`'s *Bien d'un autre agent* line is unchanged. |
| `find-property.html`, `offer-property.html`, `mandate/edit.html`, `mandate.html`, `listing/conditions.html`, `assets/js/find-property.js`, `assets/js/offer-property.js`, `assets/js/partner-central.js` (#445) | A **rental mandate carries its lease term** (`leaseTerm`, months). *Trouver un bien* asks *Durée du bail souhaitée* on its budget step, after the moving date, and *Proposer un bien* *Durée du bail* on its terms step, after the deposit: a required select with an empty first option *Choisissez une durée*, then *1 mois* … *12 mois*, no *Indifférent*, nothing preselected — the advance and deposit selects' pattern. Missing (or a hand-edited value outside 1–12): *Indiquez la durée du bail.* under the field, every other answer kept. The reviews add *Bail de N mois* (under the monthly budget; in *Conditions* after the deposit). A sale never shows it and sends `null`. `mandate/edit.html`'s budget group asks *Durée du bail* for a rental only (required, 1–12, preselected from the mandate), its folded summary adds *12 mois*; a rental created before #445 has none and its save shows the same error and unfolds the group, nothing saved. The mandate page's criteria list *Durée du bail : N mois* (visible, after the date) for a rental that has one, and its co-brokerage and contract amounts follow. A listing inherits its mandate's term; its *Loyer et conditions* select (still optional) offers *Non précisée*, 1–12, 24 and 36 mois. |
| `mandate/contract.html`, `assets/js/partner-central.js`, `assets/css/home.css` (#447) | The contract page shows **what the customer signs**. A read-only section *Ce que le client signera* sits above the editable terms (*Durée du mandat*, *Commission*, *Frais de visite*): the identity line (*Maison · Douala — Kotto, Logpom · Jean-Pierre Fotso*: the property type, *Tout type de bien* without one · the city — the neighbourhoods · the customer's full name), then the mandate's terms in the contract templates' words, order and **full** amounts — a rental search *Loyer maximum : 250 000 FCFA / mois*, *Caution*, *Avance sur loyer*, *Durée du bail*, *Préavis* (*N mois*) and *Emménagement souhaité* (*Dans moins d'1 mois* / *Dans 1 à 3 mois* / *Dans plus de 3 mois*); a rental listing *Loyer demandé*, the same four and *Disponible à partir du* (the tenant's date format, with the year); a sale search *Budget maximum* alone, a sale listing *Prix de vente demandé* alone (a building sale too), no periodicity. An unset deposit, advance, notice, moving period or availability date has no row; a rental without a lease term shows *Durée du bail : non précisée* and the hint *Sans durée du bail, la commission ne peut pas être estimée : modifiez le mandat pour l'indiquer.* (no commission estimate, as before). Never the amenities, rooms, parkings, area, levels, units, contact period nor remarks. *Modifier le mandat* opens `mandate/edit.html?id=…` (unchanged) on ASSIGNED and PENDING_APPROVAL; on PENDING_APPROVAL only, the warning line *Modifier le mandat annule le contrat envoyé : vous devrez le renvoyer.* Sending now lands on the mandate page (`mandate.html?id=…&outcome=sent|resent`) with the mandate page's outcome flash, where the agent reads the new status and the next step: *Mandat envoyé à … pour signature.* / *Mandat renvoyé à … pour signature.* (success), the party-worded *L'adresse e-mail du client est déjà utilisée par un autre compte : corrigez-la avant de demander sa signature.* and *Action impossible pour le moment. Réessayez dans quelques instants.* (error), and *Ce mandat a changé entre-temps : vérifiez son état avant de recommencer.* (warning). The contract page shows no outcome flash; a form with field errors still re-renders it with the agent's answers (#466). Samples 205 (lease term, deposit, advance) and 207 (lease term, notice, availability date) gain their terms. |
| `mandate.html`, `assets/js/partner-central.js`, `assets/css/home.css`, `assets/css/documents.css` (#504) | The mandate page's *Termes du contrat* is always visible: on *Assigné* with no contract it previews the send page's defaults — *Durée* 6 mois, *Commission* 5 % (vente) / 8,33 % (location) of the mandate's base, *Aucun frais de visite* — with *Valeurs par défaut : vous pourrez les ajuster juste avant l'envoi.* Its one action, *Envoyer au client* / *Renvoyer*, sits on the heading's line as a light-blue compact button (like *Ajouter un document*); the *Co-courtage* *Modifier* takes the same style, and *Modifier le mandat* is a page-level action opposite *Retour à l'espace agent*. An ended mandate with no contract says *Le contrat n'a pas été envoyé.*; the section is read-only once signed. The Documents head's layout is the shared `.section-head`. Samples: `mandate.html?id=201` (defaults), `?id=202` (contract terms, *Renvoyer*), `?id=203` (read-only). |
| `find-property.html`, `offer-property.html`, `mandate.html`, `mandate/edit.html`, `assets/js/find-property.js`, `assets/js/offer-property.js`, `assets/js/partner-central.js`, `assets/css/find-property.css`, `assets/css/home.css` (#448) | A **mandate carries its customer's nationality** (`nationality`, ISO 3166-1 alpha-2). Both wizards' *Vos coordonnées* step asks *Nationalité* after *Nom*: a required native select (no slim-select), with the hint *Votre nationalité aide votre agent à adapter son accompagnement. Seul l'agent chargé de votre demande la voit.*, *Choisissez un pays* first, then the tenant's country (*Cameroun*), then every other country by its French name in French alphabetical order — the prototype lists a representative subset, production `Locale.getISOCountries()` sorted with a French `Collator`. Missing or unknown: *Indiquez votre nationalité.* under the field and in the step's **error summary**, a one-off of this contact step, not a DESIGN.md component (the error alert on top, one link per answer to correct, focused on the server's re-render), every other answer kept. The review's *Vos coordonnées* block lists *Nationalité : France* after the name. The mandate page's contact card adds *Nationalité : Cameroun* (a globe icon) after the e-mail, with an *Expat* profile badge (`status-tag--profile`, new: a filled ink pill, white text, describing the customer, not a state; in the contact card only, never in the header) when it isn't the tenant's country, and *Non renseignée*, no badge, for a mandate created before. The card's *Modifier* now opens `mandate/edit.html?id=…#nationality-group` (the group unfolded), shown only while that page is open (Assigné, En approbation); `customer-edit.html` stays in the tree, no longer linked from the card. `mandate/edit.html` adds a last folded group *Nationalité*, preselected, with *Non renseignée* as an option only while the mandate has none (kept, it saves none), and the hint *La correction ne vaut que pour ce mandat.* The offer card of *Mandats proposés* (`index.html`) shows the filled *Expat* badge in its CTA row (`.assignment__cta`), on the left with *Accepter* / *Refuser* on the right — below 640 px the row wraps, the badge on its own line above the full-width buttons; only `.assignment__actions[data-actions]` hides on accept / decline-confirm, so the badge stays (revised and approved by the user 2026-12-01) — when the customer is an expat (103), and nothing else about the customer: no country, no name; no line for a Cameroonian customer (101, 104) or one without a nationality (102). No other card, e-mail or Telegram message shows it. |
| `rejoindre.html`, `assets/css/rejoindre.css`, `assets/images/mobile-money-mtn.png`, `assets/images/mobile-money-orange.png` (#454) | The *Paiement* step shows the **accepted operators' logos**. Between the step's intro (*Ndopify vous paie directement sur votre compte Mobile Money.*) and the *Numéro Mobile Money* field, the lead-in *Comptes acceptés :* (hint size, plain text) and a list (`.momo-operators__list`, labelled by the lead-in) of two items, each the operator's tile at a fixed 32 × 32 (`width`/`height` set, the 192 px PNG shown as supplied: no radius, recolour nor crop, `alt=""`) and its name as text — *MTN Mobile Money*, *Orange Money*; side by side from 390 px, one per line at 320 px, never a horizontal scroll. Static: nothing reacts to the typed number. The hint's line *MTN Mobile Money ou Orange Money.* goes (the names are now above the field, read once); the label and its field stay together; it keeps the account-holder sentence. The field, the *Utiliser mon numéro WhatsApp* check, the error, the *Vérification du numéro impossible* warning and the buttons (*Revenir à la revue* from the review) keep their order and behaviour; the review step is unchanged. Walk it from `rejoindre.html?sample=area&etape=paiement`: type *6 7* then Tab for the error; a valid number, *Suivant*, then the review's *Modifier* for *Revenir à la revue*. |
| `rejoindre.html`, `login.html` (#472) | The Mobile Money number is presented as **identity verification, not a payout channel**. The join wizard's payment step no longer asks *Comment souhaitez-vous être payé ?* nor promises *Ndopify vous paie directement sur votre compte Mobile Money.*: its legend reads *Étape 4 sur 5 : votre compte Mobile Money*, its heading *Votre compte Mobile Money*, and its intro *Indiquez le numéro Mobile Money enregistré à votre nom. Il sert uniquement à vérifier votre identité.* — the number is collected for the KYC only, to match the account holder's name against the delivered national ID card. Nothing else of the step moves: the #454 operator block (*Comptes acceptés :*, the two logos and their names as text) stays right after the intro and the account-holder hint right under the field, in the same order in the default, invalid-number and back-from-review states; the *Numéro Mobile Money* label, the *Utiliser mon numéro WhatsApp* check, the field error, the *Vérification du numéro impossible* warning, the buttons and the review row are untouched. The login page's *Rejoindre Ndopify* section drops the commission-on-Mobile-Money sentence, the visit-indemnity sentence and the commission line itself, and now names no money at all — no payment, no indemnity, no commission, no amount — for *Votre identité et votre compte Mobile Money sont vérifiés avant votre premier mandat. Les contacts des bailleurs restent masqués : personne ne peut vous contourner.*: the verified identity and the account before the first mandate, and the masked contacts, are its only two claims. Copy only: no JavaScript, style, script, controller, rule nor DTO change. |
| `mandate.html`, `offer/new.html`, `offer/show.html`, `assets/js/partner-central.js`, `assets/css/offers.css` (#486) | A makes an **offer** from an accepted match. A match card whose client accepted the listing gets a one-line **offer line** when an offer exists: the linked word *Offre* (its number is the link's visually hidden name) with its status pill on the same line, no price (the card's facts line and the offer page carry it), no `Voir l'offre` button and no top border; when only closed offers remain it shows the latest offer's linked *Offre* and status. The line sits in a grey box like the match's visit detail, with **Faire une offre** at its right, in the light blue secondary style, when the match can take one (no offer, or only closed offers); an open offer hides it, and with no offer the box reads *Aucune offre* with the action at its right. No *N offres terminées* nor `Voir l'historique`. A new **Offres** section above *Biens correspondants* lists the offers to follow — every open or accepted one, never a rejected, closed, expired or withdrawn one — newest first — on a search, the roll-up of the page's matches (A's side, shipped by #486); on a listing it absorbs #487's *Offres reçues* (B's side). Each row: the offer number and price linked to its page, the status pill, the date and the property context (a search) or the buyer's name (a listing); its own empty (*Aucune offre à suivre…*) and unavailable states (`?offers=none` / `?offers=unavailable`); a rejected, closed, expired or withdrawn offer stays on its offer page. The mandate page's activity line adds the number of offers to follow — `.search-stats` on a search, the listing's activity line on a listing — the same filtered count as the section. The offer page no longer carries a per-match history: this section is the single list. The form: the property and the listing's asking price, then a **rental**'s monthly rent (`Loyer mensuel`), advance, deposit and lease term, prefilled from the listing when it states them, or a **sale**'s price and optional *Arrhes*; a comment (1 000 characters, live counter) and up to five **documents announced** — each a type and a title, prefilled from the search mandate's documents, removable, `Ajouter un document` gone at five. `Enregistrer le brouillon` and `Envoyer à mon client` run the same checks — a positive amount (`Indiquez le loyer mensuel.` / `Indiquez le prix de vente.`), a rental's advance, deposit and lease term, the comment's length, five documents at most — show a linked summary at the top, move focus to it, keep every answer and mark each field (`aria-invalid`, its message under it). Saving keeps a draft, editable until it is sent; sending freezes the terms and e-mails the buyer. The server's refusals render on the page with the answers, never a lost submit: `OFFER_ALREADY_OPEN`, `LISTING_NOT_PUBLISHED`, `MANDATE_NOT_APPROVED`, `OFFER_BUYER_EMAIL_MISSING`, `OFFER_PARTY_MEMBERSHIP_CONFLICT` (`?error=` seeds each); a match not accepted, a mandate not active, a match whose offer is open, an offer already sent (no longer editable), or another agent's mandate is the page's locked view, with `Voir l'offre` when the offer exists. The **offer page** is one page for both agents, its copy and actions following the reader, and its sheet is immutable once sent: *DRAFT* → `Modifier`, `Envoyer à mon client` (a saved draft is already valid) and `Supprimer le brouillon` at the bottom; *PENDING_BUYER* → the buyer's link was e-mailed, `Retirer l'offre` and the prototype's approval control; *SUBMITTED* / *PENDING_OWNER* → the status, the dates, `Retirer l'offre`; *REJECTED_BY_BUYER*, *REJECTED*, *WITHDRAWN*, *EXPIRED* → the ended state, its reason and `Faire une nouvelle offre`; *ACCEPTED* → no action, both mandates closed. Rentals show full amounts and their terms; a sale its price and arrhes; the *Suivi de l'offre* rows name each step's date. The mandate page no longer offers **`Fermer le mandat`** (#489's action leaves the page): the end block keeps `Annuler le mandat` only, and *Et ensuite ?* says the mandate closes when the owner accepts an offer. `?offer=deleted` confirms a deleted draft on the mandate page. |
| `mandate.html`, `offer/show.html`, `assets/js/partner-central.js`, `assets/css/offers.css` (#487) | B relays the offer. A published listing's mandate page gets the shared **`Offres`** section above *Biens correspondants* (after *Propositions et visites* on a listing; #486 ships the search side, this row the listing side): the listing's offers from `SUBMITTED` onwards, newest first — never a draft, a pending buyer or a buyer's refusal, nor a rejected, closed, expired or withdrawn one (the open and accepted offers only) — the offer number and price linked to its page, the buyer's name as context, the last step's date or the owner's deadline, and the status pill; the intro says to forward those still waiting for the owner's answer. The empty state says why it is empty and what happens next, and a failed read says it is unavailable (`?offers=none`, `?offers=unavailable`). The offer page for B: *SUBMITTED* → the sheet, `Transmettre au propriétaire` (the 48 h deadline is set by the forward) and `Mon client refuse`; *PENDING_OWNER* → the forwarded date, the deadline and `Mon client refuse`; the refusal form asks a reason (*Prix* / *Conditions* / *Bien indisponible* / *Autre*, required) and an optional comment (1 000 characters), recorded as relayed by the agent (production renders it on `GET ?decline=1`; `?decline=1` opens it here); the answered state reads the answer, the reason and the comment, with no action. The sheet lists the announced documents as a type + title list, with the sentence that the buyer will present them to the owner, and names the buyer (both B only; A's approved page is unchanged). **No `Accepter` anywhere**: an acceptance is the owner's, on the e-signature portal. Forward refusals render on the page and keep it (`OFFER_OWNER_EMAIL_MISSING`, `OFFER_PARTY_MEMBERSHIP_CONFLICT`, `LISTING_NOT_PUBLISHED`, `OFFER_NOT_SUBMITTED`, `?error=`); a refusal relayed after the offer moved on renders `OFFER_NOT_OPEN` the same way. An own-inventory offer (A == B, `offer/show.html?id=8001` or `?id=8020`) carries both sides' actions on the same page. B never sees A's mandate, the buyer's contact or the documents' content. |
| `mandate.html`, `offer/show.html`, `assets/js/partner-central.js`, `assets/css/offers.css`, `mandate/close.html` (#489) | A **closed deal names its offer** on both mandate pages: the closed panel keeps *Location conclue* / *Vente conclue* (it was *Bail signé*, which claimed a lease the offer doesn't sign), the final price and its dates, then **`Clôturé sur l'offre n° X · 245 000 FCFA / mois`** with *Accord de votre client le … · Accord du propriétaire le …* (a listing reads *Accord de l'acquéreur*) — the offer number links to its page, the counterpart and the withdrawn listing stay as recorded. A **legacy closure** (the old wizard, no `dealOfferId`) shows no offer line and nothing else changes. The two sides are samples **313** (a closed search) and **314** (its closed listing), both on offer **8007**; **315** is the legacy closure. The deprecated `mandate/close.html` is no longer linked from any page and stays only as the record of a legacy closure until #495. The full chain is walkable here: match **9008** → draft **8002** → sent → buyer approved → forwarded → owner approved → mandates **204** and **203** closed on offer 8002. |
| `mandate.html`, `offer/new.html`, `offer/show.html`, `assets/js/partner-central.js`, `assets/css/offers.css` (#514) | The offer's **draft** slice, from the accepted match only (PRD-001 decision 13): the accepted match card is the entry point — *Faire une offre* when it has no open offer, its linked number (`Offre n° OFF-2026-…`) and *Brouillon* when it has one; the *Offres* section has no action of its own. The form keeps the match's listing as its property, fixed (no picker, the fixed-property hint) and pre-filled from the listing; saving keeps a draft, and sending is a later story, so a draft shows only *Modifier* / *Supprimer*. The three locked views — the match is not accepted, the mandate is not an approved search, the listing is no longer published — say why and offer the way back; `?listing=unpublished` opens the third. The offer box wraps its longer linked number at 390 px rather than widening the page. |
| `mandate.html`, `assets/css/offers.css` (#535) | The mandate page's sections read consistently. The *Offres* (`offers__intro`) and *Biens correspondants* (`matches__intro`) intros take the *Documents* intro's hint size (`--step-hint`), no new token. Each *Offres* row is a bordered card like a document row (`1px solid var(--color-border)`, `var(--color-surface)`, `--space-3 --space-4` padding, `--space-3` under 360 px), the first row included, with `--space-2` between rows; the match cards use only the `.offer-row__*` children and are untouched. The accepted match's offer line starts with a decorative price-tag icon (`.match__offer-icon`, `--color-info-fg`, `aria-hidden`, `focusable="false"`), left of the linked offer number. |
| `mandate.html`, `assets/css/offers.css` (#541) | The accepted match's **empty offer box** leads with the same decorative price-tag icon as the filled line (`.match__offer-icon`, `--color-info-fg`, `aria-hidden`, `focusable="false"`), before *Aucune offre*; `.match__offer-none` shares `.match__offer-line`'s flex rule, so the two states read alike and differ only in the text, the link and the badge. *Aucune offre*, *Faire une offre*, the filled line, its badge and the card's rows are unchanged. |
| `offer/show.html`, `assets/js/partner-central.js`, `assets/css/offers.css` (#543) | The signed offer's **signature leaves the state panel** for its own *Signature* section (port of the approved `docs/prd/001-offer-process/prototype/` delta): after *Conditions de l'offre* and before the danger zone, one `.signature.card` per signed signature in server order, headed `<h2>Signature</h2>` with an `<h3>` naming the signer (*Votre client*). The QR image alone is the link (96 × 96 in `.signature-qr__code`) and its `alt` is the accessible name, naming the signer (*Vérifier la signature de … (QR code)*); no visible caption. The details sit at `--step-hint`: the legal name (600), *Signée le …* and the monospace `.hash`. The block is a deliberately denser card (`--space-3` inset), two columns from 640 px and stacked below; the panel keeps only its own sentence, actions and dates. |
| `offer/received.html`, `assets/js/partner-central.js` (#558) | B's **received offer reads the same *Signature* section as A's page** (port of the already approved `docs/prd/001-offer-process/prototype/offer-b.html`; no new design, no component, token or CSS added). After *Conditions de l'offre*, one `.signature.card` per signed signature: the buyer *L'acheteur*, then the owner *Votre propriétaire* once approved (`approved`, `closed`, `closed-sale` and `sans-suite` show both, in that order; a refused offer shows the buyer's alone). The QR image alone is the link (96 × 96 in `.signature-qr__code`) and its `alt` is the accessible name, naming the signer (*Vérifier la signature de … (QR code)*); the details read the legal name (600), *Signée le …* and the monospace `.hash`. The section is rendered from the script's blocks (its `hidden` guard is defensive only: an offer B can open always carries the buyer's signature, so it always shows at least one block), and the page's dates list keeps only the offer's own dates (transmitted, owner decision, refusal, close): the *Signature de l'acheteur* row leaves it. Review with `offer/received.html?state=approved`, `refused`, `closed` and `sans-suite`. |
| `offer/show.html`, `offer/received.html`, `mandate.html`, `assets/js/partner-central.js`, `assets/css/home.css` (#629) | The offer pages open with **Les parties**: the seller, the seller's agent, the buyer and the buyer's agent, worded by the offer's kind (`Propriétaire` / `Locataire`, `Agent du propriétaire` / `Agent de l'acheteur` on a rental; `Vendeur` / `Acheteur` and their agents on a sale), the signed-in agent omitted (both on own inventory), each agent a plain info-list row with the light-blue `btn btn--secondary btn--compact` *WhatsApp* button, no icon and no phone number — never the boxed agent card. *Conditions de l'offre* keeps only the terms (no `Votre client` / `Acheteur` row), the owner deadline reads *Réponse attendue avant*, *L'annonce* always renders on both pages (the unavailable sentence when the listing can't be read, a competing closure keeping its parties and *L'annonce*), there is no *Signature* section and no relayed refusal (a refusal relayed before still reads as relayed), the closed badge reads *Clôturée* `success` and the fallen-through badge *Annulée* `error` (its `Sans suite` panel in the danger tone) on the pages, the threads and the cards. No new component and no token beyond the shipped `--error` status rule (`.status-tag--error` in `home.css`, copied from `documents.css`). |
| `offer/received.html`, `offer/show.html`, `mandate.html`, `assets/js/partner-central.js` (#592) | The buyer's signature **transmits the offer to the owner** (port of the approved `docs/prd/001-offer-process/prototype/` delta; #590's danger zone is unchanged, the refusal stays the page's last section). B's `offer/received.html` now defaults to `with-owner` (`?state=to-send` is the fallback) and its `to-send` panel says the automatic hand-off did not run and keeps one *Transmettre au propriétaire*; `?state=to-send-own` stays reachable from A's own-inventory panel. A's own-inventory `with-agent` panel names the failed automatic hand-off and keeps *Ouvrir l'offre reçue*. The *Offres reçues* thread's intro and empty copy say an offer appears at the buyer's signature, not at A's forward. Review with `offer/received.html?state=with-owner`, `?state=to-send`, `mandate.html?id=203&listing=published`, `mandate.html?id=203&listing=published&offers=none`, `offer/show.html?state=with-b-own`. |
| `offer/received.html`, `assets/js/partner-central.js` (#590) | B's refusal is **one action, the page's last danger zone** (port of the approved `docs/prd/001-offer-process/prototype/offer-b.html` delta): after *Signature*, a `home-section mandate-close` headed *Déclarer le refus de mon client*, one sentence on what it ends and that it cannot be undone, and one `btn--danger` *Mon client refuse* that opens the reason form in that same section, under the kept heading. The `to-send` panel keeps only its sentence and *Transmettre au propriétaire*; the `with-owner` and `expired` alerts keep no action; the zone renders only when the relay is possible. `to-send-own` shares this page and moves with it; A's own-listing relay (`offer/show.html`) keeps the #527 in-panel exception. Review with `offer/received.html?state=to-send`, `with-owner`, `expired`, `relay-form`. |
| `offer/new.html`, `offer/show.html`, `assets/js/partner-central.js` (#526) | The form has no fixed-property hint and no documents hint; the documents are named *Documents* on the form and the page; the page's documents note is gone (`DESIGN.md` *Field hints*). |
| `offer/show.html`, `assets/css/offers.css`, `assets/js/partner-central.js` (#527) | The status panel sits a gap below the property line; the draft's panel is one sentence (*Ce brouillon n'est pas encore parti chez votre client.*) and has only *Modifier*; *Supprimer le brouillon* / *Retirer l'offre* move to the page's danger zone, its last section (`DESIGN.md` *Danger zone (placement)*, the mandate page's `.mandate-close`), headed by the action, with the confirmation opening there under the kept heading. |
| `mandate.html`, `mandate/co-brokerage.html`, `assets/js/partner-central.js` (#525) | The *Co-courtage* section belongs to a **LISTING mandate only**. A SEARCH mandate's page renders no section and no *Modifier* link (its share is never consumed: the co-brokerage offer agents see comes from the listing's mandate), the rest of the page unchanged. A LISTING mandate keeps #427 / #440 exactly — the share, its estimate, *Modifier* while ACTIVE and the listing unpublished, the frozen state once it is published. A direct `mandate/co-brokerage.html` URL on a SEARCH mandate redirects to its mandate page in production (no form, no error page, no change notice); the prototype redirects `?id=201` (and the other searches) client-side, while `?id=301` keeps the form, unchanged. No empty, loading or error state is added: the section is simply absent. |
| `mandate.html`, `offer/show.html`, `assets/js/partner-central.js`, `assets/css/offers.css`, `assets/images/qr-placeholder.svg` (#515) | The offer is **sent to the buyer and signed** (port of the approved `docs/prd/001-offer-process/prototype/` delta). The draft panel has *Modifier* and *Envoyer au client* (`?send=1`), which opens the in-panel confirmation *Envoyer au client ?* — *{client} la recevra par e-mail, à signer avant le {date}. Ses conditions ne pourront plus être modifiées.* — with *Retour* and *Envoyer au client*; a refused send keeps the draft under *Offre non envoyée* (`?outcome=send-unpublished` / `send-match` / `send-mandate`, and the *Le brouillon a changé entre-temps…* / *Offre déjà envoyée* flashes). New states: `AWAITING_BUYER` *Attente client* (*Envoyée à votre client*, sent date, *À signer avant le*), `BUYER_SIGNED` *À transmettre* (*Signée par votre client*, the signature row with its QR code, name, date and hash), `BUYER_REFUSED` *Refusée par votre client*, `EXPIRED` *Expirée* and `WITHDRAWN` *Retirée* (a closed alert with *Faire une nouvelle offre*). *Retirer l'offre* (`?withdraw=1`) stays in the danger zone while the offer is awaiting (before its deadline) or signed. A match card whose offer is closed gets *Faire une offre* back; the mandate's thread dates each state (*Envoyée le … · à signer avant le …*, *Signée le …*, *Refusée le …*, *Retirée le …*, *Non signée avant le …*). Review with `offer/show.html?id=8008` and `?status=` plus the *prototype* sign / refuse / expire buttons. |
| `offer/show.html`, `offer/received.html`, `mandate.html`, `assets/js/partner-central.js`, `assets/css/offers.css` (#516) | The offer is **handed to the listing's agent, who transmits it to the owner** (port of the approved `docs/prd/001-offer-process/prototype/` delta; #514/#515/#527 states unchanged). A's `offer/show.html` adds the `BUYER_SIGNED` fallback (*Envoyer à l'agent du bien* when a handoff check failed), `WITH_AGENT` *Chez l'agent du bien* (or *Ouvrir l'offre reçue* on the agent's own listing), `WITH_OWNER` *Chez le propriétaire*, `OWNER_APPROVED` *Acceptée*, `OWNER_REFUSED` *Refusée* (with the reason, *Précisions* and the relayed sentence) and `CLOSED_BY_ACCEPTANCE` *Refusée*. The own-inventory states transmit from the listing mandate's received page and keep *Mon client refuse*, never *Approuver*; #552's fallbacks are `signed`, `signed-listing`, `signed-unpublished`, `signed-generic` and its own inventory reads `with-b-own`. Review with `offer/show.html?state=signed`, `signed-listing`, `signed-unpublished`, `signed-generic`, `with-b`, `with-b-own`, `with-owner`, `with-owner-own`, `relay-form-own`, `refused-own`, `accepted`, `refused`, `accepted-sale`, `closed-by-acceptance` (or `?status=BUYER_SIGNED|WITH_AGENT|WITH_OWNER|OWNER_APPROVED|OWNER_REFUSED|CLOSED_BY_ACCEPTANCE` on `?id=`). **`offer/received.html`** is B's page, from `offer-b.html`: `to-send`, `with-owner`, `approved`, `refused`, `closed-by-acceptance`, `relay-form`, `forward-error`, `to-send-sale`, `with-owner-sale`, `relay-form-sale`; full sheet amounts, the buyer's name only, the four refusal reasons and *Précisions* (1 000), no *Accepter* and no edit. #552 drops B's pre-forward state: a buyer-signed offer is locked, and the thread's empty copy says the offer appears once the buyer's agent forwards it. `mandate.html` reads a LISTING mandate's thread *Offres reçues* and both mandate types *Sous offre* (`success`) once the owner accepted: `?offers=under-offer` (search or listing), `?offers=none`, `?offers=unavailable`. Amounts follow #516's rule: full `money` with non-breaking groups on the offer sheet, the decision pages, the close statements and the document figures; short `compactMoney` in the threads, rows and cards. **No final-PDF promise** (#521); the #515 buyer deadline stays (the owner's deadline is #518's). |
| `offer/show.html`, `offer/received.html`, `mandate.html`, `assets/js/partner-central.js` (#518) | The **owner's seven-day deadline** (port of the approved `docs/prd/001-offer-process/prototype/` delta; #514/#515/#516/#517/#520/#527 states unchanged). A date only, from the transmission to the owner (`ndopify.offer.owner.ttl-days`), never a countdown: A's `with-owner`, `with-owner-own` and `relay-form-own` read *Réponse attendue avant le* the date beside *Transmise au propriétaire*; B's `with-owner`, `with-owner-sale`, `relay-form` and `relay-form-sale` too. The owner's `expired` state: A reads *Expirée* (`warning`), *Le propriétaire n'a pas répondu à temps.*, *Délai dépassé le*, *Faire une nouvelle offre* and the transmission date; B reads *Expirée*, *Délai dépassé*, *Votre propriétaire n'a pas répondu à temps.*, *Délai dépassé le*, the transmission date, *Déclarer le refus de mon client* and no *Transmettre*. `mandate.html` keeps the listing thread's with-owner deadline and owner-expired row (which opens B's expired page) and the search thread's owner-expired offer, whose accepted match card keeps the offer number and badge and offers *Faire une offre* again. #515's buyer-stage expiry is unchanged and stays off B's page (AC-9). No new component, token or CSS. |
| `offer/show.html`, `offer/received.html`, `mandate.html`, `assets/js/partner-central.js` (#520) | The deal **closes at the offer's price** (port of the approved `docs/prd/001-offer-process/prototype/` delta; #516/#527 states unchanged, #543's *Signature* section untouched where it exists). A's accepted offer gains its normal end in the *Fin de l'offre* danger zone: *Clôturer la location* / *Clôturer la vente*, then a **server-rendered** confirmation (`?state=close-confirm` / `close-confirm-sale`: the offer number, the full non-editable price, the listing, and what the close does — both mandates close at the offer's price, the listing leaves the market, its open visits are cancelled) and the shipped busy render (`close-busy` / `close-busy-sale`, `aria-busy` + a visually-hidden status). `closed` / `closed-sale` read *Clôturée* (`neutral`); #560 trims A's alert to the title (*Location conclue* / *Vente conclue*), one sentence *Clôturée le …* (the close date only) and *Voir le mandat fermé* — the full price and both approval dates stay in *Conditions de l'offre* and *Signature* — with no close, withdraw, *Sans suite*, edit or send action. A refused close is a warning flash, never a lost action: `close-changed`, `close-not-accepted`, `close-not-under-offer` (with their way forward). B's `offer/received.html` gains `closed` / `closed-sale`: the offer stays *Acceptée* (still `OWNER_APPROVED`), the alert reads *Location conclue* / *Vente conclue*, the listing is off the market, both approval dates and the full price, no action. `mandate.html` gains `?state=closed` (search, or `?id=314` the listing), `closed-sale` (`?id=304` the search, `?id=301` the listing), `closed-legacy` and `closed-offer-unavailable`: a closed mandate names its offer (linked), the full close price and both approval dates in its closed panel, the legacy one shows no offer line, and the failed offer read keeps the mandate readable with an *Offre indisponible* section. **No *Fermer le mandat* action**: the close happens on the offer. `mandate/close.html` and `v2/mandate/close.html` are historical and no longer linked. |
| `offer/show.html`, `offer/received.html`, `mandate.html`, `assets/js/partner-central.js` (#519) | A **fall-through returns both mandates** (port of the approved `docs/prd/001-offer-process/prototype/` delta; #516's accepted offer, #520's *Fin de l'offre* zone and #543's *Signature* section are not redesigned, and no component, token or CSS is added). A's accepted offer gains *Déclarer Sans suite* (`btn--danger`) beside *Clôturer*: its confirmation (`?state=sans-suite-form` / `sans-suite-form-sale`) is a **server-rendered POST** with the four reasons (one required) and optional *Précisions* (1 000 at most, counter and hint), *Retour* / *Déclarer Sans suite*; the two validation failures keep the answers (`sans-suite-form-error`: *Indiquez la raison de la fin de l'offre.* with the typed *Précisions*; `sans-suite-form-too-long`: *Les précisions dépassent 1 000 caractères.*, the crafted 1 150-character value), and `sans-suite-busy` / `sans-suite-busy-sale` is the shipped busy render. The result `sans-suite` reads *Sans suite* (`warning`: A may offer again), *Les deux mandats sont de nouveau actifs et l'annonce accepte les offres.*, *Déclarée le*, *Motif*, *Précisions* (omitted when empty) and *Faire une nouvelle offre* only; the offer keeps its accepted status, `closedAt` + `closeReason=FALL_THROUGH` + the reason and comment record the end, and the flash reads *Sans suite enregistré.* B's `offer/received.html` gains `sans-suite`: *Sans suite* (`neutral`: over for B), the same declaration rows, no transmit, relay or close action. `mandate.html` gains `?state=fall-through` (the search; `?id=203&listing=published` the listing): *Actif* again (no *Sous offre* banner), the thread row *Sans suite* with the declaration date and reason, and, on the search, the accepted match's card reading *Sans suite* with its date and *Faire une offre* again; the competitor closed by the acceptance stays *Refusée*. |
| `index.html`, `assets/js/partner-central.js` (#550) | The home lists the mandates under offer in *Mes mandats* (port of the approved `docs/prd/001-offer-process/prototype/` delta; the #534 cards are not redesigned and no component, token or CSS is added). `?mandates=under-offer&listing=published` parks the search sample 204 and the listing sample 203 under offer, after every *Actif* card: `RANK` ranks `UNDER_OFFER` explicitly (3, mirroring production's `STATUS_RANK`), both cards read the *Sous offre* tag (`success`), the search keeps no activity line (`MatchRules.matched` is APPROVED only), and the listing keeps its published *Annonce* line and activity (`canList` includes `UNDER_OFFER`, as `MandateRules.listed`). The default page is unchanged. |
| `listing.html`, `assets/js/partner-central.js` (#556) | A PUBLISHED listing whose mandate is under offer reads *Sous offre* (`success`) with no publication date; the read-only lens adds one sentence, *L'annonce reste visible et visitable, mais n'accepte plus d'offres.* Review with `listing.html?id=5001&under-offer=1` (tag + sentence; it names no offer, buyer, owner, price nor date). The owner's lens keeps its page (no sentence) and a closed listing keeps its own tag. |
| `offer/new.html`, `assets/js/partner-central.js` (#556) | The offer form's fourth locked view, `offer/new.html?mandate=204&match=9008&listing=under-offer`: *Ce bien est sous offre*, *L'annonce reste visible et visitable, mais n'accepte plus d'offres.* and *Retour aux biens correspondants*; no form. |
| `index.html`, `assets/js/partner-central.js`, `assets/css/home.css` (#555) | The home's **Offres** section (port of the approved `docs/prd/001-offer-process/prototype/agent-home.html`, screen 11; no new component, variant or token). It follows *Mandats proposés* and precedes *Visites*, headed *Offres* with the approved intro, and the triage count *N offre(s) à suivre* links to it (hidden when nothing runs or the read fails). *Reçues* holds the live offers another agent's buyer made on the agent's listings (`WITH_AGENT` *À transmettre*, `WITH_OWNER` *Attente du propriétaire*, `OWNER_APPROVED` *Acceptée · sous offre*), never an own-inventory offer; *Envoyées* holds its own live offers (draft to accepted deal). An ended offer — refused, withdrawn, expired or closed by another acceptance — never appears: it stays on its mandate. Each card is the shipped `.offer-row` (linked number and compact price, status pill carrying its word, one date line, buyer · property type · neighbourhood). `?offers=empty` hides the section and the count; `?offers=unavailable` shows the error alert *Les offres sont indisponibles pour le moment. Rechargez la page.* with no group. |
| `mandate.html`, `assets/js/partner-central.js`, `assets/css/home.css`, `assets/css/offers.css` (#557) | The search mandate's match list is **Suivi des biens** (port of the approved `docs/prd/001-offer-process/prototype/mandate-search.html` delta; #514–#556 states unchanged, the listing mandate's *Offres reçues* untouched). The separate *Offres* thread leaves a search page (`renderOffers` runs for a listing mandate only, `?id=203&listing=published` keeps *Offres reçues*); each accepted match's card carries its offer line — linked number, compact price, relevant date, badge — and the draft-deletion flash lives in the section. The cards are grouped by whose turn it is, in order: *Nouveaux · Retenus*, *À confirmer*, *À faire*, *En attente*, *Sous offre* (a requested visit leads its card ahead of a waiting offer; requested visits soonest expiry first, confirmed visits soonest first in *En attente*, every other card best score first), with one summary line of the group counts and label-only group headings; refused and dismissed matches stay out of the groups and are only counted. No *Retenir* action and no *Envoyer les N biens retenus* on this page: a kept match shows in *Nouveaux · Retenus* and is sent individually. On a narrow card the *Faire une offre* action drops under the offer line, right-aligned (`@media (max-width: 639.98px)`), and shares the line from 640 px. `?offers=unavailable` leaves the cards without their offer lines and says the offers are unavailable, never an empty list. Review with `mandate.html?id=204` (and `?id=201`) at 390/640/768 px. |
| `offer/show.html`, `offer/new.html`, `assets/js/partner-central.js`, `assets/css/offers.css` (#591) | The offer page and form **compare the offer with its listing** (port of the approved `docs/prd/001-offer-process/prototype/` delta): A's offer page splits *Conditions de l'offre*, *Documents* and *L'annonce* into three sections, *L'annonce* showing the property's key facts and the listing's asking price, advance, caution and lease term beside the offer's terms (a sale: its price only), each read as the listing's current figure, with *Voir l'annonce* to the listing page and no second *annonce n°* reference; a listing that can't be read leaves *Conditions* and *Documents* (the empty one reads *Aucun document transmis.*). The form titles *Le bien* as a section over the property, carries each term's asking figure beside its field (a term the listing doesn't state is not invented) and a signed compact delta on the rent/price — below in the error tone, above in the success tone, hidden when equal or invalid — that follows the typing; without JavaScript the asking figure and the static signed delta remain and the form posts the same value. |
| `mandate.html`, `assets/js/partner-central.js`, `assets/css/offers.css` (#596) | A published listing's **received offers move onto its clients' cards** (port of the approved `docs/prd/001-offer-process/prototype/mandate-listing.html` delta, screen 5). *Suivi des correspondances* groups the cards by whose turn it is, in order *À confirmer*, *Visites à venir*, *À faire*, *Intéressés*, *En attente*, *Sous offre*, each heading carrying its count: a requested visit leads even with an offer; then an offer waiting for the listing's agent (*WITH_AGENT*) is *À faire*, one with the owner *En attente*, a running accepted offer *Sous offre*; then the upcoming or hosted visit, the accepted client, and the rest. Each card carries its client's newest received offer in the search page's `.match__offer` box, in two rows — the decorative icon, the linked number and B's badge (*À transmettre*, *Attente du propriétaire*, *Acceptée*, *Refusée*), then the compact price and the date, never dropped — and *Ouvrir et transmettre* sits once, only on the *WITH_AGENT* offer, in the light blue secondary style. Another agent's client is named by his received offer only, otherwise *Client d'un autre agent*, and keeps his co-brokerage block and agent card. A fallen-through deal's ended offer keeps its *Sans suite* line on its client's card (`&state=fall-through`); a failed offers or visits read leaves the cards without that information and shows the section's warning (`?offers=unavailable`, `?visits=unavailable`). The separate *Offres reçues* thread leaves the published and under-offer pages with its intro, its panels and its own `?offers=none` / `?offers=unavailable` states; a CLOSED listing mandate shows the same read-only cards (each client's newest received offer in its offer line) and no separate *Offres reçues* section (#958). Review with `mandate.html?id=203&listing=published` (and its `?offers=unavailable`, `?visits=unavailable`, `&state=fall-through`), `mandate.html?id=314` and `mandate.html?id=314&state=closed-offer-unavailable` at 390/768/1440 px. |
| `mandate.html`, `assets/js/partner-central.js`, `assets/css/visit.css`, `assets/css/offers.css` (#630) | A match card's visit and offer share one `.match-fragment` layout on both mandates (port of the approved `docs/prd/001-offer-process/prototype/mandate-search.html` / `mandate-listing.html` delta): calendar or offer icon, linked title (the visit's date and hour, the offer's number) and status badge on line 1; the medium with its type icon then the countdown (visit), or the compact price and date (offer), on line 2; at most one `btn--secondary btn--compact` CTA — *Confirmer la visite* (requested visit), *Planifier une visite* (the empty « Aucune visite » scheduling fragment), *Faire une offre* on the search side, *Ouvrir et transmettre* on a `WITH_AGENT` offer — on its own row under the body below 640 px, right-aligned, and in the right-hand column from 640 px, filled or empty alike; a confirmed visit has no CTA, its title opens it. The fragments render only for an interested (ACCEPTED) match — a sent, unanswered one shows neither; an interested listing client with no offer shows the empty « Aucune offre » fragment, message only and never a CTA for B; a failed offers or visits read shows no fragment for the missing read, never an empty state. The scheduling fragment shows only on a bookable mandate (APPROVED, never under offer). The sent/interest meta line sits directly under the card title, before the co-brokerage block, the facts and the fragments. A group heading carries its count only when the group holds more than one card; #557's summary line is gone. The hosted visit keeps its `visit-detail--hosted` block, unchanged. Review with `mandate.html?id=204` (search), `mandate.html?id=203&listing=published` (listing) and `mandate.html?id=314` at 390/768/1440 px. |
| `mandate.html`, `offer/new.html`, `listing.html`, `assets/js/partner-central.js` (#597) | Both mandates' match sections read **Suivi des correspondances** (port of the approved `docs/prd/001-offer-process/prototype/` #597 delta; no component, token or CSS added). The search's `#matches-title` and the listing's `#proposals-title` carry the same title, the listing's empty sentence names it, and the offer form and a read-only listing opened from a match return with « ← Retour au suivi des correspondances ». The earlier rows keep the names their slices shipped under. |
| `telegram.html`, `index.html`, `mandate.html`, `mandate/document.html`, `visit.html`, `offer/show.html`, `offer/received.html`, `assets/css/partner-central.css` (#628) | Every in-place **step 2 confirmation is itself the warning block** (`DESIGN.md` › *Confirmations*): the `form` carries `alert alert--warning`, starts with the warning icon and holds one `div` with the title (`alert__title`), the consequence, the fields, the outcome error and the `form__actions`. No `alert--warning` or `alert--info` nests inside; only a refused submit's `alert--error` summary stays first. Danger zones keep their heading and anchor with no `alert__title` (*Annuler le mandat*, *Supprimer le document*, *Supprimer le brouillon*, *Retirer l'offre*, *Déclarer le refus de mon client*); the *Fin de l'offre* close keeps its section heading; *Déclarer Sans suite* keeps *Déclarer Sans suite ?* as the block title and its `#fall-through-title` anchor. Fields keep their white surface, submits keep their style, the way back is `btn--outline` and first, full width below 640 px. Review with `telegram.html?connected=1&disconnect=1`; `index.html` then *Refuser*; `mandate.html?id=204` then *Écarter*; `mandate.html?id=201` then *Annuler le mandat*; `mandate/document.html?id=301&document=3103&delete=1#delete-title` (the deletion is the page's last section, the danger zone); `visit.html?id=7001` (*Refuser*), `id=7004` (*Annuler*), `id=7007` (*Déclarer l'absence*, *Annuler la visite*); `offer/show.html?id=8002&send=1`, `?state=forward-confirm` (or `?state=signed` then *Envoyer à l'agent du bien*), `?state=with-b&withdraw=1`, `?state=close-confirm`, `?state=sans-suite-form-error`, `?state=relay-form-own`; `offer/received.html?state=relay-form`. |
| `mandate.html`, `offer/new.html`, `offer/show.html`, `offer/received.html`, `assets/js/partner-central.js`, `README.md` (#918) | **An own Buyer's Offer shows and is made from its Proposal card on the Listing mandate.** On a Listing mandate's *Suivi des correspondances*, an own Buyer's Proposal card reads the Buyer's newest Offer from their Search mandate's thread — open first, else the newest ended one, like the Search Match card — and shows the shared `.match-fragment` offer line: `WITH_AGENT` (and legacy `SUBMITTED`) keeps the listing side's presentation (number linked to `offer/received.html?id=<offer>&state=to-send&back=<card anchor>`, badge *À transmettre*, *Ouvrir et transmettre* on an active Listing mandate, none on an ended one); every other state links `offer/show.html?id=<offer>&back=<card anchor>` (plus `&state=sans-suite` on a fall-through) with the own badge (*Brouillon*, *Attente client*, *À transmettre*, *Refusée par votre client*, *Refusée*, *Retirée*, *Expirée*, *Chez le propriétaire*, *Acceptée*, *Clôturée*, *Annulée*), compact price and date. An eligible own Buyer with no Offer shows the empty *Aucune offre* head and *Faire une offre*; without eligibility the box stays hidden; a re-offerable ended Offer keeps its filled box and adds *Faire une offre*. Eligibility is one conjunction: Listing mandate `APPROVED` and not under offer, Listing `PUBLISHED` and not `underOffer`, Buyer's Search mandate `APPROVED`, accepted Match, and no Offer or only a re-offerable ended Offer (buyer refused, owner refused, expired, withdrawn, or an accepted deal fallen through); hidden on an ended mandate, non-approved Search mandate, non-accepted Match, open Offer, closed-by-acceptance or accepted-and-closed Offer. Grouping follows the own Offer's state (requested Visit first): *À faire* for draft, buyer signed and re-offerable ended/fall-through; *En attente* for awaiting buyer, with agent, with owner or closed by acceptance; *Sous offre* for accepted and open; another agent's Buyer, legacy own clients and refused/expired Proposals keep today's grouping; a failed own-offers read keeps the cards with *Offres indisponibles* and no box, never *Aucune offre*. *Faire une offre* opens `offer/new.html?mandate=<buyer-search>&match=<search-match>&back=<encoded mandate.html?id=<listing>&...#proposal-<id>-title>`; the Offer form and page validate and keep the same-origin `back` origin (the #765 convention) on their back link, *Annuler*, *Modifier*, *Envoyer au client*, *Faire une nouvelle offre*, *Ouvrir l'offre reçue*, the blocked-send link, the close refusals' links and draft deletion, falling back to the Buyer's Search mandate on a missing or foreign origin; `initReceivedOffer` treats an own inventory offer as such (no buyer's-agent row). Fixtures: Search mandates 241–251, Matches 9401–9411, Offers 8061–8071 and Proposals 2131–2141 on Listing mandate 203 cover the own-Buyer states; Search mandate 208 gains own offer 8060 on 2081. No new component, variant, token or CSS: the shipped `.match-fragment` offer line, `.match-fragment--empty` and `btn btn--secondary btn--compact` are reused. |
| `offer/show.html`, `assets/js/partner-central.js` (#919) | **The draft Offer is sent in one step from its yellow panel.** An Agent's sendable draft renders the warning panel (`alert alert--warning offer-state`, warning icon, title *Offre à envoyer*) with *<Buyer> la recevra par e-mail, à signer avant le <date>.* (today + 7 days, tenant date format) and *Une fois envoyée, l'offre ne pourra plus être modifiée.*, then *Modifier* and the one-step *Envoyer au client* submit in a static POST form (`data-offer-draft-actions`, hidden version) after the state actions; the send confirmation (`data-offer-send-form`, *Envoyer au client ?*, `#send-title`, *Retour*) is gone and `?send=1` opens nothing. A blocked draft keeps the neutral *Brouillon* panel with its reason and no action; another reader (`?as=admin`) reads the neutral *Brouillon* panel with *Ce brouillon n'est pas encore parti chez votre client.*, no action, no danger zone, and both agents in *Les parties*; the flash and state alerts toggle their icons by the `hidden` attribute. |
| `offer/show.html`, `offer/received.html`, `assets/js/partner-central.js`, `assets/css/offers.css`, `assets/css/home.css` (#920) | **The waiting panel's *Renvoyer l'e-mail* sends the Offer's e-mail again.** A's awaiting panel offers *Renvoyer l'e-mail* (`.btn .btn--outline`, a POST form in the panel's actions) while the Offer awaits the Buyer before its deadline; B's received page offers it in the *Chez votre propriétaire* alert while the Offer awaits the Owner before his deadline on an active listing mandate (never on a read-only mandate, past the deadline or for an Admin). The success (*Un e-mail a été renvoyé au client.*), throttle (*Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.*), changed and error flashes are read from `?outcome=` on the Offer page and `?flash=` (or `?outcome=`) on the received page, the received flash toggling its success, warning and error icons by their `hidden` attribute and taking focus; the waiting panels keep the Offer's own dates. `?state=awaiting`, `?state=awaiting-overdue` (deadline in the past, no action) and `?as=admin` (no action) open A's samples; `?state=with-owner-overdue`, `?as=admin` and a read-only listing mandate open B's. The form lays its button out as the panel's action (`.offer-state .mandate-panel__actions > form { display: contents; }`) and the flashed alert hides its focus ring. |
| `mandate.html`, `assets/js/partner-central.js`, `README.md` (#924) | **The mandate's main Offer shows above the contact card once under offer or closed.** The shared `.match__offer.match-fragment` offer line — decorative icon, linked *Offre n° …*, status badge, compact price and date, no CTA — replaces the *Sous offre* alert on an `UNDER_OFFER` mandate and the *Location conclue* / *Vente conclue* alert on a `CLOSED` one, above `.contact-card`. Under offer it shows the accepted Offer (*Acceptée* `success`, « accord du propriétaire le … »); closed on an Offer it shows the deal Offer (*Clôturée* `success`, « clôturée le … », no « / mois » on a sale). A Listing mandate links the received-Offer page (`offer/received.html`), a Search mandate the Offer page (`offer/show.html`); under offer the origin is the Suivi des correspondances (`#proposals-title` / `#matches-title`), a closed deal the mandate page. Both alerts are gone (`data-under-offer`, `data-panel="CLOSED"`, `data-closed-deal`, `data-closed-offer-link`); a legacy close, an unreadable deal Offer (the *Offre indisponible* section stays) or an under-offer mandate without an accepted Offer renders no fragment and no alert. The status pill, the step tracker, the activity lines, the contact card, *Suivi des correspondances* (filled Offer boxes kept; no empty *Aucune offre* nor *Faire une offre* on a card with no Offer; no *Offres envoyées* list; no *Offres reçues* section on the closed Listing, #958), *L'annonce*, the terms, the documents, the cancelled mandate's alert and every other status are unchanged. No new component, variant, token or CSS. |
| `mandate.html`, `mandate/lease-agreement-form.html`, `mandate/lease-agreement.html`, `assets/css/lease.css`, `assets/js/lease.js`, `README.md` (#934) | The rental listing mandate Under offer gains its *Contrat de bail* section, its Lease agreement form and its draft agreement page — the approved PRD-008 prototype's **empty and draft states** (sending, awaiting/signed/expired/cancelled states, resend, signed copy and cancellation arrive with #935/#936). The section shows *Aucun contrat de bail.* / *Créez le contrat de bail pour le faire signer au propriétaire et au locataire.* and *Créer le contrat de bail* while no Lease agreement exists, then *Brouillon*, the `BAIL-…` number alone, the Owner and Renter tagged *Non envoyé* and *Ouvrir le contrat de bail*; absent on a search, a sale listing or another status. The form carries *Le bien et les parties* (the Property, its location and amenities, the Owner, the Renter and the Agent's contact details) and *Conditions de l'offre acceptée*, then asks only the lease start date, the Owner's and Renter's proofs of identity (*Carte nationale d'identité* / *Passeport* and number), *Usage autorisé*, *Restrictions*, the approved charge allocations (*Taxes et droits d'enregistrement*, *Entretien et modifications*), *Conditions particulières* and *Renouvellement automatique*; it offers only *Annuler* and *Enregistrer* and shows no contract-text preview. `?state=edit` reopens the draft prefilled, `?state=invalid` shows the proof-number errors, `?state=saving` the busy panel and `?state=denied` *Contrat de bail indisponible* with *← Accueil*. The draft agreement page puts *Modifier* in the page toolbar and shows *Les parties* (phone `tel:` links, proof of identity, *Non envoyé* tags, the Agent's *(ne signe pas)* and contact) and *Conditions du bail* (the accepted Offer's terms, the entered terms, *Renouvellement automatique*), with no contract-text preview (the send, signed and cancellation surfaces arrived with #935/#936). |
| `mandate.html`, `offer/received.html`, `offer/show.html`, `assets/js/partner-central.js`, `assets/css/offers.css`, `README.md` (#958) | **A closed listing mandate has no separate *Offres reçues* section.** Its received offers are read on their Buyers' cards in *Suivi des correspondances*, as on an `APPROVED`, `UNDER_OFFER` or `CANCELLED` listing mandate: the slim list and its fragment, script (`renderOffers`, `data-offers`), empty and error copy leave `mandate.html` and `partner-central.js`, and `.offer-row__answer` leaves `offers.css`; a closed mandate with no accepted or refused Match shows the section's ended empty sentence *Ce mandat s'est terminé sans proposition acceptée ou refusée.*, and a failed received-offers read (`?state=closed-offer-unavailable`) leaves its cards without offer lines under *Suivi des correspondances*' *Offres indisponibles* warning. The main Offer above the contact card (#924) and the cards (each Match's newest Offer, no action) are unchanged; Béatrice Ngo's card on sample 314 keeps Offer 8007 *Acceptée*. The received-offer page's default back link (absent or invalid `back`) and `offer/show.html`'s listing-side default back target `#proposals-title` instead of the removed `#offers-title`; a card's own origin keeps working. No new component, variant, token or CSS. |
| `mandate.html`, `mandate/lease-agreement-form.html`, `mandate/lease-agreement.html`, `assets/css/lease.css`, `assets/js/lease.js`, `README.md` (#935) | The Lease agreement gains its awaiting, one-signed, signed and expired states, send and resend, the edit before the first signature and the signed copy (the cancelled state and cancellation arrive with #936). The mandate page's *Contrat de bail* section tags both parties *En attente de signature* while awaiting, one *Signé le <date>* and the other *En attente de signature* once one signed, both *Signé le <date>* plus *Signé le* and *Valable jusqu'au* rows once signed, and *Expiré* with both *Non signé* and both *Créer le contrat de bail* and *Ouvrir le contrat de bail* once expired; no *Créer le contrat de bail* while an awaiting, one-signed or signed agreement exists. The agreement page shows its draft panel (*Envoyer le contrat de bail aux parties*, *Modifier* and *Envoyer aux parties*), its awaiting panel (the deadline sentence, *Modifier* and *Renvoyer aux parties*), its one-signed panel naming the remaining party and stating the agreement can no longer be modified (no action), its expired panel *Délai de signature dépassé* (no action), and its signed *Contrat signé* section with *Signé le*, *Valable jusqu'au* and *Télécharger le contrat signé* once its copy exists; the outcome flashes are sent, resent, saved, updated, changed and error. The form reopens an awaiting agreement prefilled as *Modifier le contrat de bail* with *← Contrat de bail* (`?state=edit-awaiting`), and shows the missing-field errors returned by the send (`?state=errors`). |
| `mandate.html`, `mandate/lease-agreement.html`, `assets/js/lease.js`, `README.md` (#936) | The Lease agreement gains its **cancelled state and cancellation**: the danger zone at the bottom of the agreement page shows while the agreement is unsigned (*Annuler le contrat de bail*, "Les parties ne pourront plus signer le contrat de bail. Cette action est définitive.", its link opening the confirmation with `?cancel=1#cancel-title`, the warning block "Le contrat de bail sera annulé et les parties ne pourront plus le signer." with *Retour* and *Confirmer l'annulation*), and the cancelled page shows *Annulé* (neutral), the cancelled panel *Contrat de bail annulé* / "Les parties ne peuvent plus le signer.", both parties *Non signé* (neutral), the cancelled flash "Contrat de bail annulé." and no action. The mandate page's *Contrat de bail* section shows *Annulé* (neutral), the number alone, both parties *Non signé*, no *Signé le* row and both *Créer le contrat de bail* and *Ouvrir le contrat de bail*, never a cancel action, and stays absent once the mandate left Under offer (a fall-through). |
| `mandate.html`, `mandate/contract.html`, `mandate/co-brokerage.html`, `listing.html`, `assets/js/partner-central.js`, `README.md` (#940) | Commission amounts round half-up to the nearest 1 000 of the mandate's currency, a positive amount never below 1 000 (a zero share stays `0`): the mandate page's *Commission* row and *Co-courtage* row, the contract send page's estimate and its typed preview, the co-brokerage page's current offer and its typed preview, another agent's listing and the match and proposal cards. A co-brokerage estimate is the mandate's rounded commission times the share, rounded by the same rule, so the estimate and the closing share agree; prices, rents and bases stay unrounded. |
| `mandate.html`, `assets/js/partner-central.js`, `README.md` (#942) | A CLOSED mandate's *Commission* row reads the Earned commission recorded at Closing (#941): the contract's rate then the mandate's own rounded Commission in compact money (`8,33 % — 245K FCFA`, `5 % — 12M FCFA`), with the hint *Calculée sur le prix de vente final.* on a sale or *Calculée sur N mois du loyer convenu.* on a rental where N is the deal's recorded lease term; a closed mandate with no record keeps its contract's rate alone (`5 % du prix de vente`, `8,33 % du loyer total sur la durée du bail signé`) with no hint, never recomputed; a chat-onboarded mandate with no rate has no *Commission* row. A CLOSED listing mandate's *Co-courtage* row reads the share recorded at closing (`50 % — 150K FCFA (sur 3,6M FCFA)`), else the configured share rate alone (`50 %`), never a recomputed estimate. Open and cancelled mandates keep their rounded live estimate. Samples 322/324/325, offers 8080–8082. |
| `performance.html`, `assets/css/performance.css`, `README.md` (#943) | **Commissions total on Ma performance**: each active Location/Vente card gains a *Commissions* row right after *Total des locations* / *Total des ventes* and before *Visites réalisées*, the sum of the Agent's recorded Earned commissions for the type and period in tenant-formatted short money (bold `performance-total`: `640K FCFA`, `36,5M FCFA`, and `0 FCFA` when none); an inactive type keeps *Aucune activité* and no *Commissions* row; the new `?state=older-server` state omits the row when an older server omits `earnedCommissions`; from 640 px a narrower term column (`minmax(6.5rem, 10rem)`) leaves both totals their room. The compact *Performance* section on the agent profile is unchanged (no commissions row). |
| `offer/show.html`, `offer/received.html`, `mandate.html`, `index.html`, `assets/js/partner-central.js`, `README.md` (#959) | **One Offer page for every reader; the received-Offer URL redirects to it.** `offer/show.html` is the one Offer page for the Buyer's Agent (the search mandate's agent), the Listing's Agent (the listing's agent), the same Agent on both sides and an Admin; the role is resolved from the Offer's data (the prototype's fixture sides, never the URL), with the review-only switch `?as=buyer|listing|both|admin` (legacy `?as=a|b` also accepted). The Buyer's Agent keeps today's page, wording and actions, never restricted by the listing mandate; an Admin reads the Buyer's Agent's wording with no action and the Buyer's Agent's back link. The Listing's Agent reads today's received-Offer wording and information on the same page (buyer name in the meta line, received state panels, dates, *Les parties*, *Conditions de l'offre*, *Documents*, *L'annonce*), with only *Transmettre au propriétaire* (with the listing's agent, active mandate) and *Renvoyer l'e-mail* (awaiting the Owner before the deadline); the listing-mandate gates stay (`?mandate=`: denied for another mandate or one cancelled before approval, consult-only with the past/neutral wording and no action on a closed or cancelled approved one). The same Agent on both sides reads the Buyer's Agent's wording and all its actions, plus the listing side's state or action in one block labelled *Côté annonce* (the shipped `.mandate-panel.offer-state`, no new component): *Transmettre au propriétaire* while the Offer is with the listing's agent, *Renvoyer l'e-mail* while it awaits the Owner, the accepted wording under offer; the block is absent when the listing mandate is ended or not one where received Offers are shown, while the Buyer's Agent's page and actions stay. The *Ouvrir l'offre reçue* link and the detour through a received page are gone (own-inventory `with-b-own` shows *Côté annonce* on this page). Top back link: a valid `back` origin is kept (« ← Accueil » for the home; « ← Mandat » for the Buyer's Agent and both sides, « ← Offres reçues » for the Listing's Agent); without one the Buyer's Agent returns to `/mandates/<search>#matches-title` « ← Mandat », the Listing's Agent to `/mandates/<listing>#proposals-title` « ← Offres reçues », both sides to `/mandates/<search>#matches-title` « ← Suivi des correspondances », the Admin as the Buyer's Agent. Unknown (`?id=999`), denied and failed (`?state=unavailable`) views are kept. `offer/received.html` is a redirect stub to `offer/show.html?id=…`, keeping a valid `back` and dropping an invalid one (production: a 302, no page). Every link to an Offer in `mandate.html` (main Offer line, Match/Proposal card offer lines, *Ouvrir et transmettre*) and `index.html` (Offres cards) now opens `offer/show.html` with its return origin; no page links `offer/received.html` any more. No new component, variant, token or CSS. The story review index is `README.html`. |

To review #525 (the co-brokerage share belongs to a LISTING mandate), one URL per state. A SEARCH mandate's page
renders no *Co-courtage* section and no *Modifier*, the rest of the page unchanged; a LISTING mandate keeps every
state of #427 / #440 exactly, the frozen one included. No empty, loading nor error state is added: the section is
simply absent, and no read, list nor request is new.

| URL | State |
|---|---|
| `mandate.html?id=201` | A rental search: no *Co-courtage* section, no *Modifier*, the rest of the page unchanged. The static markup is still 301's render; the script switches this variant, like the page's other `?id=`. |
| `mandate.html?id=104&outcome=accepted` | A sale search, accepted: the same (or accept 104 from `index.html` first). |
| `mandate.html?id=202` | A search waiting for the client's signature: the same. |
| `mandate.html?id=301` | A sale listing: the section with *Modifier*, the share and its estimate, as today. |
| `mandate.html?id=203` | A rental listing: the section with *Modifier*; no contract yet, so the share alone. |
| `mandate.html?id=301&listing=published` | The frozen listing: the section read-only, no *Modifier* (#440). |
| `mandate.html?id=203&listing=published` | The same on a rental listing. |
| `mandate/co-brokerage.html?id=301` | The form, unchanged for a LISTING mandate. |
| `mandate/co-brokerage.html?id=201` | Opens the mandate page `?id=201`: the redirect, no form, no error page, no change notice. |

Flow (UX-1): the agent opens *Mes mandats* → a mandate page → the *Co-courtage* section on a listing → *Modifier* →
the form → *Enregistrer* → back to the mandate page with its confirmation. A search mandate ends at its page: no
section, and a stale form URL comes back silently. Audience: the signed-in agent (démarcheur or agency agent), on a
phone, in the field. The emotional risk this story removes is a share that looks adjustable but never applies — a
promise the app could not keep — and a *Modifier* link leading to a form that changes nothing; the redirect adds no
error or notice to the agent's path. The mandate flow is not in `ux/journeys/partner-central-journeys.md` (it maps
onboarding, flows A–C); this note derives it from the story's acceptance criteria and the page, and invents no flow.
States (UX-2): search (201, 104, 202), listing (301 sale, 203 rental), frozen listing (both with `?listing=published`),
direct form URL (search → mandate page, listing → form), at 390 px and at 768 / 1440 px. Empty, loading and error do
not apply to this removal: there is no new list, no new request and no new error state.

Critique (UX-4): the variants above were checked at 390, 768 and 1440 px — one column, no horizontal scroll, the
listing's row and *Modifier* staying on their line, the headings and section order unchanged. Walked as Sam
(keyboard / screen reader: the hidden section removes its heading and *Modifier* from the tab order and adds no new
focus target), Casey (phone: one section less to scroll, no new action) and Riley (a stale form URL lands on the
mandate page, not an error page). The detector's standing
warnings are not introduced by this change and stand with their reasons: white on `primary` (4.12:1) is the brand
button DESIGN.md documents and asks not to "fix" silently; Montserrat is the brand's body face
(`typography.body-md`); the status tag's inset is the existing production component. No new component, variant nor
token is added.

To review #329 (a mandate's documents), with the session fresh (or `&docs=reset` once): `mandate.html?id=301` (a
seller: *Titre foncier n° 4521 — Bonapriso* *Analysé*, *Facture d'eau — octobre 2026* *En cours d'analyse*, *Carte
nationale d'identité* *Analysé* + *Expirée* — no second line, its title being the type's name —, *Procuration — vente
du lot 12* *Reçu*, *Plan de bornage* *À corriger*) and `mandate.html?id=303` (a buyer: *Attestation de solde — Afriland
First Bank*, *Procuration — achat de l'appartement*, *Bulletin de paie — octobre 2026*, *Carte nationale d'identité*
*Analysé*, *Accord de principe — prêt immobilier* *Analysé* + *Expirée* — both lists are at #369's cap of 5, so their
*Ajouter un document* is replaced by the cap notice); the empty state on `mandate.html?id=302`
(a seller: identity and ownership hint) and `?id=201` (a renter: identity and income hint), or any of them with
`&docs=none`; `&docs=error` for *Documents indisponibles*; `&documentOutcome=added&documentTitle=Titre%20foncier`,
`deleted` and `changed` for the flashes; `mandate.html?id=311` the read-only list of a cancelled search (no *Ajouter*).
The add form — 301 and 303 reached their cap in #369, so it is reviewed below the cap:
`mandate/document-new.html?id=302` (seller's suggestions first) and `?id=201` (a client's), then
`&errors=missing` (no type, no page, the title kept), `&errors=file` (a Word file), `&errors=size` (over 5 Mo) and
`&errors=server`, each keeping the type and title; `?id=311` is the locked view. Add a document for real (pick two or
three images, remove one, submit): each chosen file is a row *Page N · name · size* (no thumbnail), then the progress,
then the mandate page with the flash and the new row first. The document page — no image anywhere, one *Ajouté le …*
date, no size, a plain row per page with *Voir* (the preview page, in the same tab since #372) and *Remplacer*: `mandate/document.html?id=301&document=3103`
(two pages), `&document=3102` (an identity card, recto and verso), `&document=3101` (one page); `&outcome=renamed`,
`&outcome=replaced&page=2`, `&errors=blank`, `&errors=long`, `&conflict=1`, `&document=3102&replaceError=type&page=2`
(also `size`, `empty`), `&delete=1#delete-title` (the confirmation as without JS); `mandate/document.html?id=311&document=3113` read-only (*Voir*
only: no *Remplacer*, *Renommer* nor *Supprimer*). Check every page at 390 px: no horizontal scroll, a long type
(*Facture d'eau ou d'électricité*, *Accord de principe bancaire*) wraps inside its row with the pill kept on the first
line, a long file name wraps beside its remove button, and the dates keep their year. Assumptions: the section sits
after *Biens correspondants* and before *Sa recherche* (*Termes du contrat* sits above it since #424);
dates read `25/11/2026`, the tenant format the story names, where the rest of this prototype still writes *25 novembre
2026*; a 404 / 403 on a document is shown here as a "not available" view, production redirects to the mandate page with
the *changed* flash; the add CTA stays when the list is unavailable (adding doesn't need the list); a page can't be
reordered on the add form (remove it and add it again).

To review #331 (what was read on a document), start on `mandate.html?id=301` and `?id=303`: the identity card of the
seller and the accord de principe of the buyer each read *Analysé* + *Expirée*, beside the other documents' single
pill. Then one URL per state of the document page:

| URL | State |
|---|---|
| `mandate/document.html?id=301&document=3103` | `EXTRACTED` with its fields — the static markup, without JavaScript too: the land title's seven rows in the server's order (*Numéro du titre* 4521, *Propriétaires*, *Département*, *Arrondissement*, *Localité*, *Surface* 500 m², *Date de délivrance* 14/06/2019), under *Lues automatiquement sur la pièce : vérifiez-les sur l'original.* |
| `mandate/document.html?id=301&document=3102` | `EXTRACTED` + expired when it was read: the notice *Pièce expirée le 12/01/2025*, the way out *Remplacez ses pages par celles d'une pièce valide, ou supprimez-la.* (#433), then the seven identity rows (*Date d'expiration* 12/01/2025, *Pays* CM). |
| `mandate/document.html?id=301&document=3105` | `EXTRACTING`: *Lecture en cours : ses données s'afficheront ici.* (#433) — no field, no problem. |
| `mandate/document.html?id=301&document=3104` | `UPLOADED`: *Document reçu. Sa lecture démarre d'elle-même ; ses données s'afficheront ici.* (#433) — on `mandate.html?id=301` its row has no *Expirée* marker (no `expiresAt`). |
| `mandate/document.html?id=301&document=3101` | `FAILED`: *Ce document n'a pas pu être vérifié* (#402; the heading is the same for every code) and two instructions, in the server's order (missing page, then the doubtful required field: *Un champ obligatoire n'a pas pu être lu avec certitude…*), no field row. |
| `mandate/document.html?id=301&document=3101&codes=DOCUMENT_UNREADABLE` | `FAILED` with the unreadable code, which no sample carries: `?codes=` replaces the sample's codes (prototype switch, comma-separated), so the instruction reads *Le document n'a pas pu être lu. Remplacez ses pages par des photos plus nettes, droites et sans reflet, ou supprimez-le et ajoutez-le de nouveau.* |
| `mandate/document.html?id=301&document=3101&codes=DOCUMENT_INVALID` | `FAILED` with #402's new code (the model refused a document it read): the same heading, and the instruction *Le document n'a pas pu être vérifié. Vérifiez qu'il s'agit bien d'une pièce authentique, lisible et complète : remplacez ses pages par des photos plus nettes, droites et sans reflet, ou supprimez-le et ajoutez-le de nouveau.* |
| `mandate/document.html?id=311&document=3111&codes=DOCUMENT_INVALID` | The same instruction on a cancelled mandate (read-only): no action of the page's own. |
| `mandate/document.html?id=303&document=3305` | `EXTRACTED` without a field (an older payload): *Aucune donnée lue : vérifiez la pièce, qui reste consultable.*, its status still *Analysé*. |
| `mandate/document.html?id=303&document=3304` | A proof of funds: *Montant* 12,5M FCFA, *Nature du montant* Solde, *Date du relevé* 20/11/2026, *Compte* •••• 0123 — no `currency` row, no confidence. |
| `mandate/document.html?id=303&document=3302` | A pay slip: *Mois de paie* Octobre 2026, *Salaire brut* 412K FCFA, *Salaire net* 350K FCFA, and the unknown key `position` as *Autre donnée* *Chargée de clientèle*. |
| `mandate/document.html?id=303&document=3301` | A valid identity card (*Date d'expiration* 20/05/2032): no notice. |
| `mandate/document.html?id=303&document=3303` | `EXTRACTED` and expired since: *Pièce expirée le 20/11/2026* and the same way out (#433), with *Valable jusqu'au* the same date among the fields. |
| `mandate/document.html?id=311&document=3113` | Read-only fields on the cancelled mandate: the reading, no notice, *Voir* only under the pages. |
| `mandate/document.html?id=311&document=3112` | Read-only and expired: the notice, whose way out reads *Mandat annulé : cette pièce reste consultable telle quelle.* |
| `mandate/document.html?id=311&document=3111` | Read-only `FAILED` with an unknown code (`DOCUMENT_BACK_MISSING`): the generic instruction. |

Replace a page of `3102` (*Remplacer*, a photo — an image document in #369; `3103` is a PDF document and takes a
one-page PDF): the document comes back *Reçu* and its reading is gone (the server
resets its analysis), then read again on its own — the section follows. Deleting and re-adding a document does the
same. At 390 px the field rows keep two columns (the label wraps on two lines, never the value outside the screen), the
notice, the instructions and the waiting hint sit full width above them, and a row's two pills keep the type wrapping
inside its own column; below 360 px the field rows stack (label above value). Assumptions: the reading sits between
the header and *Pages* (the data is what the document is worth, the pages are its evidence); the expiry notice comes
first, then the reading; an expired piece is *EXTRACTED* + `DOCUMENT_EXPIRED` (already expired when read) or
*EXTRACTED* with no code (expired since), which is what the notice's second line tells apart — production compares
`expiresAt` to the tenant's clock, the prototype to the browser's today; the fields keep the server's order and
`currency` never gets a row; a `CLOSED` / `CANCELLED` mandate shows the whole reading but names no action of its own
(none of this story's, and the replace/delete of #329 are absent).

To review #366 (a PDF next to photos in a mandate's documents): on `mandate/document-new.html?id=302` (a seller below
#369's cap; 301 and 303 are at it) choose *Choisir des fichiers*, an image and a PDF — *Page 1 · IMG_2041.jpg · 1,8 Mo*
then *PDF · titre-foncier.pdf · 2,4 Mo*, the count line *2 fichiers choisis · 10 pages au plus. Les pages d'un PDF
comptent à l'envoi.*, each removable; submit for *Préparation des pages…*, then *Envoi du document…* (no page count) and
the mandate page, whose new document's pages are ordinary *Page 1*, *Page 2* rows with *Voir*. Images alone keep
*Envoi de la page 2 sur 3…*. #369 refuses that mixed list before it is sent: remove the PDF (or keep only it) to see
#366's flow. The add form's server refusals:
`&errors=pdf-size` (*titre-foncier.pdf* over 5 Mo), `&errors=pdf-protected` (a password),
`&errors=pdf-unreadable` (empty or damaged), `&errors=pdf-pages` (over 10 pages), each keeping the type and title and
asking for the pages again; `&errors=file` is now a Word file. The replace form: `mandate/document.html?id=301&document=3103`
is a PDF document in #369, so it accepts a one-page PDF (and refuses a photo); `&replaceError=pdf-pages&page=2` (also
`pdf-size`, `pdf-protected`, `pdf-unreadable`) opens the row's box with the French message, the page unchanged. Turn JavaScript off: every input still posts the form and the
page comes back with its field error. At 390 px: a long PDF name wraps in its row, the new error text wraps under the
field, the count line and the replace box stay on screen. Assumptions: a PDF is shown as *PDF*, never *Page N* (its page
count is the server's), and the count line counts files then; the prototype simulates a PDF as two rendered pages;
the 5 Mo limit is per file (the story's copy said per page) and no copy promises a PDF over 5 Mo.

To review the type and status badges (#276): `index.html` (offer 104 and card 301 read *Vente*; the rental cards read
*Location*, their badge hugging its own word) and `mandate.html?id=301` (*Vente* + *Actif*) against `?id=201`
(*Location* + *Assigné*), both at 390 px to see the pair on its own line under the title.

To review #369 (the mandate's document limits), one URL per state:

| URL | State |
|---|---|
| `mandate.html?id=301` | A seller at the cap: the five rows, no *Ajouter un document*, *Un mandat peut avoir 5 documents au plus.* in its place (the static render); since #402 the intro carries no count there — *Identité et propriété du vendeur, jamais publiés.* |
| `mandate.html?id=303` | A buyer at the cap: the same, with the buyer's five documents. |
| `mandate.html?id=302` | A seller below the cap: the empty hint and *Ajouter un document* on the heading's line; since #402 the intro opens *0 document sur 5.* |
| `mandate.html?id=201` | A renter below the cap: the same. |
| `mandate.html?id=311` | A cancelled search: *3 documents sur 5.* + *Identité et financement de l'acheteur, jamais publiés.* (#402), the read-only hint, no action (not the cap notice). |
| `mandate.html?id=301&docs=error` | *Documents indisponibles*: the add action stays, and #402's intro carries the sentence alone (no count lead). |
| `mandate.html?id=301&docs=none` | Empty at *0 document sur 5.*, the seller's hint, the add action. |
| `mandate/document-new.html?id=301` | At the cap: the notice *5 documents au plus* and *Supprimez-en un pour en ajouter un autre.*, the link on *Supprimez-en un* (#433) — no form (the same for `?id=303`). |
| `mandate/document-new.html?id=302` | The add form below the cap: the hint names the three caps, then the type, the title and the pages. `?id=201` is a client's (identity and financing first). |
| `mandate/document-new.html?id=302&errors=mixed` | The server's 400 for photos and a PDF (or two PDFs): the pages field's error, the type and title kept. |
| `mandate/document-new.html?id=302&errors=pages` | Over 10 pages once the PDF is expanded: the pages field's error, the type and title kept. |
| `mandate/document-new.html?id=301&errors=limit` | The 6th document refused: the form again with the cap's error above it, type and title kept, the way back (the agent's form was open at 4 while another tab added the 5th). |
| `mandate/document-new.html?id=311` | The locked view (closed or cancelled mandate). |
| `mandate/document.html?id=301&document=3103` | A PDF document: the *PDF* tag, two pages, *Remplacer* expecting a one-page PDF (hint and file picker). |
| `mandate/document.html?id=301&document=3102` | An image document: the *Photos* tag, two pages, *Remplacer* expecting a photo. |
| `mandate/document.html?id=301&document=3103&replaceError=mixed&page=2` | The wrong kind for a PDF document: the row open with *Ce document est un PDF : remplacez la page par un PDF d'une page.* (#433) |
| `mandate/document.html?id=301&document=3102&replaceError=mixed&page=2` | The wrong kind for an image document: *… à partir de photos : … pas par un PDF.* |
| `mandate/document.html?id=303&document=3302` | Another image document (a pay slip), on the buyer's side; `3303` is a PDF one. |

With JS on `mandate/document-new.html?id=302`, choose a photo and a PDF (or two PDFs): the pages field's error shows as
the list becomes mixed and *Ajouter le document* sends nothing; remove the PDF (or one of the two) and it clears. The
6th document is caught before sending only from a tab left open below the cap (the page at 5 shows no form). Delete two
of 301's documents from their pages and come back to `mandate.html?id=301`: *3 documents sur 5.*, *Ajouter un document*
back, the cap notice gone. The static markup is the server's render, JavaScript or not — the section at 5, the add page's
notice and the form's hint — and every form still posts; the `?errors=` / `?replaceError=` states are this prototype's
script switches (production renders them server-side). At 360 and 390 px *Documents* and *Ajouter un document* share one
line (no count beside the title since #402), the intro stays two lines, and at 5 the notice takes its own line under the
title. The long hint wraps inside its field, the kind pill follows the status on its line, and no page scrolls
sideways. Assumptions: 301 and 303 being at 5, the add form moved to 302 (a seller) and 201 (a client),
whose suggested types are the same; a document's kind is a neutral pill in its header, not a status; `?errors=limit` is
a form-level error (the cap is not a field's mistake); a document with no recorded kind (grandfathered) accepts either
kind, as #366, and has no sample; data over a cap stays readable (the head says the cap and hides the add, #402's intro
carries no count; an 11-page document still lists its pages and replaces one), and no sample seeds one; the count comes
from the session's stored list, so adding and deleting on the add and document pages moves it.

To review #372 (a document's page preview, and its way back), start on `mandate/document.html?id=301&document=3103`
and follow *Voir*: the preview opens **in this tab**, with a single bar whose whole left side is one link — *←* and
the document's title, its hidden suffix reading *— retour au document* — and *Page 2 sur 2* at its right, the page's
image centred on the dark overlay; that link lands on the same document page at its *Pages* heading. Every *Voir*
does the same, in the same tab: `mandate/document.html?id=301&document=3101` (one page: *Page 1 sur 1*),
`mandate/document.html?id=301&document=3102` (recto and verso: *Page 1 sur 2*, *Page 2 sur 2*) and
`mandate/document.html?id=311&document=3113` (a cancelled mandate: the same viewer, read-only). The viewer also opens
by URL: `mandate/document-preview.html?id=301&document=3103&page=2` (the default static render; without JavaScript
too), `…&page=1`, `mandate/document-preview.html?id=301&document=3101&page=1` and
`mandate/document-preview.html?id=311&document=3113&page=1`. At 320 px and 390 px the bar stays on one line: the link
shrinks and its title truncates with an ellipsis, *Page 2 sur 2* stays whole at the right, and nothing scrolls
sideways; at 1024 px the same line shows the full title and the image stays centred. Assumptions: production's
acceptance example is page 2 of a 3-page document, but the v2 sample `3103` has two pages, so the viewer reads *Page
2 sur 2* — the rank and count are the document's own, and no sample was changed (301 and 303 are at #369's cap, 302
and 201 keep their empty state); no empty state (a document always has a page) and no loading nor image-error state
of its own — while the JPEG loads, or if it fails, the bar and the way back stay, and a 404 is production's error
page; `mandate-documents.js`'s `initPreview` only picks the sample the URL names, so every *Voir* shows its own
document and rank, and the static markup is production's no-JavaScript render.

To review #298 (the owner verification of a LISTING mandate), one URL per state. The section sits before the Documents
section, its status pill beside its title:

| URL | State |
|---|---|
| `mandate.html?id=301` | The default render: `FAILED`, *Propriétaire non vérifié*, and since #402 the cause alone — *La pièce d'identité* in bold, *est expirée.* — with no action and no *Corriger dans les documents* button (the intro's *section Documents* link is the way to the fix); the static markup, as the server renders it. |
| `mandate.html?id=302` | `PENDING` and empty: a seller with no document, a warning block titled *Pièces manquantes*, both missing pieces and what counts, no action of its own — the Documents section below carries *Ajouter un document*. |
| `mandate.html?id=302&ownership=pending&reason=id-missing` | `PENDING` with the identity piece missing only (the same *Pièces manquantes* block; `document-missing` for the ownership one, `both` for both). |
| `mandate.html?id=301&ownership=pending&reason=in-flight` | `PENDING` with no reason: a piece is being read (301's facture d'eau), an info block titled *Vérification en cours*, *La lecture des pièces est en cours…*, *Voir les documents* — no error styling. |
| `mandate.html?id=301&ownership=verified` | `VERIFIED`: *Propriétaire vérifié*, the publication hint, no date (the verdict carries none), and **no** listing link (the mandate has no listing yet). |
| `mandate.html?id=301&listing=published&ownership=verified` | The same, plus *Voir l'annonce* — the mandate has a listing (601). |
| `mandate.html?id=302&ownership=verified` | The no-listing variant on the plot of land: the hint, no dead link, no date. |
| `mandate.html?id=301&ownership=failed&reason=id-expired` | `OWNERSHIP_ID_EXPIRED` (301's own): *La pièce d'identité est expirée.* |
| `mandate.html?id=301&ownership=failed&reason=id-unusable` | `OWNERSHIP_ID_UNUSABLE`: *La pièce d'identité n'a pas pu être vérifiée.* — no title, no document instruction list. |
| `mandate.html?id=301&ownership=failed&reason=id-name` | `OWNERSHIP_ID_NAME_MISMATCH`: *La pièce d'identité n'est pas au nom du propriétaire.* |
| `mandate.html?id=301&ownership=failed&reason=document-unusable` | `OWNERSHIP_DOCUMENT_UNUSABLE`: *Le document de propriété n'a pas pu être vérifié.* |
| `mandate.html?id=301&ownership=failed&reason=document-name` | `OWNERSHIP_DOCUMENT_NAME_MISMATCH`: *Le document de propriété ne désigne pas le propriétaire.* |
| `mandate.html?id=301&ownership=failed&reason=mixed` | Three reasons in one alert (#402): one sentence each, separated by a light rule — *La pièce d'identité est expirée.* / *Le document de propriété n'a pas pu être vérifié.* / *Le document de propriété ne désigne pas le propriétaire.* — about 8 lines at 390 px, nothing scrolling sideways. |
| `mandate.html?id=301&ownership=failed&reason=unknown` | An unknown reason code (a server code added later): *Un document n'a pas pu être vérifié.* — never an error, never a blank block. |
| `mandate.html?id=301&ownership=unavailable` | *Vérification indisponible*, warning styling; every other section renders as before. |
| `mandate.html?id=301&ownership=none` | No section at all, as a SEARCH mandate or a closed / cancelled page renders it. |
| `mandate.html?id=303&ownership=failed` | A buyer's SEARCH mandate: the switch is ignored, no section (no ownership request in production). |
| `mandate.html?id=203&ownership=pending` | A landlord's rental LISTING: the same states with *le bailleur*; `&listing=published` gives the verified state its 501 link. |
| `mandate.html?id=305&ownership=pending` | An ASSIGNED seller's LISTING mandate (a building): the section shows before its approval too, with no listing to link. |

To see a CLOSED / CANCELLED LISTING mandate (the section absent), cancel `mandate.html?id=301` at the bottom of the page
(or close it through `mandate/close.html?id=301`): the section leaves with the status, while the Documents section stays
readable. Check every state at 390 px: the title's pill wraps under it when it must, the intro — *À partir des pièces de
la section Documents.* — stays on two lines at most and its link takes the global focus ring, and a reason is one or
two lines without scrolling sideways; tab through the section — the intro's link and the pending and verified states'
action links take the global focus ring, and the section's heading keeps the page's h2 order. Assumptions: the shipped
verdict (#297,
`ndopify-dto` 0.0.112) is a status and its reasons only — each reason a code and, for `*_UNUSABLE`, the document's
`problemCodes` as details, with **no evidence date and no document type nor title** — so the section shows no date and
names the piece it looked at (*La pièce d'identité* / *Le document de propriété* / *Le titre* / *Un document*), while the
Documents rows below carry each piece's type, title and status (*À corriger*, *Expirée*); the section opens the documents
block (before Documents, after the day's work, before *Sa recherche*); a `*_MISSING` reason is `PENDING`, a `*_UNUSABLE`
one `FAILED`; since #402 the `problemCodes` details are carried by the verdict but no longer shown here, a reason has no
action of its own, and the intro's link to `#documents-title` is the section's only way to the fix; no reason ever names
an id, a page, a path, a URL, an extracted value, a type nor an agent title; every state is server-rendered in
production — `?ownership=` and `&reason=` are this prototype's script switches, and `mandate-ownership.js` only renders
the samples.

To review #375 (a verified listing, not yet published), the sample is **listing 706** — seller 312's villa, verified,
publication in progress — opened at `listing.html?id=706` (it is seeded on its first visit; 312 has no card on
`index.html`). The tag and the block sit above the checklist; one URL per state:

| URL | State |
|---|---|
| `listing.html?id=706` | The default, and the static render: *Vérifiée — publication en cours*, *Publication en cours*, the neutral body *Quelques minutes. Si l'annonce n'apparaît pas, vérifiez les documents du mandat.* (#433), *Voir les documents du mandat* to `mandate.html?id=312#documents-title`, checklist unchanged. |
| `listing.html?id=701` / `?id=703` / `?id=704` | A DRAFT (a building) and two sent listings (land): as today, no block; unchanged. |
| `listing.html?id=5001` | Another agent's published listing (the read-only lens): as today, no block; unchanged. |
| `mandate.html?id=312` | The mandate page is untouched; its own *Vérification du propriétaire* section words its own verdict (#298) independently, and once 706 has been opened its *Actif* line reads *Annonce n° 706* *Vérifiée*. |

There is no verified-unblocked variant on this page: Partner Central cannot read whether publication is blocked, so a
`VERIFIED` listing always reads the hold label and the neutral block. Every other status renders exactly as today;
the read-only lens renders as today; the public page is untouched.

Turn JavaScript off on `listing.html?id=706`: the tag, the block, the link and the checklist are 706's server render,
not drawn by the script. At 390 px the hold pill takes its own line under the title and wraps inside the page, the
block's text wraps inside it, the action sits on its own line and nothing scrolls sideways; the link keeps the global
focus ring, and the block's title is an `h2` like the page's sections. No loading, empty or error state is added for
this block because there is no new read. Assumptions: **no ownership read**, **no ownership verdict**, no ownership
call, no `GET /v1/mandates/{id}/ownership`, no owner verification wording, no owner-verification variant; the wording
is neutral and valid whether publication is automatic or waiting on a check; the documents of the mandat are only a
likely cause, not an assertion; Partner Central cannot read whether publication is blocked; the tag's label and the
block's title are *Vérifiée — publication en cours* + *Publication en cours*; the hold tag is warning; the block is
info; no publish button, no retry, no manual review; 706 has its own mandate so it never competes with the published
501 (203) or 601 (301); `PUBLISHING` keeps today's *En vérification* tag and panel; every other status and the
read-only lens render as today; no JavaScript required; the block names no customer, document id, type, title, page,
path, storage URL, extracted value, reason nor verdict JSON.

To review #377 (an owner verification overridden by Ndopify), the section is #298's *Vérification du propriétaire*,
with one state more. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=301` | The default render: `FAILED`, *Propriétaire non vérifié*, the expired identity check as one sentence — *La pièce d'identité est expirée.* (no action since #402; the static markup). |
| `mandate.html?id=301&ownership=overridden` | `VERIFIED` by override: the pill *Vérifiée par Ndopify*, *Propriétaire vérifié*, *Par Ndopify, après examen : l'annonce peut être publiée.* (#433); the intro is the party sentence alone — *Ndopify vérifie que le vendeur est bien le propriétaire du bien.* — with no documents clause; no date, no reason, no admin name nor reason, and **no** listing link (301 has no listing yet). |
| `mandate.html?id=301&listing=published&ownership=overridden` | The same, plus *Voir l'annonce* — the mandate has a listing (601). |
| `mandate.html?id=302&ownership=overridden` | The no-listing variant on the plot of land: the same block and intro, no dead link. |
| `mandate.html?id=203&listing=published&ownership=overridden` | A landlord's rental LISTING: *le bailleur* and the 501 listing link. |
| `mandate.html?id=305&ownership=overridden` | An ASSIGNED seller's building: the overridden state before approval too, with no listing to link. |
| `mandate.html?id=301&ownership=verified` | The non-overridden `VERIFIED` state: *Vérifié*, *Propriétaire vérifié*, the intro *À partir des pièces de la section Documents.* (#402), no date. |
| `mandate.html?id=301&ownership=pending&reason=in-flight` | Unchanged loading state: `PENDING`, *Vérification en cours*, the reading sentence, *Voir les documents*. |
| `mandate.html?id=301&ownership=unavailable` | Unchanged error state: *Vérification indisponible*, every other section as before. |
| `mandate.html?id=301&ownership=none` | Unchanged empty state: no section at all, as a SEARCH or a closed / cancelled mandate renders it. |
| `mandate.html?id=303&ownership=overridden` | A buyer's SEARCH mandate: the switch is ignored, no section (no ownership request in production). |

The default static render is still 301's `FAILED`; `?ownership=overridden` is this prototype's script switch, and
production renders the overridden state server-side from the same `GET /v1/mandates/{id}/ownership` verdict
(`status: VERIFIED`, `overridden: true`). Turn JavaScript off on `mandate.html?id=301`: the `FAILED` state is 301's
server render, not drawn by the script. At 390 px the longer pill takes its own line under the title and stays whole,
the after-review sentence and the publication hint wrap inside the block, the action sits on its own line and takes
the global focus ring; the section's title stays an `h2`, and nothing scrolls sideways. Cancel `mandate.html?id=301`
at the bottom of the page to see the section leave, the overridden state included. Assumptions: an overridden verdict
is still `VERIFIED`, so the state is success-styled and carries no error styling; the copy says *après examen de sa
situation* and never names the documents, the admin, a date nor the reason; the overridden intro is the party sentence
alone, never the documents clause, since the documents didn't decide this verdict (#402 cuts the other states' intro to
that clause); the publication hint and the listing link are #298's, unchanged; the public badge (#300) is out of this
story.

To review #376 (the owner verification's city comparison), the section is still #298's *Vérification du propriétaire*:
301 is a seller in **Douala**, so its samples compare Douala with the title's locality. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=301&ownership=hint` | `VERIFIED` + `UNRESOLVED`: the success block as today, then the **neutral hint** under it — *Ville du mandat* Douala, *Localité du titre* Bonabéri (a quarter, not a known city), the sentence and *Vérifier le titre dans Documents*. The pill stays *Vérifié*, the hint keeps the info hue: no error styling and no status change. |
| `mandate.html?id=301&ownership=hint&locality=none` | The title states no locality: *Localité du titre* *non précisée*, with the mandate's city and the same sentence and link. |
| `mandate.html?id=301&ownership=hint&city=none` | The mandate has no city: *Ville du mandat* *non précisée*, with the title's locality. |
| `mandate.html?id=301&ownership=hint&locality=none&city=none` | Both places blank: no hint at all — the verdict alone, as #298 renders it. |
| `mandate.html?id=301&ownership=hint&state=pending` | The hint under `PENDING` (the identity piece missing): the pending block and its action are unchanged, the hint sits below them. |
| `mandate.html?id=301&ownership=hint&state=failed` | The hint under `FAILED` for another check (301's expired identity card): the failed block and its one-sentence reason are unchanged (no action since #402), the hint sits below them. |
| `mandate.html?id=301&ownership=failed&reason=property-mismatch` | `FAILED` `OWNERSHIP_PROPERTY_MISMATCH`: *Propriétaire non vérifié*, then one inline sentence with the two places — *Le titre désigne un bien à Yaoundé, le mandat à Douala.* (#402: no places `<dl>`, no action, no button); no hint. |
| `mandate.html?id=301&ownership=verified` | `MATCH`: the title resolves to the mandate's city, so *Propriétaire vérifié* as today and **no** hint. |
| `mandate.html?id=301` / `mandate.html?id=301&ownership=failed&reason=id-expired` | `UNKNOWN`, and a `FAILED` for another reason: unchanged, no hint. |
| `mandate.html?id=301&ownership=unavailable` | Unchanged: *Vérification indisponible*, no hint. |
| `mandate.html?id=301&ownership=none` | Unchanged: no section at all. |

The static markup is still 301's `FAILED` render and carries no hint (301's comparison is `UNKNOWN`); the hint and
the mismatch are this prototype's `?ownership=` switches, while production renders them server-side from the same
verdict (`location.status` `UNRESOLVED` or `MISMATCH`). At 390 px the two places stack one under the other inside the
hint, long city names wrap (`overflow-wrap: anywhere`) and the link keeps its own line; from 480 px up they sit side by
side, two equal columns. Tab through the hint: *Vérifier le titre dans Documents* takes the global focus ring, after the
intro's *section Documents* link and the state's own action. Assumptions: the hint shows under the state's block, so the
status and its wording always read first and the neutral comparison second; it is the app's existing `.hint` (info
tokens), never `.alert--warning`; the two places are the verdict's only property data — no document type, title, id,
page, path, URL nor other extracted value — and the labels (*Ville du mandat* / *Localité du titre*) are static page
wording, not server data; a sample's mandate city is 301's own (Douala) and the title's locality is this prototype's
(Bonabéri for the hint, Yaoundé for the mismatch); #402 keeps the mismatch's two places in its one-sentence reason and
leaves `?ownership=overridden` and every other #298 state untouched.

To review #402 (failures say why, and the Documents head fits a phone), one URL per state. The FAILED heading and the
new code are on the document page; on the mandate page the ownership alert is cut to one sentence per reason, its intro
is *À partir des pièces de la section Documents.* for every state but the #377 override, and the Documents header loses
its count pill:

| URL | State |
|---|---|
| `mandate/document.html?id=301&document=3101` | `FAILED`: *Ce document n'a pas pu être vérifié* — the same heading for every code — and its two instructions. |
| `mandate/document.html?id=301&document=3101&codes=DOCUMENT_UNREADABLE` | `DOCUMENT_UNREADABLE` keeps today's *Le document n'a pas pu être lu…* text (the resizer's refusal). |
| `mandate/document.html?id=301&document=3101&codes=DOCUMENT_INVALID` | `DOCUMENT_INVALID`: *Le document n'a pas pu être vérifié. Vérifiez qu'il s'agit bien d'une pièce authentique, lisible et complète : …* |
| `mandate/document.html?id=301&document=3101&codes=DOCUMENT_UNKNOWN` | An unknown code keeps the generic instruction (never an error). |
| `mandate.html?id=301` | The default: a seller at 5 — the five rows, *Un mandat peut avoir 5 documents au plus.* in place of *Ajouter un document*, the intro *Identité et propriété du vendeur, jamais publiés.* (no count at the cap), and the `FAILED` ownership section above it: intro *À partir des pièces de la section Documents.*, then *La pièce d'identité est expirée.*, no action, no button. |
| `mandate.html?id=301&docs=2` | 2 of 5: *2 documents sur 5. Identité et propriété du vendeur, jamais publiés.* and *Ajouter un document* on the heading's line. |
| `mandate.html?id=301&docs=1` | The singular: *1 document sur 5. …* |
| `mandate.html?id=301&docs=3` | Below the cap (as `?id=311` reads *3 documents sur 5.*): the lead, the rows, the action. |
| `mandate.html?id=301&docs=error` | *Documents indisponibles*: the sentence alone (no lead), the add action stays. |
| `mandate.html?id=302` | Empty: *0 document sur 5. Identité et propriété du vendeur, jamais publiés.*, the empty hint and the action. |
| `mandate.html?id=201&docs=2` | A renter: *Identité et financement du client, jamais publiés.* |
| `mandate.html?id=203&docs=2` | A landlord: *Identité et propriété du bailleur, jamais publiés.* |
| `mandate.html?id=104&docs=2` | A buyer (once offer 104 is accepted): *Identité et financement de l'acheteur, jamais publiés.* |
| `mandate.html?id=301&ownership=failed&reason=unknown` | An unknown ownership reason: *Un document n'a pas pu être vérifié.* |

The ownership reasons are #298's table above, each now one sentence; `?ownership=failed&reason=mixed` is the
three-reason case. Check the Documents head at **390 and 360 px**: *Documents* and *Ajouter un document* stay on one
line, the intro fits two lines, nothing scrolls sideways and the button keeps its 44 px target; at 5 the notice takes its
own line under the title. With JavaScript off, the same static markup is 301's server render (the ownership sentence, the
cap notice and the intro without a count) — the `?docs=`, `?ownership=` and `?codes=` switches only pick samples.
Assumptions: the lead is *n* documents against the 5-document cap and reads *0 document sur 5.* / *1 document sur 5.*
(0 takes the singular in French); the intro drops the lead at the cap (the head says 5 and why there is no action) and on
an unreadable list (no count); a read-only mandate keeps the count when it is below the cap; `?docs=<n>` is this
prototype's switch for the partial states and never changes the session's list.

To review #406 (the five location steps without slim-select), every state is one URL. `?slim=off` adds the
`<meta name="slim-select" content="false">` a deployment with the setting off would render, before the page scripts
run; without it each page is exactly today's view, the slim-select combobox. The state switches layer on top:
`&city=none|small|empty`, `&locations=loading|error`, `&neighborhoods=loading|error`, `&neighbors=3` (ignored by
*Proposer un bien*, whose neighbourhood is a single select):

| URL | State |
|---|---|
| `find-property.html?slim=off&sample=area` | The native default: *Ville* a native select (Douala chosen, then Yaoundé, Bamenda… by population), *Quartiers souhaités* a five-row list box with Bonapriso selected (*1 sur 3 sélectionné*); *Suivant* active. |
| `find-property.html?slim=off&sample=area&city=none` | Before a city is chosen: *Choisissez une ville*, the hint *Choisissez d'abord la ville pour voir ses quartiers.* and no neighbourhood group. |
| `find-property.html?slim=off&sample=area&city=small` | Akom II — a town far below the 200 — chosen and kept as the last city option although it is never offered; its neighbourhoods load and *Akom II centre* is selected. |
| `find-property.html?slim=off&sample=area&city=empty` | Mouanko, a city with no recorded neighbourhood: the group shows, the list box reads *Aucun quartier répertorié dans cette ville.*, the counter *0 sur 3 sélectionné*. |
| `find-property.html?slim=off&sample=area&locations=loading` | The city field reads *Chargement des villes…*, the select is enabled and focusable, the hint and *Précédent* stay usable; the neighbourhood group is not shown yet. |
| `find-property.html?slim=off&sample=area&city=none&locations=error` | The city list failed, nothing chosen yet: *Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page.* under the field, `aria-invalid="true"` on the select, *Suivant* inactive, nothing thrown. |
| `find-property.html?slim=off&sample=area&neighborhoods=loading` | Douala chosen, the list box reads *Chargement des quartiers…*, the rest of the step usable. |
| `find-property.html?slim=off&sample=area&neighborhoods=error` | The neighbourhood list failed: *Nous ne pouvons pas charger les quartiers pour l'instant. Rechargez la page.* under the (empty) list box, `aria-invalid="true"`, the city untouched. |
| `find-property.html?slim=off&sample=area&neighbors=3` | Three neighbourhoods chosen: the counter *3 sur 3 sélectionnés* and the visually hidden `role="status"` line *Vous avez choisi 3 quartiers, le maximum.* |
| `offer-property.html?slim=off&sample=address` | The single neighbourhood select: *Quartier* keeps the pill and chevron, Yaoundé chosen, *Bastos* selected; all the city/neighbourhood state switches above apply. |
| `rejoindre.html?slim=off&sample=area&etape=secteur` | The join wizard's area step: Douala and *Bonapriso* chosen; `&neighbors=3` shows the three-quarter state, `&city=none` the empty hint. |
| `profile/edit.html?slim=off` | The profile's sector: Douala, three neighbourhoods chosen by default (Bonapriso, Akwa, Bonanjo — the three-quarter state); `&neighbors=0` clears them, `&city=none` hides the group, `&locations=error` / `&neighborhoods=error` show the field errors. |
| `mandate/edit.html?id=305&slim=off` | The mandate edit's sector: the city read-only (*Douala*), the neighbourhood list box with *Bonapriso* selected; `&neighbors=3` the three-quarter state, `&neighborhoods=loading` / `&neighborhoods=error` its loading and failure. The city states don't apply: the city can't change. |

The default view is unchanged: `find-property.html?sample=area`, `offer-property.html?sample=address`,
`rejoindre.html?sample=area&etape=secteur`, `profile/edit.html` and `mandate/edit.html?id=305` still show the
combobox. Click a city to see the list box clear (its counter resets and it says *Chargement des quartiers…*), then
the new city's neighbourhoods (choose Mouanko for the empty city, Akom II only through the `&city=small` sample). In
the multiple list box, click a fourth
quarter: it comes back unselected, three stay and the hidden line announces the maximum. At **390 and 1024 px** the
native list box is the same ordinary box — five rows, scrolling, no chevron, the browser's selected-option highlight —
while the single select keeps the pill; no page scrolls sideways, and the error and the hint wrap under their fields.
With a screen reader (or in the accessibility tree), the error paragraphs are the fields' `aria-describedby`, and the
status line is a live `role="status"`.

Assumptions: the mock list has 26 real cities rather than 200 (the 200 cap, the population order, the name
tie-break — Dschang before Foumban — and the saved city kept after them are what the code does); Akom II stands for a
locality below the 200, Mouanko for a city with no recorded quarter, and *Japoma* was added to Douala's list so the
mandates that saved it keep their selected value; the prototype still loads slim-select's tags in its head —
`?slim=off` makes the page ignore them, and a blocked CDN leaves the library undefined and takes the same path, while
production's head omits the tags entirely when the setting is off; a failed city list keeps an already-chosen city
selectable (the error asks for a reload without losing the answer); an empty city says *Aucun quartier répertorié dans
cette ville.* inside the list box (the story names no copy for it); *Chargement des quartiers…* mirrors the city's
sentence; the counter keeps the app's agreement — *3 sur 3 sélectionnés*, the story quotes the singular — and the
`&neighbors=3` sample picks the city's first three quarters by name; the mandate edit's sector moved from the
prototype's checkboxes to production's `#neighborhoodIds` select (`data-city-id`, `data-locations-url`), the
combobox when the library is on and the list box when it is off. `?slim=off`, `&city=`, `&locations=`,
`&neighborhoods=` and `&neighbors=` are this prototype's switches; production renders the states server-side.

To review the sale states: `index.html` (offer 104, card 301), `mandate.html?id=301` (a seller's villa) and
`mandate.html?id=302` (a seller's plot of land, whose criteria show its *Document de propriété*), `mandate/close.html?id=301`;
accept offer 104 to open `mandate.html?id=104` (a buyer's land search: its visible *Documents exigés* and the note of
#256 — `&documents=none` for *Aucun document exigé*, without the note) and `mandate/edit.html?id=104`; *Créer
l'annonce* on 301, then `listing.html?id=501` and `listing/conditions.html?id=501`.

The *Proposer un bien* states of #273 (a sale's *Caractéristiques* step, then its review) are one click away — each
`?sample=` seeds the session once and opens that step; walk the wizard from there, or open
`offer-property.html?type=SALE` to go through every step by hand:

| URL | State |
|---|---|
| `offer-property.html?sample=sale` | *Caractéristiques*, a sale whose type isn't saved yet (the step's first render): only the type choices and *Document de propriété* are visible — no follow-up question before a type is chosen (#304). Pick a type: *Terrain* asks its required surface, *Villa, maison* its furniture, rooms and parking; the documents stay. |
| `offer-property.html?sample=land` | The same with the type *Terrain*: no rooms nor parking, the documents, *Surface du terrain estimée* (800 m²) and, under the surface, *Soit ≈ 56,3K FCFA/m² pour 800 m²* (45 000 000 FCFA ÷ 800, rounded to the nearest 100). |
| `offer-property.html?sample=land-no-area` | The same without its surface: *Suivant* is inactive; click it for *Indiquez la surface du terrain.* |
| `offer-property.html?sample=house` | The same with the type *Villa, maison* (3 chambres, 2 places de parking): the documents are visible (optional), rooms and parking are asked, no rate line. |
| `offer-property.html?sample=land-review` | The review of the land sale: *Conditions* with *45M FCFA*, then *≈ 56,3K FCFA/m² pour 800 m²*, then the availability; *Caractéristiques* *Terrain · 800 m²*; *Document de propriété* *Titre foncier · Plan de bornage*. |
| `offer-property.html?sample=land-review-none` | The same sale with no document declared: *Aucun document déclaré*. |
| `offer-property.html?sample=rental` | The review of a rental (appartement non meublé, 3 chambres, 1 place, 250 000 FCFA / mois, 2 mois d'avance et de caution): *Étape 7 sur 7* with the *Location* pill; submit (or reload) for the confirmation's *Location* under *Bien enregistré*; *Précédent* walks every earlier step with the same pill. |

Every one of these sale samples reads *Vente* next to the step count, and so does their confirmation; `?sample=rental`
reads *Location*. Step 1 never shows the pill: its *Mettre en location / Vendre* choice is the only place the project
is chosen.

The project pill (#278) on the buyer's side: `find-property.html` opens on step 1 with no pill; answer *Acheter* (or
open `find-property.html?type=SALE`) and pass it — *Le secteur* is *Étape 2 sur 7* with the *Achat* pill at the right
end, then every step up to the review (*Étape 7 sur 7*) keeps it, and *Envoyer ma demande* shows *Achat* under
*Demande envoyée*. With *Louer* (or `?type=RENTAL`) the same steps read *Location*. On the seller's side the sale
samples above already open later steps with *Vente*, and `?sample=rental` with *Location*. At 380 px the pill stays on
the step count's line for both words, the header row wrapping under it only when count and pill can't fit; at 1024 px
it sits at the right end of that line. In production the pill is rendered by the server from the saved `listingType`,
so it needs no script; the prototype applies the project's `data-for` pair (`applyProjectPill` on the step count,
`applyConfirmation` on the confirmation). No new empty, loading or error state: the pill always has one of its two
words.

The rental states keep their questions: `offer-property.html` starts on a rental, whose *Caractéristiques* step shows
the follow-up questions only once a type is chosen, never the documents nor a rate; from step 2 on it reads
*Location* next to the step count, as every sale reads *Vente*. On a phone, the rate line wraps under the surface, each
review line keeps its own line, and the project pill stays on the step count's line (the header row wraps below it only
when both can't fit).

Land is sold or bought, never let (#275); a sale offers it under either use (#293). `offer-property.html?sample=rental-land`
opens the *Caractéristiques* step of a rental posted with *Terrain*: the type isn't offered under either use, no choice
is selected, and *Suivant* answers *Choisissez le type de bien.* `offer-property.html?type=SALE` walks to the same step
with *Terrain* under *Résidentiel* and *Commercial* alike — one choice, kept when *Usage* changes — whose *Résidentiel*
description names "terrain à bâtir…" where the rental's names none (the sale's *Commercial* one deliberately names no
land); the #273 land samples (`?sample=land`, `land-no-area`, `land-review`, `land-review-none`) are unchanged —
documents, surface and rate, and `?sample=land` still seeds the residential use: pick *Commercial* at step 1 to see the
same plot under the other one. `find-property.html?type=RENTAL` offers no *Terrain* on step 3 under either use,
*Indifférent* included as always, against `?type=SALE`, which offers it under both usages (answer *Acheter* and
*Commercial* at step 1, then *Terrain* at step 3). At 390 px the choice grid stays one column and *Terrain* closes the
*Commercial* list, after *Immeuble* / *Immeuble entier*, on both wizards (a plot's answer is one row less on a rental;
the sale's cards read the same as before). A sale with no usage answered offers no type at all (*Terrain* included):
step 1 requires that answer, so the type step is only opened with one. These steps load nothing asynchronously, so
there is no loading state.

A stored rental *Terrain* stays readable: `mandate/edit.html?id=208` (a renter's search) and `?id=209` (a landlord's
property) show *Terrain* checked and enabled under *Résidentiel* (the type list reads one type per row, at every width),
the group's summary reading *Terrain*; *Enregistrer*
unchanged keeps it, and picking another type makes it disappear for good. `?id=201` is the ordinary rental (no
*Terrain* under either use), `?id=104` the sale (*Terrain* under both *Résidentiel* and *Commercial*, one choice,
saved under the usage that was picked). `mandate.html?id=208` and `?id=209` read the
same saved answer (*Type de propriété : Terrain*, loyer, surface), as before the rule. The `?sample=` shortcuts seed
the session once, like every other one: reloading one after changing its answers keeps the change. The empty and
loading states don't apply to this change, and there is no new screen.

A building sold as a whole (#274) is captured by two counts, its étages and its units, instead of its rooms, its
parking and its amenities. The buyer's wizard: `find-property.html?sample=building` opens *Décrivez le bien idéal* on a
sale of *Immeuble* with *Nombre d'étages* and *Nombre d'unités* to fill — *Suivant* is inactive, click it for
*Indiquez le nombre d'étages, ou cochez Indifférent.* (and the same for units; try `0`, `31`, `501` and letters for
*Indiquez un nombre entier, de 1 à 30* / *… à 500*) — six steps read *Étape 3 sur 6* here and *Étape 6 sur 6* on
`?sample=building-review`, whose *Bien recherché* line reads *Immeuble · 3 étages · 12 unités · 850 m² minimum*, with
no *Indispensable* row; `?sample=building-any` and `?sample=building-review-any` are the two *Indifférent* states (the
line reads *étages indifférents · unités indifférentes*). `?sample=rental-building` is now a rental *posted with*
*Immeuble* (the type is no longer offered; see #304 below). The seller's wizard:
`offer-property.html?sample=building` opens *Caractéristiques* with *Immeuble entier* under *Commercial* only, no
*Parking ou garage*, *Étages* and *Unités* empty (*Suivant* answers for them), *Étape 4 sur 6*; `?sample=building-review`
is its review (*Étape 6 sur 6*, *Immeuble entier · 3 étages · 12 unités · 850 m²*, no *Équipements*); `?type=RENTAL`
and the #273 land samples are unchanged. The agent's screens: `mandate.html?id=305` (a seller's building, criteria
*Étages* 3 / *Unités* 12, no amenity row), `?id=306` (a buyer's building search: its three matches read
"Immeuble · 12 unités · 3 étages", "Immeuble · 20 unités au lieu de 10", "Immeuble · Nombre d'unités non précisé" —
never rooms or amenities), `?id=301` and `?id=201` unchanged; `mandate/edit.html?id=305` prefills the two counts and
refuses empty, 0, 31, 501 and letters; `?id=104` and `?id=201` are unchanged. The listing: `listing.html?id=701` (six
rows, no *Eau, électricité, accès*, progress "sur 5 vérifiées"), `listing/bien.html?id=701` (*Commercial* selected,
*Immeuble entier* checked, *Étages* 3 and *Unités* 12 prefilled, neither *Salles de bains* nor *Places de parking*,
both required; switch *Usage* to *Résidentiel* and back — *Immeuble entier* stays visible, checked and counted, since
a building keeps the listing's usage), `listing/equipements.html?id=701` returns to the checklist;
`listing.html?id=501` (the rental villa) is unchanged. No rental-building sample exists: the rule keeps *Immeuble
entier* under *Résidentiel* only for a rental, where *Commercial* never offers it. *Nombre d'étages* and *Nombre
d'unités* never share a row: they stack at every width (390 px and 1024 px alike), and the six-step header keeps its
count and project pill on one line. Assumptions: 305 is *Assigné* so that its edit page opens (a signed mandate is no
longer editable, as 301/302 are); `?id=701` seeds its DRAFT on the first visit and the session then keeps it (its
edits survive a reload); the
buyer's *Indifférent* is a checkbox that disables its count (stored as null); the building's checklist has six rows
because its utilities aren't checked; a building's surface stays optional in the buyer's search and required in the
seller's *Caractéristiques*, as it is today for their types; the seller wizard has no "N réponses" summary line — the
counts are in its review's *Caractéristiques* line and in the mandate edit's group summary. Two points settled with the requester: the count
reads *étages* everywhere (its field stays `levels`), and a building's *Le bien* asks neither *Salles de bains* nor
*Places de parking* — it is counted by its units. Two points settled with the requester: the count
reads *étages* everywhere (its field stays `levels`), and a building's *Le bien* asks neither *Salles de bains* nor
*Places de parking* — it is counted by its units.

A land sale's *Le bien* (#287): `listing/bien.html?id=702` is the DRAFT of seller 302 — *Terrain*, *Résidentiel*, 800 m²,
no *Places de parking* (nor *Salles de bains*, *Chambres*, *Salons*, *Cuisines*, *Ameublement*, *Étages*, *Unités*,
*Étage*), and *Document de propriété (facultatif)* with *Titre foncier* and *Plan de bornage* checked, one option per
line (three rows at 390 px as at 1024 px), no owner line (the agent's answer is the seller's). *Terrain* is offered to a
sale under both *Résidentiel* and *Commercial* (#293), one row for both: `?id=702` opens it checked under *Résidentiel*,
and switching *Usage* to *Commercial* keeps it checked and selectable; #275 keeps it out of a rental's *Le bien* (a
legacy rental *Terrain* is hidden too). Its checklist row is
`listing.html?id=702` (*Terrain · 800 m²*, seven rows, nothing checked). Switching the type to *Maison* (or *Bureau*)
hides the documents and brings *Places de parking* back; switching back to *Terrain* shows them again with the agent's
ticks, and saving another type stores none (a hidden fieldset is saved empty, as for every question of the type).
`listing/bien.html?id=703` is a sent land listing (mandate 307): its two documents are checked and disabled with the
other answers, the hint gone, no action. `?id=704` is a sent listing whose agent recorded none of the seller's two
documents: the fieldset is hidden and only *Indiqué par le propriétaire : Titre foncier · Plan de bornage* remains,
outside anything hidden, under the surface — the seller's declaration survives its own hidden fieldset.
`?id=705` is a DRAFT from seller 309, who declared no document: nothing checked, no owner line; tick one and it reads
*Indiqué par le propriétaire : Aucun document déclaré*. The save error is the page's existing one (the surface's, or a
number's): the documents are optional, so they never raise one, and the save flow is unchanged. The empty and loading
states: 705 is the empty answer, the page has no loading state, and there is no new screen. Assumptions: each sample
listing has its own mandate (a mandate has one listing at most) — 307, 308 and 309 are land sellers with no card on
`index.html`, opened by URL; the sent samples also carry their audited place, GPS and five photos so their checklist
reads as sent; existing listings aren't seeded with their mandate's documents, and a legacy parking count on a land
listing is dropped the next time its section is saved. The narrow check: at 390 px the three options stack one per
line, the hint and the owner line wrap under the fieldset; at 1024 px they still take one line each.
One field per row and one option per row (review feedback): *Usage*, *Type de bien*, *Ameublement*, every count
(*Chambres*, *Salons*, *Salles de bains*, *Cuisines*, *Places de parking*, *Étages*, *Unités*, *Étage*), *Surface* and
*Document de propriété* each take the full width, and *Résidentiel* / *Commercial*, each type, *Non meublé* / *Meublé*
and the three documents each sit alone on their row — the count grid is single-column at every width (`.count-grid`),
and no fieldset of the page uses `choices__grid--2` (other pages keep it, `rejoindre.css` is unchanged).

The one rule set (#304): *Proposer un bien*, *Trouver un bien* and the mandate edit page now ask the same
questions for a type, from `NdUtil.propertyRules` (`assets/js/util.js`). *Immeuble* and *Terrain* are sold only; a
residential type asks no surface, its rooms unless it is a *Studio* or a *Chambre*, its parkings (a *Chambre*
included), its furniture on a sale as on a rental, and its documents on a sale; a commercial type asks its surface
and, on a sale, its documents; a sold *Immeuble* asks its *Étages* and *Unités*. The *Document de propriété* (seller)
and *Documents exigés* (buyer) are offered for every sale, optional, several or none; a rental never asks them. On
*Proposer un bien*, no follow-up question shows until a type is chosen — sale and rental alike — the *Document de
propriété* excepted, shown by every sale. The
price and the surface are grouped by thousands as typed and when re-shown, with the caret kept after the same digit.
The rate reads short like every displayed amount (#292) — *20,83M FCFA/unité*, *50K FCFA/m²* — while the price
input keeps its grouped digits.
A sale shows a read-only rate — price per m² for a *Terrain*, per unit for an *Immeuble* — rounded to the nearest
100 FCFA, never posted nor stored: under the surface / units at the seller's *Caractéristiques* step and at the
buyer's *budget* step, under the price field on the edit page. It is hidden without a usable amount and surface / unit
count (and while the buyer's units are *Indifférent*). This rule set supersedes the #273/#274 sample descriptions that
it changes: `?sample=sale` now opens on the type choices and the documents alone (the #273 preview is gone),
`?sample=house` on both wizards now shows the furniture and the documents, and `?sample=rental-building`
is now a rental *posted with* *Immeuble* (the type is no longer offered), not a rental-building review.

The *Proposer un bien* states (#304), one click away; each `?sample=` seeds the session once and opens the step
named, and the wizard can be walked from there:

| URL | State |
|---|---|
| `offer-property.html?sample=sale` | *Caractéristiques*, a sale whose type isn't chosen: the type choices and *Document de propriété* only — no follow-up question before a type is chosen; choose *Villa, maison* for furniture, rooms and parking (the surface stays out), choose *Terrain* for its required surface (the documents stay in both cases). |
| `offer-property.html?sample=rental-pending` | The same step for a rental whose type isn't chosen: the type choices only — no follow-up question, no documents, no rate. |
| `offer-property.html?sample=house` | A sold villa: *Ameublement*, *Nombre de chambres* and *Parking ou garage* asked, no surface, *Document de propriété* visible and empty (none ticked is valid). |
| `offer-property.html?sample=house-review-docs` | Its review: *Villa, maison · Meublé · 4 chambres · 2 places de parking*, then the three documents (*Titre foncier · Plan de bornage · Certificat de propriété*). |
| `offer-property.html?sample=house-review-none` | The same sale with no document: *Aucun document déclaré*. |
| `offer-property.html?sample=land` | A sold plot (45M, 800 m²): no rooms nor parking, its surface required and, under it, *Soit ≈ 56,3K FCFA/m² pour 800 m²* (rounded to 100). |
| `offer-property.html?sample=land-no-area` | The same without its surface: *Suivant* inactive; click it for *Indiquez la surface du terrain.* |
| `offer-property.html?sample=land-review` | The review of that sale: *45M FCFA*, then *≈ 56,3K FCFA/m² pour 800 m²*, then the availability; *Document de propriété* *Titre foncier · Plan de bornage*. |
| `offer-property.html?sample=land-review-none` | The same with no document: *Aucun document déclaré*. |
| `offer-property.html?sample=rental-room` | A *Chambre* let (60 000 FCFA): no *Nombre de chambres*, but *Ameublement* and *Parking ou garage* asked (parkings are new for a room), *Combien de places ?* once *Oui*; no surface, no documents, no rate. |
| `offer-property.html?sample=rental-studio` | A *Studio* let (90 000 FCFA): no rooms, *Meublé* checked, *Parking ou garage* *Non* (so no place count), no surface, no documents. |
| `offer-property.html?sample=rental` | A rental's review: no *Document de propriété* row, no rate line, *Location* under *Bien enregistré* once submitted. |
| `offer-property.html?sample=rental-land` | A rental posted with *Terrain*: *Terrain* is not offered under either usage, the answer is refused (*Choisissez le type de bien.* on *Suivant*). |
| `offer-property.html?sample=rental-building` | A rental posted with *Immeuble*, now sold only: the type isn't offered (no *Immeuble entier* in the *Commercial* list), the answer dropped, no count. |
| `offer-property.html?sample=building` | A sold *Immeuble entier* (Commercial, 850 m²): *Étages* and *Unités* to fill, six steps, *Document de propriété* visible. |
| `offer-property.html?sample=building-filled` | The same with 3 étages and 12 unités: *Soit ≈ 20,83M FCFA/unité pour 12 unités* under *Unités*. |
| `offer-property.html?sample=building-review` | Its review: the *Caractéristiques* line *Immeuble entier · 3 étages · 12 unités · 850 m²* (the counts aren't repeated in their own rows), *250M FCFA* then *≈ 20,83M FCFA/unité pour 12 unités*, *Aucun document déclaré*, no *Équipements* line, six steps. |

The *Trouver un bien* states (#304), same mechanics:

| URL | State |
|---|---|
| `find-property.html?sample=sale-pending` | *Décrivez le bien idéal*, a purchase whose type isn't chosen: *Nombre de chambres* and *Meublé ?* (required for a residential search), *Places de parking*, *Surface minimale* and *Quels documents exigez-vous ?* visible and optional. |
| `find-property.html?sample=rental-pending` | The same for a rental: rooms, furniture and parking, no surface, no documents; its type list offers no *Immeuble*. |
| `find-property.html?sample=house` | A house bought: furniture, rooms and parking asked, no surface, the documents visible (none ticked is valid). |
| `find-property.html?sample=purchase-review-docs` | Its review: *Maison · 4 chambres · Non meublé · 2 places de parking*, *Documents exigés* *Titre foncier · Plan de bornage · Certificat de propriété*. |
| `find-property.html?sample=purchase-review-none` | The same without a document: *Aucun document exigé*. |
| `find-property.html?sample=rental-room` | A *Chambre* let: no rooms, *Meublé ?* and *Places de parking* asked, no surface, no documents. |
| `find-property.html?sample=rental` | A rental's review: house, 3 chambres, *Non meublé*, 1 place, no *Documents exigés* row, no rate line. |
| `find-property.html?sample=land` | A plot bought (250M, 800 m²): its required surface is seeded on the *bien* step, and the *budget* step shows *Soit ≈ 312,5K FCFA/m² pour 800 m²*. |
| `find-property.html?sample=land-review` | Its review: *Budget total* *250M FCFA*, then *≈ 312,5K FCFA/m² pour 800 m²*, then the horizon; *Documents exigés* *Titre foncier · Plan de bornage*. |
| `find-property.html?sample=building` | An *Immeuble* bought (850 m²): *Nombre d'étages* and *Nombre d'unités* to fill, each with *Indifférent*, six steps. |
| `find-property.html?sample=building-any` | The same with both *Indifférent*: *Suivant* active, the counts sent as null. |
| `find-property.html?sample=building-budget` | Its *budget* step, 12 unités and 250M: *Soit ≈ 20,83M FCFA/unité pour 12 unités*. |
| `find-property.html?sample=building-budget-any` | The same with the units *Indifférent*: no price-per-unit line. |
| `find-property.html?sample=building-review` | Its review: the *Bien recherché* line *Immeuble · 3 étages · 12 unités · 850 m² minimum* (the counts aren't repeated in their own rows), the budget then the price per unit, no *Indispensable* row. |
| `find-property.html?sample=building-review-any` | The same with both counts *Indifférent*: the line reads *Immeuble · étages indifférents · unités indifférentes · 850 m² minimum*, with no rate. |
| `find-property.html?sample=rental-building` | A rental posted with *Immeuble*: the type isn't offered and the answer is dropped; the *Commercial* list offers *Boutique*, *Bureau*, *Entrepôt* and *Indifférent* only. |
| `find-property.html?type=RENTAL` / `?type=SALE` | Start with the project preselected, answer the usage, then open the type step: a rental offers no *Immeuble* (nor *Terrain*), a purchase offers *Terrain* under both *Résidentiel* and *Commercial*. |

The mandate edit page (#304): `mandate/edit.html?id=310` (URL only, no card) is a land seller's *LISTING · SALE* —
*Surface* re-shown grouped (*1 200*), *Prix* *60 000 000*, *Soit ≈ 50K FCFA/m² pour 1 200 m²* under it,
*Document de propriété* with the three documents checked; the group's summary reads *Terrain · 1 200 m²*.
`?id=305` (URL only) is the sold *Immeuble*: *Étages* 3, *Unités* 12, *Soit ≈ 20,83M FCFA/unité pour 12 unités*,
no rooms, parkings nor amenities, the documents visible and empty. `?id=104` (accept offer 104 first) is the buyer's
*SEARCH · SALE* for a plot: *Documents exigés* with *Titre foncier* and *Plan de bornage* checked, *Surface* 500,
*Soit ≈ 30K FCFA/m² pour 500 m²*; no furniture. `?id=201` is the ordinary rental: no documents, no rate, its
surface not asked — the 150 m² it stores is kept on save. `?id=208` and `?id=209` are the stored rental *Terrain*:
the type stays checked and enabled, its surface shown, no documents nor rate. `?id=210` (URL only) is the stored
rental *Immeuble*: checked and enabled under *Commercial*, its *Surface* (300) and *Ameublement* (*Non meublé*) asked
as the rental questions it had, no counts, documents nor rate, and *Enregistrer* keeps its answers. 301 and 302 are
signed, so their edit page is the locked view, as before.

Assumptions: 104 needs its offer accepted on `index.html` before its edit page opens; 208, 209, 210, 302, 305, 306
and 307–310 have no card on `index.html`, so they open by URL; the edit page's surface stays optional, a land sale
included, unlike the wizards' required plot surface; a question the page no longer asks keeps the mandate's stored
answer (201's 150 m², any count or documents list it doesn't show), and a field it shows saves the agent's answer
(the rental building's furniture is shown and pre-filled); the rate line is display only, never sent nor stored, and
the review repeats it without *Soit*; a rental *Immeuble* is no longer offered but a stored one keeps its type and
its rental questions (surface and furniture); commercial types ask no parkings (the story's *Target rules* table, not
today's buyer rule); furniture is asked for a residential sale and a *Chambre* asks its parkings (both settled
2026-11-24).

Narrow and empty/error checks: at 390 px the grouped *Prix* / *Surface* inputs keep one field per row, the rate line
wraps under the surface / unités and the documents options sit one per line; at 1024 px each rate line takes one line,
the documents options still take one per line, and the edit page keeps its groups stacked, its type list one per row
and its documents one per line.

No surface typed means no rate line (`?sample=land` on either wizard, clearing the surface on its own step; `?id=104`
clearing *Surface*); the buyer's units *Indifférent* hide the price per unit (`?sample=building-budget-any`); no
document declared reads *Aucun document déclaré* (`?sample=house-review-none`, `?sample=land-review-none`) and none
required *Aucun document exigé* (`?sample=purchase-review-none`); a rental has no documents at all. The errors are the
pages' own and grouping doesn't break them: *Indiquez la surface du terrain.* (`?sample=land-no-area`), the seller's
price floor (*Indiquez un prix d'au moins 1M FCFA.* below 1 000 000), the counts' bounds (*Indiquez un nombre entier,
de 1 à 30* / *à 500*), the buyer's budget floor (*Indiquez un budget d'au moins 1M FCFA.*), the surface's minimum (*au
moins 5 m²*), the edit page's price (*Indiquez le budget, en FCFA.* for 104, *Indiquez le prix, en FCFA.* for 305 and
310) and its surface (*0* is refused). The states above load nothing asynchronously — the type, documents and rate
questions are answered from the session — so there is no loading state.

The empty and error states: `index.html?assignments=empty` (an agent without offers: no *Mandats proposés* section) and
`index.html?mandates=empty` (no mandate in progress: the section's empty line). On `mandate/edit.html?id=104`, submit
without a price: the error names the sale's *budget* (*Indiquez le budget, en FCFA.*). On
`listing/conditions.html?id=501`, the section is *Prix et conditions*: submit without a price for its error, and note
that the caution, advance, lease term and notice fields are absent (a sale saves them empty) and that
`listing.html?id=501` summarises it as the sale price only.

A sold sale listing: after `mandate.html?id=301&listing=published` and the closing of the #258 paragraph below,
`listing.html?id=601` is the villa's listing, tagged *Vendu*, with no section to fill.

The sale match cards are `mandate.html?id=303` and `?id=304`: the buyers of the seller's villa (301), with matches
9301–9303 — *Prix*, *Disponibilité*, *Disponible avant votre achat*; 303's second match is another agent's villa
(co-brokerage).

Closing a sale (#258): `mandate.html?id=301&listing=published` shows the seller's villa published (listing 601) with
the buyers it was sent to, then *Fermer le mandat* opens `mandate/close.html?id=301&listing=published`: the
counterpart step offers Mireille Tchoumi and Patrice Owona, closing with one closes their search too, records
*Acheteur : …* on the seller's page and leaves the listing *Vendu* (`listing.html?id=601`); *Vendu à un autre
acheteur* records the outside deal instead. `mandate.html?id=303` is the buyer's villa search and
`mandate/close.html?id=303&step=listing` its counterpart step: closing on another agent's villa (Clarisse Mbarga's)
only closes the search. `?counterparts=unavailable` and `?counterpart=gone` show the counterpart step's two failures
(the list unreadable, the answer kept no longer available).

The contract (stories #257 and #424): `mandate/contract.html?id=302` (a sale's *Commission* pre-filled with the
contract's 7 %, suffix *% du prix*), `?id=301` (5 %), `?id=104` (a sale with no contract yet: the 5 % default),
`?id=201` (a rental with no contract: 8,33 %, suffix *% du loyer total*) and `?id=202` (a rental whose contract
states 10 %, and *Renvoyer*); submit the commission blank, 0, 21, 8,333 or "abc" for its error (*Indiquez un
pourcentage de 1 à 20, avec deux décimales au plus.*), the other answers kept, and note the three terms stack on a
phone; 8,33, 8.33 or 8 sends (the prototype stores the terms and opens the mandate page). `mandate.html?id=301` and
`?id=302` show *Termes du contrat* with the commission row (5 % and 7 % du prix de vente); `mandate.html?id=203` and
`?id=204` a signed rental's terms, *8,33 % du loyer total sur la durée du bail signé* (204's contract also states a
5 000 FCFA visit fee), `?id=202` a rental's terms not signed yet (10 %, no *Signé le*), and `?id=104` / `?id=201` no
terms section at all (no contract).

A contact e-mail refused by ndopify-server (#380) — historical since #717: the server no longer calls SES or answers
`400 EMAIL_ADDRESS_INVALID` (since #717), which it once returned when Amazon SES rated the address's mailbox
undeliverable; any 400 now keeps the review's *Envoi impossible pour le moment.* line. The two public wizards'
removed state stays in this prototype as its record: back to the contact step, every answer kept, the e-mail flagged
(`aria-invalid`, « Cette adresse email n'est pas valide. ») and *Suivant* reading *Revenir à la revue* — *Précédent*
opens the review too, and the contact step never posts by itself. The review's global line isn't simulated (the valid
submission is unchanged). Each `?sample=` seeds the session once, like every other one; the loading state doesn't
apply (the form is one full-page post), and the submit stays the prototype's simulation (it never posts —
production's 400 now keeps the review's error while the address is unchanged):

| URL | State |
|---|---|
| `find-property.html?sample=email-invalid` | Historical since #717 — the buyer's contact step after the refusal: all answers kept, the e-mail flagged, *Revenir à la revue*. |
| `find-property.html?sample=email-invalid-empty` | Historical since #717 — the same with the name, WhatsApp and contact period blank (only the e-mail typed): the sentence wraps under the field at 320 px, nothing scrolls sideways. |
| `offer-property.html?sample=email-invalid` | Historical since #717 — the seller's contact step after the refusal, the same state. |
| `offer-property.html?sample=email-invalid-empty` | Historical since #717 — the same with only the e-mail typed. |

The customer's nationality (#448). Each `?sample=` seeds the session once; no loading state applies (server-rendered):

| URL | State |
|---|---|
| `find-property.html?sample=contact` | The contact step blank: *Nationalité* on *Choisissez un pays*, *Cameroun* first in the list. |
| `find-property.html?sample=email-invalid` | Historical since #717 — the same step filled (*Cameroun*), the e-mail refused: the summary lists that one error (the server no longer answers that refusal). |
| `find-property.html?sample=nationality-missing` | The step as the server re-renders a POST without a nationality (or with a hand-edited unknown code): the summary on top, focused, *Indiquez votre nationalité.* under the field, every other answer kept. |
| `find-property.html?sample=rental` | A review with *Nationalité : Cameroun* in *Vos coordonnées*. |
| `find-property.html?sample=nationality-expat` | A review with *Nationalité : France*. |
| `offer-property.html?sample=contact`, `?sample=nationality-missing`, `?sample=nationality-expat` | The seller's wizard, the same states. |
| `index.html` | *Mandats proposés*: offer 103 (a French customer) carries the *Expat* badge on the left of its CTA row, above the buttons below 640 px; 101, 104 (Cameroonian) and 102 (no nationality) carry none. |
| `mandate.html?id=203` | The contact card: *Nationalité : Cameroun*, no badge. |
| `mandate.html?id=202` | *Nationalité : France* with the *Expat* badge. |
| `mandate.html?id=201` | *Nationalité : Non renseignée* (a mandate created before #448), no badge. |
| `mandate/edit.html?id=202` | The *Nationalité* group folded on *France*; open, the select preselected, no *Non renseignée* option. |
| `mandate/edit.html?id=208` | A mandate without one: *Non renseignée* selected; kept, the save leaves it unset (`?id=201` too, whose save also needs its lease term, #445). |

To review #409 (accepting an offer lands on its mandate), accept an offer on `index.html` (*Accepter* on **101**,
**104**, **102** or **103**): the page moves to that mandate with the success alert. One URL per party (the flash is
this prototype's `?outcome=accepted` switch: the URL replays the whole accept — the mandate unlocks, the offer leaves
*Mandats proposés* — and the switch is consumed like `saved`, so a reload keeps the page without repeating the
alert):

| URL | State |
|---|---|
| `mandate.html?id=101&outcome=accepted` | A client's search (101, a rental offer): *Mandat accepté. Le client est prévenu et reçoit vos coordonnées : contactez-le dès maintenant pour démarrer l'accompagnement.* above Aïcha Mbarga's contact card and the *Assigné* panel. |
| `mandate.html?id=104&outcome=accepted` | A buyer's search (104, a SALE offer): the same alert with *L'acheteur…*, the *Vente* badge beside the title and *Acheteur* as the contact card's role. |
| `mandate.html?id=102&outcome=accepted` | A landlord's property (102, an offer): *… Le bailleur est prévenu …*, *Bailleur* as the contact card's role. |
| `mandate.html?id=305&outcome=accepted` | A seller's listing (305, SALE, a building; an `ASSIGNED` sample, not one of `index.html`'s offers — 301 and 302 are already signed, so they cannot carry an acceptance): *… Le vendeur est prévenu …*, *Vendeur* as the contact card's role. |

Accept one offer and come back (the header's logo, then *Mes mandats*): the offer is gone from *Mandats proposés* —
the section disappears when it was the last one — and the accepted mandate is under *Mes mandats* with the *Assigné*
tag, its count and intro line following; a reload keeps it (the session's `localStorage`), and `?assignments=empty`
still shows an agent without offers. At 390 px the alert and the contact card stack in one column, the sentence wraps
under the title and nothing scrolls sideways. Divergence from production, as with the prototype's other switches: the
accept is a JavaScript simulation and `?outcome=accepted` is its flash, so the no-JavaScript path is not demonstrable
here (production redirects server-side and `home.js` does not intercept the accept form). *Mandat refusé* (a decline)
and the *Délai expiré* warning are unchanged; the `closed` / `error` outcomes are unchanged too, and still have no
sample of their own.

To review #358 (the e-mailed Telegram link, and disconnecting), one URL per state. The token lives only in the
e-mail: no state shows it, a code nor a part of one, and the e-mail address is never printed on the page.

| URL | State |
|---|---|
| `telegram.html` | Not connected, the default and the static render: the three steps, *Demandez votre lien* first, *Recevoir mon lien par e-mail* the page's one primary action. |
| `telegram.html?sent=1` | *Lien envoyé* — the account's e-mail, the Telegram device, 15 minutes and single use — and step 1's button demoted to an outline *Recevoir un nouveau lien*. |
| `telegram.html?sent=expired` | The pending link expired: no alert and step 1's button back to primary. On production the pending state is only the session's expiry, so this is the default emphasis. |
| `telegram.html?connected=1` | Connected: *Telegram connecté* and *Vos notifications arrivent sur Telegram, et par e-mail si vous le déconnectez.* (#433), no steps, and *Déconnecter Telegram* (danger, not the page's primary). |
| `telegram.html?connected=1&disconnect=1` | The confirmation panel: *Déconnecter Telegram ?*, what returns to e-mail and the promise of a new link for another chat, *Déconnecter Telegram* (danger) and *Annuler*; the action above gives way to the panel. |
| `telegram.html?connected=1&outcome=disconnected` | Back to the not-connected page with the neutral success alert *Telegram déconnecté. Vos notifications arrivent de nouveau par e-mail.* |
| `telegram.html?error=already` | *Votre compte Telegram est déjà connecté.* (a stale tab; production may also render it on the connected page, `?connected=1&error=already`). |
| `telegram.html?error=failed` | *L'envoi du lien a échoué. Réessayez dans quelques instants.* |

Journey (UX-1). The agent — in the field, on a phone, already reading Telegram — decides to move its mandate
notifications there; it leaves the app for its inbox, then for Telegram, then comes back. The flow is the story's (this
module keeps no separate journey map): ask for the link, open it on the Telegram device, press *Démarrer*, return to a
connected page. Emotional risk points: leaving the page for an inbox and a chat with no proof in the app (the
*Lien envoyé* alert and step 3's return sentence), a link that seems to do nothing (step 2's sentence about opening
it on the phone), and disconnecting by mistake (the confirmation panel and *Annuler*). States (UX-2): default, link
sent, expired pending, connected, disconnect confirmation, disconnected, and the two errors — the page reads one flag
and posts one form at a time, so there is no empty, loading nor partial state.

At 390 px and 320 px the step's button and the confirmation's two buttons take their whole column, the alerts, the
step notes and the panel wrap inside the page, nothing scrolls sideways and every control keeps its 44 px target;
above 640 px the buttons take their natural width. Tab order is the reading order: skip link, header, *Retour à
l'espace agent*, then the step's button or (connected) *Déconnecter Telegram*, then *Annuler* — nothing opens on
hover and no panel traps focus. The page needs no JavaScript: the default static markup is the not-connected render,
production renders every other state server-side, and the `?` switches are this prototype's state selector (as
`telegram.js` says).

Assumptions: production's routes are `POST /telegram/link` and `POST /telegram/disconnect`, with the confirmation
opened by `GET /telegram?disconnect=1` (the prototype posts to those paths and the `?` URLs only pick a state); the
error alert drops its old *Connexion impossible* title, which contradicted *Votre compte Telegram est déjà
connecté.* and added nothing to either complete sentence — the two messages are unchanged; the connected page keeps
the h1 *Connecter Telegram* and the intro as the page's name, since the story names no other title; the disconnect
trigger is the app's destructive button (`btn--danger`, as *Supprimer le document*) and the panel replaces it while
open (as an offer's decline confirmation replaces its actions), so only one *Déconnecter* is offered at a time; the
page shows neither the token nor the account's e-mail address (only « l'adresse e-mail de votre compte »). The
critique's two findings left standing are the app's own: white on `--primary` at 4.1:1 on every primary button
(DESIGN.md's dedicated token, untouched by this story) and Montserrat as the brand font — this page introduces neither.

To review #424 (a rental mandate's commission is a rate of the signed lease's total rent), one URL per state. The
*Commission* field now belongs to every mandate, and the mandate page finally carries production's *Termes du
contrat*:

| URL | State |
|---|---|
| `mandate/contract.html?id=201` | A rental with no contract: *Commission* 8,33, suffix `% du loyer total`, the hint naming the signed lease's total rent; *Envoyer au client*. |
| `mandate/contract.html?id=202` | A rental whose contract states 10, and *Renvoyer* (PENDING_APPROVAL): the field re-opens on the contract's own 10, not the default. |
| `mandate/contract.html?id=301` | A sale's contract at 5: suffix `% du prix`, the hint naming the final sale price. |
| `mandate/contract.html?id=302` | A sale's contract at 7. |
| `mandate/contract.html?id=104` | A sale with no contract yet: the 5 default. |
| `mandate/contract.html` | The static render, without JavaScript: 201's rental form (8,33, `% du loyer total`), enabled, required and posted as is — no `data-sale-only` any more. |
| `mandate.html?id=203` | A signed rental's *Termes du contrat*: *Durée* 6 mois, *Commission* *8,33 % du loyer total sur la durée du bail signé*, *Aucun frais de visite*, *Signé le* / *Valable jusqu'au*; above *Vérification du propriétaire*. |
| `mandate.html?id=204` | A signed rental whose contract also states 5 000 FCFA of visit fee (*5 000 FCFA* in the row). |
| `mandate.html?id=202` | A rental's terms before signature: 10 %, no *Signé le* nor *Valable jusqu'au*. |
| `mandate.html?id=301` / `?id=302` | A sale's terms: *5 % du prix de vente* / *7 % du prix de vente*. |
| `mandate.html?id=104` / `?id=201` / `?id=305` | No contract: no *Termes du contrat* section at all, hence no commission row. |

The field's error is one message under it, the other answers kept: type blank, 0, 21, 8,333 or "abc" and submit (*le
taux 8,33, 8.33 ou 8 passe*); the prototype stores the terms in the session and opens the mandate page, whose section
then shows the rate just typed. Check the new terms row at 390, 768 and 1440 px: the rows stack label over value
below 640 px, the rental's longer sentence wraps inside its value (its last two words bound, so no line ends on
*signé* alone), and the send page's three terms stay one per line. The commission field reserves `10rem` for the
longest suffix (`% du loyer total`): measured at 320, 390, 768 and 1440 px, the number keeps 9 px clear of it with
`8,33` as with `20`, and a sale's shorter `% du prix` sits further right; a tighter value would touch it. With
JavaScript off the send page is 201's rental render — the field written, enabled and required, and posted as is; the
mandate page's *Termes du contrat* is production's server render, which this prototype fills from the sample like its
other JS-rendered sections.

Journey (UX-1). The agent — in the field, on a phone — has just had the customer's mandate accepted and sends the
terms the customer signs: it re-reads the duration, states the commission it will be paid, as a rate of what the deal
is worth (the sale price, or the signed lease's total rent over its duration), and the visit fee, then sends. The
customer asks the same question later ("et ta commission ?"), and the agent opens the mandate page and reads the same
words. Emotional risk points: a fee that reads differently on the mandate and on the signed contract, a rate typed
wrong on a document the customer signs (the field opens on the contract's own value, the default is the tenant's,
and the range admits two decimals for the one-month-per-12 8,33), and an ambiguous base on a rental (the suffix, the
hint and the terms row all name the signed lease's total rent). States (UX-2): the type's default on a mandate
without a contract, the contract's own rate on a re-opened one, *Renvoyer* for PENDING_APPROVAL, and the field's
error — the page is one full-page post, so there is no empty, loading, partial nor denied state of its own.

Critique (UX-4). A delegated single-context review (the designer runs as a subagent, with no isolated reviewer): the
detector at 390×844, 768×1024 and 1440×900 on `mandate/contract.html?id=201`, `?id=301` and on `mandate.html?id=203`,
`?id=204` and `?id=302`, plus the geometry above; the field's error state was checked at 390 px in the browser (one
message, `aria-invalid`, focus on the field, every answer kept). Two findings stand, both the app's own and
untouched by this story: white on `--primary` at 4.1:1 on every primary button (DESIGN.md's dedicated token, already
recorded by #358) and Montserrat as the brand font. Fixed: at 390 px the rental commission row broke after *bail* and
left *signé* alone on its second line — the label binds *bail signé* (a no-break space in `commissionLabel` and in
the static row), so the value breaks into two balanced lines. Left standing: the one-word last lines the detector
reports in the *Vérification du propriétaire* and *Documents* hints at 390 px (advisory; #298 / #329 copy this story
doesn't touch) and *paiement.* alone in the contract page's unchanged *Ndopify ne perçoit aucun paiement.* sentence,
whose wrapping follows the tenant's e-mail length in production. The static `--changed` pass additionally reports the
`src`-less image placeholders of `mandate.html` and the shared status pills' padding: false positives, as the script
fills and reveals those images and the pills' inset comes from their own CSS at render (the URL scans see neither).

Assumptions: the defaults 5 and 8,33 mirror the server's `sale-commission-rate` / `rental-commission-rate`; the
send page's submit is this prototype's simulation (it stores the terms in the session and opens the mandate page,
where production re-renders the field's error with every answer kept); every sample's contract runs 6 months, and
204's 5 000 FCFA visit fee is this prototype's; 202's 10 % is the "another rate" sample. The contract page is
reachable in production on an ASSIGNED / PENDING_APPROVAL mandate only: 201, 202 and 104 are those states, and 202 is
the reachable re-opened contract (*Renvoyer*); 301 and 302 are signed samples kept from #257 to show a sale's stored
rate, so their page is a sample, not a reachable state. No separate PENDING_APPROVAL sale sample is needed: the
state is read the same way whatever the type, 302 covers a sale's stored rate and 202 the re-opened one. A legacy
rental contract with no stored rate (acceptance criterion 10) is server-side and is not sampled — production keeps
it and shows no commission row; the contract hint's e-mail now follows the mandate (201's *jp.fotso@example.com*)
instead of the stale *ray@gmail.com*.

To review #425 (a hosted co-brokerage visit inside its proposal card), open `mandate.html?id=203&listing=published`
(*Propositions et visites*): *Visites à venir* (3) — Clarisse Mbarga's client, the checked-in video visit (*En cours*),
with her standard card at the bottom; Hervé Mbarga's own confirmed visit, unchanged; Paul Etame's client, a confirmed
visit (*Sur place*); then *Intéressés* (1) — Nadège Atangana, no visit, its *Intéressé* tag kept; *En attente* (1) —
Carine Ndongo; *1 refusé* in the outcomes line. No *Visites d'autres agents* section follows the proposals any more.
The hosted block is the slot, the type and the *En cours* pill only: no listing line, no second agent card, no visit
link, no customer. The mock's third hosted visit (match `2079`) has no card and renders nowhere. The home page's
block is untouched: `index.html#co-brokerage-visits-title`. States: `&proposals=none` on the same URL shows the
section's empty sentence (no card, no hosted block); `mandate.html?id=203` without `&listing=published` has no
*Propositions et visites* at all; the RENTED / SOLD statuses go with the listing and show it no more.

Journey (UX-1). The landlord's own agent (B), in the field, opens the mandate page to follow its published listing:
who wants it, what is booked, and when it visits. The story serves that single reading; its risk points are a visit
shown twice (once as an *Intéressé* card, once in a section of its own) and a listing agent who could mistake another
agent's visit for one of its own. The fix answers both: the visit lives where the client lives, reads as read-only
(no action, no link) while the card's organizer footer says whose it is. States (UX-2): default (the groups above),
empty (the section's existing sentence, unchanged), a listing not PUBLISHED (no *Propositions et visites* at all),
partial/error (the existing reads failing leave their warning or the section out; a failing hosted read renders the
cards without the hosted block — nothing breaks the card), denied (another agent's listing stays the read-only lens,
untouched), loading (none: the prototype is static and every state is server-rendered). Narrow: no horizontal scroll
at 390 px; the block's type line and its pill wrap, not overflow.

Critique (UX-4). The detector at 390×1000, 768×1000 and 1440×1000 on `mandate.html?id=203&listing=published`: no new
finding. Its nine warnings are the prototype's own, untouched by this story — the `src`-less agent photo placeholders
(filled by the script, other cards), the shared `.status-tag` padding (its inset comes from the CSS at render), and
Montserrat/the Google Fonts link (the brand font, already recorded). Fixed while reviewing: the hosted block first
put its type on the slot's line; the slot now leads alone and the type line carries the pill, so nothing competes at
390 px. Left standing: the type is set at `--step-hint` (a visit's secondary fact next to the card's title) and the
tag sits at the line's end where the width allows — a choice, not a defect.

Assumptions: a proposal card carries at most one hosted visit (the co-brokerage summary is one per visit, the card is
one per match — a second one on the same match would need its own slot in the block); the hosted block is
server-rendered in production, the prototype's `fillHostedVisit` only simulates the projection; the checked-in
sample's slot is the visit's scheduled time, not its check-in time (the summary carries neither a `checkedInAt` nor a
duration); the co-brokerage read failing shows no warning of its own — the brief's "degrades without breaking the
card" — and the section's existing visits warning is production's, not this prototype's.

To review #427 (a mandate's co-brokerage share and its estimated amount), start on `mandate.html?id=301`: the
*Co-courtage* section sits just above *Termes du contrat*, after *Propositions et visites* / *Biens
correspondants*. Revision 2026-11-30: the two card blocks now lead with the rate, so review `mandate.html?id=204`,
`?id=303`, `?id=301&listing=published` and `?id=203&listing=published`; the mandate section, the form and the
listing's quiet line are unchanged. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=301` | A sale with a known rate and base: *50 % — 6,25M FCFA (sur 250M FCFA)*, the hint *Estimé sur le prix du mandat ; le montant définitif dépend de la vente.*, *Modifier* (Actif). |
| `mandate.html?id=302` | A non-default share: *40 % — 1,26M FCFA (sur 45M FCFA)* (7 % of 45M, then 40 %). |
| `mandate.html?id=202` | A rental: *50 % — 72K FCFA (sur 1,44M FCFA)* (10 % of 12 × 120 000), the hint *Estimé sur 12 mois de loyer ; le montant définitif dépend du bail signé.* (revision 2026-12-01: was *Estimé sur le loyer du mandat ; …*, which read as the monthly rent); *En approbation*, *Modifier*. |
| `mandate.html?id=204` | A signed rental with no lease term: *50 %* alone, no amount, no base. |
| `mandate.html?id=201` / `?id=104` (once offer 104 is accepted on `index.html`) | No contract: the share alone; 201 is a renter, 104 a buyer. |
| `mandate.html?id=305` | A zero share and no contract: *0 %* alone; *Assigné*, *Modifier*. |
| `mandate.html?id=301&price=none` | A contract but no price: *50 %* alone. |
| `mandate.html?id=311` | A cancelled mandate: *30 % — 900K FCFA (sur 60M FCFA)*, no *Modifier*. |
| `mandate.html?id=301&coBrokerage=saved` | The confirmation *Co-courtage enregistré.* above the contact card. |
| `mandate/co-brokerage.html?id=301` | The form, pre-filled *50*; `?id=302` reads 40, `?id=305` 0, `?id=311` 30 (a direct URL only: production redirects a non-active mandate to its page). |
| `mandate/co-brokerage.html?id=301&errors=invalid&value=51` | The one French error *Indiquez un nombre entier de 0 à 50.* under the field, `aria-invalid`, focus on the field, *51* kept. |
| `mandate.html?id=204` | The co-brokerage match card (9009): a plain line under the card title, above the facts and the visit — *Co-courtage : **50 % - 150K FCFA***, only the figure bold, left-aligned right after the label, no box or tint (revision 2026-12-01: was *Co-courtage de l'agent du bien : 50 % — 150K FCFA* in a tinted block); Clarisse Mbarga's footer at the bottom; the own-inventory cards show no block. |
| `mandate.html?id=303` | The other co-brokerage match (9302): the same line under the title, *Co-courtage : **40 %*** alone, no amount — its base not computable. |
| `listing.html?id=5001` / `?id=5001&match=9009` | Another agent's published listing: the same line in the *Bien d'un autre agent* block — *Co-courtage : **50 % - 150K FCFA***, only the figure bold — with or without the match. |
| `mandate.html?id=301&listing=published` | The published villa's *Propositions et visites*: the card of another agent's client (3022, Paul Etame, *Client d'un autre agent*) shows the same plain line under its title, above the visit info — *Votre co-courtage : **50 % - 6,25M FCFA***; the own-client cards (3031, 3041) show no block. |
| `mandate.html?id=203&listing=published` | The published rental's proposal cards for other agents (2033 Clarisse Mbarga, 2044 Paul Etame): the same highlighted block, the rate *50 %* alone, same size and weight — the share alone, its mandate has no lease term; the own-client cards (2041, 2071, 2061, 2081) show no block. |

Submit the form for real: change 301's 50 to 30, *Enregistrer*, and the mandate page shows *30 % — 3,75M FCFA*
with *Co-courtage enregistré.*; the session then keeps it. Closing 301 with `mandate/close.html` uses the final price
in the estimate once the mandate is CLOSED. With JavaScript off the form is still a plain form (this prototype has no
server behind it, so a submit has nowhere to go; production checks it and redirects with the field's error or the
confirmation); the mandate page's section is production's server render, which this prototype fills from the sample
like its other JS-rendered sections. The estimate and the base use the tenant's compact money format (`compactMoney`:
K/M/G, the tenant's decimal separator, never a full grouped number), like the match card's *150K FCFA*. The
*Propositions et visites* line is server-rendered with its card in production; the prototype builds those cards from
the sample like the rest of the mandate page (its no-JS render). At 390 px the row stacks the label over
the value, the amount and the base wrap as words, and no page scrolls sideways; at 768 and 1440 px the row reads label
left, value right. The *Modifier* link is the only action, 44 px, with the accessible name *Modifier le co-courtage*;
the match and proposal blocks are `.co-brokerage-highlight` under their card's title (above the facts / visit), not
info callouts: the label on its own line, then the rate in the card's fact size and bold, the amount beside it; the
listing line is the one quiet note in its *Bien d'un autre agent* block; neither is a link or a button. At 390 px the
block is two tight lines (label, then figure) inside the card, no page scrolls sideways and the cards stay a compact
list; from 640 px up the label and the figure share one line, label left, figure right. Since #440 the rate is at the
card's fact size (`--step-hint`), 700 against their 400/600, and the amount at 600 — the label and the weight carry
the emphasis, never the colour alone.

Journey (UX-1). The agent — in the field, on a phone — weighs a co-brokerage before proposing or accepting another
agent's listing: what share of its commission is at stake, and what that is worth on this mandate. The emotional risk
is the one the pitch names (*se faire contourner*): a collaboration whose split is not readable, or a figure read as a
promise. The section answers both by naming the share and the estimate, with the hint that the final amount depends on
the deal; the read-only surfaces carry the share with the other agent's card — *de l'agent du bien* on a match or a
listing, *Votre co-courtage* on the listing agent's own proposal card — while an own-inventory match and an
own-client proposal card stay silent (there is no co-brokerage to price). Revision 2026-11-30: on the two match /
proposal cards the rate is now the leading figure, not a secondary line, so an agent scanning a list of properties
sees what the collaboration is worth before the card's facts; the read-only listing line deliberately stays quiet (it
is not a match card). #440 toned that figure down to the card's fact size and weight — a fact, not a badge; see its
record below. The module's journey map (2026-10-11) covers login and KYC only; this mandate-follow-up flow is
taken from the story brief, and the map owner should add it from this note.

States (UX-2). Default (share + amount + base + hint); no amount (share alone: no contract 201/104/305, no lease term
204, no price `?price=none`); share 0 (305); saved (the flash and the updated row); closed/cancelled read-only (311,
and 301 after closing); the form default, the form error and the form's success; the match card with an amount
(9009), with the share alone (9302), and no block on an own-inventory card or when the co-brokerage read fails (the
card renders with no block and no separate error line); the listing with and without `?match=` (the quiet line); the
*Propositions et visites* card for another agent's client with an amount (301's 3022) and with the share alone
(203's 2033/2044), none on an own-client proposal card; the block at 390 px (label above the figure, two tight lines)
and from 640 px up (one line), at 768 and 1440. A zero share on a card would show the same badge (*0 %*): the helper
does not special-case it, and the samples have no zero-share match / proposal card — 305 covers the zero share on the
mandate section. No loading state: the share and its estimate come with the mandate, in the same read (production
renders them server-side). No separate error state on the section: a mandate that can't be read is the page's locked
view. Denied: the read-only status has no *Modifier*.

Critique (UX-4). The detector at 390×844, 768×1024 and 1440×900 on the pages above, including
`mandate.html?id=204`, `?id=303`, `?id=301&listing=published` and `?id=203&listing=published` for the revised cards:
no new finding. Its warnings are the prototype's own — the `src`-less agent photo placeholders (filled by the
script), the shared `.status-tag` inset, Montserrat/the Google Fonts link (the brand font), white on `--primary` at
4.1:1 (DESIGN.md's token, already recorded by #358/#424) and the existing stragglers in the other sections
(*vérifiée.*, *2026*, *cours*, *nom.*, *autre).*, *publiés.*). Fixed while reviewing the original story: the estimate
and the base read compact, with K/M/G (*6,25M FCFA*, *250M FCFA*, *72K FCFA*, *1,44M FCFA*), never a full grouped
number, as the match card already did; the read-only listing line stays quiet, one size down; the form's hint is one
size down, scoped to this page in `home.css` (`[data-page="mandate-co-brokerage"] .field__hint`), so the contract page
stays as it is. Revision 2026-11-30, fixed: the card's muted info callout is replaced by `.co-brokerage-highlight` —
the rate is a filled info badge at `--step-h4` / 700, the amount at `--step-body` / 700, the label at `--step-hint` /
600 — so the share reads before the facts; the block keeps the info pair (8.5:1) and its emphasis is never colour
alone (the label text, the size and the weight). #440 replaced that badge with the card's fact size (`--step-hint`),
the rate 700 and the amount 600, so the emphasis is the label and the weight. At 390 px it is two lines and the card
still scans as a list; at 768 and 1440 it is one line, and no page scrolls sideways. Left standing: the warnings
listed above, the prototype's own, untouched by this story. The static file pass additionally reports the `src`-less
images and the status pills: false positives, as the script fills and reveals those images and the pills' inset comes
from their CSS at render.

Assumptions: the share is the mandate's own field, default 50, whole number 0–50, and production computes the
estimate — this prototype's script mirrors the server's arithmetic on the sample's stored rate and base and invents
no rate; the contract's rate is the one #424 stores
(a sale's default 5, a rental's 8,33), and the base is the mandate's price — the final price (the agreed rent on
a rental) once CLOSED — or, on a rental, that price × the lease term; 202's `leaseTerm: 12` is this prototype's
sample answer, not a saved production value; the
prototype's `?price=none` is the missing-price state; a 0 % share with a known base reads *0 FCFA* (a computed
zero — only a missing figure shows the share alone), and the hint keeps the story's estimate wording on every status,
while a CLOSED mandate's row shows the final price (the agreed rent) as its base; the form's page is a static prototype, so a direct URL on a
CLOSED / CANCELLED mandate still shows it (production redirects to the mandate page); the match card's amount is the
listing agent's mandate figure, carried by the match (`coBrokerageShare` / `coBrokerageAmount`), never recomputed from
the listing's price here; the proposal card's *Votre co-courtage* is the listing mandate's own `coBrokerageOf(id)`
(301's 50 % and 6,25M, 203's 50 % alone), rendered only on an `otherAgent` card; 9009's 150K is 50 % of 10 % of 12 × 250 000 (Clarisse's rental), and 9302's 40 % has no
computable base; the e-mail's line (server-side MJML, no prototype page) is worded from the same pair: *Co-courtage de
l'agent du bien : 50 % — 150K FCFA*, with the same estimate hint under it and the tenant's formatter — never a
customer, a contract nor a rate. The card block is one named variant (`.co-brokerage-highlight`) shared by the match
and proposal cards, and the label's colon and the amount's em dash are kept, so it still reads as the approved
sentence; the read-only listing line is deliberately not that block. A failed co-brokerage read yields the same
render as an own-inventory match (no block), since the block only exists when the match carries a share.

To review #440 (a mandate's co-brokerage share freezes once its listing is published), start on
`mandate.html?id=301&listing=published`: the *Co-courtage* section stays readable but loses *Modifier*, with no hint
under the row (the estimate caveat lives in *Termes du contrat*'s commission hint). One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=301` | Sale, listing not published: today's editable section, *Modifier* (Actif), unchanged. |
| `mandate.html?id=301&listing=published` | Sale, listing published: frozen section — no *Modifier*, *50 % — 6,25M FCFA (sur 250M FCFA)*, the frozen hint with the estimate clause. |
| `mandate.html?id=203&listing=published` | Rental, listing published: the same frozen section, *50 %* alone (its mandate has no lease term), the frozen hint without the estimate clause. |
| `mandate.html?id=201` / `?id=204` | SEARCH mandates: no listing, editable (204 still reads *50 %* alone), unchanged. |
| `mandate.html?id=311` | Cancelled sale search: read-only, no *Modifier* and no frozen hint (today's state). |
| `mandate/co-brokerage.html?id=301` | Sale form: *Votre co-courtage actuel* — *50 % — 6,25M FCFA (sur 250M FCFA)* — then *Votre part s'applique au prix final de la transaction.*; the field opens on *50*, and the live *Nouveau co-courtage (estimation)* line reads *50 % — 6,25M FCFA*. |
| `mandate/co-brokerage.html?id=301&value=30` | The same form with *30* typed: the current line stays *50 % — 6,25M FCFA (sur 250M FCFA)*; the live line reads *Nouveau co-courtage (estimation) 30 % — 3,75M FCFA*. |
| `mandate/co-brokerage.html?id=202` | Rental form: *50 % — 72K FCFA (sur 1,44M FCFA)* then *Votre part s'applique au total des loyers sur la durée de la location.*; the field opens on *50*, the live line *50 % — 72K FCFA*; with `&value=30` it reads *30 % — 43,2K FCFA*. |
| `mandate/co-brokerage.html?id=305` | No contract, zero share: *0 %* alone, no amount nor base (the sale sentence stays); the field opens on *0*, and the live line reads *0 %* alone; `&value=30` reads *30 %* alone — never *0 FCFA*. |
| `mandate/co-brokerage.html?id=204` | No contract, SEARCH rental: *50 %* alone (the rental sentence stays); the live line shows the typed share alone, no amount. |
| `mandate/co-brokerage.html?id=301&errors=invalid&value=51` | The one French error *Indiquez un nombre entier de 0 à 50.*, `aria-invalid`, focus on the field, *51* kept; the live line is hidden (*51* is not a valid share). |
| `mandate/co-brokerage.html?id=301&value=` | An empty field: the saved current line stays, the live line is hidden. |
| `mandate.html?id=204` | Match card 9009: the rate *50 %* at the card's fact size and bold, the compact amount *— 150K FCFA* beside it, in the info block; no badge; own-inventory cards no block. |
| `mandate.html?id=303` | Match card 9302: *40 %* alone, same tone, no amount. |
| `mandate.html?id=301&listing=published` | Proposal card 3022: *Votre co-courtage : 50 % — 6,25M FCFA*, same tone; own-client cards no block. |
| `mandate.html?id=203&listing=published` | Proposal cards 2033 / 2044: *Votre co-courtage : 50 %* alone, same tone; own-client cards no block. |
| `listing.html?id=5001` / `?id=5001&match=9009` | Another agent's published listing: the *Bien d'un autre agent* line still reads *Co-courtage de l'agent du bien : 50 % — 150K FCFA*, with or without the match — unchanged, verified against the request. |

A direct form URL on a frozen mandate is production's redirect to the mandate page (409 `MANDATE_CO_BROKERAGE_LOCKED`);
the static prototype keeps rendering the form, since it has no server. The form's current line is read-only: typing a
new share never changes it, only the live *Nouveau co-courtage (estimation)* line; *Enregistrer* still simulates the
post and returns to the mandate page. With JavaScript off the form is still a plain form, the saved current offer is
the static render, and the live line stays hidden; the section is production's server render, which this prototype
fills from the sample like its other JS-rendered sections.

Journey (UX-1). The agent — in the field, on a phone — has just published the landlord's listing. The co-brokerage is
now a commitment it can no longer move, and the page must read as settled, not as an invitation to edit: the share and
its estimate stay visible, the *Modifier* link is gone, and one sentence says why. The form answers the other half of
the question — what the share is worth before the agent changes it — with the current share, its compact amount and
base, then the one sentence naming what it applies to (a sale's final price, a rental's total rent over its
duration). And as the agent tries a new value, the live *Nouveau co-courtage (estimation)* line shows what that value
would be worth, before the save: the agent can weigh 30 % against 50 % without leaving the page. Emotional risk: an
agent who changes a share after publication and loses the change without understanding why (the server's 409 would
look arbitrary on a page that still offered the link), and a figure read as a promise (the estimate wording keeps that
honest, both in the saved line and in the live one). The module's journey map (2026-10-11) covers login and KYC only;
this mandate-follow-up flow follows the story brief, and the map owner should add it from this note.

States (UX-2). Default (301 without `?listing=published`: the editable section, unchanged); frozen with an amount
(301 published) and frozen without one (203 published); SEARCH mandates 201 / 204 (editable, no listing); cancelled
311 (read-only, no frozen hint); the form's sale (301), rental (202), share alone (305 / 204) and error; the live
preview at the pre-filled value, a changed value (*30*), a typed *0*, with no current amount/base, and hidden for
empty / invalid input; the match card with an amount (9009) and with the share alone (9302); the proposal card with an
amount (3022) and alone (2033 / 2044), none on an own-inventory / own-client card; the listing line with and without
`?match=`, unchanged.
Narrow: 390 px, 768 and 1440; no horizontal scroll. No loading state: the section and the form are server-rendered in
production. Denied: the frozen section and a closed / cancelled mandate have no action.

Critique (UX-4). The detector at 390×844, 768×1024 and 1440×900 on `mandate.html?id=301&listing=published`,
`?id=203&listing=published`, `?id=204`, `?id=303`, `mandate/co-brokerage.html?id=301`, `?value=30`, `?id=202`,
`?id=202&value=30` and `?id=305&value=30`: no new finding. Its warnings are the prototype's own, untouched by this
story — the `src`-less agent photo placeholders (filled by the script), the shared `.status-tag` inset (its padding
comes from the CSS at render), Montserrat / the Google Fonts link (the brand font, already recorded) and white on
`--primary` at 4.1:1 (DESIGN.md's token, recorded by #358/#424). The rendered checks confirmed the row's single
separator below the hint, the form's current line wrapping as words at 390 px, the live line reading as one extra
label/value pair inside the same panel at 390, 768 and 1440 px (the field stays inside the column, no horizontal
scroll), and the card block reading as a line of facts rather than a badge. Keyboard and screen reader: the frozen
section adds no focusable element and removes the *Modifier* link, so its focus order is shorter; the form's back
link, field and *Enregistrer* are unchanged, and the current and live lines are plain text before the field, not
controls. The read-only panel uses the default text on `--color-surface-alt` (well above 4.5:1); the info block keeps
its 8.5:1 pair. Left standing: those prototype warnings, untouched.

Assumptions: the prototype infers the frozen state from a published listing — `?listing=published` on 301 / 203, or a
session listing whose status is `PUBLISHED` with a `publishedAt` — mirroring the server's 409
`MANDATE_CO_BROKERAGE_LOCKED`; production reads it with the mandate. A CLOSED / CANCELLED mandate never shows the
frozen hint, even if its listing is still published, because the brief keeps its existing state. The form's current
line is the saved share and the same estimate as the mandate page, not the value being typed; the field still opens on
the saved share. The live line is derived from that same server estimate — its amount and share, never an invented
commission rate: `newAmount = currentAmount × newShare ÷ currentShare`, rounded to the whole currency unit. Without a
current amount/base, with a current share of 0, or with a typed 0, it shows the typed share alone (no amount) — never
`0 FCFA` nor `NaN`; it is hidden while the field is empty or not a whole number 0..50, so a 51 reopened by the error
state has no live line. The preview is a script enhancement: with JavaScript off the saved current line is the static
render and the live line stays hidden. The form's amount and base use the tenant's compact money format
(`compactMoney`: K/M/G), never a full grouped number, and a missing figure is the share alone — never `0 FCFA` nor
`null`. `listing.html`'s line was verified against the request and needed no change. `mandate/contract.html`, the send
page and the e-mail are untouched.

To review #445 (rental mandates carry a lease term), one URL per state:

| URL | State |
|---|---|
| `find-property.html?sample=rental-budget` | Default: the budget step of a rental, *Durée du bail souhaitée* on *Choisissez une durée*, nothing chosen. |
| `find-property.html?sample=rental-lease-missing` | Error: the step as the server re-renders a POST without a term — *Indiquez la durée du bail.* under the field, the budget and the moving date kept. Pressing *Suivant* with no term does the same in the walk-through. |
| `find-property.html?sample=rental` | Filled: the review's *Budget mensuel* reads *250K FCFA par mois* then *Bail de 2 mois*; the request sends `leaseTerm: 2`. |
| `find-property.html?sample=building-budget` | Sale: the purchase's budget step, no lease term (sent as `null`). |
| `offer-property.html?sample=rental-terms` / `?sample=rental-lease-missing` | Default / error: the rental's terms step, *Durée du bail* after *Caution demandée*. |
| `offer-property.html?sample=rental` | Filled: *Conditions* reads *… Caution de 2 mois*, *Bail de 12 mois*, then the availability. |
| `offer-property.html?sample=land-review` | Sale: no lease term on the terms step nor the review. |
| `mandate/edit.html?id=202` | Filled: *Durée du bail* on *12 mois*; the folded budget group reads *120K FCFA / mois · Dans moins de 1 mois · 12 mois*. |
| `mandate/edit.html?id=201` / `?id=201&errors=1` | A rental created before #445, no term: *Choisissez une durée*, the summary without a term; *Enregistrer* (or `&errors=1`, the server's re-render) unfolds the group with *Indiquez la durée du bail.*, nothing saved. |
| `mandate/edit.html?id=305` | Sale: no lease term; the save keeps the stored `null`. |
| `mandate.html?id=202` / `?id=207` | Criteria *Durée du bail : 12 mois* / *2 mois*, visible next to the rent; the co-brokerage reads its amount (*50 % — 72K FCFA (sur 1,44M FCFA)*, *50 % — 37,5K FCFA (sur 900K FCFA)*). `mandate.html?id=201` has no row and the share alone. |
| `listing/conditions.html?id=707` | Listing of landlord 207, its 2-month term inherited: *2 mois* selected among *Non précisée*, 1–12, 24 and 36 mois. |

Journey (UX-1). Three people meet the lease term. The renter on *Trouver un bien*, on a phone, has just typed a
budget: the term is one more answer on a step they already understand, so it sits with the money and the date, asked
in their words (*souhaitée*) and never guessed for them (no preselection, which would quietly set the contract's
base). The landlord on *Proposer un bien* states it with the deposit and the advance, the same select, the same
months. The agent, in the field, meets it twice: on the edit page, where an old rental mandate now refuses to save
until it has a term — the emotional risk point of the story: a save that "fails" on a field the agent never touched.
The error names the field, the group unfolds on it, and every other answer stays, so the fix is one tap. Then on the
mandate page, where the term finally turns the co-brokerage share and the contract commission into amounts. The
module's journey map (2026-10-11) covers login and KYC only; these flows follow the story brief, and the map owner
should add them from this note.

States (UX-2). Default (nothing chosen), error (missing or out of range), filled, sale (field absent) on each of the
three forms; the mandate page with and without a term; the listing with an inherited term. Narrow: 390, 768 and
1440 px, no horizontal scroll. No loading or empty state of its own (server-rendered). Denied: unchanged — the edit page
of a signed mandate is still the locked view.

Critique (UX-4). The detector at 390×844, 768×1024 and 1440×900 on `find-property.html?sample=rental-lease-missing`,
`offer-property.html?sample=rental-lease-missing`, `mandate/edit.html?id=201&errors=1`, `mandate.html?id=202` and
`listing/conditions.html?id=707`: no new finding. What it reports is the prototype's own — Montserrat (the brand font),
white on `--primary` at 4.1:1 (DESIGN.md's token, recorded by #358/#424) and one-word last lines in existing intro
copy. The rendered checks confirmed the select and its error at the deposit select's size, the edit page's field
between the moving date and the end of the group (the wizard's order, which its summary follows), and the criterion
reading as one more label/value pair. The select is a native, labelled `<select>` with `aria-describedby` on its error,
in DOM order, so keyboard and screen-reader paths are the deposit's.

Assumptions: the field is placed after the moving date (renter, agent) and after the deposit (landlord), so the
terms read together; the edit page labels it *Durée du bail* for both parties. The review line is *Bail de N mois*
(singular *mois* in French, no plural rule). Mandate 207 gains a 2-month lease in the fixtures, so that its listing
(sample 707) shows a term the old list lacked. The prototype's `?errors=1` and `?sample=…-lease-missing` stand in
for the server's re-render after a refused POST; production validates in `FindPropertyRules` / `OfferPropertyRules` /
`MandateEditRules` from the shared `RentalTerms` list.

To review #446 (the matcher reads a rental's lease term), open `mandate.html?id=204` (a signed rental search, now
with a 12-month term) and unfold *Pourquoi ce bien ?* on its cards. One state per card:

| URL / card | State |
|---|---|
| `mandate.html?id=204`, most cards (9001, 9004, 9009…) | Default, equal terms: the fit ends with *Bail de 12 mois, comme demandé*, check icon (`match__fit-item--full`), spoken *Oui : …*. |
| `mandate.html?id=204`, card 9003 (Bonanjo, 4 chambres) | Different term: *Bail de 6 mois au lieu de 12*, the gap icon, spoken *En partie : …* — the wording of the units/levels lines (*N au lieu de M*). |
| `mandate.html?id=204`, card 9002 (2 chambres, 200K) | Listing without a term (none of its own, none on its mandate): *Durée du bail non précisée*, gap — like *Nombre d'unités non précisé*. |
| `mandate.html?id=201` (sign it in the walk-through) | Search without a term (201 predates #445): its matches 9101/9102 have no lease line. |
| `mandate.html?id=303` / `?id=304` / `?id=306` | Sale (villa, building): no lease line. |
| Any of the above at 390 px | Narrow: the line is one row (the longest, *Durée du bail non précisée*, ~26 characters); nothing scrolls sideways at 390, 768 or 1440 px. |

Empty, error, loading and denied: those of the match section, unchanged (no matches, the server's error, the
server-rendered page, a non-signed search without the section).

Journey (UX-1). The search agent, on a phone between visits, unfolds *Pourquoi ce bien ?* to decide whether a match is
worth sending. The lease term is a contract condition the client chose on *Trouver un bien* (#445); a 6-month lease
for a client who wants 12 is a reason the client may refuse, and the emotional risk is the agent sending it blind and
looking careless. The line names both terms so the agent can say it before sending. The module's journey map
(2026-10-11) covers login and KYC only; this follows the story brief.

States (UX-2): as the table — equal, different, listing without a term, search without a term, sale, narrow.

Placement: last, after the furniture line. The order reads the property first (place, price, rooms, type, amenities),
then its occupancy (availability, furniture), then the contract's condition; and the line weighs 0.05, the lightest
partial with furniture, so it closes the list. `MatchRules.fit` appends `leaseTerm(…)` after `furniture(…)` for a
rental only (never in the building-sale branch).

Critique (UX-4). Rendered at 390, 768 and 1440 px and run through the detector on `mandate.html`: no finding on the
fit list; what it reports is the prototype's own (Montserrat, the status tags' tight inset, the template's empty
`<img>` placeholders). The line reuses the fit item, its two icons and its spoken prefix — no new component, no new
token.

Assumptions: mandate 204 gains `leaseTerm: 12` in the fixtures (its *Critères* now read *Durée du bail : 12 mois*, and
its co-brokerage reads an amount, as #445 did for 207); the 204 listings' terms are implied by their fit lines only. The
scores are not recomputed for the rental weights. In this prototype the cards are script-rendered from a `<template>`,
as every match card already is; production renders the line server-side from `MatchRules.fit`, so it is there without
JavaScript. Months read *1 mois* / *N mois* (invariable).

To review #447 (the contract page shows what the customer signs), one URL per state — reset the session (or open a
fresh private window) if an earlier send changed a sample's status:

| URL | State |
|---|---|
| `mandate/contract.html` | The static render, without JavaScript: 201's renter search with no lease term — *Loyer maximum : 250 000 FCFA / mois*, *Durée du bail : non précisée* and its hint, *Emménagement souhaité : Dans 1 à 3 mois*, *Modifier le mandat*, no warning; the commission estimate is absent (no base). |
| `mandate/contract.html?id=201` | The same, through the script. |
| `mandate/contract.html?id=205` | A renter's search with a lease term and some terms (ASSIGNED): *Loyer maximum : 180 000 FCFA / mois*, *Caution : 2 mois*, *Avance sur loyer : 3 mois*, *Durée du bail : 12 mois*, *Emménagement souhaité : Dans moins d'1 mois*; no *Préavis* (unset); the estimate under the commission is back (*179,9K FCFA (sur 2,16M FCFA)*). |
| `mandate/contract.html?id=207` | A landlord's rental (PENDING_APPROVAL): *Loyer demandé : 450 000 FCFA / mois*, *Caution*, *Avance sur loyer*, *Durée du bail : 2 mois* (#445's fixture), *Préavis : 3 mois*, *Disponible à partir du* (a date 30 days ahead, with its year) — no moving period; the warning line under *Modifier le mandat*; *Renvoyer*. |
| `mandate/contract.html?id=210` | A landlord's rental with no lease term (ASSIGNED): *non précisée* and the hint, no estimate, no availability row (none stored). |
| `mandate/contract.html?id=202` | A renter's search, PENDING_APPROVAL: *Durée du bail : 12 mois*, the warning line, *Renvoyer*. |
| `mandate/contract.html?id=104` | A buyer's search: *Budget maximum : 15 000 000 FCFA* alone. |
| `mandate/contract.html?id=305` | A seller's building sale: *Prix de vente demandé : 250 000 000 FCFA* alone (no levels, units nor rooms). |
| `mandate/contract.html?id=205&customer=unavailable&locations=unavailable` | The customer and the locations unreadable: the identity line is *Appartement* alone (each parameter alone drops only its part); the page still renders. |

The page has no outcome flash: a send lands on the mandate page (#466's table below). The commission field's error
(blank, 0, 21, 8,333, "abc") still renders under its field, below the section, with the agent's answers kept.
Supersedes #424's "the prototype stores the terms and opens the mandate page": #447 opened the contract page with
its outcome, and #466 sends to the mandate page; the edit page is unchanged (it still returns to the mandate page
after a save).

Journey (UX-1). The agent — in the field, on a phone — has accepted a mandate and is about to send the contract the
customer signs. Before this story it confirmed three terms blind to the rest of the document; now it reads, at the top,
the same lines the contract prints (who, what, where, the price and the lease terms), then confirms its own three terms
and sends. The partner-central module keeps no journey map file: this flow is recorded here, as #424's was. Emotional
risk points: a contract sent with a wrong or missing term that the customer then questions (the preview uses the
template's words and full amounts, so what the agent reads is what the customer reads); a commission estimate that
silently vanishes (the *non précisée* row and its hint say why, and *Modifier le mandat* is the fix); editing a mandate
whose contract is out for signature (the warning line says the contract is cancelled before the agent leaves); and,
after the send, not knowing whether it went (the outcome flash is on the mandate page, where the new status reads —
#466 below).

States (UX-2). Default per mandate type (rental search, rental listing, sale search, sale listing), a rental without a
lease term, unset optional terms left out, PENDING_APPROVAL (warning, *Renvoyer*), partial (customer or locations
unreadable), the field error, and the no-JavaScript render. The send's outcomes are #466's states below. No empty,
loading or denied state of its own: the page is server-rendered, and a mandate that isn't ASSIGNED /
PENDING_APPROVAL redirects to its page, as before.

Critique (UX-4). The detector at 390×844, 768×1024 and 1440×900 on `mandate/contract.html`, `?id=205`, `?id=207` and
`?id=305`, plus a render of every state above in a headless browser (no horizontal scroll
at any width, no script error, the static page read with JavaScript disabled). Fixed: the hint's last word *l'indiquer.*
and the customer's last name alone on a line (bound with no-break spaces, `text-wrap: pretty` on the identity and
the hint); the identity line first set in bold competed with the bold terms — it is body weight now, with more
room above the rows. Left standing, the app's own and untouched here: white on `--primary` at 4.1:1 on the primary
button (DESIGN.md's token, recorded by #358 / #424), Montserrat as the brand font, and *paiement.* alone in the
unchanged e-mail hint at 390 px.

Assumptions: the full amounts use fr-FR grouping and FCFA here; production formats them with the tenant's
`TenantFormatter` (full, never `compactMoney`), and the availability date with the tenant's `dateFormat`. Every sample
rent is monthly (`/ mois`); another periodicity reads ` / jour|semaine|trimestre|an` as the contract does. The
section's title is the product owner's literal *Ce que le client signera*, on a landlord's or a seller's page too
(see the questions in the gate). The identity line summarises the contract's *Type de bien*, *Ville*, *Quartier(s)*
and *Mandant* rows; the neighbourhoods join with *, *. The section is a quiet surface (the co-brokerage page's current
offer, #440), its rows the mandate page's review rows (label over value on a phone, side by side from 640 px). The
warning is a line in the warning text tone with its icon, not an alert box: it is a consequence to read, not an
outcome. With the customer unreadable the e-mail hint keeps today's behaviour (out of scope). The edit page, its
return to the mandate page and the mandate page itself are unchanged; until #445 ships, the edit page can't set a
missing lease term.

To review #466 (a send lands on the mandate page), one URL per state — reset the session (or open a fresh private
window) if an earlier send changed a sample's status:

| URL | State |
|---|---|
| `mandate.html?id=201` | The default: an ASSIGNED renter's search, no flash; *Envoyer au client* opens the contract page. |
| `mandate/contract.html?id=201` | The contract page, ASSIGNED and opened directly: no flash and no `?outcome=`, *Envoyer au client* at the bottom. |
| `mandate/contract.html?id=202` | Opened directly on PENDING_APPROVAL: *Renvoyer*, the one-line warning under *Modifier le mandat*, no flash. |
| `mandate.html?id=201&outcome=sent` | Back from *Envoyer au client*: the success flash *Mandat envoyé à jp.fotso@example.com pour signature.* (`role="status"`, focused), the status pill *En approbation*, the panel *Envoyé le … · à signer avant le …* and *Renvoyer* / *Modifier le mandat*. |
| `mandate.html?id=202&outcome=resent` | Back from *Renvoyer*: *Mandat renvoyé à grace.nkoulou@example.com pour signature.*, the same PENDING_APPROVAL panel with the new deadline. |
| `mandate.html?id=210&outcome=email-conflict` | The error flash *L'adresse e-mail du bailleur est déjà utilisée par un autre compte : corrigez-la avant de demander sa signature.* (`role="alert"`, the error icon), the mandate still *Assigné* with *Envoyer au client*. |
| `mandate.html?id=205&outcome=error` | *Action impossible pour le moment. Réessayez dans quelques instants.* (error), the mandate still *Assigné*. |
| `mandate.html?id=207&outcome=changed` | The warning flash *Ce mandat a changé entre-temps : vérifiez son état avant de recommencer.* (`role="status"`, the warning icon), the mandate still *En approbation*. |

Submitting the contract form does the same as the `?outcome=` URLs: the prototype stores the terms, sets
PENDING_APPROVAL and opens the mandate page with the outcome; the `?outcome=` parameter is dropped from the URL once
shown, as after a post-redirect-get. An invalid *Commission* still keeps the agent on the contract page with the
field's error and every answer. Production renders the landing and its flash server-side on the GET after the POST;
the `?outcome=` switch is this prototype's. At 390 px the flash's sentence and the *En approbation* panel wrap inside
the page, as do the longer error and warning sentences; nothing scrolls sideways.

Journey (UX-1). The agent — in the field, on a phone — has just confirmed the terms and sent the contract. Before
this story it landed back on the form, where the flash floated above terms it had already accepted and the mandate's
new state was one page away; now it lands on the mandate, where the *En approbation* panel says when the contract was
sent and how long the customer has to sign, and *Renvoyer* / *Modifier le mandat* are the next actions. This is the
same page the accept, cancel, close and visit flows already return to. Emotional risk points: not knowing whether
the contract was sent (the flash names the customer and says *pour signature*); a send refused because the customer's
address belongs to another account (the error says so and what to do, with the mandate still *Assigné* so the send
can be retried); the mandate having moved on under the agent (the warning says to check its state before starting
again); and a rejected form losing the typed terms (it doesn't: the contract page renders again with the answers).

States (UX-2). Default contract page (ASSIGNED), its field error, the contract page opened directly without a flash,
the mandate page after a send and after a resend, the email-conflict and 5xx errors, the changed warning, and the
390 px flash. Loading and empty don't apply: both pages are server-rendered from the mandate. Denied stays the
mandate page's locked view; a form posted on a mandate gone or no longer sendable still lands on the mandate page
with its outcome.

Critique (UX-4). The detector ran on the parsed pages at 390×844, 768×1024 and 1440×900 for `mandate.html` with
`sent`, `resent`, `email-conflict`, `error`, `changed` and for `mandate/contract.html?id=201`; the states were also
rendered in a headless browser at those widths. No horizontal scroll and no layout break at any width; the flash sits
under the title and the PENDING_APPROVAL panel under it. Fixed in this pass: the long error sentence's orphan at
390 px (`text-wrap: pretty` moved from the removed contract flash to `[data-mandate-flash] p`), and the dead
`[data-contract-flash]` styles removed with the block. The flash's tone is never colour alone: each alert carries its
icon (`aria-hidden`) and a sentence that says what happened. Left standing, app-wide and not this story's: the
detector's *overused font* (Montserrat is DESIGN.md's brand face), white on `--primary` at 4.1:1 on the primary
button (the approved token, recorded since #358), and at 390 px the year *2026* alone on the last line of the
mandate's meta line above the flash (`Mandat n° 210 · accepté le 24 novembre 2026`, outside the diff).

To review #472 (the Mobile Money number as identity verification, not payout): the prototype seeds a complete application
up to the area step, so one URL opens the fourth step as an agent coming from it.

| URL | State |
|---|---|
| `rejoindre.html?sample=area&etape=paiement` | The default: legend *Étape 4 sur 5 : votre compte Mobile Money*, heading *Votre compte Mobile Money*, the intro *Indiquez le numéro Mobile Money enregistré à votre nom. Il sert uniquement à vérifier votre identité.*, then *Comptes acceptés :* with MTN Mobile Money and Orange Money, the empty *Numéro Mobile Money* field, the account-holder hint, and *Suivant* (inactive, nothing typed) / *Précédent*. No payout sentence anywhere. |
| the same, type *6 7* then Tab | The invalid number: *Ce numéro est trop court. Vérifiez qu'il ne manque pas de chiffre.* under the field, `aria-invalid` on it; the operators stay above the field and the hint below it, in the same order, and *Suivant* stays inactive. |
| the same, a valid number, *Suivant*, then the review's *Modifier votre numéro Mobile Money* | Back from the review: the same legend, heading and intro, the number kept, *Revenir à la revue* in place of *Suivant*, no error. |
| the same, with the phone library blocked | The step's own error state — *Vérification du numéro impossible*, then *Vérifiez votre connexion, puis rechargez la page.* — the copy and the operator block above it unchanged. |
| `login.html`, scrolled to *Rejoindre Ndopify* | The section's new paragraph: the identity and the account verified before the first mandate, then the masked landlord contacts closing on *personne ne peut vous contourner*; no money of any kind — no payment, no visit indemnity, no commission, no amount; the *Rejoindre Ndopify* button unchanged. |

Both pages at 320, 390, 768 and 1440 px: the intro wraps inside the column (four lines at 320, three at 390, two at
768 and above), the operator items keep their row-pair layout (side by side from 390, one per line at 320), and the login
section's paragraph runs five lines at 320 and 390 and three at 768 and 1440; nothing scrolls sideways.

Journey (UX-1). Read `modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md` (revision 2026-10-11).
Flow A (*Démarcheur prospect — Rejoindre*, persona Serge: a field agent on Android, MTN MoMo, who doubts an app that
will "take our part") reaches the login page and its *Rejoindre Ndopify* section; the join wizard it links to is **not
mapped** — the map stops at that section and sends the prospect to the public site — so this step's flow is the story's
and #454's record, which the map owner may fold back into Flow A. Flow C (*agent non vérifié — vérification d'identité*)
is the flow the number now belongs to: the review says the check compares the ID card's name with the Mobile Money
account holder's. Two map statements are superseded by this story and should be re-read from this note, since the
designer does not edit the map: Flow A's consideration row ("Phrase 1 : indemnité à chaque visite + part de commission
sur Mobile Money") and the *Rejoindre Ndopify* line of the 2026-10-10 source-doc rules (where the pitch's payout on
Mobile Money is presented as the promise). Emotional risk points: Serge's two fears — being bypassed, and trusting an
unknown platform with his ID — sit exactly where a payout promise used to be; a promise the app cannot keep turns into
a broken promise the first time an agent works for free, so every money sentence is gone from both pages — the app pays
nobody today, and the login section names no payment, indemnity, commission nor amount — and it instead sets the order
it can vouch for (identity and account verified *before the first mandate*) with the masked contacts as the one benefit
it can state, so verification reads as the status it is. The
second risk is typing a number that isn't the user's own: *enregistré à votre nom* in the intro and the account-holder
hint under the field say, before and after typing, that the name is compared with the ID card.

States (UX-2). Default, invalid number, back from the review, and the enhancement's error (the phone library
unavailable) on the payment step; the login section at 320/390 and 768/1440. Empty, loading and denied are not states
of static copy: there is no list, no read and no permission on either — the step is server-rendered markup whose only
variable is what the agent typed, and its answers are kept by the wizard.

Critique (UX-4). The detector on both files returns one finding, `overused-font` Montserrat — DESIGN.md's brand face,
app-wide, introduced by neither page. The three step states and the login section were rendered at 320, 390, 768 and
1440 px: `scrollWidth` equals `innerWidth` at every width (no horizontal scroll), no script error, and the DOM order
`h3 → intro → .momo-operators → .field → #payment-hint → .form__actions` holds in all three. Fixed: at 320 px the join
intro ended on the single word *identité.*; the last two words are bound (*votre&nbsp;identité.*) so the line closes on
*votre identité.* and the 390 px and wider wraps are unchanged. Also fixed, at the approver's request: the login
paragraph's last two words are bound (*vous&nbsp;contourner.*, no word changed) so a narrow line never ends on the single
word *contourner.* — with the final copy the last line reads *personne ne peut vous contourner.* at 320 and 390 px, and
the 768/1440 wraps are untouched. Left standing:
Montserrat, and DESIGN.md's white on `--primary` at 4.12:1 on the primary button (recorded since #358) — no style
changed here, and neither is this story's.

Assumptions: the join step's copy is the analyst's, verbatim (the only typography added is the no-break space above; no
word changed); the login paragraph is the user's, verbatim, as twice amended at review — its visit-indemnity sentence
and then its commission sentence are gone, because the section must name no money at all (the app pays nobody today),
and two sentences remain (the identity and the account verified before the first mandate, the masked contacts) where the
map's source doc asked for one or two; its typography is the user's (`&nbsp;` before the colon) plus the bound *vous
contourner*, no word changed. The step keeps its `data-step="paiement"` key — a DOM token the page never shows, so
`rejoindre.js`'s step list, the review's *Modifier* and production's `payment` step name are untouched.
`rejoindre.html`'s meta description (*… votre zone et votre numéro Mobile Money.*) makes no payout claim and stays. The
commission's payer and timing remain open questions below, and no page now implies a payment through the platform.

To review #486 (A makes an offer), start with a fresh session on `mandate.html?id=204` (a signed rental search, its
client Sandrine Eboa): the accepted match **9011** has no offer yet, **9001** one open, **9009** four ended ones, and
**9008** the draft the whole chain walks. The form checks the terms before **saving** as well as before sending: a
draft is an editable offer, not an incomplete one. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=204#match-9011` | An `ACCEPTED` match, its listing published, no offer: the grey box reads *Aucune offre* with `Faire une offre` (light blue secondary) at its right, opening the form for match 9011. |
| `mandate.html?id=204#match-9001` | One open offer (`SUBMITTED`): the grey box holds the linked *Offre* with the pill *À transmettre* (warning, because this inventory is the agent's own and it has to forward) on one line; no price, no `Voir l'offre`, no `Faire une offre`. |
| `mandate.html?id=204#match-9009` | Closed offers only: the grey box holds the latest offer's linked *Offre* with the pill *Refusée*, and `Faire une offre` at its right again; no *N offres terminées*, no `Voir l'historique`. 9006 keeps its *Attente client* open offer and 9004 its *Chez le propriétaire* one (the card's tag reads *Chez le bailleur*). |
| `mandate.html?id=204#offers-title` | The **Offres** section above *Biens correspondants*: the search's roll-up (#486), the offers to follow — open or accepted, never a rejected, closed, expired or withdrawn one — newest first — `Offre n° 8001 · 235K FCFA / mois`, its pill, the date (*le 2 déc. 2026*) and the property context (*Appartement · Bonapriso · Douala · annonce n° 3012*) — each linked to its offer page. |
| `mandate.html?id=204` | The approved search's activity line (`.search-stats`) adds the number of offers to follow (e.g. *10 biens · 6 intéressés · 3 visites · 4 offres*), the same filtered count as the *Offres* section; the segment is left out at zero. |
| `mandate.html?id=204&offers=none` | The Offres section's empty state: *Aucune offre à suivre : faites une offre à votre client, elle apparaîtra ici.* |
| `mandate.html?id=204&offers=unavailable` | The Offres section's failed read: *Les offres de ce mandat sont indisponibles pour le moment. Rechargez la page.* — an error is not an empty list. |
| `mandate.html?id=303#offers-title` | The section's natural empty state on a sale search with accepted matches and no offer yet. |
| `mandate.html?id=204` | The mandate page has **no `Fermer le mandat`** anywhere; the end block keeps `Annuler le mandat` (danger), and *Et ensuite ?* reads *Le mandat se ferme quand le bailleur accepte une offre, et l'annonce est retirée du marché.* |
| `offer/new.html?mandate=204&match=9011` | The rental form: *Appartement · Bonapriso · Douala · annonce n° 3050*, the asking rent `Loyer demandé 255 000 FCFA / mois`, `Loyer mensuel` 255 000, advance 3 months, deposit 2 months, lease term 12 months (the search's, the listing has none), the empty comment with its `0 / 1 000` counter, one empty document row, and the three actions (Annuler, Enregistrer le brouillon, Envoyer à mon client). |
| `offer/new.html?mandate=303&match=9301` | The sale form, on seller 301's villa (listing 601): *Prix demandé 250M FCFA*, no rental terms, `Prix` 250 000 000 and an empty optional *Arrhes*, prefilled from the seller's mandate; the search's three documents prefilled (*Carte nationale d'identité*, *Bulletin de paie — octobre 2026*, *Accord de principe — prêt immobilier*). |
| `offer/new.html?offer=8002` | Editing the draft: every answer prefilled from it (245 000, 3 months, 2 months, 12 months, no comment, no document), the title *Faire une offre*; saving comes back to `offer/show.html?id=8002&outcome=draft`. |
| `offer/new.html?mandate=204&match=9009&error=OFFER_ALREADY_OPEN` | The server refused the send: *Une offre est déjà en cours sur ce bien. Suivez-la ou retirez-la avant d'en faire une autre.* above the form, every answer kept. The same for `LISTING_NOT_PUBLISHED` (*Ce bien n'est plus publié…*), `MANDATE_NOT_APPROVED` (*Le mandat de votre client n'est plus actif…*), `OFFER_BUYER_EMAIL_MISSING` (*Votre client n'a pas d'adresse e-mail…*) and `OFFER_PARTY_MEMBERSHIP_CONFLICT` (*L'adresse e-mail de votre client est déjà utilisée par un autre compte…*). |
| `offer/new.html?mandate=204&match=9009&error=documents` | Six announced documents and *Cinq documents au plus peuvent être annoncés : retirez-en un avant d'enregistrer ou d'envoyer l'offre.* — the cap state, with the answers kept; saving or sending re-checks it. |
| `offer/new.html?mandate=204&match=9001` | The locked view: an open offer (`SUBMITTED`) — *Offre déjà faite*, *Votre mandat a déjà l'offre n° OFF-2026-008001 sur ce bien. Ouvrez-la pour la modifier, ou supprimez-la pour faire une nouvelle offre sur ce même bien.* and `Voir l'offre`; no form. |
| `offer/new.html?mandate=204&match=9002` | The locked view: the client hasn't accepted this match — *Ce bien n'est pas accepté*, *Le client doit avoir accepté ce bien avant que vous ne fassiez une offre.* and `Voir le mandat`. |
| `offer/new.html?mandate=999&match=9001` | The locked view: another agent's mandate — *Ce mandat n'est pas disponible* and `Retour à l'espace agent`; nothing of the match is shown. |
| `offer/new.html?offer=8001` | The locked view: a sent offer is not editable — *Cette offre n'est plus modifiable* and `Voir l'offre`. |
| the same form, empty the rent (or clear the lease term), then `Envoyer à mon client` or `Enregistrer le brouillon` | The inline validation, for both actions: the summary at the top (each error a link to its field, focus on it), the field's message under it (`aria-invalid`), every answer kept; nothing is saved nor sent. A sixth document (`?error=documents`) adds *Retirez un document : cinq au plus peuvent être annoncés.* to the summary, linked to the documents group. |

The offer page, one state per URL (A reads its own match's offers in every state; the two rows marked *own* also carry
the listing side's actions, because the inventory is the agent's own):

| URL | State |
|---|---|
| `offer/show.html?id=8002` | `DRAFT`: *Brouillon*, the sheet, `Modifier` and `Envoyer à mon client` (primary), and `Supprimer le brouillon` (danger, a confirmation) at the bottom; no client approval yet. |
| `offer/show.html?id=8008` | `PENDING_BUYER`: *En attente de l'accord de votre client*, sent to Sandrine Eboa, *Retirer l'offre* and the prototype's `Simuler l'accord de mon client (prototype)`. |
| `offer/show.html?id=8001` (own) | `SUBMITTED`: *Offre à transmettre*, the buyer approved the day before, `Transmettre au propriétaire` and `Mon client refuse` (the listing side), `Retirer l'offre` at the bottom (A's side). |
| `offer/show.html?id=8009` (own) | `PENDING_OWNER`: *Chez votre propriétaire*, forwarded the day before, *réponse attendue avant le 4 décembre 2026*, the buyer's approval date, `Mon client refuse`, `Retirer l'offre` and `Simuler l'accord du propriétaire (prototype)`. |
| `offer/show.html?id=8003` | `REJECTED_BY_BUYER`: *Refusée par votre client*, the date, `Faire une nouvelle offre`; no per-match history here (the mandate's **Offres** section lists the match's four offers). |
| `offer/show.html?id=8006` | `REJECTED`, relayed: *Refusée le 1 décembre 2026 — Conditions. « Le propriétaire veut un bail de 2 ans minimum. » Refus déclaré par l'agent du bien, pour le compte du propriétaire.* and `Faire une nouvelle offre`. |
| `offer/show.html?id=8004` | `WITHDRAWN`: *Offre retirée*, *Vous l'avez retirée le … Le propriétaire n'a pas eu à répondre.*, `Faire une nouvelle offre`. |
| `offer/show.html?id=8005` | `EXPIRED`: *Offre expirée*, *Sans réponse du propriétaire avant le 30 novembre 2026*, `Faire une nouvelle offre`. |
| `offer/show.html?id=8007` (own) | `ACCEPTED`: *Offre acceptée*, both approval dates, *Le mandat est clôturé et l'annonce retirée du marché*, a link to the closed mandate, no action at all. |
| `offer/show.html?id=8010&as=a` | The denied view: *Cette offre n'est pas disponible*, *Elle concerne le mandat d'un autre agent.* (A on another agent's buyer's offer). |
| `offer/show.html?id=8002&as=b` | The stage the listing side never reads: *Cette offre n'est pas disponible*, *Elle n'a pas encore été approuvée par l'acheteur : l'agent du bien la verra à ce moment-là.* |
| `offer/show.html?id=9999` | An unknown offer: *Offre introuvable*, *Vérifiez le lien reçu, ou revenez aux offres du mandat.* |

Walk the whole chain in one session: `mandate.html?id=204` → match **9008** → the offer line *Offre* (draft 8002) →
 `Envoyer à mon client` → `Simuler l'accord de mon client (prototype)` →
`Transmettre au propriétaire` → `Simuler l'accord du propriétaire (prototype)` → the page reads *Offre acceptée*,
then `mandate.html?id=204` and `mandate.html?id=203&listing=published` both read *Fermé* and name *Clôturé sur
l'offre n° 8002*, with the buyer's and the bailleur's approval dates. (A fresh session, or another browser profile,
restores the samples.)

To review #487 (B relays an offer), open the landlord's published listing — mandate **203** (rental, listing 501) and
the seller's **301** (sale, listing 601), with the `?listing=published` shortcut:

| URL | State |
|---|---|
| `mandate.html?id=203&listing=published#offers-title` | The shared **Offres** section (B's listing side, #487): the intro *Les offres de votre annonce que l'acheteur a approuvées, de la plus récente à la plus ancienne. Transmettez au propriétaire celles qui attendent sa réponse : il répond depuis le lien reçu par e-mail.*; *Offre n° 8010 · 295K FCFA / mois* with *À transmettre* and Ariane Tchouta as context; *Offre n° 8011 · 300K FCFA / mois* with *Attente du propriétaire* and Georges Nkoulou, *réponse attendue avant le …* (#518); *Offre n° 8013 · 285K FCFA / mois* with *Expirée* and Ariane Tchouta, *Délai dépassé le …* (#518), which opens B's expired page. No draft, no pending buyer, no buyer's refusal, no rejected, closed or withdrawn offer (8012, refused, is not listed — its own page keeps it), no `Accepter`. The listing's activity line adds the offers to follow (*128 vues · 5 personnes intéressées · 3 visites · 2 offres*). |
| `mandate.html?id=203&listing=published&offers=none` | The empty state, without an empty box: *Aucune offre reçue : l'offre signée transmise par un acheteur apparaîtra ici, prête à transmettre au propriétaire.* |
| `mandate.html?id=203&listing=published&offers=unavailable` | The failed read: *Les offres de cette annonce sont indisponibles pour le moment. Rechargez la page.* — an error is not an empty list. |
| `mandate.html?id=301&listing=published#offers-title` | The sale: *Offre n° 8020 · 240M FCFA* with *À transmettre* and Patrice Owona (the agent's own buyer — an own-inventory offer); 8021, refused, is not listed (its own page keeps it). |
| `offer/show.html?id=8010` | B's `SUBMITTED`: *Offre à transmettre*, the buyer's name and approval date, the sheet (its *Acheteur* row reads *Ariane Tchouta*), the documents announced (type and title only) with *L'acheteur les présentera au propriétaire.*, `Transmettre au propriétaire` and `Mon client refuse`; no `Retirer` (A's action), no A's mandate. |
| `offer/show.html?id=8011` | B's `PENDING_OWNER`: *Chez votre propriétaire*, forwarded the day before, *Réponse attendue avant le …* (#518), `Mon client refuse`. |
| `offer/show.html?id=8012` | The answered state: *Offre refusée*, the reason (*Prix*), the comment, the sheet with its *Acheteur* row (*Léa Mballa*), the relayed sentence, no action. |
| `offer/show.html?id=8011&decline=1` | The refusal form open (`GET ?decline=1` in production): the four reasons (one required, one per row), the optional comment, `Annuler` / `Déclarer le refus`; an empty submit says *Choisissez la raison du refus.* and keeps the comment. |
| `offer/show.html?id=8020` (own) | The same page carries both sides on the seller's own inventory: *Transmettre au propriétaire* / *Mon client refuse* (the listing side) and `Retirer l'offre` (the buyer's agent's side), on the sale sheet (240M, arrhes 5M). |
| `offer/show.html?id=8010&error=OFFER_OWNER_EMAIL_MISSING` | A refused forward, on the page and kept: *Votre propriétaire n'a pas d'adresse e-mail : ajoutez-la avant de transmettre l'offre.* The same with `OFFER_PARTY_MEMBERSHIP_CONFLICT`, `LISTING_NOT_PUBLISHED` and `OFFER_NOT_SUBMITTED`. |
| `offer/show.html?id=8011&error=OFFER_NOT_OPEN` | A refusal relayed after the offer moved on, re-rendered with its message and the page kept: *Cette offre n'est plus ouverte : elle a changé entre-temps. Rechargez la page.* |

To review #489 (a closed deal names its offer), two samples carry the same accepted offer **8007**, plus the legacy
closure:

| URL | State |
|---|---|
| `mandate.html?id=313` | The closed search: *Location conclue*, the final price `245 000 FCFA / mois`, *Bien : annonce n° 4025 · Fermé avec le mandat n° 314*, then *Clôturé sur l'offre n° 8007 · 245 000 FCFA / mois. Accord de votre client le 26 novembre 2026 · Accord du propriétaire le 30 novembre 2026*; the tag reads *Clôturé le …*, the offer number links to `offer/show.html?id=8007`; no `Fermer le mandat`. |
| `mandate.html?id=314` | The closed listing: the same offer line and dates (*Accord de l'acquéreur*), *Client : Béatrice Ngo (sa recherche est fermée) · Annonce n° 4025 retirée du marché*, the final price. |
| `mandate.html?id=315` | A **legacy closure** through the old wizard: the same closed panel without any *Clôturé sur l'offre* line and nothing else different. |

Both new pages were rendered at 320, 390, 768 and 1440 px: no horizontal scroll at any width, one visible `h1` per
state (the locked view's own), no script error, and the no-JavaScript render of `offer/show.html` is offer 8001's
sheet (readable, its prototype actions inert) and of `offer/new.html` a rental form (300 000, 6 months' advance, 3
months' deposit, 12 months), its selects and document picker populated in the markup. The mandate page was already a script-rendered prototype; its offer lines
are server-rendered in production.

To review #520 (close at the offer's price), one URL per state. It builds on #516's accepted offer (the offer stays
`OWNER_APPROVED`) and on #543's *Signature* section where that section is rendered; no #520 state adds a component.
The close confirmation is server-rendered markup, never a JavaScript `confirm()`.

| URL | State |
|---|---|
| `offer/show.html?state=accepted` | The accepted offer: *Offre acceptée*, and the *Fin de l'offre* zone's *Clôturer la location*. |
| `offer/show.html?state=close-confirm` | The confirmation in the zone: *Clôturer la location ?*, the offer number, the **full** `245 000 FCFA / mois`, *Annonce N° 501*, what the close does, *Le prix est celui de l'offre acceptée ; il n'est pas modifiable.*, *Retour* / *Confirmer la clôture*. |
| `offer/show.html?state=close-confirm-sale` | The sale: *Prix de clôture* `240 000 000 FCFA`, offer 8020, listing 601. |
| `offer/show.html?state=close-busy` | The busy submit: *Clôture en cours…*, *Quelques secondes. Ne fermez pas la page.*, a visually-hidden status. |
| `offer/show.html?state=closed` | The closed offer: *Clôturée* (`neutral`), *Location conclue*, *Clôturée le 22 déc. 2026.*, *Voir le mandat fermé* only (#560; the full `245 000 FCFA / mois` and both approval dates stay in *Conditions de l'offre* and *Signature*). |
| `offer/show.html?state=closed-sale` | The sale: *Vente conclue*, *Clôturée le 21 déc. 2026.*, *Voir le mandat fermé* only (#560). |
| `offer/show.html?state=accepted&flash=close-changed` | A refused close: *Clôture non enregistrée*, *L'offre a changé entre-temps. Vérifiez ses conditions, puis confirmez de nouveau.* |
| `offer/show.html?state=accepted&flash=close-not-under-offer` | *Clôture impossible*, *Un des deux mandats n'est plus sous offre.* and *Voir les mandats*. |
| `offer/show.html?state=accepted&flash=close-not-accepted` | *Clôture impossible*, *L'offre n'est plus acceptée : elle ne peut pas être clôturée.* and *Voir le mandat*. |
| `offer/received.html?state=closed` | B's deal closed: *Acceptée*, *Location conclue*, the listing off the market, the full price, both approval dates, no action. |
| `offer/received.html?state=closed-sale` | The sale: *Vente conclue*, *Prix de clôture*. |
| `mandate.html?state=closed` | The closed search (313): the offer 8007 linked, the full price, both approval dates; `?id=314` is the closed listing. |
| `mandate.html?state=closed-sale` | The closed sale search (`?id=304`, offer 8020, `240 000 000 FCFA`); `?id=301` the sale listing. |
| `mandate.html?state=closed-legacy` | The legacy close (315): no offer line and no dead link. |
| `mandate.html?state=closed-offer-unavailable` | A failed offer read: the mandate stays readable, the *Offre* section says *Offre indisponible*, never an empty list. |

To review #519 (a fall-through returns both mandates), one URL per state. It builds on #516's accepted offer, #520's
*Fin de l'offre* zone and #543's *Signature* section: no #516/#520/#543 state is redesigned and no component, token
or CSS is added. The offer keeps its accepted status (`OWNER_APPROVED`) and records its end (`closedAt`,
`closeReason=FALL_THROUGH`, the reason and the optional comment); both mandates return to *Actif*.

| URL | State |
|---|---|
| `offer/show.html?state=accepted` | The accepted offer: *Fin de l'offre* offers *Clôturer la location* beside *Déclarer Sans suite* (danger). |
| `offer/show.html?state=sans-suite-form` | The confirmation, in place: the four reasons, the optional *Précisions* with its hint and *0 / 1 000* counter, *Retour* / *Déclarer Sans suite*. |
| `offer/show.html?state=sans-suite-form-sale` | The sale (8020): the same confirmation. |
| `offer/show.html?state=sans-suite-form-error` | The reason missing: the summary *Corrigez ces champs* links *La raison*, the field error *Indiquez la raison de la fin de l'offre.*, the typed *Précisions* kept (*Le client attend encore la réponse de sa banque.*). |
| `offer/show.html?state=sans-suite-form-too-long` | The *Précisions* over 1 000: the field error *Les précisions dépassent 1 000 caractères.*, the crafted value kept, the reason chosen. |
| `offer/show.html?state=sans-suite-busy` / `sans-suite-busy-sale` | The busy submit: *Sans suite en cours…*, *Quelques secondes. Ne fermez pas la page.*, a visually-hidden status. |
| `offer/show.html?state=sans-suite&flash=sans-suite` | The result: *Sans suite* (`warning`), *Les deux mandats sont de nouveau actifs et l'annonce accepte les offres.*, *Déclarée le*, *Motif*, *Précisions*, *Faire une nouvelle offre*; no close, withdraw, edit or send action. |
| `offer/received.html?state=sans-suite` | B's read-only view: *Sans suite* (`neutral`), the declaration rows, no transmit, relay nor close action. |
| `mandate.html?state=fall-through` | The search (204): *Actif*, no *Sous offre* banner, the thread row *Sans suite* (date and reason) linking A's result, and match 9008's card *Sans suite* with its date and *Faire une offre*. |
| `mandate.html?id=203&listing=published&state=fall-through` | The listing (203): *Actif*, no *Sous offre* banner, the *Offres reçues* row *Sans suite* (date and reason) linking B's view, no action. |

To review #518 (the owner's deadline and the expired offer), one URL per state. It builds on #516's open owner states
and keeps #515's buyer-stage expiry. No new component: the deadline is a `review review--reference` row (a
`.offer-row__facts` line on the threads) and the states the shipped `alert--warning` / `alert--info`,
`status-tag--warning` and `.mandate-panel`.

| URL | State |
|---|---|
| `offer/show.html?state=with-owner` | A's open owner state: *Réponse attendue avant le* the deadline beside *Transmise au propriétaire*, one row in the info list. |
| `offer/show.html?state=with-owner-own` | The own inventory: the same deadline; *Mon client refuse* stays. |
| `offer/show.html?state=relay-form-own` | The relay form open under the same deadline row. |
| `offer/show.html?state=expired` | The owner's expiry: *Expirée* (`warning`), *Le propriétaire n'a pas répondu à temps.*, *Délai dépassé le*, *Faire une nouvelle offre*, the transmission date. |
| `offer/show.html?id=8008&status=EXPIRED` | #515's buyer expiry, unchanged: *Votre client ne l'a pas signée à temps*. |
| `offer/received.html?state=with-owner` / `?state=with-owner-sale` | B's open owner state: the deadline under the transmission date. |
| `offer/received.html?state=relay-form` / `?state=relay-form-sale` | The relay form open, the same deadline row. |
| `offer/received.html?state=expired` | B's expiry: *Expirée*, *Délai dépassé*, *Votre propriétaire n'a pas répondu à temps.*, *Délai dépassé le*, the transmission date, *Déclarer le refus de mon client*, no *Transmettre*. |
| `mandate.html?id=203&listing=published#offers-title` | The listing thread: the with-owner row *réponse attendue avant le …* and the expired row *Délai dépassé le …*, *Expirée*, which opens B's expired page. |
| `mandate.html?id=204#matches-title` | The search thread's owner-expired offer, and match **2975**'s card: the offer number and badge kept, *Faire une offre* again. |
| `mandate.html`, `assets/css/home.css`, `assets/css/offers.css`, `assets/js/partner-central.js` (#632) | The mandate page leads with the day's work (port of the approved PRD-001 delta, on the #630 baseline): the tracker and its activity lines first —both `.search-stats` (a signed search, `APPROVED` only) and `.listing-stats` (a published listing, *Sous offre* included) directly under `.mandate-steps` and its summary, outside any panel — then *Suivi des correspondances* above *Termes du contrat*, then *L'annonce* on a listing mandate. The three per-status panels (`ASSIGNED`, `PENDING_APPROVAL`, `APPROVED`) are gone with the pending-visit shortcut and *Et ensuite ?*: what they alone carried either moved (the send date and signature deadline into the terms while `PENDING_APPROVAL`, the deadline reading *(dépassé)* once passed; the two activity lines under the steps) or was dropped on purpose. *L'annonce* shows *Aucune annonce : créez-la pour proposer le bien aux clients.* and the *Créer l'annonce* control with no listing, else one card: the hero photo (or *Aucune photo* / *Photo indisponible* — `?images=unavailable`), *Annonce n° …* linked to the listing, its status tag and, once published only, its title without the *Annonce ·* prefix; its one light-blue `btn--secondary` action reads *Modifier l'annonce* on a draft and *Voir l'annonce* otherwise. `.section-note` reads in ink (`--color-fg`, A11Y-4) instead of `--color-fg-disabled`. The search section loses its `.matches__intro` summary line. Review with `mandate.html?id=201`, `mandate.html?id=203&listing=published`, `mandate.html?id=203` and a draft listing. |
| `index.html`, `mandate.html`, `listing.html`, `assets/css/home.css`, `assets/js/partner-central.js` (#645) | **One activity line**: `.search-stats` and `.listing-stats` become one `p.activity-stats` (chart icon, visually-hidden prefix, counts joined by « · » at the hint size) in a light-gray band (`--color-surface-alt`, spacing tokens) the full width of its container, on Mes mandats' cards, the mandate page and the listing page; `.activity-stats--link` is the Mes mandats search line (one line, ellipsis, a link to *Suivi des correspondances*); the other lines wrap between counts, never inside one. A count of 0 is left out (*128 vues · 2 visites*; no *Aucune vue / visite / offre / personne intéressée*) and a line with nothing to count is not rendered (no *Aucun bien correspondant*). Counts, wording, gates and links unchanged; `data-search-stats` / `data-listing-stats` hooks kept. Mock states: `?activity=all` (6 biens · 3 intéressés · 3 visites; 128 vues · 3 personnes intéressées · 3 visites), `?activity=partial` (6 biens · 2 visites; 128 vues · 2 visites), `?activity=none` (no line), `?activity=long` (a long line, to check at 320 px) on `index.html` and `mandate.html`, with `?listing=published` for 203's listing line. |
| `index.html`, `mandate.html`, `listing.html`, `assets/js/partner-central.js` (#659) | **One wording for the interested count** on every activity line: *N intéressé* / *N intéressés* — masculine, concise, no *personnes*, no feminine — where Mes mandats and the listing page said *N personnes intéressées* and the mandate page *N intéressées* (#643); the search's line already read it. One helper, `interestedLabel`, serves the search's line and the listing's, so a page can no longer word the same figure on its own. Nothing else moves: the count keeps its place in the « · »-joined order with its neighbours, the number and the word stay joined by a no-break space, a 0 count is still left out and a line whose every count is 0 still renders nothing, and the wrapping between counts, the icon, the visually-hidden prefix, the gates, links, classes and `data-*` hooks are untouched. Mock state `?activity=one` (every count at 1) joins `?activity=all|partial|none|long` for the singular wording no sample carries. |
| `performance.html`, `assets/css/performance.css`, `assets/js/performance-prototype.js` (#708) | **Ma performance** (*GET /performance*), opened from the account menu item *Ma performance*: Location and Vente side by side at every width, each active card carrying *Taux d'acceptation*, *Taux de conversion*, *Taux d'annulation* and *Taux de visite réalisée* with their definitions and counts, then *Mandats pris en charge*, *En cours*, *Annulés*, *Clôturés* and *Visites réalisées*; *12 derniers mois* is the default first period link, *Tout le temps* (`?period=all`) the second. States: `last-12-months` (default), `all-time` (`?period=all`), `inactive-type` (`?state=inactive-type`, Vente *Aucune activité*), `no-activity` (`?state=no-activity`, info alert + both cards *Aucune activité*) and `unavailable` (`?state=unavailable`, *Performance indisponible pour le moment. Réessayez plus tard.* + *Réessayer*). The *Performance* section on the agent profile is #709 (next row). The state switcher `assets/js/performance-prototype.js` is prototype-only. |
| `agent.html`, `agent-own.html`, `performance.html`, `assets/js/performance-prototype.js` (#709) | **The compact *Performance* section on the agent profile** (`/agent?id=<id>`), between the hero and *Ses annonces*: peer heading *Performance*, own-profile heading *Ma performance* (`agent-own.html`, the signed-in agent's own profile). Per Location/Vente card, three rates (*Taux d'acceptation*, *Taux de conversion*, *Taux de visite réalisée*) and two counts (*Mandats clôturés*, *Visites réalisées*), side by side at every width including 390 px, raw figures with no rank or definitions. Default trailing 12 months (*12 derniers mois* first, `aria-current="page"`), all time second (`?period=all`, *Tout le temps*). States: `last-12-months` (default), `all-time` (`?period=all`), `inactive-type` (one card *Aucune activité*), `no-activity` (info alert *Pas encore d'activité sur cette période* + both cards *Aucune activité*) and `unavailable` (inline warning, the rest of the profile intact). The account menu links to *Ma performance*; `performance.html`'s account block links to `agent-own.html`. The state switcher `assets/js/performance-prototype.js` is prototype-only. |
| `performance.html` (#713) | **Total value of closed deals on Ma performance**: each active Location/Vente card gains `Total des locations` / `Total des ventes` immediately after *Clôturés* and before *Visites réalisées*, tenant-formatted short money (bold `--color-fg`, no-wrap); the new `?state=zero-closed` state shows an active Location with a `0 FCFA` total, zero-denominator rates `—` / `0 sur 0`, and inactive Vente *Aucune activité* without a total row. |
| `mandate.html`, `agent.html`, `visit.html`, `assets/css/partner-central.css`, `assets/css/home.css`, `assets/css/agent.css`, `assets/css/visit.css`, `assets/js/partner-central.js`, `assets/js/agent.js`, `assets/js/visit.js`, `assets/images/listing-photo-{1,2,3}.svg` (#721) | **One Listing card** (`.listing-card`, defined once in `partner-central.css`; DESIGN.md › *Listing card*) on the mandate page's *L'annonce*, the agent profile's *Ses annonces* and the visit page, replacing `.listing-summary`, `.agent-listing` and `.visit-listing` (their CSS removed). An Interactive card: the hero photo (3/2) or the *Aucune photo* / *Photo indisponible* placeholder; the title, the card's only link (the generated title, short type then neighbourhood, a draft included; *Annonce* when the listing can't be read), with a visually hidden *, annonce n° …* suffix and no visible number; the facts line (rooms, bathrooms, area, no furnishing); then the short price (*300K FCFA / mois*, a sale *250M FCFA*), *Meublé* only when furnished (never *Non meublé*, never on a sale) and the status badge for every status but *Publiée* (*Fermée* neutral for a closed listing). Laid out as the #632 mandate card: the photo flush with the card's edges (no inset, `overflow: hidden`), stacked on top at full width (3/2) below 640 px, filling a `14rem` column edge to edge from 640 px with the details in the other column; the price, *Meublé* and badge in one wrapping row under the facts at every width. The mandate head keeps *Modifier l'annonce* on a draft only; *Voir l'annonce* goes. The visit page loses its *Annonce n° … · price* meta line. agent.html now links `home.css` and `listing.css` (`.status-tag`, `.listing-facts`), as the production bundle does. Stand-in photos are SVG placeholders. Samples: `mandate.html?id=203&listing=draft|rejected|sent|verified|published|underoffer|closed|unavailable`, `&furnished=1`, `&images=unavailable`; `mandate.html?id=301&listing=published` (a sale); `agent.html?id=1001` (page 1: furnished, *Sous offre*, a sale without a photo; `&page=2`), `agent.html?id=1002` (none); `visit.html?id=7001`, `&images=unavailable`, `&listing=unavailable`, `visit.html?id=7005` (a listing without a photo). |
| `index.html`, `assets/js/partner-central.js` (#724) | **Ended offers stay 3 days on the Espace agent home.** *Offres* keeps every ended offer within the grace window (3 days by default, configurable) after every live card of its group, with its existing pill, tone and date wording: expired (*Expirée* `warning`, `expirée le <tenant date>`), buyer-refused (*Refusée par votre client* `warning`, `refusée le …`), owner-refused (*Refusée* `warning` on *Envoyées* / `neutral` on *Reçues*, `refusée le …` / `refus le …`), withdrawn (*Retirée* `neutral`, `retirée le …`), competing closure (*Refusée* `neutral`, `fermée le …` on *Envoyées* / `fermée par l'acceptation d'une autre offre · fermée le …` on *Reçues*), closed at its price (*Clôturée* `success`, `clôturée le …`) and fallen-through (*Annulée* `error`, `Sans suite le …` on *Envoyées* / `sans suite le … · <reason>` on *Reçues*). The window is measured from the offer's ending date. *Reçues* shows only ended offers that reached the listing's agent (owner-stage expiry, owner refusal, competing closure, ended accepted deal); buyer refusal, withdrawal and buyer-stage expiry stay in *Envoyées*; own-inventory appears once in *Envoyées*. Intro copy: *Les négociations reçues et envoyées. Les offres terminées restent visibles 3 jours après leur fin.* The triage count *N offre(s) à suivre* counts every card shown (live + ended); `?offers=ended-only` leaves only the in-window ended cards (section and count remain: 12), hides live cards and any group left empty; `?offers=empty` and `?offers=unavailable` unchanged. Samples — *Reçues* ended: **OFF-2026-000049** (Expirée, 285K, 15 déc.), **OFF-2026-000052** (Refusée neutral, 295K, refus 14 déc.), **OFF-2026-000050** (Refusée neutral, 310K, fermée par acceptation 14 déc.), **OFF-2026-000041** (Clôturée, 260K, 13 déc.), **OFF-2026-000043** (Annulée, 250K, sans suite 13 déc. · Le bien n'est plus disponible); *Envoyées* ended: **OFF-2026-000054** (Refusée par votre client, 235K, 15 déc.), **OFF-2026-000040** (Expirée buyer-stage, 230K, 14 déc.), **OFF-2026-000053** (Retirée, 240K, 14 déc.), **OFF-2026-000055** (Refusée warning, 225K, 14 déc.), **OFF-2026-000056** (Refusée neutral, 245K, fermée 14 déc.), **OFF-2026-000057** (Clôturée, 250K, 13 déc.), **OFF-2026-000058** (Annulée, 220K, Sans suite 13 déc.). Each card links to its existing offer-page state. No new component, variant, token or CSS. |
| `index.html`, `assets/js/visit.js`, `README.md` (#726) | **Recent ended visits on the Espace agent home**: the *Visites* section keeps an expired visit for 3 days after its expiry instant (`max(createdAt + 48 h, requestedAt)`, inclusive) and a completed visit for 3 days after `checkedOutAt` (inclusive), in two read-only groups after the open/upcoming visits and their fold: **Expirées** then **Terminées**, newest ended first, omitted when empty. Each card is the shipped `.visit-card` with the linked customer name (to `visit.html?id=…`), the existing status tag *Expirée* (`neutral`) / *Terminée* (`success`), its date line (expired: the requested slot; completed: the scheduled slot, relative today wording like the existing cards) and its listing line (type · title · neighbourhood) — **no countdown and no confirm/change control**. Cancelled, no-show, stale REQUESTED / CONFIRMED, expired or completed older than 72 h, and COMPLETED without `checkedOutAt` never enter either grace group; the triage counts *visites à confirmer* / *visites aujourd'hui* stay on open visits only; the empty state appears only when every group is empty; a failed listing read keeps `type · Annonce n° <id>` and a failed customer read keeps `Client`. Fixtures 7026 (expired 4 days ago) and 7027 (completed 5 days ago) prove exclusion. Review switches: `?visits=empty`, `?visits=expired-empty`, `?visits=completed-empty`, `?visits=partial` (grace cards only fall back to *Client* and *Annonce n° <id>*). No CSS, component or token added. |
| `index.html`, `assets/js/partner-central.js`, `assets/js/visit.js`, `README.md` (#732) | **Ended mandates stay 7 days on the Espace agent home, and the home's grace window becomes 7 days.** *Mes mandats* gains one read-only group **Terminés** (the `.visit-group` / `.visit-group__title` of #726) after the active cards and their *Voir les N autres mandats* fold: the `CLOSED` and `CANCELLED` mandates whose `closedAt` is on or after now − 7 days (inclusive), newest closed first, not folded. Each card is the shipped Mes mandats card — client name linked to `mandate.html?id=…`, party · type, *Vente* / *Location* tag, the first three criteria facts — with the neutral tag *Clôturé* / *Annulé* (production's `MandateRules` words; the prototype's mandate-page tag map still says *Fermé*) and a calendar line *Clôturé le <tenant date>* / *Annulé le <tenant date>* (`.visit-card__when`, the date never broken); no listing line, no activity line, no button or form. The group is omitted when empty; the fold label counts active mandates only (no home triage count counts mandates); the empty state *Aucun mandat en cours : acceptez-en un pour le retrouver ici.* shows only when neither group has a card. The active read's failure now has the production warning *Vos mandats en cours ne peuvent pas être affichés pour le moment. Réessayez dans quelques instants.*, with *Terminés* still shown (a separate read); a failed ended read only drops *Terminés*, no banner. Samples: **313** Béatrice Ngo and **314** Rose Mbappe (the two sides of deal 8007, *Clôturé le 14 déc. 2026*), **311** Blaise Nkoulou (*Annulé le 13 déc. 2026*); new fixture **316** Hervé Ekambi (landlord, studio, cancelled 8 days ago) and 315 (closed 20 days ago) prove exclusion. Review switches: `?mandates=ended-only`, `?mandates=ended-empty`, `?mandates=ended-unavailable`, `?mandates=unavailable`; `?mandates=empty` now empties both groups. Window: the *Offres* intro reads *Les négociations reçues et envoyées. Les offres terminées restent visibles 7 jours après leur fin.*; `visit.js`'s `GRACE` is 7 days, its exclusion fixtures 7026 (expired 8 days ago) and 7027 (checked out 9 days ago) moved past it, and 7010 (checked out 3 days ago, Estelle Manga) now always shows in *Terminées* (static default updated). The prototype's offers have no grace constant (the ended cards are static, all within 3 days). `partner-central.js`'s `HOME_ENDED_DAYS = 7` stands for `ndopify.partner-central.home.ended-days`. No CSS, component or token added. |
| `mandate.html`, `assets/js/partner-central.js`, `README.md` (#731) | **A closed listing's accepted match with an ended offer stays 3 days on the search mandate's *Suivi des correspondances*.** The server match read (production, planned in the server story) keeps an ACCEPTED match whose listing left `PUBLISHED` (`CANCELLED`, `SOLD`, `RENTED`) while its newest offer ended within the grace window (default 3 days, inclusive, configurable; the same ending-date rules as #724 — expiry deadline, refusal, withdrawal, closure or the `closedAt` of an ended accepted deal). Partner Central renders it in a read-only **Terminés** group after the live groups, newest ending first, as the shipped `.assignment.match` card: a readable closed listing keeps its title link, its facts (score · quartier · prix — no *Disponibilité*: the listing is off the market) and *Pourquoi ce bien ?*; an unreadable listing (another agent's cancelled) keeps the fallback identity *Annonce n° <id>* as plain text, with no facts nor fit, and the existing *un autre agent* footer. Every stayed card keeps its interest line (no *Renvoyer le lien*), the existing `.match__offer.match-fragment` with its newest ended offer (linked number, existing status badge, compact price, date — buyer-refused *Refusée par votre client* warning, owner-refused *Refusée* warning, withdrawn *Retirée* neutral, buyer-stage *Expirée* warning « non signée avant le … », owner-stage *Expirée* warning « modifiée le … », competing closure *Refusée* neutral « fermée le … »). The fragment's existing *Faire une offre* CTA shows for a refused (buyer or owner) or expired (buyer- or owner-stage) newest offer and is absent for withdrawn and closed-by-acceptance; it opens the existing new-offer page, which on a no-longer-published listing renders the existing locked *Ce bien n'est plus publié* view — no new flow nor server/offer lifecycle change. No *Planifier une visite*, no *Envoyer*/*Écarter*. Excluded: accepted with no offer, accepted whose newest offer is still open, ending older than the window, every non-ACCEPTED status; live cards, groups, activity line and empty/unavailable states unchanged. Review switches: `?matches=stayed-only`, `?matches=stayed-empty`, `?matches=empty`, `?matches=partial` (every stayed card with the unreadable fallback); `?offers=unavailable` keeps the cards without offer lines. Fixtures 9012–9018 (kept), 9019/9021/9022/9023 (excluded), offers 8031–8039. No new component, variant, token or CSS. |
| `mandate.html`, `assets/js/partner-central.js`, `README.md` (#737) | **The mandate page's activity lines show the home card's figures and survive a closed listing.** The search line under the steps (APPROVED only, unchanged gate) reads the same stats read model as the Espace agent home card (`/v1/mandates/stats`): matches in the pool, interested, visits and offers — every offer of the search whatever its state, and #731's stayed ACCEPTED match (its listing off the market) and its ended offer count, so #43's page shows « 1 bien · 1 intéressé · 1 offre » instead of disappearing. The listing line reads the listing's stats model and is now also shown on a CLOSED or CANCELLED listing mandate that has a listing, whatever the listing's status (CANCELLED, RENTED, SOLD or still PUBLISHED): #35 / listing #14 shows « 1 intéressé »; an ended mandate with no listing, an active mandate whose listing is not yet PUBLISHED (no listing, draft, being verified, sent back), and all-zero stats render no line (no empty band), and no L'annonce section, proposal, image, action or link is added on an ended mandate. The existing `.activity-stats` band, wording, plural, visually-hidden prefixes, `aria-hidden` chart icon, hint size, no-break spaces, wrap between counts and zero rule are reused: no new component, variant, token or CSS, and no markup change in `mandate.html` beyond its comment. A failed stats read (5xx/network) leaves the line out and the rest of the page intact (`?stats=unavailable`). The prototype's one stats simulation now serves the home card, the listing page and the mandate page alike, so a sample gives the same figures everywhere (the home card and listing page now show the offers segment of that model, as production's views do; no home or listing markup changed). Samples: **317** (#43 case: approved search, one stayed ACCEPTED match 9317 on cancelled listing 4017, one expired offer 8040, no visit → « 1 bien · 1 intéressé · 1 offre »), **316**'s cancelled listing 4026 (one interested, no visit, no offer → « 1 intéressé »), **314**'s rented listing 4025 (one interested, one visit, one offer → « 1 intéressé · 1 visite · 1 offre »); `?listing=none` hides an ended sample's listing; `?activity=all|one|partial|none|long` and `?stats=unavailable` are review switches. Home cards, Terminés, the listing page's gate, #731's stayed cards, the public pages and the match/proposal sections are unchanged. |
| `mandate.html`, `assets/js/partner-central.js`, `README.md` (#738) | **A listing mandate keeps its proposal history after approval** (port of the approved design baseline `docs/superpowers/specs/2026-12-17-listing-proposal-history-design.md`; no new component, variant, token or CSS). A LISTING mandate approved at least once shows *Suivi des correspondances* whenever it has a listing, whatever its later status (`APPROVED`, `UNDER_OFFER`, `CLOSED`, `CANCELLED`) and its listing's status (published, draft, rented, sold, cancelled, expired); no listing yet or cancelled before approval renders no section. On an active mandate every sent proposal is a card: `PROPOSED` *En attente* (neutral), `ACCEPTED` *Intéressé*, `REJECTED` *Refusé* (neutral) and `EXPIRED` *Expirée* (warning); the section's outcomes line is gone. `REJECTED` and `EXPIRED` group in a final **Terminés** group after the live groups, newest answer first; a refused card reads `Refusé le <date>` from its answer date, else `Envoyé le <date>`, and an expired one keeps `Envoyé le <date>, sans réponse`. Other agents' clients keep their agent card for every shown sent status, remain unlinked and are named only by a received offer's buyer or *Client d'un autre agent*. On a `CLOSED` or `CANCELLED` mandate the section is read-only history: only `ACCEPTED` and `REJECTED` cards, `PROPOSED` and `EXPIRED` omitted and not counted, no *Confirmer la visite* (nor its countdown), no *Ouvrir et transmettre* and no scheduling CTA, while the visit, offer and own search-mandate links remain; a cancelled or closed mandate shows its cards' offer box and no *Offres reçues* section (#958). An ended mandate with nothing shown reads the history-neutral empty sentence *Ce mandat s'est terminé sans proposition acceptée ou refusée.*; an active approved pre-publication listing keeps the existing active empty sentence until a proposal is sent. Failed offers/visits reads keep the cards and show the existing section warnings. Fixtures: 319 (cancelled, listing 14 cancelled — the observed shape of three accepted matches and an expired offer) and 314 (closed, listing 4025) carry the read-only histories; 320 is cancelled before approval; 231–233 are the new own search clients; offers 8050–8051 feed 319; 203 gains proposed/refused/expired cards (own and another agent's). Review switches: `?proposals=none`, `?proposals=unanswered`. |
| `mandate.html`, `assets/js/partner-central.js`, `README.md` (#741) | **The empty offer fragment leaves cards that cannot take an offer.** The offer fragment renders only when it carries an offer or a new-offer action, reusing the shipped `.match__offer.match-fragment` markup, hooks and tokens (no new component, variant, token or CSS, no visual redesign). On a listing proposal card the signed-in agent never makes an offer, so a card without a received offer has no offer fragment at all — no « Aucune offre » text, no offer box, no CTA; the rest of the card (title, sent/interest line, co-brokerage block, visit, agent card) is unchanged. A listing card with a received offer keeps its filled fragment (linked number, B's badge, compact price, date) and *Ouvrir et transmettre* only on a `WITH_AGENT` offer of an active mandate; read-only history (319's accepted matches 19/20, 314's 9020) keeps the filled fragment without a CTA. On a search match card an accepted match with no offer keeps the empty « Aucune offre » fragment (decorative offer icon) with *Faire une offre* only when a new offer can be made — an approved search; an under-offer search (`?offers=under-offer`, now read by the card's new-offer CTA as that state is never saved) or a stayed card (#731) with no offer renders no offer fragment at all. Cards with an offer — open, ended or accepted, on a live or stayed card — keep the filled fragment and the CTA they had before (refused/expired stayed offers and re-offerable closed offers keep *Faire une offre*; withdrawn, closed-by-acceptance and open offers keep none; under offer no card offers a new one). A failed offers read still leaves the cards without offer fragments and shows the section warning, never « Aucune offre »; a non-accepted match and a sent, unanswered listing client still show no fragment; the visit fragment (« Aucune visite ») is unchanged. |
| all page templates and stylesheets (#743) | **One section block across the three web apps.** `.home-section` and the per-page `.section` spacing overrides are gone: every section block is a `.section` inside a `.section-list` (`display: flex; flex-direction: column; gap: var(--space-5)`); a `.section` has no margin, padding or border, so a `[hidden]` section leaves no gap. Inside a section the `> * + *` rhythm rises to `--space-3`. `h2` is the section label at `--step-h3` and `h3` a sub-block title at `--step-h4` (Lora), set once in `partner-central.css`; the agent profile, agent home, listing publication, offer form, offer sheet, performance card, visit group/panel and group-title overrides are removed, while alert titles (`.alert__title`) and the state panel titles (`.mandate-panel__title`, `.visit-contact__title`) keep their body-face rule. The four home intros (*Mandats proposés*, *Offres*, *Visites d'autres agents*, *Mes mandats*) are removed; state panels keep their paragraph. `.assignments__empty` is replaced by the shared `.section-empty` light box (`--space-4` inset, `--color-surface-alt` fill, centred text) on the home empties, mandate matches/proposals/listing/offers/documents, received-offer and offer-sheet documents, and performance's *Aucune activité*; `.match-fragment--empty` stays a fragment label. The offer form's *Le bien* block and the document page's *Données lues* / *Pages* blocks are `.section` blocks in a `.section-list`; the page containers of mandate, offer show/received and login take the existing `.stack` rhythm where a list follows a panel. Copy and JavaScript behaviour are unchanged (scripts only switch `[hidden]`, and the `data-*` hooks stay). |
| `mandate.html`, `visit.html`, `telegram.html`, `offer/{show,new,received}.html`, `listing.html`, `listing/*.html`, `agent.html`, `mandate/{contract,co-brokerage,document,document-new,edit,visit}.html`, `assets/css/home.css`, `assets/js/partner-central.js`, `assets/js/agent.js`, `README.md` (#754) | **Short top back links, inline mandate toolbar on mobile.** Every page's top back link drops its repeated « Retour à … »: « ← Accueil », « ← Mandat », « ← Suivi des correspondances », « ← Offres reçues », « ← Annonce », « ← Agent » (Telegram gains the arrow; the agent profile with a back path and the listing with a back path take « ← Annonce » and « ← Agent »). Labels are the ones the controllers/view models build; each link keeps its context's destination, lower-page buttons and alert links are unchanged. The mandate page's `.page-toolbar` keeps « ← Accueil » and « Modifier le mandat » on one line and on the same vertical centre at every width from 320 px up (back link's bottom margin moved to the toolbar; compact `btn--secondary btn--compact` reused). |
| `visit.html`, `mandate.html`, `assets/js/visit.js`, `assets/js/partner-central.js`, `README.md` (#756) | **Confirming a requested visit from the visit page lands on the visit's mandate page with its success flash.** On `visit.html`'s REQUESTED panel, « Confirmer » still posts the same visit, slot and type; on success it no longer stays on the visit page: production redirects `/visits/{id}/schedule` (not `from=home`) to `/mandates/{mandateId}` with the mandate page's existing top outcome flash (`MandateController.VISIT_OUTCOME`), and this prototype redirects to `mandate.html?id=<mandateId>&visitConfirmed=<visitId>`. The mandate page renders the flash in its existing `[data-mandate-flash]` alert (`alert--success`, `role="status"`, `tabindex="-1"`, focused, success icon) — *Visite confirmée : le client a reçu date, adresse et code par e-mail.* (69 characters, 13 words, two lines at 390 px, one line from 768 px) — for an on-site and a video visit alike, and consumes the `visitConfirmed` switch on render (`history.replaceState`), so a reload shows no flash. The video call reminder (« À l'heure prévue, appelez le client en vidéo sur WhatsApp depuis le bien. ») stays on the visit page's CONFIRMED panel rather than crowding the flash; the card in *Suivi des correspondances* reads *Visite vidéo*. A cold review URL seeds the confirmation at the requested slot when the visit is still requested; a flow click keeps the agent's chosen slot and type. Failed confirmations (invalid or unavailable slot, missing WhatsApp, changed visit, server failure) still return to `/visits/{id}` with the existing warning/error flash; the home page's inline `from=home` confirmation, every other visit action and flash, and the mandate page's `?visit=` plan-visit flash, warning and error flashes are unchanged. No new component, variant, token, CSS or template change: production renders the existing outcome flash server-side, so the flow works without JavaScript. |
| `visit.html`, `offer/{show,received}.html`, `index.html`, `assets/js/visit.js`, `assets/js/partner-central.js`, `README.md` (#765) | **The visit, offer and received-offer pages' top back link returns to the page the agent came from, and keeps it while acting.** The origin travels as an encoded same-origin `back` path (the convention of `listing.html` and `agent.html`): every entry link from the Espace agent home (*Visites* cards → `index.html#visits-title`; *Offres* Reçues and Envoyées cards → `index.html#home-offers-title`) and from the mandate page (visit fragments and offer lines → `#matches-title` / `#proposals-title`; proposal received-offer cards and *Ouvrir et transmettre*, under-offer links, the closed listing's card → `#proposals-title`; closed-deal offer links) carries it. On the three pages a valid origin sets the short label — « ← Accueil » for the home, « ← Mandat » for a mandate on the visit and offer pages, « ← Offres reçues » for a mandate on the received-offer page — and its destination; an absent, invalid, hand-edited or off-site value (scheme, `//host`, backslash, other page) falls back to the page's default (visit: « ← Accueil » to `/#visits-title`; offer: « ← Mandat » to the offer's mandate; received: « ← Offres reçues » to the listing's mandate; unknown/locked offer: the #754 fallback). In-page confirmations, POST outcomes and error re-renders keep the origin on all three pages; #756's confirmed visit landing on the mandate and a draft deletion returning to the mandate are unchanged, as are the lower-page buttons and alert links. No new component, variant, token or CSS. |
| `offer/received.html`, `assets/js/partner-central.js`, `README.md` (#779) | **An ended listing mandate's received offer opens read-only, never unavailable.** On a `CLOSED` listing mandate or a `CANCELLED` one approved before cancellation (`approvedAt` set), the received-offer page is consult-only: no *Transmettre au propriétaire* action even for a `WITH_AGENT` offer, while the offer's number, type and status tag, parties, terms, documents, *L'annonce* and the owner's answer/dates stay readable; the top back link keeps #765's origin (mandate's *Suivi des correspondances* / home's *Offres*; the closed listing's default targets `#proposals-title` since #958). The active (`APPROVED` / `UNDER_OFFER`) page keeps its copy and action unchanged. Another mandate's offer, a `CANCELLED` mandate never signed, a search mandate, an unknown offer or a failed read keep the existing denied / unknown / unavailable views. Each ended state's panel and live-step facts are reworded in the past/neutral, distinct per state (no shared notice): `to-send`/`to-send-own`/`with-agent` -> tag *Non transmise* (`neutral`), *Offre non transmise*, *Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre propriétaire.*; `with-owner`/`with-owner-sale` -> tag *Transmise* (`info`), *Offre transmise*, *Le mandat s'est terminé avant la réponse de votre propriétaire.*, deadline row *Échéance de réponse* (date kept); `expired` -> *Votre propriétaire n'a pas répondu avant la fin du délai.*; `approved` -> *Offre acceptée*, *Le mandat s'est terminé après l'acceptation du propriétaire.*, link *Voir l'annonce* (was *Voir l'annonce sous offre*); `refused` -> *Refus du propriétaire* (relayed *Refus relayé*), *L'agent de l'acheteur a été prévenu de ce refus.*; `closed-by-acceptance` -> *Offre fermée*, *Votre propriétaire avait accepté une autre offre : cette offre a été fermée par cette acceptation.*; `closed` / `closed-sale` keep their already-past *Location conclue* / *Vente conclue* and *Le mandat d'annonce a été clôturé le … et l'annonce retirée du marché.*; `sans-suite` -> *L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé.* Sale states say *vendeur*. Fixtures: 321 (closed LISTING · SALE mandate) and offer 8052 (own-inventory sale, closed at 230M) carry the `closed-sale` and own-inventory states; 319's 8050/8051 and 314's 8007 carry the cancelled/closed rental states. Review switches (prototype only): `?mandate=<id>` opens the page under another mandate (denied: another mandate's offer, `320` cancelled before approval); `?listing=unavailable` renders *L'annonce*'s unavailable sentence. Fixes the received page's SVG state icons (the `hidden` attribute plus the existing close icon for error panels) and the missing transit-date fallback that crashed the active `?state=approved` sample. No new component, variant, token, CSS or DTO. |
| `agent.html`, `agent-own.html`, `assets/css/agent.css`, `assets/js/agent.js`, `README.md` (#803) | **The agent profile's WhatsApp action and section headings.** The profile header's WhatsApp action reads exactly « WhatsApp » (WhatsApp icon kept, `https://wa.me/<digits>`, `target="_blank" rel="noopener"`, still absent without a WhatsApp number). It sits in the identity column (column 2, beside the avatar), below the sector chips: full width of that column on mobile (below 640 px) and left-aligned at its natural width from 640 px; the avatar column stays as is. Long names, meta and wrapping sector chips stay above it in the same column (`minmax(0, 1fr)`; sector chips and « Membre depuis » wrap anywhere), and the action follows them without overlapping or truncating them; the page does not scroll sideways at 320, 390, 639, 640, 641, 768 and 1440 px. Both profile section headings are fixed French copy: **Performance** (peer and own profile, including its unavailable state) and **Annonces** (listings present or unavailable; the section stays absent when the read succeeded with no listings). `.agent-listings` no longer sets `margin: 0` (which suppressed the section rhythm): it takes `margin-top: var(--space-3)` (12 px) like `.section > * + *`, so the « Annonces » heading has a 12 px gap before the first listing card on both profile pages at every width, while the pager keeps its 12 px gap. `agent-own.html` follows production's same template: it now shows the WhatsApp action (own synthetic number) and an « Annonces » section (own verified listing 706, `status-tag--warning` *Vérifiée*, linking to `listing.html?id=706&back=agent-own.html`). The standalone `performance.html` and the account-menu *Ma performance* entry are unchanged. Review switches: `?listings=unavailable` shows the production failed-read alert *Annonces indisponibles pour le moment. Réessayez plus tard.* under « Annonces » (with or without listings); `?id=1003` is a synthetic long-name / many-sector fixture for the hero wrapping. No new component, variant or token: the shipped `.btn.btn--primary`, the existing `.agent-hero` grid, the `.alert.alert--warning` and the Listing card are reused. |
| `mandate.html`, `visit.html`, `assets/js/partner-central.js`, `assets/js/visit.js`, `assets/css/visit.css`, `README.md` (#857) | **A requested visit is confirmed inside its match card, and the visit page's day is a date field.** In both mandates' *Suivi des correspondances*, a requested visit's card has one CTA — *Confirmer la visite*, or *Déplacer la visite* when the requested slot can no longer be booked — that opens its confirmation form in place (a date field bounded to the next 7 days, the time list, *Retour* and *Confirmer*), prefilled with the requested slot or the first bookable day at the requested hour; the card's date still opens the visit page. On `visit.html`, the requested panel's *Jour* is the same date field instead of a list. No new component, variant or token: the shipped form controls and `.match-fragment__form` / wrapped title rules are reused. |
| `mandate.html`, `assets/js/partner-central.js`, `README.md` (#862) | **An interested Buyer's Proposal card on a Listing mandate schedules their Visit.** On a Listing mandate's *Suivi des correspondances* (`#proposals-title`), an eligible own-Buyer Proposal card — the signed-in agent also holds the Buyer's Search mandate, the Match is accepted with no open Visit, the Buyer's Search mandate is `APPROVED`, the Listing mandate is active (`APPROVED` or `UNDER_OFFER`) and its Listing is `PUBLISHED` — shows the shared `.visit-detail--match.match-fragment.match-fragment--empty` scheduling fragment (*Aucune visite*, decorative calendar icon, unlinked title, *Planifier une visite* in `btn btn--secondary btn--compact`) where the card's Visit block sits, in place of any other Visit block. Its *Planifier une visite* opens the existing schedule page `mandate/visit.html?id=<buyer-search-mandate>&match=<buyer-search-match>&back=<encoded mandate.html?id=<listing-mandate>&...#proposal-<proposal-id>-title>` with that Property preselected; the schedule page validates the same-origin `back` origin (the #765 `backOrigin` convention), so its *← Mandat* top link, *Annuler* and the booking redirect all return to that Listing Proposal card anchor, while an absent or invalid origin keeps today's *← Mandat* and destination on the Buyer's Search mandate. Booking stores the Visit on the Buyer's match, returns to the Listing mandate page at the Proposal card anchor with the existing top outcome flash naming the Buyer (*Visite planifiée le … : <Buyer> a reçu la date, l'adresse et son code par e-mail.*), and the card shows the booked Visit (*Confirmée*, date and hour, *Sur place* / *Visite vidéo*) in place of *Aucune visite* (the card regroups into *Visites à venir*). Another agent's Buyer keeps its card unchanged (no scheduling state or action, same links); a non-accepted Match, an open Visit, a Search mandate not approved, a Listing not published, a failed visits read or an ended (`CLOSED` / `CANCELLED`) Listing mandate renders no *Aucune visite* state nor *Planifier une visite* action while keeping the existing Visit, offer and Search mandate links. The schedule page's fields, validation and resulting Visit are unchanged; the refused-booking return is recorded in the design note. Sale and rental alike; no new component, variant, token or CSS. Match 9308 on Search mandate 206 (Listing 501) makes the rental sample's card 2061 reviewable. |
| `index.html`, `mandate/visit.html`, `assets/js/visit.js`, `assets/js/partner-central.js`, `assets/css/home.css`, `README.md` (#860) | **A requested visit is confirmed from its Espace agent home card, and *Planifier une visite*'s day is a date field.** On the Espace agent home's *Visites* > *À confirmer*, the requested visit's card takes #857's controls: its visit information sits in `.visit-card__body` (two rows on a phone, two columns from 640 px with the CTA on the right) and one action button — *Confirmer la visite*, or *Déplacer la visite* when the requested slot can no longer be booked — opens the shared form in place (a date field bounded to the next 7 days, the time list, *Retour* and *Confirmer*; `?visit=<id>` opens it without JavaScript). The form is prefilled with the requested day and hour, or the first bookable day (keeping the requested hour when it is still offered, the first hour otherwise), posts the requested type with `from=home`, confirms in place with the existing success outcome and stays on the home page; *Retour* resets and closes it; the *Changer le créneau* / *Choisir un créneau* picker and the *Le client reçoit la date, l'adresse et son code.* hint are gone. The outcome box renders the production failure states (unavailable slot, changed visit, video visit without WhatsApp with its *Changer le type de visite* link to the visit page, service unavailable) through `?visits=outcome-*` switches. On *Planifier une visite* (`mandate/visit.html`), the day is the same date field bounded to the seven bookable days, first day preselected, while #862's origin links and the other fields stay as they are. The WhatsApp outcome link and the form's stacking guard over the card's title link are kept; no new component, variant or token. |
| `visit.html`, `assets/js/visit.js`, `README.md` (#887) | **Cancelling a visit moves to the danger zone.** On a CONFIRMED or WINDOW visit, « Annuler la visite » leaves the action panel for the page's last section, `.section.mandate-close`, headed « Annuler la visite » with one sentence, a `btn--danger` link and its confirmation opening in that section under the kept heading (no duplicate title); the WINDOW problem chooser keeps only the no-show declaration and appears only from its threshold, while « Refuser la demande » stays in the REQUESTED panel. Review with `visit.html?id=7004`, `?id=7004&close=cancel`, `visit.html?id=7006`, `?id=7007`, `?id=7007&close=cancel`, `visit.html?id=7001` and `visit.html?id=7008`. No new component, variant, token or CSS. |
| `index.html`, `assets/js/visit.js`, `assets/css/home.css`, `README.md` (#893) | **The Espace agent home's requested visit card shows one CTA at a time.** While its form is open the card's button is hidden (no visible disabled duplicate) and the form's only submit reads *Confirmer la visite*; *Retour* closes the form, restores the card's own label (*Confirmer la visite* or *Déplacer la visite*) and focuses the button. The `?visit=<id>` open state hides the button without JavaScript; the mandate page's match card keeps #857's visible disabled button and *Confirmer* submit, and the visit page is unchanged. No new component, variant or token: one `home.css` rule collapses the empty actions row while the button is hidden. |
| `mandate.html`, `assets/js/partner-central.js`, `assets/css/visit.css`, `README.md` (#898) | **A requested Visit is no longer confirmed from its card on a mandate page.** In both mandates' *Suivi des correspondances*, a requested Visit's `.match-fragment` card keeps its calendar icon, linked date-and-hour title to the Visit page, state badge, medium and countdown, and has no *Confirmer la visite* / *Déplacer la visite* button nor inline confirmation form; `mandate.html?id=204&visit=7001` opens nothing, and a confirmation from `visit.html` lands on the Visit's mandate page with the top success flash. The *Aucune visite* / *Planifier une visite* scheduling state, read-only history, #887's visit page, #862's schedule page and #860's home requested card are unchanged. Review with `mandate.html?id=204`, `mandate.html?id=203&listing=published`, both with `&visit=7001`, `mandate.html?id=204#match-9011` and `mandate.html?id=203&listing=published#proposal-2061`. |
| `mandate.html`, `assets/js/partner-central.js`, `assets/css/partner-central.css`, `assets/css/home.css`, `README.md` (#977) | The mandate page's progress tracker gains a **skipped** state for a step the mandate never went through (port of the approved story #977 delta; no new colour, component or token). A Chat-onboarded listing mandate — born `APPROVED` on the Agent's Attestation, with no accepted Assignment and no Contract — renders *Assigné* and *En approbation* skipped at every status (`APPROVED`, `UNDER_OFFER`, `CLOSED`, `CANCELLED`): `data-state="skipped"`, a filled `--color-success-fg` mark like done, no date, and a visually hidden *Sans objet* (like done's *Terminé*); the label and its accessible name stay, `aria-current="step"` stays on the current step only. *Actif* and *Clôturé* keep their done/current/pending marks and dates, except that the current step has a green `--color-success-fg` border and a half-filled mark (scoped to `.mandate-steps`, KYC's tracker unchanged); the last step and the summary read *Clôturé* on a closed mandate (production's `MandateRules`; the baseline prototype's stale *Fermé* goes) and a cancelled mandate's last mark is red (`mandate-steps__step--cancelled`, production's shipped rule). On phones the connector leaves a skipped step green like a done step, up to the current step (never into a pending one); the summary keeps *Étape n sur 4*. A Chat-onboarded mandate's meta line hides "· accepté le …" (no accepted Assignment). A failed Contract or accepted Assignment read keeps today's rendering, never skipped (AC5; no screen added). Samples: **331** (APPROVED), **332** (CLOSED on Offer 8072), **333** (CANCELLED after approval), **334** (UNDER_OFFER); existing samples unchanged. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) maps sign-up, login and KYC, and its *Context that shapes every screen* fixes this story's
audience: field agents on Android, WhatsApp and Mobile Money, irregular income, whose **core fear is being bypassed**
— doing the visits, then losing the commission — and whose voice is short sentences in the vouvoiement. The **offer
flow itself is not on the map**: #484's approved design (2026-12-02) is the human decision that defines it, and this
note records it for the map's owner, who alone edits the map. Two personas make the risk points concrete: **Serge**
(A), who has just had a good visit and must put a number on the table with his own customer, then wait for a second
agency to forward it; **Emmanuel** (B), the listing's agent, who must send his owner an offer he did not negotiate and
carry the owner's refusal back. The emotional points this story touches: the offer's terms are **frozen at send**, so
A must not be able to fumble them afterwards (the page says so before sending, and no `Modifier` appears once sent);
A's customer's no is **not disclosed** to the other side (B never sees a draft, a pending buyer or a buyer's refusal);
B is never asked to accept for its owner (no `Accepter`, only forward or relay); the deadline is visible before it
expires; and the deal's end leaves a trace **both agencies can read** — the closed page names the offer, its price
and both customers' approval dates, which is the anti-bypass evidence the agents need. The page separates the two
sides by copy, never mixing A's mandate and documents into B's page.

States (UX-2). Default: every state above, on the search card, the mandate's **Offres** section (both sides) and the
offer page. Empty: no offer on an accepted match (match 9011), no offer in the Offres section (`?offers=none`, search or
listing), no comment/documents on the sheet, the form's empty document row. Partial: `DRAFT`, `PENDING_BUYER`,
`SUBMITTED`, `PENDING_OWNER`. Loading: the form's `Enregistrement…` / `Envoi…` and the offer's `Transmission…` /
`Retrait…` while the simulated call runs (buttons `aria-disabled`, then the outcome); no skeleton, because every page
is server-rendered in production. Error: the unavailable Offres section (`?offers=unavailable`), a forward refused
(`?error=OFFER_OWNER_EMAIL_MISSING`, etc.), the five server refusals of a save or a send, the validation summary and
field errors (the same checks for both buttons), the unknown offer. Success: the send, the
forward, the buyer's approval, the owner's approval and the closed mandates, each with its flash. Denied: another
agent's offer (`?as=a`), the stage B never reads (`?as=b` on a draft), a match or mandate that cannot take an offer
(the form's locked view), an unknown offer. Interrupted-and-returning: the draft is saved and reopened from its
match/the offer page; the page that was open when an offer was withdrawn or closed re-renders its state (the prototype's
stored state), never a lost submit; the Offres section says a failed read rather than showing an empty one.

Critique (UX-4). `impeccable detect` on `offer/show.html`, `offer/new.html` and the two mandate pages at 390, 768 and
1440 px returns only the two project-wide findings recorded since #358 — white on `--primary` at 4.12:1 (the brand
token DESIGN.md itself flags, no fix without a brand change) and Montserrat as the primary face (DESIGN.md's brand
face) — plus, on `mandate.html` alone, the pre-existing hidden `<img data-agent-photo>` of the agent cards (no `src`
until a photo is placed), the document rows' compact status pills, and two straggler advisories in the existing
proposal/visit copy of the published listing page (*2026* and *autre).*), outside the offer sections; none is
introduced by this story and all predate it. Fixed during the critique: the ended-state panel used `.alert` without its
icon + content structure, which laid the title, the sentences and the dates in three squeezed columns at 390 and 1440
px — it now uses the alert's icon + content div (and the plain `.mandate-panel` while the offer is open); the form's
document type/title pair was two columns and truncated *Choisissez un type* at 1440 px — it is one column at every
width; dates broke inside themselves (`2026` alone on a line) in the received rows, the closed offer line and the
mandate's step summary — those dates never break internally now; the *Offre* line sat above the time-bound visit block
— a visit the client asked for now comes first; and the ending opener (`Retirer l'offre`, `Supprimer le brouillon`)
takes the danger style, as a destructive action. A second pass on this story's portion fixed four layout defects the
render showed: the form's three actions let their labels wrap at 768 and 1440 px — the page reads a 40 rem column and
a tighter action row, and a viewport too narrow for one row moves the forward action to its own line, still right;
the fieldsets' `margin: 0` had erased the form's rhythm above *Conditions de la location* and *Documents annoncés*
— the fieldsets now keep the form's gap. The third pass for the mandate section and the one-line card: the offer page's
per-match history sat flush under *Documents annoncés* (hidden refusal and prototype blocks separate it from the
sheet) and its price was indented on a phone; the history is **removed** — the mandate's *Offres* section is the one
list, so neither defect remains. The new section and the card were rendered at 390, 768 and 1440 px: the card's offer line is the linked word *Offre*
and the status on one line, with no price and no top border (the two longest statuses read *Chez le bailleur* / *Chez
le vendeur*), and the section's row stacks its link, badge, date and context at 390 and shares the link and badge at
768/1440; no horizontal scroll at any width. The row's date and context are separate paragraphs, so a buyer's name or a date's year never sits alone on a
line (the *Tchouta* straggler the first render showed is gone); the pre-existing *2026* and *autre).* advisories of the
listing's proposal copy stay outside the offer sections. The draft save now runs the send's checks (the form, not only
the server), so the summary covers both buttons and a draft can never be incomplete. Walked as Serge (one-handed phone:
the primary action is full width,
the destructive one is apart at the bottom), as Sam (tab order follows the reading order, the summary focuses and
links to each field, the decline form focuses its first radio, the status tag always carries its word) and as Casey
(interrupted: the draft and the offer's state are in the session, the page names what is left to do, the deadline is a
date not a timer). Left standing: the two project-wide findings above; the `.alert` panel's dates are a `dl.review` and
therefore stack label over value on a phone, which is the existing review pattern; a match card carries the match's
own status pill and, in its offer line, the offer's — two records, each labelled, not two statuses of one record.

Assumptions: a draft is always complete enough to send — the server's create and update require the same positive
amount, rental terms, comment and document limits, which is why both buttons run the same checks; the earlier "saves
anything" reading of the draft was wrong against #485. A listing's publication is re-checked by the server as the
`LISTING_NOT_PUBLISHED` 409 between the card and the form, so the form's locked-view samples cover the mandate, the
match and an open offer; a direct URL on a listing withdrawn meanwhile is that 409. The buyer's and owner's approvals
happen on the **e-signature portal** (`ndopify-esignature`), which this
prototype does not render; `Simuler l'accord de mon client (prototype)` and `Simuler l'accord du propriétaire
(prototype)` stand for them, as the mandate page's `Simuler la signature` stands for a contract signature, and they are
labelled as the prototype's. The offer number is the prototype's fixture id (`8001`…`8101`); production's is the
server's. `?as=a|b`, `?error=`, `?offers=none|unavailable`, `?decline=1`, `?outcome=` and `?offer=` are review switches,
not routes. The amounts are **short on the cards and the lists**, **full on the offer sheet** — the sheet is what both
customers approve, so it reads like legal text (DESIGN.md's *Displaying values*); the fixtures are synthetic
(PRIV-19). A closed deal's final price is the offer's (a rental's monthly rent, a sale's price); the two closed
samples 313/314 are the two sides of offer 8007, and 315 is a legacy closure without one. In an own-inventory match
the same agent carries both sides' actions; the flow closes the mandates the prototype models (204 and 203 for offer
8002), and a listing the prototype has in its session (created from its mandate) also goes off the market, while the
closed panel always records its number. The offer page links back to the search's *Biens correspondants* for A and to the
listing's *Offres* section for B; an own-inventory offer links back to the search. `mandate/close.html` stays reachable
until #495 deletes the deprecated wizard's code: it is the legacy closure 315 records, and no page links to it. The
prototype's dates are relative to the day it is opened; the copy is the analyst's and the approved design's, verbatim,
with the no-break spaces the typography needs.

To review #726 (recent expired and completed visits on the Espace agent home), open `index.html` and scroll to
*Visites*. It shows the open groups first (*À confirmer*, *En cours*, the day-grouped upcoming visits and *Voir les 4
autres visites*), then the two read-only grace groups: **Expirées** (Cédric Nana, *Expirée* neutral) and **Terminées**
(Danielle Owona, Clarisse Moukouri in video, Boris Kamga; *Terminée* success), newest ended first. The static HTML
carries the default grace cards, so the section works without JavaScript; `visit.js` re-renders it and switches the
states. Fixtures 7026 (expired 4 days ago) and 7027 (completed 5 days ago) render nowhere, as do the existing
cancelled (7013/7014/7016) and no-show (7017/7018/7024) visits and a stale request or confirmed visit past its window;
the existing sample 7010 is at the 3-day boundary and shows only before 15:36 local. One URL per state:

| URL | State |
|---|---|
| `index.html` | Default: *Expirées* (7015) and *Terminées* (7012, 7023, 7011) below the open visits, each card linking to its visit page with tag, date and listing lines, no timer and no actions; triage counts unchanged (open visits only). |
| `index.html?visits=empty` | Every group omitted; only the existing empty sentence *Aucune visite prévue : les demandes de visite apparaîtront ici et vous recevrez un e-mail.* |
| `index.html?visits=expired-empty` | No *Expirées* group; *Terminées* stays. |
| `index.html?visits=completed-empty` | No *Terminées* group; *Expirées* stays. |
| `index.html?visits=partial` | Grace cards only degrade: *Client* as the linked name, `Sur place · Annonce n° 3012` / `Visite vidéo · Annonce n° 3012` as the listing line; open cards unchanged. |

Journey (UX-1). The module's journey map (revision 2026-10-11) maps sign-up, login and KYC and fixes the audience:
field agents on Android, short French sentences, vouvoiement, whose core fear is being bypassed. The visit queue of the
home is not drawn on the map itself; its approved design is the existing *Visites* section, which this story extends
for the minutes after a visit ends. The agent — Serge/Aïcha between visits — opens the home to decide what needs an
answer now; a visit that expired or ended yesterday is no longer work, but its outcome (who came, which property, that
the request lapsed) must stay readable for a few days instead of vanishing on the next refresh. The risk points: an
agent who mistakes an ended card for something still to do (answered by the read-only card, its status tag in words,
the absence of countdown and confirm/change controls, and its place after the open groups), and an agent who cannot
retrieve the visit's page (answered by the customer name still linking to `visit.html?id=…`, as every visit card).
The map owner should record this home visit-queue extension from this note.

States (UX-2). Default: requested (*À confirmer*), ongoing (*En cours*), day-grouped upcoming and the fold, then
*Expirées* and *Terminées* — each grace card with its linked customer, status tag (*Expirée* neutral / *Terminée*
success), date line and listing line, no timer or actions. Empty: `?visits=empty` hides every group and shows the
existing sentence. Each grace group omitted when empty: `?visits=expired-empty` and `?visits=completed-empty`. Older
ended visits (7026/7027) and cancelled/no-show (7013/7014/7016/7017/7018/7024) omitted; stale REQUESTED / CONFIRMED
past their window never enter the grace groups; COMPLETED without `checkedOutAt` is guarded out. Partial: failed
listing read keeps the type and *Annonce n° <id>*, failed customer read keeps *Client* (`?visits=partial`); a failed
visit read remains the existing server-rendered unavailable warning with no group, not redesigned; loading: none
(server-rendered page); denied: an unverified agent still sees no *Visites* section. Narrow: 390 px with no
horizontal scroll; 768 and 1440 px; the default static render works without JavaScript and every card is a real link.

Critique (UX-4). `impeccable detect` on rendered `index.html` at 390×844, 768×1024 and 1440×900 returns only the
project-wide findings recorded since #358 — white on `--primary` at 4.12:1 (DESIGN.md's own brand token) and
Montserrat as the primary face (DESIGN.md's brand face) — plus, at 390 px only, the pre-existing straggler *fermeture.*
in the *Mes mandats* intro, outside the *Visites* section. The static file scan returns the same 34 warnings as the
baseline (cramped `.review__item` insets, the two `src`-less agent-photo placeholders, the brand contrast and font);
no new finding. Render checks at all three widths: `scrollWidth == clientWidth` on the page and in the section, no
child overflowing its box; the grace cards' tag always carries its word, their name link covers the card with the
shipped focus ring, and their date/listing lines wrap as words at 390 px. Walked as Aïcha/Serge (one-handed phone:
ended groups sit after the actionable ones, read without a tap), as Sam (h3 groups, real anchors in reading order,
status in words, no hidden action controls) and as Casey (interrupted: the grace window holds the outcome for 3 days
without a timer; the empty, single-group-empty and partial states stay legible). Left standing: the two project-wide
findings and the pre-existing *Mes mandats* straggler above. No new CSS, component or token was added.

Assumptions: the grace window is a fixed rolling 72 h, inclusive at `now − 72 h`; only `EXPIRED` (expiry instant
`max(createdAt + 48 h, requestedAt)`) and `COMPLETED` with `checkedOutAt` earn it; read-only means no confirm/change
control and no countdown, while the customer name still links to the visit page. Between the two grace groups
*Expirées* precedes *Terminées* and each sorts newest ended first; the expired card's date line is the requested slot,
the completed card's is the scheduled slot (relative *Aujourd'hui · HH:MM* like the existing cards). The prototype's
`?visits=empty|expired-empty|completed-empty|partial` are review switches, not routes; production keeps its existing
unavailable warning and unverified-agent gate. The fixtures are synthetic (PRIV-19): 7026 and 7027 demonstrate
exclusion by age, and `visit.js` also guards a COMPLETED visit with no `checkedOutAt` out of the grace group.

## To review #737 — the mandate page's activity lines match the home card and survive a closed listing

Open `mandate.html?id=317` (the #43 case on TEST: an approved search whose only match is a stayed ACCEPTED match on a
cancelled listing, with one ended offer and no visit) and read the band directly under the steps: *1 bien · 1 intéressé
· 1 offre*. Open `mandate.html?id=316` (a cancelled listing mandate, its cancelled listing #35-like) and
`mandate.html?id=314` (a closed listing mandate, its rented listing) for the listing line; compare `index.html`'s
**204** and **203** cards (`index.html?listing=published`) for the home card's figures. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=317` | #43 case: approved search, its only match 9317 is stayed (listing 4017 cancelled) and its only offer 8040 expired, no visit: search line « 1 bien · 1 intéressé · 1 offre », rendered under the steps, *Terminés* stayed card with its ended offer line; rest of the page unchanged. |
| `mandate.html?id=204` | Approved search with live and stayed matches: search line reads the same figures as `index.html`'s **204** card — « 18 biens · 14 intéressés · 3 visites · 18 offres » (stayed matches and every offer of the search included; the home card now shows the offers segment too). |
| `mandate.html?id=316` | #35 case: cancelled listing mandate with its cancelled listing 4026 (1 interested, no visit, no received offer): listing line « 1 intéressé »; no *L'annonce* section, no proposals, image, action or link added. |
| `mandate.html?id=314` | Closed listing mandate with its rented listing 4025 (1 interested, 1 visit, 1 offer): listing line « 1 intéressé · 1 visite · 1 offre »; closed panel and *Suivi des correspondances* cards unchanged, no *Offres reçues* section (#958), no *L'annonce* section. |
| `mandate.html?id=203&listing=published` | Active published listing line unchanged: « 128 vues · 6 intéressés · 3 visites · 2 offres », identical to `index.html?listing=published`'s **203** card and the listing page. |
| `mandate.html?id=203&listing=published&offers=under-offer` | Sous offre with a published listing: listing line still shown. |
| `mandate.html?id=203&listing=draft` (`rejected`, `sent`, `verified`, `closed`, `unavailable`; no `?listing=`) | Active listing not published: no listing line, no empty band. |
| `mandate.html?id=316&listing=none` (`id=314&listing=none`) | Ended listing mandate with no listing: no listing line. |
| `mandate.html?id=316&activity=none` (`id=204&activity=none`) | Every count zero: no line rendered, no empty band. |
| `mandate.html?id=317&stats=unavailable` | Failed search stats read: search line absent, the stayed card and the rest of the page intact; no alert, no fallback figure. |
| `mandate.html?id=203&listing=published&stats=unavailable` | Failed listing stats read: listing line absent, *L'annonce* and *Suivi des correspondances* still rendered. |
| `mandate.html?id=201`, `id=202`, `id=204&offers=under-offer`, `id=311`, `id=313`, `id=315` | Search mandates not APPROVED (Assigné, En approbation, Sous offre, Annulé, Clôturé): no search line. |
| `mandate.html?id=204&activity=one` (`?activity=all|partial|none|long`) | Forced counts: singular wording (« 1 bien · 1 intéressé · 1 visite · 1 offre »), partial (zero segments left out), empty (no line), long line wrapping between counts at 390 px. |
| `mandate.html?id=316&activity=long` | A long listing line on an ended listing mandate at 390 px: wraps between counts, icon stays with the first line, no horizontal scroll. |
| `mandate.html?id=999` | Existing locked/denied view, unchanged (no line). |
| `offer/show.html?id=8040` | 317's stayed card's ended offer page (*Expirée*), the existing offer page. |

Journey (UX-1). The module's journey map (revision 2026-10-11) maps onboarding only and fixes the audience: field
agents on Android phones, short French sentences in the vouvoiement, whose core fear is being bypassed. The flow: the
agent opens one of their mandates (a search or a listing) and reads the one-line activity band under the steps first,
as the summary of what the mandate has produced. The risk points this story removes: the same mandate telling two
stories — the home card says « 1 bien · 1 intéressé · 1 offre » while the mandate page shows no line at all, which reads
as lost activity and undermines trust in every figure; and a cancelled or closed listing mandate hiding the listing's
figures, so the agent cannot tell the owner what the listing produced before it left the market. Answers: one stats
read model shared with the home card (stayed matches and ended offers included); the listing's stats shown on a CLOSED
or CANCELLED listing mandate whatever the listing's status; the zero rule keeping empty bands out; a failed stats read
leaving the rest of the page intact with no broken alert or disagreeing fallback. The map owner should record this
mandate activity-line extension from this note.

States (UX-2). Default: the #43-like search line (317, « 1 bien · 1 intéressé · 1 offre »), the search matching its
home card (204), the cancelled listing mandate (316, « 1 intéressé »), the closed listing mandate (314, « 1 intéressé ·
1 visite · 1 offre »), the active published listing line unchanged (203). Empty: all counts zero (`?activity=none`) →
no line, no empty band; an ended listing mandate with no listing (`?listing=none`) → no line; active listing not yet
published (`draft`, `rejected`, `sent`, `verified`, `closed`, `unavailable`, none) → no line; non-APPROVED search
mandates → no search line. Error/unavailable: failed stats read (`?stats=unavailable`) → the affected line is absent,
no error alert, no empty band, no fallback figure; the rest of the page and its other sections (the stayed card on
317; *L'annonce* and *Suivi des correspondances* on a published listing) still render. Loading: none — the pages are
server-rendered and the line is secondary; no skeleton, spinner or placeholder is added (the prototype's mandate page
is its existing script-rendered baseline, production renders server-side). Denied: the existing locked view
(`?id=999`) unchanged, no line. Narrow: 390 px, then 768 and 1440 px, no horizontal scroll; a long line wraps only
between counts (no-break spaces inside a count) and the icon stays with the first line.

Critique (UX-4). Rendered at 390×844, 768×1024 and 1440×900 (Playwright Chromium) with no console error and no
horizontal scroll (`scrollWidth == clientWidth` on 317, 204, 203 published, 314, 316, the long lines and the
unavailable state); the activity band is measured inside its column (no element overflowing the viewport), the long
lines wrap to two lines at 390 px with the icon aligned on the first line, and the counts never break inside
themselves. `impeccable detect` on the rendered states returns only the project-wide findings recorded since #358 —
Montserrat as the primary face (DESIGN.md's brand face) at every width and the brand's white on `--primary` at 4.1:1
on the home — plus pre-existing advisories outside the change (*marché* on 314's closed panel, dates *2026* and
*autre).* in 203's listing copy, *fermeture.* on `index.html`); no new finding. Checked: the existing `.activity-stats`
band, `aria-hidden` chart icon, visually-hidden prefixes (*Activité de la recherche :* / *Activité de l'annonce :*),
hint size and no-break spaces are kept; no new component, variant, token or CSS; the lines are non-interactive text,
so the keyboard order and focus rings are unchanged, and 317's stayed card keeps its existing links, offer line and
*Faire une offre* CTA. Walked as Serge (one-handed phone: the summary sits immediately under the steps, readable
without a tap, the stayed outcome after the live groups), as Sam (the band's hidden prefix says what the figures
count, the zero rule leaves no empty band, the all-zero and failed states read as absent without a misleading
"0"), and as Casey (interrupted: the same figures on the home card and the mandate page; a failed read leaves the
mandate readable). Left standing: the project-wide brand findings above.

Assumptions. One stats read model per mandate type serves the home card, the listing page and the mandate page
(production: `/v1/mandates/stats` for a search, the listing's stats read model for a listing), which is why the
prototype's home card and listing page now show the offers segment they previously lacked — aligning the simulation
with production's `SearchStatsView` / `ListingStatsView`, with no markup or CSS change. A search's offers count is
every offer of the mandate whatever its state (`MandateStats.offers`); its pool and interested count include #731's
stayed ACCEPTED matches. The active published sample 203 keeps its existing figures and offers-to-follow count; the
ended listing samples read explicit listing-stats fixtures: 4025 (314, RENTED) → 1 interested, 1 visit, 1 offer, and
4026 (316, CANCELLED) → 1 interested, 0 visits, 0 offers. A CLOSED or CANCELLED listing mandate shows the line
whenever it has a listing (whatever its status) with at least one non-zero figure; an ended mandate with no listing
shows none; a SEARCH mandate shows its line only in APPROVED. `?stats=unavailable`, `?listing=none` and the existing
`?activity=` / `?listing=` switches are review switches, not routes. The fixtures are synthetic (PRIV-19): mandate
317, match 9317, listing 4017 (cancelled) and offer 8040 (expired), listings 4025/4026 and their stats. In
production the change is the mandate page only (`templates/mandate.html` and its controller read); the Espace agent
home, the listing page, #731's stayed cards, the public pages and the match/proposal sections are unchanged.

## To review #738 — a listing mandate keeps its proposal history after approval

Open `mandate.html?id=203&listing=published` (Emmanuel Tchoua's active rental listing 501) and scroll to *Suivi des
correspondances*: the live groups are followed by **Terminés (5)** — the refused and expired proposals, newest answer
first — and the outcomes line is gone. `mandate.html?id=319` is a cancelled mandate with its cancelled listing 14
(the observed shape: accepted matches 19/20/21, an expired offer on match 19): its history is read-only. One URL per
state:

| URL | State |
|---|---|
| `mandate.html?id=203&listing=published` | Active (`APPROVED`): every sent proposal is a card — 2101 Yolande Tchana *En attente* (neutral); accepted clients 2041, 2071, 2033, 2044, 2061, 2081 (with their existing visit/offer boxes); 2091 and 2121 *Refusé* (neutral; 2091 `Refusé le 12 déc. 2026`, 2121 without an answer date `Envoyé le 13 déc. 2026`); 2104 and 2111 *Expirée* (warning; `Envoyé le …, sans réponse`). Other agents' clients keep their agent card for every status (2033/2044/2102/2103/2104); 2033 is named by its received offer's buyer (*Ariane Tchouta*), the others read *Client d'un autre agent*, never linked. **Terminés (5)** after the live groups, newest answer first; no outcomes line. On an active mandate the requested visit keeps *Confirmer la visite* and the `WITH_AGENT` offer keeps *Ouvrir et transmettre*; the activity line's figures are unchanged. |
| `mandate.html?id=203&listing=published&offers=under-offer` | Active (`UNDER_OFFER`): the same proposal history and actions, with the accepted offer named above. |
| `mandate.html?id=203&listing=draft&proposals=none` | Approved pre-publication listing with no proposal sent: the section renders with the existing active empty sentence (*Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des correspondances des clients dont la recherche correspond.*). |
| `mandate.html?id=203&listing=published&proposals=none` | Active published listing with no proposal sent: the same active empty sentence. |
| `mandate.html?id=203` | Approved listing mandate with no listing yet: no *Suivi des correspondances* section. |
| `mandate.html?id=319` | `CANCELLED` mandate, listing 14 `CANCELLED`: read-only history showing only accepted (19 Sandrine Eboa, 20 Yolande Tchana, 21 another agent's client) and refused (22 Éric Foning) cards; the proposed (23) and expired (24) fixtures are omitted and not counted. Match 19's requested visit and match 20's `WITH_AGENT` offer would show *Confirmer la visite* and *Ouvrir et transmettre* on an active mandate — neither CTA (nor the visit countdown) renders here; the visit link (7301), both offer links (8050 expired, 8051 with agent) and the own search-mandate links remain; 21 keeps its agent card, no search-mandate link; no *L'annonce* card, ownership or action. |
| `mandate.html?id=319&proposals=none` | Ended mandate with no accepted or refused proposal: the history-neutral empty sentence *Ce mandat s'est terminé sans proposition acceptée ou refusée.* |
| `mandate.html?id=319&proposals=unanswered` | Only the proposed and expired fixtures exist and are omitted on the ended mandate: the same history-neutral empty sentence, nothing counted. |
| `mandate.html?id=314` | `CLOSED` listing mandate (listing 4025, deal offer 8007): read-only history — 9020 Béatrice Ngo accepted with its offer box (link to offer 8007), 4026 Éric Foning refused; proposed (4027) and expired (4028) omitted and not counted; no *Offres reçues* section (#958), the cards are the only received offers; no *L'annonce* card. |
| `mandate.html?id=314&proposals=none` | Closed mandate, nothing shown: the same history-neutral empty sentence, no *Offres reçues* section. |
| `mandate.html?id=320` | Cancelled before approval (no `approvedAt`, no listing): no section. |
| `mandate.html?id=203&listing=published&offers=unavailable` | Failed offers read on the active mandate: the 13 cards stay, the *Offres indisponibles* warning shows, no offer box, never an empty list. |
| `mandate.html?id=203&listing=published&visits=unavailable` | Failed visits read on the active mandate: the 13 cards stay, the visits warning shows, no visit block, never an empty list; the other active CTAs remain. |
| `mandate.html?id=319&offers=unavailable` | Failed offers read on the read-only history: the 4 cards stay, the offers warning shows, no offer box. |
| `mandate.html?id=319&visits=unavailable` | Failed visits read on the read-only history: the 4 cards stay, the visits warning shows, no visit block. |
| `mandate.html?id=203&listing=published&proposals=unanswered` | Active mandate with proposed and expired only: *En attente (2)* and *Terminés (2)*, both statuses shown as cards. |
| `mandate.html?id=204` | Search side unchanged: its *Suivi des correspondances*, outcomes line and #731 *Terminés* stayed cards. |
| `mandate.html?id=999` | Existing locked/denied view, unchanged. |

Journey (UX-1). The module's journey map (revision 2026-10-11) maps onboarding only and fixes the audience: field
agents on Android phones, short French sentences in the vouvoiement, whose core fear is being bypassed. The flow this
story serves: a listing's agent, after the landlord's mandate is approved, opens the mandate page to see who was
proposed the listing and what each client answered — while active, and later once the mandate or its listing has
ended. The risk points this story removes: the whole proposal history vanishing the day the mandate is cancelled or
closed (the observed case of mandate #35 / listing #14, answered by the section living on whatever the mandate's and
listing's status and reading as read-only history once ended); refused and unanswered clients being only counted, so
the agent cannot say who refused or never answered (answered by a card per sent proposal, with the refused and
expired ones together in *Terminés* and their dates in words); mistaking ended history for live work or tapping a
dead-end action (answered by the read-only cards, no *Confirmer la visite*, *Ouvrir et transmettre* or scheduling CTA,
while the visit, offer and own search-mandate links stay consultable); and another agent's client being exposed (its
card keeps the agent card, never a search-mandate link, and is named only by its received offer's buyer or *Client
d'un autre agent*). The map owner should record this listing-mandate history extension from this note.

States (UX-2). Default active (`APPROVED`) with all four sent statuses as cards; active under offer; active
pre-publication listing with no proposal (existing active wording); active empty with `?proposals=none`; no listing
(no section); cancelled mandate with cancelled listing (read-only history with accepted and refused cards, omitted
proposed/expired, no CTAs, offer boxes kept); closed mandate (read-only history, no *Offres reçues* section since #958); ended empty (`?proposals=none`, and `?proposals=unanswered` for only proposed/expired fixtures
omitted) with the history-neutral sentence; cancelled before approval (no section); failed offers read and failed
visits read (cards stay, existing warnings, never empty); locked/denied (existing view); loading: none
(server-rendered page, no new skeleton); no-JS: the prototype's existing script-rendered baseline (production
renders the cards server-side). Narrow: 390 px, then 768 and 1440 px.

Critique (UX-4). Rendered with Playwright Chromium at 390×844, 768×1024 and 1440×900 on
`mandate.html?id=203&listing=published`, `?id=319`, `?id=314`, `?id=319&proposals=none`,
`?id=203&listing=published&offers=unavailable` and `?id=319&offers=unavailable`: no console error, no horizontal
scroll (`scrollWidth == clientWidth` on the page and the section, no child overflowing the viewport), all section
links and buttons have accessible names, and keyboard focus draws the shipped 2 px focus ring in reading order.
`impeccable detect` at the three widths returns only the project-wide `overused-font` Montserrat finding (DESIGN.md's
brand face) and three pre-existing advisory stragglers in unchanged copy: *autre).* on the co-brokerage hint at
390 px, *marché* in the closed panel at 768/1440 px on 314, and *moment.* in the existing offers-unavailable alert at
390 px. Fixed during the critique: the listing offer line's date could break inside itself (*2026* alone on the
second line at 390 px, on 319's expired offer 8050) — the listing card's offer date now binds its spaces
(`tightDate`), as the #731 search cards do; the new refused, expired and sent summary dates bind theirs too.
Checked: every badge carries its word and the requested tone (*Refusé* neutral, *Expirée* warning, *En attente*
neutral, *Intéressé* success); the ended mandate shows no *Confirmer la visite*, *Ouvrir et transmettre* or
scheduling CTA and no visit countdown, while the visit title link, offer links and own search-mandate links remain;
the active mandate keeps the existing CTAs; another agent's card keeps its agent card and no mandate link;
the document order is the reading order at every width. Left standing: the brand findings and the pre-existing
advisory stragglers above. No new CSS, component, variant or token was added.

Assumptions. The ended mandate's history-neutral empty sentence is *Ce mandat s'est terminé sans proposition acceptée
ou refusée.*, chosen for this prototype to make no promise that the listing will appear for matching searches (to
approve). On an ended mandate a requested visit keeps its title link and *À confirmer* tag but shows neither
*Confirmer la visite* nor the *Il reste … pour confirmer* countdown — the countdown is read-only history's one
addition beyond the story's CTA list, so no dead-end promise is shown; the existing grouping labels stay as they are
for an ended mandate. A refused card reads `Refusé le <date>` from `answeredAt`, else `Envoyé le <date>`; an expired
one keeps `Envoyé le <date>, sans réponse`; refused and expired cards sort in *Terminés* newest answer first
(`answeredAt`, else `sentAt`). The section exists only for a LISTING mandate with `approvedAt` set and a listing;
its listing's status does not gate it, and #738 adds no *L'annonce* card, image, ownership or action on an ended
mandate (the listing activity line stays #737's own). A `CANCELLED` or `CLOSED` mandate reads its received offers so its cards carry their offer box; neither shows an
*Offres reçues* section (#958). A failed matches or mandates read leaves the section out on the server (the
prototype's existing no-section state); the failed offers/visits switches above cover the secondary reads. The
fixtures are synthetic (PRIV-19): 319 (cancelled mandate, listing 14, matches 19–24, offers 8050–8051), 314 (closed
mandate, listing 4025), 320 (cancelled before approval), search mandates 231–233 and the new cards on 203 are
synthetic names and numbers; `?proposals=none` and `?proposals=unanswered` are review switches, not routes. For the #737 integration, its listing activity line composes with this history: 319 (ended listing
mandate with cancelled listing 14) shows « 3 intéressés · 1 offre », while 320 has no listing and shows no line;
#737's own samples keep their activity states unchanged.

## To review #741 — the empty offer fragment leaves cards that cannot take an offer

Open `mandate.html?id=203&listing=published` (Emmanuel Tchoua's active rental listing 501) and look at *Suivi des
correspondances*: the interested clients **2041** (Sandrine Eboa, visit requested) and **2044** (another agent's
client, hosted visit) have no received offer and now show no offer fragment at all; the cards with a received offer
keep their filled fragment and CTA — **2033** with *Ouvrir et transmettre* only for its `WITH_AGENT` offer. On the
search side open `mandate.html?id=204`: the accepted match **9011** keeps the empty « Aucune offre » fragment with
*Faire une offre* (link to `offer/new.html?mandate=204&match=9011`), while `mandate.html?id=204&offers=under-offer`
shows no offer fragment on **9011** and no *Faire une offre* anywhere. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=203&listing=published` | Listing active (`APPROVED`): interested cards 2041 and 2044 (no received offer) show no offer fragment at all (no « Aucune offre », no box), the rest of each card unchanged (title, `Envoyé le …`, visit, co-brokerage, agent card); 2033 keeps offer 8010 *À transmettre* with *Ouvrir et transmettre*; 2071 keeps offer 8011 *Attente du propriétaire* (no CTA); 2061 keeps offer 8007 *Acceptée*; 2081 keeps offer 8012 *Refusée* (no CTA); non-interested, refused and expired cards show no offer fragment. |
| `mandate.html?id=203&listing=published&offers=under-offer` | Listing `UNDER_OFFER`: the same proposal history and actions, no empty offer fragment on 2041/2044, filled fragments unchanged. |
| `mandate.html?id=319` | `CANCELLED` listing, read-only history: accepted 19 (offer 8050 *Expirée*) and 20 (offer 8051 *À transmettre*) keep their filled fragments without a CTA; accepted 21 (another agent's client, no offer) shows no offer fragment; refused 22 shows none. |
| `mandate.html?id=314` | `CLOSED` listing: accepted 9020 keeps offer 8007 *Acceptée*; refused 4026 shows no offer fragment; no *Offres reçues* section (#958). |
| `mandate.html?id=204` | Approved search: 9011 (accepted, no offer) keeps the empty « Aucune offre » fragment with *Faire une offre* opening `offer/new.html?mandate=204&match=9011`; 9009 (closed offer 8006 *Refusée*) and 2975 (expired offer 8014 *Expirée*) keep filled fragments with *Faire une offre*; 9008, 9001, 9006 and 9004 keep filled fragments without a CTA; the #731 *Terminés* stayed cards keep filled fragments, with *Faire une offre* for 9012, 9013, 9015, 9016 and 9018 and none for 9014 and 9017. |
| `mandate.html?id=204&offers=under-offer` | Search `UNDER_OFFER`: the accepted match 9011 with no offer shows no offer fragment at all (no « Aucune offre », no *Faire une offre*); cards with an offer (9009, 9008, 9006, 9001, 2975, 9004 and the stayed cards) keep their filled fragments (number, badge, compact price, date) and none offers a new-offer CTA. |
| `mandate.html?id=204&matches=stayed-only` | #731 stayed cards only: filled fragments unchanged, the existing CTA rule (*Faire une offre* on refused/expired 9012, 9013, 9015, 9016, 9018; none on withdrawn 9014 or closed-by-acceptance 9017). |
| `mandate.html?id=204&matches=stayed-empty` | Live groups only; the stayed fixtures stay excluded and no empty offer fragment is added. |
| `mandate.html?id=204&matches=empty` | Existing empty state sentence (*Aucun bien correspondant : …*), no card, no offer fragment. |
| `mandate.html?id=203&listing=published&proposals=none` | Existing listing empty state sentence, no card, no offer fragment. |
| `mandate.html?id=204&offers=unavailable` | Failed offers read on the search: *Offres indisponibles* warning, cards without offer fragments (9011 never « Aucune offre »). |
| `mandate.html?id=203&listing=published&offers=unavailable` | Failed offers read on the listing: *Offres indisponibles* warning, the 13 cards stay without an offer box, never « Aucune offre ». |
| `mandate.html?id=317` | The #43-shaped stayed search: its only match 9317 keeps the filled offer 8040 *Expirée* with *Faire une offre*; no empty fragment. |
| `mandate.html?id=999` | Existing locked/denied view, unchanged. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) maps onboarding only and fixes the audience: field agents on Android phones, short French
sentences in the vouvoiement, whose core fear is being bypassed. The flow: the agent opens a mandate page and scans
*Suivi des correspondances* to see, per client or match, the next thing to do — confirm a visit, open and transmit a
received offer, or make an offer for an accepted search match. The risk points this story removes: an empty
« Aucune offre » box on a listing proposal card (where the listing's agent cannot make an offer) reads as a missing
or disabled action and steals card height from the visit and the received offer; an empty box with a *Faire une
offre* action on an under-offer search suggests an offer that is no longer allowed. The map owner should record this
mandate follow-up extension from this note.

States (UX-2). Default: approved search (`mandate.html?id=204`, with the empty fragment on 9011 and filled offers
including refused/expired/closed re-offerable ones), approved published listing (`mandate.html?id=203&listing=published`,
interested cards without offers hidden, received offers kept), under-offer search (`?offers=under-offer`), stayed
cards (`?matches=stayed-only`, filled fragments with the #731 CTA rule), ended/read-only listing history (`id=319`,
`id=314`). Empty: `?matches=empty` and `?proposals=none`; empty groups omitted. Error/unavailable:
`?offers=unavailable` on both mandates (warning shown, no offer fragment, never « Aucune offre »). Denied: the
existing locked view (`id=999`). Loading: none (the cards are server-rendered in production; the prototype keeps its
existing script-rendered baseline). Partial/unchanged: a failed visits read and the visit fragment (« Aucune
visite ») are untouched, as are non-accepted matches and sent, unanswered listing clients. Narrow: 390 px, then 768
and 1440 px.

Critique (UX-4). Rendered at 390×844, 768×1024 and 1440×900 on the states above with Playwright Chromium: no console
error, no horizontal scroll (`scrollWidth == clientWidth` on the page at every width and state), no card overflows
the viewport. `impeccable detect` on the rendered `mandate.html?id=203&listing=published`, `id=204` and
`id=204&offers=under-offer` at the three widths returns only the project-wide `overused-font` Montserrat finding
(DESIGN.md's brand face) and, at 390 px on the listing, the pre-existing `straggler` *autre).* in the unchanged
co-brokerage hint; no new finding. Checked: on the listing the visible page contains no « Aucune offre » and no
empty offer box (the four received-offer fragments remain, with *Ouvrir et transmettre* only on 2033); on the
approved search the single empty fragment and its *Faire une offre* remain (9011); on the under-offer search and on
the stayed cards there is no empty offer fragment and no new-offer CTA. Hidden offer boxes are not focusable and keep
no visible text; every visible offer link and CTA keeps its accessible name (*Ouvrir et transmettre l'offre n° …*,
*Faire une offre*), its reading order and its shipped focus ring; every badge still carries its word. The visit
fragment and the card's other blocks are unchanged, the `.match-fragment--empty` styling and tokens are reused and no
CSS, component, variant or token was added. Left standing: the project-wide Montserrat finding and the pre-existing
*autre).* straggler above.

Assumptions. The rule is the production condition the story records: the offer fragment renders when the card has an
offer, or when it has none and a new offer can be made (an approved search); on a listing mandate the signed-in
agent is always B and never has a new-offer action, so no offer means no fragment. A stayed card with no offer (the
#731 server read excludes those cards, so no fixture renders one) is guarded the same way. The prototype's
`?offers=under-offer` state is not saved in the session, so the match card's new-offer CTA now reads the switch as
`UNDER_OFFER` as well as a saved state; this only hides the CTA and the empty fragment. The fixture data are
synthetic (PRIV-19); no new fixtures are added. The visual render is the existing `.match__offer.match-fragment` in
both mandates; production renders the cards server-side, and this prototype's card templates remain its existing
script-rendered baseline.

## To review #732 — ended mandates stay 7 days on the home; the home's window becomes 7 days

Open `index.html` and scroll to *Mes mandats*: the five active cards, *Voir les 3 autres mandats*, then **Terminés**
(313 and 314 *Clôturé*, 311 *Annulé*). The static HTML carries the default *Terminés* cards, so the section works
without JavaScript; `initMandates` re-renders the group and switches the states. 316 (cancelled 8 days ago) and 315
(closed 20 days ago) render nowhere. One URL per state:

| URL | State |
|---|---|
| `index.html` | Default: active cards and fold unchanged, then *Terminés* (313, 314, 311), each linked to its mandate page with its neutral tag and close date, no listing or activity line, no control. |
| `index.html?mandates=ended-only` | No active card, *Terminés* only; no empty state. |
| `index.html?mandates=ended-empty` | Active cards and fold only; *Terminés* omitted. |
| `index.html?mandates=ended-unavailable` | The ended read failed: same as `ended-empty`, no banner. |
| `index.html?mandates=unavailable` | The active read failed: the warning *Vos mandats en cours ne peuvent pas être affichés pour le moment. Réessayez dans quelques instants.*, no active card, no empty state, *Terminés* still shown. |
| `index.html?mandates=empty` | Neither group: the empty sentence *Aucun mandat en cours : acceptez-en un pour le retrouver ici.* |
| `index.html` (*Offres*, *Visites*) | Intro *… restent visibles 7 jours après leur fin.*; *Terminées* now also lists 7010 (3 days ago); 7026 / 7027 (8 and 9 days ago) never show. |

Journey (UX-1). The module's journey map (revision 2026-10-11) maps onboarding only and fixes the audience: field
agents on Android phones, short French sentences in the vouvoiement, whose core fear is being bypassed — doing the work,
then losing the commission. The flow: the agent closes a deal on the mandate page (both sides become *Clôturé*) or
cancels a mandate, returns to the Espace agent, and today finds the mandate gone at once, while the deal's offer (#724)
and the visits (#726) stay. The risk points: *where did my mandate go?* — the outcome the agent just produced vanishes,
which reads as loss of control (answered by a week of *Terminés*, with the date it ended); mistaking an ended mandate
for work (answered by its place after the active cards and fold, its group title, the neutral tag in words and no
listing, activity line or control); and the triage counts drifting (the fold label stays on active mandates). One
window — 7 days — for offers, visits and mandates keeps the home's outcomes readable together. The map owner should
record this home extension from this note.

States (UX-2). Default (active + ended), ended-only, ended-empty, empty (neither), unavailable (active read failed,
warning, *Terminés* kept), failed ended read (*Terminés* omitted, no banner); loading: none (server-rendered page);
denied: an unverified agent still sees no *Mes mandats* section (unchanged). Narrow: 390 px, then 768 and 1440 px.
No-JS: the static default renders both groups and every card is a real link.

Critique (UX-4). Rendered at 390, 768 and 1440 px (Playwright Chromium) with no console error and no horizontal
scroll; `impeccable detect` on `index.html` returns the 34 baseline findings recorded under #726 (cramped
`.review__item` insets, the two `src`-less agent-photo placeholders, white on `primary` at 4.1:1 and Montserrat, both
DESIGN.md's brand choices) and nothing in *Mes mandats*, *Offres* or *Visites*. Checked: the ended tag always carries
its word; the name link covers the card with the shipped focus ring; at 390 px a long kind label (*Propriétaire ·
Appartement*) wraps the tag under the title, as the active cards already do; *Clôturé le 14 déc. 2026* stays on one
line. Left standing: the neutral status tag and the *Location* / *Vente* type tag are both outlined pills, so an ended
card carries two similar pills — it is the design system's neutral variant, as on #726's *Expirée*, and a quieter
ended card would need a variant the design system does not define (not raised: the story asks for the existing card).

Assumptions: `closedAt` on or after `now − 7 days`, inclusive; no `closedAt`, no card; ties sorted by id. The ended
card's date words follow the mandate page (*Clôturé le …* / *Annulé le …*), in the tenant date format with the year
(`formatShortDate`, production's `TenantFormatter`). The tag words are production's (*Clôturé*, *Annulé*); the
prototype's `STATUS_TAGS.CLOSED` (*Fermé*, used by its other pages) is left as it is. A failed active read keeps
*Terminés* because the two reads are separate. The fixtures are synthetic (PRIV-19).

## To review #731 — a closed listing's offered match stays 3 days on the mandate

Open `mandate.html?id=204` (Sandrine Eboa's signed rental search) and scroll to *Suivi des correspondances*: the
existing live groups are unchanged, then the read-only **Terminés (7)** group holds the stayed cards, newest ending
first. The mandate page is the prototype's existing script-rendered page (production renders the cards server-side,
without JavaScript; this prototype has no static card markup, as for its other states). One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=204` | Default: the 4 live groups unchanged (11 cards), then **Terminés (7)** — 9012 buyer-refused (listing 3061 cancelled, readable, *Faire une offre* CTA), 9016 buyer-stage expired (3065 rented, CTA), 9018 another agent's cancelled listing 5002 (unreadable fallback *Annonce n° 5002* + *un autre agent*, expired offer, CTA), 9013 owner-refused (3062 rented, CTA), 9014 withdrawn (3063 cancelled, no CTA), 9015 owner-stage expired (3064 cancelled, CTA), 9017 closed by another acceptance (3066 rented, no CTA). Each card shows the existing offer line with its badge, compact price and date; no *Planifier une visite*, no *Renvoyer le lien*, no *Envoyer*/*Écarter*. Activity line unchanged (*11 biens · 7 intéressés · 3 visites · 4 offres*). |
| `mandate.html?id=204&matches=stayed-only` | Only the **Terminés (7)** group; live groups hidden; section kept. |
| `mandate.html?id=204&matches=stayed-empty` | Live groups only; **Terminés** omitted; the excluded fixtures 9019 (no offer), 9021 (newest offer 8038 still open), 9022 (offer 8039 ended 4 days ago), 9023 (not accepted) render nowhere. |
| `mandate.html?id=204&matches=empty` | Existing empty state: *Aucun bien correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail.*; no card, no group. |
| `mandate.html?id=204&matches=partial` | Every stayed card renders with the unreadable-listing fallback: plain *Annonce n° <id>*, no facts, no fit, no listing link, offer line kept, the same *Faire une offre* CTA for refused/expired outcomes (absent on withdrawn/closed-by-acceptance); live cards unchanged. |
| `mandate.html?id=204&offers=unavailable` | Existing failed-offers state: *Offres indisponibles*, cards without offer lines (stayed cards still shown without their offer line), never an empty list. |
| `mandate.html?id=203&listing=published&visits=unavailable` | Existing listing-side visits-unavailable state, untouched. |
| `mandate.html?id=999` | Existing locked/denied view, untouched. |
| `offer/show.html?id=8031` … `8037` | Each stayed card's offer line opens its ended offer page in the same outcome (*Refusée par votre client*, *Refusée*, *Retirée*, *Expirée*, *Offre fermée*). |
| `mandate/visit.html?id=204` | Visit booking keeps only the live accepted matches (listings 501, 3050, 2975); no stayed closed listing is offered. |
| `offer/new.html?mandate=204&match=9012` | The stayed cards' *Faire une offre* destination (9012, 9013, 9015, 9016, 9018): the existing new-offer page, which on a no-longer-published listing renders the existing locked *Ce bien n'est plus publié* view — no new flow nor offer lifecycle change. |

Journey (UX-1). The module's journey map (revision 2026-10-11) maps onboarding only and fixes the audience: field
agents on Android phones, short French sentences in the vouvoiement, whose core fear is being bypassed. The flow:
the agent made an offer for a client on a match the client accepted; the listing was then cancelled or closed and the
offer ended (expired, refused, withdrawn, closed by another acceptance). The agent reopens the search mandate's
*Suivi des correspondances* to see where that property went. The risk points this story removes: the outcome vanishing
the day the listing leaves the market, so the agent cannot explain to the client what happened or which offer ended
when; mistaking the stayed card for live work (answered by the read-only *Terminés* group after the live groups, the
newest ending first, status badges in words, and no *Planifier une visite*, *Renvoyer le lien* or *Envoyer*/*Écarter*);
tapping *Faire une offre* on a refused or expired offer (answered by the existing CTA, whose destination is the
existing new-offer page — the locked *Ce bien n'est plus publié* view explains why no offer can be made on a listing
off the market, rather than a dead link or a silent refusal); and an unreadable listing dropping the card or leaving a
dead link (answered by the plain fallback identity *Annonce n° <id>*, no facts or fit, and the offer line kept). The
map owner should record this mandate-follow-up extension from this note.

States (UX-2). Default (live groups + *Terminés* with every ended outcome: expired buyer/owner stage, buyer-refused,
owner-refused, withdrawn, closed by another acceptance; readable and unreadable listings; the *Faire une offre* CTA
on refused and expired outcomes, absent on withdrawn and closed-by-acceptance), stayed-only, stayed-empty, empty,
partial/unreadable-listing fallback, existing offers-unavailable and visits-unavailable, existing locked/denied;
loading: none (server-rendered page); no-JS: the prototype's existing script-rendered baseline (production renders the
cards server-side, as above). Narrow: 390 px, then 768 and 1440 px. The read scoping is data: only an ACCEPTED match
whose listing left `PUBLISHED` and whose newest offer ended within the window stays; accepted with no offer, with a
still-open newest offer, with an ending older than the window, and every other match status are left out.

Critique (UX-4). Rendered at 390, 768 and 1440 px: no console error (only the prototype's favicon 404), no horizontal
scroll on any state (`scrollWidth == clientWidth` on the page and the section). `impeccable detect` returns only the
project-wide `overused-font` Montserrat finding (DESIGN.md's brand face) at every width, plus the pre-existing
`straggler` *e-mail.* in the unchanged empty-state sentence at 390 px. Fixed during the critique: the offer line's
date could break inside itself (`2026` alone on a line at 390 px, on 9015 and the pre-existing 9004/9008) — the
match card's offer date now binds its spaces (`tightDate`), as the #516/#724 dates did. Checked for the changed
CTAs: the shipped `.btn--secondary.btn--compact.match-fragment__cta` sits under the offer fragment below 640 px and in
the fragment's right-hand column from 640 px (no new CSS, component, variant or token); at 390/768/1440 px no
horizontal scroll with the CTA shown (9012, 9013, 9015, 9016, the unreadable 9018) and none on 9014/9017; keyboard
Tab order reaches it after the offer link, focus draws the shipped 2 px focus ring, Enter opens
`offer/new.html?mandate=204&match=9012` and the locked *Ce bien n'est plus publié* view; the CTA's existing secondary
tokens keep AA contrast, and its word *Faire une offre* is its label. Checked: every badge carries its word and its
existing tone; a stayed card's visible controls are the readable listing title link, the offer link, the CTA on
refused/expired outcomes and the *Pourquoi ce bien ?* disclosure — the unreadable card keeps the offer link and, on
its expired offer, the CTA (no dead listing link); the stay group keeps the shipped `.matches__group-title` /
`.assignments` markup; the document order is the reading order. Walked as Serge (one-handed phone: outcomes sit after
the live groups, the CTA on its own right-aligned row under the offer at 390 px), as Sam (heading *Terminés (7)*, real anchors, no
hidden action focusable) and as Casey (interrupted: the window holds the outcome for 3 days with no countdown; a
tap on *Faire une offre* lands on the existing explanation). Left standing: the brand findings above, the unchanged
empty-state straggler, and the *un autre agent* footer on the unreadable card, which is the existing co-brokerage
agent-card fallback. No new CSS, component, variant or token was added.

Assumptions. The window is `MATCH_ENDED_DAYS = 3` days, inclusive (`endedAt >= now − 3 days`), standing for the
server's configurable setting; `offerEndedAt` mirrors #724's `OfferStatuses.endedAt`: owner deadline for an
owner-stage expiry (else buyer deadline, `expiredAt`), decision date for a buyer refusal, `withdrawnAt` for a
withdrawal, owner answer or closure for an owner refusal, `closedAt` for a competing closure or an ended accepted
deal. A listing off the market is `CANCELLED`, `SOLD` or `RENTED`; `listingUnreadable` marks the another-agent
cancelled listing whose fallback identity is *Annonce n° 5002*, plain text, per the existing OfferViews/VisitCards
fallback wording. The read-only group label *Terminés* (like the home's ended mandates) and its place after the live
groups are proposed so a stayed card never sits in *À faire* or *En attente* where an action would be expected; the
*Disponibilité* fact is omitted on a stayed card because a closed listing is not *Libre maintenant*. The activity
line counts live matches and their offers only, so stayed cards do not inflate *biens*, *intéressés* or *offres*
(production's `SearchStatsView` should apply the same exclusion). On a stayed card the existing *Faire une offre* CTA
shows only for a newest offer that was refused (buyer or owner) or expired (buyer- or owner-stage), and stays absent
for withdrawn and closed-by-acceptance; its destination is the existing new-offer page (`offer/new.html?mandate=…&match=…`),
which on a no-longer-published listing renders the existing locked *Ce bien n'est plus publié* view — existing
behaviour, no new flow and no server/offer lifecycle change. A real re-offer on a closed listing would be a separate
story. The prototype's listing links for match listings open `listing.html`'s locked view unless the listing is a
sample in the session (existing prototype baseline); production opens the readable closed listing. `?matches=`
switches are review switches, not routes. Fixtures are synthetic (PRIV-19).

## To review #724 — ended offers stay 3 days on the home

| URL | State |
|---|---|
| `index.html` | Default: the 8 live cards, then 5 ended cards in *Reçues* and 7 in *Envoyées* covering every outcome; intro copy and count *20 offres à suivre*. |
| `index.html?offers=ended-only` | Ended-only: live cards hidden, the 12 ended cards remain in their groups (5 *Reçues*, 7 *Envoyées*), section and count *12 offres à suivre* remain. |
| `index.html?offers=empty` | Successful empty: no section and no count (unchanged). |
| `index.html?offers=unavailable` | Failed read: error alert *Les offres sont indisponibles pour le moment. Rechargez la page.*, no group, no count (unchanged). |

Journey (UX-1): the signed-in field agent on a phone, triaging the day's offers, must see what became of recently
ended offers — an expiry, a refusal, a withdrawal, a competing closure, a closed or fallen-through deal — and be able
to reopen the history without it disappearing at the deadline. The module journey map covers onboarding only; this
offer flow follows the approved PRD-001 prototype and the story's acceptance criteria (recorded for the map owner).
The emotional risk point is losing sight of an outcome the agent needs to act on or explain (*did it expire, was it
refused, did I withdraw it?*) and the *N offres à suivre* count drifting from what is shown.

States (UX-2): home default (8 live + 12 ended within the 3-day window, every outcome represented and ranked after
live cards), ended-only (`?offers=ended-only`), empty (`?offers=empty`), unavailable (`?offers=unavailable`), narrow
390 / tablet 768 / desktop 1440, and no-JS home (the static live and ended cards render without script). The
read scoping is data: *Reçues* carries only ended offers that reached the listing's agent (owner-stage expiry, owner
refusal, competing closure, ended accepted deal); buyer refusal, withdrawal and buyer-stage expiry stay in
*Envoyées*; own-inventory appears once in *Envoyées*; only endings within the 3-day window are shown.

Critique (UX-4): rendered at 390, 768 and 1440 px with no horizontal scroll, no console errors, keyboard focus order
unchanged and every pill carrying its word (not colour alone); all 12 ended cards link to an existing offer-page
state. `impeccable detect` returns only the project-wide standing findings (white on `primary` 4.12:1 and
Montserrat, both DESIGN.md's brand choices, and the pre-existing *fermeture.* straggler outside the offers section).
Fixed during the critique: the fall-through facts line's widowed *disponible* at 390 px, bound with a no-break space
(`plus&nbsp;disponible`); the intro copy's last word is bound (`leur&nbsp;fin.`). Assumptions: the copy names the
default 3-day configured window; the prototype's dates mirror the tenant's French short format and production uses
`TenantFormatter`; the fixtures are synthetic (PRIV-19).

## To review #743 — one section block: spacing, headings, empty state

The shared section contract (see `DESIGN.md` › *Sections*, proposed in the design note): `.section` has no margin,
padding or border; its `.section-list` container owns the `--space-5` gap; `> * + *` inside a section is `--space-3`;
`h2` = `--step-h3`, `h3` = `--step-h4` (Lora); no intro paragraph under an h2 by default; `.section-empty` is the one
light empty box. Review URLs:

| URL | What to see |
|---|---|
| `index.html` | One `.section-list` of six `.section` blocks (*Mandats proposés*, *Offres*, *Visites*, *Visites d'autres agents*, *Mes mandats*, *Mon profil*); the four removed intros are gone; *Mon profil* is hidden when complete (no gap, no separator). |
| `index.html?visits=empty` / `index.html?mandates=empty` | The converted `.section-empty` boxes (*Aucune visite prévue…*, *Aucun mandat en cours…*) at the bottom of their sections; hidden-only sections leave no gap. |
| `mandate.html?id=203` | One `.section-list` from the contact block through *Fin du mandat*; hidden sections collapse cleanly; `.mandate-panel` / `.section-head` untouched; a 3 rem gap between sections, no border-top. |
| `mandate.html?id=303&docs=none` | *Documents* `.section-empty` box with its two lines *Aucun document pour ce mandat.* / *Ajoutez la pièce d'identité…*. |
| `mandate.html?id=204&matches=empty` / `mandate.html?id=203&proposals=none` | The converted *Suivi des correspondances* empty boxes; `.match-fragment--empty` stays unchanged inside its card. |
| `offer/show.html?state=draft` / `offer/received.html?state=to-send` | The offer sheets as `.section` blocks in a `.section-list`; *Documents* empty box (*Aucun document transmis.* / *Aucun document annoncé.*) when there is no document. |
| `offer/new.html` | *Le bien* is a `.section` (h2 at section scale) in a `.section-list` inside the form; the fieldset legends keep their sub-block style. |
| `mandate/document.html` | *Données lues* and *Pages* as `.section` blocks in a `.section-list`; the delete danger zone is its own `.section-list`; *Renommer* keeps its place between them. |
| `listing.html?id=706` | The hidden agent section, the checklist and the hidden send section live in `.section.list` wrappers inside the page's `.stack`; a panel/alert between sections keeps the `.stack` rhythm. |
| `agent.html` / `agent-own.html` | The profile's sections (*Performance*, *Ses annonces*, *À propos*) in a `.section-list` below the hero; h2 at `--step-h3`, h3 at `--step-h4`, *Aucune activité* in the `.section-empty` box. |
| `login.html` | The *Rejoindre Ndopify* `.section` in a `.section-list`; the column step uses the `.stack` rhythm. |
| `performance.html?state=no-activity` | *Aucune activité* in `.section-empty` inside each performance card; the card h2 now follows the shared section scale. |

Journey (UX-1): the three apps share one audience-facing rule — a field agent (Partner Central), a signer (e-signature)
and a public visitor (ndopify-web) scanning a page between two taps. The journey map covers onboarding only; this
cross-app stylesheet change touches the section blocks of every page, so the risk point is losing orientation when a
page's blocks read at different weights (the *is this still the same block?* moment) or when an empty list looks like a
broken panel. One section label scale, one gap owned by the list, no separator and one quiet empty box answer both.

States (UX-2): default pages (all sections, hidden sections), empty (`?visits=empty`, `?mandates=empty`,
`?docs=none`, `?matches=empty`, `?proposals=none`, `performance.html?state=no-activity`), error/unavailable (the
existing alerts and unavailable states are untouched and keep their observable content), loading (none: server-rendered
pages), denied (`mandate.html` locked view, `offer/show.html` locked view), partial (hidden sections and hidden variant
blocks), narrow 390 / tablet 768 / desktop 1440, and no-JavaScript renders (the static markup is the default; hidden
sections are marked `hidden` in the HTML, never by script alone).

Critique (UX-4): `impeccable detect` on the modified templates returns only the standing project findings (the white
on `--primary` 4.12:1 brand exception, the Montserrat brand face, the existing cramped `.review__item` insets and
`<img>` placeholders). Browser renders at 390/768/1440 and the `scrollWidth == clientWidth` check could not run in this
worktree environment: Playwright's Chromium aborts at launch with `bootstrap_check_in org.chromium.Chromium.MachPortRendezvousServer`
and WebKit aborts (`Abort trap: 6`); `bir doctor` reports no browser inventory. The structural, selector and token
checks were run statically instead (see the design note in the gate report); the prototype approval is the point
where the render pass is confirmed on a machine with a working browser.

Assumptions: `.section-list` gap is `--space-5` (3 rem, the whole multiple of `--space-4` already defined), matching
the old effective separation of `.home-section` and the overridden agent `.section` (and web's in-page sections);
`.section-empty` inset is `--space-4` (1.5 rem) on `--color-surface-alt`, as `.assignments__empty` was. The nested
listing-verification sections of the served `listing.html` become a nested `.section-list` inside
`details.listing-verification` (#743 AC2); the v2 listing prototype keeps its one checklist section. The offer form's
and document page's blocks are aligned to `.section` / `.section-list` rather than recorded as exceptions. No copy
changed except the four removed home intros; fixtures remain synthetic (PRIV-19).

## To review #754 — short top back links, inline mandate toolbar on mobile

Every page's top back link now lets the arrow carry the back meaning: « ← Accueil », « ← Mandat », « ← Suivi des
correspondances », « ← Offres reçues », « ← Annonce », « ← Agent ». The mandate page's toolbar keeps « ← Accueil » and
« Modifier le mandat » on one line and vertically aligned at every width from 320 px up. Only the top back links
change: lower-page buttons, alert links, public-wizard and error-page buttons keep their wording, and each link
keeps its destination for its context (production's routes; the prototype's read-only listing now distinguishes the
match and home contexts with `?match=`, as production already does). One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=201` | Assigné (editable): « ← Accueil » to `index.html#mandates-title` beside « Modifier le mandat », both 44 px tall on one line, centred on the same axis and fitting inside the 288 px content width at 320 px. |
| `mandate.html?id=202` | En approbation (editable): the same inline toolbar. |
| `mandate.html?id=204` | Actif (not editable): « ← Accueil » alone, « Modifier le mandat » hidden. |
| `mandate.html?id=999` | Existing locked/denied view: « ← Accueil » alone; its alert link unchanged. |
| `visit.html?id=7010` | « ← Accueil » to `index.html#visits-title`; locked view `visit.html?id=999` keeps the same top link and its alert text. |
| `offer/show.html?id=8002` | « ← Mandat » to the search's match cards. An unknown offer (`offer/show.html?id=999`) repoints the top link to the Espace agent, so it reads « ← Accueil » like production's alert link. |
| `offer/new.html?mandate=204&match=9011` | « ← Suivi des correspondances » to mandate 204 `#matches-title`; the locked form (`?mandate=999&match=9001`) keeps its top label and its alert link « Retour à l'espace agent ». |
| `offer/received.html` | « ← Offres reçues » to mandate 203 `#proposals-title`. |
| `listing.html?id=706` | Own listing: « ← Mandat » to mandate 312. |
| `listing.html?id=5001` | Another agent's listing opened from the Espace agent (no match, no back path): « ← Accueil » to `index.html`. |
| `listing.html?id=5001&match=9009` | Opened from a match (the co-brokerage match card now carries `?match=`, as production's MatchViews link does): « ← Suivi des correspondances » to mandate 204 `#match-9009-title`. |
| `listing.html?id=5001&back=agent.html%3Fid%3D1001` | Opened from an agent profile: « ← Agent » to that profile; the profile's back link then reads « ← Annonce » to this listing. |
| `listing.html?id=999` / `listing.html?id=5002&back=…` | Locked / unavailable fallback: « ← Accueil » to `index.html#mandates-title`. |
| `listing/bien.html?id=706`, `listing/photos.html?id=706` (and the other section pages) | Loaded: « ← Annonce » to the listing; the lower buttons (`Annuler`, `Terminé`, `Retour à l'annonce`) keep their wording. |
| `listing/bien.html?id=999`, `listing/photos.html?id=999` | Locked / unavailable fallback: « ← Accueil » to `index.html#mandates-title`, alert unchanged. |
| `agent.html?id=1001` | No back path (Espace agent or account menu): « ← Accueil » to `index.html`; the missing-agent alert link stays « Retour à l'espace agent ». |
| `agent.html?id=1001&back=listing.html%3Fid%3D5001` | Opened from a listing: « ← Annonce » to that listing. |
| `telegram.html` | « ← Accueil » (the arrow added) to `index.html`. |
| `mandate/contract.html?id=201`, `mandate/co-brokerage.html?id=301`, `mandate/document.html?id=301&document=3103`, `mandate/document-new.html?id=301`, `mandate/edit.html?id=201`, `mandate/visit.html?id=204` | « ← Mandat » to the mandate (the document pages return to `#documents-title`); lower `Annuler`, alert links (`Revenir au mandat`, `Supprimez-en un`) unchanged. |

Journey (UX-1). The module's journey map (revision 2026-10-11) maps onboarding only and fixes the audience: field
agents on Android phones, short French sentences in the vouvoiement, whose core fear is being bypassed. The flow is
the agent moving between the Espace agent, a mandate, a visit, an offer, a listing, an agent profile and Telegram on a
one-handed phone. The risk points this story removes: on a phone the top back links repeat « Retour à … » and spend
width on words the arrow already carries; on the mandate page « Modifier le mandat » wraps under the back link and
the two controls do not share a vertical centre, so the toolbar reads as two rows and the edit action sits lower than
the way back; and a generic « ← Retour » hides where the link returns (answered by naming the origin in one word). The
map owner should record this navigation extension from this note.

States (UX-2). Default: each affected page with its shortened top back link (table above). Mandate editable state
(201, 202: both controls inline and vertically aligned at 320/390/768/1440 px) and non-editable/locked state (204,
999: back link alone). Listing contexts: own (706), other agent from the Espace agent (5001), from a match
(5001&match=9009), from an agent profile (5001&back=…); section and photos pages loaded (706) vs locked/unavailable
fallback (999, 5001 on a section page). Agent profile with and without back path; Telegram; mandate sub-pages. Empty,
loading, error and denied: no new state beyond the existing page mockups — the existing locked/denied views,
unavailable alerts and empty states are untouched, only the top back link follows the table; loading: none
(server-rendered pages); the prototype keeps its existing script-rendered baseline (production renders every label
server-side). Narrow: 320 px for the mandate toolbar, then 390, 768 and 1440 px, no horizontal scroll.

Critique (UX-4). Rendered with Playwright Chromium (headless shell, `--single-process`) at 390×844, 768×1024 and
1440×900, plus the mandate page at 320×720, with the real Montserrat 400/600 and Lora 700 fonts served from the
Google Fonts TTFs (the sandbox Chromium cannot resolve the host's DNS, so the font requests were fulfilled from the
downloaded files; `document.fonts` reports them loaded and CDP `CSS.getPlatformFontsForNode` reports
`Montserrat-SemiBold` on both toolbar items). Mandate toolbar at 320 px: content width 288 px; « ← Accueil » is
74.5 px wide and « Modifier le mandat » 163.3 px (`btn--secondary btn--compact`), with a 12 px minimum gap they need
249.8 px (38.2 px spare); both boxes are 44 px tall and share the same top and centre (y 89–133, centre 111) at 320,
390, 768 and 1440 px; the page scrolls nowhere (`scrollWidth == clientWidth` at every width); at 204 and 999 the
button is hidden and the toolbar shows « ← Accueil » alone with the same 56 px rhythm (44 px line + `--space-3`
margin). `scrollWidth == clientWidth`
on every URL in the table at 390 px (plus 768/1440 on mandate 201/204/999, listing 706/5001, section 706/999, agent
1001, telegram), and no page-script error is raised; the only console messages are pre-existing resource failures
outside this story (the five `listing-*.jpg` 404s on the photos sample and the slim-select CDN unreachable on
`mandate/edit.html`; Google Fonts is served locally for the render). `impeccable detect` on the rendered pages
at 390/768/1440 returns no new finding: only the project-wide white on `--primary` at 4.1:1 (DESIGN.md's brand token),
the pre-existing long-line finding on `agent.html` at 768/1440 (~90 characters on the existing profile copy), and
pre-existing `straggler` advisories in unchanged copy (*paie.*, *attendue.*, *propriétaire.*, *conversation.*,
*transaction.*, *vous.*, *l'original.*, *définitivement.*). Static `impeccable detect` on `mandate.html` returns the
same 16 baseline findings recorded under #743 (src-less images, cramped `.review__item` / `.status-tag` insets,
Montserrat). Checked: labels spelled exactly as in the story; links are real anchors with their 44 px target and the
shipped focus ring, the button keeps its anchor role, reading order and accessible name; the toolbar's
`flex-wrap: nowrap` keeps both controls on one line and `.page-toolbar .back-link { margin-bottom: 0 }` with the
toolbar's own `--space-3` bottom margin preserves the earlier spacing; lower-page buttons (*Retour*, *Retour à
l'annonce*, *Annuler*, *Terminé*) and alert links (*Retour à l'espace agent*, *Revenir au mandat*, *Supprimez-en un*)
are unchanged. Left standing: the project-wide brand finding and the pre-existing findings above.

Assumptions. The prototype mirrors production's label rules: another agent's read-only listing takes « ← Suivi des
correspondances » from `?match=`, « ← Agent » from a same-origin `?back=`, else « ← Accueil »; the prototype's own
listing keeps « ← Mandat »; the locked/unavailable fallback of the listing and section pages is « ← Accueil » to the
Espace agent's mandates section (production's template fallback); the co-brokerage match card now passes `?match=` so
the "from a match" context is reachable from `mandate.html?id=204`, as production's `MatchViews` already does. An
unknown offer (`offer/show.html?id=999`) repoints its top link to the Espace agent, so its label is « ← Accueil ».
The prototype-only pages without a production route in this story's list (`mandate/close.html`,
`mandate/customer-edit.html`, `agent-own.html`) are left unchanged. No new component, variant or token is added: the
toolbar reuses `.page-toolbar`, `.back-link`, `.btn--secondary.btn--compact` and the existing spacing tokens; the only
CSS added is `.page-toolbar`'s own bottom margin, `nowrap`, and the back link's zero bottom margin inside the toolbar.
Fixtures are synthetic (PRIV-19) and all states remain review switches / samples, not routes.

## To review #756 — confirming a visit lands on the mandate page with its confirmation flash

On `visit.html`'s REQUESTED panel, « Confirmer » still submits the visit's slot and type; on success it now leaves
the visit page for the visit's mandate page. Production redirects `POST /visits/{id}/schedule` (not `from=home`) to
`/mandates/{mandateId}` with the mandate page's existing top outcome flash (`MandateController.VISIT_OUTCOME`); this
prototype lands on `mandate.html?id=<mandateId>&visitConfirmed=<visitId>` and consumes the switch on the landing render
(`history.replaceState`), so a reload shows no flash. The flash is the existing `[data-mandate-flash]` alert
(`alert--success`, `role="status"`, `tabindex="-1"`, focused, success icon, `--color-success-*` tokens, existing
`home.css` rule) with one sentence, the same for an on-site and a video visit:

> **Visite confirmée : le client a reçu date, adresse et code par e-mail.**

It mirrors the mandate page's existing plan-visit flash (*Visite planifiée : le client a reçu par e-mail la date,
l'adresse et son code.*): 13 words, 69 characters, two lines at 390 px with Montserrat (`Visite confirmée : le client
a reçu` / `date, adresse et code par e-mail.`), one line at 768 and 1440 px, three lines at 320 px with no overflow.
The video visit carries no call instruction in the flash: the old visit-page flash's « À l'heure prévue, appelez le
client en vidéo sur WhatsApp depuis le bien. » stays on the visit page's CONFIRMED panel (reached from the card, which
reads *Visite vidéo* in *Suivi des correspondances*); repeating it would make the flash three lines at 390 px and
repeat a reminder the agent needs on the day, not at confirmation (*DESIGN.md* › *Message length (mobile first)*: one
sentence, no detail the agent does not need to act). The mandate page's `?visit=` plan-visit flash and its warning
and error flashes keep their wording.

| URL | State |
|---|---|
| `visit.html?id=7001` → « Confirmer » | Flow (on-site): lands on `mandate.html?id=204` with the success flash above the contact card; the visitConfirmed switch is gone from the URL. Match 9001's card in *Suivi des correspondances* reads *Confirmée*, *Sur place*, its slot; reloading shows no flash and keeps the confirmed card. |
| `visit.html?id=7019` → « Confirmer » | Flow (video): the same flash and landing on mandate 204; match 9006's card reads *Confirmée*, *Visite vidéo*. |
| `mandate.html?id=204&visitConfirmed=7001` | Review URL, on-site: the confirmation flash and match 9001's confirmed card (a cold URL seeds the confirmation at the requested slot when the visit is still requested; the URL drops the switch after showing). |
| `mandate.html?id=204&visitConfirmed=7019` | Review URL, video: the same flash and match 9006's *Visite vidéo* confirmed card. |
| `mandate.html?id=204` (or reload after any of the above) | One-time flash: no flash; the confirmed visit stays in its card. |
| `mandate.html?id=204&visit=9006` | Existing plan-visit booking flash, unchanged: *Visite planifiée le … : Sandrine Eboa a reçu la date, l'adresse et son code par e-mail.* |
| `visit.html?id=7001` → « Refuser la demande… » | Other visit actions unchanged: stays on `visit.html?id=7001` with *Demande refusée : le client est prévenu par e-mail.* |
| `index.html` → *Visites* → « Confirmer » on 7001 | Home inline confirmation (`from=home`) unchanged: stays on the home with *Visite confirmée* / *Sandrine Eboa, … Date, adresse et code envoyés au client.* (production still returns to `/#visits-title`). |
| `visit.html?id=7001` (REQUESTED panel) | Source state unchanged: the schedule form (day, time, type). A failed confirmation (invalid or unavailable slot, video visit without WhatsApp, moved-on visit, server failure) stays on this page with the existing warning or error flash — no new prototype state. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) maps onboarding only; its *Context that shapes every screen* fixes this story's audience: field
agents / démarcheurs on Android phones, short French sentences in the vouvoiement, whose **core fear is being
bypassed** — doing the visits, then losing the commission. The flow is the agent on the visit page (`visit.html`),
confirming a requested visit, then continuing on the visit's mandate page where the confirmed visit sits in *Suivi
des correspondances*. The map owner should record this visit-confirmation extension from this note. The emotional
risk points this story removes: the confirmation ending on a page that only repeats the finished state, with the
agent's next work elsewhere; doubt about whether the customer was e-mailed (the flash says the customer received the
date, address and code by e-mail); and a flash that would replay on reload. It adds no new risk: a failed or refused
confirmation stays on the visit page with its existing warning or error, and no call is made twice.

States (UX-2). Success on-site (7001) and success video (7019) with the same mandate flash and the confirmed visit
card (*Sur place* / *Visite vidéo*); default/no-flash mandate page (`mandate.html?id=204`); one-time flash consumed
on the landing render and absent on reload; narrow 320 px, 390 px, tablet 768 px and desktop 1440 px, no horizontal
scroll. Failed confirmations keep the existing visit-page warning/error flashes (no new state). Existing empty,
loading, error and denied/locked states of the visit and mandate pages (visit.html?id=999, mandate.html?id=999 and the
unavailable sections) are untouched. Loading: the simulated `Confirmation…` button state is unchanged; no skeleton,
since production pages are server-rendered. No-JavaScript path: production renders the redirect and the flash
server-side (`VisitController.schedule` → `/mandates/{mandateId}`, `MandateController.visitOutcome` → `outcomeText` /
`outcomeStyle` in the existing `data-mandate-flash` alert), so the flow and the one-time flash need no script; the
prototype's `?visitConfirmed=` switch is a review-only simulation, like the other v2 switches.

Critique (UX-4). Rendered with Playwright Chromium (headless shell, `--single-process`) at 390×844, 768×1024 and
1440×900, plus 320×720, with Montserrat 400/600 and Lora 700 served from the downloaded Google Fonts woff2 files (the
browser cannot resolve the font host; requests fulfilled locally, `document.fonts` reports them loaded). At 390 px
the alert is 351 px wide, its text column 269 px, the sentence wraps to two lines as above, sits above the contact
card, is focused (`tabindex="-1"`, `role="status"`, success tone `#155724` on `#f0fdf4`, ~8.3:1 contrast, success
icon); at 768 and 1440 px it is one line; at 320 px it wraps to three lines inside the alert. `scrollWidth ==
clientWidth` on every width and state, focus lands on the flash, no page-script error is raised, and the flow lands on
`mandate.html?id=204` with the `visitConfirmed` switch stripped and the confirmed visit in match 9001 / 9006's card.
Reload shows no flash; the home inline confirmation, refusing a visit and the mandate page's `?visit=` flash render
as before. Fixed during the critique: the first draft (*… le client a reçu par e-mail la date, l'adresse et son
code.*, 78 characters) wrapped to three lines at 390 px with Montserrat; it was shortened to 69 characters to meet
*Message length (mobile first)*'s two-line shape at 390 px while keeping what happened and what the customer
received. `impeccable detect` on `mandate.html` and `visit.html` returns only the standing project findings (src-less
`<img>` placeholders, cramped `.review__item` / `.listing-facts` / `.status-tag` insets, Montserrat, white on
`primary` 4.1:1) — none introduced by #756; the flash reuses the existing `.alert alert--success` tokens and spacing,
with no new component, variant, token, CSS or JavaScript file. Walked as Sam (keyboard / screen reader: the real
button submits, focus moves to the `role="status"` alert, the sentence carries the status in words), Casey (phone:
one-handed confirmation keeps the same form, the flash is readable in two lines at 390 px, and reload does not repeat
it) and Riley (a hand-edited or stale `?visitConfirmed=` with an unknown, foreign or non-confirmed visit shows no
flash; the switch is still dropped; a reload never replays it).

Assumptions. Production redirects to exactly `/mandates/{mandateId}` (no fragment) using the visit's `mandateId`
read before the schedule call; `MandateController.visitOutcome` words the new outcome with this approved sentence and
success tone, so the existing template renders it server-side with no template change. The wording is the same for
an on-site and a video visit and names *le client* as the mandate page's existing plan-visit flash does (the visit's
mandate is the client's search; on a sale search the page's party word is *l'acheteur*, as elsewhere in
`visitOutcome`). The video call reminder stays on the visit page's CONFIRMED panel; the flash does not carry it. The
prototype's `?visitConfirmed=<visitId>` review switch is not a production route: it seeds the confirmation at the
requested slot for a visit still REQUESTED and drops itself on the landing render; a flow click saves the agent's
chosen slot and type first. Failed confirmations keep today's visit-page flash and redirect unchanged; a stale or
unknown `visitConfirmed` shows nothing. Fixtures are synthetic (PRIV-19); no empty, loading or error state is added
because no new read, list or error path exists.

## To review #765 — the visit and offer back links return to the page the agent came from

The three pages a visit, an offer and a received offer are reached from two places — the Espace agent home and a
mandate page — and their top back link now follows that origin, before and after acting on the page. The origin is
carried as an encoded, same-origin `back` path on the page's URL (the convention of `listing.html` and `agent.html`):
`index.html%23visits-title` / `index.html%23home-offers-title` from the home, a `mandate.html` URL with its section
anchor from a mandate. On the page, a valid origin sets the short label and destination: « ← Accueil » for the home;
« ← Mandat » for a mandate on `visit.html` and `offer/show.html`; « ← Offres reçues » for a mandate on
`offer/received.html`. An absent, invalid, hand-edited or off-site value (a scheme, `//host`, a backslash, another
page) is ignored and the page keeps its existing default: visit « ← Accueil » to `index.html#visits-title`; offer
« ← Mandat » to the offer's mandate; received offer « ← Offres reçues » to the listing's mandate. No off-site URL or
script scheme is ever rendered in the link. The prototype's `back` value names the origin page relative to the
prototype root; an `offer/` page prefixes it with `../`. One URL per state:

| URL | State |
|---|---|
| `visit.html?id=7001&back=index.html%23visits-title` | Visit opened from the Espace agent home's *Visites*: « ← Accueil » to `index.html#visits-title` (44 px). Refuse, cancel, check-in (wrong or locked code), no-show, check-out and their confirmations keep it; the home's inline `from=home` confirmation is unchanged. |
| `visit.html?id=7001&back=mandate.html%3Fid%3D204%23matches-title` | Visit opened from mandate 204's match card (visits 7001, 7019, 7004 in *Suivi des correspondances*): « ← Mandat » to `mandate.html?id=204#matches-title`. « Refuser la demande… » opens in place and the outcome keeps the link; the agent-profile detour and *Réinitialiser* keep the origin; « Confirmer » still lands on `mandate.html?id=204` with the #756 flash and no `back` (unchanged). |
| `visit.html?id=7004&back=mandate.html%3Fid%3D204%23matches-title` | CONFIRMED visit: the danger-zone « Annuler la visite » link, confirmation and outcome keep « ← Mandat » to mandate 204. |
| `visit.html?id=7007&error=invalid&back=mandate.html%3Fid%3D204%23matches-title` | Wrong code (or submit `0000` on 7007): the check-in stays on the visit page with its error and keeps « ← Mandat ». |
| `visit.html?id=7007&error=locked&back=mandate.html%3Fid%3D204%23matches-title` | Locked code (5 tries): « ← Mandat » kept. |
| `visit.html?id=7008&back=mandate.html%3Fid%3D204%23matches-title` | CHECKED_IN (check-out form): « ← Mandat » kept; submitting the report keeps it. |
| `visit.html?id=7017&back=index.html%23visits-title` | NO_SHOW from the home: « ← Accueil » kept. |
| `visit.html?id=999&back=mandate.html%3Fid%3D204%23matches-title` | Locked/denied visit with an origin: « ← Mandat » to mandate 204. |
| `visit.html?id=999` | Locked/denied visit without an origin: the default « ← Accueil » to `index.html#visits-title`. |
| `visit.html?id=7001&back=https%3A%2F%2Fevil.example%2Fx` | Off-site origin ignored: default « ← Accueil » to `index.html#visits-title` (same for `javascript%3A…`, `%2F%2Fevil`, `listing.html%3Fid%3D706`, `mandate.html%3Fid%3Dabc`). |
| `offer/show.html?id=8002&back=index.html%23home-offers-title` | Draft offer opened from the home's *Offres*: « ← Accueil » to `../index.html#home-offers-title`; « Envoyer au client » opens its confirmation and its outcome (`?outcome=sent&back=…`) keeps the link. |
| `offer/show.html?id=8002&send=1&back=index.html%23home-offers-title` | In-page send confirmation: « ← Accueil »; its *Retour* keeps `back`. |
| `offer/show.html?id=8006&back=mandate.html%3Fid%3D204%23matches-title` | Offer opened from mandate 204's match card: « ← Mandat » to `../mandate.html?id=204#matches-title`. |
| `offer/show.html?state=with-b&withdraw=1&back=mandate.html%3Fid%3D204%23matches-title` | Withdraw confirmation and outcome keep « ← Mandat ». |
| `offer/show.html?id=8002&state=close-confirm&back=index.html%23home-offers-title` | Close confirmation and closed outcome (`?state=closed&flash=closed&back=…`) keep « ← Accueil ». |
| `offer/show.html?id=8002&state=sans-suite-form&back=mandate.html%3Fid%3D204%23matches-title` | Fall-through confirmation, its two validation re-renders (`sans-suite-form-error`, `sans-suite-form-too-long`) and its outcome (`?state=sans-suite&flash=sans-suite&back=…`) keep « ← Mandat ». |
| `offer/show.html?state=forward-confirm&back=index.html%23home-offers-title` | Forward confirmation: « ← Accueil »; its *Retour* and in-place outcome keep `back`. |
| `offer/show.html?id=8002&outcome=send-unpublished&back=index.html%23home-offers-title` | Refused send (warning flash with its link): « ← Accueil » kept. |
| `offer/show.html?id=8003&state=with-b&error=OFFER_NOT_OPEN&back=mandate.html%3Fid%3D204%23matches-title` | Refused action error: « ← Mandat » kept. |
| `offer/show.html?id=999&back=mandate.html%3Fid%3D204%23matches-title` | Unknown/locked offer with an origin: « ← Mandat » to mandate 204. |
| `offer/show.html?id=999` | Unknown/locked offer without an origin: the existing #754 fallback « ← Accueil » to `../index.html#mandates-title`. |
| `offer/show.html?id=8002&back=javascript%3Aalert(1)` | Script scheme ignored: default « ← Mandat » to `../mandate.html?id=204#matches-title`. |
| `offer/show.html?id=8002` → « Supprimer le brouillon » | Draft deletion unchanged: lands on `mandate.html?id=204` (the `offer=deleted` flash is consumed, no `back`). |
| `offer/received.html?id=8010&state=to-send&back=index.html%23home-offers-title` | Received offer opened from the home's *Offres*: « ← Accueil » to `../index.html#home-offers-title`; « Transmettre au propriétaire » lands on `?id=8010&state=with-owner&flash=forwarded&back=…`. |
| `offer/received.html?id=8010&state=to-send&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposals-title` | Received offer opened from mandate 203's proposal card: « ← Offres reçues » to `../mandate.html?id=203&listing=published#proposals-title`; transmitting keeps it. |
| `offer/received.html?id=8010&state=with-owner&flash=forwarded&back=index.html%23home-offers-title` | Transmitted outcome from the home: « ← Accueil » kept. |
| `offer/received.html?id=8010&state=forward-error&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposals-title` | Transmit error: « ← Offres reçues » kept. |
| `offer/received.html?id=8010&state=to-send&error=OFFER_NOT_WITH_AGENT&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposals-title` | Changed/moved-on offer error: « ← Offres reçues » kept. |
| `offer/received.html?id=8007&state=closed` | No origin on a closed listing: default « ← Offres reçues » to `../mandate.html?id=314#proposals-title` (#958; was `#offers-title`). |
| `offer/received.html?id=8011` | No origin: default « ← Offres reçues » to the listing's mandate `../mandate.html?id=203&listing=published#proposals-title` (#958). |
| `offer/received.html?id=999&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposals-title` | Unknown/locked received offer with an origin: « ← Offres reçues » to that mandate. |
| `offer/received.html?id=8011&back=https%3A%2F%2Fevil.example%2Fx` | Off-site origin ignored: default « ← Offres reçues » to mandate 203. |
| `index.html` | Entry links: *Visites* cards → `visit.html?id=…&back=index.html%23visits-title` (static HTML and script-rendered cards); *Offres* Reçues → `offer/received.html?back=index.html%23home-offers-title&state=…`; Envoyées → `offer/show.html?back=index.html%23home-offers-title&state=…` (or `?id=8003&status=…`). Empty and unavailable states carry no entry link and are unchanged. |
| `mandate.html?id=204` | Search entry links in *Suivi des correspondances*: match visits (e.g. `#match-9001`, `#match-9006`) → `visit.html?id=…&back=mandate.html%3Fid%3D204%23matches-title`; offer lines (e.g. 8001, 8002, 8006) → `offer/show.html?id=…&back=mandate.html%3Fid%3D204%23matches-title`. |
| `mandate.html?id=203&listing=published` | Listing entry links: proposal visits (7301, 7302) and received offers (8010, 8012, 8011, 8007) including *Ouvrir et transmettre* → `back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposals-title`. |
| `mandate.html?id=203&listing=published&offers=under-offer` | Under-offer notice's *Suivre l'offre…* → `offer/received.html?id=8010&state=approved&back=mandate.html%3Fid%3D203%26listing%3Dpublished%26offers%3Dunder-offer%23proposals-title`. |
| `mandate.html?id=204&offers=under-offer` | Under-offer notice's *Suivre l'offre…* → `offer/show.html?id=8001&state=accepted&back=mandate.html%3Fid%3D204%26offers%3Dunder-offer%23matches-title`. |
| `mandate.html?id=314` | Closed listing's entry links (#958: no *Offres reçues* list): the card 9020's offer line → `offer/show.html?id=8007&back=mandate.html%3Fid%3D314%23proposal-9020-title`; the closed-deal offer link above the contact card → `offer/received.html?id=8007&state=closed&back=mandate.html%3Fid%3D314`. |
| `mandate.html?id=313&state=closed` / `mandate.html?id=304&state=closed-sale` | Closed-deal offer links carry `back=mandate.html%3Fid%3D313%26state%3Dclosed` / `back=mandate.html%3Fid%3D304%26state%3Dclosed-sale`. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) maps onboarding only; its *Context that shapes every screen* fixes the audience: field agents /
démarcheurs on Android phones, short French sentences in the vouvoiement, whose core fear is being bypassed and who
work between two entry points — the Espace agent home and a mandate page. The flow: the agent opens a visit, an offer
or a received offer from the home's *Visites* / *Offres* section or from a mandate's *Suivi des correspondances*,
opens an in-page confirmation or submits an action, reads its outcome and goes
back to where they came from. The risk points this story removes: a back link that always leads to the fixed place
sends an agent who opened a card from the other entry point to a different list than the one they left, so they must
find their card again (answered by the origin label and destination); acting on the page (opening a confirmation or
returning with an outcome) drops or rewrites that origin (answered by carrying `back` on every confirmation link,
self-navigation and post-redirect outcome, with the existing default when there is none); and a client-supplied
`back` value turning the back link into an open redirect or a script link (answered by same-origin validation and the
page's fallback). The map owner should record this navigation extension from this note.

States (UX-2). Default with both origins on each of the three pages (visit from home and from a mandate; offer from
home and from a mandate; received offer from home and from a mandate); after actions: visit refuse/cancel/no-show/
check-in/check-out outcomes, wrong and locked code, confirmed-visit landing on the mandate (#756 unchanged); offer
send, forward, withdraw, close and fall-through confirmations and outcomes, send blocked and refused-action errors,
fall-through validation re-renders, draft deletion to the mandate (unchanged); received transmit outcome, transmit
error and changed/moved-on offer; fallback with no origin, invalid, hand-edited or off-site value; denied/locked
(`visit.html?id=999`, `offer/show.html?id=999`, `offer/received.html?id=999`, with and without an origin); empty
(no new list: the home's and mandates' empty states carry no entry link and their back links are unchanged); partial
(visit unavailable listing/images and offer unavailable listing keep the same top back link); loading: none (the
pages are server-rendered; production renders the back link server-side, and the prototype's script sets it from
`?back=` on load); narrow 320 px, 390 px, tablet 768 px and desktop 1440 px. No-JavaScript: production renders the
label and href from the server-validated `back`; the prototype's static HTML carries each page's default link and its
script follows a valid `?back=`. Narrow: 320 px first, then 390, 768 and 1440 px, no horizontal scroll on the changed
pages.

Critique (UX-4). Rendered with Playwright Chromium (headless shell, `--single-process`) at 390×844, 768×1024 and
1440×900, plus 320×720, with the real Montserrat 400/600 and Lora 700 fonts served from downloaded woff2 files (the
sandbox browser cannot resolve the Google Fonts host, so the requests were fulfilled locally; `document.fonts`
reports 3 faces loaded). 112 state × width checks on the three changed pages (28 states from the table above at 320,
390, 768 and 1440 px): no console error, no failed HTTP request, `scrollWidth == clientWidth` everywhere, the top
back link is present with the expected label and href and is 44 px tall, and at 320 px its labels fit one line
(« ← Accueil » 79 px, « ← Mandat » 82 px, « ← Offres reçues » 128 px). Entry pages: `index.html`, `mandate.html?id=204`
and `mandate.html?id=314` have no horizontal scroll at 390, 768 and 1440 px and also fit 320 px; the untouched
`mandate.html?id=203&listing=published` is 4 px wider than the viewport at 320 px (`scrollWidth` 324 vs 320), a
pre-existing overflow on that page whose only change here is the `back` value of its links (recorded, not
introduced). `impeccable detect` on the rendered `visit.html` (from a mandate), `offer/show.html` (from the home) and
`offer/received.html` (from the home) at 390, 768 and 1440 px returns only the project-wide white on `primary`
(#1d7edf) at 4.1:1 (DESIGN.md's brand button token) and, at 390 px on `visit.html`, the pre-existing `straggler`
"adapter." advisory in unchanged copy; no new finding. Static `impeccable detect` on the changed HTML files returns
the baseline findings already recorded (cramped `.review__item` / `.listing-facts` insets, `tight-leading` 1.25× on
existing copy, Montserrat `overused-font`, white on `primary` 4.1:1, one `design-system-color` advisory on `visit.html`'s
existing field background); left standing, none from the top back link. Checked: labels spelled exactly as in the
story; each link is the same first anchor with its 44 px target, shipped focus ring and reading order; every entry
link from the home (static and script-rendered) and from the mandate page (visit fragments, offer lines, proposal
received-offer cards and *Ouvrir et transmettre*, closed-deal offer link, under-offer and closed-deal links)
carries the encoded origin, and following it lands on a page whose top back link returns to the block the agent
left; invalid and off-site values (`https://`, `javascript:`, `//host`, `data:`, `../..`, another page,
`mandate.html?id=abc`) render the page's default and never an off-site or script href; locked and unknown views keep
their top link (a valid origin wins, else the #754 fallback). Walked as Sam (keyboard / screen reader: the top back
link stays the first focusable element with its name « ← Accueil » / « ← Mandat » / « ← Offres reçues » and arrow),
Serge (one-handed phone: a 44 px target, labels fit at 320 px, and the same link stays after every action without an
extra tap), Casey (interrupted: the origin survives in-page confirmations, in-place outcomes and post-redirect
results, and reloads show the same link) and Riley (a hand-edited or foreign `back` falls back to the default; no
open redirect or script scheme). Left standing: the project-wide white on `primary` and Montserrat brand findings,
the pre-existing static findings above, and the 4 px overflow of `mandate.html?id=203&listing=published` at 320 px.

Assumptions. The prototype's `back` value names the origin page relative to the prototype root (`index.html#…` or
`mandate.html?id=…#…`, URL-encoded in the query); a page under `offer/` prefixes it with `../` when applying it,
where production's equivalent paths are root-absolute (`/#home-offers-title`, `/#visits-title`,
`/mandates/{id}#…`). Besides the same-origin checks (no scheme, no protocol-relative host, no backslash), a value must
name one of the two origin shapes — the Espace agent home with no query and an optional section anchor, or a mandate
page with a numeric `id` and optional review switches and anchor; anything else (including a same-origin path to
another page or a hand-edited value) is treated as an invalid origin and falls back to the page's default. The
mandate origin keeps the page's current review switches (`listing=published`, `offers=under-offer`, `state=closed`,
`matches=…`), minus the one-shot outcomes the mandate page consumes on arrival (`outcome`, `saved`, `coBrokerage`,
`customer`, `visit`, `visitConfirmed`, `closed`, `offer`), so a return shows the same prototype state; its anchor is
`#matches-title` on a search and `#proposals-title` on a listing (visits, received offers and the closed listing's
card, #958), and none for a closed-deal offer link. Defaults stay the pages' existing ones: visit
« ← Accueil » to `index.html#visits-title`; offer « ← Mandat » to the reader's mandate as before; received offer
« ← Offres reçues » to the offer's listing mandate (`203` published for 8010–8012, `301` published for the sale 8021,
`#proposals-title` without `listing=published` for a closed listing such as 314), with the static markup keeping 203's
render for no JavaScript. The prototype's locked/unknown offer keeps its top link (production renders none there):
a valid origin wins, otherwise the #754 fallback « ← Accueil » to the Espace agent's mandates; locked/denied visits
and received offers keep their top link the same way. The visit page's agent-profile detour and its prototype reset
button keep the origin; the prototype's *Autres visites (prototype)* switcher links are unchanged. #756's confirmed
visit redirect (no `back`) and the home's inline `from=home` confirmation, and deleting a draft to the mandate (no
`back`), are unchanged. Pre-existing and out of scope: the home's sent cards `?state=draft` and
`?state=awaiting-buyer` have no matching `?state=` alias in this prototype's offer page on `main` and already open
*Offre introuvable* (their links now carry the home origin, and that view returns to the home's *Offres*); review
URLs use `?id=8002` / `?id=8003`. Production renders the top back link server-side; the prototype's script updates
the existing anchor from `?back=` (a `data-back-link` hook added to `visit.html`'s top link only). No new component,
variant, token, CSS or JavaScript file; no new data (fixtures are synthetic, PRIV-19).

## To review #779 — an ended listing mandate's received offer opens read-only

Open `mandate.html?id=319` (cancelled listing mandate approved before cancellation, listing 14 cancelled) and
follow offer 8051's link in *Suivi des correspondances*: it opens the received-offer page read-only instead of
*Cette offre n'est pas disponible*. `mandate.html?id=314` opens offer 8007 the same way; `mandate.html?id=320`
(cancelled before approval) still has no *Suivi des correspondances* section and no link.
`mandate.html?id=203&listing=published` keeps *Ouvrir et transmettre* on offer 8010, and the active received-offer
page keeps *Transmettre au propriétaire*. The top back link keeps #765's origin: from a mandate's history it reads
« ← Offres reçues » to `mandate.html?id=<id>#proposals-title` (the closed listing included, #958); from
the Espace agent home's *Offres* it reads « ← Accueil » to `index.html#home-offers-title`. One URL per state:

| URL | State |
|---|---|
| `offer/received.html?id=8010&state=to-send&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposals-title` | Active (`APPROVED`), `WITH_AGENT` offer 8010: unchanged *Offre à transmettre*, *Transmettre au propriétaire* present, tag *À transmettre* (`warning`), back « ← Offres reçues ». |
| `offer/received.html?id=8010&state=to-send&back=index.html%23home-offers-title` | The same active offer opened from the home's *Offres*: *Transmettre au propriétaire* present, back « ← Accueil ». |
| `offer/received.html?id=8010&state=approved&back=mandate.html%3Fid%3D203%26listing%3Dpublished%26offers%3Dunder-offer%23proposals-title` | Active `UNDER_OFFER` mandate, approved offer: unchanged *Votre propriétaire a accepté*, *Voir l'annonce sous offre*, no action. |
| `offer/received.html?id=8051&state=to-send&back=mandate.html%3Fid%3D319%23proposals-title` | Ended `CANCELLED` mandate 319, offer 8051 from *Suivi des correspondances*: read-only, tag *Non transmise* (`neutral`), panel *Offre non transmise*, *Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre propriétaire.*, **no Transmettre**, parties, terms, documents, *L'annonce* and dates missing nothing; back « ← Offres reçues » to `mandate.html?id=319#proposals-title`. |
| `offer/received.html?id=8051&status=WITH_AGENT&back=mandate.html%3Fid%3D319%23proposals-title` | Same ended `with-agent` state reached by `?status=WITH_AGENT`: the same read-only panel and copy (no action). |
| `offer/received.html?id=8051&state=to-send-own&back=index.html%23home-offers-title` | The same ended `to-send-own` alias opened from the home's *Offres*: same copy, back « ← Accueil » to `index.html#home-offers-title`. |
| `offer/received.html?id=8052&state=to-send-own&back=mandate.html%3Fid%3D321%23proposals-title` | Ended sale (`LISTING · SALE` mandate 321), own-inventory offer 8052: *Offre non transmise*, *Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre vendeur.*, two parties (both agents omitted), no action. |
| `offer/received.html?id=8050&state=expired&back=mandate.html%3Fid%3D319%23proposals-title` | Ended mandate 319, expired offer 8050 from *Suivi des correspondances*: tag *Expirée* (`warning`), *Délai dépassé*, *Votre propriétaire n'a pas répondu avant la fin du délai.*, transmission and missed deadline dates, no action. |
| `offer/received.html?id=8051&state=with-owner&back=mandate.html%3Fid%3D319%23proposals-title` | Ended mandate 319, offer with the owner: tag *Transmise* (`info`), *Offre transmise*, *Le mandat s'est terminé avant la réponse de votre propriétaire.*, date row *Échéance de réponse* (date kept), no action. |
| `offer/received.html?id=8052&state=with-owner-sale&back=mandate.html%3Fid%3D321%23proposals-title` | The sale's ended with-owner state: tag *Transmise* (`info`), *Offre transmise*, *Le mandat s'est terminé avant la réponse de votre vendeur.*, *Échéance de réponse*, no action. |
| `offer/received.html?id=8051&state=approved&back=mandate.html%3Fid%3D319%23proposals-title` | Ended mandate 319, owner-approved offer: tag *Acceptée* (`success`), *Offre acceptée*, *Le mandat s'est terminé après l'acceptation du propriétaire.*, link *Voir l'annonce* (not *sous offre*), transmission/approval dates, no action. |
| `offer/received.html?id=8007&state=approved&back=mandate.html%3Fid%3D314%23proposals-title` | Closed mandate 314, offer 8007 opened from its *Suivi des correspondances* card: read-only *Offre acceptée* wording above, *Voir l'annonce*, no action; back « ← Offres reçues » to `mandate.html?id=314#proposals-title`. |
| `offer/received.html?id=8051&state=refused&back=mandate.html%3Fid%3D319%23proposals-title` | Ended mandate 319, owner-refused offer: tag *Refusée* (`neutral`), *Refus du propriétaire*, *L'agent de l'acheteur a été prévenu de ce refus.*, refusal date/reason/*Précisions*, no action. |
| `offer/received.html?id=8007&state=closed` | Closed mandate 314, offer 8007 without a valid origin: tag *Clôturée* (`success`), *Location conclue*, *Le mandat d'annonce a été clôturé le … et l'annonce retirée du marché.*, full closing rent and both approval dates, no action (closed state already past/neutral, unchanged); default back « ← Offres reçues » to `../mandate.html?id=314#proposals-title` (#958). |
| `offer/received.html?id=8052&state=closed-sale&back=mandate.html%3Fid%3D321%23proposals-title` | Closed sale mandate 321, offer 8052: tag *Clôturée* (`success`), *Vente conclue*, *Le mandat d'annonce a été clôturé le … et l'annonce retirée du marché.*, closing price `230 000 000 FCFA`, buyer/seller approval dates, no action. |
| `offer/received.html?id=8051&state=sans-suite&back=mandate.html%3Fid%3D319%23proposals-title` | Ended mandate 319, fallen-through offer: tag *Annulée* (`error`), *Sans suite*, *L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé.*, declaration date, reason and *Précisions*, no action. |
| `offer/received.html?id=8051&state=to-send&listing=unavailable&back=mandate.html%3Fid%3D319%23proposals-title` | Failed listing read: *L'annonce* reads *L'annonce n'est pas disponible pour le moment.* while the read-only offer stays readable (no action). |
| `offer/received.html?id=8051&mandate=203` | Denied — another mandate's offer: *Cette offre n'est pas disponible / Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise.*, no offer data, back to mandate 203. |
| `offer/received.html?id=8051&mandate=320` | Denied — mandate 320 cancelled before approval (also `mandate.html?id=320`, no section and no link): the same denied view, no offer data. |
| `offer/received.html?id=999` | Existing unknown/locked received offer, unchanged. |
| `mandate.html?id=319`, `mandate.html?id=314`, `mandate.html?id=203&listing=published`, `index.html` | Entry pages: 319's proposal cards link offers 8050/8051 with `back=…#proposals-title` and no CTA; 314's card link 8007 with `state=approved` and no *Offres reçues* section (#958); 203 keeps *Ouvrir et transmettre* on 8010; the home's *Offres* cards keep their received-offer links and home origin. |

Exact French copy on an ended listing mandate (the active copy above it is unchanged; tags are unchanged unless
named; sale states say *vendeur* wherever the rental says *propriétaire*):

| State | Tag | Panel title | Panel body | Recorded fact reworded |
|---|---|---|---|---|
| `to-send`, `to-send-own`, `with-agent` (`WITH_AGENT`) | *Non transmise* (`neutral`) | *Offre non transmise* | *Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre propriétaire.* (*à votre vendeur.*) | No *Transmettre au propriétaire*; no *Réponse attendue* promise. |
| `with-owner`, `with-owner-sale` (`WITH_OWNER`) | *Transmise* (`info`) | *Offre transmise* | *Le mandat s'est terminé avant la réponse de votre propriétaire.* (*votre vendeur.*) | *Échéance de réponse* + the kept date (was *Réponse attendue avant*). |
| `expired` (`EXPIRED`) | *Expirée* (`warning`, unchanged) | *Délai dépassé* | *Votre propriétaire n'a pas répondu avant la fin du délai.* (*Votre vendeur…*) | *Transmise au propriétaire* and *Délai dépassé le* dates unchanged. |
| `approved` (`OWNER_APPROVED`, not closed) | *Acceptée* (`success`, unchanged) | *Offre acceptée* | *Le mandat s'est terminé après l'acceptation du propriétaire.* (*du vendeur.*) | Link *Voir l'annonce* (was *Voir l'annonce sous offre*); approval date kept. |
| `refused` (`OWNER_REFUSED`) | *Refusée* (`neutral`, unchanged) | *Refus du propriétaire* (*Refus du vendeur*; relayed: *Refus relayé*) | *L'agent de l'acheteur a été prévenu de ce refus.* (relayed: *Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en a été prévenu.*) | Refusal date, reason and *Précisions* unchanged. |
| `closed-by-acceptance` (`CLOSED_BY_ACCEPTANCE`, extra) | *Refusée* (`neutral`, unchanged) | *Offre fermée* | *Votre propriétaire avait accepté une autre offre : cette offre a été fermée par cette acceptation.* (*Votre vendeur…*) | Close date and reason row unchanged. |
| `closed` / `closed-sale` (deal closed) | *Clôturée* (`success`, unchanged) | *Location conclue* / *Vente conclue* | *Le mandat d'annonce a été clôturé le <date> et l'annonce retirée du marché.* (unchanged; already past/neutral on a closed mandate) | Closing price, both approval dates and close date unchanged. |
| `sans-suite` (fallen through) | *Annulée* (`error`, unchanged) | *Sans suite* | *L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé.* | Declaration date, reason and *Précisions* unchanged. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) maps onboarding only and fixes the audience: field agents on Android phones, short French
sentences in the vouvoiement, whose core fear is being bypassed. The flow this story serves: agent B opens an offer
received on a listing mandate from either the Espace agent home's *Offres* or the mandate's *Suivi des
correspondances* — today on a cancelled or closed listing mandate, to read what the buyer offered and what the owner
answered. The risk points this story removes: the history link opening *Cette offre n'est pas disponible* while the
home path opens the same offer (answered by reading the shared listing-mandate rule and rendering the offer
read-only from both origins); being invited to tap *Transmettre au propriétaire* on an ended mandate where the
server refuses it (answered by no action at all, for `WITH_AGENT` too); reading present-tense promises that are no
longer true — an owner's answer still awaited, a listing still *sous offre*, both mandates active again after a
fall-through, or a deadline still open (answered by the past/neutral per-state copy, the *Échéance de réponse* row
and *Voir l'annonce*); and private data leaking on a denied view (answered by the existing denied view with no offer
data for another mandate's offer or a mandate cancelled before approval). The map owner should record this
received-offer read-only extension from this note.

States (UX-2). Default active (`APPROVED`) with a `WITH_AGENT` offer and its *Transmettre au propriétaire* action,
from the mandate and from the home; active `UNDER_OFFER` / approved unchanged; ended `CANCELLED` approved before
cancellation (319, offers 8050/8051) and ended `CLOSED` (314, offer 8007; 321 sale, offer 8052) read-only in every
route state — `to-send`, `to-send-own`, `with-agent`, `with-owner`, `expired`, `approved`, `refused`, `closed`,
`closed-sale`, `sans-suite` (and `closed-by-acceptance` as an extra); empty: none on this page (the
cancelled-before-approval 320 has no history section or link); unavailable: failed listing read
(`?listing=unavailable`); error/unavailable of the required read and denied: existing locked/denied view (another
mandate's offer, cancelled before approval, unknown offer); loading: none (server-rendered page, no spinner or
skeleton added); narrow: 390 px first, then 768 and 1440 px (320 px checked too). No-JavaScript: production renders
the read-only state server-side; the prototype keeps its existing script-rendered baseline, and the static markup
is the active sample.

Critique (UX-4). Rendered with Playwright Chromium (headless shell, `--single-process`) at 390×844, 768×1024 and
1440×900 with the real Montserrat 400/600 and Lora 700 woff2 served locally (the sandbox browser cannot resolve the
Google Fonts host; `document.fonts` reports all three loaded): 23 URLs × 3 widths (active to-send and with-owner;
cancelled 319's to-send, home-origin to-send, with-owner, expired, approved, refused, closed-by-acceptance and
sans-suite; closed 314's closed and approved; closed sale 321's closed-sale, with-owner-sale and own-inventory
to-send; the unavailable listing; the two denied states; `mandate.html?id=319`, `314`, `320`,
`203&listing=published`; `index.html`), plus the switch/origin samples (`?status=WITH_AGENT`, `to-send-own` from
the home, `?id=999`) checked at 390 px in the same final pass: no console or page error, no failed local request,
`scrollWidth == clientWidth`, no child overflowing the viewport, one visible `h1` per view, the 44 px top back link
present with its origin label and href, the ended states expose no button or link to transmit, the active state
keeps *Transmettre au propriétaire*, and keyboard focus order is the reading order (skip link, header brand, account
menu, back link, then the page's links). `impeccable detect` on the
rendered pages at all three widths returns only pre-existing findings outside the new ended copy or the project-wide
brand token: white on `primary` at 4.1:1 on the active *Transmettre au propriétaire* and the home's primary
buttons (DESIGN.md's brand colour, no fix without a brand change); the pre-existing *attendue.* straggler on the
unchanged active `with-owner` panel at 390 px and *d'offres.* on active `approved` at 768/1440 px; the pre-existing
*marché* straggler on `mandate.html?id=314` at 768 px; and the existing date-row straggler of the
`closed-by-acceptance` state (not in the story's required state list). Fixed during the critique: the first copy
drafts left a single-word last line at 390 px on `with-owner`, `approved`, `refused` and `sans-suite` (and `fin.`
at 768/1440 px on `sans-suite`) — the French copy above was tightened and re-tested green at the three widths; the
state-alert SVG icons never changed because `.hidden` does not reflect on SVG elements (every alert showed the
check icon) — they now toggle the `hidden` attribute and the existing close icon was added for error panels, so
info/warning/error states carry their own icon; and the prototype's active `?state=approved` sample crashed on a
missing transit date — the date row now falls back to the buyer's approval/submission date, so the active page
renders its unchanged approved copy. Left standing: the project-wide white-on-primary contrast and the pre-existing
advisories listed above. No new component, variant, token or CSS was added.

Assumptions. The exact French read-only copy above is proposed for the user's approval (the user chose reworded
per-state wording, distinct per state, past/neutral, and chose to keep the recorded facts reworded rather than
hide them: *Échéance de réponse* and *Voir l'annonce*). `?mandate=<id>` and `?listing=unavailable` are review
switches, not routes; `?status=` already exists. A `CANCELLED` mandate with `approvedAt == null` is denied and
`mandate.html?id=320` shows no section or link; a `CLOSED` / `CANCELLED` mandate with a listing is ended regardless
of the listing's status. The deal-closed `closed` / `closed-sale` copy is unchanged because it is already past and
true on a closed mandate. Fixtures 321 and 8052 are synthetic (PRIV-19), closed 20 days ago so they add no card to
the home's active or 7-day *Terminés* groups; the prototype's *L'annonce* facts remain the existing static sample
(unchanged), with the unavailable sentence shown by `?listing=unavailable`. No production template, controller,
DTO, server rule or migration is changed by this prototype note.

## To review #803 — the agent profile's WhatsApp action and section headings

The agent profile (`agent.html`, and `agent-own.html` for the signed-in agent's own profile) changes three things and
nothing else: the header's WhatsApp action reads « WhatsApp » and sits in the identity column (column 2, beside the
avatar), below the sector chips — full width of that column on mobile, left-aligned at its natural width from 640 px;
the performance heading reads « Performance » for a peer and for oneself (its unavailable state included); and the
listings heading reads « Annonces » (listings present or unavailable; the section stays absent after an empty
successful read), now with a 12 px gap between the heading and the first listing card (`--space-3`, the section
rhythm). One URL per state:

| URL | State |
|---|---|
| `agent.html` / `agent.html?id=1001` | Default peer (Clarisse Mbarga, WhatsApp number): label exactly « WhatsApp » with its icon, `href="https://wa.me/237699123456"`, `target="_blank" rel="noopener"`; the action is the identity column's last row, under the sectors: full width of that column below 640 px (491.1 × 46 px at x 115.9–607.1 at 639, 267 × 46 px at x 103.5–370.5 at 390, 204 × 46 px at x 100–304 at 320) and left-aligned at its natural width from 640 px (165.8 × 46 px at x 452–617.8 at 1440, 122.4–288.2 at 768, 116–281.8 at 640 and 641); « Performance » and « Annonces » headings with a 12 px gap before the first card; three listing cards and the pager 12 px under the list. |
| `agent.html?id=1002` | Peer with no WhatsApp number and no listings: no WhatsApp action; « Performance »; no « Annonces » section (empty, read succeeded). |
| `agent.html?id=1003` | #803's synthetic long-content peer (`Jean-Baptiste Fotso Mballa Nkoulou`, *Agent immobilier · Yaoundé*, seven wrapping sector chips, WhatsApp number): the name, meta, since line and chips wrap in the identity column; the action follows the last sector row at the identity column's left edge, full width below 640 px and natural width from 640 px (165.8 × 46 px at y 399.3 after sectors bottom 387.3 at 1440; 165.8 × 46 at y 346.3 after 334.3 at 768; 165.8 × 46 at 641 and 640; 491.1 × 46 at x 115.9–607.1 at 639; 267 × 46 at y 404.2 after 392.2 at 390; 204 × 46 at y 490.4 after 478.4 at 320), never overlaps or truncates them; no horizontal scroll at 320/390/639/640/641/768/1440. |
| `agent.html?id=1001&listings=unavailable` | Failed listings read: « Annonces » kept and the production warning alert *Annonces indisponibles pour le moment. Réessayez plus tard.* in place of the cards and pager; performance and hero intact. |
| `agent.html?id=1002&listings=unavailable` | No listings and a failed read: the same alert under « Annonces » (no WhatsApp action). |
| `agent.html?id=999` | Unknown agent: the *Agent introuvable* panel unchanged. |
| `agent.html?period=all`, `?state=inactive-type`, `?state=no-activity`, `?state=unavailable` | The performance states with their heading « Performance » (including the unavailable warning); the rest of the profile unchanged. |
| `agent-own.html`, `agent-own.html?period=all` | Signed-in agent's own profile, the same template as production renders: WhatsApp action in the identity column below the sectors — full width on mobile, left-aligned at its natural width from 640 px (synthetic own number `237699000111`; 165.8 × 46 px at 1440, 204 × 46 at 320), heading « Performance » on both periods, and an « Annonces » section with a 12 px gap before its card, own verified listing 706 (*Villa, Bonamoussadi*, 4 chambres · 300 m², 180M FCFA, *Vérifiée*) linking to `listing.html?id=706&back=agent-own.html`; back link and *À propos* unchanged. |
| `performance.html` | Standalone *Ma performance* page unchanged: `h1` « Ma performance », period links and cards as before. |
| Account menu (open on `agent.html`, `agent-own.html`, `performance.html`) | The entry still reads « Ma performance » (AC5). |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) maps onboarding only and fixes the audience: field agents on Android phones, at ease with
WhatsApp, short French sentences, whose core fear is being bypassed. The flow this story serves: a signed-in agent
opens another agent's profile from one of that agent's listings (or their own profile from the account menu), reads
the identity, taps WhatsApp to reach the agent (wa.me opens in a new tab), then reads *Performance*, *Annonces* and
*À propos*. The risk points this story removes: the long label *Contacter sur WhatsApp* reading like ad copy and the action
sitting outside the identity column; the action competing for width with long names and wrapping sector chips, or
truncating them; the same performance section reading *Ma performance* on one's own profile and *Performance* on a
peer's, and *Ses annonces* everywhere, so the same block appears to be two different things; the « Annonces » heading
sitting flush against the first listing card (no gap); and the own-profile sample disagreeing with production by
showing neither the WhatsApp action nor the listings section. The map owner
should record this profile-heading / contact extension from this note.

States (UX-2): default peer with WhatsApp and listings (1001); peer with no WhatsApp number and no listings (1002);
long name, meta and wrapping sector chips (1003); listings present, unavailable with data and without
(`?listings=unavailable`) and empty/hidden (1002); performance last-12-months (default), all-time (`?period=all`),
inactive-type (`?state=inactive-type`), no-activity (`?state=no-activity`) and unavailable (`?state=unavailable`), all
under the heading « Performance »; own profile in both periods with the WhatsApp action and the « Annonces » section;
unknown/missing agent (999, *Agent introuvable*) unchanged; loading does not apply (server-rendered); denied/error
states unchanged. Narrow: 320, 390, 639, 640, 641, 768 and 1440 px — the identity-column action is full width below
640 px and left-aligned at its natural width from 640 px, and the « Annonces » heading-to-first-card gap is 12 px at
every width — plus 360 and 480 px checked on the long-content fixture; no horizontal scroll
(`scrollWidth == clientWidth`) and the action never overlaps the name, meta, since line or sectors. No-JavaScript:
both pages were rendered with JavaScript disabled at all seven widths — the static markup carries the « WhatsApp »
label, its link, the identity-column action, the 12 px « Annonces » gap and the heading and listing states, and the
layout is identical (the `?id=`, `?state=`, `?period=` and `?listings=` switches are prototype-only; production
renders those states server-side).

Critique (UX-4). Rendered with Playwright Chromium (headless shell) at 390×844, 768×1024 and 1440×900, plus
320×720 and the 639/640/641/360/480 px edge widths, with the real Lora 700 and Montserrat 400/600 fonts served
locally (`document.fonts` reports all three loaded): 14 URLs × 7 widths (1440, 768, 641, 640, 639, 390, 320) with
script, and the no-JavaScript context on `agent.html` and `agent-own.html` at the same seven widths. Measured on the
default page: the contact box sits in the identity column below the sectors, 46 px tall (44 px target kept), and is
left-aligned with the name at its natural width from 640 px — 165.8 × 46 px at 1440 (x 452–617.8; identity column
452–1072; avatar 368–440; sectors bottom 272.3, action y 284.3), 165.8 × 46 at 768 (x 122.4–288.2; sectors bottom
263.5, y 275.5), 165.8 × 46 at 641 and 640 (x 116–281.8, y 273.3 after sectors 261.3) — and full width of the
identity column below 640 px: 491.1 × 46 at 639 (x 115.9–607.1), 267 × 46 at 390 (x 103.5–370.5, y 340.4 after
sectors 328.4), 204 × 46 at 320 (x 100–304, y 340.4 after sectors 328.4). The long-content fixture 1003 grows the
column (sectors wrapping to 60.8–129.6 px) and the action follows the last sector row: 165.8 × 46 at y 399.3 after
sectors bottom 387.3 at 1440, 165.8 × 46 at y 346.3 after 334.3 at 768, 165.8 × 46 at 641 and 640, 491.1 × 46 at 639,
267 × 46 at y 404.2 after 392.2 at 390, 204 × 46 at y 490.4 after 478.4 at 320. The « Annonces » heading-to-first-card
gap measures 12 px (`--space-3`) at every width on `agent.html` and `agent-own.html`; the unavailable alert sits
12 px under the heading in place of the list, and the pager 12 px under the last card (before #803 the
`.agent-listings { margin: 0 }` override suppressed the `.section > * + *` rhythm and the first card sat flush
against the heading). On every profile URL and width the action stays inside the identity column (x equal to the
heading's left edge), below the sectors, covering neither the avatar nor the name/heading/meta/since/sectors, is not
clipped, and `scrollWidth == clientWidth` with no console or page error; the no-JavaScript render gives the same
boxes and 12 px gaps. `impeccable detect` on the rendered pages at 390/768/1440 returns only the standing project
findings: white on `--primary` at 4.1:1 (the brand token DESIGN.md documents, no silent fix) and Montserrat as the
primary face (DESIGN.md's brand face); `?id=1002` shows only the Montserrat finding. Static `impeccable detect` on
`agent.html`, `agent-own.html` and `agent.css` returns only pre-existing categories (white-on-primary, the src-less
agent-photo placeholder, cramped `.review__item` / `.listing-facts` insets, Montserrat) and the pre-existing
*organisées.* straggler in the unchanged biography at 390 px — none introduced by this story. Walked as Sam (real
anchor with the visible text « WhatsApp » and a decorative `aria-hidden` icon, DOM order after the identity, 46 px
target, the global focus ring, h1→h2 order unchanged), Casey (phone: full-width action in the thumb zone; desktop:
compact pill aligned with the name), Riley (long names/chips, no number, empty and failed listings reads: no
overlap, no truncation, no sideways scroll at every width, 12 px heading gap everywhere) and Jordan (the one-word
label with the WhatsApp icon is recognisable at a glance; the headings are the short French nouns). Left standing:
the brand contrast and font findings above; the unchanged `performance.html` keeps its pre-existing two-card
horizontal overflow at 639–641 px (outside this story, not edited). No new component, variant, token or CSS file:
the shipped `.btn.btn--primary`, `.agent-hero` grid, `.alert.alert--warning` and `.listing-card` are reused; the only
CSS touched is `agent.css` (the action's identity-column row with its 640 px width/alignment switch, the
`.agent-listings` top margin and the chip/since wrap guard).

Assumptions. The WhatsApp action sits in the identity column (column 2) row 5 at every width, below the sectors. The
**640 px** threshold (the app's content breakpoint) switches only its width and alignment: below 640 px it stretches
to the full width of the identity column; from 640 px it is left-aligned with the name at its natural width
(165.8 px). The avatar column stays as is. The « Annonces » gap is `--space-3` (12 px), set as
`.agent-listings { margin: var(--space-3) 0 0 }` in `agent.css`, restoring the section's `> * + *` rhythm that the old
`margin: 0` suppressed without touching any other section; the unavailable alert keeps its own 12 px section gap and
the pager its 12 px top margin. The own-profile sample now includes the WhatsApp action and an « Annonces » section
because production renders the same template for one's own profile — the own listing sample is 706 (all statuses are
visible to the agent itself on `GET /v1/listings?agent-id=<own>`), with a synthetic own number and a
`status-tag--warning` *Vérifiée* tag. The listings-unavailable state reuses production's existing warning alert
markup (sentence only, no icon added: the story does not redesign the unavailable state); `?listings=unavailable` and
fixture 1003 are review switches / synthetic data (PRIV-19). The standalone *Ma performance* page and the account-menu
entry were not edited. For the implementation (outside this prototype tree): the production template/CSS KDoc and
comments and the *Where* bullet of `docs/references/design/components.md` (Listing card, still quoting *Ses annonces*)
are updated in the same change (DOC-3), and production `agent.css` carries the same `.agent-listings` top-margin fix so
the heading gap is ported.

## To review #862 — schedule a Visit from an interested Buyer's Proposal card on the Listing mandate

Open `mandate.html?id=301&listing=published` (Rodrigue Essomba's active sale listing 601) and scroll to *Suivi des
correspondances*: the two eligible own-Buyer cards **3031 Mireille Tchoumi** and **3041 Patrice Owona** show the
shared *Aucune visite* fragment with *Planifier une visite*; the other agent's Buyer **3022** keeps its card unchanged
with no scheduling state. Open `mandate.html?id=203&listing=published` (Emmanuel Tchoua's active rental listing 501):
**2061 Nadège Atangana** shows the same scheduling fragment; **2041** (requested Visit) and **2071** (confirmed Visit)
keep their Visit block, **2081** (Search mandate 208 not `APPROVED`) shows none, and the other agent's Buyers stay
unchanged. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=301&listing=published` | Eligible own-Buyer cards 3031 and 3041 (active sale Listing mandate, Listing 601 `PUBLISHED`, Search mandates 303 and 304 `APPROVED`, accepted Match, no Visit): *Aucune visite* + *Planifier une visite* opening `mandate/visit.html?id=303&match=9301&back=mandate.html%3Fid%3D301%26listing%3Dpublished%23proposal-3031-title` (3031) and `id=304&match=9303&back=…#proposal-3041-title` (3041). Another agent's Buyer 3022 (accepted, no Visit) unchanged: no *Aucune visite*, no *Planifier une visite*. |
| `mandate.html?id=203&listing=published` | Rental Listing 501 `PUBLISHED`: eligible own-Buyer card 2061 opens `mandate/visit.html?id=206&match=9308&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2061-title`. 2041 and 2071 show their existing requested / confirmed Visit block and no scheduling state; 2081 (Search mandate 208 `ASSIGNED`, not approved) shows none; sent, refused and expired cards and another agent's Buyers (2033, 2044, 2102, 2103, 2104) show none and keep their links. |
| `mandate.html?id=203&listing=draft` (also `rejected`, `sent`, `verified`, `closed`, `unavailable`) | Active Listing mandate whose Listing is not `PUBLISHED`: no card shows *Aucune visite* nor *Planifier une visite*. |
| `mandate.html?id=203&listing=published&visits=unavailable` | Failed visits read: the cards stay, the section warning shows, and no card shows *Aucune visite* nor *Planifier une visite*. |
| `mandate.html?id=203&listing=underoffer` and `mandate.html?id=203&listing=published&offers=under-offer` | Listing `PUBLISHED` under offer: 2061 keeps the scheduling state (the Listing stays visitable); another agent's Buyer unchanged. |
| `mandate.html?id=314` | `CLOSED` Listing mandate (Listing 4025 `RENTED`): read-only history, no scheduling state or action on 9020; its offer link and own Search mandate link remain. |
| `mandate.html?id=319` | `CANCELLED` Listing mandate (Listing 14 `CANCELLED`): read-only history, no scheduling state or action on 19 or 20 (or 21); visit, offer and own Search mandate links remain. |
| `mandate.html?id=204` | Search side unchanged: the same *Aucune visite* scheduling fragment on accepted matches with no open Visit, its link `mandate/visit.html?id=204&match=…` and the booking flash. |
| `mandate/visit.html?id=303&match=9301&back=mandate.html%3Fid%3D301%26listing%3Dpublished%23proposal-3031-title` | Schedule page opened from Proposal card 3031: Property *Villa · 5 chambres — annonce n° 601* (match 9301) preselected; *← Mandat* and *Annuler* lead to `../mandate.html?id=301&listing=published#proposal-3031-title`; *Confirmer la visite* returns to `mandate.html?id=301&listing=published#proposal-3031-title`, shows the top flash *Visite planifiée le … : Mireille Tchoumi a reçu la date, l'adresse et son code par e-mail.*, and card 3031 shows the booked Visit (*Confirmée*, date and hour, *Sur place*) in place of *Aucune visite* while card 3041 keeps *Planifier une visite*. The schedule page's fields and validation are unchanged. |
| `mandate/visit.html?id=303&match=9301` (or `&back=https%3A%2F%2Fevil.example%2F`) | Missing or invalid origin: today's fallback — *← Mandat* and *Annuler* to `../mandate.html?id=303` (the Buyer's Search mandate), Property 9301 preselected, booking returns to `mandate.html?id=303&visit=9301`. |
| `mandate/visit.html?id=206&match=9308&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2061-title` | Same origin on the rental sample: Property *Appartement · 3 chambres — annonce n° 501* preselected; *← Mandat* and *Annuler* to `../mandate.html?id=203&listing=published#proposal-2061-title`; booking returns there with the flash naming Nadège Atangana and card 2061 showing the confirmed Visit. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) maps sign-up, login and KYC and fixes the audience: field agents on Android phones, short French
sentences in the vouvoiement, whose core fear is being bypassed. This story extends the listing-mandate proposal
history (#738) and the match-card visit scheduling (#630): the listing's agent sees an interested Buyer who accepted the
listing but has no Visit yet, even though the same agent holds that Buyer's Search mandate, and needs the next step on
the card in front of them. The flow is the listing mandate page → *Suivi des correspondances* → the interested own
Buyer's Proposal card → *Planifier une visite* → the existing schedule page with the property preselected → *Confirmer
la visite* → back to the same Proposal card with the outcome flash and the booked Visit. The emotional risk points this
story removes: a dead-end card that shows "Intéressé" with no way to start the Visit; sending the agent to the Buyer's
Search mandate and losing their place on the Listing mandate; scheduling a property for another agent's Buyer (their
card stays unchanged); and acting on a closed or cancelled mandate's history (read-only, no scheduling). The map owner
should record this extension from this note.

States (UX-2). Eligible own-Buyer card (default, sale 301 and rental 203); another agent's Buyer (unchanged, no
scheduling state or CTA); open Visit (requested and confirmed samples keep their Visit block only); non-accepted Match
(sent, refused, expired); Buyer's Search mandate not approved (2081); Listing not published (draft, rejected, sent,
verified, closed, unavailable); Listing published under offer (still visitable); failed visits read (warning, no
scheduling state/CTA); ended Listing mandate read-only (314 closed, 319 cancelled); schedule page from a proposal card
(preselected Property, *← Mandat* and *Annuler* back to the card); schedule page with missing/invalid origin (today's
fallback on the Buyer's Search mandate); booking success (return at the card anchor, top outcome flash naming the Buyer,
card showing the booked Visit, regrouping into *Visites à venir*); booking refusal (recorded below: returns to the same
card with the existing outcome flash saying why, the card keeps *Planifier une visite* when still eligible). Loading:
none (the page is server-rendered; the prototype's cards are its existing JS-rendered baseline). No-JavaScript: the
production cards and the scheduling fragment remain server-rendered, the schedule page keeps its existing
no-JavaScript form and `back` origin is read and validated server-side; the prototype adds no client-only validation or
route. Widths: 390 px (the design), 768 px and 1440 px.

Decisions and assumptions. Eligibility is the story's: an own Buyer (not another agent's Buyer) whose Search mandate the
same agent holds and is `APPROVED`, an accepted Match with no open Visit (`REQUESTED`, `CONFIRMED`, `CHECKED_IN`; a
completed Visit does not block a new booking), an active Listing mandate (`APPROVED` or `UNDER_OFFER`, never `CLOSED`
or `CANCELLED`) and a `PUBLISHED` Listing; a failed visits read hides the scheduling state and keeps the existing
warning. A published Listing under offer stays visitable. In the prototype the listing-side Proposal id (3031) and the
Buyer's search-side Match id (9301) are separate fixtures; production uses the same Match, and the return anchor is the
Proposal card's `#proposal-<proposal-id>-title` (3031) while the schedule page selects the search-side Match (9301) on
the Buyer's Search mandate (303). Search mandate 206 gains accepted Match 9308 on Listing 501 so the rental sample
2061 has a Property to preselect. The schedule page reuses `backOrigin` (#765): a valid same-origin mandate origin
sets *← Mandat* and the return destination, a home origin reads *← Accueil*, and missing/invalid keeps the Buyer's
Search mandate destination; no schedule field, validation or resulting Visit changes. The booking outcome stays in the
existing top mandate flash: on the listing side the prototype names the Proposal's Buyer and the saved Visit, keeps the
return anchor in the URL, preserves the hash when consuming the outcome, and scrolls to the anchor after the
JS-rendered cards settle. A refused booking is not simulated by the existing schedule form; production returns to the
same `back` origin (the card anchor) with the schedule page's existing warning/error outcome flash, and the card still
offers *Planifier une visite* when the conditions hold. The prototype stores the booked Visit on the Buyer's match
state; the Proposal card reads an open saved Visit for its listing and shows it, then groups into *Visites à venir*
(the prototype's saved Visit has no id, so its title link keeps the shipped `visit.html` fallback). Fixtures
are synthetic (PRIV-19): Match 9308 and its fit lines are new, all other cards, clients and offers are the existing
samples.

Critique (UX-4). Rendered with Playwright Chromium at 390×844, 768×1024 and 1440×900 on `mandate.html?id=301&listing=published`,
`mandate.html?id=203&listing=published`, `?id=203&listing=draft`, `?listing=published&visits=unavailable`, `?id=314`,
`?id=319`, `mandate/visit.html?id=303&match=9301&back=…` and the booking return: no horizontal scroll
(`scrollWidth == clientWidth` on the page and the section), no console error beyond the prototype's favicon 404, the
scheduling fragment measures 325 px wide (body row 1, right-aligned CTA row 2) at 390 px and 665 / 678 px wide with the
CTA in the right column at 768 / 1440 px, the CTA target is 160 × 44 px at every width, and the schedule page keeps
*← Mandat* and *Annuler* on the same back destination with its fields and validation untouched. `impeccable detect`
on the rendered pages at the three widths returns only the standing project findings: Montserrat as the brand face
(`typography.body-md`) and, on the schedule page, the brand button's white on `--primary` at 4.1:1 (DESIGN.md's
`button-primary`, not a silent fix). Walked as Sam (keyboard / screen reader: the scheduling CTA is an ordinary link
in reading order inside the card labelled by the Buyer's name, its accessible name *Planifier une visite — <Buyer> ·
annonce n° <listing>*, the shared focus ring, the booked Visit carries its *Confirmée* word, not colour alone),
Casey (phone: the fragment stacks like the search Match card, one full-width card column, the CTA 44 px high in the
thumb row, the booking returns at the card anchor), Riley (another agent's Buyer and an ended mandate show no
scheduling control; a hand-edited `back` is rejected; a missing origin keeps the Buyer's Search mandate destination;
a failed visits read leaves the warning and no dead action) and Jordan (the same *Aucune visite* + *Planifier une
visite* wording as the Match card, so one concept keeps one label on both mandates). No new component, variant, token
or CSS was added: the shipped `.visit-detail--match.match-fragment.match-fragment--empty`, `.match-fragment__body` /
`__head` / `__icon` / `__title` / `__cta`, `btn btn--secondary btn--compact`, status pills and the mandate page's
existing outcome alert are reused.

## To review #860 — confirm a requested visit on the home card

The Espace agent home (`index.html`) shows the requested visit cards under *Visites* > *À confirmer*; open one card's
*Confirmer la visite* or *Déplacer la visite*, change the day or the time, press *Retour*, then confirm. On a phone
(390 px) the card is two rows with the button right-aligned below the visit information; from 640 px it is two columns
with the button on the right. *Planifier une visite* (`mandate/visit.html`) keeps #862's origin links and its other
fields; only *Jour* becomes a date field. One URL per state:

| URL | State |
|---|---|
| `index.html` | Closed requested cards: **7001 Sandrine Eboa** (*Confirmer la visite*, requested slot still bookable) and **7002 Carine Ndongo** (*Déplacer la visite*, its requested 18h10 slot is not offered), one button each, no *Changer le créneau* picker and no *Le client reçoit la date, l'adresse et son code.* hint. |
| `index.html?visit=7001` | **7001**'s form open: the date field offers the 7 bookable days (the requested day preselected), the time list has 10h30 chosen, *Retour* and *Confirmer*; the button is disabled while the form is open. |
| `index.html?visit=7002` | **7002**'s form open on *Déplacer la visite*: the first bookable day and the first bookable hour (08h00), since both its requested day and its 18h10 time are gone. |
| `index.html?visit=7019` | **7019 Sandrine Eboa**'s video visit open: the hidden type is `VIDEO`, the requested day and 18h00 chosen. |
| `index.html`, pressing *Confirmer* | The confirmation succeeds in place: the page stays on the home page at *Visites*, the success outcome names the Customer and the confirmed date and time, and the card shows *Confirmée* with no button. Pressing *Retour* after changing the day or time closes the form, resets the date and time, restores the button and focuses it. |
| `index.html?visits=outcome-slot`, `outcome-changed`, `outcome-whatsapp`, `outcome-unavailable` | The failure outcomes: *Créneau indisponible*, *Cette visite a changé*, *Visite vidéo impossible* (with the *Changer le type de visite* link to the video visit 7019's page) and *Action impossible pour le moment*; the requested card stays answerable. |
| `mandate/visit.html?id=204&match=9008` (also `id=303&match=9301&back=mandate.html%3Fid%3D301%26listing%3Dpublished%23proposal-3031-title`) | *Planifier une visite*: *Jour* is a date field bounded to the seven bookable days with the first day preselected; *Heure* stays a list; #862's *← Mandat*, *Annuler* and booking return keep the validated origin. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
revision 2026-10-11) fixes the audience: field agents on Android phones, short French sentences in the vouvoiement,
whose core fear is being bypassed. This story extends #857's requested-visit controls from the mandat card to the
Espace agent home card: a request expires if the agent does not answer it in time, and the agent should meet the same
one-button, one-form controls wherever the request appears. The flow is the Espace agent home → *Visites* → a
requested visit card → *Confirmer la visite* (or *Déplacer la visite*) → the prefilled form → *Confirmer* → back on the
home page at *Visites* with the success outcome, or *Retour* to the card. The emotional risk points this story removes:
a different, older two-part control on the home page; a day chosen from a long dropdown on a phone; losing the
requested slot's context when the requested time is gone; and losing the agent's place on the home page after acting
or after a refusal.

States (UX-2). Closed (valid slot: *Confirmer la visite*; gone slot: *Déplacer la visite*); form open with the
requested day and hour; slot gone with the requested hour kept, or the first hour when the requested hour is gone;
video visit (type `VIDEO` kept); success (outcome naming the Customer, the date and the time; the card *Confirmée*, no
button); failures (unavailable slot, changed visit, video visit without WhatsApp with *Changer le type de visite*,
service unavailable) with the card still answerable; *Retour* resets the day and time and closes the form; *Planifier
une visite* with the day date field bounded to the seven bookable days and the other fields, validation and booking
unchanged. Loading: none (the pages are server-rendered; the prototype's cards are its existing JS-rendered baseline).
No-JavaScript: production opens the home form through `?visit=<id>`, posts the form to the existing schedule endpoint
with `from=home`, and re-checks the slot server-side; the *Planifier une visite* page posts its date field. Widths: 390
px (the design), 768 px and 1440 px.

Decisions and assumptions. The home card reuses #857's approved labels (*Confirmer la visite*, *Déplacer la visite*,
*Confirmer*, *Retour*, *Changer le type de visite*) and the shared `visit-schedule` fragment/script in production; the
standing prototype keeps the same markup hooks (`data-visit-schedule`, `data-visit-schedule-form`,
`data-visit-schedule-back`, `data-visit-actions`) with the home card's own `visit-card__form` class and the form's
stacking guard over the card's title-link overlay. The requested day and time are prefilled independently: the
requested day when it is one of the seven bookable days, else the first; the requested hour when it is one of the list,
else the first. The confirmation keeps the requested type and returns to the home page; the WhatsApp failure links to
the visit page with the home origin so the agent can switch the visit to on-site on the visit page. The failure
outcomes come from the server's flash; the prototype's `?visits=outcome-*` switches render the same copy and tones.
The *Planifier une visite* day is a date field bounded to the same seven days, the first day preselected; its other
fields, validation, #862 origin links and booking stay unchanged. Fixtures are the existing samples (7001, 7002, 7019,
and #862's schedule pages); nothing new was invented.

Critique (UX-4). Checked in headless Chromium at 390×844 and 1440×900 on `index.html`, `index.html?visit=7001`,
`index.html?visit=7002`, `index.html?visit=7019`, `index.html?visits=outcome-*` and
`mandate/visit.html?id=204&match=9008`: no horizontal scroll (`scrollWidth == clientWidth` on the page), the requested
card is two rows with the CTA right-aligned below the visit information at 390 px (card 351 px wide, body 325 px,
button 157×44 px) and two columns with the CTA on the right at 1440 px (body 509 px, button beside it); the form spans
both columns at every width (date/time 444×48 and 222×48 px at 1440, stacked 325 px at 390); the date field offers the
seven bookable days with the requested day or the first day preselected, the time list has the requested hour (10h30
for 7001, 18h00 for 7019) or the first hour (08h00 for 7002); *Retour* closes the form, resets the day and time,
restores the link and focuses the button; confirming 7001 moves its card to *Visites à venir* with the *Confirmée* tag
and no button, and shows the success outcome naming Sandrine Eboa, the date and the time; the WhatsApp outcome links to
`visit.html?id=7019&back=index.html%23visits-title`; `mandate/visit.html`'s *Jour* is a date field bounded to the
seven days with the first day preselected, *Heure* stays a list of 25 options and #862's `back` origin keeps its back
and cancel links; `mandate.html?id=204&visit=7001` still opens #857's match-card form (date field, 10h30, type) and
`visit.html?id=7001` still has its date field; `mandate.html?id=301&listing=published` still shows the #862
*Planifier une visite* scheduling action. The approved story prototype holds the design critique record (journey,
states and widths) for this delta; this standing prototype ports its look and behaviour without redesigning it. No new
component, variant or token: the shipped `.visit-card`, `.btn btn--secondary btn--compact`, `.input.input--date`,
`.input.select`, `.visit-slot`, `.form__actions` and the outcome alert are reused.

## To review #893 — one CTA on the home requested visit card

The Espace agent home's requested visit card (`index.html`, *Visites* > *À confirmer*) shows one CTA at a time:
opening its form hides the card's button, and the form's only submit reads *Confirmer la visite*; *Retour* closes the
form and restores the card's own button (*Confirmer la visite*, or *Déplacer la visite* when the requested slot can no
longer be booked). One URL per state:

| URL | State |
|---|---|
| `index.html?visit=7001` | **7001 Sandrine Eboa**'s form open on a still-bookable slot: the card's button is hidden, the requested day and 10h30 are chosen, and the form shows *Retour* and only *Confirmer la visite*. |
| `index.html?visit=7002` | **7002 Carine Ndongo**'s *Déplacer la visite* card open on a gone slot: the button is hidden, the first bookable day and hour are chosen, submit *Confirmer la visite*. |
| `index.html?visit=7019` | **7019 Sandrine Eboa**'s video visit open: the button is hidden, the type is `VIDEO`, the requested day and 18h00 are chosen, submit *Confirmer la visite*. |
| `index.html` | Closed requested cards keep one button each (*Confirmer la visite* / *Déplacer la visite*); pressing *Retour* closes the form, resets it and restores the card's button with focus. |
| `mandate.html?id=204&visit=7001` | Unchanged (AC5): the mandate match card's button stays visible and disabled and the form's submit still reads *Confirmer*. |

The two static requested cards and the card template carry the submit *Confirmer la visite*; no script is needed for
the open state in production (`GET /?visit=<id>` renders the button hidden server-side).

## To review #918 — show and make an own Buyer's Offer from its Proposal card on the Listing mandate

On a Listing mandate's *Suivi des correspondances*, an own Buyer's Proposal card shows the Buyer's newest Offer from
their Search mandate thread (or *Aucune offre* + *Faire une offre* when eligible), and the Offer flow returns to the
same Proposal card through a validated same-origin `back` origin. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=203&listing=published` | Active rental Listing mandate, Listing 501 `PUBLISHED`: 2041 *À confirmer* (requested Visit) + offer 8002 *Brouillon*; 2061 empty *Aucune offre* + *Faire une offre* (`offer/new.html?mandate=206&match=9308&back=…`) and *Planifier une visite*; 2081 offer 8060 *Refusée* (Search mandate 208 `ASSIGNED`: no *Faire une offre*), grouped *À faire*; 2131 offer 8061 with *À transmettre*, received page link and *Ouvrir et transmettre*, grouped *En attente*; 2132 offer 8062 *Attente client* (en attente); 2133 offer 8063 *À transmettre* (buyer signed, no CTA, *À faire*); 2134 offer 8064 *Chez le propriétaire* (en attente); 2135 offer 8065 *Acceptée* (*Sous offre*, no CTA); 2136 offer 8066 *Refusée* + *Faire une offre* (*À faire*); 2137 offer 8067 *Refusée par votre client* + *Faire une offre*; 2138 offer 8068 *Expirée* + *Faire une offre*; 2139 offer 8069 *Retirée* + *Faire une offre*; 2140 offer 8070 *Refusée* (closed by acceptance, no CTA, *En attente*); 2141 offer 8071 *Clôturée* (accepted and closed, no CTA, *Intéressés*). Another agent's Buyers unchanged: 2033 keeps offer 8010 *À transmettre* + *Ouvrir et transmettre* (*À faire*); 2044, 2102, 2103, 2104 unchanged; legacy 2071 keeps its received box and *En attente*; refused/expired proposals and *Terminés* unchanged; activity line unchanged (*128 vues · 6 intéressés · 3 visites · 2 offres*). |
| `mandate.html?id=301&listing=published` | Active sale Listing mandate, Listing 601 `PUBLISHED`: 3031 empty *Aucune offre* + *Faire une offre* (sale); 3041 own offer 8020 waiting with the Listing's agent (received page with *state=to-send*, *À transmettre*, *Ouvrir et transmettre*; grouped *En attente*); 3022 another agent's Buyer unchanged (no Offer box, no CTA). |
| `mandate.html?id=203&listing=published&state=fall-through` | Fall-through sample: 2041's offer 8002 reads *Annulée* with *Sans suite le …*, *Faire une offre* again, grouped *À faire*. |
| `mandate.html?id=203&listing=published&offers=unavailable` | Failed offers read: *Offres indisponibles* warning, cards stay, no Offer box on any card, never *Aucune offre*, no *Faire une offre*. |
| `mandate.html?id=203&listing=published&offers=under-offer` | Listing mandate `UNDER_OFFER` (active): no *Faire une offre* anywhere (2061 shows no empty box; 2136–2139 keep their filled box without CTA); 2131 keeps *Ouvrir et transmettre* (active mandate). |
| `mandate.html?id=203&listing=underoffer` | Listing `PUBLISHED` under offer: no *Faire une offre* anywhere; 2136–2139 keep their filled box without CTA; 2061 shows no empty box. |
| `mandate.html?id=203&listing=draft` (also `rejected`, `sent`, `verified`, `closed`, `unavailable`) | Listing not `PUBLISHED`: no *Faire une offre* anywhere; existing offers still show; 2061's empty box is hidden. |
| `mandate.html?id=203` | Listing mandate without a listing: no *Suivi des correspondances* section (unchanged). |
| `mandate.html?id=203&listing=published&proposals=none` (also `&proposals=unanswered`) | Existing empty and proposed/expired-only states unchanged. |
| `mandate.html?id=314` | `CLOSED` Listing mandate (Listing 4025): own Buyer 9020 shows offer 8007 *Acceptée* read-only, linked `offer/show.html?id=8007&back=mandate.html%3Fid%3D314%23proposal-9020-title`, no *Faire une offre* nor *Ouvrir et transmettre*; history stays accepted/refused only; no *Offres reçues* section (#958). |
| `mandate.html?id=319` | `CANCELLED` Listing mandate (Listing 14): own 19 shows offer 8050 *Expirée* linked to its Offer page (requested Visit keeps it in *À confirmer*), own 20 shows offer 8051 *À transmettre* linked `offer/received.html?id=8051&state=to-send&back=mandate.html%3Fid%3D319%23proposal-20-title` in *En attente*; neither CTA renders; 21 another agent's Buyer unchanged; 22 refused; history accepted/refused only. |
| `mandate.html?id=204` (also `id=304`) | Search mandate side unchanged: Match cards, offers, grouping and *Faire une offre* links unchanged (`18 biens · 14 intéressés · 3 visites · 18 offres` on 204). |
| `mandate/visit.html?id=206&match=9308&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2061-title` | Unchanged schedule page opened from Proposal card 2061 (*Planifier une visite*): Property *Appartement · 3 chambres — annonce n° 501* preselected; *← Mandat* and *Annuler* return to the Proposal card. |
| `offer/new.html?mandate=206&match=9308&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2061-title` | New-Offer form opened from Proposal card 2061: *← Suivi des correspondances* and *Annuler* lead to `../mandate.html?id=203&listing=published#proposal-2061-title`; saving the draft opens `offer/show.html?id=<new>&outcome=draft&back=…` whose *← Mandat*, *Modifier*, *Envoyer au client* and *Faire une nouvelle offre* keep the card origin; deleting the draft returns to `../mandate.html?id=203&listing=published&offer=deleted#proposal-2061-title` with the *Brouillon supprimé…* flash and the card *Aucune offre* + *Faire une offre*. |
| `offer/new.html?mandate=206&match=9308` and `…&back=https%3A%2F%2Fevil.example%2F` | Missing or foreign origin: today's fallback, back and *Annuler* to `../mandate.html?id=206#matches-title` (the Buyer's Search mandate's Match cards); saving opens the Offer page back to that Search mandate. |
| `offer/show.html?id=8066&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2136-title` | Own ended Offer page (owner refused): *← Mandat* to Proposal card 2136; *Faire une nouvelle offre* keeps the card origin (`new.html?mandate=246&match=9406&back=…`); the page's own fields and actions are unchanged. |
| `offer/received.html?id=8061&state=to-send&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2131-title` | Own `WITH_AGENT` received Offer: *← Offres reçues* to Proposal card 2131, *Transmettre au propriétaire* on the active Listing mandate, no buyer's-agent row (own inventory). |
| `offer/received.html?id=8051&state=to-send&back=mandate.html%3Fid%3D319%23proposal-20-title` | Ended Listing mandate's received Offer: read-only (#779), no transmission action, back to Proposal card 20. |

## To review #919 — send an Offer in one step from its yellow panel

A draft Offer's yellow *Offre à envoyer* panel states the consequence before the click and sends in one step; its
confirmation (`?send=1`) is gone, a blocked draft and another reader stay neutral, and `?as=admin` reads the page as a
non-agent. One URL per state:

| URL | State |
| --- | --- |
| `offer/show.html?id=8002` | Sendable draft of A: yellow `alert alert--warning offer-state` panel titled *Offre à envoyer*, the Buyer and the date to sign it by, *Une fois envoyée, l'offre ne pourra plus être modifiée.*, *Modifier* and the *Envoyer au client* submit in a POST form (hidden version 4); danger zone *Supprimer le brouillon*; status badge *Brouillon*. |
| `offer/show.html?id=8002&send=1` | Same page as no parameter: no *Envoyer au client ?* confirmation, no *Retour*. |
| `offer/show.html?id=8002` then *Envoyer au client* | One click lands on 8002 awaiting-buyer with the success flash *Offre envoyée à votre client.* |
| `offer/show.html?id=8002&outcome=send-unpublished` (also `send-match`, `send-mandate`) | Refused send: warning flash *Offre non envoyée* with its link; neutral *Brouillon* panel with the reason, no *Modifier* nor *Envoyer au client*; only *Supprimer le brouillon*. |
| `offer/show.html?id=8002&as=admin` | Non-agent reader: neutral *Brouillon* panel with *Ce brouillon n'est pas encore parti chez votre client.*, no action, no danger zone (the page's other states unchanged). |

## To review #920 — send an Offer's e-mail again from its page

The Offer page's awaiting panel (A, the Buyer's Agent) and the received Offer page's *Chez votre propriétaire* alert
(B, the Listing's Agent) gain *Renvoyer l'e-mail*: a POST form, one click, the Offer keeping its number, link and
deadline date. The success, throttle, changed and error flashes say what happened. One URL per state:

| URL | State |
| --- | --- |
| `offer/show.html?state=awaiting` | A's awaiting Offer before its deadline: *Envoyée à votre client*, *Renvoyer l'e-mail*. |
| `offer/show.html?state=awaiting&outcome=resent` | Success flash *Un e-mail a été renvoyé au client.*, same panel, same deadline, action still present. |
| `offer/show.html?state=awaiting&outcome=rate-limited` | Warning flash *Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.* |
| `offer/show.html?state=awaiting-overdue` | Awaiting Offer past its deadline (before the expiry job): same panel, no action, deadline date in the past. |
| `offer/show.html?state=awaiting&as=admin` | Admin read-only: awaiting panel, no action. |
| `offer/show.html?state=with-owner` | A's *Chez le propriétaire* panel: no action (the Owner's e-mail is B's to resend). |
| `offer/received.html?state=with-owner` | B's with-owner Offer before its deadline: *Chez votre propriétaire*, *Renvoyer l'e-mail*. |
| `offer/received.html?state=with-owner&flash=resent` | Success flash *Un e-mail a été renvoyé au client.*, same panel, same deadline, action still present. |
| `offer/received.html?state=with-owner&flash=rate-limited` | Warning flash *Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.* |
| `offer/received.html?state=with-owner-overdue` | With-owner Offer past its deadline (before the expiry job): same panel, no action. |
| `offer/received.html?state=with-owner&as=admin` | Admin read-only: with-owner panel, no action. |
| `offer/received.html?id=8051&state=with-owner` | Ended listing mandate (read-only): *Offre transmise*, *Échéance de réponse*, no action. |

## To review #924 — show the mandate's main Offer above the contact card

On an under-offer or closed mandate, the mandate's main Offer renders as the shared `.match__offer.match-fragment`
offer line above the contact card, replacing the *Sous offre* and *Location/Vente conclue* alerts; a legacy close, an
unreadable deal Offer or a missing accepted Offer shows no fragment and no alert. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=204&offers=under-offer` | Search mandate `UNDER_OFFER`: the accepted Offer 8001 *Acceptée* above the contact card, linked `offer/show.html?id=8001&state=accepted&back=mandate.html%3Fid%3D204%26offers%3Dunder-offer%23matches-title`; no *Sous offre* alert; its match cards keep their filled Offer boxes and #918 grouping. |
| `mandate.html?id=203&listing=published&offers=under-offer` | Listing mandate `UNDER_OFFER`: the accepted Offer 8010 *Acceptée* above the contact card, linked `offer/received.html?id=8010&state=approved&back=mandate.html%3Fid%3D203%26listing%3Dpublished%26offers%3Dunder-offer%23proposals-title`; no *Sous offre* alert; its proposal cards keep their filled Offer boxes. |
| `mandate.html?id=314` | `CLOSED` Listing mandate: deal Offer 8007 *Clôturée* above the contact card, linked `offer/received.html?id=8007&state=closed&back=mandate.html%3Fid%3D314`; no *Location conclue* alert; no *Offres reçues* section (#958): the card 9020 carries Offer 8007 *Acceptée* in its offer line, no action. |
| `mandate.html?id=321` | `CLOSED` Listing sale mandate: deal Offer *Clôturée*, compact sale price with no « / mois »; no *Vente conclue* alert. |
| `mandate.html?id=313&state=closed` | `CLOSED` Search mandate: deal Offer 8007 *Clôturée* above the contact card, linked `offer/show.html?id=8007&state=closed&back=mandate.html%3Fid%3D313`; no *Location conclue* alert; no *Suivi des correspondances*. |
| `mandate.html?id=304&state=closed-sale` | `CLOSED` Search sale mandate: deal Offer *Clôturée*, compact sale price with no « / mois »; no *Vente conclue* alert. |
| `mandate.html?id=315&state=closed-legacy` | Legacy close with no deal Offer: no fragment, no alert; the page stays readable. |
| `mandate.html?id=314&state=closed-offer-unavailable` | Closed Listing mandate whose deal Offer cannot be read: no fragment, no alert; the *Offre indisponible* section stays; *Suivi des correspondances* shows its *Offres indisponibles* warning and its cards carry no Offer line, with no *Offres reçues* section (#958). |
| `mandate.html?id=319` | `CANCELLED` Listing mandate: no fragment; the *Mandat annulé* alert stays. |
| `mandate.html?id=204` | Approved Search mandate: no fragment, no alert; the page is unchanged. |
| `mandate.html?id=203&listing=published` | Approved Listing mandate: no fragment, no alert; the page is unchanged. |
| `mandate.html?state=fall-through` | Fall-through Search mandate back to `APPROVED`: no fragment, no alert; the match cards are back. |

## To review #934 — the Contrat de bail section and the draft Lease agreement pages

The approved PRD-008 prototype's **empty and draft states** are folded into this prototype; the later states, send
panel, resend, signed copy and cancellation danger zone were added by #935/#936. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=203&offers=under-offer&lease=empty` | Rental listing mandate `UNDER_OFFER`, no Lease agreement: *Contrat de bail* after the steps and before *Suivi des correspondances*, with "Aucun contrat de bail." / "Créez le contrat de bail pour le faire signer au propriétaire et au locataire." and *Créer le contrat de bail* linking the form. |
| `mandate.html?id=203&offers=under-offer&lease=draft` | The draft section: *Brouillon* tag, `BAIL-2026-000001` alone, Propriétaire and Locataire tagged *Non envoyé*, *Ouvrir le contrat de bail* linking the draft agreement page. |
| `mandate/lease-agreement-form.html?id=203` | The create form: *Créer le contrat de bail*, *← Mandat*, *Le bien et les parties*, *Conditions de l'offre acceptée*, every field on its default (allocations *Locataire* except *Gros travaux de structure* *Propriétaire*, *Renouvellement automatique* unticked), only *Annuler* and *Enregistrer*. |
| `mandate/lease-agreement-form.html?state=edit` | The edit form prefilled from the draft, *Modifier le contrat de bail*, *← Contrat de bail*, *Annuler* back to the draft agreement page. |
| `mandate/lease-agreement-form.html?state=invalid` | Two proof numbers refused: *Saisissez un numéro valide (lettres, chiffres et tirets).* under each field, answers kept. |
| `mandate/lease-agreement-form.html?state=saving` | The busy panel *Enregistrement en cours…* after a valid submit. |
| `mandate/lease-agreement-form.html?state=denied` | *Contrat de bail indisponible* — *Le contrat de bail se crée depuis un mandat de mise en location sous offre, par son agent.* — *← Accueil* back to the home page, no form. |
| `mandate/lease-agreement.html?state=draft` | The draft agreement page: *Modifier* in the page toolbar, *Brouillon*, `BAIL-2026-000001` and `Offre n° OFF-2026-008010`, *← Mandat*, *Les parties* with tel links, proofs of identity and *Non envoyé* tags, the Agent *(ne signe pas)*, *Conditions du bail* with *Renouvellement automatique* *Désactivé*. |
| `mandate/lease-agreement.html?state=draft&flash=saved` | The success flash *Brouillon enregistré.* |
| `mandate/lease-agreement.html?state=draft&flash=updated` | The success flash *Modifications enregistrées.* |

## To review #935 — awaiting, one-signed, signed and expired Lease agreement states

The approved PRD-008 prototype's awaiting, one-signed, signed and expired states, send and resend, edit before the first
signature and signed copy are folded here; the cancelled state and cancellation arrive with #936. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=203&offers=under-offer&lease=awaiting` | Awaiting signature: *En attente de signature* tag, both parties *En attente de signature*, *Ouvrir le contrat de bail*. |
| `mandate.html?id=203&offers=under-offer&lease=awaiting-one` | One signed: the Owner *Signé le 27 décembre 2026* (success), the Renter *En attente de signature* (info), no create action. |
| `mandate.html?id=203&offers=under-offer&lease=signed` | Signed: *Signé* (success), both parties *Signé le <date>*, *Signé le* and *Valable jusqu'au* rows. |
| `mandate.html?id=203&offers=under-offer&lease=expired` | Expired: *Expiré* (neutral), both parties *Non signé*, no *Signé le* row, both *Créer le contrat de bail* and *Ouvrir le contrat de bail*. |
| `mandate/lease-agreement.html?state=draft` | Draft panel: *Envoyer le contrat de bail aux parties*, *Modifier* and *Envoyer aux parties*. |
| `mandate/lease-agreement.html?state=draft&flash=sent` / `&flash=updated` | The sent / updated outcome flashes. |
| `mandate/lease-agreement.html?state=awaiting` | Awaiting panel with the deadline sentence, *Modifier* and *Renvoyer aux parties*. |
| `mandate/lease-agreement.html?state=awaiting&flash=resent` | The resent outcome flash. |
| `mandate/lease-agreement.html?state=awaiting-one` | One-signed panel naming the party that must still sign, the locked sentence and no action. |
| `mandate/lease-agreement.html?state=signed` | Signed page: *Signé*, both *Signé le* tags and the *Contrat signé* section with *Télécharger le contrat signé*. |
| `mandate/lease-agreement.html?state=expired` | Expired page: *Expiré* (neutral) and *Délai de signature dépassé*, no action. |
| `mandate/lease-agreement.html?state=draft&flash=changed` / `&flash=error` | The changed warning and error outcome flashes. |
| `mandate/lease-agreement-form.html?state=edit-awaiting` | Edit awaiting: *Modifier le contrat de bail*, *← Contrat de bail*, prefilled, only *Annuler* and *Enregistrer*. |
| `mandate/lease-agreement-form.html?state=errors` | The edit form with the missing-field errors returned by the send (*Indiquez la date de début du bail.*, *Choisissez le type de justificatif d'identité.*, *Saisissez le numéro du justificatif.*). |

The e-signature portal's existing contract page is the approved PRD-008 prototype's
`.bir/prd/008-lease-agreement/prototype/esignature/sign.html` (`?state=to-sign`, `done`, `signed`, `expired`); it is
reused unchanged by the story and is not folded into this folder.

## To review #936 — cancel an unsigned Lease agreement

The approved PRD-008 prototype's **cancelled state and cancellation** are folded into this prototype. The danger zone
shows while the agreement is unsigned (`draft`, `awaiting`, `awaiting-one`), never on `signed`, `expired` or
`cancelled`, and `?cancel=1` opens the confirmation only while cancellable. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=203&offers=under-offer&lease=cancelled` | Cancelled section: *Annulé* (neutral), `BAIL-2026-000001` alone, both parties *Non signé*, no *Signé le* row, both *Créer le contrat de bail* and *Ouvrir le contrat de bail*, no cancel action. |
| `mandate/lease-agreement.html?state=draft` | The danger zone at the bottom: *Annuler le contrat de bail*, its warning and its danger link. |
| `mandate/lease-agreement.html?state=draft&cancel=1` | The confirmation warning block: "Le contrat de bail sera annulé et les parties ne pourront plus le signer." with *Retour* and *Confirmer l'annulation*. |
| `mandate/lease-agreement.html?state=cancelled&flash=cancelled` | The cancelled page: *Annulé* (neutral), the cancelled panel *Contrat de bail annulé* / "Les parties ne peuvent plus le signer.", both parties *Non signé* (neutral) and the cancelled flash "Contrat de bail annulé.", no action. |
| `mandate/lease-agreement.html?state=signed` | No danger zone and `?cancel=1` opens no confirmation; unchanged signed page. |

## To review #940 — commission estimates round half-up to the nearest 1 000

The approved PRD-009 prototype's rounding delta is folded into this prototype: every commission estimate rounds
half-up to the nearest 1 000, a positive amount never below 1 000 (a zero share stays `0`), and the co-brokerage
estimate is the mandate's rounded commission times the share, rounded by the same rule. Prices, rents and bases stay
unrounded. One URL per surface:

| URL | Surface |
|---|---|
| `mandate.html?id=204` | The rental mandate's *Commission* row and *Co-courtage* row, rounded; the match and proposal cards. |
| `mandate/contract.html?id=204` | The commission estimate under the rate (`Soit environ …`) and its preview as the rate is typed, both rounded; the base in parentheses stays exact. |
| `mandate/co-brokerage.html?id=301` | The current offer and its typed preview, derived from the saved offer and rounded by the same rule. |
| `listing.html?id=5001` | Another agent's listing's co-brokerage line, rounded by the same rule. |

## To review #942 — a closed Mandate's recorded Commission and Co-courtage

The approved PRD-009 prototype's closed-mandate delta is folded into this prototype: a closed Mandate's *Commission*
row reads the recorded Earned commission, its sale or rental hint, a closed listing's recorded *Co-courtage* share,
and the no-rate and legacy-closure states. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=322` | Co-brokered closed sale listing: recorded Commission `5 % — 25M FCFA`, hint *Calculée sur le prix de vente final.*, *Co-courtage* `50 % — 12,5M FCFA (sur 500M FCFA)`. |
| `mandate.html?id=325` | Co-brokered closed rental listing: recorded Commission `8,33 % — 300K FCFA`, hint *Calculée sur 12 mois du loyer convenu.*, *Co-courtage* `50 % — 150K FCFA (sur 3,6M FCFA)`. |
| `mandate.html?state=closed-sale` / `mandate.html?id=301&state=closed-sale` | Sale buyer's and listing mandates closed on a recorded deal, the listing without a share (`50 %` alone). |
| `mandate.html?state=closed` / `mandate.html?id=314&state=closed` | Rental buyer's and listing mandates closed on a recorded deal. |
| `mandate.html?id=324` | Chat-onboarded closed rental listing with no rate: no *Commission* row. |
| `mandate.html?state=closed-legacy` | Closed before the record existed: the contract's rate alone, no amount and no hint. |

The same URLs at 390 px.

## To review #943 — the Commissions total on Ma performance

The approved PRD-009 prototype's *Commissions* row is folded into this prototype: each active Location/Vente card shows
the sum of the Agent's recorded Earned commissions after *Total des locations* / *Total des ventes* and before
*Visites réalisées*, the active zero state and the omitted row from an older server. One URL per state:

| URL | State |
|---|---|
| `performance.html` | 12 months, both cards active with their *Commissions* row (`640K FCFA`, `36,5M FCFA`). |
| `performance.html?period=all` | Tout le temps, the same *Commissions* samples on both cards. |
| `performance.html?state=inactive-type` | Location active with its *Commissions* row; Vente *Aucune activité* with no *Commissions* row. |
| `performance.html?state=zero-closed` | Active Location with *Commissions* `0 FCFA`; Vente *Aucune activité*. |
| `performance.html?state=no-activity` | Both cards *Aucune activité*, no *Commissions* row. |
| `performance.html?state=unavailable` | Unavailable state unchanged. |
| `performance.html?state=older-server` | Both cards active without any *Commissions* row (an older server omits `earnedCommissions`). |

The same URLs at 390 px.

## To review #958 — a closed listing mandate has no separate Offres reçues section

On a `CLOSED` listing mandate the page no longer renders the separate *Offres reçues* list: its received offers are read on the Buyers' cards of *Suivi des correspondances*, as on an `APPROVED`, `UNDER_OFFER` or `CANCELLED` listing mandate, and the deal Offer stays above the contact card. The slim list's markup (`data-offers`, `#offers-title`, `data-offers-template`), its script (`renderOffers`) and its empty and error copy leave the page; the shared `.offer-row__answer` CSS leaves `offers.css`. The received-offer page's default back link (no valid origin) and `offer/show.html`'s listing-side default back now target `#proposals-title` instead of the removed `#offers-title`. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=314` | `CLOSED` listing mandate (Listing 4025, deal Offer 8007): no *Offres reçues* heading, list, empty or unavailable copy; *Suivi des correspondances* shows its read-only cards — 9020 Béatrice Ngo *Intéressé* carrying Offer 8007 *Acceptée* in the shared offer line (linked number, badge, compact price, date, no *Faire une offre* nor *Ouvrir et transmettre*), 4026 Éric Foning *Refusé* with no offer line; the main Offer line above the contact card stays, linked `offer/received.html?id=8007&state=closed&back=mandate.html%3Fid%3D314`. |
| `mandate.html?id=314#proposal-4026-title` | The refused Match's read-only card: no offer line, no action. |
| `mandate.html?id=314&proposals=none` | `CLOSED` listing mandate with no accepted or refused Match: *Suivi des correspondances* shows its ended empty sentence *Ce mandat s'est terminé sans proposition acceptée ou refusée.*, no *Offres reçues* section. |
| `mandate.html?id=314&state=closed-offer-unavailable` | Failed received-offers read: *Suivi des correspondances* shows its *Offres indisponibles* warning (its *Recharger* link keeps `state=closed-offer-unavailable`) and both cards carry no offer line; the *Offre indisponible* section and no main Offer line stay; no *Offres reçues* section. |
| `offer/received.html?id=8011` | No origin: default « ← Offres reçues » to `../mandate.html?id=203&listing=published#proposals-title`. |
| `offer/received.html?id=8007&state=closed` | No origin on the closed listing: default « ← Offres reçues » to `../mandate.html?id=314#proposals-title` (was `#offers-title`); the closed Offer's own page keeps *Clôturée*, *Location conclue*, the closing rent and both approval dates, no action. |
| `offer/received.html?id=8011&back=https%3A%2F%2Fevil.example%2Fx` | Foreign `back` ignored: the same default « ← Offres reçues » to `../mandate.html?id=203&listing=published#proposals-title`. |
| `offer/received.html?state=to-send&back=index.html%23home-offers-title` | Opened from the home's *Offres*: « ← Accueil » to `../index.html#home-offers-title` unchanged. |
| `offer/received.html?state=to-send&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2131-title` | Opened from a card: keeps that card's origin « ← Offres reçues » to `../mandate.html?id=203&listing=published#proposal-2131-title`. |
| `offer/show.html?id=8010` | `offer/show.html` opened without origin on a listing-side Offer: default « ← Mandat » to `../mandate.html?id=203&listing=published#proposals-title` (was `#offers-title`). |
| `offer/show.html?id=8002` | Search-side Offer default back unchanged: « ← Mandat » to `../mandate.html?id=204#matches-title`. |
| `offer/received.html?id=999` | Existing unknown/locked received offer unchanged (default back now `#proposals-title`). |
| `mandate.html?id=319`, `mandate.html?id=203&listing=published`, `mandate.html?id=204`, `index.html` | Unchanged: the cancelled listing mandate 319's *Suivi des correspondances* cards, the active published listing 203's cards and CTAs, the search mandate 204's cards, and the home's *Offres* cards and origin links. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`, revision 2026-10-11) maps onboarding only and fixes the audience: field agents on Android phones, short French sentences in the vouvoiement, whose core fear is being bypassed. The flow: the Listing's Agent opens a `CLOSED` listing mandate to read what its offers and matches became, and opens a received Offer from the card or from its page's back link. The risk points this story removes: the same received Offer read twice on one page (above the contact card or on its Buyer's card, and again in a separate list), two places disagreeing as the page changes, and a back link or redirect landing on a heading that no longer exists. The map owner should record this closed-listing simplification from this note.

States (UX-2). Default (`CLOSED` listing mandate 314 with an accepted Offer, its card carrying Offer 8007 and no action), refused Match card (`#proposal-4026-title`), no proposal (ended empty sentence, `?proposals=none`), failed received-offers read (`?state=closed-offer-unavailable`: *Offres indisponibles* warning, cards without offer lines, no separate section), received-offer default back (closed listing, published listing, foreign/absent `back`), home origin, card origin, unchanged denied/unknown/unavailable received views; empty, loading, error, success, partial and denied: the existing page states and warnings cover them, no new state is invented; loading: none (server-rendered pages; the prototype's existing script renders the cards); narrow: 390 px, then 768 and 1440 px, no horizontal scroll. No-JavaScript: production renders the cards, main Offer and back links server-side; the deleted list leaves no script-only data.

Critique (UX-4). Rendered with Playwright Chromium (headless) at 390×844, 768×1024 and 1440×900 on `mandate.html?id=314` (and `#proposal-4026-title`), `?id=314&proposals=none`, `?id=314&state=closed-offer-unavailable`, `offer/received.html?id=8011`, `?id=8007&state=closed`, the home and card origins, `offer/show.html?id=8010`, `?id=8002`, `id=319`, `id=203&listing=published` and `id=204`: no page-script or console error, `scrollWidth == clientWidth` at every width, no `#offers-title` or `[data-offers]` node in the DOM, no *Offres reçues* text on `mandate.html`, card 9020 shows Offer 8007 in its offer line with no visible CTA, card 4026 shows no offer line, and the failed read shows the warning with cards without offer lines. `impeccable detect` on the rendered states at the three widths returns only project-wide and pre-existing findings — the Montserrat brand face (`overused-font`), the brand's white on `#1d7edf` at 4.1:1 on the offer page's primary button, and the pre-existing *moment.* straggler in the *Offres indisponibles* alert at 390 px; static `impeccable detect` on the touched pages returns the same baseline findings recorded under earlier stories (cramped `.status-tag` insets, Montserrat, *tight-leading* on existing copy, white on `primary`). No new finding; no new component, variant, token or CSS. Left standing: the project-wide and pre-existing findings above.

Assumptions and decisions. No new sample or URL is invented: the closed listing mandate with no accepted or refused Match uses the existing `?proposals=none` switch, and the failed received-offers read reuses the existing `?state=closed-offer-unavailable` sample (its *Offres indisponibles* warning comes from the same flag as `?offers=unavailable`, and its *Recharger* link keeps the state so the sample stays reviewable). The received-offer default back keeps « ← Offres reçues » for every listing mandate (closed or not) and drops `listing=published` for the closed listing; a card's origin and the home origin are unchanged. `offer/show.html`'s listing-side default keeps « ← Mandat ». The `.offer-row__answer` rule is removed because only the removed template used it; the shared `.offer-row` children used by the home's *Offres* cards stay. Fixtures are synthetic (PRIV-19); no copy changed outside the removed list words and the new #958 review rows. Production changes only the closed listing mandate's template, views, links and tests as the story lists; nothing in `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-sandbox` or `ndopify-esignature` is prototyped here.

## To review #959 — one Offer page for every reader; the received-Offer URL redirects

The story review index is `README.html`. `offer/show.html` is the one Offer page for every reader. The reader is
resolved from the Offer's data (the prototype's fixture sides and listing mandate, never the URL); `?as=buyer`, `?as=listing`,
`?as=both` and `?as=admin` (legacy `?as=a|b`) are review-only switches. The old received-Offer page is gone: `offer/received.html`
is only a redirect stub to `offer/show.html?id=…`, which keeps a valid `back` and drops an invalid one (production answers a 302;
the stub's script is the prototype's stand-in). Every Offer link in `index.html` and `mandate.html` now opens `offer/show.html`
and keeps its origin. One URL per state:

**Buyer's Agent** (search mandate's agent; all its actions stay, never restricted by the listing mandate):

| URL | State |
|---|---|
| `offer/show.html?id=8003&state=draft` | Sendable draft: yellow `alert alert--warning` panel *Offre à envoyer*, the buyer and signing date, *Modifier* and one-step *Envoyer au client*, *Supprimer le brouillon* in the danger zone, back « ← Mandat » to `#matches-title`. |
| `offer/show.html?id=8003&state=draft&outcome=send-unpublished` | Blocked draft: warning flash *Offre non envoyée* with its link, neutral *Brouillon* panel, only *Supprimer le brouillon*. |
| `offer/show.html?id=8003&status=AWAITING_BUYER` | Awaiting the buyer: *Envoyée à votre client*, send date and signing deadline, *Renvoyer l'e-mail*, *Retirer l'offre*. |
| `offer/show.html?id=8003&state=awaiting-overdue` | Past the buyer's deadline: no *Renvoyer l'e-mail*. |
| `offer/show.html?state=signed` | *Signée par votre client*, *Envoyer à l'agent du bien*; `offer/show.html?state=forward-confirm` opens its in-place confirmation. |
| `offer/show.html?state=with-b` | *Chez l'agent du bien*, withdrawable (*Retirer l'offre*). |
| `offer/show.html?state=with-owner` | *Chez le propriétaire*, no action. |
| `offer/show.html?id=8003&status=OWNER_APPROVED` | *Offre acceptée* with the *Fin de l'offre* zone (*Clôturer la location*, *Déclarer Sans suite*); `…&state=close-confirm` opens the close confirmation, `…&state=sans-suite-form` the fall-through form, `…&state=sans-suite-form-error` and `…&state=sans-suite-form-too-long` its two validation failures. |
| `offer/show.html?id=8003&state=sans-suite&flash=sans-suite` | *Sans suite* (danger tone), declaration, reason and *Précisions*, *Faire une nouvelle offre* only, flash *Sans suite enregistré.* |
| `offer/show.html?id=8003&status=BUYER_REFUSED` | *Offre refusée par votre client* with *Faire une nouvelle offre*. |
| `offer/show.html?state=refused` / `offer/show.html?id=8003&status=OWNER_REFUSED` | Owner's refusal (relayed / not) with *Faire une nouvelle offre*. |
| `offer/show.html?id=8003&status=WITHDRAWN` | *Offre retirée* with *Faire une nouvelle offre*. |
| `offer/show.html?id=8003&status=EXPIRED` / `offer/show.html?id=8003&state=expired` | Expiry (buyer / owner) with *Faire une nouvelle offre*. |
| `offer/show.html?state=closed-by-acceptance` | *Offre fermée* (another Offer accepted). |
| `offer/show.html?id=8003&state=closed` / `offer/show.html?id=8020&state=closed-sale&as=buyer` | *Location conclue* / *Vente conclue* (closed at the Offer's price), *Voir le mandat fermé*. |
| `offer/show.html?id=8003&status=AWAITING_BUYER&outcome=resent` / `…&outcome=rate-limited` / `…&outcome=error` | Outcome flashes: success, warning, error. |
| `offer/show.html?id=8003&state=with-b&outcome=forwarded` / `…&error=OFFER_NOT_OPEN` | Buyer's acceptable flash / refused-action error kept on the page. |

**Listing's Agent** (listing's agent only; received wording and information on this page, none of the Buyer's Agent's actions):

| URL | State |
|---|---|
| `offer/show.html?id=8010` | *Offre à transmettre*, buyer name in the meta line, party rows without the buyer's agent's counterpart (seller's agent omitted), *Transmettre au propriétaire*, back « ← Offres reçues » to `mandate.html?id=203&listing=published#proposals-title`. |
| `offer/show.html?id=8011&state=with-owner` | *Chez votre propriétaire* with *Renvoyer l'e-mail* before the deadline; `…&state=with-owner-overdue` past the deadline (no action). |
| `offer/show.html?id=8011&state=expired` / `offer/show.html?id=8013` | *Délai dépassé*, *Votre propriétaire n'a pas répondu à temps.* (or the past wording on an ended mandate). |
| `offer/show.html?id=8010&state=approved` | *Votre propriétaire a accepté*, *Voir l'annonce sous offre*, no action. |
| `offer/show.html?id=8012&state=refused` / `…&state=refused-relayed` | *Votre propriétaire a refusé* (not relayed / relayed) and *Précisions*. |
| `offer/show.html?id=8012&state=closed-by-acceptance` | *Offre fermée* by another acceptance, dates and reason. |
| `offer/show.html?id=8010&state=closed` / `offer/show.html?id=8021&state=closed-sale` | *Location conclue* / *Vente conclue*, closing rent or price, both approval dates and close date. |
| `offer/show.html?id=8010&state=sans-suite` | *Sans suite* (danger tone), declaration, reason and *Précisions*, no action. |
| `offer/show.html?id=8010&outcome=forwarded` / `…&flash=resent` / `…&flash=rate-limited` / `…&flash=changed` / `…&flash=error` | Transmit and resend flashes (success, warning, error). |
| `offer/show.html?id=8010&state=forward-error` / `…&error=OFFER_NOT_WITH_AGENT` | *Transmission impossible* error kept on the page. |
| `offer/show.html?id=8051&state=to-send` | Consult-only on cancelled mandate 319: *Offre non transmise* (neutral *Non transmise* tag), no *Transmettre*, parties, sheet and dates kept. |
| `offer/show.html?id=8051&state=with-owner` | Consult-only: *Offre transmise*, *Échéance de réponse* kept, no *Renvoyer l'e-mail*. |
| `offer/show.html?id=8051&state=expired` / `…&state=approved` / `…&state=refused` / `…&state=sans-suite` | Consult-only past/neutral wording for each ended state, no action (*Voir l'annonce*, not *sous offre*, on accepted). |
| `offer/show.html?id=8052&state=closed-sale` | Closed sale mandate 321 (Vente conclue), no action, back « ← Offres reçues » to `mandate.html?id=321#proposals-title`. |
| `offer/show.html?id=8051&state=to-send&listing=unavailable` | Failed listing read: *L'annonce n'est pas disponible pour le moment.* |
| `offer/show.html?id=8051&mandate=320` / `offer/show.html?id=8051&mandate=203` / `offer/show.html?id=8002&as=listing` | Denied: cancelled before approval / another mandate's Offer / Offer not yet received — *Cette offre n'est pas disponible*, no Offer content. |

**Same Agent on both sides** (Buyer's Agent's wording and actions, plus the listing side in the *Côté annonce* block):

| URL | State |
|---|---|
| `offer/show.html?id=8001&state=with-b-own` | `WITH_AGENT`: Buyer's Agent *Chez l'agent du bien* + *Retirer l'offre*; *Côté annonce* block with *Transmettre au propriétaire* on this page (no detour). Default back « ← Suivi des correspondances » to `mandate.html?id=204#matches-title`. |
| `offer/show.html?id=8001&state=with-owner-own` | `WITH_OWNER`: Buyer's Agent *Chez le propriétaire*; *Côté annonce* block with *Renvoyer l'e-mail*; `…&state=with-owner-own-overdue` past the deadline (no action). |
| `offer/show.html?id=8002&state=accepted` | `OWNER_APPROVED` under offer: *Côté annonce* accepted wording and *Voir l'annonce sous offre*, plus the Buyer's Agent's *Fin de l'offre* (*Clôturer la location*, *Déclarer Sans suite*); `…&state=accepted-sale` the sale; `…&state=close-confirm`, `…&state=sans-suite-form`, `…&state=sans-suite` its confirmations and result. |
| `offer/show.html?id=8001&state=refused-own` / `…&state=expired-own` / `…&state=withdrawn-own` | End of the Offer: Buyer's Agent wording and *Faire une nouvelle offre*, no *Côté annonce* block (no listing action). |
| `offer/show.html?id=8001&state=with-b-own&mandate=314` / `…&mandate=319` / `…&mandate=320` | Listing mandate closed, cancelled after approval or cancelled before approval: *Côté annonce* absent; the Buyer's Agent's page and *Retirer l'offre* stay. |
| `offer/show.html?id=8001&state=with-b-own&back=index.html%23home-offers-title` / `…&back=mandate.html%3Fid%3D204%23matches-title` | Valid origins kept: « ← Accueil » / « ← Mandat ». |

**Admin** (neither side: Buyer's Agent's wording, no action, Buyer's Agent's back link):

| URL | State |
|---|---|
| `offer/show.html?id=8002&as=admin` | Draft read-only: neutral *Brouillon*, no action or danger zone, both agents in *Les parties*, back « ← Mandat » to `mandate.html?id=204#matches-title`. |
| `offer/show.html?id=8020&state=accepted-sale&as=admin` | Awarded sale read-only: *Offre acceptée*, no action, both agents, back « ← Mandat » to `mandate.html?id=304#matches-title`. |
| `offer/show.html?id=8010&as=admin` | A listing-side Offer read with the Buyer's Agent's wording, no action, both agents in *Les parties*. |

**Redirect, back links, unknown and entry pages:**

| URL | State |
|---|---|
| `offer/received.html?id=8010&state=to-send&back=index.html%23home-offers-title` | Old received URL redirects to `offer/show.html?id=8010&state=to-send&back=index.html%23home-offers-title`, « ← Accueil ». |
| `offer/received.html?state=to-send` | Old received URL without id redirects to the listing's sample 8010, default « ← Offres reçues ». |
| `offer/received.html?id=8011&back=https%3A%2F%2Fevil.example%2Fx` | Foreign `back` dropped: default « ← Offres reçues » to `mandate.html?id=203&listing=published#proposals-title`. |
| `offer/received.html?id=8007&state=closed&as=listing` | Redirected to the closed listing mandate 314's consult-only Offer (B's past wording, no action). |
| `offer/show.html?id=999` | Unknown Offer: *Offre introuvable*, no Offer content. |
| `offer/show.html?state=unavailable` | Failed read: *Offre indisponible*, *Réessayez dans quelques instants.* |
| `offer/show.html?id=8010&back=mandate.html%3Fid%3D203%26listing%3Dpublished%23proposal-2131-title` | A card origin kept: « ← Offres reçues » to the Proposal card. |
| `offer/show.html?id=8010&back=https%3A%2F%2Fevil.example%2Fx` | Foreign origin ignored: default « ← Offres reçues ». |
| `index.html`, `mandate.html?id=204`, `mandate.html?id=203&listing=published`, `mandate.html?id=314`, `mandate.html?id=319`, `mandate.html?id=301&listing=published` | Every Offer link opens `offer/show.html` and keeps its origin (main Offer line, Match/Proposal offer lines, *Ouvrir et transmettre*, home *Offres* cards); no page links `offer/received.html`. |

Journey (UX-1). The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`, revision
2026-12-28) maps onboarding and fixes the audience: field Agents / démarcheurs on Android phones, short French sentences in the
vouvoiement, whose core fear is being bypassed. The flow: an Agent opens an Offer from the Espace agent home's *Offres* or a
mandate's *Suivi des correspondances* — as the Buyer's Agent, the Listing's Agent, both sides, or an Admin — reads its state and
acts from the one page, then returns to the block they came from. The risk points this story removes: the same Offer living on two
pages whose wording and actions disagree (answered by one page whose reader is resolved from the Offer's data); the own-inventory
Agent detouring through a received page to transmit an Offer they already hold (answered by the *Côté annonce* block on this page);
the Listing's Agent seeing the Buyer's Agent's actions or losing the listing-mandate gates (answered by the role switch and the
gates kept for the listing reader); and an old e-mail or bookmark opening the removed received page (answered by the redirect
keeping a valid origin). The map owner should record this unified Offer page from this note.

States (UX-2). Default, empty, error, loading, denied and partial: the Buyer's Agent's existing page states and outcome flashes;
the Listing's Agent's received state panels, dates, denied / unknown / failed views and consult-only ended-mandate states; the same
Agent's both-sides states (with listing block, with it absent, accepted under offer, refused / expired / withdrawn); the Admin's
draft and awarded reads; the redirect with valid, invalid, absent origin; entry pages; no new loading state (server-rendered page).
Narrow: 390 px first, 768 px, 1440 px; no JavaScript: the static render of 8001 shows the Buyer's Agent panel, the *Côté annonce*
block with its POST form, the sheet, the danger zone and one visible heading.

Critique (UX-4). Rendered with Playwright Chromium (headless) at 390×844, 768×1024 and 1440×900 across the state URLs above and
the entry pages: no page-script or console error, no horizontal scroll (`scrollWidth == clientWidth`) at any width, no visible
`received-Offer` link on any page, one visible `h1` per view, all actions reachable, and the no-JavaScript render checked with
JavaScript disabled. `impeccable detect` on `offer/show.html` returns only the project-wide and pre-existing findings — white on
`primary` (4.1:1) on the brand button, Montserrat (`overused-font`) and `tight-leading` on existing body copy — left standing
with the reasons recorded under earlier stories. No new component, variant, token or CSS was added: the *Côté annonce* block
reuses `.mandate-panel.offer-state`, `.offer-state__body` and `.mandate-panel__actions`; the redirect stub carries no design.

Assumptions and decisions. The listing-side block on a same-Agent Offer is labelled *Côté annonce* (its side), placed after the
Buyer's Agent's state panel and before the sheet, and uses the shipped `.mandate-panel.offer-state`; it shows the listing side's
state wording (accepted under offer) and its action(s) when the listing mandate allows it. On a same-Agent Offer where the listing
mandate is ended or not one where received Offers are shown, the block is absent and the Buyer's Agent's page and actions stay.
The prototype reroutes the old received URL with a script stub that validates `back` the same way as `backOrigin`; production
answers a server-side 302, which works without JavaScript (the prototype's `offer/received.html` carries no page design). The
prototype resolves the reader from the fixture's mandate sides (including an Offer whose listing mandate belongs to the agent),
and keeps `?as=buyer|listing|both|admin` (legacy `?as=a|b`), `?state=`, `?status=`, `?mandate=` and `?listing=unavailable` as
review-only switches; production has no role parameter in its URL. A fixture tweak makes 8052 listing-only (no search mandate)
so its closed-sale consult-only state is reachable as the listing's Agent; fixture 8007 remains both sides. Fixtures are synthetic
(PRIV-19); nothing in `docs/prototype/`, `src/` or another module is changed by this prototype note.

## To review #977 — Chat-onboarded mandate progress: skipped steps

The mandate page's `.mandate-steps` tracker shows a skipped step for the two steps a Chat-onboarded listing mandate never went through — *Assigné* and *En approbation* — at every status. The four steps keep their order, their labels and the step count; a skipped step has no date and its mark is filled green like done (review revision: the user asked for skipped in green like completed), with a visually hidden *Sans objet* for screen readers. The current step has a green border and a half-filled green mark (review revision: the user asked for a green border and half-filled current step), scoped to `.mandate-steps`. One URL per state:

| URL | State |
|---|---|
| `mandate.html?id=331` | Chat-onboarded Listing mandate, `APPROVED`: *Assigné* and *En approbation* skipped, *Actif* current with its date, *Clôturé* pending; summary « Étape 3 sur 4 · Actif, le … »; no "accepté le …" in the meta line. |
| `mandate.html?id=332` | Chat-onboarded Listing mandate, `CLOSED` on Offer 8072: skipped, skipped, *Actif* done with its date, *Clôturé* done with its date; summary « Étape 4 sur 4 · Clôturé, le … ». |
| `mandate.html?id=333` | Chat-onboarded Listing mandate, `CANCELLED` after approval: skipped, skipped, *Actif* done, *Annulé* red mark done; summary « Étape 4 sur 4 · Annulé, le … »; no step pending. |
| `mandate.html?id=334` | Chat-onboarded Listing mandate, `UNDER_OFFER`: skipped, skipped, *Actif* current, *Clôturé* pending; summary « Étape 3 sur 4 · Sous offre, le … ». |
| `mandate.html?id=301`, `mandate.html?id=203&listing=published`, `mandate.html?state=closed`, `?state=closed-sale`, `?state=closed-legacy`, `mandate.html?id=314`, `mandate.html?id=311`, `mandate.html?id=204` | Existing lifecycle unchanged: *Assigné* / *En approbation* keep their marks and dates, the four states done/current/todo/cancelled render as before, and a cancelled-before-approval mandate never marks a reached step skipped. The closed last step and summary now read *Clôturé* (production's word) instead of *Fermé*. |

The skipped mark is `.tracker [data-state="skipped"] .tracker__mark` in `partner-central.css` (filled `--color-success-fg`, like done); the phone connector is `.mandate-steps li[data-state="skipped"]:has(+ li:not([data-state="todo"]))::after` in `home.css` (green, like done); the current step's green border and half-filled mark are `.mandate-steps li[data-state="current"] .tracker__mark` in `home.css`; the cancelled red mark is production's `.mandate-steps__step--cancelled` rule. `data-state="skipped"` and the `visually-hidden` text *Sans objet* are the contract the served template renders. No empty, error, loading or denied state is added: the tracker has none today, and a failed Contract or accepted Assignment read keeps today's render (AC5).

## Out of scope, never promised here

As in the MVP, plus, for sales: title-deed checks, buyer vetting or solvency, valuation, the deed of sale and the
notary, any payment through the platform, and any agent specialisation.

The commission is a rate of the base the mandate states — the final sale price on a sale, the total rent of the
signed lease over its duration on a rental — written in the mandate; the prototype prints no commission amount of its
own, only the co-brokerage estimate (#427) — that commission × the share — and, beyond *réglée directement à vous*,
names no payer.

## Open questions

1. **Commission payer**: the pages say the agent is paid directly, with no promise about which party owes the fee (a
   sale's buyer or seller, a rental's client or landlord).
2. **Timing**: a sale takes months; match expiry and the visit fee may need their own defaults for a SALE.
3. **Buying horizon**: reuse `MovingPeriod` (as here) or a sale-specific enum?

## Not done

- Some generic wording still says "client" on a sale mandate (*Envoyer au client*, the contract page's resend line).
- E-mails and Telegram messages are approved copy in the story, not prototyped here.
- Nothing in `templates/` or the BFF: this is the prototype only.
