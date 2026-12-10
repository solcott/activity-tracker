## ADDED Requirements

### Requirement: Collection items are reordered by dragging
Edit collection SHALL let the athlete reorder its items by dragging a row by its handle on every platform. Each row SHALL also offer Move up and Move down as accessibility actions, except Move up on the first row and Move down on the last, so the order can change without dragging.

#### Scenario: Dragging on Android
- **WHEN** the athlete drags the mask's handle above the fins in Edit collection on Android
- **THEN** the mask is listed above the fins and the save bar reads "1 change" over "Items"

#### Scenario: Without dragging
- **WHEN** a screen-reader user chooses Move up on the mask's row
- **THEN** the mask moves up one place, as a drag would
