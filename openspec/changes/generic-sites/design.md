# Design

## Context

See proposal.md for why. Today a site is a `feed.diveSite` record (name, centre, radius 25-500 m, source, licence, attribution, derivedFrom). The AppView indexes it into `dive_sites`, `dive_site_cells`, `dive_site_creations` and `dive_site_visits` (V51). `dive_site_visits` also carries the dive-only conditions: temperature, visibility, depth and the Dive category's tier.

Other records and views point at a site by its `feed.diveSite` URI:
- `feed.segmentNameProposal.segment`
- `club.thread`'s `#diveSite` embed
- `subject_handoffs.old_uri` and `successor_uri`
- app links (`/dive-site/...`)
- the activity view's `diveSite` brief view

On the clients, `feature/divesite` (api, presenter, ui), `core/data-divesites`, `:app-fixtures` and the iOS `DiveSitePage`, `DiveSiteBrowseView`, `CreateDiveSiteView` and `DiveSiteRegularsView` all name dive sites. About 220 files mention them.

The user chose:
- one record, `feed.site`, for every kind, dives included
- the shared site page and browse in this change
- the specs moved from `dive-sites/` to `sites/`

**Coordination.** The `fix-imported-segment-paths` change (session "Peacemaker Trail segment routing", worktree branch `claude/peacemaker-trail-segments-c928f6`) has uncommitted edits to files this change also touches:
- the importer's `Main.kt`
- the AppView's `db/Tables.kt`, `index/JetstreamConsumer.kt`, `Application.kt` and `ops/WorkerNames.kt`
- a new migration `V109__path_members.sql`

It doesn't touch `ExtractSites`, `PublishSites`, `Handoff`, `OsmData` or any dive-site index or view.

## Goals / Non-Goals

**Goals**
- One record type and one AppView engine (records, cells, creations, visits, names, regulars, handoffs) shared by every kind.
- Move existing dive sites to `feed.site` without losing names, visits, regulars, proposals, embeds or links.
- Keep apps that are already released working until a later change retires the old queries.

**Non-Goals**
- Adding any kind but `dive`. `kind` is an open enum whose only known value here is `dive`, and the AppView drops sites of kinds it doesn't know.
- Per-kind details objects. No kind needs one yet. The first kind that does (`peaks-and-passes`) adds an optional `details` open union.
- Changing what a dive site does: creation, conditions, regulars and names behave as today for `dive`.

## Decisions

### 1. `feed.site` with `kind`, and a broad schema radius

`feed.site` has the same fields as `feed.diveSite`, plus a required `kind`.

The schema's radius range widens to 10-5000 m, so later kinds (a kite bay, a crag area) fit without a lexicon change. Each kind's real bounds are enforced by the AppView from its kind settings; for `dive` that stays 25-500 m.

*Alternatives rejected:*
- keeping `feed.diveSite` with a sibling record per kind
- a hybrid of `diveSite` plus `site`

The user picked one record for the cleaner end state.

### 2. Kind settings live in the AppView, mirrored for the apps

Each kind has a settings entry: radius bounds and default, duplicate distance, activation threshold, proposed-expiry days, which sports may visit, the visit rule, and whether athletes may create sites of that kind.

The AppView owns them. The apps need only the radius bounds and default for creation. Those live once in `:core-lexicon` (`SiteKind.radiusOf`, beside the generated `SiteKind` constants), which both the apps and the AppView already depend on; the AppView doesn't depend on `:core-model`, so this keeps one copy and needs no agreement test.

For `dive`, the settings are today's constants: 25-500 m (default 100), 50 m duplicates, 3 athletes, 180 days, sport `dive` excluding pool sessions (`pool` and `poolApnea`), entry position, athletes may create.

### 3. One set of `site` tables

A migration:
- renames `dive_sites`, `dive_site_cells`, `dive_site_creations` and `dive_site_visits` to `sites`, `site_cells`, `site_creations` and `site_visits`
- adds `kind` (backfilled `dive`) and `collection` (backfilled `app.activitytracker.feed.diveSite`) to `sites`
- leaves the dive-only visit columns (`min_temperature`, `visibility_cm`, `max_depth_cm`) empty for other kinds; `dive_tier`, the tier conditions are served at, stays NOT NULL and holds the visit's own tier for a site that isn't a dive site

Renaming keeps every row and index, and avoids a copy. The migration number is the next free one after `main` has the `fix-imported-segment-paths` migration (V109).

*Alternative rejected:* a separate `site_visit_dives` table for the conditions. It would mean one more join on every conditions read, for no gain while only dives have conditions.

### 4. Moving a site: same author, same rkey, new collection

A move is a single `applyWrites` that creates `feed.site` (kind `dive`) and deletes `feed.diveSite` under the **same rkey**.

When the AppView indexes a `feed.site` whose author and rkey match an indexed `feed.diveSite`, it treats it as a move. The site keeps:
- its status and `first_indexed_at`
- its current name, name history and name proposals
- its visits and regulars
- its duplicate links

The old URI is recorded in a `site_moves (old_uri, new_uri)` table. The later `feed.diveSite` delete of a moved URI removes nothing and makes no handoff. If the moved record's centre or radius differ, visits are recomputed, as for any rewrite.

*Why same rkey:* it makes a move detectable from the record alone, with no extra field that others could forge. Only the author can write both records in their own repo.

*Alternative rejected:* the handoff path (delete, then the importer republishes). It loses `proposed` sites and athletes' authorship, and keeps visits only through recompute.

### 5. Old URIs resolve through moves everywhere

Wherever the AppView looks up a site by URI, a moved old URI resolves to its new one:
- `getSite`
- name proposals indexed before or after the move
- thread embeds
- handoff `old_uri`
- link resolution

Proposals stored under the old URI are re-keyed to the new one when the move is indexed, as a handoff successor takes them. The view always carries the new URI, so the apps replace what they hold (stars, recent places), as they already do for handed-off segments.

### 6. Who moves which records

- **The importer** gets a `move-sites` command that moves every `feed.diveSite` in its repo, in pages, through `applyWrites`. `publish-sites` and `handoff` write `feed.site` from then on.
- **The apps** move the signed-in athlete's own `feed.diveSite` records through the outbox: one queued operation per record, writing both halves in one `applyWrites`. They do this once after sign-in, when listing the athlete's repo finds any.
- **Records whose authors never return** stay `feed.diveSite` and stay indexed as kind `dive` indefinitely.

### 7. New queries, old queries kept as aliases

| New | Old (kept, dive kind only) |
|---|---|
| `feed.getSite` | `feed.getDiveSite` |
| `feed.searchSites` (`kinds`) | `feed.searchDiveSites` |
| `feed.searchSiteNames` (`kinds`) | `feed.searchDiveSiteNames` |
| `feed.checkSite` (`kind`) | `feed.checkDiveSite` |
| `feed.getSiteVisits` | `feed.getDiveSiteDives` |
| `feed.getSiteRegulars` | `feed.getDiveSiteRegulars` |
| `feed.getSiteConditions` | `feed.getDiveSiteConditions` |
| `importer.checkSites` (`kind`) | `importer.checkDiveSites` |

- Views become `siteView`, `siteViewBasic` (with `kind`), `siteViewerState` and `siteRegularEntry`. `diveSiteConditions` and `diveSiteMonth` keep their names because they are dive-only.
- `siteView.record` is always a `feed.site`. An unmoved `feed.diveSite` is served as a `feed.site` of kind `dive` with the same fields, under its old URI and CID, so clients read one record shape. Rows indexed before this change hold the `feed.diveSite` JSON and are read the same way.
- The activity view gains `site`. `club.thread` gains a `#site` embed (a strongRef to a `feed.site`), and `club.defs` a `threadSiteEmbed`.
- Old queries, the activity view's `diveSite` and the `#diveSite` embed keep being served for released apps. A later change removes them. New apps use only the new ones.
- `feed.segmentNameProposal.segment` may name a `feed.site`.

### 8. Apps: `feature/site`, kind-driven sign

- `feature/divesite` becomes `feature/site` (api, presenter, ui), and `core/data-divesites` becomes `core/data-sites`.
- The screens become `SiteScreen`, `SiteBrowseScreen`, `SiteRegularsScreen` and `CreateSiteScreen`. Creation is still offered only from a dive, for kind `dive`.
- The place sign's look and kicker come from the kind; `dive` keeps the dive sign. Browse filters by kind. Search's mode stays "Dive sites" until a second kind exists.
- iOS renames the matching SwiftUI pages and its screen registry entries.
- App links gain `/site/<handle>/<rkey>`. `/dive-site/...` keeps resolving: to the `feed.diveSite` URI, which the AppView follows through the move.

## Risks / Trade-offs

- **An app that is already released keeps writing `feed.diveSite`** for new sites. → They are indexed as before, and the athlete's next sign-in on an updated app moves them.
- **The delete is indexed before the create.** → `applyWrites` commits both in one commit, and the create comes first in the write list. If a delete of an unmoved site arrives first anyway, the usual handoff or removal applies. A `feed.site` arriving later with the same rkey is then a new site, which the duplicate rule matches back to the handoff successor, if any.
- **Someone forges a move.** → A move needs both records in one repo under one rkey, so only the author can do it.
- **Rename churn collides with other sessions' work** (about 220 files). → The work is ordered backend first, then lexicon aliases, then apps, each landing on its own. The Peacemaker session's files are touched only after its change merges.
- **Search mode labels.** "Dive sites" stays while `dive` is the only kind. Relabeling is left to the first new kind.

## Migration Plan

1. Merge `main` after `fix-imported-segment-paths` lands, then pick the next migration number.
2. Ship the lexicons, the AppView tables, the move handling and the new queries, with the old queries as aliases. Nothing moves yet, so nothing changes for users.
3. Run the importer's `move-sites` against production. Check that site counts, names, visits and regulars match before and after on a sample.
4. Ship the apps: new queries, `feature/site`, and the athlete-side move.
5. A later change removes the old queries, view fields and embed once released apps no longer call them.

**Rollback.** Before step 3, revert the deploy: the rename migration is reversible with a down script kept in the runbook. After step 3, moved sites are `feed.site` records, which the old AppView can't read. So rolling back means restoring the AppView DB from before the move and re-running `move-sites` later, as `appview-backup-restore.md` describes.

## Open Questions

- How long to keep the old queries after the apps ship: a fixed window, or until request logs show no calls? This doesn't change the work here.
