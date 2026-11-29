# Spec Delta

## ADDED Requirements

### Requirement: UGRC rows other sources give are left out
Utah's UGRC trails (`us-ut-ugrc`) SHALL be fetched and read without any row whose `DataSource` names OpenStreetMap (`OSM`), the Bureau of Land Management (`BLM`), the Forest Service (`USFS`, `TrailNFS`, `Forest Service`, `National Forest`) or Trailforks, alone or among other sources, and without any row whose `DataSource` is blank. Such rows SHALL give no candidate, path or closure, even when a file holding them is given to extract.

#### Scenario: Row copied from OpenStreetMap
- **WHEN** a UGRC row has `DataSource` `OSM [MMP]`
- **THEN** it isn't fetched, so no candidate carries OSM's line under CC BY 4.0

#### Scenario: Row shared with the Forest Service
- **WHEN** a UGRC row has `DataSource` `OrbitalView, USFS`
- **THEN** it isn't fetched, and the Forest Service's own trail stands for it

#### Scenario: County row
- **WHEN** a UGRC row has `DataSource` `Emery County`, `Status` `EXISTING` and `DesignatedUses` `Multiuse`
- **THEN** it is a trail for `ride`, `run` and `hike`

#### Scenario: Unknown provenance
- **WHEN** a UGRC row has no `DataSource`
- **THEN** it isn't fetched

### Requirement: UGRC features qualify by status and designated use
A UGRC feature SHALL be a trail only when its `Status` is `EXISTING`: for `ride`, `run` and `hike` when its `DesignatedUses` is `Multiuse`, for `run` and `hike` when `Pedestrian`, and for `ride` when `Bike`. A feature whose `Status` is `CLOSED` SHALL close every group. Any other status, and a blank designated use, SHALL give no trail and close nothing.

#### Scenario: Bike path
- **WHEN** a UGRC feature has `Status` `EXISTING` and `DesignatedUses` `Bike`
- **THEN** it is a trail for `ride` only

#### Scenario: Unofficial trail
- **WHEN** a UGRC feature has `Status` `UNOFFICIAL`
- **THEN** it gives no candidate and closes nothing

### Requirement: UGRC fields give trail attributes
A UGRC feature SHALL count as `paved` when its `SurfaceType` is `Paved` and `dirt` when `Unpaved`, `horse: yes` when its `HorseAllowed` is `Yes` and `horse: no` when `No`, and operated by its `OwnerSteward` as written.

#### Scenario: Paved path with horses
- **WHEN** a UGRC feature has `SurfaceType` `Paved`, `HorseAllowed` `Yes` and `OwnerSteward` `Lehi`
- **THEN** it counts as 100% `paved`, `horse: yes` and operated by "Lehi"

#### Scenario: Blank horse access
- **WHEN** a UGRC feature has `HorseAllowed` blank
- **THEN** it gives no `horse` attribute

### Requirement: UGRC ratings give difficulty by sport group
A UGRC feature's `ride` candidates SHALL take their difficulty from `BikeDifficulty` and its `run` and `hike` candidates from `HikeDifficulty`: `Beginner` (and `Beginer`) as `easy`, `Intermediate` (and its misspellings in the layer) as `moderate`, `Advanced` as `difficult` and `Expert` as `very_difficult`. Other values give none.

#### Scenario: Separate ratings
- **WHEN** a UGRC feature "Precipice" has `BikeDifficulty` `Expert` and `HikeDifficulty` `Intermediate`
- **THEN** its `ride` candidate counts as `very_difficult` and its `hike` candidate as `moderate`

#### Scenario: Truncated value
- **WHEN** a UGRC feature has `BikeDifficulty` `nner`
- **THEN** its `ride` candidate has no difficulty

### Requirement: A preset's datasets take precedence in order
When two agency candidates of one sport group and kind duplicate each other, the importer SHALL keep the one from the dataset given first, before the existing order of preference. The Forest Service, Park Service and BLM SHALL come before every mapped dataset; mapped datasets SHALL keep the order their region preset lists them in.

#### Scenario: Draper over UGRC
- **WHEN** `us-utah` lists `us-ut-draper` before `us-ut-ugrc`, and both give `ride` candidates for the Oak Vista Trail that duplicate each other
- **THEN** only Draper's candidate is kept

#### Scenario: Forest Service over UGRC
- **WHEN** a UGRC candidate duplicates a Forest Service candidate in `us-utah`
- **THEN** only the Forest Service's candidate is kept
