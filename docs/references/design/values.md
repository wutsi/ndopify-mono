# Values

Part of the [Ndopify design system](../../../DESIGN.md).

## Displaying values

Every value shown to a user goes through the module's `TenantFormatter` (tenant's locale, time zone, formats and
currency) — never a hard-coded pattern, separator or "FCFA". Which method depends on what the value is:

- **Amounts, displayed: short.** `compactMoney` — "80K FCFA", "152,5K FCFA", "1,25M FCFA", "1,5G FCFA": K with one
  decimal at most, M and G with two, rounded half-up, trailing zeros dropped, the tenant's decimal separator; the unit
  is the smallest that reads under 1000 (999 950 → "1M", never "1000K"); under 1 000 the amount is exact ("750 FCFA").
  A page script that shows an amount (ex: a live price preview) formats it the same way, reading the separator from
  `data-decimal-separator`, never re-deriving it. A period follows with " / mois".
- **Amounts, edited: in full.** An amount input shows and accepts the whole number ("10 000 FCFA", see [*Form fields ›
  Amount*](forms.md#form-fields)), pre-filled with `#numbers.formatInteger(value, 1, 'WHITESPACE')` — never the short form.
- **Amounts in a contract, an offer to sign or any legal text: in full**, never short.
- **Counts and areas:** `count` — the tenant's `numberFormat`, no decimals, a non-breaking thousands space ("1 200
  m²"). Never the K/M/G form, which is for money only.
- **Dates:** the tenant's `dateFormat`, always with the year, never shortened to fit a phone. Within a few days of the
  tenant's today (`formatter.today(clock)`, its time zone, never the server's), a relative label may replace the date:
  "Aujourd'hui", "Demain", "Aujourd'hui · 10:30". A date with its weekday uses `date(date, pattern)` in the tenant's
  locale ("sam. 7 novembre 2026 à 10:30").
- **Phone numbers:** shown in the international format (see [*Form fields › Phone number › Display*](forms.md#form-fields)) as a `tel:` link,
  with a WhatsApp button beside it (`btn--compact`, `https://wa.me/<digits>`, the E.164 digits without the `+`). The
  customer replies to the agent on WhatsApp, so a contact block leads with it; no `mailto:` reply path.
