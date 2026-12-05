## MODIFIED Requirements

### Requirement: The club page's content
The club page SHALL show:
- a header with the cover photo and home-area map together, either one alone filling the width, or a plain header when the club has neither
- the avatar, name, sports, place and member count
- About, Rules and Members sections, each a heading over a card: About's text, the rules numbered, and Members as person rows with role badges, the first 8 then a way to all of them

A member SHALL see the club's identity as one row (avatar, name, place and member count, and the Member menu) on every view but About, and the full header on About. A non-member SHALL see the full header with the main action under it.

#### Scenario: No cover
- **WHEN** a club has a home area and no cover photo
- **THEN** the header shows the home-area map across its width

#### Scenario: Member on Feed
- **WHEN** a member opens their club's Feed
- **THEN** the club shows as one identity row with the Member menu, and no mosaic

#### Scenario: Non-member
- **WHEN** a non-member opens an open club
- **THEN** the page shows the mosaic, the club's name and details, and Join under them

## ADDED Requirements

### Requirement: The club's week leads for members
On every view but About, a member SHALL see a This week card above the views, holding, each only when there is something to show:
- the club's next upcoming event that isn't cancelled, with its date, name, time, meeting place, Going count and the member's own answer, opening the event page
- the week from Monday to Sunday, marking today and each day with one of the club's events, a marked day opening its event (or Events when it has several)
- this week's club totals for the club's default sport: members, activities and distance

The card SHALL show nothing about which days members were active, and SHALL be absent when none of its parts has anything to show. A non-member SHALL never see it.

#### Scenario: Next ride
- **WHEN** a member opens their club on Thursday and the next event is Saturday's ride, which they answered Going
- **THEN** the card shows Saturday's ride with "You're going", and the week marks Tuesday and Saturday with Thursday as today

#### Scenario: No events
- **WHEN** a member opens a club with events off and 14 counted activities this week
- **THEN** the card shows only this week's totals

#### Scenario: Nothing this week
- **WHEN** a member opens a club with no events and nothing counted this week
- **THEN** there is no This week card

#### Scenario: Ridden days stay private
- **WHEN** a member opens the card after another member rode on Wednesday
- **THEN** Wednesday is not marked
