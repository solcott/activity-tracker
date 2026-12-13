## MODIFIED Requirements

### Requirement: A crag report is a public record
A crag report SHALL be a `feed.siteReport` in its author's repo naming a site by strong reference, with any of:
- condition tags: Dry, Damp, Wet and Seeping;
- a note of at most 300 graphemes;
- at most 4 photos.

The AppView SHALL ignore one in any space, one naming a site that isn't an active crag, surf spot or swim spot (`sites/water-spots` covers the spots' reports), and one with neither a known tag nor a photo. It SHALL ignore unknown tags and keep the rest.

#### Scenario: Report written
- **WHEN** alice reports Damp and Seeping on Left Flank with a note
- **THEN** her repo gains a `feed.siteReport` naming the site, the tags `damp` and `seeping`, and the note

#### Scenario: Report on a dive site
- **WHEN** a `feed.siteReport` names a dive site
- **THEN** the AppView ignores it
