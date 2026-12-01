## MODIFIED Requirements

### Requirement: An imported segment lies only on the paths it nearly all follows

A segment in the segment importer's repo SHALL lie on a path only when the stretches of its line that follow the path add up to at least 90% of its length, so an imported segment is listed on the trail it was cut from and on trails sharing its tread, not on trails it only crosses or runs along for part of its length. The one exception is a path that names its features (see "An imported segment lies on the imported path that names its features").

#### Scenario: Imported segment along part of another trail
- **WHEN** the importer's 5 km Bonneville Shoreline segment follows Clarks for 2 km
- **THEN** it lies on Bonneville Shoreline and not on Clarks

## ADDED Requirements

### Requirement: An imported segment lies on the imported path that names its features
A segment in the segment importer's repo SHALL also lie on a path in that repo when all of these hold:
- the segment names at least one mapped feature (`features`);
- every feature it names is among the path's `features`;
- the path is open to the segment's sport group;
- the segment follows the path as far as any segment must (a quarter of its length or 1 km, whichever is shorter).

It SHALL lie on its other paths by the 90% rule. This SHALL be recomputed whenever the segment or the path is indexed, as path membership is.

#### Scenario: Cut from a folded trail
- **WHEN** the importer's "Rush: Gas Line (Bike Trail) ↔ Canyon Hollow" names `us-ut-draper:TC_41`, the Rush Trail path names `us-ut-draper:TC_41` among its features, and 89% of the segment lies within 5 m of Rush Trail's line
- **THEN** the segment lies on Rush Trail

#### Scenario: A feature the path only touches
- **WHEN** a path names a Draper feature that the segment's line follows for 100 m of its 2 km, along another path
- **THEN** the segment doesn't lie on that path by its features

#### Scenario: A rider's segment
- **WHEN** a rider's segment follows Rush Trail for 85% of its length
- **THEN** it lies on Rush Trail by the quarter-length rule, as before, and features don't apply to it

#### Scenario: A segment with no features
- **WHEN** an imported OSM segment names no features and follows a path for 89% of its length
- **THEN** it doesn't lie on that path
