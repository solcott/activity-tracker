## MODIFIED Requirements

### Requirement: Rated rows show their level
An Explore row and a Trail page row SHALL show a swatch of their line's level before the name, and a screen reader SHALL read the level's name with the row. An unrated row on the Trail page SHALL show no swatch. In Explore, where trails are listed among sites that each lead with a mark (`places/explore`), an unrated row SHALL show the grey line the map draws it in, read as "Unrated".

#### Scenario: Browse on web
- **WHEN** an athlete browses by name on the web and Ridge Trail is Intermediate
- **THEN** its row shows a blue swatch read as "Intermediate"

#### Scenario: Unrated row
- **WHEN** a row's segment group on the Trail page is unrated
- **THEN** it shows no swatch

#### Scenario: Unrated trail in Explore
- **WHEN** Explore lists the unrated trail Ann's above a dive site
- **THEN** Ann's row leads with a grey line, in line with the dive site's ring
