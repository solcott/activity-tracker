## ADDED Requirements

### Requirement: Edit activity uses the activity form's strips
Editing a saved activity SHALL use the activity form's strips for the sport, the title and description, the gear and who sees it, with the same summaries, grouped under About it and Who sees it headings. It SHALL leave out the map and figures card, which the activity's page already shows, and show Photos as a strip under About it.

#### Scenario: Editing the ride
- **WHEN** an athlete imports one ride file and then opens Edit on that ride
- **THEN** the Sport, Title and description, Gear and Who sees it strips read as they did on the import form, with Photos as a strip under About it and no map and figures card

## MODIFIED Requirements

### Requirement: Read and edit share an anatomy
A read view SHALL show its details with the same title and value layout as the edit form's strips, without the fold, in the same order. Its values SHALL wrap to the same two lines.

On their own profile, an owner with no details or no sports SHALL see an "Add…" row that opens the edit form. Other viewers SHALL see nothing in that place.

An activity's edit form SHALL order About it as its page shows those details from the top: sport, title and description, photos, gear.

#### Scenario: Own empty profile
- **WHEN** the athlete opens their own profile having set no sports
- **THEN** an "Add sports" row shows where the sports would be, and tapping it opens Edit profile

#### Scenario: Someone else's empty profile
- **WHEN** a viewer opens a profile with no sports
- **THEN** no sports row shows

#### Scenario: Activity page and its edit form
- **WHEN** alice opens Edit from her ride's page
- **THEN** About it lists Sport, Title and description, Photos and Gear in the order the page shows them, each summarised as the page reads it
