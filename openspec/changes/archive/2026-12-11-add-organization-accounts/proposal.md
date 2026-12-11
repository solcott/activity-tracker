# Proposal

## Why

Only a club can be an organization today, and the only organization role is trail steward. The land managers whose datasets already set official trail status (Draper City, a county parks department, a Forest Service ranger district) have no way to appear as themselves, and many already hold an atproto account with a domain handle they would rather keep than recreate as a club. This change makes "organization" a property of any DID, and adds land managers as the first new kind. It is the foundation the later kinds (race organizers, leagues, brands) build on.

## What Changes

- **Any DID can be an organization.** An account declares itself one with a public `actor.organization` record in its own repo. A club stays one through its profile's `kind`. Both shapes get the same organization page, badge and grants.
- **A two-way link between an organization and a club.** The organization's record names a club, and the club's profile names the organization. The link counts only while both sides agree. A linked club is the organization's staff: its owners, admins and `steward` members post for it.
- **Grants require a club.** An organization with no linked club (and that isn't a club itself) can be verified and shown with a badge, but can hold no stewardship or land-manager grant. Every record that counts for a grant is written by a club, into its spaces, by a member holding a role.
- **Verification has three levels.**
  - A domain handle that verifies (exists today).
  - Automatic classes from registry-gated domains: `.gov` and `.mil` show as Government, and `.edu` shows as Education.
  - Operator review on the admin site, which can set the class for organizations whose domain doesn't carry one, as many cities and counties don't.
- **Grants are keyed by the organization's DID**, not the club's. Today's stewardships move over unchanged, since a club-only organization's DID is its club's.
- **Grants lapse.** As today, a grant lapses 7 days after the organization's domain stops verifying. It now also lapses at once when the link breaks.
- **Land managers are a new kind.** A land manager applies for a jurisdiction. An operator approves it with a boundary picked from a public boundary dataset, or drawn when none fits. A land manager posts trail updates like a steward, and they rank with its dataset status, above stewards. A dataset mapping can name the land manager's DID, so "set by Draper City" opens its organization page.
- **BREAKING (data):** stewardship rows are rekeyed from club DID to organization DID by a migration. Clients need no change, because a club-only organization's DID is the club's.

Out of scope, each a later change: race and event organizers, delegated verifiers (a league verifying its teams), honoring Bluesky's `app.bsky.graph.verification` records, brands, and reserved organization names.

## Capabilities

### New Capabilities
- `clubs/organization-accounts`: the organization declaration, the two-way club link, verification levels and classes, the organization page, and the land-manager kind and its grant.

### Modified Capabilities
- `clubs/trail-stewards`: grants keyed by the organization's DID, the club link required for grants, applications from a linked club, the domain checked being the organization's, and the link-break lapse.
- `segments/trail-updates`: updates shown under the linked organization, and land-manager updates ranking with the land manager's dataset above stewards.
- `segments/official-trail-status`: a dataset mapping may name the land manager's organization DID, and views carry it.
- `admin/segment-tools`: the review queue covers land-manager applications, the organization and its link, classes, and boundary picking.

## Impact

- **Lexicons:** a new `app.activitytracker.actor.organization` record; an `org` field and a `landManager` kind on `club.profile`; a `role` field on `club.stewardshipApplication`; organization fields on profile, club, segment and path views.
- **AppView:**
  - Index `actor.organization` from Jetstream (add it to `Nsid.indexedCollections`).
  - Resolve links, and rekey stewardship tables to organization DIDs (Flyway migration).
  - Store polygon boundaries and match subjects against them in Kotlin, keeping the SQL H2-portable.
  - Rank land-manager status, and update `privacy-model.md`.
- **Admin site:** classes, the link and boundary picking in the review queue.
- **Clients:**
  - Organization settings on an account: declare it, and link a club.
  - Linking from Manage club.
  - The organization page for individual DIDs.
  - Badges with classes.
- **Data:** public boundary datasets (PAD-US, USFS administrative boundaries, BLM administrative units), imported for operators to pick from.
