# Spec Delta

## MODIFIED Requirements

### Requirement: The club's week leads for members
On every view but About, a member SHALL see a This week card above the views, holding, each only when there is something to show:
- the club's next upcoming event that isn't cancelled, with its date, name, time, meeting place, Going count and the member's own answer, opening the event page
- the week from Monday to Sunday, marking today and each day with one of the club's events, a marked day opening its event (or Events when it has several)
- a row per club goal in progress, under a rule: its name, its total, how it stands against even pace and how many joined, a bar with an ink tick at even pace, and Join, or Joined once the member has; the row opens the club goal's page
- this week's club totals for the club's default sport: members, activities and distance

The card SHALL show nothing about which days members were active, and SHALL be absent when none of its parts has anything to show. A non-member SHALL never see it.

#### Scenario: Next ride
- **WHEN** a member opens their club on Thursday and the next event is Saturday's ride, which they answered Going
- **THEN** the card shows Saturday's ride with "You're going", and the week marks Tuesday and Saturday with Thursday as today

#### Scenario: No events
- **WHEN** a member opens a club with events off and 14 counted activities this week
- **THEN** the card shows only this week's totals

#### Scenario: Nothing this week
- **WHEN** a member opens a club with no events, no goal in progress and nothing counted this week
- **THEN** there is no This week card

#### Scenario: Ridden days stay private
- **WHEN** a member opens the card after another member rode on Wednesday
- **THEN** Wednesday is not marked

#### Scenario: A club goal in progress
- **WHEN** a member opens Wasatch Riders on Dec 11 with "10,000 km in December" at 3,920 km and 38 joined
- **THEN** the card shows the goal's row reading "3,920 km · 1 day ahead · 38 joined" with its bar and Join

## ADDED Requirements

### Requirement: A Public club shows its goals to non-members
A signed-in non-member of a Public club SHALL see, under the club's main action and above the views, a card per club goal in progress: a kicker with the goal's span, its name, its total and how it stands against even pace, a bar with an ink tick at even pace, and a line saying how many members' activities it comes from and to join the club to take part. It SHALL offer no Join for the goal, no riders and no joined count.

#### Scenario: Visitor
- **WHEN** a signed-in non-member opens Public Wasatch Riders with "10,000 km in December" in progress
- **THEN** they see "DECEMBER GOAL", the goal's name, "3,920 km · 1 day ahead", its bar and "From 41 members' rides. Join the club to take part."

### Requirement: Owners and admins set club goals from the club page
A club's owners and admins SHALL find New club goal in the club page's member menu and, while the club has no goal in progress, as a strip at the foot of the This week card ("Set a club goal"). Both SHALL open the new club goal form (`goals/club-goals`). No other member SHALL be offered either.

#### Scenario: Admin with no goal
- **WHEN** an admin opens their club, which has no goal in progress
- **THEN** the This week card ends with "Set a club goal", and the member menu offers New club goal
