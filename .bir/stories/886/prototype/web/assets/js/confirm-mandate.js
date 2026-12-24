// Ndopify — confirmation page (confirm-mandate.html): only enhances. Without JavaScript the success state renders
// (what a normal navigation lands on) and the server answers every link and form.
// PROTOTYPE ONLY: ?state=ready|success|expired|already-confirmed|invalid|unavailable shows one state (default
// success); &type=listing points "Refaire ma demande" to Partner Central's listing wizard (search or unknown type
// otherwise); &partner=none omits the redo link, as a tenant without partnerCentralUrl; the ready form moves to the
// success state (production posts /confirm-mandate and redirects 303 to ?done=1).
(function () {
  'use strict';

  var STATES = ['ready', 'success', 'expired', 'already-confirmed', 'invalid', 'unavailable'];
  var REBOOK_SEARCH = 'https://partner.ndopify.com/find-property';
  var REBOOK_LISTING = 'https://partner.ndopify.com/offer-property';
  var params = new URLSearchParams(window.location.search);

  function show(state) {
    document.querySelectorAll('[data-confirm-state]').forEach(function (section) {
      section.hidden = section.getAttribute('data-confirm-state') !== state;
    });
  }

  var requested = params.get('state');
  if (requested && STATES.indexOf(requested) !== -1) {
    show(requested);
  }

  var rebook = params.get('type') === 'listing' ? REBOOK_LISTING : REBOOK_SEARCH;
  var noPartner = params.get('partner') === 'none';
  document.querySelectorAll('[data-redo]').forEach(function (link) {
    if (noPartner) {
      link.hidden = true;
    } else {
      link.href = rebook;
    }
  });

  var form = document.querySelector('[data-confirm-form]');
  if (form) {
    form.addEventListener('submit', function (event) {
      event.preventDefault();
      window.location.href = 'confirm-mandate.html?state=success';
    });
  }
})();
