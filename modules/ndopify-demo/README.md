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

| Persona          | Account                                                                                         |
|------------------|-------------------------------------------------------------------------------------------------|
| `new-agent`      | A verified agent who owns nothing: every page's empty state                                     |
| `rejected-agent` | An agent whose identity check was rejected                                                      |
| `busy-agent`     | A verified agent with an offer to answer and two signed mandates; the sales-demo persona        |

Open a link (a private window keeps your own session apart), then use Partner Central on `http://localhost:8081`.
Saves answer as if they worked but change nothing; a restart brings back the same world. `Ctrl-C` stops both.

A page that needs a route the mock does not serve shows its usual error state, and the script's output shows a
`not-implemented method=… path=…` line naming the route.
