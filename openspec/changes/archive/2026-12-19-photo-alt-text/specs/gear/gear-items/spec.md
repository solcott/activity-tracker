# Spec Delta

## ADDED Requirements

### Requirement: A gear photo carries its description
A gear item's photo SHALL take a description as an activity photo does (feed/photo-descriptions), kept in the item's record and moved with it. The AppView SHALL serve the description with the photo to every viewer it serves the item to, and gear rows and pages SHALL use it as the photo's label, or "Photo of <item name>" without one.

#### Scenario: Someone else's bike
- **WHEN** bob opens alice's Public bike whose photo she described "Red road bike against a wall"
- **THEN** its photo is read as "Red road bike against a wall"

#### Scenario: No description
- **WHEN** a viewer's screen reader reaches an item named "Trail shoes" whose photo has no description
- **THEN** it reads "Photo of Trail shoes"
