# Proposal

## Why

Athletes already type brands and models into their gear by hand, so "Specialized Stumpjumper EVO" is spelled a dozen ways and carries no photo or specs. Brands are also the most likely accounts to be impersonated, and the most likely to turn the app into an ad surface. This change gives a verified brand one useful thing: publishing its own models, which athletes can pick when they add gear. It deliberately gives brands nothing else: no reach into feeds, no sponsored placement, and no view of who uses their gear.

## What Changes

- **Brands are a new organization kind.** An account declares `brand`. No domain suffix grants a brand a class, so a brand shows a badge only once its domain verifies and an operator has reviewed it. Until then it is shown as an ordinary account.
- **A brand publishes models.** A new public `gear.model` record in the brand's repo holds:
  - a name, the gear type and kind;
  - an optional model year, weight, photo and product link (https on the brand's own verified domain);
  - a status of current or discontinued.

  The AppView indexes models only from brands that are verified and reviewed.
- **Athletes can pick a model when adding gear.** Typing a brand in Edit gear suggests the verified brand. Choosing it offers the brand's models, filtered by the gear type. Picking one fills the brand, model, kind and weight, all of which stay editable, and stores an optional `model` reference on the gear item. Free text keeps working for any brand, verified or not.
- **The model reference follows the item's visibility.** A gear item lives in the athlete's repo or their tier space, as today, and so does its model reference. Brands never learn who chose their models.
- **The brand page:** its badge, about, a catalog of models grouped by type, and Follow. A model's page shows its details and the brand's link. A count of athletes using a model is shown only as a total over public gear items, and only once it reaches 10.
- **What brands can't do:**
  - no promoted or sponsored placement anywhere;
  - no posting into feeds beyond what any account can post to its followers;
  - no access to private gear data;
  - no challenges or prizes.

  A brand's posts and activities are ordinary records, under the usual moderation.
- **Model records are untrusted input.** They are held to their lexicon's bounds, a product link off the brand's domain is dropped, and labels apply to models as to any record.

Out of scope: retailers, shops and service centres; sensors and device catalogs (devices already come from activity files); affiliate links; and reserved brand names (in `add-outside-verifications-and-reserved-names`).

## Capabilities

### New Capabilities
- `gear/brand-catalog`: the `gear.model` record, which brands' models are indexed, the brand page's catalog and model pages, and the public usage count.

### Modified Capabilities
- `clubs/organization-accounts`: the `brand` kind, which shows a badge only once an operator has reviewed it, and the limits on what a brand account may do.
- `gear/gear-items`: an optional model reference on a gear item, and Edit gear's brand and model suggestions.
- `admin/segment-tools`: the organization review queue covers brands and their domains.

## Impact

- **Lexicons:**
  - The `brand` value on `actor.organization#kind`.
  - A new public `gear.model` record.
  - An optional `model` strong reference on `gear.item`.
  - `searchBrands`, `getBrandModels` and `getModel` queries.
- **AppView:**
  - Index `gear.model` from Jetstream for reviewed brands only, and add it to `Nsid.indexedCollections`.
  - Validate product links against the brand's domain.
  - Compute public-only usage counts with a floor of 10.
  - Update `privacy-model.md`: model references never leave their tier, and counts come from public items only.
- **Admin site:** brand review on the organization queue.
- **Clients:**
  - Brand and model suggestions in Edit gear.
  - The brand page with its catalog, and the model page.
  - Catalog management in a brand's organization settings: add, edit and discontinue models.
- **Design round:** when this change is proposed in full (design, specs, tasks), its client surfaces go through an Impeccable design round before the specs are written.
