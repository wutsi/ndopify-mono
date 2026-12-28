# ndopify-sandbox

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-sandbox-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-sandbox-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-sandbox-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-sandbox-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-sandbox-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-sandbox-jacoco.svg)

A local mock of `ndopify-server` for demos and acceptance checks (PRD-005). Partner Central, the e-signature
portal and the public site run unchanged against it, and you sign in as a sandbox persona without an e-mail code. It is never deployed and listens on `127.0.0.1` only.

## Run the sandbox

`mailpit` is required (`brew install mailpit`), for [the inbox](#the-inbox). From a checkout, with nothing on ports
`8090`, `8081`, `1026` and `8026`:

```bash
modules/ndopify-sandbox/sandbox.sh partner-central
```

The script builds the mock and Partner Central, starts both, and prints one sign-in link per persona:

| Persona          | Account                                                                                                                                                                                                                                  |
|------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `new-agent`      | A verified agent who owns nothing: every page's empty state                                                                                                                                                                              |
| `rejected-agent` | An agent whose identity check was rejected                                                                                                                                                                                               |
| `busy-agent`     | A verified agent with an offer to answer, a mandate to send, two mandates awaiting their client's signature, seven signed ones (one with auto-renewal on, one already renewed), a cancelled one, a listing to fix, a published listing and a search with matches at every stage, an upcoming visit, two visits to confirm, a draft offer and a sent offer, and two more customers visiting its own listing; the sales-sandbox persona |

The busy agent's matches also show another agent's listings, "Jean Collègue (démo)": he is data, not a persona you
can sign in as. The search's interested match, on his listing, carries a confirmed on-site visit two days after the
start at 10:00 (tenant time), so its check-in is never offered during a demo, and a draft rental offer; cancelling the
visit or saving, sending or deleting the draft answers as if it worked and leaves both as they were. Two more
interested matches, also on his listings, each carry a visit to confirm: one whose requested slot can still be booked
(*Confirmer la visite*) and one whose requested slot no longer can (*Déplacer la visite*). Confirming or refusing one
shows the success message and leaves it to confirm. The second expires 24 hours after the start: restart the sandbox to
see it again.

Two more customers, Sophie and Alain, visit the busy agent's own published listing, so their cards name no other agent.
Sophie's visit is confirmed, three days after the start at 15:00. Alain's is to confirm, four days after the start at
11:00, and its slot can still be booked. Both searches are behind *Voir les 5 autres mandats* in *Mes mandats*.

**Contract auto-renewal.** Each state is on its own mandate (`http://localhost:8081/mandates/<id>`):

| Mandate | What it shows                                                                            |
|---------|------------------------------------------------------------------------------------------|
| `3008`  | A contract to send for the first time (`/mandates/3008/contract`): auto-renewal unticked |
| `3009`  | A contract awaiting its signature: its send page reopens with auto-renewal ticked        |
| `3010`  | Auto-renewal on, with *Arrêter le renouvellement*                                        |
| `3003`  | Auto-renewal off, which is also what a stopped contract looks like                       |
| `3011`  | A cancelled mandate: its contract was cancelled with it, so it will not renew            |
| `3012`  | A contract renewed once, with its history                                                |

Sending a contract or stopping a renewal shows its success message and changes nothing.

The listing photos (`src/main/resources/static/sandbox/images/`) are generated illustrations and show no real property or
person.

Open a link (a private window keeps your own session apart), then use Partner Central on `http://localhost:8081`.
Saves answer as if they worked but change nothing; a restart brings back the same world. `Ctrl-C` stops both.

## Run the e-signature portal

From a checkout, with nothing on ports `8090`, `8083`, `1026` and `8026`:

```bash
modules/ndopify-sandbox/sandbox.sh esignature
```

The script builds the mock and the e-signature portal, starts both, and prints the persona's sign-in link and the
offer link:

| Persona          | Account                                                                                                                                                                                                     |
|------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `contract-party` | The busy agent's tenant customer, Marc Locataire (démo), in the e-signature portal: a mandate contract to sign, two signed ones, one cancelled with its mandate after its signature, and an offer to answer |

The sign-in link sets the portal's own cookie and lands on `/sign/ctr-3005-mandator`, the purchase search's contract
to sign (its text is the synthetic `src/main/resources/static/sandbox/contracts/ctr-3005.html`); `/sign/ctr-3003-mandator`
shows the rental search's already signed contract. The offer link opens the rental offer the busy agent sent him on
the other agent's listing in Bonanjo. Signing the contract, or signing or refusing the offer, shows the portal's
confirmation and signs him out, but changes nothing: after signing in again, they are still to answer. Their real
effect (the signed PDF, the e-mails, the owner's side) is checked on TEST. The same mandate and offer show in Partner
Central as `busy-agent`.

The contract page shows the auto-renewal states too: `/contracts/ctr-3010-mandator` (on),
`/contracts/ctr-3003-mandator` (off) and `/contracts/ctr-3011-mandator` (cancelled with its mandate). Signed out, the
portal asks for an e-mail address, then a code: enter `marc.locataire@demo.invalid`, then `123456`. No e-mail is sent,
and no other address or portal accepts the code.

## Run everything at once

`modules/ndopify-sandbox/sandbox.sh all` starts the mock and the three apps together (ports `8090`, `8081`, `8082`,
`8083`, `1026` and `8026` free), and prints every persona's sign-in link, the offer link and the public listings. It is the set-up step
of bir's sandbox checks (the `environment.sandbox` block of `.agents/project-profile.yaml`): `bir-verify <id> --env sandbox`
checks a story's acceptance criteria against the mock and posts the result on the story.

## The inbox

Every mode of the script starts a Mailpit of its own, on `127.0.0.1` only (SMTP `1026`, inbox `8026`). It receives every
e-mail the sandbox sends, whatever the address typed, and never relays one. Your own Mailpit on `1025` / `8025` is not
touched.

- A person opens `http://localhost:8026`.
- An agent or a script calls Mailpit's API: `GET http://localhost:8026/api/v1/messages`.

One e-mail is sent today: the mandate confirmation, by *Trouver un bien*, *Proposer un bien* and a listing's "Contacter
l'agent". It is the server's template, from [ndopify-mail](../ndopify-mail). Its button opens the public site, which
shows "Adresse e-mail confirmée", and shows it again on each click, since the mock keeps nothing. In the
`partner-central` mode the public site is not started, so the e-mail arrives and its link does not open.

Stopping the sandbox deletes the e-mails. If the inbox stops on its own, the forms still answer, and the script's output
shows a `mail-not-sent` line.

## Call the API as a persona

`GET /sandbox/access-token?persona=<key>` answers a persona's sandbox token as plain text, so a shell, a script or an agent
calls the mock's API as that persona with no browser. `sandbox.sh partner-central`, `esignature` and `all` print
the command after their sign-in links:

```bash
curl -H "Authorization: Bearer $(curl -fsS 'http://127.0.0.1:8090/sandbox/access-token?persona=busy-agent')" http://127.0.0.1:8090/v1/users/1003
```

Any persona key of the tables above works; an unknown one answers `404` with the list of keys. The token is the one
the sign-in link sets as the cookie, so it works in its persona's own portal only (the contract party's in the
e-signature portal, an agent's in Partner Central). It is valid 12 hours, or until the mock restarts: the mock signs
it with a key made at each start, and no real server accepts it. The mock never logs it.

## Run the public site

From a checkout, with nothing on ports `8090`, `8081`, `8082`, `1026` and `8026`:

```bash
modules/ndopify-sandbox/sandbox.sh web
```

The script builds the mock, the public site and Partner Central, starts the three, and prints the public site's URL
(`http://localhost:8082`), Partner Central's (`http://localhost:8081`, whose public wizards the site's buttons open)
and one line per public listing of the world, its state then its URL (read from the mock's `/sandbox/public-listings`):

| State         | What the listing's page shows                                                         |
|---------------|---------------------------------------------------------------------------------------|
| `rental`      | A published rental: its monthly rent, photos, conditions and "Contacter l'agent"      |
| `sale`        | A published sale (a house in Bonapriso): its price with no monthly period              |
| `under-offer` | A sale whose owner accepted an offer: "Sous offre" beside the price, still contactable |
| `sold`        | "Vendu", its last published price, no conditions and no call to action                 |
| `rented`      | "Loué", in the same way                                                                |

No account is needed: open the URLs in a private window. Every listing but the busy agent's own rental is Jean
Collègue's. In the busy agent's Partner Central, his `rental` ones show as matches and on his agent page, his `sale` and
`under-offer` ones on his agent page only, and his `sold` and `rented` ones nowhere. The listing's "Contacter l'agent" form and the
wizards *Trouver un bien*, *Proposer un bien* and *Rejoindre Ndopify* answer as a first-time visitor's would ("check
your e-mail", the address masked, and a 72-hour window for all but *Rejoindre Ndopify*) and keep nothing. The first
three send their confirmation e-mail to
[the inbox](#the-inbox), and its link works. The other e-mails, *Rejoindre Ndopify*'s included, the sign-in after joining,
and the match and visit link pages are not in the sandbox: they are checked on TEST.

## A route the mock does not serve

In every mode, a page that needs a route the mock does not serve shows its usual error state, and the script's
output shows a `not-implemented method=… path=…` line naming the route. Called without a sandbox token, such a route
answers `401` instead, with no line.
