## ADDED Requirements

### Requirement: Trusted verifiers carry a vouch scope
The trusted verifiers page SHALL show, for each verifier, whether it counts Bluesky verifications, vouches or both, and its vouch kinds, region and delegation, and SHALL let an operator set each as an audited operator action, the region picked from the same boundaries as a land manager's. It SHALL warn while a vouching verifier isn't an organization whose domain verifies.

#### Scenario: Scoping
- **WHEN** an operator sets a Forest Service region to vouch for land managers within Utah, with no delegation
- **THEN** the list shows "Land manager", "Within Utah · no delegation", and the audit trail names the operator

#### Scenario: Unverified verifier
- **WHEN** a vouching verifier's domain stops verifying
- **THEN** its row says its vouches aren't counted because its domain doesn't verify

### Requirement: A verifier's vouches on the admin site
A trusted verifier's admin page SHALL list the vouches it wrote, its delegates and their vouches, each marked counted or with the reason it doesn't count.

#### Scenario: Stale vouch
- **WHEN** an operator opens the Utah League's page after Park City Composite renamed itself
- **THEN** that vouch is listed as not counted, renamed

### Requirement: Account page shows vouches
An account's admin page SHALL show the vouches about it, counted or with the reason they don't count, and the vouches it wrote.

#### Scenario: Vouched team
- **WHEN** an operator opens Park City Composite's account
- **THEN** it shows the Utah League's vouch as counted, through NICA

### Requirement: Reservations may name verifiers as owners
The reserved names page SHALL let an operator add a verifier as a reservation's owner, as an audited operator action, and SHALL list the accounts that own it through that verifier's vouches.

#### Scenario: Verifier owner
- **WHEN** an operator adds NICA as an owner of "Utah High School Cycling League"
- **THEN** the reservation lists @utahmtb.org as an owner through NICA's vouch
