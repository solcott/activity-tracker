## MODIFIED Requirements

### Requirement: The site screen shows and takes names
The site screen SHALL show its names in a Names strip whose summary gives the current name and how many proposals are open, or Propose a name when the viewer may and none is. Opened, it SHALL show the current and original names, name history and open proposals with totals, let an eligible viewer propose, edit or delete their proposal, and let a diver vote, as the segment screen does. A failed vote or proposal SHALL open the strip.

#### Scenario: Ineligible viewer
- **WHEN** a viewer with one visit opens Names on an active site
- **THEN** the strip shows the open proposals and lets them vote, but not propose

#### Scenario: Summary
- **WHEN** Blue Hole has two open proposals
- **THEN** the Names strip reads "Blue Hole · 2 proposals to vote on"
