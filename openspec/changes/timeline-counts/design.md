## Context

See proposal.md for why. The counts are `likeCounts` and `commentCounts` in `api/InteractionCounts.kt`, shared by activity views
(`Views.hydrate`, which maps a combined activity's members to it through `countedAs`), post counts (`PostCounts`) and club thread counts
(`ClubDiscussionViews`).

- **Likes** (`likesShownTo`, `api/Subject.kt`): a like counts while its giver may see the subject at its current tier
  (`Subject.visibleTo(giver)`: the tier against the giver's effective follows, blocks with the athlete, labels and status of the
  subject), the giver's account is shown to the viewer (`accountShownTo`: no block with the viewer, served and unhidden unless it's the
  viewer's own), and, for a thread, the like is from the thread's space. Mutes don't apply to likes. The statement returns every distinct
  (subject, giver) pair and Kotlin counts them per counted-as subject, so a giver who liked both a combined activity and its member
  counts once.
- **Comments** (`commentsVisibleTo`, `api/CommentQueries.kt`) add the comment's audience and its root's, judged for the viewer against
  the athlete (`commentAudienceAdmits`), the comment's own labels and the viewer's mutes (`recordListedTo`), and the athlete's hides
  (`hiddenByAthlete`). They're counted in SQL already, grouped by subject.
- timeline-p95 D5 split the account half of the rule from the record half and checked each distinct giver once: the pair read stayed
  about 80 ms for the follower of popular, and the extra statement cost other viewers more than it saved.
- The load-test container was removed with timeline-p95, so measuring starts with a reseed (about 45 minutes).

## Goals / Non-Goals

**Goals:**
- Find out from the plans whether the likes statement's time is in the per-like checks or in returning the pairs, before choosing a fix.
- Make the counts' cost independent of likes and comments per subject, if the cheap step doesn't get the follower of popular under 300 ms.

**Non-Goals:**
- Approximate or capped counts: every count stays exact.
- `commentLikeCounts` (likes on comments in `getComments`): not on the timeline path.
- The average viewer's page 11 tail.

## Decisions

### D1. Measure first, with stable p95s
Reseed the 100,000-athlete profile and run the timeline reads with `LOADTEST_RUNS=100`, so p95 is the 95th of 100 calls rather than the
29th of 30, which moved by 100 ms between runs. Read the likes and comments statements' plans for the follower of popular and the average
viewer: rows read per like, time in the joined checks, rows returned. The baseline is this branch's tip.
*Alternative:* go straight to the derived table. Rejected: it's a large privacy-sensitive change, and D2 may be enough.

### D2. Count distinct givers in the statement
Replace the pair read with `COUNT(DISTINCT giver)` grouped by the counted-as subject: the counted-as mapping goes into the statement as a
`CASE` over the page's subject URIs (at most a page of activities and their members), so a giver of a combined activity and its member
still counts once. Comments are already grouped; for them D2 is only the same mapping, if their plan shows it matters.
*Alternative:* keep counting in Kotlin and fetch fewer columns. Rejected: the rows are the cost, not their width.

### D3. A derived count only if the checks dominate
If D2 leaves the follower of popular over 300 ms and the plans show the per-like checks as the cost, keep a table of per-subject counts
of likes whose admission doesn't depend on the viewer: the giver may see the subject at its tier, the giver's account is served and
unhidden. A page serves that count less the likes on its subjects by givers in a block with the viewer (the viewer's blocks are few, so
that read is small), plus the viewer's own like when the viewer's account is withheld from others, since the viewer is always shown to
themself. Comments, if they need it too, are counted per subject and audience tier, since the audience is judged per viewer: a page sums
the tiers the viewer is admitted to for the athlete and subtracts blocked, muted and labelled commenters and hidden comments the same way.

Every writer of what a count derives from updates it in its own transaction, holding the athletes' `actors` rows first as
`refreshBoardEfforts` does: likes and comments, follows and approvals between giver and athlete, blocks between them, the subject's tier
and labels, giver labels and account status. The list lives beside the table, and a test compares every writer's result with a rebuild,
as `BoardEffortsTest` does. The worker rebuilds the table when the trusted labelers change; the admin Health page checks drift and
rebuilds it.
*Alternatives:* caching counts per viewer (too many entries, and a block must take effect at once); counting in the client from
`getLikes` (more requests, the same rows read).

### D4. One switch per step for the load test
Each step's new form sits behind a switch the load harness sets (`LOADTEST_*`), like timeline-p95's, so columns compare under the same
load, and a step that fails the gate is reverted with its switch.

## Risks / Trade-offs

- [The derived table misses a writer and serves a wrong count] → the parity test over the viewer matrix, a test per writer against a
  rebuild, and the Health page's drift check and rebuild.
- [A block or label must change a count at once] → the block side is read live (D3); labels and status are writers of the table.
- [D2's `CASE` over many URIs plans badly] → it's bounded by a page and its members; the plan is read before it lands.
- [Measurements shift with machine load] → 100 runs per read, and before/after columns run back to back.

## Migration Plan

D2 changes only a query. D3, if it's needed, adds a table and a PostgreSQL-portable migration, filled by a one-off rebuild the worker
runs at startup when the table is empty, so deploying needs no operator step. Rolling back drops the reads, then the table.
