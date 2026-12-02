---
version: 1
slug: "tivitytracker-app-profile-followlistui-kt-f552c44b"
primary_target: "feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/FollowListUi.kt"
related_targets: ["feature/search/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/search/AthleteSearchUi.kt","feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/FollowRequestsUi.kt","iosApp/iosApp/Screens/FollowListView.swift","iosApp/iosApp/Screens/AthleteSearchView.swift"]
---

# People

Mode: Operate. Audience: an athlete finding people to follow, reading who follows them, and answering what others ask of them (follow requests, activity invites); mostly on a phone. Job: tell at a glance who someone is to you and what they do, follow without leaving the list, and clear what's waiting. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every rule of `graph/follow-requests`, `graph/blocks`, `graph/mutes` and `feed/activity-invites` stays (declines private, effective follows, at most what the viewer may see); OpenSpec change `people-redesign`.

## Direction contract

THESIS: A person is one row everywhere (who they are, how you're connected, what they do, what they did last, and Follow), lists are sectioned by that connection, and everything someone asks of you waits in one Inbox that leads with its count; it refuses the category's bare name lists and the per-row wall of violet buttons.

OWN-WORLD: The Trailhead Board: white hairline cards at 16px, 44px avatars, a semibold name with a small quiet badge (never amber or violet), handle and a line of sport icons and the latest activity in ink muted, an outlined Follow pill with a violet label and a quiet Following; in the Inbox, decision cards with Decline outlined and the one filled violet action per card.

STORY: The athlete opens Search and sees recent searches, types and finds people under You follow and Others, follows Bea from the row; opens Followers and reads Mutual and Follows you; opens Inbox from their profile, sees "3 waiting", approves Mia, views Bob's ride invite and joins it through the shared activity form.

FIRST VIEWPORT: Phone, Followers: bar with back, Followers over the handle; Mutual (count) heading over a card of person rows; Follows you (count) heading over its card; each row: avatar, name, handle, sport icons and latest activity, Follow or Following at the trailing edge. Inbox: bar Inbox with "Requests and invites"; a lilac count banner; Follow requests and Activity invites headings over decision cards; Declined folded at the end.

FORM: By relationship, the roll's lead, combined with the dealt People inbox (cards 1 and 2 of 3; Peek was the third), steered 2026-12-01 after a side-by-side: sectioned lists from the first, the Inbox from the second. seed:a5a3fc29f180ace4

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: Follow on a row changes to Following in place and the row moves to its new section on the next load, never while the athlete is looking. Motion grammar: the platform's own list changes; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/ppl-compare.html`, `ppl-relationship.html`, `ppl-inbox.html`.

## Finish review (2026-12-01)

Verdict: ship with fixes. Judged by eye against `ppl-relationship.html` and `ppl-inbox.html` (read as HTML, not rendered) on Android layoutlib screenshots and iOS 26.0 snapshots. There was no build state file. The FORM seed was confirmed known with `--check-seed` from the worktree where the direction round ran.

Kept: one person row everywhere; the count-headed relationship sections; the Inbox's one filled action per decision card, with Declined folded at the end under its privacy note.

Accepted adaptations:
- On iOS, Follow is a tonal capsule rather than an outlined pill.
- The invite card shows the activity's title and figures rather than "Added you to their ride".
- Avatars are neutral grey initials.
- On Android, the cards keep the app-wide `AppCard` fill (`surfaceContainerLow`), as every other Android page does, rather than the comp's white; iOS draws white grouped cards.
- On iOS, the Search snapshot's large title sits flush with the left edge, as it did before this change: an artifact of the snapshot harness, not of this redesign.

Fixed after the review:
1. Android's relationship badge is a neutral fill (`surfaceContainerHighest`, `onSurfaceVariant`), like iOS `MarkBadge`: never violet.
2. iOS Following and Requested labels use the system secondary label colour; `.secondary` had taken the button's tint.
3. The latest-activity line is brief ("42 km", "2.4 km"). Each number keeps its unit and each " ·" its part on one line, with no-break spaces (`PeopleTexts.distance`, `people_dot_pair`).
4. The Inbox banner leads with its numeral at title size, then "waiting", read aloud as one phrase (`InboxTexts.waitingNumber`, `waitingLabel`). The tint is lower-chroma on both platforms, so Approve stays the loudest violet.
5. Android's search field fills the readable column, in line with the mode buttons and the cards.
6. Android's screenshots capture the own profile's Inbox entry (`ownApproving`).

Left as they are:
- Initial avatars could take a per-person tint.
- On iOS the Inbox's decision cards are separate list sections, about 35pt apart rather than 12.
