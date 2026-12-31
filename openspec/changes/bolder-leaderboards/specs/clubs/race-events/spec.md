# clubs/race-events

## MODIFIED Requirements

### Requirement: The race page's Course and Results cards
A race's event page SHALL show a Course card listing the segments in order with their lengths, each opening its segment, and a Results card with the first three listed as rows with gold medallions and no band, the viewer's own place, and All results opening the race board. While the race is upcoming, the Results card SHALL say results open when the race starts.

#### Scenario: Before the race
- **WHEN** a member opens the race while it is upcoming
- **THEN** the Course card lists the four segments, and the Results card says results open when the race starts

#### Scenario: Results
- **WHEN** a viewer listed 12th opens the race after it closed
- **THEN** the band reads Results, and the Results card shows the first three and their 12th place
