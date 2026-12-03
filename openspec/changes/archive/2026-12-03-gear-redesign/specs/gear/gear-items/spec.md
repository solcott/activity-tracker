## MODIFIED Requirements

### Requirement: The athlete's gear list
The gear list SHALL show every item the athlete has, read from their repo and tier spaces with their own session, grouped by type. Active items SHALL come first, each type under its heading in a card of its own, then a More card holding Retired, a strip naming the retired items that opens to their rows, and Ignored devices, a row opening that page. Each item SHALL show its name, its kind or type, its photo when it has one (its type's icon otherwise), and its visibility as an audience mark.

#### Scenario: Items from every place
- **WHEN** an athlete has a Public bike, a Followers helmet and Only me shoes
- **THEN** all three are listed, with visibilities Public, Followers and Only me

#### Scenario: No gear yet
- **WHEN** an athlete with no gear opens the gear list
- **THEN** it says they have no gear and offers to add an item

#### Scenario: Same item in two places
- **WHEN** an interrupted move left one item in both the repo and the `self` space
- **THEN** the list shows it once, at the narrower visibility

#### Scenario: Retired folded
- **WHEN** an athlete with a retired road bike and retired race flats opens the gear list
- **THEN** the More card's Retired strip reads "Old road bike, Race flats" and opening it lists both items

## ADDED Requirements

### Requirement: Edit gear is headed cards of strips
Adding or editing an item SHALL show its fields as folded strips in headed cards: About it (type with its icon, name and notes, brand, model and weight, photo), Its usage (sports, use by default for, before tracking), Who sees it (the item's visibility, its collections) and, for a saved item, Its life (what it is mounted on, retire or un-retire, delete). Each strip SHALL summarise its value on one line.

#### Scenario: Reading the bike's form
- **WHEN** the athlete opens Edit on their gravel bike
- **THEN** Type reads "Bike · Gravel" with the bike icon and Brand, model and weight reads "Rivendell Appaloosa · 11.2 kg", every strip closed

### Requirement: Edit gear saves from a save bar
Save SHALL be in a save bar at thumb height that counts and names the changed strips, unavailable while nothing changed, and SHALL NOT also be in the top bar. A new item's bar SHALL say a name is needed until it has one.

#### Scenario: Renaming a bike
- **WHEN** the athlete opens Edit on "Gravel bike" and changes its name to "Appaloosa"
- **THEN** the save bar reads "1 change" over "Name and notes", and Save is available

#### Scenario: Change undone
- **WHEN** the athlete changes the name back to "Gravel bike"
- **THEN** the save bar says nothing has changed and Save is unavailable

#### Scenario: New item without a name
- **WHEN** the athlete opens Add gear
- **THEN** Name and notes is open and the save bar says the item needs a name

#### Scenario: Retire waits for a save
- **WHEN** the athlete has changed the sports and has not saved
- **THEN** Retire is unavailable, with a line saying to save the changes first
