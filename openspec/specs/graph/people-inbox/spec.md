# graph/people-inbox Specification

## Purpose

Gives everything someone asks of the athlete (follow requests and activity invites) one place: an Inbox reached from one profile entry with a combined count, answered as decision cards.

## Requirements

### Requirement: One Inbox entry on the athlete's own profile
The athlete's own profile SHALL show one Inbox entry, with the number of follow requests they haven't declined plus the activity invites pending that they haven't declined. It SHALL be shown while that number is above zero or their policy is `approve`, and not otherwise. It SHALL open the Inbox. No one else's profile SHALL show it.

#### Scenario: Requests and invites
- **WHEN** alice, with policy `approve`, has two undeclined requests and one pending invite
- **THEN** her profile shows Inbox with 3

#### Scenario: Nothing waiting with an open policy
- **WHEN** alice, with policy `open`, has no pending invites
- **THEN** her profile shows no Inbox entry

#### Scenario: Approve policy with nothing waiting
- **WHEN** alice, with policy `approve`, has no requests or invites
- **THEN** her profile shows Inbox with no number

### Requirement: The Inbox leads with what's waiting
The Inbox SHALL open with how many requests and invites are waiting, then a Follow requests section (shown while the policy is `approve` or there are requests) and an Activity invites section (shown while there are invites), then one Declined section, folded, holding the declined requests and declined invites. With nothing waiting, it SHALL say so in place of the count. Each section SHALL load and page on its own, following `ui/content-loading`, and a section's failure SHALL show in that section.

#### Scenario: Three waiting
- **WHEN** alice opens the Inbox with two requests and one invite
- **THEN** it reads "3 waiting", then Follow requests with two cards, then Activity invites with one, then Declined, folded

#### Scenario: Invites only
- **WHEN** bob, with policy `open`, opens the Inbox with one invite
- **THEN** there's no Follow requests section

#### Scenario: One section fails
- **WHEN** invites fail to load and requests load
- **THEN** the Activity invites section shows the failure with Try again, and the requests are listed

### Requirement: Requests and invites are decision cards
Each request SHALL be a card with the requester's person row, "Wants to follow you", Decline and Approve. Each invite SHALL be a card with the inviter's person row, the activity's title (its type when untitled), distance and time, Decline and View. Approve and View SHALL be the card's one filled action, and Decline SHALL be outlined. Answers SHALL write what `graph/follow-requests` and `feed/activity-invites` say. A card's answers SHALL be unavailable while its answer is written, and the card SHALL leave its section once written. Tapping the person row SHALL open their profile.

#### Scenario: Approving a request
- **WHEN** alice taps Approve on bob's card
- **THEN** the approval is written, bob's card leaves Follow requests, and the count drops by one

#### Scenario: Viewing an invite
- **WHEN** alice taps View on carol's invite
- **THEN** Join activity opens for that invite

#### Scenario: An answer in flight
- **WHEN** alice tapped Decline on bob's card and the decline is being written
- **THEN** neither of bob's answers can be tapped, and other cards' can

### Requirement: The Inbox's Declined section
The Declined section SHALL hold the declined requests (`graph/follow-requests`, Declined list) with Approve, and the declined invites still pending with View, under the notes each kind shows today. It SHALL be folded until opened, and show its number when folded.

#### Scenario: Opening Declined
- **WHEN** alice declined dave's request and erin's invite, and opens Declined
- **THEN** it reads that only she can see who she declined, and lists dave with Approve and erin's invite with View

### Requirement: Signing in again for declines
When the session can't read or write declines, the Inbox SHALL say once, above its sections, to sign in again, with Sign in again, and SHALL list every request and invite as pending with no Decline.

#### Scenario: An older session
- **WHEN** the session was signed in before declines were in its grant
- **THEN** the Inbox shows Sign in again at the top, and its cards offer Approve or View alone

### Requirement: The old pages' links open the Inbox
The Inbox SHALL have its own link path. The paths that opened Follow requests and Activity invites SHALL open the Inbox.

#### Scenario: An old link
- **WHEN** alice opens a saved link to her Follow requests
- **THEN** the Inbox opens

### Requirement: The Inbox is native on iOS
On iOS the Inbox SHALL be drawn with the system's own list, section headers, disclosure group for Declined and navigation bar, in the shared Inbox's words, sections, counts and answers.

#### Scenario: The Inbox on iOS
- **WHEN** alice opens the Inbox on iOS with one request
- **THEN** a system list shows "1 waiting", a Follow requests section with bob's card offering Decline and Approve, and Declined, folded
