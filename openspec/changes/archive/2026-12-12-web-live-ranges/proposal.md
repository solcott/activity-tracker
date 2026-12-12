# Proposal

## Why

The web's sky draws the same two mountain ranges on every page. The approved direction (`.impeccable/mocks/decision/sky.html`) meant the ranges to be the athlete's own: this week's training as the near range and last week's as the far one. That way the header says something at a glance, and the brand mark is earned rather than decorative.

## What Changes

- **Ranges from the athlete's weeks.** On the feed and the athlete's own profile:
  - the near range's seven peaks follow this week's days and the far range's follow last week's, each day as tall as its moving time;
  - the seven peaks span the content's width, lined up with the cards, and low default foothills carry the ranges to the window's edges;
  - days with nothing, and days still to come, are flat ground;
  - other pages, signed-out pages, other athletes' profiles and an athlete with no activities in either week keep the default ranges.
- **Phones too.** Under 600dp the week spans the window's width, with narrower, steeper peaks.
- **A peak says what it is.** Hovering or focusing a day's peak shows a small label over it ("Fri · 1 h 35 m"), with a dot on the summit. The arrow keys move along the days.
- **The week in words, for screen readers.** The ranges are described as "This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h". Nothing new shows on screen, because the feed's Your week card already shows the figures.
- **The ranges grow in.** Once, on a page's first load, both ranges rise from the ground over 600 ms, easing out, and never animate after. There's no motion when reduced motion is on.
- **Private figures stay private.** The ranges use only the signed-in athlete's own week (`athlete-week-summary`), and only on pages they see them on.

## Design round

Done (2026-12-12). Sketches are in `.impeccable/mocks/decision/web-live-ranges-details.html`; they're working material and aren't committed. Every pick is the recommended option:

1. **A:** the week over the content, with foothills beyond.
2. **A:** a day is as tall as its time.
3. **A:** a label over the peak.
4. **A:** the week in words for screen readers only.
5. **A:** days still to come are flat ground.
6. **A:** on phones, the week spans the width.
7. **A:** the ranges rise from the ground.

The direction is recorded in the shell's surface brief (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, "Live ranges round"). The tasks close with the Impeccable finish review and a motion review.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: the sky's ranges drawn from the athlete's weeks on the feed and own profile, the peak label, the screen reader description and the grow-in.

## Impact

- **UI:**
  - `RidgeRanges` and `SkyTopBar` (`WebChrome.kt`) draw an optional `SkyWeek` as the two ranges, with a hover and focus layer;
  - `AppTopBar` gains an optional `skyWeek`;
  - the feed's and own profile's UIs build it from the week.
- **Presenter:** the own profile's presenter reads `AthleteWeek`, as the feed's already does.
- **Depends on:** `web-shell` and `athlete-week-summary`, both archived. Web only, so it can run beside any app change.
