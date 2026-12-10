## ADDED Requirements

### Requirement: The Mayors screen says who is Mayor
The Mayors screen SHALL say, in one line under its choices and above the entries, on every platform, who is Mayor: "Whoever has the most efforts here in the period is Mayor. A tie goes to whoever reached it first." The line SHALL show whether or not the board has entries.

#### Scenario: Opening the board
- **WHEN** a viewer opens the Mayors of Ridge Trail
- **THEN** under the period and filter chips one line reads "Whoever has the most efforts here in the period is Mayor. A tie goes to whoever reached it first.", then the entries

#### Scenario: An empty period
- **WHEN** no one has an effort in the chosen period
- **THEN** the line still shows, over "No one has an effort here in this period"
