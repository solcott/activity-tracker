# Tasks

## 1. Lexicons

- [x] 1.1 Add `app.activitytracker.actor.organization` (key `self`: kind open enum `trailOrganization`/`landManager`, about, contact, optional club DID) through the `lexicon-change` skill; verify `./gradlew lintLexicons` and `:core-lexicon:jvmTest --tests "*.LexiconMirrorTest"` pass
- [x] 1.2 Add `landManager` to `club.profile` kind and `club.defs` kind, an optional `org` DID on `club.profile`, and `role` on `club.stewardshipApplication`; verify the mirror test and that a profile without them still decodes as `club`
- [x] 1.3 Add domain, class and classSource and organization fields to profile, club, segment and path views, `org` on `officialStatus`, and `waitingForClub` and `unlinked` to `stewardshipView.state`; verify with the `lexicon-auditor` agent and the mirror test

## 2. AppView: organizations and links

- [x] 2.1 Add `actor.organization` to `Nsid.indexedCollections` and index it idempotently (create, update, delete); verify with indexer tests covering redelivery and delete
- [x] 2.2 Derive the two-way link when read from both records: mutual only, at most one per side; verify with tests for one-sided, mutual, a second claimant, and unlink from either side
- [x] 2.3 Derive classes from the verified handle's public suffix (`gov`, `mil`, `edu` only) and store operator classes in `org_classes` with an audit trail; verify that `draper.ut.us` gets no class, `slco.gov` gets Government, and a failing domain drops both kinds of class
- [x] 2.4 Update `privacy-model.md` and `.agents/rules/appview.md` for the new public record and view fields; verify `scripts/check-agent-sync.sh` passes

## 3. AppView: grants

- [x] 3.1 Flyway migration: rename the stewardship key to `org_did`, add `role` (default `steward`) and the boundary (GeoJSON plus bounding box) on the grant, with the reverse migration scripted in its comments; verify that `:server-appview:test` passes with existing stewardship fixtures unchanged
- [x] 3.2 Treat an application from a linked club as the organization's; on relink, set `waitingForClub` until an operator confirms; verify with tests for both
- [x] 3.3 Check lapses against the organization's domain (7 days, day-1 warning), and lapse at once when the link breaks, including already-indexed updates; verify with tests on a fixed clock
- [x] 3.4 Match subjects to a land manager's boundary: a bounding-box prefilter in H2-portable SQL, then JTS `covers` in Kotlin, plus named subjects; verify with tests for inside, crossing and named
- [x] 3.5 Rank status by land managers (dataset and update, stricter first) above stewards, and serve every source; verify with tests for the trail-updates precedence scenarios
- [x] 3.6 Let a dataset mapping name an organization DID, and carry it on `officialStatus` only while that organization verifies; verify with official-status tests

## 4. Admin site

- [x] 4.1 Extend the review queue for land-manager applications: linked club, class, the jurisdiction, and a boundary picker over imported datasets or a drawn polygon, with the source recorded; verify with an admin route test and by hand on the local stack
- [x] 4.2 Add a queue for grants waiting on a new club (confirm or suspend), and a class editor; verify with admin route tests
- [x] 4.3 Import Utah's boundary datasets (Draper City, Salt Lake County, Uinta-Wasatch-Cache NF) for the picker, and document the import in the `segment-import` skill; verify they list in the picker

## 5. Contracts, texts and badges

- [x] 5.1 Shared texts for badges with classes ("✓ slco.gov · Government"), "Staff of …", "Land manager for … · n trails", "Lapsed: no linked club" and "Waiting: new club", with unit tests
- [x] 5.2 Extend `DomainBadge` in `:app-common-ui` and `iosApp/iosApp/Design` with a class; verify with screenshot and iOS snapshot references
- [x] 5.3 States in the `-api` modules for organization settings, club linking, and the organization page, with sample states in `:app-fixtures`; verify `./gradlew checkModuleBoundaries composeStabilityCheck`

## 6. Presenters

- [x] 6.1 Organization settings on an account: declare, edit, undeclare (writing `actor.organization` through the outbox), link a club, and "Link a club to post trail updates" when unlinked; verify with presenter tests
- [x] 6.2 Manage club: name the organization in the profile and show the link's state; offer the land-manager role in the application for a linked land manager; verify with presenter tests
- [x] 6.3 Organization page for individual DIDs (badge, kind, about, grant, latest updates from the linked club, Follow, an Activities tab), and organization attribution on Trail and Segment pages; verify with presenter tests

## 7. UI

- [x] 7.1 Compose UIs for 6.1–6.3 from the `ui/adaptive` wrappers; verify with UI tests and updated screenshot references (`:androidApp:testDebugScreenshotTestDefaultTestSuite`)
- [x] 7.2 SwiftUI views for 6.1–6.3 over the same presenters; verify the Swift tests and snapshots described in `ios.md`

## 8. Integration

- [x] 8.1 End to end on the local stack: an individual account declares itself a land manager, links a club, applies, an operator approves with a boundary, staff post a closure that shows as the organization's, then unlinking ends it at once; verify by following that flow
- [x] 8.2 Run `./gradlew check` and `openspec validate add-organization-accounts --strict`

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has been implemented and reviewed.
