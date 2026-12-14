# Spec Delta

## ADDED Requirements

### Requirement: A section's segments run downstream only
The importer SHALL publish each segment on a `river` path with `oneWay: true`, drawn in the path's downstream direction. The apps SHALL name a one-way `paddle` segment's direction "Downstream only" wherever a one-way direction is named, in place of "Downhill only" or a compass heading.

#### Scenario: Segment in a canyon
- **WHEN** the importer publishes Westwater Canyon's segments
- **THEN** each is one-way, drawn from upstream to downstream

#### Scenario: Segment group row
- **WHEN** browse lists a segment group whose paddle members are one-way
- **THEN** its row says "Downstream only" for paddle
