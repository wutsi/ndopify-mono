# Choose the property category before the type in the Telegram onboarding

**Date:** 2026-12-18 · **Status:** proposed

**Decision:** approach A — ask *Résidentiel* or *Commercial* first, then offer only the property types
`OfferPropertyRules` offers for that category and the transaction.

## Intent

The Telegram onboarding currently asks for a property type directly and offers every type — including *Terrain*
and *Immeuble* for a rental, and a separate *Villa* that `OfferPropertyRules` does not have. An agent can therefore
register a rental that Partner Central would refuse. The Telegram flow must follow the same category → type rules
as *Proposer un bien*.

## Goals

- Step 1 first asks the category: *Résidentiel* (pour y habiter) or *Commercial* (pour une activité), the two
  labels of *Proposer un bien*.
- The type question that follows offers only the types the chosen category allows for the transaction, in
  `OfferPropertyRules` order and with its labels:
  - rental · Résidentiel: Appartement, Villa, maison, Chambre, Studio, Duplex;
  - rental · Commercial: Bureau, Boutique, local commercial, Entrepôt, local industriel;
  - sale maps are defined in the same rule table for the future sale story: Résidentiel adds Terrain (no Chambre);
    Commercial adds Terrain and Immeuble entier.
- A rental never offers Terrain nor Immeuble; there is no separate Villa type (`HOUSE` covers *Villa, maison*).
- The chosen category is stored on the draft and used at confirmation; it is no longer guessed from the type.
- The type question includes *Retour* to change category. A stale, forged or cross-category type/action is re-asked
  without saving.
- Editing *Type de bien* from the recap starts again at the category question.

## Non-goals

- No change to *Proposer un bien*, *Trouver un bien*, the mandate edit page or their rules.
- No sale conversation, no rental-terms change, no new recap row or confirmation copy.
- No prototype/PRD edit in this change: `docs/prd/004-telegram-property-onboarding/prototype/` is already being
  changed by story #783; this rule supersedes its old type lists for the implemented Telegram flow.

## Constraints

- `ndopify-server` cannot depend on `ndopify-partner-central`; `OnboardingRules` mirrors `OfferPropertyRules`'s
  category/type tables and labels, pinned by tests, as the web script mirrors the Kotlin rules.
- The conversation stays channel-neutral: category and type buttons use semantic actions
  (`category:<PropertyCategory>`, `type:<PropertyType>`, `type-back`) and the Telegram adapter only prefixes `onb:`.
- Migration: add a nullable `property_category` column on `T_ONBOARDING_DRAFT` (next free common migration,
  `V45_1__property-onboarding-category.sql` on current `main`). Backfill existing drafts from their stored type
  with the old category mapping; a pre-change draft whose type is not offered by the new rental rules is sent back
  to the category question with its type cleared.
- French UI text; labels copied from *Proposer un bien*'s `PROPERTY_TYPE_LABELS`.

## Approaches

1. **Category question, then filtered type buttons (chosen).** Mirrors *Proposer un bien*, removes the
   *Autre type* sub-step, and makes the monthly rental flow reject Terrain/Immeuble by construction. Adds one
   question and a draft column.
2. **Keep the single type question and only remove Terrain/Immeuble.** Smaller, but still cannot present types by
   category as *Proposer un bien* does, and the sale flow would need the change later anyway.

## Design

- `OnboardingRules`: replace `MAIN_TYPES`/`MORE_TYPES` with `propertyTypes(category, listingType)` and
  `typeFits(category, type, listingType)` mirroring `OfferPropertyRules.categoriesByType` and
  `OfferPropertyRules.propertyTypes`/`typeFits`, plus the offer-property labels for every type. Remove the old
  `category(type)` derivation from onboarding.
- `OnboardingDraftEntity`: add `propertyCategory: PropertyCategory?`; `OnboardingStep` adds `PROPERTY_CATEGORY`;
  `OnboardingStep.PROPERTY_TYPE_MORE` is removed.
- `OnboardingActions`: add `category(PropertyCategory) = "category:<name>"`; keep `TYPE_BACK` to return to the
  category question.
- `OnboardingCopy`: `entry()` sends the intro then the category prompt (*Étape 1 sur 6 · Catégorie*, question
  *Le bien est-il pour y habiter ou pour une activité ?*, buttons *Résidentiel* / *Commercial*). The type prompt
  (*Étape 1 sur 6 · Type de bien*, *Quel type de bien ?*) renders that category's allowed types plus *Retour*.
  Invalid typed answers re-ask the current question with *Choisissez la catégorie du bien.* or *Choisissez le type
  de bien dans la liste.*
- `OnboardingConversationService`: `start` resets to `PROPERTY_CATEGORY` and clears category/type; a category
  action saves it and sends the filtered type prompt; a type action is accepted only when it fits the saved
  category and the rental transaction; confirmation uses `draft.propertyCategory`.
- Existing drafts: `normalized` sends a draft whose saved type no longer fits the rental rules back to the
  category question without clearing the other answers.
- Tests: pin the exact category/type maps and labels (rental and sale) and that Terrain/Immeuble are absent from
  rentals; update copy/conversation tests for the category step, *Retour*, stale/cross-category actions and the
  type edit; update endpoint walk helpers and assert the created mandate/listing carry the chosen category;
  migration/repository test for `propertyCategory`.

## Left to the builder

- Exact wording of the category prompt's detail labels if the simple *Résidentiel* / *Commercial* buttons need a
  hint line in chat.
- Whether the sale maps stay private until #750 or are exposed as `OnboardingRules.propertyTypes` now (the design
  expects them pinned in tests either way).
- Any test fixture or SQL seed that inserts a draft row directly needs the new column.
