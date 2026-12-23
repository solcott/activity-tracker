# clubs/delegated-verification Specification

## Purpose

Lets operators trust a few governing bodies within a scope, lets those bodies vouch for the organizations they know (with one level of delegation), and shows a counted vouch as a badge and a league's list, granting nothing.

## Requirements

### Requirement: Operators scope a verifier's vouches
A trusted verifier (`identity/outside-verifications`) SHALL count vouches only when an operator has turned vouches on for it, with the organization kinds it may vouch for, an optional region and a delegation depth of 0 or 1. A verifier SHALL count Bluesky verifications, vouches or both, and each change SHALL be an audited operator action.

#### Scenario: Trusting NICA
- **WHEN** an operator turns vouches on for @nica.org with League and Team, anywhere, delegating one level
- **THEN** NICA's vouches for leagues and teams count from then on, and the audit trail names the operator

#### Scenario: Vouches only
- **WHEN** an operator trusts NICA for vouches but not for Bluesky verifications
- **THEN** an `app.bsky.graph.verification` NICA writes doesn't count

#### Scenario: Removing vouches
- **WHEN** an operator turns vouches off for NICA
- **THEN** none of NICA's vouches, nor its delegates' vouches, count any longer

### Requirement: A root verifier is a verified organization
A trusted verifier's own vouches SHALL count only while it is an organization (a declared account or an organization club) whose handle is a domain that verifies both ways.

#### Scenario: Domain lapses
- **WHEN** nica.org stops resolving back to NICA's DID
- **THEN** NICA's vouches and its delegates' vouches stop counting until it verifies again

### Requirement: Vouches are public records
A verifier SHALL vouch by writing a public `actor.vouch` record in its repo, keyed by the subject's DID, naming the subject, the handle and name it had, its kind, a relation (member, chapter, team or district) and optionally the kinds it may vouch for in turn. Deleting the record SHALL end the vouch.

#### Scenario: Vouching
- **WHEN** the Utah League vouches for Park City Composite as a team
- **THEN** an `actor.vouch` keyed by Park City Composite's DID, with handle `pcmtb.bsky.social`, name "Park City Composite", kind `team` and relation `team`, is written to the Utah League's repo

#### Scenario: Revoking
- **WHEN** the Utah League deletes that record
- **THEN** Park City Composite is no longer vouched for by it

### Requirement: The AppView indexes vouches from organizations
The AppView SHALL index `actor.vouch` records from Jetstream whose author is an organization when they arrive, idempotently, replacing a record on update and removing it on delete. When an account becomes an organization, its earlier vouch records SHALL be indexed.

#### Scenario: Athlete author
- **WHEN** an athlete account that isn't an organization writes an `actor.vouch`
- **THEN** the AppView stores nothing

#### Scenario: Declared later
- **WHEN** an account wrote vouches, then declares itself a league
- **THEN** its earlier vouches are indexed and can count

### Requirement: A vouch counts only while it still describes the subject
A vouch SHALL count only while its subject is an organization whose current verified handle equals the vouch's handle (compared lowercased), whose name shown here equals the vouch's name exactly after Unicode NFC, and whose kind equals the vouch's kind. A withheld reserved name SHALL never match.

#### Scenario: Renamed
- **WHEN** Park City Composite renames itself "PC Composite MTB"
- **THEN** the Utah League's vouch stops counting until the league vouches again

#### Scenario: Kind changed
- **WHEN** a team vouched for as `team` changes its kind to `trailOrganization`
- **THEN** the vouch stops counting

#### Scenario: No longer an organization
- **WHEN** a vouched account deletes its organization record
- **THEN** the vouch stops counting and no view shows it

### Requirement: A vouch counts only within its verifier's scope
A root verifier's vouch SHALL count only when its kind is among the root's kinds and, when the root has a region, the subject lies in it. A subject lies in a region when its home location (a club's own, or an individual organization's counted linked club's) is inside the boundary. A subject with no location SHALL never count under a regional trust.

#### Scenario: Outside the region
- **WHEN** a Forest Service region trusted within Utah vouches for a ranger district whose club's home is in Idaho
- **THEN** the vouch doesn't count

#### Scenario: Kind not covered
- **WHEN** NICA, trusted for League and Team, vouches for a land manager
- **THEN** the vouch doesn't count

### Requirement: One level of delegation
A vouch whose `mayVouch` names kinds SHALL let its subject vouch for those kinds when the root's trust allows one level and the kinds are among the root's. A delegate's vouch SHALL count only while the root's vouch for the delegate counts, within the root's kinds and region. A delegate's own `mayVouch` SHALL never count.

#### Scenario: State league
- **WHEN** NICA vouches for the Utah League with `mayVouch` Team, and the Utah League vouches for Park City Composite as a team
- **THEN** Park City Composite's vouch counts, through the Utah League

#### Scenario: Two levels down
- **WHEN** the Utah League gives Park City Composite `mayVouch` Team, and Park City Composite vouches for another team
- **THEN** that vouch doesn't count

#### Scenario: No delegation allowed
- **WHEN** a root trusted with depth 0 writes a vouch with `mayVouch`
- **THEN** its subject's vouches don't count

#### Scenario: Delegate renames
- **WHEN** the Utah League renames itself and NICA's vouch for it stops counting
- **THEN** the Utah League's vouches stop counting too

### Requirement: Vouches grant nothing
A counted vouch SHALL NOT grant stewardship, land-manager jurisdiction, course grants, a class, or ownership of anything except a reservation that names its verifier. Vouches SHALL only ever name organizations: no view SHALL list or name an athlete through a vouch.

#### Scenario: No grant
- **WHEN** a Forest Service region vouches for a ranger district
- **THEN** the district has no jurisdiction until an operator approves its application

#### Scenario: Athlete subject
- **WHEN** a league vouches for an athlete's own account that isn't an organization
- **THEN** no view shows the vouch

### Requirement: A counted vouch shows as a Verified by source
Profile, organization and club views SHALL carry each counted vouch beside counted outside verifications, ordered by the root's place in the operator's order, a root's own vouch before delegated ones. The header's Verified by chip SHALL name the first source, reading "Verified by" and the delegate's name and the root's name for a delegated vouch.

#### Scenario: Delegated
- **WHEN** a viewer opens Park City Composite, vouched for by the Utah League through NICA
- **THEN** its badge row reads "Team" and "✓ Verified by Utah League · NICA"

#### Scenario: Direct
- **WHEN** a viewer opens the Utah League, vouched for by NICA
- **THEN** its badge row reads "League", "✓ utahmtb.org" and "✓ Verified by NICA"

#### Scenario: Bluesky first
- **WHEN** an organization is verified by Bluesky and vouched for by NICA, and Bluesky is first in the operator's order
- **THEN** the chip reads "Verified by Bluesky", and its sheet lists both

### Requirement: The chip's sheet says how the subject belongs
The Verified by sheet SHALL list each vouch with its relation, verifier and date, and for a delegated vouch the root that verifies the delegate, and SHALL offer opening each vouch's verifier's page. The organization header SHALL show no separate "Member of" line.

#### Scenario: Sheet
- **WHEN** a viewer taps Park City Composite's chip
- **THEN** the sheet reads "Team in Utah League, verified Mar 3, 2026" and "NICA verifies the Utah League", with Open Utah League

### Requirement: A league lists the organizations it vouches for
An organization whose counted vouches cover at least one organization SHALL have a tab beside Updates and Activities, named by the commonest relation with its count ("Teams · 48"), listing those organizations grouped by relation when mixed, with blocks between the viewer and a listed organization applied.

#### Scenario: Teams tab
- **WHEN** a viewer opens the Utah League, which vouches for 48 teams
- **THEN** its page has a "Teams · 48" tab listing them

#### Scenario: Nothing vouched
- **WHEN** a league's vouches all stopped counting
- **THEN** its page has no such tab

### Requirement: A verifier manages its vouches
An account or organization club that may vouch SHALL have Verified organizations, from Organization settings or, for a club's owners, Manage club, showing what it may vouch for, a search of organizations that dims those it may not vouch for with the reason, and its vouches with Revoke. Other accounts, and a club's admins and moderators, SHALL NOT be offered it, since a club's host lets only its owners write the club's public repo. Where this device's session as the club doesn't cover its vouches, the page SHALL offer Sign in as the club in place of the search, and SHALL say that only owners can verify when that sign-in still isn't given them. An empty list SHALL point at the search only while the search is shown.

#### Scenario: Scope line
- **WHEN** the Utah League opens Verified organizations
- **THEN** it reads "NICA lets you verify teams in Utah." above the search and its 48 teams

#### Scenario: Out of scope result
- **WHEN** the Utah League searches for a team whose club is in Idaho
- **THEN** the result is dimmed with "Outside your region"

#### Scenario: Not a verifier
- **WHEN** a trail organization that no trust covers opens Organization settings
- **THEN** there is no Verified organizations row

#### Scenario: An admin of a club that may vouch
- **WHEN** an admin who isn't an owner opens Manage club for a league that may vouch
- **THEN** there is no Verified organizations row

#### Scenario: Signed in as the club before vouches were asked for
- **WHEN** an owner whose session as the club predates the permission opens Verified organizations
- **THEN** the club's vouches show with Sign in as the club and no search, and after signing in the search is offered

#### Scenario: An admin opens the page by its link
- **WHEN** an admin signs in as the club from the page
- **THEN** it says only the club's owners can verify organizations for it, and doesn't ask again
- **AND** the empty list reads "No verified organizations yet", with no mention of a search

### Requirement: Vouching confirms what is recorded
Vouching SHALL open a confirmation showing the subject's name, handle and kind as they will be recorded, a relation defaulting from its kind, and, only for a root whose trust allows delegation, a choice of the kinds within its own that the subject may vouch for. Once it is written the search SHALL close, so the list shows the organization as verified.

#### Scenario: Confirm
- **WHEN** the Utah League picks Park City Composite
- **THEN** the sheet shows "Park City Composite", @pcmtb.bsky.social and Team, with Team picked and no delegation choice

#### Scenario: Root delegates
- **WHEN** NICA picks the Utah League
- **THEN** the sheet offers "May verify its own teams"

### Requirement: A vouch that stops matching is flagged to both sides
When a vouch would count but for a changed handle, name or kind, the verifier's list SHALL flag it with what changed and Verify again, which rewrites it with the subject's current handle, name and kind; the subject's own view SHALL show it paused; no one else SHALL see it.

#### Scenario: Verifier
- **WHEN** Park City Composite renames itself "PC Composite MTB"
- **THEN** the Utah League's list shows "PC Composite MTB", "Renamed from Park City Composite · not shown" and Verify again

#### Scenario: Subject
- **WHEN** Park City Composite's owner opens its page after the rename
- **THEN** they see "Utah League's verification paused", and other viewers see no chip

### Requirement: A reservation may be owned through a vouch
A name reservation (`identity/reserved-names`) SHALL be able to list verifiers as owners. An account or club SHALL own it when a listed verifier, directly or through its delegate, has a vouch for it that would count comparing the name as written in its record rather than the name shown.

#### Scenario: Owned through NICA
- **WHEN** "Utah High School Cycling League" is reserved with NICA as an owner, and NICA vouches for @utahmtb.org under that name
- **THEN** @utahmtb.org shows its name, and its vouch counts
