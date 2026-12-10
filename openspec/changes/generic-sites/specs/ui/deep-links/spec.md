# Spec Delta

## ADDED Requirements

### Requirement: Sites have one path, and old dive site links still open
A site's page SHALL be written as `/site/{did}/{rkey}`, naming its `feed.site`. A `/dive-site/{did}/{rkey}` link SHALL still be read: it SHALL open the site page for that `feed.diveSite` URI, which the AppView follows to the moved site when there is one (`sites/site-moves`). The site's regulars page SHALL be `/site/{did}/{rkey}/regulars`.

#### Scenario: Site written as a link
- **WHEN** the site `at://did:plc:abc/app.activitytracker.feed.site/osm-node-123` is written as a link
- **THEN** its path is `/site/did:plc:abc/osm-node-123`, and reading it back opens the same site

#### Scenario: Old dive site link
- **WHEN** the app is given `/dive-site/did:plc:abc/osm-node-123`, and that dive site has been moved
- **THEN** the site page opens with the moved site, under its `feed.site` URI
