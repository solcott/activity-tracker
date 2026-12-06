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
| Boards (`SegmentLeaderboardScreen`, `SegmentMayorsScreen`, `DiveSiteRegularsScreen`) | `SegmentLeaderboardView`, `SegmentMayorsView`, `DiveSiteRegularsView` | `archive/2026-11-23-segment-board-restyle` |
| Admin site (web) | n/a | `archive/2026-11-19-admin-redesign` |

## To do

| # | Group | Screens | Change | Status | Direction |
|---|---|---|---|---|---|
| 1 | Record & import | `RecordScreen`, `ManualActivityScreen`, `ImportActivityScreen`, `ImportBatchScreen`, `UploadsScreen` | `archive/2026-12-01-record-import-redesign` | done | Record: map with a figures sheet (`surfaces/tt-activitytracker-app-record-recordui-kt-58291b32.md`); import: on the calendar (`surfaces/itytracker-app-record-importactivityui-kt-40a89c20.md`) |
| 2 | Feed & social | `FeedScreen` (activity and post cards), `FeedFilterScreen`, `PostPageScreen`, `PostQuotesScreen`, `CommentsScreen`, `MediaGalleryScreen` | `archive/2026-12-02-feed-social-redesign` | done | Mosaic-led cards in one column at every width (`surfaces/olcott-activitytracker-app-feed-feedui-kt-ad5d07a0.md`) |
| 3 | Edit activity | `EditActivityScreen`, `TrimScreen`, `CombinePickerScreen`, `AddPeopleScreen` | `archive/2026-12-03-edit-activity-redesign` | done | Three cards by what changes, with Sport and a save bar that names the changes (`surfaces/ctivitytracker-app-edit-editactivityui-kt-65d03657.md`); finish review: ship after fixes, fixed |
| 4 | Settings & account | `SettingsScreen`, `AccountScreen`, `ActivityDefaultsScreen`, `PrivacyZonesScreen`, `SegmentsAndGroupsScreen`, `LeaveScreen`, `LeftElsewhereScreen` | `archive/2026-12-01-settings-account-redesign` | done | Cards of strips with search (`surfaces/ctivitytracker-app-settings-settingsui-kt-419f0561.md`) |
| 5 | Gear | `GearListScreen`, `GearScreen`, `EditGearScreen`, `GearCollectionScreen`, `EditGearCollectionScreen`, `IgnoredSensorsScreen` | `archive/2026-12-03-gear-redesign` | done | The usage ledger: the item leads with its main total, then year bars and sport rows; edit forms take Edit activity's strips and save bar (`surfaces/olcott-activitytracker-app-gear-gearui-kt-ee105fbb.md`) |
| 6 | Map browse | `SegmentBrowseScreen`, `SegmentMapScreen`, `StarredSegmentsScreen`, `DiveSiteBrowseScreen`, `RouteMapScreen` | `archive/2026-12-03-map-browse-redesign` | done | The selected trail leads: the map over the list, a selection pins a card with its figures and Open; place rows trail their distance; the enlarged maps show figures and credit under the map (`surfaces/itytracker-app-segment-segmentbrowseui-kt-716b9a6c.md`) |
| 7 | Places | `DiveSiteScreen`, `CreateDiveSiteScreen`, `CreateSegmentScreen`, `TrailReportsScreen`, `TrailPhotosScreen` | `archive/2026-12-04-places-redesign` | done | One summary, every part a strip: the dive site opens as the trail page (figures, two leader cards), then Conditions, Names and About as strips; the create forms are strips with a publish bar; reports are strips (`surfaces/ctivitytracker-app-divesite-divesiteui-kt-41f2884f.md`); finish review: ship with fixes, fixed |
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

Each change's proposal names the iOS views for its screens.
