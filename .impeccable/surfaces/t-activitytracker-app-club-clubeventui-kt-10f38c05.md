---
version: 1
slug: "t-activitytracker-app-club-clubeventui-kt-10f38c05"
primary_target: "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubEventUi.kt"
related_targets: ["feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubEventEditUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubEventsUi.kt","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentLeaderboardUi.kt","feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/OrganizationHeaderUi.kt","iosApp/iosApp/Screens/ClubEventPageView.swift","iosApp/iosApp/Screens/ClubEventEditView.swift","iosApp/iosApp/Screens/ClubEvents.swift","iosApp/iosApp/Screens/SegmentLeaderboardView.swift","iosApp/iosApp/Screens/OrganizationHeader.swift","iosApp/iosApp/Screens/ActivityPage.swift"]
---

# Races

Mode: Operate. Audience: racers in a trail, gravel or uphill race series and their parents (a NICA rider is often a minor), club members and visitors checking when and where a race runs and who rode it; organizers in a race organizer's linked club who mark an event a race and pick its course. Job: the race page says at a glance whether the race is upcoming, live or over, where the course goes and when it's open for racing; the board lists the racers who chose to be shown; a racer chooses that in one tap from wherever they are. Constraints: Compose (Android, desktop, web) and SwiftUI over one shared state; every word chosen in Kotlin (`ClubEventTexts`, a new `RaceTexts`); no new visual language: the event page, its RSVP bar, Edit event's cards, the leaderboard screen's rows, chips and pinned place, `StatusBadge`, `AppNotice`, the organization page's tabs. OpenSpec change `add-race-organizers`; course grants and race closures follow in `add-race-course-grants`.

## Direction contract

THESIS: A race is the event page it already is, with a state band, its course and its results added in place; it refuses a separate race screen, a new board style, and any list of racers who didn't choose to be shown.

OWN-WORLD: The event page's order is kept (map, title block, details, RSVP bar). The map draws the course in order with its start and finish. Under the title a band names the race state: "Starts in 3 days" with the window on the event's clock; "● Live · 3 h 12 min left" with the count finished; "Results" when the window has closed. A Course card lists the segments in order with their lengths; a Results card shows the top three and the viewer's own place, with All results opening the race board. The board is the segment leaderboard screen: the same rows, chips (sport, Following, brackets) and pinned place, a muted footnote saying only racers who chose it, and only what you may see, are listed.

STORY: Maya RSVPs Going to Corner Canyon Classic three days out; the bar's second line, "Show me on this race's results", is off, and she turns it on. Race morning the band turns green-tinted "● Live"; at noon the Results card shows her first. Theo, a non-member of the Public club, rode the course in the window; the board shows him a notice "You're not on the results" with Show me, and his own activity shows a Race card with the same switch. An organizer opens Edit event, turns on "This is a race", picks the course's four segments in order and the window, and saves from the save bar.

FIRST VIEWPORT: Phone, the race page upcoming: course map, Race badge and organizer, title, the state band, the Course card's first rows, and the RSVP bar with its results switch. Live: the band, Results so far. The board: title, chips, rows, your pinned place.

FORM: seed: none (pinned): the event page's existing world, as the brief's constraint asks ("no new visual language: the event page, its RSVP bar, Edit event's cards, the leaderboard screen's rows, chips and pinned place"), so nothing was rolled. Decision round (`.impeccable/mocks/decision/add-race-organizers-directions.html`), picks taken 2026-12-13:
1. Race page: A (not the recommended B), a state band on the event page: its order kept, the band under the title, then the Course card and the Results card (top 3, your place, All results).
2. Board: A, the segment board reused: rows, chips (sport, Following, age, weight, gender), the pinned place with the gap to first, a footnote; no splits.
3. Racer's choice: B, wherever the racer is: a switch under the RSVP bar's answer for members; on the board, an `AppNotice` "You're not on the results" with Show me for a viewer whose own finish isn't listed; on their own activity that finished the course, a Race card with the race and the same switch. One record behind all three.
4. Marking a race: A, "This is a race" in Edit event opening a Race card of rows (Course, Window); the course picker adds segments in order. The Course closures row with its grant state badge and the "Count on everyday leaderboards" switch come in `add-race-course-grants`, in this same card.
Product picks: closures keep applying 6 hours after the window (course grants change); operators decide course grants and the review names the land managers and stewards the course crosses; the change is split, grants following in `add-race-course-grants`.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, and DESIGN.md's event page, RSVP bar and organization page entries updated for races.

Signature interaction: the state band changing from upcoming to live to results as the window opens and closes, with nothing else on the page moving. Motion grammar: none beyond the platform's; the band's words change, it does not animate.

Mockups (working material, not committed): `.impeccable/mocks/decision/add-race-organizers-directions.html`.

## Finish review

2026-12-15, `impeccable-finish-reviewer`, on Compose screenshot references and iOS 26.0 snapshots (the decision sketch wasn't on this machine; judged against this brief, DESIGN.md and the existing event and leaderboard captures). Disposition: fix, then fixed. The build keeps the brief's thesis on both platforms: a race is the event page with a state band under the title, a Course card and a Results card; the race board is the segment leaderboard reused as is (rows, chips, pinned place with the gap, the privacy footnote, the "You're not on the results" notice with Show me); the racer's switch is under the RSVP bar, on the board and on the activity's Race card, one record behind all three; Edit event's "This is a race" card follows the form and its save bar. Accepted adaptations: the live band takes the secondary container rather than the STORY's green, since DESIGN.md keeps green for trail ratings, and it counts racers listed rather than finished, since that is what the board may show. Fixed after the review: Compose's Results card rows overran the card; the Live mark was a play triangle on Compose and a ring on iOS, now one dot on both; the upcoming band's window line repeated the event's date and now says the course is open; the Course card moved up to the first viewport on both platforms; Edit's same-day window no longer repeats its date; Compose's Course dividers are inset like the app's other cards of rows; the organization page's past races are grouped under Past without "You're going". Keep: the band's words change while nothing else moves, and the board stays the segment board.

## Course grants (add-race-course-grants)

Planned 2026-12-14 on choice 4A, with no new round: the Race card in Edit event gains a Course closures row (state badge: Not asked, Waiting, Approved, Declined, Revoked, Changed · waiting) opening a sheet that names the land managers and stewards the course crosses, the grant window with its 6-hour grace, Contact and About, and Ask for a course grant or Withdraw. Closures are posted from Our trails' status sheet with Schedule on and the race's window filled in; any steward gets Schedule (Starts, Ends). Trail pages show the race organizer's line between the land manager's and the steward's. The operators' review of course grants is on the admin site's Stewards page, built from its view kit (badge, table, map, action forms) like the stewardship review: the admin site has no surface brief, so it took no Impeccable round. The change's finish review is recorded here.

Race efforts on the leaderboard (user's pick, 2026-12-14, replacing the organizer's switch): race efforts count on every board; a raced segment's leaderboard adds a last chip, "Race efforts shown" / "Race efforts hidden" (a `BoardChoice` like the period, scope and bracket chips, marked while hidden, kept for the visit), and its rows carry the existing Race `MarkBadge` after the date. Both reuse existing pieces in their existing places, so no Impeccable round was needed.

## Finish review (Dec 15, 2026)

Reviewed on Compose captures (Android screenshot references) and iOS 26.0 snapshots, light and dark, against 4A, this section and DESIGN.md. Disposition: fix, not rebuild. The build keeps the 4A world: one Course closures row with its badge opening one sheet (grant window with its 6-hour grace, who the course crosses, Contact, About, Ask or Withdraw, or verify first), Our trails listing a race's course under its name with Post for the course, the race organizer's line between the land manager's and the steward's, and Race marks after the date on leaderboard rows. All of it reuses existing pieces in their places, with no banned elements or faked materials. Material fixes, applied:
1. The race efforts chip sat off-screen in the phone's scrolling chip row, so a hidden board lost rows with no visible cause: it leads the chip row while it hides them, the row scrolled back to its start (both platforms).
2. A scheduled closure read "Closed Thu …" beside an Open badge: ahead of its start it reads "Closes …" (the race organizer's too).
3. Android's Course closures row used the expand-in-place chevron for a row that opens a sheet: the forward chevron, as on iOS.
4. iOS truncated the Contact (the race director's phone): label over value, as About.
5. Schedule repeated Starts and Ends over date and time rows: one row per end, date and time trailing.
6. The scheduled-closure and held-schedule captures didn't show their states: tall captures added.
7. Not asked and Waiting looked the same: Not asked is neutral with no icon, Waiting keeps the pending tone.

Keep: the single Course closures row and the race organizer's line as built; don't split either into new cards or tones.
