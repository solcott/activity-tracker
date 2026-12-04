# Spec Delta

## MODIFIED Requirements

### Requirement: The club profile holds the app's own details
A club's sports, home location, home area, cover photo, kind and whether it shows its members SHALL be one `app.activitytracker.club.profile` record, keyed `self`, in the club's `app.activitytracker.space.club` space:
- `sports`: one or more sport groups, an open enum.
- `homeLocation`: a point rounded to about 1 km, plus a place name.
- `homeArea`: an optional bounding box.
- `cover`: an optional image of at most 2 MB.
- `kind`: `club` or `organization`, an open enum.
- `membersShown`: whether non-members may see the members who chose to be listed (clubs/club-membership); absent means not shown.

#### Scenario: Profile follows meta's audience
- **WHEN** a Private club's profile is read by someone who isn't a member
- **THEN** the host refuses the read, as it refuses that reader the club's `meta`

#### Scenario: Members shown is the profile's
- **WHEN** an owner turns on Show members to anyone
- **THEN** the club's profile record carries `membersShown`, and the club's `members` space policy is unchanged
