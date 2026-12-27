# Spec Delta

## MODIFIED Requirements

### Requirement: An effort row reads the same in both UIs
What an effort row says SHALL be chosen once in shared code for both the segment page and the activity page: its date or segment name, its time, its personal mark and time gained, Best on the segment page, its leaderboard place, why it isn't ranked and e-bike.

#### Scenario: Third place
- **WHEN** an effort carries rank 3
- **THEN** both UIs read "3rd overall" on the activity page

#### Scenario: Time gained
- **WHEN** a PR carries a gain of 12 seconds
- **THEN** both UIs read "12 s faster"
