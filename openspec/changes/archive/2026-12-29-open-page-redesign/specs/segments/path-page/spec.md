# Spec Delta

## MODIFIED Requirements

### Requirement: The Trail page shows its conditions
The Trail page SHALL show a Conditions card at the head of its list when any listed segment has current conditions or riders' photos; its official photo (`segments/path-media`) alone SHALL NOT bring one. It SHALL say how many of its segments have reports in the last 14 days, list each such segment with its summary, riders and age, Closed ones first, each opening that segment, and show a strip of the trail's newest photos with the total. iOS SHALL draw it natively.

#### Scenario: Kingdom Loop
- **WHEN** a viewer opens Kingdom Loop, where 3 of its 8 segments have current reports and Ridge Run's leads with Closed
- **THEN** the card reads "Reports on 3 of 8 segments, last 14 days" and lists Ridge Run first with Closed

#### Scenario: Quiet trail
- **WHEN** no segment of a trail has reports or photos
- **THEN** the Trail page shows no Conditions card

#### Scenario: Segment row marks Closed
- **WHEN** Ridge Run leads with Closed
- **THEN** its row in the segment list reads "Closed · 1 day ago" under its name

#### Scenario: Only an official photo
- **WHEN** a trail has an official photo, and none of its segments has a report, a photo or a status
- **THEN** the Trail page shows the photo with its description and no Conditions card
