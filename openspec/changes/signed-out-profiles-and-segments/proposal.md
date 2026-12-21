# Proposal

## Why

`feed/signed-out-pages` lets a visitor who isn't signed in open a shared Public activity or post on the web. Every other shared link still drops them on the front page's "someone shared…" notice. That includes an athlete's profile, a segment and a trail, which are what people most often send when they say "look at my training", "try this climb" or "this trail's open". `shareable-link-previews` gives those links a rich preview, so a visitor who taps a good card and lands on a sign-in notice would be let down. The guidelines ask that what's public reads without an account.

## What Changes

- **A profile opens signed out on the web** (`/profile/{actor}`). It shows:
  - the athlete's heading (avatar, name, handle, bio) and their follower and following counts;
  - their Public totals: this year's distance, time and count, and records, all from Public activities only;
  - their Public activities and Public posts, paged, as the signed-out activity and post pages draw them.

  Everything the profile shows only to followers or to the athlete waits for sign-in: other tabs (goals, gear, the calendar) and the follow lists. An athlete who opted out (`profile/signed-out-visibility`), isn't served or is taken down gets the shared-link notice, as an activity does today.
- **A segment opens signed out on the web** (`/segment/{did}/{rkey}`). It shows:
  - its heading, sign, map, elevation profile and figure row;
  - its trails, its official status and conditions, and what's along the way;
  - its boards ranked from Public efforts only, less athletes who opted out or keep off leaderboards. That's the same rule as `segments/segment-leaderboards`' "Viewers see only the efforts they may see" applied to a viewer with no follows. It shows no Mayor.

  Nothing about the viewer's own efforts or goals appears.
- **A trail opens signed out on the web** (`/trail/{did}/{rkey}`). It shows the Trail page: its path, segments by group with each board's leader from Public efforts, conditions, official status, photo, steward, and what's along the way.
- **The same sign-in card and asking pattern.** Each page has one card naming what signing in adds: follow, see your own efforts and place, report conditions. Any action asks to sign in and names why, as on the activity page.
- **Reads only.** These pages read the AppView without service auth and write nothing, as the existing signed-out pages do. Each query used signed out answers as for a stranger with no follows, and the privacy catalogue lists what each gives.
- **Share and previews follow.** Profiles, segments and trails get Share (`ui/share-link`), and trails get a link preview (`feed/link-previews`) beside profiles and segments.

Out of scope:
- signed-out pages for sites, clubs, leaderboards opened full screen, and any page deeper than these three;
- the iOS and Android apps, which still need a signed-in account;
- search indexing.

## Design round

Yes. The signed-out heading and sign-in card for each of the three pages, and how a segment's boards read with no "your place". Run the Impeccable round when design and specs are written.

## Decisions

- **The signed-out profile shows Public totals** (this year's distance, time and count, and records). They are worked out from the athlete's Public activities alone, never from the mixed-tier stats a signed-in viewer sees, so they can read lower than those.
- **A signed-out segment shows no Mayor.** A Mayor worked out from Public efforts alone could name someone other than the signed-in Mayor, so the signed-out boards row leaves the Mayor out.

## Capabilities

### New Capabilities
- `profile/signed-out-profile`: what a signed-out profile page shows and when it falls back.
- `segments/signed-out-segment-pages`: what signed-out segment and trail pages show, including boards from Public efforts only.

### Modified Capabilities
- `feed/signed-out-pages`: the fallback and sign-in card cover the new pages; the list of pages that open signed out grows.
- `feed/link-previews`: trails get a preview (if `shareable-link-previews` is archived first; otherwise that change takes it).
- `ui/share-link`: Share on profiles, segments and trails.

## Impact

- **AppView:**
  - check that `getProfile`, the author feed queries, `getSegment`, the board queries and the trail query each answer signed out by the stranger rule;
  - add any that don't;
  - add privacy catalogue entries;
  - add tests for opt-outs, takedowns and keep-off-leaderboards.
- **Web client:** signed-out presenters or modes for the profile, segment and trail pages, reading without a session as `SharedActivityPresenter` does, and `:app-links` routing those paths to them while signed out.
- **Depends on** `shareable-link-previews` for Share and previews, and can land before or after it.
