# clubs/club-updates Specification

## Purpose
Tells a club's member in their Inbox when an event they plan to go to is cancelled or moved, when they come off its waitlist, and when a club approved their request to join.

## Requirements
### Requirement: Your clubs in the Inbox
The Inbox SHALL show a section named "Your clubs" while it has anything to hold: first a card for each club that approved the athlete's request, then a row for each event update, newest first. Your clubs and Latest SHALL load together, and a failure SHALL be shown once.

#### Scenario: Both kinds
- **WHEN** Alta Skinners approved alice's request and Lone Peak Riders cancelled a ride she is going to
- **THEN** Your clubs holds Alta Skinners' card, then the cancelled ride's row

#### Scenario: Nothing to hold
- **WHEN** no club approved her and no event of hers changed
- **THEN** the Inbox has no Your clubs section

### Requirement: Who is told of an event's change
An event update SHALL be listed only for a confirmed member of the club who had answered Going or Maybe when it changed, the waitlist included, while they still answer so and may open the event. A new event SHALL NOT be listed.

#### Scenario: Maybe
- **WHEN** a ride bob answered Maybe is cancelled
- **THEN** his Inbox lists it

#### Scenario: No answer
- **WHEN** a ride carol never answered is cancelled
- **THEN** her Inbox doesn't list it

#### Scenario: Answered after the change
- **WHEN** dave answers Going to a ride whose time changed yesterday
- **THEN** his Inbox doesn't list the change

#### Scenario: Left the club
- **WHEN** bob leaves the club
- **THEN** its updates leave his Inbox and the count

### Requirement: A cancelled event
When an event is cancelled, the row SHALL say that the club cancelled it, with the event's name, day and time, and the Cancelled badge. If the event is no longer cancelled, the row SHALL go.

#### Scenario: Cancelled
- **WHEN** an organiser cancels "Saturday dawn patrol"
- **THEN** each member going reads "Lone Peak Riders cancelled an event" over "Saturday dawn patrol · Sat, 6:30 AM", with Cancelled

### Requirement: An event's time changes
When an uncancelled event's start or end changes, the row SHALL say that the club changed its time, with the event's name and its new day and time, and the Time changed badge.

#### Scenario: Moved
- **WHEN** a ride with 5 Going moves from 6:30 AM to 7:00 AM
- **THEN** each of the 5 has a row with "Sat, 7:00 AM" and Time changed

#### Scenario: Another edit
- **WHEN** an organiser corrects the event's description
- **THEN** nobody is told

### Requirement: Off the waitlist
When a place opens for a member on an event's waitlist, for whatever reason, the row SHALL say that they're off it, with the event's name, day and time and "You're going". It SHALL go if they no longer have a place. A change to their own answer SHALL NOT tell them anything.

#### Scenario: Someone drops out
- **WHEN** one of 12 Going changes to Not going, and carol was first on the waitlist
- **THEN** her Inbox reads "Lone Peak Riders: you're off the waitlist"

#### Scenario: The cap is raised
- **WHEN** an organiser raises the cap from 12 to 15 with three members waiting
- **THEN** all three are told

#### Scenario: Not going any more
- **WHEN** carol, on the waitlist, changes her answer to Not going
- **THEN** her Inbox lists nothing about it

### Requirement: One row for each event
An event SHALL have at most one row, for its latest change, which takes a new place and is new again.

#### Scenario: Moved, then cancelled
- **WHEN** a ride's time changes on Monday and it is cancelled on Wednesday
- **THEN** its one row says it was cancelled, placed on Wednesday, and is new

### Requirement: One row for a series
Cancelled dates of one series SHALL share a row, and so SHALL its dates whose time changed. The row SHALL name the soonest of them, say how many more there are, and open that date. Coming off a waitlist SHALL have a row for each date.

#### Scenario: This and following
- **WHEN** an organiser cancels a Tuesday ride for this and following, and bob had answered Going to five of those dates
- **THEN** his Inbox has one row, for the soonest Tuesday "and 4 more dates", which counts once

### Requirement: An update stays until the event is over
A row SHALL be listed until the event's end, seen or not, and SHALL then go. An event that is over when it changes, or that is deleted, SHALL leave no row.

#### Scenario: The day after
- **WHEN** the time a cancelled Saturday ride would have ended has passed
- **THEN** its row is gone

#### Scenario: Deleted
- **WHEN** an organiser deletes an event that had a row
- **THEN** the row goes

### Requirement: Event updates are new until seen
A new event update SHALL be marked with the dot, be in the count of what's new and mark You, by the same seen time as the rest of the Inbox (`graph/inbox-updates`).

#### Scenario: A cancelled ride
- **WHEN** a ride alice is going to is cancelled and nothing else is new
- **THEN** You is marked, the Inbox leads with "1 new", and the row has the dot until she leaves

### Requirement: An approved join request waits for Open
A club that admitted the athlete, whose membership they haven't confirmed, SHALL have a card with the club's row, "Approved your request to join" and Open. It SHALL count as waiting. Open SHALL open the club, which finishes joining (`clubs/club-membership`), and the card SHALL go at once. A denied request SHALL NOT be told.

#### Scenario: Approved
- **WHEN** an admin of Alta Skinners approves alice's request
- **THEN** You is marked, and the Inbox reads "1 waiting" with the club's card

#### Scenario: Opened
- **WHEN** she chooses Open
- **THEN** the club opens with her as a member, and the card and its count are gone

#### Scenario: Opened without joining
- **WHEN** she chooses Open while offline and comes back
- **THEN** the card and its count are back

#### Scenario: Left the club
- **WHEN** she leaves a club, and the AppView hasn't read yet that she did
- **THEN** her Inbox doesn't list it as approved, and opening its page doesn't join it again

#### Scenario: Approved again
- **WHEN** a club she joined removes her, she asks to join again, and it approves
- **THEN** the club has a card again

#### Scenario: Removed before opening
- **WHEN** the club removes her, or is taken down, before she opens it
- **THEN** the card goes

### Requirement: Choosing an event's row opens the event
Choosing an event update SHALL open the event's page, and Back SHALL return to the Inbox as it was left. A screen reader SHALL read the row as one phrase, beginning with "New" when it is marked: the club, what changed, the event and when it is.

#### Scenario: Opening a cancelled ride
- **WHEN** alice chooses the cancelled ride's row
- **THEN** the event's page opens, showing Cancelled
