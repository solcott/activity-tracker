# Spec Delta

## ADDED Requirements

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
