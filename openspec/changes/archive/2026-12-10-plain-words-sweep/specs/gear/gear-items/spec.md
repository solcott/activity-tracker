## MODIFIED Requirements

### Requirement: Edit gear is headed cards of strips
Adding or editing an item SHALL show its fields as folded strips in headed cards: Details (type with its icon, name and notes, brand, model and weight, photo), How you use it (sports, use by default for, before tracking), Who sees it (the item's visibility, its collections) and, for a saved item, Retire or delete (what it is mounted on, retire or un-retire, delete). Each strip SHALL summarise its value on one line.

#### Scenario: Reading the bike's form
- **WHEN** the athlete opens Edit on their gravel bike
- **THEN** Type reads "Bike · Gravel" with the bike icon and Brand, model and weight reads "Rivendell Appaloosa · 11.2 kg", every strip closed

#### Scenario: The form's headings
- **WHEN** the athlete opens Edit on a saved item
- **THEN** its cards are headed Details, How you use it, Who sees it and Retire or delete
