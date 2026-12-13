# Redesign status

Which screens follow DESIGN.md's redesigned vocabulary, and the change that brings each of the rest in. Every `Screen` in `feature/*/api` is listed exactly once.

Statuses:
- **done**: redesigned and shipped.
- **direction chosen**: a direction is locked in the decision round and the change has its design, specs and tasks.
- **mockups pending**: the decision round is running.
- **not started**: the change has only its proposal.

Rounds run one group at a time, in the order below, so each locked direction can inform the next.

## Done

| Screens | iOS | Change |
|---|---|---|
| Activity page, All data (`ActivityDetailScreen`, `ActivityDataScreen`) | `ActivityPage`, `ActivityPageCards`, `ActivityDataView` | `archive/2026-10-19-activity-detail-redesign`, `archive/2026-11-29-activity-detail-mosaic`; brief `surfaces/itytracker-app-detail-activitydetailui-kt-c2523e45.md` |
| Profile, Edit profile (`ProfileScreen`, `EditProfileScreen`) | `ProfilePage`, `EditProfileView` | `archive/2026-12-01-profile-page-redesign`, `archive/2026-12-01-design-consistency` |
| Zone pages (`ZonesScreen`, `SportZonesScreen`, `TrainingZonesScreen`) | `ZonesView`, `SportZonesView`, `TrainingZonesView` | `archive/2026-12-01-design-consistency` |
| Threshold history (`ThresholdHistoryScreen`) | `ThresholdHistoryView` | `archive/2026-12-01-design-consistency` |
| Trail and segment pages (`SegmentScreen`, `PathScreen`) | `SegmentPage`, `PathPage` | `archive/2026-11-21-segment-trail-page-layout` |
| Boards (`SegmentLeaderboardScreen`, `SegmentMayorsScreen`, `SiteRegularsScreen`) | `SegmentLeaderboardView`, `SegmentMayorsView`, `SiteRegularsView` | `archive/2026-11-23-segment-board-restyle` |
| Admin site (web) | n/a | `archive/2026-11-19-admin-redesign` |

## To do

| # | Group | Screens | Change | Status | Direction |
|---|---|---|---|---|---|
| 1 | Record & import | `RecordScreen`, `ManualActivityScreen`, `ImportActivityScreen`, `ImportBatchScreen`, `UploadsScreen` | `archive/2026-12-01-record-import-redesign` | done | Record: map with a figures sheet (`surfaces/tt-activitytracker-app-record-recordui-kt-58291b32.md`); import: on the calendar (`surfaces/itytracker-app-record-importactivityui-kt-40a89c20.md`) |
| 2 | Feed & social | `FeedScreen` (activity and post cards), `FeedFilterScreen`, `PostPageScreen`, `PostQuotesScreen`, `CommentsScreen`, `MediaGalleryScreen` | `archive/2026-12-02-feed-social-redesign` | done | Mosaic-led cards in one column at every width (`surfaces/olcott-activitytracker-app-feed-feedui-kt-ad5d07a0.md`) |
| 3 | Edit activity | `EditActivityScreen`, `TrimScreen`, `CombinePickerScreen`, `AddPeopleScreen` | `archive/2026-12-03-edit-activity-redesign` | done | Three cards by what changes, with Sport and a save bar that names the changes (`surfaces/ctivitytracker-app-edit-editactivityui-kt-65d03657.md`); finish review: ship after fixes, fixed |
| 4 | Settings & account | `SettingsScreen`, `AccountScreen`, `ActivityDefaultsScreen`, `PrivacyZonesScreen`, `SegmentsAndGroupsScreen`, `LeaveScreen`, `LeftElsewhereScreen` | `archive/2026-12-01-settings-account-redesign` | done | Cards of strips with search (`surfaces/ctivitytracker-app-settings-settingsui-kt-419f0561.md`) |
| 5 | Gear | `GearListScreen`, `GearScreen`, `EditGearScreen`, `GearCollectionScreen`, `EditGearCollectionScreen`, `IgnoredSensorsScreen` | `archive/2026-12-03-gear-redesign` | done | The usage ledger: the item leads with its main total, then year bars and sport rows; edit forms take Edit activity's strips and save bar (`surfaces/olcott-activitytracker-app-gear-gearui-kt-ee105fbb.md`) |
| 6 | Map browse | `SegmentBrowseScreen`, `SegmentMapScreen`, `StarredSegmentsScreen`, `SiteBrowseScreen`, `RouteMapScreen` | `archive/2026-12-03-map-browse-redesign` | done | The selected trail leads: the map over the list, a selection pins a card with its figures and Open; place rows trail their distance; the enlarged maps show figures and credit under the map (`surfaces/itytracker-app-segment-segmentbrowseui-kt-716b9a6c.md`) |
| 7 | Places | `SiteScreen`, `CreateSiteScreen`, `CreateSegmentScreen`, `TrailReportsScreen`, `TrailPhotosScreen` | `archive/2026-12-04-places-redesign` | done | One summary, every part a strip: the dive site opens as the trail page (figures, two leader cards), then Conditions, Names and About as strips; the create forms are strips with a publish bar; reports are strips (`surfaces/ctivitytracker-app-divesite-divesiteui-kt-41f2884f.md`); finish review: ship with fixes, fixed |
| 8 | People | `AthleteSearchScreen`, `FollowListScreen`, `FollowRequestsScreen`, `BlockListScreen`, `ActivityInvitesScreen`, `AcceptInviteScreen` | `archive/2026-12-01-people-redesign` | done | Lists by relationship plus one Inbox (`surfaces/tivitytracker-app-profile-followlistui-kt-f552c44b.md`); finish review: ship with fixes, fixed |
| 9 | Sign-in & safety | `LoginScreen`, `ReportScreen`, `ModerationScreen` | `archive/2026-12-02-signin-safety-redesign` | done | Ownership first, with Create an account (`surfaces/cott-activitytracker-app-login-loginui-kt-e9d22228.md`) |
| 10 | Clubs home & search | `ClubsHomeScreen`, `ClubSearchScreen` | `redesign-clubs-home` | done | Your clubs / Discover on a segmented control; invites in the Inbox tint; one club row |
| 11 | Club page | `ClubScreen` (header, Feed, Discussions, Stats, About), `ClubThreadScreen` | `archive/2026-12-06-redesign-club-page` | done | This week at the club: members get an identity row and a This week card (next ride, the week's event days, the week's totals) above the scrolling view row; outsiders the full header with the main action; a thread is a post card with reply rows. Open question: marking days members rode needs a per-day count that reveals no activity |
| 12 | Club management | `CreateClubScreen`, `EditClubProfileScreen`, `ClubSettingsScreen`, `ClubInvitePeopleScreen`, `ClubsSettingsScreen` | `redesign-club-management` | done | Manage club as People and Club on a segmented control, requests as the Inbox's decision cards, every change saved at once; Create and Edit profile one form with the save bar; Invite people in relationship sections |

Split from group 1, building on its layouts (new behaviour, not layout):

| Change | What | Status |
|---|---|---|
| `archive/2026-12-04-record-heart-rate-sensors` | Bluetooth heart rate on Record: status pill, tile, zone bar, saved stream | done |
| `archive/2026-12-04-record-live-segments` | Segments matched on the phone while recording: ahead, on it, done | done |
| `import-duplicate-compare` | Compare a duplicate with what it repeats (map, figures, devices, streams) before choosing | direction chosen: Three questions, then choose (Same ground?, Which is longer?, What does each add?, each answered in its heading) over a pinned choice bar; a page of the import, in the batch's side pane on wide windows (`surfaces/ytracker-app-record-duplicatecompareui-kt-62ade38b.md`) |

New features whose screens went through a decision round:

| Change | What | Status |
|---|---|---|
| `add-club-moderation` | Club reports, the moderators' review, club labels, rules on joining, appeals | direction chosen: One report at a time, steered so open reports also wait in the Inbox as one card per club; a review with the subject, reasons, history and an answer bar where nothing is filled (`surfaces/activitytracker-app-club-clubreviewui-kt-a8807c5f.md`) |
| `add-trail-stewards` | Trail organizations: domain identity, operator-approved stewardship, trail updates on Trail and Segment pages | direction chosen: Our trails board, recommended as the best fit with the places and club redesigns: steward clubs keep their trails as rows with status pills on an Our trails view, posting from a status sheet; riders see the steward line and the status with its source leading the Trail page's one Conditions card, with the next work day as a strip (`surfaces/t-activitytracker-app-club-ourtrailsui-kt-65b4d64d.md`) |
| `add-goals` | Goals: volume, sessions and event goals with pause and skip; the Goals page (`GoalsScreen`), a goal's page (`GoalScreen`), New goal (`NewGoalScreen`), Pause goals, the feed's goal tiles and the profile's Goals card | direction chosen: What's left now with a card per kind (option C): This week's sentence, days, bars and last 8 weeks lead, then a card per kind with each goal's chart against an even pace; feed tiles from A card per kind; the profile card from What's left now (`surfaces/cott-activitytracker-app-goals-goalsui-kt-5dc22d15.md`) |
| `goal-met-marks` | A details-free "goal met" line on the activity page's story and feed cards | not started |
| `goal-marks` | Segment time, FTP and pace goals; the Goals page's Marks card | not started |
| `add-outside-verifications-and-reserved-names` | "Verified by" on profile and organization headers, a withheld reserved name (its page and lists), the reserved-name warning in Create club, Edit club, Edit profile and Organization settings, a lapsed verification on the owner's own profile | done: the recommended picks throughout: "✓ Verified by Bluesky" as a chip in the header's badge row with a sheet naming the verifiers; a withheld name shows as the handle with a "Name reserved" chip on its own page and the handle alone in lists; the warning as the name field's supporting text, plus a notice in Organization settings; a paused chip on the owner's own profile when a verification lapses (`surfaces/itytracker-app-profile-profileheaderui-kt-0fc9c057.md`); finish review: ship with fixes, fixed |
| `add-delegated-verifiers` | Vouches from trusted governing bodies: "Verified by" a league on the organization header, a league's teams on its page, vouching from a league's settings, a paused vouch, trusted verifiers' scope on the admin site | done: a vouch is another source behind D2's one "✓ Verified by" chip ("Verified by Utah League · NICA" when delegated), "Member of" only in the chip's sheet with a way to the league (2B), a league's Teams tab beside Updates and Activities, a Verified organizations page from Organization settings with a confirm sheet, a stale vouch flagged in the league's list and paused on the subject's own page, one Trusted verifiers list with vouch scope on the admin site (finish review passed with fixes, Dec 13, 2026; `surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`) |
| `add-brand-accounts` | Brands as a reviewed organization kind: the Brand chip and domain badge on the header, a posts-only page, the review notice and Brand kind in Organization settings, brand review on the admin site | direction chosen: the recommended picks for what's left after the user dropped gear models: a Brand kind chip beside the plain domain badge, posts directly under the header with no tabs, an `AppBanner` review notice in Organization settings (`surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`, Brand accounts round) |
| `club-goals` | Goals a club sets; the Goals page's Club card and the club page's This week | not started |
| `peaks-and-passes` | Summit and pass pages and the activity page's Summits and passes card | done: Granite with an elevation tile (C): the granite sign with contour rings and the ink elevation tile, Your summits (Your crossings at a pass) leading the page, and the activity's Summits and passes card of place rows with the granite swatch (`surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`); finish review: ship with fixes, fixed |
| `water-spots` | Surf and swim spot pages and their kind-specific conditions | direction chosen: the fifth place sign (all A): a sea-glass board with a glyph tile over the break or water word, two kinds (`surf` with a sports list, and `swim`), a Conditions strip of one cell per group with hazards as chips, the crag's report sheet with every group on one sheet, the advisory band heading Conditions, the sea-glass swatch in rows with a Spot card on the activity, and Add spot on the activity page (`surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`, Water round) |
| `cave-dive-sites` | The overhead warning on cave and cavern sites, the line arrow in their ring, the Access line | done: the band in the dive sign, two types, "Cave · Dive site", the line arrow in the ring, Access from the import (`surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`, Cave round); finish review: fix, fixed |
| `climbing-crags` | The crag page and the Crag picker in Edit activity | done: the crag sign follows the place-sign family (all A): a rust sandstone board with a grade tile, "Sport · Trad · Crag" kicker with the area under the name, the trail's Conditions card with crag tags led by the official closure band, one site per boulder field with the sandstone swatch in rows, and a Crag strip in Edit activity; finish review fixed (the lead steps down under a closed band, the sign's Closed in its ink, the activity's Crag row trails its grades) (`surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`, Crag round) |
| `climbing-route-ticks` | The route page, the tick editor, the pyramid and ticks on the activity page | direction chosen: all A: the route on the crag's sandstone sign with its grade in the tile, a Grade card of what climbers said and an Ascents board; a crag's routes by grade with sandstone grade chips; a Routes strip under Crag in Edit activity with a tick sheet per route; a Routes card under the Crag card; a centred one-violet pyramid from a Climbing card on the profile; results as ink-outlined chips; ticks a new Ticks detail category (`surfaces/lcott-activitytracker-app-site-routeui-kt-198c0a2c.md`) |
| `indoor-venues` | The venue page and the venue picker, with its one-time location ask | not started |
| `nearby-amenities` | Amenity rows and markers along paths and segments, dive centres near a dive site | not started |
| `whitewater-sections` | A section's class, rapids, access points and flow card | not started |
| `winter-trails` | Snowmobile, sled and snowshoe groups and the season filter | done: winter trails follow the sport (all A): snowmobile segments on shared lines, never ranked ("Your rides", "Snowmobile rides aren't ranked."), Snowmobile its own sport in the Sport chip; Sled under Snow (renamed from Ski & snowboard) with a "Snow type" second chip; snowshoe routes as hike with "Snowshoe route" in the sign kicker and a Use row; "❄ Winter only" ending the row line in its muted ink, no season control; finish review passed after two wrap fixes (`surfaces/itytracker-app-segment-segmentbrowseui-kt-716b9a6c.md`, Winter round) |
| `lap-tracks` | The lap-track page, best-lap rows and the activity's Tracks card | direction chosen: track surfaces on the sign (tartan, asphalt with kerb, park brown) with a lap-oval tile; short tracks with no boards row and "Your sessions" ending in the unranked line; best laps to tenths with "of N laps"; a Tracks card after Segments; no lap time on a short track; circuits recognised only (`surfaces/activitytracker-app-segment-segmentui-kt-place-pages.md`, Lap round) |

Each change's proposal names the iOS views for its screens.

The shells around the signed-in screens: the web's website frame, then the app shells (Android, iOS, desktop), in this order. Rows with the same number can run side by side.

| # | Change | What | Status |
|---|---|---|---|
| 1 | `web-shell` | The web's header, each page's heading in the sky over the ranges, the scroll-away, the footer | done: archived as `archive/2026-12-11-web-shell`, spec `ui/web-shell` (`surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`) |
| 2 | `athlete-week-summary` | The signed-in athlete's this week and last week, per day, from the device; goals' This week moves onto it | not started (no UI) |
| 3 | `app-shell-foundation` | Shell colours (dusk, violet, the week's bars) in Compose and SwiftUI, the Your week card, Add as the shell's action, the avatar as You, DESIGN.md's App shells | direction chosen: E · Floating dusk dock (`surfaces/app-shells-dusk-dock.md`); proposal only |
| 4 | `android-shell-bar` | Phones: F's dusk bar with Add above it; tablets: D's 96dp dusk rail with Add at its top | details settled; planned in full |
| 4 | `ios-shell-dock` | The feed's accessory (the week and Add; the live recording on every tab), a search tab, iPad's sidebar with Add and Your clubs | details settled; planned in full |
| 4 | `desktop-shell-dock` | The inset dusk sidebar panel with Your clubs, a unified toolbar with search and Add, a real menu bar, shortcuts, the remembered window | details settled; planned in full |
| 5 | `feed-side-column` | The wide feed's side column on every platform (Coming up and Find athletes; on the web also Your week and Your clubs); on the web, every page under its heading and filters in the header | details settled; planned in full |
| 6 | `settings-split-heading` | One heading over Settings' split: the web's sky, one bar on Android tablets and desktop | done: one sky over both panes inside the header's width, either pane lifts it and it returns at both tops, one footer under both once both end, the page's 48dp compact header and no list header, one bar on Android tablets and desktop's toolbar title; archived as `archive/2026-12-12-settings-split-heading`, specs `ui/web-shell` and `ui/settings-layout` (`surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, Settings split round) |
| 7 | `web-live-ranges` | The web's ranges from this week and last week, a label per peak, the grow-in | done: the week over the content with foothills, heights by time, a label over the peak, words for screen readers only, flat days to come, the week across phones, rise from flat ground (`surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, Live ranges round, with its Finish and Motion review) |
| 8 | `web-footer-everywhere` | The web's footer on loading, error, empty and custom pages; the About column | done: built on `claude/web-footer-everywhere-6c5269`, finish review passed with captures, privacy text approved 2026-12-12; archived as `archive/2026-12-12-web-footer-everywhere`, specs `ui/web-shell` and `ui/privacy-page` (`surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, Footer round) |
| 9 | `web-signed-out-site` | The web's header signed out and a front page around sign-in | done: built on `claude/web-signed-out-site-f4803b`, finish review passed with captures (`surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, Signed-out round); follow-ups: a phone headline by sentence, the handle example, keyboard-only sky focus rings |
| 10 | `web-shared-pages-signed-out` | A shared activity or post on the web signed out, the sign-in prompt from Like and Comment, the Privacy settings opt-out | done: built on `claude/web-shared-pages-signed-out-b22089`: the page as it is with one "See more" sign-in card after the counts, counts and Public comments only, every act and link to the front page naming it, a link that can't show meets the shared notice as before, a switch strip in Privacy & sharing, 120 a minute for queries without a viewer; finish review applied (`surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, Shared pages round); the web check signed out done (December 13, 2026) |

Why this order: the week's data comes first because the card, the Android bar's edge, the iOS accessory, the side column and the web's ranges all read it. The foundation's shared pieces come before the three platforms so they draw one card and one Add. The side column and the Settings heading wait for the finished navigation they sit beside. The web-only phases last: they change nothing on the apps.

## From the 2026-12-08 app critique

The whole-app critique (27/40) found drift between the redesigns rather than unredesigned screens. Patterns come first, then the bolder "trailhead board" pages, chosen over refining the current look.

| # | Change | What | Status |
|---|---|---|---|
| 1 | `adopt-save-bar` | Every edit and create form commits from the save or publish bar; one rule for sheets; a guard against top-bar Save | done |
| 2 | `unify-action-row` | One shared Like · Comment · Repost · Quote row (order, amber-only liked state, counts, labels) on every surface | not started |
| 3 | `align-actions-and-badges` | One rule each for create actions and row actions; `StatusBadge` apart from role badges; Our trails' Closed off trail-sign black; Import activity's main action | not started |
| 4 | `trailhead-place-pages` | One map-led skeleton for the segment, trail and dive site pages: the map under a sheet headed by a place sign (park brown for a trail, asphalt with a centre line for a paved one, navy with the diver-down flag for a dive site); the bar untitled (`surfaces/activitytracker-app-segment-segmentui-kt-place-pages.md`) | applied and checked |
| 5 | `trailhead-activity-page` | Decision round: the activity page's opening in that identity; All data's section jumps | not started |
| 6 | `plain-words-sweep` | Internal terms out of athlete-facing copy; More once per card or page | not started |
| 7 | `small-ui-fixes` | Invite to club's search field, All data's laps overflow, the iOS feed's doubled scope, Edit collection's reordering across platforms | not started |
