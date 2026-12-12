# Proposal

## Why

Many organizations and well-known athletes arrive with an atproto account that Bluesky, or a verifier Bluesky trusts, has already verified. That verification is public, in `app.bsky.graph.verification` records, and the app ignores it today. The opposite risk grows with each new organization kind: anyone can create a club named "US Forest Service" or declare an organization called "Specialized". A domain handle proves control of a domain, not that the domain is the entity. This change honours outside verifications from verifiers the operator trusts, and lets operators reserve well-known organization names so that only their real owners show under them.

## What Changes

- **Operators choose which outside verifiers to trust.** The admin site keeps a list of DIDs whose `app.bsky.graph.verification` records count. It starts empty, and an operator adds Bluesky's own verifier and any trusted verifiers they choose. The admin site records who changed the list and when.
- **Outside verifications are read, never written.** The AppView indexes `app.bsky.graph.verification` from Jetstream, keeping only records whose author is a trusted outside verifier, and showing them only on accounts and clubs here.
- **A verification counts only while it still describes the subject.** The subject must still have the verified handle, and the name shown here must still be the verified display name, the same rule Bluesky applies. A change to either voids it until the verifier writes again, and the subject alone sees that it paused.
- **What it shows, for athletes and organizations alike:** a "Verified by Bluesky" chip (with the name the operator gave the verifier) in the profile or organization header's badge row. An outside verification never sets a class and never grants anything.
- **Outside verifications support operator review.** The organization review queue shows any counted outside verification as evidence.
- **Operators reserve organization names.** A reservation holds a name, its common variants and the domains or DIDs that own it. Names are matched after normalising case, spacing, punctuation and confusable characters. Reservations are seeded from the organizations operators have reviewed.
- **A reserved name shows only on its owner.** When any account or club that doesn't own a reserved name uses it as its display name, views show its handle in place of the name, with a "Name reserved" note on its own page, and search doesn't list it under that name. A handle is never withheld, but one that starts with a reserved name gets the same note and isn't found by that name. Nothing is deleted, and the account keeps working. Owners are the DIDs and domains (while they verify) a reservation lists, their subdomains, and clubs linked to them; a counted outside verification is shown to operators as a suggested owner. D3 adds vouches.
- **Clients warn before it happens.** Create club, Edit club and Edit profile check the name against reservations as it is typed, and explain that it will show as the handle unless the account belongs to that organization; Organization settings says so while the account's name is reserved.

Out of scope: reserving athletes' own names, trademark disputes (handled by operators through reports), Bluesky labels, and writing verifications ourselves.

## Capabilities

### New Capabilities
- `identity/outside-verifications`: trusted outside verifiers, indexing `app.bsky.graph.verification`, when a verification counts, and how it shows.
- `identity/reserved-names`: reservations, name matching, how a reserved name shows on accounts that don't own it, and the create-time warning.

### Modified Capabilities
- `clubs/organization-accounts`: the organization page and badge show a counted outside verification; a reserved name is withheld from non-owners.
- `clubs/club-page`: Create club and Manage club warn about a reserved name.
- `profile/profile-page`: the profile header shows a counted outside verification, a paused one to its subject, and a withheld name; Edit profile warns about a reserved name.
- `admin/account-tools`: trusted outside verifiers and name reservations, each with an audit trail.
- `admin/segment-tools`: the application review shows a counted outside verification as evidence, and offers reserving the organization's name.

## Impact

- **Lexicons:**
  - No new records.
  - `verifiedBy` (outside), `verificationPaused` (to the subject only) and `nameReserved` fields on profile, club and organization views.
  - A `checkName` query for the create-time warning.
- **AppView:**
  - Index `app.bsky.graph.verification` from Jetstream for trusted verifiers only, and add it to `Nsid.indexedCollections`.
  - Store trusted verifiers and reservations as operator data, via a Flyway migration.
  - A name normaliser with a confusables table. Look for an established library first (the ICU4J skeleton).
  - Withhold reserved names in every view and in search.
  - Update `privacy-model.md`: verifications are public, and nothing private is read.
- **Admin site:** trusted outside verifiers, and name reservations with their variants and owners.
- **Clients:**
  - The "Verified by" line on profile and organization pages.
  - The handle in place of a withheld name, with its note.
  - The reserved-name warning in Create club and Organization settings.
- **Design round:** when this change is proposed in full (design, specs, tasks), its client surfaces go through an Impeccable design round before the specs are written.
