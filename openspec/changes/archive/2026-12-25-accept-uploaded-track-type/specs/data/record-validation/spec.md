# Spec Delta

## ADDED Requirements

### Requirement: A blob field accepts the type the PDS stores
The lexicon of every blob the app uploads SHALL accept each type a PDS may report for it, including the type a PDS works out from the bytes rather than the one the app sent. A record naming a blob by the type its PDS stored SHALL NOT be refused for that type.

#### Scenario: GPS track on a PDS that reads the bytes
- **WHEN** the app uploads an activity's GPX track and the PDS stores it as `application/xml`
- **THEN** the track's record passes its check and is published

#### Scenario: GPS track on a PDS that keeps the sent type
- **WHEN** the app uploads an activity's GPX track and the PDS stores it as `application/gpx+xml`
- **THEN** the track's record passes its check and is published

#### Scenario: A type the field doesn't allow
- **WHEN** a track's record names a blob stored as `image/png`
- **THEN** the record is refused, and the log names the field and the types it accepts
