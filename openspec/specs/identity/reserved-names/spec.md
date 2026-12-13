# identity/reserved-names Specification

## Purpose

Let operators reserve well-known organization names so that only their real owners show under them: names are compared after normalising, an account or club that doesn't own a matching reservation is shown by its handle and isn't found by that name, its stored record is untouched, and people are warned before they use a reserved name.

## Requirements

### Requirement: Operators reserve organization names
An operator SHALL be able to reserve a name on the admin site with its variants, notes and owners, each owner a domain or a DID, and to edit or remove it, recording who did it and when. The admin site SHALL offer "Reserve this name" on an organization's account page and in its application review, filled with its name and domain.

#### Scenario: Reserving
- **WHEN** an operator reserves "Specialized" with the variant "Specialized Bicycles" and the owner domain specialized.com
- **THEN** the reservation is stored with the operator's name, and takes effect in every view at once

### Requirement: Names match after normalising
A name SHALL match a reservation when its whole name, after NFKC case folding, dropping every character that isn't a letter, mark or digit, and mapping confusable characters to their Unicode skeleton (UTS #39), equals the reservation's name or one of its variants treated the same way. Part of a name SHALL NOT match.

#### Scenario: Variants of spelling
- **WHEN** clubs are named "SPECIALIZED", "Speciàlized", "S.P.E.C.I.A.L.I.Z.E.D" and "Ѕpecialized" with a Cyrillic Ѕ
- **THEN** each matches the reservation "Specialized"

#### Scenario: Part of a name
- **WHEN** an athlete is named "Patagonia Smith" and "Patagonia" is reserved
- **THEN** the name doesn't match

### Requirement: Who owns a reservation
An account or club SHALL own a reservation when its DID is listed, when its verified handle is a listed domain or a subdomain of one while that domain verifies both ways, or when it is a club with a counted link to an owning organization. A counted outside verification alone SHALL NOT make an account an owner.

#### Scenario: Domain owner
- **WHEN** @specialized.com, which verifies, names itself "Specialized"
- **THEN** its name shows as usual

#### Scenario: Subdomain
- **WHEN** @team.specialized.com names itself "Specialized"
- **THEN** it owns the reservation and its name shows

#### Scenario: Staff club
- **WHEN** a club with a counted link to @specialized.com names itself "Specialized"
- **THEN** its name shows

#### Scenario: Verified but not listed
- **WHEN** Bluesky verified @specialized-europe.com as "Specialized" and the reservation doesn't list it
- **THEN** its name is withheld, and the admin site shows it as a suggested owner

### Requirement: A reserved name shows only on its owner
When any account or club that doesn't own a reservation has a matching name, every view SHALL leave its name out and say the name is reserved, so it shows as its handle. Its records SHALL be left as they are, and the account SHALL keep working. Search SHALL NOT find it by that name.

#### Scenario: Impersonating club
- **WHEN** the club @spesh-riders.bsky.social names itself "Specialized"
- **THEN** feeds, lists and its page show "spesh-riders.bsky.social", and searching "Specialized" doesn't list it

#### Scenario: Athlete account
- **WHEN** an athlete who isn't an organization names themself "Specialized"
- **THEN** their name is withheld the same way

#### Scenario: Becomes an owner
- **WHEN** an operator adds @spesh-riders.bsky.social's DID as an owner
- **THEN** its name shows again everywhere

### Requirement: Handles are shown but not found by a reserved name
A handle SHALL never be withheld. When a non-owner's handle's first label matches a reservation, views SHALL say the name is reserved for its handle, and search SHALL NOT find it by that text.

#### Scenario: Brand-like handle
- **WHEN** @specialized.bsky.social, which owns nothing, is named "Bob"
- **THEN** its page shows "Bob" with the Name reserved note, and searching "specialized" doesn't list it

### Requirement: The withheld name on its page
An account's or club's own page SHALL show the handle as its title when its name is withheld, and a plain "Name reserved" chip in its badge row whose sheet explains that the name is reserved for an organization that hasn't confirmed owning this account, so it shows as its handle, and that nothing else changes. Neither the chip nor the sheet SHALL name the reserved organization or its owners. Rows in lists SHALL show the handle with no note.

#### Scenario: Club page
- **WHEN** a viewer opens @spesh-riders.bsky.social's club page
- **THEN** the title reads "spesh-riders.bsky.social" with "Club" and "Name reserved" chips, and tapping the chip opens the explanation

### Requirement: Checking a name before using it
A signed-in client SHALL be able to ask whether a name is reserved, optionally for a given account or club, and SHALL be told only whether it is reserved for someone other than that account and, if so, the reservation's name as written, never its variants or owners.

#### Scenario: Reserved for someone else
- **WHEN** a client checks "Speciàlized" for a new club
- **THEN** the answer is reserved, with the name "Specialized"

#### Scenario: Owner checks
- **WHEN** @specialized.com checks "Specialized" for itself
- **THEN** the answer is not reserved
