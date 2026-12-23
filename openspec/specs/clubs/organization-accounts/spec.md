# clubs/organization-accounts Specification

## Purpose

Lets any account, a club or an athlete's own DID, be an organization: declared publicly, verified by its domain and class, linked to a club whose roles act for it, and shown on one organization page. Land managers are the first kind beyond trail organizations.

## Requirements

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

### Requirement: An organization links a club both ways
An organization account SHALL be able to name one club in its record, and that club's owner SHALL be able to name the organization in the club's profile. The link SHALL count only while both name each other. A club and an organization SHALL each have at most one counted link; a later claim SHALL NOT count until the earlier link ends.

#### Scenario: Linked
- **WHEN** @slco.gov names the club SLCo Parks Trails and that club's profile names @slco.gov
- **THEN** the AppView counts the link, and the club acts as the organization's staff

#### Scenario: One side only
- **WHEN** a club names @slco.gov but @slco.gov names no club
- **THEN** no link counts, and the club gains nothing from @slco.gov

#### Scenario: Second club
- **WHEN** @slco.gov is linked to SLCo Parks Trails and another club names @slco.gov
- **THEN** the second claim doesn't count

#### Scenario: The club's side can't be written
- **WHEN** @slco.gov saves SLCo Parks Trails as its club, or stops naming it, on a device holding no sign-in as that club, or the club's profile write fails, or the club has no profile
- **THEN** the organization's record still saves, and Organization settings says the club's profile doesn't match yet, offering Sign in as the club (then writing it) or Retry where either fixes it, rather than reporting the save as failed

### Requirement: Grants need a club
An organization SHALL hold a stewardship, land-manager or course grant only when it is a club or has a counted link to one. An individual organization without a link SHALL be offered linking a club in place of applying.

#### Scenario: Unlinked account applies
- **WHEN** @slco.gov has no linked club and opens its organization settings
- **THEN** Apply isn't offered, and "Link a club to post trail updates" is

#### Scenario: Unlinked race organizer
- **WHEN** @wasatchtrails.org, a race organizer, stops naming its club
- **THEN** its course grants count as none at once, and its club's race closures no longer apply

### Requirement: Verification by domain
An organization's domain badge SHALL be shown only while its handle is a domain that verifies both ways. For a linked club, the organization's domain SHALL be the one shown and checked. A counted outside verification or vouch SHALL show as the separate Verified by chip (`identity/outside-verifications`, `clubs/delegated-verification`), with or without a domain.

#### Scenario: Linked club without a domain
- **WHEN** SLCo Parks Trails has a plain host handle and is linked to @slco.gov, which verifies
- **THEN** the club's page shows "Staff of Salt Lake County ✓ slco.gov"

#### Scenario: Vouched team without a domain
- **WHEN** Park City Composite has a plain host handle and a counted vouch from the Utah League through NICA
- **THEN** it shows no domain badge, and its chip reads "✓ Verified by Utah League · NICA"

### Requirement: Classes from registry-gated domains
A verified organization whose domain ends in `.gov` or `.mil` SHALL have the class Government, and one ending in `.edu` the class Education, set automatically. No other suffix SHALL set a class.

#### Scenario: County domain
- **WHEN** @slco.gov verifies
- **THEN** its badge reads "✓ slco.gov · Government"

#### Scenario: Non-gated domain
- **WHEN** a city verifies @draper.ut.us
- **THEN** it has no class until an operator sets one

### Requirement: Operators set classes
An operator SHALL be able to set or clear an organization's class on the admin site, with who did it and when. An operator-set class SHALL count only while the domain verifies. Views SHALL say whether a class is automatic or operator-set.

#### Scenario: Operator class
- **WHEN** an operator sets Government on @draper.ut.us
- **THEN** its badge reads "✓ draper.ut.us · Government", and the view's class source is `operator`

#### Scenario: Domain fails
- **WHEN** draper.ut.us stops verifying
- **THEN** it shows no badge and no class until it verifies again

### Requirement: A land manager's jurisdiction
A land manager's grant SHALL name a boundary and any extra trails or segments. A trail or segment SHALL be within the jurisdiction when its whole line lies inside the boundary, or when the grant names it.

#### Scenario: Inside
- **WHEN** Uinta-Wasatch-Cache's grant has the forest's boundary and a trail lies wholly inside it
- **THEN** the trail is within its jurisdiction

#### Scenario: Crossing the boundary
- **WHEN** a trail runs from city land into the forest and the grant doesn't name it
- **THEN** it isn't within the forest's jurisdiction

### Requirement: The organization page
An individual account that is a counted organization SHALL be shown as one: its badge and class, kind, about, its grant summary, the latest trail updates from its linked club, and Follow. Its own activities SHALL stay available behind a tab.

#### Scenario: Land manager page
- **WHEN** a viewer opens @slco.gov, a linked land manager for 212 trails
- **THEN** the page leads with "✓ slco.gov · Government", "Land manager for Salt Lake County · 212 trails", and its latest updates

### Requirement: Updates show under the organization
A trail update from a linked club SHALL be shown under the organization's name, avatar and badge, with the club named only on the update's detail.

#### Scenario: Linked update
- **WHEN** SLCo Parks Trails, linked to @slco.gov, closes a trail
- **THEN** the trail's status reads "Closed, per Salt Lake County", and its detail adds "posted by SLCo Parks Trails"

### Requirement: The organization page shows outside verification and withheld names
An organization's page and badge SHALL show a counted outside verification as the "Verified by" chip after its domain badge (`identity/outside-verifications`), and SHALL show its handle with the Name reserved chip when its name is withheld (`identity/reserved-names`). Its grant, links and kind SHALL be unaffected by either.

#### Scenario: Verified land manager
- **WHEN** a viewer opens @slco.gov, verified by Bluesky
- **THEN** the page leads with "Land manager", "✓ slco.gov · Government" and "✓ Verified by Bluesky"

#### Scenario: Withheld organization
- **WHEN** @spesh.bsky.social, a trail organization named "Specialized", owns no reservation
- **THEN** its page is titled "spesh.bsky.social" with the Name reserved chip, and its updates show under its handle

### Requirement: Organization settings warns about a reserved name
While an account's current name is reserved for someone else, Organization settings SHALL show a notice saying the name is reserved and that, unless the account belongs to that organization, it shows as its handle, with Edit profile as its action.

#### Scenario: Declaring with a reserved name
- **WHEN** @spesh.bsky.social, named "Specialized", opens Organization settings
- **THEN** the notice says "Specialized" is reserved and it will show as @spesh.bsky.social, offering Edit profile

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

### Requirement: An account or club declares itself a race organizer
An account SHALL be able to declare the organization kind `raceOrganizer` in Organization settings, described as "Puts on races or race series", and a club SHALL be able to take the kind `raceOrganizer`. It SHALL be verified, classed and linked like any organization. A race organizer SHALL hold no stewardship or land-manager grant through this kind.

#### Scenario: Declaring
- **WHEN** @wasatchtrails.org picks Race organizer and saves
- **THEN** its `actor.organization` record has kind `raceOrganizer`, and its page reads "Race organizer"

#### Scenario: Older clients
- **WHEN** a client that doesn't know `raceOrganizer` opens the page
- **THEN** it shows it as a trail organization, the existing rule for an unknown kind

### Requirement: The race organizer page lists its races
A race organizer's page SHALL show the organization header with the kind "Race organizer", then Races and Posts tabs, opening on Races. Races SHALL list the races of its club (its own club, or its linked club) that the viewer may see, upcoming first by start, then past ones most recent first, paged, as event cards. With none, it SHALL say "No races yet".

#### Scenario: Races tab
- **WHEN** a signed-in viewer opens @wasatchtrails.org, whose linked club is Public
- **THEN** the page opens on Races, listing Corner Canyon Classic and its other races

#### Scenario: Members-only club
- **WHEN** a non-member opens a race organizer whose linked club is members-only
- **THEN** Races says "No races yet"

### Requirement: Course grants need a verified race organizer
A course grant SHALL be asked for and SHALL count only while its organization is a verified race organizer: its domain handle verifies, or it has an operator's class or a counted outside verification. While it isn't, Edit event's Course closures row SHALL say to verify the organization first and SHALL NOT offer asking.

#### Scenario: Not verified
- **WHEN** an admin of an unverified race organizer's club opens a race's Course closures row
- **THEN** it says to verify the organization first, and Ask to close the course isn't offered

#### Scenario: Domain stops verifying
- **WHEN** wasatchtrails.org stops resolving back to @wasatchtrails.org during an approved grant's window
- **THEN** the grant stops counting and its closures no longer apply
