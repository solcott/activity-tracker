# Spec Delta

## ADDED Requirements

### Requirement: A dive's summary may be typed
A dive's summary SHALL be allowed to come from its athlete, with no dive computer and no samples behind it. Every place that shows a dive's summary SHALL show a typed one in the same way.

#### Scenario: Typed dive in the feed
- **WHEN** alice adds a dive with a typed max depth of 30.2 m and water temperature of 26 °C
- **THEN** its card shows the depth, the dive time and the water temperature

### Requirement: A typed dive doesn't count in a site's conditions
A dive with no recorded position SHALL NOT count in a dive site's conditions or Regulars, whatever site name was typed.

#### Scenario: Typed at Blue Hole
- **WHEN** alice adds a dive with the site name "Blue Hole" and a visibility of 25 m
- **THEN** Blue Hole's conditions and Regulars don't change
