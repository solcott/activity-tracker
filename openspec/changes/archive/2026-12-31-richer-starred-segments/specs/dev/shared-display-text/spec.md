# dev/shared-display-text

## MODIFIED Requirements

### Requirement: The starred list reads the same in both UIs
A starred segment's type (a ski lift, a ski run, or its sport group), its length in the viewer's units, its best time with the words under it, whether a star opens its segment, whether its unstar can be used, the notice that the session must sign in again, and whether the empty message shows SHALL be decided by shared code that both UIs ask.

#### Scenario: A ski run
- **WHEN** a metric athlete has starred a 1.2 km alpine run
- **THEN** both UIs read "Ski run" and "1.20 km" under its name

#### Scenario: A star whose segment is gone
- **WHEN** a star's segment is no longer available
- **THEN** neither UI opens anything when it is tapped, and both offer its unstar
