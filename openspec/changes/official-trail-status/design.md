# Design

## Context

See proposal.md for why; see specs for the requirements. Today:
- Published segments are keyed by candidate id, but neither the records nor the AppView keep the agency features a candidate followed. `agencyFeatures` lives only in the candidates file, and staged candidates are replaced on every run.
- Many Corner Canyon segments were published from OSM candidates before any Draper data existed. Draper candidates will dedup against them and never be published.
- So a key-to-segment link built only from Draper candidates would miss the trails that matter most.
- The AppView already runs background work under `WorkerSupervisor` (loops such as `ModerationAccessLog`, the `segment_match_jobs` queue), reads optional directories from env (`TERRAIN_TILES_DIR`), and makes outbound requests through `Outbound`.
- Checked against the code after `segment-dataset-mappings` landed:
  - `DatasetMapping` is internal to `:server-segment-importer` and read with `ignoreUnknownKeys = false`, so a `status` block must be part of its format, and the AppView, which can't depend on the importer, needs its own way to read it.
  - `AgencyLine` (the closure filter's input) carries no feature key and leaves out features open or closed to no group, so it can't name features. `AgencyReader` must keep every mapped feature's keyed lines as well.
  - `publish` writes each candidate *as staged* (from `importer.checkSegmentCandidates`), not from the file, so staged candidates must carry `features` too: `importer.defs#segmentCandidate`, `segment_candidates`, `check` and `getRidden` all pass them through.
  - The Trail page's segment rows and its Conditions card come from `getPathConditions`, which lists only segments with current reports. Its rows need the official status too, and a segment officially closed but unreported must still be listed.

## Goals / Non-Goals

**Goals:**
- A live status for any importer segment or path, whatever its line's source, from one polite poll per dataset.
- Never show a stale or guessed closure.

**Non-Goals:**
- Statuses from non-mapped agencies. USFS, NPS and BLM publish no live field.
- Push notifications on closure.
- History of statuses beyond the current state and its start.
- Athletes' own segments.

## Decisions

### A shared module reads the status block
- `:server-trail-datasets` (`server/trail-datasets`, JVM, serialization only) holds `DatasetStatus` (the mapping's `status` block: `field`, `source`, `values`, `intervalMinutes`), its checks, the value-to-state table, the licence allow-list, and `StatusDatasets.read(dir)`, a lenient reader of a mappings folder that returns each usable status-bearing dataset (`id`, `license`, `service.url`, `key`, `status`) and the reason for each refused one.
- `DatasetMapping` gains `status: DatasetStatus?` and checks it with the same code, so the importer refuses a mapping the AppView would refuse.
- Rejected: moving all of `DatasetMapping` to the shared module (the AppView needs none of its trail tables), and a second hand-written parser in the AppView (two copies of the rules drift).

### Features travel on the records, computed by proximity in the importer
- `AgencyReader` keeps every mapped (`MappedRules`) feature's keyed lines as `FeatureLine(feature = "<dataset>:<key>", points)`, whether or not it's a trail.
- At extract, `FeatureMatcher` tests every candidate and path against them with the closure filter's pieces: the same `SegmentCells` index of stretches, samples every `SAMPLE_M`, and `NEAR_M`. A line lies along a feature when its samples near that feature add up to at least `min(CLOSED_M, max(0.8 × the feature's length, 3 × NEAR_M))`, so a crossing or a junction's approach never counts but a short connector ridden whole does. Matches are listed in the order the line first reaches them (its direction of travel), at most 64 on a candidate and 256 on a path.
- The candidates file and the paths file carry them (`features`, `IMPORTER_VERSION` 10, `PATHS_VERSION` bumped); `stage` sends them on each candidate, and the AppView keeps them with the staged candidate.
- `publish`, `refine` and `publish-paths` write them as `features` on `feed.segment` and `feed.path`. `refine` already rewrites published segments' lines, names, one-way, climb and trail attributes, so already-published OSM segments gain Draper features on the next refine.
- The AppView indexes `features` only from `SEGMENT_IMPORTER_DID` records into `record_features(uri, feature)`, replaced whole on each update and dropped with the record.
- Rejected:
  - **AppView-side geometry matching on every poll:** heavy, and it duplicates the importer's tested closure logic.
  - **Linking through staged candidates:** they're replaced per run and miss OSM-sourced segments.
  - **Writing status into records:** the AppView never writes repos, and status changes hourly.

### The AppView polls; the importer doesn't
Status must stay fresh between imports, so the poller is an AppView loop:
- **Config:** `TRAIL_DATASETS_DIR` points at a copy of `scripts/segment-datasets/` (baked into the image, like terrain tiles mounted from disk). Only mappings with a `status` block are polled, and only if their licence passes the same allow-list and their service is `arcgis`. A refused dataset is logged with why at startup; the others still poll.
- **Worker:** an `official-status` loop under `WorkerSupervisor` (`WorkerNames.OFFICIAL_STATUS`), registered disabled with a reason when no folder is set.
- **Requests:** `<layer>/query?where=1=1&outFields=<key>,<status>&returnGeometry=false&f=json`, paged by `resultOffset`, through `Outbound`, with a timeout and a descriptive User-Agent with no personal details.
- **Scheduling:**
  - Each dataset has a due time in `official_status_datasets(id, source, interval_ms, next_due_at, last_success_at, failures)`. Startup upserts the configured datasets (so views know each one's interval and who sets it without the config) and deletes the rows and feature states of datasets no longer configured.
  - The loop wakes once a minute and polls due datasets one at a time. On failure, the next due time doubles up to 4 intervals.
  - This lives in its own table, not `segment_match_jobs`, whose rows are per subject and retried to give-up. A poll is periodic and never gives up.
- **Writes:** `official_feature_status(dataset, feature_key, state, since, seen_at)`. A changed state sets `since` to the poll's time; a feature's first state has no `since` (it was so before we looked). Keys missing from a complete successful poll become `unknown`. A poll is complete only when every page was read; a partial read changes nothing and counts as a failure.

### Status is derived when a view is read
- `segmentView` and `pathView` join `record_features` with `official_feature_status` and `official_status_datasets`:
  - closed when any feature is closed
  - open when all are open
  - nothing when any dataset is stale (`now - last_success_at > 3 x interval`).
- Its start: for `closed`, the earliest start among its closed features; for `open`, the latest among all of them. A feature with no start was so before the first poll, so an unknown start wins `closed`'s earliest and loses `open`'s latest; with none known, there's no start.
- `checkedAt` is the oldest `last_success_at` among the datasets involved; `source` is the dataset's `source`, the first by feature order when several datasets are involved.
- Views read it with one batched query per response (`OfficialStatuses.of(uris)`), as they already batch paths and conditions. It's the same for every viewer.
- Rejected: materialising per-segment status on every poll (cheap to derive; materialising adds invalidation paths), and a per-record cache (one indexed join per response is cheap, and a cache would delay a closure by its TTL).

### The Trail page's rows
- `getPathConditions#segmentConditions` gains `officialStatus`. A segment officially closed but with no current reports is listed with empty conditions (`riders` 0, no tags, `photoCount` 0), so the lexicon's required `conditions` stays required.
- Order: officially closed first, then those whose riders lead with Closed, then by newest counted report. An officially open segment is listed only if it has current reports.
- `segmentCount` is unchanged; the card's "Reports on N of M" counts rows with riders.
- A closure on any feature closes the whole segment, because riding a segment means riding its every stretch. "Open" needs every stretch known open, so `unknown` never reads as open or closed.

### Lexicon
- `feed.segment#features` and `feed.path#features`: optional arrays of strings of at most 128 characters, max 64 on a segment and 256 on a path, documented as honoured only for the importer's records.
- `importer.defs#segmentCandidate#features`: as the record's, kept with the staged candidate in `segment_candidates.features` (newline-joined text) and returned by `checkSegmentCandidates` and `getRiddenSegmentCandidates`.
- `feed.defs#officialStatus`: `{ state: "open"|"closed" (knownValues), since?: datetime, checkedAt: datetime, source: string (≤100 graphemes) }`, optional on `segmentView`, `pathView` and `getPathConditions#segmentConditions`.

### Storage
- One Flyway migration (`V80__official_trail_status.sql`, renumbered if another change takes V80 first), H2-portable: `record_features`, `official_status_datasets`, `official_feature_status`, and the nullable `segment_candidates.features` column. Times are epoch milliseconds as elsewhere.

### UI is designed with impeccable first
- Before writing any Compose or SwiftUI code for the Conditions card and Trail rows, run the `impeccable:impeccable` skill against `DESIGN.md` and the existing Conditions card. It settles:
  - how an official line sits above riders' tags
  - its icon and colour next to the riders' Closed lead
  - the "since" wording
  - the empty card with only an official status.
- Record its decisions in this section.

**Decisions (impeccable, Operate mode, a refinement of the incumbent card; the user chose the banded line):**
- **A band, not a headline.** The official status is a full-width band directly under the card's title row, above the riders' lead or empty line. The riders' lead keeps its own headline below, so the official word and the riders' word never merge: an official closure over riders saying Dry reads as two facts, credited to two sources.
- **Closed:** the band takes the error container (`errorContainer`/`onErrorContainer` in Compose; iOS the system red at 12% behind red text, both adapting to dark) with the closed icon (`AppIcon.Closed`, the riders' Closed symbol, 20 dp/pt), so it reads without colour. The error colour is already what Closed means on this card (riders' lead, chips, map label); an official closure uses the same meaning, not a new hue.
- **Open:** the band takes one tonal step (`surfaceContainerHigh`; iOS `secondarySystemFill`) with the check icon (`AppIcon.Check`) in the secondary colour. Never green: trail-sign green is reserved for difficulty (DESIGN.md's Sign Colours rule), and open is the ordinary state, so it stays quiet.
- **Words:** first line "Closed by Draper City" / "Open per Draper City" (Compose `titleSmall`, iOS `.subheadline.weight(.semibold)`); second line, smaller and secondary, "Since 8:15 AM" today, "Since yesterday", or "Since October 26, 2026", then "· Checked 9:00 AM" (a time today, else the day and time). With no known start, only "Checked …". The time of day is an `AppText.Time`, formatted on the device's clock.
- **Only an official status:** the card shows (even for a viewer who may not report), with the band and then the usual "No reports in the last 14 days" line.
- **Stale or none:** no band, and nothing says a feed went quiet: the card is drawn exactly as before.
- **Trail page card:** the trail's own status band sits under the card's title and summary. An officially closed segment's row reads "Closed by Draper City" under its name, in the error colour with the closed icon (its riders' line, if any, below it), and the row's chip is the riders' lead only when riders reported. The summary "Reports on N of M segments" shows only when some row has reports.
- **Trail page list and map:** an officially closed segment's list row reads "Closed by Draper City" where riders' closure reads "Closed · 1 day ago", the official word winning, and the map labels its line Closed like a rider-closed one.
- **Accessibility:** the band is one element to screen readers ("Closed by Draper City, Since 8:15 AM, Checked 9:00 AM"); the icon is decorative. Text follows Dynamic Type and font scale; the band grows rather than truncates.
- After implementation, run its critique on Android, desktop, web and iOS screenshots, then update the screenshot references and iOS snapshots.

## Risks / Trade-offs

- [The city forgets to reopen a trail] → We show what the authority says, credited to it. Riders' newer reports still show beneath the official status.
- [A feature's line moves and proximity no longer matches] → The next import's refine updates `features`. In between, the old key still points at the right trail.
- [Two changes take the same migration number] → The second to merge renumbers its migration.
- [Draper's layer is renamed or fields change] → Polls fail and the status goes stale, then hidden. Failures are logged with the dataset id, and the admin site can list `official_status_datasets` (follow-up).
- [Load on a small city server] → One request (or a few pages) per interval, with no geometry: about 180 rows every 15 minutes for Draper.
- [Proximity false positive: a parallel road within `NEAR_M`] → Same tolerance and sampling as closures, which already must avoid this. Only mapped features are tested.

## Migration Plan

1. Release the lexicon fields and the AppView indexing and poller (with no `TRAIL_DATASETS_DIR` it polls nothing).
2. Set `TRAIL_DATASETS_DIR`.
3. Run an import of `us-utah` with Draper, then `refine` and `publish-paths`, to write `features`.

Rollback: unset `TRAIL_DATASETS_DIR`. Views carry no status and the records' `features` are inert.
