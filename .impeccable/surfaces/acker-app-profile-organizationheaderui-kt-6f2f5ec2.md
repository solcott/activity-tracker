---
version: 1
slug: "acker-app-profile-organizationheaderui-kt-6f2f5ec2"
primary_target: "feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/OrganizationHeaderUi.kt"
related_targets: ["feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/ProfileHeaderUi.kt","feature/settings/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/settings/OrganizationSettingsUi.kt","feature/settings/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/settings/VerifiedOrganizationsUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubSettingsUi.kt","iosApp/iosApp/Screens/OrganizationHeader.swift","iosApp/iosApp/Screens/ProfilePage.swift","iosApp/iosApp/Screens/OrganizationSettingsView.swift","iosApp/iosApp/Screens/VerifiedOrganizationsView.swift","iosApp/iosApp/Screens/ClubPage.swift","iosApp/iosApp/Screens/ClubSettingsView.swift"]
---

# Delegated verifiers

Mode: Operate. Audience: athletes, parents and visitors deciding whether a team, chapter or district is part of the league it claims; governing bodies (NICA, a state league, IMBA, a Forest Service region) vouching for the organizations they know; operators who trust verifiers and set their scope (admin site, which follows its own redesigned look). Job: a visitor sees at a glance that a trusted body vouches for an organization and reaches that body in a tap; a league sees and manages every organization it vouches for, and learns when one stops matching. Constraints: Compose (Android, desktop, web) and SwiftUI over one shared state; every word chosen in Kotlin (`VerificationTexts` from `add-outside-verifications-and-reserved-names`, `OrganizationTexts`, `ProfileTexts`); no new visual language, only D2's neutral "Verified by" `MarkBadge` chip and sheet, its paused chip, the page's existing tabs and rows; vouches name only organizations, never athletes; OpenSpec change `add-delegated-verifiers`, which builds on D2 (`surfaces/itytracker-app-profile-profileheaderui-kt-0fc9c057.md`).

## Direction contract

THESIS: A vouch is one more source behind D2's single "Verified by" chip, and a league's vouches are its Teams; it refuses a second checkmark style, a chip per source, and any list of athletes.

OWN-WORLD: The header's existing badge row: "✓ Verified by Utah League · NICA" in the same neutral chip as "✓ Verified by Bluesky", its sheet saying who vouched, how ("Team in Utah League"), when, and who vouches for the voucher, with "Open Utah League" to reach it. A league's page gains a tab beside Updates and Activities, named by its vouches' relation ("Teams · 48"), of plain organization rows. Organization settings gains one row, "Verified organizations", opening a list page with search and a confirm sheet.

STORY: A parent opens Park City Composite (@pcmtb.bsky.social, no domain) and reads "✓ Verified by Utah League · NICA"; tapping it says "Team in Utah League, verified Mar 3, 2026. NICA verifies the Utah League." with Open Utah League. The Utah League's page has a Teams · 48 tab. The league's admin opens Organization settings → Verified organizations, searches "park city", taps the team, checks the name and handle in the sheet, leaves Team picked and taps Verify. Months later the team renames itself; the league's list flags "Renamed from Park City Composite · not shown" with Verify again, and the team's own page shows "Utah League's verification paused".

FIRST VIEWPORT: Phone, a team's organization header: avatar, name, handle, the chip row (Team, Verified by Utah League · NICA), about, tabs. A league's page on its Teams tab: header, tabs, the first rows. Verified organizations: the scope line ("NICA lets you verify teams in Utah."), search, rows.

FORM: Details round (`.impeccable/mocks/decision/add-delegated-verifiers-details.html`), picks taken 2026-12-12:
1. Badge: A, D2's one "Verified by" chip; a vouch is another source in the operator's order (a delegated vouch in its root's place), reading "Verified by Utah League · NICA" when delegated; the sheet lists every source and date.
2. Member of: B (not the recommended A), in the chip's sheet only: each vouch's relation and verifier ("Team in Utah League"), with "Open Utah League" to its page; no header line.
3. A league's members: A, a tab beside Updates and Activities, named by the commonest relation ("Teams", "Chapters", "Districts", "Members"), grouped by relation when mixed, shown only when it vouches for at least one.
4. Where a league vouches: A, a "Verified organizations" row in Organization settings (and in Manage club for a club league) opening its own page: scope line, search, rows with a menu holding Revoke.
5. Vouching: A, a confirm sheet with the subject's name, handle and kind as they will be recorded, the relation (defaulting from the kind), and "May verify its own …" only for a root verifier whose trust allows delegation.
6. Stale vouch: A, the verifier's list flags it with Verify again; the subject's own page shows D2's paused chip ("Utah League's verification paused"); nobody else sees anything.
7. Admin: A, D2's one Trusted verifiers list, each row counting Bluesky verifications, vouches or both, with the vouch scope (kinds, region, delegation).
Product picks (all recommended): a. region is an optional boundary picked like a land manager's, checked against the subject's club home location (an individual account's linked club's); no location never counts under a regional trust. b. a root verifier must be an organization whose domain verifies both ways, checked when read; a delegate needs only its counted vouch. c. D2's handle and name rule plus the kind, within the trust's kinds and region. d. a trust may cover any organization kinds. e. `mayVouch` lists kinds within the root's; one level only. f. no consent step; objections go to reports. g. a reservation may list verifiers as owners, compared against the record's name as written. h. a club league vouches from Manage club through its club sign-in. i. the vouching search lists organizations only, out-of-scope ones dimmed with the reason. j. `actor.vouch` keyed by the subject's DID; every record is stored and counted when read.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, and DESIGN.md's badge rule updated for vouches.

Signature interaction: tapping the Verified by chip opens a short sheet saying who vouches, how, and since when, with the way to that body. Motion grammar: the platform's sheet; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/add-delegated-verifiers-details.html`.

## Finish review (Dec 13, 2026)

Verdict: pass with fixes (impeccable-finish-reviewer, against this contract and DESIGN.md; no comp, since the details sketch was never committed; Compose captures from the screenshot suite, iOS from the 26.0 snapshots). The thesis held: one neutral "Verified by" chip, a Teams · n tab of organization rows, no athletes anywhere. The material fixes, applied once and recaptured:
1. A stale vouch's flag is ink, not the error colour (Status Is Ink): a rename is a state, not a failure.
2. and 3. The members tab, the search results and "You verify" are one card of rows on both platforms (Compose `lazyCardRow`; iOS `PagedRows(rows:)`, one section per run under a relation heading), the heading lined up with them.
4. Search is the search field: Compose `SearchField`, iOS the system `searchable` in the bar.
5. The confirm sheet's header sits outside the body's padding, so the title and body line up, and each "May verify its own …" is a list row with its checkbox trailing and a bleeding highlight.
6. "Open Utah League" in the Verified sheet is a link whose words line up with the lines above (a `Bleed` highlight), not a padded text button.
7. On a wide window the scope line and search keep the list's readable width.
8. The vouched sample is Park City Composite, a team with no domain ("Team", "✓ Verified by Utah League · NICA"), with its own page's paused chip ("Utah League's verification paused") as `organizationVouchPaused`; the league's rows in Organization settings and Manage club have tall captures.

Not taken: an iOS capture of the Revoke alert, which the snapshot suites can't present (the Compose `revoking` capture and `VerifiedOrganizationsUiTest` cover it), and of the confirm sheet, a SwiftUI `.sheet` for the same reason.

## Brand accounts round (`add-brand-accounts`, 2026-12-12)

Sketch (working material, not committed): `.impeccable/mocks/decision/add-brand-accounts-details.html`. The user narrowed the scope during the round ("only need posts for now"): the gear-model catalog, Edit gear's model picking, model pages and usage counts are dropped, so choices 2 to 7 and product questions e to h fell away.

Picks (recommended, taken 2026-12-12):
1. Header: A, a "Brand" kind chip, then the plain domain badge "✓ specialized.com" with no class, then D2's Verified by chip. An unreviewed brand shows none of it: an ordinary profile.
2. Page: posts only, directly under the header with no tab row; no Updates, grant summary or activities.
8. Organization settings (A's notice): Brand in the kind choice ("A maker of gear, such as bikes, shoes or skis."), the club and Apply hidden for a brand, and an `AppBanner` review notice while it waits for a domain, waits for review, or was declined.
Product: a. individual accounts only, never clubs; b. no club link and no grants; c. an operator approves the DID for the domain it had, counting only while that domain verifies, and a new domain needs review again; d. Approve reserves the name by default, and a name reserved for someone else can't be approved.
iOS draws the same from the same states and texts (`OrganizationHeader`, `ProfilePage`, `OrganizationSettingsView`).

### Brand accounts finish review (Dec 13, 2026)

Verdict: pass with fixes (impeccable-finish-reviewer, against picks 1, 2 and 8, product a–d and DESIGN.md; no comp, since the sketch was never committed; Compose captures from the screenshot suite, iOS from the 26.0 snapshots, recorded after the review). Every element matched: the Brand chip and the classless domain badge, no grant or club strip, Posts alone with no tab row on both platforms, Brand in the kind choice with the club strip hidden, and the Info review notice for each waiting or declined status, none once approved. The material fixes, applied:
1. The switching-to-Brand sample's save bar names the club it drops ("2 changes · Kind, Club"), as the presenter does, and its reference was recaptured.
2. The iOS brand samples (the profile and the five Organization settings states) were recorded on the iOS 26.0 simulator and looked at: the notice is a plain section, as the iOS club notice is.

DESIGN.md: the Brands bullet under "Organization page" and the Brand line in "Small badges".
