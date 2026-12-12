# Spec Delta

## ADDED Requirements

### Requirement: NOAA charted wrecks fill in US dive sites
`extract-sites` SHALL, when given NOAA's charted wreck points (ENC Direct), add a dive site of kind `dive` for each named wreck that the filters keep, with `source` `agency`, `license` `CC0-1.0` (US public domain) and attribution "NOAA Office of Coast Survey, Electronic Navigational Charts".

#### Scenario: Named wreck OSM lacks
- **WHEN** NOAA charts a wreck named "Papoose" 3 km from any OSM dive site
- **THEN** the sites file holds a `dive` site named "Papoose" at its charted position, `agency`, credited to NOAA

### Requirement: A NOAA wreck is named by its chart name or a vessel in its note
A NOAA wreck SHALL take its chart name, or, when it has none, the vessel its chart note names first: a vessel prefix (F/V, M/V, S/V, S/S, R/V, T/V, USS, USCGC) followed by capitalised words, within the note's first 40 characters. A name in capitals SHALL be written in title case, its prefix kept. A wreck SHALL be dropped when its name is generic (unknown, wreck, obstruction, unidentified) or has fewer than three letters or digits (so "U-352" is kept and "P/C" dropped).

#### Scenario: Vessel in the note
- **WHEN** an unnamed wreck's note reads "The F/V BAILEY BAY was a 33' fiberglass fishing vessel"
- **THEN** its site is named "F/V Bailey Bay"

#### Scenario: Note names no vessel
- **WHEN** an unnamed wreck's note reads "Reported 1998"
- **THEN** it gives no site

#### Scenario: Generic chart name
- **WHEN** a wreck's chart name is "Unknown wreck"
- **THEN** it gives no site

### Requirement: Obstructions, dry wrecks and deep wrecks are dropped
`extract-sites` SHALL drop a NOAA feature that isn't a wreck (an obstruction), a wreck that stands always dry, and a wreck whose charted least depth is deeper than the region's depth limit: 60 m unless the region sets its own. A wreck with no charted depth SHALL be kept.

#### Scenario: Deeper than the default limit
- **WHEN** a named wreck's charted depth is 72 m and its region sets no limit
- **THEN** it gives no site

#### Scenario: Region with a deeper limit
- **WHEN** the same wreck is extracted for a region whose limit is 100 m
- **THEN** it gives a site

#### Scenario: Obstruction
- **WHEN** a named feature is an obstruction rather than a wreck
- **THEN** it gives no site

#### Scenario: No charted depth
- **WHEN** a named wreck has no charted depth
- **THEN** it gives a site

### Requirement: A NOAA wreck's radius follows its chart's scale
A NOAA wreck's radius SHALL widen as the most detailed chart that shows it grows coarser: 100 m on a harbour chart, 150 m on an approach chart, 300 m on a coastal chart and 500 m on a general chart. A wreck charted at several scales SHALL give one site, from its most detailed chart.

#### Scenario: Coastal chart only
- **WHEN** a named wreck is charted only on a coastal chart
- **THEN** its site has a 300 m radius

#### Scenario: Charted at two scales
- **WHEN** the same named wreck is on a general chart and, 120 m away, on a harbour chart
- **THEN** the sites file holds one site for it, at the harbour chart's position with a 100 m radius

### Requirement: NOAA wreck ids are stable
A NOAA wreck's id SHALL be derived only from its charted position, so re-extracting gives the same id while its chart position is unchanged.

#### Scenario: Renamed in a newer chart
- **WHEN** an operator extracts again after a newer chart renames a wreck at the same position
- **THEN** its site keeps its id

### Requirement: OSM dive sites take precedence over NOAA wrecks
`extract-sites` SHALL leave out a NOAA wreck within 50 m of an OSM dive site in the same extract, so only the OSM site is kept. Published NOAA wrecks SHALL pass the same publish check as any other site.

#### Scenario: Wreck OSM has
- **WHEN** NOAA charts a wreck 30 m from an OSM dive site
- **THEN** only the OSM site is in the file

### Requirement: A NOAA wreck near an OSM site of the same name is reported
`extract-sites` SHALL leave out, and list in a review report beside the sites file, a NOAA wreck more than 50 m and at most 2 km from an OSM dive site whose name agrees with it once vessel prefixes and words such as "wreck" are set aside. The report SHALL give both sites' ids, names and the distance between them.

#### Scenario: Same vessel, charted elsewhere
- **WHEN** NOAA charts "U-352" 400 m from an OSM dive site named "U-352 Wreck"
- **THEN** the NOAA wreck is not in the sites file, and the review report lists it with the OSM site and 400 m

#### Scenario: Different name nearby
- **WHEN** NOAA charts "Papoose" 400 m from an OSM dive site named "Aeolus"
- **THEN** the NOAA wreck is in the sites file and the report doesn't list it

### Requirement: Region presets opt in to NOAA wrecks
`scripts/segment-import.sh` SHALL fetch NOAA's charted wrecks in a preset region's sites box and pass them to `extract-sites` only when run with `--wrecks` alongside `--sites` or `--sites-only`, using the preset's depth limit when it sets one.

#### Scenario: Sites without wrecks
- **WHEN** an operator runs `scripts/segment-import.sh us-florida --sites`
- **THEN** no NOAA data is fetched and the sites file holds no NOAA wrecks

#### Scenario: Wrecks without sites
- **WHEN** an operator runs `scripts/segment-import.sh us-florida --wrecks` without `--sites` or `--sites-only`
- **THEN** the script stops with a usage error before fetching anything
