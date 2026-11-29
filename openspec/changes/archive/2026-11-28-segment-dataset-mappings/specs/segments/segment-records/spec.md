# Spec Delta

## MODIFIED Requirements

### Requirement: A segment's data source is credited where its line is drawn
Wherever the app draws a segment's line, it SHALL credit the data the line came from, by the record's `source`: an `osm` segment SHALL show "© OpenStreetMap contributors" linking to OpenStreetMap's copyright page, with its licence; an `agency` segment SHALL credit trail data from the agency its attribution names, or public agency trail data when it names none, and SHALL also name its licence when that is `CC-BY-4.0` or `ODC-By-1.0`; an `athlete` segment SHALL show only its creator. Any other source SHALL show its licence identifier.

#### Scenario: OpenStreetMap segment
- **WHEN** a viewer opens a segment whose record has `source` `osm` and `license` `ODbL-1.0`
- **THEN** the segment screen shows "© OpenStreetMap contributors" and the ODbL, and tapping the credit opens OpenStreetMap's copyright page

#### Scenario: Agency segment
- **WHEN** a viewer opens a segment whose record has `source` `agency` and the attribution "USDA Forest Service"
- **THEN** the segment screen credits trail data from the USDA Forest Service

#### Scenario: Agency segment without an attribution
- **WHEN** a viewer opens a segment whose record has `source` `agency` and no attribution
- **THEN** the segment screen credits public agency trail data

#### Scenario: Attribution on another source ignored
- **WHEN** a viewer opens an athlete's segment whose record has an attribution
- **THEN** the segment screen shows "By" and the creator's handle, and not the attribution

#### Scenario: Athlete segment
- **WHEN** a viewer opens a segment an athlete created from their ride
- **THEN** the segment screen shows "By" and the creator's handle, and no data credit

#### Scenario: Unknown source
- **WHEN** a viewer opens a segment whose record has `source` `survey` and `license` `CC-BY-4.0`
- **THEN** the segment screen shows `CC-BY-4.0` as the data's licence

#### Scenario: Agency segment under an attribution licence
- **WHEN** a viewer opens a segment whose record has `source` `agency`, `license` `CC-BY-4.0` and the attribution "Draper City GIS Division"
- **THEN** the segment screen credits trail data from Draper City GIS Division under CC BY 4.0
