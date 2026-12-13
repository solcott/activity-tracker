# Proposal

## Why

Brands are the accounts most likely to be impersonated, and the most likely to turn the app into an ad surface. Today anyone can declare an organization called "Specialized", and a domain handle proves control of a domain, not that the domain is the brand. This change gives a real brand one thing: being shown as the brand it is, once an operator has checked it, with its name reserved so nobody else shows under it. It deliberately gives brands nothing else: no reach into feeds, no sponsored placement, no grants.

## What Changes

- **Brands are a new organization kind.** An individual account declares `brand` in Organization settings. Clubs can't be brands.
- **A brand counts only once an operator has reviewed it.** It must have its own domain as its handle, verifying both ways, and an operator must approve it for that domain. No domain suffix grants a brand a class. Until then it is shown as an ordinary account to everyone else. A new domain needs a new review.
- **The brand sees where it stands.** Organization settings says whether it is waiting for a domain, waiting for review, or declined. Nobody else sees that status.
- **Approving reserves the brand's name** through the name reservations of `add-outside-verifications-and-reserved-names`. An account whose name is reserved for someone else can't be approved.
- **The brand page:** its Brand chip, its domain badge, any "Verified by" chip, about and contact, Follow, and its posts. It has no tabs, no trail updates and no activities.
- **What brands can't do:**
  - hold a stewardship or land-manager grant, or link a club;
  - get promoted or sponsored placement anywhere: feeds, search, suggestions and notifications treat a brand like any account;
  - post into feeds beyond what any account can post to its followers.

  A brand's posts and activities are ordinary records, under the usual visibility, blocks, mutes and moderation.

Out of scope:
- gear models: a brand's catalog, picking a model in Edit gear, model pages and usage counts are left to a later change;
- retailers, shops and service centres;
- challenges and prizes;
- affiliate links;
- reserved names themselves, which come from `add-outside-verifications-and-reserved-names`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `clubs/organization-accounts`: the `brand` kind, review before it counts, the brand's own review status, what a brand may not do, and the brand page.
- `admin/segment-tools`: operators review brands beside the organization applications, and approving reserves the brand's name.

## Impact

- **Lexicons:**
  - The `brand` value on `actor.organization#kind`, `organizationView.kind` and `organizationProfile.kind`.
  - `organizationProfile.brandReview`, sent to the brand's own account only.
- **AppView:**
  - A `brand_reviews` table of operator decisions (Flyway).
  - A brand is counted only while it is approved for its current verified domain. Until then no view serves its organization side to anyone else.
  - A brand never counts a club link or a grant.
  - Update `privacy-model.md` and `.agents/rules/appview.md`: reviews are operator data, and the status goes to its subject only.
- **Admin site:** a brand review queue beside the organization applications, with approve, decline and revoke, all audited, and Reserve this name.
- **Clients (Android, desktop, web and iOS):**
  - the Brand kind and review notice in Organization settings;
  - the brand header and its posts-only page.
- **Design round:** done (`.impeccable/surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`, Brand accounts round).
