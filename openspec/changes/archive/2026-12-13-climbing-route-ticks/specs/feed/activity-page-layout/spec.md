# Spec Delta

## ADDED Requirements

### Requirement: A climbing activity's place cards
A climbing activity's page SHALL show, in order where each applies: the Crag card (`sites/crags`), the Routes card (`climbing/route-ticks`), then the Summits and passes card. Each SHALL be shown only from what the viewer was served, so a viewer admitted to Ticks but not to Map sees the Routes card without the Crag card.

#### Scenario: Climb with a crag and ticks
- **WHEN** a follower who may see both the crag visit and the ticks opens a climb
- **THEN** the Crag card comes first, then the Routes card

#### Scenario: Map narrower than Ticks
- **WHEN** a climb has Map Only me and Ticks Followers, and a follower opens it
- **THEN** the page shows the Routes card and no Crag card
