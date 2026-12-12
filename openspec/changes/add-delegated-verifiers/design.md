# Design

## Context

- **This change builds on `add-outside-verifications-and-reserved-names` (D2), which another session is implementing now.** D3 starts only once D2 has merged. It reuses these parts of D2:
  - **`trusted_verifiers`**: the verifier's DID, the name the operator gave it, the operator's order, and who added it and when. Its admin page and audited actions come with it.
  - **The view fields `verifiedBy` and `verificationPaused`** on profile, organization and club views. Counting happens when a view is read, under the rule "the subject still has the verified handle and the name shown here".
  - **`VerificationTexts`** (`:app-common-api`): the neutral "✓ Verified by …" `MarkBadge` chip in the header's badge row, its sheet, and the subject-only paused chip.
  - **`ReservedNames`**, the reserved-name matcher, with its owners (DIDs and domains). D2's design leaves "vouched for by a verifier the reservation names" to D3.
  - **Its Flyway migration (V119).** D3's migration takes the next free number when it is written.
- **Organizations today** (`clubs/organization-accounts`) come in two forms:
  - **An individual account** declares itself with `actor.organization` (key `self`; kind `trailOrganization` or `landManager`; about, contact, club). It is indexed into `organizations` and written through the outbox by `OrganizationRepository`.
  - **A club** is an organization when `club.profile#kind` is `organization` or `landManager`. A club's records are written into the club's own repo through a sign-in as the club (`ClubSignIns`), as Edit club does.

  Domain verification is `HandleVerifier`, shown as `DomainBadge`. Classes come from `.gov`, `.mil` or `.edu`, or from an operator (`org_classes`). Neither form has a location of its own. A club has `homeLocation` and `homeArea`, and an individual organization has only its linked club's.
- **The organization page's tabs** come from `ProfileTexts.tabs(organizationKind)` (`ProfileTab`: Updates, Activities, Posts).
- **Boundaries.** A land manager's grant uses a GeoJSON boundary picked from `boundary_candidates`, checked with `Boundary` (`segments/Boundary.kt`, JTS).
- **Reindexing.** The repo reindexer (`RepoReindexer.request(did, collections = …)`) can reindex a single collection.
- **Design round** (`.impeccable/surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`, sketch `.impeccable/mocks/decision/add-delegated-verifiers-details.html`): the recommended picks throughout, except 2B. "Member of" lives only in the Verified by chip's sheet.

## Goals / Non-Goals

**Goals:**
- Operators trust a few governing bodies within a scope. Those bodies vouch for the organizations they know, with one level of delegation.
- A counted vouch is one more source behind D2's single "Verified by" chip. A league lists its teams.
- A vouch counts only while it still describes its subject, and the league learns when one stops matching.

**Non-Goals:**
- Rosters of athletes, vouches for athletes, and delegation deeper than one level (proposal).
- Any grant. A vouch never confers stewardship, land-manager jurisdiction or course grants.
- Honouring `app.bsky.graph.verification` (D2).

## Decisions

### Organization kinds

- `actor.organization#kind` and `club.profile#kind` gain `league` and `team` (open enums). A club's `organization` kind is a trail organization, as today.
- Organization settings and Edit club offer two new kinds:
  - **League**: "A governing body or league, such as a state high school cycling league."
  - **Team**: "A team or chapter."
- Older clients read an unknown kind as a trail organization (the existing rule). This is acceptable: the page still reads as an organization.

### The vouch record

- **`app.activitytracker.actor.vouch`** is a public record in the verifier's repo. Its key is the subject's DID (`key: any`; DIDs are valid record keys), so there is at most one vouch per pair, and vouching again is a put.
- **Required fields:**
  - `subject` (DID);
  - `handle` and `displayName`, as the subject had them;
  - `kind`, one of the organization kinds;
  - `relation`, an open enum: `member`, `chapter`, `team` or `district`;
  - `createdAt`.
- **Optional `mayVouch`**: the kinds the subject may vouch for in turn.
- **Writes and deletes.** An individual verifier writes and deletes through the outbox (a new `OutboxOperation` kind, like `OrganizationRepository`). A club verifier writes through its club sign-in, like Edit club. Revoking deletes the record.
- **Through the `lexicon-change` skill at implementation:** the JSON, the generated `actor` namespace, `Nsid.indexedCollections`, the indexer and the views.

### Indexing

- **Which records are kept.** The indexer keeps an `actor.vouch` only when its author is an organization when it arrives (a declared `actor.organization`, or a club of an organization kind). Every other record is dropped, which bounds the volume to organizations. Re-delivery is idempotent, an update replaces the record and a delete removes it.
- **An account that becomes an organization** has its `actor.vouch` collection reindexed (`RepoReindexer`, that collection only). This happens when its `actor.organization` is first indexed, or when its club's kind changes to an organization kind. Its earlier vouches then count once it is trusted.
- **Every kept record is stored.** Trust is decided at read time, so trusting, untrusting or rescoping a verifier needs no reindex.
- **Tables:**
  - `vouches`: author, subject, handle, display name, kind, relation, created and indexed times; key (author, subject); indexed by subject and by author.
  - `vouch_may_vouch`: author, subject, kind.

### Trust and scope

- **D2's `trusted_verifiers` gains these columns:**
  - `counts_outside` (boolean, default true): whether its `app.bsky.graph.verification` records count, as D2 does today.
  - `vouch_depth` (null when vouches don't count; 0 or 1);
  - the region: `vouch_boundary` (GeoJSON), `vouch_boundary_name` and its bounding box in 1e-7 degrees, all nullable for "anywhere".
- **A new table, `trusted_verifier_kinds`** (DID, kind), holds the kinds its vouches may cover. A row must count at least one of the two sources.
- **One table, one order.** The operator's order decides which chip shows first across Bluesky verifications and vouches alike (pick 7A).
- **Picking the region** uses the same `boundary_candidates` picker as a land manager's grant.
- **D2's admin actions gain these, each audited:** set what a verifier counts, set its kinds, set its region, and set its delegation.

### When a vouch counts

Decided when read (`Vouches`, `:server-appview`). For a subject S and a vouch V by author A:

1. **S is an organization now**: a declared account or a club of an organization kind.
2. **V still describes S:**
   - V's `handle` equals S's current verified handle, compared lowercased (`handle.invalid` never matches);
   - V's `displayName` equals S's name shown here, exact after NFC (a withheld reserved name never matches);
   - V's `kind` equals S's current kind.
3. **A is a root or a delegate, and V is within the root's scope.**
   - **Root.** A is a trusted verifier whose vouches count. A is an organization whose handle is a domain that verifies both ways. V's kind is among A's trusted kinds. S lies in A's region, if A has one.
   - **Delegate.** A is not a root. A has a counted root vouch R from a trusted T whose `vouch_depth` is 1. R's `mayVouch` includes V's kind, and that kind is among T's kinds. S lies in T's region. A delegate needs no domain of its own. A delegate's own `mayVouch` never counts.
4. **Where S lies.** S's location is its club's `homeLocation`, or the `homeLocation` of an individual organization's counted linked club. S lies in a region when `Boundary` holds that point; this adds `holds(point)` beside `holds(line)`. With no location, S never counts under a regional trust.

A root that is also vouched for by another root counts as a root. Vouches never chain past one delegate.

### What views carry

- **`verifiedBy`** (D2) gains vouch entries beside outside ones. Each entry has:
  - `source`: `outside` or `vouch`;
  - the root verifier's DID and the name the operator gave it, and `createdAt`;
  - for a vouch, its `relation`;
  - for a delegated vouch, `via`: the delegate's DID, verified handle and name shown here.

  **Order:** by the root's position in the operator's order; within one root, its own vouch first, then delegated vouches by date.
- **`verificationPaused`** (D2, to the subject alone) gains vouches. These are vouches that would count but for a changed handle, name or kind, each with what it was given for.
- **`organizationView.vouched`**: `{count, relation}` (the commonest relation among counted vouches), present only when the count is above 0. It drives the tab.
- **`app.activitytracker.actor.getVouched`** (`actor`, optional `relation`, `cursor`, `limit`): the organizations the actor's counted vouches cover. Each comes as an organization row with its kind and relation, sorted by relation and then name. Blocks between the viewer and a listed organization are applied. Organizations only, by construction.
- **`app.activitytracker.actor.getOwnVouches`** (signed in; `as` = the caller, or a club whose sign-in the caller holds and administers): every vouch that account wrote, each with:
  - the subject's current handle, name and kind;
  - `status`: `counted`, or a reason it doesn't count: `renamed`, `handleChanged`, `kindChanged`, `notOrganization`, `outOfScope`, `outsideRegion` or `verifierNotTrusted`.

  It also carries the caller's scope: the root's shown name, the kinds the caller may vouch for, the region's name, and the kinds it may delegate (only when it is a root with depth 1).
- **`app.activitytracker.actor.searchVouchable`** (`q`, `as`): organizations matching `q`, each with whether the caller may vouch for it, or why not (`kind`, `outsideRegion`, `nameReserved`). Rate-limited like search. Athletes are never listed.

### Reserved names owned through a vouch

- A reservation's owners may also list **verifiers**.
- An account or club owns the reservation when a listed verifier, as root or through its delegate, has a vouch for it that would count under the rule above **comparing the name as written in its record** rather than the name shown. This breaks the loop where a withheld name is never shown and so could never match.
- The admin site's reservation page adds "Verifier" as an owner type.

### Clients (design round)

- **Badge (1A):**
  - A vouch is another `verifiedBy` source behind D2's one chip.
  - The chip reads "✓ Verified by NICA", or "✓ Verified by Utah League · NICA" when delegated. The delegate's name is the one it was vouched under.
  - Words go in `VerificationTexts`.
- **Sheet (2B):** each source has its own line:
  - for a vouch: "Team in Utah League, verified Mar 3, 2026", plus "NICA verifies the Utah League" when delegated;
  - for Bluesky: D2's "Bluesky verified …".

  Each vouch line has an action, "Open Utah League", that opens the verifier's organization page. There is no "Member of" line in the header.
- **League tab (3A):**
  - The tab is named by `vouched.relation`: Teams, Chapters, Districts or Members, with the count.
  - It sits beside Updates and Activities (a new `ProfileTab.Members`) and lists `getVouched` rows grouped by relation when the relations are mixed.
  - It shows on individual organization pages and on club organization pages.
- **Verified organizations (4A, 5A, 6A):**
  - **Where it opens.** A row in Organization settings, and in Manage club for a club organization, opens `VerifiedOrganizationsScreen` (`:feature-settings`, with its own api, presenter and ui). The row shows only while `getOwnVouches` gives the account a scope.
  - **The page:**
    - a scope line ("NICA lets you verify teams in Utah.");
    - search through `searchVouchable`, 500 ms after typing stops, single flight, with out-of-scope results dimmed and their reason;
    - rows from `getOwnVouches`. A row's menu holds Revoke, which asks for confirmation.
  - **Vouching.** Picking a result opens a confirm sheet with:
    - the subject's name, handle and kind as they will be recorded;
    - the relation as a segmented choice, defaulting from the kind (team → Team, league → Member, landManager → District, else Member);
    - "May verify its own …" with the kinds it may delegate, only for a root with depth 1.
  - **Stale rows** read "Renamed from …", "Handle changed" or "Kind changed", each with "Not shown" and Verify again, which rewrites the record with the subject's current handle, name and kind.
  - **The subject's own page** shows D2's paused chip, "Utah League's verification paused".
- iOS draws the same from the same states and texts: `OrganizationHeader`, `ProfilePage`, `ClubPage`, `OrganizationSettingsView`, `ClubSettingsView` and a new `VerifiedOrganizationsView`.

### Admin site

- **Trusted verifiers (D2's page)** gains for each row:
  - what it counts (Bluesky verifications, vouches);
  - its kinds, its region and its delegation;
  - a warning while a vouching root isn't an organization with a verifying domain ("Vouches not counted: domain doesn't verify").
- **A verifier's detail** lists the vouches it wrote with their status, its delegates, and their vouches.
- **An account's page** shows the vouches about it, counted and not counted with the reason, and the vouches it wrote.
- **The stewardship and land-manager application review** shows counted vouches as evidence beside D2's outside verifications.
- **Reserved names** gains the Verifier owner type.

### Privacy

- **Vouches are public repo records about organizations.** Scopes and trust are operator data. Nothing private is read or derived.
- **No athletes.** No view lists or names an athlete through a vouch, and a vouch whose subject isn't an organization is never served.
- **Paused is subject-only.** `verificationPaused` stays with its subject. `getOwnVouches` goes to the author only, and its statuses are public facts (handles, names, kinds).
- **Documentation.** `privacy-model.md` and `.agents/rules/appview.md` gain `vouches`, the scope columns and the three queries.

## Risks / Trade-offs

- **A delegate renames itself into something misleading.** Its vouch from the root stops counting the moment its name changes, so its own vouches stop too until the root vouches again.
- **A rename silently drops a team's badge.** The league's list flags it with Verify again, and the team sees the paused chip.
- **Mass vouching by a compromised verifier.** Only trusted roots and their counted delegates count. An operator untrusts the root or clears its vouch scope, and every derived vouch stops at once (read-time counting).
- **Read-time cost.** Counting walks each candidate vouch and at most one root vouch per delegate. Subjects have few vouches; `getVouched` pages by author, with an index on (author, subject).
- **An organization with no location under a regional trust** can't be vouched for. The search says "outside region", and the organization can set a club home location.

## Migration Plan

- One Flyway migration (after D2's V119):
  - adds `vouches` and `vouch_may_vouch`;
  - adds the scope columns to `trusted_verifiers`, and `trusted_verifier_kinds`;
  - adds a verifier owner type to `name_reservation_owners`.

  The reverse is scripted in its comments.
- **No backfill.** Existing trusted rows keep counting Bluesky verifications (`counts_outside` defaults true) and count no vouches.
- **Older clients** ignore the new `verifiedBy` fields beyond those D2 defined, and the new tab and queries.

## Open Questions

None left from the design round.
