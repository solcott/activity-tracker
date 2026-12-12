# Tasks

## 1. Before starting

- [x] 1.1 Read the shell brief's "Live ranges round" (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`) and the sketch `.impeccable/mocks/decision/web-live-ranges-details.html`. Merge `main` into the branch. Verify `WeekSummary` and `AthleteWeek` are there and the feed's presenter takes it.

## 2. The ranges

- [x] 2.1 Add `SkyWeek` and `SkyDay` to `ui/adaptive`, and `skyWeekOf(summary)` in `:app-common-ui` (labels, "Fri · 1 h 35 m", the description from the totals, null for two empty weeks). Verify unit tests for the Friday's-ride week, two empty weeks, and the description's plurals, plus `composeStabilityCheck`.
- [x] 2.2 Draw a `SkyWeek` in `RidgeRanges`: days across the content width with foothills from 600dp, across the window below it, heights against `max(60 min, busiest day)`, and days to come as ground, cached with `drawWithCache`. Verify a geometry unit test for the peaks' positions and heights (including the short week), and a web screenshot at 1440dp and 390dp.
- [x] 2.3 Add the hover and focus layer and the label: one focus stop, arrow keys, no label on days to come, cleared on exit or blur. Add the ranges' description in semantics. Verify UI tests for pointing at Friday, the keyboard scenario, a day to come, and the screen reader description, and that the default ranges stay decorative.
- [x] 2.4 Add the grow-in: 600 ms, once per page visit, easing between heights when the week changes, none under reduced motion. Verify a test with the main clock (the heights at 0 ms, 300 ms and 600 ms, and no second rise after a week change) and the reduced-motion case.

## 3. Pages

- [x] 3.1 Pass `skyWeek` from the feed's UI (`FeedState`'s week). Give `ProfilePresenter` `AthleteWeek`, exposing the week only on the signed-in athlete's own profile, and pass it from the profile's UI. Verify presenter tests for own profile, another athlete's profile (no week), signed out, and no activities.
- [x] 3.2 On the web (`:webApp:wasmJsBrowserDevelopmentRun`, `scripts/dev.sh --seed alice`), check the feed and alice's profile at 1440dp, 900dp and 390dp, the label with mouse and keyboard, and the grow-in with reduced motion off and on. Record the result here.
  - Result (2026-12-12, signed in as alice.test on the local stack; headless Chromium via Playwright, since the Browser pane needed approval on the computer): the feed and alice's own profile draw her week at 1440dp (the week across the 1040dp content with foothills to the edges), 900dp (foothills in the margins) and 390dp (the week across the window, no foothills); the two ranges' web screenshots at 1440 and 390 were looked at for 2.2 and left out of the repo. Pointing at Friday shows "Fri · 1 h 38 m" beside its summit (too near the top for the pill above), today shows "Sat · 0 m" on the ground, Sunday (to come) shows nothing, and leaving clears it. The ranges are the tenth Tab stop: focus shows today, Left moves to Fri and Thu ("Thu · 25 m"), Right stops at today, and Tab away clears it. With motion the ranges sit flat while the week loads, then rise (a mid-rise frame caught); with reduced motion they go from flat to full at once. Bob's profile and the Following page keep the default ranges.

## 4. Finish

- [x] 4.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's round and the sketch, and the motion review (`impeccable-motion-reviewer`) on a capture of the grow-in and the label. Apply their material fixes and record both verdicts in the brief. Verify the brief has the round's Finish and Motion review.
- [x] 4.2 Update DESIGN.md's "Web shell" (the ranges from the week, the label, the grow-in) and the sidecar. Move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows them.
- [x] 4.3 Run `./gradlew check`. Verify it passes.
