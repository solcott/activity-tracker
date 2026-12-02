# Spec Delta

## MODIFIED Requirements

### Requirement: Feed cards show the route on a map
On Android, iOS and desktop, a feed card with a route SHALL show it as a still image of the route drawn over a map, as the large tile of the mosaic that opens the card (`feed/feed-cards`). The image SHALL frame the whole route with a margin, north-up, at the tile's size. It SHALL draw the line, breaks, dashed connectors and markers as the activity's page draws them for that viewer, so the existing route-markers, map-breaks and route-line-detail requirements hold for the image. A native iOS card SHALL draw its image from the system map's snapshot of the same frame.

#### Scenario: Ride in the feed
- **WHEN** a follower's feed on Android shows a ride with a route
- **THEN** its card opens with the ride's line over a map of the area it covers, with start and end markers

#### Scenario: Ride with a break
- **WHEN** a feed card on desktop shows a ride whose line breaks once
- **THEN** its map image draws two lines joined by a dashed connector, with stop and resume markers

#### Scenario: Card with photos
- **WHEN** a feed card shows an activity with a route and photos
- **THEN** the map image is the mosaic's large tile at the top of the card, with the photos stacked beside it

#### Scenario: Wider mosaic
- **WHEN** the same card is drawn in an Expanded window, where its mosaic is taller
- **THEN** the map image is drawn again at that tile's size, framing the whole route

#### Scenario: Native card on iOS
- **WHEN** a native iOS page lists a ride with a route, in a signed-in session
- **THEN** its card opens with the ride's line and markers over a map of the area it covers

#### Scenario: Native previews and snapshots
- **WHEN** a native iOS card is drawn outside a signed-in session, as previews and snapshot tests are
- **THEN** it draws the line preview and fetches no map tiles
