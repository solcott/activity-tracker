# Spec Delta

## ADDED Requirements

### Requirement: Trail attributes hold a whitewater class
`feed.defs#trailAttributes` SHALL hold these optional fields:
- `whitewaterClass`: an integer from 1 to 6, the section's class on the international scale.
- `whitewaterHardest`: an integer from 2 to 6, its hardest rapid's class, given only when above `whitewaterClass`.

#### Scenario: Class alone
- **WHEN** an importer path's `trail` holds only `whitewaterClass: 3`
- **THEN** its view carries that class and no hardest rapid

### Requirement: OSM whitewater grades map to the class
The importer SHALL read `whitewater:section_grade` as Roman or Arabic numerals from 1 to 6, each with an optional `+` or `-`, which it drops, a range of two such values, or such a value or range followed by a harder value in parentheses (`2 (3)`). The class SHALL be its value or the range's lower bound. Any other value, `0` and `X` included, SHALL give no class.

#### Scenario: Roman grade
- **WHEN** a section is tagged `whitewater:section_grade=III+`
- **THEN** its class is 3

#### Scenario: Range
- **WHEN** a section is tagged `whitewater:section_grade=II-III`
- **THEN** its class is 2

#### Scenario: Not a grade
- **WHEN** a section is tagged `whitewater:section_grade=easy`
- **THEN** it has no class

### Requirement: The hardest rapid comes from the section and its rapids
A section's hardest rapid SHALL be the highest of its grade range's upper bound, its grade's parenthesised value, its own `whitewater:rapid_grade` and the classes of the rapids kept along it (`places/amenities`), given only when above its class.

#### Scenario: One harder rapid
- **WHEN** a class III section has rapids of II, III and IV along it
- **THEN** its hardest rapid is 4

#### Scenario: Range only
- **WHEN** a section tagged `II-III` has no graded rapids
- **THEN** its class is 2 and its hardest is 3

#### Scenario: Harder in parentheses
- **WHEN** a section tagged `2 (3)` has no graded rapids
- **THEN** its class is 2 and its hardest is 3

#### Scenario: Nothing harder
- **WHEN** a class III section's rapids are all II or III
- **THEN** it has no hardest rapid

### Requirement: The app writes the class in Roman numerals
Wherever the app shows a whitewater class it SHALL write it in Roman numerals, the hardest rapid in parentheses after it ("Class III (IV)"), and SHALL never colour it with a trail rating's colours. Trail details SHALL list it as "Whitewater class". iOS SHALL write the same.

#### Scenario: Trail details
- **WHEN** a viewer opens the Trail details of a section of class 3 with a hardest rapid of 4
- **THEN** they read "Whitewater class" and "III (IV)"
