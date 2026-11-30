# Spec Delta

## ADDED Requirements

### Requirement: A trail's official photo is listed first
When a trail has a photo (`segments/path-media`), `getTrailPhotos` for that trail SHALL return it on its first page only, apart from the riders' photos as the official photo, credited with its attribution and licence instead of an author, and clients SHALL list it before the riders' photos. A trail's photo count SHALL include it. A segment's photo list SHALL NOT include it.

#### Scenario: Trail photos
- **WHEN** a viewer lists the photos of Oak Vista Trail, which has an official photo and 7 riders' photos
- **THEN** the official photo comes first, credited "Draper City GIS Division · CC BY 4.0", followed by the riders' photos newest first, 8 in all

#### Scenario: Segment photos
- **WHEN** a viewer lists the photos of a segment on Oak Vista Trail
- **THEN** only the riders' photos are listed
