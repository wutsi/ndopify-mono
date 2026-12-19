# ndopify-demo

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-demo-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-demo-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-demo-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-demo-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-demo-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-demo-jacoco.svg)

A local mock of `ndopify-server` for demos and acceptance checks (PRD-005). Partner Central runs unchanged against it,
and you sign in as a demo persona without an e-mail code. It is never deployed and listens on `127.0.0.1` only.

## Run the demo

From a checkout, with nothing on ports `8090` and `8081`:

```bash
modules/ndopify-demo/demo.sh partner-central
```

The script builds the mock and Partner Central, starts both, and prints one sign-in link per persona:

| Persona          | Account                                                                                                                                                                                                                                  |
|------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `new-agent`      | A verified agent who owns nothing: every page's empty state                                                                                                                                                                              |
| `rejected-agent` | An agent whose identity check was rejected                                                                                                                                                                                               |
| `busy-agent`     | A verified agent with an offer to answer, three signed mandates, a listing to fix, a published listing and a search with matches at every stage, and an upcoming visit and a draft offer on its interested match; the sales-demo persona |

The busy agent's matches also show another agent's listings, "Jean Collègue (démo)": he is data, not a persona you
can sign in as. The search's interested match, on his listing, carries a confirmed on-site visit two days after the
start at 10:00 (tenant time), so its check-in is never offered during a demo, and a draft rental offer; cancelling the
visit or saving, sending or deleting the draft answers as if it worked and leaves both as they were. The listing photos (`src/main/resources/static/demo/images/`) are generated illustrations and show no
real property or person.

Open a link (a private window keeps your own session apart), then use Partner Central on `http://localhost:8081`.
Saves answer as if they worked but change nothing; a restart brings back the same world. `Ctrl-C` stops both.

A page that needs a route the mock does not serve shows its usual error state, and the script's output shows a
`not-implemented method=… path=…` line naming the route.
