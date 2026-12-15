# segment-tools Specification

## Purpose
Gives the AppView's admins a segments page for finding segments and seeing their derived state, pins, proposals and importer runs, and gives operators audited actions to rerun a segment's passes, rematch it and pin or unpin its status or name, without revealing any athlete's private data.

## Requirements

### Requirement: Admins search segments
The admin site SHALL have a Segments page where any admin finds indexed segments by AT-URI or record key, by name, by status, by sport group and kind, and by importer region, alone or combined. Results SHALL be paged, at most 50 a page, and each SHALL show the segment's URI, author DID, sport group, kind, status and served name.

#### Scenario: By URI
- **WHEN** an admin searches the AT-URI of an indexed segment
- **THEN** the results hold that segment alone

#### Scenario: By name and status
- **WHEN** an admin searches "wiggly" with status `proposed`
- **THEN** the results hold the proposed segments whose current or original name contains "wiggly", ignoring case

#### Scenario: By region
- **WHEN** an admin searches region `us-vermont`
- **THEN** the results hold the segments the importer published from candidates staged for `us-vermont`

#### Scenario: Nothing found
- **WHEN** no indexed segment matches the search
- **THEN** the page says no segment was found

### Requirement: Names shown only where the AppView serves them
The admin site SHALL show a segment's original or current name only while the AppView would serve the segment to a signed-out viewer. For a segment it wouldn't, it SHALL show the URI, status and that it is withheld, and a name search SHALL NOT match it. A pinned free-text name, being operator data, SHALL always be shown on its segment's page.

#### Scenario: Taken-down segment
- **WHEN** a segment carries `!takedown` and an admin looks it up by URI
- **THEN** its page shows its URI and status and says its name is withheld

#### Scenario: Name search skips it
- **WHEN** an admin searches a word only that taken-down segment's name holds
- **THEN** no segment is found

### Requirement: The segment page shows derived and pinned state
A segment's page SHALL show its URI, author DID, sport group, kind, distance, first-indexed and last-indexed times, original and current names, status, the segment it duplicates, its segment group, and the matcher job kinds queued for it. It SHALL show each of its status and name pins: the value, whether it is in effect, the operator who pinned it, when, and its note.

#### Scenario: Pinned archived
- **WHEN** an admin opens a segment an operator pinned `archived` with a note
- **THEN** the page shows status `archived` and the pin with its operator, time, note and that it is in effect

#### Scenario: Dormant duplicate pin
- **WHEN** a segment's `duplicate` pin names a segment that isn't indexed
- **THEN** the page shows the pin as not in effect, and the status as derived

### Requirement: The segment page counts efforts only
A segment's page SHALL show how many efforts it has and how many distinct athletes they come from, over every visibility, and how many athletes make it active. It SHALL NOT show any effort, its time, date or activity, any athlete who has one, any track, nor any count split by visibility, athlete or date.

#### Scenario: Private efforts counted
- **WHEN** a proposed segment has one public effort and one Only me effort by different athletes
- **THEN** its page shows 2 efforts from 2 athletes and the threshold, and nothing else about either effort

### Requirement: The segment page shows elevation as served
A segment's page SHALL show its served elevation and where it comes from, its terrain gain, loss and maximum grade or that terrain hasn't covered it, and how many athletes' efforts carry elevation. It SHALL show effort-derived gain and loss only once they come from as many athletes as the AppView requires before serving them.

#### Scenario: One athlete's climb
- **WHEN** a segment's efforts with altitude come from one athlete and the threshold is three
- **THEN** its page shows 1 athlete with effort elevation and no effort-derived gain or loss

### Requirement: Admins see a segment's name proposals with totals
A segment's page SHALL list its name proposals with each one's URI, proposer DID, state, opening and closing times, and up and down totals: the counted totals for an open proposal, the final ones for a closed proposal. It SHALL show a proposal's name only while the AppView would list it to a signed-out viewer. It SHALL NOT show who voted or how.

#### Scenario: Open proposal
- **WHEN** an admin opens a segment with an open proposal that has 4 up and 1 down counted votes
- **THEN** the page lists it as open with 4 up and 1 down, and no voter

#### Scenario: Hidden proposal
- **WHEN** a proposal carries `!hide`
- **THEN** the page lists its URI, state and totals and says its name is withheld

### Requirement: Admins see importer runs by region
The Segments page SHALL list, for each region with staged candidates, each import revision staged there with its candidate count, how many of them are ridden and not yet published, how many are published, and when it last staged one. It SHALL NOT show how many riders any candidate has, who rode it or when. Without a configured segment importer it SHALL say so.

#### Scenario: Run in progress
- **WHEN** a new run for `us-vermont` has staged some batches and isn't finished
- **THEN** `us-vermont` lists both revisions, each with its counts

#### Scenario: No rider counts
- **WHEN** a candidate has riders but fewer than the threshold
- **THEN** no admin page shows that it has any

### Requirement: Admins see pins on missing segments
The Segments page SHALL list the pins whose segment isn't indexed, paged, with the segment URI, the pin's kind and value, who pinned it and when. Operators SHALL be able to unpin each.

#### Scenario: Deleted pinned segment
- **WHEN** a segment pinned `archived` is deleted by its creator
- **THEN** its pin is listed as on a missing segment, and an operator can unpin it

### Requirement: Operators rerun a segment's status pass
An operator SHALL be able to run the status pass for one segment at once, applying exactly the rules of the periodic pass: a proposed segment with enough athletes becomes active, one still proposed past the archive age becomes archived with its duplicates checked again, and a status pin is left alone. The result SHALL say the status before and after.

#### Scenario: Promoted now
- **WHEN** a proposed segment has efforts from 3 athletes with the threshold at 3, and an operator runs its status pass
- **THEN** it is `active`, and the result says `proposed` to `active`

#### Scenario: Pinned
- **WHEN** an operator runs the status pass for a segment pinned `archived`
- **THEN** its status stays `archived`

### Requirement: Operators rerun a segment's naming pass
An operator SHALL be able to run the naming pass for one segment at once, applying exactly the rules of the periodic pass to its open proposals and then recomputing its current name. The result SHALL say which proposals changed state and the current name, as shown under the name rule.

#### Scenario: Adopted now
- **WHEN** an active segment's open proposal meets the adoption rules and an operator runs its naming pass
- **THEN** the proposal is adopted, the others are superseded, and the segment's current name is the proposal's

### Requirement: Operators recompute a segment's elevation
An operator SHALL be able to recompute a segment's elevation: its effort-derived elevation at once, and its terrain elevation queued, when terrain tiles are configured. The result SHALL say whether terrain was queued.

#### Scenario: No terrain tiles
- **WHEN** an operator recomputes elevation on an AppView without terrain tiles
- **THEN** the effort-derived elevation is recomputed and the result says terrain isn't configured

### Requirement: Operators rematch a segment
An operator SHALL be able to queue a live segment to be matched against the usable segment tracks that pass near it, as when it was indexed. Rematching a segment that isn't live SHALL be refused and change nothing.

#### Scenario: Live segment
- **WHEN** an operator rematches an active segment
- **THEN** a match job is queued for it

#### Scenario: Archived segment
- **WHEN** an operator rematches an archived segment
- **THEN** the action is refused as not live and nothing is queued

### Requirement: Operators pin and unpin from the segment page
An operator SHALL be able to pin a segment's status (`active`, `archived`, or `duplicate` of a named segment) or name (free text or one of its proposals), with an optional note, and unpin either, only through the segment-pins rules. A refused pin SHALL change nothing and show why. A `duplicate` pin SHALL be refused unless the operator confirms that the segment's efforts will be removed.

#### Scenario: Pin archived
- **WHEN** an operator pins an active segment `archived` with a note
- **THEN** the segment is `archived`, its page shows the pin with the operator's DID and the note

#### Scenario: Invalid pin
- **WHEN** an operator pins a `run` segment `duplicate` of a `ride` segment
- **THEN** nothing changes and the result says the target is of another sport group or kind

#### Scenario: Duplicate unconfirmed
- **WHEN** an operator submits a `duplicate` pin without confirming
- **THEN** nothing changes and the result asks for the confirmation

#### Scenario: Unpin nothing
- **WHEN** an operator unpins the name of a segment with no name pin
- **THEN** nothing changes and the result says there was no pin

### Requirement: Segment actions are operator-only and audited
Every segment action SHALL be a POST that only an operator with the session's CSRF token may run. Each attempt SHALL be recorded in the audit log with the segment's URI as its target, the action's fields as its parameters, and its outcome: `ok`, the refusal reason for a refused pin, rematch or unpin, or the failure.

#### Scenario: Viewer posts a pin
- **WHEN** a `viewer` posts a status pin for a segment
- **THEN** the AppView answers `403`, the segment is unchanged, and the audit log records the refusal

#### Scenario: Refused pin audited
- **WHEN** an operator's pin is refused as invalid
- **THEN** the audit log records the pin's target and fields with the refusal as its outcome, not `ok`

#### Scenario: Viewer's page
- **WHEN** a `viewer` opens a segment's page
- **THEN** it shows no action controls

### Requirement: Segments page summary
The Segments page SHALL offer a summary with two tiles. Pins on missing segments: their count, `warn` when any, else `ok`, linking to their list. Latest import: when the importer last staged a candidate in any region, with no status, linking to the importer runs. Without a configured segment importer the latest import tile SHALL be left out. Neither tile SHALL show a rider count.

#### Scenario: Orphaned pin
- **WHEN** a pinned segment was deleted by its creator
- **THEN** the pins tile shows 1 and is `warn`

#### Scenario: Importer staged recently
- **WHEN** the importer last staged a candidate two hours ago
- **THEN** the latest import tile shows about two hours ago with no status

#### Scenario: No importer
- **WHEN** no segment importer is configured
- **THEN** the Segments summary has only the pins tile

### Requirement: Admins see each dataset's quality
The Segments page SHALL have a Datasets view listing every dataset with imported lines: its fit with fitted and unfitted line counts, its correction rate per trail detail, and, from the latest quality report of each region it was imported in, its agreement with other datasets, completeness, freshness, suspect-line counts and that report's date. It SHALL NOT show any athlete count below `SEGMENT_ACTIVE_ATHLETES`, any single effort's distance, or any voter.

#### Scenario: Draper row
- **WHEN** an admin opens the Datasets view after a `us-utah` run with Draper
- **THEN** Draper's row shows its fit, correction rates, agreement with OSM, completeness, freshness, suspect lines and the run's date

#### Scenario: No fit yet
- **WHEN** no Draper line has enough athletes for a fit
- **THEN** Draper's row says it has no fit yet, and shows no athlete count

### Requirement: Admins see a dataset's worst-fitting segments
From a dataset's row, admins SHALL open its published segments with a fit, worst fit first, paged at most 50 a page, each showing its fit and linking to its segment page. Only segments the AppView would serve to a signed-out viewer SHALL be listed, and staged candidates SHALL NOT be listed.

#### Scenario: Worst first
- **WHEN** an admin opens Draper's worst-fitting segments
- **THEN** the segment with the largest fit is first, and each row links to its segment page

#### Scenario: Withheld segment
- **WHEN** a Draper segment is taken down by a label
- **THEN** it isn't listed

### Requirement: Operators review stewardship applications
The admin site SHALL list open stewardship and land-manager applications with the organization, its domain and whether it verifies, the area or trails on a map, and the club's text, and SHALL let an operator approve, narrow the trails or the box (or approve no box), reject, or suspend an approved grant, recording who did it and when. A decision SHALL be refused when the club has applied again since the operator's page was loaded.

#### Scenario: Approving
- **WHEN** an operator approves Draper Trail Alliance's application
- **THEN** the stewardship is active, and the audit trail names the operator

### Requirement: Operators decide land-manager applications
For a land-manager application the admin site SHALL show the linked club, the organization's class and the jurisdiction asked for, and SHALL let an operator pick its boundary from the imported boundary datasets or draw one, recording the boundary's source with the decision.

#### Scenario: Picking a boundary
- **WHEN** an operator reviews @slco.gov's land-manager application and picks Salt Lake County from the boundary list
- **THEN** the grant is approved with that boundary, shown on the map, and the audit trail names the operator and the boundary's source

### Requirement: Operators confirm a new club
The admin site SHALL list grants waiting for a newly linked club, showing the organization, the old and new club and their owners, and SHALL let an operator confirm or suspend, recording who did it and when.

#### Scenario: Confirmed
- **WHEN** an operator confirms @slco.gov's new club
- **THEN** the grant counts again, and the new club's updates apply

### Requirement: Operators set organization classes
The admin site SHALL let an operator set or clear an organization's class (Government or Education), showing its domain and whether it verifies, and recording who did it and when.

#### Scenario: Setting a class
- **WHEN** an operator sets Government on @draper.ut.us
- **THEN** the class is stored with the operator's name, and draper.ut.us's badge shows Government while it verifies

### Requirement: The application review shows outside verification
The stewardship and land-manager application review SHALL show the organization's counted outside verifications as evidence beside its domain, and SHALL offer "Reserve this name", filled with the organization's name and domain.

#### Scenario: Evidence
- **WHEN** an operator reviews @slco.gov's application and Bluesky verified it
- **THEN** the review shows "Verified by Bluesky" with its date beside the domain

#### Scenario: Reserving from the review
- **WHEN** the operator chooses Reserve this name
- **THEN** the reservation form opens with "Salt Lake County" and slco.gov filled in

### Requirement: The application review shows counted vouches
The stewardship and land-manager application review SHALL show the organization's counted vouches as evidence beside its domain and outside verifications, each with its verifier (and the root, when delegated), relation and date. A vouch SHALL NOT approve or prefill a grant.

#### Scenario: Evidence
- **WHEN** an operator reviews a ranger district's land-manager application and its Forest Service region vouches for it
- **THEN** the review shows "District of Uinta-Wasatch-Cache NF" with its date, and the boundary still has to be picked

### Requirement: Operators review brands
The admin site SHALL list accounts that declare `brand` and haven't been decided for their current domain, with the handle, whether its domain verifies, its name and about, and any counted outside verification as evidence. An operator SHALL be able to approve (only while the domain verifies), decline, and later revoke an approval, each recorded with who did it, when and the domain decided on.

#### Scenario: Approving
- **WHEN** an operator approves @specialized.com with Reserve this name ticked
- **THEN** the brand is approved for specialized.com, and the audit trail names the operator

#### Scenario: Domain doesn't verify
- **WHEN** a brand's handle is a domain that doesn't resolve back to it
- **THEN** the review lists it with Approve unavailable and says the domain doesn't verify

#### Scenario: Revoking
- **WHEN** an operator revokes @specialized.com's approval
- **THEN** it shows as an ordinary account, its own status reads declined, and its name reservation is left for the operator to change

#### Scenario: New domain returns to the queue
- **WHEN** an approved brand changes its handle to another domain
- **THEN** it is listed for review again under the new domain

### Requirement: Approving a brand reserves its name
Approving a brand SHALL offer "Reserve this name", ticked, which reserves the brand's name owned by its DID and domain (`identity/reserved-names`). An account whose name is reserved for someone else SHALL NOT be approved, and the review SHALL say so.

#### Scenario: Reserving on approval
- **WHEN** an operator approves @specialized.com with Reserve this name ticked
- **THEN** "Specialized" is reserved, owned by its DID and specialized.com

#### Scenario: Name reserved for another
- **WHEN** @spesh-bikes.com, named "Specialized", declares itself a brand and the name is reserved for @specialized.com
- **THEN** Approve is unavailable and the review says the name is reserved for another account

### Requirement: Operators review course grants
The admin site SHALL list course grants waiting for a decision, oldest first, then decided ones until their grant window has ended, each with the race organizer and its evidence (domain and whether it verifies, class, outside verifications, vouches), its club, the race's name, window and state, the course on a map with its segments in order, and the request's contact and note.

#### Scenario: Listed
- **WHEN** Wasatch Trail Series asks for a grant on Corner Canyon Classic
- **THEN** the Stewards page lists it under Course grants as waiting, with the four segments on the map

### Requirement: The review names who the course crosses
A course grant's review SHALL name each land manager and steward whose grant or dataset covers a segment of the course, with the segments it covers and its organization's contact, so the operator can check with them.

#### Scenario: Crossing two organizations
- **WHEN** a course runs over Draper City land and two trails Draper Trail Alliance stewards
- **THEN** the review lists Draper City with every segment and Draper Trail Alliance with those two, each with its contact

### Requirement: Operators decide course grants
An operator SHALL be able to approve or reject a waiting course grant and revoke an approved one, each recorded with who did it and when. A decision SHALL be refused when the request was indexed again since the page loaded, or when the grant window has ended.

#### Scenario: Approving
- **WHEN** an operator approves Corner Canyon Classic's grant
- **THEN** it reads Approved in the Race card, and the audit trail names the operator

#### Scenario: Changed meanwhile
- **WHEN** the organizer moves the window while the operator's page is open, and the operator approves
- **THEN** the approval is refused and the page says the request changed

#### Scenario: Revoking
- **WHEN** an operator revokes an approved grant during the race
- **THEN** the organizer's closures stop applying, and the race's efforts are no longer marked as race efforts
