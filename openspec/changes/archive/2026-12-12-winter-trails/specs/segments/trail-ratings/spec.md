# Spec Delta

## MODIFIED Requirements

### Requirement: A rating level comes from the sport group's scale
A segment or trail with trail attributes (`segments/trail-attributes`) SHALL have one rating level for a sport group: Easiest, Easy, Intermediate, Difficult or Extreme, or none. The sport group SHALL pick the scale: ride the IMBA rating, else the MTB scale; run and hike the SAC scale; alpine and sled the piste difficulty. Other sport groups, lifts and anything without that scale's value SHALL be unrated.

#### Scenario: IMBA rating on a ride segment
- **WHEN** a ride segment's trail has IMBA rating 3 and MTB scale 2
- **THEN** its level is Difficult, from the IMBA rating

#### Scenario: MTB scale alone
- **WHEN** a ride segment's trail has MTB scale 5 and no IMBA rating
- **THEN** its level is Extreme

#### Scenario: Run segment on a rated ride trail
- **WHEN** a run segment's trail has an IMBA rating but no SAC scale
- **THEN** it is unrated

#### Scenario: Piste
- **WHEN** an alpine segment's piste difficulty is advanced
- **THEN** its level is Difficult

#### Scenario: Athlete's own segment
- **WHEN** a segment has no trail attributes
- **THEN** it is unrated

#### Scenario: Sled run
- **WHEN** a sled segment's piste difficulty is easy
- **THEN** its level is Easy

#### Scenario: Snowmobile corridor
- **WHEN** a snowmobile segment's trail has a piste difficulty
- **THEN** it is unrated
