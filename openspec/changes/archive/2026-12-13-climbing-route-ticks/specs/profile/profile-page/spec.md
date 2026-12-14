# Spec Delta

## ADDED Requirements

### Requirement: The profile's Climbing card
The profile SHALL show a Climbing card after the Goals card (or where it would be) when the viewer is served at least one of the athlete's sends in the last 12 months (`climbing/route-ticks`): the hardest route and the hardest boulder as figures (each left out without one), a still mini-pyramid of the system with the most sends, and a line counting the sends ("47 sends in 12 months"), the whole card opening the pyramid page. A viewer served no send SHALL see no card.

#### Scenario: A follower's view
- **WHEN** a follower opens alice's profile and may see 47 of her sends from the last 12 months
- **THEN** the Climbing card shows 5.12a Hardest route, V5 Hardest boulder, the mini-pyramid and "47 sends in 12 months"

#### Scenario: Ticks all private
- **WHEN** a stranger opens a profile whose climbs' Ticks are all Only me
- **THEN** there is no Climbing card
