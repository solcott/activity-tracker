# segments/segment-import Specification

## Purpose

Defines how candidate segments from public trail data reach the map: how the importer stages a region's candidates in the AppView, which ridden candidates it publishes as segments and from which account, and what it never does to a segment once published.

## Requirements

### Requirement: The importer acts as one service account
The importer SHALL sign in to one account of its own on a PDS, with credentials the operator supplies, and SHALL make every AppView call and write every segment as that account. That account SHALL be the one the AppView is configured to accept as the segment importer. The importer SHALL NOT act for any athlete.

#### Scenario: Missing credentials
- **WHEN** an operator runs `stage` or `publish` without the service account's credentials
- **THEN** the importer stops before calling the PDS or the AppView, and says which setting is missing

#### Scenario: Wrong account
- **WHEN** the importer signs in to an account the AppView isn't configured to accept
- **THEN** the AppView refuses its calls, and the importer stops and reports that the account isn't the configured importer

### Requirement: Staging uploads a whole candidates file as one run
`stage` SHALL read a candidates file written by `extract`, refuse a file of an unknown format version, and upload every candidate to the AppView in batches of at most 500, all under one revision for the run. Once every batch is accepted, it SHALL finish the run so the region's candidates from earlier runs are removed. It SHALL report how many candidates were staged and list each one the AppView rejected, with why.

#### Scenario: Region staged
- **WHEN** an operator stages a Vermont candidates file of 1,200 candidates
- **THEN** the importer uploads them in three batches, finishes the run, and reports 1,200 staged

#### Scenario: Rejected candidate
- **WHEN** the AppView rejects one candidate of a batch
- **THEN** the importer reports its id and the reason, and stages the rest

#### Scenario: Interrupted upload
- **WHEN** a batch fails partway through a run
- **THEN** the importer stops without finishing the run, so the region's candidates from earlier runs stay staged, and running `stage` again uploads the whole file

#### Scenario: Unknown file version
- **WHEN** an operator stages a candidates file whose format version the importer doesn't know
- **THEN** the importer refuses it before uploading anything

### Requirement: Only ridden candidates that duplicate nothing are published
`publish` SHALL list the region's ridden candidates and check their lines against the live segments of their sport groups and kinds, by the duplicate test the AppView applies when indexing, in one call per page of up to 500. It SHALL publish a candidate only when the check finds no duplicate. A candidate that isn't ridden, duplicates a proposed or active segment, or is no longer staged SHALL NOT be published. Only the importer SHALL be able to make the check.

#### Scenario: Ridden trail
- **WHEN** a staged candidate is ridden and no segment covers its line
- **THEN** `publish` writes a segment for it

#### Scenario: Already covered
- **WHEN** a ridden candidate follows an athlete's active segment
- **THEN** `publish` doesn't write a segment for it, and reports it as a duplicate

#### Scenario: Not ridden yet
- **WHEN** a staged candidate has two riders and the threshold is three
- **THEN** `publish` doesn't write a segment for it

#### Scenario: Many known duplicates
- **WHEN** a region has 300 ridden candidates that each duplicate a live segment, and `publish` runs again
- **THEN** it checks them with one call to the AppView, reports all 300 as duplicates, and writes nothing

#### Scenario: Duplicate no longer live
- **WHEN** the live segment a ridden candidate duplicated is deleted, and `publish` runs again
- **THEN** the check finds no duplicate, and `publish` writes a segment for the candidate

#### Scenario: Check by another account
- **WHEN** an athlete's account asks the AppView to check staged candidates
- **THEN** the AppView refuses it as not the importer

#### Scenario: Lift beside an athlete's run
- **WHEN** a ridden lift candidate follows the line of an athlete's active `alpine` run
- **THEN** the check finds no duplicate, and `publish` writes the lift

### Requirement: An operator can publish every staged candidate
When the operator asks to publish every candidate (`publish --all` with a region's candidates file), `publish` SHALL take the file's candidates instead of the ridden list and SHALL NOT require riders. Every other condition of publishing SHALL still apply. The file SHALL belong to the region named, checked before any call.

#### Scenario: Publishing every candidate
- **WHEN** an operator runs `publish --all` with a region's staged candidates file, and a candidate in it has no riders and duplicates nothing
- **THEN** `publish` writes a segment for it

#### Scenario: Every candidate still skips duplicates
- **WHEN** an operator runs `publish --all` and a candidate in the file follows a live segment
- **THEN** `publish` doesn't write a segment for it, and reports it as a duplicate

#### Scenario: File of another region
- **WHEN** an operator runs `publish --region us-utah --all` with a candidates file of `us-vermont`
- **THEN** the importer refuses it before calling the AppView or the PDS

### Requirement: Publishing every candidate writes what the AppView stages
With `publish --all`, the file only chooses which candidates: what `publish` writes for each SHALL be the candidate as the AppView stages it, which `importer.checkSegmentCandidates` returns, never the file's copy.

#### Scenario: Candidate in the file no longer staged
- **WHEN** an operator runs `publish --all` with a file holding a candidate the region's current run doesn't stage
- **THEN** `publish` doesn't write a segment for it, and reports it as gone

#### Scenario: Older file of the same region
- **WHEN** an operator runs `publish --all` with an older candidates file whose copy of a staged candidate has a different line or name
- **THEN** the segment `publish` writes has the staged line and name

### Requirement: A published segment carries its candidate's data
A segment the importer publishes SHALL be a `feed.segment` in the service account's repo, keyed by the candidate's id. It SHALL hold the candidate's sport group, kind, name, line, source and licence, its attribution when it has one, `oneWay: true` when the candidate is one-way, and the candidate's trail attributes, as `importer.checkSegmentCandidates` returns them, in `trail` when it has any. It SHALL be indexed, matched and given a status like any other segment.

#### Scenario: Segment written
- **WHEN** `publish` publishes a ridden Vermont ride candidate named "Hogback Trail"
- **THEN** the service account's repo holds a `feed.segment` under the candidate's id, named "Hogback Trail", with sport `ride`, the candidate's line, `source` `osm` and `license` `ODbL-1.0`

#### Scenario: Agency segment written
- **WHEN** `publish` publishes a ridden candidate from the Forest Service's trails
- **THEN** its `feed.segment` has `source` `agency`, `license` `CC0-1.0` and the attribution "USDA Forest Service"

#### Scenario: Turns active from past rides
- **WHEN** the AppView indexes a segment published from a candidate that three athletes rode
- **THEN** once the matcher has run, those athletes have efforts on it and it is `active`

#### Scenario: Lift written
- **WHEN** `publish` publishes a ridden lift candidate named "Summit Quad"
- **THEN** its `feed.segment` has sport `alpine`, kind `lift` and the name "Summit Quad"

#### Scenario: One-way segment written
- **WHEN** `publish` publishes the one-way `ride` candidate "Clarks"
- **THEN** its `feed.segment` holds `oneWay: true`, and the `run` and `hike` segments published from the trail's two-way candidates don't

#### Scenario: Segment written with trail attributes
- **WHEN** `publish` publishes a candidate whose check returns `surfaces` of 100% `gravel` and `dog: leashed`
- **THEN** its `feed.segment` holds a `trail` with those attributes

#### Scenario: Segment written without trail attributes
- **WHEN** `publish` publishes a candidate whose check returns no trail attributes
- **THEN** its `feed.segment` has no `trail`

#### Scenario: Mapped dataset segment written
- **WHEN** `publish` publishes a ridden candidate from Draper City's trails
- **THEN** its `feed.segment` has `source` `agency`, `license` `CC-BY-4.0` and the attribution "Draper City GIS Division"

### Requirement: Publishing never doubles or rewrites a segment
`publish` SHALL write a segment only where the service account has no record under that candidate's id. Running `publish` again, or running it before the AppView has indexed an earlier run's segments, SHALL leave each published segment as it is. A candidate the duplicate check finds only its own published segment for SHALL be reported as already published, not as a duplicate.

#### Scenario: Re-run
- **WHEN** an operator runs `publish` twice for the same region
- **THEN** each ridden candidate has one segment, written by the first run

#### Scenario: Re-run after indexing
- **WHEN** the AppView has indexed a run's segments, and the operator runs `publish` again
- **THEN** the check lists each candidate's own segment, and `publish` reports it as already published, not as a duplicate, and writes nothing

#### Scenario: Line fixed in OSM
- **WHEN** a published candidate's line changes in a later extract while its id stays the same, and it is ridden again
- **THEN** `publish` leaves the existing segment's line unchanged

### Requirement: The importer writes in few, paced commits
Every importer command that writes to the service account's repo (`publish`, `publish-sites`, `handoff`, `refine`) SHALL write its records in `applyWrites` commits of at most 100 records and about 1 MB of them, and SHALL send at most 2,400 commits an hour unless the operator sets another rate (`SEGMENT_IMPORTER_COMMITS_PER_HOUR`). That keeps an import under a relay's 2,600 an hour for an untrusted PDS and a Jetstream's per-account queue.

#### Scenario: A large region
- **WHEN** `publish --all` publishes 150,000 candidates
- **THEN** it writes them in some 1,500 commits, at most 2,400 an hour, so a relay passes them on at once

#### Scenario: A rate that isn't a number
- **WHEN** an operator sets `SEGMENT_IMPORTER_COMMITS_PER_HOUR` to something other than a positive whole number
- **THEN** the importer refuses to run, naming the setting

### Requirement: A commit that would recreate a key is resent without it
A commit of the importer's refused because it would create a key the repo already holds SHALL be sent again without that key, which is reported as already published.

#### Scenario: A key created meanwhile
- **WHEN** another run creates one candidate's segment after `publish` checked it, and that candidate is in a commit with others
- **THEN** the commit is refused, sent again without that candidate, which is reported as already published, and its segment is left as the other run wrote it

### Requirement: The importer never edits or deletes its segments
Neither `stage` nor `publish` SHALL change or delete a segment once it's published, even when its trail is changed or removed in OSM, so its efforts and leaderboards stay. `refine` SHALL change only a segment's line, name, `oneWay`, `climb` and `trail`, and only as their own requirements allow. No importer command SHALL delete a segment.

#### Scenario: Trail removed from OSM
- **WHEN** a published candidate's trail is gone from a newer extract, and the region is staged again
- **THEN** its candidate is no longer staged, and its segment, with its efforts, stays

#### Scenario: Trail rerouted
- **WHEN** a rerouted trail gives a new candidate id whose line duplicates the published segment
- **THEN** the new candidate isn't published, and the old segment stays

### Requirement: Refining gives published segments a finer line along the same path
`refine` SHALL read a candidates file written by `extract` and, for each segment the importer published under one of its candidate ids, replace the segment's line with the candidate's when they differ and every point of each line is within 6 m of the other. Besides its name and `oneWay`, it SHALL change nothing else on the segment, and SHALL leave the line of a segment whose trail moved further, and the whole of a segment whose candidate is missing.

#### Scenario: Segment published at 5 m
- **WHEN** an operator runs `refine` with a new extract for a region whose segments were published with 5 m lines
- **THEN** each of those segments whose trail is unchanged gets its candidate's 1 m line, keeping its sport group, source, licence, attribution and URI

#### Scenario: Trail rerouted in OSM
- **WHEN** a published candidate's id stays the same but its trail now runs 20 m from the segment's line along part of its length
- **THEN** `refine` leaves that segment's line unchanged and reports it as moved

#### Scenario: Candidate gone
- **WHEN** a published segment's candidate id isn't in the file
- **THEN** `refine` leaves the segment as it is

#### Scenario: Already refined
- **WHEN** an operator runs `refine` twice with the same file
- **THEN** the second run writes nothing

#### Scenario: Efforts kept
- **WHEN** a segment's line is refined
- **THEN** the AppView recomputes its efforts, as for any line change, and passes that rode the trail still have efforts on it, since the finer line lies closer to the trail than the old one

#### Scenario: Only the importer's segments
- **WHEN** an athlete's own segment follows the same trail as a candidate in the file
- **THEN** `refine` doesn't touch it, since it's in the athlete's repo, not the importer's

### Requirement: Refining renames published segments after their candidate
`refine` SHALL give each segment the importer published under one of the file's candidate ids its candidate's name when the two differ, whether or not it changes the segment's line, and SHALL report each segment it renamed. It SHALL rename a segment and refine its line in one write.

#### Scenario: Segment published with a long name
- **WHEN** a segment was published as "Gas Line Trail: Lower Corner Canyon Trail to Hoof N Boot Path" and its candidate in a new extract is named "Gas Line: Lower Corner Canyon → Hoof N Boot"
- **THEN** `refine` renames the segment, keeping its sport group, line, source, licence, attribution, URI and efforts, and reports it as renamed

#### Scenario: Trail moved
- **WHEN** a published segment's trail moved more than 6 m and its candidate has a shorter name
- **THEN** `refine` keeps the segment's line, gives it the candidate's name, and reports it as both moved and renamed

#### Scenario: Name and line both change
- **WHEN** a published segment's candidate has both a finer line along the same path and a shorter name
- **THEN** `refine` writes the segment once, with both

#### Scenario: Renamed in OSM
- **WHEN** a trail's name is changed in OSM and the region is extracted and refined again
- **THEN** its published segments take the new name

#### Scenario: Already renamed
- **WHEN** an operator runs `refine` twice with the same file
- **THEN** the second run renames nothing

### Requirement: Region presets fetch an import's inputs
The repository SHALL keep a preset for each importable region, naming its OpenStreetMap extract, its bounding box, the agency datasets and mapped datasets (`segments/trail-datasets`) that cover it, most specific first, and its language. Importing a region by its id alone SHALL fetch its inputs and then extract (with that terrain), stage, publish and refine it.

#### Scenario: Import Utah by name
- **WHEN** an operator runs the import script with only `us-utah`
- **THEN** it fetches Utah's OpenStreetMap extract, its Forest Service, Park Service and BLM trails, Draper City's trails, UGRC's trails and the terrain tiles over its box, and then extracts with that terrain, stages, publishes and refines `us-utah`

#### Scenario: Unknown region
- **WHEN** an operator runs the import script with only a region id that has no preset
- **THEN** it stops and says the region needs a preset or input files

### Requirement: Fetching a region downloads what it covers
Fetching a region SHALL download the extract, filtered to the features the importer reads, each named agency's trails and mapped dataset's features that touch the box, and the terrain tiles covering the box.

#### Scenario: Extract unchanged
- **WHEN** an operator fetches a region again and Geofabrik's extract hasn't changed
- **THEN** the extract isn't downloaded again

#### Scenario: Terrain already fetched
- **WHEN** an operator fetches a region again and its terrain tiles are already on disk
- **THEN** no tile is downloaded again

#### Scenario: Failed download
- **WHEN** an agency's download fails partway
- **THEN** the fetch stops with an error, the import doesn't run, and no partial dataset is left where the import reads it

#### Scenario: Missing tool
- **WHEN** `osmium` or `ogr2ogr` isn't installed
- **THEN** the fetch stops before downloading anything and says which tool to install

### Requirement: Refining gives published segments their candidate's one-way flag
`refine` SHALL set each published segment's `oneWay` to its candidate's when the two differ, whether or not it changes the segment's line, in the same write as any rename or finer line, and SHALL report each segment it changed this way. It SHALL change nothing for a segment whose candidate is missing.

#### Scenario: Segment published before the flag existed
- **WHEN** the ride segment "Clarks" was published without `oneWay`, and its candidate in a new extract is one-way
- **THEN** `refine` writes it once with `oneWay: true`, keeping its URI and efforts, and reports it

#### Scenario: Flag and name together
- **WHEN** a published two-way segment's new candidate is named "Clarks (uphill)" in place of "Clarks (eastbound)"
- **THEN** `refine` renames it and leaves `oneWay` unset, in one write

#### Scenario: Already up to date
- **WHEN** an operator runs `refine` twice with the same file
- **THEN** the second run changes no segment's `oneWay`

### Requirement: A published segment carries its candidate's climb
A segment the importer publishes SHALL hold its candidate's climb, as returned by `importer.checkSegmentCandidates`, in `climb`, and no `climb` when its candidate has none.

#### Scenario: Publishing a downhill piece
- **WHEN** `publish` publishes the ride candidate "Rush - Dreamline" with climb `downhill`
- **THEN** its `feed.segment` holds `climb: "downhill"`

### Requirement: Refining gives published segments their candidate's climb
`refine` SHALL set each published segment's `climb` to its candidate's when the two differ, removing it when the candidate has none, in the same write as any change to its line, name or `oneWay`, and SHALL report the segments it changed.

#### Scenario: Segment published before climbs
- **WHEN** "Rush - Dreamline" was published without `climb`, and its candidate in a new extract with terrain has climb `downhill`
- **THEN** `refine` writes it once with `climb: "downhill"`, keeping its URI and efforts, and reports it

#### Scenario: Refining twice
- **WHEN** an operator runs `refine` twice with the same file
- **THEN** the second run changes no segment's `climb`

### Requirement: Refine keeps a segment's trail attributes current
`refine` SHALL set the `trail` of each segment the importer published under one of the file's candidate ids to its candidate's trail attributes when the two differ, removing it when the candidate has none. It SHALL do so whether or not it changes the segment's line, in the same write as any change to its line, name, `oneWay` or `climb`, and SHALL report how many segments' attributes it changed. Two attribute sets that differ only in the order of their fields SHALL count as equal.

#### Scenario: Attributes backfilled
- **WHEN** `refine` runs with a newer candidates file over a segment published with no `trail`, and its candidate has `surfaces` of 100% `dirt`
- **THEN** the segment is rewritten under the same key with that `trail`, and its efforts stay

#### Scenario: Attributes unchanged
- **WHEN** a segment's `trail` already equals its candidate's attributes
- **THEN** `refine` doesn't rewrite it for its attributes

#### Scenario: Attribute removed in OSM
- **WHEN** a segment's `trail` holds `lit: yes`, and its candidate in the newer file has no attributes
- **THEN** `refine` removes the segment's `trail`

### Requirement: Colorado has a region preset
The repository SHALL keep a `us-colorado` preset naming Geofabrik's Colorado extract, the box from 109.06°W 36.99°N to 102.04°W 41.00°N, the Forest Service, Park Service and BLM, the mapped datasets `us-co-jeffco-open-space` and `us-co-denver-trails`, and the language `en`.

#### Scenario: Import Colorado by name
- **WHEN** an operator runs the import script with only `us-colorado`
- **THEN** it fetches Colorado's OpenStreetMap extract, its Forest Service, Park Service and BLM trails, Jefferson County's and Denver's trails and the terrain tiles over its box, and then extracts, stages, publishes and refines `us-colorado`

#### Scenario: Jefferson County candidate credited
- **WHEN** `publish` publishes a ridden candidate from Jefferson County's open space trails
- **THEN** its `feed.segment` has `source` `agency`, `license` `public-domain` and the attribution "Jefferson County"

### Requirement: An import run writes its datasets' quality
`extract` SHALL write, beside its candidates file, a quality report for the run holding each dataset's agreement, completeness, freshness and suspect-line counts (`segments/trail-data-quality`), and SHALL print a one-line summary per dataset in its log. Each candidate it writes SHALL name its dataset.

#### Scenario: Utah run
- **WHEN** an operator extracts `us-utah` with OSM, USFS, BLM and Draper
- **THEN** the run writes a quality report with a section for each of the four, and logs one summary line for each

#### Scenario: Candidate dataset
- **WHEN** `extract` writes a candidate cut from an NPS line
- **THEN** the candidate names the dataset `nps`

### Requirement: Finishing a run sends its quality report
When `stage` finishes a run, it SHALL send that run's quality report to the AppView with it, so the report replaces the region's earlier one. A run staged without a quality report SHALL finish as before and leave the region's earlier report in place.

#### Scenario: Report sent
- **WHEN** an operator stages `us-utah` with its quality report beside the candidates file
- **THEN** once the run finishes, the AppView holds that report for `us-utah`

#### Scenario: Older candidates file
- **WHEN** an operator stages a candidates file with no quality report beside it
- **THEN** the run finishes, and the AppView keeps `us-utah`'s earlier report

### Requirement: Published segments carry their mapped features
A segment the importer publishes SHALL hold its candidate's mapped features in `features` when it has any. Refining SHALL replace a published segment's `features` with its candidate's when they differ, and remove them when the candidate has none. The AppView SHALL index `features` only from the importer's records.

#### Scenario: Segment written with features
- **WHEN** `publish` publishes a candidate listing `us-ut-draper:TC_7`
- **THEN** its `feed.segment` holds `features` with `us-ut-draper:TC_7`

#### Scenario: Already published OSM segment
- **WHEN** an OSM segment in Corner Canyon was published before Draper was imported, and a later `refine` finds its candidate lying along `us-ut-draper:TC_7`
- **THEN** the segment is rewritten under the same key with those `features`

### Requirement: Nordic lines are their own sport group and keep their ids
The importer SHALL give OSM `piste:type=nordic` ways, `route=ski` relations and agencies' cross-country ski uses the `nordic` group, and `piste:type=skitour` ways the `ski` group. A nordic candidate's id SHALL be computed as if its group were `ski`, so lines imported before the split keep their ids, and `refine` SHALL rewrite a published segment's `sport` to its candidate's, reporting how many it moved.

#### Scenario: A nordic piste published as ski
- **WHEN** the importer's repo holds a `ski` segment whose candidate is now `nordic`, and `refine` runs with the region's candidates
- **THEN** the segment's record is rewritten with `sport` `nordic`, every other field kept
