# Spec Delta

## ADDED Requirements

### Requirement: An activity's club feed choice never widens it
An activity SHALL carry whether it is kept off club feeds, set from Show in club feeds, and that choice SHALL travel with the activity when its visibility changes. Keeping an activity in club feeds SHALL never show it to anyone its visibility and detail categories don't already admit, and keeping it off SHALL change nothing outside club feeds. Editing the choice SHALL be saved like any other edit to the activity.

#### Scenario: Visibility change keeps the choice
- **WHEN** an athlete narrows an activity kept off club feeds from Public to Followers
- **THEN** it is still kept off club feeds

#### Scenario: Turned back on
- **WHEN** an athlete turns Show in club feeds back on in Edit activity and saves
- **THEN** the activity shows again in their clubs' feeds, to those who may see it
