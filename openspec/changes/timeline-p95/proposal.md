# Proposal

## Why

After timeline-at-scale, every timeline page measured at 100,000 athletes is under 400 ms p50, but some viewers still miss the 300 ms p95 target: the importer follower (246 follows) at 380 to 407 ms past page 1, the heavy follower (2,007) at 363 to 369 ms, and a follower of a popular athlete at 402 ms on page 1. The last run's statement logs and plans (`build/lt-r-all`) show where that time goes, and each part has a bounded fix. Real traffic hasn't shown this matters yet; this change meets the target anyway, and lands only what measurement proves.

## What Changes

Four fixes to how the unfiltered timeline reads, each measured on its own and landed only if every saved response body is identical and no measured viewer is slower:

- **Per-author floor as a guess, checked by the page.** `TimelineWalk`'s floor (165 ms for 246 follows) reads each followed author's every row through a bitmap over the tiers and sorts them. It becomes a cheap guess from each author's newest rows in index order, and the page read checks it: fewer than a page above it lowers the floor and reads again, so the rows stay exactly the rule's.
- **Card window by author and post time.** `PageCards.cardsBefore`'s batch window (40 to 67 ms on every page for every viewer) scans the whole `activities_backfilled_batch_idx`, because its only condition, `posted_at`, is that index's third column. A partial index led by `(author_did, posted_at)`, with the named authors, makes it a range read per author.
- **The viewer's follow set read once per request.** Each statement that names the viewer's follows rebuilds the effective-follow set (approvals and blocks for each follow; about 20 ms for 2,000 follows), and a heavy viewer's page runs several. It's read once and passed to every statement that needs it, where measurement shows the plans hold.
- **Like and comment counts check each giver once.** A page of a popular athlete's activities counts about 4,900 likes with about ten index probes each (labels, account status, three block checks): 105 ms of likes and 68 ms of comments. Givers repeat across a page, so what depends only on the giver and the viewer (account status, labels, blocks and mutes with the viewer) is checked once per distinct giver. The giver's tier check against each activity stays per like.
- The load-test database is rebuilt at 100,000 athletes for the measurements and removed at the end. No harness change is needed: it already saves bodies and can force each read.

No response changes for any viewer. Stored per-activity like or comment counts are not part of this change: what a like counts for depends on the viewer, tiers and follows, so stored counts would need upkeep inside the privacy rules.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/appview-read-path`: the timeline's requirements gain the p95 target as a measured requirement, a floor that is checked rather than trusted, and the rule that a set read once for a request gives the same results as the per-row check it replaces.

## Impact

- `server/appview` API code: `api/TimelineWalk.kt`, `api/ImportCards.kt` (`PageCards`), `api/Views.kt` (the timeline), `api/InteractionCounts.kt` (the like and comment counts, shared with post views and club discussion threads, which change with them), the shared predicates in `api/TierAccess.kt`, `api/Blocks.kt` and `api/ActorDetails.kt` only where a set form is added beside the per-row one.
- A PostgreSQL-only migration in `db/vendor/postgresql` for the new partial index, and possibly one portable migration if the floor needs `uri` in an author index.
- Tests: `ImportCardsTest`, `RuleParityTest` and the timeline tests, plus tests for a floor guessed too high.
- `docs/perf/appview-read-path.md` records each fix's numbers, landed or not; `.agents/rules/appview.md`'s timeline note changes with the code.
- No lexicon, client or record change.
