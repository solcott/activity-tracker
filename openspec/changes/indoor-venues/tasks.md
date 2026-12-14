# Tasks

## 1. Before starting

- [x] 1.1 Read the surface brief's "Venue round" (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`), the sketch `.impeccable/mocks/decision/indoor-venues-details.html` (uncommitted: ask the parent session for it if the worktree lacks it) and design.md. Merge `main` into the branch and note the next free Flyway version (V127 unless another branch took it). Confirm OSM's keys for climbing gyms (`climbing:boulder`, `climbing:toprope`, `climbing:sport`), pool access and `swimming_pool` values, and `length` on pools against the wiki, and correct design.md if any differs. Verify the brief and design agree.

## 2. Lexicons

- [x] 2.1 Following the `lexicon-change` skill:
  - add `venue` to `feed.defs#siteKind` and to the `kinds` known values of `searchSites` and `searchSiteNames`;
  - add `#siteVenue` (with the open enum `venueFacility`) and `feed.site#venue`;
  - add `#venuePick` and `venue` to `feed.activity` and `feed.activityDetails`;
  - add `#venueSport` and `siteView.venueSports`, and `activityView.siteSession`;
  - add `facilities` to `searchSites` and `searchSiteNames`, and `sport` to `getSiteRegulars` and `getSiteVisits`;
  - add the query `feed.getActivityVenues`.

  Verify `./gradlew lintLexicons` passes.
- [x] 2.2 Regenerate the generated namespaces. Add `SiteKind` radius bounds for `venue` (15–500 m, 60 m), the shared facility table (`VenueFacility.admits`), and the pick to `DetailCategory.SUMMARY_FIELDS` under Map, with a venue pick counting as Map data. Verify `:core-lexicon:jvmTest` passes: `LexiconMirrorTest`, `DetailCategoryTest` (the pick splits and merges like the polyline; a trackless swim with a pick has Map data), a facility table test (every row of design.md's table, open-water swim and treadmill refused) and serialization tests for a venue and a pick.
- [x] 2.3 Add the venue record, the pick's Map-tier rule, `getActivityVenues` (owner only), `venueSports` (Regulars-rule counts) and the never-kept location fix to `.agents/rules/privacy-model.md`, then run the `lexicon-auditor` agent over every changed NSID. Verify it reports no mismatch and `scripts/check-agent-sync.sh` passes.

## 3. Importer

- [x] 3.1 Add `OsmVenues.kt` and its pass in `OsmData`: named sports and fitness centres with facilities, standalone named pools, rinks and indoor tracks, centres taking what they hold, placement, radius and ids. Verify `ExtractVenuesTest` covers every `sites/site-import` venue scenario: climbing gym, bouldering gym, rec centre, gym without climbing, outdoor track, large centre, pool length.
- [x] 3.2 Drop private pools by access, landuse, building and `swimming_pool` type, and make `publish-sites` write `venue`. Verify tests for the backyard pool, the hotel pool in a centre, a public pool in residential landuse (`access=yes`, kept), and `PublishSitesTest` with a venue entry.
- [x] 3.3 Update the `segment-import` skill: the venue rules, why the osmium trails filter needn't change (`extract-sites` reads the full extract), and a per-region check that samples imported pools for private ones. Verify `scripts/check-agent-sync.sh` passes.

## 4. AppView

- [x] 4.1 Add `SiteKinds.VENUE` and `VisitRule.PICK`, and the migration at the next free version: `site_venue_facilities (site_uri, facility)`, filled when a venue is indexed. Verify matcher tests: a track through a venue gives no visit, Create site refuses kind `venue`, and `MigrationVersionsTest`.
- [x] 4.2 Read the venue pick from the record or the Map tier's details record. Apply it with the live, facility, consent and 2 km checks, in the `track` job and in a `venue` job queued when only the pick changes, with the visit at the narrowest of the activity's and Map's tiers. Serve it in `activityView.site`, and `siteSession` to the athlete alone. Verify tests for every `sites/venues` pick scenario: pool swim from a watch, pick far from the track, matching off, Map narrower than the activity, hockey at a rec centre, open-water swim, and None.
- [x] 4.3 Add `feed.getActivityVenues` (owner only): your venues admitting the sport, with counts, at most 10, and the track-start suggestion from the usable segment track's first position. Add `facilities` to `searchSites` and `searchSiteNames`. Verify route tests: the owner, another viewer refused, a start in a privacy zone (no suggestion), an indoor-track run's suggestion, and search by name refusing a rink for a bouldering session.
- [x] 4.4 Serve `siteView.venueSports` and the viewer's visits on venues under the Regulars rule, and take `sport` on `getSiteRegulars` and `getSiteVisits`. Make the AppView's call logging leave out query strings (it logs `call.request.uri` today), so no `searchSites` box is logged. Verify tests for lap swimmers at a rec centre, no sport given, an unknown sport, a hidden athlete left out of the counts, and a log line with no query string.
- [x] 4.5 Add the venue routes and rules to `.agents/rules/appview.md`'s privacy inventory. Verify `:server-appview:test` passes.

## 5. Apps: texts, sign, rows and page

- [x] 5.1 Add the strings to `:ui-resources` (the kicker, facility words, "Pool 50 m" and yard forms, Sports here, Your sessions here, the strip's and the ask's lines with each sport's noun, "your session", "Counts once segment matching is on") and the vectors `ic_venue_roof`, `ic_venue_hold`, `ic_venue_pool`, `ic_venue_skate`, `ic_venue_track` traced from the sketch. Build the chip, row line, strip and ask lines in the site and form texts. Verify `SitePageTextsTest`, `SiteBrowseTextsTest` and `SharedTextNamesTest` cover the rec centre, the yard pool, and each sport's noun.
- [x] 5.2 Add `PlaceSignLook.Venue` and `PlaceSignColors.Venue` with the horizontal lines, the roof tile, the chip row (`PlaceSign.chips`), and `BrowseMark.Venue(facility)` in `PlaceRow`. Verify `PlaceSignColorsTest` (ink and muted on steel at least 4.5:1), `PlaceRowUiTest`, and new `PlaceRowScreenshots` (gym, pool, rink, and a mixed list with a summit, a dive site and a crag).
- [x] 5.3 Lay out the venue page in `SiteUi.kt`: Your sessions here as `mapSheetLead()`, Sports here with the sport choice (segmented for 2–4, menu for more, none for one) narrowing Regulars and Activities, then Regulars and Activities. Add `SiteSamples` `venueGym`, `venueRecCentre` and `venueNoSessions`. Verify presenter tests (choosing a sport reloads Regulars and Activities with it; one sport shows no choice), `ContentLoadingConformanceTest`, and new site page screenshots, light and dark, recorded with `:androidApp:updateDebugScreenshotTestDefaultTestSuite`.
- [x] 5.4 Add the Venue card to the activity page above Summits and passes, the venue first in the panel's story, and the venue line on the activity card where a dive's site shows. Verify `ActivityDetailUiTest`, the activity card's UI test (venue shown; Map narrower than the viewer, none), and screenshots for an own pool swim, someone else's and one with Map hidden.
- [x] 5.5 Add `ActivityFormVenueStrip` and place it in Edit activity's About card for venue sports, with Map's audience on its row. It loads `getActivityVenues`, offers the Nearby row where `PlaceLocator` is bound (one fix on tap, rounded, the 25 km box, nearest first; refusal remembered while the editor is open), searches through `searchSiteNames` with the sport's facilities, and saves the pick under the Map tier through `ActivityRepository`, naming the change; Map is offered once a trackless activity has a pick. Verify `EditActivityPresenterTest` (opening the strip, track-start first, choosing, None, asking, refusing then tapping again asks nothing, no venues nearby, the fix absent from the saved records and the outbox, double save written once), a UI test that a ride has no strip and web has no Nearby row, and the `venuePicker`, `venuePickerNearby` and `venuePickerDenied` screenshots.

## 6. iOS

- [x] 6.1 Run `generateIosResources`. Then draw:
  - the venue look in `PlaceSignStyle`, `PlaceSignView.swift` (with the chip row) and `PlaceRow.swift`;
  - the venue page on `SitePage`, with Sports here and the sport choice;
  - the Venue card on `ActivityPage`, the story's venue, and the line on `ActivityCardView`;
  - the Venue strip in `ActivityForm.swift` and `EditActivityView`, a disclosure row with an inline picker and the Nearby row.

  Export what Swift needs. Verify the simulator `xcodebuild`, the Swift stub check, the Swift tests, and new snapshots (gym, rec centre, venue rows, Venue card, venue picker at rest, nearby and denied), light and dark.

## 7. Finish

- [x] 7.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's Venue round and the sketch, on Compose captures and iOS snapshots, light and dark, including the mixed browse list the brief asks for. Apply its material fixes and record the verdict in the brief. Verify the brief has the round's Finish review.
- [x] 7.2 Add to DESIGN.md:
  - Place sign: the steel look with its roof tile and facility chips;
  - Place row: the steel swatch with the facility glyphs;
  - Place page: Your sessions here and Sports here with its sport choice;
  - Activity form: the Venue strip and its one-time location ask;
  - the sidecar.

  Move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows the venue sign. (Done in 83f61e63. `impeccable context` loads DESIGN.md and the sidecar cleanly, but it prints only the frontmatter summary and the do's and don'ts, never signature components, so it can't show the venue sign, nor the crag or water ones. The sidecar's "Venue Sign and Swatch" entry is there.)
- [x] 7.3 Run `./gradlew check`. Verify it passes.
- [x] 7.4 On the local stack (`scripts/dev.sh --seed alice`, plus bob as a follower and carol as neither), extract and publish a small synthetic extract: a climbing gym, a rec centre holding an unnamed pool and rink, a standalone named pool, a backyard pool tagged private, and a named indoor track. Then:
  - as alice, log a pool swim with no GPS at Followers with Map at Followers and pick the rec centre from Nearby (allow once) and from Your venues on a second swim;
  - log an indoor-track run whose track starts in the track's venue and check the suggestion;
  - as bob, log a hockey game at the rec centre.

  Check, in a Compose app and on iOS, the venue sign, Sports here narrowing Regulars, the Venue card, the story and feed card lines, the strip at rest, nearby and denied, that the backyard pool wasn't imported, that carol sees no venue on alice's swims, and that no record or AppView log line holds the fix. Record the result here.

  Result, 13 December 2026, by script (the app UI half waits on someone at the Mac: computer use and the simulator panel can only be approved there):
  - The extract gave 4 venues and dropped the backyard pool. They are: Momentum Millcreek [climbing, bouldering]; County Ice & Aquatic Center [pool, iceRink], with its pool length; Northwest Aquatics [pool]; and Olympic Oval [indoorTrack]. Publishing them as importer.test left all 4 active.
  - Searches: `searchSiteNames` and `searchSites` with `facilities=iceRink` returned the rink.
  - Alice's picks:
    - a Public swim with Map Public, picking Northwest Aquatics;
    - a Public swim with Map at Followers, its pick only in the Followers `activityDetails` in her space;
    - the Oval, picked on her indoor-track run, whose track start `activity_venue_starts` had recorded with no visit before the pick.
  - Bob's pick: a Public ice hockey game at County Ice.
  - `getActivity`:
    - Carol sees no venue on the Followers-Map swim and sees the venue on the rest.
    - Bob, a follower, sees all of them.
    - `siteSession` goes to the athlete alone: alice's swims are sessions 1 and 2, and bob's game is session 1.
  - Counts and filters:
    - `venueSports`: Northwest Aquatics counts 2 swims for alice and 1 for carol. County Ice counts 1 iceHockey and the Oval 1 run.
    - `getSiteRegulars` with `sport=swim` lists alice, and with `sport=run` lists no one.
  - `getActivityVenues` returns Your venues and the track start to alice, and NotFound to bob.
  - The AppView's call log holds no query string.
  - The Compose and iOS checks (sign, Sports here, Venue card, story and card lines, strip at rest, nearby and denied) are covered only by presenter tests, UI tests, screenshots and snapshots so far.
  - The branch's AppView ran against the `appview_venues` clone, since dropped. The shared AppView was restored as pid 38022, and the shared database stayed at V118.

  Result, 14 December 2026, in the apps: the branch's AppView ran on :8081 against a new `appview_venues` clone (Flyway 127), behind the dev tunnel.
  - Setup: I put the 4 importer venues again (same CIDs), since the new clone lacked them. Then I added two Public pool swims for alice, "Nearby pick swim" and "Your venues pick swim", with no venue.
  - Desktop (Compose), as alice:
    - Feed cards carry the venue line and steel swatch, with the oval glyph for the Oval.
    - The activity's story line and Venue card read "Northwest Aquatics · Pool · 1st your session".
    - The venue page shows:
      - the steel "Indoor venue" sign with its chips and counts;
      - Your sessions here, Sports here, and Regulars ("You: #1 on the board");
      - Names, About, Sessions here, and the map with the venue's ring.
    - Add activity has no Venue strip, as the spec says.
    - Not checked by hand: the strip in Edit. Background control reaches no owner menu on the desktop activity page, so Edit can't be opened there. The strip's Compose UI tests and screenshot references cover it.
  - iOS (iPhone 17 simulator at 40.7795,-111.9310), as alice:
    - Strip at rest: "None" with the activity's audience.
    - Open: Your venues ("Northwest Aquatics · Pool · 1 session"), then "Find pools near you" with Use my location, None, and Search venues.
    - The system asks for location only on that tap. Allow Once gave Near you "County Ice & Aquatic Center · Pool · Ice rink · 3.15 mi", not repeating Northwest.
    - Picking it read "County Ice & Aquatic Center · your pick", and the bar read "1 change · Venue". Saved with Map Public, the public record carries only `venue.site`.
    - On the second swim, I picked County Ice from Your venues and set Map to Followers. The bar read "2 changes · Venue, Who sees it". The public record then carries no venue, and the visit was indexed from the Followers `activityDetails`, which holds only the site's URI.
    - The feed card shows the County Ice line, with alice's "Map · Followers" lock. The story line and the Venue card read "2nd your session".
    - The County Ice page:
      - the sign with "Pool 50 m" and "Ice rink", 3 visits and 2 athletes;
      - Sports here: Swim 2 visits and Ice Hockey 1;
      - choosing Ice Hockey turns Regulars into "Regulars · Ice Hockey: bob, 1 visit".
    - Denied: after a reset, Don't Allow turned the row into "Location is off. Search by name below.", with no second ask.
    - Search: "oval" on a swim finds nothing, since the Oval admits no swim. "aqua" lists both pools, with the pick checked.
    - Indoor-track run: the open strip lists "Olympic Oval · Your track starts here" in Your venues, checked as the pick, and its nearby row reads "Find tracks near you".
  - iOS, as carol (follows no one):
    - The Followers-Map swim shows no venue line and no Venue card.
    - The Map Public swim shows the line and the card, with no session rank.
    - County Ice shows her 2 visits and Swim 1, leaving out alice's Followers visit.
    - `getActivity` as carol matched this: the venue only on the public pick. As bob (a follower) it came on all three.
  - Fix:
    - The AppView's call log (`.dev/venues-appview.log`) holds no query string and no coordinate, only paths.
    - The records hold only a site's URI: the public activity records, and the Followers details record.
  - Afterwards I dropped the `appview_venues` clone and restored the shared AppView as pid 62518, and the shared database stayed at V118.
  - The iOS location prompt's text is the app's one purpose string, "Your location is used to record the route of your activities." It doesn't mention finding venues.

  The shared AppView on :8081 is coordinated through the parent session: ask it before stopping or replacing that AppView, say how long, and tell it when :8081 is restored. Never run this branch's migrations against the shared Postgres database: run the branch's AppView against a clone (as `appview_crags` was) and drop the clone afterwards. Restore the shared AppView exactly as found, as the earlier changes' 8.4 notes describe.

## Workflow follow-up

- Athletes adding venues OSM lacks, with activation by distinct athletes.
- The "Counts once segment matching is on" line on the Crag strip too.
- Pool length detection for swims from the venue's pool length.
