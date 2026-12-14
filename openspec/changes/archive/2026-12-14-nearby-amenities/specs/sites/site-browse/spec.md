# Spec Delta

## ADDED Requirements

### Requirement: Site browse shows dive centres at street zoom
When the map shows a box at most 0.05 degrees a side, Dive sites browse SHALL draw the area's dive centres and slipways as amenity marks (`places/amenities`), never as rows or in the heading's count. Tapping one SHALL pin the browse card in its amenity form, as Trails & roads browse does. iOS SHALL draw it natively.

#### Scenario: Harbour at street zoom
- **WHEN** the athlete zooms dive site browse to a harbour with a dive centre and a slipway
- **THEN** both marks are drawn, and tapping the dive centre pins its row with its opening hours, website and Directions
