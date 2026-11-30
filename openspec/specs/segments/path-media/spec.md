# path-media Specification

## Purpose

Gives a trail the description and photo its land manager publishes, when the data's licence allows it, as clean text and a photo we host, credited to their source.

## Requirements

### Requirement: A mapping opts into media
A mapped dataset's mapping MAY name a description field and a photo URL field. The importer SHALL read them only when the mapping sets `media` to true, and never from the Forest Service, Park Service or BLM datasets.

#### Scenario: Draper opts in
- **WHEN** Draper's mapping sets `media` true and names `Description` and `Photo`
- **THEN** Draper trails' paths may carry a description and a photo

#### Scenario: No opt-in
- **WHEN** a mapping names a `Photo` field but doesn't set `media`
- **THEN** its paths carry no photo and no description

### Requirement: A path's description is plain text
A path's description SHALL be its features' description text with HTML tags removed, entities decoded, runs of whitespace joined, and blank lines kept as paragraph breaks, at most 3,000 graphemes, cut at a sentence or word end with an ellipsis when longer. A path whose features give different descriptions SHALL take the longest feature's. A blank result SHALL give none.

#### Scenario: Embedded HTML
- **WHEN** Lone Peak Summit's `Description` reads `The Lone Peak Summit Trail is a very difficult foot path. <br><b>Bring water.</b>`
- **THEN** its path's description is "The Lone Peak Summit Trail is a very difficult foot path." and "Bring water." as two paragraphs, with no markup

#### Scenario: Too long
- **WHEN** a feature's description is 4,200 graphemes
- **THEN** the path's description ends at a sentence end within 3,000 graphemes, followed by an ellipsis

### Requirement: A path's photo is hosted by the importer
The importer SHALL download a path's photo from its feature's photo URL only over `https`, or `http` when that is what the dataset publishes, re-encode it as JPEG without metadata at most 2000 px on its long side and within the activity image size limit, and store it as a blob in its own repo. The photo SHALL hold its alt text (the path's name), aspect ratio, attribution and licence. A record SHALL NOT hold the source URL.

#### Scenario: Draper photo
- **WHEN** Oak Vista Trail's `Photo` is a 4032x3024 JPEG with GPS metadata
- **THEN** its path's photo is a 2000x1500 JPEG blob with no metadata, alt text "Oak Vista Trail", credited to "Draper City GIS Division" under `CC-BY-4.0`

#### Scenario: A photo URL with spaces
- **WHEN** Spring Hollow Trail's `Photo` is `https://gisdata.draper.ut.us/TrailsApp/Photos/Spring Hollow Trail.jpg`
- **THEN** the importer fetches it with its spaces encoded as `%20`, and its path carries the photo

#### Scenario: Unreachable photo
- **WHEN** a feature's photo URL returns 404
- **THEN** the path is published without a photo, and the run reports it

#### Scenario: Not an image
- **WHEN** a photo URL returns an HTML page
- **THEN** the path carries no photo, and the run reports it

### Requirement: Absorbed agency paths pass on their media
When an OSM path absorbs an agency path (`segments/path-import`) whose name agrees with its own, it SHALL take the agency path's description and photo, each keeping the agency path's attribution and licence. An absorbed agency path whose name doesn't agree with the keeping path's, such as one that joins a section of it, SHALL pass on neither, since its text and photo describe only part of the trail.

#### Scenario: Oak Vista in OSM and Draper
- **WHEN** the OSM path "Oak Vista Trail" absorbs Draper's Oak Vista Trail
- **THEN** it carries Draper's description and photo credited to "Draper City GIS Division", and its line is still credited to OpenStreetMap

#### Scenario: Limelight's description stays off Rush Trail
- **WHEN** the OSM path "Rush Trail" absorbs Draper's Limelight Trail into its Limelight section, and Draper describes Limelight
- **THEN** Rush Trail carries no description from Limelight

### Requirement: Publishing paths keeps media current
`publish-paths` SHALL write a path's description and photo, and rewrite the path when its description text or photo bytes differ from its record's. It SHALL remove them when the paths file's path has none, and SHALL NOT upload a photo again whose bytes are unchanged.

#### Scenario: Photo replaced
- **WHEN** Draper replaces Oak Vista Trail's photo with a new picture
- **THEN** the next `publish-paths` uploads it and rewrites the path under the same key with the new blob

#### Scenario: Description unchanged
- **WHEN** a newer paths file holds the same description and photo bytes
- **THEN** no blob is uploaded and the path isn't rewritten for them

### Requirement: Path views serve media
Every path view SHALL carry the path's description, with its attribution and licence, when the record has one, and its photo as an `/img` URL with alt text, aspect ratio, attribution and licence. Only the segment importer's records' media SHALL be served.

#### Scenario: Trail view
- **WHEN** a viewer opens Oak Vista Trail
- **THEN** its view carries the description and a photo URL on the AppView's `/img` path, never Draper's server

#### Scenario: Another account's path
- **WHEN** a `feed.path` outside the importer's repo holds a description
- **THEN** it isn't indexed, as any such path isn't
