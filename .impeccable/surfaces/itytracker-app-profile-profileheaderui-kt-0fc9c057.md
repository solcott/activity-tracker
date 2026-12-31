---
version: 1
slug: "itytracker-app-profile-profileheaderui-kt-0fc9c057"
primary_target: "feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/ProfileHeaderUi.kt"
related_targets: ["feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/OrganizationHeaderUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/CreateClubUi.kt","feature/settings/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/settings/OrganizationSettingsUi.kt","iosApp/iosApp/Screens/ProfilePage.swift","iosApp/iosApp/Screens/OrganizationHeader.swift","iosApp/iosApp/Screens/ClubPage.swift","iosApp/iosApp/Screens/CreateClubView.swift","iosApp/iosApp/Screens/OrganizationSettingsView.swift","iosApp/iosApp/Screens/EditProfileView.swift"]
---

# Outside verifications and reserved names

Mode: Operate. Audience: athletes and visitors deciding whether an account or club is who its name says; club creators and organization owners naming their account; operators who trust verifiers and reserve names (admin site, which follows its own redesigned look). Job: a visitor sees who else vouches for an account at a glance, and sees a handle, with a quiet reason, where a reserved name doesn't belong; a creator learns before saving that a name will show as the handle. Constraints: Compose (Android, desktop, web) and SwiftUI over one shared state; every word chosen in Kotlin (`OrganizationTexts`, `ProfileTexts`, a new `VerificationTexts`); no new visual language, only the existing neutral `MarkBadge` chip and the field's supporting text; the AppView withholds a reserved name by leaving `displayName` out, so lists need no client change; OpenSpec change `add-outside-verifications-and-reserved-names`.

## Direction contract

THESIS: Who vouches for an account is one more neutral chip in the header's badge row, beside the domain badge, and a withheld name is simply the handle, explained only on the account's own page and only when asked; it refuses banners that accuse an innocent club, a second checkmark style, and flags on list rows.

OWN-WORLD: The header's existing badge row: small neutral chips (`MarkBadge`) on the paper ground. "✓ Verified by Bluesky" in the same chip as "✓ slco.gov · Government", tapping it opening a short sheet naming each counted verifier and its date. "Name reserved" as a plain chip with no icon, tapping it opening a one-paragraph sheet. The warning as the name field's supporting text in the warning tone (not error), as the handle field already says "taken". The owner's lapsed chip "Bluesky's verification paused" in the same place, only on their own view.

STORY: A visitor opens @mayalindqvist.com and reads "✓ Verified by Bluesky" beside Follows you; tapping it says "Bluesky verified Maya Lindqvist on Apr 21, 2026". Someone creating a club types "Specialized" and the field says it's a reserved name and the club will show as its handle unless it belongs to Specialized; they create it anyway, and its page reads "spesh-riders.bsky.social" with a Name reserved chip; in search and feeds it is that handle. An athlete declaring their account an organization sees a notice in Organization settings that their name is reserved, with Edit profile.

FIRST VIEWPORT: Phone, profile header: avatar, name, handle, the chip row (kind, domain badge, Verified by Bluesky, Follows you), the grant line for an organization. Club page of a withheld club: the handle as the title, Club and Name reserved chips, about, Request to join. Create club: Name field with the warning under it, Handle with the full handle under it.

FORM: Details round (`.impeccable/mocks/decision/add-outside-verifications-details.html`), recommended picks taken 2026-12-12 throughout:
1. Verified by: A, a chip in the badge row (not a line under the handle, not joined to the domain badge); tap opens a sheet listing the counted verifiers and dates.
2. Withheld name on its page: A, the handle as title plus a "Name reserved" chip whose sheet explains; it never names the reserved organization or points to the owner.
3. Withheld name in lists: A, the handle alone (the AppView omits the name).
4. Typing warning (Create club, Edit club, Edit profile while an organization): A, the field's supporting text in the warning tone; Create and Save stay enabled.
5. Individual organizations: A, a notice in Organization settings with Edit profile as its action, plus Edit profile's name field.
6. Lapsed verification: A, "Bluesky's verification paused" chip on the owner's own profile only, its sheet naming the name and handle it was given for.
Product picks: a. the name shown here and the handle must match the record exactly (after NFC); b. the verifier's shown name is set by the operator; c. one chip, the first counted verifier in the operator's order, its sheet listing all; d. reservations apply to every account's and club's name; e. handles are never withheld, but a handle whose first label matches a reserved name gets the chip and isn't found in search by that name; f. owners are the reservation's listed domains (while they verify both ways) and DIDs, an outside verification only suggests an owner on the admin site; g. checkName says only that a name is reserved and the reservation's name; h. ICU4J's skeleton on the AppView, keys recomputed at start.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, and DESIGN.md's badge and notice rules updated.

Signature interaction: tapping a chip in the badge row opens a short sheet saying who says so (or why the name is hidden). Motion grammar: the platform's sheet; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/add-outside-verifications-details.html`.

## Direction change, 2026-12-30 (OpenSpec change `bolder-profiles`, planned, not built)

A, the portrait, locked by the user ("The portrait") over B (a very large name on dusk) and C (a colour taken from the photo). Everywhere but the You tab, the athlete's photo fills the header, edge to edge on a phone and at the head of the pane when wide, with the name, handle and badges in white over a shade at its foot. With no photo, a very large initial on dusk. Follow, counts and the rest stay on the page under it. Sketch: `.impeccable/mocks/decision/profiles-options.html`, column A.

## Finish review (Dec 12, 2026)

Verdict: ship with fixes (impeccable-finish-reviewer, against this contract, DESIGN.md and the details decision mock; Compose captures from the screenshot suite, iOS from the 26.0 snapshots; no wide-window renders, which the wrapping badge row makes immaterial). The material fixes, applied once and recaptured:
1. The paused sheet names the handle the verification was given for as well as the name ("Bluesky verified you as “Maya Lindqvist” (@maya.bsky.social)…").
2. iOS: each chip's sheet hangs off its own button, not an `EmptyView` the badge row dropped, so a tap opens it.
3. Each sheet is captured on its own: `IdentityMarkSheetsScreenshots` (Compose) and `ProfileSnapshotTests.identitySheet` (iOS).
4. iOS chips take a 44-point tap (their hit shape reaches 11 points past the 22-point chip) without the row growing; Compose already widens a small clickable's hit area to the 48dp minimum.
5. The Organization settings notice says the name "shows as" the handle: it is already withheld once saved. The field warning keeps "will show", since it shows before saving.

Not taken: a Create club capture scrolled to the Name field (the warning there is covered by `ClubUiTest.aReservedNameWarnsUnderTheFieldAndCreateStaysEnabled` and the iOS `createClub-sample.reservedName` snapshot); no iOS test taps a chip to open its sheet, since the snapshot suites can't present one.
