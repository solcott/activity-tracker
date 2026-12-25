# feed/feed-cards Specification

## MODIFIED Requirements

### Requirement: Find athletes
The Find athletes card SHALL hold a search field reading "Search by name or handle" and the line "Follow athletes to see their activities here." Submitting a non-blank query SHALL open the Find athletes page over the feed showing results for it.

#### Scenario: Searching from the column
- **WHEN** the athlete types "sam" in Find athletes and presses Return
- **THEN** Find athletes opens over the feed showing results for "sam"
