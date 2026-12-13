# Segment importer

Turns public trail data (OpenStreetMap and US agency datasets) into candidate segments (`openspec/specs/segments/trail-candidates`), offline. It is a command-line tool, separate from the AppView, which stays an indexer. Each candidate is a line that could become a `feed.segment`: a whole named trail or route, a whole trail OSM maps as named sections, or a stretch of one between junctions, for one sport group, in each direction the trail may be travelled. `stage` uploads them to the AppView and `publish` turns them into segments (below).

## Importing a region

A region with a preset in `scripts/segment-regions/` imports with one command, which downloads its inputs and then extracts, stages, publishes and refines it:

```bash
scripts/segment-import.sh us-utah --all
```

A preset is a small shell file: `GEOFABRIK` (the extract's path under [Geofabrik](https://download.geofabrik.de/), its folder and name, without `-latest.osm.pbf`: `north-america/us/utah/utah`), `BBOX` (west south east north), `AGENCIES` (which of `usfs`, `nps` and `blm` cover the region) and `REGION_LANG`. Adding a region is adding one. `scripts/segment-fetch.sh <region>` does just the downloads, into `build/segment-import/<region>/`: the extract (again only when Geofabrik's is newer), cut down with osmium to `<region>-trails.osm.pbf`, and each agency's trails touching the box (the `ogr2ogr` commands below) as `<kind>.geojsonl`, re-fetched every run. Each file is moved into place only once complete, and the run prints each one's size and feature count, warning when an agency gave none: a service outage often answers with no features rather than an error. It needs `curl`, `osmium` and `ogr2ogr` (`brew install osmium-tool gdal`). The box takes in agency trails across the border whole, so a state's import holds slivers of its neighbours'.

`scripts/segment-import.sh <region> <file.osm.pbf> [--agency <kind>=<file>]... [--lang <code>]` still runs on files you give it.

## Extract

```bash
./gradlew :server-segment-importer:run --args="extract path/to/region-latest.osm.pbf --agency usfs=build/usfs-vt.geojsonl --region us-vermont --out build/us-vermont.ndjson"
```

Relative paths resolve from the repository root. The inputs are an OpenStreetMap `.osm.pbf` extract, such as one region from [Geofabrik](https://download.geofabrik.de/), and any number of agency trail datasets for the same region (below), each named with its kind; at least one input is needed. Every source for a region goes into one file, so the region is staged as one run and duplicates across sources are resolved first: an agency candidate wins over an OSM one it duplicates. The region id is lower-case letters, digits and dashes, and names the region in every candidate. `--lang` gives the region's language as a two-letter ISO 639-1 code (`en` unless given). It picks the generic words candidate names drop from the end of each source name, so "Gas Line Trail: Lower Corner Canyon Trail to Hoof N Boot Path" becomes "Gas Line: Lower Corner Canyon → Hoof N Boot". Only English has a list so far: a region in any other language keeps its names as the source has them, and the run says so. Extracting needs no network access.

The output is NDJSON:

- a header line with `region`, `extractTimestamp` (the OSM extract's replication timestamp, when its header has one) and `importerVersion` (11: candidates name their dataset and the mapped features they lie along; files of any other version are refused, so re-extract them);
- one line per candidate, sorted by `id`, with `region`, `sport`, `name`, `line` (a precision-6 encoded polyline, as `feed.segment` stores it, within 1 m of the trail, coarser only as far as it needs to be to fit a record), `lengthMeters`, `source`, `license`, and then either `osmWays` (the OSM ways it follows, in its direction of travel; `source` `osm`, `license` `ODbL-1.0`) or `attribution` and `agencyFeatures` (the agency's name and the `<kind>:<feature key>`s it follows; `source` `agency`, `license` `CC0-1.0`), and `trail`, its trail attributes, when its ways say anything (below).

An OSM candidate's id stays the same while it follows the same ways between the same end nodes, and an agency candidate's while it follows the same features between the same ends (to about a metre), so re-extracting newer data keeps the ids of unchanged trails. The run prints how many candidates each sport group got, how many OSM candidates of each group it left out along agency closures (below), and how many agency features it skipped for having no feature id or no line:

```
Wrote 2554 candidates for us-vermont to build/us-vermont.ndjson: 876 hike, 398 ride, 876 run, 404 ski
Left out 12 ride candidates along agency closures
```

## Joining and cutting trails

Some rules decide how ways become trails and how trails become candidates (segments/trail-candidates):

- **Name variants join.** Ways join when their names match once generic words are dropped (below), so a stretch tagged `Canyon Hollow` in the middle of `Canyon Hollow Trail` is part of it. The trail is named after its longest way.
- **Short shared tread joins.** A trail that meets roads or other trails, follows them for up to 200 m and leaves them, as Canyon Hollow does along the service road Lower Corner Canyon Trail, continues along them: along the shortest chain of connected ways to the next part of the trail, however many ways that takes. Its candidates follow, and their ids name, those ways too. This only happens where no way of the trail's own name continues, and never across a way that is private, closed to the sport group, steps or a motorway. A route relation likewise keeps a single road member of up to 200 m between two of its trail ways.
- **Roads that carry the trail's number join further.** When every way in the chain lists one of the trail's refs (its `ref` tag, split at `;`), and the trail's ways at both ends carry that ref, the chain may be up to 1 km long, or `--ref-bridge-m` meters (`REF_BRIDGE_M` for `scripts/segment-import.sh`). So Little Cottonwood Creek Trail (`ref=1001`) crosses Wasatch Resort on Granite Cliffs Road and Power Plant Lane, both `ref=NF 87672;1001`, 219 m in all. Only named roads are read, so a gap over an unnamed road stays a gap.
- **Relations lose another trail at their ends.** A route relation that runs onto another named trail at either end, such as OSM's "Clarks Trail" route onto Ann's Trail, loses those ways, as long as a way of its own name or family remains. A route made only of differently named ways keeps all of them.
- **A covering relation names the trail.** A named trail whose ways are exactly a route relation's goes by the relation's name: Clarks' `Clarks Trail - Bikes Uphill Only Section` ways give run and hike candidates named `Clarks`, like the route's ride candidate.
- **Trails are cut where their direction changes.** A trail whose permitted directions change along it, such as the Bonneville Shoreline route over the bike-uphill-only Clarks, gives no whole-trail candidate. Instead, each run of one direction gives its own candidate and stretches.
- **Every sport group cuts at the same places.** Stretches between junctions are joined until each reaches the largest minimum length of the sport groups all the trail's ways are open to (500 m when rides are allowed), so ride, run and hike stretches share their lines and show as one row.

## Parent trails

OSM often maps a known trail as a chain of sections with names of their own and no route relation over them, such as Corner Canyon's Rush descent: `Rush Trail - Tom Sawyer Section`, `Rush Trail - 2112 Section`, `Rush Trail - Limelight Section` and a way named just `Rush Trail`. Ways named `<Parent>` or `<Parent> - <Section>` form a family per sport group. Besides each name's own trail, every path through the family's ways joined at their ends, in a direction the ways allow and crossing at least two names, is a parent trail named `<Parent>` (its candidates' names drop their generic words, below):

- Where the family forks, each path is its own parent trail, named after its first section on no other path: `Rush › Exit Stage Left` and `Rush › Through the Trees Trail`. A path whose sections are all on other paths too, such as an entry that joins partway down, is named after its first section instead: `Rush from Mystic Rhythms`. A family keeps at most 4 parent trails per sport group, counting a path and its reverse as one, or only its longest when it has more.
- Ways join only at their ends, so a way that meets the family in the middle of a section, such as a feeder into Limelight, is on no parent trail.
- A parent trail gives its whole candidate and, where a named trail or road from outside the family meets it between two differently named sections, a span from its start to that junction and one from the junction to its end. Riders start and stop runs at those crossings: Rush is mostly ridden from Tom Sawyer to where Canyon Hollow Trail meets the top of Dreamline, which gives `Rush › Exit Stage Left → Canyon Hollow`. A span is named `<trail> → <junction>` or `<trail> from <junction>` in its direction of travel, after its own parent trail when it follows a way no other parent trail of the family does, and else after the family, so a span every branch shares, such as `Rush from Canyon Hollow`, is one candidate. A junction is named after its way's family, so `Bonneville Shoreline Trail - Draper Section` reads `Bonneville Shoreline`. A span of a single section is left out, and a parent trail gives no other stretches: those are its sections' own. A section too short for a candidate of its own still counts as part of the parent.
- When candidates duplicate each other, a route relation's wins over a parent trail's, and a single section's whole trail wins over a parent trail that adds only a short piece to it.

## Names

A candidate's name is built from the names of the ways it follows and meets, each without one generic word of the region's language at its end (`extract --lang`, `en` unless given): Trail, Path, Foot Path, Footpath and Section in English. A `<Parent> - <Section>` name loses one from each side, a word before a parenthesised qualifier goes too, and a word stays when nothing but an article would be left, so `Trail` and `The Trail` keep theirs. Road and every other word stay. A whole trail is named after its trail, with its direction when it goes both ways (`Rattler (eastbound)`); a stretch after its trail and the places at its ends, `<trail>: <start> → <end>` (`Ghost Falls: Ghost Connector → Corner Canyon Road`), keeping an end's section (`Bonneville Shoreline - Draper: Rush - Dreamline → Aqueduct`), or `<trail> (part n)` when an end has no name. A language with no word list keeps every name as its source has it.

Agency datasets don't form families: their features already join at shared ends whatever their names.

## Agency trail data

US land agencies publish their trails in the public domain. The importer reads each dataset as a GeoJSON text sequence in WGS 84 (one feature per line), which [GDAL](https://gdal.org/)'s `ogr2ogr` makes from whatever the agency publishes (`brew install gdal`). Give `ogr2ogr` the region's bounding box (west south east north) with `-spat`, which keeps every feature that touches the box whole:

- **`usfs`**: the Forest Service's National Forest System trails, `TrailNFS_Publish`, from the [FSGeodata Clearinghouse](https://data.fs.usda.gov/geodata/edw/datasets.php) as a file geodatabase. `ogr2ogr` reads it straight from its URL, fetching only what the box needs:

  ```bash
  CPL_VSIL_CURL_ALLOWED_EXTENSIONS=.zip,.gdb,.gdbtable,.gdbtablx,.gdbindexes,.spx,.atx,.freelist ogr2ogr -f GeoJSONSeq -t_srs EPSG:4326 -spat -73.10 43.85 -72.85 44.05 -spat_srs EPSG:4326 build/usfs-vt.geojsonl /vsizip//vsicurl/https://data.fs.usda.gov/geodata/edw/edw_resources/fc/S_USA.TrailNFS_Publish.gdb.zip TrailNFS_Publish
  ```

  A downloaded copy works the same: pass the `.gdb.zip` (or the shapefile) instead of the URL. A use counts when its `_MANAGED`, `_ACCPT` or `_ACCPT_DISC` field holds a season; the features of one trail, split at mileposts, are keyed by `TRAIL_CN` and `BMP`.

- **`nps`**: the Park Service's public trails, from its `National_Park_Service_Trails` feature service. `ogr2ogr` pages through a query for the same box:

  ```bash
  ogr2ogr -f GeoJSONSeq -t_srs EPSG:4326 -spat -81.65 41.15 -81.50 41.30 -spat_srs EPSG:4326 build/nps-cuva.geojsonl "https://services2.arcgis.com/FiaPA4ga0iQKduv3/arcgis/rest/services/National_Park_Service_Trails/FeatureServer/0/query?where=1%3D1&outFields=*&geometry=-81.65,41.15,-81.50,41.30&geometryType=esriGeometryEnvelope&inSR=4326&outSR=4326&f=json"
  ```

  Its warnings about date fields are harmless: the importer reads no dates. A trail counts only while `TRLSTATUS` is `Existing` and `PUBLICDISPLAY` is `Public Map Display`, for the uses `TRLUSE` lists; features are keyed by `GEOMETRYID`.

- **`blm`**: the Bureau of Land Management's public managed trails, from its `BLM_Natl_GTLF_Public_Managed_Trails` feature service (layer 2), queried the same way:

  ```bash
  ogr2ogr -f GeoJSONSeq -t_srs EPSG:4326 -spat -109.75 38.45 -109.35 38.80 -spat_srs EPSG:4326 build/blm-moab.geojsonl "https://services1.arcgis.com/KbxwQRRfWyEYLgp4/arcgis/rest/services/BLM_Natl_GTLF_Public_Managed_Trails/FeatureServer/2/query?where=1%3D1&outFields=*&geometry=-109.75,38.45,-109.35,38.80&geometryType=esriGeometryEnvelope&inSR=4326&outSR=4326&f=json"
  ```

  A trail counts for the users its `PLAN_ALLOW_MODE_TRNSPRT` code names, read literally: bicycles for rides, hiking for runs and hikes, nordic skiing for skis, so a code for motor vehicles or horses alone (`MTC_ONLY`, `EQU_ONLY`, …) gives nothing. An `UNK` or empty code falls back to `PLAN_MODE_TRNSPRT` (Non-Motorized for rides, runs and hikes; Non-Mechanized for runs and hikes). A trail whose `PLAN_ACCESS_RSTRCT` is `All`, `Admin Only` or `Authorized/Permitted User Only` gives nothing. Features are keyed by `Original_GlobalID`.

Agency lines are joined where their ends or vertices lie within a metre of each other, across datasets, but never to OSM ways. Names written wholly in capitals (common in Forest Service and BLM data) are title-cased. Which fields mean what, and the values seen in the national data, are in the `segment-agency-import` and `segment-blm-import` OpenSpec changes' designs.

### Closures

Agency data also says where a sport is not allowed, and OSM candidates that would invite it there are left out. A feature closes a trail to a group when:

- **`usfs`**: that use's `_RESTRICTED` field is `01/01-12/31` and none of its `_MANAGED`, `_ACCPT` or `_ACCPT_DISC` fields holds a season (a wilderness trail with bikes restricted all year closes it to rides). A seasonal restriction closes nothing.
- **`blm`**: its `PLAN_ALLOW_MODE_TRNSPRT` code is known and not a `SNOW_` code, and leaves the group out of rides, runs and hikes (`EQU_HIK_ONLY` closes rides; `MTC_ONLY` closes all three), or its `PLAN_ACCESS_RSTRCT` is `All`, `Admin Only` or `Authorized/Permitted User Only` (closed to every group). An `UNK` or empty code closes nothing.
- **`nps`**: never. Its uses are free text, often `Unknown`.

Every feature with a key counts, named or not, including those that give no candidates. An OSM candidate is left out when, for at least 100 m of its line in all (sampled every 5 m), it lies within 15 m of an agency line closed to its group and not within 15 m of one open to it. So a crossing, a junction's approach or a trail running 30 m alongside doesn't count, a winter feature open to rides keeps a summer closure's ground open, and the same path's candidates for other groups stay. Agency candidates are never left out. Since only the datasets given to `extract` close anything, pass every agency dataset that covers the region. A candidate left out on a later run leaves staging with that run, but a segment already published from it stays.

BLM codes are read literally, so a mis-coded trail closes OSM's candidates along it. Moab's Slickrock Trail is coded `MTC_ONLY` (motorcycles only), so OSM's Slickrock rides, runs and hikes are all left out. Check the report's counts after each run.

## Mapped datasets

Cities, counties and states publish trail layers too, under licences that vary (segments/trail-datasets). Each one the importer reads has a mapping file, `scripts/segment-datasets/<id>.json`, instead of code: the id (lower-case letters, digits and hyphens, the file's own name, such as `us-ut-draper`), a title, the service it's fetched from with an optional `where` filter (an ArcGIS layer by its `url`, or a Socrata portal's dataset by its `host` and four-by-four `dataset` id, such as `{"type": "socrata", "host": "data.colorado.gov", "dataset": "hmjx-udkf"}`, its filter in SoQL), its licence, its attribution (at most 100 graphemes), its key and name fields, and value tables:

```json
{
  "id": "us-ut-draper",
  "service": {"type": "arcgis", "url": "https://services2.arcgis.com/.../Draper_City_Trails_view/FeatureServer/1", "where": "1=1"},
  "license": "CC-BY-4.0",
  "attribution": "Draper City GIS Division",
  "key": "ID",
  "name": "Name",
  "open": {"ride": {"BikesAllowed": ["Yes"]}, "run": {"HikingAllowed": ["Yes"]}, "hike": {"HikingAllowed": ["Yes"]}},
  "closed": {"ride": {"BikesAllowed": ["No"]}, "run": {"HikingAllowed": ["No"]}, "hike": {"HikingAllowed": ["No"]}},
  "attributes": {
    "difficulty": {"field": "Difficulty", "values": {"Easy": "easy", "Moderate": "moderate", "Difficult": "difficult", "Very Difficult": "very_difficult"}},
    "dog": {"field": "DogsAllowed", "values": {"No": "no", "On-Leash": "leashed", "Off-Leash": "yes"}},
    "operator": {"field": "Owner"}
  },
  "status": {"field": "Condition", "source": "Draper City", "values": {"Open": "open", "Closed": "closed", "Not City Maintained": "unknown"}, "intervalMinutes": 15}
}
```

- **`open`** and **`closed`**: per sport group, the field values that open a feature to it or close it, as agency closures do. A named feature is a trail for each group a value opens; a value neither table lists opens and closes nothing.
- **`require`** (optional): field values a feature must hold, every listed field, before any `open` table applies; `closed` tables apply regardless. UGRC's `{"Status": ["EXISTING"]}` keeps proposed, uncertain and unofficial trails out while its `CLOSED` rows still close OSM trails along them.
- **`exclude`** (optional): per field, what leaves a feature out of the run altogether, before anything else reads it, so it gives no trail, path, closure or unmatched value: `blank: true` for a missing or blank field, `containing` for text the field contains, ignoring case. UGRC's leaves out rows whose free-text `DataSource` names OSM, BLM, the Forest Service or Trailforks, or is blank (`{"DataSource": {"blank": true, "containing": ["OSM", "BLM", "USFS", ...]}}`), since those rows aren't UGRC's to license or duplicate agency data already imported. The run logs how many each dataset left out (`Left out 4 us-ut-ugrc features by their mapping`). Put the same filter in the service's `where` so the fetch skips those rows too; `exclude` still holds when a file was fetched another way. Recount the field's values before an import (`groupByFieldsForStatistics` on the layer's query) in case the publisher adds a source spelling.
- **`attributes`**: `surface`, `difficulty` (`easy`, `moderate`, `difficult`, `very_difficult`), `dog`, `horse` and `wheelchair` map field values to the attribute's own values; `operator` and `website` name a field read as written, and `width` a field holding a number in the `unit` it names (`m`, the default, `cm` or `ft`: `{"field": "width_ft", "unit": "ft"}`). A value the table doesn't list, or a blank, gives nothing, and the run logs each mapped field's unmatched values with counts (`Unmatched us-ut-draper DogsAllowed values: Seasonal (1)`), so a dataset that changes its values shows up. Their source is `local`, credited by the attribution. A dataset's misspelt values go in the table beside the right ones (`"Beginer": "easy"`).
- **Difficulty per sport group**: where a dataset rates bikes and hikers apart, `difficulty` takes `fields` instead of `field`, a field per sport group sharing one table: `{"fields": {"ride": "BikeDifficulty", "run": "HikeDifficulty", "hike": "HikeDifficulty"}, "values": {...}}`. A group it doesn't name gets no difficulty, and a path keeps one only where every one of its sport groups is rated the same (an unrated group gives the path none). No other attribute may read a field per group.
- **`status`** (optional): a live field saying whether each feature is open right now (segments/official-trail-status): who sets it (`source`, at most 100 graphemes, shown as "Closed by Draper City"), its values' table to `open`, `closed` or `unknown`, and how often the AppView reads it (`intervalMinutes`, 5 to 1440). The importer only checks it; the AppView polls it (`TRAIL_DATASETS_DIR`). An unlisted value or a blank is `unknown`, never shown as closed.
- **`editDate`** (optional): the field holding each feature's last edit, for the run's freshness report (below): epoch milliseconds or seconds, an ISO-8601 instant, or a date with an optional time (`2026-03-01`, `2026/03/01 10:00:00`), read as UTC; values it can't read are left out.
- **`media`**, **`description`** and **`photo`** (optional; segments/path-media): with `"media": true`, set only when the dataset's licence covers its text and photos (Draper's CC BY 4.0 item does), `description` names the field holding each feature's description and `photo` the field holding its photo's URL. Without `media` both are ignored; `media` naming neither is refused. A description has its HTML stripped, entities decoded and each line break made a paragraph, and is cut at a sentence end within 3,000 graphemes; a photo URL counts only when it is http(s). Each trail path takes the description and the photo of the features it runs along longest (each from the longest one that has it), credited to the dataset, and an OSM path that takes an agency path's place takes them too, still credited to the dataset while its line stays OSM's. `publish-paths` downloads the photo (http(s), 20 s, at most 20 MB), turns it upright by its EXIF orientation, scales it to 2000 px on its long side and re-encodes it as a JPEG of at most 2 MB with no metadata, then uploads it as a blob in the importer's repo; no record names where it came from. It uploads only a photo whose bytes changed (by CID), rewrites a path whose description or photo changed, removes what the file no longer has, keeps a published photo when a download fails, and lists each failed photo (`No photo for Oak Vista Trail: HTTP 404`).
- Field names match ignoring case, values ignoring case and surrounding spaces. A feature with a blank key is skipped and counted; candidates name its features `<id>:<key>`.

**The licence gate.** A mapping's licence must be `CC0-1.0`, `PDDL-1.0`, `public-domain` (US government works stated as public domain but not licensed), `CC-BY-4.0` or `ODC-By-1.0`. The fetch script refuses any other licence before it downloads anything, and `extract` refuses it again when it reads the mapping, so a hand-fetched file can't slip through. Share-alike (ODbL, CC BY-SA) and non-commercial licences are refused. A mapped dataset's candidates and paths carry its own licence and attribution, keeping `source` `agency`.

Give a mapped dataset to `extract` with `--dataset <mapping.json>=<file.geojsonl>`, beside or instead of `--agency`, as many as cover the region:

```bash
./gradlew :server-segment-importer:run --args="extract server/segment-importer/src/test/resources/trails.osm.pbf --dataset server/segment-importer/src/test/resources/datasets/test-draper.json=server/segment-importer/src/test/resources/draper-trails.geojsonl --region test-region --out build/draper-test.ndjson"
```

**Precedence between datasets.** When two datasets' candidates of one sport group and kind duplicate each other, the Forest Service's, Park Service's and BLM's win over a mapped dataset's, and mapped datasets win in the order they're given to `extract`, before the usual preferences (relation, whole trail, lower id). Their paths follow suit: an agency trail path that 90% follows a path of an earlier dataset, and that no OSM path covers, is dropped, and the earlier path is opened to its sport groups too. A preset lists its mapped datasets most specific first, so in `us-utah` Draper City's trails win over UGRC's statewide layer.

A preset lists its mapped datasets in `DATASETS`, and `scripts/segment-fetch.sh` fetches each into `build/segment-import/<region>/datasets/<id>.geojsonl`, keeping the features in the box that pass the mapping's filter. To write a new mapping, `scripts/segment-dataset-probe.sh <layer-url>` prints a layer's fields with their types and coded values, its feature count, geometry type and published licence and credit text. A Socrata dataset is read a page at a time (`SOCRATA_PAGE_SIZE`, 1,000 rows unless set) from its GeoJSON resource endpoint in row-id order, through the mapping's filter and the box; a link-only asset, which has no rows, stops the fetch. `scripts/segment-dataset-probe.sh <portal-host> <dataset-id>` (or a Socrata URL) prints a dataset's columns with their types, its line column, row count and last update, each small text column's values with counts, and its stated licence and attribution.

Colorado's preset (`us-colorado`) adds Jefferson County's open space trails (`us-co-jeffco-open-space`, public domain: uses, closures and difficulty from `user_type` and `trail_diff`) and Denver's trails (`us-co-denver-trails`, ODC-By 1.0: named Regional, Mountain, Minor and Neighborhood trails, with surface, width and operator). COTREX, the state's own layer, states no licence and stays out, as does CPW's State Parks trails entry, which is only a link; the preset's comment says why.

## Quality report

Each `extract` also writes `<out>-quality.json` beside the candidates file (`build/us-utah-quality.json` for `build/us-utah.ndjson`; segments/trail-data-quality) and logs one line per dataset (`Quality us-ut-draper: 180 features; surface 95%, dog 100%; edited 2026-10-02; 4 sparse, 2 spikes, 7 missed junctions`). Each candidate names its `dataset`: `osm`, `usfs`, `nps`, `blm` or a mapping's id. The candidates file is at `importerVersion` 12. For each dataset in the run the report holds:

- **Completeness:** how many trail features it read (OSM ways open to a sport group, or a dataset's features, its parts counted once) and how many gave each trail detail, listing every detail a mapping maps even when none gave it.
- **Freshness:** the layer's last edit from `datasets/<id>.meta.json` beside its file, which the fetch script saves from an ArcGIS layer's `editingInfo.lastEditDate`; the median of a mapping's `editDate` field; and for OSM the median timestamp of its trail ways from the extract, which Geofabrik's public extracts keep. A dataset with none is unknown.
- **Suspect lines:** lines over 500 m with fewer than 10 points per km; lines turning back by more than 150° between points under 20 m apart; and line ends that join nothing and stop 1 to 10 m short of another trail line of the run, heading for it (an end running alongside another line, as two maps of one tread do, isn't counted).
- **Agreement:** where a dataset's lines share tread with OSM's (the shared-tread test of trail attributes) and both give a detail, the dataset's shared metres and those where the two values are equal, each stretch counted once whichever sport groups follow it.

The run also logs one line counting its lap tracks (`Tracks osm: 8 track ways gave 5 candidates; skipped 1 areas, 1 indoor, 1 unclosed, 1 unnamed outside any named venue`): the OSM ways tagged as tracks, the candidates they gave, and the ways left out as an area or building, indoors, not closed, or unnamed in no named stadium, sports centre, school, college or university. The report file has no field for them.

`stage` sends the report beside its file with the run's finish, and the AppView keeps each region's latest for the admin site's Datasets view; a file staged without one leaves the region's earlier report in place, and the AppView refuses one over 256 KB, which the run prints. Quality is never written to a record.


```bash
./gradlew :server-segment-importer:run --args="publish --region us-vermont"
./gradlew :server-segment-importer:run --args="publish --region us-utah --all build/segment-import/us-utah.ndjson"
```

`publish` writes a `feed.segment` in the service account's repo, keyed by candidate id, for each of the region's ridden candidates (those `SEGMENT_CANDIDATE_RIDERS` athletes have ridden) that duplicates no live segment. With `--all` and the region's staged candidates file, it takes every candidate in the file instead, ridden or not, still leaving out duplicates and candidates the region's current run doesn't stage; a file of another region is refused. The AppView makes the importer's segments `active` as it indexes them, so they're searchable by everyone and never archived for lack of riders. It never rewrites a segment it published, and stops at the first failed call; running again carries on.

## Refine

Publishing never rewrites a segment, so segments published from older files keep their lines. `refine` takes the candidates file of a fresh `extract` and gives each segment the importer already published under one of its candidate ids that candidate's line, when the two are the same path: within 6 m of each other all along (their Hausdorff distance on points every 2 m), which a 5 m line and a 1 m line of one unchanged trail always are. It also gives each one its candidate's name when the two differ, even when the trail moved, so shorter names and trails renamed in OSM reach published segments; each rename is reported with its old and new name. Only `line` and `name` change, in one write; every other field stays as stored, and the AppView recomputes the segment's efforts. A trail that moved further keeps its line, and is reported. Running it again with the same file writes nothing. `scripts/segment-import.sh` runs it after `publish`:

```bash
./gradlew :server-segment-importer:run --args="refine build/us-vermont.ndjson"
```

## Trail attributes

Each candidate and path holds what its source data says about the trail (segments/trail-attributes), in one small vocabulary: surface shares, smoothness, the SAC, MTB, IMBA, uphill and piste scales, piste grooming, an agency's trail class, visibility, typical width and grade, lit, dogs, horses, wheelchair access, season or open dates, operator and website. OSM ways are read from their tags (`surface`, else `tracktype`; `sac_scale`; `mtb:scale` by its leading digit; `width` in metres unless it names a unit; `opening_hours` only as one month or month-day range; `website` or `contact:website`, only an http(s) URL), and a way lacking `dog`, `horse`, `wheelchair`, `operator` or `website` takes the value its named route relations agree on. Agency ways keep their attribute fields as `agency:<field>` tags (Forest Service surface, class, tread width, grade, accessibility, pack and saddle use and the use's season; Park Service surface, class, seasonal and maintainer; BLM observed surface), coded prefixes such as `NAT -` ignored and `N/A`-like values giving nothing. Over a line, each attribute combines by its own rule, weighted by length: surfaces as whole-percent shares (under 5% dropped), difficulties (the specialist scales and a mapped dataset's plain `difficulty`) as the hardest along at least 50 m, width as the median, dogs as the strictest, horses as the most open, lit and wheelchair `yes` only along 90%, seasons only when every way agrees, operator and website from the longest coverage; an attribute needs ways covering a quarter of the line, except `dog: no` and `wheelchair: no`/`limited`. Where an OSM line and an agency or mapped-dataset line follow one tread (every 5 m piece within 15 m of the other's nearest line, for at least 50 m in a row), each stretch also counts the other source's facts before combining: the agency's or dataset's dog, horse, wheelchair and operator win, OSM's value wins for every other attribute, and either fills what the other lacks, the season taken whole from one side; `sources` names the source each value came from, and the run logs the trail metres shared per dataset. Geometry, names, ids, dedup and closures don't change. A path combines every way once, for its most open sport group, with the same shared tread, so an OSM path that takes an agency path's place holds the agency's facts by that precedence. `publish` writes a candidate's attributes on its segment as the AppView's check returns them; `refine` and `publish-paths` replace or remove them on records already published when they differ as values, and report how many they changed. The paths file is at `pathsVersion` 8.

## One-way and climbing trails

A candidate given in one direction only, because a trail is tagged `oneway` (or `oneway:bicycle` for rides) or is alpine, is marked `oneWay`, and `publish` writes `oneWay: true` on its segment (segments/segment-direction). The apps then say, for that sport group, "Uphill only", "Downhill only" or the compass direction. The AppView honours the flag only on this account's segments. With `--terrain <dir>` (the tiles `scripts/terrain-fetch.sh` writes, at zoom 12 unless `--terrain-zoom` says otherwise), `extract` names a whole two-way trail whose line clearly climbs "<trail> (uphill)" and "<trail> (downhill)", not by compass: a net climb of at least 15 m and 3% of its length, by terrain sampled and counted as the AppView counts it, where the tiles cover the whole line. `refine` brings published segments up to date, writing their `oneWay` and new names. With terrain, each candidate also gets a `climb`: its own line's clear climb or descent in its direction of travel, else its whole trail's, else, for a one-way piece, the one the longer one-way routes through it agree on, so a flat piece of a trail that descends overall, or a gentle section of a downhill trail system, reads "Downhill only" like the rest; `publish` writes it on the segment, `refine` updates it, and the AppView serves it only for this account's segments. `scripts/segment-import.sh` passes `--terrain build/terrain` when that folder holds tiles, and `scripts/segment-fetch.sh` (which the import runs for a preset region) fetches the tiles over the region's box first.

```bash
scripts/terrain-fetch.sh us-utah
./gradlew :server-segment-importer:run --args="extract utah-latest.osm.pbf --region us-utah --out build/us-utah.ndjson --terrain build/terrain"
```

## Paths

Segments are browsed by the trail or road they lie on (segments/segment-paths). With `--paths <file>`, `extract` also writes the region's paths: one per trail family (a trail's sections, such as "Rush Trail - 2112 Section", and its parent trails' branches join their family "Rush Trail", and same-named pieces that touch, such as a trail split at its forks, are one path), each way drawn once and open to its trails' sport groups (a footpath to run and hike only); and one per run of same-named OSM road ways joined end to end, for roads open to bikes or to people on foot (no motorways, nor roads closed to both), open to any sport. Roads give no candidates. A long trail stays one path, its line in up to 64 pieces that each fit a record. An agency trail that OSM also maps gives one path, OSM's: when 90% of the agency path follows one OSM trail path, by the same test segments are held to, only the OSM path is written, keeping its name, line and id, and opened to the agency path's sport groups too, so both sources' segments lie on it. The same holds when only 60% of the agency path follows the OSM path, along at least 150 m, if their names agree: once each is lowercased and stripped of accents, apostrophes, bracketed text and the region's generic words ("Trail", "Foot Path"…), every word of the shorter is in the longer, or in one of the OSM path's section names, so Draper's "Rattle Off" folds into OSM's "Rattle Off DH Trail" and its "Limelight Trail" into Rush Trail, whose family has a "Limelight" section. `extract` prints each fold made on names, with the share and metres followed, so a wrong merge shows. An agency path folded into a section's name puts its candidates in that section; one folded into the path's own name leaves them outside sections, like the parent trail's. A path's id hashes its kind, its name and the features at its two ends, so re-extracting keeps it.

`publish-paths` asks the AppView, a tile under 1 degree at a time, for every live segment's line and sport group (`importer.getSegmentLines`), and publishes as a `feed.path`, keyed by its id, each path in the file one of them lies on, by the AppView's own test (`PathOverlap`: each stretch counts only for the nearest paths open to its sport group, so a trail running parallel 20 m away doesn't take a neighbour's segments). So a trail gets its path once it has a segment, and a city street only once an athlete has made a segment on it. The importer's own segments are held to a stricter test: one lies on a path only when 90% of it follows the path, so it's listed on its own trail and on trails sharing its tread, not on a neighbour it overlaps for part of its length. The AppView applies the same test. The AppView also puts one of them on a path whose `features` name every mapped feature the segment names, once it follows the path as far as any segment must, so a segment cut from a trail OSM's path absorbed doesn't hang on metres of simplification; `publish-paths` doesn't see segments' features, so it still publishes a path only for segments that pass the geometric test. A published path whose name, line or sports changed in the file is rewritten under its key, Each path record names the regions whose files list it (`regions`): a path the file lists takes the file's region, one the region listed that the file no longer holds loses it, and a path is deleted once no region lists it, so a neighbouring region's paths are never touched. A path published before records named their regions is never deleted. `scripts/segment-import.sh` runs it last, on `build/segment-import/<region>-paths.ndjson`:

```bash
./gradlew :server-segment-importer:run --args="extract vermont-latest.osm.pbf --region us-vermont --out build/us-vermont.ndjson --paths build/us-vermont-paths.ndjson"
./gradlew :server-segment-importer:run --args="publish-paths build/us-vermont-paths.ndjson"
```

## Dive sites

```bash
./gradlew :server-segment-importer:run --args="extract-sites path/to/region-latest.osm.pbf --region eg-red-sea --out build/eg-red-sea-sites.ndjson"
./gradlew :server-segment-importer:run --args="publish-sites build/eg-red-sea-sites.ndjson"
```

`extract-sites` writes a region's named OpenStreetMap dive sites (nodes, and way or relation centroids, tagged `sport=scuba_diving` or `sport=free_diving`, but no shops, amenities, clubs, buildings, healthcare facilities or names with center, centre, platform, training, school or chamber; `openspec/specs/sites/site-import`) to a sites file, each of kind `dive`: a header line with `region`, `extractTimestamp` and `sitesVersion`, then one line per site with its `id` (`osm-node-<id>`, `osm-way-<id>` or `osm-relation-<id>`, so a re-extract keeps it), `name`, centre (`lat`, `lon` in degrees times 1e7), a `radius` sized by what it is (a mapped outline's extent plus 50 m, 100 to 500 m; 100 m for a wreck, 200 m for a reef or wall, else 150 m), `source` `osm` and `license` `ODbL-1.0`. It needs the whole extract: the trails-only cut `segment-fetch.sh` makes drops the sites.

With `--wrecks <noaa-wrecks.geojsonl>`, `extract-sites` also adds NOAA's charted wrecks (sites/site-import). `scripts/noaa-wrecks-fetch.sh "<west> <south> <east> <north>" <out>` fetches them from ENC Direct to GIS, the Office of Coast Survey's live chart layers (AWOIS, the older wreck database, is retired): each scale band's wreck points that have a chart name or a chart note, tagged with the band. A wreck becomes a dive site when it has a name, its chart name or a vessel named at the start of its note ("F/V Pacific Knight"), isn't an obstruction or always dry, and isn't charted deeper than `--wrecks-max-depth` (60 m unless given). Its radius follows its chart's scale (100 m harbour, 150 m approach, 300 m coastal, 500 m general), a wreck charted at several scales gives one site from its most detailed chart, its id is `noaa-<lat>_<lon>` from its position in degrees times 1e5, and it is `agency`, `CC0-1.0` and credited to NOAA. A wreck within 50 m of an OSM dive site in the extract is left to OSM; one within 2 km of an OSM dive site whose name agrees (vessel prefixes and "wreck" set aside) is left out and listed in `<sites>-wreck-review.tsv` for an operator to check. `scripts/segment-import.sh <region> --sites --wrecks` fetches them for a preset's `SITES_BBOX` (else `BBOX`) and uses its `WRECKS_MAX_DEPTH`.

`publish-sites` checks the file's sites with `importer.checkSites`, 500 of one kind to a call, and writes a `feed.site` of that kind in the service account's repo, keyed by site id, for each one no live (proposed or active) site of its kind lies within 50 m of. A site divers already placed wins, and is reported as a duplicate; a `feed.diveSite` it published before `move-sites` counts as published. It never rewrites, moves or deletes a site it published, so running it again, or on a newer file, writes only sites that are new; it stops at the first failed call, and running again carries on. `scripts/segment-import.sh <region> --sites` runs both after the segment steps, on a preset's whole download or the extract you give it, writing `build/segment-import/<region>-sites.ndjson`.

`move-sites` moves the service account's `feed.diveSite`s to `feed.site`s of kind dive under the same keys (sites/site-moves), each in one `applyWrites` that creates the site and then deletes the dive site, so the AppView keeps every visit, name and Regular under the new URI. A key that already holds a `feed.site` is left alone, so running it again moves nothing. Run it once, after deploying an AppView that reads `feed.site`.

## Handoffs

When an athlete deletes an active segment or dive site, or leaves Activity Tracker, the AppView keeps a handoff of it (`openspec/specs/segments/segment-handoffs`, `sites/site-handoffs`), so the trail or site others use stays on the map:

```bash
./gradlew :server-segment-importer:run --args="handoff"
```

`handoff` lists the pending handoffs with `importer.getHandoffs` (the AppView first links any that a live segment or site now covers) and writes each as a `feed.segment` or a `feed.site` of its kind in the service account's repo, keyed by its handoff id, with `source` `athlete`, `license` `CC0-1.0` and no attribution. The AppView makes the copy the old one's successor: its adopted names carry over, efforts and visits come back from stored segment tracks, and the old URI serves it. A handoff already written is never written again. Handoffs belong to no region, so `scripts/segment-import.sh <region> --handoff` runs it last, for all of them.

## Memory

The importer reads the file three times (relations, ways, then only the nodes trails use) and holds ids and coordinates in primitive arrays, so one region the size of a US state fits in a couple of GB of heap. For a large extract, shrink it first with [osmium](https://osmcode.org/osmium-tool/) (`brew install osmium-tool`) to the features the importer reads:

```bash
osmium tags-filter region-latest.osm.pbf w/highway w/piste:type w/aerialway r/route w/leisure=track,pumptrack,stadium,sports_centre wr/amenity=school,college,university r/leisure=stadium,sports_centre -o region-trails.osm.pbf
```

The importer's JVM gets the default heap, a quarter of the machine's memory; set `SEGMENT_IMPORTER_HEAP=6g` (read by the Gradle `run` task) to give it more.

## Test fixture

`src/test/resources/trails.osm` is a hand-written extract: a mountain-bike trail crossed by a named road, an unnamed side path, a private track, a sidewalk, a one-way descent, a hiking route over unnamed paths, and a one-way family of named sections that forks and rejoins, with a section shorter than any group's minimum and a feeder ending in the middle of a section, crossed by a named trail where its branches rejoin. `trails.osm.pbf` is built from it, and `ExtractTest` checks the importer's output on it against `expected-candidates.ndjson`. After editing `trails.osm`, rebuild the PBF and the expected output, then review both diffs:

```bash
osmium cat server/segment-importer/src/test/resources/trails.osm -o server/segment-importer/src/test/resources/trails.osm.pbf -O --output-header="osmosis_replication_timestamp=2026-10-01T00:00:00Z"
```

```bash
UPDATE_EXPECTED=1 ./gradlew :server-segment-importer:test --tests "*.ExtractTest"
```

`src/test/resources/tracks.osm` is the lap-track extract `ExtractTracksTest` reads: each track a regular polygon of its stated length (an unnamed running track drawn clockwise in Highland High School, a 2.1 km cycle circuit, an unnamed 140 m pump track in a sports park mapped as a multipolygon of two outer ways, a two-way kart raceway, a track mapped as an area, an indoor velodrome, a raceway that doesn't close and an unnamed track in no venue). After editing it, rebuild `tracks.osm.pbf` with the `osmium cat` command above, with `tracks` in place of `trails`.
