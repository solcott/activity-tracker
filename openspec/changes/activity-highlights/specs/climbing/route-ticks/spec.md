## ADDED Requirements

### Requirement: The Routes card marks a new hardest send
On the activity page's Routes card, the send that is the athlete's new hardest (`feed/activity-highlights`) SHALL carry the solid ink badge "New hardest send" under its row's line.

#### Scenario: New hardest send
- **GIVEN** alice's hardest earlier send is 5.11a
- **WHEN** a follower opens her climb with a redpoint of Return of Chris Snyder, 5.11c
- **THEN** that row carries "New hardest send", and no other row does

#### Scenario: Earlier harder send is hidden
- **GIVEN** alice sent a 5.12a on an earlier Only me climb
- **WHEN** a follower opens her climb with a 5.11c send
- **THEN** no row is marked, and nothing says that a harder send exists
