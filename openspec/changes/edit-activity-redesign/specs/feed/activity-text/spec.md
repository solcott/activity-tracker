## ADDED Requirements

### Requirement: A folded Title and description strip opens past a limit
Where an activity form folds the title and description into a strip, the strip SHALL open itself while either is past its limit and SHALL stay open until both fit, showing the counter in the error colour.

#### Scenario: Folded past the limit
- **WHEN** alice's description on Edit reaches 1,005 characters and she taps the Title and description strip to close it
- **THEN** the strip stays open, showing the counter in the error colour

#### Scenario: Back under the limit
- **WHEN** she shortens it to 1,000 characters
- **THEN** the strip can be closed again, and its summary shows the title and the description's start
