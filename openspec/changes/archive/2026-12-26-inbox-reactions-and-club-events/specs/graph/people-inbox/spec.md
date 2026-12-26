# Spec Delta

## MODIFIED Requirements

### Requirement: One Inbox entry on the athlete's own profile
The athlete's own profile SHALL show one Inbox entry, with a count of everything waiting and everything new. Waiting are:
- the follow requests they haven't declined
- the activity invites pending that they haven't declined
- the club invites pending that they haven't declined (`clubs/club-invites`)
- the open reports in each club they moderate (`clubs/club-moderation`)
- the clubs that approved their request to join

New are the unseen items, likes and reposts left out (`graph/inbox-updates`). Those SHALL leave the count once seen, and what waits once answered.

#### Scenario: Requests and invites
- **WHEN** alice, with policy `approve`, has two undeclined requests and one pending invite
- **THEN** her profile shows Inbox with 3

#### Scenario: A club invite
- **WHEN** alice, with policy `open`, has one pending club invite and nothing else
- **THEN** her profile shows Inbox with 1

#### Scenario: Club reports
- **WHEN** ana, with policy `open`, moderates a club with three open reports and has nothing else waiting
- **THEN** her profile shows Inbox with 3

#### Scenario: Waiting and new
- **WHEN** alice has one follow request, two new mentions and one new comment on her ride
- **THEN** her profile shows Inbox with 4, and with 1 after she has opened the Inbox and come back

#### Scenario: A follower and likes
- **WHEN** alice, with policy `open`, has one new follower, and five new likes on a ride
- **THEN** her profile shows Inbox with 1

#### Scenario: An approved club request
- **WHEN** a club approved alice's request and nothing else is waiting or new
- **THEN** her profile shows Inbox with 1, also after she has opened the Inbox, until she opens the club

### Requirement: When the Inbox entry shows
The Inbox entry SHALL be shown while the count is above zero, while the Inbox has anything to list in Your clubs or Latest, seen or not, or while the athlete's policy is `approve`, and not otherwise. It SHALL open the Inbox. No one else's profile SHALL show it.

#### Scenario: Nothing waiting with an open policy
- **WHEN** alice, with policy `open`, has no pending invites and nothing listed
- **THEN** her profile shows no Inbox entry

#### Scenario: Approve policy with nothing waiting
- **WHEN** alice, with policy `approve`, has no requests or invites
- **THEN** her profile shows Inbox with no number

#### Scenario: Only seen items
- **WHEN** alice, with policy `open`, has seen every comment and mention listed and nothing waits
- **THEN** her profile shows Inbox with no number

#### Scenario: Only a like
- **WHEN** alice, with policy `open`, has one new like and nothing else
- **THEN** her profile shows Inbox with no number

### Requirement: The Inbox leads with what's waiting
The Inbox SHALL open with how much is waiting and how much was new when it opened, each left out when it is zero, or say nothing is waiting when both are. Then it SHALL show, in order: Follow requests (while the policy is `approve` or there are requests), Activity invites, Club invites, Club reports and Your clubs (each while it has any), one Declined section, folded, and Latest last. Each section SHALL load and page on its own, Your clubs with Latest, and show its own failure (`ui/content-loading`).

#### Scenario: Three waiting
- **WHEN** alice opens the Inbox with two requests and one invite, and nothing new
- **THEN** it reads "3 waiting", then Follow requests with two cards, then Activity invites with one, then Declined, folded, then Latest

#### Scenario: Waiting and new
- **WHEN** she opens it with one request and three new items
- **THEN** it reads "1 waiting" and "3 new", and a screen reader reads both as one phrase

#### Scenario: Only new
- **WHEN** bob opens the Inbox with nothing waiting and two new mentions
- **THEN** it reads "2 new", and Latest is the first section unless something was declined

#### Scenario: Nothing at all
- **WHEN** nothing waits and nothing is new
- **THEN** it reads "Nothing waiting"

#### Scenario: A club invite waiting
- **WHEN** alice opens the Inbox with one request and one club invite
- **THEN** it reads "2 waiting", then Follow requests with one card, then Club invites with one, then Declined, folded

#### Scenario: Invites only
- **WHEN** bob, with policy `open`, opens the Inbox with one invite
- **THEN** there's no Follow requests section

#### Scenario: One section fails
- **WHEN** invites fail to load and requests load
- **THEN** the Activity invites section shows the failure with Try again, and the requests are listed

#### Scenario: Comments and mentions fail
- **WHEN** Latest fails to load and a request loads
- **THEN** the request can be answered, the last section shows the failure with Try again, and the lead says only what waits

#### Scenario: Club reports waiting
- **WHEN** ana opens the Inbox with one request and three open reports in Lone Peak Riders
- **THEN** it reads "4 waiting", then Follow requests with one card, then Club reports with one card for Lone Peak Riders

#### Scenario: A club's update
- **WHEN** alice opens it with one request, one event newly cancelled and one new mention
- **THEN** it reads "1 waiting" and "2 new", then Follow requests, then Your clubs with the event's row, then Latest

### Requirement: The Inbox is native on iOS
On iOS the Inbox SHALL be drawn with the system's own list, section headers, disclosure group for Declined and navigation bar, in the shared Inbox's words, sections, counts, marks and answers.

#### Scenario: The Inbox on iOS
- **WHEN** alice opens the Inbox on iOS with one request
- **THEN** a system list shows "1 waiting", a Follow requests section with bob's card offering Decline and Approve, Declined, folded, and Latest

#### Scenario: A mention on iOS
- **WHEN** she chooses a mention's row
- **THEN** the native Comments screen opens at that comment, and the system's back returns to the Inbox

### Requirement: Long sections of cards fold
A section above Latest with more than three cards or rows SHALL show the first three and a way to show them all in place, so Latest stays within reach. What is waiting or new SHALL still count every one.

#### Scenario: Many requests
- **WHEN** alice has eight follow requests
- **THEN** three cards show, then Show all 8, and the lead reads "8 waiting"

#### Scenario: Answering while folded
- **WHEN** she approves one of the three shown
- **THEN** the next request takes its place, and the control reads Show all 7
