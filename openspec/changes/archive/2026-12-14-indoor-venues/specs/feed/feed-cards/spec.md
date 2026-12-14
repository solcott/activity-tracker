## ADDED Requirements

### Requirement: An activity card names its venue
An activity card SHALL show the venue its activity visited where it shows a dive's site, under the title: the steel swatch with the venue's lead facility glyph and the venue's name. It SHALL show it only when the viewer may see the visit, at the narrowest of the activity's visibility and its Map category's.

#### Scenario: Pool swim at a venue
- **WHEN** bob's feed shows alice's Public pool swim with Map Public and a visit to Northwest Aquatics
- **THEN** the card shows "Northwest Aquatics" with the steel swatch under its title

#### Scenario: Map narrower than the viewer
- **WHEN** carol, who doesn't follow alice, sees the same swim with Map at Followers
- **THEN** the card names no venue
