# Spec Delta

## MODIFIED Requirements

### Requirement: The feed is one column at every width
The feed, a profile's activities and posts, a post's quotes and an import batch SHALL list their cards in one column at every window width, no wider than the readable list width (720dp), with the navigation beside it. A wider window SHALL NOT put cards side by side. Only the own feed SHALL add a side column beside its cards (below); the other lists stay centred on Android, desktop and iOS.

#### Scenario: Desktop window
- **WHEN** the athlete opens a profile's activities in a 1440dp-wide desktop window
- **THEN** the cards are one centred column no wider than 720dp, with the sidebar beside it

## ADDED Requirements

### Requirement: The wide feed has a side column
When the own feed's content is wide (from 840dp wide and 500dp tall, or 840 points on iPad), a side column SHALL stand beside its cards, 400dp wide on Android, desktop and iOS. On the apps it SHALL hold Coming up, then Find athletes. It SHALL scroll on its own, beside the list. Under that width there SHALL be no side column and nothing it holds SHALL move into the list. The Your week card SHALL stay at the head of the cards and SHALL NOT be repeated in the column.

#### Scenario: iPad in landscape
- **WHEN** the athlete opens the feed on an 11-inch iPad in landscape with the sidebar shown
- **THEN** the Your week card and the cards fill the left, and Coming up and Find athletes stand in a column on the right

#### Scenario: A phone
- **WHEN** the athlete opens the feed on a phone
- **THEN** there is no side column, and no Coming up or Find athletes card in the list

### Requirement: Coming up
The Coming up card SHALL list the next events across the athlete's clubs, up to three, each as its day and date, its name and its club, opening the event's page. While none are coming up it SHALL say "No events coming up in your clubs", and with no clubs it SHALL NOT show. A failure to load SHALL show the shared error with Retry in the card.

#### Scenario: Three events
- **WHEN** the athlete's clubs have a group run Saturday, hill repeats Tuesday and a night dive on the 20th
- **THEN** Coming up lists them in that order, and tapping the night dive opens its page

#### Scenario: No clubs
- **WHEN** the athlete belongs to no club
- **THEN** the column shows only Find athletes

### Requirement: Find athletes
The Find athletes card SHALL hold a search field reading "Search by name or handle" and the line "Follow athletes to see their activities here." Submitting a non-blank query SHALL open the Search tab showing results for it.

#### Scenario: Searching from the column
- **WHEN** the athlete types "sam" in Find athletes and presses Return
- **THEN** the Search tab shows results for "sam"
