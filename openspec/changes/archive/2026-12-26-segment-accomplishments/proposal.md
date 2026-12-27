# Proposal

## Why

An activity's PRs are the faintest thing on its segment rows, and the word has lost its meaning: a first attempt counts as a PR, and a real PR loses its mark once the athlete beats it. Athletes should see at a glance what they accomplished on that day, and still see it a year later.

## What Changes

- A PR becomes an effort that beat every earlier effort of the athlete's on that segment, judged at the time of the activity. It stays after a later effort beats it.
- A first attempt reads "First time" instead of PR. A 2nd or 3rd best time at the time gets a quieter mark of its own.
- These marks are facts about the athlete: everyone who may see the effort sees the same mark, whatever they may see of the athlete's other efforts. This is a deliberate exception to serving derived facts only at their source's tier.
- A PR says how much time it gained ("12 s faster"), only to viewers who may see the effort it beat.
- Segment rows and ranked track rows put the marks under the name, with a PR as a solid badge with a trophy. A leaderboard place says it is one ("2nd overall").
- The Segments heading and the activity's story count what was accomplished, and the story names a top 3 place.
- The segment page marks the athlete's fastest effort "Best" in that solid badge, and a quieter PR on the others that were records when set.

Feed cards and accomplishments beyond segments are in `activity-highlights`.

## Capabilities

### New Capabilities
- `segments/personal-marks`: when an effort is a PR, first time, 2nd or 3rd best, who sees the mark and the time gained, and how marks follow the athlete's activities.

### Modified Capabilities
- `segments/segment-efforts`: what the activity's effort list serves and shows, how a leaderboard place reads, and the segment page's Best and PR.
- `segments/lap-tracks`: the marks on a ranked track's sessions and on the Tracks card.
- `feed/activity-page-layout`: the story's PR count, top 3 place and colours.
- `dev/shared-display-text`: what an effort row says is still chosen once, with the new marks.

## Impact

- **Lexicons:** two optional fields on `feed.defs#effortView`. `best` keeps its meaning, so older clients keep working.
- **AppView:** marks worked out when efforts are read, in `SegmentViews`. No new table or migration.
- **Client:** effort rows, the Tracks card, the logbook story and the segment page, on Compose and iOS, with their screenshots and snapshots.
- **Docs:** `privacy-model.md` records the exception, and `DESIGN.md` settles the PR's colour, where two rules disagree today.
