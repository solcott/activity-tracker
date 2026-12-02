# Spec Delta

## ADDED Requirements

### Requirement: The batch screen shows a month grid
The batch screen SHALL show the same month grid as the batch form, read-only, with a mark on each day holding one of the batch's activities the viewer may see. Tapping two days SHALL show only the activities between them, and clearing the range SHALL show them all again. The grid SHALL mark only days of activities already loaded, and loading more SHALL add their marks.

#### Scenario: Bob's September
- **WHEN** a viewer opens Bob's batch and taps Sep 1 and Sep 30
- **THEN** the screen lists only Bob's September activities the viewer may see, and clearing the range lists the whole batch again
