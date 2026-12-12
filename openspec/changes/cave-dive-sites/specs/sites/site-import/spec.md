# Spec Delta

## MODIFIED Requirements

### Requirement: Extracted sites are placed and sized
`extract-sites` SHALL place a way or relation at its centroid. It SHALL give each entry a radius from what the element is, using the first rule that applies:
- for a way or relation, its farthest known point from the centroid plus 50 m, between 100 m and 500 m;
- for a wreck (`historic`, `seamark:type` or `scuba_diving:type` `wreck`), 100 m;
- for a cave or cavern dive site, 100 m;
- for a reef or wall (`natural=reef`, or `scuba_diving:type` `reef` or `wall`), 200 m;
- otherwise 150 m.

#### Scenario: Wreck site node
- **WHEN** an extract has a node tagged `sport=scuba_diving` named "SS Thistlegorm"
- **THEN** the sites file holds it at the node's position with a 100 m radius, as a wreck

#### Scenario: Mapped reef outline
- **WHEN** a reef is mapped as a way whose farthest node is 222 m from its centroid
- **THEN** its site has a 272 m radius

#### Scenario: Cave entrance node
- **WHEN** a node tagged `natural=cave_entrance` and `sport=scuba_diving` is named "Devil's Eye"
- **THEN** its site has a 100 m radius

## ADDED Requirements

### Requirement: Diving springs, cave entrances and sinkholes are extracted
`extract-sites` SHALL also write a `dive` entry for each named node, way or relation tagged `natural=spring`, `natural=cave_entrance` or `natural=sinkhole` that carries a diving signal: `sport=scuba_diving` or `sport=free_diving`, or any tag whose key starts with `scuba_diving:`. Each such entry SHALL have `source` `osm` and `license` `ODbL-1.0`. The facility rules SHALL apply as they do to any dive site. An element with no diving signal SHALL give no entry, so dry caves are never imported.

#### Scenario: Spring tagged for diving
- **WHEN** a node is tagged `natural=spring`, `scuba_diving:type=cavern` and named "Blue Grotto", with no `sport` tag
- **THEN** the sites file holds a dive site named Blue Grotto

#### Scenario: Dry cave
- **WHEN** a named node is tagged `natural=cave_entrance` with no diving tag
- **THEN** it gives no entry

### Requirement: Extracted dive sites carry their overhead type
`extract-sites` SHALL give a dive entry the type `cave` or `cavern`, using the first rule that applies:
- `scuba_diving:type` is `cave` or `cavern`: that type;
- the element is a `natural=cave_entrance`: `cave`;
- the element is tagged `cave=yes`: `cave`;
- otherwise: no type.

`publish-sites` SHALL write the type as the record's `diveType`.

#### Scenario: Cave entrance without a type tag
- **WHEN** a diving `natural=cave_entrance` node has no `scuba_diving:type`
- **THEN** its entry's type is `cave`

#### Scenario: Open spring basin
- **WHEN** a diving `natural=spring` node has no `scuba_diving:type` and no `cave` tag
- **THEN** its entry has no type

#### Scenario: Cavern tagged on a cave entrance
- **WHEN** a diving `natural=cave_entrance` node is tagged `scuba_diving:type=cavern`
- **THEN** its entry's type is `cavern`

### Requirement: Extracted sites carry how to get in
`extract-sites` SHALL read an entry's access from its element's tags:
- a fee when `fee=yes`, or when `fee` holds an amount;
- a permit when `access` is `permit`, `private` or `customers`;
- the operator from `operator`, trimmed, when it is 100 graphemes or fewer.

An entry with none of these SHALL have no access. `publish-sites` SHALL write it as the record's `access`.

#### Scenario: Paid spring park
- **WHEN** a diving spring is tagged `fee=yes`, `access=customers` and `operator=Ginnie Springs Outdoors`
- **THEN** its entry's access has a fee, a permit and that operator

#### Scenario: No access tags
- **WHEN** a dive site has no `fee`, `access` or `operator` tag
- **THEN** its entry has no access

### Requirement: Florida's springs data fills in when its licence allows
When Florida's public springs dataset carries an open licence that permits republishing, a mapping file in `scripts/segment-datasets/` SHALL import its named springs that are marked for diving, through the same duplicate check as every other site, with `source` `agency`, that licence and the publisher's attribution. When it does not, the change SHALL record that in the mapping folder's README and add no mapping.

#### Scenario: Spring OSM already has
- **WHEN** a dataset spring lies within 50 m of a live dive site
- **THEN** it isn't published
