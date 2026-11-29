# Spec Delta

## MODIFIED Requirements

### Requirement: A path holds its trail attributes
Each path in the paths file SHALL hold its trail attributes when any are known, combined over every way or feature of the path across all its sport groups, by the rules of `segments/trail-attributes`. When a path's line is split into pieces, its attributes SHALL cover the whole path. A path that `extract` keeps as an OSM path in place of an agency path that follows it SHALL hold attributes combined from both, by the precedence of `segments/trail-attributes`. A road path SHALL hold attributes too. The paths file header SHALL name a format version newer than any without trail attributes, and `publish-paths` SHALL refuse any other version. A path `publish-paths` publishes SHALL hold its file entry's attributes in `trail` when it has any.

#### Scenario: Trail path attributes
- **WHEN** extract writes the trail path "Long Trail", whose ways are tagged `sac_scale=mountain_hiking` along 60% of it and `hiking` along the rest
- **THEN** its entry holds `sacScale: mountain_hiking`

#### Scenario: OSM path filled in from agency
- **WHEN** extract keeps an OSM path that has no trail class in place of a Forest Service path of trail class 3 that follows it
- **THEN** the OSM path's entry holds trail class 3

#### Scenario: Land manager's dog rule over OSM's
- **WHEN** extract keeps the OSM path "Oak Vista Trail", tagged `dog=yes`, in place of the Draper City path of the same trail, whose dog rule is on leash
- **THEN** the OSM path's entry holds `dog: leashed`, with `local` as its source

#### Scenario: Older paths file refused
- **WHEN** `publish-paths` is given a paths file written before paths held trail attributes
- **THEN** it refuses the file, naming its version and the version it reads
