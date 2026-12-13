## ADDED Requirements

### Requirement: An account declares itself a brand
An individual account SHALL be able to declare the organization kind `brand` in Organization settings, described as "A maker of gear, such as bikes, shoes or skis." A club SHALL NOT be a brand: no club kind makes one. A brand's record SHALL name no club, and saving the kind Brand SHALL drop a club the record named, listing it among the changes.

#### Scenario: Declaring a brand
- **WHEN** @specialized.com picks Brand in Organization settings and saves
- **THEN** its `actor.organization` record has kind `brand` and no club

#### Scenario: Switching from a trail organization
- **WHEN** a trail organization linked to a club switches its kind to Brand
- **THEN** the save bar lists the kind and the club, and the saved record names no club

### Requirement: A brand counts only once reviewed
An account that declares `brand` SHALL be shown as a brand only while an operator has approved it and its handle is the domain it had when approved, verifying both ways. No domain suffix SHALL approve a brand or give it a class. Until then every view SHALL show it as an ordinary account, with no organization side, kind or badge, to everyone but itself.

#### Scenario: Waiting for review
- **WHEN** @specialized.com declares itself a brand and its domain verifies, but no operator has reviewed it
- **THEN** its profile shows as an ordinary account's to other viewers

#### Scenario: Approved
- **WHEN** an operator approves @specialized.com
- **THEN** its header shows the Brand chip and "✓ specialized.com"

#### Scenario: Domain stops verifying
- **WHEN** specialized.com stops verifying
- **THEN** it shows as an ordinary account until it verifies again, with no new review needed

#### Scenario: New domain
- **WHEN** an approved brand changes its handle to another domain
- **THEN** it shows as an ordinary account until an operator approves it again

### Requirement: A brand sees its review status
To the brand's own account alone, its profile view SHALL carry its review status: waiting for a domain, waiting for review, approved, or declined. Organization settings SHALL show each status but approved as a notice saying what it means and what comes next. Its own profile page SHALL look as others see it.

#### Scenario: Plain handle
- **WHEN** @spesh.bsky.social declares itself a brand
- **THEN** Organization settings says a brand needs its own domain as its handle

#### Scenario: Waiting
- **WHEN** @specialized.com, verifying, opens Organization settings before review
- **THEN** the notice says an operator reviews brands, and until then it shows as an ordinary account

#### Scenario: Status is private to the brand
- **WHEN** another athlete opens @specialized.com before review
- **THEN** the view carries no review status

#### Scenario: Declined
- **WHEN** an operator declines @specialized.com
- **THEN** Organization settings says it shows as an ordinary account and that it can ask the operators again with a report

### Requirement: What a brand may not do
A brand SHALL hold no stewardship or land-manager grant and SHALL have no counted club link, whatever its record or a club's profile names; Organization settings SHALL offer neither linking a club nor applying. Being a brand SHALL NOT place an account or its posts anywhere others aren't placed: feeds, search, suggestions and notifications SHALL treat it as any account. A brand's posts and activities SHALL be ordinary records under the usual visibility, blocks, mutes and moderation.

#### Scenario: A grant lapses
- **WHEN** a land manager with a grant switches its kind to Brand
- **THEN** the grant stops counting, and its trail updates no longer apply

#### Scenario: A club names a brand
- **WHEN** a club's profile names @specialized.com as its organization
- **THEN** no link counts

#### Scenario: No placement
- **WHEN** a viewer searches for "spec"
- **THEN** @specialized.com is ranked as any account would be

### Requirement: The brand page
An approved brand's page SHALL show its avatar, name and handle, the Brand chip, its domain badge with no class, any counted "Verified by" chip, its about and contact, Follow, and its posts the viewer may see directly under the header, with no tab row. It SHALL show no grant summary, trail updates or activities.

#### Scenario: Opening a brand
- **WHEN** a viewer opens approved @specialized.com
- **THEN** the page leads with "Specialized", the Brand chip, "✓ specialized.com", its about and Follow, then its posts

#### Scenario: Older clients
- **WHEN** a client that doesn't know the kind `brand` opens the page
- **THEN** it shows it as a trail organization, the existing rule for an unknown kind
