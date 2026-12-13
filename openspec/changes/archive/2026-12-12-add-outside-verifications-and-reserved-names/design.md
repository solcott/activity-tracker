# Design

## Context

- **Verification today is the domain alone.** An organization is shown as verified while its handle is a domain that verifies both ways (`clubs/organization-accounts`, `HandleVerifier`), drawn as the neutral `DomainBadge` ("✓ slco.gov · Government") in the header's badge row beside the kind and "Follows you" (`OrganizationHeaderUi.kt`, iOS `OrganizationHeader.swift`). Athletes have no badge at all. Classes come from `.gov`/`.mil`/`.edu` or an operator (`org_classes`).
- **"Operator review" and vouches don't exist as verification yet.** The admin site's only organization queue is the stewardship and land-manager applications (`admin/segment-tools`). Vouches arrive with `add-delegated-verifiers` (D3), which builds on this change's trusted-verifier table.
- **Bluesky's verification record** (`app.bsky.graph.verification`, in the verifier's repo, TID key): `subject` (DID), `handle` and `displayName` as they were when verified, `createdAt`. Bluesky counts one only while the subject's current handle and display name both still match, and only from verifiers it trusts; its app shows "verified by" the issuers.
- **Names here are ours.** An account's name is its `app.activitytracker.actor.profile` `displayName`; a club's is its `club.profile` name. The AppView doesn't index Bluesky profiles. Organization settings has no name field: an individual organization's name is edited in Edit profile.
- **Lists already fall back to the handle.** Every row and header shows the handle when a view has no `displayName`.
- **ICU4J** (`com.ibm.icu:icu4j` 79.1, Unicode licence, maintained) has `SpoofChecker.getSkeleton(CharSequence)`, UTS #39's confusable skeleton, stable since ICU 58, and `Normalizer2`'s NFKC case fold. Skeletons may differ between ICU releases.
- **Design round** (`.impeccable/surfaces/itytracker-app-profile-profileheaderui-kt-0fc9c057.md`): the recommended picks were taken throughout.

## Goals / Non-Goals

**Goals:**
- Honour outside verifications from operator-trusted verifiers, under Bluesky's own matching rule, as a badge and nothing more.
- Keep well-known organization names off accounts that don't own them, without deleting or breaking anything, and with no work for older clients.
- Warn before a creator picks a reserved name.

**Non-Goals:**
- Writing verifications ourselves, Bluesky labels, trademark disputes, and reserving athletes' own names (proposal).
- Vouches, delegated verifiers and their scopes (D3), brand accounts (D4).
- Withholding handles: a handle is the account's identity and always shows.

## Decisions

### Trusted verifiers are operator data

- `trusted_verifiers`: the verifier's DID, the **name shown for it** (set by the operator, never read from the verifier's profile, so a trusted verifier can't rename itself into something misleading), a position (the operator's order), who added it and when. Starts empty. Adding and removing go through the admin site's audited operator actions.
- D3 adds its scope columns (kinds, region, delegation) to this same table rather than a second one.

### Indexing `app.bsky.graph.verification`

- Add it to `Nsid.indexedCollections`. The indexer keeps a record only when its author is a trusted verifier **now**; everything else is dropped on arrival, so the volume is bounded by the operator's list.
- Records are kept **whatever the subject**, not only subjects with an account here: they are public, few, and an athlete who joins later then shows their verification at once. Views serve them only for accounts and clubs here. (The proposal said subjects with an account; this is the same exposure with less to recheck.)
- Trusting a verifier reindexes its repo's `app.bsky.graph.verification` collection through the existing repo reindex (`admin/repo-reindex`), so its earlier records count. Untrusting deletes its rows.
- Idempotent on redelivery; a delete removes the row; an update replaces it.

### When a verification counts

Counted when read, for each subject:
1. its verifier is still trusted;
2. the record's `handle` equals the subject's current **verified** handle (handles compare lowercased; `handle.invalid` never matches);
3. the record's `displayName` equals the subject's **name shown here** exactly, after Unicode NFC (the account's profile name, or a club's name).

The name shown here, not Bluesky's, is what must match: the chip vouches for the name it sits beside, and it needs no Bluesky profile indexing. A withheld reserved name (below) never matches, since it isn't shown. Several counted verifiers are served in the operator's order.

- *Alternative:* index `app.bsky.actor.profile` for verified subjects and match Bluesky's name. Rejected: it matches Bluesky exactly but could put "Verified by Bluesky" beside a name Bluesky never saw.

### Reservations and name keys

- `name_reservations` (the name as written, notes, audit) with `name_reservation_variants` (more names, as written) and `name_reservation_owners` (a domain or a DID). Reservations are few; the AppView loads them into a `ReservedNames` matcher at start and after each admin change.
- **Name key** (`NameKey`, `:server-appview`, JVM only): NFKC case fold, decompose (NFD) and drop non-spacing and enclosing marks, so accents don't escape a reservation, then every character that isn't a letter, spacing mark or digit (spaces, punctuation, symbols, emoji), then ICU4J's skeleton, then NFKC case fold again. "Speciàlized", "S P E C I A L I Z E D" and "Ѕpecialized" (Cyrillic Ѕ) share a key. Whole-name matching only, so "Patagonia Smith" doesn't match "Patagonia".
- Keys are never stored: the matcher recomputes them from the names as written, so an ICU upgrade can't leave stale keys.
- **Applies to every account's and club's name**, athletes included (design round, pick d): an athlete account named "Specialized" that never declares itself an organization would otherwise slip past.
- **Owners.** An account or club owns a reservation when its DID is listed, or its verified handle is a listed domain or a subdomain of one (`team.specialized.com`), or it is a club with a counted link to an owning organization (its staff). A listed domain counts only while it verifies both ways. A counted outside verification never makes an account an owner on its own; the admin site shows it as a suggestion to add (pick f). D3 adds "vouched for by a verifier the reservation names".
- **Seeding.** The admin site offers "Reserve this name" on an organization's account page and in the application review, filled with its name and domain.

### Withholding a name

- When a non-owner's name has a reserved key, every view **leaves `displayName` out** and sets `nameReserved: name`. Lists, feeds, search results, trail updates and older clients then show the handle with no client change (pick 3A). Nothing is deleted, and the record is untouched.
- **Handles** are never withheld. A non-owner whose handle's first label has a reserved key gets `nameReserved: handle` (its name, if not itself reserved, still shows).
- **Search** doesn't match a withheld name, nor a handle whose first label is reserved, by that text; such accounts stay findable by the rest of their handle and by DID. Results are filtered by the matcher after the SQL query.
- The owner sees their own name withheld too (it is how everyone sees them), with the Edit profile warning.

### What views carry

- `verifiedBy`: the counted verifications, each `{verifier, name (operator's), createdAt}`, in the operator's order, on `profileView`, `profileViewBasic` (headers only need the first), `organizationView`, `organizationProfile` and the club views.
- `verificationPaused`: to the subject alone, the verifications that would count but for a name or handle change, each with the name and handle it was given for.
- `nameReserved`: `name` or `handle`, absent otherwise.
- `app.activitytracker.actor.checkName` (query, signed in): `name`, optional `subject` (a club the caller edits, or the caller). Returns `reserved` and, when reserved for someone other than `subject`, the reservation's `name` as written. Never variants or owners (pick g). Rate-limited like search.

### Clients (design round)

- **Verified by** (pick 1A): a neutral `MarkBadge` chip "✓ Verified by Bluesky" in the header's badge row after the domain badge, for athletes and organizations alike, on the profile, organization and club headers. With several, the chip names the first; tapping opens a sheet listing each verifier and its date. Words in a new `VerificationTexts` (`:app-common-api`).
- **Withheld name** (picks 2A, 3A): the handle as the title, and a plain "Name reserved" chip whose sheet explains, never naming the reserved organization or its owner. Lists get nothing new.
- **Typing warning** (picks 4A, 5A): Create club, Edit club and Edit profile check the name through `checkName` 500 ms after typing stops (single flight, latest wins), and show the field's supporting text in the warning tone, naming the reservation and the handle it will show as; Save and Create stay enabled. Organization settings shows an `AppBanner` notice while the account's current name is reserved, with Edit profile as its action. A failed check shows nothing.
- **Paused** (pick 6A): the subject's own header shows "Bluesky's verification paused" in the chip's place; its sheet names the name and handle it was given for.
- iOS draws the same from the same states and texts.

### Privacy

All of it is public or operator data: verification records are public repo records, reservations and trusted verifiers are operator data, and withholding hides public data rather than revealing any. `verificationPaused` goes only to its subject. Nothing private is read or derived. `privacy-model.md` and `.agents/rules/appview.md` gain the new tables and fields.

## Risks / Trade-offs

- **An innocent club loses its name.** A local "Specialized Riders" club whose whole name normalises to a reserved one shows as its handle. Mitigation: whole-name matching, the quiet chip, the warning at creation, and an operator can add it as an owner.
- **A verified athlete changes their name and loses the chip** until the verifier writes again. That is Bluesky's rule; the paused chip tells them why.
- **Bluesky's verifier writes many records.** Bounded by trusted authors only; rows are small.
- **ICU4J adds about 14 MB** to the AppView image. Server only; no client carries it.
- **Skeleton changes between ICU releases** could change which names match after an upgrade. Keys are recomputed at start; the upgrade's PR runs the reservation tests.

## Migration Plan

One Flyway migration adds the five tables, with the reverse scripted in its comments. No backfill: both lists start empty. Clients that don't know the new fields keep working: a withheld name is simply absent.

## Open Questions

None left from the design round.
