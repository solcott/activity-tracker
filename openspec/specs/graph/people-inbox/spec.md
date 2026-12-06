# graph/people-inbox Specification

## Purpose

Gives everything someone asks of the athlete (follow requests and activity invites) one place: an Inbox reached from one profile entry with a combined count, answered as decision cards.

## Requirements

### Requirement: One Inbox entry on the athlete's own profile
The athlete's own profile SHALL show one Inbox entry, with a count of everything waiting:
- the follow requests they haven't declined
- the activity invites pending that they haven't declined
- the club invites pending that they haven't declined (`clubs/club-invites`)
- the open reports in each club they moderate (`clubs/club-moderation`)

#### Scenario: Requests and invites
- **WHEN** alice, with policy `approve`, has two undeclined requests and one pending invite
- **THEN** her profile shows Inbox with 3

#### Scenario: A club invite
- **WHEN** alice, with policy `open`, has one pending club invite and nothing else
- **THEN** her profile shows Inbox with 1

#### Scenario: Club reports
- **WHEN** ana, with policy `open`, moderates a club with three open reports and has nothing else waiting
- **THEN** her profile shows Inbox with 3

### Requirement: When the Inbox entry shows
The Inbox entry SHALL be shown while the number waiting is above zero or the athlete's policy is `approve`, and not otherwise. It SHALL open the Inbox. No one else's profile SHALL show it.

#### Scenario: Nothing waiting with an open policy
- **WHEN** alice, with policy `open`, has no pending invites
- **THEN** her profile shows no Inbox entry

#### Scenario: Approve policy with nothing waiting
- **WHEN** alice, with policy `approve`, has no requests or invites
- **THEN** her profile shows Inbox with no number

### Requirement: The Inbox leads with what's waiting
The Inbox SHALL open with how many requests and invites are waiting, or say nothing is. Then it SHALL show, in order: Follow requests (while the policy is `approve` or there are requests), Activity invites, Club invites and Club reports (each while it has any), and one Declined section, folded. Each section SHALL load and page on its own, following `ui/content-loading`, and show its own failure.

#### Scenario: Three waiting
- **WHEN** alice opens the Inbox with two requests and one invite
- **THEN** it reads "3 waiting", then Follow requests with two cards, then Activity invites with one, then Declined, folded

#### Scenario: A club invite waiting
- **WHEN** alice opens the Inbox with one request and one club invite
- **THEN** it reads "2 waiting", then Follow requests with one card, then Club invites with one, then Declined, folded

#### Scenario: Invites only
- **WHEN** bob, with policy `open`, opens the Inbox with one invite
- **THEN** there's no Follow requests section

#### Scenario: One section fails
- **WHEN** invites fail to load and requests load
- **THEN** the Activity invites section shows the failure with Try again, and the requests are listed

#### Scenario: Club reports waiting
- **WHEN** ana opens the Inbox with one request and three open reports in Lone Peak Riders
- **THEN** it reads "4 waiting", then Follow requests with one card, then Club reports with one card for Lone Peak Riders

### Requirement: Requests and invites are decision cards
Each request SHALL be a card with the requester's person row, "Wants to follow you", Decline and Approve. Each activity invite SHALL be a card with the inviter's person row, the activity's title (its type when untitled), distance and time, Decline and View. A card's filled action (Approve, View, Accept or Review) SHALL be its only one, and Decline SHALL be outlined.

#### Scenario: Approving a request
- **WHEN** alice taps Approve on bob's card
- **THEN** the approval is written, bob's card leaves Follow requests, and the count drops by one

#### Scenario: Viewing an invite
- **WHEN** alice taps View on carol's invite
- **THEN** Join activity opens for that invite

#### Scenario: An answer in flight
- **WHEN** alice tapped Decline on bob's card and the decline is being written
- **THEN** neither of bob's answers can be tapped, and other cards' can

### Requirement: Club invites and reports are cards
Each club invite SHALL be a card as `clubs/club-invites` describes. Each club with open reports SHALL be one card with the club's row, how many reports wait, and Review, which opens the club's review.

#### Scenario: Reviewing from the Inbox
- **WHEN** ana taps Review on Lone Peak Riders' card
- **THEN** the club's review opens on its oldest open report

### Requirement: The Inbox's Declined section
The Declined section SHALL be folded until opened, and show its number when folded. It SHALL hold, each under the note its kind shows today:
- the declined requests (`graph/follow-requests`, Declined list), with Approve
- the declined activity invites still pending, with View
- the declined club invites not yet expired or revoked, with Accept

#### Scenario: Opening Declined
- **WHEN** alice declined dave's request and erin's invite, and opens Declined
- **THEN** it reads that only she can see who she declined, and lists dave with Approve and erin's invite with View

#### Scenario: A declined club invite
- **WHEN** alice declined an invite to a club, and opens Declined
- **THEN** it lists that club's invite with Accept, under a note that she can still accept until the club withdraws it or it expires

### Requirement: Signing in again for declines
When the session can't read or write declines, the Inbox SHALL say once, above its sections, to sign in again, with Sign in again, and SHALL list every request and invite as pending with no Decline.

#### Scenario: An older session
- **WHEN** the session was signed in before declines were in its grant
- **THEN** the Inbox shows Sign in again at the top, and its cards offer Approve or View alone

### Requirement: The old pages' links open the Inbox
The Inbox SHALL have its own link path. These paths SHALL open the Inbox:
- the paths that opened Follow requests and Activity invites
- the club invites path, `/clubs/invites`, which opens it over the Clubs tab

#### Scenario: An old link
- **WHEN** alice opens a saved link to her Follow requests
- **THEN** the Inbox opens

#### Scenario: A club invites link
- **WHEN** alice opens `/clubs/invites`
- **THEN** the Inbox opens on the Clubs tab

### Requirement: The Inbox is native on iOS
On iOS the Inbox SHALL be drawn with the system's own list, section headers, disclosure group for Declined and navigation bar, in the shared Inbox's words, sections, counts and answers.

#### Scenario: The Inbox on iOS
- **WHEN** alice opens the Inbox on iOS with one request
- **THEN** a system list shows "1 waiting", a Follow requests section with bob's card offering Decline and Approve, and Declined, folded

### Requirement: Answering a card
Answers SHALL write what `graph/follow-requests`, `feed/activity-invites` and `clubs/club-invites` say. A card's answers SHALL be unavailable while its answer is written, and the card SHALL leave its section once written. Tapping a person row SHALL open their profile, and tapping a club's row SHALL open the club.

#### Scenario: Opening a club from its invite
- **WHEN** alice taps the club's row on a club invite card
- **THEN** the club's page opens
