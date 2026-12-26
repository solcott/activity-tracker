## MODIFIED Requirements

### Requirement: The own feed opens with the athlete's week
The athlete's own feed SHALL show the Your week card (`ui/app-shell`) as its first item on desktop, above the day headings and cards, scrolling with them. On Android and iOS the feed's sky SHALL hold the week instead (`ui/phone-sky`). The web's feed SHALL NOT show it.

#### Scenario: The feed's first item
- **WHEN** the athlete opens their feed on desktop
- **THEN** the Your week card comes before the first day heading

#### Scenario: Filtered feed
- **WHEN** the athlete narrows their feed to rides this year
- **THEN** the week (the card, or the sky on Android and iOS) still heads it, showing the whole week, not only rides

### Requirement: The wide feed has a side column
When the own feed's content is wide (from 840dp wide and 500dp tall, or 840 points on iPad), a side column SHALL stand beside its cards, 400dp wide on Android, desktop and iOS. On the apps it SHALL hold Coming up, then Find athletes. It SHALL scroll on its own, beside the list. Under that width there SHALL be no side column and nothing it holds SHALL move into the list. The athlete's week SHALL stay at the head of the feed and SHALL NOT be repeated in the column.

#### Scenario: iPad in landscape
- **WHEN** the athlete opens the feed on an 11-inch iPad in landscape with the sidebar shown
- **THEN** the week heads the feed, the cards fill the left, and Coming up and Find athletes stand in a column on the right

#### Scenario: A phone
- **WHEN** the athlete opens the feed on a phone
- **THEN** there is no side column, and no Coming up or Find athletes card in the list
