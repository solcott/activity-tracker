# Design

## Context

See proposal.md for why, and `specs/feed/activity-highlights` for the rules. What shapes the approach:

- `PersonalMarks`, a pure function, marks segment efforts on read, for one activity's page at a time. A feed page holds up to 50 activities by many athletes, and `Views.hydrate` builds them all.
- `goal_met_marks` is the precedent for a mark on a feed card: a table rederived per athlete by `rederiveGoalMarks`, called wherever activities, details, efforts or labels change, with `deferringGoalMarks` for bulk work and `lockBoardAuthors` for ordering.
- Each source row has its own tier, usually its detail category's: `activity_best_efforts`, `route_ticks`, `site_visits` and `segment_efforts`. Existing rules say who sees each (`rowsVisibleTo`, `ticksVisibleTo`, `visitsVisibleTo`, `SegmentPlace.usesVisibleTo`).
- Activities saved before 2026-12-11 have no `bestEfforts`; `goal-marks` left them out on purpose. Only the athlete's client can write them.
- `no-map-activity-pictures`, in progress in another session, rewrites the card's head, `ActivityCardContent`, both card UIs, their samples and references. It also has a temporary `EffortPictureUpgrade` that rewrites each activity once.

## Goals / Non-Goals

**Goals:**
- One judgement of each highlight, used by the feed card and the page.
- A feed page costs a fixed number of indexed reads, whatever its athletes' histories.
- No new way for a hidden activity to show.

**Non-Goals:**
- Notifying anyone, or listing an athlete's records on their profile.
- Changing how segment marks show on the page's Segments card.
- Changing `tickView.firstSend`, which stays judged per viewer.

## Decisions

### 1. A derived table, not lookups on read
`activity_highlights` holds one row per highlight: activity, athlete, kind, subject (the distance, the segment, the site, or the tick's index and whether it is a boulder), and for a distance its seconds. It is indexed by activity and by athlete.

*Alternative:* work them out in `hydrate`. Rejected: 50 activities with 30 segments each and hundreds of earlier efforts means reading hundreds of thousands of rows for a page. SQL that finds PRs with `NOT EXISTS` would be fast enough, but would be a second copy of the PR rules (e-bikes, best laps, plausibility, ties) that could disagree with the page.

### 2. Pure functions decide, and segments reuse `PersonalMarks`
Segment rows are `PersonalMarks`' PRs, so the card and page agree. Three small functions beside it judge distances, sends and visits from the athlete's rows in start order, then by URI for equal starts. The athlete is the viewer when judging, as `segments/personal-marks` has it.

Grades compare only within one system: the scales have no agreed conversion, and `GradeScale` gives none. Sends are judged in the system most of the athlete's earlier ones are in, so one climb abroad is neither called harder nor ends the marks at home. With as many in each, none is judged.

`markedPasses` reads the passes for both the page and the table: the athlete's own efforts, less those of taken-down activities, recordings and members of a combined activity. The page's own marks compared with those three before; now neither does.

### 3. Rederive only what changed
A change rederives the subjects its activity has or had: its segments, distances and sites. Sends are rederived whole per athlete, being few. This runs where the source rows are written (`rederivingHighlights`), behind the same athlete lock as `rederiveGoalMarks`. Changes are collected per record written, so each record rederives each of its subjects once; an import of a thousand rides reads only the efforts on each ride's own segments, a thousand times, and not the athlete's whole history. A change to a route's grade or duplicate rederives the athletes with a send of it.

*Alternative:* rederive the whole athlete, as goal marks do. Rejected: importing a thousand rides would read all their efforts a thousand times. It is what the one-time fill and a dropped space do.

### 4. Who sees a highlight is asked of its source, on read
The table stores no tier. The read joins each kind to its source under the source's own rule, so a changed category, block, hidden segment or closed site is right at once, and no second copy of a tier can go stale. That is one read per kind for the page. A distance's row is served only when the viewer may see a best effort with exactly the stored seconds.

### 5. What is served
`activityView.highlights` is a list in leading order, each with an open `kind` (`distancePr`, `hardestSend`, `segmentPr`, `firstVisit`) and only its own fields:

| Kind | Fields |
|---|---|
| `distancePr` | `distance`, `seconds` |
| `hardestSend` | `boulder` |
| `segmentPr` | `count`, and `name` when it is one |
| `firstVisit` | `name`, `siteKind` |

Segment PRs are one entry. `siteReach.firstVisit` and `tickView.hardestYet` mark the rows on the page. A client skips a kind it doesn't know. The activity page's story takes segment PRs from its loaded segments as today, and the rest from here.

### 6. The card line
The user chose B on 2026-12-26 from the sketches in `.impeccable/mocks/decision/highlights-options.html` and `highlights-surfaces.html`:

| | Form | For | Against |
|---|---|---|---|
| A | trophy and words | quietest | a PR looks the same as a goal met |
| **B** | the page's solid badge, then words | a PR is found at a glance and looks the same in both places | the heaviest line on the card |
| C | B, with a met goal counted into "more" | never two lines | hides the goal the athlete chose to say |

B goes under the figures and above goals met. Under the figures it has the same place whether the card opens with a map, photos or an effort picture, and it comes before the splits, depth or runs a card with a map shows there. A card with a single figure draws that figure larger; the line keeps its size. Records use the badge; a first visit doesn't, since it isn't a record.

"PR" replaces the proposal's first wording, "Fastest 5 km", because the mark stays after a faster run and "PR" already means that on segments. "New hardest send" is used for the same reason, not "Hardest send".

### 7. Words in shared code
`HighlightTexts` in `:app-common-api` returns the card's line (badge, words, how many more, spoken label) and the story's items. The card reads it through `ActivityCardContent`, the page through `LogbookTexts.story`. Compose and SwiftUI only draw. The badge is the existing `MarkBadge(solid)` and its iOS twin. A first visit's icon is the app's own peak glyph in ink (`SummitIcon` on both platforms), the one on a summit's sign and row, since SF Symbols has no single peak and the segments' icon is a mountain too.

### 8. Older runs get best efforts in the rewrite that is already planned
`EffortPictureUpgrade` already reads each activity's streams, respects narrower tiers and queues one rewrite. Adding best efforts for runs that have a distance stream and lack them costs a few lines there, and each record is rewritten once. The user approved this on 2026-12-26. It has to be in before that upgrade runs on real accounts: the upgrade skips an activity that already has its picture fields.

If that upgrade runs without them after all, this change ships the same step for best efforts alone, and deletes it once every account is done.

It has one side effect: a distance time goal may turn out to have been met by an older run in its span, and its mark then moves there. That is the goal's own rule working on complete data.

## Risks / Trade-offs

- [A highlight, or its absence, hints at hidden activities] → Accepted for segments already, with the same limit: no earlier time, grade, date or activity is served. `privacy-model.md` says so for the new kinds.
- [A row goes stale when a path forgets to rederive] → A test applies a random series of adds, edits, moves, combinations and deletes, and compares the table with a full derivation after each.
- [Distance PRs show before older runs are filled in] → The clients ship after the upgrade has run (Migration Plan).
- [An athlete's first months are full of first visits] → They come last in the order and carry no badge.
- [Both sessions edit the card] → This change starts after the other is merged.

## Migration Plan

1. Merge `no-map-activity-pictures`, with best efforts in its upgrade, and run the upgrade on every account.
2. Deploy the AppView: one Flyway migration, then a one-time worker fills the table per athlete, as `CLUB_STATS_BACKFILL` does.
3. Ship the clients.

Rollback: an older client ignores the new fields, and the table can be dropped.
