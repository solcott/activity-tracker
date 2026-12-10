## ADDED Requirements

### Requirement: Collection items are reordered by dragging
Edit collection SHALL let the athlete reorder its items by dragging a row by its handle on every platform. Each row SHALL also offer Move up and Move down, except Move up on the first row and Move down on the last, so the order can change without dragging: as accessibility actions, and on Compose in the row's options menu beside Remove, so a keyboard alone can reorder the items.

#### Scenario: Dragging on Android
- **WHEN** the athlete drags the mask's handle above the fins in Edit collection on Android
- **THEN** the mask is listed above the fins and the save bar reads "1 change" over "Items"

#### Scenario: Without dragging
- **WHEN** a screen-reader user chooses Move up on the mask's row
- **THEN** the mask moves up one place, as a drag would

#### Scenario: With a keyboard alone
- **WHEN** the athlete tabs to the mask's options button on the web, opens it and chooses Move up
- **THEN** the mask moves up one place, and the first row's menu offers no Move up
