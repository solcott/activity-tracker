# segments/trail-data-quality Specification

## Purpose

Measures how good each imported trail dataset is, from riders' matched tracks, riders' corrections, overlap between sources and the data itself, so operators can judge which source to trust for what, without revealing any athlete's tracks, rides or votes.

## Requirements

### Requirement: Each imported line names its dataset
Each staged candidate SHALL name the dataset its line came from: `osm`, `usfs`, `nps`, `blm` or a mapped dataset's id. A segment the importer publishes from a candidate SHALL keep that dataset in the AppView after the candidate is no longer staged. Segments athletes create SHALL have no dataset and SHALL count toward no dataset's quality.

#### Scenario: Draper candidate
- **WHEN** the importer stages a candidate cut from the Draper City layer
- **THEN** the AppView records its dataset as `us-ut-draper`

#### Scenario: Published, then restaged
- **WHEN** a Draper candidate is published and a later run no longer stages it
- **THEN** its segment still counts toward `us-ut-draper`

#### Scenario: Athlete's segment
- **WHEN** an athlete creates a segment
- **THEN** it counts toward no dataset

### Requirement: Each match records how far the track ran from the line
When the AppView matches a segment track to an imported segment or staged candidate, it SHALL record the median distance from the track's points along the matched stretch to the line, in whole metres, with that effort or candidate ride. It SHALL never serve that distance for a single effort or ride.

#### Scenario: Close match
- **WHEN** a track's points along a matched Draper segment sit 1 to 4 m from its line, with a median of 2.4 m
- **THEN** the effort records 2 m

#### Scenario: Not served
- **WHEN** any viewer, the athlete included, opens the effort, the activity or the segment
- **THEN** nothing served holds that effort's distance

### Requirement: A line's fit is the median over its athletes
A line's fit SHALL be the median, over the distinct athletes with recorded distances on it, of each athlete's own median distance. It SHALL be shown only once at least `SEGMENT_ACTIVE_ATHLETES` distinct athletes give it. Below that the line SHALL have no fit, and nothing SHALL say how many athletes it has.

#### Scenario: Enough athletes
- **WHEN** five athletes rode a segment, with medians 2, 2, 3, 4 and 9 m, and `SEGMENT_ACTIVE_ATHLETES` is 3
- **THEN** its fit is 3 m

#### Scenario: Too few athletes
- **WHEN** two athletes rode a candidate and `SEGMENT_ACTIVE_ATHLETES` is 3
- **THEN** it has no fit, and nothing served or shown says that two athletes rode it

#### Scenario: One athlete rides often
- **WHEN** one athlete rode a segment 40 times, 8 m off each time, and four others once each, 2 m off
- **THEN** that athlete counts once, and the fit is 2 m

### Requirement: Fit follows the efforts it came from
When an effort or candidate ride is dropped, by any path that drops efforts or candidate riders, its distance SHALL be dropped with it and the line's fit recomputed. A line falling below the athlete threshold SHALL lose its fit.

#### Scenario: Matching turned off
- **WHEN** one of a segment's three athletes turns matching off and `SEGMENT_ACTIVE_ATHLETES` is 3
- **THEN** once the AppView indexes the setting, the segment has no fit

#### Scenario: Activity deleted
- **WHEN** an athlete deletes an activity with an effort on a segment
- **THEN** that effort's distance no longer counts toward the segment's fit

### Requirement: A dataset's fit is the median of its lines' fits
A dataset's fit SHALL be the median of the fits of its lines that have one, given with how many lines that is and how many of its lines have none. It SHALL be recomputed at least daily.

#### Scenario: Draper fit
- **WHEN** 40 Draper segments and candidates have a fit, with a median of 3 m, and 120 have none
- **THEN** Draper's fit is 3 m from 40 lines, with 120 unfitted

#### Scenario: No fitted line
- **WHEN** no line of a dataset has a fit
- **THEN** the dataset has no fit

### Requirement: A dataset's correction rate counts riders' adopted changes
For each trail detail, a dataset's correction rate SHALL be the share of its segments serving that detail from the importer whose value riders have since replaced with an adopted trail-detail suggestion of a different value. It SHALL be drawn only from adopted values, never from votes, voters or suggesters.

#### Scenario: Dog rule overturned
- **WHEN** 50 Draper segments gave `dog` from the importer and riders adopted a different `dog` value on 5
- **THEN** Draper's correction rate for `dog` is 10%

#### Scenario: Confirmed value
- **WHEN** riders adopt a suggestion equal to the importer's value
- **THEN** it doesn't count as a correction

### Requirement: An import reports agreement between overlapping datasets
For each pair of datasets in a run whose lines share tread, and each attribute both give, the run SHALL report the shared length and the share of it where they agree. Two values agree when they are equal after mapping to the attribute's own values.

#### Scenario: Draper and OSM disagree on dogs
- **WHEN** 30 km of Draper lines share tread with OSM ways that give `dog`, and they agree on 24 km
- **THEN** the run reports Draper and OSM agreeing on `dog` for 80% of 30 km

#### Scenario: Attribute only one gives
- **WHEN** OSM gives `mtb:scale` and Draper doesn't
- **THEN** no agreement is reported for `mtb:scale` between them

### Requirement: An import reports each dataset's completeness
For each dataset in a run, the run SHALL report how many features it read and, for each trail attribute it can give, the share of those features that gave a value.

#### Scenario: Draper surface
- **WHEN** 171 of Draper's 180 features give a mapped surface
- **THEN** the run reports Draper's surface completeness as 95% of 180

### Requirement: An import reports each dataset's freshness
For each dataset in a run, the run SHALL report the source layer's last edit date when its service gives one, and the median edit date of its features when the mapping names an edit date field. For OSM it SHALL report the median last-edit date of the ways it read. A dataset with neither SHALL be reported as unknown.

#### Scenario: Layer edit date
- **WHEN** Draper's layer reports its last edit on 2026-10-02
- **THEN** the run reports Draper last edited 2026-10-02

#### Scenario: Unknown
- **WHEN** a layer gives no edit date and its mapping names no edit date field
- **THEN** the run reports its freshness as unknown

### Requirement: An import counts each dataset's suspect lines
For each dataset in a run, the run SHALL count lines over 500 m with fewer than 10 points per km, lines that turn back by more than 150 degrees between points under 20 m apart, and line ends within 10 m of another line of any dataset in the run that don't join it.

#### Scenario: Spike
- **WHEN** a Draper line runs north, jumps 15 m east and back
- **THEN** the run counts it once as a spike for Draper

#### Scenario: Missed junction
- **WHEN** a Draper line ends 6 m short of an OSM way and doesn't join it
- **THEN** the run counts one missed junction for Draper

### Requirement: Quality is never in a record or served to athletes
No quality measure SHALL be written to any repo or space record. The AppView SHALL serve quality only to admins, through the admin site.

#### Scenario: Segment view
- **WHEN** any athlete opens a segment
- **THEN** the view holds no fit, correction rate or other quality measure
