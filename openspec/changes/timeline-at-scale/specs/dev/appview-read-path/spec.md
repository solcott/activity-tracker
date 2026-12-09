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

### Requirement: A timeline rewrite gives the rule's results for every viewer
A change to how the timeline finds import cards or checks privacy SHALL give the same entries, cards, card counts and cursors as the rule (`feed/timeline-order`, `feed/import-cards`, `feed/activity-visibility`) for every viewer: the athlete, a follower, a mutual, a pending follower, each side of a block, a muter, and a viewer of labelled activities. Tests SHALL check it against the rule, and the harness's saved bodies SHALL match between the old and new code on one seed.

#### Scenario: A batch split across pages
- **WHEN** a batch's backfilled activities would fall on pages 2 and 3 of a viewer's timeline
- **THEN** the rewrite shows that batch's card once, at its card position, and none of its activities on any page, as before

#### Scenario: Mutuals behind a one-way follow
- **WHEN** the viewer follows an athlete who doesn't follow them back, and that athlete posts a Mutuals activity
- **THEN** the rewrite leaves it off the viewer's timeline, as before
