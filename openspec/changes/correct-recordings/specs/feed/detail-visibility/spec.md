# Spec Delta

## ADDED Requirements

### Requirement: A typed figure's mark goes with it
The mark that a figure was typed SHALL be stored and served only where the figure is, and SHALL move with it when its category's visibility changes. A corrected distance's recorded value SHALL be core, as distance is.

#### Scenario: Private heart rate
- **WHEN** alice adds an average heart rate at Only me to a Public ride
- **THEN** the figure and its mark are both in her Only me space, and the ride's public record has neither

#### Scenario: Widened later
- **WHEN** she changes Heart rate to Public
- **THEN** other viewers see the figure, and that it was added by hand
