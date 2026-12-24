/*
 * Prototype only: shows the /telegram page's server states from the URL, since the static page has no server.
 *   ?sent=1                            the "link sent" confirmation, step 1's button demoted
 *   ?sent=expired                      the pending link expired: no alert, step 1's button primary again (the default)
 *   ?connected=1                       the connected state, its disconnect action, no steps
 *   ?connected=1&disconnect=1          the disconnect confirmation panel, open
 *   ?connected=1&outcome=disconnected  back to the not-connected state, with the neutral success alert
 *   ?error=already                     the 409 message
 *   ?error=failed                      the send failure
 * Production renders the same blocks server-side from the flash attributes and the agent's link state, without
 * JavaScript; the page never carries the token, a code nor a part of one.
 */
(function () {
    "use strict";

    var params = new URLSearchParams(window.location.search);
    var sent = document.querySelector("[data-telegram-sent]");
    var connected = document.querySelector("[data-telegram-connected]");
    var disconnected = document.querySelector("[data-telegram-disconnected]");
    var error = document.querySelector("[data-telegram-error]");
    var errorText = document.querySelector("[data-telegram-error-text]");
    var steps = document.querySelector("[data-telegram-steps]");
    var request = document.querySelector("[data-telegram-request]");
    var disconnect = document.querySelector("[data-telegram-disconnect]");
    var disconnectAction = document.querySelector("[data-telegram-disconnect-action]");
    var confirm = document.querySelector("[data-telegram-disconnect-confirm]");

    // A confirmed disconnect comes back as ?connected=1&outcome=disconnected but shows the not-connected page.
    var afterDisconnect = params.get("outcome") === "disconnected";
    var connectedNow = params.get("connected") === "1" && !afterDisconnect;

    if (connectedNow) {
        if (connected) {
            connected.hidden = false;
        }
        if (steps) {
            steps.hidden = true;
        }
        if (params.get("disconnect") === "1" && confirm) {
            // The confirmation replaces the action, as the offer's decline does: one "Déconnecter" on screen.
            if (disconnectAction) {
                disconnectAction.hidden = true;
            }
            confirm.hidden = false;
            if (disconnect) {
                disconnect.setAttribute("aria-expanded", "true");
            }
        }
    } else {
        if (afterDisconnect && disconnected) {
            disconnected.hidden = false;
        }
        if (params.get("sent") === "1" && !afterDisconnect && sent) {
            sent.hidden = false;
            if (request) {
                request.classList.remove("btn--primary");
                request.classList.add("btn--outline");
                request.textContent = "Recevoir un nouveau lien";
            }
        }
        // ?sent=expired renders the default emphasis: the pending state only lived in the session on production.
    }

    var messages = {
        already: "Votre compte Telegram est déjà connecté.",
        failed: "L'envoi du lien a échoué. Réessayez dans quelques instants."
    };
    var key = params.get("error");
    var message = key && Object.prototype.hasOwnProperty.call(messages, key) ? messages[key] : null;
    if (error && errorText && message) {
        errorText.textContent = message;
        error.hidden = false;
    }
})();
