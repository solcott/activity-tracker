# Proposal

## Why

Athletes accomplish more than segment PRs: a fastest 5 km, a first summit, a hardest send. The app already stores what it needs to know these, but the activity page doesn't say so. Friends scrolling the feed also see none of it, segment PRs included. This builds on `segment-accomplishments`, which settles what a PR is and how a mark looks.

## What Changes

- A run that sets the athlete's fastest time over a standard distance (400 m to a marathon) says so on its page ("Fastest 5 km"). Best efforts are already saved with each run and used only by goals.
- An activity that reaches a summit or pass for the athlete's first time says so in its Summits and passes card.
- A climb with the athlete's hardest send so far says so on its page.
- The activity page's story names these beside segment PRs.
- A feed card shows one line with the activity's best accomplishment, segment PRs included, and a count of any others. Its place beside the goals met line is settled in design.

Marks follow `segments/personal-marks`' rules: judged as of the activity, the same for everyone who may see what they are on, a first time never a record, and no figure that gives away a hidden activity.

**Left for later:** longest activity and most climbing, and best 20 minute power, which need history the AppView doesn't keep.

**Left out:** becoming Mayor, which changes over time and stays on the segment's page, and streaks or generic badges, which reward using the app rather than the effort.

## Capabilities

### New Capabilities
- `feed/activity-highlights`: which accomplishments an activity carries beyond its segments, which one leads, and who sees them.

### Modified Capabilities
- `feed/feed-cards`: the highlight line on an activity card.
- `feed/activity-page-layout`: the story and cards that name these accomplishments.
- `sites/summits`: a first visit is marked.
- `climbing/route-ticks`: a hardest send is marked.

## Impact

- **Depends on:** `segment-accomplishments`, shipped first.
- **Lexicons:** accomplishments on `feed.defs#activityView`.
- **AppView:** a feed page spans many athletes, so these can't be worked out from each one's history on every read. Design decides between a derived table, as `goal_met_marks` is, and bounded lookups.
- **Privacy:** best efforts, summit visits and ticks each have their own detail category. A mark must go only to viewers who may see the detail it is on, which can be narrower than the activity.
- **Client:** the activity page and feed card, on Compose and iOS.
