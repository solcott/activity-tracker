# Spec Delta

## ADDED Requirements

### Requirement: A site carries a community geo
A `feed.site` MAY carry `location`, a `community.lexicon.location.geo` of its centre (decimal-string latitude and longitude and the site's name), which the app and the segment importer SHALL write on every new or edited site. The integer centre SHALL stay the one the AppView indexes and matches on, and a `location` that disagrees with it by more than the site's radius SHALL be ignored.

#### Scenario: Creating a dive site
- **WHEN** alice creates a dive site at 40.5601234, -111.6512345
- **THEN** its record holds the integer centre and a `location` geo of "40.5601234", "-111.6512345" with the site's name

#### Scenario: An older site
- **WHEN** a site written before this change has no `location`
- **THEN** it is indexed and served as before
