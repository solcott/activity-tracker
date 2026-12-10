## ADDED Requirements

### Requirement: A page's interaction counts don't grow with likes and comments
The like and comment counts on a timeline page, an activity, a post and a club thread SHALL cost about the same for a subject with
thousands of likes or comments as for one with a few, apart from what the viewer's own blocks and mutes add. Changes toward this are
measured and land as timeline pages are (identical bodies, no viewer's p95 slower, numbers recorded either way).

#### Scenario: A follower of popular athletes
- **WHEN** a viewer's timeline page holds activities by athletes with thousands of followers who like and comment on them
- **THEN** the page's counts are the same numbers as before, and the page's p95 at 100,000 athletes is under 300 ms

#### Scenario: A change that helps one viewer and slows another
- **WHEN** a counting change speeds up the follower of popular athletes and slows the sparse viewer's first page
- **THEN** it doesn't land in that form, and the perf doc records both numbers

### Requirement: A stored count gives the live rule's numbers for every viewer
If like or comment counts are kept in stored form, each served count SHALL equal what the per-row rule gives that viewer at that
moment. Every change to what a count derives from SHALL update it in the same transaction, and the stored form SHALL be rebuildable
from the source tables, with a check that finds any difference. Tests SHALL compare the stored and live forms over every kind of viewer
the per-row rule distinguishes.

#### Scenario: A follow approved after a like
- **WHEN** a pending follower liked a Followers activity, and the athlete then approves their follow
- **THEN** the like counts from that moment, for every viewer, as the live rule counts it

#### Scenario: A giver blocks the viewer
- **WHEN** a giver of a like on an activity the viewer may see blocks the viewer
- **THEN** that like leaves the count the viewer is served, and no one else's count changes

#### Scenario: A comment for a narrower audience
- **WHEN** a follower comments for Mutuals on a public activity, and a viewer who isn't the athlete's mutual reads it
- **THEN** that viewer's count leaves the comment out, as the live rule does, and a mutual's includes it

#### Scenario: Drift
- **WHEN** a stored count differs from the live rule after a missed update
- **THEN** the check reports it and the rebuild makes them equal again
