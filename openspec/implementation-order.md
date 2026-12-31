# Implementation order

A suggested order for the open changes in `openspec/changes/`. Update it when a change is archived, added or reordered.

The changes fall into seven tracks that touch different parts of the code, so one change from each track can be in progress at once. Within a track, go in order: each change either needs the one before it or edits the same screens.

**In progress:** nothing is being built. Track G's five changes are planned in full.

## Track A: shells and the week

The app shells' redesign (`.impeccable/surfaces/app-shells-dusk-dock.md`) and the web shell's follow-ups. Order and reasons also in `.impeccable/redesign-status.md`.

| # | Change | Needs | Why here |
|---|---|---|---|
| A1 | `athlete-week-summary` | archived | Everything below reads the week. It touches no goals code (goals keep the AppView's per-goal progress). |
| A2 | `app-shell-foundation` | archived | The shared colours, the Your week card, Add in the shell and the avatar, before any platform draws them. |
| A3 | `android-shell-bar`, `ios-shell-dock`, `desktop-shell-dock` | archived | One per platform. |
| A4 | `feed-side-column` | archived | Lays the wide feed's column beside the finished navigation, on every platform. |
| A5 | `settings-split-heading` | archived | One heading over Settings' split, beside the finished bar and sidebar. |
| A6 | `web-live-ranges` | archived | Web only; draws the sky's ranges from the week. |

`web-footer-everywhere` (web only) needs nothing beyond the archived `web-shell`. `web-signed-out-site` (web only, planned in full) follows it, since its signed-out footer uses the footer's About. `web-shared-pages-signed-out` (web only, planned in full) follows `web-signed-out-site`, whose frame, shared-link notice and waiting links it reuses; it also changes the AppView (the opt-out on every query without a viewer, the Bluesky label, a rate limit for those queries), the `actor.profile` lexicon and Settings on every platform, and its AppView part ships before its web client.

## Track B: places

Place pages built on generic sites (archived) and the importer.

| # | Change | Needs | Why here |
|---|---|---|---|
| B0 | `noaa-wrecks` | archived | Importer only: no lexicon or client change. |
| B1 | `peaks-and-passes` | archived | The first site-kind round, so it settled how each kind's place sign is drawn. |
| B2 | `cave-dive-sites` | archived | Small refinement of the dive site page. Its safety notice matters for a sport the app already tracks. Like B0, it edits the importer's dive-site extraction. |
| B3 | `climbing-crags` | archived | A new site kind with its own sign, following B1's rules. |
| B4 | `climbing-route-ticks` | archived | Builds on the crag page. |
| B5 | `water-spots` | archived | Two new site kinds (surf and swim) with a Conditions strip. It reuses B3's dwell visit rule, site reports, shared Conditions card and site closures. |
| B6 | `indoor-venues` | archived | A new site kind without GPS tracks. |

## Track C: trails and segments

Segment and trail importer changes, apart from the site pages.

| # | Change | Needs | Why here |
|---|---|---|---|
| C1 | `winter-trails` | archived | Small: new segment sport groups and a map browse filter. |
| C2 | `nearby-amenities` | archived | Adds amenities to the trail, segment and site pages. |
| C3 | `whitewater-sections` | archived | Uses C2's put-ins, take-outs and slipways. |
| C4 | `lap-tracks` | archived | Changes segment efforts and the boards' ranking key, adds the `track` kind, the `motor` group and two activity types (Karting, Car track day). The largest of the track, so it went last. It adds track looks to the place sign (`PlaceSignView`, Compose and iOS). |

## Track D: clubs and organizations

Clubs, and the organization kinds built on the archived `add-organization-accounts`.

| # | Change | Needs | Why here |
|---|---|---|---|
| D1 | `club-goals` | archived | |
| D2 | `add-outside-verifications-and-reserved-names` | archived | Reserves names before more organization kinds arrive, and honours Bluesky's verifications. |
| D3 | `add-delegated-verifiers` | archived | Governing bodies vouch for their teams, on D2's trusted-verifier table. |
| D4 | `add-brand-accounts` | archived | Brands are the most impersonated accounts, so name reservations come first: approving a brand reserves its name. A reviewed organization kind with a posts-only page; gear models left to a later change. |
| D5 | `add-race-organizers` | archived | Races are club events, so it follows D1's club page changes: races, the race page, the race board and the per-race opt-in; the NICA question is answered by the opt-in being off for everyone. |
| D6 | `add-race-course-grants` | archived | Split from D5 in its design round (Dec 13, 2026): course grants per race, closures in the window plus 6 hours, windowed trail updates, race efforts off everyday boards, the admin review. Its surfaces were chosen in D5's round. |
| D7 | `bold-club-page` | archived | One full header in the club's own colour, with its photo or a ridge. |

## Track E: mentions

@ mentions of people, trails, segments and sites, and an Inbox that tells people about them. Explored and split on Dec 23, 2026. All four are built and archived.

| # | Change | Needs | Why here |
|---|---|---|---|
| E1 | `mentions-in-comments` | archived | The picker, the saved form, the linked text and the "who can mention me" setting, in the smallest place to prove them. |
| E2 | `inbox-mentions-and-replies` | archived | So every later place reaches people the day it ships. Comments on the athlete's own activities and posts were added in its design round. Adds a private record, so the oldest sign-ins must sign in again once. Still to do: look at it on a live iPad. |
| E3 | `mentions-in-posts-and-reports` | archived | Descriptions, posts, bios and reports. Mostly wiring, over the most forms. Also gave a crag's and a water spot's reports their list. |
| E4 | `mentions-in-clubs` | archived | Threads, the comments on them and a club's description. Adds the clubmates rule and keeps membership hidden from non-members. |

## Track F: typing and correcting activities

What an athlete can type and correct, on entries made by hand (F1 to F4) and on recordings (F5 to F8), after the archived `edit-strength-sets`. Explored and split on Dec 27, 2026. All eight are built and archived.

| # | Change | Needs | Why here |
|---|---|---|---|
| F1 | `edit-manual-entries` | archived | The date, start time and basic figures, when adding and later, and no trim for an activity with nothing recorded. It decides what a manual entry is and builds the figures form the rest use. |
| F2 | `manual-entry-sport-details` | archived | Crag, routes, venue and dive site in Add activity, which only Edit had. Moved Sport up in the shared form and added a private list of the athlete's crags. |
| F3 | `manual-dive-details` | archived | Depth, gas and tanks, beside F2's dive site, and an export for a typed dive. |
| F4 | `manual-pool-swims` | archived | A pool and a number of lengths, which give the distance. |
| F5 | `correct-recordings` | archived | Fills in what a device didn't record, and corrects distance without GPS. It settled how a correction is marked and undone, which F6 to F8 reuse. |
| F6 | `shift-recording-time` | archived | Moves a recording whose device had the wrong clock. A moved recording never counts in a race. |
| F7 | `correct-pool-lengths` | archived | Missed turns, wrong strokes and a wrong pool length on a recorded swim. Points out likely miscounts. |
| F8 | `complete-recorded-dives` | archived | Adds what a dive computer doesn't log, with F3's Dive strip, and corrects its gas, tank size and dive number. |

## Track G: bolder screens

Screens one tap under the tabs that read flat beside the feed, club, activity and place pages. Picked on Dec 30, 2026 from the Android screenshots of 74 screens. None changes a lexicon or a permission, and only G5 touches the AppView (one query's order). They touch different screens, so they can be built in any order. All five design rounds are settled. Two can run at once if they share little code: G4 goes beside any other, and G2 beside G3 or G5. G1 shares the header colours with G3, `SegmentBoardTexts.kt` with G5 and the club goals page with G2, so it goes first or alone with G4.

| # | Change | Needs | Why here |
|---|---|---|---|
| G1 | `bolder-leaderboards` | planned in full | One shared row behind seven boards, and amber is already the podium's colour, so it gains the most for the least new design. |
| G2 | `bolder-goals` | planned in full | Replaces the locked rule that keeps the week strip in ink. Its week strip is shared with the club page. |
| G3 | `bolder-profiles` | planned in full | Makes a profile the third page to open on a band of colour, which changes a named rule in DESIGN.md. |
| G4 | `zone-bars-in-training-zones` | planned in full | Small: the zones are already in the page's state. |
| G5 | `richer-starred-segments` | planned in full | Small: the line and the viewer's best time are already served with each star. Fixes which session is the best on a ranked lap track. |

## Suggested next starts

`bolder-leaderboards` is ready to build (the winner's band, in dusk and gold). `bolder-goals` is ready too (the filling panel). `bolder-profiles` is ready too (the portrait). `zone-bars-in-training-zones` is ready too (colour blocks with whole ranges). `richer-starred-segments` is ready too (rows with the line).
