# Spec Delta

## ADDED Requirements

### Requirement: Correcting a member rebuilds its combined activity
Correcting or filling in a figure of a recording that is a member of a combined activity SHALL change the member and rebuild the combined activity, as editing a manual entry does. Both SHALL change or neither SHALL.

#### Scenario: Treadmill warm-up
- **WHEN** alice corrects the treadmill half of a combined run from 3 to 3.5 km
- **THEN** that member shows 3.5 km and the combined run's distance is 0.5 km more

### Requirement: Recorded figures come before added ones
Where members overlap, a combined activity SHALL take a figure a device recorded before one its athlete added by hand, whichever member ranks first. It SHALL say which of its figures were edited or added, and SHALL NOT offer to restore them.

#### Scenario: Two devices, one with calories
- **WHEN** alice added 600 kcal to her bike computer's ride, then combines it with her watch's ride, which recorded 540
- **THEN** the combined ride shows 540 kcal, with nothing saying calories were added

#### Scenario: Only an added figure
- **WHEN** neither recording has calories but alice added 600 kcal to one
- **THEN** the combined ride shows 600 kcal and says they were added by hand
