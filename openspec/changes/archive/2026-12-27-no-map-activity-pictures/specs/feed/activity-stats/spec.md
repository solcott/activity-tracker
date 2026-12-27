## ADDED Requirements

### Requirement: Card figures for sports without a rate
A feed card for a sport without a pace or speed SHALL show the first three it has of: distance when above zero, time, average heart rate, calories, sets. A climb whose ticks the viewer was served SHALL keep the figures `feed/feed-cards` gives it. A figure the viewer was not served SHALL be skipped without a gap.

#### Scenario: Strength session with heart rate
- **WHEN** a card shows a strength session of 52:14 with an average heart rate of 118, 386 kcal and 8 sets
- **THEN** its figures are 52:14 Time, 118 bpm Avg heart rate and 386 kcal Calories

#### Scenario: Hidden heart rate
- **WHEN** a viewer not admitted to that session's Heart rate sees its card
- **THEN** its figures are its time, calories and 8 Sets

### Requirement: Card figures for an indoor ride
A feed card for an indoor or virtual ride SHALL show average power in place of speed when the viewer was served it.

#### Scenario: Trainer ride
- **WHEN** a card shows an indoor ride with an average power of 205 W
- **THEN** its figures are distance, time and 205 W Avg power

#### Scenario: Power hidden
- **WHEN** a viewer not admitted to its Power sees the card
- **THEN** its figures are distance, time and speed
