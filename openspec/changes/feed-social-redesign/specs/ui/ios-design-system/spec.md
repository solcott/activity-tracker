# Spec Delta

## MODIFIED Requirements

### Requirement: An activity card is native on iOS
A native page that lists activities SHALL draw each as the native activity card, which SHALL show what the shared card shows, in the same order and words (`feed/feed-cards`): the picture (the route and photos as the mosaic, or the preview chart) flush to the card's top and sides, the author line, the moderation notices, the icon and title, a dive's site, the description, the stats, the owner's locks, the preview when the picture didn't take it, and the action row with Like and the counts.

#### Scenario: A follower's ride
- **WHEN** a native page lists Bob's titled public ride with a route, 3 likes and 1 comment
- **THEN** its card opens with the route, then shows Bob and its start, the ride's icon and title, its distance, time and elevation, and Like with 3 and the comment icon with 1

#### Scenario: An untitled run
- **WHEN** a card shows a run with no title
- **THEN** its title reads the activity's type, and VoiceOver reads no separate label for its icon

#### Scenario: A dive
- **WHEN** a card shows a dive at "Blue Hole" with no route or photos
- **THEN** it opens with the dive's depth chart, shows the site under the title and the dive's depth, dive time and water temperature as its stats
