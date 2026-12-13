# Tasks

## 1. Direction and dependency

- [ ] 1.1 Confirm `add-outside-verifications-and-reserved-names` (D2) has merged into this branch's base: `ReservedNames`, `IdentityOperations.reserve`, `ReservedNamesPage.reserveHref`, the Stewards page's outside-verification evidence and `verifiedBy`. Note the highest Flyway number (D2's V119, and D3's if it landed first) so this change takes the next free one. Verify: those names resolve in the code.
- [ ] 1.2 Re-read the surface brief (`.impeccable/surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`, Brand accounts round) before editing any UI. Verify: the PR description quotes the round's picks and the dropped model scope.

## 2. Lexicons

- [ ] 2.1 Through the `lexicon-change` skill, add `brand` to the known values of `actor.organization#kind`, `actor.defs#organizationView.kind` and `#organizationProfile.kind`, and add `OrganizationKind.BRAND`. Verify: `./gradlew lintLexicons` and `:core-lexicon:jvmTest --tests "*.LexiconMirrorTest"` pass.
- [ ] 2.2 Through the `lexicon-change` skill, add `organizationProfile.brandReview`, an open enum (`waitingForDomain`, `waitingForReview`, `approved`, `declined`), described as sent to the account itself only. Verify: the mirror test, and the `lexicon-auditor` agent reports no mismatch.

## 3. AppView: reviews and counting

- [ ] 3.1 Write a Flyway migration (next free number, H2-portable) adding `brand_reviews` (`did` primary key, `domain`, `decision`, `decided_by`, `decided_at`), with the reverse scripted in its comments. Verify: `./gradlew :server-appview:test` passes.
- [ ] 3.2 `OrganizationIndex` stores `brand` as it is, and still folds other unknown kinds into `trailOrganization`. Verify: an indexer test for a brand record and for an unknown kind.
- [ ] 3.3 Add `Brands.counted(dids)`: kind `brand`, decision `approved`, and the decided domain equal to the current verified handle. Route every read of `organizations` that serves an organization side through one filter that drops uncounted brands. Verify: tests for waiting, approved, domain lapsed then back, new domain, declined, and a revoke.
- [ ] 3.4 Give a brand no class: skip `autoClassOf` and `org_classes` for it. Verify: a test where a brand on a `.gov` domain shows no class.
- [ ] 3.5 Make a brand never count a club link or a grant (`linksOf` and the grant checks), whichever side names the other. Verify: tests for a club naming a brand, and for a land manager with a grant that switches to Brand, whose trail updates stop applying.

## 4. AppView: views

- [ ] 4.1 Serve a counted brand in `organizationView` and `profileView.organization` with kind `brand` and its domain. Serve no organization side for an uncounted brand to anyone but itself. Verify: view tests from another viewer before and after approval, in lists (`organizationView`) and on the profile.
- [ ] 4.2 Serve `brandReview` on the account's own `profileView.organization` only. Verify: tests for each status to the account itself, and its absence to another viewer.
- [ ] 4.3 Pin "no placement": search, suggestions and the timeline order a brand exactly as the same account before it declared. Verify: a search test comparing the order before and after approval.
- [ ] 4.4 Update `.claude/rules/privacy-model.md` and `.agents/rules/appview.md` with `brand_reviews` (operator data), the counting rule, the subject-only `brandReview`, and brands holding no links or grants. Verify: `scripts/check-agent-sync.sh` passes.

## 5. Admin site

- [ ] 5.1 Add a Brands section to the Stewards page listing declared brands undecided for their current domain. Each shows handle, name, about, whether the domain verifies, D2's counted outside verifications, and any reservation of its name held by another account. Verify: an admin page test with a waiting brand and its evidence.
- [ ] 5.2 Add Approve (only while the domain verifies and the name isn't reserved for another) with "Reserve this name" ticked, which calls `IdentityOperations.reserve` with the name, the DID and the domain, unless the brand already owns that name. Verify: tests for approve and reserve, approve without reserving, a refused approval for a non-verifying domain, a refused approval for a name reserved elsewhere, and the audit entry.
- [ ] 5.3 Add Decline, and Revoke under "Decided brands", each audited. Refuse a decision when the brand's handle changed since the page loaded, and list a brand again when its domain changes. Verify: tests for decline, revoke (the reservation left as it was), a stale page, and a new domain back in the queue.

## 6. Clients: shared texts and presenters

- [ ] 6.1 Add the words to `strings.xml`: the Brand kind and its description, and the three review notices (waiting for a domain, waiting for review, declined). Add `OrganizationTexts.kind(BRAND)`, the notices and `OrganizationTexts.isShownAsBrand`, and run `./gradlew generateIosResources`. Verify: `OrganizationTextsTest` covers each, and `check`'s iOS resource diff is clean.
- [ ] 6.2 Give `ProfileTexts.tabs(BRAND)` Posts alone. Have the profile presenter treat its own brand as ordinary until `approved`. Verify: `ProfileTexts` and `ProfilePresenterTest` cases for a counted brand, for its own waiting brand, and for another viewer.
- [ ] 6.3 `OrganizationRepository` gains `brandReview()` from the account's own `getProfile`. `OrganizationSettingsPresenter`:
  - offers Brand;
  - drops the club for a brand and lists it among the changes;
  - hides the club and Apply for a brand;
  - exposes the review notice, with none on a failed read.

  Verify: `OrganizationSettingsPresenterTest` cases for declaring a brand, switching from a linked trail organization, each status, and a failed read.
- [ ] 6.4 Add samples to `:app-fixtures`: a counted brand's page, Organization settings for a brand in each status, and a trail organization switching to Brand. Verify: `./gradlew :composeApp:jvmTest --tests "*.ContentLoadingConformanceTest"` passes.

## 7. Clients: Compose (Android, desktop, web)

- [ ] 7.1 `OrganizationHeaderUi` shows the Brand chip, a `DomainBadge` without a class, and D2's chip. The profile page draws no tab row for a single tab and lists the posts under the header. Verify: UI tests, and new screenshot references through `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, checked by eye.
- [ ] 7.2 `OrganizationSettingsUi` shows Brand in the kind choice, hides the club and Apply for a brand, and shows the review notice as an `AppBanner`. Verify: UI tests and screenshot references for each status.

## 8. Clients: iOS

- [ ] 8.1 `OrganizationHeader.swift` and `ProfilePage.swift` draw the brand header and the posts-only page from the same states. Verify: snapshot tests (light and dark) for a counted brand, and the iOS build from `ios.md`.
- [ ] 8.2 `OrganizationSettingsView.swift` offers Brand, hides the club and Apply, and shows the review notice. Verify: snapshot tests for each status, and the Swift export stub check.

## 9. Whole-change verification

- [ ] 9.1 Run `./gradlew check` and `./gradlew checkModuleBoundaries`. Verify: both pass.
- [ ] 9.2 End to end on the local stack (`local-stack` skill): declare a brand on a domain handle, see it ordinary from a second account, approve it on the admin site with its name reserved, see the brand page with its posts on Android or desktop, web and iOS, then check that a second account named the same shows its handle. Verify: screenshots of each step in the PR.
- [ ] 9.3 Run the finish review against the brief, and record the verdict and the badge rule for brands in DESIGN.md. Verify: the brief's finish section and DESIGN.md's badge section name brands.

## Workflow follow-up

- Archive with `openspec-archive-change` once merged.
- Update `openspec/implementation-order.md` (row D4) when this change is archived.
- A later change can bring back the gear-model catalog from this change's original proposal: `gear.model`, picking a model in Edit gear, model pages and public usage counts.
