# Spec Delta

## MODIFIED Requirements

### Requirement: The crag page
Under its sign, a crag's page SHALL show, in order:
1. the Conditions card, first in the sheet;
2. for an active crag, Top regular and Your visits;
3. the Routes card, when the crag has routes (`climbing/route-records`);
4. Names and About, whose About adds the crag's rock and styles;
5. the visits the viewer may see, titled Climbs.

It SHALL show no dive photos.

#### Scenario: Sheet at rest
- **WHEN** a viewer opens Left Flank on a phone
- **THEN** the resting sheet shows the sign and the Conditions card

#### Scenario: Crag with routes
- **WHEN** a viewer scrolls Left Flank's page past Top regular and Your visits
- **THEN** the Routes card comes next, before Names and About

## ADDED Requirements

### Requirement: The crag sign counts its route records
A crag's Routes figure SHALL be its record's route count while the crag has no active route records (`climbing/route-records`), and the count of its active routes once it has any.

#### Scenario: Routes counted from records
- **WHEN** Left Flank's record says 64 routes and 70 of its route records are active
- **THEN** its sign shows 70 Routes
