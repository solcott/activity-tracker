# Spec Delta

## MODIFIED Requirements

### Requirement: The Segment page shows its parts in one order
The Segment page's sheet (`ui/card-pages`) SHALL show, top to bottom: the sign, the sport and direction choices, the boards row, the viewer's efforts, Conditions (`segments/trail-reports`), the profile, Along the way (`places/amenities`), Trail details, the names, and a footer with the creator and data credit. A part with nothing to show SHALL be left out without a placeholder. The bar SHALL hold back and Star with no title.

#### Scenario: Active ride segment
- **WHEN** a viewer opens an active ride segment with a profile, current conditions, a Mayor and trail details
- **THEN** the sheet shows the sign, the choices, the Leaderboard and Mayor cards, the efforts, the Conditions card, the profile, Trail details and the names, in that order, with the creator and credit last

#### Scenario: Segment with nothing optional
- **WHEN** a viewer opens a proposed segment with no elevation, no profile, no reports, no trail details and no segment group
- **THEN** the sheet shows the sign with the length, the names, the efforts and the footer, with no empty cards

#### Scenario: Ski lift
- **WHEN** a viewer opens a ski lift segment with current conditions
- **THEN** the sheet shows the sign, then the Conditions card, with no boards row

#### Scenario: Segment with amenities
- **WHEN** a viewer opens a segment with a profile and two amenities along it
- **THEN** the Along the way card follows the profile and comes before Trail details

## ADDED Requirements

### Requirement: The Segment page lists what's along the way
When a segment has amenities along it (`places/amenities`), the Segment page SHALL show the Along the way card as the Trail page does, its distances measured from the segment's start in its direction, and its map SHALL draw their marks and share the card's selection. A segment with none SHALL have no card, and the sheet's lead card SHALL be unchanged. iOS SHALL draw it natively.

#### Scenario: Water partway up a climb
- **WHEN** a viewer using miles opens a 2.1 mi climb with a water point 0.8 mi from its start and a viewpoint at its top
- **THEN** the card lists the water with "0.8" over "mi in" and the viewpoint with End

#### Scenario: Sheet still rests on the boards
- **WHEN** a viewer opens a segment with a leaderboard and amenities
- **THEN** the sheet opens on the boards, as it does without amenities
