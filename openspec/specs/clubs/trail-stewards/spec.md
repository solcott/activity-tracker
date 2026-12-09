# clubs/trail-stewards Specification

## Purpose

Lets a local trail organization, a club of kind organization that proves its own domain, apply to look after named trails, and once an operator approves, post for them as the club through the members it lets post, for as long as its domain stays proven.

## Requirements

### Requirement: An organization proves its domain
An organization club SHALL be able to set its handle to a domain it controls, verified by a `_atproto` DNS TXT record or `/.well-known/atproto-did`, from Manage club's Stewardship section. The section SHALL show the record to add, a Check action, and the result. The AppView SHALL show the domain handle, with a domain badge, only while it resolves back to the club's DID.

#### Scenario: Verified
- **WHEN** Draper Trail Alliance adds the TXT record and taps Check
- **THEN** its handle becomes @drapertrails.org, and its page shows the badge "✓ drapertrails.org"

#### Scenario: Domain stops resolving
- **WHEN** the TXT record is removed
- **THEN** the AppView stops showing the domain handle and the badge

### Requirement: An organization applies to steward trails
An organization club with a verified domain SHALL be able to apply to steward an area or a list of trails and segments, saying who it is, its relationship to the land manager, and a contact. The application SHALL be a `club.stewardshipApplication` in the club's space. Manage club SHALL show its state: waiting, approved with the number of trails, rejected, or lapsed.

#### Scenario: Applying
- **WHEN** an admin of Draper Trail Alliance applies for 14 trails in the Draper foothills
- **THEN** Stewardship shows "Applied · waiting"

### Requirement: Operators decide applications
An operator SHALL approve, narrow or reject an application on the admin site. Approval SHALL be AppView state with an audit trail, naming paths and segments or an area. The club page SHALL show an approved club as "Steward of 14 trails".

#### Scenario: Narrowed
- **WHEN** an operator approves Draper Trail Alliance for 10 of the 14 trails it asked for
- **THEN** the club page reads "Steward of 10 trails", and its updates count as a steward's only on those 10

### Requirement: Stewardship lapses with the domain
When a steward's domain handle stops verifying, its admins SHALL be warned on the first day, and its stewardship SHALL lapse after 7 days. A lapsed stewardship SHALL count as none until the domain verifies again.

#### Scenario: Lapsed
- **WHEN** drapertrails.org has failed to verify for 7 days
- **THEN** Stewardship reads "Lapsed: domain not verifying", and the club's updates set no status or notice until the domain verifies again

### Requirement: Who may post for a steward
Owners and admins of a steward club, and members it gives the `steward` role, SHALL be able to post trail updates as the club. Other members SHALL NOT.

#### Scenario: A steward member
- **WHEN** the club gives kim the `steward` role
- **THEN** kim can change a trail's status from Our trails

### Requirement: The stewardship application submits from its bar
The stewardship application SHALL submit from the form's bar (`ui/card-pages`), reading what it sends over the trails or area applied for, and why it can't yet when it can't: no trail or area chosen, or the club not signed in.

#### Scenario: Nothing chosen
- **WHEN** an admin opens the application and has chosen no trail or area
- **THEN** the bar says to choose at least one trail and Submit is unavailable
