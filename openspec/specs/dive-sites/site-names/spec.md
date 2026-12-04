# dive-sites/site-names Specification

## Purpose

How locals rename dive sites: the segment naming process applied to sites, with visits in place of efforts.

## Requirements

### Requirement: Sites are named as segments are
Dive sites SHALL have an original name (the record's) and a current name, and SHALL be renamed by the rules of `segments/segment-names`, with a site in place of a segment and visits in place of efforts: a proposal is accepted only from an athlete with visits on at least 5 distinct local dates to an `active` site, a vote counts only while its voter has a visit, and adoption counts the distinct athletes with visits in the last 365 days.

#### Scenario: Regular proposes
- **WHEN** alice has dived an active site on 6 different dates and proposes "Shark Alley"
- **THEN** the AppView accepts the proposal

#### Scenario: Non-diver votes
- **WHEN** an athlete with no visit to the site votes on a proposal
- **THEN** the vote isn't counted

#### Scenario: Adopted
- **WHEN** a proposal on a site meets the adoption thresholds
- **THEN** every site view serves the new current name, and the record's name stays the original

### Requirement: The site screen shows and takes names
The site screen SHALL show its names in a Names strip whose summary gives the current name and how many proposals are open, or Propose a name when the viewer may and none is. Opened, it SHALL show the current and original names, name history and open proposals with totals, let an eligible viewer propose, edit or delete their proposal, and let a diver vote, as the segment screen does. A failed vote or proposal SHALL open the strip.

#### Scenario: Ineligible viewer
- **WHEN** a viewer with one visit opens Names on an active site
- **THEN** the strip shows the open proposals and lets them vote, but not propose

#### Scenario: Summary
- **WHEN** Blue Hole has two open proposals
- **THEN** the Names strip reads "Blue Hole · 2 proposals to vote on"

### Requirement: Site proposals are shared as segment proposals are
The site screen's propose and edit sheet SHALL offer Share to feed as the segment screen's does (`segments/segment-names`), and a post sharing a site proposal SHALL follow `feed/posts` with the site in place of the segment, and a visit in place of an effort.

#### Scenario: Sharing a site name
- **WHEN** alice proposes "Shark Alley" for a dive site and shares it with Mutuals
- **THEN** a post sharing the proposal is written to her `mutuals` space, and her mutuals' timelines show it with the site's current name

#### Scenario: Diver votes from the card
- **WHEN** bob, who has a visit to the site, sees alice's post
- **THEN** the card lets him vote on her proposal

### Requirement: A site's names are native on iOS
On iOS the dive site page SHALL show the site's names in the shared screen's words: Propose a name when the viewer may propose, the open proposals with who proposed each and their totals, votes on others' proposals, Edit and Delete on the viewer's own, the last failure, and the history behind Name history.

#### Scenario: Voting
- **WHEN** a diver taps Vote for on bob's open proposal
- **THEN** the vote is sent and the control shows it chosen, and a second tap takes it back

#### Scenario: Voting unavailable
- **WHEN** a diver's session can't vote
- **THEN** the votes are disabled and the section says why

### Requirement: The native site page opens the native name sheet
Propose and Edit on the native page SHALL open the native place-name sheet, and Delete SHALL ask in the system's alert before deleting.

#### Scenario: Own proposal
- **WHEN** alice opens a site where her proposal is open and taps Delete proposal
- **THEN** the system's alert asks before her proposal is deleted

#### Scenario: Proposing
- **WHEN** an eligible viewer taps Propose a name
- **THEN** the native place-name sheet opens over the page
