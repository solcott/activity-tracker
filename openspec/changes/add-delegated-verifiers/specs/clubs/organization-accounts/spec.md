## MODIFIED Requirements

### Requirement: An account declares itself an organization
An account SHALL be able to declare itself an organization from its account settings, writing a public `actor.organization` record (key `self`) in its repo with a kind (`trailOrganization`, `landManager`, `league` or `team`), an about and a contact. Settings SHALL say the record is public and the contact must be the organization's. Deleting the record SHALL end the declaration.

#### Scenario: Declaring
- **WHEN** the account @slco.gov declares itself a land manager
- **THEN** an `actor.organization` record with kind `landManager` is written to its repo, and the AppView indexes it

#### Scenario: Declaring a league
- **WHEN** the account @utahmtb.org declares itself a league
- **THEN** an `actor.organization` record with kind `league` is written to its repo, and its page reads "League"

#### Scenario: Undeclaring
- **WHEN** @slco.gov deletes its organization record
- **THEN** it is shown as an athlete again, and any link and grant it had lapses

### Requirement: A club is an organization by its kind
A club SHALL be an organization when its profile's kind is `organization` (a trail organization), `landManager`, `league` or `team`. Its organization DID SHALL be its own. An unknown kind SHALL read as `club`.

#### Scenario: Club-only land manager
- **WHEN** a small town creates a club with kind `landManager`
- **THEN** the club is an organization whose DID is the club's

#### Scenario: Team club
- **WHEN** a high school team creates a club with kind `team`
- **THEN** the club is an organization of kind team, and a league may vouch for it

### Requirement: Verification by domain
An organization's domain badge SHALL be shown only while its handle is a domain that verifies both ways. For a linked club, the organization's domain SHALL be the one shown and checked. A counted outside verification or vouch SHALL show as the separate Verified by chip (`identity/outside-verifications`, `clubs/delegated-verification`), with or without a domain.

#### Scenario: Linked club without a domain
- **WHEN** SLCo Parks Trails has a plain host handle and is linked to @slco.gov, which verifies
- **THEN** the club's page shows "Staff of Salt Lake County ✓ slco.gov"

#### Scenario: Vouched team without a domain
- **WHEN** Park City Composite has a plain host handle and a counted vouch from the Utah League through NICA
- **THEN** it shows no domain badge, and its chip reads "✓ Verified by Utah League · NICA"
