# Spec Delta

## ADDED Requirements

### Requirement: The enlarged segment map shows the segment's amenities
The enlarged segment map SHALL draw the segment's amenities as amenity marks (`places/amenities`) from street zoom in, and tapping a mark SHALL show its row (glyph, name or kind, muted line and distance) in the map's card with Directions, until the map is tapped elsewhere. iOS SHALL draw it natively.

#### Scenario: Tapping a mark on the enlarged map
- **WHEN** the athlete zooms the enlarged map in and taps a toilets mark
- **THEN** the card shows the toilets' row and Directions, and tapping the map elsewhere hides it again

#### Scenario: Segment with no amenities
- **WHEN** the athlete opens the enlarged map of a segment with no amenities
- **THEN** it looks and behaves as before
