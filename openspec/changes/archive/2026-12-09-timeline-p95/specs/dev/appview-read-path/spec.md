## ADDED Requirements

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
