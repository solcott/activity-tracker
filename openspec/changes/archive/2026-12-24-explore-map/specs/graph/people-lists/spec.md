# graph/people-lists Specification

## ADDED Requirements

### Requirement: Find athletes is a page of its own
Finding people SHALL be a page titled Find athletes with a back button, opened from the bar of the athlete's own feed and own profile, the feed's Find athletes card and empty message, and desktop's toolbar field, on the tab it was opened from. It SHALL hold recent searches, Bluesky suggestions and results, and no places.

#### Scenario: From the feed
- **WHEN** alice opens Find athletes from the feed's bar and opens bob
- **THEN** bob's profile opens on the Feed tab, and back returns to Find athletes, then to the feed

## MODIFIED Requirements

### Requirement: People lists are native on iOS
On iOS Find athletes, Followers, Following and the blocked and muted lists SHALL draw the person row with the system's own list, section headers and navigation bar, in the shared lists' words, sections and counts, and Find athletes' field SHALL be the system's search field.

#### Scenario: Followers on iOS
- **WHEN** alice opens her Followers on iOS, with one mutual and one follower she doesn't follow
- **THEN** the system list has a Mutual (1) section and a Follows you (1) section, each row with Follow or Following at its trailing edge
