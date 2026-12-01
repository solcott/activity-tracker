---
version: 1
slug: "activitytracker-app-club-clubui-kt-7c1d0a52"
primary_target: "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubUi.kt"
related_targets: ["feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubsHomeUi.kt", "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubSearchUi.kt", "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/CreateClubUi.kt", "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubInvitesUi.kt", "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubSettingsUi.kt", "iosApp/iosApp/Screens/ClubPage.swift", "iosApp/iosApp/Screens/ClubsHomeView.swift"]
---

# Clubs

Mode: Operate. Audience: athletes deciding whether to join a club, and members checking in on theirs, equally; owners and admins run a club from wide windows as often as phones. Job: find or start a club, read where it rides, who's in it and its rules, then take the one way in; for its runners, keep it in order. Constraints: Compose (Android, desktop, web) from `ui/adaptive` and SwiftUI from `iosApp/iosApp/Design`, each in its idiom; the page leaves room for Feed, Events and Discussions tabs that later changes add above it, without moving anything (openspec add-clubs-core design D9).

## Direction contract

THESIS: The club page reads like a trailhead board for a group: where it goes, who's in it, the house rules, and one clear way in; it refuses the social network's banner page of chrome and counts.

OWN-WORLD: The Trailhead Board as it stands: plain grey ground, white hairline cards at 16px, 12px apart, Ridgeline Violet only on the one main action and on selection, amber only on likes, trail-sign colours never as a club's colour; sports and places in ink or muted ink; role and status labels (Owner, Admin, Moderator, Pending, Invite only) as small `MarkBadge`s, never violet or amber; a non-public club carries its `VisibilityBadge`; every figure value over label (`AppStat`, `StatBlock`). Copy says "club", never "group".

STORY: An athlete opens Clubs, answers an invite or opens one of their clubs; or searches by name, sport or near them, opens a club, reads where it rides, its members and rules, and joins, asks to join, or reads "Invite only". A runner opens Manage club and works through join requests, members and roles within what their roles may assign, rules, and access.

FIRST VIEWPORT: Clubs tab on a phone: an Invites row when any wait (the one accent row, with its count), "Your clubs" rows (avatar, name, sports icons, member count, a muted role or Pending label), "Find clubs" search, then "Near you" (up to five); Create club the region's one primary button (on iOS the toolbar's `+`). With no clubs and no invites, search and Create are the whole first viewport with one line on what clubs are. Club page on a phone: bar with back and ⋯; the header mosaic (cover the big tile, home-area map beside it; either alone fills the width; neither, a plain header card); the avatar over the mosaic's lower edge, the name, sports icons and place, member faces with the count; the main action by membership state (Join primary; Request to join, then Requested with Cancel; a muted "Invite only", or Accept invite and Decline; a quiet Member menu with Leave, Invite people and, for runners, Manage club). Wide: a 400dp side pane (mosaic, identity, main action) beside About, Rules and Members, as the activity page lays out.

FORM: The activity page's mosaic, reused as the header (the user chose cover plus home-area map, 2026-12-01); everything else from the shared pieces: card pages, summary strips (`AppSummaryStrip`, iOS `StripLabel`) for Create club and the settings pages, which reuse its strips (Read and edit), `AppListRow` for rows that open a page. New pieces that repeat (the club row, the header mosaic) go to `ui/adaptive` / `:app-common-ui` and `iosApp/iosApp/Design` the second time they're drawn.

FINISH: unreviewed and undocumented is unfinished; each screen ships its samples, screenshot and snapshot tests, and a pass against this brief before DESIGN.md records the club row and mosaic header.

Signature interaction: the main action changes with membership in place (Join becomes Member, Request to join becomes Requested with Cancel) without leaving the page. Search rows carry no Join button, so joining happens after reading the rules. Motion grammar: the platform's own; nothing decorative.
