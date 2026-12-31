# profile/signed-out-profile

## MODIFIED Requirements

### Requirement: The signed-out header shows who the athlete is
The signed-out profile's header SHALL be the portrait (`profile/profile-page`) and SHALL show the athlete's photo, name, handle, outside verification, bio, the About details served at Public, their sports and join date, and the activity, follower and following counts the AppView serves a viewer who isn't signed in. It SHALL show no Follows you, follow request, inbox, own-visibility or edit controls, and no week summary, goals card or climbing card.

#### Scenario: Header
- **WHEN** a visitor opens alice's profile, whose bio is Public and whose city is Followers
- **THEN** the header shows her portrait with her name and handle, her bio and counts, and no city and no placeholder for it

#### Scenario: Own tools absent
- **WHEN** a visitor opens alice's profile
- **THEN** no Edit profile, week summary, goals card or More menu shows
