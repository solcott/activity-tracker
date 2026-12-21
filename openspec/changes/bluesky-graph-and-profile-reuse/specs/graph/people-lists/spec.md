# Spec Delta

## ADDED Requirements

### Requirement: Search offers Bluesky follows before typing
Before the athlete types, Search SHALL show a "People you follow on Bluesky" section with up to five suggestions (`graph/bluesky-suggestions`), under Recent when there are recent searches and with See all and Dismiss beside its heading, while there are suggestions and they haven't been dismissed on this device. Once the athlete types, the section SHALL give way to results.

#### Scenario: Before typing
- **WHEN** alice opens Search with two recent searches and eight Bluesky suggestions
- **THEN** Recent lists her two searches, and under it "People you follow on Bluesky" lists five suggestions with See all and Dismiss

#### Scenario: Typing
- **WHEN** alice types "an"
- **THEN** only the search results show, sectioned as before

#### Scenario: Dismissed
- **WHEN** alice dismissed the suggestions on her feed
- **THEN** Search shows no Bluesky section on this device
