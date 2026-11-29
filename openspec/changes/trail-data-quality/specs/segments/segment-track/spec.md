# Spec Delta

## MODIFIED Requirements

### Requirement: The AppView keeps segment tracks only while matching is on
The AppView SHALL use segment track data only for purposes turned on: efforts, candidate riders and line fit (`segments/trail-data-quality`) while segment matching is on, pairs while grouping isn't Off, nothing while both are off. When a purpose goes off, it SHALL drop what it derived for that purpose. When both are off, or the `self` space or account is deleted, it SHALL drop everything it holds from their tracks.

#### Scenario: Matching turned off
- **WHEN** an athlete whose grouping is Off turns matching off
- **THEN** once the AppView indexes the new setting, it holds nothing from their segment tracks, even before the deletes reach it

#### Scenario: Matching off, grouping on
- **WHEN** an athlete who chose Anyone grouping turns matching off
- **THEN** once the AppView indexes the new setting, it holds and serves none of their efforts and no rider records, and it still pairs their activities

#### Scenario: Grouping off, matching on
- **WHEN** an athlete with matching on chooses grouping Off
- **THEN** once the AppView indexes the choice, it holds none of their pairs, and their efforts stay

#### Scenario: Stray track
- **WHEN** an athlete's `self` space holds a segment track while their settings say matching is off and grouping is Off
- **THEN** the AppView doesn't read or use it

#### Scenario: Efforts dropped with the tracks
- **WHEN** an athlete with efforts on several segments turns matching off
- **THEN** once the AppView indexes the new setting, it holds and serves none of those efforts

#### Scenario: Candidate riders dropped with the tracks
- **WHEN** an athlete counted as a rider of several staged candidates turns matching off
- **THEN** once the AppView indexes the new setting, it holds no record that they rode any of them

#### Scenario: Line fit dropped with the tracks
- **WHEN** an athlete whose efforts count toward several imported segments' fit turns matching off
- **THEN** once the AppView indexes the new setting, it holds none of their distances, and those segments' fits are recomputed without them
