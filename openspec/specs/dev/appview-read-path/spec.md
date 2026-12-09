# dev/appview-read-path Specification

## Purpose
Keeps the AppView's heavy reads fast without changing what any viewer sees. Derived tables a read uses in place of the privacy rule stay exactly in step with what they're derived from, give the rule's results for every viewer, and can be rebuilt. A rewrite of a read's viewer check lands only once measured against the viewers it can hurt.

## Requirements

### Requirement: Boards read their efforts from one derived table
Segment leaderboards, their board list, Mayors boards, an activity's segment ranks and the Trail page's leaders SHALL read efforts from one table of the efforts a board could rank. Each row holds the effort's board type, time, date, its tier as the narrowest of its own and its activity's, and whether and until when it is withheld from everyone but its athlete. Efforts excluded for every viewer SHALL have no row.

#### Scenario: Hidden from leaderboards
- **WHEN** an athlete turns on hiding from leaderboards
- **THEN** none of their efforts has a row, and no board lists them, their own board included

#### Scenario: Withheld by a label
- **WHEN** an athlete's ride carries `!hide`
- **THEN** its efforts keep their rows, marked withheld, and only the athlete's own boards rank them

### Requirement: The table changes with what it derives from
Every write that changes an effort, its activity, the athlete's leaderboard setting, the track's exclusion, the account's status, a label on the account or activity, or the segment's line SHALL re-derive the affected rows in the same transaction. No read SHALL see a board that differs from the rule after the write commits.

#### Scenario: A ride made Only me
- **WHEN** an athlete changes a ride from Public to Only me
- **THEN** the next board read by anyone else no longer ranks its efforts

#### Scenario: An account taken down
- **WHEN** a trusted labeler labels an account `!takedown`
- **THEN** the next board read by anyone but that athlete no longer lists them

### Requirement: A label's expiry needs no write
A row withheld only by labels that expire SHALL record the latest of those expiries, and reads SHALL rank it again from that moment, as the rule does, without waiting for a write or a sweep.

#### Scenario: A hide that expires
- **WHEN** a `!hide` label on a ride expires at noon
- **THEN** a board read at 12:00:01 ranks the ride's efforts for every viewer it is visible to

### Requirement: The table can be rebuilt
The AppView SHALL rebuild the whole table from the efforts and their sources on demand from the admin site, and at startup when the set of trusted labelers differs from the one it was last built with. A rebuild SHALL give the same rows as keeping it up to date write by write.

#### Scenario: A new trusted labeler
- **WHEN** the AppView starts with a labeler added to its trusted set
- **THEN** it rebuilds the table before the worker indexes anything, so that labeler's labels apply to boards

#### Scenario: Incremental equals rebuilt
- **WHEN** a sequence of effort, activity, setting, label and account writes is applied
- **THEN** the table holds exactly the rows a rebuild from the same sources gives

### Requirement: A derived read gives the rule's results for every viewer
Every board read from the table SHALL give the same entries, ranks, counts, dates and paging as the efforts privacy rule (`segments/segment-efforts`, `segments/segment-leaderboards`, `segments/segment-mayors`) for every viewer: signed out, the athlete, a follower, a mutual, a stranger, a pending follower and each side of a block. Tests SHALL check this against the rule itself.

#### Scenario: A followers-only map
- **WHEN** an athlete's fastest effort is on a Public run with a Followers Map category, and a slower one on a fully Public run
- **THEN** the table-backed board shows followers the fastest and everyone else the slower one, as the rule does

#### Scenario: A pending follower
- **WHEN** a viewer has asked to follow an athlete whose follows need approval, and hasn't been approved
- **THEN** the board shows them none of the athlete's Followers efforts

### Requirement: A viewer-check rewrite is measured before it lands
A change to how a read checks the viewer's follows and blocks (per row, or as sets read once) SHALL land only after the load-test harness, run on PostgreSQL, shows the read no slower for the heavy follower and the same response bodies for every measured viewer. The measurement SHALL be recorded in `docs/perf/appview-read-path.md`.

#### Scenario: Author pages by sets
- **WHEN** `getAuthorActivities` is switched to reading the viewer's graph as sets
- **THEN** it ships only if the harness shows the heavy follower no slower, and the perf doc records the numbers whichever way it goes
