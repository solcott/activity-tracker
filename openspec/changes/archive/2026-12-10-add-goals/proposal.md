# Proposal

## Why

Athletes moving their training life here from a mainstream tracker expect to set goals and see how they're doing against them: a weekly distance, how often they train, a race they're building to. Today the app records and reviews training but gives no way to aim it. Goals also fit the product's promise: a goal is a record the athlete owns, private unless they widen it, and nothing about it should leak through the activities it counts.

This is the first of four goal changes. It holds what the others build on. The other three are:
- `goal-met-marks`: the details-free "Weekly distance goal met" line on activities;
- `goal-marks`: segment time, FTP and pace goals;
- `club-goals`: goals a club sets.

## What Changes

- **Goals as records the athlete owns.** Three kinds:
  - volume over a period: distance, moving time or elevation, per sport or across sports;
  - sessions: activities per period;
  - a target event: a dated race or trip with an optional distance and target time.

  A goal repeats every week, month or year, or covers one span. Each goal has a visibility like an activity's, defaulting to Only me, and is stored where that visibility says: the repo for Public, the athlete's tier space otherwise. The kind is an open value, so the later changes add theirs.
- **Progress counted by the AppView, per viewer.** The AppView indexes goals from the repo and every tier and serves each only to viewers its tier admits. Progress shown to anyone but the owner counts only the activities that viewer may see, as gear usage does.
- **Pause and skip.** An athlete can:
  - skip the current period of a repeating goal;
  - pause a goal, with an optional end date;
  - pause several goals at once, with an optional note only they see.

  Skipped and paused periods count as neither met nor missed, so runs of met periods carry on through them.
- **New screens**, in the direction chosen in this change's decision round (option C, sketches under `.impeccable/mocks/decision/goals-*.html`):
  - **The Goals page.** A This week card leads with what's left ("18 km and 1 run to go, 3 days left"), the week strip, the weekly goals' bars and the last 8 weeks. Then a card per kind for longer goals, each with its chart (cumulative against the pace line).
  - **A goal's page.** This period, then the history of periods (met, missed, skipped, paused) and the goal's figures. Then its settings: who sees it, pause or skip, change the goal, end it.
  - **A new goal form** with the save bar.
  - **The empty Goals page**, which offers each kind.
- **Entry points:** a row of goal tiles at the head of the athlete's own feed, and a Goals card on the profile listing the goals the viewer may see, with this week's sentence on the athlete's own.

## Capabilities

### New Capabilities
- `goals/goal-records`: the goal kinds, periods and targets, where a goal is stored for its visibility, ending and deleting, and how the AppView indexes and serves goals per viewer.
- `goals/goal-progress`: how activities count toward a goal, periods and their outcomes, runs of met periods, pace against the target, and what other viewers' progress may count.
- `goals/goal-pauses`: skipping a period, pausing one goal or several with an optional end date, and the private pause note.
- `goals/goals-page`: the Goals page, a goal's page, the new goal form, the empty state and the feed's goal tiles, on Compose and iOS.

### Modified Capabilities
- `profile/profile-page`: the profile adds a Goals card.

## Impact

- **Lexicons:** a new `app.activitytracker.goal` namespace: the goal record, the self-space pause note, and the goal views and queries. Plus their Kotlin mirror and `LexiconMirrorTest`.
- **AppView:**
  - indexing goals from repos and tier spaces, with a Flyway migration;
  - progress queries over the athlete's activities, per viewer;
  - the routes.
- **Client:**
  - a `:core-data-goals` domain module and outbox operations for goal writes;
  - a `feature/goals` api/presenter/ui trio and its fixtures;
  - the feed head and the profile card;
  - the matching SwiftUI screens and design pieces.
- **Tests:** presenter, UI and screenshot tests, iOS snapshots, and AppView tests for every visibility rule.
