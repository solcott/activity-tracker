# Spec Delta

## MODIFIED Requirements

### Requirement: Requests reachable from the athlete's profile
When an athlete's policy is `approve`, their requests SHALL be answered in the Inbox (`graph/people-inbox`), whose entry on their own profile counts the requests they haven't declined among what's waiting. The Inbox SHALL list those requests, each with Approve and Decline, and the declined ones in its Declined section.

#### Scenario: Entry shown
- **WHEN** alice, with policy `approve`, two undeclined requests and no invites, opens her own profile
- **THEN** she sees Inbox (2), which lists both requests

#### Scenario: Open policy hides the entry
- **WHEN** an athlete with policy `open` and no pending invites opens their own profile
- **THEN** no Inbox entry is shown, and their Inbox has no Follow requests section

### Requirement: The follow lists are native on iOS
On iOS the Followers and Following lists SHALL be drawn with the system's own list, section headers and navigation bar, and SHALL show what the shared lists show, in the same words: the list's name as its title with the athlete's handle under it once known, the relationship sections with their counts (`graph/people-lists`), and each account as the native person row, opening its profile when tapped outside its action; the empty list's message. They SHALL load page by page following `ui/content-loading`, asking for the next page only once the last account loaded is on screen.

#### Scenario: Alice's followers
- **WHEN** a viewer opens alice's Followers, and bob and carol follow her, and the viewer follows neither
- **THEN** the page is titled "Followers" with "@alice.test" under it, and lists Bob with "@bob.test" and Carol with "@carol.test" under Others

#### Scenario: Following no one
- **WHEN** a viewer opens the Following list of an athlete who follows no one
- **THEN** the page is titled "Following" and reads "Not following anyone yet."

#### Scenario: Before the first page answers
- **WHEN** a viewer opens a follow list whose first page hasn't answered
- **THEN** the page shows its progress and no handle under the title

#### Scenario: Opening an account
- **WHEN** a viewer taps Bob's row outside its button in a follow list
- **THEN** Bob's profile opens, as from the shared list

### Requirement: The athlete's own entries on a native profile
On iOS the athlete's own profile SHALL offer Edit profile, Starred segments, and Inbox with its number when the shared profile shows it (`graph/people-inbox`), and Settings in the navigation bar, as the shared profile does; each SHALL open its page.

#### Scenario: Requests on the own profile
- **WHEN** alice, with policy `approve`, two undeclined requests and no invites, opens her own profile on iOS
- **THEN** she sees Inbox (2), which opens the Inbox

## REMOVED Requirements

### Requirement: Follow requests is native on iOS
**Reason**: The Follow requests page is replaced by the Inbox's Follow requests and Declined sections.
**Migration**: `graph/people-inbox` ("The Inbox is native on iOS", "The Inbox's Declined section") covers the native page, its notes and its empty states.

### Requirement: Answering requests on iOS
**Reason**: Requests are answered on the Inbox's decision cards.
**Migration**: `graph/people-inbox` ("Requests and invites are decision cards", "Signing in again for declines") keeps the same answers, in-flight and sign-in-again behaviour.
