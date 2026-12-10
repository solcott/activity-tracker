## MODIFIED Requirements

### Requirement: Starred rows read as place rows
Each star in the starred list SHALL be drawn as a place row in one card: its segment's rating swatch, its current name, a muted line of its sport groups, with its status after them only while it is proposed, a duplicate or archived, its length trailing, the number over its unit, and the star. A star whose segment is gone SHALL show no swatch and no length, and keep its wording.

#### Scenario: A ride segment
- **WHEN** an athlete using kilometres has starred an active 2.10 km ride and run segment rated Intermediate
- **THEN** its row shows the blue swatch, its name over "Ride, Run", "2.10 km" trailing and the filled star

#### Scenario: An archived segment
- **WHEN** an athlete has starred an archived ride segment
- **THEN** its row's line reads "Ride · Archived"
