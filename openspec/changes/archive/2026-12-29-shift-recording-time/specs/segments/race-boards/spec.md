# Spec Delta

## ADDED Requirements

### Requirement: A moved recording is no finish
An activity whose start was moved to another moment (`feed/time-correction`), and a combined activity holding one, SHALL NOT be a finish in any race, whichever way it was moved. Correcting the time zone alone SHALL NOT matter. Restoring the recorded time SHALL let it count again.

#### Scenario: Moved into the window
- **WHEN** theo moves last month's ride of the full course to 7:12 AM on race day
- **THEN** it isn't a finish, and his results choice shows nothing for it

#### Scenario: Only the time zone
- **WHEN** theo's finish started inside the window and he corrects only its time zone
- **THEN** it is still a finish

### Requirement: The athlete is told why it doesn't count
When a viewer's own activity would be a finish but for its moved start, the race board SHALL tell them, and no one else, that a ride whose time was changed doesn't count. Edit activity SHALL say, once the start is changed, that race results leave the activity out.

#### Scenario: Wrong clock on race day
- **WHEN** theo raced with a bike computer an hour off, and corrects it
- **THEN** the board tells him why his ride isn't in the results, and other racers see nothing about it
