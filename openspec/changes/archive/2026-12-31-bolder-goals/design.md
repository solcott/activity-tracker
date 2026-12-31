# Design

## Context

The Goals page draws a sentence, the ink week strip, an 8dp bar per weekly goal, the last 8 weeks, then a pace chart per longer goal. Its shared pieces are `GoalBar`, `WeekStrip`, `PeriodBars` and `PaceChart`, each with a SwiftUI twin.

On Dec 30, 2026 the user chose C, the filling panel, over a big number (A) and a week that climbs to its target line (B). Sketches: `.impeccable/mocks/decision/goals-options.html`, and the refined panel in `goals-panel.html`.

## Goals / Non-Goals

**Goals:**
- Progress reads at arm's length, and meeting a goal visibly changes the page.
- One panel for distance, time, climbing and session goals, weekly or longer, the athlete's or a club's.

**Non-Goals:**
- New figures from the server.
- Changes to the feed's tiles, the profile's goal rows, a club page's goal bars or a club goal's own page.

## Decisions

### D1. The panel
Name at the top, figure at the foot (44sp, bold, tabular), what's left at the foot's trailing end, 16dp inside, at least 132dp tall. Panels in a group stand 4dp apart. On a phone they run edge to edge with square corners. From 600dp they keep the column's width with 12dp corners. A goal's own page has one at 220dp.

The trailing words are what's left for a weekly goal ("18 km to go") and pace for a longer or club goal ("3 days ahead"), as each says today. The figure shrinks to fit one line. At large text the trailing words go under it.

### D2. Colours

| Piece | Light | Dark |
|---|---|---|
| Panel | tile `#EEEEEE` | `#201F23` |
| Fill | `#D9CFFA` | `#453A78` |
| Line along the fill's foot, 6dp | `#5B3FC4` | `#CABEFF` |
| Words, notches | ink | ink |
| Met panel, words | `#5B3FC4`, white | the same |

Ink on the fill is 11.6:1 in light and 7.6:1 in dark, and white on the met violet 7.1:1. The fill alone is only 1.3:1 against the panel in light, so the line at its foot carries the edge, clear of the words. An edge down the fill's side was turned down because a figure often crosses it.

This is the chart's violet, already the progress bar's, so it stays inside the Violet Is For Doing Rule as data. DESIGN.md names the solid met panel as part of that. The two fills become named colours.

### D3. Even pace is two notches
3dp by 12dp ink marks at the top and foot, so the pace never crosses the words. The foot's notch stands on the violet line with a 2dp gap in the panel's colour. None once met, set aside or outside the period.

### D4. The week strip goes
The panel and sentence say what the strip said, apart from which days counted. The strip stays on the club page, unchanged. `countedDays` stays in the lexicon for its other readers. *Alternative:* keep the strip above the panels. Rejected: it brings back the small ink rings the change set out to lose.

### D5. Charts move to the goal's page
A panel per longer goal replaces its pace chart here, so the Goals page no longer loads each goal's running total. The goal's page keeps the chart under the panel.

### D6. Events and marks keep their rows
An event is a day to reach and a mark's best is not a share of its target, so a fill would mislead. They keep their rows, and the panels above them carry the weight.

### D7. What sits in and under a panel
The panel is one button. Undo is a separate control in its top trailing corner, at least 48dp to touch. A longer goal has who sees it there. The line naming the activity that met a goal stays under its panel as its own button, and a club goal's "You gave 214 km" stays under its panel. A club goal's avatar, name and club line are inside the top of its panel, where the name of any other goal is.

## Risks / Trade-offs

- [Several panels make a long page] → 132dp each is shorter than today's chart rows, though taller than today's weekly rows.
- [Solid violet looks like a button] → the check, the total and full width say otherwise. Checked in the first look.
- [Athletes who liked seeing their days] → the calendar and You tab still show them.

## Open Questions

None.
