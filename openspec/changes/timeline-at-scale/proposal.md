# Proposal

## Why

At the load test's 10,000 athletes the timeline is fine: p50 128 ms for an average viewer and 157 ms for one following 2,000, with the slowest statement about 35 ms (`docs/perf/appview-read-path.md`). Two things in it still grow with data rather than with the page, and the load test can't see either:

- **Import cards aggregate everything, every page.** `cardBatches` groups every backfilled activity of every followed athlete, through the full privacy chain, on each timeline request, page 11 as much as page 1. Then `notCollapsedInto` adds one `OR` term per carded batch to the page query. Its cost grows with how much history the people you follow have imported, and the seeder creates no import batches, so it has never been measured.
- **Privacy is checked per row with correlated `EXISTS` chains**: follow, follow-back, blocks, labels, account status, member and recording checks. The timeline already restricts authors to the viewer's follow set, so part of that chain re-proves what the query knows. Reading these checks as sets (fix 2A) made author pages slower, so a rewrite has to be measured per query, as `dev/appview-read-path` requires.

The plan is to measure first at a size where these show up, then fix only what the numbers show, keeping the timeline's results identical for every viewer.

## What Changes

- **The load test models imports and larger graphs.** The seeder adds import batches (a share of athletes with hundreds to thousands of backfilled activities), a viewer who follows mostly quiet athletes (so the page walks far back), and a 100,000-athlete profile. The timeline is measured for average, heavy, sparse and importer-following viewers on pages 1 and 11, with response bodies saved.
- **Import cards are found per page.** If the measurement shows `cardBatches` growing with history, the timeline finds only the batches that matter to the page being read: those whose card falls in the page's range, and those with backfilled rows on it. Each of those is counted exactly as today. The page refills if collapsing removes rows. Results stay identical.
- **The timeline's privacy check drops what the query already knows**, if measured faster for every viewer: authors are the viewer or their effective follows, so the follower test is true by construction and only the follow-back (for Mutuals), block and label checks remain per row.
- **Fan-out-on-write (a stored home timeline per viewer) is out of scope.** The design records the numbers that would justify it.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/appview-read-path`: adds requirements that the timeline's work per page doesn't grow with followed athletes' history, that timeline rewrites give the rule's results for every viewer, and that the load test covers imports and sparse follow graphs.

## Impact

- `server/appview/src/loadTest` (seeder SQL, subjects, harness reads), `api/Views.kt` (`timeline`, `cardedTimeline`), `api/ImportCards.kt`, possibly `api/TierAccess.kt` (a timeline-scoped admits), tests beside `RuleParityTest`, and `docs/perf/appview-read-path.md`.
- No lexicon, client, API or behavior change: same pages, cards, counts and cursors.
