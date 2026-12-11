# sites/site-moves Specification

## Purpose

Moving existing `feed.diveSite` records to `feed.site` without losing their names, proposals, visits, regulars, embeds or links, and keeping old site URIs and the dive-named queries working while released apps still use them.

## Requirements

### Requirement: A move rewrites a dive site under the same rkey
A move SHALL be one `applyWrites` in the site's creator's repo that creates a `feed.site` of kind `dive` with the dive site's name, centre, radius, source, licence, attribution and source activity, and deletes the `feed.diveSite`, both under the dive site's rkey, the create first.

#### Scenario: Importer site moved
- **WHEN** the importer moves its dive site keyed `osm-node-123`
- **THEN** its repo holds a `feed.site` under `osm-node-123` and no `feed.diveSite` under it

### Requirement: The AppView keeps a moved site's history
When the AppView indexes a `feed.site` whose author and rkey match an indexed `feed.diveSite`, it SHALL treat it as a move. The site SHALL keep its status, first-indexed time, current name, name history, name proposals and their votes, visits, regulars and duplicate links under the new URI, and SHALL recompute visits only if its centre or radius changed.

#### Scenario: Active site moved
- **WHEN** an active dive site with 40 visits and an adopted name is moved
- **THEN** the new URI is active with the same 40 visits, the adopted name and its history

#### Scenario: Moved and resized
- **WHEN** a move also changes the radius from 100 m to 150 m
- **THEN** the site keeps its status and names, and its visits are recomputed

### Requirement: Deleting a moved dive site removes nothing
The delete of a `feed.diveSite` whose URI was moved SHALL remove nothing and make no handoff. The delete of one that wasn't moved SHALL follow `sites/site-records` and `sites/site-handoffs` as before.

#### Scenario: Delete after move
- **WHEN** the AppView indexes the delete half of a move
- **THEN** the site, its visits and names stay, and no handoff is kept

### Requirement: Old site URIs resolve to the moved site
Wherever the AppView takes a site URI (`feed.getSite` and the other site queries, name proposals, thread embeds, handoffs and link resolution), a moved `feed.diveSite` URI SHALL resolve to its `feed.site`, and views SHALL carry the new URI. Proposals and votes indexed under the old URI SHALL count for the new one.

#### Scenario: Old link
- **WHEN** a viewer opens a link to a moved dive site's old URI
- **THEN** the site page opens with the moved site's view, under its new URI

#### Scenario: Proposal naming the old URI
- **WHEN** a diver's proposal written before the move names the old URI
- **THEN** it counts as a proposal for the moved site

### Requirement: The importer moves its own sites
The importer's `move-sites` command SHALL move every `feed.diveSite` in its repo, in pages, and SHALL report how many it moved and how many it skipped because a `feed.site` already exists under their rkey. Running it again SHALL move nothing twice. After it, `publish-sites` and `handoff` SHALL write only `feed.site`.

#### Scenario: Re-run
- **WHEN** the operator runs `move-sites` a second time
- **THEN** it moves nothing and reports every site as already moved

### Requirement: The apps move the athlete's own sites
After sign-in, when the signed-in athlete's repo holds any `feed.diveSite`, the app SHALL queue one move per record through the outbox, once per record, without asking the athlete. A move that fails SHALL be retried as other outbox writes are, and SHALL never delete the `feed.diveSite` without creating the `feed.site`.

#### Scenario: Athlete with two sites
- **WHEN** alice, who created two dive sites with an older app, signs in on an updated app
- **THEN** both are queued as moves, and her repo then holds two `feed.site` records and no `feed.diveSite`

### Requirement: Dive-named queries stay served for released apps
The AppView SHALL keep serving `feed.getDiveSite`, `feed.searchDiveSites`, `feed.searchDiveSiteNames`, `feed.checkDiveSite`, `feed.getDiveSiteDives`, `feed.getDiveSiteRegulars`, `feed.getDiveSiteConditions`, `importer.checkDiveSites`, the activity view's `diveSite` and the `#diveSite` thread embed. They SHALL answer as their site-named successors do, for kind `dive` only, until a later change removes them.

#### Scenario: Older app searches an area
- **WHEN** an older app calls `feed.searchDiveSites` for a bay holding a moved active dive site
- **THEN** it gets that site, as `feed.searchSites` would for kind `dive`

### Requirement: Unmoved dive sites keep working
A `feed.diveSite` that is never moved SHALL stay indexed and served as a site of kind `dive`, with every site rule applying to it.

#### Scenario: Athlete never returns
- **WHEN** an athlete who created an active dive site never signs in again
- **THEN** their site stays active and listed, under its `feed.diveSite` URI

### Requirement: A moved site never duplicates itself
The duplicate check for a moved site SHALL leave out the `feed.diveSite` it was moved from, and the moved site SHALL keep the status it had.

#### Scenario: Move indexed before the delete
- **WHEN** the AppView indexes the `feed.site` half of a move while the `feed.diveSite` is still indexed at the same centre
- **THEN** the moved site isn't marked a duplicate of it
