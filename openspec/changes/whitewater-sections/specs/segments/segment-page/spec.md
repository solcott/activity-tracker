# Spec Delta

## ADDED Requirements

### Requirement: The Segment page lists a river segment's rapids
When a `paddle` segment has rapids along it (`places/amenities`), the Segment page SHALL show the Rapids card as the Trail page does, after the profile and before Along the way, its distances measured from the segment's start, and SHALL leave rapids out of Along the way. Its map SHALL draw their class marks and share the card's selection. The sheet's lead card SHALL be unchanged. iOS SHALL draw it natively.

#### Scenario: Segment through the canyon
- **WHEN** a viewer opens a 4 mi segment of Westwater Canyon with Funnel Falls 1.2 mi in and Skull 1.9 mi in
- **THEN** after the profile the sheet shows "Rapids · 2" with Funnel Falls and Skull in order, and the sheet opens on the boards as before
