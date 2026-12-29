# Implementation order

A suggested order for the open changes in `openspec/changes/`. Update it when a change is archived, added or reordered.

The changes fall into six tracks that touch different parts of the code, so one change from each track can be in progress at once. Within a track, go in order: each change either needs the one before it or edits the same screens.

**In progress:** none. **Ready to build:** `bold-club-page` (track D, D7), `manual-dive-details` (track F, F3), `manual-pool-swims` (F4) and `correct-recordings` (F5), all planned in full. `shift-recording-time` (F6) is planned too and waits for F5.

## Track A: shells and the week

The app shells' redesign (`.impeccable/surfaces/app-shells-dusk-dock.md`) and the web shell's follow-ups. Order and reasons also in `.impeccable/redesign-status.md`.

| # | Change | Needs | Why here |
|---|---|---|---|
| A1 | `athlete-week-summary` | none | Everything below reads the week. It touches no goals code (goals keep the AppView's per-goal progress), so it can start now, beside `club-goals`. |
| A2 | `app-shell-foundation` | A1 | The shared colours, the Your week card, Add in the shell and the avatar, before any platform draws them. |
| A3 | `android-shell-bar`, `ios-shell-dock`, `desktop-shell-dock` | A2 | One per platform. They don't share files, so they can run side by side. |
| A4 | `feed-side-column` | A3 | Lays the wide feed's column beside the finished navigation, on every platform. |
| A5 | `settings-split-heading` | A3 (Android and desktop) | One heading over Settings' split, beside the finished bar and sidebar. |
| A6 | `web-live-ranges` | A1 | Web only; draws the sky's ranges from the week. |

`web-footer-everywhere` (web only) needs nothing beyond the archived `web-shell`. `web-signed-out-site` (web only, planned in full) follows it, since its signed-out footer uses the footer's About. `web-shared-pages-signed-out` (web only, planned in full) follows `web-signed-out-site`, whose frame, shared-link notice and waiting links it reuses; it also changes the AppView (the opt-out on every query without a viewer, the Bluesky label, a rate limit for those queries), the `actor.profile` lexicon and Settings on every platform, and its AppView part ships before its web client.

## Track B: places

Place pages built on generic sites (archived) and the importer.

| # | Change | Needs | Why here |
|---|---|---|---|
| B0 | `noaa-wrecks` | none | Importer only: no lexicon or client change. It can run at any time, alongside anything. |
| B1 | `peaks-and-passes` | archived | The first site-kind round, so it settled how each kind's place sign is drawn. |
| B2 | `cave-dive-sites` | B1 | Small refinement of the dive site page. Its safety notice matters for a sport the app already tracks. Planned in full. Start it once `noaa-wrecks` lands: both edit the importer's dive-site extraction. |
| B3 | `climbing-crags` | B1 | A new site kind with its own sign, following B1's rules. |
| B4 | `climbing-route-ticks` | B3 | Builds on the crag page. |
| B5 | `water-spots` | B3 | Two new site kinds (surf and swim) with a Conditions strip. Planned in full. It reuses B3's dwell visit rule, site reports, shared Conditions card and site closures, and edits the same files, so it starts once `climbing-crags` is archived. |
| B6 | `indoor-venues` | B1 | A new site kind without GPS tracks. |

B2 to B6 all edit `SiteUi.kt` and iOS `SitePage`, so run them one at a time; B4 and B5 also build on B3.

## Track C: trails and segments

Segment and trail importer changes, apart from the site pages.

| # | Change | Needs | Why here |
|---|---|---|---|
| C1 | `winter-trails` | none | Small: new segment sport groups and a map browse filter. |
| C2 | `nearby-amenities` | none (after B1 is easier) | Adds amenities to the trail, segment and site pages. It touches `SiteUi.kt` too, so don't run it beside a B change. |
| C3 | `whitewater-sections` | C2 (optional) | Uses C2's put-ins, take-outs and slipways. |
| C4 | `lap-tracks` | none | Planned in full. Changes segment efforts and the boards' ranking key, adds the `track` kind, the `motor` group and two activity types (Karting, Car track day). The largest of the track, so it goes last. It adds track looks to the place sign (`PlaceSignView`, Compose and iOS) and edits `feed/defs.json`, as B3 and B5 do, so don't run it beside them. |

## Track D: clubs and organizations

Clubs, and the organization kinds built on the archived `add-organization-accounts`.

| # | Change | Needs | Why here |
|---|---|---|---|
| D1 | `club-goals` | in progress | |
| D2 | `add-outside-verifications-and-reserved-names` | none | Reserves names before more organization kinds arrive, and honours Bluesky's verifications. |
| D3 | `add-delegated-verifiers` | D2 | Governing bodies vouch for their teams, on D2's trusted-verifier table. |
| D4 | `add-brand-accounts` | archived | Brands are the most impersonated accounts, so name reservations come first: approving a brand reserves its name. Planned in full: a reviewed organization kind with a posts-only page; gear models left to a later change. It touches the organization header and Organization settings like D3, so run it before or after D3, not beside it. |
| D5 | `add-race-organizers` | D1, D3 | Races are club events, and D1 is editing club pages now. Planned in full (Dec 13, 2026): races, the race page, the race board and the per-race opt-in; the NICA question is answered by the opt-in being off for everyone. |
| D6 | `add-race-course-grants` | D5 | Split from D5 in its design round (Dec 13, 2026): course grants per race, closures in the window plus 6 hours, windowed trail updates, race efforts off everyday boards, the admin review. Proposal only; its surfaces were chosen in D5's round. |
| D7 | `bold-club-page` | nothing open | One full header in the club's own colour, with its photo or a ridge. Planned in full. UI only, so it can run beside a track F change. |

## Track E: mentions

@ mentions of people, trails, segments and sites, and an Inbox that tells people about them. Explored and split on Dec 23, 2026. All four are built and archived.

| # | Change | Needs | Why here |
|---|---|---|---|
| E1 | `mentions-in-comments` | archived | The picker, the saved form, the linked text and the "who can mention me" setting, in the smallest place to prove them. |
| E2 | `inbox-mentions-and-replies` | archived | So every later place reaches people the day it ships. Comments on the athlete's own activities and posts were added in its design round. Adds a private record, so the oldest sign-ins must sign in again once. Still to do: look at it on a live iPad. |
| E3 | `mentions-in-posts-and-reports` | archived | Descriptions, posts, bios and reports. Mostly wiring, over the most forms. Also gave a crag's and a water spot's reports their list. |
| E4 | `mentions-in-clubs` | archived | Threads, the comments on them and a club's description. Adds the clubmates rule and keeps membership hidden from non-members. |

## Track F: typing and correcting activities

What an athlete can type and correct, on entries made by hand (F1 to F4) and on recordings (F5 to F8), after the archived `edit-strength-sets`. Explored and split on Dec 27, 2026. F1 and F2 are built and archived, and F3 to F6 are planned in full. The others are proposals only: each gets its design round, design, specs and tasks when its turn comes.

| # | Change | Needs | Why here |
|---|---|---|---|
| F1 | `edit-manual-entries` | archived | The date, start time and basic figures, when adding and later, and no trim for an activity with nothing recorded. It decides what a manual entry is and builds the figures form the rest use. |
| F2 | `manual-entry-sport-details` | archived | Crag, routes, venue and dive site in Add activity, which only Edit had. Moved Sport up in the shared form and added a private list of the athlete's crags. |
| F3 | `manual-dive-details` | F1, F2 | Depth, gas and tanks, beside F2's dive site. Planned in full. |
| F4 | `manual-pool-swims` | F1 | Pool length and number of lengths. Planned in full. |
| F5 | `correct-recordings` | F1 | Fills in what a device didn't record, and corrects distance without GPS. It settles how a correction is marked and undone, which F6 to F8 reuse. Planned in full. |
| F6 | `shift-recording-time` | F1, F5 | Moves a recording whose device had the wrong clock. A moved recording never counts in a race. Planned in full. |
| F7 | `correct-pool-lengths` | F4, F5 | Missed turns, wrong strokes and a wrong pool length on a recorded swim. |
| F8 | `complete-recorded-dives` | F3, F5 | Adds what a dive computer doesn't log, with F3's Dive strip. |

All eight edit the Add or Edit activity forms, so run them one at a time. F6, F7 and F8 don't need each other and can go in any order.

## Suggested next starts

1. `bold-club-page` (D7): planned in full, with a look together after the iPhone version.
2. `manual-dive-details` (F3): planned in full.
3. `manual-pool-swims` (F4): planned in full. Before or after F3, not beside it.
4. `correct-recordings` (F5): planned in full. It needs neither F3 nor F4, and opens the way to F6.
5. `shift-recording-time` (F6): planned in full. After F5.
