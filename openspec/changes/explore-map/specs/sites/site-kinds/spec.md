# sites/site-kinds Specification

## MODIFIED Requirements

### Requirement: The site page and browse take their look from the kind
The shared site page SHALL take its sign's look and kicker, its figures and which cards it shows from the site's kind. Explore SHALL list sites of the kinds its chosen chip covers, and every known kind under All (`places/explore`). A dive site SHALL keep the dive sign, its Conditions card, its photos, its leader cards and its dives. A summit or pass SHALL take the granite sign with its elevation tile (`sites/summits`). A crag SHALL take the sandstone sign with its grade tile and its climbers' Conditions card (`sites/crags`).

#### Scenario: Dive site page
- **WHEN** a viewer opens a site of kind `dive`
- **THEN** the page shows the dive sign reading "Dive site", the Conditions card, the photos, the leader cards and the dives, as before sites had kinds

#### Scenario: Summit page
- **WHEN** a viewer opens a site of kind `summit`
- **THEN** the page shows the granite sign reading "Summit" with its elevation tile, and no Conditions card or photos

#### Scenario: Crag page
- **WHEN** a viewer opens a site of kind `crag`
- **THEN** the page shows the sandstone sign with its grade tile and the crag's Conditions card, and no dive photos
