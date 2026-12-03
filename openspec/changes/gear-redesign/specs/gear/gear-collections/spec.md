## MODIFIED Requirements

### Requirement: Managing collections
The gear list SHALL have a Collections card listing the athlete's collections, each with its item count, ending with New collection. A collection's page SHALL list its members as the gear list draws items, retired ones marked. The athlete SHALL be able to create, rename, reorder, add and remove members, and delete a collection. Editing a collection SHALL show its name and notes as a strip and its members as a card of rows, with Save in a save bar that names what changed.

#### Scenario: Collection page
- **WHEN** an athlete opens "Dive kit", which holds a retired wetsuit
- **THEN** its members are listed in order and the wetsuit is marked retired

#### Scenario: Reordering names the change
- **WHEN** the athlete moves the mask above the fins in Edit collection
- **THEN** the save bar reads "1 change" over "Items"

### Requirement: An item's collections
An item's edit form and gear page SHALL show the collections it belongs to as a strip that names them and SHALL let the athlete add it to or remove it from any of their collections, as checked rows when the strip is open.

#### Scenario: Adding from the item
- **WHEN** an athlete opens their helmet's edit form and adds it to "Race kit"
- **THEN** "Race kit" lists the helmet at the end
