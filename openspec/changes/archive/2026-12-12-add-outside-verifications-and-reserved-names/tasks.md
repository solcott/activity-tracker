# Tasks

## 1. Direction

- [x] 1.1 Re-read the surface brief (`.impeccable/surfaces/itytracker-app-profile-profileheaderui-kt-0fc9c057.md`) and the sketch (`.impeccable/mocks/decision/add-outside-verifications-details.html`) before editing any UI. Verify: the brief's FORM picks are quoted in the PR description.

## 2. Lexicons

- [x] 2.1 Through the `lexicon-change` skill: add `verifiedBy` (verifier DID, shown name, createdAt), `verificationPaused` (to the subject only, with the name and handle verified) and `nameReserved` (`name` or `handle`) to `profileView`, `profileViewBasic`, `organizationView`, `organizationProfile` and the club views. Verify: `./gradlew lintLexicons` and `:core-lexicon:jvmTest --tests "*.LexiconMirrorTest"` pass.
- [x] 2.2 Through the `lexicon-change` skill: add the query `app.activitytracker.actor.checkName` (`name`, optional `subject`; returns `reserved` and the reservation's `name`). Verify: the mirror test and the `lexicon-auditor` agent report no mismatch.
- [x] 2.3 Add `app.bsky.graph.verification` to `Nsid` and `Nsid.indexedCollections`, with a hand-written model (subject, handle, displayName, createdAt). Verify: a decode test with a sample record.

## 3. AppView: outside verifications

- [x] 3.1 Flyway migration: `trusted_verifiers`, `outside_verifications`, `name_reservations`, `name_reservation_variants`, `name_reservation_owners`, the reverse scripted in its comments, H2-portable. Verify: `:server-appview:test` passes.
- [x] 3.2 Index `app.bsky.graph.verification` only from trusted authors, idempotently (create, update, delete); drop a verifier's rows when it is untrusted; reindex its collection when trusted. Verify: indexer tests for an untrusted author, redelivery, delete, untrust and a late trust.
- [x] 3.3 Count verifications when read (trusted, handle verified and equal lowercased, name shown equal after NFC, never a withheld name) and serve `verifiedBy` in the operator's order and `verificationPaused` to the subject alone. Verify: view tests for each scenario in `identity/outside-verifications`, including a club subject.

## 4. AppView: reserved names

- [x] 4.1 Add `com.ibm.icu:icu4j` (79.1) to the version catalog for `:server-appview` only, and `NameKey` (NFKC case fold, letters, marks and digits only, skeleton, fold again). Verify: unit tests for case, accents, spacing, punctuation, Cyrillic look-alikes, emoji and partial names.
- [x] 4.2 `ReservedNames`: load reservations at start and after each admin change, decide ownership (listed DID; listed domain or subdomain while it verifies; club linked to an owner). Verify: tests for every scenario in "Who owns a reservation".
- [x] 4.3 Withhold names in every view that carries an account's or club's name (profiles, organizations, clubs, feed authors, people lists, trail updates and official status), setting `nameReserved`; mark brand-like handles. Verify: a test per view family, and that the stored records are unchanged.
- [x] 4.4 Search: don't match a withheld name or a reserved handle label by that text. Verify: actor and club search tests.
- [x] 4.5 Serve `checkName` (signed in, rate-limited, owner-aware, never variants or owners). Verify: route tests including an owner and a different-subject check.
- [x] 4.6 Update `privacy-model.md` and `.agents/rules/appview.md` for the new public and operator data and `verificationPaused`. Verify: `scripts/check-agent-sync.sh` passes.

## 5. Admin site

- [x] 5.1 Trusted outside verifiers page (add by handle or DID with a shown name, rename, reorder, remove, counts), audited. Verify: `AdminSiteTest` cases for each action and its audit row.
- [x] 5.2 Reserved names page (reservations, variants, owners, notes, withheld accounts, suggested owners from counted verifications), audited. Verify: admin tests for each.
- [x] 5.3 Account page: counted and paused verifications, withheld name or handle; application review: verification evidence and Reserve this name. Verify: admin tests.

## 6. Presenters

- [x] 6.1 `VerificationTexts` in `:app-common-api`: the chip, its sheet, the paused chip and sheet, the Name reserved chip and sheet, and the reserved-name warning and notice. Verify: text tests and `SharedTextNamesTest`.
- [x] 6.2 Profile, organization and club presenters carry the verification chip, the paused chip (own only) and the withheld state. Verify: presenter tests.
- [x] 6.3 Create club, Edit club and Edit profile check the name through `checkName` 500 ms after typing stops (single flight, latest wins) and carry the warning; Organization settings carries its notice. Verify: presenter tests with a gated fake, including a failed check showing nothing.

## 7. UI

- [x] 7.1 Compose: the chips and their sheets in the profile, organization and club headers, the field warning in the warning tone, the Organization settings `AppBanner`; samples in `:app-fixtures`. Verify: UI tests and updated screenshot references (`:androidApp:testDebugScreenshotTestDefaultTestSuite`).
- [x] 7.2 SwiftUI: the same in `ProfilePage`, `OrganizationHeader`, `ClubPage`, `CreateClubView`, `EditProfileView` and `OrganizationSettingsView`. Verify: the Swift tests and snapshots in `ios.md`.

## 8. Integration and finish

- [x] 8.1 End to end on the local stack: an operator trusts a local verifier account, it writes a verification for alice.test, alice's profile shows the chip; alice changes her name and sees it paused; an operator reserves "Specialized", a club named "Specialized" shows as its handle and Create club warns. Verify: by following that flow.
- [x] 8.2 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief and the sketch on a phone, a wide window and iOS. Apply its material fixes, record the verdict in the brief, update DESIGN.md's badge and notice rules and the sidecar, and move the change's row in `.impeccable/redesign-status.md` to done. Verify: the verdict line in the brief, and `impeccable context` shows the DESIGN.md changes.
- [x] 8.3 Run `./gradlew check` and `openspec validate add-outside-verifications-and-reserved-names --strict`.

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has been implemented and reviewed.
