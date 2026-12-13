# Design

## Context

- **This change builds on `add-outside-verifications-and-reserved-names` (D2).** D2 is implemented on `claude/outside-verifications-3ff1d1` and nearly merged. It provides:
  - **name reservations:** `ReservedNames`, `IdentityOperations.reserve(name, variants, owners, notes, by)`, the Reserved names admin page and `ReservedNamesPage.reserveHref(name, owner)`;
  - **outside verifications:** the counted Bluesky verifications that the Stewards page already shows as evidence;
  - **the `verifiedBy` chip** in the header's badge row;
  - **its Flyway migration, V119.** D3 (`add-delegated-verifiers`) takes the next number. This change takes whichever number is free when it is written.
- **Organizations today** (`clubs/organization-accounts`):
  - An individual account declares itself with `actor.organization` (key `self`; kind `trailOrganization` or `landManager`; about, contact, club). It is indexed into `organizations` (`OrganizationIndex.kt`; an unknown kind is stored as `trailOrganization`) and written by `OrganizationRepository`.
  - Domain verification is `HandleVerifier`, shown as `DomainBadge`. Classes come from `.gov`, `.mil` or `.edu`, or from an operator (`org_classes`).
  - The admin site's only organization queue is the stewardship and land-manager applications (`StewardsPage.kt`).
  - Views carry `organizationView` (in lists) and `profileView.organization` (`organizationProfile`).
  - The organization page's tabs come from `ProfileTexts.tabs(organizationKind)`, which gives Updates and Posts.
  - Clients read an unknown kind as a trail organization (`OrganizationTexts.kind`).
- **Scope was narrowed in the design round.** The proposal's gear-model catalog (`gear.model`, model picking in Edit gear, model pages, usage counts) is dropped for now (the user, 2026-12-12: "only need posts for now"). A brand is a reviewed organization kind with a posts-only page.
- **Design round** (`.impeccable/surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`, sketch `.impeccable/mocks/decision/add-brand-accounts-details.html`): 1A, the review notice from 8A, and product answers a to d as recommended. Every model-related choice fell away with the scope.

## Goals / Non-Goals

**Goals:**
- A brand shows as one only after an operator has checked its domain, and its name is reserved at the same moment.
- Brands gain no reach. Being a brand changes how an account is labelled, never where it shows up.
- The brand always knows where its review stands. Nobody else sees that.

**Non-Goals:**
- Gear models and catalogs, which are left to a later change.
- Club brands, and grants or club links for brands.
- Any automatic approval, whether from a domain suffix or from an outside verification. An outside verification is evidence for the operator, nothing more.

## Decisions

### The kind

- **`brand` joins the `actor.organization#kind` known values**, and the `kind` of `organizationView` and `organizationProfile`. This goes through the `lexicon-change` skill. The `actor` namespace is generated, so the change is the JSON, the generated code and `LexiconMirrorTest`.
- **`club.profile#kind` gains nothing** (pick a). A brand's identity is its own domain, and a club's records are written through a club sign-in, which a brand doesn't need.
- **`OrganizationIndex` stores `brand` as it is.** It no longer folds it into `trailOrganization`.
- **Organization settings saves a brand's record with no `club`.** A club it named before is dropped, and the save bar lists it (pick b).

### Review

- **`brand_reviews`** holds one row per DID:
  - `did`;
  - `domain`: the handle decided on;
  - `decision`: `approved` or `declined`;
  - `decided_by` and `decided_at`.

  A revoke writes `declined`. Each decision also goes into the existing admin audit (`AdminAudit`).
- **A brand counts while all of these hold** (`Brands.counted(dids)`, read time, `:server-appview`):
  - its `organizations.kind` is `brand`;
  - its row's decision is `approved`;
  - its row's `domain` equals its current verified handle (lowercased; `handle.invalid` never matches).

  Read-time counting means a domain that stops verifying hides the brand at once, and it comes back without a new review. A different domain is undecided, so the brand returns to the queue.
- **Classes never apply to a brand.** `autoClassOf` and `org_classes` are skipped for brands. The badge shows the domain alone.

### What views carry

- **A counted brand** is served like any organization: `organizationView` and `profileView.organization` with kind `brand`, its domain, and no class, club or grant.
- **An uncounted brand gets no organization side** in any view to anyone else. It is an ordinary account: no `organizationView` where one would name it, and no `profileView.organization`.
- **To its own account**, `profileView.organization` is present, with `kind: brand` and `brandReview`. The values are:
  - `waitingForDomain`: the handle isn't a verifying domain;
  - `waitingForReview`: no decision for the current domain;
  - `approved`;
  - `declined`.

  The client draws the brand's own profile header as others see it: ordinary unless `approved` (`OrganizationTexts.isShownAsBrand`).
- Every reader of `organizations` (`Organizations.kt` and the views that build `organizationView`) goes through one filter. That filter drops uncounted brands, so no path forgets it.

### What a brand may not do

- **No links or grants.**
  - `linksOf` never pairs a brand with a club, whichever side names the other.
  - Grant checks treat a brand as unlinked.
  - Grants never count for a brand. A land manager that switches to Brand loses its grant's effect at once, and an operator can still see and suspend the grant on the Stewards page.
- **No placement.** Nothing in feeds, search, suggestions or notifications reads the kind. This change adds no ranking input, and the spec pins that in a test: a search that returns a brand and an athlete orders them the same as before.

### Admin site

- **A Brands section on the Stewards page**, beside the applications (pick c). It lists declared brands with no decision for their current domain. For each it shows:
  - handle, name and about;
  - whether the domain verifies;
  - D2's counted outside verifications, as evidence;
  - any reservation of its name held by someone else.
- **Approve** is available only while the domain verifies and the name isn't reserved for another account. It carries "Reserve this name", ticked by default (pick d). On submit it writes the decision and calls `IdentityOperations.reserve` with the brand's name, its DID and its domain as owners, skipping the reservation when the brand already owns one by that name.
- **Decline**, and **Revoke** for an approved brand, are listed under "Decided brands". A revoke leaves the reservation alone: the operator edits it on the Reserved names page.
- Approving, declining and revoking are operator actions, audited like the others. A decision is refused if the brand's handle changed since the page loaded.

### Clients (design round)

- **Header (1A).** A counted brand shows:
  - a `MarkBadge` "Brand" kind chip;
  - the plain `DomainBadge` "✓ specialized.com", with no class;
  - D2's Verified by chip.

  The words are `OrganizationTexts.kind(BRAND)` ("Brand"), in `strings.xml` and, through `generateIosResources`, the iOS catalog.
- **Page.** `ProfileTexts.tabs(BRAND)` is Posts alone, and the page draws no tab row when there is a single tab. The posts list sits directly under the header. There are no Updates, grant summary or activities.
- **Organization settings (8A's notice):**
  - The kind choice offers Brand: "A maker of gear, such as bikes, shoes or skis."
  - For a brand, the club field and the Apply or link prompt are hidden.
  - An `AppBanner` notice gives the review status in the info tone: waiting for a domain, waiting for review, or declined, each with one line on what comes next. A declined notice points to a report to the operators.
  - The status comes from the signed-in account's own `getProfile`. `OrganizationSettingsPresenter` reads only the record today (`OrganizationRepository.own()`), so the repository gains `brandReview()`. That reads `organization.brandReview` from the account's own profile view. A failed read shows no notice, and the form still saves.
- **iOS** draws the same from the same states and texts: `OrganizationHeader.swift`, `ProfilePage.swift` and `OrganizationSettingsView.swift`.

### Privacy

- Brand declarations are public records. Reviews are operator data.
- `brandReview` goes only to the brand itself.
- An uncounted brand's organization side is held back from everyone else. Its record stays public in its repo, as every record is.
- Nothing private is read or derived. `privacy-model.md` and `.agents/rules/appview.md` gain `brand_reviews`, the counting rule and the subject-only field.

## Risks / Trade-offs

- **Older clients show a counted brand as a trail organization**, with an Updates tab. This is the existing unknown-kind rule. It is acceptable before launch: the page still reads as an organization, and it holds no grant.
- **An impersonator declares `brand`.** Nothing shows until an operator approves it, and the name check blocks approving a reserved name.
- **A brand loses its domain briefly.** It shows as an ordinary account until the domain verifies again. That is the same rule as classes.
- **Review load.** Every declared brand with a verifying domain lands in the queue. Brands are few, and accounts without a domain never reach the queue.

## Migration Plan

- One Flyway migration adds `brand_reviews`. The reverse is scripted in its comments.
- No backfill: no brand exists yet.
- Ship the AppView before the clients, so that a client offering Brand always meets an AppView that holds unreviewed brands back.

## Open Questions

None. The gear catalog is a later change of its own.
