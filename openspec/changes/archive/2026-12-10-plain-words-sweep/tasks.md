# Tasks

## 1. Copy

- [x] 1.1 Change the strings in design.md's table (rows 1, 2, 6–14) in `ui/resources` `strings.xml`: add `account_technical_details`, `mayors_explained` and `gear_edit_about`, and remove `segment_status_active` once nothing reads it. Verify with a grep that no old value ("Un-ignore", "Imported by", "Its usage", "Its life", "for-my.space record", "DID copied") remains in `strings.xml`.
- [x] 1.2 Point `EditGearTexts.aboutTitle` at `gear_edit_about`, leaving `EditActivityTexts.aboutTitle` on `edit_about_it`. Update the Kotlin and Swift tests that pin the old strings (`LinkedSensorTextsTest`, `GearPagesTextTests`, import batch, segment and dive site text tests). Verify by grepping `*Test*.kt` and `iosAppTests` for each old value.

## 2. Status only when it says something

- [x] 2.1 In `PlaceTexts`/`PlaceSign`, drop `statusLabel`: `statusMark` returns null for an active place, and `SegmentPageTexts.heading` and `DiveSitePageTexts.eyebrow` leave the status out when active. Remove `StatusKind.Active` if it's unused. Verify with updated `SegmentPageTextsTest`, `SegmentBoardTextNamesTest` and `DiveSitePageTextsTest` cases: active gives "Ride" and no mark; archived gives "Ride · Archived" and the Archived mark.
- [x] 2.2 Check that both UIs (Compose `PlaceSign`, iOS sign and Starred row) draw nothing for a null status. Verify in the segment, dive site and Starred screenshots in group 6.

## 3. Explanations: one More per card

- [x] 3.1 Add `AppExplanationGroup` to `:ui-designsystem`: one open state, explanations inside draw no More of their own and register when they have a rest, and one More/Less follows the content while any has one. Verify with `AppExplanationTest` cases: two explanations give one More that opens both; a group whose explanations are all replaced by notes shows no More; a lone `AppExplanation` is unchanged.
- [x] 3.2 Wrap the Segments card (`SegmentsAndGroupsUi`), the Other apps card (`ActivityDefaultsUi`) and the clubs defaults card (`ClubsSettingsUi`) in the group. Verify each page's screenshot shows one More at the card's foot.
- [x] 3.3 On iOS, add an `ExplanationGroup` (environment state, preference for a rest, one More row) beside `Explanation` in `Design/ChoiceList.swift`. Use it in `SegmentsAndGroupsView`, `ActivityDefaultsView`'s Other apps section and `ClubsSettingsView`. Verify in their snapshots.
- [x] 3.4 Add the rule to DESIGN.md's Explanations section (one More per card, at its foot, opening each rest under its own line; never per page; the Unfolded Consequences Rule unchanged) and to the `AppExplanation`/`Explanation` KDoc and doc comments. Verify by reading the section back.

## 4. Account's Technical details

- [x] 4.1 In `AccountUi`, move the DID row into a closed "Technical details" `AppSummaryStrip` after Server, as "Account ID (DID)" with Copy. Verify with the Account screenshot (closed) and a UI test that opening it shows the DID and Copy, and that Copy reads "Account ID copied".
- [x] 4.2 In `AccountView`, add the same as a `DisclosureGroup` in the account section. Verify in the Account snapshot and in `AccountView`'s text tests if they read the DID row.

## 5. Mayors line

- [x] 5.1 Add `SegmentBoardTexts.mayorsExplained`, draw it under the chip row in `SegmentMayorsUi`'s header and above the entries in `SegmentMayorsView`, on an empty board too. Verify with a text-name test and the Mayors screenshot and snapshot (filled and empty).

## 6. Generated resources, screenshots and checks

- [x] 6.1 Wait until the "Code review, reuse audit, and CI fixes" session says it's done, then run `scripts/gradlew-queued.sh generateIosResources`. Verify the String Catalog diff holds only this change's keys.
- [x] 6.2 Re-record the Android references (`scripts/gradlew-queued.sh :androidApp:updateDebugScreenshotTestDefaultTestSuite`) and look at every changed image: Account, Segments & groups, Activity defaults, Clubs settings, segment and dive site signs, Starred, Mayors, Ignored devices, Edit gear and collection, Import batch, and the explanation and place sign pieces.
- [x] 6.3 Build the iOS app and re-record the iOS 26.0 snapshots that change, and look at each one.
- [x] 6.4 Run `scripts/gradlew-queued.sh format`, then `scripts/gradlew-queued.sh --continue check`. Verify that it passes.
