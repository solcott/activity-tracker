# Design

## Context

- **Organizations are clubs today.** `club.profile.kind` is `club` or `organization`, and `organization` means a trail organization. Stewardship (`clubs/trail-stewards`) is AppView state keyed by the club's DID: its applications, an operator's decision and audit, an area stored as a box in 1e-7 degrees, and named subjects. A subject counts toward a box when its stored bounding box lies wholly within it (`boxWithin`).
- **Trail updates are written as the club,** into its public `app.activitytracker.space.clubTrails` space, and synced by the space syncer. The group host doesn't record which member wrote a record: an update written as the club doesn't say which admin wrote it (`add-trail-stewards` design). Attribution therefore reaches the club, and the club's role list is the audit trail.
- **Land managers appear only as datasets.** `segments/official-trail-status` reads their layers and shows a plain-text "set by" from the dataset mapping. `add-trail-stewards` listed land managers' own accounts as a non-goal; this change takes that up.
- **The AppView already verifies handles both ways** for accounts and clubs (`identity/handle-verification`), and rechecks them on `#identity` events and after 24 hours.
- **`jts-core` is already in the version catalog.**

## Goals / Non-Goals

**Goals:**
- One organization model keyed by DID, whether the DID is a club or an individual account.
- Every record that counts for a grant comes from a club, written by a member holding a role.
- No change for today's stewards and their clients.

**Non-Goals:**
- Recording which member wrote a club's update. The group host doesn't offer it, so this design doesn't depend on it.
- Delegated verifiers, Bluesky verifications, race organizers and brands (proposal: out of scope).
- Policing organization names. An operator can still label an impersonating account through the app's labeler.

## Decisions

### The organization is the DID

```
  individual DID ---- actor.organization{club} ----+
                                                   |  both agree => linked
  club DID ---------- club.profile{org} -----------+
  club-only org: org DID == club DID (no link record needed)
```

- **Individual accounts declare themselves** with a public `app.activitytracker.actor.organization` record (key `self`) in their own repo: `kind` (open enum: `trailOrganization`, `landManager`), `about`, `contact`, and an optional `club` DID. It is indexed from Jetstream like any repo record. It is public, as every repo record is, so the contact must be the organization's, as stewardship applications already require.
- **Clubs** keep `club.profile.kind`. It gains `landManager` (an open enum, so older clients read it as `club`), plus an optional `org` DID naming the account the club is staff for.
- **The link counts only when both sides name each other.** The AppView derives it when read, from `organizations.club_did` and `clubs.org_did`, and stores no link table. Each side names at most one other, so a link is one-to-one by construction, and either record changing takes effect on the next read with nothing to reindex. A second club naming the same organization doesn't count while the organization names another.
- *Alternative:* an organization record stored in the club's space and pointing back at the individual DID. Rejected: the individual's side would then be asserted by the club, and only the individual's own repo can prove the individual agrees.

### Grants are keyed by the organization's DID, and exercised by its club

- The stewardship tables rename `club_did` to `org_did`, and grants gain `role` (`steward` or `landManager`). A migration copies today's rows unchanged, since each one's org DID is its club DID.
- An update applies to a grant when it was written by the grant's **current** linked club (or by the org itself when it's a club). If a link breaks, the old club's updates stop counting at once, even ones already indexed. Applying is checked when an update is read, not when it is stored, as `club` reports are today.
- **Applications** stay `club.stewardshipApplication` in the club's space, with a new `role` field. When the club is linked, the application is the linked organization's; when it isn't, it is the club's own.
- **Relinking** to a different club puts the grant in `waitingForClub` until an operator confirms the new club (`stewardships.club_did` records the club an operator confirmed). A new club means new staff, and the operator approved the old one. With no club acting for it, the grant is `unlinked`.
- **A land manager's boundary** is stored on its grant (`stewardships.boundary`, GeoJSON, with its name and source), its bounding box in the grant's area columns, so the bbox prefilter stays the one H2-portable query a steward's box already uses.

### Verification levels and classes

- **L1:** the organization's domain handle verifies (existing `HandleVerifier`). For a linked pair, the organization's domain is what counts; the club needs no domain of its own.
- **L2 classes:** derived from the verified handle's public suffix. `gov` and `mil` give `government`, and `edu` gives `education`. Only these registry-gated TLDs count. A `.us` locality domain or a `.org` does not, because anyone can register one.
- **L3:** an operator can set a class on the admin site after review, with the usual audit. An operator-set class still requires L1, and lapses with it.
- **Views** carry `verification: {domain, class, classSource: auto|operator}` on profile, club and organization views. Badges read "✓ slco.gov · Government".

### Land managers

- **Same capability as stewards.** A land manager posts `club.trailUpdate`s through its linked club, using the same sheet. Its status ranks as a land-manager source, alongside its dataset. Among land-manager sources the stricter state leads, and both are shown when they disagree. All land-manager sources rank above stewards, as datasets do today.
- **The jurisdiction is a polygon.** Operators pick a boundary on the admin site from public datasets the segment importer staged (to start, Utah's counties and municipalities from UGRC and the Forest Service's Intermountain Region forests; later PAD-US for state and federal units, USFS administrative forest and ranger district boundaries, BLM administrative units, and Census places and counties for cities and counties), or paste one drawn elsewhere as GeoJSON. The AppView stores it as GeoJSON, alongside its bounding box. A subject counts when its line lies wholly within the polygon: the box prefilters in SQL (H2-portable), then JTS `covers` decides in Kotlin. Wholly within matches how steward boxes work. A trail that crosses a boundary is added to the grant by name.
  - *Alternative:* PostGIS. Rejected because the AppView's SQL must stay H2-portable, and jurisdictions are few and change rarely.
  - *Alternative:* counting a subject when most of its length is inside. Rejected: a land manager could then set status on a neighbor's land.
- **Datasets name their organization.** A dataset mapping gains an optional `org` DID. Official status views carry it, so "set by Draper City" links to the organization page when that DID is a verified land manager, and stays plain text otherwise.

### The organization page

- An individual DID with a counted `actor.organization` renders as an organization rather than an athlete: badge and class, kind, about, its grant ("Land manager for Uinta-Wasatch-Cache · 212 trails"), the latest trail updates from its linked club, and Follow. Its activities, if any, stay behind the profile's own tab.
- A club page whose club is linked shows "Staff of Salt Lake County ✓" and leads with the organization's badge in place of a club domain.
- On Trail and Segment pages, an update from a linked club is shown under the organization's name and avatar. The club is a secondary line visible only on the update's detail.

## Risks / Trade-offs

- [An individual org's account is shared by staff] → It can only declare itself and link. Every grant-bearing write goes through club roles.
- [A link race: two clubs claim one org, or one club claims two] → Only a mutual pair counts, and a club or org holds at most one counted link. The first mutual pair wins until one side lets go.
- [Boundary datasets are large] → The segment importer stages boundary datasets in the AppView (`importer.putBoundaries`/`finishBoundaries`, a `boundary_candidates` table no view serves), each outline simplified to about 20 m, so the admin site can search and draw them; Utah's three datasets are about 1.6 MB. A grant stores its own copy of the boundary picked, so a later import never changes an approved grant.
- [Class from TLD is US-centric] → Classes are an open enum. Other countries' registry-gated domains (`gc.ca`, `gov.uk`) can be added to the suffix list later without spec changes.
- [Land managers rarely adopt] → Nothing depends on them. Datasets keep working without an account, and an account only adds notices and a page.

## Migration Plan

1. Flyway migration (V114; V112 was the next free number when this was planned, but goal-met-marks' V113 reached main first, and a lower version arriving after it fails strict validation): add `organizations`, `org_classes` and `clubs.org_did`; rename the stewardship key to `org_did`, add the confirmed `club_did` (backfilled from it), `grant_role` (default `steward`) and the boundary columns; add the application's role and jurisdiction, and `official_status_datasets.org_did`, and the `boundary_candidates` staging table. Existing rows keep working, because org DID equals club DID.
2. Ship the AppView first. Older clients ignore the new view fields and the `landManager` kind (which reads as `club`).
3. Ship clients: organization settings, club linking, the organization page.
4. Rollback: the migration is additive, apart from the rename, so the previous AppView needs a reverse migration that renames the column back. Keep it scripted alongside.

## Open Questions

- Which boundary datasets to import first. Utah's (Draper City, Salt Lake County, Uinta-Wasatch-Cache NF) is enough to ship. The rest are data work that doesn't change the specs.
