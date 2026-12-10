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

### Requirement: The load test covers what timelines read
The load-test harness SHALL seed import batches (athletes with backfilled activities in batches large enough to card), a viewer whose follows post rarely, and a profile of at least 100,000 athletes, and SHALL measure the timeline's first and eleventh pages for an average viewer, a heavy follower, that sparse viewer and a follower of importers, saving each response body.

#### Scenario: A follower of importers
- **WHEN** the harness runs on a seed where the viewer follows athletes who imported thousands of old activities
- **THEN** it records that viewer's timeline times and bodies, cards included

### Requirement: A timeline page's work doesn't grow with history
Reading a page of the unfiltered timeline SHALL NOT aggregate every backfilled activity of every followed athlete. Its import-card work SHALL be bounded by the batches whose card falls in the page's range or whose backfilled activities would appear on it, so a page costs about the same however much history the people a viewer follows have imported.

#### Scenario: A followed athlete imports ten years
- **WHEN** an athlete the viewer follows imports 5,000 old activities in several batches
- **THEN** the viewer's timeline pages that don't reach those batches take no longer than before the import

### Requirement: A timeline page reads the shown authors' rows, not the table
Reading a page of the timeline SHALL read activities and posts through the shown authors' own rows (each author's newest before the cursor), except where the load test shows walking every athlete's rows by position and discarding the others' is faster for that kind of viewer and page (a heavy follower; the first page of one following hundreds), and the two reads SHALL give the same rows. Lookups for a page's entries (repost and quote counts, later reposts) SHALL start from the page's own rows.

#### Scenario: A viewer who follows few athletes
- **WHEN** a viewer who follows 13 athletes reads page 11 of their timeline on a database of 100,000 athletes
- **THEN** the page reads about those 13 athletes' recent rows, not hundreds of thousands of other athletes' activities

#### Scenario: A heavy follower
- **WHEN** a viewer who follows 2,000 athletes reads their timeline
- **THEN** the page is no slower than before the rewrite

### Requirement: A timeline rewrite gives the rule's results for every viewer
A change to how the timeline finds import cards, reads activities, posts or reposts, or checks privacy SHALL give the same entries, cards, card counts and cursors as the rule (`feed/timeline-order`, `feed/import-cards`, `feed/activity-visibility`, `feed/posts`, `feed/reposts`, `feed/quote-posts`) for every kind of viewer, checked by tests and by matching the harness's saved bodies between the old and new code on one seed.

#### Scenario: Every kind of viewer
- **WHEN** the tests read the timeline as the athlete, a follower, a mutual, a pending follower, each side of a block, a muter and a viewer of labelled activities
- **THEN** each gets the same pages from the rewrite as from the rule

#### Scenario: A batch split across pages
- **WHEN** a batch's backfilled activities would fall on pages 2 and 3 of a viewer's timeline
- **THEN** the rewrite shows that batch's card once, at its card position, and none of its activities on any page, as before

#### Scenario: Mutuals behind a one-way follow
- **WHEN** the viewer follows an athlete who doesn't follow them back, and that athlete posts a Mutuals activity
- **THEN** the rewrite leaves it off the viewer's timeline, as before

### Requirement: Timeline pages are measured against a p95 target
The unfiltered timeline SHALL be measured on PostgreSQL with JIT off at 100,000 athletes for the average, heavy, sparse, importer-follower and follower-of-popular viewers, on their first and deeper pages, against a target of 300 ms p95 per page. A change made to meet the target SHALL land only if every measured response body is identical to the code before it and no measured viewer's p95 is slower, and its numbers SHALL be recorded in `docs/perf/appview-read-path.md` whether it lands or not.

#### Scenario: A fix that helps one viewer and hurts another
- **WHEN** a change makes the importer follower's pages faster and the heavy follower's slower
- **THEN** it doesn't land in that form, and the perf doc records both numbers

#### Scenario: A fix that changes a page
- **WHEN** a change's saved bodies differ from the previous code's on the same seed for any measured read
- **THEN** it doesn't land, whatever its timings

### Requirement: A timeline page never trusts a guessed floor
When the timeline reads a page above a floor estimated from each followed author's rows, the page SHALL be the newest rows the rule admits, exactly as reading without a floor gives: if fewer than a page of admitted rows lie above the floor while older admitted rows exist, the read SHALL lower the floor and read again rather than return a short page or skip rows.

#### Scenario: Authors whose newest rows the viewer may not see
- **WHEN** the viewer follows athletes whose newest activities are Only me or Mutuals behind a one-way follow, so a floor guessed from their newest rows lies above most of what the viewer may see
- **THEN** the page holds the same rows, in the same order, with the same cursor, as reading without a floor

#### Scenario: A page at the end of history
- **WHEN** fewer than a page of admitted rows exist below the cursor at all
- **THEN** the page holds all of them and no next cursor, as before

### Requirement: A set read once gives the per-row check's results
Where a timeline read takes the viewer's effective follows, blocks, mutes or the trusted labels as a set read once for the request, in place of checking them per row, it SHALL give the same entries, counts and cursors as the per-row check for every kind of viewer: the athlete, a follower, a mutual, a pending follower, each side of a block, a muter and a viewer of labelled activities and accounts. Tests SHALL compare the two forms.

#### Scenario: A blocked liker
- **WHEN** an activity on the viewer's timeline has a like from an athlete the viewer has blocked, and one from an athlete who has blocked the viewer
- **THEN** its like count leaves both out, as the per-row check does

#### Scenario: A follow approved mid-session
- **WHEN** an athlete who approves followers publishes an approval for the viewer between two page reads
- **THEN** the second page counts the follow, as the per-row check does, since each request reads the set again
