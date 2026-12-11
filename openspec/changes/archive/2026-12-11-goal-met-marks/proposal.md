# Proposal

## Why

Athletes want followers to see when they hit a goal, but a goal often stays private: its target and progress are nobody else's business. A line on the activity that met it, such as "Weekly distance goal met", shares the moment without the numbers. This builds on `add-goals`.

## What Changes

- A goal gets a "Say when it's met" switch. It's off by default, and it's offered on the new goal form and on the goal's page, which say exactly what it shows.
- The AppView derives which activity met each such goal in each period: the first, in start order, whose running total reached the target, or for an event the activity that met it on its date. It serves that activity a mark naming only the goal's kind, measure and period. It never serves the target, the progress or the goal's URI. The mark is derived again when activities are imported or deleted.
- Whoever may see the activity sees the mark, whatever the goal's own visibility.
- The activity page's story names the mark ("Weekly distance goal met") with a flag icon, and the feed card shows it after its figures. Both are in ink, never in the kudos colour.
- When a week's goals are met, the Goals page says which activity shows the mark.

## Capabilities

### New Capabilities
- `goals/goal-met-marks`: which activity carries a met mark, what the mark says and never says, who sees it, and turning it off.

### Modified Capabilities
- `feed/activity-page-layout`: the panel's story names a met goal.
- `feed/feed-cards`: an activity card shows its met mark after its figures.
- `goals/goals-page`: the Say when it's met switch on the new goal form and the goal's page, and the met note on the Goals page.

## Impact

- **Lexicons:** `sayWhenMet` on `goal.goal`, and `goalsMet` on `feed.defs#activityView`.
- **AppView:** derives the marks alongside goal progress and serves them in activity views.
- **Client:** the logbook panel's story, the feed card, the goal form and the goal page, on Compose and iOS.
- **Sketches:** `.impeccable/mocks/decision/goals-c-states.html` ("Week met", and the switch on the new goal form) and the feed card in `goals-now.html`.
