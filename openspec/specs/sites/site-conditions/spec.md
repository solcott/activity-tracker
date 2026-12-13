# sites/site-conditions Specification

## Purpose

What a dive site's conditions are and whose dives they come from: water temperature, visibility and depth aggregated over the dives a viewer may see.

## Requirements

### Requirement: Conditions come only from dives the viewer may see
`feed.getSiteConditions` SHALL aggregate only over the site's visits the viewer may see whose Dive category the viewer may also see, and SHALL say how many dives it used. A site with none SHALL return no conditions.

#### Scenario: Dive category hidden
- **WHEN** a site's only visible visit is from a dive whose Dive category is Only me
- **THEN** a follower gets no conditions

### Requirement: Conditions summarize temperature, visibility and depth
Conditions SHALL give, over the dives used, the lowest, median and highest water temperature, the median visibility and the median and greatest maximum depth, each from the dives that record it, and the same median temperature and visibility for each calendar month with dives.

#### Scenario: Summer and winter
- **WHEN** a viewer may see eight dives at a site, four in August at 26 °C and four in February at 18 °C
- **THEN** the conditions give 18 °C lowest, 26 °C highest, and August and February medians of 26 °C and 18 °C

#### Scenario: Visibility not recorded
- **WHEN** none of the dives used records visibility
- **THEN** the conditions give no visibility

### Requirement: The site screen shows conditions
A dive site's screen SHALL show the conditions in a Conditions card first under its sign, in the viewer's units: the water temperature, visibility and typical depth as Stat Blocks, and the number of dives they come from with how recent the newest is, and a month-by-month view when more than one month has dives. Without conditions the card SHALL read "No conditions yet". A crag's Conditions card SHALL show climbers' reports and closures instead (`sites/crags`).

#### Scenario: Imperial viewer
- **WHEN** a viewer using imperial units opens a site with conditions
- **THEN** the card shows the temperature in °F and depths in feet, and the dive count

#### Scenario: Summary
- **WHEN** a metric viewer opens Blue Hole, 26.5 °C with 25 m visibility and 18 m typical depth from 9 dives, the newest yesterday
- **THEN** the Conditions card reads 26.5° Water, 25 m Visibility and 18 m Typical, "From 9 dives · latest yesterday"

#### Scenario: No conditions
- **WHEN** no dive the viewer may see at the site carries conditions
- **THEN** the card reads "No conditions yet"

#### Scenario: Crag
- **WHEN** a viewer opens a crag
- **THEN** its Conditions card shows climbers' reports, with no water, visibility or depth

### Requirement: A water spot's Conditions card shows people's reports
A surf or swim spot's screen SHALL show, in place of the dive conditions, the Conditions strip of people's reports and official advisories (`sites/water-spots`), with no visibility or depth. `feed.getSiteConditions` SHALL return no conditions for a spot.

#### Scenario: Swim spot
- **WHEN** a viewer opens a swim spot
- **THEN** its Conditions card shows the Water, Surface and Hazards cells from swimmers' reports, with no visibility or depth
