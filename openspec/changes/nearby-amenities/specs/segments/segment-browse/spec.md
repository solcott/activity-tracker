# Spec Delta

## ADDED Requirements

### Requirement: Trails & roads browse shows amenities at street zoom
When the map shows a box at most 0.05 degrees a side, Trails & roads browse SHALL draw the area's amenities of every kind but dive centres and slipways as amenity marks (`places/amenities`). They SHALL never be listed as rows or counted in the heading. Tapping one SHALL pin the browse card in its amenity form: the amenity's row, its detail lines and Directions, with no Open. iOS SHALL draw it natively.

#### Scenario: Zoomed in near a trailhead
- **WHEN** the athlete zooms browse to a box 0.02 degrees a side holding a trailhead car park and toilets
- **THEN** the map draws both marks, and the heading still counts only trails and roads

#### Scenario: Zoomed out
- **WHEN** the athlete zooms out to a box 0.3 degrees a side
- **THEN** no amenity marks are drawn

#### Scenario: Tapping a parking mark
- **WHEN** the athlete taps a parking mark
- **THEN** the card pins with the parking's row, its capacity and fee, and Directions, and no Open
