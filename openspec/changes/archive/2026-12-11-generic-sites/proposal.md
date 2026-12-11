# Proposal

## Why

Dive sites are the app's only kind of place athletes go to rather than move along, and `feed.diveSite`, its queries, visits, names, handoffs and pages all assume diving. The 2026-12-10 map-imports exploration picked six more place kinds: peaks and passes, climbing crags, surf/kite/windsurf spots, open-water swim spots, cave dive sites and indoor venues. Building each as its own copy of the dive-site stack would repeat that work six times. This change settles the shared shape once, before any of them.

## What Changes

- **BREAKING: one `feed.site` record for every kind.** It has the dive site's fields plus a required `kind` (open enum; `dive` is the only known value here). The schema's radius range widens to 10-5000 m, and each kind's real bounds are enforced by the AppView. `feed.diveSite` stays readable and indexed as kind `dive`, for records not yet moved.
- **Per-kind settings** replace today's constants: radius bounds and default, duplicate distance, activation threshold, proposed expiry, the sports that may visit, the visit rule, and whether athletes may create sites. `dive` keeps today's values.
- **Moving dive sites.** A move rewrites a `feed.diveSite` as a `feed.site` under the same rkey in one `applyWrites`. The AppView keeps the site's status, names, proposals, visits and regulars, and resolves the old URI to the new one everywhere (getSite, proposals, thread embeds, handoffs, links).
  - The importer moves its own sites with a new `move-sites` command.
  - The apps move the signed-in athlete's own sites through the outbox.
- **New queries and views**: `getSite`, `searchSites`, `searchSiteNames`, `checkSite`, `getSiteVisits`, `getSiteRegulars`, `getSiteConditions`, `importer.checkSites`, `siteView`/`siteViewBasic` with `kind`, an activity view `site`, and a `club.thread` `#site` embed. The dive-named queries, the activity view's `diveSite` and the `#diveSite` embed keep being served for released apps, until a later change removes them.
- **The importer** writes `feed.site` from `publish-sites` and `handoff`.
- **The apps** move to a `feature/site` and `core/data-sites`, with a shared site page, browse, regulars and creation. The place sign's look and kicker come from the kind, and `dive` keeps the dive sign. App links gain `/site/...`, and `/dive-site/...` keeps working.
- **Specs move** from `dive-sites/` to `sites/`, generalised where a rule now holds for every kind.
- **Privacy is unchanged.** A site record is public and only in its creator's repo. A visit is visible only at the narrowest of the activity's visibility and its Map category's, whatever the kind.

## Capabilities

### New Capabilities
- `sites/site-kinds`: what a kind is, its settings, and how unknown kinds are treated.
- `sites/site-moves`: moving a `feed.diveSite` to `feed.site`, what it keeps, and resolving old URIs.
- `sites/site-records`, `sites/site-browse`, `sites/site-conditions`, `sites/site-creation`, `sites/site-handoffs`, `sites/site-import`, `sites/site-names`, `sites/site-regulars`, `sites/site-visits`: the `dive-sites/` capabilities moved here, with `feed.site`, the new queries and per-kind rules.

### Modified Capabilities
- `dive-sites/site-records`, `dive-sites/site-browse`, `dive-sites/site-conditions`, `dive-sites/site-creation`, `dive-sites/site-handoffs`, `dive-sites/site-import`, `dive-sites/site-names`, `dive-sites/site-regulars`, `dive-sites/site-visits`: every requirement is removed and moved to the matching `sites/` capability.
- `segments/segment-names`: a proposal may name a `feed.site`, and old dive-site URIs follow moves.
- `clubs/club-discussions`: a thread may embed a `feed.site`, and old `#diveSite` embeds follow moves.
- `ui/card-pages`: the place sign takes its look from the site's kind.
- `ui/deep-links`: the `/site/...` path, and `/dive-site/...` resolving through moves.

## Impact

- **Lexicons:**
  - new: `feed.site`, the site queries, `importer.checkSites`, the site views, the activity view's `site`, and the `club.thread`/`club.defs` site embed
  - changed: `feed.segmentNameProposal`'s description, and the `importer.defs` handoff description
  - also: `Nsid.indexedCollections`, `lexicon-overrides.json` and `LexiconMirrorTest`
- **AppView:**
  - a migration renaming the dive-site tables to site tables and adding `kind`, `collection` and `site_moves`
  - the indexer's move handling, the kind settings, the new routes and the alias routes
- **Importer:** `ExtractSites`, `PublishSites`, `Handoff`, a new `move-sites` command, and `Main.kt` help.
- **Apps:**
  - the `feature/site` and `core/data-sites` renames, and the outbox move operation
  - `:app-links`, `:app-fixtures`, screenshot references
  - iOS pages, screen registry, Swift export and snapshots
- **Coordination:** the `fix-imported-segment-paths` change (session "Peacemaker Trail segment routing") edits the importer's `Main.kt` and the AppView's `Tables.kt`, `JetstreamConsumer.kt`, `Application.kt` and `WorkerNames.kt`, and adds migration V109. Implementation starts after it merges.
- **Order:** first. `peaks-and-passes`, `climbing-crags`, `water-spots`, `cave-dive-sites` and `indoor-venues` depend on it.
