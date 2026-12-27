# Proposal

## Why

Athletes accomplish more than segment PRs: a fastest 5 km, a first summit, a hardest send. The app already stores what it needs to know these, but the activity page doesn't say so. Friends scrolling the feed see none of it, segment PRs included. This builds on `segments/personal-marks`, which settled what a PR is and how a mark looks.

## What Changes

- A run that beats the athlete's earlier times over a standard distance (400 m to a marathon) is a PR for it ("5 km PR in 21:40").
- A climb with a send harder than every earlier one says "New hardest send", on the page's summary and on the route.
- An activity that reaches a summit or pass for the athlete's first time says "First time" on its row in the Summits and passes card.
- The activity page's summary line names these beside segment PRs, which now read "2 segment PRs" so they can't be taken for distance PRs.
- A feed card shows one line under its figures with the activity's leading highlight, segment PRs included, and how many more there are. A met goal keeps its own line under it.
- Runs saved before best efforts existed (December 11, 2026) get theirs, so a PR is judged against the athlete's whole history.

Marks follow `segments/personal-marks`' rules: judged as of the activity, the same for everyone who may see what they are on, a first time never a record, and nothing that gives away a hidden activity.

**Left for later:** longest activity, most climbing and best 20 minute power, which need history the AppView doesn't keep.

**Left out:** becoming Mayor, which changes over time and stays on the segment's page; leaderboard places on the card, for the same reason; and streaks or generic badges, which reward using the app rather than the effort.

## Capabilities

### New Capabilities
- `feed/activity-highlights`: which accomplishments an activity carries, how each is judged, which one leads, and who sees them.

### Modified Capabilities
- `feed/feed-cards`: the highlight line on an activity card.
- `feed/activity-page-layout`: the summary line names the new highlights.
- `sites/summits`: a first visit is marked in the Summits and passes card.
- `climbing/route-ticks`: a new hardest send is marked in the Routes card.

## Impact

- **Order:** built after `no-map-activity-pictures` is merged. It redraws the same card, and its one-time rewrite of every activity also carries the missing best efforts. The two changes modify different requirements.
- **Lexicons:** an optional `highlights` list on `feed.defs#activityView`, and two optional flags on `#siteReach` and `#tickView`. No record changes and no new permission.
- **AppView:** a table of highlights, kept up as `goal_met_marks` is, one migration and a one-time fill.
- **Privacy:** best efforts, summit visits, ticks and segment efforts each have their own audience. A highlight goes only to viewers who may see the detail it is on. `privacy-model.md` is updated.
- **Client:** the feed card and activity page, on Compose and iOS.
