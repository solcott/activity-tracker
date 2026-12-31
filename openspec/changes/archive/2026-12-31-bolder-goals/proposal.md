# Bolder goals

## Why

The Goals page is meant to make an athlete want to go out, but it reads like a report: what's left is a modest sentence, progress is a thin line and the days that counted are small ink rings. Meeting a goal barely changes the page.

## What Changes

- Each goal becomes a wide panel that fills with violet from the left as the total grows, with its figure in large type and notches where even pace stands.
- A met goal's panel turns solid violet with a check.
- A skipped or paused goal's panel is empty, with Undo on a skipped one.
- The Monday to Sunday strip leaves the Goals page. The sentence of what's left stays the headline, and the last 8 weeks stay under the panels.
- Longer goals and club goals use the same panel. Their charts move to the goal's own page, which already has them.
- A goal's own page opens on one taller panel.

Events and marks keep their rows, since neither is a share of a total. The feed's goal tiles, settled on Dec 30, 2026, don't change.

Already turned down, and not to come back: a grid of progress rings, and a ridgeline or a sky flag for a met goal. Amber stays reserved for kudos and podiums.

Out of scope: goal kinds, how progress is counted, pausing, the new goal form, the club goal's own page and who sees a goal.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `goals/goals-page`: how This week, the longer goals and a goal's page show progress and a met goal

## Impact

- **Compose:** a new `GoalPanel`, used by `GoalsUi` and `GoalDetailUi`. `GoalBar` stays for the feed, profile and club page, and `WeekStrip` for the club page.
- **iOS:** the same panel in `GoalsView` and `GoalDetailView`.
- **Shared rules:** `GoalsState` says what a panel shows, and drops the week strip's days and the page's pace charts.
- **Design:** a "Goal panel" section in DESIGN.md, and the goals direction locked on Dec 10, 2026, which had the ink week strip, is replaced.
- No lexicon, AppView, database or permission change.
