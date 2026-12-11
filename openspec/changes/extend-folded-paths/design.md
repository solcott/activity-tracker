# Design

## Context

See proposal.md for the motivation.

`TrailPaths.folded` (`server/segment-importer/.../Paths.kt`) drops each agency trail path that another path stands for. `PathFolds.intoOsm`
and `PathFolds.covering` decide which path that is: an OSM path at 90% followed or at 60% by an agreeing name, or an earlier dataset's agency
path at 90%. `folded` already has every trail path's decoded lines (`lines`) and boxes (`boxes`), and works out each dropped path's root (the
path that is kept, through chains of folds). After folding, `PathMemberLists.onItsLine` keeps only the members whose line lies on the
path's own line. So once the kept path's line covers a stretch, the candidates on it are listed with no further change.

A path record has one `source`, `license` and optional `attribution` for its whole line (`lexicons/app/activitytracker/feed/path.json`),
and the AppView copies them into `paths` columns and serves them in `pathView` (`api/SegmentViews.kt`). The Trail page builds one
`SegmentCredit` from them (`PathPresenter.contentOf` → `PathContent.credit`), which `SegmentCreditTexts.lines` words for both UIs and iOS
draws with `CreditLines` in `PathPage.swift`.

## Goals / Non-Goals

**Goals:**
- Unfollowed stretches of folded agency paths become pieces of the kept path, with their data credited to their own source.
- Old records and old clients keep working: a record with no credits reads as before, and a client that ignores `credits` shows the
  path's own credit.

**Non-Goals:**
- Per-piece credit on the map. The credits are listed in the sheet. The map draws the line as one path.
- Trail attributes from the agency's data along the new pieces. Those still come from the kept path's own ways.
- Folding chains of OSM paths into each other. Only agency paths are ever folded, as today.

## Decisions

### Lexicon: a list of credits that name pieces by position

`feed.path` gains `credits`: an array of at most 64 `#credit` objects, each holding `pieces` (array of integers, at least one, each a
position in `lines` counted from 0), `source` (`feed.defs#segmentSource`), `license` and optional `attribution`, bounded as the record's own
fields are. `pathView` gains `credits`, an array of the same `app.activitytracker.feed.path#credit`, served in the record's order, since a
view's `lines` are the record's in the same order. `#credit` gets a `kotlin` override naming it `PathCredit`, as `#section` is
`PathSection`.

Alternatives considered:
- A `sources` array parallel to `lines`. It repeats the credit for every piece, needs a value for every piece even when all share the
  record's credit, and can't be added without making old records ambiguous.
- Credit objects in the view without `pieces`. Clients would lose which piece each credit is for, which a later map attribution would
  need. Serving the record's shape costs nothing.

### Importer: stretches no written path follows

In `folded`, once roots are known, the stretches of each dropped agency path are measured against the root's line. Per root, the dropped
paths go in id order, and each is measured against the root's own pieces plus the stretches taken so far (`PathStretches.extended`, a new
object). Each of the dropped path's pieces is resampled at 5 m. A point is followed when it lies within `SegmentGeometry.CORRIDOR_M` (30
m) of the root's line, or of any other path the file keeps (every OSM trail path and every agency path not dropped), through the
existing `PathBox` checks so only nearby paths cost anything. That is `PathOverlap`'s corridor, the same test the fold uses, without the
competition between paths, which doesn't matter for one line. Runs of points nobody follows form the stretches. Each is extended at each
end by the nearest point of the root's line when that point is within the corridor, so the piece meets the line it continues. Then
stretches under 50 m are dropped.

The kept path's `lines` gain the stretches' encoded polylines (`SegmentGeometry.encodePolyline` after `CandidateCutter.simplified`), and
`lengthMeters` gains their length. Over 64 pieces in all, the longest stretches are kept and the path's name is printed. A stretch whose
dropped path's `source`, `license` and `attribution` all equal the root's gets no credit. The others are grouped by that triple into one
`PathCredit` each, listing their positions. This runs before `PathMemberLists.withAbsorbed` and `onItsLine`, so the stretches' candidates
are listed. `features` are worked out after `pathsOf` (`withFeatures`) from the final lines, so they cover the stretches with no change.

Alternatives considered:
- Taking every unfollowed stretch, including those along other paths. Peacemaker's last 120 m along Hidden Meadows Foot Path would join
  Peacemaker Trail, and athletes' short segments there could then lie on both. Those stretches already have a path.
- Keeping the agency path's remainder as its own path. The user chose one path per trail.

### AppView: credits beside the line

V111 adds a nullable `credits TEXT` column to `paths`, holding the indexed credits as `AtJson`-encoded JSON. They're only served, never
queried, so a table of their own would add a join to every path view for nothing. `upsertPath` decodes the record's credits with the
generated model, keeps those whose pieces are all positions in `lines` and name no piece an earlier credit names, and stores the rest, or
NULL when none remain. A rewrite replaces them, and the path's delete removes the row. `pathViews` decodes the column into
`PathView.credits`. Changing the line already repaths the segments around it (`relined`), so the new pieces need nothing more.

### Clients: the other credits after the path's own

`PathContent` gains `otherCredits: ImmutableList<SegmentCredit>`, and `PathState.credits` lists the path's own credit then those, for both UIs. `contentOf` builds them from `path.credits` with the existing
`creditOf(source, license, attribution)`, dropping any equal to the path's own credit and any repeat. The Compose Trail page and
`PathPage.swift` draw each with the same credit lines as the path's own, in order, after it. Fixtures in `:app-fixtures` gain a path with
an agency credit, and the screenshot references are updated.

## Risks / Trade-offs

- [A stretch where the agency line is drawn badly, such as a GPS spike] → The 50 m minimum drops slivers. The datasets' quality report
  already flags spiky datasets (`segments/trail-data-quality`).
- [The kept path's length and elevation profile now include the agency stretches] → That is the trail as the land manager maps it. The
  OSM-only length was too short for those trails anyway.
- [Paths gain pieces and so are rewritten on the next `publish-paths`] → `publish-paths` already compares lines and rewrites changed paths.
  The AppView repaths the segments around a changed line, and the new indexing-lag log shows the backlog.
- [64 pieces may not hold every stretch of a long, fragmented trail] → The longest are kept and the path is named in the output, as for
  members.

## Migration Plan

Deploy the AppView first: V111 adds a nullable column, and records without `credits` index as before. Then run an import. `publish-paths`
rewrites the paths that gain stretches, and the AppView repaths their segments. To roll back, redeploy the previous importer and run
`publish-paths` again, which writes the paths without stretches. The column can stay.
