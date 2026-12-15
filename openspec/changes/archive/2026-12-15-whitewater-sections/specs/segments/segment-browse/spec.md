# Spec Delta

## ADDED Requirements

### Requirement: A section's row says its class and today's flow
A `river` path's row SHALL read "Section", its length, its class as the app writes it, then "Low now", "Runnable now" or "High now" while its flow reads so (`segments/whitewater-sections`), then its segment count, with no sport and no one-way wording. The pinned card's line SHALL read the same. Browse SHALL list sections under Paddle and All. iOS SHALL draw it natively.

#### Scenario: Runnable section
- **WHEN** browse lists Westwater Canyon, 17.1 mi, class 3 with a hardest rapid of 4, reading runnable 25 minutes ago, with 4 segments
- **THEN** its row reads "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments"

#### Scenario: Stale reading
- **WHEN** its latest reading is 7 hours old
- **THEN** its row reads "Section · 17.1 mi · Class III (IV) · 4 segments"

#### Scenario: Ride filter
- **WHEN** the athlete narrows browse to Ride
- **THEN** no section is listed

### Requirement: Browse marks rapids and river access at street zoom
At street zoom, under Trails & roads with All or Paddle, browse SHALL draw rapids, put-ins, take-outs and portages as amenity marks, a rapid's holding its class numeral; tapping a rapid's SHALL pin its amenity card with its class and name, no Directions and no Open. A selected section's line SHALL carry the downstream chevrons.

#### Scenario: Zoomed in on a canyon
- **WHEN** the athlete zooms browse to a box 0.02 degrees a side holding Skull and a portage
- **THEN** the map draws a "IV" mark and a portage mark, and the heading still counts only trails and roads
