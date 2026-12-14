## ADDED Requirements

### Requirement: Venue card
An activity with a venue visit the viewer may see SHALL show a Venue card above Summits and passes, holding one place row: the steel swatch with the lead facility's glyph, the venue's name, its facilities as the line ("Pool · Ice rink"), and, to the athlete alone, which of their visits there this is trailing as value over label ("14th" over "your session"). Tapping the row SHALL open the venue. With no visible venue visit the card SHALL be absent.

#### Scenario: Own pool swim
- **WHEN** alice opens her 14th swim at Northwest Aquatics
- **THEN** the Venue card shows Northwest Aquatics, "Pool", and "14th" over "your session"

#### Scenario: Someone else's swim
- **WHEN** bob opens the same swim
- **THEN** the row shows nothing trailing

#### Scenario: No venue
- **WHEN** a viewer opens a pool swim with no venue visit
- **THEN** the page has no Venue card

### Requirement: The story names the venue
The panel's story line SHALL name the activity's visible venue first, with a small steel swatch, before the items it already names. The venue SHALL NOT be tappable; the Venue card opens it.

#### Scenario: Swim at a venue with a goal met
- **WHEN** a viewer opens a pool swim at Northwest Aquatics that met its athlete's weekly sessions goal
- **THEN** the story reads "Northwest Aquatics", then a flag and the goal's words
