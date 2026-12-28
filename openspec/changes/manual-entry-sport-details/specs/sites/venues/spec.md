## ADDED Requirements

### Requirement: Add activity offers a Venue strip
Add activity SHALL show the Venue strip Edit activity has, for a sport some facility admits, with the athlete's venues, the Nearby row, None and the search, and no track-start suggestion. The Nearby row SHALL be offered whatever the entry's date, under the same rules for asking for and keeping the location.

#### Scenario: Yesterday's swim
- **WHEN** alice, who has swum at Northwest Aquatics 14 times, opens Venue on a pool swim dated yesterday
- **THEN** the strip lists Northwest Aquatics ("Pool · 14 sessions"), the Nearby row, None and Search venues, and no location is asked for

#### Scenario: Nothing kept
- **WHEN** alice taps Use my location, picks a pool near her and saves
- **THEN** neither the activity's records nor the outbox hold the location

#### Scenario: Another facility's sport
- **WHEN** alice picks a pool, then changes the sport to ice skating
- **THEN** Venue lists her rinks, and the pool isn't saved with the skate

## MODIFIED Requirements

### Requirement: The athlete's venues are listed to them alone
The AppView SHALL serve, to an activity's athlete alone, up to 10 live venues they have a venue visit at, at any visibility, that admit the activity's sport, each with their number of visits there, most first, and the track-start suggestion. Any other viewer SHALL be refused. For an activity not saved yet, it SHALL serve a signed-in athlete the same list of their own venues for the sport they name, with no suggestion.

#### Scenario: Another viewer
- **WHEN** bob asks for the venues of alice's swim
- **THEN** the AppView refuses

#### Scenario: Not saved yet
- **WHEN** alice asks for her venues for a pool swim, naming no activity
- **THEN** she is served her pools with her sessions at each, no climbing gym, and nothing of anyone else's

#### Scenario: Neither named
- **WHEN** a request names neither an activity nor a sport
- **THEN** the AppView refuses it as invalid
