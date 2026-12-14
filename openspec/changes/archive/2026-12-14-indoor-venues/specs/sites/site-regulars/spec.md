## ADDED Requirements

### Requirement: Regulars and visits narrow to a sport
`feed.getSiteRegulars` and `feed.getSiteVisits` SHALL accept an optional sport. Given one, they SHALL count and list only visits from activities of that sport, under the same rules as without it. An unknown sport SHALL match nothing.

#### Scenario: Lap swimmers at a rec centre
- **WHEN** a viewer asks for the Regulars of a venue with pool swims and hockey games, with sport `swim`
- **THEN** the board ranks only athletes' visible swims there

#### Scenario: No sport given
- **WHEN** a viewer asks for a site's Regulars without a sport
- **THEN** the board counts every sport's visits, as before
