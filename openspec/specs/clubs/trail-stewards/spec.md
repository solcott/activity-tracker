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
An organization club with a verified domain, or a club linked to a verified organization, SHALL be able to apply to steward an area or a list of trails and segments, saying who it is, its relationship to the land manager, and a contact. The application SHALL be a `club.stewardshipApplication` in the club's space. Manage club SHALL show its state: waiting, approved with the number of trails, rejected, or lapsed.

#### Scenario: Applying
- **WHEN** an admin of Draper Trail Alliance applies for 14 trails in the Draper foothills
- **THEN** Stewardship shows "Applied · waiting"

### Requirement: Operators decide applications
An operator SHALL approve, narrow or reject an application on the admin site. Approval SHALL be AppView state with an audit trail, keyed by the organization's DID, naming paths and segments or an area, or for a land manager a boundary. The club page SHALL show an approved club as "Steward of 14 trails", or "Land manager for Salt Lake County · 212 trails".

#### Scenario: Narrowed
- **WHEN** an operator approves Draper Trail Alliance for 10 of the 14 trails it asked for
- **THEN** the club page reads "Steward of 10 trails", and its updates count as a steward's only on those 10

#### Scenario: Land manager approved
- **WHEN** an operator approves @slco.gov's application with Salt Lake County's boundary
- **THEN** @slco.gov holds a land-manager grant over the trails wholly inside that boundary

### Requirement: Stewardship lapses with the domain
When a grant's organization's domain handle stops verifying, the admins of the organization's club SHALL be warned on the first day, and the grant SHALL lapse after 7 days. A lapsed grant SHALL count as none until the domain verifies again.

#### Scenario: Lapsed
- **WHEN** drapertrails.org has failed to verify for 7 days
- **THEN** Stewardship reads "Lapsed: domain not verifying", and the club's updates set no status or notice until the domain verifies again

#### Scenario: Linked organization's domain
- **WHEN** slco.gov has failed to verify for 7 days while SLCo Parks Trails' own handle is fine
- **THEN** @slco.gov's grant lapses

### Requirement: Who may post for a steward
Owners and admins of the club that holds or acts for a grant, and members it gives the `steward` role, SHALL be able to post trail updates as the club. Other members SHALL NOT. The same SHALL hold for a land-manager grant.

#### Scenario: A steward member
- **WHEN** the club gives kim the `steward` role
- **THEN** kim can change a trail's status from Our trails

#### Scenario: Land manager's staff
- **WHEN** SLCo Parks Trails, linked to @slco.gov, gives lee the `steward` role
- **THEN** lee can post a closure within Salt Lake County's jurisdiction

### Requirement: The stewardship application submits from its bar
The stewardship application SHALL submit from the form's bar (`ui/card-pages`), reading what it sends over the trails or area applied for, and why it can't yet when it can't: no trail or area chosen, or the club not signed in.

#### Scenario: Nothing chosen
- **WHEN** an admin opens the application and has chosen no trail or area
- **THEN** the bar says to choose at least one trail and Submit is unavailable

### Requirement: A linked club applies for its organization
An application from a club linked to an organization SHALL be the organization's, and the grant an operator approves SHALL be keyed by the organization's DID.

#### Scenario: Applying for a linked organization
- **WHEN** an admin of SLCo Parks Trails, linked to @slco.gov, applies
- **THEN** the application is @slco.gov's, and an approval is @slco.gov's grant

### Requirement: An application names its role
An application SHALL name its role: `steward`, or `landManager` when the organization's kind is land manager. A land manager's application SHALL ask for a jurisdiction rather than a list of trails.

#### Scenario: Land manager applies
- **WHEN** SLCo Parks Trails applies for @slco.gov, a land manager
- **THEN** the application has role `landManager` and names Salt Lake County as its jurisdiction

### Requirement: A broken link ends the grant at once
When the link between an organization and its club stops counting, the organization's grant SHALL count as none at once, and that club's updates, including those already posted, SHALL no longer apply.

#### Scenario: Unlinked
- **WHEN** @slco.gov removes SLCo Parks Trails from its organization record
- **THEN** the club's closures no longer show as Salt Lake County's, and Stewardship reads "Lapsed: no linked club"

### Requirement: A new club waits for an operator
When an organization with a grant links a different club, the grant SHALL wait for an operator to confirm the new club, and SHALL count as none until then.

#### Scenario: Relinked
- **WHEN** @slco.gov links a new club in place of SLCo Parks Trails
- **THEN** its grant reads "Waiting: new club", and the new club's updates don't apply until an operator confirms it
