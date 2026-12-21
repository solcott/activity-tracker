# Spec Delta

## ADDED Requirements

### Requirement: Signed-out pages answer crawlers with their preview
The link to an activity or post this capability shows signed out SHALL answer a link-preview crawler with that page's preview (feed/link-previews), built from the same signed-out answer the page shows, and a browser opening it SHALL reach the same signed-out page as before.

#### Scenario: Public run shared to Bluesky
- **WHEN** alice posts her Public run's link to Bluesky
- **THEN** Bluesky's card shows the run's title, description and image, and a visitor who taps it sees the signed-out activity page

#### Scenario: Link that can't show signed out
- **WHEN** a crawler fetches a link this capability can't show signed out
- **THEN** it gets the site's card, as the page shows the front page with the shared-link notice
