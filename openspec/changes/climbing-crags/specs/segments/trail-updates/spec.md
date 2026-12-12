## ADDED Requirements

### Requirement: A trail update may name crags
A `club.trailUpdate` MAY name crag sites among its subjects, with the same status, reopening date, notice, photos and expiry as for a trail. Its condition tags for a crag SHALL be the crag report's (Dry, Damp, Wet, Seeping). The AppView SHALL apply it to a crag only within the club's grant (`sites/crags`).

#### Scenario: Closing a crag
- **WHEN** a climbing coalition posts Closed until Jun 1 for Left Flank
- **THEN** a `club.trailUpdate` naming the Left Flank site is written as the club in its trails space, expiring at the end of Jun 1
