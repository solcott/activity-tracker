# Design

## Context

`WebChrome.kt` (`:ui-designsystem`, `ui/adaptive`) draws a page's heading in the sky (`SkyTopBar`/`SkyContent`) over `RidgeRanges`:
- two fixed point runs (`FarRange`, `NearRange`) across `RANGE_SPAN`dp;
- repeated and centred, so a narrow window shows fewer peaks at the same slopes;
- 120dp tall, or 72dp when compact.

`AppTopBar` routes to `SkyTopBar` when `LocalWebChrome` is set. `athlete-week-summary` gives the session a `WeekSummary` (seven `WeekDay`s for this week and last, with today). The feed's presenter already takes `AthleteWeek`. `:ui-designsystem` doesn't depend on `:core-model`.

## Goals / Non-Goals

**Goals:** the week as the ranges on the feed and own profile, a hover and focus label, a description for screen readers, and a one-time grow-in.

**Non-Goals:**
- the apps, which have no sky;
- other pages' ranges;
- clubs' or other athletes' weeks;
- any change to the week's counting.

## Decisions

### A UI-only `SkyWeek` handed to `AppTopBar`
`:ui-designsystem` gains `SkyWeek(thisWeek, lastWeek, description)`. Each week holds seven `SkyDay(label, minutes, text, toCome)`, where `text` is the label's "Fri · 1 h 35 m". `AppTopBar` gains `skyWeek: SkyWeek? = null`, used only under `WebChrome`.

The feed's and own profile's UIs build it from `WeekSummary` with a shared `skyWeekOf(summary)` in `:app-common-ui`, using the app's duration texts. The builder returns null when both weeks are empty, which keeps the default ranges.
- *Alternative considered:* `:ui-designsystem` reading `WeekSummary`. Rejected: it would add a module edge from the design system to the model.

### Peaks from days
`RidgeRanges` gains an overload taking `SkyWeek`:
- **Peak positions:** inside the content width (`WebChromeMaxWidth` less the margins, centred), day `i` peaks at `(i + 0.5) / 7` of that width, with a valley between neighbours.
- **Heights:** `minutes / max(60, busiest day of either week)`, scaled to the range's 82% (near) and 78% (far) of the height. Zero and days to come are ground.
- **Foothills:** outside the content width, a fixed low run sits at most 30% high, from the default ranges' points scaled down, so the ranges reach the window's edges.
- **Phones:** under 600dp the seven days span the window's width and there are no foothills.

The existing `drawRange` eases every peak and valley, so the look matches the default ranges.

### Hover, focus and the label
A `pointerInput`/`hoverable` layer maps x to the nearest day. The ranges are one `focusable()` stop, and the left and right arrow keys move a `selectedDay`. The label is a white pill in the sky's ink (`colors.skyInk`) over the peak, 8dp above a 4dp dot on the summit, clamped inside the content width. Days to come select nothing. Pointer exit and blur clear it.

### Semantics
The ranges node gets `contentDescription = skyWeek.description` ("This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h"), built in `skyWeekOf` from the weeks' totals and the shared plurals. Default ranges keep `invisibleToUser`, as today.

### The grow-in
One `Animatable(0f → 1f)`, 600 ms with `FastOutSlowInEasing`, multiplies every peak's height. It's keyed so it runs once per page visit: remembered in the page's saveable state and started on first composition with a week. When the week changes afterwards, each day animates from its old height to its new one, with no rise from zero. Under `LocalReducedMotion` (or the platform's reduce-motion flag on the web) the value starts at 1.

### The own profile
`ProfilePresenter` takes `AthleteWeek` and exposes the week only when the profile is the signed-in athlete's own. The UI passes `skyWeek` only then, so another athlete's profile never sees the viewer's week. This is checked in a presenter test.

## Risks / Trade-offs

- **[Recomposition cost]** Hover moves recompose only the label layer: the ranges' paths are cached per size and week (`drawWithCache`).
- **[A very uneven week]** One long day dwarfs the rest. That's accepted: it's the athlete's own week, and the label says the figures.
- **[Screenshot churn]** The web feed and profile references change. The default ranges elsewhere don't.

## Migration Plan

UI only. It ships with the next web build.
