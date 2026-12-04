## ADDED Requirements

### Requirement: Site browse follows the map browse pattern
On Android, iOS and desktop, site browse SHALL lay out as trail browse does (`segments/segment-browse`): the map over the list on a phone and the list in a 400-point pane beside it from an expanded width, the list headed "In this area" with the count of sites while an area is browsed or "Results" while a name is searched. Each site's row SHALL show its violet ring, its name, "Within 150 m of its centre" and, while an area is browsed, how far away its centre is trailing, the number over its unit.

#### Scenario: Three sites
- **WHEN** an athlete on a phone browses a stretch of coast with three sites
- **THEN** the list under the map is headed "In this area · 3", and SS Thistlegorm's row reads "Within 150 m of its centre" with "0.12" over "km away" trailing

### Requirement: Site browse marks and recenters as trail browse does
A selected site's outline SHALL stay violet with a translucent violet halo, never amber, and the map SHALL offer Recenter where the location may be read, as trail browse does (`segments/segment-browse`).

#### Scenario: Selecting a site on the map
- **WHEN** an athlete taps SS Thistlegorm's outline
- **THEN** it stays violet with a violet halo around it

### Requirement: A selected site pins its card
While a site is selected, the browse screen SHALL show a card for it between the heading and the rows, staying while the rows scroll: its ring and name, "Within 150 m of its centre", how far away it is (left out for a name result), and a filled Open dive site that opens it as a second tap on its row does. The card SHALL offer to clear the selection. The selected row SHALL stay in the list, marked.

#### Scenario: Selecting a site
- **WHEN** an athlete taps SS Thistlegorm's outline on the map
- **THEN** a card reads SS Thistlegorm, "Within 150 m of its centre" and 0.12 km Away, with Open dive site, and its row is marked

#### Scenario: Opening from the card
- **WHEN** the athlete taps Open dive site
- **THEN** SS Thistlegorm's page opens, and back returns to browse with it still selected
